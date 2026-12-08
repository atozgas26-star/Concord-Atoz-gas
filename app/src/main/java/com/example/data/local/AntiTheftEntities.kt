package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * C&A GAS – SMART QR ANTI-THEFT & CYLINDER ACCOUNTABILITY SYSTEM V1 (v10.0.0)
 *
 * Non-destructive additive security entities:
 * 1. [AntiTheftSecurityAlertEntity] — Structured Admin security alerts (wrong QR, duplicate, unauthorized vehicle, stock mismatch, overdue empty, unauthorized adjustment/QR replacement, offline conflict).
 * 2. [VehicleClosingVerificationEntity] — Daily end-of-day physical vs system stock reconciliation check (cannot be deleted by Staff).
 * 3. [PermanentCylinderAuditEntity] — Strict APPEND-ONLY transaction audit trail (no update/delete operations).
 * 4. [OfflineQrScanQueueEntity] — Secure offline scan pending queue with unique transaction IDs & online conflict validation.
 * 5. [VehicleTransferHandshakeEntity] — 5-step verified Vehicle-to-Vehicle transfer handshake (Source Vehicle QR + Dest Vehicle QR + Cylinder QR + Source Staff + Receiving Staff).
 */

object AntiTheftAlertType {
    const val WRONG_CYLINDER_QR = "WRONG_CYLINDER_QR"
    const val DUPLICATE_QR = "DUPLICATE_QR"
    const val UNAUTHORIZED_VEHICLE = "UNAUTHORIZED_VEHICLE"
    const val UNVERIFIED_DELIVERY = "UNVERIFIED_DELIVERY"
    const val STOCK_MISMATCH = "STOCK_MISMATCH"
    const val OVERDUE_EMPTY_RETURN = "OVERDUE_EMPTY_RETURN"
    const val UNAUTHORIZED_ADJUSTMENT = "UNAUTHORIZED_ADJUSTMENT"
    const val UNAUTHORIZED_QR_REPLACEMENT = "UNAUTHORIZED_QR_REPLACEMENT"
    const val OFFLINE_CONFLICT = "OFFLINE_CONFLICT"
}

object VehicleClosingStatus {
    const val VERIFIED_MATCH = "VERIFIED_MATCH"
    const val PENDING_ADMIN_VERIFICATION = "PENDING_ADMIN_VERIFICATION"
    const val ADMIN_RESOLVED = "ADMIN_RESOLVED"
}

object OfflineQueueSyncStatus {
    const val PENDING_SYNC = "PENDING_SYNC"
    const val VALIDATED_SYNCED = "VALIDATED_SYNCED"
    const val CONFLICT_BLOCKED = "CONFLICT_BLOCKED"
    const val DUPLICATE_BLOCKED = "DUPLICATE_BLOCKED"
}

object HandshakeTransferStatus {
    const val AWAITING_CONFIRMATIONS = "AWAITING_CONFIRMATIONS"
    const val COMMITTED = "COMMITTED"
    const val REJECTED = "REJECTED"
}

