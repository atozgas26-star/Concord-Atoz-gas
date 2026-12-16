package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.SmartQrPendingEmptyStoreReturnEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import java.util.Locale
import java.util.UUID

/**
 * Modular helper handling the unified QR-First Customer & Empty Return Store workflows
 * inside [SmartQrScanMasterCoordinator]:
 *  1. **Full Cylinder Delivery** (linked to permanent Customer ID)
 *  2. **Customer Full Exchange** (atomic Full QR delivery + Empty QR collection + auto Pending Empty)
 *  3. **Empty Return Store** (2-Phase: Vehicle Empty QR -> Pending Store Receipt -> Store Physical Confirm)
 */
internal class SmartQrCustomerOpsHelper(
    private val db: ConcordDatabase,
    private val coordinator: SmartQrScanMasterCoordinator
) {
    private val cylinderDao = db.qrCylinderDao()
    private val smartDao = db.qrSmartDao()
    private val masterDao = db.smartQrScanMasterDao()
    private val customerMasterDao = db.customerMasterDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val vehicleDao = db.vehicleDao()

    private class AbortCustomerOp(message: String) : RuntimeException(message)

    // =========================================================================
    // 1. FULL CYLINDER DELIVERY (PERMANENT CUSTOMER ID LINKED)
    // =========================================================================

    suspend fun commitFullCylinderDeliveryAtomic(
        actor: UserAccountEntity,
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        qrCodeIds: List<String>,
        createPendingEmpty: Boolean,
        expectedProductId: Long?,
        expectedBrand: String,
        businessDate: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>,
        idempotencyKey: String,
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!SmartQrScanMasterCoordinator.hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Select or create a Customer before Full Cylinder Delivery.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Full Cylinder QR to deliver.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Full Cylinder Delivery.")
        }
        val sourceVehicle = sourceVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Selected source vehicle not found.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate delivery blocked by idempotency key.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = coordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                sourceVehicleId = sourceVehicle?.id,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError(res.reason)
            }
            seen.add(res.qrCodeId)
            validated.add(res.cylinder)
        }

        val now = System.currentTimeMillis()
        val txRef = SmartQrScanMasterCoordinator.generateTxId("SQR-DEL", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortCustomerOp("Duplicate delivery blocked.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                var srcFullBeforeSum = 0
                validated.groupBy { it.productId }.forEach { (pid, cyls) ->
                    val availableFull = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, pid, openings, allTxs).first
                    } else {
                        StockCalculator.currentStoreBalance(pid, openings, allTxs).first
                    }
                    if (availableFull < cyls.size) {
                        val locLabel = sourceVehicle?.name ?: "Main Store"
                        throw AbortCustomerOp("Insufficient Full stock at $locLabel for ${cyls.first().productName} (Available: $availableFull, Scanned: ${cyls.size}). Negative stock blocked.")
                    }
                    srcFullBeforeSum += availableFull
                }

                validated.forEachIndexed { idx, cyl ->
                    val txType = if (sourceVehicle != null) {
                        TransactionType.VEHICLE_CUSTOMER_SALE
                    } else {
                        TransactionType.STORE_FULL_DISPATCH_DIRECT
                    }
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_DEL_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            customerName = cleanCustomer,
                            customerId = customerId,
                            customerCode = customerCode,
                            notes = "[Smart QR Full Delivery $txRef | Cust:${customerCode.ifBlank { cleanCustomer }} | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.CUSTOMER,
                        lifecycleStatus = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    coordinator.recordCylinderMovementInternal(
                        before = cyl,
                        after = updated,
                        opCode = "FULL_CYLINDER_DELIVERY",
                        opTitle = "Full Cylinder Delivery",
                        txRef = txRef,
                        txId = txId,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                }

                if (createPendingEmpty) {
                    validated.groupBy { it.productId to it.companyName }.forEach { (_, group) ->
                        val first = group.first()
                        smartDao.insertCustomerEmptyPending(
                            CustomerEmptyPendingRecordEntity(
                                recordKey = "DEL_PE_${txRef}_${first.productId}_${UUID.randomUUID().toString().take(5)}",
                                exchangeBatchCode = txRef,
                                customerName = cleanCustomer,
                                customerId = customerId,
                                customerCode = customerCode,
                                productId = first.productId,
                                productName = first.productName,
                                categoryName = first.gasCategory.displayName,
                                brandCompany = first.companyName.ifBlank { "C&A GAS" },
                                cylinderSize = first.cylinderSize.ifBlank { first.productName },
                                fullDeliveredQty = group.size,
                                emptyReceivedQty = 0,
                                emptyPendingQty = group.size,
                                deliveredQrIdsCsv = group.joinToString(",") { it.qrCodeId },
                                vehicleId = sourceVehicle?.id,
                                vehicleName = sourceVehicle?.name.orEmpty(),
                                staffId = actor.id,
                                staffName = actor.displayName,
                                businessDate = businessDate,
                                status = "OPEN",
                                notes = "Pending empty from Full Cylinder Delivery $txRef",
                                createdAtMs = now,
                                updatedAtMs = now
                            )
                        )
                    }
                }

                if (customerId != null) {
                    customerMasterDao.touchLastDelivery(customerId, now)
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated DB failure before Full Cylinder Delivery commit")
                }

                val qty = validated.size
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = coordinator.summarizeProductsInternal(validated),
                        brandSummary = coordinator.summarizeBrandsInternal(validated),
                        fromLocationType = if (sourceVehicle != null) CylinderLocationType.VEHICLE.name else CylinderLocationType.MAIN_STORE.name,
                        fromVehicleId = sourceVehicle?.id,
                        fromVehicleName = sourceVehicle?.name.orEmpty(),
                        toLocationType = CylinderLocationType.CUSTOMER.name,
                        customerName = cleanCustomer,
                        customerId = customerId,
                        customerCode = customerCode,
                        fullTransferredQty = qty,
                        sourceFullBefore = srcFullBeforeSum,
                        sourceFullAfter = srcFullBeforeSum - qty,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = notes.trim()
                    )
                )
                val locLabel = sourceVehicle?.name ?: "Main Store"
                val pendingSuffix = if (createPendingEmpty) " • Pending Empty +$qty" else ""
                "Full Cylinder Delivery saved ($txRef): $qty Full cylinder(s) delivered from $locLabel to $cleanCustomer${if (customerCode.isNotBlank()) " ($customerCode)" else ""}$pendingSuffix."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortCustomerOp) {
            OperationResult.ValidationError(abort.message ?: "Full Cylinder Delivery aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Full Cylinder Delivery rolled back: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // 2. CUSTOMER FULL EXCHANGE (FULL DELIVERED + EMPTY COLLECTED ATOMICALLY)
    // =========================================================================

    suspend fun commitCustomerFullExchangeAtomic(
        actor: UserAccountEntity,
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        businessDate: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>,
        idempotencyKey: String,
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!SmartQrScanMasterCoordinator.hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Select or create a Customer before Customer Full Exchange.")
        }
        val normFull = fullQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        val normEmpty = emptyQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normFull.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Full Cylinder QR for Customer Full Exchange.")
        }
        val allCombined = normFull + normEmpty
        if (allCombined.map { it.uppercase(Locale.US) }.distinct().size != allCombined.size) {
            return OperationResult.ValidationError("Duplicate QR blocked across Full and Empty scans.")
        }
        val sourceVehicle = sourceVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Selected vehicle not found.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate Customer Full Exchange blocked by idempotency key.")
        }

        val validatedFull = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normFull) {
            val res = coordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                sourceVehicleId = sourceVehicle?.id,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                staffPermissions = staffPermissions,
                businessDate = businessDate,
                exchangeScanFillMode = CylinderFillStatus.FULL
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError(res.reason)
            }
            seen.add(res.qrCodeId)
            validatedFull.add(res.cylinder)
        }

        val validatedEmpty = mutableListOf<CylinderQrEntity>()
        for (qr in normEmpty) {
            val res = coordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                sourceVehicleId = sourceVehicle?.id,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                staffPermissions = staffPermissions,
                businessDate = businessDate,
                exchangeScanFillMode = CylinderFillStatus.EMPTY
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError(res.reason)
            }
            seen.add(res.qrCodeId)
            validatedEmpty.add(res.cylinder)
        }

        val now = System.currentTimeMillis()
        val txRef = SmartQrScanMasterCoordinator.generateTxId("SQR-EX", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortCustomerOp("Duplicate exchange blocked.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                var srcFullBefore = 0
                var srcEmptyBefore = 0
                val touchedPids = (validatedFull.map { it.productId } + validatedEmpty.map { it.productId }).distinct()
                touchedPids.forEach { pid ->
                    val needFull = validatedFull.count { it.productId == pid }
                    val (balFull, balEmpty) = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, pid, openings, allTxs)
                    } else {
                        StockCalculator.currentStoreBalance(pid, openings, allTxs)
                    }
                    if (balFull < needFull) {
                        val locLabel = sourceVehicle?.name ?: "Main Store"
                        throw AbortCustomerOp("Insufficient Full stock at $locLabel (Available: $balFull, Needed: $needFull). Negative stock blocked.")
                    }
                    srcFullBefore += balFull
                    srcEmptyBefore += balEmpty
                }

                // 1) Deliver Full cylinders to Customer
                validatedFull.forEachIndexed { idx, cyl ->
                    val outType = if (sourceVehicle != null) {
                        TransactionType.VEHICLE_CUSTOMER_SALE
                    } else {
                        TransactionType.STORE_FULL_DISPATCH_DIRECT
                    }
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_EX_F_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = outType,
                            productId = cyl.productId,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            customerName = cleanCustomer,
                            customerId = customerId,
                            customerCode = customerCode,
                            notes = "[Customer Full Exchange $txRef | Full Delivered | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.CUSTOMER,
                        lifecycleStatus = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    coordinator.recordCylinderMovementInternal(
                        before = cyl,
                        after = updated,
                        opCode = "CUSTOMER_FULL_EXCHANGE_DELIVER",
                        opTitle = "Customer Exchange (Full Delivered)",
                        txRef = txRef,
                        txId = txId,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                }

                // 2) Collect Returned Empty cylinders from Customer into Vehicle (or Store)
                validatedEmpty.forEachIndexed { idx, cyl ->
                    val inType = if (sourceVehicle != null) {
                        TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                    } else {
                        TransactionType.STORE_EMPTY_FROM_CUSTOMER
                    }
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_EX_E_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = inType,
                            productId = cyl.productId,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            customerName = cleanCustomer,
                            customerId = customerId,
                            customerCode = customerCode,
                            notes = "[Customer Full Exchange $txRef | Empty Collected | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = if (sourceVehicle != null) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                        lifecycleStatus = if (sourceVehicle != null) {
                            CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name
                        } else {
                            CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name
                        },
                        vehicleId = sourceVehicle?.id,
                        vehicleName = sourceVehicle?.name.orEmpty(),
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    coordinator.recordCylinderMovementInternal(
                        before = cyl,
                        after = updated,
                        opCode = "CUSTOMER_FULL_EXCHANGE_COLLECT",
                        opTitle = "Customer Exchange (Empty Collected)",
                        txRef = txRef,
                        txId = txId,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                }

                // 3) Automatically record Pending Empty balance if fewer Empties were returned than Fulls delivered
                val pendingDiff = (validatedFull.size - validatedEmpty.size).coerceAtLeast(0)
                if (pendingDiff > 0) {
                    val primary = validatedFull.first()
                    smartDao.insertCustomerEmptyPending(
                        CustomerEmptyPendingRecordEntity(
                            recordKey = "EX_PE_${txRef}_${UUID.randomUUID().toString().take(5)}",
                            exchangeBatchCode = txRef,
                            customerName = cleanCustomer,
                            customerId = customerId,
                            customerCode = customerCode,
                            productId = primary.productId,
                            productName = primary.productName,
                            categoryName = primary.gasCategory.displayName,
                            brandCompany = primary.companyName.ifBlank { "C&A GAS" },
                            cylinderSize = primary.cylinderSize.ifBlank { primary.productName },
                            fullDeliveredQty = validatedFull.size,
                            emptyReceivedQty = validatedEmpty.size,
                            emptyPendingQty = pendingDiff,
                            deliveredQrIdsCsv = validatedFull.joinToString(",") { it.qrCodeId },
                            returnedQrIdsCsv = validatedEmpty.joinToString(",") { it.qrCodeId },
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            staffId = actor.id,
                            staffName = actor.displayName,
                            businessDate = businessDate,
                            status = if (validatedEmpty.isEmpty()) "OPEN" else "PARTIAL",
                            notes = "Shortfall from Customer Full Exchange $txRef",
                            createdAtMs = now,
                            updatedAtMs = now
                        )
                    )
                }

                if (customerId != null) {
                    customerMasterDao.touchLastDelivery(customerId, now)
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated DB failure before Customer Full Exchange commit")
                }

                val allValidated = validatedFull + validatedEmpty
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = allValidated.joinToString(",") { it.qrCodeId },
                        productSummary = coordinator.summarizeProductsInternal(allValidated),
                        brandSummary = coordinator.summarizeBrandsInternal(allValidated),
                        fromLocationType = if (sourceVehicle != null) CylinderLocationType.VEHICLE.name else CylinderLocationType.MAIN_STORE.name,
                        fromVehicleId = sourceVehicle?.id,
                        fromVehicleName = sourceVehicle?.name.orEmpty(),
                        toLocationType = CylinderLocationType.CUSTOMER.name,
                        customerName = cleanCustomer,
                        customerId = customerId,
                        customerCode = customerCode,
                        fullTransferredQty = validatedFull.size,
                        emptyTransferredQty = validatedEmpty.size,
                        sourceFullBefore = srcFullBefore,
                        sourceFullAfter = srcFullBefore - validatedFull.size,
                        sourceEmptyBefore = srcEmptyBefore,
                        sourceEmptyAfter = srcEmptyBefore + validatedEmpty.size,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = notes.trim()
                    )
                )
                val pendingNote = if (pendingDiff > 0) " • Pending Empty +$pendingDiff" else ""
                "Customer Full Exchange saved ($txRef): ${validatedFull.size} Full delivered, ${validatedEmpty.size} Empty collected for $cleanCustomer$pendingNote."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortCustomerOp) {
            OperationResult.ValidationError(abort.message ?: "Customer Full Exchange aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Customer Full Exchange rolled back: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // 3. EMPTY RETURN STORE (2-PHASE: VEHICLE EMPTY -> STORE PHYSICAL CONFIRM)
    // =========================================================================

    /**
     * Phase 1: Staff scans Empty cylinders collected in Vehicle to return to Store.
     * Records `PENDING_STORE_RECEIPT` WITHOUT inflating Store Empty stock until Store confirms.
     */
    suspend fun submitEmptyReturnStorePendingAtomic(
        actor: UserAccountEntity,
        sourceVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        businessDate: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>,
        idempotencyKey: String
    ): OperationResult {
        if (!SmartQrScanMasterCoordinator.hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty cylinder QR in Vehicle for Empty Return Store.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Empty Return Store.")
        }
        val vehicle = vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == sourceVehicleId }
            ?: return OperationResult.ValidationError("Source vehicle not found.")
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate Empty Return Store submission blocked.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = coordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.EMPTY_RETURN_STORE,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                sourceVehicleId = vehicle.id,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError(res.reason)
            }
            seen.add(res.qrCodeId)
            validated.add(res.cylinder)
        }

        val now = System.currentTimeMillis()
        val txRef = SmartQrScanMasterCoordinator.generateTxId("SQR-ERS", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortCustomerOp("Duplicate submission blocked.")
                }
                val openings = openingDao.getAllOpeningsOnce()
                val allTxs = txDao.getAllTransactionsOnce()
                var vehEmptyBefore = 0
                var storeEmptyBefore = 0
                validated.groupBy { it.productId }.forEach { (pid, cyls) ->
                    val vEmpty = StockCalculator.currentVehicleBalance(vehicle.id, pid, openings, allTxs).second
                    val sEmpty = StockCalculator.currentStoreBalance(pid, openings, allTxs).second
                    if (vEmpty < cyls.size) {
                        throw AbortCustomerOp("Insufficient Empty stock on ${vehicle.name} for ${cyls.first().productName} (Available: $vEmpty, Scanned: ${cyls.size}).")
                    }
                    vehEmptyBefore += vEmpty
                    storeEmptyBefore += sEmpty
                }

                validated.forEach { cyl ->
                    if (customerMasterDao.getActivePendingEmptyStoreReturnByQr(cyl.qrCodeId) != null) {
                        throw AbortCustomerOp("Duplicate blocked: '${cyl.qrCodeId}' is already Pending Store Receipt.")
                    }
                    customerMasterDao.insertPendingEmptyStoreReturn(
                        SmartQrPendingEmptyStoreReturnEntity(
                            returnKey = "ERS_${txRef}_${cyl.qrCodeId}",
                            transactionId = txRef,
                            qrCodeId = cyl.qrCodeId,
                            productId = cyl.productId,
                            productName = cyl.productName,
                            brandCompany = cyl.companyName.ifBlank { "C&A GAS" },
                            categoryName = cyl.gasCategory.displayName,
                            sourceVehicleId = vehicle.id,
                            sourceVehicleName = vehicle.name,
                            businessDate = businessDate,
                            submittedByUserId = actor.id,
                            submittedByUserName = actor.displayName,
                            submittedAtMs = now,
                            status = "PENDING_STORE_RECEIPT",
                            notes = notes.trim()
                        )
                    )
                    smartDao.insertAuditEventIgnore(
                        QrSmartAuditEventEntity(
                            eventKey = "ERS_PEND_${txRef}_${cyl.qrCodeId}_$now",
                            transactionId = txRef,
                            activeQrCodeId = cyl.qrCodeId,
                            eventType = "EMPTY_RETURN_STORE_PENDING",
                            actorId = actor.id,
                            actorName = actor.displayName,
                            actorRole = actor.role.name,
                            details = "Submitted Empty ${cyl.qrCodeId} from ${vehicle.name} as Pending Store Receipt (awaiting physical Store QR scan).",
                            businessDate = businessDate,
                            timestampMs = now
                        )
                    )
                }

                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.EMPTY_RETURN_STORE.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = coordinator.summarizeProductsInternal(validated),
                        brandSummary = coordinator.summarizeBrandsInternal(validated),
                        fromLocationType = CylinderLocationType.VEHICLE.name,
                        fromVehicleId = vehicle.id,
                        fromVehicleName = vehicle.name,
                        toLocationType = CylinderLocationType.MAIN_STORE.name,
                        emptyTransferredQty = validated.size,
                        sourceEmptyBefore = vehEmptyBefore,
                        sourceEmptyAfter = vehEmptyBefore, // Unchanged until Store physically confirms
                        destEmptyBefore = storeEmptyBefore,
                        destEmptyAfter = storeEmptyBefore, // Store Empty NOT inflated yet
                        status = "PENDING_STORE_RECEIPT",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = "Pending Store Receipt (physical QR scan required at Store). $notes".trim()
                    )
                )
                "Empty Return Store submitted ($txRef): ${validated.size} Empty cylinder(s) from ${vehicle.name} marked Pending Store Receipt."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortCustomerOp) {
            OperationResult.ValidationError(abort.message ?: "Empty Return Store submission aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Empty Return Store submission rolled back: ${e.message ?: "Database error"}")
        }
    }

    /**
     * Phase 2: Store staff physically scans the same Empty cylinder QR upon arrival at Store.
     * Atomically executes `Vehicle Empty -1` and `Store Empty +1`, moves cylinder to `MAIN_STORE`,
     * and marks `CONFIRMED_STORE_RECEIPT` (preventing duplicate receipt forever).
     */
    suspend fun confirmEmptyReturnStoreReceiptAtomic(
        storeActor: UserAccountEntity,
        rawQrCodeId: String,
        businessDate: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        if (!SmartQrScanMasterCoordinator.hasWriteAccess(storeActor.role, staffPermissions)) {
            return OperationResult.ValidationError("${storeActor.role.displayLabel} has view-only access and cannot confirm Store receipt.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val pending = customerMasterDao.getActivePendingEmptyStoreReturnByQr(qrId)
            ?: return OperationResult.ValidationError("No Pending Store Receipt found for Empty QR '$qrId' (already confirmed or not submitted).")
        val cyl = cylinderDao.getByQrCodeId(qrId)
            ?: return OperationResult.ValidationError("QR '$qrId' not found in global registry.")
        if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
            return OperationResult.ValidationError("Status mismatch: '$qrId' is ${cyl.fillStatus.label}, expected EMPTY.")
        }
        if (cyl.locationType != CylinderLocationType.VEHICLE || cyl.vehicleId != pending.sourceVehicleId) {
            return OperationResult.ValidationError("Ownership mismatch: '$qrId' is no longer on ${pending.sourceVehicleName}.")
        }

        val now = System.currentTimeMillis()
        val confirmKey = "ERS_CFM_${pending.returnKey}"
        return try {
            val msg = db.withTransaction {
                val freshPending = customerMasterDao.getActivePendingEmptyStoreReturnByQr(qrId)
                    ?: throw AbortCustomerOp("Duplicate Store receipt blocked: '$qrId' was already confirmed.")
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val vehEmptyBefore = StockCalculator.currentVehicleBalance(freshPending.sourceVehicleId, cyl.productId, openings, allTxs).second
                val storeEmptyBefore = StockCalculator.currentStoreBalance(cyl.productId, openings, allTxs).second
                if (vehEmptyBefore < 1) {
                    throw AbortCustomerOp("Insufficient Empty stock on ${freshPending.sourceVehicleName} to complete Store receipt.")
                }

                val txId = txDao.insert(
                    StockTransactionEntity(
                        remoteId = confirmKey,
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                        productId = cyl.productId,
                        vehicleId = freshPending.sourceVehicleId,
                        vehicleName = freshPending.sourceVehicleName,
                        quantity = 1,
                        staffId = storeActor.id,
                        staffName = storeActor.displayName,
                        notes = "[Empty Return Store Confirmed ${freshPending.transactionId} | QR:${cyl.qrCodeId}] $notes".trim(),
                        operatingMode = StockCalculator.LEDGER_MODE_QR
                    )
                )

                val updatedCyl = cyl.copy(
                    fillStatus = CylinderFillStatus.EMPTY,
                    locationType = CylinderLocationType.MAIN_STORE,
                    lifecycleStatus = CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name,
                    vehicleId = null,
                    vehicleName = "",
                    customerName = "",
                    responsibleStaffId = storeActor.id,
                    responsibleStaffName = storeActor.displayName,
                    lastTransactionRef = freshPending.transactionId,
                    updatedAtMs = now
                )
                cylinderDao.update(updatedCyl)
                coordinator.recordCylinderMovementInternal(
                    before = cyl,
                    after = updatedCyl,
                    opCode = "EMPTY_RETURN_STORE_CONFIRMED",
                    opTitle = "Empty Return Store Confirmed",
                    txRef = freshPending.transactionId,
                    txId = txId,
                    actor = storeActor,
                    businessDate = businessDate,
                    now = now
                )

                customerMasterDao.updatePendingEmptyStoreReturn(
                    freshPending.copy(
                        status = "CONFIRMED_STORE_RECEIPT",
                        confirmedByUserId = storeActor.id,
                        confirmedByUserName = storeActor.displayName,
                        confirmedAtMs = now,
                        notes = listOf(freshPending.notes, notes.trim()).filter { it.isNotBlank() }.joinToString(" | ")
                    )
                )

                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = confirmKey,
                        transactionId = "${freshPending.transactionId}-CFM",
                        operationType = SmartQrMasterOperation.EMPTY_RETURN_STORE.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = cyl.qrCodeId,
                        productSummary = "${cyl.productName} x1",
                        brandSummary = "${cyl.companyName.ifBlank { "C&A GAS" }} x1",
                        fromLocationType = CylinderLocationType.VEHICLE.name,
                        fromVehicleId = freshPending.sourceVehicleId,
                        fromVehicleName = freshPending.sourceVehicleName,
                        toLocationType = CylinderLocationType.MAIN_STORE.name,
                        emptyTransferredQty = 1,
                        sourceEmptyBefore = vehEmptyBefore,
                        sourceEmptyAfter = vehEmptyBefore - 1,
                        destEmptyBefore = storeEmptyBefore,
                        destEmptyAfter = storeEmptyBefore + 1,
                        status = "CONFIRMED_STORE_RECEIPT",
                        staffId = freshPending.submittedByUserId,
                        staffName = freshPending.submittedByUserName,
                        staffRole = "STAFF",
                        confirmedByAdminId = storeActor.id,
                        confirmedByAdminName = storeActor.displayName,
                        confirmedAtMs = now,
                        notes = "Store physically scanned & confirmed receipt. $notes".trim()
                    )
                )
                "Store Receipt Confirmed (${freshPending.transactionId}): '${cyl.qrCodeId}' received into Main Store (${freshPending.sourceVehicleName} Empty -1, Main Store Empty +1)."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortCustomerOp) {
            OperationResult.ValidationError(abort.message ?: "Store Empty confirmation aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Store Empty confirmation rolled back: ${e.message ?: "Database error"}")
        }
    }
}
