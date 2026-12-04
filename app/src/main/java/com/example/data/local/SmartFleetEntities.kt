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
 * C&A GAS SMART FLEET & STAFF MANAGEMENT SYSTEM 3.0 — Room Persistence Entities & DAO (DB v18).
 * Strictly additive tables so all existing C&A GAS v1–v17 tables, PINs, stock, transactions,
 * and historical records remain 100% preserved and backward-compatible.
 */

@Entity(tableName = "fleet_vehicle_profiles")
data class FleetVehicleProfileEntity(
    @PrimaryKey val vehicleId: Long,
    val registrationNumber: String = "",
    val vehicleStatus: String = "AVAILABLE", // AVAILABLE, MOVING, ON_DELIVERY, STATIONARY, OFFLINE, MAINTENANCE, EMERGENCY
    val insuranceExpiryDate: String = "",    // YYYY-MM-DD
    val registrationExpiryDate: String = "", // YYYY-MM-DD
    val odometerKm: Double = 0.0,
    val nextServiceDueDate: String = "",     // YYYY-MM-DD
    val nextServiceOdometerKm: Double = 0.0,
    val telematicsHardwareConnected: Boolean = false,
    val notes: String = "",
    val updatedBy: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fleet_geofences",
    indices = [Index(value = ["zoneKey"], unique = true)]
)
data class FleetGeofenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val zoneKey: String,
    val name: String,
    val zoneType: String = "AUTHORIZED_DELIVERY", // COMPANY_STORE, AUTHORIZED_DELIVERY, RESTRICTED
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double = 250.0,
    val isActive: Boolean = true,
    val cooldownMinutes: Int = 10,
    val createdBy: String = "Admin",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fleet_geofence_events",
    indices = [
        Index(value = ["eventKey"], unique = true),
        Index(value = ["geofenceId", "staffId"]),
        Index(value = ["recordedAtMs"])
    ]
)
data class FleetGeofenceEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventKey: String,
    val geofenceId: Long,
    val geofenceName: String,
    val zoneType: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val eventType: String, // ENTER, EXIT
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "fleet_dispatch_assignments",
    indices = [
        Index(value = ["assignmentKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["assignedStaffId"]),
        Index(value = ["status"])
    ]
)
data class FleetDispatchAssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val assignmentKey: String,
    val businessDate: String,
    val customerName: String,
    val customerPhone: String = "",
    val customerAddress: String = "",
    val customerLat: Double? = null,
    val customerLng: Double? = null,
    val productSummary: String,
    val priority: String = "NORMAL", // LOW, NORMAL, HIGH, URGENT
    val sequenceOrder: Int = 1,
    val assignedStaffId: Long = 0L,
    val assignedStaffName: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val status: String = "PENDING", // PENDING, IN_TRANSIT, COMPLETED, FAILED, RETURN_TO_STORE
    val proofPhotoUri: String = "",
    val signaturePointsJson: String = "",
    val customerOtpCode: String = "",
    val customerOtpVerified: Boolean = false,
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val completedAtMs: Long = 0L,
    val failedReason: String = "",
    val customerFeedback: String = "",
    val customerRating: Int = 0, // 0 = unrated, 1..5
    val linkedStockTxRef: String = "",
    val notes: String = "",
    val createdBy: String = "Admin",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "fleet_fuel_entries",
    indices = [
        Index(value = ["entryKey"], unique = true),
        Index(value = ["vehicleId"]),
        Index(value = ["businessDate"])
    ]
)
data class FleetFuelEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryKey: String,
    val businessDate: String,
    val vehicleId: Long,
    val vehicleName: String,
    val staffId: Long = 0L,
    val staffName: String = "",
    val liters: Double,
    val totalAed: Double,
    val pricePerLiterAed: Double,
    val odometerKm: Double,
    val receiptUri: String = "",
    val notes: String = "",
    val recordedBy: String = "",
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "fleet_maintenance_records",
    indices = [
        Index(value = ["recordKey"], unique = true),
        Index(value = ["vehicleId"]),
        Index(value = ["status"])
    ]
)
data class FleetMaintenanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recordKey: String,
    val businessDate: String,
    val vehicleId: Long,
    val vehicleName: String,
    val recordType: String, // SCHEDULED_SERVICE, REPAIR, BREAKDOWN, INSPECTION
    val title: String,
    val notes: String = "",
    val costAed: Double = 0.0,
    val odometerKm: Double = 0.0,
    val nextDueDate: String = "",
    val status: String = "OPEN", // OPEN, IN_PROGRESS, COMPLETED
    val checklistPassed: Boolean = true,
    val recordedBy: String = "",
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "fleet_expenses",
    indices = [
        Index(value = ["expenseKey"], unique = true),
        Index(value = ["vehicleId"]),
        Index(value = ["businessDate"]),
        Index(value = ["category"])
    ]
)
data class FleetExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val expenseKey: String,
    val businessDate: String,
    val vehicleId: Long,
    val vehicleName: String,
    val category: String, // FUEL, MAINTENANCE, REPAIR, INSURANCE, REGISTRATION, OTHER
    val amountAed: Double,
    val description: String,
    val receiptUri: String = "",
    val recordedBy: String = "",
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "fleet_incidents",
    indices = [
        Index(value = ["incidentKey"], unique = true),
        Index(value = ["status"]),
        Index(value = ["severity"]),
        Index(value = ["staffId"])
    ]
)
data class FleetIncidentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val incidentKey: String,
    val businessDate: String,
    val incidentType: String, // SOS_EMERGENCY, ACCIDENT, BREAKDOWN, SPEED_ALERT, SAFETY_CHECKIN
    val severity: String = "CRITICAL", // CRITICAL, HIGH, MEDIUM
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float = 0f,
    val notes: String = "",
    val photoUri: String = "",
    val status: String = "OPEN", // OPEN, ACKNOWLEDGED, RESOLVED
    val acknowledgedBy: String = "",
    val acknowledgedAtMs: Long = 0L,
    val resolvedBy: String = "",
    val resolvedAtMs: Long = 0L,
    val resolutionNotes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "fleet_shift_handovers",
    indices = [
        Index(value = ["handoverKey"], unique = true),
        Index(value = ["staffId", "businessDate"])
    ]
)
data class FleetShiftHandoverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val handoverKey: String,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val startShiftLat: Double? = null,
    val startShiftLng: Double? = null,
    val endShiftLat: Double? = null,
    val endShiftLng: Double? = null,
    val vehicleHandoverConfirmed: Boolean = false,
    val driverSafetyChecklistPassed: Boolean = false,
    val cylinderLoadSafetyPassed: Boolean = false,
    val odometerStartKm: Double = 0.0,
    val odometerEndKm: Double = 0.0,
    val handoverNotes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fleet_smart_notifications",
    indices = [
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["priority"]),
        Index(value = ["isRead"]),
        Index(value = ["createdAtMs"])
    ]
)
data class FleetSmartNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dedupeKey: String,
    val priority: String, // CRITICAL, HIGH, MEDIUM, LOW
    val category: String, // SOS_EMERGENCY, ACCIDENT, GPS_STOPPED, BREAKDOWN, DELIVERY_DELAY, ROUTE_DEVIATION, GEOFENCE, MAINTENANCE_DUE, INSURANCE_EXPIRY, REGISTRATION_EXPIRY, SPOOFING_RISK
    val title: String,
    val message: String,
    val targetRole: String = "ALL", // ALL, ADMIN_OWNER, STAFF
    val targetStaffId: Long = 0L,
    val vehicleId: Long = 0L,
    val isRead: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "fleet_settings")
