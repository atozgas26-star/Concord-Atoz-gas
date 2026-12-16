package com.example.data.repository

import android.os.Build
import androidx.room.withTransaction
import com.example.data.local.AdminStoreOpBatchEntity
import com.example.data.local.AdminStoreOpBatchHelper
import com.example.data.local.AdminStoreOpLineItem
import com.example.data.local.AdminStoreOpSyncStatus
import com.example.data.local.AdminStoreOpType
import com.example.data.local.ConcordDatabase
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.SmartQrCodeParser
import com.example.data.local.StockTransactionEntity
import com.example.data.local.TransferStockType
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Backend coordinator for **Admin Store Operations** (v9.5.0).
 *
 * Supports all 14 Store Operations:
 * 1. Store Stock In
 * 2. Store Stock Out
 * 3. Purchase Entry
 * 4. Supplier Entry
 * 5. Sales Entry
 * 6. Full Cylinder Receive
 * 7. Empty Cylinder Return
 * 8. Full / Empty Exchange (auto-calculates outstanding empty balance = Full Out - Empty In)
 * 9. Store-to-Vehicle Transfer (atomic Store deduction + Vehicle addition)
 * 10. Vehicle-to-Store Transfer (atomic Vehicle deduction + Store addition)
 * 11. Stock Adjustment (Admin-only with mandatory reason)
 * 12. Damaged Stock Entry
 * 13. Missing Stock Entry
 * 14. Store Stock History
 *
 * Enforces:
 * - Strict Role-Based Access Control (Admin full access; Owner strictly view-only; Staff blocked from Store Ops).
 * - Multi-product batch entries committed atomically with ONE final `SAVE ENTRY`.
 * - Backward-compatible QR & Barcode resolution + duplicate QR prevention within a batch.
 * - Immutable Audit Log recording User ID, Role, Transaction type, Product, Full/Empty qty, Source & Destination,
 *   Timestamp, and Device Info.
 * - Offline-first queuing (`PENDING` -> cloud sync -> `SYNCED` / `FAILED`) with idempotent `batchKey`.
 */
