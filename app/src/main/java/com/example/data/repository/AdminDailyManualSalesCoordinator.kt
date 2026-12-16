package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.CloudSyncRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Single product quantity row submitted in legacy Daily Manual Sales Entry calls.
 */
data class DailyManualSaleLineInput(
    val productId: Long,
    val quantity: Int
)

/**
 * Structured category/brand/gas-type entry row used for both:
 * - Staff-Wise Daily Full Cylinder Sales Entry
 * - Staff-Wise One-Time Empty Cylinder Return Entry
 */
data class DailyManualCatalogLineInput(
    val category: DailyManualGasCategory,
    val brand: String = "",
    val gasType: String,
    val quantity: Int,
    val explicitProductId: Long? = null
)

/**
 * Multi-product row capturing both Full cylinders delivered and Empty cylinders returned
 * for a single product inside one staff transaction.
 * Pending Empty is automatically calculated as (fullDeliveredQty - emptyReturnedQty).coerceAtLeast(0).
 */
data class DailyManualDeliveryReturnLineInput(
    val category: DailyManualGasCategory,
    val gasType: String,
    val fullDeliveredQty: Int = 0,
    val emptyReturnedQty: Int = 0
) {
    val pendingEmptyQty: Int
        get() = (fullDeliveredQty - emptyReturnedQty).coerceAtLeast(0)
}

/**
 * Dynamic category/product line for Admin-Only Night Sales Report & Vehicle Closing:
 * - [fullSoldQty]: Customer full cylinder sales -> deducts Staff Vehicle Full Stock ONLY (never Main Store again).
 * - [emptyCollectedQty]: Empty cylinders collected from customers -> increases Staff Vehicle Empty Stock.
 * - [emptyReturnedToStoreQty]: Empty cylinders physically received by Admin from Staff -> decreases Vehicle Empty
 *   & Staff Pending Empty Balance and increases Main Store Empty Stock atomically.
 * - [brand]: Optional brand identifier (e.g. "Arab Gas" / "Emirates Gas" for LPG) kept strictly separate.
 */
data class NightSalesClosingLineInput(
    val productId: Long,
    val brand: String = "",
    val fullSoldQty: Int = 0,
    val emptyCollectedQty: Int = 0,
    val emptyReturnedToStoreQty: Int = 0
)

/**
 * Outcome for consolidated Daily Manual Sales Entry & One-Time Return operations.
 */
sealed class DailyManualSalesResult {
    data class Success(
        val message: String,
        val affectedTransactions: List<StockTransactionEntity> = emptyList(),
        val affectedEntries: List<DailyManualStaffEntryEntity> = emptyList()
    ) : DailyManualSalesResult()

    data class PermissionDenied(val message: String) : DailyManualSalesResult()

    data class InsufficientStock(
        val title: String,
        val message: String
    ) : DailyManualSalesResult()

    data class DuplicateBlocked(
        val message: String,
        val existingSubmissionId: Long? = null
    ) : DailyManualSalesResult()

    data class ValidationError(val message: String) : DailyManualSalesResult()
}

/**
 * Consolidated coordinator for C&A GAS Daily Manual Sales Entry:
 * - Staff-Wise Daily Full Cylinder Sales Entry (create / edit / delete)
 * - Staff-Wise One-Time Empty Cylinder Return Entry (strictly 1 submission per staff per date + Admin edit + audit history)
 * - Category/Gas/Brand support across LPG (Arab Gas / Emirates Gas, 11/22/44 KG),
 *   Industrial Gas (Oxygen, Acetylene, Argon, Argon Mix, CO2 20 KG, CO2 30 KG, Nitrogen, 48 CFT Small),
 *   and MCG (22 KG, 44 KG)
 * - Strict RBAC: Admin = Create/View/Edit/Delete; Owner & Supervisor = View-only; Staff/Guest = Denied.
 */
