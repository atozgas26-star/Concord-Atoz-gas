package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * 1. Central continuous QR serial counter (singleton row id = 1).
 * Never restarts automatically; preserves numbering across logout, reinstall, updates & devices.
 */
@Entity(tableName = "qr_serial_state")
data class QrSerialStateEntity(
    @PrimaryKey val id: Int = 1,
    val prefix: String = "CAG",
    val lastAllocatedSerial: Int = 0,
    val totalGenerated: Int = 0,
    val totalPrinted: Int = 0,
    val totalReprinted: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 2. Complete QR serial generation & PDF batch/reprint history.
 */
@Entity(
    tableName = "qr_serial_batches",
    indices = [
        Index(value = ["batchCode"], unique = true),
        Index(value = ["createdAtMs"])
    ]
)
data class QrSerialBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchCode: String,
    val startSerial: Int,
    val endSerial: Int,
    val startQrId: String,
    val endQrId: String,
    val quantity: Int,
    val isReprint: Boolean = false,
    val reprintQrId: String = "",
    val stickerWidthMm: Float = 40f,
    val stickerHeightMm: Float = 40f,
    val pageSize: String = "A4",
    val rowsPerPage: Int = 6,
    val colsPerPage: Int = 4,
    val marginMm: Float = 10f,
    val horizontalSpacingMm: Float = 5f,
    val verticalSpacingMm: Float = 5f,
    val createdByAdminId: Long = 0L,
    val createdByAdminName: String = "Admin",
    val pdfFilePath: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val allocatedToStaffId: Long? = null,
    val allocatedToStaffName: String = "",
    val spareCountIncluded: Int = 0
)

/**
 * 3. Official C&A GAS QR sticker master registry (continuous serials CAG-0001, CAG-0002...).
 * Database-level unique constraint on serialNumber prevents overlapping or duplicate allocations.
 */
@Entity(
    tableName = "qr_sticker_inventory",
    indices = [
        Index(value = ["serialNumber"], unique = true),
        Index(value = ["status"]),
        Index(value = ["batchCode"])
    ]
)
data class QrStickerItemEntity(
    @PrimaryKey val qrCodeId: String,
    val serialNumber: Int,
    val batchCode: String,
    val status: String = "UNUSED", // QrStickerStatus.name
    val printCount: Int = 0,
    val reprintCount: Int = 0,
    val assignedProductId: Long? = null,
    val assignedProductName: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val allocatedToStaffId: Long? = null,
    val allocatedToStaffName: String = "",
    val isSpareSticker: Boolean = false,
    val replacedByQrId: String = "",
    val retiredReason: String = ""
)

/**
 * 4. First-time Staff QR cylinder registration requests awaiting Admin approval (Part 7).
 */
@Entity(
    tableName = "qr_registration_requests",
    indices = [
        Index(value = ["requestKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["status"]),
        Index(value = ["scannedAtMs"])
    ]
)
data class QrRegistrationRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val requestKey: String,
    val qrCodeId: String,
    val gasCategory: String,
    val brandCompany: String,
    val productId: Long,
    val productName: String,
    val cylinderSize: String,
    val physicalLocation: String, // MAIN_STORE, VEHICLE, CUSTOMER
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val staffId: Long,
    val staffName: String,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val reviewedByAdminName: String = "",
    val reviewedAtMs: Long = 0L,
    val rejectionReason: String = ""
)

/**
 * 5. Separate PENDING / HOLD EMPTY RETURNS table (Part 9).
 * Staff scanning Customer Empty Return moves cylinder here without increasing Main Store Empty Stock.
 * Only authorized physical Store QR receiving confirmation releases it from Hold and adds +1 Store Empty.
 */
@Entity(
    tableName = "pending_empty_returns",
    indices = [
        Index(value = ["holdKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["status"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"])
    ]
)
data class PendingEmptyReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val holdKey: String,
    val qrCodeId: String,
    val productId: Long,
    val productName: String,
    val gasCategory: String,
    val brandCompany: String = "C&A GAS",
    val cylinderSize: String = "",
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val customerName: String = "",
    val businessDate: String,
    val linkedIssueLedgerId: Long? = null,
    val status: String = "PENDING_STORE_RECEIVING", // PendingEmptyReturnStatus.name
    val returnedAtMs: Long = System.currentTimeMillis(),
    val receivedByStoreActorId: Long = 0L,
    val receivedByStoreActorName: String = "",
    val receivedAtMs: Long = 0L,
    val linkedReceiveTxId: Long? = null,
    val notes: String = ""
)