class AdminStoreOperationsCoordinator(
    private val db: ConcordDatabase
) {
    private val batchDao = db.adminStoreOpBatchDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val vehicleDao = db.vehicleDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()
    private val qrCylinderDao = db.qrCylinderDao()
    private val auditDao = db.securityAuditLogDao()

    private class DuplicateBatchException(message: String) : IllegalStateException(message)
    private class InsufficientStoreOpStockException(message: String) : IllegalStateException(message)

    fun observeAllBatches(limit: Int = 300): Flow<List<AdminStoreOpBatchEntity>> =
        batchDao.observeAllBatches(limit)

    suspend fun getAllBatchesOnce(): List<AdminStoreOpBatchEntity> =
        batchDao.getAllBatchesOnce()

    suspend fun getPendingOrFailedBatchesOnce(): List<AdminStoreOpBatchEntity> =
        batchDao.getPendingOrFailedOnce()

    suspend fun markBatchSyncState(
        batchKey: String,
        status: AdminStoreOpSyncStatus,
        error: String = "",
        remoteId: String? = null
    ) {
        batchDao.updateSyncState(
            batchKey = batchKey,
            syncStatus = status.name,
            syncError = error.take(240),
            remoteId = remoteId
        )
    }

    fun generateBatchKey(actorId: Long, nowMs: Long = System.currentTimeMillis()): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "SOPK-$actorId-$nowMs-$suffix"
    }

    fun generateReferenceNumber(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "SOP-$stamp-$suffix"
    }

    fun currentDeviceInfo(): String {
        val mfg = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val sdk = Build.VERSION.SDK_INT
        val combined = listOf(mfg, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android" }
        return "$combined (API $sdk)"
    }

    /**
     * Resolves a scanned QR code or 1D barcode into an [AdminStoreOpLineItem] increment
     * with live Main Store and optional Vehicle stock balances, blocking duplicate QR codes in the active batch.
     */
    suspend fun resolveQrOrBarcodeForStoreOp(
        rawCode: String,
        operationType: AdminStoreOpType,
        vehicleId: Long?,
        existingLines: List<AdminStoreOpLineItem>,
        businessDate: String = todayDate()
    ): Pair<AdminStoreOpLineItem?, String?> {
        val parsed = SmartQrCodeParser.parse(rawCode)
            ?: return null to "Invalid or empty QR / barcode."

        val duplicateInBatch = existingLines.any { line ->
            line.scannedQrCodes.any { it.equals(parsed.normalizedQrId, ignoreCase = true) }
        }
        if (duplicateInBatch) {
            return null to "Duplicate QR/barcode blocked: '${parsed.normalizedQrId}' is already in this batch."
        }

        val activeProducts = productDao.getAllProductsOnce().filter { it.isActive }
        if (activeProducts.isEmpty()) {
            return null to "No active products configured in Product Master."
        }

        val registeredCyl = qrCylinderDao.getByQrCodeId(parsed.normalizedQrId)
            ?: qrCylinderDao.getByQrCodeId(parsed.rawQr.trim())

        var product = registeredCyl?.let { cyl -> activeProducts.firstOrNull { it.id == cyl.productId } }
        if (product == null && parsed.productIdHint != null) {
            product = activeProducts.firstOrNull { it.id == parsed.productIdHint }
        }
        if (product == null && parsed.productNameHint.isNotBlank()) {
            val cleanHint = parsed.productNameHint
                .removePrefix("SKU:").removePrefix("sku:")
                .removePrefix("CAG:").removePrefix("cag:")
                .trim()
            val normHint = cleanHint.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            product = activeProducts.firstOrNull { p ->
                val pNorm = p.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                pNorm == normHint || pNorm.contains(normHint) || (normHint.length >= 4 && normHint.contains(pNorm))
            }
        }
        if (product == null) {
            return null to "Unrecognized QR / barcode '${parsed.normalizedQrId}'. No matching active C&A GAS product found."
        }

        val categories = categoryDao.getAllOnce().associateBy { it.id }
        val categoryName = categories[product.categoryId]?.name ?: product.category.displayName

        val activeMode = StockCalculator.normalizeLedgerMode(
            db.adminManualSalesDao().getOperatingModeOnce()?.operatingMode
        )
        val openings = openingDao.getOpeningsByModeOnce(activeMode)
        val txs = txDao.getTransactionsByModeOnce(activeMode)
        val storeRow = StockCalculator.calculateStoreRowsForDate(businessDate, listOf(product), openings, txs).firstOrNull()
        val vehicleRow = vehicleId?.let { vid ->
            vehicleDao.getVehicleById(vid)?.let { veh ->
                StockCalculator.calculateVehicleRowsForDate(businessDate, veh, listOf(product), openings, txs).firstOrNull()
            }
        }

        val detectedStockType = parsed.stockTypeHint ?: when {
            registeredCyl != null && registeredCyl.fillStatus.name == "EMPTY" -> TransferStockType.EMPTY
            !operationType.supportsFullQty && operationType.supportsEmptyQty -> TransferStockType.EMPTY
            else -> TransferStockType.FULL
        }

        val addFull = if (detectedStockType == TransferStockType.FULL && operationType.supportsFullQty) 1 else 0
        val addEmpty = if (detectedStockType == TransferStockType.EMPTY && operationType.supportsEmptyQty) 1
        else if (addFull == 0 && operationType.supportsEmptyQty) 1 else 0

        return AdminStoreOpLineItem(
            productId = product.id,
            productName = product.name,
            categoryName = categoryName,
            productCategory = product.category,
            fullQty = addFull,
            emptyQty = addEmpty,
            currentStoreFull = storeRow?.storeFullBalance ?: 0,
            currentStoreEmpty = storeRow?.storeEmptyBalance ?: 0,
            currentVehicleFull = vehicleRow?.fullBalance ?: 0,
            currentVehicleEmpty = vehicleRow?.emptyBalance ?: 0,
            scannedQrCodes = listOf(parsed.normalizedQrId),
            entrySource = "QR_SCAN"
        ) to null
    }

    /**
     * Atomically commits a multi-product Admin Store Operations batch (`SAVE ENTRY`).
     *
     * Guarantees:
     * - Strictly Admin-only: Owner (view-only) and Staff are rejected & audit-logged.
     * - Never creates stock out of thin air: Store-to-Vehicle deducts Store & adds Vehicle;
     *   Vehicle-to-Store deducts Vehicle & adds Store.
     * - Full / Empty Exchange automatically calculates `exchangeBalance = fullOut - emptyIn`
     *   and records Customer Pending Empty when `exchangeBalance > 0`.
     * - Idempotent `batchKey` protects against duplicate taps and offline sync retries.
     * - Writes full immutable `SecurityAuditLogEntity` including User ID, Role, Transaction Type,
     *   Product, Full/Empty Qty, Source & Destination, Timestamp, and Device Info.
     */
    suspend fun commitStoreOperationBatch(
        actor: UserAccountEntity,
        operationType: AdminStoreOpType,
        businessDate: String,
        items: List<AdminStoreOpLineItem>,
        vehicleId: Long? = null,
        partyName: String = "",
        notes: String = "",
        batchKey: String = generateBatchKey(actor.id),
        deviceInfo: String = currentDeviceInfo()
    ): OperationResult {
        val now = System.currentTimeMillis()
        if (!actor.isActive) {
            return OperationResult.ValidationError("User account is inactive.")
        }
        if (actor.role != UserRole.ADMIN) {
            auditDao.insert(
                SecurityAuditLogEntity(
                    eventType = "ADMIN_STORE_OP_UNAUTHORIZED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = deviceInfo,
                    details = "Blocked ${actor.role.displayLabel} attempt to save Admin Store Operation '${operationType.title}'. Only Admin is authorized.",
                    isAlert = true,
                    timestampMs = now
                )
            )
            return OperationResult.ValidationError(
                if (actor.role.isOwnerReadOnly) {
                    "Owner account is strictly View-Only and cannot save Store Operations."
                } else {
                    "Admin Store Operations are restricted to Admin only. Staff must use Smart QR Scan."
                }
            )
        }
        if (operationType.isHistoryTab) {
            return OperationResult.ValidationError("Select an operational entry type before saving.")
        }

        val validItems = items.filter { it.fullQty > 0 || it.emptyQty > 0 }
        if (validItems.isEmpty()) {
            return OperationResult.ValidationError("Add or scan at least one product with quantity > 0 before saving.")
        }
        if (validItems.any { it.fullQty < 0 || it.emptyQty < 0 }) {
            return OperationResult.ValidationError("Quantities must be zero or positive.")
        }

        val targetVehicle = if (operationType.requiresVehicle) {
            val vid = vehicleId ?: return OperationResult.ValidationError("Select a Vehicle for ${operationType.title}.")
            vehicleDao.getVehicleById(vid)
                ?: return OperationResult.ValidationError("Selected vehicle not found.")
        } else null

        val cleanParty = partyName.trim().take(120)
        if (operationType.requiresPartyName && cleanParty.isBlank()) {
            return OperationResult.ValidationError("Enter ${operationType.partyLabel} before saving.")
        }
        val cleanNotes = notes.trim().take(240)
        if (operationType.isAdjustmentOrLoss && cleanNotes.isBlank()) {
            return OperationResult.ValidationError("Enter an audit reason/note for ${operationType.title}.")
        }

        val referenceNumber = generateReferenceNumber(now)
        val totalFull = validItems.sumOf { it.fullQty }
        val totalEmpty = validItems.sumOf { it.emptyQty }
        val totalExchangeBalance = if (operationType.isExchange) validItems.sumOf { it.exchangeBalance } else 0
        val totalScannedQrs = validItems.sumOf { it.scannedQrCodes.size }
        val entryMode = when {
            validItems.all { it.entrySource == "QR_SCAN" } -> "QR_SCAN"
            validItems.all { it.entrySource == "MANUAL" } -> "MANUAL"
            else -> "MIXED"
        }

        val (sourceLabel, destinationLabel) = resolveSourceAndDestination(
            operationType = operationType,
            vehicleName = targetVehicle?.name.orEmpty(),
            partyName = cleanParty
        )
        val summaryText = AdminStoreOpBatchHelper.buildSummary(operationType, validItems)
        val itemsJson = AdminStoreOpBatchHelper.encodeItemsJson(validItems)

        return try {
            db.withTransaction {
                if (batchDao.getByBatchKey(batchKey) != null) {
                    throw DuplicateBatchException("Batch '$batchKey' was already saved. Duplicate submission prevented.")
                }

                val activeMode = StockCalculator.normalizeLedgerMode(
                    db.adminManualSalesDao().getOperatingModeOnce()?.operatingMode
                )
                val products = productDao.getAllProductsOnce()
                val openings = openingDao.getOpeningsByModeOnce(activeMode)
                val existingTxs = txDao.getTransactionsByModeOnce(activeMode)
                val storeByProduct = StockCalculator
                    .calculateStoreRowsForDate(businessDate, products, openings, existingTxs)
                    .associateBy { it.product.id }
                val vehicleByProduct = targetVehicle?.let { veh ->
                    StockCalculator
                        .calculateVehicleRowsForDate(businessDate, veh, products, openings, existingTxs)
                        .associateBy { it.product.id }
                }.orEmpty()

                val txToInsert = mutableListOf<StockTransactionEntity>()
                val notePrefix = buildString {
                    append("[$referenceNumber | ${operationType.title}]")
                    if (cleanNotes.isNotBlank()) append(" $cleanNotes")
                }.take(240)

                validItems.forEach { item ->
                    val storeRow = storeByProduct[item.productId]
                    val vehRow = vehicleByProduct[item.productId]
                    val availStoreFull = storeRow?.storeFullBalance ?: 0
                    val availStoreEmpty = storeRow?.storeEmptyBalance ?: 0
                    val availVehFull = vehRow?.fullBalance ?: 0
                    val availVehEmpty = vehRow?.emptyBalance ?: 0

                    when (operationType) {
                        AdminStoreOpType.STORE_STOCK_IN -> {
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_FULL_INWARD, item.productId, null, actor, item.fullQty, notePrefix, cleanParty, "", now)
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_INWARD, item.productId, null, actor, item.emptyQty, notePrefix, cleanParty, "", now)
                        }
                        AdminStoreOpType.STORE_STOCK_OUT -> {
                            if (item.fullQty > availStoreFull) {
                                throw InsufficientStoreOpStockException("Insufficient Store Full stock for ${item.productName} (available $availStoreFull, requested ${item.fullQty}).")
                            }
                            if (item.emptyQty > availStoreEmpty) {
                                throw InsufficientStoreOpStockException("Insufficient Store Empty stock for ${item.productName} (available $availStoreEmpty, requested ${item.emptyQty}).")
                            }
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_FULL_DISPATCH_DIRECT, item.productId, null, actor, item.fullQty, notePrefix, "", cleanParty, now)
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_DISPATCH, item.productId, null, actor, item.emptyQty, notePrefix, "", cleanParty, now)
                        }
                        AdminStoreOpType.PURCHASE_ENTRY -> {
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_PURCHASE_FULL, item.productId, null, actor, item.fullQty, notePrefix, cleanParty, "", now)
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_PURCHASE_EMPTY, item.productId, null, actor, item.emptyQty, notePrefix, cleanParty, "", now)
                        }
                        AdminStoreOpType.SUPPLIER_ENTRY -> {
                            if (item.emptyQty > availStoreEmpty) {
                                throw InsufficientStoreOpStockException("Insufficient Store Empty stock to send to supplier for ${item.productName} (available $availStoreEmpty, requested ${item.emptyQty}).")
                            }
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_PURCHASE_FULL, item.productId, null, actor, item.fullQty, notePrefix, cleanParty, "", now)
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_DISPATCH, item.productId, null, actor, item.emptyQty, notePrefix, cleanParty, "", now)
                        }
                        AdminStoreOpType.SALES_ENTRY -> {
                            if (item.fullQty > availStoreFull) {
                                throw InsufficientStoreOpStockException("Insufficient Store Full stock for ${item.productName} sale (available $availStoreFull, requested ${item.fullQty}).")
                            }
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_FULL_DISPATCH_DIRECT, item.productId, null, actor, item.fullQty, notePrefix, "", cleanParty, now)
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_FROM_CUSTOMER, item.productId, null, actor, item.emptyQty, notePrefix, "", cleanParty, now)
                        }
                        AdminStoreOpType.FULL_CYLINDER_RECEIVE -> {
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_FULL_INWARD, item.productId, null, actor, item.fullQty, notePrefix, cleanParty, "", now)
                        }
                        AdminStoreOpType.EMPTY_CYLINDER_RETURN -> {
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_FROM_CUSTOMER, item.productId, null, actor, item.emptyQty, notePrefix, "", cleanParty, now)
                        }
                        AdminStoreOpType.FULL_EMPTY_EXCHANGE -> {
                            if (item.fullQty > availStoreFull) {
                                throw InsufficientStoreOpStockException("Insufficient Store Full stock for ${item.productName} exchange (available $availStoreFull, requested ${item.fullQty}).")
                            }
                            if (item.fullQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_FULL_DISPATCH_DIRECT, item.productId, null, actor, item.fullQty, "$notePrefix [Full Out]", "", cleanParty, now)
                            if (item.emptyQty > 0) txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_FROM_CUSTOMER, item.productId, null, actor, item.emptyQty, "$notePrefix [Empty In]", "", cleanParty, now)
                            if (item.exchangeBalance > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.CUSTOMER_EMPTY_PENDING_ADD, item.productId, null, actor, item.exchangeBalance, "$notePrefix [Auto Outstanding Empty: ${item.exchangeBalance}]", "", cleanParty, now)
                            }
                        }
                        AdminStoreOpType.STORE_TO_VEHICLE_TRANSFER -> {
                            val veh = targetVehicle!!
                            if (item.fullQty > availStoreFull) {
                                throw InsufficientStoreOpStockException("Insufficient Store Full stock to load ${veh.name} for ${item.productName} (available $availStoreFull, requested ${item.fullQty}).")
                            }
                            if (item.emptyQty > availStoreEmpty) {
                                throw InsufficientStoreOpStockException("Insufficient Store Empty stock to load ${veh.name} for ${item.productName} (available $availStoreEmpty, requested ${item.emptyQty}).")
                            }
                            // Atomic: VEHICLE_FULL_RECEIVED deducts Store Full AND adds Vehicle Full
                            if (item.fullQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.VEHICLE_FULL_RECEIVED, item.productId, veh.id, actor, item.fullQty, notePrefix, "", "", now)
                            }
                            // Atomic Store Empty -> Vehicle Empty pair
                            if (item.emptyQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.STORE_EMPTY_DISPATCH, item.productId, null, actor, item.emptyQty, "$notePrefix [To ${veh.name}]", "", "", now)
                                txToInsert += buildTx(businessDate, TransactionType.VEHICLE_TRANSFER_EMPTY_IN, item.productId, veh.id, actor, item.emptyQty, "$notePrefix [From Main Store]", "", "", now)
                            }
                        }
                        AdminStoreOpType.VEHICLE_TO_STORE_TRANSFER -> {
                            val veh = targetVehicle!!
                            if (item.fullQty > availVehFull) {
                                throw InsufficientStoreOpStockException("Insufficient ${veh.name} Full stock for ${item.productName} (available $availVehFull, requested ${item.fullQty}).")
                            }
                            if (item.emptyQty > availVehEmpty) {
                                throw InsufficientStoreOpStockException("Insufficient ${veh.name} Empty stock for ${item.productName} (available $availVehEmpty, requested ${item.emptyQty}).")
                            }
                            // Atomic: VEHICLE_FULL_RETURN_TO_STORE deducts Vehicle Full AND adds Store Full
                            if (item.fullQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.VEHICLE_FULL_RETURN_TO_STORE, item.productId, veh.id, actor, item.fullQty, notePrefix, "", "", now)
                            }
                            // Atomic: VEHICLE_EMPTY_RETURN_TO_STORE deducts Vehicle Empty AND adds Store Empty
                            if (item.emptyQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE, item.productId, veh.id, actor, item.emptyQty, notePrefix, "", "", now)
                            }
                        }
                        AdminStoreOpType.STOCK_ADJUSTMENT -> {
                            if (item.fullQty > 0) {
                                val t = if (item.isAdjustmentIncrease) TransactionType.STORE_ADJUST_FULL_IN else TransactionType.STORE_ADJUST_FULL_OUT
                                if (!item.isAdjustmentIncrease && item.fullQty > availStoreFull) {
                                    throw InsufficientStoreOpStockException("Store Full adjustment (-) exceeds available balance for ${item.productName} ($availStoreFull).")
                                }
                                txToInsert += buildTx(businessDate, t, item.productId, null, actor, item.fullQty, notePrefix, "", "", now)
                            }
                            if (item.emptyQty > 0) {
                                val t = if (item.isAdjustmentIncrease) TransactionType.STORE_ADJUST_EMPTY_IN else TransactionType.STORE_ADJUST_EMPTY_OUT
                                if (!item.isAdjustmentIncrease && item.emptyQty > availStoreEmpty) {
                                    throw InsufficientStoreOpStockException("Store Empty adjustment (-) exceeds available balance for ${item.productName} ($availStoreEmpty).")
                                }
                                txToInsert += buildTx(businessDate, t, item.productId, null, actor, item.emptyQty, notePrefix, "", "", now)
                            }
                        }
                        AdminStoreOpType.DAMAGED_STOCK_ENTRY -> {
                            val damagedQty = (item.fullQty + item.emptyQty).coerceAtLeast(0)
                            if (damagedQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.STORE_DAMAGED_ADD, item.productId, null, actor, damagedQty, "$notePrefix [Damaged]", "", "", now)
                            }
                        }
                        AdminStoreOpType.MISSING_STOCK_ENTRY -> {
                            if (item.fullQty > availStoreFull) {
                                throw InsufficientStoreOpStockException("Missing Full qty exceeds Store Full stock for ${item.productName} ($availStoreFull).")
                            }
                            if (item.emptyQty > availStoreEmpty) {
                                throw InsufficientStoreOpStockException("Missing Empty qty exceeds Store Empty stock for ${item.productName} ($availStoreEmpty).")
                            }
                            if (item.fullQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.STORE_ADJUST_FULL_OUT, item.productId, null, actor, item.fullQty, "$notePrefix [MISSING FULL]", "", "", now)
                            }
                            if (item.emptyQty > 0) {
                                txToInsert += buildTx(businessDate, TransactionType.STORE_ADJUST_EMPTY_OUT, item.productId, null, actor, item.emptyQty, "$notePrefix [MISSING EMPTY]", "", "", now)
                            }
                        }
                        AdminStoreOpType.STORE_STOCK_HISTORY -> Unit
                    }
                }

                txToInsert.forEach { txDao.insert(it.copy(operatingMode = activeMode)) }

                batchDao.insert(
                    AdminStoreOpBatchEntity(
                        batchKey = batchKey,
                        referenceNumber = referenceNumber,
                        businessDate = businessDate,
                        timestampMs = now,
                        operationType = operationType.name,
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        deviceInfo = deviceInfo,
                        sourceLabel = sourceLabel,
                        destinationLabel = destinationLabel,
                        vehicleId = targetVehicle?.id,
                        vehicleName = targetVehicle?.name.orEmpty(),
                        partyName = cleanParty,
                        entryMode = entryMode,
                        totalProducts = validItems.size,
                        totalFullQty = totalFull,
                        totalEmptyQty = totalEmpty,
                        exchangeBalanceQty = totalExchangeBalance,
                        scannedQrCount = totalScannedQrs,
                        summaryText = summaryText,
                        itemsJson = itemsJson,
                        notes = cleanNotes,
                        syncStatus = AdminStoreOpSyncStatus.PENDING.name
                    )
                )

                // Full Immutable Audit Log (User ID, Role, Tx Type, Product, Full/Empty Qty, Source & Dest, Time, Device)
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "ADMIN_STORE_OP_${operationType.name}",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = deviceInfo,
                        details = "Ref:$referenceNumber | Type:${operationType.title} | Mode:$entryMode | From:$sourceLabel -> To:$destinationLabel | Full:$totalFull Empty:$totalEmpty ExchBal:$totalExchangeBalance | Products: $summaryText",
                        isAlert = operationType.isAdjustmentOrLoss,
                        timestampMs = now
                    )
                )
            }

            OperationResult.Success(
                buildString {
                    append("${operationType.title} saved ($referenceNumber): ${validItems.size} product(s)")
                    if (totalFull > 0) append(", $totalFull Full")
                    if (totalEmpty > 0) append(", $totalEmpty Empty")
                    if (operationType.isExchange && totalExchangeBalance != 0) {
                        append(", Outstanding Empty: $totalExchangeBalance")
                    }
                    append(".")
                }
            )
        } catch (dup: DuplicateBatchException) {
            OperationResult.ValidationError(dup.message ?: "Duplicate store entry blocked.")
        } catch (ins: InsufficientStoreOpStockException) {
            OperationResult.InsufficientStock(
                title = "Insufficient Stock",
                message = ins.message ?: "Available stock is lower than requested quantity."
            )
        } catch (err: Exception) {
            OperationResult.ValidationError("Could not save Store Operation: ${err.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun resolveSourceAndDestination(
        operationType: AdminStoreOpType,
        vehicleName: String,
        partyName: String
    ): Pair<String, String> = when (operationType) {
        AdminStoreOpType.STORE_STOCK_IN,
        AdminStoreOpType.FULL_CYLINDER_RECEIVE -> (partyName.ifBlank { "External / Yard" }) to "Main Store"
        AdminStoreOpType.STORE_STOCK_OUT -> "Main Store" to (partyName.ifBlank { "Dispatch" })
        AdminStoreOpType.PURCHASE_ENTRY,
        AdminStoreOpType.SUPPLIER_ENTRY -> (partyName.ifBlank { "Supplier" }) to "Main Store"
        AdminStoreOpType.SALES_ENTRY,
        AdminStoreOpType.FULL_EMPTY_EXCHANGE -> "Main Store" to (partyName.ifBlank { "Customer" })
        AdminStoreOpType.EMPTY_CYLINDER_RETURN -> (partyName.ifBlank { "Customer / Return" }) to "Main Store"
        AdminStoreOpType.STORE_TO_VEHICLE_TRANSFER -> "Main Store" to "Vehicle: $vehicleName"
        AdminStoreOpType.VEHICLE_TO_STORE_TRANSFER -> "Vehicle: $vehicleName" to "Main Store"
        AdminStoreOpType.STOCK_ADJUSTMENT,
        AdminStoreOpType.DAMAGED_STOCK_ENTRY,
        AdminStoreOpType.MISSING_STOCK_ENTRY -> "Main Store" to "Main Store (${operationType.shortTitle})"
        AdminStoreOpType.STORE_STOCK_HISTORY -> "Main Store" to "Main Store"
    }

    private fun buildTx(
        businessDate: String,
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        actor: UserAccountEntity,
        quantity: Int,
        note: String,
        purchaseCompanyName: String,
        customerName: String,
        nowMs: Long
    ): StockTransactionEntity = StockTransactionEntity(
        businessDate = businessDate,
        timestamp = nowMs,
        type = type,
        productId = productId,
        vehicleId = vehicleId,
        staffId = actor.id,
        staffName = actor.displayName,
        quantity = quantity,
        purchaseCompanyName = purchaseCompanyName,
        customerName = customerName,
        notes = note
    )

    private fun todayDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