@Entity(
    tableName = "anti_theft_security_alerts",
    indices = [
        Index(value = ["alertKey"], unique = true),
        Index(value = ["alertType"]),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"]),
        Index(value = ["productId"]),
        Index(value = ["isResolved"]),
        Index(value = ["timestampMs"])
    ]
)
data class AntiTheftSecurityAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alertKey: String,
    val alertType: String,
    val severity: String = "HIGH", // CRITICAL, HIGH, MEDIUM
    val businessDate: String,
    val qrCodeId: String = "",
    val expectedInfo: String = "",
    val scannedInfo: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val brandName: String = "",
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val locationLabel: String = "",
    val details: String,
    val isResolved: Boolean = false,
    val resolvedByAdminName: String = "",
    val resolvedNotes: String = "",
    val resolvedAtMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicle_closing_verifications",
    indices = [
        Index(value = ["closingKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["vehicleId"]),
        Index(value = ["staffId"]),
        Index(value = ["status"]),
        Index(value = ["timestampMs"])
    ]
)
data class VehicleClosingVerificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val closingKey: String,
    val businessDate: String,
    val vehicleId: Long,
    val vehicleName: String,
    val staffId: Long,
    val staffName: String,
    val openingFullQty: Int = 0,
    val openingEmptyQty: Int = 0,
    val fullReceivedQty: Int = 0,
    val fullDeliveredQty: Int = 0,
    val emptyCollectedQty: Int = 0,
    val authorizedTransferNetFull: Int = 0,
    val authorizedTransferNetEmpty: Int = 0,
    val damagedQty: Int = 0,
    val expectedFullQty: Int = 0,
    val expectedEmptyQty: Int = 0,
    val physicalScannedFullQty: Int = 0,
    val physicalScannedEmptyQty: Int = 0,
    val fullDifference: Int = 0,
    val emptyDifference: Int = 0,
    val scannedFullQrCsv: String = "",
    val scannedEmptyQrCsv: String = "",
    val missingQrIdsCsv: String = "",
    val unexpectedQrIdsCsv: String = "",
    val status: String = VehicleClosingStatus.VERIFIED_MATCH,
    val investigationNote: String = "",
    val verifiedByAdminId: Long = 0L,
    val verifiedByAdminName: String = "",
    val verifiedAtMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * STRICT APPEND-ONLY PERMANENT AUDIT LOG (Section 11).
 * Original entries are NEVER updated or deleted. Admin corrections MUST append
 * a separate record with [isAdminCorrection] = true and [originalAuditKey] pointing
 * to the original record, plus [correctionReason] and [adminId]/[adminName].
 */
@Entity(
    tableName = "permanent_cylinder_audit_logs",
    indices = [
        Index(value = ["auditKey"], unique = true),
        Index(value = ["transactionRef"]),
        Index(value = ["qrCodeId"]),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"]),
        Index(value = ["timestampMs"])
    ]
)
data class PermanentCylinderAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val auditKey: String,
    val transactionRef: String,
    val originalAuditKey: String = "",
    val isAdminCorrection: Boolean = false,
    val correctionReason: String = "",
    val operationType: String,
    val qrCodeId: String,
    val physicalSerialNumber: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val brandName: String = "",
    val staffId: Long = 0L,
    val staffName: String = "",
    val adminId: Long = 0L,
    val adminName: String = "",
    val previousLocation: String = "",
    val newLocation: String = "",
    val previousStatus: String = "",
    val newStatus: String = "",
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val customerName: String = "",
    val deviceInfo: String = "Android Device",
    val deliveryProofRef: String = "",
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * SECURE OFFLINE SCANNING PENDING QUEUE (Section 12).
 * Offline scans are persisted with unique [pendingTxId] and status [OfflineQueueSyncStatus.PENDING_SYNC]
 * without mutating live stock until validated online.
 */
@Entity(
    tableName = "offline_qr_scan_queue",
    indices = [
        Index(value = ["pendingTxId"], unique = true),
        Index(value = ["syncStatus"]),
        Index(value = ["qrCodeId"]),
        Index(value = ["businessDate"]),
        Index(value = ["queuedAtMs"])
    ]
)
data class OfflineQrScanQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pendingTxId: String,
    val businessDate: String,
    val operationType: String, // CUSTOMER_DELIVERY, EMPTY_RETURN, STORE_TO_VEHICLE_LOAD
    val qrCodeId: String,
    val physicalSerialInput: String = "",
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val targetVehicleId: Long? = null,
    val customerName: String = "",
    val expectedProductId: Long? = null,
    val expectedBrand: String = "",
    val expectedFillStatus: String = "",
    val receiverAckOrOtp: String = "",
    val deviceInfo: String = "Android Device",
    val syncStatus: String = OfflineQueueSyncStatus.PENDING_SYNC,
    val conflictReason: String = "",
    val queuedAtMs: Long = System.currentTimeMillis(),
    val processedAtMs: Long = 0L
)

/**
 * 5-STEP VERIFIED VEHICLE-TO-VEHICLE TRANSFER HANDSHAKE (Section 3).
 * Requires Source Vehicle QR, Destination Vehicle QR, Cylinder QR(s),
 * Source Staff Confirmation, and Receiving Staff Confirmation.
 */
