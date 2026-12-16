package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.PermanentCylinderAuditEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.SmartQrOfflineQueueEntity
import com.example.data.local.SmartQrPendingEmptyStoreReturnEntity
import com.example.data.local.SmartQrPendingFullReturnEntity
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
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Live preview breakdown for **Vehicle-to-Vehicle Transfer** calculated strictly from
 * verified QR scans (never from manual quantity inflation).
 */
data class VehicleTransferQrBreakdown(
    val totalFullTransferred: Int,
    val totalEmptyTransferred: Int,
    val expectedFull: Int,
    val expectedEmpty: Int,
    val extraFull: Int,
    val extraEmpty: Int,
    val shortageFull: Int,
    val shortageEmpty: Int,
    val sourceFullBefore: Int,
    val sourceFullAfter: Int,
    val sourceEmptyBefore: Int,
    val sourceEmptyAfter: Int,
    val destFullBefore: Int,
    val destFullAfter: Int,
    val destEmptyBefore: Int,
    val destEmptyAfter: Int
)

/**
 * Summary returned by [SmartQrScanMasterCoordinator.syncPendingOfflineQueue].
 */
data class OfflineSyncReport(
    val processedCount: Int,
    val syncedCount: Int,
    val skippedAlreadyAppliedCount: Int,
    val conflictCount: Int
)

/**
 * **C&A GAS – UNIVERSAL SMART QR SCAN & VEHICLE INVENTORY ENGINE (v10.3.0)**
 *
 * One universal QR validation and atomic stock movement engine serving ALL configured and future
 * products (LPG 11/22/44 KG Arab Gas & Emirates Gas, Industrial Gas, MCG 22/44 KG, and NCC) across
 * all SIX Smart QR Scan operations:
 *  1. Loading Empty (Store Empty -1 -> Vehicle Empty +1)
 *  2. Empty Return (Customer Empty -> Vehicle / Store)
 *  3. Pending Empty (Track Customer Unreturned Empties & Verify Physical QR Return)
 *  4. Full Cylinder Store Exchange (Store Full -1 -> Destination Vehicle Full +1)
 *  5. Full Cylinder Return to Store (Vehicle Full -> Store Pending -> Store Physical Confirm)
 *  6. Vehicle-to-Vehicle Transfer (From -> To Vehicle Full & Empty + Extra Full / Extra Empty)
 */