class AdminDailyManualSalesCoordinator(
    private val db: ConcordDatabase,
    private val cloudSync: CloudSyncRepository? = null
) {
    private val dailyDao = db.dailyManualSalesDao()
    private val txDao = db.transactionDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val openingDao = db.openingStockDao()
    private val userDao = db.userDao()
    private val vehicleDao = db.vehicleDao()

    private val isoDateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun observeAllStaffEntries(): Flow<List<DailyManualStaffEntryEntity>> = dailyDao.observeAllEntries()
    fun observeAllReturnSubmissions(): Flow<List<DailyManualReturnSubmissionEntity>> = dailyDao.observeAllReturnSubmissions()
    fun observeAuditLogs(): Flow<List<DailyManualEntryAuditLogEntity>> = dailyDao.observeAuditLogs()

    private suspend fun requireActiveAdmin(
        actor: UserAccountEntity?,
        attemptedAction: String,
        businessDate: String,
        staffId: Long? = null,
        staffName: String = ""
    ): DailyManualSalesResult.PermissionDenied? {
        if (actor == null) {
            return DailyManualSalesResult.PermissionDenied(
                "Authentication required. Only Admin can manage Daily Manual Sales Entry."
            )
        }
        if (!actor.isActive) {
            return DailyManualSalesResult.PermissionDenied(
                "Account '${actor.displayName}' is inactive and cannot perform Daily Manual Sales Entry."
            )
        }
        if (actor.role != UserRole.ADMIN) {
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = "ACCESS_SECURITY",
                    actionType = "UNAUTHORIZED_ATTEMPT_BLOCKED",
                    businessDate = businessDate.ifBlank { "N/A" },
                    staffId = staffId,
                    staffName = staffName,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    actorRole = actor.role.name,
                    previousValuesSummary = "",
                    updatedValuesSummary = attemptedAction,
                    reason = "Blocked ${actor.role.displayLabel} write attempt on Admin-only action"
                )
            )
            return DailyManualSalesResult.PermissionDenied(
                "Access Denied: ${actor.role.displayLabel} cannot create, edit, or delete Daily Manual Sales entries."
            )
        }
        return null
    }

    // =========================================================================
    // A0. MULTI-PRODUCT DELIVERY + EMPTY RETURN & PENDING EMPTY SETTLEMENT
    // =========================================================================

    /**
     * Atomically records a single staff transaction containing one or more products with
     * Full cylinders delivered and/or Empty cylinders returned.
     * Any shortfall (Full Delivered > Empty Returned) automatically accumulates into the
     * staff-wise and product-wise Pending Empty balance.
     */
    suspend fun saveStaffDeliveryAndReturnAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualDeliveryReturnLineInput>,
        remarks: String = "",
        idempotencyKey: String? = null
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "SAVE_DELIVERY_AND_RETURN", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        val activeLines = lines
            .map { line ->
                line.copy(gasType = DailyManualCatalog.normalizeGasType(line.category, line.gasType))
            }
            .filter { it.fullDeliveredQty != 0 || it.emptyReturnedQty != 0 }

        if (activeLines.isEmpty()) {
            return DailyManualSalesResult.ValidationError(
                "Enter Full Delivered or Empty Returned quantity for at least one product."
            )
        }
        for (line in activeLines) {
            if (line.gasType.isBlank()) {
                return DailyManualSalesResult.ValidationError("Every product row must specify a gas product.")
            }
            if (line.fullDeliveredQty < 0 || line.emptyReturnedQty < 0) {
                return DailyManualSalesResult.ValidationError("Quantities cannot be negative.")
            }
            if (line.fullDeliveredQty > MAX_DAILY_QUANTITY || line.emptyReturnedQty > MAX_DAILY_QUANTITY) {
                return DailyManualSalesResult.ValidationError(
                    "Each quantity must be between 0 and $MAX_DAILY_QUANTITY."
                )
            }
        }

        val mergedLines = activeLines
            .groupBy { it.category to it.gasType.lowercase() }
            .values
            .map { grouped ->
                val first = grouped.first()
                DailyManualDeliveryReturnLineInput(
                    category = first.category,
                    gasType = first.gasType,
                    fullDeliveredQty = grouped.sumOf { it.fullDeliveredQty },
                    emptyReturnedQty = grouped.sumOf { it.emptyReturnedQty }
                )
            }

        val cleanRemarks = remarks.trim().take(300)
        val sanitizedKey = sanitizeKey(idempotencyKey)
        val groupKey = sanitizedKey?.let { "GRP_DMS_$it" } ?: "GRP_DMS_${UUID.randomUUID()}"
        val insertedTxs = mutableListOf<StockTransactionEntity>()
        val insertedEntries = mutableListOf<DailyManualStaffEntryEntity>()

        val localResult = db.withTransaction {
            if (sanitizedKey != null && dailyDao.getEntriesByGroupKey(groupKey).isNotEmpty()) {
                return@withTransaction DailyManualSalesResult.DuplicateBlocked(
                    message = "Duplicate delivery/return submission blocked (already recorded)."
                )
            }
            val staff = userDao.getUserById(staffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")
            if (!staff.isActive) {
                return@withTransaction DailyManualSalesResult.ValidationError("Staff '${staff.displayName}' is inactive.")
            }

            val allProducts = productDao.getAllProductsOnce()
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val productsById = allProducts.associateBy { it.id }

            data class ResolvedDeliveryLine(
                val input: DailyManualDeliveryReturnLineInput,
                val product: ProductEntity?,
                val displayName: String
            )

            val resolved = mutableListOf<ResolvedDeliveryLine>()
            val requiredFullStockByProductId = linkedMapOf<Long, Int>()

            for (line in mergedLines) {
                val product = DailyManualCatalog.resolveMatchingProduct(
                    products = allProducts,
                    category = line.category,
                    brand = "",
                    gasType = line.gasType
                )
                val displayName = DailyManualCatalog.displayNameFor(line.category, "", line.gasType)
                if (product != null && line.fullDeliveredQty > 0) {
                    requiredFullStockByProductId[product.id] =
                        (requiredFullStockByProductId[product.id] ?: 0) + line.fullDeliveredQty
                }
                resolved += ResolvedDeliveryLine(line, product, displayName)
            }

            for ((productId, reqQty) in requiredFullStockByProductId) {
                val prod = productsById[productId]
                val (liveStoreFull, _) = StockCalculator.currentStoreBalance(productId, openings, allTxs)
                if (liveStoreFull < reqQty) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Cannot deliver $reqQty × ${prod?.name ?: "Product #$productId"}.\nAvailable Store Full stock: $liveStoreFull."
                    )
                }
            }

            val now = System.currentTimeMillis()
            var offset = 0L
            for (item in resolved) {
                val line = item.input
                if (line.fullDeliveredQty > 0) {
                    val linkedFullTxId: Long? = if (item.product != null) {
                        val tx = StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = now + offset,
                            type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                            productId = item.product.id,
                            vehicleId = null,
                            vehicleName = null,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.fullDeliveredQty,
                            purchaseCompanyName = "",
                            customerName = "$DAILY_MANUAL_SALES_LABEL (${staff.displayName})",
                            notes = cleanRemarks,
                            remoteId = "$REMOTE_ID_PREFIX${UUID.randomUUID()}"
                        )
                        val txId = txDao.insert(tx)
                        insertedTxs += tx.copy(id = txId)
                        txId
                    } else null

                    val fullEntry = DailyManualStaffEntryEntity(
                        entryKey = "DME_${UUID.randomUUID()}",
                        submissionGroupKey = groupKey,
                        entryKind = DailyManualEntryKind.FULL_SALE.name,
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        category = line.category.name,
                        brand = "",
                        gasType = line.gasType,
                        productId = item.product?.id,
                        productName = item.displayName,
                        quantity = line.fullDeliveredQty,
                        remarks = cleanRemarks,
                        linkedTransactionId = linkedFullTxId,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        createdAtMs = now + offset,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now + offset
                    )
                    val entryId = dailyDao.insertEntry(fullEntry)
                    insertedEntries += fullEntry.copy(id = entryId)
                    offset++
                }

                if (line.emptyReturnedQty > 0) {
                    val linkedEmptyTxId: Long? = if (item.product != null) {
                        val tx = StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = now + offset,
                            type = TransactionType.STORE_EMPTY_INWARD,
                            productId = item.product.id,
                            vehicleId = null,
                            vehicleName = null,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.emptyReturnedQty,
                            purchaseCompanyName = "",
                            customerName = "$DAILY_MANUAL_RETURN_LABEL (${staff.displayName})",
                            notes = cleanRemarks,
                            remoteId = "$RETURN_REMOTE_ID_PREFIX${UUID.randomUUID()}"
                        )
                        val txId = txDao.insert(tx)
                        insertedTxs += tx.copy(id = txId)
                        txId
                    } else null

                    val emptyEntry = DailyManualStaffEntryEntity(
                        entryKey = "DME_${UUID.randomUUID()}",
                        submissionGroupKey = groupKey,
                        entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        category = line.category.name,
                        brand = "",
                        gasType = line.gasType,
                        productId = item.product?.id,
                        productName = item.displayName,
                        quantity = line.emptyReturnedQty,
                        remarks = cleanRemarks,
                        linkedTransactionId = linkedEmptyTxId,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        createdAtMs = now + offset,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now + offset
                    )
                    val entryId = dailyDao.insertEntry(emptyEntry)
                    insertedEntries += emptyEntry.copy(id = entryId)
                    offset++
                }
            }

            val totalFull = resolved.sumOf { it.input.fullDeliveredQty }
            val totalEmpty = resolved.sumOf { it.input.emptyReturnedQty }
            val totalPendingAdded = resolved.sumOf { it.input.pendingEmptyQty }
            val summaryText = resolved.joinToString(", ") { item ->
                "${item.displayName}: Full ${item.input.fullDeliveredQty} / Empty ${item.input.emptyReturnedQty} (Pending ${item.input.pendingEmptyQty})"
            }
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.FULL_SALE.name,
                    actionType = "DELIVERY_RETURN_SAVED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "",
                    updatedValuesSummary = summaryText,
                    reason = cleanRemarks,
                    timestampMs = now
                )
            )

            DailyManualSalesResult.Success(
                message = "Saved for ${staff.displayName} ($cleanDate): Full $totalFull • Empty $totalEmpty • Pending +$totalPendingAdded.",
                affectedTransactions = insertedTxs.toList(),
                affectedEntries = insertedEntries.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            insertedTxs.forEach { entity -> runCatching { sync.pushTransaction(entity) } }
        }
        return localResult
    }

    /**
     * Records returned empty cylinders against an existing staff-wise and product-wise
     * Pending Empty balance. Reduces the matching pending balance and preserves a permanent
     * settlement record and audit log entry.
     */
    suspend fun settlePendingEmptyAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        category: DailyManualGasCategory,
        gasType: String,
        settleQuantity: Int,
        remarks: String = ""
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "SETTLE_PENDING_EMPTY", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid settlement date (YYYY-MM-DD).")
        }
        val normalizedGas = DailyManualCatalog.normalizeGasType(category, gasType)
        if (normalizedGas.isBlank()) {
            return DailyManualSalesResult.ValidationError("Please specify a valid gas product.")
        }
        if (settleQuantity <= 0 || settleQuantity > MAX_DAILY_QUANTITY) {
            return DailyManualSalesResult.ValidationError(
                "Returned empty quantity must be between 1 and $MAX_DAILY_QUANTITY."
            )
        }

        val cleanRemarks = remarks.trim().take(300)
        var insertedTx: StockTransactionEntity? = null

        val localResult = db.withTransaction {
            val staff = userDao.getUserById(staffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")

            val allProducts = productDao.getAllProductsOnce()
            val allEntries = dailyDao.getAllEntriesOnce()
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            val currentPending = com.example.data.model.DailyManualSalesReportEngine.computePendingForStaffProduct(
                staffId = staff.id,
                category = category,
                gasType = normalizedGas,
                staffEntries = allEntries,
                allTransactions = allTxs,
                products = allProducts
            )
            if (currentPending <= 0) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "No pending empty balance remains for ${staff.displayName} • $normalizedGas."
                )
            }
            if (settleQuantity > currentPending) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "Cannot record $settleQuantity returned empties; pending balance for ${staff.displayName} • $normalizedGas is only $currentPending."
                )
            }

            val product = DailyManualCatalog.resolveMatchingProduct(
                products = allProducts,
                category = category,
                brand = "",
                gasType = normalizedGas
            )
            val displayName = DailyManualCatalog.displayNameFor(category, "", normalizedGas)
            val now = System.currentTimeMillis()
            val groupKey = "GRP_SET_${UUID.randomUUID()}"
            val assignedVehicle = vehicleDao.getAllVehiclesOnce().firstOrNull {
                it.staffUserId == staff.id && it.isActive
            }
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            val linkedTxId: Long? = if (product != null) {
                val useVehicleEmptyTransfer = if (assignedVehicle != null) {
                    val (_, liveVehEmpty) = StockCalculator.currentVehicleBalance(
                        vehicleId = assignedVehicle.id,
                        productId = product.id,
                        openings = openings,
                        transactions = allTxs
                    )
                    liveVehEmpty >= settleQuantity
                } else {
                    false
                }
                val tx = StockTransactionEntity(
                    businessDate = cleanDate,
                    timestamp = now,
                    type = if (useVehicleEmptyTransfer) {
                        TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                    } else {
                        TransactionType.STORE_EMPTY_INWARD
                    },
                    productId = product.id,
                    vehicleId = if (useVehicleEmptyTransfer) assignedVehicle?.id else null,
                    vehicleName = if (useVehicleEmptyTransfer) assignedVehicle?.name else null,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    quantity = settleQuantity,
                    purchaseCompanyName = "",
                    customerName = "$DAILY_MANUAL_SETTLEMENT_LABEL (${staff.displayName})",
                    notes = cleanRemarks.ifBlank { "Pending empty settled" },
                    remoteId = "$SETTLEMENT_REMOTE_ID_PREFIX${UUID.randomUUID()}"
                )
                val txId = txDao.insert(tx)
                insertedTx = tx.copy(id = txId)
                txId
            } else null

            val settlementEntry = DailyManualStaffEntryEntity(
                entryKey = "DME_${UUID.randomUUID()}",
                submissionGroupKey = groupKey,
                entryKind = DailyManualEntryKind.PENDING_SETTLEMENT.name,
                businessDate = cleanDate,
                staffId = staff.id,
                staffName = staff.displayName,
                category = category.name,
                brand = "",
                gasType = normalizedGas,
                productId = product?.id,
                productName = displayName,
                quantity = settleQuantity,
                remarks = cleanRemarks,
                linkedTransactionId = linkedTxId,
                createdByAdminId = admin.id,
                createdByAdminName = admin.displayName,
                createdAtMs = now,
                updatedByAdminId = admin.id,
                updatedByAdminName = admin.displayName,
                updatedAtMs = now
            )
            val entryId = dailyDao.insertEntry(settlementEntry)
            val remainingPending = (currentPending - settleQuantity).coerceAtLeast(0)

            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.PENDING_SETTLEMENT.name,
                    actionType = "PENDING_EMPTY_SETTLED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "$displayName pending: $currentPending",
                    updatedValuesSummary = "Returned $settleQuantity • Remaining pending: $remainingPending",
                    reason = cleanRemarks.ifBlank { "Pending empty return recorded" },
                    timestampMs = now
                )
            )

            DailyManualSalesResult.Success(
                message = "Settled $settleQuantity empty $displayName for ${staff.displayName}. Remaining pending: $remainingPending.",
                affectedTransactions = listOfNotNull(insertedTx),
                affectedEntries = listOf(settlementEntry.copy(id = entryId))
            )
        }

        val sync = cloudSync
        val pushed = insertedTx
        if (localResult is DailyManualSalesResult.Success && pushed != null && sync != null) {
            runCatching { sync.pushTransaction(pushed) }
        }
        return localResult
    }

    // =========================================================================
    // A1. ADMIN-ONLY NIGHT SALES REPORT, MASTER STOCK SYNC & VEHICLE CLOSING
    // =========================================================================

    /**
     * Atomically records Admin-entered Night Sales Report, Customer Empty Collection,
     * Physical Empty Cylinders Returned to Main Store, and optional Daily Vehicle Closing confirmation
     * for a selected Staff and Vehicle across ALL active categories & products (never combining
     * products or LPG brands).
     *
     * Master Stock Synchronization rules strictly enforced:
     * 1. Customer Full Sales (`VEHICLE_CUSTOMER_SALE`): deducts Staff Vehicle Full Stock ONLY
     *    (NEVER deducts Main Store Full Stock again!).
     * 2. Customer Empty Collection (`VEHICLE_EMPTY_FROM_CUSTOMER`): increases Staff Vehicle Empty Stock ONLY.
     * 3. Empty Returned to Main Store (`VEHICLE_EMPTY_RETURN_TO_STORE`): decreases Staff Vehicle Empty Stock,
     *    reduces Staff Pending Empty Balance, and increases Main Store Empty Stock atomically.
     * 4. Prevents negative stock on Vehicle Full and Vehicle Empty across every product.
     * 5. Prevents duplicate submissions via [idempotencyKey] and prevents duplicate daily closing via
     *    closing lock `(businessDate, staffId, vehicleId)`.
     */
    suspend fun saveVehicleNightSalesAndClosingAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<NightSalesClosingLineInput>,
        confirmDailyClosing: Boolean = false,
        remarks: String = "",
        idempotencyKey: String? = null
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "SAVE_VEHICLE_NIGHT_CLOSING", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid closing date (YYYY-MM-DD).")
        }

        val activeLines = lines
            .map { it.copy(brand = it.brand.trim().take(80)) }
            .filter { it.fullSoldQty != 0 || it.emptyCollectedQty != 0 || it.emptyReturnedToStoreQty != 0 }

        if (activeLines.isEmpty() && !confirmDailyClosing) {
            return DailyManualSalesResult.ValidationError(
                "Enter Full Sold, Empty Collected, or Empty Returned to Main Store for at least one product."
            )
        }
        for (line in activeLines) {
            if (line.fullSoldQty < 0 || line.emptyCollectedQty < 0 || line.emptyReturnedToStoreQty < 0) {
                return DailyManualSalesResult.ValidationError("Quantities cannot be negative.")
            }
            if (line.fullSoldQty > MAX_DAILY_QUANTITY ||
                line.emptyCollectedQty > MAX_DAILY_QUANTITY ||
                line.emptyReturnedToStoreQty > MAX_DAILY_QUANTITY
            ) {
                return DailyManualSalesResult.ValidationError(
                    "Each quantity must be between 0 and $MAX_DAILY_QUANTITY."
                )
            }
        }

        // Merge duplicate rows ONLY when BOTH productId AND brand match (never combine LPG brands!)
        val mergedLines = activeLines
            .groupBy { it.productId to it.brand.lowercase() }
            .values
            .map { grouped ->
                val first = grouped.first()
                NightSalesClosingLineInput(
                    productId = first.productId,
                    brand = first.brand,
                    fullSoldQty = grouped.sumOf { it.fullSoldQty },
                    emptyCollectedQty = grouped.sumOf { it.emptyCollectedQty },
                    emptyReturnedToStoreQty = grouped.sumOf { it.emptyReturnedToStoreQty }
                )
            }

        val cleanRemarks = remarks.trim().take(300)
        val sanitizedKey = sanitizeKey(idempotencyKey)
        val groupKey = sanitizedKey?.let { "VNC_$it" } ?: "VNC_${UUID.randomUUID()}"
        val insertedTxs = mutableListOf<StockTransactionEntity>()
        val insertedEntries = mutableListOf<DailyManualStaffEntryEntity>()

        val localResult = db.withTransaction {
            val staff = userDao.getUserById(staffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")
            if (!staff.isActive) {
                return@withTransaction DailyManualSalesResult.ValidationError("Staff '${staff.displayName}' is inactive.")
            }
            val vehicle = vehicleDao.getVehicleById(vehicleId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected vehicle was not found.")
            if (!vehicle.isActive) {
                return@withTransaction DailyManualSalesResult.ValidationError("Vehicle '${vehicle.name}' is inactive.")
            }

            // Idempotency check against duplicate submission key
            if (sanitizedKey != null) {
                val existingGroup = dailyDao.getEntriesByGroupKey(groupKey)
                val existingTx = txDao.getTransactionByRemoteId("${VEHICLE_NIGHT_SALE_PREFIX}${sanitizedKey}_0")
                    ?: txDao.getTransactionByRemoteId("${VEHICLE_NIGHT_ECOL_PREFIX}${sanitizedKey}_0")
                    ?: txDao.getTransactionByRemoteId("${VEHICLE_NIGHT_ERET_PREFIX}${sanitizedKey}_0")
                if (existingGroup.isNotEmpty() || existingTx != null) {
                    return@withTransaction DailyManualSalesResult.DuplicateBlocked(
                        message = "Duplicate night sales / closing submission blocked (already recorded)."
                    )
                }
            }

            // Daily Vehicle Closing duplicate lock check
            val existingClosing = dailyDao.getReturnSubmissionForStaffDate(staff.id, cleanDate)
            if (confirmDailyClosing && existingClosing != null) {
                return@withTransaction DailyManualSalesResult.DuplicateBlocked(
                    message = "Daily vehicle closing for ${staff.displayName} (${vehicle.name}) on $cleanDate is already confirmed. Use Audited Correction to modify.",
                    existingSubmissionId = existingClosing.id
                )
            }

            val allProducts = productDao.getAllProductsOnce()
            val productsById = allProducts.associateBy { it.id }
            val categoriesById = categoryDao.getAllOnce().associateBy { it.id }
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            // Validate every referenced product exists and aggregate per-product deltas to prevent negative stock
            val fullSoldByProduct = linkedMapOf<Long, Int>()
            val emptyCollectedByProduct = linkedMapOf<Long, Int>()
            val emptyReturnedByProduct = linkedMapOf<Long, Int>()
            for (line in mergedLines) {
                if (productsById[line.productId] == null) {
                    return@withTransaction DailyManualSalesResult.ValidationError(
                        "Product #${line.productId} was not found."
                    )
                }
                fullSoldByProduct[line.productId] = (fullSoldByProduct[line.productId] ?: 0) + line.fullSoldQty
                emptyCollectedByProduct[line.productId] = (emptyCollectedByProduct[line.productId] ?: 0) + line.emptyCollectedQty
                emptyReturnedByProduct[line.productId] = (emptyReturnedByProduct[line.productId] ?: 0) + line.emptyReturnedToStoreQty
            }

            // Strict zero-negative-stock enforcement across ALL affected products
            val affectedProductIds = (fullSoldByProduct.keys + emptyCollectedByProduct.keys + emptyReturnedByProduct.keys).distinct()
            for (pid in affectedProductIds) {
                val prod = productsById[pid]!!
                val catName = categoriesById[prod.categoryId]?.name ?: prod.category.displayName
                val (liveVehFull, liveVehEmpty) = StockCalculator.currentVehicleBalance(
                    vehicleId = vehicle.id,
                    productId = pid,
                    openings = openings,
                    transactions = allTxs
                )
                val soldQty = fullSoldByProduct[pid] ?: 0
                val collectedQty = emptyCollectedByProduct[pid] ?: 0
                val returnedQty = emptyReturnedByProduct[pid] ?: 0

                if (soldQty > liveVehFull) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Vehicle Full Stock",
                        message = "${vehicle.name} (${staff.displayName}) has only $liveVehFull Full ${prod.name} ($catName) available; cannot record $soldQty Full sold."
                    )
                }
                val projectedEmpty = liveVehEmpty + collectedQty
                if (returnedQty > projectedEmpty) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Vehicle Empty Stock",
                        message = "${vehicle.name} (${staff.displayName}) has only $projectedEmpty Empty ${prod.name} ($catName) available after collection; cannot return $returnedQty Empty to Main Store."
                    )
                }
            }

            val now = System.currentTimeMillis()
            var offset = 0L
            mergedLines.forEachIndexed { lineIdx, line ->
                val prod = productsById[line.productId]!!
                val legacyCat = mapProductCategoryToDailyManual(prod.category)
                val displayName = if (line.brand.isNotBlank()) "${line.brand} • ${prod.name}" else prod.name
                val baseNote = buildString {
                    if (line.brand.isNotBlank()) append("Brand: ${line.brand}")
                    if (cleanRemarks.isNotBlank()) {
                        if (isNotEmpty()) append(" | ")
                        append(cleanRemarks)
                    }
                }.take(300)

                // 1. Customer Full Sales -> Deducts Staff Vehicle Full Stock ONLY (NEVER Main Store!)
                if (line.fullSoldQty > 0) {
                    val txRemoteId = if (sanitizedKey != null) {
                        "${VEHICLE_NIGHT_SALE_PREFIX}${sanitizedKey}_$lineIdx"
                    } else {
                        "${VEHICLE_NIGHT_SALE_PREFIX}${UUID.randomUUID().toString().replace("-", "").take(20)}"
                    }
                    val saleTx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + offset,
                        type = TransactionType.VEHICLE_CUSTOMER_SALE,
                        productId = prod.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = line.fullSoldQty,
                        purchaseCompanyName = line.brand,
                        customerName = "$NIGHT_CLOSING_SALES_LABEL (${staff.displayName})",
                        notes = baseNote.ifBlank { "Night Sales Report (${vehicle.name})" },
                        remoteId = txRemoteId
                    )
                    val txId = txDao.insert(saleTx)
                    insertedTxs += saleTx.copy(id = txId)

                    val entry = DailyManualStaffEntryEntity(
                        entryKey = "DME_${UUID.randomUUID()}",
                        submissionGroupKey = groupKey,
                        entryKind = DailyManualEntryKind.FULL_SALE.name,
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        category = legacyCat.name,
                        brand = line.brand,
                        gasType = prod.name,
                        productId = prod.id,
                        productName = displayName,
                        quantity = line.fullSoldQty,
                        remarks = baseNote,
                        linkedTransactionId = txId,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        createdAtMs = now + offset,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now + offset
                    )
                    val entryId = dailyDao.insertEntry(entry)
                    insertedEntries += entry.copy(id = entryId)
                    offset++
                }

                // 2. Customer Empty Collected -> Increases Staff Vehicle Empty Stock ONLY
                if (line.emptyCollectedQty > 0) {
                    val txRemoteId = if (sanitizedKey != null) {
                        "${VEHICLE_NIGHT_ECOL_PREFIX}${sanitizedKey}_$lineIdx"
                    } else {
                        "${VEHICLE_NIGHT_ECOL_PREFIX}${UUID.randomUUID().toString().replace("-", "").take(20)}"
                    }
                    val collectTx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + offset,
                        type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                        productId = prod.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = line.emptyCollectedQty,
                        purchaseCompanyName = line.brand,
                        customerName = "$NIGHT_CLOSING_COLLECT_LABEL (${staff.displayName})",
                        notes = baseNote.ifBlank { "Customer Empty Collected (${vehicle.name})" },
                        remoteId = txRemoteId
                    )
                    val txId = txDao.insert(collectTx)
                    insertedTxs += collectTx.copy(id = txId)
                    offset++
                }

                // 3. Empty Returned to Main Store -> Decreases Vehicle Empty & Increases Main Store Empty atomically
                if (line.emptyReturnedToStoreQty > 0) {
                    val txRemoteId = if (sanitizedKey != null) {
                        "${VEHICLE_NIGHT_ERET_PREFIX}${sanitizedKey}_$lineIdx"
                    } else {
                        "${VEHICLE_NIGHT_ERET_PREFIX}${UUID.randomUUID().toString().replace("-", "").take(20)}"
                    }
                    val returnTx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + offset,
                        type = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                        productId = prod.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = line.emptyReturnedToStoreQty,
                        purchaseCompanyName = line.brand,
                        customerName = "$NIGHT_CLOSING_STORE_RETURN_LABEL (${staff.displayName})",
                        notes = baseNote.ifBlank { "Empty Received at Main Store (${vehicle.name})" },
                        remoteId = txRemoteId
                    )
                    val txId = txDao.insert(returnTx)
                    insertedTxs += returnTx.copy(id = txId)

                    val entry = DailyManualStaffEntryEntity(
                        entryKey = "DME_${UUID.randomUUID()}",
                        submissionGroupKey = groupKey,
                        entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        category = legacyCat.name,
                        brand = line.brand,
                        gasType = prod.name,
                        productId = prod.id,
                        productName = displayName,
                        quantity = line.emptyReturnedToStoreQty,
                        remarks = baseNote,
                        linkedTransactionId = txId,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        createdAtMs = now + offset,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now + offset
                    )
                    val entryId = dailyDao.insertEntry(entry)
                    insertedEntries += entry.copy(id = entryId)
                    offset++
                }
            }

            if (confirmDailyClosing) {
                val totalReturned = mergedLines.sumOf { it.emptyReturnedToStoreQty }
                dailyDao.insertReturnSubmission(
                    DailyManualReturnSubmissionEntity(
                        submissionKey = vehicleClosingKey(cleanDate, staff.id, vehicle.id),
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        totalEmptyQty = totalReturned,
                        remarks = cleanRemarks.ifBlank { "Daily vehicle closing confirmed (${vehicle.name})" },
                        editCount = 0,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        createdAtMs = now,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now
                    )
                )
            }

            val totalFullSold = mergedLines.sumOf { it.fullSoldQty }
            val totalEmptyCollected = mergedLines.sumOf { it.emptyCollectedQty }
            val totalEmptyReturned = mergedLines.sumOf { it.emptyReturnedToStoreQty }
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = if (confirmDailyClosing) "VEHICLE_DAILY_CLOSING" else DailyManualEntryKind.FULL_SALE.name,
                    actionType = if (confirmDailyClosing) "VEHICLE_CLOSING_CONFIRMED" else "VEHICLE_NIGHT_SALES_SAVED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "Vehicle: ${vehicle.name}",
                    updatedValuesSummary = "Full Sold: $totalFullSold | Empty Collected: $totalEmptyCollected | Empty to Store: $totalEmptyReturned",
                    reason = cleanRemarks.ifBlank {
                        if (confirmDailyClosing) "Daily vehicle closing confirmed" else "Night sales report saved"
                    },
                    timestampMs = now
                )
            )

            val summaryMsg = buildString {
                append("Saved for ${staff.displayName} (${vehicle.name}): ")
                append("Sold $totalFullSold Full, Collected $totalEmptyCollected Empty, Received $totalEmptyReturned Empty at Store.")
                if (confirmDailyClosing) append(" Daily closing confirmed.")
            }
            DailyManualSalesResult.Success(
                message = summaryMsg,
                affectedTransactions = insertedTxs.toList(),
                affectedEntries = insertedEntries.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null && insertedTxs.isNotEmpty()) {
            runCatching { sync.pushTransactionsBatchAtomic(insertedTxs) }
        }
        return localResult
    }

    /**
     * Admin-only receipt of Empty Cylinders physically returned from a Staff Vehicle to Main Store.
     * Atomically:
     * - Validates Staff Vehicle Empty Stock >= quantity (zero negative stock).
     * - Decreases Staff Vehicle Empty Stock & Staff Pending Empty Balance.
     * - Increases Main Store Empty Stock (`VEHICLE_EMPTY_RETURN_TO_STORE`).
     * - Enforces idempotency when [idempotencyKey] is supplied.
     */
    suspend fun receiveVehicleEmptyReturnAtStoreAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        quantity: Int,
        brand: String = "",
        remarks: String = "",
        idempotencyKey: String? = null
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "RECEIVE_VEHICLE_EMPTY_AT_STORE", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid date (YYYY-MM-DD).")
        }
        if (quantity <= 0 || quantity > MAX_DAILY_QUANTITY) {
            return DailyManualSalesResult.ValidationError("Quantity must be between 1 and $MAX_DAILY_QUANTITY.")
        }

        val cleanBrand = brand.trim().take(80)
        val cleanRemarks = remarks.trim().take(300)
        val sanitizedKey = sanitizeKey(idempotencyKey)
        val txRemoteId = sanitizedKey?.let { "${VEHICLE_NIGHT_ERET_PREFIX}$it" }
            ?: "${VEHICLE_NIGHT_ERET_PREFIX}${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val groupKey = sanitizedKey?.let { "VRET_$it" } ?: "VRET_${UUID.randomUUID()}"
        var insertedTx: StockTransactionEntity? = null

        val localResult = db.withTransaction {
            if (sanitizedKey != null &&
                (txDao.getTransactionByRemoteId(txRemoteId) != null || dailyDao.getEntriesByGroupKey(groupKey).isNotEmpty())
            ) {
                return@withTransaction DailyManualSalesResult.DuplicateBlocked(
                    message = "Duplicate empty return receipt blocked (already recorded)."
                )
            }
            val staff = userDao.getUserById(staffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")
            val vehicle = vehicleDao.getVehicleById(vehicleId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected vehicle was not found.")
            val product = productDao.getProductById(productId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected product was not found.")

            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val (_, liveVehEmpty) = StockCalculator.currentVehicleBalance(
                vehicleId = vehicle.id,
                productId = product.id,
                openings = openings,
                transactions = allTxs
            )
            if (quantity > liveVehEmpty) {
                return@withTransaction DailyManualSalesResult.InsufficientStock(
                    title = "Insufficient Vehicle Empty Stock",
                    message = "${vehicle.name} (${staff.displayName}) has only $liveVehEmpty pending Empty ${product.name}; cannot receive $quantity at Main Store."
                )
            }

            val now = System.currentTimeMillis()
            val tx = StockTransactionEntity(
                businessDate = cleanDate,
                timestamp = now,
                type = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                productId = product.id,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                staffId = staff.id,
                staffName = staff.displayName,
                quantity = quantity,
                purchaseCompanyName = cleanBrand,
                customerName = "$NIGHT_CLOSING_STORE_RETURN_LABEL (${staff.displayName})",
                notes = cleanRemarks.ifBlank { "Empty received at Main Store from ${vehicle.name}" },
                remoteId = txRemoteId
            )
            val txId = txDao.insert(tx)
            insertedTx = tx.copy(id = txId)

            val legacyCat = mapProductCategoryToDailyManual(product.category)
            val displayName = if (cleanBrand.isNotBlank()) "$cleanBrand • ${product.name}" else product.name
            val entry = DailyManualStaffEntryEntity(
                entryKey = "DME_${UUID.randomUUID()}",
                submissionGroupKey = groupKey,
                entryKind = DailyManualEntryKind.PENDING_SETTLEMENT.name,
                businessDate = cleanDate,
                staffId = staff.id,
                staffName = staff.displayName,
                category = legacyCat.name,
                brand = cleanBrand,
                gasType = product.name,
                productId = product.id,
                productName = displayName,
                quantity = quantity,
                remarks = cleanRemarks,
                linkedTransactionId = txId,
                createdByAdminId = admin.id,
                createdByAdminName = admin.displayName,
                createdAtMs = now,
                updatedByAdminId = admin.id,
                updatedByAdminName = admin.displayName,
                updatedAtMs = now
            )
            val entryId = dailyDao.insertEntry(entry)
            val remainingPending = (liveVehEmpty - quantity).coerceAtLeast(0)

            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.PENDING_SETTLEMENT.name,
                    actionType = "VEHICLE_EMPTY_RECEIVED_AT_STORE",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "${vehicle.name} $displayName Empty Pending: $liveVehEmpty",
                    updatedValuesSummary = "Received at Store: $quantity • Remaining Pending: $remainingPending",
                    reason = cleanRemarks.ifBlank { "Physical empty cylinders received at Main Store" },
                    timestampMs = now
                )
            )

            DailyManualSalesResult.Success(
                message = "Received $quantity Empty $displayName from ${staff.displayName} (${vehicle.name}) into Main Store. Remaining pending: $remainingPending.",
                affectedTransactions = listOfNotNull(insertedTx),
                affectedEntries = listOf(entry.copy(id = entryId))
            )
        }

        val sync = cloudSync
        val pushed = insertedTx
        if (localResult is DailyManualSalesResult.Success && pushed != null && sync != null) {
            runCatching { sync.pushTransactionsBatchAtomic(listOf(pushed)) }
        }
        return localResult
    }

    private fun sanitizeKey(raw: String?): String? {
        val cleaned = raw?.trim()
            ?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            ?.take(80)
        return cleaned?.takeIf { it.isNotBlank() }
    }

    private fun mapProductCategoryToDailyManual(category: com.example.data.model.ProductCategory): DailyManualGasCategory {
        return when (category) {
            com.example.data.model.ProductCategory.COOKING_GAS -> DailyManualGasCategory.LPG
            com.example.data.model.ProductCategory.SMALL_48_CFT -> DailyManualGasCategory.SMALL_48_CFT
            com.example.data.model.ProductCategory.MCG_CUTTING_GAS -> DailyManualGasCategory.MCG
            com.example.data.model.ProductCategory.INDUSTRIAL_GAS -> DailyManualGasCategory.INDUSTRIAL_GAS
        }
    }

    // =========================================================================
    // A. STAFF-WISE DAILY FULL CYLINDER SALES ENTRY (CREATE / EDIT / DELETE)
    // =========================================================================

    suspend fun saveStaffFullSalesAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualCatalogLineInput>,
        remarks: String = ""
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "SAVE_STAFF_FULL_SALE", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        if (lines.isEmpty()) {
            return DailyManualSalesResult.ValidationError("Enter at least one gas product with Full quantity sold.")
        }
        for (line in lines) {
            if (line.quantity <= 0 || line.quantity > MAX_DAILY_QUANTITY) {
                return DailyManualSalesResult.ValidationError(
                    "Each quantity must be between 1 and $MAX_DAILY_QUANTITY."
                )
            }
            if (line.gasType.isBlank()) {
                return DailyManualSalesResult.ValidationError("Every entry row must specify a gas type or cylinder size.")
            }
        }

        val mergedLines = mergeCatalogLines(lines)
        val cleanRemarks = remarks.trim().take(300)
        val groupKey = "GRP_FULL_${UUID.randomUUID()}"
        val insertedTxs = mutableListOf<StockTransactionEntity>()
        val insertedEntries = mutableListOf<DailyManualStaffEntryEntity>()

        val localResult = db.withTransaction {
            val staff = userDao.getUserById(staffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")
            if (!staff.isActive) {
                return@withTransaction DailyManualSalesResult.ValidationError("Staff '${staff.displayName}' is inactive.")
            }

            val allProducts = productDao.getAllProductsOnce()
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            data class ResolvedLine(
                val input: DailyManualCatalogLineInput,
                val product: ProductEntity?,
                val displayName: String
            )

            val resolved = mutableListOf<ResolvedLine>()
            val stockRequiredByProductId = linkedMapOf<Long, Int>()
            val productsById = allProducts.associateBy { it.id }

            for (line in mergedLines) {
                val product = line.explicitProductId?.let { productsById[it] }
                    ?: DailyManualCatalog.resolveMatchingProduct(
                        products = allProducts,
                        category = line.category,
                        brand = line.brand,
                        gasType = line.gasType
                    )
                val label = DailyManualCatalog.displayNameFor(line.category, line.brand, line.gasType)
                if (product != null) {
                    stockRequiredByProductId[product.id] = (stockRequiredByProductId[product.id] ?: 0) + line.quantity
                }
                resolved += ResolvedLine(line, product, label)
            }

            for ((productId, reqQty) in stockRequiredByProductId) {
                val prod = productsById[productId]
                val (liveStoreFull, _) = StockCalculator.currentStoreBalance(productId, openings, allTxs)
                if (liveStoreFull < reqQty) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Cannot record $reqQty × ${prod?.name ?: "Product #$productId"}.\nAvailable Store Full stock: $liveStoreFull."
                    )
                }
            }

            val now = System.currentTimeMillis()
            resolved.forEachIndexed { idx, item ->
                val line = item.input
                val linkedTxId: Long? = if (item.product != null) {
                    val tx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + idx,
                        type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                        productId = item.product.id,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = line.quantity,
                        purchaseCompanyName = line.brand.trim(),
                        customerName = "$DAILY_MANUAL_SALES_LABEL (${staff.displayName})",
                        notes = cleanRemarks,
                        remoteId = "$REMOTE_ID_PREFIX${UUID.randomUUID()}"
                    )
                    val txId = txDao.insert(tx)
                    insertedTxs += tx.copy(id = txId)
                    txId
                } else null

                val entry = DailyManualStaffEntryEntity(
                    entryKey = "DME_${UUID.randomUUID()}",
                    submissionGroupKey = groupKey,
                    entryKind = DailyManualEntryKind.FULL_SALE.name,
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    category = line.category.name,
                    brand = line.brand.trim(),
                    gasType = DailyManualCatalog.normalizeGasType(line.category, line.gasType),
                    productId = item.product?.id,
                    productName = item.displayName,
                    quantity = line.quantity,
                    remarks = cleanRemarks,
                    linkedTransactionId = linkedTxId,
                    createdByAdminId = admin.id,
                    createdByAdminName = admin.displayName,
                    createdAtMs = now + idx,
                    updatedByAdminId = admin.id,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = now + idx
                )
                val entryId = dailyDao.insertEntry(entry)
                insertedEntries += entry.copy(id = entryId)
            }

            val summaryText = resolved.joinToString(", ") { "${it.displayName}: ${it.input.quantity}" }
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.FULL_SALE.name,
                    actionType = "FULL_SALE_CREATED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "",
                    updatedValuesSummary = summaryText,
                    reason = cleanRemarks,
                    timestampMs = now
                )
            )

            val totalQty = resolved.sumOf { it.input.quantity }
            DailyManualSalesResult.Success(
                message = "Saved Full Sales for ${staff.displayName} ($cleanDate): $totalQty cylinders.",
                affectedTransactions = insertedTxs.toList(),
                affectedEntries = insertedEntries.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            insertedTxs.forEach { entity -> runCatching { sync.pushTransaction(entity) } }
        }
        return localResult
    }

    suspend fun updateStaffFullSaleEntryAtomic(
        actor: UserAccountEntity?,
        entryId: Long,
        newBusinessDate: String,
        newStaffId: Long,
        newCategory: DailyManualGasCategory,
        newBrand: String,
        newGasType: String,
        newQuantity: Int,
        newRemarks: String,
        reason: String = "Admin edit"
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "EDIT_STAFF_FULL_SALE", newBusinessDate, newStaffId)?.let { return it }
        val admin = actor!!

        val cleanDate = newBusinessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        if (newQuantity <= 0 || newQuantity > MAX_DAILY_QUANTITY) {
            return DailyManualSalesResult.ValidationError("Quantity must be between 1 and $MAX_DAILY_QUANTITY.")
        }
        val cleanRemarks = newRemarks.trim().take(300)
        var pushedTxUpdate: StockTransactionEntity? = null
        var insertedTx: StockTransactionEntity? = null
        var deletedTxRemoteId: String? = null

        val localResult = db.withTransaction {
            val existing = dailyDao.getEntryById(entryId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Full Sale entry was not found.")
            if (existing.parsedEntryKind != DailyManualEntryKind.FULL_SALE) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "Empty return entries must be updated in Return One-Time Entry."
                )
            }
            val newStaff = userDao.getUserById(newStaffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")
            if (!newStaff.isActive) {
                return@withTransaction DailyManualSalesResult.ValidationError("Staff '${newStaff.displayName}' is inactive.")
            }

            val allProducts = productDao.getAllProductsOnce()
            val newProduct = DailyManualCatalog.resolveMatchingProduct(
                products = allProducts,
                category = newCategory,
                brand = newBrand,
                gasType = newGasType
            )
            val newDisplayName = DailyManualCatalog.displayNameFor(newCategory, newBrand, newGasType)
            val now = System.currentTimeMillis()

            val oldLinkedTx = existing.linkedTransactionId?.let { txDao.getTransactionById(it) }
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            val simulatedTxs = when {
                oldLinkedTx != null && newProduct != null -> {
                    val candidateTx = oldLinkedTx.copy(
                        businessDate = cleanDate,
                        productId = newProduct.id,
                        staffId = newStaff.id,
                        staffName = newStaff.displayName,
                        quantity = newQuantity,
                        purchaseCompanyName = newBrand.trim(),
                        customerName = "$DAILY_MANUAL_SALES_LABEL (${newStaff.displayName})",
                        notes = cleanRemarks
                    )
                    allTxs.map { if (it.id == oldLinkedTx.id) candidateTx else it }
                }
                oldLinkedTx != null && newProduct == null -> {
                    allTxs.filter { it.id != oldLinkedTx.id }
                }
                oldLinkedTx == null && newProduct != null -> {
                    allTxs + StockTransactionEntity(
                        id = -1L,
                        businessDate = cleanDate,
                        timestamp = now,
                        type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                        productId = newProduct.id,
                        staffId = newStaff.id,
                        staffName = newStaff.displayName,
                        quantity = newQuantity,
                        purchaseCompanyName = newBrand.trim(),
                        customerName = "$DAILY_MANUAL_SALES_LABEL (${newStaff.displayName})",
                        notes = cleanRemarks,
                        remoteId = "$REMOTE_ID_PREFIX${UUID.randomUUID()}"
                    )
                }
                else -> allTxs
            }

            val affectedProductIds = listOfNotNull(oldLinkedTx?.productId, newProduct?.id).toSet()
            for (pid in affectedProductIds) {
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(pid, openings, simulatedTxs)
                if (storeFull < 0 || storeEmpty < 0) {
                    val pName = allProducts.firstOrNull { it.id == pid }?.name ?: "Product #$pid"
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Updating $pName to $newQuantity would leave negative Store stock (Full=$storeFull)."
                    )
                }
            }

            val newLinkedTxId: Long? = when {
                oldLinkedTx != null && newProduct != null -> {
                    val candidate = oldLinkedTx.copy(
                        businessDate = cleanDate,
                        productId = newProduct.id,
                        staffId = newStaff.id,
                        staffName = newStaff.displayName,
                        quantity = newQuantity,
                        purchaseCompanyName = newBrand.trim(),
                        customerName = "$DAILY_MANUAL_SALES_LABEL (${newStaff.displayName})",
                        notes = cleanRemarks
                    )
                    txDao.update(candidate)
                    pushedTxUpdate = candidate
                    candidate.id
                }
                oldLinkedTx != null && newProduct == null -> {
                    deletedTxRemoteId = oldLinkedTx.remoteId
                    txDao.deleteById(oldLinkedTx.id)
                    null
                }
                oldLinkedTx == null && newProduct != null -> {
                    val fresh = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now,
                        type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                        productId = newProduct.id,
                        staffId = newStaff.id,
                        staffName = newStaff.displayName,
                        quantity = newQuantity,
                        purchaseCompanyName = newBrand.trim(),
                        customerName = "$DAILY_MANUAL_SALES_LABEL (${newStaff.displayName})",
                        notes = cleanRemarks,
                        remoteId = "$REMOTE_ID_PREFIX${UUID.randomUUID()}"
                    )
                    val newId = txDao.insert(fresh)
                    insertedTx = fresh.copy(id = newId)
                    newId
                }
                else -> null
            }

            val normalizedGasType = DailyManualCatalog.normalizeGasType(newCategory, newGasType)
            val updatedEntry = existing.copy(
                businessDate = cleanDate,
                staffId = newStaff.id,
                staffName = newStaff.displayName,
                category = newCategory.name,
                brand = newBrand.trim(),
                gasType = normalizedGasType,
                productId = newProduct?.id,
                productName = newDisplayName,
                quantity = newQuantity,
                remarks = cleanRemarks,
                linkedTransactionId = newLinkedTxId,
                updatedByAdminId = admin.id,
                updatedByAdminName = admin.displayName,
                updatedAtMs = now
            )
            dailyDao.updateEntry(updatedEntry)

            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.FULL_SALE.name,
                    actionType = "FULL_SALE_UPDATED",
                    businessDate = cleanDate,
                    staffId = newStaff.id,
                    staffName = newStaff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "${existing.staffName} • ${existing.productName}: ${existing.quantity} (${existing.businessDate})",
                    updatedValuesSummary = "${newStaff.displayName} • $newDisplayName: $newQuantity ($cleanDate)",
                    reason = reason.trim().ifBlank { cleanRemarks.ifBlank { "Admin edit" } },
                    timestampMs = now
                )
            )

            DailyManualSalesResult.Success(
                message = "Updated Full Sale: ${newStaff.displayName} • $newDisplayName × $newQuantity ($cleanDate).",
                affectedTransactions = listOfNotNull(pushedTxUpdate ?: insertedTx),
                affectedEntries = listOf(updatedEntry)
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            pushedTxUpdate?.let { runCatching { sync.pushTransactionUpdate(it) } }
            insertedTx?.let { runCatching { sync.pushTransaction(it) } }
            deletedTxRemoteId?.let { runCatching { sync.deleteCloudTransaction(it) } }
        }
        return localResult
    }

    suspend fun deleteStaffFullSaleEntryAtomic(
        actor: UserAccountEntity?,
        entryId: Long,
        reason: String = "Admin delete"
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "DELETE_STAFF_FULL_SALE", "")?.let { return it }
        val admin = actor!!

        var deletedRemoteId: String? = null
        val localResult = db.withTransaction {
            val existing = dailyDao.getEntryById(entryId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Full Sale entry was not found.")
            if (existing.parsedEntryKind != DailyManualEntryKind.FULL_SALE) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "One-time return records cannot be partially deleted here; edit the Return submission instead."
                )
            }

            val linkedTx = existing.linkedTransactionId?.let { txDao.getTransactionById(it) }
            if (linkedTx != null) {
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val remaining = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).filter { it.id != linkedTx.id }
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(linkedTx.productId, openings, remaining)
                if (storeFull < 0 || storeEmpty < 0) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Cannot Delete Entry",
                        message = "Deleting this entry would result in negative Store stock (Full=$storeFull, Empty=$storeEmpty)."
                    )
                }
                deletedRemoteId = linkedTx.remoteId
                txDao.deleteById(linkedTx.id)
            }

            dailyDao.deleteEntryById(existing.id)
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.FULL_SALE.name,
                    actionType = "FULL_SALE_DELETED",
                    businessDate = existing.businessDate,
                    staffId = existing.staffId,
                    staffName = existing.staffName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "${existing.staffName} • ${existing.productName}: ${existing.quantity} (${existing.businessDate})",
                    updatedValuesSummary = "DELETED",
                    reason = reason.trim().ifBlank { "Admin deleted entry" }
                )
            )
            DailyManualSalesResult.Success(
                message = "Deleted ${existing.quantity} × ${existing.productName} for ${existing.staffName} and restored Store stock.",
                affectedEntries = listOf(existing)
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && deletedRemoteId != null && sync != null) {
            runCatching { sync.deleteCloudTransaction(deletedRemoteId!!) }
        }
        return localResult
    }

    // =========================================================================
    // B. STAFF-WISE RETURN ONE-TIME ENTRY (1 PER STAFF PER DATE + AUDIT)
    // =========================================================================

    /**
     * Records a one-time Empty Cylinder Return batch for ([staffId], [businessDate]).
     * Strictly enforces **ONLY ONE** return submission per Staff Member per Date and prevents
     * duplicate submissions atomically inside the database transaction.
     */
    suspend fun submitStaffOneTimeReturnAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualCatalogLineInput>,
        remarks: String = ""
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "SUBMIT_ONE_TIME_RETURN", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid return date (YYYY-MM-DD).")
        }
        if (lines.isEmpty()) {
            return DailyManualSalesResult.ValidationError("Enter at least one Empty Cylinder Return quantity.")
        }
        for (line in lines) {
            if (line.quantity <= 0 || line.quantity > MAX_DAILY_QUANTITY) {
                return DailyManualSalesResult.ValidationError(
                    "Each return quantity must be between 1 and $MAX_DAILY_QUANTITY."
                )
            }
            if (line.gasType.isBlank()) {
                return DailyManualSalesResult.ValidationError("Every return row must specify a gas type or cylinder size.")
            }
        }

        val mergedLines = mergeCatalogLines(lines)
        val cleanRemarks = remarks.trim().take(300)
        val insertedTxs = mutableListOf<StockTransactionEntity>()
        val insertedEntries = mutableListOf<DailyManualStaffEntryEntity>()

        val localResult = db.withTransaction {
            val staff = userDao.getUserById(staffId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError("Selected staff member was not found.")
            if (!staff.isActive) {
                return@withTransaction DailyManualSalesResult.ValidationError("Staff '${staff.displayName}' is inactive.")
            }

            // Strictly ONE return submission per Staff Member per Date
            val existingSubmission = dailyDao.getReturnSubmissionForStaffDate(staff.id, cleanDate)
            if (existingSubmission != null) {
                dailyDao.insertAuditLogIgnore(
                    DailyManualEntryAuditLogEntity(
                        auditKey = "AUDIT_${UUID.randomUUID()}",
                        entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                        actionType = "RETURN_DUPLICATE_BLOCKED",
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        actorId = admin.id,
                        actorName = admin.displayName,
                        actorRole = admin.role.name,
                        previousValuesSummary = "Existing return total: ${existingSubmission.totalEmptyQty} cyl",
                        updatedValuesSummary = "Blocked duplicate submission (${mergedLines.sumOf { it.quantity }} cyl)",
                        reason = "Duplicate one-time return submission prevented for ${staff.displayName} on $cleanDate"
                    )
                )
                return@withTransaction DailyManualSalesResult.DuplicateBlocked(
                    message = "Return already submitted for ${staff.displayName} on $cleanDate. Use 'Edit Return' to correct it.",
                    existingSubmissionId = existingSubmission.id
                )
            }

            val allProducts = productDao.getAllProductsOnce()
            val now = System.currentTimeMillis()
            val submissionKey = "RET_${staff.id}_${cleanDate}_${UUID.randomUUID().toString().take(8)}"

            mergedLines.forEachIndexed { idx, line ->
                val product = line.explicitProductId?.let { pid -> allProducts.firstOrNull { it.id == pid } }
                    ?: DailyManualCatalog.resolveMatchingProduct(
                        products = allProducts,
                        category = line.category,
                        brand = line.brand,
                        gasType = line.gasType
                    )
                val displayName = DailyManualCatalog.displayNameFor(line.category, line.brand, line.gasType)
                val linkedTxId: Long? = if (product != null) {
                    val tx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + idx,
                        type = TransactionType.STORE_EMPTY_INWARD,
                        productId = product.id,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = line.quantity,
                        purchaseCompanyName = line.brand.trim(),
                        customerName = "$DAILY_MANUAL_RETURN_LABEL (${staff.displayName})",
                        notes = cleanRemarks,
                        remoteId = "$RETURN_REMOTE_ID_PREFIX${UUID.randomUUID()}"
                    )
                    val txId = txDao.insert(tx)
                    insertedTxs += tx.copy(id = txId)
                    txId
                } else null

                val entry = DailyManualStaffEntryEntity(
                    entryKey = "DME_${UUID.randomUUID()}",
                    submissionGroupKey = submissionKey,
                    entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    category = line.category.name,
                    brand = line.brand.trim(),
                    gasType = DailyManualCatalog.normalizeGasType(line.category, line.gasType),
                    productId = product?.id,
                    productName = displayName,
                    quantity = line.quantity,
                    remarks = cleanRemarks,
                    linkedTransactionId = linkedTxId,
                    createdByAdminId = admin.id,
                    createdByAdminName = admin.displayName,
                    createdAtMs = now + idx,
                    updatedByAdminId = admin.id,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = now + idx
                )
                val entryId = dailyDao.insertEntry(entry)
                insertedEntries += entry.copy(id = entryId)
            }

            val totalEmpty = mergedLines.sumOf { it.quantity }
            dailyDao.insertReturnSubmission(
                DailyManualReturnSubmissionEntity(
                    submissionKey = submissionKey,
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    totalEmptyQty = totalEmpty,
                    remarks = cleanRemarks,
                    editCount = 0,
                    createdByAdminId = admin.id,
                    createdByAdminName = admin.displayName,
                    createdAtMs = now,
                    updatedByAdminId = admin.id,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = now
                )
            )

            val summaryText = insertedEntries.joinToString(", ") { "${it.productName}: ${it.quantity}" }
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                    actionType = "RETURN_SUBMITTED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = "",
                    updatedValuesSummary = "$summaryText (Total: $totalEmpty)",
                    reason = cleanRemarks.ifBlank { "Initial one-time return submission" },
                    timestampMs = now
                )
            )

            DailyManualSalesResult.Success(
                message = "One-Time Return saved for ${staff.displayName} ($cleanDate): $totalEmpty empty cylinders.",
                affectedTransactions = insertedTxs.toList(),
                affectedEntries = insertedEntries.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            insertedTxs.forEach { entity -> runCatching { sync.pushTransaction(entity) } }
        }
        return localResult
    }

    /**
     * Admin-only edit of an existing One-Time Empty Return submission for ([staffId], [businessDate]).
     * Atomically updates Empty Return line items & linked Store Empty stock, and records a complete
     * before/after audit log entry with mandatory correction reason.
     */
    suspend fun editStaffOneTimeReturnAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        updatedLines: List<DailyManualCatalogLineInput>,
        remarks: String = "",
        correctionReason: String
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "EDIT_ONE_TIME_RETURN", businessDate, staffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid return date (YYYY-MM-DD).")
        }
        val cleanReason = correctionReason.trim()
        if (cleanReason.length < MIN_CORRECTION_REASON_LENGTH) {
            return DailyManualSalesResult.ValidationError(
                "Please enter a correction reason (minimum $MIN_CORRECTION_REASON_LENGTH characters)."
            )
        }
        if (updatedLines.isEmpty()) {
            return DailyManualSalesResult.ValidationError("Keep at least one Empty Return item when editing.")
        }
        for (line in updatedLines) {
            if (line.quantity <= 0 || line.quantity > MAX_DAILY_QUANTITY) {
                return DailyManualSalesResult.ValidationError(
                    "Each return quantity must be between 1 and $MAX_DAILY_QUANTITY."
                )
            }
        }

        val mergedLines = mergeCatalogLines(updatedLines)
        val cleanRemarks = remarks.trim().take(300)
        val newTxs = mutableListOf<StockTransactionEntity>()
        val deletedRemoteIds = mutableListOf<String>()

        val localResult = db.withTransaction {
            val existingSubmission = dailyDao.getReturnSubmissionForStaffDate(staffId, cleanDate)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "No existing Return submission found for this staff member on $cleanDate."
                )
            val existingEntries = dailyDao.getEntriesByGroupKey(existingSubmission.submissionKey)
            val oldLinkedTxIds = existingEntries.mapNotNull { it.linkedTransactionId }.toSet()

            val allProducts = productDao.getAllProductsOnce()
            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val txsWithoutOldReturn = allTxs.filter { it.id !in oldLinkedTxIds }

            val now = System.currentTimeMillis()
            val candidateNewTxs = mutableListOf<StockTransactionEntity>()
            val resolvedPairs = mergedLines.mapIndexed { idx, line ->
                val product = line.explicitProductId?.let { pid -> allProducts.firstOrNull { it.id == pid } }
                    ?: DailyManualCatalog.resolveMatchingProduct(
                        products = allProducts,
                        category = line.category,
                        brand = line.brand,
                        gasType = line.gasType
                    )
                val displayName = DailyManualCatalog.displayNameFor(line.category, line.brand, line.gasType)
                if (product != null) {
                    candidateNewTxs += StockTransactionEntity(
                        id = -(idx + 1L),
                        businessDate = cleanDate,
                        timestamp = now + idx,
                        type = TransactionType.STORE_EMPTY_INWARD,
                        productId = product.id,
                        staffId = existingSubmission.staffId,
                        staffName = existingSubmission.staffName,
                        quantity = line.quantity,
                        purchaseCompanyName = line.brand.trim(),
                        customerName = "$DAILY_MANUAL_RETURN_LABEL (${existingSubmission.staffName})",
                        notes = cleanRemarks,
                        remoteId = "$RETURN_REMOTE_ID_PREFIX${UUID.randomUUID()}"
                    )
                }
                Triple(line, product, displayName)
            }

            val simulatedTxs = txsWithoutOldReturn + candidateNewTxs
            val touchedProductIds = (
                existingEntries.mapNotNull { it.productId } +
                    resolvedPairs.mapNotNull { it.second?.id }
                ).toSet()

            for (pid in touchedProductIds) {
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(pid, openings, simulatedTxs)
                if (storeFull < 0 || storeEmpty < 0) {
                    val pName = allProducts.firstOrNull { it.id == pid }?.name ?: "Product #$pid"
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Invalid Stock Result",
                        message = "Editing return for $pName would leave negative Store Empty balance ($storeEmpty)."
                    )
                }
            }

            // Delete previous return lines & linked transactions
            existingEntries.forEach { oldEntry ->
                oldEntry.linkedTransactionId?.let { txId ->
                    txDao.getTransactionById(txId)?.remoteId?.let { deletedRemoteIds += it }
                    txDao.deleteById(txId)
                }
            }
            dailyDao.deleteEntriesByGroupKey(existingSubmission.submissionKey)

            // Insert updated lines & linked transactions
            val insertedEntries = mutableListOf<DailyManualStaffEntryEntity>()
            resolvedPairs.forEachIndexed { idx, (line, product, displayName) ->
                val linkedTxId: Long? = if (product != null) {
                    val tx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + idx,
                        type = TransactionType.STORE_EMPTY_INWARD,
                        productId = product.id,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = existingSubmission.staffId,
                        staffName = existingSubmission.staffName,
                        quantity = line.quantity,
                        purchaseCompanyName = line.brand.trim(),
                        customerName = "$DAILY_MANUAL_RETURN_LABEL (${existingSubmission.staffName})",
                        notes = cleanRemarks,
                        remoteId = "$RETURN_REMOTE_ID_PREFIX${UUID.randomUUID()}"
                    )
                    val txId = txDao.insert(tx)
                    newTxs += tx.copy(id = txId)
                    txId
                } else null

                val entry = DailyManualStaffEntryEntity(
                    entryKey = "DME_${UUID.randomUUID()}",
                    submissionGroupKey = existingSubmission.submissionKey,
                    entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                    businessDate = cleanDate,
                    staffId = existingSubmission.staffId,
                    staffName = existingSubmission.staffName,
                    category = line.category.name,
                    brand = line.brand.trim(),
                    gasType = DailyManualCatalog.normalizeGasType(line.category, line.gasType),
                    productId = product?.id,
                    productName = displayName,
                    quantity = line.quantity,
                    remarks = cleanRemarks,
                    linkedTransactionId = linkedTxId,
                    createdByAdminId = existingSubmission.createdByAdminId,
                    createdByAdminName = existingSubmission.createdByAdminName,
                    createdAtMs = existingSubmission.createdAtMs,
                    updatedByAdminId = admin.id,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = now + idx
                )
                val eid = dailyDao.insertEntry(entry)
                insertedEntries += entry.copy(id = eid)
            }

            val newTotalEmpty = mergedLines.sumOf { it.quantity }
            dailyDao.updateReturnSubmission(
                existingSubmission.copy(
                    totalEmptyQty = newTotalEmpty,
                    remarks = cleanRemarks,
                    editCount = existingSubmission.editCount + 1,
                    updatedByAdminId = admin.id,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = now
                )
            )

            val prevText = existingEntries.joinToString(", ") { "${it.productName}: ${it.quantity}" } +
                " (Total: ${existingSubmission.totalEmptyQty})"
            val newText = insertedEntries.joinToString(", ") { "${it.productName}: ${it.quantity}" } +
                " (Total: $newTotalEmpty)"
            dailyDao.insertAuditLogIgnore(
                DailyManualEntryAuditLogEntity(
                    auditKey = "AUDIT_${UUID.randomUUID()}",
                    entryKind = DailyManualEntryKind.EMPTY_RETURN.name,
                    actionType = "RETURN_EDITED",
                    businessDate = cleanDate,
                    staffId = existingSubmission.staffId,
                    staffName = existingSubmission.staffName,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    previousValuesSummary = prevText,
                    updatedValuesSummary = newText,
                    reason = cleanReason,
                    timestampMs = now
                )
            )

            DailyManualSalesResult.Success(
                message = "Updated One-Time Return for ${existingSubmission.staffName} ($cleanDate): $newTotalEmpty empty cylinders.",
                affectedTransactions = newTxs.toList(),
                affectedEntries = insertedEntries.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            deletedRemoteIds.forEach { rid -> runCatching { sync.deleteCloudTransaction(rid) } }
            newTxs.forEach { tx -> runCatching { sync.pushTransaction(tx) } }
        }
        return localResult
    }

    // =========================================================================
    // C. BACKWARD-COMPATIBLE PRODUCT-ID BASED FULL SALE METHODS (RETAINED)
    // =========================================================================

    /**
     * Atomically records product daily total Full sales for [businessDate] (attributed to Admin or target staff),
     * deducting Store Full stock and creating synced [DailyManualStaffEntryEntity] rows with zero double counting.
     */
    suspend fun saveDailyManualSalesAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        lines: List<DailyManualSaleLineInput>,
        remarks: String = "",
        targetStaffId: Long? = null
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "SAVE_DAILY_MANUAL_SALE", businessDate, targetStaffId)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        if (lines.isEmpty()) {
            return DailyManualSalesResult.ValidationError("Enter at least one gas product with quantity sold.")
        }
        for (line in lines) {
            if (line.quantity <= 0 || line.quantity > MAX_DAILY_QUANTITY) {
                return DailyManualSalesResult.ValidationError(
                    "Each product quantity sold must be between 1 and $MAX_DAILY_QUANTITY."
                )
            }
        }

        val mergedLines = lines
            .groupBy { it.productId }
            .map { (productId, grouped) ->
                DailyManualSaleLineInput(
                    productId = productId,
                    quantity = grouped.sumOf { it.quantity }
                )
            }

        val cleanRemarks = remarks.trim().take(300)
        val insertedEntities = mutableListOf<StockTransactionEntity>()
        val insertedStaffEntries = mutableListOf<DailyManualStaffEntryEntity>()
        val groupKey = "GRP_DMS_${UUID.randomUUID()}"

        val localResult = db.withTransaction {
            val attributedUser = if (targetStaffId != null) {
                userDao.getUserById(targetStaffId) ?: admin
            } else admin

            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

            val validatedPairs = mutableListOf<Pair<ProductEntity, Int>>()
            for (line in mergedLines) {
                val product = productDao.getProductById(line.productId)
                    ?: return@withTransaction DailyManualSalesResult.ValidationError(
                        "Selected gas product (ID ${line.productId}) was not found."
                    )
                if (!product.isActive) {
                    return@withTransaction DailyManualSalesResult.ValidationError(
                        "${product.name} is inactive and cannot be recorded."
                    )
                }
                val (liveStoreFull, _) = StockCalculator.currentStoreBalance(
                    productId = product.id,
                    openings = openings,
                    transactions = allTxs
                )
                if (liveStoreFull < line.quantity) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Cannot record ${line.quantity} × ${product.name}.\nAvailable Store Full stock: $liveStoreFull."
                    )
                }
                validatedPairs += product to line.quantity
            }

            val baseTimestamp = System.currentTimeMillis()
            validatedPairs.forEachIndexed { idx, (product, qty) ->
                val (cat, brand, gasType) = DailyManualCatalog.inferCatalogSpec(product)
                val remoteId = "$REMOTE_ID_PREFIX${UUID.randomUUID()}"
                val entity = StockTransactionEntity(
                    businessDate = cleanDate,
                    timestamp = baseTimestamp + idx,
                    type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                    productId = product.id,
                    vehicleId = null,
                    vehicleName = null,
                    staffId = attributedUser.id,
                    staffName = attributedUser.displayName,
                    quantity = qty,
                    purchaseCompanyName = brand,
                    customerName = DAILY_MANUAL_SALES_LABEL,
                    notes = cleanRemarks,
                    remoteId = remoteId
                )
                val insertedId = txDao.insert(entity)
                insertedEntities += entity.copy(id = insertedId)

                val staffEntry = DailyManualStaffEntryEntity(
                    entryKey = "DME_${UUID.randomUUID()}",
                    submissionGroupKey = groupKey,
                    entryKind = DailyManualEntryKind.FULL_SALE.name,
                    businessDate = cleanDate,
                    staffId = attributedUser.id,
                    staffName = attributedUser.displayName,
                    category = cat.name,
                    brand = brand,
                    gasType = gasType,
                    productId = product.id,
                    productName = product.name,
                    quantity = qty,
                    remarks = cleanRemarks,
                    linkedTransactionId = insertedId,
                    createdByAdminId = admin.id,
                    createdByAdminName = admin.displayName,
                    createdAtMs = baseTimestamp + idx,
                    updatedByAdminId = admin.id,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = baseTimestamp + idx
                )
                val eid = dailyDao.insertEntry(staffEntry)
                insertedStaffEntries += staffEntry.copy(id = eid)
            }

            val totalQty = validatedPairs.sumOf { it.second }
            val summary = if (validatedPairs.size == 1) {
                val (product, qty) = validatedPairs.first()
                "Saved Daily Manual Sale: $qty × ${product.name} ($cleanDate)."
            } else {
                "Saved ${validatedPairs.size} products ($totalQty total cylinders) for $cleanDate."
            }
            DailyManualSalesResult.Success(
                message = summary,
                affectedTransactions = insertedEntities.toList(),
                affectedEntries = insertedStaffEntries.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            insertedEntities.forEach { entity -> runCatching { sync.pushTransaction(entity) } }
        }
        return localResult
    }

    suspend fun updateDailyManualSaleAtomic(
        actor: UserAccountEntity?,
        transactionId: Long,
        newBusinessDate: String,
        newProductId: Long,
        newQuantity: Int,
        newRemarks: String
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "UPDATE_DAILY_MANUAL_SALE", newBusinessDate)?.let { return it }
        val admin = actor!!

        val cleanDate = newBusinessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        if (newQuantity <= 0 || newQuantity > MAX_DAILY_QUANTITY) {
            return DailyManualSalesResult.ValidationError(
                "Total quantity sold must be between 1 and $MAX_DAILY_QUANTITY."
            )
        }
        val cleanRemarks = newRemarks.trim().take(300)
        var updatedEntity: StockTransactionEntity? = null

        val localResult = db.withTransaction {
            val existing = txDao.getTransactionById(transactionId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "Daily Manual Sales entry was not found."
                )
            if (!isDailyManualSaleTransaction(existing)) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "This transaction is not a Daily Manual Sales entry and cannot be edited here."
                )
            }
            val newProduct = productDao.getProductById(newProductId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "Selected gas product was not found."
                )

            val candidate = existing.copy(
                businessDate = cleanDate,
                productId = newProductId,
                quantity = newQuantity,
                notes = cleanRemarks
            )

            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val simulatedTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).map { tx ->
                if (tx.id == transactionId) candidate else tx
            }

            val affectedProductIds = setOf(existing.productId, newProductId)
            for (productId in affectedProductIds) {
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(
                    productId = productId,
                    openings = openings,
                    transactions = simulatedTxs
                )
                if (storeFull < 0 || storeEmpty < 0) {
                    val productName = productDao.getProductById(productId)?.name ?: "Product #$productId"
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Updating $productName to $newQuantity would result in negative Store stock (Full=$storeFull, Empty=$storeEmpty)."
                    )
                }
            }

            txDao.update(candidate)
            updatedEntity = candidate

            dailyDao.getEntryByLinkedTxId(transactionId)?.let { linkedEntry ->
                val (cat, brand, gasType) = DailyManualCatalog.inferCatalogSpec(newProduct, linkedEntry.brand)
                dailyDao.updateEntry(
                    linkedEntry.copy(
                        businessDate = cleanDate,
                        category = cat.name,
                        brand = brand,
                        gasType = gasType,
                        productId = newProduct.id,
                        productName = newProduct.name,
                        quantity = newQuantity,
                        remarks = cleanRemarks,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }

            DailyManualSalesResult.Success(
                message = "Updated Daily Manual Sale: $newQuantity × ${newProduct.name} ($cleanDate).",
                affectedTransactions = listOf(candidate)
            )
        }

        val pushed = updatedEntity
        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && pushed != null && sync != null) {
            runCatching { sync.pushTransactionUpdate(pushed) }
        }
        return localResult
    }

    suspend fun deleteDailyManualSaleAtomic(
        actor: UserAccountEntity?,
        transactionId: Long
    ): DailyManualSalesResult {
        requireActiveAdmin(actor, "DELETE_DAILY_MANUAL_SALE", "")?.let { return it }

        var deletedRemoteId: String? = null
        val localResult = db.withTransaction {
            val existing = txDao.getTransactionById(transactionId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "Daily Manual Sales entry was not found."
                )
            if (!isDailyManualSaleTransaction(existing)) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "This transaction is not a Daily Manual Sales entry and cannot be deleted here."
                )
            }

            val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
            val remainingTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).filter { it.id != transactionId }
            val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(
                productId = existing.productId,
                openings = openings,
                transactions = remainingTxs
            )
            if (storeFull < 0 || storeEmpty < 0) {
                return@withTransaction DailyManualSalesResult.InsufficientStock(
                    title = "Cannot Delete Entry",
                    message = "Deleting this entry would result in negative Store stock (Full=$storeFull, Empty=$storeEmpty)."
                )
            }

            val productName = productDao.getProductById(existing.productId)?.name ?: "Product"
            deletedRemoteId = existing.remoteId
            dailyDao.getEntryByLinkedTxId(transactionId)?.let { dailyDao.deleteEntryById(it.id) }
            txDao.deleteById(transactionId)
            DailyManualSalesResult.Success(
                message = "Deleted ${existing.quantity} × $productName (${existing.businessDate}) and restored Store stock.",
                affectedTransactions = listOf(existing)
            )
        }

        val remoteId = deletedRemoteId
        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && remoteId != null && sync != null) {
            runCatching { sync.deleteCloudTransaction(remoteId) }
        }
        return localResult
    }

    private fun mergeCatalogLines(lines: List<DailyManualCatalogLineInput>): List<DailyManualCatalogLineInput> {
        return lines
            .map { line ->
                line.copy(
                    brand = line.brand.trim(),
                    gasType = DailyManualCatalog.normalizeGasType(line.category, line.gasType)
                )
            }
            .groupBy {
                Triple(
                    it.category,
                    it.brand.lowercase(),
                    it.gasType.lowercase()
                )
            }
            .values
            .map { grouped ->
                val first = grouped.first()
                first.copy(
                    quantity = grouped.sumOf { it.quantity },
                    explicitProductId = grouped.firstNotNullOfOrNull { it.explicitProductId }
                )
            }
    }

    companion object {
        const val REMOTE_ID_PREFIX = "DMS_"
        const val RETURN_REMOTE_ID_PREFIX = "DMS_RET_"
        const val SETTLEMENT_REMOTE_ID_PREFIX = "DMS_SET_"
        const val VEHICLE_NIGHT_SALE_PREFIX = "VNC_SALE_"
        const val VEHICLE_NIGHT_ECOL_PREFIX = "VNC_ECOL_"
        const val VEHICLE_NIGHT_ERET_PREFIX = "VNC_ERET_"
        const val VEHICLE_CLOSING_KEY_PREFIX = "VCLOSING_"
        const val DAILY_MANUAL_SALES_LABEL = "Daily Manual Sales"
        const val DAILY_MANUAL_RETURN_LABEL = "Daily Manual Return"
        const val DAILY_MANUAL_SETTLEMENT_LABEL = "Daily Manual Pending Return"
        const val NIGHT_CLOSING_SALES_LABEL = "Night Sales Report"
        const val NIGHT_CLOSING_COLLECT_LABEL = "Customer Empty Collection"
        const val NIGHT_CLOSING_STORE_RETURN_LABEL = "Empty Returned to Main Store"
        const val MAX_DAILY_QUANTITY = 100_000
        const val MIN_CORRECTION_REASON_LENGTH = 3

        fun vehicleClosingKey(businessDate: String, staffId: Long, vehicleId: Long): String =
            "${VEHICLE_CLOSING_KEY_PREFIX}${businessDate}_${staffId}_${vehicleId}"

        fun isDailyManualSaleTransaction(tx: StockTransactionEntity): Boolean {
            val rid = tx.remoteId ?: return false
            return (tx.type == TransactionType.STORE_FULL_DISPATCH_DIRECT && rid.startsWith(REMOTE_ID_PREFIX)) ||
                (tx.type == TransactionType.STORE_EMPTY_INWARD &&
                    (rid.startsWith(RETURN_REMOTE_ID_PREFIX) || rid.startsWith(SETTLEMENT_REMOTE_ID_PREFIX))) ||
                (tx.type == TransactionType.VEHICLE_CUSTOMER_SALE && rid.startsWith(VEHICLE_NIGHT_SALE_PREFIX)) ||
                (tx.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER && rid.startsWith(VEHICLE_NIGHT_ECOL_PREFIX)) ||
                (tx.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE &&
                    (rid.startsWith(VEHICLE_NIGHT_ERET_PREFIX) || rid.startsWith(SETTLEMENT_REMOTE_ID_PREFIX)))
        }

        fun canViewDailyManualSales(role: UserRole?): Boolean =
            role == UserRole.ADMIN || role == UserRole.OWNER_VIEW || role == UserRole.SUPERVISOR

        fun canWriteDailyManualSales(role: UserRole?): Boolean =
            role == UserRole.ADMIN
    }
}
