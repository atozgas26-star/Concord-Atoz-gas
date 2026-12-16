package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.HandshakeTransferStatus
import com.example.data.local.OfflineQrScanQueueEntity
import com.example.data.local.OfflineQueueSyncStatus
import com.example.data.local.PermanentCylinderAuditEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleClosingStatus
import com.example.data.local.VehicleClosingVerificationEntity
import com.example.data.local.VehicleTransferHandshakeEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationTargetScope
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * C&A GAS – SMART QR ANTI-THEFT & CYLINDER ACCOUNTABILITY SYSTEM V1 (v10.0.0)
 *
 * Central transactional security engine enforcing:
 * - Permanent QR + optional Physical Serial identity lookup & duplicate blocking
 * - Automatic Wrong Cylinder Detection & Blocking (Product / Brand / Capacity / QR / Status / Location / Vehicle / Operation)
 * - Vehicle Responsibility Lock & 5-step verified Vehicle-to-Vehicle Transfer Handshake
 * - Mandatory Delivery QR Verification (with optional Customer OTP / Receiver Proof)
 * - Admin-only QR Replacement Approval (1 active QR per cylinder, old QR preserved in history)
 * - Empty Cylinder Return Security (dual QR tracking when a different registered cylinder is returned)
 * - Daily Vehicle Closing Security Check & Missing Cylinder Reconciliation (neutral investigation status, Staff cannot clear)
 * - Strict Append-Only Permanent Audit Log & Admin-only Correction Records
 * - Offline Pending Sync Queue with online conflict & duplicate validation
 * - 10-Card Admin Security Dashboard metrics with Date / Staff / Vehicle / Product / Brand filters
 */

data class CylinderIdentitySnapshot(
    val qrCodeId: String,
    val cylinderIdentityId: String,
    val physicalSerialNumber: String,
    val productId: Long,
    val productName: String,
    val brandName: String,
    val capacity: String,
    val fillStatus: CylinderFillStatus,
    val locationType: CylinderLocationType,
    val locationLabel: String,
    val assignedVehicleId: Long?,
    val assignedVehicleName: String,
    val previousTransactionRef: String,
    val previousTransactionSummary: String,
    val responsibleStaffId: Long?,
    val responsibleStaffName: String,
    val isActive: Boolean,
    val replacedByQrCodeId: String
)

data class AntiTheftExpectedSpec(
    val operationType: String,
    val expectedProductId: Long? = null,
    val expectedProductName: String? = null,
    val expectedBrand: String? = null,
    val expectedCapacity: String? = null,
    val expectedFillStatus: CylinderFillStatus? = null,
    val expectedLocation: CylinderLocationType? = null,
    val expectedVehicleId: Long? = null,
    val expectedPhysicalSerial: String? = null,
    val alreadyScannedQrs: Set<String> = emptySet()
)

sealed class AntiTheftValidationResult {
    data class Verified(
        val snapshot: CylinderIdentitySnapshot,
        val entity: CylinderQrEntity
    ) : AntiTheftValidationResult()

    data class Blocked(
        val headline: String = WRONG_CYLINDER_HEADLINE,
        val alertType: String,
        val reason: String,
        val expectedSummary: String,
        val scannedSummary: String,
        val alertId: Long? = null
    ) : AntiTheftValidationResult()

    companion object {
        const val WRONG_CYLINDER_HEADLINE =
            "WRONG CYLINDER DETECTED\nDELIVERY BLOCKED\nCYLINDER ID MISMATCH"
        const val STOCK_MISMATCH_HEADLINE =
            "CYLINDER STOCK MISMATCH\nADMIN VERIFICATION REQUIRED"
    }
}

data class VehicleClosingCheckResult(
    val record: VehicleClosingVerificationEntity,
    val isMatched: Boolean,
    val headline: String,
    val missingQrIds: List<String>,
    val unexpectedQrIds: List<String>,
    val missingCylinderDetails: List<String>
)

data class OfflineSyncSummary(
    val totalProcessed: Int,
    val syncedCount: Int,
    val duplicateBlockedCount: Int,
    val conflictBlockedCount: Int,
    val details: List<String>
)

data class SecurityDashboardFilter(
    val businessDate: String? = null,
    val staffId: Long? = null,
    val vehicleId: Long? = null,
    val productId: Long? = null,
    val brandName: String? = null
)

data class SecurityDashboardMetrics(
    val totalCylinders: Int = 0,
    val cylindersInStore: Int = 0,
    val cylindersInVehicles: Int = 0,
    val cylindersWithCustomers: Int = 0,
    val pendingEmptyReturns: Int = 0,
    val missingUnreconciledCylinders: Int = 0,
    val wrongQrScanAttempts: Int = 0,
    val duplicateQrAttempts: Int = 0,
    val unauthorizedMovementAttempts: Int = 0,
    val vehicleStockDifferences: Int = 0
)

