package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.QrSupplyChainSyncStatus
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEmptyReturnItemEntity
import com.example.data.local.SupplierEmptyReturnStatus
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.QrStickerStatus
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import java.util.Locale

/**
 * Modular helper implementing Supplier Empty Return and Supplier Cylinder Replacement
 * inside [SmartQrScanMasterCoordinator].
 *
 * Access: **ADMIN ONLY** (`UserRole.ADMIN` active account). Staff, Owner, Supervisor, and Guest are strictly blocked.
 * Guarantees:
 * - Atomic Room transactions with unique idempotencyKey deduplication
 * - Zero negative stock, zero double-counting, zero silent overwrites of existing QR records
 * - Preserves supplier-wise return history (`supplier_empty_return_batches` & items)
 *   and replacement history (`qr_replacement_history` + `smart_qr_movement_ledger`)
 */
internal class SmartQrSupplierOpsHelper(
    private val db: ConcordDatabase,
    private val coordinator: SmartQrScanMasterCoordinator
) {
    private val cylinderDao = db.qrCylinderDao()
    private val qrSerialDao = db.qrSerialDao()
    private val smartDao = db.qrSmartDao()
    private val masterDao = db.smartQrScanMasterDao()
    private val supplyDao = db.purchaseAndSupplierReturnDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val supplierDao = db.supplierDao()

    private class AbortSupplierOp(message: String) : RuntimeException(message)

    // =========================================================================
    // 1. SUPPLIER EMPTY CYLINDER RETURN (STORE EMPTY -N -> SUPPLIER / REFILL)
    // =========================================================================

    suspend fun commitSupplierEmptyReturnAtomic(
        actor: UserAccountEntity,
        supplierId: Long? = null,
        supplierName: String,
        qrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        categoryName: String = "",
        returnReason: String = "Supplier Empty Cylinder Return",
        businessDate: String,
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = SmartQrScanMasterCoordinator.generateTxId("SUP-RET", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)) {
            val msg = "Access denied: Supplier Empty Return is restricted to Admin only."
            coordinator.logUnauthorizedOperationAttempt(
                actor = actor,
                operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
                qrId = qrCodeIds.firstOrNull().orEmpty(),
                reason = msg,
                businessDate = businessDate
            )
            return OperationResult.ValidationError(msg)
        }
        val cleanSupplier = supplierName.trim()
        if (cleanSupplier.isBlank()) {
            return OperationResult.ValidationError("Select a Supplier before confirming Supplier Empty Return.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty cylinder QR to return to supplier.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR detected in Supplier Empty Return batch.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null ||
            supplyDao.getSupplierReturnByKey(idempotencyKey) != null
        ) {
            return OperationResult.ValidationError("Duplicate submission blocked: Supplier Empty Return ($idempotencyKey) already recorded.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = coordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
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

        val resolvedSupplierId = supplierId ?: supplierDao.findByNameIgnoreCase(cleanSupplier)?.id
        val cleanReason = returnReason.trim().ifBlank { "Supplier Empty Cylinder Return" }
        val cleanNotes = notes.trim()
        val now = System.currentTimeMillis()
        val txRef = SmartQrScanMasterCoordinator.generateTxId("SQR-SR", businessDate)

        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null ||
                    supplyDao.getSupplierReturnByKey(idempotencyKey) != null
                ) {
                    throw AbortSupplierOp("Duplicate Supplier Empty Return blocked by idempotency key.")
                }

                // Re-verify live DB cylinder state inside atomic transaction (race-safe)
                val liveValidated = validated.map { initial ->
                    val fresh = cylinderDao.getByQrCodeId(initial.qrCodeId)
                        ?: throw AbortSupplierOp("QR '${initial.qrCodeId}' no longer exists in registry.")
                    if (!fresh.isActive || fresh.replacedByQrCodeId.isNotBlank()) {
                        throw AbortSupplierOp("QR '${fresh.qrCodeId}' is inactive/retired.")
                    }
                    if (fresh.fillStatus != CylinderFillStatus.EMPTY) {
                        throw AbortSupplierOp("QR '${fresh.qrCodeId}' is ${fresh.fillStatus.label}, not EMPTY.")
                    }
                    if (fresh.locationType != CylinderLocationType.MAIN_STORE) {
                        throw AbortSupplierOp("QR '${fresh.qrCodeId}' is already at ${fresh.locationDisplayLabel}, not Main Store.")
                    }
                    fresh
                }

                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                val byProduct = liveValidated.groupBy { it.productId }
                var storeEmptyBeforeSum = 0
                byProduct.forEach { (pid, cyls) ->
                    val storeEmpty = StockCalculator.currentStoreBalance(pid, openings, allTxs).second
                    if (storeEmpty < cyls.size) {
                        throw AbortSupplierOp(
                            "Insufficient Store Empty stock for ${cyls.first().productName} (Available: $storeEmpty, Scanned: ${cyls.size}). Negative stock blocked."
                        )
                    }
                    storeEmptyBeforeSum += storeEmpty
                }

                var groupIndex = 0
                byProduct.forEach { (pid, cyls) ->
                    val sample = cyls.first()
                    val groupQrs = cyls.map { it.qrCodeId }
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_SR_${pid}",
                            businessDate = businessDate,
                            timestamp = now,
                            type = TransactionType.STORE_EMPTY_DISPATCH,
                            productId = pid,
                            vehicleId = null,
                            vehicleName = null,
                            quantity = cyls.size,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            purchaseCompanyName = cleanSupplier,
                            customerName = cleanSupplier,
                            notes = "[Smart QR Supplier Empty Return $txRef | Supplier:$cleanSupplier | QRs:${groupQrs.joinToString(",")}] $cleanNotes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )

                    val batchKey = if (byProduct.size == 1) idempotencyKey else "${idempotencyKey}_P$groupIndex"
                    val batchRef = if (byProduct.size == 1) txRef else "$txRef-${groupIndex + 1}"
                    val brandSummary = cyls.map { it.companyName.ifBlank { "C&A GAS" } }.distinct().joinToString(", ")

                    supplyDao.insertSupplierReturnBatch(
                        SupplierEmptyReturnBatchEntity(
                            returnKey = batchKey,
                            returnReference = batchRef,
                            businessDate = businessDate,
                            preparedAtMs = now,
                            handoverConfirmedAtMs = now,
                            supplierId = resolvedSupplierId,
                            supplierName = cleanSupplier,
                            categoryName = categoryName.ifBlank { sample.gasCategory.displayName },
                            productId = pid,
                            productName = sample.productName,
                            brandName = brandSummary,
                            cylinderCondition = CylinderFillStatus.EMPTY.name,
                            returnReason = cleanReason,
                            plannedQty = cyls.size,
                            handoverScannedQty = cyls.size,
                            qrSerialsCsv = groupQrs.joinToString(","),
                            status = SupplierEmptyReturnStatus.HANDOVER_CONFIRMED.name,
                            preparedById = actor.id,
                            preparedByName = actor.displayName,
                            verifiedById = actor.id,
                            verifiedByName = actor.displayName,
                            supplierReceivedByName = cleanSupplier,
                            linkedTransactionId = txId,
                            notes = cleanNotes.take(280),
                            syncStatus = QrSupplyChainSyncStatus.PENDING.name
                        )
                    )

                    val itemRows = mutableListOf<SupplierEmptyReturnItemEntity>()
                    cyls.forEach { cyl ->
                        val updated = cyl.copy(
                            fillStatus = CylinderFillStatus.EMPTY,
                            locationType = CylinderLocationType.REFILL_PLANT,
                            lifecycleStatus = CylinderLifecycleStatus.AT_REFILL_PLANT.name,
                            supplierName = cleanSupplier,
                            vehicleId = null,
                            vehicleName = "",
                            customerName = "",
                            isPendingEmptyReturn = false,
                            responsibleStaffId = actor.id,
                            responsibleStaffName = actor.displayName,
                            lastTransactionRef = batchRef,
                            lastOperationSummary = "SUPPLIER_RETURNED:$batchRef → $cleanSupplier",
                            updatedAtMs = now
                        )
                        cylinderDao.update(updated)
                        itemRows.add(
                            SupplierEmptyReturnItemEntity(
                                returnKey = batchKey,
                                qrCodeId = cyl.qrCodeId,
                                productId = cyl.productId,
                                productName = cyl.productName,
                                brandName = cyl.companyName.ifBlank { "C&A GAS" },
                                scannedAtMs = now,
                                verifiedByName = actor.displayName
                            )
                        )
                        coordinator.recordCylinderMovementInternal(
                            before = cyl,
                            after = updated,
                            opCode = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.name,
                            opTitle = "Supplier Empty Return ($cleanSupplier)",
                            txRef = batchRef,
                            txId = txId,
                            actor = actor,
                            businessDate = businessDate,
                            now = now
                        )
                    }
                    supplyDao.insertSupplierReturnItems(itemRows)
                    groupIndex++
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated database transaction failure before commit")
                }

                val totalQty = liveValidated.size
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = liveValidated.joinToString(",") { it.qrCodeId },
                        productSummary = coordinator.summarizeProductsInternal(liveValidated),
                        brandSummary = coordinator.summarizeBrandsInternal(liveValidated),
                        fromLocationType = CylinderLocationType.MAIN_STORE.name,
                        toLocationType = CylinderLocationType.SUPPLIER.name,
                        customerName = cleanSupplier,
                        emptyTransferredQty = totalQty,
                        sourceEmptyBefore = storeEmptyBeforeSum,
                        sourceEmptyAfter = storeEmptyBeforeSum - totalQty,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = buildString {
                            append("Supplier: $cleanSupplier")
                            if (cleanNotes.isNotBlank()) append(" • $cleanNotes")
                        }
                    )
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SQR_SUP_RET_${idempotencyKey}",
                        transactionId = txRef,
                        activeQrCodeId = liveValidated.first().qrCodeId,
                        eventType = "SUPPLIER_EMPTY_RETURN",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = "EMPTY @ MAIN_STORE",
                        newStatus = "EMPTY @ SUPPLIER ($cleanSupplier)",
                        previousLocation = "Main Store",
                        newLocation = "Supplier: $cleanSupplier",
                        details = "Returned $totalQty Empty cylinder(s) to $cleanSupplier ($txRef). Store Empty: $storeEmptyBeforeSum → ${storeEmptyBeforeSum - totalQty}.",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                "Supplier Empty Return saved ($txRef): $totalQty Empty cylinder(s) returned to $cleanSupplier. Store Empty: $storeEmptyBeforeSum → ${storeEmptyBeforeSum - totalQty}."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortSupplierOp) {
            OperationResult.ValidationError(abort.message ?: "Supplier Empty Return aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Supplier Empty Return rolled back (zero partial updates): ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // 2. SUPPLIER CYLINDER REPLACEMENT (OLD DAMAGED QR -> NEW REPLACEMENT QR)
    // =========================================================================

    /**
     * Validates a candidate Replacement Cylinder QR before confirming a Supplier Replacement.
     * Prevents:
     * - Scanning the same QR twice (newQr == oldQr)
     * - Re-registering an already-active cylinder QR
     * - Overwriting an existing retired/historical QR record
     * - Reusing an already ASSIGNED or RETIRED sticker
     */
    suspend fun validateSupplierReplacementNewQr(
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String
    ): BatchScanItemResult {
        val now = System.currentTimeMillis()
        val newQrId = QrInventoryCoordinator.normalizeQrCodeId(rawNewQrCodeId)
        val oldQrId = QrInventoryCoordinator.normalizeQrCodeId(rawOldQrCodeId)

        if (!SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)) {
            val msg = "Access denied: Supplier Replacement is restricted to Admin only."
            coordinator.logUnauthorizedOperationAttempt(
                actor = actor,
                operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
                qrId = newQrId,
                reason = msg,
                businessDate = businessDate
            )
            return BatchScanItemResult(newQrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }
        if (newQrId.isBlank() || newQrId.length < 3) {
            val msg = "Invalid replacement QR format: '$rawNewQrCodeId'."
            coordinator.logRejectedInternal(actor, newQrId.ifBlank { rawNewQrCodeId }, SmartQrMasterOperation.SUPPLIER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(rawNewQrCodeId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }
        if (oldQrId.isNotBlank() && newQrId.equals(oldQrId, ignoreCase = true)) {
            val msg = "Same QR blocked: Replacement QR '$newQrId' cannot be identical to Old Cylinder QR."
            coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.SUPPLIER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(newQrId, BatchScanStatus.DUPLICATE, msg, scannedAtMs = now)
        }

        val existingCylinder = cylinderDao.getByQrCodeId(newQrId)
        if (existingCylinder != null) {
            val msg = if (existingCylinder.isActive && existingCylinder.replacedByQrCodeId.isBlank()) {
                "Already-active QR blocked: '$newQrId' is currently registered as active ${existingCylinder.productName} (${existingCylinder.companyName}) at ${existingCylinder.locationDisplayLabel}."
            } else {
                "Historical QR blocked: '$newQrId' already exists as a retired/replaced QR record and cannot be overwritten."
            }
            coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.SUPPLIER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(
                qrCodeId = newQrId,
                status = BatchScanStatus.DUPLICATE,
                reason = msg,
                cylinder = existingCylinder,
                productId = existingCylinder.productId,
                productName = existingCylinder.productName,
                categoryName = existingCylinder.gasCategory.displayName,
                brandCompany = existingCylinder.companyName,
                cylinderSize = existingCylinder.cylinderSize,
                detectedFillStatus = existingCylinder.fillStatus,
                detectedLocation = existingCylinder.locationType,
                scannedAtMs = now
            )
        }

        val sticker = qrSerialDao.getStickerByQrId(newQrId)
        if (sticker != null && sticker.status != QrStickerStatus.UNUSED.name) {
            val msg = "QR sticker '$newQrId' is already ${sticker.status} and cannot be registered as a replacement."
            coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.SUPPLIER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(newQrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }

        return BatchScanItemResult(
            qrCodeId = newQrId,
            status = BatchScanStatus.ACCEPTED,
            reason = "Verified available replacement QR '$newQrId' ready to link with old cylinder.",
            scannedAtMs = now
        )
    }

    /**
     * Atomically replaces an old/damaged cylinder with a supplier replacement cylinder:
     * - Links old QR and replacement QR via shared `cylinderIdentityId` and `replacedByQrCodeId`
     * - Marks old cylinder inactive / returned to supplier (`locationType = SUPPLIER`, `isActive = false`)
     * - Registers the replacement cylinder under the exact product category, brand, gas type,
     *   fill status, and active stock location (ZERO stock transaction = ZERO double-counting!)
     * - Saves complete replacement history (old QR, new QR, supplier, date, time, user)
     */
    suspend fun commitSupplierReplacementAtomic(
        actor: UserAccountEntity,
        supplierName: String,
        rawOldQrCodeId: String,
        rawNewQrCodeId: String,
        businessDate: String,
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = SmartQrScanMasterCoordinator.generateTxId("SUP-REP", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)) {
            val msg = "Access denied: Supplier Replacement is restricted to Admin only."
            coordinator.logUnauthorizedOperationAttempt(
                actor = actor,
                operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
                qrId = rawOldQrCodeId,
                reason = msg,
                businessDate = businessDate
            )
            return OperationResult.ValidationError(msg)
        }
        val cleanSupplier = supplierName.trim()
        if (cleanSupplier.isBlank()) {
            return OperationResult.ValidationError("Select a Supplier before confirming Supplier Replacement.")
        }
        val oldQrId = QrInventoryCoordinator.normalizeQrCodeId(rawOldQrCodeId)
        val newQrId = QrInventoryCoordinator.normalizeQrCodeId(rawNewQrCodeId)
        if (oldQrId.isBlank() || newQrId.isBlank()) {
            return OperationResult.ValidationError("Scan both the Old/Damaged cylinder QR and the New Replacement cylinder QR.")
        }
        if (oldQrId.equals(newQrId, ignoreCase = true)) {
            return OperationResult.ValidationError("Same QR blocked: Replacement QR cannot be identical to Old Cylinder QR.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate submission blocked: Supplier Replacement ($idempotencyKey) already recorded.")
        }

        // Pre-validate both QRs
        val oldCheck = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
            rawQrCodeId = oldQrId,
            actor = actor,
            staffPermissions = staffPermissions,
            businessDate = businessDate
        )
        if (oldCheck.status != BatchScanStatus.ACCEPTED || oldCheck.cylinder == null) {
            return OperationResult.ValidationError(oldCheck.reason)
        }
        val newCheck = validateSupplierReplacementNewQr(
            rawNewQrCodeId = newQrId,
            rawOldQrCodeId = oldQrId,
            actor = actor,
            staffPermissions = staffPermissions,
            businessDate = businessDate
        )
        if (newCheck.status != BatchScanStatus.ACCEPTED) {
            return OperationResult.ValidationError(newCheck.reason)
        }

        val cleanNotes = notes.trim()
        val now = System.currentTimeMillis()
        val txRef = SmartQrScanMasterCoordinator.generateTxId("SQR-SREP", businessDate)
        val replacementReason = buildString {
            append("Supplier Replacement ($cleanSupplier)")
            if (cleanNotes.isNotBlank()) append(" • $cleanNotes")
        }

        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortSupplierOp("Duplicate Supplier Replacement blocked by idempotency key.")
                }

                // Re-read inside transaction for strict race safety
                val oldCyl = cylinderDao.getByQrCodeId(oldQrId)
                    ?: throw AbortSupplierOp("Old cylinder QR '$oldQrId' not found.")
                if (!oldCyl.isActive || oldCyl.replacedByQrCodeId.isNotBlank()) {
                    throw AbortSupplierOp("Old cylinder QR '$oldQrId' was already replaced or retired.")
                }
                if (cylinderDao.getByQrCodeId(newQrId) != null) {
                    throw AbortSupplierOp("Replacement QR '$newQrId' is already registered and cannot be duplicated.")
                }

                val newSticker = qrSerialDao.getStickerByQrId(newQrId)
                if (newSticker != null && newSticker.status != QrStickerStatus.UNUSED.name) {
                    throw AbortSupplierOp("Replacement QR sticker '$newQrId' is already ${newSticker.status}.")
                }

                val identityId = oldCyl.effectiveCylinderId
                val replacementLocation = if (oldCyl.locationType == CylinderLocationType.DAMAGED_QUARANTINE) {
                    CylinderLocationType.MAIN_STORE
                } else {
                    oldCyl.locationType
                }
                val replacementFill = if (oldCyl.fillStatus == CylinderFillStatus.DAMAGED) {
                    CylinderFillStatus.EMPTY
                } else {
                    oldCyl.fillStatus
                }
                val replacementLifecycle = when {
                    replacementLocation == CylinderLocationType.MAIN_STORE && replacementFill == CylinderFillStatus.EMPTY ->
                        CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name
                    replacementFill == CylinderFillStatus.FULL ->
                        CylinderLifecycleStatus.AVAILABLE_FULL.name
                    else -> oldCyl.lifecycleStatus
                }

                // 1. Mark old cylinder retired / returned to supplier & linked to replacement QR
                val retiredOld = oldCyl.copy(
                    isActive = false,
                    cylinderIdentityId = identityId,
                    replacedByQrCodeId = newQrId,
                    locationType = CylinderLocationType.SUPPLIER,
                    supplierName = cleanSupplier,
                    vehicleId = null,
                    vehicleName = "",
                    isPendingEmptyReturn = false,
                    responsibleStaffId = actor.id,
                    responsibleStaffName = actor.displayName,
                    lastTransactionRef = txRef,
                    lastOperationSummary = "SUPPLIER_REPLACED:$txRef → $newQrId ($cleanSupplier)",
                    updatedAtMs = now
                )
                cylinderDao.update(retiredOld)

                // 2. Register replacement cylinder under exact product, category, brand & active stock location
                //    ZERO stock transaction inserted -> prevents double-counting inventory!
                val replacementCyl = oldCyl.copy(
                    qrCodeId = newQrId,
                    cylinderIdentityId = identityId,
                    replacedByQrCodeId = "",
                    fillStatus = replacementFill,
                    locationType = replacementLocation,
                    lifecycleStatus = replacementLifecycle,
                    supplierName = cleanSupplier,
                    isActive = true,
                    responsibleStaffId = actor.id,
                    responsibleStaffName = actor.displayName,
                    lastTransactionRef = txRef,
                    lastOperationSummary = "SUPPLIER_REPLACEMENT:$txRef (Replaced $oldQrId via $cleanSupplier)",
                    createdAtMs = now,
                    updatedAtMs = now
                )
                cylinderDao.insert(replacementCyl)

                // 3. Update sticker statuses if present in sticker master
                qrSerialDao.getStickerByQrId(oldQrId)?.let { oldSt ->
                    qrSerialDao.updateSticker(
                        oldSt.copy(
                            status = QrStickerStatus.RETIRED.name,
                            replacedByQrId = newQrId,
                            retiredReason = replacementReason,
                            updatedAtMs = now
                        )
                    )
                }
                if (newSticker != null) {
                    qrSerialDao.updateSticker(
                        newSticker.copy(
                            status = QrStickerStatus.ASSIGNED.name,
                            assignedProductId = oldCyl.productId,
                            assignedProductName = oldCyl.productName,
                            updatedAtMs = now
                        )
                    )
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated database failure before replacement commit")
                }

                // 4. Record replacement history (reusing qr_replacement_history)
                smartDao.insertReplacement(
                    QrReplacementHistoryEntity(
                        replacementCode = txRef,
                        cylinderIdentityId = identityId,
                        oldQrCodeId = oldQrId,
                        newQrCodeId = newQrId,
                        productId = oldCyl.productId,
                        productName = oldCyl.productName,
                        categoryName = oldCyl.gasCategory.displayName,
                        brandCompany = oldCyl.companyName,
                        cylinderSize = oldCyl.cylinderSize,
                        fillStatus = replacementFill.name,
                        locationType = replacementLocation.name,
                        locationLabel = replacementCyl.locationDisplayLabel,
                        oldQrReadable = true,
                        requiresAdminVerification = false,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        verifiedByAdminName = cleanSupplier,
                        verifiedAtMs = now,
                        reason = replacementReason,
                        timestampMs = now
                    )
                )

                // 5. Record Smart QR Movement Ledger (zero stock delta)
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.SUPPLIER_REPLACEMENT.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = "$oldQrId,$newQrId",
                        productSummary = "${oldCyl.productName} x1",
                        brandSummary = "${oldCyl.companyName.ifBlank { "C&A GAS" }} x1",
                        fromLocationType = oldCyl.locationType.name,
                        fromVehicleId = oldCyl.vehicleId,
                        fromVehicleName = oldCyl.vehicleName,
                        toLocationType = CylinderLocationType.SUPPLIER.name,
                        customerName = cleanSupplier,
                        fullTransferredQty = 0,
                        emptyTransferredQty = 0,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = "Old QR: $oldQrId → Replacement QR: $newQrId • Supplier: $cleanSupplier${if (cleanNotes.isNotBlank()) " • $cleanNotes" else ""}"
                    )
                )

                // 6. Log permanent scan & audit trails (ZERO StockTransactionEntity -> zero double-count)
                coordinator.recordCylinderMovementInternal(
                    before = oldCyl,
                    after = replacementCyl,
                    opCode = SmartQrMasterOperation.SUPPLIER_REPLACEMENT.name,
                    opTitle = "Supplier Replacement ($cleanSupplier)",
                    txRef = txRef,
                    txId = 0L,
                    actor = actor,
                    businessDate = businessDate,
                    now = now
                )
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SQR_SUP_REP_${idempotencyKey}",
                        transactionId = txRef,
                        cylinderIdentityId = identityId,
                        activeQrCodeId = newQrId,
                        relatedQrCodeId = oldQrId,
                        eventType = "SUPPLIER_REPLACEMENT",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = "${oldCyl.fillStatus.name}@${oldCyl.locationType.name}",
                        newStatus = "${replacementFill.name}@${replacementLocation.name}",
                        previousLocation = oldCyl.locationDisplayLabel,
                        newLocation = replacementCyl.locationDisplayLabel,
                        details = "Supplier Replacement via $cleanSupplier: Old QR $oldQrId retired & linked → New QR $newQrId registered (${oldCyl.productName}, ${oldCyl.companyName}). Zero stock double-count.",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                "Supplier Replacement saved ($txRef): Old QR $oldQrId retired → New QR $newQrId registered (${oldCyl.productName} • ${oldCyl.companyName}) via $cleanSupplier. Inventory count unchanged (no double-counting)."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortSupplierOp) {
            OperationResult.ValidationError(abort.message ?: "Supplier Replacement aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Supplier Replacement rolled back (zero partial updates): ${e.message ?: "Database error"}")
        }
    }
}