/**
 * 6. Immutable Invalid Scan Alerts / Security Activity History (Part 10).
 * Marking Reviewed/Resolved NEVER modifies the original audit details or any stock balance.
 */
@Entity(
    tableName = "invalid_qr_scan_alerts",
    indices = [
        Index(value = ["incidentCode"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["staffId"]),
        Index(value = ["reviewStatus"]),
        Index(value = ["timestampMs"])
    ]
)
data class InvalidQrScanAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val incidentCode: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val qrCodeId: String,
    val productId: Long = 0L,
    val productName: String = "",
    val gasCategory: String = "",
    val brandCompany: String = "",
    val cylinderSize: String = "",
    val expectedStatus: String,
    val actualStatus: String,
    val currentLocation: String = "",
    val scanAttemptType: String,
    val rejectionMessage: String,
    val resultSummary: String = "Rejected – No Stock Change",
    val notificationDeliveryStatus: String = "DELIVERED",
    val reviewStatus: String = "OPEN", // OPEN, REVIEWED, RESOLVED
    val reviewedByAdminName: String = "",
    val reviewedAtMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 7. Admin-configured individual Staff Duty Schedule & reminder preferences (Part 12).
 * Authoritative source for Duty vs Off-Duty evaluation. Reminders NEVER auto-punch attendance.
 */
@Entity(tableName = "staff_duty_schedules")
data class StaffDutyScheduleEntity(
    @PrimaryKey val staffUserId: Long,
    val staffName: String = "",
    val dutyStartTime: String = "08:00", // HH:mm (24h)
    val dutyEndTime: String = "18:00",
    val breakStartTime: String = "13:00",
    val breakEndTime: String = "14:00",
    val weeklyOffDaysCsv: String = "SUNDAY", // e.g., SUNDAY or FRIDAY
    val leaveDatesCsv: String = "", // comma-separated yyyy-MM-dd
    val holidayDatesCsv: String = "", // comma-separated yyyy-MM-dd
    val otherOffDutyNotes: String = "",
    val reminderLeadMinutes: Int = 10,
    val remindersEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val updatedByAdminName: String = "Admin",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 8. Emergency Orders created by Admin or Owner (Part 13).
 * Dispatched simultaneously to ALL active Staff.
 */
@Entity(
    tableName = "emergency_orders",
    indices = [
        Index(value = ["orderCode"], unique = true),
        Index(value = ["status"]),
        Index(value = ["createdAtMs"])
    ]
)
data class EmergencyOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderCode: String,
    val createdByUserId: Long,
    val createdByName: String,
    val createdByRole: String, // ADMIN or OWNER_VIEW
    val message: String,
    val status: String = "ACTIVE", // EmergencyOrderStatus.name
    val activeRecipientCount: Int = 0,
    val completedByStaffId: Long? = null,
    val completedByStaffName: String = "",
    val completedAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * 9. Independent per-Staff Emergency Order response & notification delivery tracking (Part 13.1 & 13.2).
 * One Staff's response NEVER overwrites another Staff's response.
 */
@Entity(
    tableName = "emergency_order_responses",
    indices = [
        Index(value = ["orderId", "staffId"], unique = true),
        Index(value = ["staffId"]),
        Index(value = ["responseStatus"])
    ]
)
data class EmergencyOrderResponseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val orderCode: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val notificationStatus: String = "SENT", // SENT, DELIVERED, QUEUED_OFFLINE
    val sentAtMs: Long = System.currentTimeMillis(),
    val deliveredAtMs: Long = System.currentTimeMillis(),
    val viewedAtMs: Long = 0L,
    val responseStatus: String = "NO_RESPONSE", // EmergencyStaffResponseStatus.name
    val staffMessage: String = "",
    val availabilityNote: String = "",
    val estimatedCompletionTime: String = "",
    val isNextShiftOption: Boolean = false,
    val respondedAtMs: Long = 0L
)

/**
 * 10. Verified Emergency Order delivery & reward claim (Part 14).
 * Unique constraint on [orderId] guarantees ONE Emergency Order can produce at most ONE reward.
 * Unique constraint on [normalizedBillNumber] prevents duplicate bill claims.
 */
@Entity(
    tableName = "emergency_delivery_claims",
    indices = [
        Index(value = ["orderId"], unique = true),
        Index(value = ["normalizedBillNumber"], unique = true),
        Index(value = ["staffId"]),
        Index(value = ["claimStatus"])
    ]
)
data class EmergencyDeliveryClaimEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val orderCode: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val customerName: String = "",
    val billNumber: String,
    val normalizedBillNumber: String,
    val billPhotoUri: String,
    val deliveredAtMs: Long = System.currentTimeMillis(),
    val isOffDutyCompletion: Boolean = false,
    val dutyEvaluationNote: String = "",
    val calculatedRewardCoins: Double = 1.0,
    val claimStatus: String = "PENDING_VERIFICATION", // PENDING_VERIFICATION, APPROVED, REJECTED
    val verificationNote: String = "",
    val reviewedByAdminName: String = "",
    val reviewedAtMs: Long = 0L,
    val linkedCoinTxId: Long? = null
)

