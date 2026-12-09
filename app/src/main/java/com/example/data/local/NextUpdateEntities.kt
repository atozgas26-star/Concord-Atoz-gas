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
 * Per-user customizable dashboard layout (Module 5).
 * Stored strictly separately from business transactions so UI personalization never touches stock or permissions.
 */
@Entity(tableName = "user_dashboard_layouts")
data class UserDashboardLayoutEntity(
    @PrimaryKey val userId: Long,
    val role: String, // ADMIN or STAFF (Owner View is strictly read-only)
    val orderedWidgetKeysCsv: String,
    val hiddenWidgetKeysCsv: String = "",
    val layoutStyle: String = "STANDARD", // STANDARD, COMPACT, FOCUS
    val pinnedQuickActionsCsv: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Admin-configurable Sad Empty Cylinder Reminder settings (Module 7).
 */
@Entity(tableName = "sad_empty_reminder_config")
data class SadEmptyReminderConfigEntity(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = true,
    val frequencyHours: Int = 24,
    val enableWhereIsEmpty: Boolean = true,
    val enableDontForget: Boolean = true,
    val enableStillMissing: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val updatedBy: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Deduplicated Sad Empty Cylinder Reminder delivery & clearance log (Module 7).
 */
@Entity(
    tableName = "sad_empty_reminder_logs",
    indices = [
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["customerKey"]),
        Index(value = ["targetStaffId"]),
        Index(value = ["isCleared"])
    ]
)
data class SadEmptyReminderLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dedupeKey: String,
    val customerKey: String,
    val customerName: String,
    val brandTag: String = "", // Arab Gas / Emirates Gas / Industrial
    val pendingCount: Int,
    val templateType: String, // WHERE_IS_EMPTY, DONT_FORGET, STILL_MISSING
    val title: String,
    val message: String,
    val languageCode: String = "en",
    val targetStaffId: Long = 0L,
    val isCleared: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val clearedAtMs: Long = 0L
)

/**
 * Live and historical Staff GPS points recorded transparently during authorized duty hours (Module 9).
 */
@Entity(
    tableName = "staff_gps_locations",
    indices = [
        Index(value = ["pointKey"], unique = true),
        Index(value = ["staffId", "businessDate"]),
        Index(value = ["recordedAtMs"]),
        Index(value = ["vehicleId"])
    ]
)
data class StaffGpsLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pointKey: String,
    val staffId: Long,
    val staffName: String,
    val employeeCode: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val businessDate: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val speedMps: Float = 0f,
    val bearing: Float = 0f,
    val dutyStatus: String = "ON_DUTY",
    val deliveryStatus: String = "ACTIVE_ROUTE",
    val trackingState: String = "LIVE", // LIVE, SIGNAL_UNAVAILABLE, OFFLINE, PERMISSION_OR_ERROR
    val provider: String = "GPS",
    val recordedAtMs: Long = System.currentTimeMillis()
)

/**
 * Transparent duty-hours location tracking session ledger (start/stop timestamps & privacy acknowledgement).
 */
@Entity(
    tableName = "staff_tracking_sessions",
    indices = [
        Index(value = ["sessionKey"], unique = true),
        Index(value = ["staffId", "businessDate"])
    ]
)
data class StaffTrackingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionKey: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val businessDate: String,
    val isActive: Boolean = false,
    val startedAtMs: Long = 0L,
    val stoppedAtMs: Long = 0L,
    val stopReason: String = "",
    val continueDuringLunch: Boolean = false,
    val lastHeartbeatMs: Long = 0L,
    val lastTrackingState: String = "OFFLINE", // LIVE, SIGNAL_UNAVAILABLE, OFFLINE, PERMISSION_OR_ERROR
    val privacyNoticeAcknowledgedAtMs: Long = 0L
)

/**
 * Admin-configurable GPS Fleet Tracking & UAE Privacy Retention configuration (Module 9).
 */
@Entity(tableName = "gps_tracking_config")
data class GpsTrackingConfigEntity(
    @PrimaryKey val id: Int = 1,
    val trackingEnabledDuringDuty: Boolean = true,
    val continueThroughLunchBreak: Boolean = false,
    val updateIntervalSeconds: Int = 30,
    val staleThresholdMinutes: Int = 5,
    val offlineAlertMinutes: Int = 15,
    val retentionDays: Int = 90,
    val updatedBy: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Deduplicated GPS / Connectivity alerts for Admin & Owner monitoring (Module 9F).
 */
@Entity(
    tableName = "gps_connectivity_alerts",
    indices = [
        Index(value = ["alertKey"], unique = true),
        Index(value = ["staffId"]),
        Index(value = ["isResolved"])
    ]
)
data class GpsConnectivityAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val alertKey: String,
    val staffId: Long,
    val staffName: String,
    val vehicleName: String = "",
    val alertType: String, // GPS_DISABLED, PERMISSION_REVOKED, INTERNET_OFFLINE, STALE_NO_UPDATE, UNEXPECTED_STOP
    val message: String,
    val isResolved: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val resolvedAtMs: Long = 0L
)

@Dao
interface NextUpdateDao {
    // --- Dashboard Customization ---
    @Query("SELECT * FROM user_dashboard_layouts WHERE userId = :userId LIMIT 1")
    fun observeDashboardLayout(userId: Long): Flow<UserDashboardLayoutEntity?>

    @Query("SELECT * FROM user_dashboard_layouts WHERE userId = :userId LIMIT 1")
    suspend fun getDashboardLayoutOnce(userId: Long): UserDashboardLayoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDashboardLayout(entity: UserDashboardLayoutEntity)