data class FleetSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val storeName: String = "C&A GAS Main Store — Umm Al Quwain",
    val storeLat: Double = 25.5647,
    val storeLng: Double = 55.5552,
    val movingIntervalSeconds: Int = 30,
    val stationaryIntervalSeconds: Int = 180,
    val prolongedStopMinutes: Int = 20,
    val routeDeviationMeters: Int = 500,
    val speedAlertKmh: Int = 100,
    val minAccuracyMeters: Float = 65f,
    val geofenceCooldownMinutes: Int = 10,
    val requireCustomerOtp: Boolean = false,
    val emergencyContactPrimary: String = "+971 6 765 0000",
    val emergencyContactPolice: String = "999",
    val emergencyContactCivilDefense: String = "997",
    val retentionDays: Int = 90,
    val updatedBy: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "offline_gps_sync_queue",
    indices = [
        Index(value = ["pointKey"], unique = true),
        Index(value = ["syncedToCloud"]),
        Index(value = ["staffId", "businessDate"]),
        Index(value = ["recordedAtMs"])
    ]
)
data class OfflineGpsSyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pointKey: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val businessDate: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val speedMps: Float = 0f,
    val bearing: Float = 0f,
    val batteryPercent: Int = -1, // -1 = unavailable
    val isMockLocation: Boolean = false,
    val eventTrigger: String = "PERIODIC", // PERIODIC, DELIVERY, GEOFENCE, SOS, SHIFT
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false,
    val syncedAtMs: Long = 0L
)