/**
 * 11. Global Bonus Rules & Coin-to-AED conversion configuration (singleton row id = 1).
 * Initial approved conversion rate: 1 Coin = AED 0.25.
 * Admin alone can edit; Owner is view-only; Staff has zero access.
 */
@Entity(tableName = "bonus_rule_config")
data class BonusRuleConfigEntity(
    @PrimaryKey val id: Int = 1,
    val coinToAedRate: Double = 0.25,
    val emergencyBonusEnabled: Boolean = true,
    val emergencyDutyCoins: Double = 1.0,
    val emergencyOffDutyCoins: Double = 2.0,
    val emptyCollectionBonusEnabled: Boolean = true,
    val emptyCollectionCoinsPerCylinder: Double = 0.10,
    val fullDeliveryEmptyReturnEnabled: Boolean = true,
    val defaultNewProductFullReturnCoins: Double = 0.20,
    val salesPerformanceBonusEnabled: Boolean = false,
    val effectiveFromMs: Long = System.currentTimeMillis(),
    val updatedByAdminName: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 12. Product-wise Full Delivery & Empty Return Bonus rates (Part 16).
 * Defaults: Oxygen = 0.10 Coin, Nitrogen = 0.10 Coin, ALL other existing & future products = 0.20 Coin.
 */
@Entity(
    tableName = "product_bonus_rates",
    indices = [Index(value = ["productId"], unique = true)]
)
data class ProductBonusRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val gasCategory: String,
    val coinRate: Double = 0.20,
    val isEligible: Boolean = true,
    val effectiveFromMs: Long = System.currentTimeMillis(),
    val updatedByAdminName: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 13. Immutable Bonus & Conversion Rule Change Audit Log (Part 23).
 */
@Entity(
    tableName = "bonus_rule_audit_logs",
    indices = [Index(value = ["timestampMs"])]
)
data class BonusRuleAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val adminId: Long,
    val adminName: String,
    val ruleKey: String,
    val previousValue: String,
    val newValue: String,
    val changeReason: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 14. Cylinder-wise Provisional Negative-to-Positive Coin Tracking Ledger (Part 17).
 * Tracks every issued Full Cylinder through all 5 stages without ever adding positive Coins
 * on top of an unsettled negative entry.
 */
@Entity(
    tableName = "cylinder_coin_ledger",
    indices = [
        Index(value = ["ledgerKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["returnedEmptyQrCodeId"]),
        Index(value = ["stage"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"])
    ]
)
data class CylinderCoinLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ledgerKey: String,
    val qrCodeId: String,
    val returnedEmptyQrCodeId: String = "",
    val linkedIssueTxId: Long? = null,
    val linkedDeliveryTxId: Long? = null,
    val linkedHoldReturnId: Long? = null,
    val linkedStoreReceiveTxId: Long? = null,
    val linkedPositiveCoinTxId: Long? = null,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val productId: Long,
    val productName: String,
    val gasCategory: String,
    val cylinderSize: String = "",
    val provisionalNegativeCoins: Double, // negative value e.g. -0.10 or -0.20
    val settledPositiveCoins: Double = 0.0,
    val stage: String = "FULL_ISSUED_NEGATIVE_PENDING", // CylinderCoinLedgerStage.name
    val isNegativeCleared: Boolean = false,
    val issuedAtMs: Long = System.currentTimeMillis(),
    val deliveredAtMs: Long = 0L,
    val returnedAtMs: Long = 0L,
    val storeReceivedAtMs: Long = 0L,
    val settledAtMs: Long = 0L,
    val notes: String = ""
)

/**
 * 15. Central Vehicle Coin Account Transactions with Staff Attribution (Part 19).
 * Enforces unique [idempotencyKey] to prevent duplicate reward credits.
 */
@Entity(
    tableName = "vehicle_coin_transactions",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["vehicleId"]),
        Index(value = ["staffId"]),
        Index(value = ["rewardCategory"]),
        Index(value = ["yearMonth"]),
        Index(value = ["timestampMs"])
    ]
)
data class VehicleCoinTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val idempotencyKey: String,
    val vehicleId: Long,
    val vehicleName: String,
    val staffId: Long,
    val staffName: String,
    val rewardCategory: String, // CoinRewardCategory.name
    val coinsDelta: Double,
    val productId: Long? = null,
    val productName: String = "",
    val qrCodeId: String = "",
    val referenceId: String = "",
    val businessDate: String,
    val yearMonth: String, // yyyy-MM
    val approvalStatus: String = "APPROVED", // APPROVED, PENDING, REJECTED, REVERSED
    val approvedByAdminName: String = "System Verified",
    val reasonOrNotes: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 16. Monthly Salary Reward Approval Records (Part 20 & 21).
 * Admin reviews and approves monthly rewards before any salary integration.
 */
@Entity(
    tableName = "monthly_reward_approvals",
    indices = [
        Index(value = ["yearMonth", "vehicleId"], unique = true),
        Index(value = ["yearMonth"])
    ]
)
data class MonthlyRewardApprovalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonth: String, // yyyy-MM
    val vehicleId: Long,
    val vehicleName: String,
    val staffId: Long,
    val staffName: String,
    val totalCoins: Double,
    val appliedCoinToAedRate: Double,
    val totalAedAmount: Double,
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val approvedByAdminName: String = "",
    val approvalNotes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 17. Backend Notification Delivery & Offline Recovery Queue (Part 10.9 & Part 25).
 */
@Entity(
    tableName = "notification_delivery_records",
    indices = [
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["deliveryStatus"]),
        Index(value = ["createdAtMs"])
    ]
)
data class NotificationDeliveryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dedupKey: String,
    val notificationType: String,
    val recipientScope: String, // ADMIN, OWNER_VIEW, STAFF, ALL_ACTIVE_STAFF
    val recipientUserId: Long = 0L,
    val recipientName: String = "",
    val title: String,
    val body: String,
    val deliveryStatus: String = "DELIVERED", // SENT, DELIVERED, QUEUED_OFFLINE, RETRYING, FAILED
    val retryCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val deliveredAtMs: Long = 0L
)

