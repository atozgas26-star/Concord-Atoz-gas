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
 * C&A GAS – ESSENTIAL BUSINESS INTELLIGENCE & SECURITY UPGRADE (v11.2.0 / Room v32)
 *
 * Non-destructive additive entities supporting:
 * - Feature 1: Smart Theft & Anomaly Detection ([SmartAnomalyAlertEntity]) — anomalies require Admin investigation & confirmation.
 * - Feature 3: Daily Stock Reconciliation ([DailyStockReconciliationEntity]) — Store & Vehicle Full/Empty reconciliation with Admin verification.
 * - Feature 5: Smart Low Stock Alert Thresholds ([SmartLowStockThresholdEntity]) — Admin-configurable min Full & Empty levels for Brands, Categories, and Products.
 * - Feature 7: Secure Smart Audit Log ([CentralSmartAuditLogEntity]) — strictly APPEND-ONLY (NO update, NO delete).
 */

object SmartAnomalyType {
    const val DUPLICATE_QR = "DUPLICATE_QR"
    const val UNAUTHORIZED_TRANSFER = "UNAUTHORIZED_TRANSFER"
    const val QR_PRODUCT_MISMATCH = "QR_PRODUCT_MISMATCH"
    const val UNEXPECTED_VEHICLE_STOCK_DROP = "UNEXPECTED_VEHICLE_STOCK_DROP"
    const val UNUSUAL_FULL_EMPTY_MOVEMENT = "UNUSUAL_FULL_EMPTY_MOVEMENT"
    const val UNAUTHORIZED_MANUAL_ADJUSTMENT = "UNAUTHORIZED_MANUAL_ADJUSTMENT"
    const val REPEATED_SUSPICIOUS_OPS = "REPEATED_SUSPICIOUS_OPS"

    fun labelOf(type: String): String = when (type) {
        DUPLICATE_QR -> "Duplicate QR Scan"
        UNAUTHORIZED_TRANSFER -> "Unauthorized Cylinder Transfer"
        QR_PRODUCT_MISMATCH -> "QR & Product Mismatch"
        UNEXPECTED_VEHICLE_STOCK_DROP -> "Unexpected Vehicle Stock Reduction"
        UNUSUAL_FULL_EMPTY_MOVEMENT -> "Unusual Full/Empty Movement"
        UNAUTHORIZED_MANUAL_ADJUSTMENT -> "Unauthorized Manual Stock Adjustment"
        REPEATED_SUSPICIOUS_OPS -> "Repeated Failed / Suspicious Operations"
        else -> type.replace('_', ' ')
    }
}

object AnomalyVerificationStatus {
    const val PENDING_INVESTIGATION = "PENDING_INVESTIGATION"
    const val UNDER_INVESTIGATION = "UNDER_INVESTIGATION"
    const val CONFIRMED_ISSUE = "CONFIRMED_ISSUE"
    const val DISMISSED_FALSE_POSITIVE = "DISMISSED_FALSE_POSITIVE"

    fun labelOf(status: String): String = when (status) {
        PENDING_INVESTIGATION -> "Pending Admin Investigation"
        UNDER_INVESTIGATION -> "Under Investigation"
        CONFIRMED_ISSUE -> "Confirmed Issue"
        DISMISSED_FALSE_POSITIVE -> "Dismissed (Not Theft)"
        else -> status
    }
}

object ReconciliationVerificationStatus {
    const val PENDING_ADMIN_VERIFICATION = "PENDING_ADMIN_VERIFICATION"
    const val ADMIN_VERIFIED_MATCH = "ADMIN_VERIFIED_MATCH"
    const val ADMIN_VERIFIED_DISCREPANCY = "ADMIN_VERIFIED_DISCREPANCY"
}

object LowStockThresholdScope {
    const val BRAND = "BRAND"
    const val CATEGORY = "CATEGORY"
    const val PRODUCT = "PRODUCT"
}

