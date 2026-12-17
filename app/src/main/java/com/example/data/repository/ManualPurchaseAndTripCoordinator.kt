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
    // 3. SEQUENTIAL UNLIMITED MANUAL TRIPS (Trip 1, Trip 2, Trip 3... — Staff & Admin)
    // =========================================================================

    suspend fun getNextTripNumber(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): Int {
        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate) || staffId <= 0L || vehicleId <= 0L) return 1
        return manualDao.getMaxTripNumberForStaffVehicleDate(cleanDate, staffId, vehicleId) + 1
    }

    suspend fun setProductEnabledInManualTrips(
        actor: UserAccountEntity?,
        productId: Long,
        enabled: Boolean
    ): OperationResult {
        requireAdmin(actor, "CONFIGURE_MANUAL_TRIP_PRODUCTS")?.let { return it }
        val admin = actor!!
        return try {
            val msg = db.withTransaction {
                val product = productDao.getProductById(productId)
                    ?: throw IllegalArgumentException("Product #$productId not found.")
                if (product.enabledInManualTrips == enabled) {
                    return@withTransaction "${product.name} is already ${if (enabled) "enabled" else "disabled"} for Manual Trips."
                }
                productDao.update(product.copy(enabledInManualTrips = enabled))
                appendManualAudit(
                    entryKind = "PRODUCT_CUSTOMIZATION",
                    actionType = "MANUAL_TRIP_PRODUCT_TOGGLED",
                    businessDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
                    staffId = null,
                    staffName = "Product Master",
                    admin = admin,
                    prevSummary = "${product.name}: enabledInManualTrips=${product.enabledInManualTrips}",
                    newSummary = "${product.name}: enabledInManualTrips=$enabled",
                    reason = "Admin Manual Trip product customization",
                    nowMs = System.currentTimeMillis()
                )
                "${product.name} ${if (enabled) "enabled" else "disabled"} in Manual Trips & Staff selection."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to update product visibility.")
        }
    }

    suspend fun createManualTrip(
        actor: UserAccountEntity?,
        input: ManualTripInput
    ): OperationResult {
        if (actor == null || !actor.isActive) {
            return OperationResult.ValidationError("Active Admin or Staff account is required to record a Manual Trip.")
        }
        val isStaff = actor.role == UserRole.STAFF
        val isAdmin = actor.role == UserRole.ADMIN
        if (!isAdmin && !isStaff) {
            securityAuditDao.insert(
                com.example.data.local.SecurityAuditLogEntity(
                    eventType = "MANUAL_OPS_UNAUTHORIZED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = "Manual Operations Engine",
                    details = "Blocked ${actor.role.displayLabel} attempt to create Manual Trip.",
                    isAlert = true
                )
            )
            return OperationResult.ValidationError("Access Denied: ${actor.role.displayLabel} has read-only access and cannot create Manual Trips.")
        }

        val cleanDate = input.businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return OperationResult.ValidationError("Enter a valid trip date (YYYY-MM-DD).")
        }
        val activeLines = input.lines.filter { it.fullLoadedQty > 0 || it.emptyReturnedQty > 0 }
        if (activeLines.isEmpty()) {
            return OperationResult.ValidationError("Enter at least one product with Empty Unloaded or Full Loaded quantity > 0.")
        }
        if (activeLines.any { it.fullLoadedQty < 0 || it.emptyReturnedQty < 0 }) {
            return OperationResult.ValidationError("Trip quantities cannot be negative.")
        }

        val cleanKey = input.tripKey.trim().ifBlank { "MTRP-${UUID.randomUUID()}" }
        val cleanRemarks = input.remarks.trim().take(280)

        return try {
            val resultMsg = db.withTransaction {
                if (manualDao.getTripByKey(cleanKey) != null) {
                    throw IllegalStateException("Duplicate trip blocked ($cleanKey).")
                }
                val targetStaffId = if (isStaff) actor.id else input.staffId
                val staff = userDao.getUserById(targetStaffId)
                    ?: throw IllegalArgumentException("Selected staff member not found.")
                if (isStaff && input.staffId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record Manual Trips for their own account.")
                }
                val vehicle = vehicleDao.getVehicleById(input.vehicleId)
                    ?: throw IllegalArgumentException("Selected vehicle not found.")
                if (isStaff && vehicle.staffUserId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record Manual Trips for their own assigned vehicle.")
                }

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
                    if (isStaff && !product.enabledInManualTrips) {
                        throw IllegalStateException("${product.name} is disabled by Admin for Manual Trips.")
                    }
                    val (storeFull, _) = StockCalculator.currentStoreBalance(product.id, openings, existingTxs)
                    if (line.fullLoadedQty > storeFull) {
                        throw IllegalStateException(
                            "Insufficient Manual Store Full stock for ${product.name} (Available: $storeFull, Trip Load: ${line.fullLoadedQty})."
                        )
                    }
                }

                val now = System.currentTimeMillis()
                val nextTripNumber = manualDao.getMaxTripNumberForStaffVehicleDate(cleanDate, staff.id, vehicle.id) + 1
                val tripLabel = "Trip $nextTripNumber"
                val tripRef = "TRP-$nextTripNumber-${cleanDate.replace("-", "").takeLast(4)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"
                val totalFull = mergedLines.sumOf { it.fullLoadedQty }
                val totalEmpty = mergedLines.sumOf { it.emptyReturnedQty }

                val tripId = manualDao.insertTrip(
                    ManualTripEntity(
                        tripKey = cleanKey,
                        tripReference = tripRef,
                        businessDate = cleanDate,
                        shiftLabel = "TRIP_$nextTripNumber",
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        remarks = cleanRemarks,
                        totalFullLoaded = totalFull,
                        totalEmptyReturned = totalEmpty,
                        createdByAdminId = actor.id,
                        createdByAdminName = actor.displayName,
                        updatedByAdminId = actor.id,
                        updatedByAdminName = actor.displayName,
                        createdAtMs = now,
                        updatedAtMs = now,
                        tripNumber = nextTripNumber,
                        saveStatus = "SAVED",
                        createdByRole = actor.role.name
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
                            notes = "[MANUAL $tripLabel ($tripRef) | FULL LOAD] $cleanRemarks".trim().take(290),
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
                            notes = "[MANUAL $tripLabel ($tripRef) | EMPTY UNLOAD] $cleanRemarks".trim().take(290),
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
                    admin = actor,
                    prevSummary = "",
                    newSummary = "$tripLabel ($tripRef • ${vehicle.name}): Empty Unloaded=$totalEmpty, Full Loaded=$totalFull",
                    reason = cleanRemarks.ifBlank { "Manual $tripLabel recorded by ${actor.role.displayLabel}" },
                    nowMs = now
                )

                "$tripLabel ($tripRef) saved for ${staff.displayName}: Empty Unloaded=$totalEmpty, Full Loaded=$totalFull. Ready for Trip ${nextTripNumber + 1}."
            }
            OperationResult.Success(resultMsg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save Manual Trip.")
        }
    }

    /**
     * Admin-only authorized edit/correction of an existing Manual Trip with complete audit trail.
     * Reverses prior linked stock transactions and posts corrected lines atomically without double-counting.
     */
    suspend fun updateManualTrip(
        actor: UserAccountEntity?,
        tripId: Long,
        updatedLines: List<ManualTripLineInput>,
        newRemarks: String,
        correctionReason: String
    ): OperationResult {
        requireAdmin(actor, "EDIT_MANUAL_TRIP")?.let { return it }
        val admin = actor!!
        val cleanReason = correctionReason.trim()
        if (cleanReason.isBlank()) {
            return OperationResult.ValidationError("Audit correction reason is required to edit a Manual Trip.")
        }
        val activeLines = updatedLines.filter { it.fullLoadedQty > 0 || it.emptyReturnedQty > 0 }
        if (activeLines.isEmpty()) {
            return OperationResult.ValidationError("At least one product line with Full Loaded or Empty Unloaded > 0 is required.")
        }
        if (activeLines.any { it.fullLoadedQty < 0 || it.emptyReturnedQty < 0 }) {
            return OperationResult.ValidationError("Trip quantities cannot be negative.")
        }

        return try {
            val msg = db.withTransaction {
                val trip = manualDao.getTripById(tripId)
                    ?: throw IllegalArgumentException("Manual Trip #$tripId not found.")
                if (trip.isDeleted) {
                    throw IllegalStateException("Cannot edit a deleted Manual Trip.")
                }

                val oldTxIds = trip.linkedTxIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val baseTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                    .filter { it.id !in oldTxIds }
                    .toMutableList()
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
                    val prod = productsById[line.productId]
                        ?: throw IllegalArgumentException("Product #${line.productId} not found.")
                    val (storeFull, _) = StockCalculator.currentStoreBalance(prod.id, openings, baseTxs)
                    if (line.fullLoadedQty > storeFull) {
                        throw IllegalStateException("Insufficient Store Full stock for ${prod.name} (Available: $storeFull, Requested: ${line.fullLoadedQty}).")
                    }
                }

                // Remove old linked transactions and deactivate old items
                oldTxIds.forEach { txDao.deleteById(it) }
                manualDao.deactivateTripItems(trip.id)

                val now = System.currentTimeMillis()
                val editSeq = trip.editCount + 1
                val cleanRemarks = newRemarks.trim().take(280)
                val newLinkedTxIds = mutableListOf<Long>()
                val newItemRows = mutableListOf<ManualTripItemEntity>()

                mergedLines.forEachIndexed { idx, line ->
                    val prod = productsById[line.productId]!!
                    val catName = prod.categoryId?.let { categoriesById[it]?.name } ?: prod.category.displayName

                    var loadTxId: Long? = null
                    if (line.fullLoadedQty > 0) {
                        val loadTx = StockTransactionEntity(
                            businessDate = trip.businessDate,
                            timestamp = now + idx * 2L,
                            type = TransactionType.VEHICLE_FULL_RECEIVED,
                            productId = prod.id,
                            vehicleId = trip.vehicleId,
                            vehicleName = trip.vehicleName,
                            staffId = trip.staffId,
                            staffName = trip.staffName,
                            quantity = line.fullLoadedQty,
                            notes = "[MANUAL Trip ${trip.tripNumber} (${trip.tripReference}) EDIT#$editSeq | FULL LOAD] $cleanRemarks".trim().take(290),
                            remoteId = "${trip.tripKey}_E${editSeq}_L_${prod.id}",
                            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                        val id = txDao.insert(loadTx)
                        loadTxId = id
                        newLinkedTxIds.add(id)
                        baseTxs.add(loadTx.copy(id = id))
                    }

                    var returnTxId: Long? = null
                    if (line.emptyReturnedQty > 0) {
                        val (_, vehEmpty) = StockCalculator.currentVehicleBalance(trip.vehicleId, prod.id, openings, baseTxs)
                        val returnTxType = if (vehEmpty >= line.emptyReturnedQty) {
                            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                        } else {
                            TransactionType.STORE_EMPTY_FROM_CUSTOMER
                        }
                        val returnTx = StockTransactionEntity(
                            businessDate = trip.businessDate,
                            timestamp = now + idx * 2L + 1L,
                            type = returnTxType,
                            productId = prod.id,
                            vehicleId = if (returnTxType == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE) trip.vehicleId else null,
                            vehicleName = if (returnTxType == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE) trip.vehicleName else null,
                            staffId = trip.staffId,
                            staffName = trip.staffName,
                            quantity = line.emptyReturnedQty,
                            customerName = trip.staffName,
                            notes = "[MANUAL Trip ${trip.tripNumber} (${trip.tripReference}) EDIT#$editSeq | EMPTY UNLOAD] $cleanRemarks".trim().take(290),
                            remoteId = "${trip.tripKey}_E${editSeq}_R_${prod.id}",
                            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                        val id = txDao.insert(returnTx)
                        returnTxId = id
                        newLinkedTxIds.add(id)
                        baseTxs.add(returnTx.copy(id = id))
                    }

                    newItemRows += ManualTripItemEntity(
                        tripId = trip.id,
                        tripKey = trip.tripKey,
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

                // Verify Store & Vehicle balances did not become negative after edit
                val affectedProductIds = (mergedLines.map { it.productId }).toSet()
                for (pid in affectedProductIds) {
                    val (sf, se) = StockCalculator.currentStoreBalance(pid, openings, baseTxs)
                    if (sf < 0 || se < 0) {
                        throw IllegalStateException("Edit blocked: Store stock would become negative (Full=$sf, Empty=$se).")
                    }
                }

                manualDao.insertTripItems(newItemRows)
                val newTotalFull = mergedLines.sumOf { it.fullLoadedQty }
                val newTotalEmpty = mergedLines.sumOf { it.emptyReturnedQty }

                manualDao.updateTrip(
                    trip.copy(
                        totalFullLoaded = newTotalFull,
                        totalEmptyReturned = newTotalEmpty,
                        remarks = cleanRemarks,
                        linkedTxIdsCsv = newLinkedTxIds.joinToString(","),
                        editCount = editSeq,
                        saveStatus = "EDITED",
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "MANUAL_TRIP",
                    actionType = "MANUAL_TRIP_UPDATED",
                    businessDate = trip.businessDate,
                    staffId = trip.staffId,
                    staffName = trip.staffName,
                    admin = admin,
                    prevSummary = "Trip ${trip.tripNumber} (${trip.tripReference}): Full=${trip.totalFullLoaded}, Empty=${trip.totalEmptyReturned}",
                    newSummary = "Trip ${trip.tripNumber} (${trip.tripReference}): Full=$newTotalFull, Empty=$newTotalEmpty",
                    reason = cleanReason,
                    nowMs = now
                )
                "Updated Trip ${trip.tripNumber} (${trip.tripReference}): Full=$newTotalFull, Empty=$newTotalEmpty (Audit logged)."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to update Manual Trip.")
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