    @Query("DELETE FROM user_dashboard_layouts WHERE userId = :userId")
    suspend fun deleteDashboardLayout(userId: Long)

    // --- Sad Empty Cylinder Reminders ---
    @Query("SELECT * FROM sad_empty_reminder_config WHERE id = 1 LIMIT 1")
    fun observeSadReminderConfig(): Flow<SadEmptyReminderConfigEntity?>

    @Query("SELECT * FROM sad_empty_reminder_config WHERE id = 1 LIMIT 1")
    suspend fun getSadReminderConfigOnce(): SadEmptyReminderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSadReminderConfig(config: SadEmptyReminderConfigEntity)

    @Query("SELECT * FROM sad_empty_reminder_logs WHERE isCleared = 0 ORDER BY createdAtMs DESC")
    fun observeActiveSadReminders(): Flow<List<SadEmptyReminderLogEntity>>

    @Query("SELECT * FROM sad_empty_reminder_logs ORDER BY createdAtMs DESC LIMIT 200")
    fun observeAllSadReminders(): Flow<List<SadEmptyReminderLogEntity>>

    @Query("SELECT * FROM sad_empty_reminder_logs WHERE dedupeKey = :dedupeKey LIMIT 1")
    suspend fun getSadReminderByDedupeKey(dedupeKey: String): SadEmptyReminderLogEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSadReminderIgnore(log: SadEmptyReminderLogEntity): Long

    @Query("UPDATE sad_empty_reminder_logs SET isCleared = 1, clearedAtMs = :clearedAtMs WHERE customerKey = :customerKey AND isCleared = 0")
    suspend fun clearSadRemindersForCustomer(customerKey: String, clearedAtMs: Long)

    // --- Live Staff GPS Locations ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGpsLocationIgnore(location: StaffGpsLocationEntity): Long

    @Query("SELECT * FROM staff_gps_locations WHERE businessDate = :businessDate ORDER BY recordedAtMs ASC")
    fun observeGpsLocationsForDate(businessDate: String): Flow<List<StaffGpsLocationEntity>>

    @Query("SELECT * FROM staff_gps_locations WHERE staffId = :staffId AND businessDate = :businessDate ORDER BY recordedAtMs ASC")
    fun observeStaffRouteForDate(staffId: Long, businessDate: String): Flow<List<StaffGpsLocationEntity>>

    @Query("SELECT * FROM staff_gps_locations WHERE staffId = :staffId AND businessDate = :businessDate ORDER BY recordedAtMs ASC")
    suspend fun getStaffRouteForDateOnce(staffId: Long, businessDate: String): List<StaffGpsLocationEntity>

    @Query("SELECT * FROM staff_gps_locations ORDER BY recordedAtMs DESC LIMIT 500")
    fun observeRecentGpsLocations(): Flow<List<StaffGpsLocationEntity>>

    @Query("SELECT * FROM staff_gps_locations WHERE staffId = :staffId ORDER BY recordedAtMs DESC LIMIT 1")
    suspend fun getLatestLocationForStaff(staffId: Long): StaffGpsLocationEntity?

    @Query("DELETE FROM staff_gps_locations WHERE recordedAtMs < :cutoffMs")
    suspend fun purgeExpiredGpsLocations(cutoffMs: Long): Int

    // --- Tracking Sessions ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackingSession(session: StaffTrackingSessionEntity)

    @Query("SELECT * FROM staff_tracking_sessions WHERE businessDate = :businessDate ORDER BY lastHeartbeatMs DESC")
    fun observeTrackingSessionsForDate(businessDate: String): Flow<List<StaffTrackingSessionEntity>>

    @Query("SELECT * FROM staff_tracking_sessions WHERE staffId = :staffId AND businessDate = :businessDate LIMIT 1")
    suspend fun getTrackingSessionOnce(staffId: Long, businessDate: String): StaffTrackingSessionEntity?

    @Query("SELECT * FROM staff_gps_locations ORDER BY recordedAtMs DESC LIMIT 1000")
    suspend fun getAllGpsLocationsOnce(): List<StaffGpsLocationEntity>

    @Query("SELECT * FROM staff_tracking_sessions ORDER BY lastHeartbeatMs DESC LIMIT 200")
    suspend fun getAllTrackingSessionsOnce(): List<StaffTrackingSessionEntity>

    @Query("SELECT * FROM staff_tracking_sessions WHERE staffId = :staffId AND businessDate = :businessDate LIMIT 1")
    fun observeStaffTrackingSession(staffId: Long, businessDate: String): Flow<StaffTrackingSessionEntity?>

    // --- GPS Config ---
    @Query("SELECT * FROM gps_tracking_config WHERE id = 1 LIMIT 1")
    fun observeGpsConfig(): Flow<GpsTrackingConfigEntity?>

    @Query("SELECT * FROM gps_tracking_config WHERE id = 1 LIMIT 1")
    suspend fun getGpsConfigOnce(): GpsTrackingConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGpsConfig(config: GpsTrackingConfigEntity)

    // --- GPS Connectivity Alerts ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGpsAlertIgnore(alert: GpsConnectivityAlertEntity): Long

    @Query("SELECT * FROM gps_connectivity_alerts WHERE isResolved = 0 ORDER BY createdAtMs DESC")
    fun observeOpenGpsAlerts(): Flow<List<GpsConnectivityAlertEntity>>

    @Query("UPDATE gps_connectivity_alerts SET isResolved = 1, resolvedAtMs = :resolvedAtMs WHERE staffId = :staffId AND isResolved = 0")
    suspend fun resolveGpsAlertsForStaff(staffId: Long, resolvedAtMs: Long)
}
