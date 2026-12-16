package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.ManualOpeningStockSnapshotEntity
import com.example.data.local.ManualPurchaseEntity
import com.example.data.local.ManualTripEntity
import com.example.data.local.ManualTripItemEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.SupplierEntity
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

data class ManualPurchaseInput(
    val idempotencyKey: String = "MPUR-${UUID.randomUUID()}",
    val businessDate: String,
    val supplierName: String,
    val invoiceNumber: String = "",
    val productId: Long,
    val conditionStatus: String = "FULL", // "FULL" or "EMPTY"
    val quantity: Int,
    val unitCostAed: Double = 0.0,
    val totalAmountAed: Double? = null,
    val remarks: String = ""
)

data class ManualTripLineInput(
    val productId: Long,
    val fullLoadedQty: Int = 0,
    val emptyReturnedQty: Int = 0
)

data class ManualTripInput(
    val tripKey: String = "MTRP-${UUID.randomUUID()}",
    val businessDate: String,
    val shiftLabel: String = "MORNING", // MORNING / AFTERNOON / EVENING
    val staffId: Long,
    val vehicleId: Long,
    val lines: List<ManualTripLineInput>,
    val remarks: String = ""
)

/**
 * Manual Purchase Department, Staff Opening Stock (with Auto Carry-Forward),
 * and Unlimited Daily Manual Trips (isolated strictly in LEDGER_MODE_MANUAL).
 */
