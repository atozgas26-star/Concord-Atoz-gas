package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.ManualAllowedExchangeComboEntity
import com.example.data.local.ManualComplaintReplacementEntity
import com.example.data.local.ManualCustomerExchangeEntity
import com.example.data.local.ManualCustomerPendingEntity
import com.example.data.local.ManualFinalClosingEntity
import com.example.data.local.ManualOldEmptyCollectionEntity
import com.example.data.local.ManualOpeningStockSnapshotEntity
import com.example.data.local.ManualPendingClearanceEntity
import com.example.data.local.ManualQuarantineStockEntity
import com.example.data.local.ManualVehicleComplaintStockEntity
import com.example.data.local.ManualVehicleTransferEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ReturnShortageEvaluation(
    val expectedEmptyQty: Int,
    val returnedEmptyQty: Int,
    val shortageQty: Int,
    val excessQty: Int,
    val hasShortageWarning: Boolean,
    val warningMessage: String
)

data class CustomerPendingAllocationInput(
    val customerName: String,
    val qty: Int,
    val markUnresolved: Boolean = false
)

data class FifoClearanceSummary(
    val totalReturnedQty: Int,
    val clearedPendingQty: Int,
    val extraEmptyQty: Int,
    val clearanceDetails: List<String>
)

data class ExpectedClosingSummary(
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val expectedFull: Int,
    val expectedEmpty: Int,
    val unresolvedPendingQty: Int
)

data class SimplifiedNightClosingLineInput(
    val productId: Long,
    val fullSoldQty: Int,
    val brand: String = ""
)

data class SimplifiedClosingProductRow(
    val productId: Long,
    val productName: String,
    val categoryId: Long,
    val categoryName: String,
    val openingFull: Int,
    val openingEmpty: Int,
    val todayFullLoaded: Int,
    val todayEmptyUnloaded: Int,
    val todayEmptyCollected: Int,
    val todayOtherFullOut: Int,
    val todayOtherEmptyOut: Int,
    val todayFullAlreadySold: Int,
    val currentRemainingFull: Int,
    val currentRemainingEmpty: Int
)

/**
 * Handles Empty Return Shortage Warnings, Customer-Wise Pending + Strict FIFO Clearance,
 * Manual Vehicle-to-Vehicle Transfers, Customer Gas Type Exchanges, Complaint/Quarantine
 * Replacements, and Night Final Closing in LEDGER_MODE_MANUAL.
 */