@Entity(
    tableName = "vehicle_transfer_handshakes",
    indices = [
        Index(value = ["handshakeKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["sourceVehicleId"]),
        Index(value = ["destVehicleId"]),
        Index(value = ["status"]),
        Index(value = ["timestampMs"])
    ]
)
data class VehicleTransferHandshakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val handshakeKey: String,
    val businessDate: String,
    val sourceVehicleId: Long,
    val sourceVehicleName: String,
    val sourceVehicleQrScanned: Boolean = false,
    val destVehicleId: Long,
    val destVehicleName: String,
    val destVehicleQrScanned: Boolean = false,
    val cylinderQrIdsCsv: String,
    val sourceStaffId: Long,
    val sourceStaffName: String,
    val sourceStaffConfirmed: Boolean = false,
    val receivingStaffId: Long,
    val receivingStaffName: String,
    val receivingStaffConfirmed: Boolean = false,
    val status: String = HandshakeTransferStatus.AWAITING_CONFIRMATIONS,
    val linkedTransactionRef: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface AntiTheftDao {
    // --- Security Alerts (Admin-resolvable, NEVER deletable) ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlert(alert: AntiTheftSecurityAlertEntity): Long

    @Query("SELECT * FROM anti_theft_security_alerts ORDER BY timestampMs DESC LIMIT 500")
    fun observeAllAlerts(): Flow<List<AntiTheftSecurityAlertEntity>>

    @Query("SELECT * FROM anti_theft_security_alerts ORDER BY timestampMs DESC")
    suspend fun getAllAlertsOnce(): List<AntiTheftSecurityAlertEntity>

    @Query(
        """
        UPDATE anti_theft_security_alerts
        SET isResolved = 1,
            resolvedByAdminName = :adminName,
            resolvedNotes = :notes,
            resolvedAtMs = :resolvedAtMs
        WHERE id = :alertId
        """
    )
    suspend fun markAlertResolvedByAdmin(
        alertId: Long,
        adminName: String,
        notes: String,
        resolvedAtMs: Long
    )

    // --- Vehicle Closing Verifications (NO DELETE METHOD — Staff can never hide discrepancies) ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertClosingVerification(record: VehicleClosingVerificationEntity): Long

    @Query("SELECT * FROM vehicle_closing_verifications ORDER BY timestampMs DESC LIMIT 300")
    fun observeAllClosingVerifications(): Flow<List<VehicleClosingVerificationEntity>>

    @Query("SELECT * FROM vehicle_closing_verifications ORDER BY timestampMs DESC")
    suspend fun getAllClosingVerificationsOnce(): List<VehicleClosingVerificationEntity>

    @Query("SELECT * FROM vehicle_closing_verifications WHERE id = :id LIMIT 1")
    suspend fun getClosingVerificationById(id: Long): VehicleClosingVerificationEntity?

    @Query(
        """
        UPDATE vehicle_closing_verifications
        SET status = :newStatus,
            investigationNote = :note,
            verifiedByAdminId = :adminId,
            verifiedByAdminName = :adminName,
            verifiedAtMs = :verifiedAtMs
        WHERE id = :closingId
        """
    )
    suspend fun resolveClosingVerificationByAdmin(
        closingId: Long,
        newStatus: String,
        note: String,
        adminId: Long,
        adminName: String,
        verifiedAtMs: Long
    )

    // --- Permanent Cylinder Audit Logs (STRICTLY APPEND-ONLY: NO UPDATE, NO DELETE!) ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun appendAuditLog(entry: PermanentCylinderAuditEntity): Long

    @Query("SELECT * FROM permanent_cylinder_audit_logs ORDER BY timestampMs DESC LIMIT 500")
    fun observePermanentAuditLogs(): Flow<List<PermanentCylinderAuditEntity>>

    @Query("SELECT * FROM permanent_cylinder_audit_logs ORDER BY timestampMs DESC")
    suspend fun getAllPermanentAuditLogsOnce(): List<PermanentCylinderAuditEntity>

    @Query("SELECT * FROM permanent_cylinder_audit_logs WHERE auditKey = :auditKey LIMIT 1")
    suspend fun getAuditByKeyOnce(auditKey: String): PermanentCylinderAuditEntity?

    @Query("SELECT * FROM permanent_cylinder_audit_logs WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) ORDER BY timestampMs DESC")
    suspend fun getAuditForQrOnce(qrCodeId: String): List<PermanentCylinderAuditEntity>

    // --- Offline Scan Queue ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOfflineScan(item: OfflineQrScanQueueEntity): Long

    @Query("SELECT * FROM offline_qr_scan_queue ORDER BY queuedAtMs DESC LIMIT 300")
    fun observeOfflineQueue(): Flow<List<OfflineQrScanQueueEntity>>

    @Query("SELECT * FROM offline_qr_scan_queue WHERE syncStatus = 'PENDING_SYNC' ORDER BY queuedAtMs ASC")
    suspend fun getPendingOfflineScansOnce(): List<OfflineQrScanQueueEntity>

    @Query("SELECT * FROM offline_qr_scan_queue ORDER BY queuedAtMs DESC")
    suspend fun getAllOfflineScansOnce(): List<OfflineQrScanQueueEntity>

    @Query("SELECT * FROM offline_qr_scan_queue WHERE pendingTxId = :pendingTxId LIMIT 1")
    suspend fun getOfflineScanByTxId(pendingTxId: String): OfflineQrScanQueueEntity?

    @Query(
        """
        UPDATE offline_qr_scan_queue
        SET syncStatus = :syncStatus,
            conflictReason = :conflictReason,
            processedAtMs = :processedAtMs
        WHERE pendingTxId = :pendingTxId
        """
    )
    suspend fun updateOfflineScanStatus(
        pendingTxId: String,
        syncStatus: String,
        conflictReason: String,
        processedAtMs: Long
    )

    // --- 5-Step Vehicle Transfer Handshakes ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransferHandshake(handshake: VehicleTransferHandshakeEntity): Long

    @Query("SELECT * FROM vehicle_transfer_handshakes ORDER BY timestampMs DESC LIMIT 200")
    fun observeTransferHandshakes(): Flow<List<VehicleTransferHandshakeEntity>>

    @Query("SELECT * FROM vehicle_transfer_handshakes ORDER BY timestampMs DESC")
    suspend fun getAllTransferHandshakesOnce(): List<VehicleTransferHandshakeEntity>
}