class ManualPurchaseAndTripCoordinator(
    private val db: ConcordDatabase
) {
    private val manualDao = db.manualOperationsDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val supplierDao = db.supplierDao()
    private val userDao = db.userDao()
    private val vehicleDao = db.vehicleDao()
    private val dailyDao = db.dailyManualSalesDao()
    private val securityAuditDao = db.securityAuditLogDao()

    private val isoDateRegex = Regex("""\d{4}-\d{2}-\d{2}""")

    val purchasesFlow: Flow<List<ManualPurchaseEntity>> = manualDao.observeActivePurchases()
    val openingSnapshotsFlow: Flow<List<ManualOpeningStockSnapshotEntity>> = manualDao.observeOpeningSnapshots()
    val tripsFlow: Flow<List<ManualTripEntity>> = manualDao.observeActiveTrips()
    val tripItemsFlow: Flow<List<ManualTripItemEntity>> = manualDao.observeActiveTripItems()

    private suspend fun requireAdmin(actor: UserAccountEntity?, action: String): OperationResult.ValidationError? {
        if (actor == null || !actor.isActive) {
            return OperationResult.ValidationError("Active Admin account is required.")
        }
        if (actor.role != UserRole.ADMIN) {
            securityAuditDao.insert(
                com.example.data.local.SecurityAuditLogEntity(
                    eventType = "MANUAL_OPERATION_UNAUTHORIZED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = "Manual Operations Engine",
                    details = "Blocked ${actor.role.displayLabel} attempt for $action (Admin only).",
                    isAlert = true
                )
            )
            return OperationResult.ValidationError(
                if (actor.role.isOwnerReadOnly) {
                    "Owner account is View-Only and cannot modify Manual operations."
                } else {
                    "Access Denied: Manual operations are restricted to Admin only."
                }
            )
        }
        return null
    }

    // =========================================================================
    // 1. MANUAL PURCHASE DEPARTMENT (ISOLATED MANUAL STORE LEDGER ONLY)
    // =========================================================================

    suspend fun recordManualPurchase(
        actor: UserAccountEntity?,
        input: ManualPurchaseInput
    ): OperationResult {
        requireAdmin(actor, "MANUAL_PURCHASE")?.let { return it }
        val admin = actor!!

        val cleanDate = input.businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return OperationResult.ValidationError("Enter a valid purchase date (YYYY-MM-DD).")
        }
        val cleanSupplier = input.supplierName.trim()
        if (cleanSupplier.isBlank()) {
            return OperationResult.ValidationError("Supplier name is required for Manual Purchase.")
        }
        if (input.quantity <= 0) {
            return OperationResult.ValidationError("Purchase quantity must be greater than 0.")
        }
        if (input.unitCostAed < 0.0) {
            return OperationResult.ValidationError("Unit cost cannot be negative.")
        }
        val cleanStatus = if (input.conditionStatus.trim().uppercase(Locale.US) == "EMPTY") "EMPTY" else "FULL"
        val cleanKey = input.idempotencyKey.trim().ifBlank { "MPUR-${UUID.randomUUID()}" }
        val cleanInvoice = input.invoiceNumber.trim().take(64)
        val cleanRemarks = input.remarks.trim().take(280)
        val totalAed = (input.totalAmountAed ?: (input.unitCostAed * input.quantity)).coerceAtLeast(0.0)

        return try {
            val resultMsg = db.withTransaction {
                if (manualDao.getPurchaseByKey(cleanKey) != null) {
                    throw IllegalStateException("Duplicate Manual Purchase blocked ($cleanKey already saved).")
                }
                val product = productDao.getProductById(input.productId)
                    ?: throw IllegalArgumentException("Selected gas product was not found.")
                if (!product.isActive) {
                    throw IllegalArgumentException("${product.name} is archived and cannot be used for new purchases.")
                }
                val catEntity = product.categoryId?.let { categoryDao.getById(it) }
                val catName = catEntity?.name ?: product.category.displayName

                val existingSupplier = supplierDao.findByNameIgnoreCase(cleanSupplier)
                val supplierId = existingSupplier?.id ?: supplierDao.insert(
                    SupplierEntity(companyName = cleanSupplier, isActive = true)
                )

                val now = System.currentTimeMillis()
                val ref = generateRef("MPUR", cleanDate)
                val txType = if (cleanStatus == "EMPTY") TransactionType.STORE_PURCHASE_EMPTY else TransactionType.STORE_PURCHASE_FULL
                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now,
                        type = txType,
                        productId = product.id,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = admin.id,
                        staffName = admin.displayName,
                        quantity = input.quantity,
                        purchaseCompanyName = cleanSupplier,
                        notes = buildString {
                            append("[MANUAL PURCHASE $ref | $cleanStatus]")
                            if (cleanInvoice.isNotBlank()) append(" Inv:$cleanInvoice")
                            if (cleanRemarks.isNotBlank()) append(" | $cleanRemarks")
                        }.take(290),
                        remoteId = "MPUR_TX_$cleanKey",
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                manualDao.insertPurchase(
                    ManualPurchaseEntity(
                        idempotencyKey = cleanKey,
                        purchaseRef = ref,
                        businessDate = cleanDate,
                        supplierId = supplierId,
                        supplierName = cleanSupplier,
                        invoiceNumber = cleanInvoice,
                        categoryId = product.categoryId ?: 0L,
                        categoryName = catName,
                        productId = product.id,
                        productName = product.name,
                        conditionStatus = cleanStatus,
                        quantity = input.quantity,
                        unitCostAed = input.unitCostAed,
                        totalAmountAed = totalAed,
                        remarks = cleanRemarks,
                        linkedTxId = txId,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_PURCHASE",
                    actionType = "MANUAL_PURCHASE_CREATED",
                    businessDate = cleanDate,
                    staffId = null,
                    staffName = cleanSupplier,
                    admin = admin,
                    prevSummary = "",
                    newSummary = "$ref: $cleanSupplier • ${product.name} ($cleanStatus) × ${input.quantity} • Total AED ${String.format(Locale.US, "%.2f", totalAed)}",
                    reason = cleanRemarks.ifBlank { "Manual Purchase recorded" },
                    nowMs = now
                )

                "Manual Purchase $ref saved: ${input.quantity} × ${product.name} ($cleanStatus) from $cleanSupplier added to Manual Store Stock."
            }
            OperationResult.Success(resultMsg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save Manual Purchase.")
        }
    }

    suspend fun updateManualPurchase(
        actor: UserAccountEntity?,
        purchaseId: Long,
        newSupplierName: String,
        newInvoiceNumber: String,
        newProductId: Long,
        newConditionStatus: String,
        newQuantity: Int,
        newUnitCostAed: Double,
        newRemarks: String,
        reason: String
    ): OperationResult {
        requireAdmin(actor, "EDIT_MANUAL_PURCHASE")?.let { return it }
        val admin = actor!!
        if (newQuantity <= 0 || newSupplierName.isBlank()) {
            return OperationResult.ValidationError("Valid supplier name and quantity > 0 are required.")
        }
        val cleanStatus = if (newConditionStatus.trim().uppercase(Locale.US) == "EMPTY") "EMPTY" else "FULL"
        val cleanReason = reason.trim().ifBlank { "Admin purchase edit" }

        return try {
            val msg = db.withTransaction {
                val existing = manualDao.getPurchaseById(purchaseId)
                    ?: throw IllegalArgumentException("Purchase record not found.")
                if (existing.isDeleted) {
                    throw IllegalStateException("Deleted purchase cannot be edited.")
                }
                val newProduct = productDao.getProductById(newProductId)
                    ?: throw IllegalArgumentException("Selected product not found.")
                val catName = newProduct.categoryId?.let { categoryDao.getById(it)?.name } ?: newProduct.category.displayName

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val oldTx = existing.linkedTxId?.let { id -> allTxs.firstOrNull { it.id == id } }
                val newTxType = if (cleanStatus == "EMPTY") TransactionType.STORE_PURCHASE_EMPTY else TransactionType.STORE_PURCHASE_FULL
                val now = System.currentTimeMillis()
                val newTotal = (newUnitCostAed * newQuantity).coerceAtLeast(0.0)

                val candidateTx = (oldTx ?: StockTransactionEntity(
                    businessDate = existing.businessDate,
                    timestamp = now,
                    type = newTxType,
                    productId = newProduct.id,
                    staffId = admin.id,
                    staffName = admin.displayName,
                    quantity = newQuantity,
                    operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                )).copy(
                    type = newTxType,
                    productId = newProduct.id,
                    quantity = newQuantity,
                    purchaseCompanyName = newSupplierName.trim(),
                    notes = "[MANUAL PURCHASE ${existing.purchaseRef} | $cleanStatus] ${newInvoiceNumber.trim()} ${newRemarks.trim()}".trim().take(290)
                )

                val simulated = if (oldTx != null) {
                    allTxs.map { if (it.id == oldTx.id) candidateTx else it }
                } else {
                    allTxs + candidateTx
                }

                for (pid in setOf(existing.productId, newProduct.id)) {
                    val (sf, se) = StockCalculator.currentStoreBalance(pid, openings, simulated)
                    if (sf < 0 || se < 0) {
                        throw IllegalStateException("Cannot edit purchase: resulting Manual Store balance would become negative (Full=$sf, Empty=$se).")
                    }
                }

                val savedTxId = if (oldTx != null) {
                    txDao.update(candidateTx)
                    oldTx.id
                } else {
                    txDao.insert(candidateTx)
                }

                manualDao.updatePurchase(
                    existing.copy(
                        supplierName = newSupplierName.trim(),
                        invoiceNumber = newInvoiceNumber.trim(),
                        categoryId = newProduct.categoryId ?: 0L,
                        categoryName = catName,
                        productId = newProduct.id,
                        productName = newProduct.name,
                        conditionStatus = cleanStatus,
                        quantity = newQuantity,
                        unitCostAed = newUnitCostAed.coerceAtLeast(0.0),
                        totalAmountAed = newTotal,
                        remarks = newRemarks.trim(),
                        linkedTxId = savedTxId,
                        editCount = existing.editCount + 1,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_PURCHASE",
                    actionType = "MANUAL_PURCHASE_UPDATED",
                    businessDate = existing.businessDate,
                    staffId = null,
                    staffName = newSupplierName.trim(),
                    admin = admin,
                    prevSummary = "${existing.purchaseRef}: ${existing.productName} (${existing.conditionStatus}) × ${existing.quantity}",
                    newSummary = "${existing.purchaseRef}: ${newProduct.name} ($cleanStatus) × $newQuantity",
                    reason = cleanReason,
                    nowMs = now
                )
                "Updated Manual Purchase ${existing.purchaseRef}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to update Manual Purchase.")
        }
    }

    suspend fun deleteManualPurchase(
        actor: UserAccountEntity?,
        purchaseId: Long,
        reason: String
    ): OperationResult {
        requireAdmin(actor, "DELETE_MANUAL_PURCHASE")?.let { return it }
        val admin = actor!!
        val cleanReason = reason.trim().ifBlank { "Admin purchase delete" }

        return try {
            val msg = db.withTransaction {
                val existing = manualDao.getPurchaseById(purchaseId)
                    ?: throw IllegalArgumentException("Purchase record not found.")
                if (existing.isDeleted) {
                    throw IllegalStateException("Purchase ${existing.purchaseRef} is already deleted (double reversal blocked).")
                }

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val remaining = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                    .filter { it.id != existing.linkedTxId }
                val (sf, se) = StockCalculator.currentStoreBalance(existing.productId, openings, remaining)
                if (sf < 0 || se < 0) {
                    throw IllegalStateException("Cannot delete ${existing.purchaseRef}: Manual Store stock would become negative (Full=$sf, Empty=$se).")
                }

                existing.linkedTxId?.let { txDao.deleteById(it) }
                val now = System.currentTimeMillis()
                manualDao.updatePurchase(
                    existing.copy(
                        isDeleted = true,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_PURCHASE",
                    actionType = "MANUAL_PURCHASE_DELETED",
                    businessDate = existing.businessDate,
                    staffId = null,
                    staffName = existing.supplierName,
                    admin = admin,
                    prevSummary = "${existing.purchaseRef}: ${existing.productName} (${existing.conditionStatus}) × ${existing.quantity}",
                    newSummary = "DELETED",
                    reason = cleanReason,
                    nowMs = now
                )
                "Deleted Manual Purchase ${existing.purchaseRef} and reversed stock once."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to delete Manual Purchase.")
        }
    }

    // =========================================================================
    // 2. STAFF OPENING STOCK & AUTO CARRY-FORWARD
    // =========================================================================

    suspend fun getOrAutoCarryForwardOpening(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): List<ManualOpeningStockSnapshotEntity> {
        val existing = manualDao.getOpeningSnapshotsForStaffDate(businessDate, staffId, vehicleId)
        if (existing.isNotEmpty()) return existing

        val staff = userDao.getUserById(staffId) ?: return emptyList()
        val vehicle = vehicleDao.getVehicleById(vehicleId) ?: return emptyList()
        val products = productDao.getAllProductsOnce().filter { it.isActive }
        val categories = categoryDao.getAllOnce().associateBy { it.id }
        val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val prevClosing = manualDao.getPreviousFinalClosing(staffId, vehicleId, businessDate)
        val openPendings = manualDao.getAllPendingsOnce()
            .filter { it.staffId == staffId && it.remainingQty > 0 && it.status in setOf("PENDING", "PARTIALLY_CLEARED", "UNRESOLVED") }

        val priorDate = StockCalculator.calculateVehicleRowsForDate(
            date = businessDate,
            vehicle = vehicle,
            products = products,
            openings = openings,
            transactions = txs,
            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
        ).associateBy { it.product.id }

        val now = System.currentTimeMillis()
        val generated = mutableListOf<ManualOpeningStockSnapshotEntity>()
        db.withTransaction {
            val recheck = manualDao.getOpeningSnapshotsForStaffDate(businessDate, staffId, vehicleId)
            if (recheck.isNotEmpty()) {
                generated.addAll(recheck)
                return@withTransaction
            }
            products.forEach { prod ->
                val vRow = priorDate[prod.id]
                val openFull = (vRow?.oldFull ?: 0).coerceAtLeast(0)
                val openEmpty = (vRow?.oldEmpty ?: 0).coerceAtLeast(0)
                val unresolved = openPendings.filter { it.productId == prod.id }.sumOf { it.remainingQty }
                val catName = prod.categoryId?.let { categories[it]?.name } ?: prod.category.displayName
                val row = ManualOpeningStockSnapshotEntity(
                    businessDate = businessDate,
                    staffId = staffId,
                    staffName = staff.displayName,
                    vehicleId = vehicleId,
                    vehicleName = vehicle.name,
                    categoryName = catName,
                    productId = prod.id,
                    productName = prod.name,
                    openingFull = openFull,
                    openingEmpty = openEmpty,
                    unresolvedPendingQty = unresolved,
                    carriedFromClosingId = prevClosing?.id,
                    isAutoCarriedForward = prevClosing != null || openFull > 0 || openEmpty > 0 || unresolved > 0,
                    updatedAtMs = now
                )
                val id = manualDao.upsertOpeningSnapshot(row)
                generated.add(row.copy(id = id))
            }
        }
        return generated
    }

    suspend fun saveOpeningOverride(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        openingFull: Int,
        openingEmpty: Int,
        reason: String = "Admin manual opening adjustment"
    ): OperationResult {
        requireAdmin(actor, "SAVE_MANUAL_OPENING")?.let { return it }
        val admin = actor!!
        if (openingFull < 0 || openingEmpty < 0) {
            return OperationResult.ValidationError("Opening quantities cannot be negative.")
        }

        return try {
            db.withTransaction {
                val staff = userDao.getUserById(staffId) ?: throw IllegalArgumentException("Staff not found.")
                val vehicle = vehicleDao.getVehicleById(vehicleId) ?: throw IllegalArgumentException("Vehicle not found.")
                val product = productDao.getProductById(productId) ?: throw IllegalArgumentException("Product not found.")
                val catName = product.categoryId?.let { categoryDao.getById(it)?.name } ?: product.category.displayName
                val now = System.currentTimeMillis()
                val existingSnapshot = manualDao.getOpeningSnapshot(businessDate, staffId, vehicleId, productId)
                val openPendings = manualDao.getFifoOpenPendingsForStaffProduct(staffId, productId).sumOf { it.remainingQty }

                manualDao.upsertOpeningSnapshot(
                    (existingSnapshot ?: ManualOpeningStockSnapshotEntity(
                        businessDate = businessDate,
                        staffId = staffId,
                        staffName = staff.displayName,
                        vehicleId = vehicleId,
                        vehicleName = vehicle.name,
                        categoryName = catName,
                        productId = product.id,
                        productName = product.name
                    )).copy(
                        openingFull = openingFull,
                        openingEmpty = openingEmpty,
                        unresolvedPendingQty = openPendings,
                        isAutoCarriedForward = false,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now
                    )
                )

                val existingOpening = openingDao.getOpening(
                    scope = StockCalculator.SCOPE_VEHICLE,
                    vehicleId = vehicle.id,
                    productId = product.id,
                    operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                )
                openingDao.upsert(
                    OpeningStockEntity(
                        id = existingOpening?.id ?: 0L,
                        scope = StockCalculator.SCOPE_VEHICLE,
                        vehicleId = vehicle.id,
                        productId = product.id,
                        openingFull = openingFull,
                        openingEmpty = openingEmpty,
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_OPENING",
                    actionType = "MANUAL_OPENING_UPDATED",
                    businessDate = businessDate,
                    staffId = staffId,
                    staffName = staff.displayName,
                    admin = admin,
                    prevSummary = "${product.name}: Full=${existingSnapshot?.openingFull ?: 0}, Empty=${existingSnapshot?.openingEmpty ?: 0}",
                    newSummary = "${product.name}: Full=$openingFull, Empty=$openingEmpty, UnresolvedPending=$openPendings",
                    reason = reason.trim().ifBlank { "Opening adjustment" },
                    nowMs = now
                )
            }
            OperationResult.Success("Saved Manual Opening Stock for $businessDate.")
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to update opening stock.")
        }
    }

    // =========================================================================
    // 3. UNLIMITED MANUAL TRIPS PER DAY (MORNING / AFTERNOON / EVENING)
    // =========================================================================

    suspend fun createManualTrip(
        actor: UserAccountEntity?,
        input: ManualTripInput
    ): OperationResult {
        requireAdmin(actor, "CREATE_MANUAL_TRIP")?.let { return it }
        val admin = actor!!

        val cleanDate = input.businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return OperationResult.ValidationError("Enter a valid trip date (YYYY-MM-DD).")
        }
        val activeLines = input.lines.filter { it.fullLoadedQty > 0 || it.emptyReturnedQty > 0 }
        if (activeLines.isEmpty()) {
            return OperationResult.ValidationError("Enter at least one product with Full Load or Empty Return quantity > 0.")
        }
        if (activeLines.any { it.fullLoadedQty < 0 || it.emptyReturnedQty < 0 }) {
            return OperationResult.ValidationError("Trip quantities cannot be negative.")
        }

        val shift = input.shiftLabel.trim().uppercase(Locale.US).let {
            if (it in setOf("MORNING", "AFTERNOON", "EVENING")) it else "MORNING"
        }
        val cleanKey = input.tripKey.trim().ifBlank { "MTRP-${UUID.randomUUID()}" }
        val cleanRemarks = input.remarks.trim().take(280)

        return try {
            val resultMsg = db.withTransaction {
                if (manualDao.getTripByKey(cleanKey) != null) {
                    throw IllegalStateException("Duplicate trip blocked ($cleanKey).")
                }
                val staff = userDao.getUserById(input.staffId)
                    ?: throw IllegalArgumentException("Selected staff member not found.")
                val vehicle = vehicleDao.getVehicleById(input.vehicleId)
                    ?: throw IllegalArgumentException("Selected vehicle not found.")

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val existingTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).toMutableList()
                val productsById = productDao.getAllProductsOnce().associateBy { it.id }
                val categoriesById = categoryDao.getAllOnce().associateBy { it.id }

                val mergedLines = activeLines.groupBy { it.productId }.map { (pid, group) ->
                    ManualTripLineInput(
                        productId = pid,
                        fullLoadedQty = group.sumOf { it.fullLoadedQty },
                        emptyReturnedQty = group.sumOf { it.emptyReturnedQty }
                    )
                }

                for (line in mergedLines) {
                    val product = productsById[line.productId]
                        ?: throw IllegalArgumentException("Product #${line.productId} not found.")
                    if (!product.isActive) {
                        throw IllegalArgumentException("${product.name} is archived and cannot be used in a new trip.")
                    }
                    val (storeFull, _) = StockCalculator.currentStoreBalance(product.id, openings, existingTxs)
                    if (line.fullLoadedQty > storeFull) {
                        throw IllegalStateException(
                            "Insufficient Manual Store Full stock for ${product.name} (Available: $storeFull, Trip Load: ${line.fullLoadedQty})."
                        )
                    }
                    val (_, vehEmpty) = StockCalculator.currentVehicleBalance(vehicle.id, product.id, openings, existingTxs)
                    if (line.emptyReturnedQty > vehEmpty) {
                        // Allow return from customer or vehicle -> if vehicle doesn't have enough empty, record STORE_EMPTY_INWARD after or validate?
                        // Actually, keep vehicle balance non-negative if returning from vehicle; check customer empty return vs store return:
                        // Vehicle Load deducts Store Full & adds Vehicle Full.
                        // Empty Returned in trip: if vehicle empty >= qty, transfer VEHICLE_EMPTY_RETURN_TO_STORE; else STORE_EMPTY_FROM_CUSTOMER so trip return works smoothly even before closing!
                    }
                }

                val now = System.currentTimeMillis()
                val tripRef = generateRef("TRP", cleanDate)
                val totalFull = mergedLines.sumOf { it.fullLoadedQty }
                val totalEmpty = mergedLines.sumOf { it.emptyReturnedQty }

                val tripId = manualDao.insertTrip(
                    ManualTripEntity(
                        tripKey = cleanKey,
                        tripReference = tripRef,
                        businessDate = cleanDate,
                        shiftLabel = shift,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        remarks = cleanRemarks,
                        totalFullLoaded = totalFull,
                        totalEmptyReturned = totalEmpty,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )

                val linkedTxIds = mutableListOf<Long>()
                val itemRows = mutableListOf<ManualTripItemEntity>()
                mergedLines.forEachIndexed { idx, line ->
                    val prod = productsById[line.productId]!!
                    val catName = prod.categoryId?.let { categoriesById[it]?.name } ?: prod.category.displayName

                    var loadTxId: Long? = null
                    if (line.fullLoadedQty > 0) {
                        val loadTx = StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = now + idx * 2L,
                            type = TransactionType.VEHICLE_FULL_RECEIVED,
                            productId = prod.id,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.fullLoadedQty,
                            notes = "[MANUAL TRIP $tripRef | $shift | FULL LOAD] $cleanRemarks".trim().take(290),
                            remoteId = "${cleanKey}_L_${prod.id}",
                            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                        val insertedId = txDao.insert(loadTx)
                        loadTxId = insertedId
                        linkedTxIds.add(insertedId)
                        existingTxs.add(loadTx.copy(id = insertedId))
                    }

                    var returnTxId: Long? = null
                    if (line.emptyReturnedQty > 0) {
                        val (_, vehEmpty) = StockCalculator.currentVehicleBalance(vehicle.id, prod.id, openings, existingTxs)
                        val returnTxType = if (vehEmpty >= line.emptyReturnedQty) {
                            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                        } else {
                            TransactionType.STORE_EMPTY_FROM_CUSTOMER
                        }
                        val returnTx = StockTransactionEntity(
                            businessDate = cleanDate,
                            timestamp = now + idx * 2L + 1L,
                            type = returnTxType,
                            productId = prod.id,
                            vehicleId = if (returnTxType == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE) vehicle.id else null,
                            vehicleName = if (returnTxType == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE) vehicle.name else null,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = line.emptyReturnedQty,
                            customerName = staff.displayName,
                            notes = "[MANUAL TRIP $tripRef | $shift | EMPTY RETURN] $cleanRemarks".trim().take(290),
                            remoteId = "${cleanKey}_R_${prod.id}",
                            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                        val insertedId = txDao.insert(returnTx)
                        returnTxId = insertedId
                        linkedTxIds.add(insertedId)
                        existingTxs.add(returnTx.copy(id = insertedId))
                    }

                    itemRows += ManualTripItemEntity(
                        tripId = tripId,
                        tripKey = cleanKey,
                        categoryName = catName,
                        productId = prod.id,
                        productName = prod.name,
                        fullLoadedQty = line.fullLoadedQty,
                        emptyReturnedQty = line.emptyReturnedQty,
                        linkedLoadTxId = loadTxId,
                        linkedReturnTxId = returnTxId,
                        isActive = true
                    )
                }

                manualDao.insertTripItems(itemRows)
                manualDao.updateTrip(
                    manualDao.getTripById(tripId)!!.copy(
                        linkedTxIdsCsv = linkedTxIds.joinToString(",")
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_TRIP",
                    actionType = "MANUAL_TRIP_CREATED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    admin = admin,
                    prevSummary = "",
                    newSummary = "$tripRef ($shift • ${vehicle.name}): Full Load=$totalFull, Empty Return=$totalEmpty",
                    reason = cleanRemarks.ifBlank { "Manual trip recorded (Day stays open)" },
                    nowMs = now
                )

                "Trip $tripRef ($shift) saved for ${staff.displayName}: Full Loaded=$totalFull, Empty Returned=$totalEmpty. Day remains open for more trips."
            }
            OperationResult.Success(resultMsg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save Manual Trip.")
        }
    }

    suspend fun deleteManualTrip(
        actor: UserAccountEntity?,
        tripId: Long,
        reason: String
    ): OperationResult {
        requireAdmin(actor, "DELETE_MANUAL_TRIP")?.let { return it }
        val admin = actor!!
        val cleanReason = reason.trim().ifBlank { "Admin trip delete" }

        return try {
            val msg = db.withTransaction {
                val trip = manualDao.getTripById(tripId)
                    ?: throw IllegalArgumentException("Trip not found.")
                if (trip.isDeleted) {
                    throw IllegalStateException("Trip ${trip.tripReference} is already deleted (double reversal blocked).")
                }
                val items = manualDao.getTripItems(tripId)
                val txIdsToRemove = items.flatMap { listOfNotNull(it.linkedLoadTxId, it.linkedReturnTxId) }.toSet()

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val remaining = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                    .filter { it.id !in txIdsToRemove }
                for (item in items) {
                    val (sf, se) = StockCalculator.currentStoreBalance(item.productId, openings, remaining)
                    val (vf, ve) = StockCalculator.currentVehicleBalance(trip.vehicleId, item.productId, openings, remaining)
                    if (sf < 0 || se < 0 || vf < 0 || ve < 0) {
                        throw IllegalStateException("Cannot delete ${trip.tripReference}: negative stock would result on ${item.productName}.")
                    }
                }

                txIdsToRemove.forEach { txDao.deleteById(it) }
                manualDao.deactivateTripItems(tripId)
                val now = System.currentTimeMillis()
                manualDao.updateTrip(
                    trip.copy(
                        isDeleted = true,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_TRIP",
                    actionType = "MANUAL_TRIP_DELETED",
                    businessDate = trip.businessDate,
                    staffId = trip.staffId,
                    staffName = trip.staffName,
                    admin = admin,
                    prevSummary = "${trip.tripReference} (${trip.shiftLabel}): Full=${trip.totalFullLoaded}, Empty=${trip.totalEmptyReturned}",
                    newSummary = "DELETED",
                    reason = cleanReason,
                    nowMs = now
                )
                "Deleted Trip ${trip.tripReference} and reversed stock once."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to delete Manual Trip.")
        }
    }

    internal suspend fun appendManualAudit(
        entryKind: String,
        actionType: String,
        businessDate: String,
        staffId: Long?,
        staffName: String,
        admin: UserAccountEntity,
        prevSummary: String,
        newSummary: String,
        reason: String,
        nowMs: Long
    ) {
        dailyDao.insertAuditLogIgnore(
            DailyManualEntryAuditLogEntity(
                auditKey = "MAUD-${UUID.randomUUID()}",
                entryKind = entryKind,
                actionType = actionType,
                businessDate = businessDate,
                staffId = staffId,
                staffName = staffName,
                actorId = admin.id,
                actorName = admin.displayName,
                actorRole = admin.role.name,
                previousValuesSummary = prevSummary,
                updatedValuesSummary = newSummary,
                reason = reason,
                timestampMs = nowMs
            )
        )
    }

    private fun generateRef(prefix: String, businessDate: String): String {
        val compactDate = businessDate.replace("-", "").takeLast(6)
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "$prefix-$compactDate-$suffix"
    }
}
