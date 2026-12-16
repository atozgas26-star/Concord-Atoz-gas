package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StaffQrBatchDraftItem
import com.example.data.local.StaffQrBatchEntryEntity
import com.example.data.local.StaffQrBatchGrouper
import com.example.data.local.StaffQrBatchSyncStatus
import com.example.data.local.StaffQrOperationType
import com.example.data.local.StaffQrScannedProductInfo
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Backend engine for the Simple Staff Smart QR System (v9.3.0).
 *
 * Responsibilities:
 * - Resolves any scanned QR code (registered cylinder QR or Product Master QR / SKU) into a
 *   ProductEntity with live Vehicle & Store Full/Empty available balances.
 * - Filters and enforces Admin-authorized Staff operations on the backend (Owner is strictly
 *   read-only; unauthorized Staff requests are denied and logged in SecurityAuditLog).
 * - Commits multi-product Smart Batch Entries inside a single atomic Room database transaction
 *   with idempotent batchKey duplicate prevention and offline sync queueing (PENDING -> SYNCED/FAILED).
 */
class StaffQrBatchCoordinator(
    private val db: ConcordDatabase,
    private val getStaffPermissions: suspend (Long) -> Set<StaffFeaturePermission>
) {
    private val batchDao = db.staffQrBatchDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val vehicleDao = db.vehicleDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()
    private val diffGasDao = db.differentGasReturnDao()
    private val qrCylinderDao = db.qrCylinderDao()
    private val auditDao = db.securityAuditLogDao()

    fun observeAllBatches(): Flow<List<StaffQrBatchEntryEntity>> = batchDao.observeAllBatches()

    fun observeBatchesForStaff(staffId: Long): Flow<List<StaffQrBatchEntryEntity>> =
        batchDao.observeBatchesForStaff(staffId)

    suspend fun getAllBatchesOnce(): List<StaffQrBatchEntryEntity> = batchDao.getAllBatchesOnce()

    suspend fun getPendingOrFailedBatchesOnce(): List<StaffQrBatchEntryEntity> =
        batchDao.getPendingOrFailedOnce()

    suspend fun markBatchSyncState(
        batchKey: String,
        status: StaffQrBatchSyncStatus,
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

    /**
     * Returns only the QR operations explicitly authorized for this user.
     * - OWNER_VIEW / GUEST: emptyList() (strictly view-only).
     * - ADMIN: all 13 operations.
     * - STAFF: emptyList() if STAFF_QR_SCANNER is disabled by Admin; otherwise only operations
     *   whose required StaffFeaturePermission is granted by Admin.
     */
    fun authorizedOperationsFor(
        actor: UserAccountEntity?,
        staffPermissions: Set<StaffFeaturePermission>
    ): List<StaffQrOperationType> {
        if (actor == null || !actor.isActive) return emptyList()
        return when (actor.role) {
            UserRole.ADMIN -> StaffQrOperationType.entries.toList()
            UserRole.STAFF -> {
                if (StaffFeaturePermission.STAFF_QR_SCANNER !in staffPermissions) {
                    emptyList()
                } else {
                    StaffQrOperationType.entries.filter { op ->
                        op.requiredPermission in staffPermissions
                    }
                }
            }
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> emptyList()
        }
    }

    /**
     * Identifies a Product from any scanned QR payload:
     * 1. Registered cylinder QR ID in `cylinder_qr_registry` (e.g., `CAG-0001`).
     * 2. Structured Product Master QR (`PROD:12`, `CAG-PROD-12`, `PRODUCT_ID=12`, JSON `{"productId":12}`).
     * 3. Product name / short code match (e.g., `Oxygen`, `LPG 22 KG`, `CO2 20 KG`, `Argon`, `MCG 22 KG`).
     */
    suspend fun resolveProductFromQr(
        rawQrInput: String,
        vehicleId: Long?
    ): Pair<StaffQrScannedProductInfo?, String?> {
        val clean = rawQrInput.trim()
        if (clean.isEmpty()) return null to "Empty QR code scanned."

        val allProducts = productDao.getAllProductsOnce().filter { it.isActive }
        if (allProducts.isEmpty()) return null to "No active products configured in Product Master."

        val normalizedUpper = clean.uppercase()
        var matchedCylinderQrId: String? = null

        // 1. Registered Cylinder QR lookup
        val registeredCylinder = qrCylinderDao.getByQrCodeId(normalizedUpper)
            ?: qrCylinderDao.getByQrCodeId(clean)
        var product = registeredCylinder?.let { cyl ->
            matchedCylinderQrId = cyl.qrCodeId
            allProducts.firstOrNull { it.id == cyl.productId }
        }

        // 2. Direct Product ID QR format (PROD:12, CAG-PROD-12, PRODUCT_ID=12, JSON)
        if (product == null) {
            val idMatch = Regex("""(?:PROD(?::|-|_|/|=)|PRODUCT[_\-]?ID(?::|=)|"productId"\s*:\s*)(\d+)""", RegexOption.IGNORE_CASE)
                .find(clean)
            val parsedId = idMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (parsedId != null) {
                product = allProducts.firstOrNull { it.id == parsedId }
            }
        }

        // 3. Exact or normalized product name / SKU match (supports LPG 11/22/44 KG, Oxygen, Argon, CO2, MCG, 48 CFT)
        if (product == null) {
            val stripped = clean
                .removePrefix("SKU:")
                .removePrefix("sku:")
                .removePrefix("CAG:")
                .removePrefix("cag:")
                .trim()
            val strippedNorm = stripped.lowercase().replace(Regex("[^a-z0-9]"), "")
            product = allProducts.firstOrNull { it.name.equals(stripped, ignoreCase = true) }
                ?: allProducts.firstOrNull {
                    it.name.lowercase().replace(Regex("[^a-z0-9]"), "") == strippedNorm
                }
                ?: allProducts.firstOrNull { p ->
                    val pNorm = p.name.lowercase().replace(Regex("[^a-z0-9]"), "")
                    strippedNorm.length >= 3 && (pNorm.contains(strippedNorm) || strippedNorm.contains(pNorm))
                }
        }

        if (product == null) {
            return null to "Unrecognized product QR: '$clean'. Link this QR or scan a valid C&A GAS product QR."
        }

        val openings = openingDao.getAllOpeningsOnce()
        val txs = txDao.getAllTransactionsOnce()
        val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(product.id, openings, txs)
        val (vehFull, vehEmpty) = if (vehicleId != null) {
            StockCalculator.currentVehicleBalance(vehicleId, product.id, openings, txs)
        } else {
            0 to 0
        }
        val catName = product.categoryId?.let { categoryDao.getById(it)?.name }
            ?: product.category.displayName

        return StaffQrScannedProductInfo(
            rawQrCode = clean,
            productId = product.id,
            productName = product.name,
            categoryName = catName,
            productCategory = product.category,
            vehicleFullStock = vehFull,
            vehicleEmptyStock = vehEmpty,
            storeFullStock = storeFull,
            storeEmptyStock = storeEmpty,
            matchedCylinderQrId = matchedCylinderQrId
        ) to null
    }

    /**
     * Atomically validates and saves a multi-product Staff Smart QR Batch Entry inside a single
     * Room transaction (`db.withTransaction`).
     *
     * Guarantees:
     * - Backend RBAC verification (role + STAFF_QR_SCANNER + specific operation permission).
     * - Idempotent duplicate prevention via unique `batchKey`.
     * - Atomic all-or-nothing stock updates (zero partial corruption on validation failure).
     * - Records logged-in Staff ID, timestamp, and Audit Log entry.
     * - Queues batch with `syncStatus = PENDING` for automatic cloud sync when online.
     */
    suspend fun commitStaffQrBatch(
        businessDate: String,
        operationType: StaffQrOperationType,
        items: List<StaffQrBatchDraftItem>,
        actor: UserAccountEntity?,
        assignedVehicleId: Long?,
        targetVehicleId: Long? = null,
        customerName: String = "",
        customerPhone: String = "",
        lpgReturnCompany: String = "",
        notes: String = "",
        batchKey: String = "QRB-${actor?.id ?: 0}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase()}"
    ): OperationResult {
        // 1. Strict Backend RBAC Check
        if (actor == null || !actor.isActive) {
            recordUnauthorized(actor, operationType.label, "Inactive or unauthenticated actor.")
            return OperationResult.ValidationError("Authentication required to save QR batch entry.")
        }
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            recordUnauthorized(actor, operationType.label, "Owner / Read-Only / Guest accounts cannot create QR batch entries.")
            return OperationResult.ValidationError("Access Denied: Owner View is strictly read-only and cannot save batch entries.")
        }
        if (actor.role == UserRole.STAFF) {
            val perms = getStaffPermissions(actor.id)
            if (StaffFeaturePermission.STAFF_QR_SCANNER !in perms) {
                recordUnauthorized(actor, operationType.label, "Staff QR Scanner is disabled by Admin for ${actor.displayName}.")
                return OperationResult.ValidationError("Access Denied: Staff QR Scanner is disabled by Admin.")
            }
            if (operationType.requiredPermission !in perms) {
                recordUnauthorized(actor, operationType.label, "Operation '${operationType.label}' is not authorized by Admin.")
                return OperationResult.ValidationError("Access Denied: '${operationType.label}' is not authorized by Admin.")
            }
        } else if (actor.role != UserRole.ADMIN) {
            recordUnauthorized(actor, operationType.label, "Role ${actor.role.name} is not permitted for Staff QR batch writes.")
            return OperationResult.ValidationError("Access Denied: Your role cannot execute Staff QR batch writes.")
        }

        // 2. Basic payload validation
        if (items.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one product before saving the batch.")
        }
        if (items.any { it.quantity <= 0 }) {
            return OperationResult.ValidationError("All product quantities must be greater than 0.")
        }
        val cleanBatchKey = batchKey.trim().ifEmpty {
            "QRB-${actor.id}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase()}"
        }
        if (batchDao.getByBatchKey(cleanBatchKey) != null) {
            return OperationResult.ValidationError("Duplicate batch prevented ($cleanBatchKey already saved).")
        }

        val cleanCustomer = customerName.trim().take(120)
        val cleanPhone = customerPhone.trim().take(32)
        if (operationType.requiresCustomer && cleanCustomer.isEmpty()) {
            return OperationResult.ValidationError("Enter Customer Name for ${operationType.label}.")
        }
        val effectiveLpgCompany = if (operationType == StaffQrOperationType.LPG_EXCHANGE) {
            lpgReturnCompany.trim().ifEmpty { "Arab Gas" }
        } else {
            lpgReturnCompany.trim()
        }

        val effectiveVehicleId = if (operationType.isStoreScope) {
            if (operationType == StaffQrOperationType.STORE_TRANSFER) assignedVehicleId else null
        } else {
            assignedVehicleId
        }
        val sourceVehicle = effectiveVehicleId?.let { vehicleDao.getVehicleById(it) }
        if (!operationType.isStoreScope && sourceVehicle == null) {
            return OperationResult.ValidationError("Assigned vehicle is required for ${operationType.label}.")
        }
        if (operationType == StaffQrOperationType.STORE_TRANSFER && sourceVehicle == null) {
            return OperationResult.ValidationError("Select a destination vehicle for Store Transfer.")
        }
        val targetVehicle = if (operationType.requiresTargetVehicle) {
            targetVehicleId?.let { vehicleDao.getVehicleById(it) }
        } else {
            null
        }
        if (operationType.requiresTargetVehicle) {
            if (targetVehicle == null || sourceVehicle == null || targetVehicle.id == sourceVehicle.id) {
                return OperationResult.ValidationError("Select a different target vehicle for Vehicle Transfer.")
            }
        }

        val cleanNotes = notes.trim().take(200)
        val batchNoteTag = buildString {
            append("[QR Batch $cleanBatchKey]")
            if (cleanNotes.isNotEmpty()) append(" $cleanNotes")
        }.take(280)

        // 3. Atomic all-or-nothing Room transaction
        return try {
            val savedSummary = db.withTransaction {
                // Re-check idempotency inside transaction lock
                if (batchDao.getByBatchKey(cleanBatchKey) != null) {
                    throw IllegalStateException("Duplicate batch prevented ($cleanBatchKey already saved).")
                }

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val existingTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR).toMutableList()
                val nowMs = System.currentTimeMillis()
                val discrepancies = mutableMapOf<Long, Int>()
                val discrepancyParts = mutableListOf<String>()

                for (item in items) {
                    val product = productDao.getProductById(item.productId)
                        ?: throw IllegalArgumentException("Product #${item.productId} (${item.productName}) no longer exists.")
                    val qty = item.quantity

                    val (curStoreFull, curStoreEmpty) = StockCalculator.currentStoreBalance(product.id, openings, existingTxs)
                    val (curVehFull, curVehEmpty) = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, product.id, openings, existingTxs)
                    } else {
                        0 to 0
                    }

                    suspend fun appendTx(
                        txType: TransactionType,
                        vehId: Long?,
                        vehName: String?,
                        txQty: Int,
                        purchaseCo: String = "",
                        cust: String = cleanCustomer,
                        txNotes: String = batchNoteTag
                    ) {
                        val entity = StockTransactionEntity(
                            businessDate = businessDate,
                            timestamp = nowMs,
                            type = txType,
                            productId = product.id,
                            vehicleId = vehId,
                            vehicleName = vehName,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            quantity = txQty,
                            purchaseCompanyName = purchaseCo,
                            customerName = cust,
                            notes = txNotes,
                            remoteId = null,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                        val insertedId = txDao.insert(entity)
                        existingTxs.add(entity.copy(id = insertedId))
                    }

                    when (operationType) {
                        StaffQrOperationType.STOCK_IN -> {
                            appendTx(
                                txType = TransactionType.STORE_PURCHASE_FULL,
                                vehId = null,
                                vehName = null,
                                txQty = qty,
                                purchaseCo = cleanCustomer.ifEmpty { "Smart QR Stock In" },
                                cust = ""
                            )
                        }

                        StaffQrOperationType.STORE_TRANSFER,
                        StaffQrOperationType.VEHICLE_LOADING -> {
                            if (curStoreFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Store Full stock for ${product.name} (Available: $curStoreFull, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_FULL_RECEIVED,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                cust = ""
                            )
                        }

                        StaffQrOperationType.VEHICLE_UNLOADING,
                        StaffQrOperationType.FULL_RETURN_TO_STORE -> {
                            if (curVehFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Full stock for ${product.name} (Available: $curVehFull, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                cust = ""
                            )
                        }

                        StaffQrOperationType.EMPTY_RETURN -> {
                            if (curVehEmpty < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Empty stock for ${product.name} (Available: $curVehEmpty, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                cust = ""
                            )
                        }

                        StaffQrOperationType.STOCK_OUT,
                        StaffQrOperationType.CUSTOMER_DELIVERY -> {
                            if (curVehFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Full stock for ${product.name} (Available: $curVehFull, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_CUSTOMER_SALE,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty
                            )
                        }

                        StaffQrOperationType.CUSTOMER_EXCHANGE -> {
                            if (curVehFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Full stock for ${product.name} (Available: $curVehFull, Requested: $qty)."
                                )
                            }
                            // Tracks Full OUT and Empty IN separately
                            appendTx(
                                txType = TransactionType.VEHICLE_CUSTOMER_SALE,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                txNotes = "$batchNoteTag • Customer Exchange Full OUT"
                            )
                            appendTx(
                                txType = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                                vehId = sourceVehicle.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                txNotes = "$batchNoteTag • Customer Exchange Empty IN"
                            )
                        }

                        StaffQrOperationType.LPG_EXCHANGE -> {
                            if (curVehFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Full stock for ${product.name} (Available: $curVehFull, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_CUSTOMER_SALE,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                txNotes = "$batchNoteTag • LPG Exchange ($effectiveLpgCompany) Full OUT"
                            )
                            appendTx(
                                txType = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                                vehId = sourceVehicle.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                txNotes = "$batchNoteTag • LPG Exchange ($effectiveLpgCompany) Empty IN"
                            )
                            val itemJson = "[{\"productId\":${product.id},\"productName\":\"${product.name}\",\"quantity\":$qty}]"
                            diffGasDao.insert(
                                DifferentGasReturnEntity(
                                    submissionKey = "dgr_${cleanBatchKey}_${product.id}",
                                    businessDate = businessDate,
                                    timestamp = nowMs,
                                    customerName = cleanCustomer,
                                    customerPhone = cleanPhone,
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    vehicleId = sourceVehicle.id,
                                    vehicleName = sourceVehicle.name,
                                    deliveredSummary = "${product.name} × $qty",
                                    returnedSummary = "${product.name} ($effectiveLpgCompany) × $qty",
                                    deliveredItemsJson = itemJson,
                                    returnedItemsJson = itemJson,
                                    totalDeliveredQty = qty,
                                    totalReturnedQty = qty,
                                    notes = batchNoteTag,
                                    updatedAtMs = nowMs,
                                    returnedEmptyCompany = effectiveLpgCompany
                                )
                            )
                        }

                        StaffQrOperationType.INDUSTRIAL_GAS_EXCHANGE -> {
                            if (curVehFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Full stock for ${product.name} (Available: $curVehFull, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_CUSTOMER_SALE,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                txNotes = "$batchNoteTag • Industrial Gas Exchange Full OUT"
                            )
                            appendTx(
                                txType = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                                vehId = sourceVehicle.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                txNotes = "$batchNoteTag • Industrial Gas Exchange Empty IN"
                            )
                            val itemJson = "[{\"productId\":${product.id},\"productName\":\"${product.name}\",\"quantity\":$qty}]"
                            diffGasDao.insert(
                                DifferentGasReturnEntity(
                                    submissionKey = "dgr_${cleanBatchKey}_${product.id}",
                                    businessDate = businessDate,
                                    timestamp = nowMs,
                                    customerName = cleanCustomer,
                                    customerPhone = cleanPhone,
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    vehicleId = sourceVehicle.id,
                                    vehicleName = sourceVehicle.name,
                                    deliveredSummary = "${product.name} × $qty",
                                    returnedSummary = "${product.name} (Industrial Empty) × $qty",
                                    deliveredItemsJson = itemJson,
                                    returnedItemsJson = itemJson,
                                    totalDeliveredQty = qty,
                                    totalReturnedQty = qty,
                                    notes = batchNoteTag,
                                    updatedAtMs = nowMs,
                                    returnedEmptyCompany = "Industrial Gas"
                                )
                            )
                        }

                        StaffQrOperationType.VEHICLE_TRANSFER -> {
                            if (curVehFull < qty) {
                                throw IllegalArgumentException(
                                    "Insufficient Vehicle Full stock for ${product.name} (Available: $curVehFull, Requested: $qty)."
                                )
                            }
                            appendTx(
                                txType = TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                                vehId = sourceVehicle!!.id,
                                vehName = sourceVehicle.name,
                                txQty = qty,
                                cust = "",
                                txNotes = "$batchNoteTag • Transfer → ${targetVehicle!!.name}"
                            )
                            appendTx(
                                txType = TransactionType.VEHICLE_TRANSFER_FULL_IN,
                                vehId = targetVehicle.id,
                                vehName = targetVehicle.name,
                                txQty = qty,
                                cust = "",
                                txNotes = "$batchNoteTag • Transfer ← ${sourceVehicle.name}"
                            )
                        }

                        StaffQrOperationType.STOCK_VERIFICATION -> {
                            // Physical count verification against system Vehicle Full stock (zero mutation, logs discrepancies for Admin)
                            val expected = curVehFull
                            val diff = qty - expected
                            discrepancies[product.id] = diff
                            if (diff != 0) {
                                val sign = if (diff > 0) "+$diff" else "$diff"
                                discrepancyParts.add("${product.name}: Count $qty vs System $expected ($sign)")
                            }
                        }
                    }
                }

                val summary = StaffQrBatchGrouper.buildReadableSummary(items)
                val itemsJson = StaffQrBatchGrouper.encodeItemsJson(items, discrepancies)
                val discSummary = discrepancyParts.joinToString(" | ")
                val entry = StaffQrBatchEntryEntity(
                    batchKey = cleanBatchKey,
                    businessDate = businessDate,
                    timestampMs = nowMs,
                    operationType = operationType.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    vehicleId = sourceVehicle?.id,
                    vehicleName = sourceVehicle?.name ?: "MAIN STORE",
                    targetVehicleId = targetVehicle?.id,
                    targetVehicleName = targetVehicle?.name ?: "",
                    customerName = cleanCustomer,
                    customerPhone = cleanPhone,
                    lpgReturnCompany = effectiveLpgCompany,
                    totalProducts = StaffQrBatchGrouper.totalProducts(items),
                    totalQuantity = StaffQrBatchGrouper.totalQuantity(items),
                    itemsSummary = summary,
                    itemsJson = itemsJson,
                    discrepancySummary = discSummary,
                    hasDiscrepancy = discrepancyParts.isNotEmpty(),
                    notes = cleanNotes,
                    syncStatus = StaffQrBatchSyncStatus.PENDING.name,
                    syncError = "",
                    remoteId = null
                )
                batchDao.insert(entry)

                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = if (discrepancyParts.isNotEmpty()) "STAFF_QR_STOCK_DISCREPANCY" else "STAFF_QR_BATCH_SAVED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = "Staff Smart QR",
                        details = "${operationType.label} [$cleanBatchKey] • ${entry.totalProducts} products, ${entry.totalQuantity} qty: $summary" +
                            if (discSummary.isNotEmpty()) " • Discrepancy: $discSummary" else "",
                        isAlert = discrepancyParts.isNotEmpty(),
                        timestampMs = nowMs
                    )
                )

                // Notify Admin immediately when Staff loads Store Full cylinders or submits Empty Return
                if (operationType == StaffQrOperationType.VEHICLE_LOADING ||
                    operationType == StaffQrOperationType.STORE_TRANSFER ||
                    operationType == StaffQrOperationType.EMPTY_RETURN ||
                    operationType == StaffQrOperationType.CUSTOMER_EXCHANGE ||
                    operationType == StaffQrOperationType.LPG_EXCHANGE ||
                    operationType == StaffQrOperationType.INDUSTRIAL_GAS_EXCHANGE
                ) {
                    val notifTitle = when (operationType) {
                        StaffQrOperationType.VEHICLE_LOADING,
                        StaffQrOperationType.STORE_TRANSFER -> "Staff Store Loading • ${sourceVehicle?.name ?: "Vehicle"}"
                        StaffQrOperationType.EMPTY_RETURN -> "Staff Empty Return • ${sourceVehicle?.name ?: "Vehicle"}"
                        else -> "Staff QR ${operationType.label} • ${sourceVehicle?.name ?: "Vehicle"}"
                    }
                    db.appNotificationDao().upsert(
                        com.example.data.local.AppNotificationEntity(
                            remoteId = "notif_staff_qr_$cleanBatchKey",
                            targetScope = com.example.data.model.NotificationTargetScope.ADMIN_OWNER.name,
                            targetStaffId = 0L,
                            category = com.example.data.model.NotificationCategory.TRANSFER_EXTRA.name,
                            title = notifTitle,
                            message = "${actor.displayName} recorded ${entry.totalQuantity} cylinder(s): $summary",
                            isUrgent = false,
                            isRead = false,
                            createdAtMs = nowMs
                        )
                    )
                }

                "Saved ${operationType.label} batch (${entry.totalProducts} products, ${entry.totalQuantity} total qty): $summary"
            }
            OperationResult.Success(savedSummary)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save QR batch entry.")
        }
    }

    private suspend fun recordUnauthorized(
        actor: UserAccountEntity?,
        operationLabel: String,
        reason: String
    ) {
        auditDao.insert(
            SecurityAuditLogEntity(
                eventType = "UNAUTHORIZED_ACCESS_ATTEMPT",
                role = actor?.role?.name ?: "UNAUTHENTICATED",
                actorName = actor?.let { "${it.displayName} (ID:${it.id})" } ?: "Unknown",
                deviceLabel = "Staff Smart QR",
                details = "Blocked '$operationLabel': $reason",
                isAlert = true,
                timestampMs = System.currentTimeMillis()
            )
        )
    }
}
