package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.StockTransactionEntity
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
import com.example.data.model.UserRole
import java.util.Locale
import java.util.UUID

/**
 * Modular helper handling **Customer Cylinder Replacement** (`CUSTOMER_CYLINDER_REPLACEMENT`)
 * inside [SmartQrScanMasterCoordinator].
 *
 * Access: **Admin + Authorized Staff** (`UserRole.ADMIN` or `UserRole.STAFF` with QR/Exchange access).
 * Owner, Supervisor, and Guest are strictly blocked (view-only).
 *
 * Supports:
 * 1. Physical swap: Customer returns Old/Damaged cylinder QR and receives a registered active FULL
 *    cylinder QR from Vehicle (or Main Store for Admin) — updates Stock atomically (`Full -1, Empty +1`)
 *    and links both QR records cleanly without double-counting.
 * 2. 1:1 Unused QR swap: Old/Damaged customer cylinder QR retired and linked to an unused new QR
 *    under the exact customer, product, and brand with zero double-counting.
 */
internal class SmartQrCustomerReplacementHelper(
    private val db: ConcordDatabase,
    private val coordinator: SmartQrScanMasterCoordinator
) {
    private val cylinderDao = db.qrCylinderDao()
    private val qrSerialDao = db.qrSerialDao()
    private val smartDao = db.qrSmartDao()
    private val masterDao = db.smartQrScanMasterDao()
    private val customerMasterDao = db.customerMasterDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val vehicleDao = db.vehicleDao()

    private class AbortCustomerReplacement(message: String) : RuntimeException(message)

    suspend fun validateCustomerReplacementOldQr(
        rawOldQrCodeId: String,
        customerName: String,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String
    ): BatchScanItemResult {
        val now = System.currentTimeMillis()
        val oldQrId = QrInventoryCoordinator.normalizeQrCodeId(rawOldQrCodeId)

        if (!actor.isActive || !SmartQrScanMasterCoordinator.hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(oldQrId, BatchScanStatus.INVALID, "${actor.role.displayLabel} has view-only access.", scannedAtMs = now)
        }
        if (oldQrId.isBlank() || oldQrId.length < 3) {
            val msg = "Invalid QR format: '$rawOldQrCodeId'."
            coordinator.logRejectedInternal(actor, oldQrId.ifBlank { rawOldQrCodeId }, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(rawOldQrCodeId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }

        val sticker = qrSerialDao.getStickerByQrId(oldQrId)
        if (sticker != null && sticker.status == QrStickerStatus.RETIRED.name) {
            val msg = "Inactive/Retired QR '$oldQrId' cannot be used."
            coordinator.logRejectedInternal(actor, oldQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(oldQrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }

        val cyl = cylinderDao.getByQrCodeId(oldQrId)
            ?: return BatchScanItemResult(
                oldQrId,
                BatchScanStatus.INVALID,
                "Unknown QR '$oldQrId' is not registered in the global C&A GAS QR registry.",
                scannedAtMs = now
            ).also {
                coordinator.logRejectedInternal(actor, oldQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, it.reason, businessDate, now)
            }

        if (!cyl.isActive || cyl.replacedByQrCodeId.isNotBlank()) {
            val msg = "Inactive QR '$oldQrId' has already been replaced by '${cyl.replacedByQrCodeId}'."
            coordinator.logRejectedInternal(actor, oldQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        if (cyl.locationType != CylinderLocationType.CUSTOMER &&
            !(cyl.locationType == CylinderLocationType.DAMAGED_QUARANTINE && cyl.customerName.isNotBlank())
        ) {
            val msg = "Wrong location: '$oldQrId' is currently at ${cyl.locationDisplayLabel}, not held by a customer."
            coordinator.logRejectedInternal(actor, oldQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        val cleanCust = customerName.trim()
        if (cleanCust.isNotBlank() &&
            cyl.customerName.isNotBlank() &&
            !cyl.customerName.equals(cleanCust, ignoreCase = true)
        ) {
            val msg = "Customer mismatch: '$oldQrId' is assigned to '${cyl.customerName}', not '$cleanCust'."
            coordinator.logRejectedInternal(actor, oldQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }

        return toItemResult(
            cyl = cyl,
            status = BatchScanStatus.ACCEPTED,
            reason = "Verified Old/Damaged Customer Cylinder: ${cyl.qrCodeId} • ${cyl.productName} (${cyl.companyName.ifBlank { "C&A GAS" }})",
            now = now
        )
    }

    suspend fun validateCustomerReplacementNewQr(
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        sourceVehicleId: Long?,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String
    ): BatchScanItemResult {
        val now = System.currentTimeMillis()
        val newQrId = QrInventoryCoordinator.normalizeQrCodeId(rawNewQrCodeId)
        val oldQrId = QrInventoryCoordinator.normalizeQrCodeId(rawOldQrCodeId)

        if (!actor.isActive || !SmartQrScanMasterCoordinator.hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(newQrId, BatchScanStatus.INVALID, "${actor.role.displayLabel} has view-only access.", scannedAtMs = now)
        }
        if (actor.role == UserRole.STAFF && sourceVehicleId == null) {
            return BatchScanItemResult(newQrId, BatchScanStatus.INVALID, "Staff must select a Source Vehicle for replacement.", scannedAtMs = now)
        }
        if (newQrId.isBlank() || newQrId.length < 3) {
            val msg = "Invalid replacement QR format: '$rawNewQrCodeId'."
            coordinator.logRejectedInternal(actor, newQrId.ifBlank { rawNewQrCodeId }, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(rawNewQrCodeId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }
        if (oldQrId.isNotBlank() && newQrId.equals(oldQrId, ignoreCase = true)) {
            val msg = "Same QR blocked: Replacement QR '$newQrId' cannot be identical to Old Cylinder QR."
            coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(newQrId, BatchScanStatus.DUPLICATE, msg, scannedAtMs = now)
        }

        val oldCyl = if (oldQrId.isNotBlank()) cylinderDao.getByQrCodeId(oldQrId) else null
        val newCyl = cylinderDao.getByQrCodeId(newQrId)

        if (newCyl != null) {
            if (!newCyl.isActive || newCyl.replacedByQrCodeId.isNotBlank()) {
                val msg = "Inactive/Retired QR blocked: '$newQrId' has already been replaced or retired."
                coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                return toItemResult(newCyl, BatchScanStatus.DUPLICATE, msg, now)
            }
            if (newCyl.locationType == CylinderLocationType.CUSTOMER) {
                val msg = "Duplicate QR blocked: '$newQrId' is already delivered to customer '${newCyl.customerName}'."
                coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                return toItemResult(newCyl, BatchScanStatus.DUPLICATE, msg, now)
            }
            if (newCyl.locationType == CylinderLocationType.REFILL_PLANT || newCyl.locationType == CylinderLocationType.SUPPLIER) {
                val msg = "Wrong location: '$newQrId' is at ${newCyl.locationDisplayLabel}."
                coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                return toItemResult(newCyl, BatchScanStatus.INVALID, msg, now)
            }
            if (newCyl.fillStatus != CylinderFillStatus.FULL) {
                val msg = "Wrong status: Replacement stock QR '$newQrId' is ${newCyl.fillStatus.label}, expected FULL."
                coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                return toItemResult(newCyl, BatchScanStatus.INVALID, msg, now)
            }
            if (sourceVehicleId != null) {
                if (newCyl.locationType != CylinderLocationType.VEHICLE || newCyl.vehicleId != sourceVehicleId) {
                    val msg = "Wrong vehicle ownership: '$newQrId' is at ${newCyl.locationDisplayLabel}, not on selected vehicle."
                    coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                    logWrongVehicleAlert(actor, newCyl, sourceVehicleId, msg, businessDate, now)
                    return toItemResult(newCyl, BatchScanStatus.INVALID, msg, now)
                }
                if (masterDao.getActivePendingFullReturnByQr(newCyl.qrCodeId) != null) {
                    val msg = "Cylinder '$newQrId' is locked in Pending Full Return to Store."
                    coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                    return toItemResult(newCyl, BatchScanStatus.INVALID, msg, now)
                }
            } else if (newCyl.locationType != CylinderLocationType.MAIN_STORE) {
                val msg = "Wrong location: '$newQrId' is at ${newCyl.locationDisplayLabel}, expected Main Store."
                coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                return toItemResult(newCyl, BatchScanStatus.INVALID, msg, now)
            }

            if (oldCyl != null) {
                if (newCyl.productId != oldCyl.productId) {
                    val msg = "Product mismatch: Replacement '$newQrId' is ${newCyl.productName}, expected ${oldCyl.productName}."
                    coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                    return toItemResult(newCyl, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
                }
                if (!newCyl.companyName.equals(oldCyl.companyName, ignoreCase = true)) {
                    val msg = "Brand mismatch: Replacement '$newQrId' is '${newCyl.companyName}', expected '${oldCyl.companyName}'."
                    coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
                    return toItemResult(newCyl, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
                }
            }

            return toItemResult(
                cyl = newCyl,
                status = BatchScanStatus.ACCEPTED,
                reason = "Verified Full Stock Replacement '$newQrId' (${newCyl.productName} • ${newCyl.companyName}) ready for customer.",
                now = now
            )
        }

        val sticker = qrSerialDao.getStickerByQrId(newQrId)
        if (sticker != null && sticker.status != QrStickerStatus.UNUSED.name) {
            val msg = "QR sticker '$newQrId' is already ${sticker.status} and cannot be reused."
            coordinator.logRejectedInternal(actor, newQrId, SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title, msg, businessDate, now)
            return BatchScanItemResult(newQrId, BatchScanStatus.DUPLICATE, msg, scannedAtMs = now)
        }

        return BatchScanItemResult(
            qrCodeId = newQrId,
            status = BatchScanStatus.ACCEPTED,
            reason = "Verified unused replacement QR '$newQrId' ready to link 1:1 with customer cylinder.",
            scannedAtMs = now
        )
    }

    suspend fun commitCustomerCylinderReplacementAtomic(
        actor: UserAccountEntity,
        customerId: Long? = null,
        customerCode: String = "",
        customerName: String,
        sourceVehicleId: Long? = null,
        rawOldQrCodeId: String,
        rawNewQrCodeId: String,
        businessDate: String,
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = SmartQrScanMasterCoordinator.generateTxId("CUS-REP", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!actor.isActive || !SmartQrScanMasterCoordinator.hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access and cannot perform Customer Cylinder Replacement.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Select or create a Customer before confirming Customer Cylinder Replacement.")
        }
        if (actor.role == UserRole.STAFF && sourceVehicleId == null) {
            return OperationResult.ValidationError("Staff must select a Source Vehicle before Customer Cylinder Replacement.")
        }
        val sourceVehicle = sourceVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Selected source vehicle not found.")
        }
        val oldQrId = QrInventoryCoordinator.normalizeQrCodeId(rawOldQrCodeId)
        val newQrId = QrInventoryCoordinator.normalizeQrCodeId(rawNewQrCodeId)
        if (oldQrId.isBlank() || newQrId.isBlank()) {
            return OperationResult.ValidationError("Scan both the Old/Damaged cylinder QR and the New Replacement cylinder QR.")
        }
        if (oldQrId.equals(newQrId, ignoreCase = true)) {
            return OperationResult.ValidationError("Duplicate QR blocked: Old QR and Replacement QR cannot be identical.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate transaction blocked: Customer Replacement ($idempotencyKey) already saved.")
        }

        val oldCheck = validateCustomerReplacementOldQr(
            rawOldQrCodeId = oldQrId,
            customerName = cleanCustomer,
            actor = actor,
            staffPermissions = staffPermissions,
            businessDate = businessDate
        )
        if (oldCheck.status != BatchScanStatus.ACCEPTED || oldCheck.cylinder == null) {
            return OperationResult.ValidationError(oldCheck.reason)
        }
        val newCheck = validateCustomerReplacementNewQr(
            rawNewQrCodeId = newQrId,
            rawOldQrCodeId = oldQrId,
            sourceVehicleId = sourceVehicle?.id,
            actor = actor,
            staffPermissions = staffPermissions,
            businessDate = businessDate
        )
        if (newCheck.status != BatchScanStatus.ACCEPTED) {
            return OperationResult.ValidationError(newCheck.reason)
        }

        val cleanNotes = notes.trim()
        val now = System.currentTimeMillis()
        val txRef = SmartQrScanMasterCoordinator.generateTxId("SQR-CREP", businessDate)
        val custTag = if (customerCode.isNotBlank()) "$cleanCustomer ($customerCode)" else cleanCustomer
        val reasonText = buildString {
            append("Customer Cylinder Replacement: $custTag")
            if (cleanNotes.isNotBlank()) append(" • $cleanNotes")
        }

        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortCustomerReplacement("Duplicate Customer Cylinder Replacement blocked.")
                }
                val oldCyl = cylinderDao.getByQrCodeId(oldQrId)
                    ?: throw AbortCustomerReplacement("Old cylinder QR '$oldQrId' not found.")
                if (!oldCyl.isActive || oldCyl.replacedByQrCodeId.isNotBlank()) {
                    throw AbortCustomerReplacement("Old cylinder QR '$oldQrId' is already inactive or replaced.")
                }

                val existingNewCyl = cylinderDao.getByQrCodeId(newQrId)
                val identityId = oldCyl.effectiveCylinderId

                var srcFullBefore = 0
                var srcEmptyBefore = 0
                var srcFullAfter = 0
                var srcEmptyAfter = 0
                var primaryTxId = 0L

                if (existingNewCyl != null) {
                    // Case A: Physical replacement issued from Vehicle/Store Full stock; defective shell returned to Vehicle/Store Empty
                    if (!existingNewCyl.isActive || existingNewCyl.replacedByQrCodeId.isNotBlank()) {
                        throw AbortCustomerReplacement("Replacement QR '$newQrId' is inactive/retired.")
                    }
                    if (existingNewCyl.fillStatus != CylinderFillStatus.FULL) {
                        throw AbortCustomerReplacement("Replacement stock QR '$newQrId' must be FULL.")
                    }
                    if (existingNewCyl.productId != oldCyl.productId || !existingNewCyl.companyName.equals(oldCyl.companyName, ignoreCase = true)) {
                        throw AbortCustomerReplacement("Product/Brand mismatch between Old QR '$oldQrId' and Replacement QR '$newQrId'.")
                    }

                    val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                    val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                    val (availFull, availEmpty) = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, existingNewCyl.productId, openings, allTxs)
                    } else {
                        StockCalculator.currentStoreBalance(existingNewCyl.productId, openings, allTxs)
                    }
                    if (availFull < 1) {
                        val locLabel = sourceVehicle?.name ?: "Main Store"
                        throw AbortCustomerReplacement("Insufficient Full stock at $locLabel for ${existingNewCyl.productName} (Available: $availFull). Negative stock blocked.")
                    }
                    srcFullBefore = availFull
                    srcEmptyBefore = availEmpty
                    srcFullAfter = availFull - 1
                    srcEmptyAfter = availEmpty + 1

                    if (sourceVehicle != null) {
                        primaryTxId = txDao.insert(
                            StockTransactionEntity(
                                remoteId = "${idempotencyKey}_CREP_V",
                                businessDate = businessDate,
                                timestamp = now,
                                type = TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,
                                productId = existingNewCyl.productId,
                                vehicleId = sourceVehicle.id,
                                vehicleName = sourceVehicle.name,
                                quantity = 1,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                customerName = cleanCustomer,
                                customerId = customerId,
                                customerCode = customerCode,
                                notes = "[Customer Replacement $txRef | Old:$oldQrId -> New:$newQrId | ${sourceVehicle.name}] $cleanNotes".trim(),
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                    } else {
                        primaryTxId = txDao.insert(
                            StockTransactionEntity(
                                remoteId = "${idempotencyKey}_CREP_SF",
                                businessDate = businessDate,
                                timestamp = now,
                                type = TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT,
                                productId = existingNewCyl.productId,
                                vehicleId = null,
                                vehicleName = "",
                                quantity = 1,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                customerName = cleanCustomer,
                                customerId = customerId,
                                customerCode = customerCode,
                                notes = "[Customer Replacement $txRef | Full Out:$newQrId] $cleanNotes".trim(),
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                        txDao.insert(
                            StockTransactionEntity(
                                remoteId = "${idempotencyKey}_CREP_SE",
                                businessDate = businessDate,
                                timestamp = now,
                                type = TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN,
                                productId = oldCyl.productId,
                                vehicleId = null,
                                vehicleName = "",
                                quantity = 1,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                customerName = cleanCustomer,
                                customerId = customerId,
                                customerCode = customerCode,
                                notes = "[Customer Replacement $txRef | Empty Return:$oldQrId] $cleanNotes".trim(),
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                    }

                    // Move damaged/old shell from Customer -> Vehicle/Main Store (EMPTY so it tracks back cleanly without phantom stock mismatch)
                    val returnedOld = oldCyl.copy(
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
                        lastOperationSummary = "CUSTOMER_REPLACED_BY:$newQrId ($txRef)",
                        updatedAtMs = now
                    )
                    cylinderDao.update(returnedOld)

                    // Move new Full cylinder from Vehicle/Main Store -> Customer, linking identityId
                    val deliveredNew = existingNewCyl.copy(
                        cylinderIdentityId = identityId,
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.CUSTOMER,
                        lifecycleStatus = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        lastOperationSummary = "CUSTOMER_REPLACEMENT_FOR:$oldQrId ($txRef)",
                        updatedAtMs = now
                    )
                    cylinderDao.update(deliveredNew)

                    coordinator.recordCylinderMovementInternal(
                        before = oldCyl,
                        after = returnedOld,
                        opCode = "CUSTOMER_CYLINDER_REPLACEMENT_IN",
                        opTitle = "Customer Replacement (Old Returned)",
                        txRef = txRef,
                        txId = primaryTxId,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                    coordinator.recordCylinderMovementInternal(
                        before = existingNewCyl,
                        after = deliveredNew,
                        opCode = "CUSTOMER_CYLINDER_REPLACEMENT_OUT",
                        opTitle = "Customer Replacement (New Issued)",
                        txRef = txRef,
                        txId = primaryTxId,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                } else {
                    // Case B: 1:1 Unused replacement QR (e.g., damaged sticker/shell relabel with Customer; zero stock delta)
                    val newSticker = qrSerialDao.getStickerByQrId(newQrId)
                    if (newSticker != null && newSticker.status != QrStickerStatus.UNUSED.name) {
                        throw AbortCustomerReplacement("Replacement QR sticker '$newQrId' is already ${newSticker.status}.")
                    }

                    val retiredOld = oldCyl.copy(
                        isActive = false,
                        cylinderIdentityId = identityId,
                        replacedByQrCodeId = newQrId,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        lastOperationSummary = "CUSTOMER_QR_REPLACED:$txRef -> $newQrId ($cleanCustomer)",
                        updatedAtMs = now
                    )
                    cylinderDao.update(retiredOld)

                    val registeredNew = oldCyl.copy(
                        qrCodeId = newQrId,
                        cylinderIdentityId = identityId,
                        replacedByQrCodeId = "",
                        locationType = CylinderLocationType.CUSTOMER,
                        lifecycleStatus = if (oldCyl.fillStatus == CylinderFillStatus.FULL) {
                            CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name
                        } else {
                            oldCyl.lifecycleStatus
                        },
                        customerName = cleanCustomer,
                        vehicleId = null,
                        vehicleName = "",
                        isActive = true,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        lastOperationSummary = "CUSTOMER_REPLACEMENT:$txRef (Linked from $oldQrId)",
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                    cylinderDao.insert(registeredNew)

                    qrSerialDao.getStickerByQrId(oldQrId)?.let { oldSt ->
                        qrSerialDao.updateSticker(
                            oldSt.copy(
                                status = QrStickerStatus.RETIRED.name,
                                replacedByQrId = newQrId,
                                retiredReason = reasonText,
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

                    coordinator.recordCylinderMovementInternal(
                        before = oldCyl,
                        after = registeredNew,
                        opCode = SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.name,
                        opTitle = "Customer Cylinder Replacement ($cleanCustomer)",
                        txRef = txRef,
                        txId = 0L,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                }

                if (customerId != null) {
                    customerMasterDao.touchLastDelivery(customerId, now)
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated database failure before Customer Cylinder Replacement commit")
                }

                // Save permanent replacement link record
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
                        fillStatus = if (existingNewCyl != null) CylinderFillStatus.FULL.name else oldCyl.fillStatus.name,
                        locationType = CylinderLocationType.CUSTOMER.name,
                        locationLabel = custTag,
                        oldQrReadable = true,
                        requiresAdminVerification = false,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        verifiedByAdminName = custTag,
                        verifiedAtMs = now,
                        reason = reasonText,
                        timestampMs = now
                    )
                )

                // Save Customer-Wise Movement Ledger record (auto-linked in CustomerMasterDao + SmartQrScanMaster)
                val fromLoc = if (existingNewCyl != null) {
                    sourceVehicle?.let { CylinderLocationType.VEHICLE.name } ?: CylinderLocationType.MAIN_STORE.name
                } else {
                    CylinderLocationType.CUSTOMER.name
                }
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = "$oldQrId,$newQrId",
                        productSummary = "${oldCyl.productName} x1",
                        brandSummary = "${oldCyl.companyName.ifBlank { "C&A GAS" }} x1",
                        fromLocationType = fromLoc,
                        fromVehicleId = sourceVehicle?.id,
                        fromVehicleName = sourceVehicle?.name.orEmpty(),
                        toLocationType = CylinderLocationType.CUSTOMER.name,
                        customerName = cleanCustomer,
                        customerId = customerId,
                        customerCode = customerCode,
                        fullTransferredQty = if (existingNewCyl != null) 1 else 0,
                        emptyTransferredQty = if (existingNewCyl != null) 1 else 0,
                        sourceFullBefore = srcFullBefore,
                        sourceFullAfter = srcFullAfter,
                        sourceEmptyBefore = srcEmptyBefore,
                        sourceEmptyAfter = srcEmptyAfter,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = "Old QR: $oldQrId → Replacement QR: $newQrId • Customer: $custTag${if (cleanNotes.isNotBlank()) " • $cleanNotes" else ""}"
                    )
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SQR_CUS_REP_$idempotencyKey",
                        transactionId = txRef,
                        cylinderIdentityId = identityId,
                        activeQrCodeId = newQrId,
                        relatedQrCodeId = oldQrId,
                        eventType = "CUSTOMER_CYLINDER_REPLACEMENT",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = "${oldCyl.fillStatus.name}@${oldCyl.locationType.name}",
                        newStatus = "${if (existingNewCyl != null) CylinderFillStatus.FULL.name else oldCyl.fillStatus.name}@CUSTOMER",
                        previousLocation = cleanCustomer,
                        newLocation = cleanCustomer,
                        details = "Customer Cylinder Replacement ($custTag): Old QR $oldQrId → New QR $newQrId (${oldCyl.productName} • ${oldCyl.companyName}).",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                val stockSummary = if (existingNewCyl != null) {
                    val srcLabel = sourceVehicle?.name ?: "Main Store"
                    "$srcLabel Full -1 / Empty +1"
                } else {
                    "1:1 QR Replacement (Stock Unchanged)"
                }
                "Customer Replacement saved ($txRef): $oldQrId → $newQrId for $custTag ($stockSummary)."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortCustomerReplacement) {
            OperationResult.ValidationError(abort.message ?: "Customer Cylinder Replacement aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Customer Cylinder Replacement rolled back (zero partial updates): ${e.message ?: "Database error"}")
        }
    }

    private fun toItemResult(
        cyl: CylinderQrEntity,
        status: BatchScanStatus,
        reason: String,
        now: Long
    ): BatchScanItemResult = BatchScanItemResult(
        qrCodeId = cyl.qrCodeId,
        status = status,
        reason = reason,
        cylinder = cyl,
        productId = cyl.productId,
        productName = cyl.productName,
        categoryName = cyl.gasCategory.displayName,
        brandCompany = cyl.companyName,
        cylinderSize = cyl.cylinderSize,
        detectedFillStatus = cyl.fillStatus,
        detectedLocation = cyl.locationType,
        scannedAtMs = now
    )

    private suspend fun logWrongVehicleAlert(
        actor: UserAccountEntity,
        cyl: CylinderQrEntity,
        expectedVehicleId: Long,
        details: String,
        businessDate: String,
        now: Long
    ) {
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "ALRT_CREP_${cyl.qrCodeId}_${now}_${UUID.randomUUID().toString().take(5).uppercase(Locale.US)}",
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = cyl.qrCodeId,
                expectedInfo = "Expected Vehicle ID:$expectedVehicleId for Customer Cylinder Replacement",
                scannedInfo = "Actual: ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "None" }})",
                staffId = actor.id,
                staffName = actor.displayName,
                vehicleId = expectedVehicleId,
                locationLabel = SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.title,
                details = details,
                timestampMs = now
            )
        )
    }
}