// ==================== DAOs ====================

@Dao
interface QrSerialDao {
    @Query("SELECT * FROM qr_serial_state WHERE id = 1 LIMIT 1")
    fun observeSerialState(): Flow<QrSerialStateEntity?>

    @Query("SELECT * FROM qr_serial_state WHERE id = 1 LIMIT 1")
    suspend fun getSerialStateOnce(): QrSerialStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSerialState(state: QrSerialStateEntity)

    @Query("SELECT * FROM qr_serial_batches ORDER BY createdAtMs DESC")
    fun observeBatches(): Flow<List<QrSerialBatchEntity>>

    @Query("SELECT * FROM qr_serial_batches ORDER BY createdAtMs DESC")
    suspend fun getBatchesOnce(): List<QrSerialBatchEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBatch(batch: QrSerialBatchEntity): Long

    @Query("SELECT * FROM qr_sticker_inventory ORDER BY serialNumber DESC")
    fun observeAllStickers(): Flow<List<QrStickerItemEntity>>

    @Query("SELECT * FROM qr_sticker_inventory ORDER BY serialNumber DESC")
    suspend fun getAllStickersOnce(): List<QrStickerItemEntity>

    @Query("SELECT * FROM qr_sticker_inventory WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) LIMIT 1")
    suspend fun getStickerByQrId(qrCodeId: String): QrStickerItemEntity?