class AntiTheftSecurityCoordinator(
    private val db: ConcordDatabase
) {
    fun observeSecurityAlerts(): Flow<List<AntiTheftSecurityAlertEntity>> =
        db.antiTheftDao().observeAllAlerts()

    fun observeClosingVerifications(): Flow<List<VehicleClosingVerificationEntity>> =
        db.antiTheftDao().observeAllClosingVerifications()

    fun observePermanentAuditLogs(): Flow<List<PermanentCylinderAuditEntity>> =
        db.antiTheftDao().observePermanentAuditLogs()

    fun observeOfflineQueue(): Flow<List<OfflineQrScanQueueEntity>> =
        db.antiTheftDao().observeOfflineQueue()

    fun observeTransferHandshakes(): Flow<List<VehicleTransferHandshakeEntity>> =
        db.antiTheftDao().observeTransferHandshakes()

    companion object {
        fun normalizeQr(raw: String): String =
            raw.trim()
                .removePrefix("CAG:")
                .removePrefix("CAGAS:")
                .removePrefix("QR:")
                .trim()
                .uppercase()

        fun buildVehicleQrToken(vehicleId: Long): String = "VEH-$vehicleId"

        fun matchesVehicleQr(rawQr: String, vehicleId: Long, vehicleName: String): Boolean {
            val cleaned = rawQr.trim().uppercase()
            if (cleaned.isBlank()) return false
            val expectedToken = buildVehicleQrToken(vehicleId).uppercase()
            val normalizedName = vehicleName.trim().uppercase()
            return cleaned == expectedToken ||
                cleaned == "VEHICLE-$vehicleId" ||
                cleaned == "VEH:$vehicleId" ||
                cleaned == vehicleId.toString() ||
                (normalizedName.isNotBlank() && cleaned == "VEH-$normalizedName") ||
                (normalizedName.isNotBlank() && cleaned == normalizedName)
        }
    }

    // =========================================================================
    // 1. SMART CYLINDER QR IDENTITY VERIFICATION
    // =========================================================================

    suspend fun lookupCylinderIdentity(rawQrInput: String): CylinderIdentitySnapshot? {
        val qrId = normalizeQr(rawQrInput)
        if (qrId.isBlank()) return null
        val entity = db.qrCylinderDao().getByQrCodeId(qrId) ?: return null
        return toSnapshot(entity)
    }

    private fun toSnapshot(entity: CylinderQrEntity): CylinderIdentitySnapshot =
        CylinderIdentitySnapshot(
            qrCodeId = entity.qrCodeId,
            cylinderIdentityId = entity.effectiveCylinderId,
            physicalSerialNumber = entity.physicalSerialNumber,
            productId = entity.productId,
            productName = entity.productName,
            brandName = entity.companyName.ifBlank { "C&A GAS" },
            capacity = entity.cylinderSize,
            fillStatus = entity.fillStatus,
            locationType = entity.locationType,
            locationLabel = entity.locationDisplayLabel,
            assignedVehicleId = entity.vehicleId,
            assignedVehicleName = entity.vehicleName,
            previousTransactionRef = entity.lastTransactionRef,
            previousTransactionSummary = entity.lastOperationSummary,
            responsibleStaffId = entity.responsibleStaffId,
            responsibleStaffName = entity.responsibleStaffName,
            isActive = entity.isActive,
            replacedByQrCodeId = entity.replacedByQrCodeId
        )

    // =========================================================================
    // 2. WRONG CYLINDER DETECTION – AUTOMATIC BLOCK + ADMIN ALERT
    // =========================================================================

    suspend fun validateCylinderForOperation(
        rawQrInput: String,
        spec: AntiTheftExpectedSpec,
        actor: UserAccountEntity,
        actorVehicleId: Long?,
        actorVehicleName: String,
        businessDate: String
    ): AntiTheftValidationResult {
        val qrId = normalizeQr(rawQrInput)
        val expectedSummary = buildExpectedSummary(spec)

        // 0. Empty / blank QR -> unverified operation blocked
        if (qrId.isBlank()) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNVERIFIED_DELIVERY,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = "",
                expectedInfo = expectedSummary,
                scannedInfo = "NO QR SCANNED",
                productId = spec.expectedProductId ?: 0L,
                productName = spec.expectedProductName.orEmpty(),
                brandName = spec.expectedBrand.orEmpty(),
                actor = actor,
                vehicleId = actorVehicleId,
                vehicleName = actorVehicleName,
                locationLabel = actorVehicleName.ifBlank { "Unverified" },
                details = "Blocked ${spec.operationType}: cylinder QR scan is mandatory."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.UNVERIFIED_DELIVERY,
                reason = "Unverified cylinder movement blocked. Scan a registered cylinder QR.",
                expectedSummary = expectedSummary,
                scannedSummary = "NO QR SCANNED",
                alertId = alertId
            )
        }

        // 1. Duplicate in same batch
        if (spec.alreadyScannedQrs.any { normalizeQr(it) == qrId }) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = "DUPLICATE QR IN BATCH ($qrId)",
                productId = spec.expectedProductId ?: 0L,
                productName = spec.expectedProductName.orEmpty(),
                brandName = spec.expectedBrand.orEmpty(),
                actor = actor,
                vehicleId = actorVehicleId,
                vehicleName = actorVehicleName,
                locationLabel = actorVehicleName.ifBlank { "Scanner" },
                details = "Duplicate scan of QR $qrId blocked during ${spec.operationType}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                reason = "Duplicate QR scan detected ($qrId). Transaction blocked.",
                expectedSummary = expectedSummary,
                scannedSummary = "DUPLICATE QR: $qrId",
                alertId = alertId
            )
        }

        // 2. Registry existence check (never auto-create duplicate identity)
        val cylinder = db.qrCylinderDao().getByQrCodeId(qrId)
        if (cylinder == null) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = "UNREGISTERED QR: $qrId",
                productId = spec.expectedProductId ?: 0L,
                productName = spec.expectedProductName.orEmpty(),
                brandName = spec.expectedBrand.orEmpty(),
                actor = actor,
                vehicleId = actorVehicleId,
                vehicleName = actorVehicleName,
                locationLabel = actorVehicleName.ifBlank { "Unknown" },
                details = "Unregistered cylinder QR $qrId rejected during ${spec.operationType}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                reason = "QR $qrId is not registered in C&A GAS cylinder registry.",
                expectedSummary = expectedSummary,
                scannedSummary = "UNREGISTERED QR: $qrId",
                alertId = alertId
            )
        }

        val scannedSummary = buildScannedSummary(cylinder)

        // 3. Active / Retired QR check (blocks reuse of replaced/old QR stickers!)
        if (!cylinder.isActive) {
            val replacedNote = if (cylinder.replacedByQrCodeId.isNotBlank()) {
                "Replaced by ${cylinder.replacedByQrCodeId}"
            } else {
                "Retired / Inactive"
            }
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = "$scannedSummary [$replacedNote]",
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Suspicious scan of retired QR $qrId ($replacedNote) during ${spec.operationType}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                reason = "Retired QR $qrId cannot be used ($replacedNote).",
                expectedSummary = expectedSummary,
                scannedSummary = "$scannedSummary [$replacedNote]",
                alertId = alertId
            )
        }

        // 4. Product mismatch
        if (spec.expectedProductId != null && cylinder.productId != spec.expectedProductId) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = scannedSummary,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Wrong product QR $qrId: expected ${spec.expectedProductName ?: "#${spec.expectedProductId}"} but scanned ${cylinder.productName}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                reason = "Wrong product detected: scanned ${cylinder.productName}, expected ${spec.expectedProductName ?: "Product #${spec.expectedProductId}"}.",
                expectedSummary = expectedSummary,
                scannedSummary = scannedSummary,
                alertId = alertId
            )
        }

        // 5. Brand mismatch
        if (!spec.expectedBrand.isNullOrBlank() &&
            !cylinder.companyName.equals(spec.expectedBrand.trim(), ignoreCase = true)
        ) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = scannedSummary,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Wrong brand QR $qrId: expected ${spec.expectedBrand} but scanned ${cylinder.companyName}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                reason = "Wrong brand detected: scanned ${cylinder.companyName}, expected ${spec.expectedBrand}.",
                expectedSummary = expectedSummary,
                scannedSummary = scannedSummary,
                alertId = alertId
            )
        }

        // 6. Capacity mismatch
        if (!spec.expectedCapacity.isNullOrBlank() &&
            cylinder.cylinderSize.isNotBlank() &&
            !cylinder.cylinderSize.replace(" ", "")
                .equals(spec.expectedCapacity.replace(" ", ""), ignoreCase = true)
        ) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = scannedSummary,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Wrong cylinder capacity QR $qrId: expected ${spec.expectedCapacity} but scanned ${cylinder.cylinderSize}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                reason = "Capacity mismatch: scanned ${cylinder.cylinderSize}, expected ${spec.expectedCapacity}.",
                expectedSummary = expectedSummary,
                scannedSummary = scannedSummary,
                alertId = alertId
            )
        }

        // 7. Full / Empty status mismatch
        if (spec.expectedFillStatus != null && cylinder.fillStatus != spec.expectedFillStatus) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = scannedSummary,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Full/Empty status mismatch for QR $qrId: expected ${spec.expectedFillStatus.label} but cylinder is ${cylinder.fillStatus.label}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                reason = "Status mismatch: expected ${spec.expectedFillStatus.label} cylinder, but scanned ${cylinder.fillStatus.label}.",
                expectedSummary = expectedSummary,
                scannedSummary = scannedSummary,
                alertId = alertId
            )
        }

        // 8. Location mismatch
        if (spec.expectedLocation != null && cylinder.locationType != spec.expectedLocation) {
            val alertType = if (spec.expectedLocation == CylinderLocationType.VEHICLE) {
                AntiTheftAlertType.UNAUTHORIZED_VEHICLE
            } else {
                AntiTheftAlertType.WRONG_CYLINDER_QR
            }
            val alertId = raiseSecurityAlert(
                alertType = alertType,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = scannedSummary,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Location mismatch for QR $qrId: expected ${spec.expectedLocation.label}, currently at ${cylinder.locationDisplayLabel}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = alertType,
                reason = "Cylinder location mismatch: expected ${spec.expectedLocation.label}, currently at ${cylinder.locationDisplayLabel}.",
                expectedSummary = expectedSummary,
                scannedSummary = scannedSummary,
                alertId = alertId
            )
        }

        // 9. Assigned Vehicle Responsibility Lock
        if (spec.expectedVehicleId != null && cylinder.vehicleId != spec.expectedVehicleId) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = expectedSummary,
                scannedInfo = scannedSummary,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: spec.expectedVehicleId,
                vehicleName = actorVehicleName.ifBlank { "Vehicle #${spec.expectedVehicleId}" },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Vehicle lock violation: QR $qrId belongs to ${cylinder.vehicleName.ifBlank { cylinder.locationDisplayLabel }}, attempted on Vehicle #${spec.expectedVehicleId}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                reason = "Cylinder QR $qrId is assigned to ${cylinder.vehicleName.ifBlank { cylinder.locationDisplayLabel }}, NOT this vehicle.",
                expectedSummary = expectedSummary,
                scannedSummary = scannedSummary,
                alertId = alertId
            )
        }

        // 10. Optional Physical Cylinder Serial verification (Section 5)
        if (!spec.expectedPhysicalSerial.isNullOrBlank() &&
            cylinder.physicalSerialNumber.isNotBlank() &&
            !cylinder.physicalSerialNumber.equals(spec.expectedPhysicalSerial.trim(), ignoreCase = true)
        ) {
            val alertId = raiseSecurityAlert(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = "$expectedSummary | Physical Serial: ${spec.expectedPhysicalSerial.trim()}",
                scannedInfo = "$scannedSummary | Linked Physical Serial: ${cylinder.physicalSerialNumber}",
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandName = cylinder.companyName,
                actor = actor,
                vehicleId = actorVehicleId ?: cylinder.vehicleId,
                vehicleName = actorVehicleName.ifBlank { cylinder.vehicleName },
                locationLabel = cylinder.locationDisplayLabel,
                details = "Physical cylinder serial mismatch on QR $qrId: entered ${spec.expectedPhysicalSerial.trim()} vs registered ${cylinder.physicalSerialNumber}."
            )
            return AntiTheftValidationResult.Blocked(
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                reason = "Physical cylinder serial does not match QR sticker $qrId.",
                expectedSummary = "$expectedSummary | Serial: ${spec.expectedPhysicalSerial.trim()}",
                scannedSummary = "$scannedSummary | Serial: ${cylinder.physicalSerialNumber}",
                alertId = alertId
            )
        }

        return AntiTheftValidationResult.Verified(toSnapshot(cylinder), cylinder)
    }

    // =========================================================================
    // 3. VEHICLE RESPONSIBILITY LOCK & 5-STEP VEHICLE-TO-VEHICLE TRANSFER
    // =========================================================================

    suspend fun commitVerifiedVehicleToVehicleTransfer(
        sourceVehicleId: Long,
        sourceVehicleQrInput: String,
        destVehicleId: Long,
        destVehicleQrInput: String,
        cylinderQrInputs: List<String>,
        sourceStaff: UserAccountEntity,
        sourceStaffConfirmed: Boolean,
        receivingStaff: UserAccountEntity,
        receivingStaffConfirmed: Boolean,
        businessDate: String,
        deviceInfo: String = "Android Device"
    ): OperationResult {
        if (sourceStaff.role.isReadOnlyRole || receivingStaff.role.isReadOnlyRole) {
            return OperationResult.ValidationError("Owner and Supervisor accounts are strictly view-only.")
        }
        if (sourceVehicleId == destVehicleId) {
            return OperationResult.ValidationError("Source and destination vehicles must be different.")
        }

        val sourceVehicle = db.vehicleDao().getVehicleById(sourceVehicleId)
            ?: return OperationResult.ValidationError("Source vehicle not found.")
        val destVehicle = db.vehicleDao().getVehicleById(destVehicleId)
            ?: return OperationResult.ValidationError("Destination vehicle not found.")

        // Enforce Staff Vehicle Responsibility Lock
        if (sourceStaff.role == UserRole.STAFF && sourceVehicle.staffUserId != sourceStaff.id) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = cylinderQrInputs.firstOrNull().orEmpty(),
                expectedInfo = "Assigned staff for ${sourceVehicle.name}",
                scannedInfo = "Attempted by ${sourceStaff.displayName}",
                actor = sourceStaff,
                vehicleId = sourceVehicleId,
                vehicleName = sourceVehicle.name,
                locationLabel = sourceVehicle.name,
                details = "Unauthorized vehicle transfer attempt by ${sourceStaff.displayName} from ${sourceVehicle.name}."
            )
            return OperationResult.ValidationError(
                "Unauthorized transfer blocked: ${sourceStaff.displayName} is not assigned to ${sourceVehicle.name}."
            )
        }

        // Step 1: Source Vehicle QR Scan
        if (!matchesVehicleQr(sourceVehicleQrInput, sourceVehicle.id, sourceVehicle.name)) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = sourceVehicleQrInput,
                expectedInfo = "Source Vehicle QR: ${buildVehicleQrToken(sourceVehicle.id)}",
                scannedInfo = "Scanned: ${sourceVehicleQrInput.ifBlank { "NONE" }}",
                actor = sourceStaff,
                vehicleId = sourceVehicle.id,
                vehicleName = sourceVehicle.name,
                locationLabel = sourceVehicle.name,
                details = "Step 1 failed: invalid or missing Source Vehicle QR for ${sourceVehicle.name}."
            )
            return OperationResult.ValidationError(
                "Step 1 required: Scan valid Source Vehicle QR (${buildVehicleQrToken(sourceVehicle.id)})."
            )
        }

        // Step 2: Destination Vehicle QR Scan
        if (!matchesVehicleQr(destVehicleQrInput, destVehicle.id, destVehicle.name)) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = destVehicleQrInput,
                expectedInfo = "Destination Vehicle QR: ${buildVehicleQrToken(destVehicle.id)}",
                scannedInfo = "Scanned: ${destVehicleQrInput.ifBlank { "NONE" }}",
                actor = sourceStaff,
                vehicleId = destVehicle.id,
                vehicleName = destVehicle.name,
                locationLabel = destVehicle.name,
                details = "Step 2 failed: invalid or missing Destination Vehicle QR for ${destVehicle.name}."
            )
            return OperationResult.ValidationError(
                "Step 2 required: Scan valid Destination Vehicle QR (${buildVehicleQrToken(destVehicle.id)})."
            )
        }

        // Step 3: Cylinder QR Scan(s) — no duplicates, every cylinder locked to source vehicle
        val normalizedQrs = cylinderQrInputs.map { normalizeQr(it) }.filter { it.isNotBlank() }
        if (normalizedQrs.isEmpty()) {
            return OperationResult.ValidationError("Step 3 required: Scan at least one cylinder QR.")
        }
        if (normalizedQrs.size != normalizedQrs.toSet().size) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = normalizedQrs.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.joinToString(","),
                expectedInfo = "Unique cylinder QR IDs",
                scannedInfo = normalizedQrs.joinToString(","),
                actor = sourceStaff,
                vehicleId = sourceVehicle.id,
                vehicleName = sourceVehicle.name,
                locationLabel = sourceVehicle.name,
                details = "Duplicate cylinder QR blocked in vehicle-to-vehicle transfer."
            )
            return OperationResult.ValidationError("Duplicate cylinder QR detected in transfer batch.")
        }

        // Step 4 & Step 5: Dual Staff Confirmations
        if (!sourceStaffConfirmed || !receivingStaffConfirmed) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = normalizedQrs.firstOrNull().orEmpty(),
                expectedInfo = "Dual confirmation required (${sourceStaff.displayName} & ${receivingStaff.displayName})",
                scannedInfo = "Source confirmed=$sourceStaffConfirmed, Receiving confirmed=$receivingStaffConfirmed",
                actor = sourceStaff,
                vehicleId = sourceVehicle.id,
                vehicleName = sourceVehicle.name,
                locationLabel = "${sourceVehicle.name} -> ${destVehicle.name}",
                details = "Unconfirmed vehicle-to-vehicle transfer blocked: missing dual staff confirmation."
            )
            return OperationResult.ValidationError(
                "Both Source Staff (${sourceStaff.displayName}) and Receiving Staff (${receivingStaff.displayName}) confirmations are required before committing transfer."
            )
        }

        val validatedCylinders = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normalizedQrs) {
            val check = validateCylinderForOperation(
                rawQrInput = qr,
                spec = AntiTheftExpectedSpec(
                    operationType = "VEHICLE_TO_VEHICLE_TRANSFER",
                    expectedLocation = CylinderLocationType.VEHICLE,
                    expectedVehicleId = sourceVehicle.id,
                    alreadyScannedQrs = seen
                ),
                actor = sourceStaff,
                actorVehicleId = sourceVehicle.id,
                actorVehicleName = sourceVehicle.name,
                businessDate = businessDate
            )
            when (check) {
                is AntiTheftValidationResult.Blocked -> {
                    return OperationResult.ValidationError("${check.headline}\n${check.reason}")
                }
                is AntiTheftValidationResult.Verified -> {
                    validatedCylinders += check.entity
                    seen += qr
                }
            }
        }

        val nowMs = System.currentTimeMillis()
        val handshakeKey = "VTH-${UUID.randomUUID().toString().take(12).uppercase()}"

        return db.withTransaction {
            val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
            val allTx = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

            // Verify sufficient source vehicle stock per product & fill status (prevent negative stock)
            val grouped = validatedCylinders.groupBy { it.productId to it.fillStatus }
            for ((key, list) in grouped) {
                val (productId, status) = key
                val (availFull, availEmpty) = StockCalculator.currentVehicleBalance(
                    sourceVehicle.id, productId, openings, allTx
                )
                if (status == CylinderFillStatus.FULL && availFull < list.size) {
                    return@withTransaction OperationResult.ValidationError(
                        "Insufficient FULL stock on ${sourceVehicle.name} (Available: $availFull, Requested: ${list.size})."
                    )
                }
                if (status == CylinderFillStatus.EMPTY && availEmpty < list.size) {
                    return@withTransaction OperationResult.ValidationError(
                        "Insufficient EMPTY stock on ${sourceVehicle.name} (Available: $availEmpty, Requested: ${list.size})."
                    )
                }
            }

            for ((key, list) in grouped) {
                val (productId, status) = key
                val qty = list.size
                val outType = if (status == CylinderFillStatus.EMPTY) {
                    TransactionType.VEHICLE_TRANSFER_EMPTY_OUT
                } else {
                    TransactionType.VEHICLE_TRANSFER_FULL_OUT
                }
                val inType = if (status == CylinderFillStatus.EMPTY) {
                    TransactionType.VEHICLE_TRANSFER_EMPTY_IN
                } else {
                    TransactionType.VEHICLE_TRANSFER_FULL_IN
                }
                db.transactionDao().insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = nowMs,
                        type = outType,
                        productId = productId,
                        vehicleId = sourceVehicle.id,
                        vehicleName = sourceVehicle.name,
                        staffId = sourceStaff.id,
                        staffName = sourceStaff.displayName,
                        quantity = qty,
                        notes = "5-Step Verified Transfer $handshakeKey -> ${destVehicle.name} [QRs: ${list.joinToString(",") { it.qrCodeId }}]",
                        operatingMode = StockCalculator.LEDGER_MODE_QR
                    )
                )
                db.transactionDao().insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = nowMs + 1,
                        type = inType,
                        productId = productId,
                        vehicleId = destVehicle.id,
                        vehicleName = destVehicle.name,
                        staffId = receivingStaff.id,
                        staffName = receivingStaff.displayName,
                        quantity = qty,
                        notes = "5-Step Verified Transfer $handshakeKey <- ${sourceVehicle.name} [QRs: ${list.joinToString(",") { it.qrCodeId }}]",
                        operatingMode = StockCalculator.LEDGER_MODE_QR
                    )
                )
            }

            // Update ownership & append permanent audit trail for every transferred cylinder
            validatedCylinders.forEach { cyl ->
                val prevLoc = cyl.locationDisplayLabel
                val updated = cyl.copy(
                    locationType = CylinderLocationType.VEHICLE,
                    vehicleId = destVehicle.id,
                    vehicleName = destVehicle.name,
                    responsibleStaffId = receivingStaff.id,
                    responsibleStaffName = receivingStaff.displayName,
                    lastTransactionRef = handshakeKey,
                    lastOperationSummary = "Transferred ${sourceVehicle.name} -> ${destVehicle.name} ($handshakeKey)",
                    updatedAtMs = nowMs
                )
                db.qrCylinderDao().update(updated)

                db.antiTheftDao().appendAuditLog(
                    PermanentCylinderAuditEntity(
                        auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                        transactionRef = handshakeKey,
                        operationType = "VEHICLE_TO_VEHICLE_TRANSFER",
                        qrCodeId = cyl.qrCodeId,
                        physicalSerialNumber = cyl.physicalSerialNumber,
                        productId = cyl.productId,
                        productName = cyl.productName,
                        brandName = cyl.companyName,
                        staffId = sourceStaff.id,
                        staffName = "${sourceStaff.displayName} -> ${receivingStaff.displayName}",
                        previousLocation = prevLoc,
                        newLocation = updated.locationDisplayLabel,
                        previousStatus = cyl.fillStatus.label,
                        newStatus = updated.fillStatus.label,
                        vehicleId = destVehicle.id,
                        vehicleName = destVehicle.name,
                        deviceInfo = deviceInfo,
                        deliveryProofRef = "DUAL_STAFF_CONFIRMED:$handshakeKey",
                        businessDate = businessDate,
                        timestampMs = nowMs
                    )
                )
            }

            db.antiTheftDao().insertTransferHandshake(
                VehicleTransferHandshakeEntity(
                    handshakeKey = handshakeKey,
                    businessDate = businessDate,
                    sourceVehicleId = sourceVehicle.id,
                    sourceVehicleName = sourceVehicle.name,
                    sourceVehicleQrScanned = true,
                    destVehicleId = destVehicle.id,
                    destVehicleName = destVehicle.name,
                    destVehicleQrScanned = true,
                    cylinderQrIdsCsv = validatedCylinders.joinToString(",") { it.qrCodeId },
                    sourceStaffId = sourceStaff.id,
                    sourceStaffName = sourceStaff.displayName,
                    sourceStaffConfirmed = true,
                    receivingStaffId = receivingStaff.id,
                    receivingStaffName = receivingStaff.displayName,
                    receivingStaffConfirmed = true,
                    status = HandshakeTransferStatus.COMMITTED,
                    linkedTransactionRef = handshakeKey,
                    timestampMs = nowMs
                )
            )

            OperationResult.Success(
                "5-Step Verified Transfer committed ($handshakeKey): ${validatedCylinders.size} cylinder(s) moved from ${sourceVehicle.name} to ${destVehicle.name}."
            )
        }
    }

    // =========================================================================
    // 4. MANDATORY DELIVERY QR VERIFICATION (WITH OPTIONAL OTP / RECEIVER ACK)
    // =========================================================================

    suspend fun executeVerifiedCustomerDelivery(
        actor: UserAccountEntity,
        vehicleId: Long,
        customerName: String,
        customerPhone: String = "",
        rawQrInput: String,
        expectedProductId: Long? = null,
        expectedBrand: String? = null,
        expectedCapacity: String? = null,
        expectedPhysicalSerial: String? = null,
        receiverOtpOrAck: String = "",
        createPendingEmptyReturn: Boolean = true,
        businessDate: String,
        deviceInfo: String = "Android Device"
    ): OperationResult {
        if (actor.role.isReadOnlyRole) {
            return OperationResult.ValidationError("Owner and Supervisor accounts are view-only and cannot record deliveries.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Select or enter a Customer before scanning delivery QR.")
        }
        val vehicle = db.vehicleDao().getVehicleById(vehicleId)
            ?: return OperationResult.ValidationError("Assigned vehicle not found.")

        // Enforce Staff vehicle lock
        if (actor.role == UserRole.STAFF && vehicle.staffUserId != actor.id) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = normalizeQr(rawQrInput),
                expectedInfo = "Vehicle assigned to ${actor.displayName}",
                scannedInfo = "Attempted delivery from ${vehicle.name}",
                actor = actor,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                locationLabel = vehicle.name,
                details = "Staff ${actor.displayName} attempted delivery from unauthorized vehicle ${vehicle.name}."
            )
            return OperationResult.ValidationError(
                "Unauthorized vehicle access: ${actor.displayName} cannot deliver from ${vehicle.name}."
            )
        }

        val expectedProductName = expectedProductId?.let { db.productDao().getProductById(it)?.name }
        val validation = validateCylinderForOperation(
            rawQrInput = rawQrInput,
            spec = AntiTheftExpectedSpec(
                operationType = "CUSTOMER_DELIVERY",
                expectedProductId = expectedProductId,
                expectedProductName = expectedProductName,
                expectedBrand = expectedBrand,
                expectedCapacity = expectedCapacity,
                expectedFillStatus = CylinderFillStatus.FULL,
                expectedLocation = CylinderLocationType.VEHICLE,
                expectedVehicleId = vehicle.id,
                expectedPhysicalSerial = expectedPhysicalSerial
            ),
            actor = actor,
            actorVehicleId = vehicle.id,
            actorVehicleName = vehicle.name,
            businessDate = businessDate
        )
        if (validation is AntiTheftValidationResult.Blocked) {
            return OperationResult.ValidationError("${validation.headline}\n${validation.reason}")
        }

        val cyl = (validation as AntiTheftValidationResult.Verified).entity
        val nowMs = System.currentTimeMillis()
        val txRef = "DEL-${UUID.randomUUID().toString().take(12).uppercase()}"
        val proofRef = if (receiverOtpOrAck.isNotBlank()) {
            "QR+RECEIVER_ACK:${receiverOtpOrAck.trim()}"
        } else {
            "QR_VERIFIED:$txRef"
        }

        return db.withTransaction {
            val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
            val allTx = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
            val (availFull, _) = StockCalculator.currentVehicleBalance(vehicle.id, cyl.productId, openings, allTx)
            if (availFull < 1) {
                return@withTransaction OperationResult.ValidationError(
                    "Insufficient FULL vehicle stock on ${vehicle.name} for ${cyl.productName} (Available: $availFull)."
                )
            }

            val txId = db.transactionDao().insert(
                StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs,
                    type = TransactionType.VEHICLE_CUSTOMER_SALE,
                    productId = cyl.productId,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = 1,
                    purchaseCompanyName = cyl.companyName,
                    customerName = cleanCustomer,
                    notes = "Verified QR Delivery $txRef | QR: ${cyl.qrCodeId} | Proof: $proofRef",
                    operatingMode = StockCalculator.LEDGER_MODE_QR
                )
            )

            val prevLocation = cyl.locationDisplayLabel
            val updatedCyl = cyl.copy(
                locationType = if (createPendingEmptyReturn) CylinderLocationType.PENDING_EMPTY_RETURN else CylinderLocationType.CUSTOMER,
                vehicleId = null,
                vehicleName = "",
                customerName = cleanCustomer,
                isPendingEmptyReturn = createPendingEmptyReturn,
                responsibleStaffId = actor.id,
                responsibleStaffName = actor.displayName,
                lastTransactionRef = txRef,
                lastOperationSummary = "Delivered FULL to $cleanCustomer ($txRef)",
                updatedAtMs = nowMs
            )
            db.qrCylinderDao().update(updatedCyl)

            if (createPendingEmptyReturn) {
                db.qrSmartDao().insertCustomerEmptyPending(
                    CustomerEmptyPendingRecordEntity(
                        recordKey = "PEND-$txRef",
                        exchangeBatchCode = txRef,
                        customerName = cleanCustomer,
                        customerPhone = customerPhone.trim(),
                        productId = cyl.productId,
                        productName = cyl.productName,
                        categoryName = cyl.gasCategory.displayName,
                        brandCompany = cyl.companyName.ifBlank { "C&A GAS" },
                        cylinderSize = cyl.cylinderSize,
                        fullDeliveredQty = 1,
                        emptyReceivedQty = 0,
                        emptyPendingQty = 1,
                        deliveredQrIdsCsv = cyl.qrCodeId,
                        returnedQrIdsCsv = "",
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        businessDate = businessDate,
                        status = "OPEN",
                        notes = "Verified Delivery $txRef | Proof: $proofRef",
                        createdAtMs = nowMs,
                        updatedAtMs = nowMs
                    )
                )
            }

            db.qrScanLogDao().insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "AT-DEL-$txRef",
                    qrCodeId = cyl.qrCodeId,
                    operationCode = "ANTI_THEFT_CUSTOMER_DELIVERY",
                    operationTitle = "Verified QR Customer Delivery",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = nowMs,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    beforeStatus = "FULL @ $prevLocation",
                    afterStatus = "FULL @ ${updatedCyl.locationDisplayLabel}",
                    stockMovementSummary = "Vehicle ${vehicle.name} Full -1 | Customer $cleanCustomer Pending Empty +${if (createPendingEmptyReturn) 1 else 0}",
                    linkedTransactionId = txId,
                    counterpartyName = cleanCustomer,
                    notes = proofRef
                )
            )

            db.antiTheftDao().appendAuditLog(
                PermanentCylinderAuditEntity(
                    auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                    transactionRef = txRef,
                    operationType = "VERIFIED_CUSTOMER_DELIVERY",
                    qrCodeId = cyl.qrCodeId,
                    physicalSerialNumber = cyl.physicalSerialNumber,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    brandName = cyl.companyName,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    previousLocation = prevLocation,
                    newLocation = updatedCyl.locationDisplayLabel,
                    previousStatus = cyl.fillStatus.label,
                    newStatus = updatedCyl.fillStatus.label,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    customerName = cleanCustomer,
                    deviceInfo = deviceInfo,
                    deliveryProofRef = proofRef,
                    businessDate = businessDate,
                    timestampMs = nowMs
                )
            )

            OperationResult.Success(
                "Verified delivery recorded ($txRef): ${cyl.qrCodeId} (${cyl.productName} • ${cyl.companyName}) delivered to $cleanCustomer."
            )
        }
    }

    // =========================================================================
    // 7. EMPTY CYLINDER RETURN SECURITY (PRESERVES BOTH QRs ON DIFFERING RETURN)
    // =========================================================================

    suspend fun executeVerifiedEmptyCylinderReturn(
        actor: UserAccountEntity,
        vehicleId: Long,
        customerName: String,
        rawReturnedQrInput: String,
        expectedProductId: Long? = null,
        expectedBrand: String? = null,
        pendingRecordId: Long? = null,
        businessDate: String,
        deviceInfo: String = "Android Device"
    ): OperationResult {
        if (actor.role.isReadOnlyRole) {
            return OperationResult.ValidationError("Owner and Supervisor accounts are view-only.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Customer name is required for Empty Cylinder Return.")
        }
        val vehicle = db.vehicleDao().getVehicleById(vehicleId)
            ?: return OperationResult.ValidationError("Vehicle not found.")
        if (actor.role == UserRole.STAFF && vehicle.staffUserId != actor.id) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = normalizeQr(rawReturnedQrInput),
                expectedInfo = "Vehicle assigned to ${actor.displayName}",
                scannedInfo = "Attempted return to ${vehicle.name}",
                actor = actor,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                locationLabel = vehicle.name,
                details = "Unauthorized vehicle empty return by ${actor.displayName} into ${vehicle.name}."
            )
            return OperationResult.ValidationError("Unauthorized vehicle: ${actor.displayName} cannot return empty cylinders to ${vehicle.name}.")
        }

        val expectedProductName = expectedProductId?.let { db.productDao().getProductById(it)?.name }
        val validation = validateCylinderForOperation(
            rawQrInput = rawReturnedQrInput,
            spec = AntiTheftExpectedSpec(
                operationType = "CUSTOMER_EMPTY_RETURN",
                expectedProductId = expectedProductId,
                expectedProductName = expectedProductName,
                expectedBrand = expectedBrand,
                expectedFillStatus = CylinderFillStatus.EMPTY
            ),
            actor = actor,
            actorVehicleId = vehicle.id,
            actorVehicleName = vehicle.name,
            businessDate = businessDate
        )
        if (validation is AntiTheftValidationResult.Blocked) {
            return OperationResult.ValidationError("${validation.headline}\n${validation.reason}")
        }

        val cyl = (validation as AntiTheftValidationResult.Verified).entity
        if (cyl.locationType == CylinderLocationType.VEHICLE || cyl.locationType == CylinderLocationType.MAIN_STORE) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = cyl.qrCodeId,
                expectedInfo = "Customer / Pending Empty Return cylinder",
                scannedInfo = buildScannedSummary(cyl),
                productId = cyl.productId,
                productName = cyl.productName,
                brandName = cyl.companyName,
                actor = actor,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                locationLabel = cyl.locationDisplayLabel,
                details = "Empty return rejected: QR ${cyl.qrCodeId} is already in ${cyl.locationDisplayLabel}."
            )
            return OperationResult.ValidationError(
                "Duplicate / invalid empty return: QR ${cyl.qrCodeId} is already located at ${cyl.locationDisplayLabel}."
            )
        }

        val nowMs = System.currentTimeMillis()
        val txRef = "EMR-${UUID.randomUUID().toString().take(12).uppercase()}"

        return db.withTransaction {
            val openPending = if (pendingRecordId != null) {
                db.qrSmartDao().getAllCustomerEmptyPendingOnce().firstOrNull { it.id == pendingRecordId }
            } else {
                db.qrSmartDao().getAllCustomerEmptyPendingOnce()
                    .firstOrNull {
                        it.status != "CLEARED" &&
                            it.emptyPendingQty > 0 &&
                            it.customerName.equals(cleanCustomer, ignoreCase = true) &&
                            it.productId == cyl.productId
                    }
            }

            val deliveredQrs = openPending?.deliveredQrIdsCsv
                ?.split(",")
                ?.map { normalizeQr(it) }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val isDifferentRegisteredCylinder = deliveredQrs.isNotEmpty() && cyl.qrCodeId !in deliveredQrs

            val txNote = if (isDifferentRegisteredCylinder) {
                "Verified Empty Return $txRef (Cross-QR Exchange: Delivered=[${deliveredQrs.joinToString(",")}], Returned=${cyl.qrCodeId})"
            } else {
                "Verified Empty Return $txRef | Returned QR: ${cyl.qrCodeId}"
            }

            val txId = db.transactionDao().insert(
                StockTransactionEntity(
                    businessDate = businessDate,
                    timestamp = nowMs,
                    type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                    productId = cyl.productId,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    quantity = 1,
                    purchaseCompanyName = cyl.companyName,
                    customerName = cleanCustomer,
                    notes = txNote,
                    operatingMode = StockCalculator.LEDGER_MODE_QR
                )
            )

            val prevLocation = cyl.locationDisplayLabel
            val updatedCyl = cyl.copy(
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                customerName = "",
                isPendingEmptyReturn = false,
                responsibleStaffId = actor.id,
                responsibleStaffName = actor.displayName,
                lastTransactionRef = txRef,
                lastOperationSummary = if (isDifferentRegisteredCylinder) {
                    "Returned EMPTY from $cleanCustomer (exchanged for ${deliveredQrs.joinToString(",")})"
                } else {
                    "Returned EMPTY from $cleanCustomer ($txRef)"
                },
                updatedAtMs = nowMs
            )
            db.qrCylinderDao().update(updatedCyl)

            if (openPending != null) {
                val updatedReturnedList = (
                    openPending.returnedQrIdsCsv.split(",").filter { it.isNotBlank() } + cyl.qrCodeId
                    ).distinct()
                val newReceived = (openPending.emptyReceivedQty + 1).coerceAtMost(openPending.fullDeliveredQty)
                val newPending = (openPending.fullDeliveredQty - newReceived).coerceAtLeast(0)
                val newStatus = when {
                    newPending == 0 -> "CLEARED"
                    newReceived > 0 -> "PARTIAL"
                    else -> "OPEN"
                }
                val exchangeNote = if (isDifferentRegisteredCylinder) {
                    "${openPending.notes} | Cross-QR Return: Delivered=${openPending.deliveredQrIdsCsv} / Returned=${cyl.qrCodeId}".trim()
                } else {
                    openPending.notes
                }
                db.qrSmartDao().updateCustomerEmptyPending(
                    openPending.copy(
                        emptyReceivedQty = newReceived,
                        emptyPendingQty = newPending,
                        returnedQrIdsCsv = updatedReturnedList.joinToString(","),
                        status = newStatus,
                        notes = exchangeNote,
                        updatedAtMs = nowMs
                    )
                )
            }

            db.antiTheftDao().appendAuditLog(
                PermanentCylinderAuditEntity(
                    auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                    transactionRef = txRef,
                    operationType = if (isDifferentRegisteredCylinder) "VERIFIED_EMPTY_RETURN_CROSS_QR" else "VERIFIED_EMPTY_RETURN",
                    qrCodeId = cyl.qrCodeId,
                    physicalSerialNumber = cyl.physicalSerialNumber,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    brandName = cyl.companyName,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    previousLocation = prevLocation,
                    newLocation = updatedCyl.locationDisplayLabel,
                    previousStatus = cyl.fillStatus.label,
                    newStatus = CylinderFillStatus.EMPTY.label,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    customerName = cleanCustomer,
                    deviceInfo = deviceInfo,
                    deliveryProofRef = if (isDifferentRegisteredCylinder) {
                        "EXCHANGED_PAIR:DELIVERED=${deliveredQrs.joinToString(",")}|RETURNED=${cyl.qrCodeId}"
                    } else {
                        "EXACT_RETURN:${cyl.qrCodeId}"
                    },
                    businessDate = businessDate,
                    timestampMs = nowMs
                )
            )

            db.qrScanLogDao().insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "AT-EMR-$txRef",
                    qrCodeId = cyl.qrCodeId,
                    operationCode = "ANTI_THEFT_EMPTY_RETURN",
                    operationTitle = "Verified Empty Cylinder Return",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = nowMs,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    beforeStatus = "EMPTY @ $prevLocation",
                    afterStatus = "EMPTY @ ${updatedCyl.locationDisplayLabel}",
                    stockMovementSummary = txNote,
                    linkedTransactionId = txId,
                    counterpartyName = cleanCustomer,
                    notes = txNote
                )
            )

            val suffix = if (isDifferentRegisteredCylinder) {
                " Different registered cylinder recorded with BOTH QRs preserved (Delivered: ${deliveredQrs.joinToString(",")}, Returned: ${cyl.qrCodeId})."
            } else {
                ""
            }
            OperationResult.Success(
                "Empty cylinder ${cyl.qrCodeId} verified and returned to ${vehicle.name}.$suffix"
            )
        }
    }

    suspend fun detectOverdueEmptyReturns(
        overdueDaysThreshold: Int = 7,
        businessDate: String,
        actor: UserAccountEntity
    ): Int {
        val cutoffMs = System.currentTimeMillis() - (overdueDaysThreshold.coerceAtLeast(1) * 86_400_000L)
        val openRecords = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
            .filter { it.status != "CLEARED" && it.emptyPendingQty > 0 && it.createdAtMs <= cutoffMs }
        val existingAlertQrs = db.antiTheftDao().getAllAlertsOnce()
            .filter { it.alertType == AntiTheftAlertType.OVERDUE_EMPTY_RETURN && !it.isResolved }
            .map { it.qrCodeId }
            .toSet()

        var created = 0
        for (rec in openRecords) {
            val qrTag = rec.deliveredQrIdsCsv.ifBlank { rec.recordKey }
            if (qrTag in existingAlertQrs) continue
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.OVERDUE_EMPTY_RETURN,
                severity = "MEDIUM",
                businessDate = businessDate,
                qrCodeId = qrTag,
                expectedInfo = "Empty return within $overdueDaysThreshold days",
                scannedInfo = "Pending Qty: ${rec.emptyPendingQty} with ${rec.customerName}",
                productId = rec.productId,
                productName = rec.productName,
                brandName = rec.brandCompany,
                actor = actor,
                vehicleId = rec.vehicleId,
                vehicleName = rec.vehicleName,
                locationLabel = "Customer: ${rec.customerName}",
                details = "Overdue empty return (${rec.emptyPendingQty}x ${rec.productName}) pending with ${rec.customerName} since ${rec.businessDate}."
            )
            created++
        }
        return created
    }

    // =========================================================================
    // 5. PHYSICAL CYLINDER IDENTITY PROTECTION & ADMIN-ONLY QR REPLACEMENT
    // =========================================================================

    suspend fun linkPhysicalSerialNumber(
        actor: UserAccountEntity,
        rawQrInput: String,
        physicalSerial: String,
        businessDate: String
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_QR_REPLACEMENT,
                severity = "HIGH",
                businessDate = businessDate,
                qrCodeId = normalizeQr(rawQrInput),
                expectedInfo = "Admin authorization required",
                scannedInfo = "Attempted by ${actor.displayName} (${actor.role})",
                actor = actor,
                vehicleId = null,
                vehicleName = "",
                locationLabel = "Identity Registry",
                details = "Non-admin ${actor.displayName} attempted to modify physical cylinder serial for QR $rawQrInput."
            )
            return OperationResult.ValidationError("Only Admin can link or modify permanent physical cylinder serial numbers.")
        }
        val qrId = normalizeQr(rawQrInput)
        val cleanSerial = physicalSerial.trim().uppercase()
        if (qrId.isBlank() || cleanSerial.isBlank()) {
            return OperationResult.ValidationError("Both Cylinder QR and Physical Serial Number are required.")
        }
        val cyl = db.qrCylinderDao().getByQrCodeId(qrId)
            ?: return OperationResult.ValidationError("Cylinder QR $qrId not found in registry.")

        // Ensure no OTHER active cylinder already claims this physical serial
        val conflicting = db.qrCylinderDao().getByPhysicalSerialOnce(cleanSerial)
            .firstOrNull { it.isActive && !it.qrCodeId.equals(qrId, ignoreCase = true) }
        if (conflicting != null) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = qrId,
                expectedInfo = "Unique physical serial $cleanSerial",
                scannedInfo = "Already linked to active QR ${conflicting.qrCodeId}",
                productId = cyl.productId,
                productName = cyl.productName,
                brandName = cyl.companyName,
                actor = actor,
                vehicleId = cyl.vehicleId,
                vehicleName = cyl.vehicleName,
                locationLabel = cyl.locationDisplayLabel,
                details = "Duplicate physical serial $cleanSerial blocked: already bound to active QR ${conflicting.qrCodeId}."
            )
            return OperationResult.ValidationError(
                "Duplicate physical serial blocked: $cleanSerial is already linked to active QR ${conflicting.qrCodeId}."
            )
        }

        val nowMs = System.currentTimeMillis()
        db.withTransaction {
            db.qrCylinderDao().update(
                cyl.copy(
                    physicalSerialNumber = cleanSerial,
                    updatedAtMs = nowMs
                )
            )
            db.antiTheftDao().appendAuditLog(
                PermanentCylinderAuditEntity(
                    auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                    transactionRef = "PHYS-$qrId",
                    operationType = "LINK_PHYSICAL_SERIAL",
                    qrCodeId = qrId,
                    physicalSerialNumber = cleanSerial,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    brandName = cyl.companyName,
                    adminId = actor.id,
                    adminName = actor.displayName,
                    previousLocation = cyl.locationDisplayLabel,
                    newLocation = cyl.locationDisplayLabel,
                    previousStatus = cyl.fillStatus.label,
                    newStatus = cyl.fillStatus.label,
                    vehicleId = cyl.vehicleId,
                    vehicleName = cyl.vehicleName,
                    businessDate = businessDate,
                    timestampMs = nowMs
                )
            )
        }
        return OperationResult.Success("Physical serial $cleanSerial permanently linked to QR $qrId.")
    }

    suspend fun requestOrApproveQrReplacement(
        actor: UserAccountEntity,
        oldQrInput: String,
        newQrInput: String,
        reason: String,
        businessDate: String,
        directExecuteRequested: Boolean = false
    ): OperationResult {
        val oldQr = normalizeQr(oldQrInput)
        val newQr = normalizeQr(newQrInput)
        if (oldQr.isBlank() || newQr.isBlank() || oldQr == newQr) {
            return OperationResult.ValidationError("Provide distinct Old QR and New QR serial numbers.")
        }
        if (actor.role.isReadOnlyRole) {
            return OperationResult.ValidationError("Owner and Supervisor accounts are view-only.")
        }

        val oldCyl = db.qrCylinderDao().getByQrCodeId(oldQr)
            ?: return OperationResult.ValidationError("Original cylinder QR $oldQr not found.")
        if (!oldCyl.isActive) {
            return OperationResult.ValidationError("QR $oldQr is already retired (replaced by ${oldCyl.replacedByQrCodeId}).")
        }
        if (db.qrCylinderDao().getByQrCodeId(newQr) != null) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = newQr,
                expectedInfo = "Unused replacement QR sticker",
                scannedInfo = "QR $newQr already exists in registry",
                productId = oldCyl.productId,
                productName = oldCyl.productName,
                brandName = oldCyl.companyName,
                actor = actor,
                vehicleId = oldCyl.vehicleId,
                vehicleName = oldCyl.vehicleName,
                locationLabel = oldCyl.locationDisplayLabel,
                details = "Suspicious QR replacement blocked: target QR $newQr is already registered."
            )
            return OperationResult.ValidationError("Replacement QR $newQr already exists in the registry.")
        }

        val nowMs = System.currentTimeMillis()
        val replacementCode = "QRR-${UUID.randomUUID().toString().take(10).uppercase()}"

        // Staff CANNOT execute direct QR replacement — block bypass & raise Admin alert, or queue approval request
        if (actor.role != UserRole.ADMIN) {
            if (directExecuteRequested) {
                raiseSecurityAlert(
                    alertType = AntiTheftAlertType.UNAUTHORIZED_QR_REPLACEMENT,
                    severity = "CRITICAL",
                    businessDate = businessDate,
                    qrCodeId = oldQr,
                    expectedInfo = "Admin approval required for QR replacement",
                    scannedInfo = "Staff ${actor.displayName} attempted direct replacement $oldQr -> $newQr",
                    productId = oldCyl.productId,
                    productName = oldCyl.productName,
                    brandName = oldCyl.companyName,
                    actor = actor,
                    vehicleId = oldCyl.vehicleId,
                    vehicleName = oldCyl.vehicleName,
                    locationLabel = oldCyl.locationDisplayLabel,
                    details = "Unauthorized QR replacement attempt by ${actor.displayName}: $oldQr -> $newQr."
                )
                return OperationResult.ValidationError(
                    "Unauthorized QR replacement blocked. Admin approval is mandatory to replace any QR sticker."
                )
            }
            db.qrSmartDao().insertReplacement(
                QrReplacementHistoryEntity(
                    replacementCode = replacementCode,
                    cylinderIdentityId = oldCyl.effectiveCylinderId,
                    oldQrCodeId = oldQr,
                    newQrCodeId = newQr,
                    productId = oldCyl.productId,
                    productName = oldCyl.productName,
                    categoryName = oldCyl.gasCategory.displayName,
                    brandCompany = oldCyl.companyName,
                    cylinderSize = oldCyl.cylinderSize,
                    fillStatus = oldCyl.fillStatus.label,
                    locationType = oldCyl.locationType.name,
                    locationLabel = oldCyl.locationDisplayLabel,
                    oldQrReadable = true,
                    requiresAdminVerification = true,
                    status = "PENDING_ADMIN_VERIFICATION",
                    staffId = actor.id,
                    staffName = actor.displayName,
                    reason = reason.ifBlank { "Damaged QR sticker — awaiting Admin approval" },
                    timestampMs = nowMs
                )
            )
            return OperationResult.Success(
                "QR replacement request $replacementCode submitted for Admin approval ($oldQr -> $newQr). Active QR unchanged until approved."
            )
        }

        // Admin-authorized atomic QR replacement: retire old QR (keep in history), activate single new QR, ZERO stock change
        return db.withTransaction {
            db.qrCylinderDao().update(
                oldCyl.copy(
                    isActive = false,
                    replacedByQrCodeId = newQr,
                    lastTransactionRef = replacementCode,
                    lastOperationSummary = "Retired & replaced by $newQr (Admin: ${actor.displayName})",
                    updatedAtMs = nowMs
                )
            )
            db.qrCylinderDao().insert(
                oldCyl.copy(
                    qrCodeId = newQr,
                    cylinderIdentityId = oldCyl.effectiveCylinderId,
                    isActive = true,
                    replacedByQrCodeId = "",
                    lastTransactionRef = replacementCode,
                    lastOperationSummary = "Activated as Admin-approved replacement for $oldQr",
                    updatedAtMs = nowMs
                )
            )
            db.qrSmartDao().insertReplacement(
                QrReplacementHistoryEntity(
                    replacementCode = replacementCode,
                    cylinderIdentityId = oldCyl.effectiveCylinderId,
                    oldQrCodeId = oldQr,
                    newQrCodeId = newQr,
                    productId = oldCyl.productId,
                    productName = oldCyl.productName,
                    categoryName = oldCyl.gasCategory.displayName,
                    brandCompany = oldCyl.companyName,
                    cylinderSize = oldCyl.cylinderSize,
                    fillStatus = oldCyl.fillStatus.label,
                    locationType = oldCyl.locationType.name,
                    locationLabel = oldCyl.locationDisplayLabel,
                    oldQrReadable = true,
                    requiresAdminVerification = false,
                    status = "COMPLETED",
                    staffId = actor.id,
                    staffName = actor.displayName,
                    verifiedByAdminName = actor.displayName,
                    verifiedAtMs = nowMs,
                    reason = reason.ifBlank { "Admin-approved QR sticker replacement" },
                    timestampMs = nowMs
                )
            )
            db.antiTheftDao().appendAuditLog(
                PermanentCylinderAuditEntity(
                    auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                    transactionRef = replacementCode,
                    operationType = "ADMIN_QR_REPLACEMENT",
                    qrCodeId = newQr,
                    physicalSerialNumber = oldCyl.physicalSerialNumber,
                    productId = oldCyl.productId,
                    productName = oldCyl.productName,
                    brandName = oldCyl.companyName,
                    adminId = actor.id,
                    adminName = actor.displayName,
                    previousLocation = oldCyl.locationDisplayLabel,
                    newLocation = oldCyl.locationDisplayLabel,
                    previousStatus = "OLD_QR:$oldQr (${oldCyl.fillStatus.label})",
                    newStatus = "ACTIVE_QR:$newQr (${oldCyl.fillStatus.label})",
                    vehicleId = oldCyl.vehicleId,
                    vehicleName = oldCyl.vehicleName,
                    businessDate = businessDate,
                    timestampMs = nowMs
                )
            )
            OperationResult.Success(
                "QR replacement approved ($replacementCode): $oldQr retired in history, $newQr is now the single active QR."
            )
        }
    }

    // =========================================================================
    // 6 & 10. DAILY VEHICLE CLOSING SECURITY CHECK & MISSING CYLINDER DETECTION
    // =========================================================================

    suspend fun runDailyVehicleClosingCheck(
        actor: UserAccountEntity,
        vehicleId: Long,
        scannedFullQrInputs: List<String>,
        scannedEmptyQrInputs: List<String>,
        businessDate: String
    ): VehicleClosingCheckResult {
        val vehicle = db.vehicleDao().getVehicleById(vehicleId)
            ?: throw IllegalArgumentException("Vehicle #$vehicleId not found.")

        val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val allTx = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val products = db.productDao().getAllProductsOnce()

        val vehicleRows = StockCalculator.calculateVehicleRowsForDate(
            date = businessDate,
            vehicle = vehicle,
            products = products,
            openings = openings,
            transactions = allTx
        )

        val dayVehicleTx = allTx.filter { it.vehicleId == vehicle.id && it.businessDate == businessDate }
        val openingFull = vehicleRows.sumOf { it.oldFull }
        val openingEmpty = vehicleRows.sumOf { it.oldEmpty }
        val fullReceived = vehicleRows.sumOf { it.fullReceived }
        val fullDelivered = vehicleRows.sumOf { it.customerSales }
        val emptyCollected = vehicleRows.sumOf { it.customerEmptyReceived }
        val transferNetFull = dayVehicleTx.sumOf { tx ->
            when (tx.type) {
                TransactionType.VEHICLE_TRANSFER_FULL_IN -> tx.quantity
                TransactionType.VEHICLE_TRANSFER_FULL_OUT -> -tx.quantity
                else -> 0
            }
        }
        val transferNetEmpty = dayVehicleTx.sumOf { tx ->
            when (tx.type) {
                TransactionType.VEHICLE_TRANSFER_EMPTY_IN -> tx.quantity
                TransactionType.VEHICLE_TRANSFER_EMPTY_OUT -> -tx.quantity
                else -> 0
            }
        }
        val damagedQty = vehicleRows.sumOf { it.damagedBalance }
        val expectedFull = vehicleRows.sumOf { it.fullBalance }
        val expectedEmpty = vehicleRows.sumOf { it.emptyBalance }

        val scannedFull = scannedFullQrInputs.map { normalizeQr(it) }.filter { it.isNotBlank() }.distinct()
        val scannedEmpty = scannedEmptyQrInputs.map { normalizeQr(it) }.filter { it.isNotBlank() }.distinct()
        val allScannedSet = (scannedFull + scannedEmpty).toSet()

        // Cross-check physically registered active cylinders currently assigned to this vehicle
        val registeredOnVehicle = db.qrCylinderDao().getActiveByVehicleOnce(vehicle.id)
        val registeredQrMap = registeredOnVehicle.associateBy { normalizeQr(it.qrCodeId) }

        val missingCylinders = registeredOnVehicle.filter { normalizeQr(it.qrCodeId) !in allScannedSet }
        val missingQrIds = missingCylinders.map { it.qrCodeId }
        val unexpectedQrIds = allScannedSet.filter { it !in registeredQrMap.keys }

        val fullDiff = scannedFull.size - expectedFull
        val emptyDiff = scannedEmpty.size - expectedEmpty
        val hasMismatch = fullDiff != 0 || emptyDiff != 0 || missingQrIds.isNotEmpty() || unexpectedQrIds.isNotEmpty()

        val missingDetails = missingCylinders.map { c ->
            "${c.qrCodeId} | ${c.productName} (${c.companyName}) | ${c.fillStatus.label} | Last: ${c.lastOperationSummary}"
        }

        val status = if (hasMismatch) {
            VehicleClosingStatus.PENDING_ADMIN_VERIFICATION
        } else {
            VehicleClosingStatus.VERIFIED_MATCH
        }

        // Neutral, non-accusatory investigation note (Section 6 compliance!)
        val investigationNote = if (hasMismatch) {
            "Investigation pending verification — physical count differs from expected balance (Full diff: $fullDiff, Empty diff: $emptyDiff, Missing QRs: ${missingQrIds.size}). Requires Admin review."
        } else {
            "Physical stock verified matching system closing balance."
        }

        val nowMs = System.currentTimeMillis()
        val closingKey = "VCL-${vehicle.id}-${businessDate}-${UUID.randomUUID().toString().take(6).uppercase()}"

        val entity = VehicleClosingVerificationEntity(
            closingKey = closingKey,
            businessDate = businessDate,
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            staffId = actor.id,
            staffName = actor.displayName,
            openingFullQty = openingFull,
            openingEmptyQty = openingEmpty,
            fullReceivedQty = fullReceived,
            fullDeliveredQty = fullDelivered,
            emptyCollectedQty = emptyCollected,
            authorizedTransferNetFull = transferNetFull,
            authorizedTransferNetEmpty = transferNetEmpty,
            damagedQty = damagedQty,
            expectedFullQty = expectedFull,
            expectedEmptyQty = expectedEmpty,
            physicalScannedFullQty = scannedFull.size,
            physicalScannedEmptyQty = scannedEmpty.size,
            fullDifference = fullDiff,
            emptyDifference = emptyDiff,
            scannedFullQrCsv = scannedFull.joinToString(","),
            scannedEmptyQrCsv = scannedEmpty.joinToString(","),
            missingQrIdsCsv = missingQrIds.joinToString(","),
            unexpectedQrIdsCsv = unexpectedQrIds.joinToString(","),
            status = status,
            investigationNote = investigationNote,
            timestampMs = nowMs
        )

        val savedId = db.antiTheftDao().insertClosingVerification(entity)
        val persisted = entity.copy(id = savedId)

        if (hasMismatch) {
            val firstMissing = missingCylinders.firstOrNull()
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.STOCK_MISMATCH,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = missingQrIds.joinToString(",").ifBlank { "DIFF:$closingKey" },
                expectedInfo = "Expected Closing: Full=$expectedFull, Empty=$expectedEmpty",
                scannedInfo = "Scanned Physical: Full=${scannedFull.size}, Empty=${scannedEmpty.size} | Missing QRs: ${missingQrIds.joinToString(",").ifBlank { "None identified" }}",
                productId = firstMissing?.productId ?: 0L,
                productName = firstMissing?.productName.orEmpty(),
                brandName = firstMissing?.companyName.orEmpty(),
                actor = actor,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                locationLabel = vehicle.name,
                details = "CYLINDER STOCK MISMATCH — ADMIN VERIFICATION REQUIRED on ${vehicle.name} ($businessDate). Full diff=$fullDiff, Empty diff=$emptyDiff. Investigation pending verification."
            )
        }

        return VehicleClosingCheckResult(
            record = persisted,
            isMatched = !hasMismatch,
            headline = if (hasMismatch) AntiTheftValidationResult.STOCK_MISMATCH_HEADLINE else "VEHICLE CLOSING VERIFIED",
            missingQrIds = missingQrIds,
            unexpectedQrIds = unexpectedQrIds,
            missingCylinderDetails = missingDetails
        )
    }

    suspend fun resolveClosingVerificationByAdmin(
        actor: UserAccountEntity,
        closingId: Long,
        adminNote: String,
        businessDate: String
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = "CLOSING-$closingId",
                expectedInfo = "Admin authorization required",
                scannedInfo = "Attempted by ${actor.displayName} (${actor.role})",
                actor = actor,
                vehicleId = null,
                vehicleName = "",
                locationLabel = "Vehicle Closing Audit",
                details = "Blocked ${actor.displayName} (${actor.role}) from altering/clearing Vehicle Closing discrepancy #$closingId."
            )
            return OperationResult.ValidationError("Only Admin can verify and close vehicle stock discrepancies.")
        }
        val existing = db.antiTheftDao().getClosingVerificationById(closingId)
            ?: return OperationResult.ValidationError("Vehicle closing record not found.")
        val cleanNote = adminNote.trim()
        if (cleanNote.length < 3) {
            return OperationResult.ValidationError("Enter Admin verification findings before resolving.")
        }
        val nowMs = System.currentTimeMillis()
        db.antiTheftDao().resolveClosingVerificationByAdmin(
            closingId = closingId,
            newStatus = VehicleClosingStatus.ADMIN_RESOLVED,
            note = cleanNote,
            adminId = actor.id,
            adminName = actor.displayName,
            verifiedAtMs = nowMs
        )
        db.antiTheftDao().appendAuditLog(
            PermanentCylinderAuditEntity(
                auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                transactionRef = existing.closingKey,
                isAdminCorrection = true,
                correctionReason = cleanNote,
                operationType = "ADMIN_CLOSING_VERIFICATION_RESOLVED",
                qrCodeId = existing.missingQrIdsCsv.ifBlank { existing.closingKey },
                staffId = existing.staffId,
                staffName = existing.staffName,
                adminId = actor.id,
                adminName = actor.displayName,
                previousLocation = existing.vehicleName,
                newLocation = existing.vehicleName,
                previousStatus = existing.status,
                newStatus = VehicleClosingStatus.ADMIN_RESOLVED,
                vehicleId = existing.vehicleId,
                vehicleName = existing.vehicleName,
                businessDate = businessDate,
                timestampMs = nowMs
            )
        )
        return OperationResult.Success("Vehicle closing check ${existing.closingKey} verified by Admin ${actor.displayName}.")
    }

    // =========================================================================
    // 8 & 11. PERMANENT APPEND-ONLY AUDIT & ADMIN-ONLY CORRECTION RECORD
    // =========================================================================

    suspend fun recordAdminStockCorrection(
        actor: UserAccountEntity,
        originalAuditKey: String,
        qrCodeId: String,
        correctedLocation: CylinderLocationType,
        correctedFillStatus: CylinderFillStatus,
        reason: String,
        businessDate: String,
        deviceInfo: String = "Android Device"
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            raiseSecurityAlert(
                alertType = AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = normalizeQr(qrCodeId),
                expectedInfo = "Admin authorization required",
                scannedInfo = "Attempted by ${actor.displayName} (${actor.role})",
                actor = actor,
                vehicleId = null,
                vehicleName = "",
                locationLabel = "Audit Ledger",
                details = "Blocked unauthorized stock/audit correction attempt by ${actor.displayName} (${actor.role})."
            )
            return OperationResult.ValidationError(
                "Unauthorized adjustment blocked: only Admin can create stock correction records."
            )
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return OperationResult.ValidationError("Correction reason is mandatory for Admin corrections.")
        }
        val qr = normalizeQr(qrCodeId)
        val cyl = db.qrCylinderDao().getByQrCodeId(qr)
            ?: return OperationResult.ValidationError("Cylinder QR $qr not found.")

        val nowMs = System.currentTimeMillis()
        val corrRef = "CORR-${UUID.randomUUID().toString().take(10).uppercase()}"

        return db.withTransaction {
            val prevLoc = cyl.locationDisplayLabel
            val prevStatus = cyl.fillStatus.label
            val updated = cyl.copy(
                locationType = correctedLocation,
                fillStatus = correctedFillStatus,
                lastTransactionRef = corrRef,
                lastOperationSummary = "Admin Correction ($corrRef): $cleanReason",
                updatedAtMs = nowMs
            )
            db.qrCylinderDao().update(updated)

            // STRICT APPEND-ONLY: original record is NEVER modified or deleted!
            db.antiTheftDao().appendAuditLog(
                PermanentCylinderAuditEntity(
                    auditKey = "AUD-${UUID.randomUUID().toString().take(12).uppercase()}",
                    transactionRef = corrRef,
                    originalAuditKey = originalAuditKey,
                    isAdminCorrection = true,
                    correctionReason = cleanReason,
                    operationType = "ADMIN_STOCK_CORRECTION",
                    qrCodeId = cyl.qrCodeId,
                    physicalSerialNumber = cyl.physicalSerialNumber,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    brandName = cyl.companyName,
                    staffId = cyl.responsibleStaffId ?: 0L,
                    staffName = cyl.responsibleStaffName,
                    adminId = actor.id,
                    adminName = actor.displayName,
                    previousLocation = prevLoc,
                    newLocation = updated.locationDisplayLabel,
                    previousStatus = prevStatus,
                    newStatus = correctedFillStatus.label,
                    vehicleId = cyl.vehicleId,
                    vehicleName = cyl.vehicleName,
                    deviceInfo = deviceInfo,
                    deliveryProofRef = "ADMIN_AUTH:${actor.displayName}",
                    businessDate = businessDate,
                    timestampMs = nowMs
                )
            )
            OperationResult.Success(
                "Admin correction record $corrRef appended to permanent audit log. Original record preserved intact."
            )
        }
    }

    // =========================================================================
    // 12. OFFLINE SCANNING SECURITY (PENDING QUEUE + ONLINE RECONCILIATION)
    // =========================================================================

    suspend fun enqueueOfflineQrScan(
        actor: UserAccountEntity,
        operationType: String,
        rawQrInput: String,
        vehicleId: Long?,
        vehicleName: String,
        customerName: String = "",
        expectedProductId: Long? = null,
        expectedBrand: String = "",
        expectedFillStatus: String = "",
        receiverAckOrOtp: String = "",
        physicalSerialInput: String = "",
        businessDate: String,
        deviceInfo: String = "Android Device"
    ): OperationResult {
        if (actor.role.isReadOnlyRole) {
            return OperationResult.ValidationError("Owner and Supervisor accounts are view-only.")
        }
        val qrId = normalizeQr(rawQrInput)
        if (qrId.isBlank()) {
            return OperationResult.ValidationError("Scan a cylinder QR before saving to offline queue.")
        }
        val pendingTxId = "OFF-${UUID.randomUUID().toString().take(12).uppercase()}"
        // IMPORTANT: NEVER mutate live stock balances while offline/unverified!
        db.antiTheftDao().insertOfflineScan(
            OfflineQrScanQueueEntity(
                pendingTxId = pendingTxId,
                businessDate = businessDate,
                operationType = operationType,
                qrCodeId = qrId,
                physicalSerialInput = physicalSerialInput.trim().uppercase(),
                staffId = actor.id,
                staffName = actor.displayName,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                customerName = customerName.trim(),
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand.trim(),
                expectedFillStatus = expectedFillStatus.trim().uppercase(),
                receiverAckOrOtp = receiverAckOrOtp.trim(),
                deviceInfo = deviceInfo,
                syncStatus = OfflineQueueSyncStatus.PENDING_SYNC,
                queuedAtMs = System.currentTimeMillis()
            )
        )
        return OperationResult.Success(
            "Saved to Offline Pending Sync Queue ($pendingTxId) — stock remains unverified until online validation."
        )
    }

    suspend fun reconcileOfflineScanQueue(
        reconcilingActor: UserAccountEntity,
        businessDate: String
    ): OfflineSyncSummary {
        val pending = db.antiTheftDao().getPendingOfflineScansOnce()
        val seenKeysInRun = mutableSetOf<String>()
        var synced = 0
        var dupBlocked = 0
        var conflictBlocked = 0
        val details = mutableListOf<String>()
        val nowMs = System.currentTimeMillis()

        for (item in pending) {
            val dedupKey = "${item.operationType}:${normalizeQr(item.qrCodeId)}"
            if (dedupKey in seenKeysInRun) {
                db.antiTheftDao().updateOfflineScanStatus(
                    pendingTxId = item.pendingTxId,
                    syncStatus = OfflineQueueSyncStatus.DUPLICATE_BLOCKED,
                    conflictReason = "Duplicate offline scan for QR ${item.qrCodeId} blocked during sync.",
                    processedAtMs = nowMs
                )
                raiseSecurityAlert(
                    alertType = AntiTheftAlertType.DUPLICATE_QR,
                    severity = "HIGH",
                    businessDate = businessDate,
                    qrCodeId = item.qrCodeId,
                    expectedInfo = "Unique offline scan transaction",
                    scannedInfo = "Duplicate offline scan ${item.pendingTxId}",
                    actor = reconcilingActor,
                    vehicleId = item.vehicleId,
                    vehicleName = item.vehicleName,
                    locationLabel = "Offline Sync Queue",
                    details = "Duplicate offline scan ${item.pendingTxId} for QR ${item.qrCodeId} blocked without overwriting stock."
                )
                dupBlocked++
                details += "${item.pendingTxId}: DUPLICATE_BLOCKED (${item.qrCodeId})"
                continue
            }

            val staffUser = db.userDao().getUserById(item.staffId) ?: reconcilingActor
            val result = when (item.operationType.uppercase()) {
                "CUSTOMER_DELIVERY" -> {
                    if (item.vehicleId == null) {
                        OperationResult.ValidationError("Missing vehicle ID for offline delivery.")
                    } else {
                        executeVerifiedCustomerDelivery(
                            actor = staffUser,
                            vehicleId = item.vehicleId,
                            customerName = item.customerName,
                            rawQrInput = item.qrCodeId,
                            expectedProductId = item.expectedProductId,
                            expectedBrand = item.expectedBrand.ifBlank { null },
                            expectedPhysicalSerial = item.physicalSerialInput.ifBlank { null },
                            receiverOtpOrAck = item.receiverAckOrOtp,
                            businessDate = item.businessDate,
                            deviceInfo = "${item.deviceInfo} [OfflineSync:${item.pendingTxId}]"
                        )
                    }
                }
                "EMPTY_RETURN" -> {
                    if (item.vehicleId == null) {
                        OperationResult.ValidationError("Missing vehicle ID for offline empty return.")
                    } else {
                        executeVerifiedEmptyCylinderReturn(
                            actor = staffUser,
                            vehicleId = item.vehicleId,
                            customerName = item.customerName,
                            rawReturnedQrInput = item.qrCodeId,
                            expectedProductId = item.expectedProductId,
                            expectedBrand = item.expectedBrand.ifBlank { null },
                            businessDate = item.businessDate,
                            deviceInfo = "${item.deviceInfo} [OfflineSync:${item.pendingTxId}]"
                        )
                    }
                }
                else -> OperationResult.ValidationError("Unsupported offline operation: ${item.operationType}")
            }

            when (result) {
                is OperationResult.Success -> {
                    seenKeysInRun += dedupKey
                    db.antiTheftDao().updateOfflineScanStatus(
                        pendingTxId = item.pendingTxId,
                        syncStatus = OfflineQueueSyncStatus.VALIDATED_SYNCED,
                        conflictReason = "",
                        processedAtMs = System.currentTimeMillis()
                    )
                    synced++
                    details += "${item.pendingTxId}: VALIDATED_SYNCED (${item.qrCodeId})"
                }
                is OperationResult.ValidationError -> {
                    db.antiTheftDao().updateOfflineScanStatus(
                        pendingTxId = item.pendingTxId,
                        syncStatus = OfflineQueueSyncStatus.CONFLICT_BLOCKED,
                        conflictReason = result.message,
                        processedAtMs = System.currentTimeMillis()
                    )
                    raiseSecurityAlert(
                        alertType = AntiTheftAlertType.OFFLINE_CONFLICT,
                        severity = "HIGH",
                        businessDate = businessDate,
                        qrCodeId = item.qrCodeId,
                        expectedInfo = "Valid live state for ${item.operationType}",
                        scannedInfo = "Offline queue ${item.pendingTxId} conflicted: ${result.message}",
                        actor = staffUser,
                        vehicleId = item.vehicleId,
                        vehicleName = item.vehicleName,
                        locationLabel = "Offline Sync Queue",
                        details = "Offline scan ${item.pendingTxId} conflicted on sync and was blocked without overwriting stock: ${result.message}"
                    )
                    conflictBlocked++
                    details += "${item.pendingTxId}: CONFLICT_BLOCKED (${result.message})"
                }
                is OperationResult.InsufficientStock -> {
                    db.antiTheftDao().updateOfflineScanStatus(
                        pendingTxId = item.pendingTxId,
                        syncStatus = OfflineQueueSyncStatus.CONFLICT_BLOCKED,
                        conflictReason = result.message,
                        processedAtMs = System.currentTimeMillis()
                    )
                    conflictBlocked++
                    details += "${item.pendingTxId}: CONFLICT_BLOCKED (${result.message})"
                }
            }
        }

        return OfflineSyncSummary(
            totalProcessed = pending.size,
            syncedCount = synced,
            duplicateBlockedCount = dupBlocked,
            conflictBlockedCount = conflictBlocked,
            details = details
        )
    }

    // =========================================================================
    // 13. SECURITY DASHBOARD — 10 CARDS + FILTERS (DATE / STAFF / VEHICLE / PRODUCT / BRAND)
    // =========================================================================

    fun computeSecurityDashboardMetrics(
        cylinders: List<CylinderQrEntity>,
        pendingEmptyRecords: List<CustomerEmptyPendingRecordEntity>,
        alerts: List<AntiTheftSecurityAlertEntity>,
        closings: List<VehicleClosingVerificationEntity>,
        filter: SecurityDashboardFilter = SecurityDashboardFilter()
    ): SecurityDashboardMetrics {
        val activeCylinders = cylinders.filter { c ->
            c.isActive &&
                (filter.vehicleId == null || c.vehicleId == filter.vehicleId) &&
                (filter.staffId == null || c.responsibleStaffId == filter.staffId) &&
                (filter.productId == null || c.productId == filter.productId) &&
                (filter.brandName.isNullOrBlank() || c.companyName.equals(filter.brandName, ignoreCase = true))
        }

        val filteredPending = pendingEmptyRecords.filter { p ->
            p.status != "CLEARED" &&
                p.emptyPendingQty > 0 &&
                (filter.businessDate.isNullOrBlank() || p.businessDate == filter.businessDate) &&
                (filter.staffId == null || p.staffId == filter.staffId) &&
                (filter.vehicleId == null || p.vehicleId == filter.vehicleId) &&
                (filter.productId == null || p.productId == filter.productId) &&
                (filter.brandName.isNullOrBlank() || p.brandCompany.equals(filter.brandName, ignoreCase = true))
        }

        val filteredAlerts = alerts.filter { a ->
            (filter.businessDate.isNullOrBlank() || a.businessDate == filter.businessDate) &&
                (filter.staffId == null || a.staffId == filter.staffId) &&
                (filter.vehicleId == null || a.vehicleId == filter.vehicleId) &&
                (filter.productId == null || a.productId == filter.productId) &&
                (filter.brandName.isNullOrBlank() || a.brandName.equals(filter.brandName, ignoreCase = true))
        }

        val filteredClosings = closings.filter { cl ->
            (filter.businessDate.isNullOrBlank() || cl.businessDate == filter.businessDate) &&
                (filter.staffId == null || cl.staffId == filter.staffId) &&
                (filter.vehicleId == null || cl.vehicleId == filter.vehicleId)
        }

        val unreconciledClosings = filteredClosings.filter {
            it.status == VehicleClosingStatus.PENDING_ADMIN_VERIFICATION
        }
        val missingQrCount = unreconciledClosings.sumOf { cl ->
            val explicitMissing = cl.missingQrIdsCsv.split(",").count { it.isNotBlank() }
            val qtyGap = kotlin.math.abs(cl.fullDifference) + kotlin.math.abs(cl.emptyDifference)
            maxOf(explicitMissing, qtyGap)
        }

        return SecurityDashboardMetrics(
            totalCylinders = activeCylinders.size,
            cylindersInStore = activeCylinders.count { it.locationType == CylinderLocationType.MAIN_STORE },
            cylindersInVehicles = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE },
            cylindersWithCustomers = activeCylinders.count {
                it.locationType == CylinderLocationType.CUSTOMER ||
                    it.locationType == CylinderLocationType.PENDING_EMPTY_RETURN
            },
            pendingEmptyReturns = filteredPending.sumOf { it.emptyPendingQty },
            missingUnreconciledCylinders = missingQrCount,
            wrongQrScanAttempts = filteredAlerts.count { it.alertType == AntiTheftAlertType.WRONG_CYLINDER_QR },
            duplicateQrAttempts = filteredAlerts.count { it.alertType == AntiTheftAlertType.DUPLICATE_QR },
            unauthorizedMovementAttempts = filteredAlerts.count {
                it.alertType == AntiTheftAlertType.UNAUTHORIZED_VEHICLE ||
                    it.alertType == AntiTheftAlertType.UNVERIFIED_DELIVERY ||
                    it.alertType == AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT ||
                    it.alertType == AntiTheftAlertType.UNAUTHORIZED_QR_REPLACEMENT
            },
            vehicleStockDifferences = unreconciledClosings.size
        )
    }

    suspend fun resolveSecurityAlertByAdmin(
        actor: UserAccountEntity,
        alertId: Long,
        notes: String
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can resolve security alerts.")
        }
        db.antiTheftDao().markAlertResolvedByAdmin(
            alertId = alertId,
            adminName = actor.displayName,
            notes = notes.trim().ifBlank { "Reviewed by Admin" },
            resolvedAtMs = System.currentTimeMillis()
        )
        return OperationResult.Success("Security alert #$alertId marked resolved.")
    }

    // =========================================================================
    // INTERNAL ALERT & SUMMARY HELPERS
    // =========================================================================

    private suspend fun raiseSecurityAlert(
        alertType: String,
        severity: String,
        businessDate: String,
        qrCodeId: String,
        expectedInfo: String,
        scannedInfo: String,
        productId: Long = 0L,
        productName: String = "",
        brandName: String = "",
        actor: UserAccountEntity,
        vehicleId: Long?,
        vehicleName: String,
        locationLabel: String,
        details: String
    ): Long {
        val nowMs = System.currentTimeMillis()
        val alertKey = "SEC-${UUID.randomUUID().toString().take(12).uppercase()}"
        val alertId = db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = alertKey,
                alertType = alertType,
                severity = severity,
                businessDate = businessDate,
                qrCodeId = qrCodeId,
                expectedInfo = expectedInfo,
                scannedInfo = scannedInfo,
                productId = productId,
                productName = productName,
                brandName = brandName,
                staffId = actor.id,
                staffName = actor.displayName,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                locationLabel = locationLabel,
                details = details,
                isResolved = false,
                timestampMs = nowMs
            )
        )
        runCatching {
            db.appNotificationDao().insertIgnore(
                AppNotificationEntity(
                    remoteId = "notif-$alertKey",
                    targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                    targetStaffId = 0L,
                    category = NotificationCategory.SECURITY_ALERT.name,
                    title = "Anti-Theft Alert: ${alertType.replace('_', ' ')}",
                    message = details.take(450),
                    isUrgent = true,
                    isRead = false,
                    createdAtMs = nowMs
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = alertType,
                    role = actor.role.name,
                    actorName = actor.displayName,
                    phoneE164 = "",
                    deviceLabel = vehicleName.ifBlank { "Android Device" },
                    details = details.take(290),
                    isAlert = true,
                    timestampMs = nowMs
                )
            )
        }
        return alertId
    }

    private fun buildExpectedSummary(spec: AntiTheftExpectedSpec): String {
        val parts = mutableListOf<String>()
        spec.expectedProductName?.takeIf { it.isNotBlank() }?.let { parts += "Product: $it" }
            ?: spec.expectedProductId?.let { parts += "Product #$it" }
        spec.expectedBrand?.takeIf { it.isNotBlank() }?.let { parts += "Brand: $it" }
        spec.expectedCapacity?.takeIf { it.isNotBlank() }?.let { parts += "Cap: $it" }
        spec.expectedFillStatus?.let { parts += "Status: ${it.label}" }
        spec.expectedLocation?.let { parts += "Loc: ${it.label}" }
        spec.expectedVehicleId?.let { parts += "Vehicle #$it" }
        return parts.joinToString(" • ").ifBlank { spec.operationType }
    }

    private fun buildScannedSummary(c: CylinderQrEntity): String =
        buildString {
            append("QR: ${c.qrCodeId}")
            append(" • ${c.productName}")
            if (c.companyName.isNotBlank()) append(" (${c.companyName})")
            if (c.cylinderSize.isNotBlank()) append(" • ${c.cylinderSize}")
            append(" • ${c.fillStatus.label}")
            append(" • ${c.locationDisplayLabel}")
        }
}