@Entity(
    tableName = "smart_anomaly_alerts",
    indices = [
        Index(value = ["alertKey"], unique = true),
        Index(value = ["alertType"]),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"]),
        Index(value = ["verificationStatus"]),
        Index(value = ["timestampMs"])
    ]
)
data class SmartAnomalyAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val alertKey: String,
    val alertType: String,
    val severity: String = "HIGH", // CRITICAL, HIGH, MEDIUM
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val qrSerialNumber: String = "",
    val productName: String = "",
    val gasCategory: String = "",
    val previousStockSummary: String = "",
    val currentStockSummary: String = "",
    val details: String,
    val verificationStatus: String = AnomalyVerificationStatus.PENDING_INVESTIGATION,
    val verifiedByAdminId: Long = 0L,
    val verifiedByAdminName: String = "",
    val investigationNotes: String = "",
    val verifiedAtMs: Long = 0L
)

@Entity(
    tableName = "daily_stock_reconciliations",
    indices = [
        Index(value = ["reconciliationKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["scope"]),
        Index(value = ["vehicleId"]),
        Index(value = ["hasDiscrepancy"]),
        Index(value = ["verificationStatus"]),
        Index(value = ["timestampMs"])
    ]
)
data class DailyStockReconciliationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val reconciliationKey: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val scope: String, // MAIN_STORE or VEHICLE
    val vehicleId: Long = 0L,
    val vehicleName: String = "Main Store",
    val groupType: String, // PRODUCT, CATEGORY, BRAND
    val groupName: String,
    val gasCategory: String = "",
    val brandName: String = "",
    val openingFull: Int = 0,
    val receivedFull: Int = 0,
    val transfersInFull: Int = 0,
    val deliveriesFull: Int = 0,
    val transfersOutFull: Int = 0,
    val expectedClosingFull: Int = 0,
    val recordedClosingFull: Int = 0,
    val discrepancyFull: Int = 0,
    val openingEmpty: Int = 0,
    val receivedEmpty: Int = 0,
    val transfersInEmpty: Int = 0,
    val deliveriesEmpty: Int = 0,
    val transfersOutEmpty: Int = 0,
    val expectedClosingEmpty: Int = 0,
    val recordedClosingEmpty: Int = 0,
    val discrepancyEmpty: Int = 0,
    val hasDiscrepancy: Boolean = false,
    val verificationStatus: String = ReconciliationVerificationStatus.PENDING_ADMIN_VERIFICATION,
    val verifiedByAdminId: Long = 0L,
    val verifiedByAdminName: String = "",
    val verificationNotes: String = "",
    val verifiedAtMs: Long = 0L
)

@Entity(
    tableName = "smart_low_stock_thresholds",
    indices = [
        Index(value = ["thresholdKey"], unique = true),
        Index(value = ["scopeType"]),
        Index(value = ["productId"])
    ]
)
data class SmartLowStockThresholdEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val thresholdKey: String,
    val scopeType: String, // BRAND, CATEGORY, PRODUCT
    val targetName: String,
    val gasCategory: String = "",
    val productId: Long = 0L,
    val minFullQty: Int = 5,
    val minEmptyQty: Int = 3,
    val isEnabled: Boolean = true,
    val updatedByAdminId: Long = 0L,
    val updatedByAdminName: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * STRICTLY APPEND-ONLY SECURE SMART AUDIT LOG (Feature 7).
 * No @Update and no @Delete queries exist in [BusinessIntelligenceSecurityDao].
 */
@Entity(
    tableName = "central_smart_audit_logs",
    indices = [
        Index(value = ["auditKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["userId"]),
        Index(value = ["userRole"]),
        Index(value = ["actionPerformed"]),
        Index(value = ["qrSerialNumber"]),
        Index(value = ["timestampMs"])
    ]
)
data class CentralSmartAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val auditKey: String,
    val userId: Long,
    val userName: String,
    val userRole: String,
    val actionPerformed: String,
    val qrSerialNumber: String = "",
    val productName: String = "",
    val gasCategory: String = "",
    val vehicleName: String = "",
    val customerName: String = "",
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val previousValue: String = "",
    val newValue: String = "",
    val transactionRef: String = "",
    val verificationStatus: String = "RECORDED"
)

@Dao
interface BusinessIntelligenceSecurityDao {
    // --- Feature 1: Smart Theft & Anomaly Detection (NO DELETE) ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAnomalyAlertIgnore(alert: SmartAnomalyAlertEntity): Long

    @Query("SELECT * FROM smart_anomaly_alerts ORDER BY timestampMs DESC LIMIT 500")
    fun observeAnomalyAlerts(): Flow<List<SmartAnomalyAlertEntity>>

    @Query("SELECT * FROM smart_anomaly_alerts ORDER BY timestampMs DESC")
    suspend fun getAllAnomalyAlertsOnce(): List<SmartAnomalyAlertEntity>

    @Query("SELECT * FROM smart_anomaly_alerts WHERE id = :id LIMIT 1")
    suspend fun getAnomalyAlertById(id: Long): SmartAnomalyAlertEntity?

    @Query(
        """
        UPDATE smart_anomaly_alerts
        SET verificationStatus = :status,
            verifiedByAdminId = :adminId,
            verifiedByAdminName = :adminName,
            investigationNotes = :notes,
            verifiedAtMs = :verifiedAtMs
        WHERE id = :alertId
        """
    )
    suspend fun updateAnomalyVerificationByAdmin(
        alertId: Long,
        status: String,
        adminId: Long,
        adminName: String,
        notes: String,
        verifiedAtMs: Long
    )

    // --- Feature 3: Daily Stock Reconciliation (NO DELETE) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReconciliation(entry: DailyStockReconciliationEntity): Long

    @Query("SELECT * FROM daily_stock_reconciliations ORDER BY businessDate DESC, scope ASC, vehicleName ASC, groupName ASC")
    fun observeAllReconciliations(): Flow<List<DailyStockReconciliationEntity>>

    @Query("SELECT * FROM daily_stock_reconciliations WHERE businessDate = :businessDate ORDER BY scope ASC, vehicleName ASC, groupName ASC")
    suspend fun getReconciliationsForDateOnce(businessDate: String): List<DailyStockReconciliationEntity>

    @Query("SELECT * FROM daily_stock_reconciliations WHERE reconciliationKey = :key LIMIT 1")
    suspend fun getReconciliationByKey(key: String): DailyStockReconciliationEntity?

    @Query(
        """
        UPDATE daily_stock_reconciliations
        SET verificationStatus = :status,
            verifiedByAdminId = :adminId,
            verifiedByAdminName = :adminName,
            verificationNotes = :notes,
            verifiedAtMs = :verifiedAtMs
        WHERE reconciliationKey = :reconciliationKey
        """
    )
    suspend fun verifyReconciliationByAdmin(
        reconciliationKey: String,
        status: String,
        adminId: Long,
        adminName: String,
        notes: String,
        verifiedAtMs: Long
    )

    // --- Feature 5: Smart Low Stock Thresholds ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertThresholdIgnore(threshold: SmartLowStockThresholdEntity): Long

    @Update
    suspend fun updateThreshold(threshold: SmartLowStockThresholdEntity)

    @Query("SELECT * FROM smart_low_stock_thresholds ORDER BY scopeType ASC, targetName ASC")
    fun observeLowStockThresholds(): Flow<List<SmartLowStockThresholdEntity>>

    @Query("SELECT * FROM smart_low_stock_thresholds ORDER BY scopeType ASC, targetName ASC")
    suspend fun getAllLowStockThresholdsOnce(): List<SmartLowStockThresholdEntity>

    @Query("SELECT * FROM smart_low_stock_thresholds WHERE thresholdKey = :key LIMIT 1")
    suspend fun getThresholdByKey(key: String): SmartLowStockThresholdEntity?

    // --- Feature 7: Centralized Append-Only Secure Smart Audit Log (NO UPDATE, NO DELETE!) ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendCentralAuditLog(entry: CentralSmartAuditLogEntity): Long

    @Query("SELECT * FROM central_smart_audit_logs ORDER BY timestampMs DESC LIMIT 1000")
    fun observeCentralAuditLogs(): Flow<List<CentralSmartAuditLogEntity>>

    @Query("SELECT * FROM central_smart_audit_logs ORDER BY timestampMs DESC")
    suspend fun getAllCentralAuditLogsOnce(): List<CentralSmartAuditLogEntity>

    @Query("SELECT * FROM central_smart_audit_logs WHERE auditKey = :auditKey LIMIT 1")
    suspend fun getCentralAuditByKey(auditKey: String): CentralSmartAuditLogEntity?
}