class SmartQrScanMasterCoordinator(
    private val db: ConcordDatabase
) {
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()
    private val qrSerialDao = db.qrSerialDao()
    private val smartDao = db.qrSmartDao()
    private val masterDao = db.smartQrScanMasterDao()
    private val customerMasterDao = db.customerMasterDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val vehicleDao = db.vehicleDao()
    private val productDao = db.productDao()
    private val userDao = db.userDao()
    private val customerOpsHelper = SmartQrCustomerOpsHelper(db, this)
    private val supplierOpsHelper = SmartQrSupplierOpsHelper(db, this)
    private val customerReplacementHelper = SmartQrCustomerReplacementHelper(db, this)

    val ledgerFlow: Flow<List<SmartQrMovementLedgerEntity>> = masterDao.observeAllLedger()
    val pendingFullReturnsFlow: Flow<List<SmartQrPendingFullReturnEntity>> = masterDao.observeActivePendingFullReturns()
    val pendingEmptyStoreReturnsFlow: Flow<List<SmartQrPendingEmptyStoreReturnEntity>> = customerMasterDao.observeActivePendingEmptyStoreReturns()
    val offlineQueueFlow: Flow<List<SmartQrOfflineQueueEntity>> = masterDao.observeAllOfflineQueue()

    companion object {
        fun hasWriteAccess(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> StaffFeaturePermission.STAFF_QR_SCANNER in staffPermissions ||
                StaffFeaturePermission.SMART_EXCHANGE in staffPermissions
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun hasVehicleTransferAccess(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> hasWriteAccess(role, staffPermissions) &&
                StaffFeaturePermission.VEHICLE_TRANSFER in staffPermissions
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun isAdminSupplierQrAuthorized(actor: UserAccountEntity): Boolean =
            actor.isActive && actor.role == UserRole.ADMIN

        fun isOperationVisibleForRole(
            operation: SmartQrMasterOperation,
            role: UserRole
        ): Boolean = when (operation) {
            SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> role == UserRole.ADMIN
            else -> true
        }

        fun isOperationAllowed(
            operation: SmartQrMasterOperation,
            actor: UserAccountEntity,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean {
            if (!actor.isActive) return false
            return when (operation) {
                SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
                SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> actor.role == UserRole.ADMIN
                SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> hasVehicleTransferAccess(actor.role, staffPermissions)
                else -> hasWriteAccess(actor.role, staffPermissions)
            }
        }

        fun generateTxId(prefix: String, businessDate: String): String {
            val day = businessDate.replace("-", "")
            val suffix = UUID.randomUUID().toString().take(8).uppercase(Locale.US)
            return "$prefix-$day-$suffix"
        }

        fun calculateExtraAndShortage(
            verifiedFull: Int,
            verifiedEmpty: Int,
            expectedFull: Int,
            expectedEmpty: Int
        ): Pair<Pair<Int, Int>, Pair<Int, Int>> {
            val extraFull = if (expectedFull > 0) (verifiedFull - expectedFull).coerceAtLeast(0) else 0
            val extraEmpty = if (expectedEmpty > 0) (verifiedEmpty - expectedEmpty).coerceAtLeast(0) else 0
            val shortageFull = if (expectedFull > 0) (expectedFull - verifiedFull).coerceAtLeast(0) else 0
            val shortageEmpty = if (expectedEmpty > 0) (expectedEmpty - verifiedEmpty).coerceAtLeast(0) else 0
            return (extraFull to extraEmpty) to (shortageFull to shortageEmpty)
        }

        private fun todayDate(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    // =========================================================================
    // UNIVERSAL GLOBAL QR VALIDATION ENGINE (SECTION 11)
    // =========================================================================

    /**
     * Validates a scanned QR code against the global QR registry for any of the 6 operations.
     * Enforces: active QR, registered QR, no duplicates, optional product & brand lock (never mixes
     * Arab Gas & Emirates Gas), fill status, physical location, and vehicle ownership.
     */
    suspend fun validateQrForOperation(
        operation: SmartQrMasterOperation,
        rawQrCodeId: String,
        actor: UserAccountEntity,
        alreadyScannedQrIds: Set<String> = emptySet(),
        sourceVehicleId: Long? = null,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate(),
        exchangeScanFillMode: CylinderFillStatus? = null,
        expectedCustomerName: String = ""
    ): BatchScanItemResult {
        val now = System.currentTimeMillis()
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)

        if (operation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ||
            operation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT
        ) {
            if (!isAdminSupplierQrAuthorized(actor)) {
                val msg = "Access denied: ${operation.title} is restricted to Admin only."
                logUnauthorizedOperationAttempt(actor, operation, qrId, msg, businessDate, now)
                return BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
            }
        }
        if (!actor.isActive || !hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, "${actor.role.displayLabel} has view-only access.", scannedAtMs = now)
        }
        if (operation == SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER &&
            !hasVehicleTransferAccess(actor.role, staffPermissions)
        ) {
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, "Vehicle Transfer permission is required.", scannedAtMs = now)
        }
        if (qrId.isBlank() || qrId.length < 3) {
            val msg = "Invalid QR format: '$rawQrCodeId'."
            logRejected(actor, qrId.ifBlank { rawQrCodeId }, operation.title, msg, businessDate, now)
            return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }
        if (alreadyScannedQrIds.any { it.equals(qrId, ignoreCase = true) }) {
            val msg = "Duplicate QR blocked: '$qrId' is already scanned in this batch."
            logRejected(actor, qrId, operation.title, msg, businessDate, now)
            return BatchScanItemResult(qrId, BatchScanStatus.DUPLICATE, msg, scannedAtMs = now)
        }

        // Retired / inactive sticker check
        val sticker = qrSerialDao.getStickerByQrId(qrId)
        if (sticker != null && sticker.status == QrStickerStatus.RETIRED.name) {
            val msg = "Inactive/Retired QR '$qrId' cannot be scanned."
            logRejected(actor, qrId, operation.title, msg, businessDate, now)
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }

        val cyl = cylinderDao.getByQrCodeId(qrId)
        if (cyl == null) {
            val msg = "Unknown QR '$qrId' is not registered in the global C&A GAS QR registry."
            logRejected(actor, qrId, operation.title, msg, businessDate, now)
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
        }
        if (!cyl.isActive || cyl.replacedByQrCodeId.isNotBlank()) {
            val msg = "Inactive QR '$qrId' has been retired/replaced by '${cyl.replacedByQrCodeId}'."
            logRejected(actor, qrId, operation.title, msg, businessDate, now)
            return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }

        // Product validation (if specified)
        if (expectedProductId != null && expectedProductId > 0L && cyl.productId != expectedProductId) {
            val msg = "Wrong product: '$qrId' is registered as ${cyl.productName} (${cyl.companyName})."
            logRejected(actor, qrId, operation.title, msg, businessDate, now)
            return toItemResult(cyl, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
        }

        // Brand validation (strictly never mix Arab Gas & Emirates Gas or other configured brands)
        if (expectedBrand.isNotBlank() && !cyl.companyName.equals(expectedBrand.trim(), ignoreCase = true)) {
            val msg = "Wrong brand: '$qrId' belongs to '${cyl.companyName}', expected '${expectedBrand.trim()}'. Never mix brand balances."
            logRejected(actor, qrId, operation.title, msg, businessDate, now)
            return toItemResult(cyl, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
        }

        // Operation-specific status & location rules
        when (operation) {
            SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> {
                if (cyl.fillStatus != CylinderFillStatus.FULL) {
                    val msg = "Wrong status: '$qrId' is ${cyl.fillStatus.label}. Full Cylinder Delivery accepts ONLY Full cylinders."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (sourceVehicleId != null) {
                    if (cyl.locationType != CylinderLocationType.VEHICLE || cyl.vehicleId != sourceVehicleId) {
                        val msg = "Wrong vehicle ownership: '$qrId' is at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "Not on selected vehicle" }})."
                        logRejected(actor, qrId, operation.title, msg, businessDate, now)
                        logOwnershipInvestigationAlert(actor, cyl, sourceVehicleId, operation.title, msg, businessDate, now)
                        return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                    }
                    if (masterDao.getActivePendingFullReturnByQr(cyl.qrCodeId) != null) {
                        val msg = "Cylinder '$qrId' is locked in Pending Full Return to Store."
                        logRejected(actor, qrId, operation.title, msg, businessDate, now)
                        return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                    }
                } else if (cyl.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = "Wrong location: '$qrId' is at ${cyl.locationType.label}, not Main Store."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> {
                val targetMode = exchangeScanFillMode ?: cyl.fillStatus
                if (cyl.fillStatus != targetMode) {
                    val msg = "Wrong status: expected ${targetMode.label} QR, scanned ${cyl.fillStatus.label} ('$qrId')."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (targetMode == CylinderFillStatus.FULL) {
                    if (sourceVehicleId != null) {
                        if (cyl.locationType != CylinderLocationType.VEHICLE || cyl.vehicleId != sourceVehicleId) {
                            val msg = "Wrong vehicle ownership: '$qrId' is at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "Not on selected vehicle" }})."
                            logRejected(actor, qrId, operation.title, msg, businessDate, now)
                            logOwnershipInvestigationAlert(actor, cyl, sourceVehicleId, operation.title, msg, businessDate, now)
                            return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                        }
                        if (masterDao.getActivePendingFullReturnByQr(cyl.qrCodeId) != null) {
                            val msg = "Cylinder '$qrId' is locked in Pending Full Return to Store."
                            logRejected(actor, qrId, operation.title, msg, businessDate, now)
                            return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                        }
                    } else if (cyl.locationType != CylinderLocationType.MAIN_STORE) {
                        val msg = "Wrong location: '$qrId' is at ${cyl.locationType.label}, not Main Store."
                        logRejected(actor, qrId, operation.title, msg, businessDate, now)
                        return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                    }
                } else {
                    if (cyl.locationType == CylinderLocationType.MAIN_STORE ||
                        cyl.locationType == CylinderLocationType.VEHICLE
                    ) {
                        val msg = "Duplicate return blocked: '$qrId' is already received at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "Main Store" }})."
                        logRejected(actor, qrId, operation.title, msg, businessDate, now)
                        return toItemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
                    }
                    if (cyl.locationType == CylinderLocationType.REFILL_PLANT) {
                        val msg = "Wrong location: '$qrId' is at Refill Plant."
                        logRejected(actor, qrId, operation.title, msg, businessDate, now)
                        return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                    }
                }
            }

            SmartQrMasterOperation.EMPTY_RETURN_STORE -> {
                if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
                    val msg = "Wrong status: '$qrId' is ${cyl.fillStatus.label}. Empty Return Store accepts ONLY Empty cylinders."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (sourceVehicleId == null) {
                    return toItemResult(cyl, BatchScanStatus.INVALID, "Select source vehicle before scanning.", now)
                }
                if (cyl.locationType != CylinderLocationType.VEHICLE || cyl.vehicleId != sourceVehicleId) {
                    val msg = "Wrong vehicle ownership: '$qrId' is at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "Not on selected vehicle" }})."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    logOwnershipInvestigationAlert(actor, cyl, sourceVehicleId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (customerMasterDao.getActivePendingEmptyStoreReturnByQr(cyl.qrCodeId) != null) {
                    val msg = "Duplicate return blocked: '$qrId' is already Pending Store Receipt."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
                }
            }

            SmartQrMasterOperation.LOADING_EMPTY -> {
                if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
                    val msg = "Wrong status: '$qrId' is ${cyl.fillStatus.label}. Loading Empty accepts ONLY Empty cylinders."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (cyl.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = "Wrong location: '$qrId' is currently at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { cyl.customerName }}), not Main Store."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION,
            SmartQrMasterOperation.PENDING_EMPTY -> {
                if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
                    val msg = "Wrong status: '$qrId' is ${cyl.fillStatus.label}. Only EMPTY cylinders can be collected."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (cyl.locationType == CylinderLocationType.MAIN_STORE ||
                    cyl.locationType == CylinderLocationType.VEHICLE
                ) {
                    val msg = "Duplicate return blocked: '$qrId' is already received at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "Main Store" }})."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
                }
                if (cyl.locationType == CylinderLocationType.REFILL_PLANT) {
                    val msg = "Wrong location: '$qrId' is at Refill Plant."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> {
                if (cyl.fillStatus != CylinderFillStatus.FULL) {
                    val msg = "Empty QR rejected: '$qrId' is ${cyl.fillStatus.label}. Full Cylinder Store Exchange accepts ONLY Full cylinders."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (cyl.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = "Wrong Store ownership: '$qrId' is currently at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { cyl.customerName }}), not Main Store."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> {
                if (cyl.fillStatus != CylinderFillStatus.FULL) {
                    val msg = "Empty QR rejected: '$qrId' is ${cyl.fillStatus.label}. Full Cylinder Return to Store accepts ONLY Full cylinders."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (sourceVehicleId == null) {
                    return toItemResult(cyl, BatchScanStatus.INVALID, "Select source vehicle before scanning.", now)
                }
                if (cyl.locationType != CylinderLocationType.VEHICLE || cyl.vehicleId != sourceVehicleId) {
                    val msg = "Wrong vehicle ownership: '$qrId' is at ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "Not on selected vehicle" }})."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    logOwnershipInvestigationAlert(actor, cyl, sourceVehicleId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                val alreadyPending = masterDao.getActivePendingFullReturnByQr(cyl.qrCodeId)
                if (alreadyPending != null) {
                    val msg = "Duplicate return blocked: '$qrId' is already Pending Store Confirm."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
                }
            }

            SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> {
                if (sourceVehicleId == null) {
                    return toItemResult(cyl, BatchScanStatus.INVALID, "Select FROM Vehicle before scanning.", now)
                }
                if (cyl.locationType != CylinderLocationType.VEHICLE || cyl.vehicleId != sourceVehicleId) {
                    val msg = "Wrong vehicle ownership: '$qrId' belongs to ${cyl.vehicleName.ifBlank { cyl.locationType.label }}, NOT the selected FROM Vehicle. Sent for Admin investigation."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    logOwnershipInvestigationAlert(actor, cyl, sourceVehicleId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (masterDao.getActivePendingFullReturnByQr(cyl.qrCodeId) != null ||
                    customerMasterDao.getActivePendingEmptyStoreReturnByQr(cyl.qrCodeId) != null
                ) {
                    val msg = "Cylinder '$qrId' is locked in Pending Store Return and cannot be transferred."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> {
                if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
                    val msg = "Wrong status: '$qrId' is ${cyl.fillStatus.label}. Supplier Empty Return accepts ONLY Empty cylinders."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                if (cyl.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = if (cyl.locationType == CylinderLocationType.REFILL_PLANT || cyl.locationType == CylinderLocationType.SUPPLIER) {
                        "Already returned to supplier: '$qrId' is currently at ${cyl.locationDisplayLabel}."
                    } else {
                        "Wrong location: '$qrId' is currently at ${cyl.locationDisplayLabel}, not Main Store."
                    }
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> {
                if (cyl.locationType == CylinderLocationType.REFILL_PLANT ||
                    cyl.locationType == CylinderLocationType.SUPPLIER
                ) {
                    val msg = "Cylinder '$qrId' is already at ${cyl.locationDisplayLabel} and cannot be replaced again."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }

            SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> {
                if (cyl.locationType != CylinderLocationType.CUSTOMER &&
                    !(cyl.locationType == CylinderLocationType.DAMAGED_QUARANTINE && cyl.customerName.isNotBlank())
                ) {
                    val msg = "Wrong location: '$qrId' is currently at ${cyl.locationDisplayLabel}, not held by a customer."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
                val cleanCust = expectedCustomerName.trim()
                if (cleanCust.isNotBlank() &&
                    cyl.customerName.isNotBlank() &&
                    !cyl.customerName.equals(cleanCust, ignoreCase = true)
                ) {
                    val msg = "Customer mismatch: '$qrId' is assigned to '${cyl.customerName}', not '$cleanCust'."
                    logRejected(actor, qrId, operation.title, msg, businessDate, now)
                    return toItemResult(cyl, BatchScanStatus.INVALID, msg, now)
                }
            }
        }

        return toItemResult(
            cyl = cyl,
            status = BatchScanStatus.ACCEPTED,
            reason = "Verified ${cyl.fillStatus.label} • ${cyl.productName} (${cyl.companyName})",
            now = now
        )
    }

    // =========================================================================
    // OPERATION 1: LOADING EMPTY (STORE EMPTY -1 -> VEHICLE EMPTY +1)
    // =========================================================================

    suspend fun commitLoadingEmptyAtomic(
        actor: UserAccountEntity,
        destinationVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("LOAD-EMP", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty cylinder QR to load into vehicle.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR detected in Loading Empty batch.")
        }
        val vehicle = vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == destinationVehicleId }
            ?: return OperationResult.ValidationError("Destination vehicle not found.")

        val existing = masterDao.getLedgerByIdempotencyKey(idempotencyKey)
        if (existing != null) {
            return OperationResult.ValidationError("Duplicate submission blocked: transaction ${existing.transactionId} already recorded.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = validateQrForOperation(
                operation = SmartQrMasterOperation.LOADING_EMPTY,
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

        val now = System.currentTimeMillis()
        val txRef = generateTxId("SQR-LE", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortMasterOp("Duplicate transaction blocked by idempotency key.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                var storeEmptyBeforeSum = 0
                var vehEmptyBeforeSum = 0
                validated.groupBy { it.productId }.forEach { (pid, cyls) ->
                    val storeEmpty = StockCalculator.currentStoreBalance(pid, openings, allTxs).second
                    val vehEmpty = StockCalculator.currentVehicleBalance(vehicle.id, pid, openings, allTxs).second
                    if (storeEmpty < cyls.size) {
                        throw AbortMasterOp("Insufficient Store Empty stock for ${cyls.first().productName} (Available: $storeEmpty, Scanned: ${cyls.size}). Negative stock blocked.")
                    }
                    storeEmptyBeforeSum += storeEmpty
                    vehEmptyBeforeSum += vehEmpty
                }

                validated.forEachIndexed { idx, cyl ->
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_LE_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = TransactionType.VEHICLE_EMPTY_RECEIVED,
                            productId = cyl.productId,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Smart QR Loading Empty $txRef | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = CylinderLocationType.VEHICLE,
                        lifecycleStatus = CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        customerName = "",
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    logCylinderMovement(cyl, updated, "LOADING_EMPTY", "Loading Empty", txRef, txId, actor, businessDate, now)
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated database transaction failure before commit")
                }

                val qty = validated.size
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.LOADING_EMPTY.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = summarizeProducts(validated),
                        brandSummary = summarizeBrands(validated),
                        fromLocationType = CylinderLocationType.MAIN_STORE.name,
                        toLocationType = CylinderLocationType.VEHICLE.name,
                        toVehicleId = vehicle.id,
                        toVehicleName = vehicle.name,
                        emptyTransferredQty = qty,
                        sourceEmptyBefore = storeEmptyBeforeSum,
                        sourceEmptyAfter = storeEmptyBeforeSum - qty,
                        destEmptyBefore = vehEmptyBeforeSum,
                        destEmptyAfter = vehEmptyBeforeSum + qty,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = notes.trim()
                    )
                )
                "Loading Empty saved ($txRef): $qty Empty cylinder(s) loaded from Main Store to ${vehicle.name}."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Loading Empty aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Loading Empty rolled back (zero partial updates): ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // UNIFIED CUSTOMER & EMPTY RETURN STORE OPERATIONS (v11.0.0)
    // =========================================================================

    suspend fun commitFullCylinderDeliveryAtomic(
        actor: UserAccountEntity,
        customerId: Long? = null,
        customerCode: String = "",
        customerName: String,
        sourceVehicleId: Long?,
        qrCodeIds: List<String>,
        createPendingEmpty: Boolean = false,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("FULL-DEL", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult = customerOpsHelper.commitFullCylinderDeliveryAtomic(
        actor = actor,
        customerId = customerId,
        customerCode = customerCode,
        customerName = customerName,
        sourceVehicleId = sourceVehicleId,
        qrCodeIds = qrCodeIds,
        createPendingEmpty = createPendingEmpty,
        expectedProductId = expectedProductId,
        expectedBrand = expectedBrand,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey,
        simulateFailureBeforeCommit = simulateFailureBeforeCommit
    )

    suspend fun commitCustomerFullExchangeAtomic(
        actor: UserAccountEntity,
        customerId: Long? = null,
        customerCode: String = "",
        customerName: String,
        sourceVehicleId: Long?,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("CUST-EX", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult = customerOpsHelper.commitCustomerFullExchangeAtomic(
        actor = actor,
        customerId = customerId,
        customerCode = customerCode,
        customerName = customerName,
        sourceVehicleId = sourceVehicleId,
        fullQrCodeIds = fullQrCodeIds,
        emptyQrCodeIds = emptyQrCodeIds,
        expectedProductId = expectedProductId,
        expectedBrand = expectedBrand,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey,
        simulateFailureBeforeCommit = simulateFailureBeforeCommit
    )

    suspend fun submitEmptyReturnStorePendingAtomic(
        actor: UserAccountEntity,
        sourceVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("EMP-STR", businessDate)
    ): OperationResult = customerOpsHelper.submitEmptyReturnStorePendingAtomic(
        actor = actor,
        sourceVehicleId = sourceVehicleId,
        qrCodeIds = qrCodeIds,
        expectedProductId = expectedProductId,
        expectedBrand = expectedBrand,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey
    )

    suspend fun confirmEmptyReturnStoreReceiptAtomic(
        storeActor: UserAccountEntity,
        rawQrCodeId: String,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult = customerOpsHelper.confirmEmptyReturnStoreReceiptAtomic(
        storeActor = storeActor,
        rawQrCodeId = rawQrCodeId,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions
    )

    // =========================================================================
    // SUPPLIER EMPTY RETURN & SUPPLIER CYLINDER REPLACEMENT (ADMIN ONLY)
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
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("SUP-RET", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult = supplierOpsHelper.commitSupplierEmptyReturnAtomic(
        actor = actor,
        supplierId = supplierId,
        supplierName = supplierName,
        qrCodeIds = qrCodeIds,
        expectedProductId = expectedProductId,
        expectedBrand = expectedBrand,
        categoryName = categoryName,
        returnReason = returnReason,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey,
        simulateFailureBeforeCommit = simulateFailureBeforeCommit
    )

    suspend fun validateSupplierReplacementNewQr(
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult = supplierOpsHelper.validateSupplierReplacementNewQr(
        rawNewQrCodeId = rawNewQrCodeId,
        rawOldQrCodeId = rawOldQrCodeId,
        actor = actor,
        staffPermissions = staffPermissions,
        businessDate = businessDate
    )

    suspend fun commitSupplierReplacementAtomic(
        actor: UserAccountEntity,
        supplierName: String,
        rawOldQrCodeId: String,
        rawNewQrCodeId: String,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("SUP-REP", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult = supplierOpsHelper.commitSupplierReplacementAtomic(
        actor = actor,
        supplierName = supplierName,
        rawOldQrCodeId = rawOldQrCodeId,
        rawNewQrCodeId = rawNewQrCodeId,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey,
        simulateFailureBeforeCommit = simulateFailureBeforeCommit
    )

    // =========================================================================
    // CUSTOMER CYLINDER REPLACEMENT (ADMIN + AUTHORIZED STAFF)
    // =========================================================================

    suspend fun validateCustomerReplacementOldQr(
        rawOldQrCodeId: String,
        customerName: String,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult = customerReplacementHelper.validateCustomerReplacementOldQr(
        rawOldQrCodeId = rawOldQrCodeId,
        customerName = customerName,
        actor = actor,
        staffPermissions = staffPermissions,
        businessDate = businessDate
    )

    suspend fun validateCustomerReplacementNewQr(
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        sourceVehicleId: Long?,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult = customerReplacementHelper.validateCustomerReplacementNewQr(
        rawNewQrCodeId = rawNewQrCodeId,
        rawOldQrCodeId = rawOldQrCodeId,
        sourceVehicleId = sourceVehicleId,
        actor = actor,
        staffPermissions = staffPermissions,
        businessDate = businessDate
    )

    suspend fun commitCustomerCylinderReplacementAtomic(
        actor: UserAccountEntity,
        customerId: Long? = null,
        customerCode: String = "",
        customerName: String,
        sourceVehicleId: Long? = null,
        rawOldQrCodeId: String,
        rawNewQrCodeId: String,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("CUS-REP", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult = customerReplacementHelper.commitCustomerCylinderReplacementAtomic(
        actor = actor,
        customerId = customerId,
        customerCode = customerCode,
        customerName = customerName,
        sourceVehicleId = sourceVehicleId,
        rawOldQrCodeId = rawOldQrCodeId,
        rawNewQrCodeId = rawNewQrCodeId,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey,
        simulateFailureBeforeCommit = simulateFailureBeforeCommit
    )

    // =========================================================================
    // AUTHORIZED EMPTY COLLECTION (CUSTOMER EMPTY -> VEHICLE OR STORE)
    // =========================================================================

    suspend fun commitAuthorizedEmptyCollectionAtomic(
        actor: UserAccountEntity,
        customerName: String,
        receivingVehicleId: Long?,
        qrCodeIds: List<String>,
        customerId: Long? = null,
        customerCode: String = "",
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("EMP-COL", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Customer name is required for Authorized Empty Collection.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty cylinder QR to collect.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR detected in Empty Collection batch.")
        }
        val receivingVehicle = receivingVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Selected receiving vehicle not found.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate Empty Collection blocked by idempotency key.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = validateQrForOperation(
                operation = SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION,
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

        val now = System.currentTimeMillis()
        val txRef = generateTxId("SQR-EC", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortMasterOp("Duplicate Empty Collection blocked.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val destBefore = validated.groupBy { it.productId }.keys.sumOf { pid ->
                    if (receivingVehicle != null) {
                        StockCalculator.currentVehicleBalance(receivingVehicle.id, pid, openings, allTxs).second
                    } else {
                        StockCalculator.currentStoreBalance(pid, openings, allTxs).second
                    }
                }

                validated.forEachIndexed { idx, cyl ->
                    val txType = if (receivingVehicle != null) {
                        TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                    } else {
                        TransactionType.STORE_EMPTY_FROM_CUSTOMER
                    }
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_EC_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = receivingVehicle?.id,
                            vehicleName = receivingVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            customerName = cleanCustomer,
                            customerId = customerId,
                            customerCode = customerCode,
                            notes = "[Authorized Empty Collection $txRef | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = if (receivingVehicle != null) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                        lifecycleStatus = if (receivingVehicle != null) {
                            CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name
                        } else {
                            CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name
                        },
                        vehicleId = receivingVehicle?.id,
                        vehicleName = receivingVehicle?.name.orEmpty(),
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    logCylinderMovement(cyl, updated, "AUTHORIZED_EMPTY_COLLECTION", "Authorized Empty Collection", txRef, txId, actor, businessDate, now)
                }

                if (customerId != null) {
                    customerMasterDao.touchLastDelivery(customerId, now)
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated failure during Authorized Empty Collection")
                }

                val qty = validated.size
                val destLabel = receivingVehicle?.name ?: "Main Store"
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = summarizeProducts(validated),
                        brandSummary = summarizeBrands(validated),
                        fromLocationType = CylinderLocationType.CUSTOMER.name,
                        toLocationType = if (receivingVehicle != null) CylinderLocationType.VEHICLE.name else CylinderLocationType.MAIN_STORE.name,
                        toVehicleId = receivingVehicle?.id,
                        toVehicleName = receivingVehicle?.name.orEmpty(),
                        customerName = cleanCustomer,
                        customerId = customerId,
                        customerCode = customerCode,
                        emptyTransferredQty = qty,
                        destEmptyBefore = destBefore,
                        destEmptyAfter = destBefore + qty,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = notes.trim()
                    )
                )
                "Authorized Empty Collection saved ($txRef): $qty Empty cylinder(s) received from $cleanCustomer into $destLabel."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Authorized Empty Collection aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Authorized Empty Collection rolled back: ${e.message ?: "Database error"}")
        }
    }

    /** Backwards-compatible alias forwarding cleanly to [commitAuthorizedEmptyCollectionAtomic]. */
    suspend fun commitEmptyReturnAtomic(
        actor: UserAccountEntity,
        customerName: String,
        receivingVehicleId: Long?,
        qrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("EMP-RET", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult = commitAuthorizedEmptyCollectionAtomic(
        actor = actor,
        customerName = customerName,
        receivingVehicleId = receivingVehicleId,
        qrCodeIds = qrCodeIds,
        expectedProductId = expectedProductId,
        expectedBrand = expectedBrand,
        businessDate = businessDate,
        notes = notes,
        staffPermissions = staffPermissions,
        idempotencyKey = idempotencyKey,
        simulateFailureBeforeCommit = simulateFailureBeforeCommit
    )

    // =========================================================================
    // OPERATION 3: PENDING EMPTY (RECORD PENDING & VERIFY PHYSICAL QR RETURN)
    // =========================================================================

    suspend fun recordPendingEmptyAtomic(
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String = "",
        productId: Long,
        brandCompany: String = "C&A GAS",
        pendingQty: Int,
        vehicleId: Long? = null,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        customerId: Long? = null,
        customerCode: String = ""
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Customer name is required for Pending Empty.")
        }
        if (pendingQty <= 0) {
            return OperationResult.ValidationError("Pending Empty quantity must be at least 1.")
        }
        val product = productDao.getAllProductsOnce().firstOrNull { it.id == productId }
            ?: return OperationResult.ValidationError("Selected product not found.")
        val vehicle = vehicleId?.let { vid -> vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid } }
        val now = System.currentTimeMillis()
        val txRef = generateTxId("SQR-PE", businessDate)

        val recordId = db.withTransaction {
            val id = smartDao.insertCustomerEmptyPending(
                CustomerEmptyPendingRecordEntity(
                    recordKey = "PE_${txRef}_${UUID.randomUUID().toString().take(6)}",
                    exchangeBatchCode = txRef,
                    customerName = cleanCustomer,
                    customerPhone = customerPhone.trim(),
                    customerId = customerId,
                    customerCode = customerCode,
                    productId = product.id,
                    productName = product.name,
                    categoryName = product.category.displayName,
                    brandCompany = brandCompany.trim().ifBlank { "C&A GAS" },
                    cylinderSize = product.cylinderSizeKg.ifBlank { product.name },
                    fullDeliveredQty = pendingQty,
                    emptyReceivedQty = 0,
                    emptyPendingQty = pendingQty,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name.orEmpty(),
                    staffId = actor.id,
                    staffName = actor.displayName,
                    businessDate = businessDate,
                    status = "OPEN",
                    notes = notes.trim(),
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            smartDao.insertAuditEventIgnore(
                QrSmartAuditEventEntity(
                    eventKey = "SMX_PE_REC_${txRef}_$now",
                    transactionId = txRef,
                    eventType = "PENDING_EMPTY_RECORDED",
                    actorId = actor.id,
                    actorName = actor.displayName,
                    actorRole = actor.role.name,
                    details = "Recorded $pendingQty Pending Empty (${product.name} • $brandCompany) for $cleanCustomer.",
                    businessDate = businessDate,
                    timestampMs = now
                )
            )
            id
        }
        return OperationResult.Success(
            message = "Pending Empty recorded ($txRef): $pendingQty x ${product.name} for $cleanCustomer. Physical QR scan required to clear.",
            createdId = recordId
        )
    }

    /**
     * Clears or partially settles a [CustomerEmptyPendingRecordEntity] ONLY upon verifying an actual
     * physical Empty cylinder QR code. Never allows clearing pending without physical QR verification.
     */
    suspend fun verifyPendingEmptyQrReturnAtomic(
        actor: UserAccountEntity,
        pendingRecordId: Long,
        qrCodeIds: List<String>,
        receivingVehicleId: Long?,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("PE-CLR", businessDate)
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Physical QR verification required: scan the returned Empty cylinder QR before clearing Pending Empty.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Pending Empty verification.")
        }
        val pendingRec = smartDao.getCustomerEmptyPendingById(pendingRecordId)
            ?: return OperationResult.ValidationError("Pending Empty record not found.")
        if (pendingRec.emptyPendingQty <= 0 || pendingRec.status == "CLEARED") {
            return OperationResult.ValidationError("This Pending Empty balance is already cleared.")
        }
        if (normQrs.size > pendingRec.emptyPendingQty) {
            return OperationResult.ValidationError("Scanned ${normQrs.size} QR(s), but only ${pendingRec.emptyPendingQty} Pending Empty remain.")
        }
        val receivingVehicle = receivingVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Receiving vehicle not found.")
        }
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate Pending Empty receipt blocked by idempotency key.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        val enforceBrand = pendingRec.brandCompany.takeIf { it.isNotBlank() && !it.equals("C&A GAS", ignoreCase = true) }.orEmpty()
        for (qr in normQrs) {
            val res = validateQrForOperation(
                operation = SmartQrMasterOperation.PENDING_EMPTY,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                expectedProductId = pendingRec.productId,
                expectedBrand = enforceBrand,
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
        val txRef = generateTxId("SQR-PEV", businessDate)
        return try {
            val msg = db.withTransaction {
                val freshRec = smartDao.getCustomerEmptyPendingById(pendingRecordId)
                    ?: throw AbortMasterOp("Pending record disappeared.")
                if (freshRec.emptyPendingQty < validated.size) {
                    throw AbortMasterOp("Pending balance changed concurrently.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val destBefore = if (receivingVehicle != null) {
                    StockCalculator.currentVehicleBalance(receivingVehicle.id, freshRec.productId, openings, allTxs).second
                } else {
                    StockCalculator.currentStoreBalance(freshRec.productId, openings, allTxs).second
                }

                validated.forEachIndexed { idx, cyl ->
                    val txType = if (receivingVehicle != null) {
                        TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                    } else {
                        TransactionType.STORE_EMPTY_FROM_CUSTOMER
                    }
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_PEV_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = receivingVehicle?.id,
                            vehicleName = receivingVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            customerName = freshRec.customerName,
                            customerId = freshRec.customerId,
                            customerCode = freshRec.customerCode,
                            notes = "[Pending Empty QR Verified $txRef | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = if (receivingVehicle != null) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                        lifecycleStatus = if (receivingVehicle != null) {
                            CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name
                        } else {
                            CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name
                        },
                        vehicleId = receivingVehicle?.id,
                        vehicleName = receivingVehicle?.name.orEmpty(),
                        customerName = freshRec.customerName,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    logCylinderMovement(cyl, updated, "PENDING_EMPTY_RECEIVED", "Pending Empty Verified", txRef, txId, actor, businessDate, now)
                }

                val newReceived = freshRec.emptyReceivedQty + validated.size
                val newPending = (freshRec.emptyPendingQty - validated.size).coerceAtLeast(0)
                val newStatus = if (newPending == 0) "CLEARED" else "PARTIAL"
                val mergedReturnedCsv = (freshRec.returnedQrIdsCsv.split(",").filter { it.isNotBlank() } + validated.map { it.qrCodeId })
                    .distinct()
                    .joinToString(",")
                smartDao.updateCustomerEmptyPending(
                    freshRec.copy(
                        emptyReceivedQty = newReceived,
                        emptyPendingQty = newPending,
                        returnedQrIdsCsv = mergedReturnedCsv,
                        status = newStatus,
                        updatedAtMs = now
                    )
                )
                if (freshRec.customerId != null) {
                    customerMasterDao.touchLastDelivery(freshRec.customerId, now)
                }

                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.PENDING_EMPTY.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = summarizeProducts(validated),
                        brandSummary = summarizeBrands(validated),
                        fromLocationType = CylinderLocationType.CUSTOMER.name,
                        toLocationType = if (receivingVehicle != null) CylinderLocationType.VEHICLE.name else CylinderLocationType.MAIN_STORE.name,
                        toVehicleId = receivingVehicle?.id,
                        toVehicleName = receivingVehicle?.name.orEmpty(),
                        customerName = freshRec.customerName,
                        customerId = freshRec.customerId,
                        customerCode = freshRec.customerCode,
                        emptyTransferredQty = validated.size,
                        destEmptyBefore = destBefore,
                        destEmptyAfter = destBefore + validated.size,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = "Pending -> Empty Received ($newStatus, remaining: $newPending). $notes".trim()
                    )
                )
                "Pending Empty verified ($txRef): ${validated.size} Empty cylinder(s) received from ${freshRec.customerName}. Status: $newStatus (Remaining: $newPending)."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Pending Empty verification aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Pending Empty verification rolled back: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OPERATION 4: FULL CYLINDER STORE EXCHANGE (STORE FULL -1 -> VEHICLE FULL +1)
    // =========================================================================

    suspend fun commitFullStoreExchangeAtomic(
        actor: UserAccountEntity,
        destinationVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("FULL-EX", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Full cylinder QR from Store.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Full Cylinder Store Exchange.")
        }
        val vehicle = vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == destinationVehicleId }
            ?: return OperationResult.ValidationError("Destination vehicle not found.")
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate Full Cylinder Store Exchange blocked.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = validateQrForOperation(
                operation = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE,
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

        val now = System.currentTimeMillis()
        val txRef = generateTxId("SQR-FX", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortMasterOp("Duplicate Store Exchange blocked.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                var storeFullBeforeSum = 0
                var vehFullBeforeSum = 0
                validated.groupBy { it.productId }.forEach { (pid, cyls) ->
                    val storeFull = StockCalculator.currentStoreBalance(pid, openings, allTxs).first
                    val vehFull = StockCalculator.currentVehicleBalance(vehicle.id, pid, openings, allTxs).first
                    if (storeFull < cyls.size) {
                        throw AbortMasterOp("Insufficient Store Full stock for ${cyls.first().productName} (Available: $storeFull, Needed: ${cyls.size}). Negative stock blocked.")
                    }
                    storeFullBeforeSum += storeFull
                    vehFullBeforeSum += vehFull
                }

                validated.forEachIndexed { idx, cyl ->
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_FX_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = TransactionType.VEHICLE_FULL_RECEIVED,
                            productId = cyl.productId,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Full Cylinder Store Exchange $txRef | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.VEHICLE,
                        lifecycleStatus = CylinderLifecycleStatus.AVAILABLE_FULL.name,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        customerName = "",
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    logCylinderMovement(cyl, updated, "FULL_STORE_EXCHANGE", "Full Cylinder Store Exchange", txRef, txId, actor, businessDate, now)
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated DB failure before Full Store Exchange commit")
                }

                val qty = validated.size
                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = summarizeProducts(validated),
                        brandSummary = summarizeBrands(validated),
                        fromLocationType = CylinderLocationType.MAIN_STORE.name,
                        toLocationType = CylinderLocationType.VEHICLE.name,
                        toVehicleId = vehicle.id,
                        toVehicleName = vehicle.name,
                        fullTransferredQty = qty,
                        sourceFullBefore = storeFullBeforeSum,
                        sourceFullAfter = storeFullBeforeSum - qty,
                        destFullBefore = vehFullBeforeSum,
                        destFullAfter = vehFullBeforeSum + qty,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = notes.trim()
                    )
                )
                "Full Cylinder Store Exchange saved ($txRef): $qty Full cylinder(s) issued from Store to ${vehicle.name}."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Full Store Exchange aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Full Store Exchange rolled back: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OPERATION 5: FULL CYLINDER RETURN TO STORE (2-PHASE STORE CONFIRM)
    // =========================================================================

    /**
     * Phase 1: Records Full cylinders returning from [sourceVehicleId] to Store as `PENDING_STORE_CONFIRM`.
     * Rejects Empty QRs and wrong vehicle ownership. Does NOT mutate Store Full Stock until Store
     * physically verifies & confirms receipt via [confirmFullReturnStoreReceiptAtomic].
     */
    suspend fun submitFullReturnToStorePendingAtomic(
        actor: UserAccountEntity,
        sourceVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("FULL-RET", businessDate)
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} has view-only access.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Full cylinder QR to return to Store.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Full Return to Store.")
        }
        val vehicle = vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == sourceVehicleId }
            ?: return OperationResult.ValidationError("Source vehicle not found.")
        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate Full Return submission blocked.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = validateQrForOperation(
                operation = SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                sourceVehicleId = sourceVehicleId,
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
        val txRef = generateTxId("SQR-FR", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortMasterOp("Duplicate Full Return submission blocked.")
                }
                validated.forEachIndexed { idx, cyl ->
                    if (masterDao.getActivePendingFullReturnByQr(cyl.qrCodeId) != null) {
                        throw AbortMasterOp("QR '${cyl.qrCodeId}' is already Pending Store Confirm.")
                    }
                    masterDao.insertPendingFullReturn(
                        SmartQrPendingFullReturnEntity(
                            returnKey = "${idempotencyKey}_FR_$idx",
                            transactionId = txRef,
                            qrCodeId = cyl.qrCodeId,
                            productId = cyl.productId,
                            productName = cyl.productName,
                            brandCompany = cyl.companyName,
                            categoryName = cyl.gasCategory.displayName,
                            sourceVehicleId = vehicle.id,
                            sourceVehicleName = vehicle.name,
                            businessDate = businessDate,
                            submittedByUserId = actor.id,
                            submittedByUserName = actor.displayName,
                            submittedAtMs = now,
                            status = "PENDING_STORE_CONFIRM",
                            notes = notes.trim()
                        )
                    )
                }

                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = summarizeProducts(validated),
                        brandSummary = summarizeBrands(validated),
                        fromLocationType = CylinderLocationType.VEHICLE.name,
                        fromVehicleId = vehicle.id,
                        fromVehicleName = vehicle.name,
                        toLocationType = CylinderLocationType.MAIN_STORE.name,
                        fullTransferredQty = validated.size,
                        status = "PENDING_STORE_CONFIRM",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = "Awaiting Store physical receipt confirmation. $notes".trim()
                    )
                )
                "Full Return submitted ($txRef): ${validated.size} Full cylinder(s) from ${vehicle.name} marked Store Receive Pending."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Full Return submission aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Full Return failed: ${e.message ?: "Database error"}")
        }
    }

    /**
     * Phase 2: Store physically verifies & confirms receipt of a pending returned Full cylinder QR.
     * Atomically applies: Source Vehicle Full MINUS 1, Store Full PLUS 1, prevents duplicate receipt!
     */
    suspend fun confirmFullReturnStoreReceiptAtomic(
        storeActor: UserAccountEntity,
        rawQrCodeId: String,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        if (!hasWriteAccess(storeActor.role, staffPermissions)) {
            return OperationResult.ValidationError("${storeActor.role.displayLabel} has view-only access.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        if (qrId.isBlank()) {
            return OperationResult.ValidationError("Scan the Full cylinder QR to confirm Store receipt.")
        }
        val now = System.currentTimeMillis()
        val activePending = masterDao.getActivePendingFullReturnByQr(qrId)
        if (activePending == null) {
            val latest = masterDao.getLatestPendingFullReturnByQr(qrId)
            if (latest != null && latest.status == "CONFIRMED") {
                val msg = "Duplicate receipt blocked: '$qrId' was already confirmed into Main Store Full stock."
                logRejected(storeActor, qrId, "Full Return Store Confirm", msg, businessDate, now)
                return OperationResult.ValidationError(msg)
            }
            return OperationResult.ValidationError("No Pending Full Return found for QR '$qrId'.")
        }

        val cyl = cylinderDao.getByQrCodeId(qrId)
            ?: return OperationResult.ValidationError("Cylinder '$qrId' not found in global registry.")
        if (cyl.fillStatus != CylinderFillStatus.FULL) {
            return OperationResult.ValidationError("Empty QR rejected: '$qrId' is ${cyl.fillStatus.label}.")
        }

        val confirmIdemKey = "FR_CONFIRM_${activePending.returnKey}"
        val txRef = generateTxId("SQR-FRC", businessDate)
        return try {
            val msg = db.withTransaction {
                val freshPending = masterDao.getActivePendingFullReturnByQr(qrId)
                    ?: throw AbortMasterOp("Duplicate receipt blocked: '$qrId' is no longer pending.")
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val vehFullBefore = StockCalculator.currentVehicleBalance(freshPending.sourceVehicleId, cyl.productId, openings, allTxs).first
                val storeFullBefore = StockCalculator.currentStoreBalance(cyl.productId, openings, allTxs).first
                if (vehFullBefore < 1) {
                    throw AbortMasterOp("Cannot confirm return: ${freshPending.sourceVehicleName} has 0 Full balance for ${cyl.productName}.")
                }

                val txId = txDao.insert(
                    StockTransactionEntity(
                        remoteId = confirmIdemKey,
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
                        productId = cyl.productId,
                        vehicleId = freshPending.sourceVehicleId,
                        vehicleName = freshPending.sourceVehicleName,
                        quantity = 1,
                        staffId = storeActor.id,
                        staffName = storeActor.displayName,
                        notes = "[Full Return Store Confirmed $txRef | QR:${cyl.qrCodeId}] $notes".trim(),
                        operatingMode = StockCalculator.LEDGER_MODE_QR
                    )
                )
                val updated = cyl.copy(
                    fillStatus = CylinderFillStatus.FULL,
                    locationType = CylinderLocationType.MAIN_STORE,
                    lifecycleStatus = CylinderLifecycleStatus.AVAILABLE_FULL.name,
                    vehicleId = null,
                    vehicleName = "",
                    customerName = "",
                    responsibleStaffId = storeActor.id,
                    responsibleStaffName = storeActor.displayName,
                    lastTransactionRef = txRef,
                    updatedAtMs = now
                )
                cylinderDao.update(updated)
                masterDao.updatePendingFullReturn(
                    freshPending.copy(
                        status = "CONFIRMED",
                        confirmedByUserId = storeActor.id,
                        confirmedByUserName = storeActor.displayName,
                        confirmedAtMs = now,
                        notes = notes.trim().ifBlank { freshPending.notes }
                    )
                )
                logCylinderMovement(cyl, updated, "FULL_RETURN_CONFIRMED", "Full Return Confirmed at Store", txRef, txId, storeActor, businessDate, now)

                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = confirmIdemKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = cyl.qrCodeId,
                        productSummary = "${cyl.productName} x1",
                        brandSummary = cyl.companyName,
                        fromLocationType = CylinderLocationType.VEHICLE.name,
                        fromVehicleId = freshPending.sourceVehicleId,
                        fromVehicleName = freshPending.sourceVehicleName,
                        toLocationType = CylinderLocationType.MAIN_STORE.name,
                        fullTransferredQty = 1,
                        sourceFullBefore = vehFullBefore,
                        sourceFullAfter = vehFullBefore - 1,
                        destFullBefore = storeFullBefore,
                        destFullAfter = storeFullBefore + 1,
                        status = "CONFIRMED",
                        staffId = freshPending.submittedByUserId,
                        staffName = freshPending.submittedByUserName,
                        staffRole = storeActor.role.name,
                        confirmedByAdminId = storeActor.id,
                        confirmedByAdminName = storeActor.displayName,
                        confirmedAtMs = now,
                        notes = notes.trim()
                    )
                )
                "Store Full Return confirmed ($txRef): '${cyl.qrCodeId}' (${cyl.productName}) moved from ${freshPending.sourceVehicleName} (-1) to Main Store (+1)."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Store confirm aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Store confirm failed: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OPERATION 6: VEHICLE-TO-VEHICLE TRANSFER (+ EXTRA FULL / EXTRA EMPTY)
    // =========================================================================

    /**
     * Computes live before/after balances and Extra Full / Extra Empty breakdown strictly from
     * verified QR items before the user taps final confirmation.
     */
    suspend fun previewVehicleToVehicleBreakdown(
        fromVehicleId: Long,
        toVehicleId: Long,
        verifiedItems: List<BatchScanItemResult>,
        expectedFullQty: Int = 0,
        expectedEmptyQty: Int = 0
    ): VehicleTransferQrBreakdown {
        val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val productIds = verifiedItems.map { it.productId }.filter { it > 0L }.distinct()

        var srcFullBefore = 0
        var srcEmptyBefore = 0
        var dstFullBefore = 0
        var dstEmptyBefore = 0
        productIds.forEach { pid ->
            val src = StockCalculator.currentVehicleBalance(fromVehicleId, pid, openings, allTxs)
            val dst = StockCalculator.currentVehicleBalance(toVehicleId, pid, openings, allTxs)
            srcFullBefore += src.first
            srcEmptyBefore += src.second
            dstFullBefore += dst.first
            dstEmptyBefore += dst.second
        }

        val fullCount = verifiedItems.count { it.detectedFillStatus == CylinderFillStatus.FULL }
        val emptyCount = verifiedItems.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
        val (extras, shortages) = calculateExtraAndShortage(fullCount, emptyCount, expectedFullQty, expectedEmptyQty)

        return VehicleTransferQrBreakdown(
            totalFullTransferred = fullCount,
            totalEmptyTransferred = emptyCount,
            expectedFull = expectedFullQty,
            expectedEmpty = expectedEmptyQty,
            extraFull = extras.first,
            extraEmpty = extras.second,
            shortageFull = shortages.first,
            shortageEmpty = shortages.second,
            sourceFullBefore = srcFullBefore,
            sourceFullAfter = srcFullBefore - fullCount,
            sourceEmptyBefore = srcEmptyBefore,
            sourceEmptyAfter = srcEmptyBefore - emptyCount,
            destFullBefore = dstFullBefore,
            destFullAfter = dstFullBefore + fullCount,
            destEmptyBefore = dstEmptyBefore,
            destEmptyAfter = dstEmptyBefore + emptyCount
        )
    }

    /**
     * Atomically transfers verified Full and/or Empty cylinders from [fromVehicleId] to [toVehicleId].
     * - Exists ONLY inside Smart QR Scan (universal across LPG, Industrial Gas, MCG, NCC, and future products).
     * - Automatically identifies product, brand, serial, and Full/Empty status from each QR.
     * - Validates every QR belongs to [fromVehicleId] (rejects wrong vehicle & logs investigation alert).
     * - Computes Extra Full, Extra Empty, Shortage Full, Shortage Empty strictly from verified QR scans.
     * - Blocks negative physical stock and never creates inventory from manual quantities.
     */
    suspend fun commitVehicleToVehicleTransferAtomic(
        actor: UserAccountEntity,
        fromVehicleId: Long,
        toVehicleId: Long,
        qrCodeIds: List<String>,
        expectedFullQty: Int = 0,
        expectedEmptyQty: Int = 0,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        idempotencyKey: String = generateTxId("V2V", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!hasVehicleTransferAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} does not have Vehicle Transfer write access.")
        }
        if (fromVehicleId == toVehicleId) {
            return OperationResult.ValidationError("FROM Vehicle and TO Vehicle must be different.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one cylinder QR code to transfer.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Vehicle-to-Vehicle Transfer.")
        }

        val allVehicles = vehicleDao.getAllVehiclesOnce()
        val fromVehicle = allVehicles.firstOrNull { it.id == fromVehicleId }
            ?: return OperationResult.ValidationError("FROM Vehicle not found.")
        val toVehicle = allVehicles.firstOrNull { it.id == toVehicleId }
            ?: return OperationResult.ValidationError("TO Vehicle not found.")

        if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
            return OperationResult.ValidationError("Duplicate transfer blocked by idempotency key.")
        }

        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = validateQrForOperation(
                operation = SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER,
                rawQrCodeId = qr,
                actor = actor,
                alreadyScannedQrIds = seen,
                sourceVehicleId = fromVehicleId,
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
        val txRef = generateTxId("SQR-V2V", businessDate)
        return try {
            val msg = db.withTransaction {
                if (masterDao.getLedgerByIdempotencyKey(idempotencyKey) != null) {
                    throw AbortMasterOp("Duplicate transfer blocked.")
                }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                // Verify zero negative physical stock per product for both Full and Empty
                var srcFullBeforeSum = 0
                var srcEmptyBeforeSum = 0
                var dstFullBeforeSum = 0
                var dstEmptyBeforeSum = 0

                validated.groupBy { it.productId }.forEach { (pid, cyls) ->
                    val needFull = cyls.count { it.fillStatus == CylinderFillStatus.FULL }
                    val needEmpty = cyls.count { it.fillStatus == CylinderFillStatus.EMPTY }
                    val (srcFull, srcEmpty) = StockCalculator.currentVehicleBalance(fromVehicle.id, pid, openings, allTxs)
                    val (dstFull, dstEmpty) = StockCalculator.currentVehicleBalance(toVehicle.id, pid, openings, allTxs)
                    if (srcFull < needFull) {
                        throw AbortMasterOp("Insufficient Full stock on ${fromVehicle.name} for ${cyls.first().productName} (Available: $srcFull, Needed: $needFull). Negative physical stock blocked.")
                    }
                    if (srcEmpty < needEmpty) {
                        throw AbortMasterOp("Insufficient Empty stock on ${fromVehicle.name} for ${cyls.first().productName} (Available: $srcEmpty, Needed: $needEmpty). Negative physical stock blocked.")
                    }
                    srcFullBeforeSum += srcFull
                    srcEmptyBeforeSum += srcEmpty
                    dstFullBeforeSum += dstFull
                    dstEmptyBeforeSum += dstEmpty
                }

                validated.forEachIndexed { idx, cyl ->
                    val isFull = cyl.fillStatus == CylinderFillStatus.FULL
                    val outType = if (isFull) TransactionType.VEHICLE_TRANSFER_FULL_OUT else TransactionType.VEHICLE_TRANSFER_EMPTY_OUT
                    val inType = if (isFull) TransactionType.VEHICLE_TRANSFER_FULL_IN else TransactionType.VEHICLE_TRANSFER_EMPTY_IN

                    val outTxId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_V2V_OUT_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = outType,
                            productId = cyl.productId,
                            vehicleId = fromVehicle.id,
                            vehicleName = fromVehicle.name,
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Vehicle Transfer $txRef: ${fromVehicle.name} -> ${toVehicle.name} | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${idempotencyKey}_V2V_IN_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = inType,
                            productId = cyl.productId,
                            vehicleId = toVehicle.id,
                            vehicleName = toVehicle.name,
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Vehicle Transfer $txRef: ${fromVehicle.name} -> ${toVehicle.name} | QR:${cyl.qrCodeId}] $notes".trim(),
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )

                    // Atomically relocate cylinder — NEVER exists in two vehicles simultaneously
                    val updated = cyl.copy(
                        locationType = CylinderLocationType.VEHICLE,
                        vehicleId = toVehicle.id,
                        vehicleName = toVehicle.name,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = txRef,
                        updatedAtMs = now
                    )
                    cylinderDao.update(updated)
                    logCylinderMovement(
                        before = cyl,
                        after = updated,
                        opCode = "VEHICLE_TO_VEHICLE_TRANSFER",
                        opTitle = "Vehicle Transfer (${fromVehicle.name} -> ${toVehicle.name})",
                        txRef = txRef,
                        txId = outTxId,
                        actor = actor,
                        businessDate = businessDate,
                        now = now
                    )
                }

                if (simulateFailureBeforeCommit) {
                    throw RuntimeException("Simulated DB failure before Vehicle-to-Vehicle Transfer commit")
                }

                val fullCount = validated.count { it.fillStatus == CylinderFillStatus.FULL }
                val emptyCount = validated.count { it.fillStatus == CylinderFillStatus.EMPTY }
                val (extras, shortages) = calculateExtraAndShortage(fullCount, emptyCount, expectedFullQty, expectedEmptyQty)

                masterDao.insertLedger(
                    SmartQrMovementLedgerEntity(
                        idempotencyKey = idempotencyKey,
                        transactionId = txRef,
                        operationType = SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER.name,
                        businessDate = businessDate,
                        timestampMs = now,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        productSummary = summarizeProducts(validated),
                        brandSummary = summarizeBrands(validated),
                        fromLocationType = CylinderLocationType.VEHICLE.name,
                        fromVehicleId = fromVehicle.id,
                        fromVehicleName = fromVehicle.name,
                        toLocationType = CylinderLocationType.VEHICLE.name,
                        toVehicleId = toVehicle.id,
                        toVehicleName = toVehicle.name,
                        fullTransferredQty = fullCount,
                        emptyTransferredQty = emptyCount,
                        expectedFullQty = expectedFullQty,
                        expectedEmptyQty = expectedEmptyQty,
                        extraFullQty = extras.first,
                        extraEmptyQty = extras.second,
                        shortageFullQty = shortages.first,
                        shortageEmptyQty = shortages.second,
                        sourceFullBefore = srcFullBeforeSum,
                        sourceFullAfter = srcFullBeforeSum - fullCount,
                        sourceEmptyBefore = srcEmptyBeforeSum,
                        sourceEmptyAfter = srcEmptyBeforeSum - emptyCount,
                        destFullBefore = dstFullBeforeSum,
                        destFullAfter = dstFullBeforeSum + fullCount,
                        destEmptyBefore = dstEmptyBeforeSum,
                        destEmptyAfter = dstEmptyBeforeSum + emptyCount,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        notes = notes.trim()
                    )
                )

                val extraLabel = buildString {
                    if (extras.first > 0) append(" • Extra Full: ${extras.first}")
                    if (extras.second > 0) append(" • Extra Empty: ${extras.second}")
                    if (shortages.first > 0) append(" • Shortage Full: ${shortages.first}")
                    if (shortages.second > 0) append(" • Shortage Empty: ${shortages.second}")
                }
                "Vehicle Transfer saved ($txRef): ${fromVehicle.name} -> ${toVehicle.name} • Full: $fullCount, Empty: $emptyCount$extraLabel."
            }
            OperationResult.Success(msg)
        } catch (abort: AbortMasterOp) {
            OperationResult.ValidationError(abort.message ?: "Vehicle Transfer aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Vehicle Transfer rolled back (zero partial updates): ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OFFLINE QUEUEING & IDEMPOTENT CONFLICT-SAFE SYNCHRONIZATION (SECTION 16)
    // =========================================================================

    suspend fun enqueueOfflineOperation(
        actor: UserAccountEntity,
        operation: SmartQrMasterOperation,
        qrCodeIds: List<String>,
        sourceVehicleId: Long? = null,
        targetVehicleId: Long? = null,
        customerName: String = "",
        expectedFullQty: Int = 0,
        expectedEmptyQty: Int = 0,
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        businessDate: String = todayDate(),
        notes: String = "",
        idempotencyKey: String = generateTxId("OFF-${operation.name.take(4)}", businessDate),
        customerId: Long? = null,
        customerCode: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        if ((operation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ||
                operation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT) &&
            !isAdminSupplierQrAuthorized(actor)
        ) {
            val msg = "Access denied: ${operation.title} is restricted to Admin only."
            logUnauthorizedOperationAttempt(actor, operation, qrCodeIds.firstOrNull().orEmpty(), msg, businessDate)
            return OperationResult.ValidationError(msg)
        }
        if (!isOperationAllowed(operation, actor, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot queue ${operation.title} offline.")
        }
        val norm = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }.distinct()
        if (norm.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one QR code before queueing offline.")
        }
        val existing = masterDao.getOfflineQueueByKey(idempotencyKey)
        if (existing != null) {
            return OperationResult.Success("Offline operation already queued ($idempotencyKey).")
        }
        val inserted = masterDao.insertOfflineQueueIgnore(
            SmartQrOfflineQueueEntity(
                idempotencyKey = idempotencyKey,
                operationType = operation.name,
                qrCodeIdsCsv = norm.joinToString(","),
                sourceVehicleId = sourceVehicleId,
                targetVehicleId = targetVehicleId,
                customerName = customerName.trim(),
                customerId = customerId,
                customerCode = customerCode.trim(),
                expectedFullQty = expectedFullQty,
                expectedEmptyQty = expectedEmptyQty,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand.trim(),
                businessDate = businessDate,
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                notes = notes.trim(),
                syncStatus = "QUEUED",
                queuedAtMs = System.currentTimeMillis()
            )
        )
        return if (inserted > 0L) {
            OperationResult.Success("Saved offline ($idempotencyKey). Will sync safely when internet returns.", createdId = inserted)
        } else {
            OperationResult.Success("Offline item already queued ($idempotencyKey).")
        }
    }

    /**
     * Replays all `QUEUED` offline Smart QR operations using their original [idempotencyKey].
     * - Already-applied items are marked `SYNCED` without duplicating stock movements.
     * - Conflicts (e.g., cylinder moved or sold while offline) are marked `CONFLICT` with an Admin
     *   investigation alert — NEVER silently overwriting inventory!
     */
    suspend fun syncPendingOfflineQueue(
        fallbackActor: UserAccountEntity
    ): OfflineSyncReport {
        val queued = masterDao.getQueuedOfflineItemsOnce()
        val allUsers = userDao.getAllUsersOnce()
        var synced = 0
        var skippedAlreadyApplied = 0
        var conflicts = 0
        val now = System.currentTimeMillis()

        for (item in queued) {
            // Idempotency check first — never double-apply!
            if (masterDao.getLedgerByIdempotencyKey(item.idempotencyKey) != null) {
                masterDao.updateOfflineQueue(item.copy(syncStatus = "SYNCED", syncedAtMs = now))
                skippedAlreadyApplied++
                continue
            }

            val actor = allUsers.firstOrNull { it.id == item.actorId } ?: fallbackActor
            val op = SmartQrMasterOperation.entries.firstOrNull { it.name == item.operationType }
                ?: if (item.operationType == "EMPTY_RETURN") SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION else null
            val qrs = item.qrCodeIdsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

            val res: OperationResult = when (op) {
                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> commitFullCylinderDeliveryAtomic(
                    actor = actor,
                    customerId = item.customerId,
                    customerCode = item.customerCode,
                    customerName = item.customerName.ifBlank { "Offline Customer" },
                    sourceVehicleId = item.sourceVehicleId,
                    qrCodeIds = qrs,
                    expectedProductId = item.expectedProductId,
                    expectedBrand = item.expectedBrand,
                    businessDate = item.businessDate,
                    notes = item.notes,
                    idempotencyKey = item.idempotencyKey
                )
                SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> {
                    val fullList = mutableListOf<String>()
                    val emptyList = mutableListOf<String>()
                    for (qr in qrs) {
                        val cyl = cylinderDao.getByQrCodeId(QrInventoryCoordinator.normalizeQrCodeId(qr))
                        if (cyl?.fillStatus == CylinderFillStatus.EMPTY) emptyList.add(qr) else fullList.add(qr)
                    }
                    commitCustomerFullExchangeAtomic(
                        actor = actor,
                        customerId = item.customerId,
                        customerCode = item.customerCode,
                        customerName = item.customerName.ifBlank { "Offline Customer" },
                        sourceVehicleId = item.sourceVehicleId,
                        fullQrCodeIds = fullList,
                        emptyQrCodeIds = emptyList,
                        expectedProductId = item.expectedProductId,
                        expectedBrand = item.expectedBrand,
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                SmartQrMasterOperation.EMPTY_RETURN_STORE -> {
                    val srcId = item.sourceVehicleId
                    if (srcId == null) OperationResult.ValidationError("Missing source vehicle for Empty Return Store.")
                    else submitEmptyReturnStorePendingAtomic(
                        actor = actor,
                        sourceVehicleId = srcId,
                        qrCodeIds = qrs,
                        expectedProductId = item.expectedProductId,
                        expectedBrand = item.expectedBrand,
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                SmartQrMasterOperation.LOADING_EMPTY -> {
                    val destId = item.targetVehicleId
                    if (destId == null) OperationResult.ValidationError("Missing destination vehicle for Loading Empty.")
                    else commitLoadingEmptyAtomic(
                        actor = actor,
                        destinationVehicleId = destId,
                        qrCodeIds = qrs,
                        expectedProductId = item.expectedProductId,
                        expectedBrand = item.expectedBrand,
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION -> commitAuthorizedEmptyCollectionAtomic(
                    actor = actor,
                    customerName = item.customerName.ifBlank { "Offline Customer" },
                    receivingVehicleId = item.targetVehicleId,
                    qrCodeIds = qrs,
                    customerId = item.customerId,
                    customerCode = item.customerCode,
                    expectedProductId = item.expectedProductId,
                    expectedBrand = item.expectedBrand,
                    businessDate = item.businessDate,
                    notes = item.notes,
                    idempotencyKey = item.idempotencyKey
                )
                SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> {
                    val destId = item.targetVehicleId
                    if (destId == null) OperationResult.ValidationError("Missing destination vehicle for Store Exchange.")
                    else commitFullStoreExchangeAtomic(
                        actor = actor,
                        destinationVehicleId = destId,
                        qrCodeIds = qrs,
                        expectedProductId = item.expectedProductId,
                        expectedBrand = item.expectedBrand,
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> {
                    val srcId = item.sourceVehicleId
                    if (srcId == null) OperationResult.ValidationError("Missing source vehicle for Full Return.")
                    else submitFullReturnToStorePendingAtomic(
                        actor = actor,
                        sourceVehicleId = srcId,
                        qrCodeIds = qrs,
                        expectedProductId = item.expectedProductId,
                        expectedBrand = item.expectedBrand,
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> {
                    val srcId = item.sourceVehicleId
                    val dstId = item.targetVehicleId
                    if (srcId == null || dstId == null) OperationResult.ValidationError("Missing vehicles for Vehicle Transfer.")
                    else commitVehicleToVehicleTransferAtomic(
                        actor = actor,
                        fromVehicleId = srcId,
                        toVehicleId = dstId,
                        qrCodeIds = qrs,
                        expectedFullQty = item.expectedFullQty,
                        expectedEmptyQty = item.expectedEmptyQty,
                        expectedProductId = item.expectedProductId,
                        expectedBrand = item.expectedBrand,
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> {
                    if (!isAdminSupplierQrAuthorized(actor)) {
                        val msg = "Access denied: Offline Supplier Empty Return is restricted to Admin only."
                        logUnauthorizedOperationAttempt(actor, SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN, qrs.firstOrNull().orEmpty(), msg, item.businessDate, now)
                        OperationResult.ValidationError(msg)
                    } else {
                        commitSupplierEmptyReturnAtomic(
                            actor = actor,
                            supplierName = item.customerName.ifBlank { "Supplier" },
                            qrCodeIds = qrs,
                            expectedProductId = item.expectedProductId,
                            expectedBrand = item.expectedBrand,
                            businessDate = item.businessDate,
                            notes = item.notes,
                            idempotencyKey = item.idempotencyKey
                        )
                    }
                }
                SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> {
                    if (!isAdminSupplierQrAuthorized(actor)) {
                        val msg = "Access denied: Offline Supplier Replacement is restricted to Admin only."
                        logUnauthorizedOperationAttempt(actor, SmartQrMasterOperation.SUPPLIER_REPLACEMENT, qrs.firstOrNull().orEmpty(), msg, item.businessDate, now)
                        OperationResult.ValidationError(msg)
                    } else if (qrs.size < 2) {
                        OperationResult.ValidationError("Offline Supplier Replacement requires both Old QR and New Replacement QR.")
                    } else {
                        commitSupplierReplacementAtomic(
                            actor = actor,
                            supplierName = item.customerName.ifBlank { "Supplier" },
                            rawOldQrCodeId = qrs[0],
                            rawNewQrCodeId = qrs[1],
                            businessDate = item.businessDate,
                            notes = item.notes,
                            idempotencyKey = item.idempotencyKey
                        )
                    }
                }
                SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> {
                    if (qrs.size < 2) OperationResult.ValidationError("Offline Customer Cylinder Replacement requires both Old QR and New Replacement QR.")
                    else commitCustomerCylinderReplacementAtomic(
                        actor = actor,
                        customerId = item.customerId,
                        customerCode = item.customerCode,
                        customerName = item.customerName.ifBlank { "Offline Customer" },
                        sourceVehicleId = item.sourceVehicleId,
                        rawOldQrCodeId = qrs[0],
                        rawNewQrCodeId = qrs[1],
                        businessDate = item.businessDate,
                        notes = item.notes,
                        idempotencyKey = item.idempotencyKey
                    )
                }
                else -> OperationResult.ValidationError("Unsupported offline operation: ${item.operationType}")
            }

            when (res) {
                is OperationResult.Success -> {
                    masterDao.updateOfflineQueue(item.copy(syncStatus = "SYNCED", conflictReason = "", syncedAtMs = now))
                    synced++
                }
                is OperationResult.ValidationError -> {
                    masterDao.updateOfflineQueue(item.copy(syncStatus = "CONFLICT", conflictReason = res.message, syncedAtMs = now))
                    logConflictInvestigationAlert(actor, item, res.message, now)
                    conflicts++
                }
                is OperationResult.InsufficientStock -> {
                    masterDao.updateOfflineQueue(item.copy(syncStatus = "CONFLICT", conflictReason = res.message, syncedAtMs = now))
                    logConflictInvestigationAlert(actor, item, res.message, now)
                    conflicts++
                }
            }
        }

        return OfflineSyncReport(
            processedCount = queued.size,
            syncedCount = synced,
            skippedAlreadyAppliedCount = skippedAlreadyApplied,
            conflictCount = conflicts
        )
    }

    // =========================================================================
    // INTERNAL AUDIT & HELPER UTILITIES
    // =========================================================================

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

    internal fun summarizeProductsInternal(cylinders: List<CylinderQrEntity>): String =
        summarizeProducts(cylinders)

    internal fun summarizeBrandsInternal(cylinders: List<CylinderQrEntity>): String =
        summarizeBrands(cylinders)

    internal suspend fun recordCylinderMovementInternal(
        before: CylinderQrEntity,
        after: CylinderQrEntity,
        opCode: String,
        opTitle: String,
        txRef: String,
        txId: Long,
        actor: UserAccountEntity,
        businessDate: String,
        now: Long
    ) = logCylinderMovement(before, after, opCode, opTitle, txRef, txId, actor, businessDate, now)

    internal suspend fun logRejectedInternal(
        actor: UserAccountEntity,
        qrId: String,
        operation: String,
        reason: String,
        businessDate: String,
        now: Long
    ) = logRejected(actor, qrId, operation, reason, businessDate, now)

    internal suspend fun logUnauthorizedOperationAttempt(
        actor: UserAccountEntity,
        operation: SmartQrMasterOperation,
        qrId: String,
        reason: String,
        businessDate: String,
        now: Long = System.currentTimeMillis()
    ) {
        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = "SQR_UNAUTH_${operation.name}_${actor.id}_${now}_${UUID.randomUUID().toString().take(5).uppercase(Locale.US)}",
                activeQrCodeId = qrId,
                eventType = "UNAUTHORIZED_ACCESS_BLOCKED",
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                details = "[${operation.title}] $reason",
                businessDate = businessDate,
                timestampMs = now
            )
        )
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "ALRT_AUTH_${operation.name}_${actor.id}_${now}_${UUID.randomUUID().toString().take(5).uppercase(Locale.US)}",
                alertType = AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = qrId.ifBlank { operation.name },
                expectedInfo = "Admin role required for ${operation.title}",
                scannedInfo = "Attempt by ${actor.displayName} (${actor.role.name})",
                staffId = actor.id,
                staffName = actor.displayName,
                locationLabel = operation.title,
                details = reason,
                timestampMs = now
            )
        )
    }

    private fun summarizeProducts(cylinders: List<CylinderQrEntity>): String =
        cylinders.groupBy { it.productName }
            .entries
            .joinToString(", ") { "${it.key} x${it.value.size}" }

    private fun summarizeBrands(cylinders: List<CylinderQrEntity>): String =
        cylinders.groupBy { it.companyName.ifBlank { "C&A GAS" } }
            .entries
            .joinToString(", ") { "${it.key} x${it.value.size}" }

    private suspend fun logCylinderMovement(
        before: CylinderQrEntity,
        after: CylinderQrEntity,
        opCode: String,
        opTitle: String,
        txRef: String,
        txId: Long,
        actor: UserAccountEntity,
        businessDate: String,
        now: Long
    ) {
        scanLogDao.insert(
            CylinderQrScanLogEntity(
                scanSessionKey = "${txRef}_${after.qrCodeId}_${now}",
                qrCodeId = after.qrCodeId,
                operationCode = opCode,
                operationTitle = opTitle,
                role = actor.role,
                actorId = actor.id,
                actorName = actor.displayName,
                businessDate = businessDate,
                timestampMs = now,
                productId = after.productId,
                productName = after.productName,
                beforeStatus = "${before.fillStatus.name}@${before.locationType.name}",
                afterStatus = "${after.fillStatus.name}@${after.locationType.name}",
                stockMovementSummary = "$opTitle ($txRef)",
                linkedTransactionId = txId,
                counterpartyName = after.customerName.ifBlank { after.vehicleName },
                notes = "$opTitle ($txRef)"
            )
        )
        db.antiTheftDao().appendAuditLog(
            PermanentCylinderAuditEntity(
                auditKey = "AUD_${txRef}_${after.qrCodeId}_${UUID.randomUUID().toString().take(5)}",
                transactionRef = txRef,
                operationType = opCode,
                qrCodeId = after.qrCodeId,
                productId = after.productId,
                productName = after.productName,
                brandName = after.companyName,
                staffId = actor.id,
                staffName = actor.displayName,
                previousLocation = before.vehicleName.ifBlank { before.locationType.name },
                newLocation = after.vehicleName.ifBlank { after.locationType.name },
                previousStatus = before.fillStatus.name,
                newStatus = after.fillStatus.name,
                vehicleId = after.vehicleId ?: before.vehicleId,
                vehicleName = after.vehicleName.ifBlank { before.vehicleName },
                customerName = after.customerName,
                businessDate = businessDate,
                timestampMs = now
            )
        )
    }

    private suspend fun logRejected(
        actor: UserAccountEntity,
        qrId: String,
        operation: String,
        reason: String,
        businessDate: String,
        now: Long
    ) {
        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = "SQR_MSTR_REJ_${qrId}_${now}_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}",
                activeQrCodeId = qrId,
                eventType = "SCAN_REJECTED",
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                details = "[$operation] $reason",
                businessDate = businessDate,
                timestampMs = now
            )
        )
    }

    private suspend fun logOwnershipInvestigationAlert(
        actor: UserAccountEntity,
        cyl: CylinderQrEntity,
        expectedVehicleId: Long,
        operationTitle: String,
        details: String,
        businessDate: String,
        now: Long
    ) {
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "ALRT_OWN_${cyl.qrCodeId}_${now}_${UUID.randomUUID().toString().take(5)}",
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = cyl.qrCodeId,
                expectedInfo = "Expected Vehicle ID:$expectedVehicleId for $operationTitle",
                scannedInfo = "Actual: ${cyl.locationType.label} (${cyl.vehicleName.ifBlank { "None" }})",
                staffId = actor.id,
                staffName = actor.displayName,
                vehicleId = expectedVehicleId,
                locationLabel = operationTitle,
                details = details,
                timestampMs = now
            )
        )
    }

    private suspend fun logConflictInvestigationAlert(
        actor: UserAccountEntity,
        item: SmartQrOfflineQueueEntity,
        reason: String,
        now: Long
    ) {
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "ALRT_OFF_CONF_${item.idempotencyKey}_${UUID.randomUUID().toString().take(5)}",
                alertType = AntiTheftAlertType.OFFLINE_CONFLICT,
                severity = "HIGH",
                businessDate = item.businessDate,
                qrCodeId = item.qrCodeIdsCsv.take(64),
                expectedInfo = "Offline ${item.operationType} (${item.idempotencyKey})",
                scannedInfo = "Conflict during sync — inventory preserved without overwrite",
                staffId = actor.id,
                staffName = actor.displayName,
                vehicleId = item.sourceVehicleId ?: item.targetVehicleId,
                locationLabel = "Offline Sync Queue",
                details = reason,
                timestampMs = now
            )
        )
    }

    private class AbortMasterOp(message: String) : RuntimeException(message)
}