@Dao
interface SmartFleetDao {
    // --- Vehicle Profiles ---
    @Query("SELECT * FROM fleet_vehicle_profiles ORDER BY vehicleId ASC")
    fun observeVehicleProfiles(): Flow<List<FleetVehicleProfileEntity>>

    @Query("SELECT * FROM fleet_vehicle_profiles ORDER BY vehicleId ASC")
    suspend fun getVehicleProfilesOnce(): List<FleetVehicleProfileEntity>

    @Query("SELECT * FROM fleet_vehicle_profiles WHERE vehicleId = :vehicleId LIMIT 1")
    suspend fun getVehicleProfileById(vehicleId: Long): FleetVehicleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicleProfile(profile: FleetVehicleProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVehicleProfilesIgnore(profiles: List<FleetVehicleProfileEntity>)

    // --- Geofences & Events ---
    @Query("SELECT * FROM fleet_geofences ORDER BY id ASC")
    fun observeGeofences(): Flow<List<FleetGeofenceEntity>>

    @Query("SELECT * FROM fleet_geofences WHERE isActive = 1")
    suspend fun getActiveGeofencesOnce(): List<FleetGeofenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGeofence(geofence: FleetGeofenceEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGeofenceIgnore(geofence: FleetGeofenceEntity): Long

    @Query("DELETE FROM fleet_geofences WHERE id = :id")
    suspend fun deleteGeofenceById(id: Long)

    @Query("SELECT * FROM fleet_geofence_events ORDER BY recordedAtMs DESC LIMIT 200")
    fun observeGeofenceEvents(): Flow<List<FleetGeofenceEventEntity>>

    @Query("SELECT * FROM fleet_geofence_events WHERE geofenceId = :geofenceId AND staffId = :staffId ORDER BY recordedAtMs DESC LIMIT 1")
    suspend fun getLatestGeofenceEvent(geofenceId: Long, staffId: Long): FleetGeofenceEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGeofenceEventIgnore(event: FleetGeofenceEventEntity): Long

    // --- Dispatch Assignments & Delivery Proof ---
    @Query("SELECT * FROM fleet_dispatch_assignments ORDER BY businessDate DESC, sequenceOrder ASC, createdAtMs DESC")
    fun observeAllDispatches(): Flow<List<FleetDispatchAssignmentEntity>>

    @Query("SELECT * FROM fleet_dispatch_assignments WHERE businessDate = :businessDate ORDER BY sequenceOrder ASC, createdAtMs DESC")
    fun observeDispatchesForDate(businessDate: String): Flow<List<FleetDispatchAssignmentEntity>>

    @Query("SELECT * FROM fleet_dispatch_assignments WHERE id = :id LIMIT 1")
    suspend fun getDispatchById(id: Long): FleetDispatchAssignmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDispatch(assignment: FleetDispatchAssignmentEntity): Long

    @Update
    suspend fun updateDispatch(assignment: FleetDispatchAssignmentEntity)

    // --- Fuel Management (AED) ---
    @Query("SELECT * FROM fleet_fuel_entries ORDER BY recordedAtMs DESC")
    fun observeFuelEntries(): Flow<List<FleetFuelEntryEntity>>

    @Query("SELECT * FROM fleet_fuel_entries WHERE vehicleId = :vehicleId ORDER BY odometerKm DESC LIMIT 2")
    suspend fun getRecentFuelEntriesForVehicle(vehicleId: Long): List<FleetFuelEntryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFuelEntryIgnore(entry: FleetFuelEntryEntity): Long

    // --- Maintenance & Inspections ---
    @Query("SELECT * FROM fleet_maintenance_records ORDER BY recordedAtMs DESC")
    fun observeMaintenanceRecords(): Flow<List<FleetMaintenanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaintenanceRecord(record: FleetMaintenanceEntity): Long

    // --- Fleet Expenses (AED) ---
    @Query("SELECT * FROM fleet_expenses ORDER BY recordedAtMs DESC")
    fun observeFleetExpenses(): Flow<List<FleetExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFleetExpenseIgnore(expense: FleetExpenseEntity): Long

    // --- Emergency & Driver Safety Incidents ---
    @Query("SELECT * FROM fleet_incidents ORDER BY createdAtMs DESC")
    fun observeIncidents(): Flow<List<FleetIncidentEntity>>

    @Query("SELECT * FROM fleet_incidents WHERE id = :id LIMIT 1")
    suspend fun getIncidentById(id: Long): FleetIncidentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIncident(incident: FleetIncidentEntity): Long

    // --- Shift & Vehicle Handovers ---
    @Query("SELECT * FROM fleet_shift_handovers WHERE businessDate = :businessDate ORDER BY updatedAtMs DESC")
    fun observeShiftHandoversForDate(businessDate: String): Flow<List<FleetShiftHandoverEntity>>

    @Query("SELECT * FROM fleet_shift_handovers WHERE staffId = :staffId AND businessDate = :businessDate LIMIT 1")
    suspend fun getShiftHandoverOnce(staffId: Long, businessDate: String): FleetShiftHandoverEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShiftHandover(handover: FleetShiftHandoverEntity)

    // --- Smart Notification Center (4 Priorities) ---
    @Query("SELECT * FROM fleet_smart_notifications ORDER BY createdAtMs DESC LIMIT 250")
    fun observeSmartNotifications(): Flow<List<FleetSmartNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSmartNotificationIgnore(notification: FleetSmartNotificationEntity): Long

    @Query("UPDATE fleet_smart_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: Long)

    @Query("UPDATE fleet_smart_notifications SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllNotificationsRead()

    // --- Fleet Settings ---
    @Query("SELECT * FROM fleet_settings WHERE id = 1 LIMIT 1")
    fun observeFleetSettings(): Flow<FleetSettingsEntity?>

    @Query("SELECT * FROM fleet_settings WHERE id = 1 LIMIT 1")
    suspend fun getFleetSettingsOnce(): FleetSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFleetSettings(settings: FleetSettingsEntity)

    // --- Offline GPS Sync Queue ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOfflineGpsIgnore(item: OfflineGpsSyncQueueEntity): Long

    @Query("SELECT * FROM offline_gps_sync_queue WHERE syncedToCloud = 0 ORDER BY recordedAtMs ASC LIMIT 250")
    suspend fun getPendingOfflineGpsOnce(): List<OfflineGpsSyncQueueEntity>

    @Query("SELECT COUNT(*) FROM offline_gps_sync_queue WHERE syncedToCloud = 0")
    fun observePendingOfflineGpsCount(): Flow<Int>

    @Query("SELECT * FROM offline_gps_sync_queue WHERE staffId = :staffId ORDER BY recordedAtMs DESC LIMIT 1")
    suspend fun getLatestTelemetryForStaff(staffId: Long): OfflineGpsSyncQueueEntity?

    @Query("SELECT * FROM offline_gps_sync_queue WHERE businessDate = :businessDate ORDER BY recordedAtMs ASC")
    fun observeTelemetryForDate(businessDate: String): Flow<List<OfflineGpsSyncQueueEntity>>

    @Query("UPDATE offline_gps_sync_queue SET syncedToCloud = 1, syncedAtMs = :syncedAtMs WHERE pointKey IN (:pointKeys)")
    suspend fun markOfflineGpsSynced(pointKeys: List<String>, syncedAtMs: Long)

    @Query("DELETE FROM offline_gps_sync_queue WHERE syncedToCloud = 1 AND recordedAtMs < :cutoffMs")
    suspend fun purgeSyncedOfflineGps(cutoffMs: Long): Int
}