class ManualClosingAndExceptionsCoordinator(
    private val db: ConcordDatabase
) {
    private val manualDao = db.manualOperationsDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val userDao = db.userDao()
    private val vehicleDao = db.vehicleDao()
    private val dailyDao = db.dailyManualSalesDao()
    private val securityAuditDao = db.securityAuditLogDao()

    private val isoDateRegex = Regex("""\d{4}-\d{2}-\d{2}""")

    val pendingsFlow: Flow<List<ManualCustomerPendingEntity>> = manualDao.observeAllPendings()
    val clearancesFlow: Flow<List<ManualPendingClearanceEntity>> = manualDao.observeAllClearances()
    val vehicleTransfersFlow: Flow<List<ManualVehicleTransferEntity>> = manualDao.observeActiveTransfers()
    val customerExchangesFlow: Flow<List<ManualCustomerExchangeEntity>> = manualDao.observeActiveExchanges()
    val complaintsFlow: Flow<List<ManualComplaintReplacementEntity>> = manualDao.observeActiveComplaints()
    val quarantineStockFlow: Flow<List<ManualQuarantineStockEntity>> = manualDao.observeQuarantineStock()
    val vehicleComplaintStockFlow: Flow<List<ManualVehicleComplaintStockEntity>> = manualDao.observeVehicleComplaintStock()
    val allowedExchangeCombosFlow: Flow<List<ManualAllowedExchangeComboEntity>> = manualDao.observeAllowedExchangeCombos()
    val oldEmptyCollectionsFlow: Flow<List<ManualOldEmptyCollectionEntity>> = manualDao.observeActiveOldEmptyCollections()
    val finalClosingsFlow: Flow<List<ManualFinalClosingEntity>> = manualDao.observeActiveFinalClosings()

    private suspend fun requireAdmin(actor: UserAccountEntity?, action: String): OperationResult.ValidationError? {
        if (actor == null || !actor.isActive) {
            return OperationResult.ValidationError("Active Admin account is required.")
        }
        if (actor.role != UserRole.ADMIN) {
            securityAuditDao.insert(
                com.example.data.local.SecurityAuditLogEntity(
                    eventType = "MANUAL_CLOSING_UNAUTHORIZED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = "Manual Closing Engine",
                    details = "Blocked ${actor.role.displayLabel} attempt for $action.",
                    isAlert = true
                )
            )
            return OperationResult.ValidationError("Access Denied: Only Admin can perform $action.")
        }
        return null
    }

    // =========================================================================
    // 1. EMPTY RETURN SHORTAGE WARNING + CUSTOMER PENDING + STRICT FIFO CLEARANCE
    // =========================================================================

    fun evaluateReturnShortage(
        expectedEmptyQty: Int,
        returnedEmptyQty: Int
    ): ReturnShortageEvaluation {
        val expected = expectedEmptyQty.coerceAtLeast(0)
        val returned = returnedEmptyQty.coerceAtLeast(0)
        val shortage = (expected - returned).coerceAtLeast(0)
        val excess = (returned - expected).coerceAtLeast(0)
        return ReturnShortageEvaluation(
            expectedEmptyQty = expected,
            returnedEmptyQty = returned,
            shortageQty = shortage,
            excessQty = excess,
            hasShortageWarning = shortage > 0,
            warningMessage = if (shortage > 0) {
                "Empty Return Shortage Warning: Expected $expected empties, returned $returned (Shortage: $shortage). Assign customer-wise pending or mark Unresolved Pending."
            } else {
                ""
            }
        )
    }

    /**
     * Records empty returns with Shortage Warning enforcement (creating customer-wise or
     * unresolved pending WITHOUT adding unreturned cylinders to Store Empty) AND clears
     * existing pendings strictly in FIFO order (`createdAtMs ASC, id ASC`) per Staff + Product.
     */
    suspend fun confirmEmptyReturnAndPendingWithFifo(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        expectedEmptyQty: Int,
        returnedEmptyQty: Int,
        allocations: List<CustomerPendingAllocationInput> = emptyList(),
        shortageConfirmed: Boolean = false,
        remarks: String = "",
        idempotencyKey: String = "MRET-${UUID.randomUUID()}"
    ): OperationResult {
        requireAdmin(actor, "MANUAL_EMPTY_RETURN_FIFO")?.let { return it }
        val admin = actor!!

        if (!isoDateRegex.matches(businessDate.trim())) {
            return OperationResult.ValidationError("Invalid business date (YYYY-MM-DD).")
        }
        if (returnedEmptyQty < 0 || expectedEmptyQty < 0) {
            return OperationResult.ValidationError("Quantities cannot be negative.")
        }
        val eval = evaluateReturnShortage(expectedEmptyQty, returnedEmptyQty)
        if (eval.hasShortageWarning && !shortageConfirmed) {
            return OperationResult.ValidationError(eval.warningMessage)
        }
        if (eval.shortageQty > 0) {
            val allocatedSum = allocations.sumOf { it.qty.coerceAtLeast(0) }
            if (allocatedSum != eval.shortageQty) {
                return OperationResult.ValidationError(
                    "Shortage allocation mismatch: Shortage is ${eval.shortageQty}, allocated pending total is $allocatedSum."
                )
            }
        }

        return try {
            val msg = db.withTransaction {
                if (manualDao.getClearanceByKey("${idempotencyKey}_DONE") != null) {
                    throw IllegalStateException("Duplicate return confirmation blocked ($idempotencyKey).")
                }
                val staff = userDao.getUserById(staffId) ?: throw IllegalArgumentException("Staff not found.")
                val vehicle = vehicleDao.getVehicleById(vehicleId) ?: throw IllegalArgumentException("Vehicle not found.")
                val product = productDao.getProductById(productId) ?: throw IllegalArgumentException("Product not found.")
                val catName = product.categoryId?.let { categoryDao.getById(it)?.name } ?: product.category.displayName
                val now = System.currentTimeMillis()
                val cleanRemarks = remarks.trim().take(280)

                // A. Add ONLY physically returned empties to Manual Store Empty Stock (pending shortages NEVER enter Store Empty!)
                val txRef = "MRET-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
                if (returnedEmptyQty > 0) {
                    txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate.trim(),
                            timestamp = now,
                            type = TransactionType.STORE_EMPTY_FROM_CUSTOMER,
                            productId = product.id,
                            vehicleId = null,
                            vehicleName = null,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            quantity = returnedEmptyQty,
                            customerName = staff.displayName,
                            notes = "[$txRef | Returned Empty Physical=$returnedEmptyQty] $cleanRemarks".trim().take(290),
                            remoteId = "${idempotencyKey}_RET",
                            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                    )
                }

                // B. FIFO Clearance across oldest open pendings for exact Staff + Category/Product
                var remainingToApply = returnedEmptyQty
                var clearedTotal = 0
                val fifoNotes = mutableListOf<String>()
                if (remainingToApply > 0) {
                    val fifoQueue = manualDao.getFifoOpenPendingsForStaffProduct(staff.id, product.id)
                    for ((index, pending) in fifoQueue.withIndex()) {
                        if (remainingToApply <= 0) break
                        val clearQty = minOf(remainingToApply, pending.remainingQty)
                        val newCleared = pending.clearedQty + clearQty
                        val newRemaining = (pending.remainingQty - clearQty).coerceAtLeast(0)
                        val newStatus = if (newRemaining == 0) "CLEARED" else "PARTIALLY_CLEARED"

                        manualDao.updatePending(
                            pending.copy(
                                clearedQty = newCleared,
                                remainingQty = newRemaining,
                                status = newStatus,
                                updatedAtMs = now + index
                            )
                        )
                        manualDao.insertClearance(
                            ManualPendingClearanceEntity(
                                clearanceKey = "${idempotencyKey}_FIFO_${pending.id}",
                                pendingId = pending.id,
                                pendingKey = pending.pendingKey,
                                businessDate = businessDate.trim(),
                                staffId = staff.id,
                                staffName = staff.displayName,
                                vehicleId = vehicle.id,
                                customerName = pending.customerName,
                                categoryName = catName,
                                productId = product.id,
                                productName = product.name,
                                clearedQty = clearQty,
                                extraEmptyQty = 0,
                                clearanceType = "FIFO_MATCH",
                                sourceTxRef = txRef,
                                remarks = cleanRemarks,
                                actorAdminId = admin.id,
                                actorAdminName = admin.displayName,
                                createdAtMs = now + index
                            )
                        )
                        clearedTotal += clearQty
                        remainingToApply -= clearQty
                        fifoNotes += "${pending.customerName}(${pending.businessDate}) cleared $clearQty (rem $newRemaining)"
                    }

                    if (remainingToApply > 0) {
                        manualDao.insertClearance(
                            ManualPendingClearanceEntity(
                                clearanceKey = "${idempotencyKey}_EXTRA",
                                pendingId = null,
                                pendingKey = "",
                                businessDate = businessDate.trim(),
                                staffId = staff.id,
                                staffName = staff.displayName,
                                vehicleId = vehicle.id,
                                customerName = "Extra Empty ($txRef)",
                                categoryName = catName,
                                productId = product.id,
                                productName = product.name,
                                clearedQty = 0,
                                extraEmptyQty = remainingToApply,
                                clearanceType = "EXTRA_EMPTY",
                                sourceTxRef = txRef,
                                remarks = "Returned empties exceeded open pending by $remainingToApply. $cleanRemarks".trim(),
                                actorAdminId = admin.id,
                                actorAdminName = admin.displayName,
                                createdAtMs = now + 99
                            )
                        )
                    }
                }

                // Mark idempotency sentinel clearance record if no FIFO/EXTRA row used the _DONE key
                manualDao.insertClearance(
                    ManualPendingClearanceEntity(
                        clearanceKey = "${idempotencyKey}_DONE",
                        pendingId = null,
                        pendingKey = "",
                        businessDate = businessDate.trim(),
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        customerName = "Batch Summary ($txRef)",
                        categoryName = catName,
                        productId = product.id,
                        productName = product.name,
                        clearedQty = clearedTotal,
                        extraEmptyQty = remainingToApply,
                        clearanceType = "BATCH_RECEIPT",
                        sourceTxRef = txRef,
                        remarks = "Expected=$expectedEmptyQty, Returned=$returnedEmptyQty, Shortage=${eval.shortageQty}",
                        actorAdminId = admin.id,
                        actorAdminName = admin.displayName,
                        createdAtMs = now + 100
                    )
                )

                // C. Create Customer-Wise / Unresolved Pending rows for shortage (does NOT increase Store Empty!)
                allocations.filter { it.qty > 0 }.forEachIndexed { idx, alloc ->
                    val custLabel = if (alloc.markUnresolved || alloc.customerName.isBlank()) {
                        alloc.customerName.trim().ifBlank { "Unresolved Shortage ($txRef)" }
                    } else alloc.customerName.trim()
                    val statusStr = if (alloc.markUnresolved || alloc.customerName.isBlank()) "UNRESOLVED" else "PENDING"
                    manualDao.insertPending(
                        ManualCustomerPendingEntity(
                            pendingKey = "${idempotencyKey}_P_$idx",
                            businessDate = businessDate.trim(),
                            customerName = custLabel,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            categoryName = catName,
                            productId = product.id,
                            productName = product.name,
                            originalQty = alloc.qty,
                            clearedQty = 0,
                            remainingQty = alloc.qty,
                            status = statusStr,
                            isUnresolved = statusStr == "UNRESOLVED",
                            remarks = cleanRemarks,
                            createdByAdminId = admin.id,
                            createdByAdminName = admin.displayName,
                            createdAtMs = now + idx,
                            updatedAtMs = now + idx
                        )
                    )
                }

                appendManualAudit(
                    entryKind = "MANUAL_FIFO_PENDING",
                    actionType = "MANUAL_RETURN_FIFO_PROCESSED",
                    businessDate = businessDate.trim(),
                    staffId = staff.id,
                    staffName = staff.displayName,
                    admin = admin,
                    prevSummary = "Expected=$expectedEmptyQty",
                    newSummary = "Returned=$returnedEmptyQty, FifoCleared=$clearedTotal, Extra=$remainingToApply, NewShortagePending=${eval.shortageQty} | ${fifoNotes.joinToString("; ")}",
                    reason = cleanRemarks.ifBlank { "Manual return & FIFO clearance" },
                    nowMs = now
                )

                "Processed ${product.name} return: Physical Empty +$returnedEmptyQty to Store, FIFO Cleared=$clearedTotal, Extra=$remainingToApply, New Pending=${eval.shortageQty}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to process empty return & FIFO clearance.")
        }
    }

    suspend fun settlePendingEmptyFifo(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        returnedQty: Int,
        remarks: String = "",
        idempotencyKey: String = "MFIFO-${UUID.randomUUID()}"
    ): OperationResult {
        return confirmEmptyReturnAndPendingWithFifo(
            actor = actor,
            businessDate = businessDate,
            staffId = staffId,
            vehicleId = vehicleId,
            productId = productId,
            expectedEmptyQty = 0,
            returnedEmptyQty = returnedQty,
            allocations = emptyList(),
            shortageConfirmed = true,
            remarks = remarks,
            idempotencyKey = idempotencyKey
        )
    }

    // =========================================================================
    // 2. MANUAL VEHICLE-TO-VEHICLE TRANSFER
    // =========================================================================

    suspend fun createVehicleTransfer(
        actor: UserAccountEntity?,
        businessDate: String,
        sourceVehicleId: Long,
        destVehicleId: Long,
        productId: Long,
        fullQty: Int,
        emptyQty: Int,
        remarks: String = "",
        transferKey: String = "MV2V-${UUID.randomUUID()}"
    ): OperationResult {
        requireAdmin(actor, "MANUAL_VEHICLE_TRANSFER")?.let { return it }
        val admin = actor!!
        if (sourceVehicleId == destVehicleId) {
            return OperationResult.ValidationError("Source and Destination vehicles must be different.")
        }
        if (fullQty < 0 || emptyQty < 0 || (fullQty == 0 && emptyQty == 0)) {
            return OperationResult.ValidationError("Enter Full or Empty transfer quantity > 0.")
        }

        return try {
            val msg = db.withTransaction {
                if (manualDao.getTransferByKey(transferKey) != null) {
                    throw IllegalStateException("Duplicate Vehicle Transfer blocked.")
                }
                val srcVehicle = vehicleDao.getVehicleById(sourceVehicleId) ?: throw IllegalArgumentException("Source vehicle not found.")
                val dstVehicle = vehicleDao.getVehicleById(destVehicleId) ?: throw IllegalArgumentException("Destination vehicle not found.")
                val product = productDao.getProductById(productId) ?: throw IllegalArgumentException("Product not found.")
                if (!product.isActive) throw IllegalArgumentException("${product.name} is archived.")
                val catName = product.categoryId?.let { categoryDao.getById(it)?.name } ?: product.category.displayName

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val (srcFull, srcEmpty) = StockCalculator.currentVehicleBalance(srcVehicle.id, product.id, openings, txs)
                if (fullQty > srcFull) {
                    throw IllegalStateException("Insufficient Manual Full stock on ${srcVehicle.name} (Available: $srcFull, Requested: $fullQty).")
                }
                if (emptyQty > srcEmpty) {
                    throw IllegalStateException("Insufficient Manual Empty stock on ${srcVehicle.name} (Available: $srcEmpty, Requested: $emptyQty).")
                }

                val now = System.currentTimeMillis()
                val ref = "MV2V-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
                val noteTag = "[MANUAL V2V $ref: ${srcVehicle.name} -> ${dstVehicle.name}] ${remarks.trim()}".take(280)
                val txIds = mutableListOf<Long>()

                if (fullQty > 0) {
                    txIds += txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate.trim(), timestamp = now, type = TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                            productId = product.id, vehicleId = srcVehicle.id, vehicleName = srcVehicle.name,
                            staffId = admin.id, staffName = admin.displayName, quantity = fullQty, notes = noteTag,
                            remoteId = "${transferKey}_FO", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                    )
                    txIds += txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate.trim(), timestamp = now + 1, type = TransactionType.VEHICLE_TRANSFER_FULL_IN,
                            productId = product.id, vehicleId = dstVehicle.id, vehicleName = dstVehicle.name,
                            staffId = admin.id, staffName = admin.displayName, quantity = fullQty, notes = noteTag,
                            remoteId = "${transferKey}_FI", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                    )
                }
                if (emptyQty > 0) {
                    txIds += txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate.trim(), timestamp = now + 2, type = TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                            productId = product.id, vehicleId = srcVehicle.id, vehicleName = srcVehicle.name,
                            staffId = admin.id, staffName = admin.displayName, quantity = emptyQty, notes = noteTag,
                            remoteId = "${transferKey}_EO", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                    )
                    txIds += txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate.trim(), timestamp = now + 3, type = TransactionType.VEHICLE_TRANSFER_EMPTY_IN,
                            productId = product.id, vehicleId = dstVehicle.id, vehicleName = dstVehicle.name,
                            staffId = admin.id, staffName = admin.displayName, quantity = emptyQty, notes = noteTag,
                            remoteId = "${transferKey}_EI", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                        )
                    )
                }

                manualDao.insertTransfer(
                    ManualVehicleTransferEntity(
                        transferKey = transferKey, transferRef = ref, businessDate = businessDate.trim(),
                        sourceVehicleId = srcVehicle.id, sourceVehicleName = srcVehicle.name,
                        destVehicleId = dstVehicle.id, destVehicleName = dstVehicle.name,
                        categoryName = catName, productId = product.id, productName = product.name,
                        fullQty = fullQty, emptyQty = emptyQty, remarks = remarks.trim(),
                        linkedTxIdsCsv = txIds.joinToString(","),
                        createdByAdminId = admin.id, createdByAdminName = admin.displayName,
                        updatedByAdminId = admin.id, updatedByAdminName = admin.displayName,
                        createdAtMs = now, updatedAtMs = now
                    )
                )
                appendManualAudit(
                    entryKind = "MANUAL_V2V_TRANSFER", actionType = "MANUAL_V2V_CREATED",
                    businessDate = businessDate.trim(), staffId = null, staffName = "${srcVehicle.name} -> ${dstVehicle.name}",
                    admin = admin, prevSummary = "",
                    newSummary = "$ref: ${product.name} Full=$fullQty, Empty=$emptyQty",
                    reason = remarks.trim().ifBlank { "Manual vehicle transfer" }, nowMs = now
                )
                "Manual Transfer $ref saved: ${srcVehicle.name} → ${dstVehicle.name} (Full=$fullQty, Empty=$emptyQty)."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save vehicle transfer.")
        }
    }

    suspend fun deleteVehicleTransfer(actor: UserAccountEntity?, transferId: Long, reason: String): OperationResult {
        requireAdmin(actor, "DELETE_MANUAL_TRANSFER")?.let { return it }
        val admin = actor!!
        return try {
            val msg = db.withTransaction {
                val transfer = manualDao.getTransferById(transferId) ?: throw IllegalArgumentException("Transfer not found.")
                if (transfer.isDeleted) throw IllegalStateException("Transfer already deleted.")
                val txIds = transfer.linkedTxIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val remaining = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).filter { it.id !in txIds }
                val (df, de) = StockCalculator.currentVehicleBalance(transfer.destVehicleId, transfer.productId, openings, remaining)
                if (df < 0 || de < 0) {
                    throw IllegalStateException("Cannot delete transfer: destination vehicle stock would become negative.")
                }
                txIds.forEach { txDao.deleteById(it) }
                val now = System.currentTimeMillis()
                manualDao.updateTransfer(transfer.copy(isDeleted = true, updatedByAdminId = admin.id, updatedByAdminName = admin.displayName, updatedAtMs = now))
                appendManualAudit("MANUAL_V2V_TRANSFER", "MANUAL_V2V_DELETED", transfer.businessDate, null, transfer.sourceVehicleName, admin, "${transfer.transferRef}: Full=${transfer.fullQty}, Empty=${transfer.emptyQty}", "DELETED", reason.ifBlank { "Admin delete" }, now)
                "Deleted Transfer ${transfer.transferRef}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to delete transfer.")
        }
    }

    // =========================================================================
    // 3. CUSTOMER GAS TYPE EXCHANGE
    // =========================================================================

    suspend fun createCustomerExchange(
        actor: UserAccountEntity?,
        businessDate: String,
        customerName: String,
        receivedProductId: Long,
        receivedStatus: String,
        receivedQty: Int,
        deliveredProductId: Long,
        deliveredStatus: String,
        deliveredQty: Int,
        mismatchConfirmed: Boolean,
        remarks: String = "",
        exchangeKey: String = "MCEX-${UUID.randomUUID()}"
    ): OperationResult {
        requireAdmin(actor, "MANUAL_CUSTOMER_EXCHANGE")?.let { return it }
        val admin = actor!!
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) return OperationResult.ValidationError("Customer name is required.")
        if (receivedQty <= 0 || deliveredQty <= 0) {
            return OperationResult.ValidationError("Both received and delivered quantities must be > 0.")
        }
        val hasMismatch = receivedProductId != deliveredProductId || receivedQty != deliveredQty || receivedStatus != "EMPTY" || deliveredStatus != "FULL"
        if (hasMismatch && !mismatchConfirmed) {
            return OperationResult.ValidationError("Gas type or quantity mismatch detected. Confirm mismatch before saving Customer Exchange.")
        }

        return try {
            val msg = db.withTransaction {
                if (manualDao.getExchangeByKey(exchangeKey) != null) throw IllegalStateException("Duplicate Customer Exchange blocked.")
                val recProd = productDao.getProductById(receivedProductId) ?: throw IllegalArgumentException("Received gas product not found.")
                val delProd = productDao.getProductById(deliveredProductId) ?: throw IllegalArgumentException("Delivered gas product not found.")
                val recCat = recProd.categoryId?.let { categoryDao.getById(it)?.name } ?: recProd.category.displayName
                val delCat = delProd.categoryId?.let { categoryDao.getById(it)?.name } ?: delProd.category.displayName

                val recNorm = if (receivedStatus.uppercase(Locale.US) == "FULL") "FULL" else "EMPTY"
                val delNorm = if (deliveredStatus.uppercase(Locale.US) == "EMPTY") "EMPTY" else "FULL"

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(delProd.id, openings, txs)
                val availDel = if (delNorm == "FULL") storeFull else storeEmpty
                if (availDel < deliveredQty) {
                    throw IllegalStateException("Insufficient Manual Store $delNorm stock for ${delProd.name} (Available: $availDel, Delivered: $deliveredQty).")
                }

                val now = System.currentTimeMillis()
                val ref = "MCEX-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
                val recTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate.trim(), timestamp = now,
                        type = if (recNorm == "FULL") TransactionType.STORE_CUSTOMER_CHANGE_FULL_IN else TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN,
                        productId = recProd.id, staffId = admin.id, staffName = admin.displayName,
                        quantity = receivedQty, customerName = cleanCustomer,
                        notes = "[$ref | Exchange Received $recNorm] ${remarks.trim()}".take(290),
                        remoteId = "${exchangeKey}_IN", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )
                val delTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate.trim(), timestamp = now + 1,
                        type = if (delNorm == "FULL") TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT else TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_OUT,
                        productId = delProd.id, staffId = admin.id, staffName = admin.displayName,
                        quantity = deliveredQty, customerName = cleanCustomer,
                        notes = "[$ref | Exchange Delivered $delNorm] ${remarks.trim()}".take(290),
                        remoteId = "${exchangeKey}_OUT", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                manualDao.insertExchange(
                    ManualCustomerExchangeEntity(
                        exchangeKey = exchangeKey, exchangeRef = ref, businessDate = businessDate.trim(),
                        customerName = cleanCustomer,
                        receivedCategoryName = recCat, receivedProductId = recProd.id, receivedProductName = recProd.name,
                        receivedStatus = recNorm, receivedQty = receivedQty,
                        deliveredCategoryName = delCat, deliveredProductId = delProd.id, deliveredProductName = delProd.name,
                        deliveredStatus = delNorm, deliveredQty = deliveredQty,
                        isMismatchConfirmed = mismatchConfirmed, remarks = remarks.trim(),
                        adminId = admin.id, adminName = admin.displayName,
                        linkedTxIdsCsv = "$recTxId,$delTxId", createdAtMs = now, updatedAtMs = now
                    )
                )
                appendManualAudit("MANUAL_GAS_EXCHANGE", "MANUAL_EXCHANGE_CREATED", businessDate.trim(), null, cleanCustomer, admin, "", "$ref: In=${recProd.name}($recNorm)×$receivedQty -> Out=${delProd.name}($delNorm)×$deliveredQty", remarks.ifBlank { "Customer gas exchange" }, now)
                "Gas Exchange $ref saved: Received ${recProd.name} ($recNorm)×$receivedQty, Delivered ${delProd.name} ($delNorm)×$deliveredQty."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save gas exchange.")
        }
    }

    suspend fun deleteCustomerExchange(actor: UserAccountEntity?, exchangeId: Long, reason: String): OperationResult {
        requireAdmin(actor, "DELETE_MANUAL_EXCHANGE")?.let { return it }
        val admin = actor!!
        return try {
            val msg = db.withTransaction {
                val ex = manualDao.getExchangeById(exchangeId) ?: throw IllegalArgumentException("Exchange record not found.")
                if (ex.isDeleted) throw IllegalStateException("Exchange already deleted.")
                val txIds = ex.linkedTxIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val remaining = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).filter { it.id !in txIds }
                val (rf, re) = StockCalculator.currentStoreBalance(ex.receivedProductId, openings, remaining)
                if (rf < 0 || re < 0) throw IllegalStateException("Cannot delete exchange: Store balance for ${ex.receivedProductName} would go negative.")
                txIds.forEach { txDao.deleteById(it) }
                val now = System.currentTimeMillis()
                manualDao.updateExchange(ex.copy(isDeleted = true, updatedAtMs = now))
                appendManualAudit("MANUAL_GAS_EXCHANGE", "MANUAL_EXCHANGE_DELETED", ex.businessDate, null, ex.customerName, admin, "${ex.exchangeRef}", "DELETED", reason.ifBlank { "Admin delete" }, now)
                "Deleted Exchange ${ex.exchangeRef}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to delete exchange.")
        }
    }

    // =========================================================================
    // 4. CUSTOMER COMPLAINT CYLINDER REPLACEMENT (QUARANTINE / DAMAGED ISOLATION)
    // =========================================================================

    /**
     * Moves returned defective cylinders strictly into [ManualQuarantineStockEntity]
     * (COMPLAINT / QUARANTINE / DAMAGED) — NEVER into reusable Store Empty Stock!
     */
    suspend fun createComplaintReplacement(
        actor: UserAccountEntity?,
        businessDate: String,
        customerName: String,
        returnedProductId: Long,
        returnedQty: Int,
        complaintReason: String,
        quarantineBucket: String = "COMPLAINT", // COMPLAINT, QUARANTINE, DAMAGED
        replacementProductId: Long? = null,
        replacementQty: Int = 0,
        replacementSource: String = "STORE", // STORE or VEHICLE
        replacementVehicleId: Long? = null,
        remarks: String = "",
        complaintKey: String = "MCMP-${UUID.randomUUID()}"
    ): OperationResult {
        requireAdmin(actor, "MANUAL_COMPLAINT_REPLACEMENT")?.let { return it }
        val admin = actor!!
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) return OperationResult.ValidationError("Customer name is required.")
        if (returnedQty <= 0) return OperationResult.ValidationError("Returned defective quantity must be > 0.")
        if (complaintReason.isBlank()) return OperationResult.ValidationError("Complaint / defect reason is required.")
        val bucket = quarantineBucket.trim().uppercase(Locale.US).let {
            if (it in setOf("COMPLAINT", "QUARANTINE", "DAMAGED")) it else "COMPLAINT"
        }

        return try {
            val msg = db.withTransaction {
                if (manualDao.getComplaintByKey(complaintKey) != null) throw IllegalStateException("Duplicate Complaint entry blocked.")
                val retProd = productDao.getProductById(returnedProductId) ?: throw IllegalArgumentException("Returned gas product not found.")
                val retCat = retProd.categoryId?.let { categoryDao.getById(it)?.name } ?: retProd.category.displayName

                val now = System.currentTimeMillis()
                val ref = "MCMP-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
                val txIds = mutableListOf<Long>()
                var repProdName = ""
                var repCatName = ""
                var fulfillment = "PENDING"

                if (replacementProductId != null && replacementQty > 0) {
                    val repProd = productDao.getProductById(replacementProductId) ?: throw IllegalArgumentException("Replacement product not found.")
                    repProdName = repProd.name
                    repCatName = repProd.categoryId?.let { categoryDao.getById(it)?.name } ?: repProd.category.displayName
                    val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                    val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)

                    if (replacementSource == "VEHICLE" && replacementVehicleId != null) {
                        val veh = vehicleDao.getVehicleById(replacementVehicleId) ?: throw IllegalArgumentException("Vehicle not found.")
                        val (vf, _) = StockCalculator.currentVehicleBalance(veh.id, repProd.id, openings, txs)
                        if (vf < replacementQty) throw IllegalStateException("Insufficient Manual Full stock on ${veh.name} ($vf available).")
                        txIds += txDao.insert(
                            StockTransactionEntity(
                                businessDate = businessDate.trim(), timestamp = now, type = TransactionType.VEHICLE_ADJUST_FULL_OUT,
                                productId = repProd.id, vehicleId = veh.id, vehicleName = veh.name,
                                staffId = admin.id, staffName = admin.displayName, quantity = replacementQty, customerName = cleanCustomer,
                                notes = "[$ref | Complaint Replacement From ${veh.name}] $complaintReason",
                                remoteId = "${complaintKey}_REP", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                            )
                        )
                    } else {
                        val (sf, _) = StockCalculator.currentStoreBalance(repProd.id, openings, txs)
                        if (sf < replacementQty) throw IllegalStateException("Insufficient Manual Store Full stock ($sf available).")
                        txIds += txDao.insert(
                            StockTransactionEntity(
                                businessDate = businessDate.trim(), timestamp = now, type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                                productId = repProd.id, staffId = admin.id, staffName = admin.displayName,
                                quantity = replacementQty, customerName = cleanCustomer,
                                notes = "[$ref | Complaint Replacement From Store] $complaintReason",
                                remoteId = "${complaintKey}_REP", operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                            )
                        )
                    }
                    fulfillment = "REPLACED"
                }

                // Add defective cylinder strictly to separate Quarantine/Complaint stock (NEVER reusable Store Empty!)
                val existingQuar = manualDao.getQuarantineRow(bucket, retProd.id)
                manualDao.upsertQuarantineRow(
                    ManualQuarantineStockEntity(
                        id = existingQuar?.id ?: 0L,
                        bucket = bucket,
                        categoryName = retCat,
                        productId = retProd.id,
                        productName = retProd.name,
                        quantity = (existingQuar?.quantity ?: 0) + returnedQty,
                        updatedAtMs = now
                    )
                )

                manualDao.insertComplaint(
                    ManualComplaintReplacementEntity(
                        complaintKey = complaintKey, complaintRef = ref, businessDate = businessDate.trim(),
                        customerName = cleanCustomer, returnedCategoryName = retCat,
                        returnedProductId = retProd.id, returnedProductName = retProd.name,
                        returnedQty = returnedQty, complaintReason = complaintReason.trim(),
                        quarantineBucket = bucket, replacementCategoryName = repCatName,
                        replacementProductId = replacementProductId, replacementProductName = repProdName,
                        replacementQty = replacementQty, replacementSource = replacementSource,
                        replacementVehicleId = replacementVehicleId, fulfillmentStatus = fulfillment,
                        remarks = remarks.trim(), linkedTxIdsCsv = txIds.joinToString(","),
                        createdByAdminId = admin.id, createdByAdminName = admin.displayName,
                        updatedByAdminId = admin.id, updatedByAdminName = admin.displayName,
                        createdAtMs = now, updatedAtMs = now
                    )
                )
                appendManualAudit("MANUAL_COMPLAINT", "MANUAL_COMPLAINT_CREATED", businessDate.trim(), null, cleanCustomer, admin, "", "$ref: $returnedQty × ${retProd.name} -> $bucket Quarantine Stock (Store Empty untouched), Replacement=$fulfillment($replacementQty)", complaintReason, now)
                "Complaint $ref recorded: $returnedQty defective cylinder(s) isolated in $bucket Stock (Store Empty unchanged)."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to record complaint replacement.")
        }
    }

    suspend fun deleteComplaintReplacement(actor: UserAccountEntity?, complaintId: Long, reason: String): OperationResult {
        requireAdmin(actor, "DELETE_MANUAL_COMPLAINT")?.let { return it }
        val admin = actor!!
        return try {
            val msg = db.withTransaction {
                val c = manualDao.getComplaintById(complaintId) ?: throw IllegalArgumentException("Complaint record not found.")
                if (c.isDeleted) throw IllegalStateException("Complaint already deleted.")
                val quar = manualDao.getQuarantineRow(c.quarantineBucket, c.returnedProductId)
                if (quar != null) {
                    manualDao.upsertQuarantineRow(quar.copy(quantity = (quar.quantity - c.returnedQty).coerceAtLeast(0), updatedAtMs = System.currentTimeMillis()))
                }
                c.linkedTxIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.forEach { txDao.deleteById(it) }
                val now = System.currentTimeMillis()
                manualDao.updateComplaint(c.copy(isDeleted = true, updatedByAdminId = admin.id, updatedByAdminName = admin.displayName, updatedAtMs = now))
                appendManualAudit("MANUAL_COMPLAINT", "MANUAL_COMPLAINT_DELETED", c.businessDate, null, c.customerName, admin, c.complaintRef, "DELETED", reason.ifBlank { "Admin delete" }, now)
                "Deleted Complaint ${c.complaintRef}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to delete complaint record.")
        }
    }

    // =========================================================================
    // 5. NIGHT FINAL CLOSING (ADMIN APPROVAL, VARIANCE CHECK & CARRY FORWARD)
    // =========================================================================

    suspend fun computeExpectedClosing(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): ExpectedClosingSummary? {
        val staff = userDao.getUserById(staffId) ?: return null
        val vehicle = vehicleDao.getVehicleById(vehicleId) ?: return null
        val products = productDao.getAllProductsOnce().filter { it.isActive }
        val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val rows = StockCalculator.calculateVehicleRowsForDate(
            date = businessDate, vehicle = vehicle, products = products, openings = openings, transactions = txs,
            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
        )
        val unresolved = manualDao.getAllPendingsOnce()
            .filter { it.staffId == staffId && it.remainingQty > 0 && it.status in setOf("PENDING", "PARTIALLY_CLEARED", "UNRESOLVED") }
            .sumOf { it.remainingQty }
        return ExpectedClosingSummary(
            businessDate = businessDate,
            staffId = staff.id,
            staffName = staff.displayName,
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            expectedFull = rows.sumOf { it.fullBalance },
            expectedEmpty = rows.sumOf { it.emptyBalance },
            unresolvedPendingQty = unresolved
        )
    }

    suspend fun confirmNightFinalClosing(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        physicalFull: Int,
        physicalEmpty: Int,
        approvalNotes: String = "",
        correctionReason: String = ""
    ): OperationResult {
        requireAdmin(actor, "NIGHT_FINAL_CLOSING")?.let { return it }
        val admin = actor!!
        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) return OperationResult.ValidationError("Invalid closing date.")
        if (physicalFull < 0 || physicalEmpty < 0) return OperationResult.ValidationError("Physical closing counts cannot be negative.")

        val activeLock = "ACTIVE_${cleanDate}_${staffId}_${vehicleId}"
        return try {
            val msg = db.withTransaction {
                if (manualDao.getFinalClosingByActiveLock(activeLock) != null) {
                    throw IllegalStateException("Duplicate Final Closing blocked: $cleanDate for Staff #$staffId / Vehicle #$vehicleId is already closed.")
                }
                val expected = computeExpectedClosing(cleanDate, staffId, vehicleId)
                    ?: throw IllegalArgumentException("Staff or Vehicle not found.")
                val varianceExists = physicalFull != expected.expectedFull || physicalEmpty != expected.expectedEmpty
                val cleanReason = correctionReason.trim()
                if (varianceExists && cleanReason.isBlank()) {
                    throw IllegalArgumentException(
                        "Correction reason is required when Physical (${physicalFull}F/${physicalEmpty}E) differs from Expected (${expected.expectedFull}F/${expected.expectedEmpty}E)."
                    )
                }

                val shortageFull = (expected.expectedFull - physicalFull).coerceAtLeast(0)
                val excessFull = (physicalFull - expected.expectedFull).coerceAtLeast(0)
                val shortageEmpty = (expected.expectedEmpty - physicalEmpty).coerceAtLeast(0)
                val excessEmpty = (physicalEmpty - expected.expectedEmpty).coerceAtLeast(0)
                val nextDate = nextIsoDate(cleanDate)
                val now = System.currentTimeMillis()
                val key = "MCLS-${UUID.randomUUID()}"
                val ref = "CLS-${cleanDate.replace("-", "").takeLast(4)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"

                manualDao.insertFinalClosing(
                    ManualFinalClosingEntity(
                        closingKey = key, activeLockKey = activeLock, closingRef = ref,
                        businessDate = cleanDate, staffId = staffId, staffName = expected.staffName,
                        vehicleId = vehicleId, vehicleName = expected.vehicleName,
                        expectedFull = expected.expectedFull, expectedEmpty = expected.expectedEmpty,
                        physicalFull = physicalFull, physicalEmpty = physicalEmpty,
                        shortageFull = shortageFull, shortageEmpty = shortageEmpty,
                        excessFull = excessFull, excessEmpty = excessEmpty,
                        unresolvedPendingCarriedQty = expected.unresolvedPendingQty,
                        approvalNotes = approvalNotes.trim(),
                        correctionReason = cleanReason,
                        approvedByAdminId = admin.id,
                        approvedByAdminName = admin.displayName,
                        carriedForwardNextDate = nextDate,
                        createdAtMs = now, updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "NIGHT_FINAL_CLOSING", actionType = "FINAL_CLOSING_APPROVED",
                    businessDate = cleanDate, staffId = staffId, staffName = expected.staffName, admin = admin,
                    prevSummary = "Expected Full=${expected.expectedFull}, Empty=${expected.expectedEmpty}",
                    newSummary = "$ref: Physical Full=$physicalFull, Empty=$physicalEmpty, Shortage=${shortageFull}F/${shortageEmpty}E, Excess=${excessFull}F/${excessEmpty}E, CarriedNext=$nextDate (UnresolvedPending=${expected.unresolvedPendingQty})",
                    reason = cleanReason.ifBlank { approvalNotes.trim().ifBlank { "Admin Night Final Closing Approved" } },
                    nowMs = now
                )
                "Night Final Closing $ref approved for ${expected.staffName} ($cleanDate). Carried forward to $nextDate."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to confirm Night Final Closing.")
        }
    }

    suspend fun deleteFinalClosing(actor: UserAccountEntity?, closingId: Long, reason: String): OperationResult {
        requireAdmin(actor, "DELETE_FINAL_CLOSING")?.let { return it }
        val admin = actor!!
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) return OperationResult.ValidationError("Authorization reason is required to revoke a finalized closing.")
        return try {
            val msg = db.withTransaction {
                val cls = manualDao.getFinalClosingById(closingId) ?: throw IllegalArgumentException("Final Closing not found.")
                if (cls.isDeleted) throw IllegalStateException("Final Closing already deleted.")
                val now = System.currentTimeMillis()
                manualDao.updateFinalClosing(
                    cls.copy(
                        isDeleted = true,
                        activeLockKey = "REVOKED_${cls.closingKey}_$now",
                        correctionReason = cleanReason,
                        updatedAtMs = now
                    )
                )
                appendManualAudit("NIGHT_FINAL_CLOSING", "FINAL_CLOSING_REVOKED", cls.businessDate, cls.staffId, cls.staffName, admin, cls.closingRef, "REVOKED", cleanReason, now)
                "Revoked Final Closing ${cls.closingRef} with audit trail."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to revoke closing.")
        }
    }

    // =========================================================================
    // 6. SIMPLIFIED NIGHT SALES CLOSING (ONLY MANUAL ENTRY = FULL SOLD + AUTO CARRY-FORWARD)
    // =========================================================================

    suspend fun computeSimplifiedClosingRows(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): List<SimplifiedClosingProductRow> {
        val cleanDate = businessDate.trim()
        val vehicle = vehicleDao.getVehicleById(vehicleId) ?: return emptyList()
        val products = productDao.getAllProductsOnce().filter { it.isActive }
        val categoriesById = categoryDao.getAllOnce().associateBy { it.id }
        val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val rows = StockCalculator.calculateVehicleRowsForDate(
            date = cleanDate,
            vehicle = vehicle,
            products = products,
            openings = openings,
            transactions = txs,
            operatingMode = StockCalculator.LEDGER_MODE_MANUAL
        )
        return rows.map { row ->
            val catName = categoriesById[row.product.categoryId]?.name ?: row.product.category.displayName
            val otherFullOut = row.complaintReplaced + row.fullTransferredOut + row.fullReturnedToStore + row.fullChangedOut
            val otherEmptyOut = row.emptyTransferredOut + row.emptyChangedOut
            SimplifiedClosingProductRow(
                productId = row.product.id,
                productName = row.product.name,
                categoryId = row.product.categoryId,
                categoryName = catName,
                openingFull = row.oldFull,
                openingEmpty = row.oldEmpty,
                todayFullLoaded = row.fullReceived,
                todayEmptyUnloaded = row.emptyReturnedToStore,
                todayEmptyCollected = row.customerEmptyReceived,
                todayOtherFullOut = otherFullOut,
                todayOtherEmptyOut = otherEmptyOut,
                todayFullAlreadySold = row.customerSales,
                currentRemainingFull = row.fullBalance,
                currentRemainingEmpty = row.emptyBalance
            )
        }
    }

    /**
     * Simplified Night Sales Closing (Admin-only):
     * - Full Sold is the ONLY manual entry per product.
     * - Automatically reconciles Opening + Today's Full Loaded - Full Sold - Other Full Outflows = Remaining Full.
     * - Automatically reconciles Opening Empty + Today's Empty Received - Today's Empty Unloaded - Other Empty Outflows = Remaining Empty.
     * - NEVER double-posts Manual Trips, Old Empty Collections, Replacements, or Cross-Category Exchanges.
     * - Automatically carries forward final Remaining Full & Remaining Empty as next day's Opening Balances.
     */
    suspend fun saveSimplifiedNightSalesClosing(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        fullSoldLines: List<SimplifiedNightClosingLineInput>,
        remarks: String = "",
        closingKey: String = "SNCLS-${UUID.randomUUID()}"
    ): OperationResult {
        requireAdmin(actor, "SIMPLIFIED_NIGHT_SALES_CLOSING")?.let { return it }
        val admin = actor!!
        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return OperationResult.ValidationError("Please select a valid date (YYYY-MM-DD).")
        }
        if (fullSoldLines.any { it.fullSoldQty < 0 }) {
            return OperationResult.ValidationError("Full Sold quantities cannot be negative.")
        }

        val activeLock = "ACTIVE_${cleanDate}_${staffId}_${vehicleId}"
        val cleanRemarks = remarks.trim().take(280)
        return try {
            val msg = db.withTransaction {
                if (manualDao.getFinalClosingByActiveLock(activeLock) != null) {
                    throw IllegalStateException("Duplicate Night Closing blocked: $cleanDate for Staff #$staffId / Vehicle #$vehicleId is already closed.")
                }
                val staff = userDao.getUserById(staffId)
                    ?: throw IllegalArgumentException("Selected staff member not found.")
                val vehicle = vehicleDao.getVehicleById(vehicleId)
                    ?: throw IllegalArgumentException("Selected vehicle not found.")

                val products = productDao.getAllProductsOnce().filter { it.isActive }
                val productsById = products.associateBy { it.id }
                val categoriesById = categoryDao.getAllOnce().associateBy { it.id }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val existingTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).toMutableList()

                // Merge by (productId, brand) while validating total full sold per product against available Vehicle Full
                val nonZeroLines = fullSoldLines.filter { it.fullSoldQty > 0 }
                val totalSoldByProduct = nonZeroLines.groupBy { it.productId }.mapValues { (_, list) -> list.sumOf { it.fullSoldQty } }

                for ((pid, soldQty) in totalSoldByProduct) {
                    val prod = productsById[pid] ?: throw IllegalArgumentException("Product #$pid not found.")
                    val (vehFull, _) = StockCalculator.currentVehicleBalance(
                        vehicleId = vehicle.id,
                        productId = pid,
                        openings = openings,
                        transactions = existingTxs,
                        asOfDate = cleanDate,
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                    if (soldQty > vehFull) {
                        throw IllegalStateException(
                            "Insufficient Vehicle Full stock for ${prod.name} on ${vehicle.name} (Available: $vehFull, Full Sold: $soldQty)."
                        )
                    }
                }

                val now = System.currentTimeMillis()
                val ref = "NCLS-${cleanDate.replace("-", "").takeLast(4)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"

                // Post ONLY the Full Sold outflow (never duplicating Trips, Replacements, Collections, or Exchanges)
                nonZeroLines.forEachIndexed { idx, line ->
                    val prod = productsById[line.productId]!!
                    val tx = StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + idx,
                        type = TransactionType.VEHICLE_CUSTOMER_SALE,
                        productId = prod.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = line.fullSoldQty,
                        purchaseCompanyName = line.brand.trim(),
                        customerName = "Night Sales Closing (${staff.displayName})",
                        notes = "[$ref | SIMPLIFIED NIGHT CLOSING] $cleanRemarks".trim().take(290),
                        remoteId = "${closingKey}_SOLD_${idx}_${prod.id}",
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                    val insertedId = txDao.insert(tx)
                    existingTxs.add(tx.copy(id = insertedId))
                }

                // Recompute final remaining balances after Full Sold posting
                val finalRows = StockCalculator.calculateVehicleRowsForDate(
                    date = cleanDate,
                    vehicle = vehicle,
                    products = products,
                    openings = openings,
                    transactions = existingTxs,
                    operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                )
                val totalRemainingFull = finalRows.sumOf { it.fullBalance }
                val totalRemainingEmpty = finalRows.sumOf { it.emptyBalance }
                val totalSoldToday = nonZeroLines.sumOf { it.fullSoldQty }
                val unresolvedPending = manualDao.getAllPendingsOnce()
                    .filter { it.staffId == staff.id && it.remainingQty > 0 && it.status in setOf("PENDING", "PARTIALLY_CLEARED", "UNRESOLVED") }
                    .sumOf { it.remainingQty }

                val nextDate = nextIsoDate(cleanDate)
                val closingId = manualDao.insertFinalClosing(
                    ManualFinalClosingEntity(
                        closingKey = closingKey,
                        activeLockKey = activeLock,
                        closingRef = ref,
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        expectedFull = totalRemainingFull,
                        expectedEmpty = totalRemainingEmpty,
                        physicalFull = totalRemainingFull,
                        physicalEmpty = totalRemainingEmpty,
                        shortageFull = 0,
                        shortageEmpty = 0,
                        excessFull = 0,
                        excessEmpty = 0,
                        unresolvedPendingCarriedQty = unresolvedPending,
                        approvalNotes = cleanRemarks.ifBlank { "Simplified Night Closing (Full Sold=$totalSoldToday)" },
                        correctionReason = "",
                        approvedByAdminId = admin.id,
                        approvedByAdminName = admin.displayName,
                        carriedForwardNextDate = nextDate,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )

                // Automatically carry forward final balances as next day's opening snapshot
                for (row in finalRows) {
                    if (row.fullBalance != 0 || row.emptyBalance != 0 || row.customerSales > 0 || row.fullReceived > 0 || row.emptyReturnedToStore > 0) {
                        val catName = categoriesById[row.product.categoryId]?.name ?: row.product.category.displayName
                        val existingSnap = manualDao.getOpeningSnapshot(nextDate, staff.id, vehicle.id, row.product.id)
                        manualDao.upsertOpeningSnapshot(
                            ManualOpeningStockSnapshotEntity(
                                id = existingSnap?.id ?: 0L,
                                businessDate = nextDate,
                                staffId = staff.id,
                                staffName = staff.displayName,
                                vehicleId = vehicle.id,
                                vehicleName = vehicle.name,
                                categoryName = catName,
                                productId = row.product.id,
                                productName = row.product.name,
                                openingFull = row.fullBalance,
                                openingEmpty = row.emptyBalance,
                                unresolvedPendingQty = unresolvedPending,
                                carriedFromClosingId = closingId,
                                isAutoCarriedForward = true,
                                updatedByAdminId = admin.id,
                                updatedByAdminName = admin.displayName,
                                createdAtMs = existingSnap?.createdAtMs ?: now,
                                updatedAtMs = now
                            )
                        )
                    }
                }

                appendManualAudit(
                    entryKind = "SIMPLIFIED_NIGHT_CLOSING",
                    actionType = "NIGHT_CLOSING_SAVED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    admin = admin,
                    prevSummary = "Vehicle: ${vehicle.name}",
                    newSummary = "$ref: Full Sold=$totalSoldToday | Remaining Full=$totalRemainingFull, Remaining Empty=$totalRemainingEmpty | Carried to $nextDate",
                    reason = cleanRemarks.ifBlank { "Simplified Night Sales Closing confirmed" },
                    nowMs = now
                )
                "Night Closing $ref saved for ${staff.displayName} (${vehicle.name}): Full Sold=$totalSoldToday, Remaining=${totalRemainingFull}F / ${totalRemainingEmpty}E. Carried forward to $nextDate."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save Night Sales Closing.")
        }
    }

    // =========================================================================
    // 7. STAFF – OLD EMPTY COLLECTION (VEHICLE EMPTY FIRST -> STORE VIA MANUAL TRIPS)
    // =========================================================================

    /**
     * Records Customer Old Empty Collection into Staff/Vehicle Empty Stock FIRST (NEVER directly into Store Empty).
     * When Staff physically unloads those empties at Store via Manual Trips, Store Empty increases cleanly
     * with ZERO double-counting.
     */
    suspend fun recordManualOldEmptyCollection(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        quantity: Int,
        customerName: String = "",
        remarks: String = "",
        collectionKey: String = "MOEC-${UUID.randomUUID()}"
    ): OperationResult {
        if (actor == null || !actor.isActive) {
            return OperationResult.ValidationError("Active Staff or Admin account is required.")
        }
        val isAdmin = actor.role == UserRole.ADMIN
        val isStaff = actor.role == UserRole.STAFF
        if (!isAdmin && !isStaff) {
            return OperationResult.ValidationError("Access Denied: ${actor.role.displayLabel} cannot record Old Empty Collections.")
        }
        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) return OperationResult.ValidationError("Invalid date (YYYY-MM-DD).")
        if (quantity <= 0) return OperationResult.ValidationError("Old Empty Collection quantity must be > 0.")

        return try {
            val msg = db.withTransaction {
                if (manualDao.getOldEmptyCollectionByKey(collectionKey) != null) {
                    throw IllegalStateException("Duplicate Old Empty Collection blocked ($collectionKey).")
                }
                val targetStaffId = if (isStaff) actor.id else staffId
                if (isStaff && staffId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record Old Empty Collection for themselves.")
                }
                val staff = userDao.getUserById(targetStaffId)
                    ?: throw IllegalArgumentException("Staff account not found.")
                val vehicle = vehicleDao.getVehicleById(vehicleId)
                    ?: throw IllegalArgumentException("Vehicle not found.")
                if (isStaff && vehicle.staffUserId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only collect empties into their own assigned vehicle.")
                }
                val product = productDao.getProductById(productId)
                    ?: throw IllegalArgumentException("Product not found.")
                if (!product.isActive) throw IllegalArgumentException("${product.name} is inactive.")
                if (isStaff && !product.enabledInManualTrips) {
                    throw IllegalStateException("${product.name} is disabled by Admin for Staff selection.")
                }
                val catName = categoryDao.getById(product.categoryId)?.name ?: product.category.displayName

                val now = System.currentTimeMillis()
                val ref = "OEC-${cleanDate.replace("-", "").takeLast(4)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"
                val cleanCustomer = customerName.trim().take(120)
                val cleanRemarks = remarks.trim().take(280)

                // CRITICAL: Record against Staff/Vehicle Empty Stock FIRST (NOT Store Empty!)
                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                        productId = product.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = quantity,
                        customerName = cleanCustomer.ifBlank { "Old Empty Collection (${staff.displayName})" },
                        notes = "[$ref | OLD EMPTY COLLECTION -> VEHICLE] $cleanRemarks".trim().take(290),
                        remoteId = "${collectionKey}_TX",
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                manualDao.insertOldEmptyCollection(
                    ManualOldEmptyCollectionEntity(
                        collectionKey = collectionKey,
                        collectionRef = ref,
                        businessDate = cleanDate,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        categoryId = product.categoryId,
                        categoryName = catName,
                        productId = product.id,
                        productName = product.name,
                        quantity = quantity,
                        customerName = cleanCustomer,
                        remarks = cleanRemarks,
                        linkedTxId = txId,
                        createdByRole = actor.role.name,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "OLD_EMPTY_COLLECTION",
                    actionType = "OLD_EMPTY_COLLECTED_TO_VEHICLE",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    admin = actor,
                    prevSummary = "",
                    newSummary = "$ref: +$quantity Empty ${product.name} -> ${vehicle.name} (Unload via Manual Trip to credit Store)",
                    reason = cleanRemarks.ifBlank { "Customer Old Empty Collection" },
                    nowMs = now
                )
                "Old Empty Collection $ref saved: +$quantity Empty ${product.name} added to ${vehicle.name} Empty Stock."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save Old Empty Collection.")
        }
    }

    suspend fun deleteManualOldEmptyCollection(
        actor: UserAccountEntity?,
        collectionId: Long,
        reason: String = "Admin delete"
    ): OperationResult {
        requireAdmin(actor, "DELETE_OLD_EMPTY_COLLECTION")?.let { return it }
        val admin = actor!!
        return try {
            val msg = db.withTransaction {
                val rec = manualDao.getOldEmptyCollectionById(collectionId)
                    ?: throw IllegalArgumentException("Old Empty Collection record not found.")
                if (rec.isDeleted) throw IllegalStateException("Collection already deleted.")
                rec.linkedTxId?.let { linkedId ->
                    val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                    val remaining = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL).filter { it.id != linkedId }
                    val (_, vehEmpty) = StockCalculator.currentVehicleBalance(rec.vehicleId, rec.productId, openings, remaining)
                    if (vehEmpty < 0) {
                        throw IllegalStateException("Cannot delete collection: ${rec.vehicleName} Empty stock would become negative.")
                    }
                    txDao.deleteById(linkedId)
                }
                val now = System.currentTimeMillis()
                manualDao.updateOldEmptyCollection(rec.copy(isDeleted = true, updatedAtMs = now))
                appendManualAudit(
                    entryKind = "OLD_EMPTY_COLLECTION",
                    actionType = "OLD_EMPTY_COLLECTION_DELETED",
                    businessDate = rec.businessDate,
                    staffId = rec.staffId,
                    staffName = rec.staffName,
                    admin = admin,
                    prevSummary = "${rec.collectionRef}: ${rec.quantity} × ${rec.productName}",
                    newSummary = "DELETED",
                    reason = reason.ifBlank { "Admin delete" },
                    nowMs = now
                )
                "Deleted Old Empty Collection ${rec.collectionRef}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to delete Old Empty Collection.")
        }
    }

    // =========================================================================
    // 8. 2-STEP CUSTOMER CYLINDER REPLACEMENT – COMPLAINT MANAGEMENT
    //    Step 1: Staff/Admin logs Customer Complaint Return -> Vehicle Complaint Stock
    //    Step 2: Admin receives at Store & issues Full Replacement -> Store Full (-qty),
    //            Store Complaint Stock (+qty), Vehicle Complaint Stock (-qty), Normal Empty UNCHANGED
    // =========================================================================

    suspend fun recordStaffComplaintReturn(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        customerName: String,
        productId: Long,
        complaintQty: Int,
        complaintReason: String,
        remarks: String = "",
        complaintKey: String = "SCMP-${UUID.randomUUID()}"
    ): OperationResult {
        if (actor == null || !actor.isActive) {
            return OperationResult.ValidationError("Active Staff or Admin account is required.")
        }
        val isAdmin = actor.role == UserRole.ADMIN
        val isStaff = actor.role == UserRole.STAFF
        if (!isAdmin && !isStaff) {
            return OperationResult.ValidationError("Access Denied: ${actor.role.displayLabel} cannot record Complaint Returns.")
        }
        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) return OperationResult.ValidationError("Invalid date (YYYY-MM-DD).")
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) return OperationResult.ValidationError("Customer name is required.")
        if (complaintQty <= 0) return OperationResult.ValidationError("Complaint quantity must be > 0.")
        val cleanReason = complaintReason.trim()
        if (cleanReason.isBlank()) return OperationResult.ValidationError("Complaint reason is required (No Gas / Gas Leakage / Damaged Cylinder / Other).")

        return try {
            val msg = db.withTransaction {
                if (manualDao.getComplaintByKey(complaintKey) != null) {
                    throw IllegalStateException("Duplicate Complaint Return blocked ($complaintKey).")
                }
                val targetStaffId = if (isStaff) actor.id else staffId
                if (isStaff && staffId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record Complaint Returns for themselves.")
                }
                val staff = userDao.getUserById(targetStaffId)
                    ?: throw IllegalArgumentException("Staff account not found.")
                val vehicle = vehicleDao.getVehicleById(vehicleId)
                    ?: throw IllegalArgumentException("Vehicle not found.")
                if (isStaff && vehicle.staffUserId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record Complaint Returns on their assigned vehicle.")
                }
                val product = productDao.getProductById(productId)
                    ?: throw IllegalArgumentException("Product not found.")
                if (!product.isActive) throw IllegalArgumentException("${product.name} is inactive.")
                val catName = categoryDao.getById(product.categoryId)?.name ?: product.category.displayName

                val now = System.currentTimeMillis()
                val ref = "CMP-${cleanDate.replace("-", "").takeLast(4)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"

                // Add defective cylinder to Vehicle Complaint Stock ONLY (NEVER normal Empty Stock!)
                val existingVehComp = manualDao.getVehicleComplaintRow(vehicle.id, product.id)
                manualDao.upsertVehicleComplaintRow(
                    ManualVehicleComplaintStockEntity(
                        id = existingVehComp?.id ?: 0L,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        categoryName = catName,
                        productId = product.id,
                        productName = product.name,
                        quantity = (existingVehComp?.quantity ?: 0) + complaintQty,
                        updatedAtMs = now
                    )
                )

                manualDao.insertComplaint(
                    ManualComplaintReplacementEntity(
                        complaintKey = complaintKey,
                        complaintRef = ref,
                        businessDate = cleanDate,
                        customerName = cleanCustomer,
                        returnedCategoryName = catName,
                        returnedProductId = product.id,
                        returnedProductName = product.name,
                        returnedQty = complaintQty,
                        complaintReason = cleanReason,
                        quarantineBucket = "COMPLAINT",
                        replacementCategoryName = "",
                        replacementProductId = null,
                        replacementProductName = "",
                        replacementStatus = "FULL",
                        replacementQty = 0,
                        replacementSource = "STORE",
                        replacementVehicleId = null,
                        fulfillmentStatus = "PENDING_STORE_REPLACEMENT",
                        remarks = remarks.trim().take(280),
                        linkedTxIdsCsv = "",
                        createdByAdminId = actor.id,
                        createdByAdminName = actor.displayName,
                        updatedByAdminId = actor.id,
                        updatedByAdminName = actor.displayName,
                        createdAtMs = now,
                        updatedAtMs = now,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        receivedAtStore = false,
                        approvedByAdminId = 0L,
                        approvedByAdminName = ""
                    )
                )

                appendManualAudit(
                    entryKind = "CUSTOMER_COMPLAINT_REPLACEMENT",
                    actionType = "STAFF_COMPLAINT_RETURN_LOGGED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    admin = actor,
                    prevSummary = "",
                    newSummary = "$ref: $complaintQty × ${product.name} ($cleanReason) held on ${vehicle.name} Complaint Stock (Pending Store Replacement)",
                    reason = cleanReason,
                    nowMs = now
                )
                "Complaint Return $ref logged: $complaintQty × ${product.name} added to ${vehicle.name} Complaint Stock (Pending Admin Store Replacement)."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to log Complaint Return.")
        }
    }

    /**
     * Step 2 (Admin-Only): Receives Complaint Cylinder at Store & Issues Replacement Full Cylinder.
     * - Reduces Vehicle Complaint Stock (-returnedQty).
     * - Increases Store Complaint Stock (`ManualQuarantineStockEntity`, bucket = "COMPLAINT", NEVER Normal Store Empty!).
     * - Decreases Store Full Stock (-replacementQty) via unified `stock_transactions`.
     * - Blocks duplicate approvals cleanly.
     */
    suspend fun approveStoreComplaintReplacement(
        actor: UserAccountEntity?,
        complaintId: Long,
        replacementProductId: Long? = null,
        replacementQty: Int? = null,
        approvalRemarks: String = ""
    ): OperationResult {
        requireAdmin(actor, "APPROVE_STORE_COMPLAINT_REPLACEMENT")?.let { return it }
        val admin = actor!!

        return try {
            val msg = db.withTransaction {
                val complaint = manualDao.getComplaintById(complaintId)
                    ?: throw IllegalArgumentException("Complaint record #$complaintId not found.")
                if (complaint.isDeleted) throw IllegalStateException("Complaint record is deleted.")
                if (complaint.receivedAtStore || complaint.fulfillmentStatus == "REPLACED") {
                    throw IllegalStateException("Duplicate replacement approval blocked: ${complaint.complaintRef} is already completed.")
                }

                val repProdId = replacementProductId ?: complaint.returnedProductId
                val repQty = replacementQty ?: complaint.returnedQty
                if (repQty <= 0) throw IllegalArgumentException("Replacement quantity must be > 0.")

                val repProd = productDao.getProductById(repProdId)
                    ?: throw IllegalArgumentException("Replacement product not found.")
                val repCat = categoryDao.getById(repProd.categoryId)?.name ?: repProd.category.displayName

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val (storeFull, _) = StockCalculator.currentStoreBalance(repProd.id, openings, txs)
                if (storeFull < repQty) {
                    throw IllegalStateException(
                        "Insufficient Manual Store Full stock for replacement ${repProd.name} (Available: $storeFull, Required: $repQty)."
                    )
                }

                val now = System.currentTimeMillis()
                // 1. Deduct Replacement Full Cylinder from Store Full Stock (NEVER changes Normal Store Empty!)
                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = complaint.businessDate,
                        timestamp = now,
                        type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                        productId = repProd.id,
                        staffId = if (complaint.staffId > 0L) complaint.staffId else admin.id,
                        staffName = complaint.staffName.ifBlank { admin.displayName },
                        quantity = repQty,
                        customerName = complaint.customerName,
                        notes = "[${complaint.complaintRef} | CUSTOMER COMPLAINT REPLACEMENT] ${complaint.complaintReason}".take(290),
                        remoteId = "${complaint.complaintKey}_STORE_REP",
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                // 2. Reduce Vehicle Complaint Stock when physically returned to Store
                if (complaint.vehicleId > 0L) {
                    val vehRow = manualDao.getVehicleComplaintRow(complaint.vehicleId, complaint.returnedProductId)
                    if (vehRow != null) {
                        manualDao.upsertVehicleComplaintRow(
                            vehRow.copy(
                                quantity = (vehRow.quantity - complaint.returnedQty).coerceAtLeast(0),
                                updatedAtMs = now
                            )
                        )
                    }
                }

                // 3. Increment separate Store Complaint Stock (NEVER Normal Empty Stock!)
                val existingQuar = manualDao.getQuarantineRow("COMPLAINT", complaint.returnedProductId)
                manualDao.upsertQuarantineRow(
                    ManualQuarantineStockEntity(
                        id = existingQuar?.id ?: 0L,
                        bucket = "COMPLAINT",
                        categoryName = complaint.returnedCategoryName,
                        productId = complaint.returnedProductId,
                        productName = complaint.returnedProductName,
                        quantity = (existingQuar?.quantity ?: 0) + complaint.returnedQty,
                        updatedAtMs = now
                    )
                )

                val combinedRemarks = listOf(complaint.remarks, approvalRemarks.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
                    .take(280)

                manualDao.updateComplaint(
                    complaint.copy(
                        replacementCategoryName = repCat,
                        replacementProductId = repProd.id,
                        replacementProductName = repProd.name,
                        replacementStatus = "FULL",
                        replacementQty = repQty,
                        replacementSource = "STORE",
                        fulfillmentStatus = "REPLACED",
                        receivedAtStore = true,
                        approvedByAdminId = admin.id,
                        approvedByAdminName = admin.displayName,
                        updatedByAdminId = admin.id,
                        updatedByAdminName = admin.displayName,
                        remarks = combinedRemarks,
                        linkedTxIdsCsv = txId.toString(),
                        updatedAtMs = now
                    )
                )

                appendManualAudit(
                    entryKind = "CUSTOMER_COMPLAINT_REPLACEMENT",
                    actionType = "STORE_COMPLAINT_REPLACEMENT_APPROVED",
                    businessDate = complaint.businessDate,
                    staffId = complaint.staffId.takeIf { it > 0L },
                    staffName = complaint.staffName.ifBlank { complaint.customerName },
                    admin = admin,
                    prevSummary = "${complaint.complaintRef}: Pending Store Replacement (${complaint.returnedQty} × ${complaint.returnedProductName})",
                    newSummary = "${complaint.complaintRef}: Replaced with $repQty Full ${repProd.name} (Store Full -$repQty, Store Complaint Stock +${complaint.returnedQty}, Normal Empty unchanged)",
                    reason = approvalRemarks.trim().ifBlank { complaint.complaintReason },
                    nowMs = now
                )
                "Approved Replacement ${complaint.complaintRef}: Store Full -$repQty (${repProd.name}), Complaint Stock +${complaint.returnedQty} (Normal Empty unchanged)."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to approve complaint replacement.")
        }
    }

    // =========================================================================
    // 9. CROSS-CATEGORY FULL-TO-EMPTY EXCHANGE (STAFF & ADMIN + ADMIN COMBO CONFIG)
    // =========================================================================

    suspend fun saveAllowedExchangeCombo(
        actor: UserAccountEntity?,
        fullProductId: Long,
        emptyProductId: Long,
        isEnabled: Boolean = true
    ): OperationResult {
        requireAdmin(actor, "CONFIGURE_CROSS_CATEGORY_EXCHANGE")?.let { return it }
        val admin = actor!!
        if (fullProductId == emptyProductId) {
            return OperationResult.ValidationError("Cross-Category Exchange combination must pair two different products.")
        }
        return try {
            val msg = db.withTransaction {
                val fullProd = productDao.getProductById(fullProductId)
                    ?: throw IllegalArgumentException("Full product not found.")
                val emptyProd = productDao.getProductById(emptyProductId)
                    ?: throw IllegalArgumentException("Empty product not found.")
                val fullCat = categoryDao.getById(fullProd.categoryId)?.name ?: fullProd.category.displayName
                val emptyCat = categoryDao.getById(emptyProd.categoryId)?.name ?: emptyProd.category.displayName
                val key = "${fullProd.id}_${emptyProd.id}"
                val existing = manualDao.getAllowedExchangeComboByKey(key)
                manualDao.upsertAllowedExchangeCombo(
                    ManualAllowedExchangeComboEntity(
                        id = existing?.id ?: 0L,
                        comboKey = key,
                        fullProductId = fullProd.id,
                        fullProductName = fullProd.name,
                        fullCategoryName = fullCat,
                        emptyProductId = emptyProd.id,
                        emptyProductName = emptyProd.name,
                        emptyCategoryName = emptyCat,
                        isEnabled = isEnabled,
                        updatedByAdminName = admin.displayName,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
                "Exchange rule saved: ${fullProd.name} (Full) ↔ ${emptyProd.name} (Empty) is ${if (isEnabled) "ENABLED" else "DISABLED"}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save exchange combination.")
        }
    }

    suspend fun deleteAllowedExchangeCombo(
        actor: UserAccountEntity?,
        comboId: Long
    ): OperationResult {
        requireAdmin(actor, "DELETE_CROSS_CATEGORY_EXCHANGE_RULE")?.let { return it }
        return try {
            manualDao.deleteAllowedExchangeComboById(comboId)
            OperationResult.Success("Removed Cross-Category Exchange rule.")
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to remove exchange rule.")
        }
    }

    /**
     * Cross-Category Full-to-Empty Exchange (Staff on own assigned vehicle, or Admin on any vehicle):
     * Example: Staff gives Oxygen Full (1) and receives Nitrogen Empty (1).
     * - Deducts Oxygen Full (-1) from Vehicle Full (`VEHICLE_CUSTOMER_CHANGE_FULL_OUT`).
     * - Adds Nitrogen Empty (+1) to Vehicle Empty (`VEHICLE_CUSTOMER_CHANGE_EMPTY_IN`).
     * - Enforces Admin-configured allowed combinations when configured, blocks negative stock & duplicates.
     */
    suspend fun createCrossCategoryExchange(
        actor: UserAccountEntity?,
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        customerName: String,
        fullProductGivenId: Long,
        fullGivenQty: Int,
        emptyProductReceivedId: Long,
        emptyReceivedQty: Int,
        remarks: String = "",
        exchangeKey: String = "CCEX-${UUID.randomUUID()}"
    ): OperationResult {
        if (actor == null || !actor.isActive) {
            return OperationResult.ValidationError("Active Staff or Admin account is required.")
        }
        val isAdmin = actor.role == UserRole.ADMIN
        val isStaff = actor.role == UserRole.STAFF
        if (!isAdmin && !isStaff) {
            return OperationResult.ValidationError("Access Denied: ${actor.role.displayLabel} cannot record Cross-Category Exchanges.")
        }
        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) return OperationResult.ValidationError("Invalid date (YYYY-MM-DD).")
        if (fullGivenQty <= 0 || emptyReceivedQty <= 0) {
            return OperationResult.ValidationError("Both Full Given and Empty Received quantities must be > 0.")
        }
        if (fullProductGivenId == emptyProductReceivedId) {
            return OperationResult.ValidationError("Select two different products for Cross-Category Full-to-Empty Exchange.")
        }

        return try {
            val msg = db.withTransaction {
                if (manualDao.getExchangeByKey(exchangeKey) != null) {
                    throw IllegalStateException("Duplicate Cross-Category Exchange blocked ($exchangeKey).")
                }
                val targetStaffId = if (isStaff) actor.id else staffId
                if (isStaff && staffId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record exchanges for themselves.")
                }
                val staff = userDao.getUserById(targetStaffId)
                    ?: throw IllegalArgumentException("Staff account not found.")
                val vehicle = vehicleDao.getVehicleById(vehicleId)
                    ?: throw IllegalArgumentException("Vehicle not found.")
                if (isStaff && vehicle.staffUserId != actor.id) {
                    throw IllegalStateException("Access Denied: Staff can only record exchanges on their assigned vehicle.")
                }

                val fullProd = productDao.getProductById(fullProductGivenId)
                    ?: throw IllegalArgumentException("Full product given not found.")
                val emptyProd = productDao.getProductById(emptyProductReceivedId)
                    ?: throw IllegalArgumentException("Empty product received not found.")
                if (!fullProd.isActive || !emptyProd.isActive) {
                    throw IllegalArgumentException("Both selected products must be active.")
                }
                if (isStaff && (!fullProd.enabledInManualTrips || !emptyProd.enabledInManualTrips)) {
                    throw IllegalStateException("One of the selected products is disabled by Admin for Staff operations.")
                }

                // Enforce Admin-configured allowed Full-to-Empty combinations when rules exist
                val configuredCombos = manualDao.getAllowedExchangeCombosOnce()
                val explicitRule = configuredCombos.firstOrNull {
                    it.fullProductId == fullProd.id && it.emptyProductId == emptyProd.id
                }
                if (explicitRule != null && !explicitRule.isEnabled) {
                    throw IllegalStateException(
                        "Exchange ${fullProd.name} (Full) → ${emptyProd.name} (Empty) is disabled by Admin."
                    )
                }
                val enabledCombos = configuredCombos.filter { it.isEnabled }
                if (configuredCombos.isNotEmpty() && explicitRule == null && isStaff) {
                    throw IllegalStateException(
                        "Exchange ${fullProd.name} (Full) → ${emptyProd.name} (Empty) is not in Admin's allowed Cross-Category Exchange list (${enabledCombos.size} allowed)."
                    )
                }

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
                val (vehFullAvail, _) = StockCalculator.currentVehicleBalance(
                    vehicleId = vehicle.id,
                    productId = fullProd.id,
                    openings = openings,
                    transactions = txs,
                    operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                )
                if (vehFullAvail < fullGivenQty) {
                    throw IllegalStateException(
                        "Insufficient ${fullProd.name} Full stock on ${vehicle.name} (Available: $vehFullAvail, Giving: $fullGivenQty)."
                    )
                }

                val fullCat = categoryDao.getById(fullProd.categoryId)?.name ?: fullProd.category.displayName
                val emptyCat = categoryDao.getById(emptyProd.categoryId)?.name ?: emptyProd.category.displayName
                val cleanCustomer = customerName.trim().ifBlank { "Walk-in / Route Customer" }.take(120)
                val cleanRemarks = remarks.trim().take(280)
                val now = System.currentTimeMillis()
                val ref = "CCEX-${cleanDate.replace("-", "").takeLast(4)}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"

                // 1. Deduct Full Product Given from Staff Vehicle Full Stock
                val outTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
                        productId = fullProd.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = fullGivenQty,
                        customerName = cleanCustomer,
                        notes = "[$ref | CROSS-CATEGORY EXCHANGE FULL GIVEN -> ${emptyProd.name} EMPTY] $cleanRemarks".trim().take(290),
                        remoteId = "${exchangeKey}_FOUT",
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                // 2. Add Empty Product Received to Staff Vehicle Empty Stock
                val inTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = cleanDate,
                        timestamp = now + 1,
                        type = TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN,
                        productId = emptyProd.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        quantity = emptyReceivedQty,
                        customerName = cleanCustomer,
                        notes = "[$ref | CROSS-CATEGORY EXCHANGE EMPTY RECD <- ${fullProd.name} FULL] $cleanRemarks".trim().take(290),
                        remoteId = "${exchangeKey}_EIN",
                        operatingMode = StockCalculator.LEDGER_MODE_MANUAL
                    )
                )

                manualDao.insertExchange(
                    ManualCustomerExchangeEntity(
                        exchangeKey = exchangeKey,
                        exchangeRef = ref,
                        businessDate = cleanDate,
                        customerName = cleanCustomer,
                        receivedCategoryName = emptyCat,
                        receivedProductId = emptyProd.id,
                        receivedProductName = emptyProd.name,
                        receivedStatus = "EMPTY",
                        receivedQty = emptyReceivedQty,
                        deliveredCategoryName = fullCat,
                        deliveredProductId = fullProd.id,
                        deliveredProductName = fullProd.name,
                        deliveredStatus = "FULL",
                        deliveredQty = fullGivenQty,
                        isMismatchConfirmed = true,
                        remarks = cleanRemarks,
                        adminId = actor.id,
                        adminName = actor.displayName,
                        linkedTxIdsCsv = "$outTxId,$inTxId",
                        createdAtMs = now,
                        updatedAtMs = now,
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        exchangeScope = "VEHICLE",
                        approvalStatus = if (isAdmin) "APPROVED" else "RECORDED"
                    )
                )

                appendManualAudit(
                    entryKind = "CROSS_CATEGORY_EXCHANGE",
                    actionType = "CROSS_CATEGORY_EXCHANGE_CREATED",
                    businessDate = cleanDate,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    admin = actor,
                    prevSummary = "",
                    newSummary = "$ref (${vehicle.name}): Gave ${fullProd.name} Full ×$fullGivenQty, Received ${emptyProd.name} Empty ×$emptyReceivedQty",
                    reason = cleanRemarks.ifBlank { "Cross-Category Full-to-Empty Exchange" },
                    nowMs = now
                )
                "Cross-Category Exchange $ref saved: ${fullProd.name} Full (-$fullGivenQty), ${emptyProd.name} Empty (+$emptyReceivedQty) on ${vehicle.name}."
            }
            OperationResult.Success(msg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to save Cross-Category Exchange.")
        }
    }

    private suspend fun appendManualAudit(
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

    private fun nextIsoDate(isoDate: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(isoDate) }.getOrNull() ?: return isoDate
        val cal = Calendar.getInstance()
        cal.time = parsed
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return sdf.format(cal.time)
    }
}