    @Query("SELECT COALESCE(MAX(serialNumber), 0) FROM qr_sticker_inventory")
    suspend fun getMaxAllocatedSerialNumber(): Int

    @Query("SELECT * FROM qr_sticker_inventory WHERE allocatedToStaffId = :staffId ORDER BY serialNumber ASC")
    suspend fun getStickersForStaffOnce(staffId: Long): List<QrStickerItemEntity>

    @Query("SELECT * FROM qr_sticker_inventory WHERE allocatedToStaffId = :staffId AND isSpareSticker = 1 AND status = 'UNUSED' ORDER BY serialNumber ASC")
    suspend fun getUnusedSpareStickersForStaffOnce(staffId: Long): List<QrStickerItemEntity>

    @Query("SELECT * FROM qr_sticker_inventory WHERE batchCode = :batchCode ORDER BY serialNumber ASC")
    suspend fun getStickersByBatchCodeOnce(batchCode: String): List<QrStickerItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStickers(items: List<QrStickerItemEntity>)

    @Update
    suspend fun updateSticker(item: QrStickerItemEntity)
}

@Dao
interface QrRegistrationRequestDao {
    @Query("SELECT * FROM qr_registration_requests ORDER BY scannedAtMs DESC")
    fun observeAllRequests(): Flow<List<QrRegistrationRequestEntity>>

    @Query("SELECT * FROM qr_registration_requests WHERE status = 'PENDING' ORDER BY scannedAtMs DESC")
    fun observePendingRequests(): Flow<List<QrRegistrationRequestEntity>>

    @Query("SELECT * FROM qr_registration_requests WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) ORDER BY scannedAtMs DESC LIMIT 1")
    suspend fun getLatestForQrId(qrCodeId: String): QrRegistrationRequestEntity?

    @Query("SELECT * FROM qr_registration_requests WHERE id = :requestId LIMIT 1")
    suspend fun getById(requestId: Long): QrRegistrationRequestEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(request: QrRegistrationRequestEntity): Long

    @Update
    suspend fun update(request: QrRegistrationRequestEntity)
}

@Dao
interface PendingEmptyReturnDao {
    @Query("SELECT * FROM pending_empty_returns ORDER BY returnedAtMs DESC")
    fun observeAllReturns(): Flow<List<PendingEmptyReturnEntity>>

    @Query("SELECT * FROM pending_empty_returns WHERE status = 'PENDING_STORE_RECEIVING' ORDER BY returnedAtMs DESC")
    fun observeActivePendingHolds(): Flow<List<PendingEmptyReturnEntity>>

    @Query("SELECT * FROM pending_empty_returns WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND status = 'PENDING_STORE_RECEIVING' LIMIT 1")
    suspend fun getActiveHoldByQr(qrCodeId: String): PendingEmptyReturnEntity?

    @Query("SELECT * FROM pending_empty_returns WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PendingEmptyReturnEntity?

    @Query("SELECT * FROM pending_empty_returns ORDER BY returnedAtMs DESC")
    suspend fun getAllOnce(): List<PendingEmptyReturnEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: PendingEmptyReturnEntity): Long

    @Update
    suspend fun update(entity: PendingEmptyReturnEntity)
}

@Dao
interface InvalidQrScanAlertDao {
    @Query("SELECT * FROM invalid_qr_scan_alerts ORDER BY timestampMs DESC LIMIT 300")
    fun observeAllAlerts(): Flow<List<InvalidQrScanAlertEntity>>

    @Query("SELECT * FROM invalid_qr_scan_alerts ORDER BY timestampMs DESC")
    suspend fun getAllOnce(): List<InvalidQrScanAlertEntity>

    @Query("SELECT * FROM invalid_qr_scan_alerts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): InvalidQrScanAlertEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(alert: InvalidQrScanAlertEntity): Long

    @Query("UPDATE invalid_qr_scan_alerts SET reviewStatus = :status, reviewedByAdminName = :adminName, reviewedAtMs = :reviewedAtMs WHERE id = :alertId")
    suspend fun updateReviewStatus(alertId: Long, status: String, adminName: String, reviewedAtMs: Long)
}

@Dao
interface StaffDutyScheduleDao {
    @Query("SELECT * FROM staff_duty_schedules ORDER BY staffUserId ASC")
    fun observeAllSchedules(): Flow<List<StaffDutyScheduleEntity>>

    @Query("SELECT * FROM staff_duty_schedules WHERE staffUserId = :staffUserId LIMIT 1")
    suspend fun getScheduleForStaff(staffUserId: Long): StaffDutyScheduleEntity?

    @Query("SELECT * FROM staff_duty_schedules ORDER BY staffUserId ASC")
    suspend fun getAllSchedulesOnce(): List<StaffDutyScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: StaffDutyScheduleEntity)
}

@Dao
interface EmergencyOrderDao {
    @Query("SELECT * FROM emergency_orders ORDER BY createdAtMs DESC")
    fun observeAllOrders(): Flow<List<EmergencyOrderEntity>>

    @Query("SELECT * FROM emergency_orders ORDER BY createdAtMs DESC")
    suspend fun getAllOrdersOnce(): List<EmergencyOrderEntity>

    @Query("SELECT * FROM emergency_orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderById(orderId: Long): EmergencyOrderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrder(order: EmergencyOrderEntity): Long

    @Update
    suspend fun updateOrder(order: EmergencyOrderEntity)

    @Query("SELECT * FROM emergency_order_responses ORDER BY sentAtMs DESC")
    fun observeAllResponses(): Flow<List<EmergencyOrderResponseEntity>>

    @Query("SELECT * FROM emergency_order_responses WHERE orderId = :orderId ORDER BY staffName ASC")
    suspend fun getResponsesForOrderOnce(orderId: Long): List<EmergencyOrderResponseEntity>

    @Query("SELECT * FROM emergency_order_responses WHERE orderId = :orderId AND staffId = :staffId LIMIT 1")
    suspend fun getResponseForOrderAndStaff(orderId: Long, staffId: Long): EmergencyOrderResponseEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertResponses(responses: List<EmergencyOrderResponseEntity>)

    @Update
    suspend fun updateResponse(response: EmergencyOrderResponseEntity)

    @Query("SELECT * FROM emergency_delivery_claims ORDER BY deliveredAtMs DESC")
    fun observeAllClaims(): Flow<List<EmergencyDeliveryClaimEntity>>

    @Query("SELECT * FROM emergency_delivery_claims WHERE orderId = :orderId LIMIT 1")
    suspend fun getClaimByOrderId(orderId: Long): EmergencyDeliveryClaimEntity?

    @Query("SELECT * FROM emergency_delivery_claims WHERE normalizedBillNumber = :normalizedBill LIMIT 1")
    suspend fun getClaimByBillNumber(normalizedBill: String): EmergencyDeliveryClaimEntity?

    @Query("SELECT * FROM emergency_delivery_claims WHERE id = :claimId LIMIT 1")
    suspend fun getClaimById(claimId: Long): EmergencyDeliveryClaimEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertClaim(claim: EmergencyDeliveryClaimEntity): Long

    @Update
    suspend fun updateClaim(claim: EmergencyDeliveryClaimEntity)
}

@Dao
interface BonusAndCoinDao {
    @Query("SELECT * FROM bonus_rule_config WHERE id = 1 LIMIT 1")
    fun observeBonusConfig(): Flow<BonusRuleConfigEntity?>

    @Query("SELECT * FROM bonus_rule_config WHERE id = 1 LIMIT 1")
    suspend fun getBonusConfigOnce(): BonusRuleConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBonusConfig(config: BonusRuleConfigEntity)

    @Query("SELECT * FROM product_bonus_rates ORDER BY productName ASC")
    fun observeProductRates(): Flow<List<ProductBonusRateEntity>>

    @Query("SELECT * FROM product_bonus_rates ORDER BY productName ASC")
    suspend fun getAllProductRatesOnce(): List<ProductBonusRateEntity>

    @Query("SELECT * FROM product_bonus_rates WHERE productId = :productId LIMIT 1")
    suspend fun getProductRate(productId: Long): ProductBonusRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductRate(rate: ProductBonusRateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProductRatesIgnore(rates: List<ProductBonusRateEntity>)

    @Query("SELECT * FROM bonus_rule_audit_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeBonusAuditLogs(): Flow<List<BonusRuleAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBonusAuditLog(log: BonusRuleAuditLogEntity): Long

    @Query("SELECT * FROM cylinder_coin_ledger ORDER BY issuedAtMs DESC")
    fun observeCylinderCoinLedger(): Flow<List<CylinderCoinLedgerEntity>>

    @Query("SELECT * FROM cylinder_coin_ledger ORDER BY issuedAtMs DESC")
    suspend fun getAllCylinderCoinLedgerOnce(): List<CylinderCoinLedgerEntity>

    @Query("SELECT * FROM cylinder_coin_ledger WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND isNegativeCleared = 0 AND stage != 'REVERSED_CANCELLED' ORDER BY issuedAtMs DESC LIMIT 1")
    suspend fun getOpenLedgerByQr(qrCodeId: String): CylinderCoinLedgerEntity?

    @Query("SELECT * FROM cylinder_coin_ledger WHERE vehicleId = :vehicleId AND productId = :productId AND isNegativeCleared = 0 AND stage != 'REVERSED_CANCELLED' ORDER BY issuedAtMs ASC LIMIT 1")
    suspend fun getOldestOpenLedgerForVehicleProduct(vehicleId: Long, productId: Long): CylinderCoinLedgerEntity?

    @Query("SELECT * FROM cylinder_coin_ledger WHERE id = :id LIMIT 1")
    suspend fun getLedgerById(id: Long): CylinderCoinLedgerEntity?

    @Query("SELECT * FROM cylinder_coin_ledger WHERE UPPER(returnedEmptyQrCodeId) = UPPER(:emptyQrId) AND isNegativeCleared = 1 LIMIT 1")
    suspend fun getSettledLedgerByEmptyQr(emptyQrId: String): CylinderCoinLedgerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCylinderLedger(entry: CylinderCoinLedgerEntity): Long

    @Update
    suspend fun updateCylinderLedger(entry: CylinderCoinLedgerEntity)

    @Query("SELECT * FROM vehicle_coin_transactions ORDER BY timestampMs DESC")
    fun observeAllCoinTransactions(): Flow<List<VehicleCoinTransactionEntity>>

    @Query("SELECT * FROM vehicle_coin_transactions ORDER BY timestampMs DESC")
    suspend fun getAllCoinTransactionsOnce(): List<VehicleCoinTransactionEntity>

    @Query("SELECT * FROM vehicle_coin_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getCoinTransactionByKey(key: String): VehicleCoinTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCoinTransaction(tx: VehicleCoinTransactionEntity): Long

    @Query("SELECT * FROM monthly_reward_approvals ORDER BY yearMonth DESC, vehicleName ASC")
    fun observeMonthlyApprovals(): Flow<List<MonthlyRewardApprovalEntity>>

    @Query("SELECT * FROM monthly_reward_approvals WHERE yearMonth = :yearMonth AND vehicleId = :vehicleId LIMIT 1")
    suspend fun getMonthlyApproval(yearMonth: String, vehicleId: Long): MonthlyRewardApprovalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthlyApproval(approval: MonthlyRewardApprovalEntity)
}

@Dao
interface NotificationDeliveryDao {
    @Query("SELECT * FROM notification_delivery_records ORDER BY createdAtMs DESC LIMIT 300")
    fun observeAllDeliveryRecords(): Flow<List<NotificationDeliveryRecordEntity>>

    @Query("SELECT * FROM notification_delivery_records WHERE deliveryStatus IN ('QUEUED_OFFLINE', 'FAILED', 'RETRYING') ORDER BY createdAtMs ASC")
    suspend fun getPendingOfflineDeliveries(): List<NotificationDeliveryRecordEntity>

    @Query("SELECT * FROM notification_delivery_records WHERE dedupKey = :dedupKey LIMIT 1")
    suspend fun getByDedupKey(dedupKey: String): NotificationDeliveryRecordEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(record: NotificationDeliveryRecordEntity): Long

    @Update
    suspend fun update(record: NotificationDeliveryRecordEntity)
}
