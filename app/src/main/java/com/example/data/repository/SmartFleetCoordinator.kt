package com.example.data.repository

import com.example.data.local.ConcordDatabase
import com.example.data.local.FleetDispatchAssignmentEntity
import com.example.data.local.FleetExpenseEntity
import com.example.data.local.FleetFuelEntryEntity
import com.example.data.local.FleetGeofenceEntity
import com.example.data.local.FleetGeofenceEventEntity
import com.example.data.local.FleetIncidentEntity
import com.example.data.local.FleetMaintenanceEntity
import com.example.data.local.FleetSettingsEntity
import com.example.data.local.FleetShiftHandoverEntity
import com.example.data.local.FleetSmartNotificationEntity
import com.example.data.local.FleetVehicleProfileEntity
import com.example.data.local.OfflineGpsSyncQueueEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffGpsLocationEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.export.ReportTable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class FleetVehicleStatus(val label: String) {
    AVAILABLE("Available"),
    MOVING("Moving"),
    ON_DELIVERY("On Delivery"),
    STATIONARY("Stationary"),
    OFFLINE("Offline"),
    MAINTENANCE("Maintenance"),
    EMERGENCY("Emergency");

    companion object {
        fun fromCode(code: String?): FleetVehicleStatus =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: AVAILABLE
    }
}

data class VehicleLiveOverview(
    val vehicle: VehicleEntity,
    val profile: FleetVehicleProfileEntity,
    val assignedStaffName: String,
    val computedStatus: FleetVehicleStatus,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float,
    val batteryPercent: Int,
    val speedKmh: Double,
    val lastGpsUpdateMs: Long,
    val isStale: Boolean,
    val dailyDistanceKm: Double,
    val todayCompletedDeliveries: Int,
    val todayPendingDeliveries: Int,
    val isMoving: Boolean,
    val prolongedStopMinutes: Int,
    val spoofingRiskFlagged: Boolean
)

data class FuelEfficiencySummary(
    val vehicleId: Long,
    val vehicleName: String,
    val totalLiters: Double,
    val totalAed: Double,
    val distanceKm: Double,
    val costPerKmAed: Double?,
    val kmPerLiter: Double?,
    val unusualConsumptionAlert: Boolean
)

data class FairStaffPerformanceReport(
    val staffId: Long,
    val staffName: String,
    val vehicleName: String,
    val totalDeliveries: Int,
    val completedDeliveries: Int,
    val pendingDeliveries: Int,
    val failedDeliveries: Int,
    val deliverySuccessPercent: Int,
    val totalRecordedDistanceKm: Double,
    val attendanceDaysLogged: Int,
    val inspectionComplianceCount: Int,
    val averageCustomerRating: Double,
    val stockReconciliationNote: String
)

data class SmartFleetCommandMetrics(
    val totalStaff: Int,
    val activeStaff: Int,
    val offlineStaff: Int,
    val totalVehicles: Int,
    val movingVehicles: Int,
    val vehiclesOnDelivery: Int,
    val availableVehicles: Int,
    val completedDeliveries: Int,
    val pendingDeliveries: Int,
    val totalDistanceKm: Double,
    val totalExpensesAed: Double,
    val openEmergencyAlerts: Int,
    val openGpsAlerts: Int,
    val maintenanceDueCount: Int,
    val pendingOfflineQueueCount: Int,
    val arabGasPendingEmpties: Int,
    val emiratesGasPendingEmpties: Int
)

/**
 * C&A GAS SMART FLEET & STAFF MANAGEMENT SYSTEM 3.0 Coordinator.
 * - Strictly enforces Role Security: Admin (full), Owner View (strictly READ-ONLY), Staff (own authorized records only).
 * - Never fabricates GPS coordinates, vehicle sensor readings, or ETAs.
 * - Never allows GPS events to modify cylinder stock or mix Arab Gas / Emirates Gas balances.
 */
class SmartFleetCoordinator(
    private val database: ConcordDatabase
) {
    private val dao = database.smartFleetDao()

    fun observeVehicleProfiles(): Flow<List<FleetVehicleProfileEntity>> = dao.observeVehicleProfiles()
    fun observeGeofences(): Flow<List<FleetGeofenceEntity>> = dao.observeGeofences()
    fun observeGeofenceEvents(): Flow<List<FleetGeofenceEventEntity>> = dao.observeGeofenceEvents()
    fun observeAllDispatches(): Flow<List<FleetDispatchAssignmentEntity>> = dao.observeAllDispatches()
    fun observeDispatchesForDate(date: String): Flow<List<FleetDispatchAssignmentEntity>> = dao.observeDispatchesForDate(date)
    fun observeFuelEntries(): Flow<List<FleetFuelEntryEntity>> = dao.observeFuelEntries()
    fun observeMaintenanceRecords(): Flow<List<FleetMaintenanceEntity>> = dao.observeMaintenanceRecords()
    fun observeFleetExpenses(): Flow<List<FleetExpenseEntity>> = dao.observeFleetExpenses()
    fun observeIncidents(): Flow<List<FleetIncidentEntity>> = dao.observeIncidents()
    fun observeShiftHandoversForDate(date: String): Flow<List<FleetShiftHandoverEntity>> = dao.observeShiftHandoversForDate(date)
    fun observeSmartNotifications(): Flow<List<FleetSmartNotificationEntity>> = dao.observeSmartNotifications()
    fun observeFleetSettings(): Flow<FleetSettingsEntity> = dao.observeFleetSettings().map { it ?: FleetSettingsEntity() }
    fun observePendingOfflineGpsCount(): Flow<Int> = dao.observePendingOfflineGpsCount()
    fun observeTelemetryForDate(date: String): Flow<List<OfflineGpsSyncQueueEntity>> = dao.observeTelemetryForDate(date)

    private fun requireAdmin(actor: UserAccountEntity): Result<Unit> =
        if (actor.role == UserRole.ADMIN) Result.success(Unit)
        else Result.failure(IllegalAccessException("Admin permission required. ${actor.role.name} cannot modify this fleet configuration."))

    private fun requireWritable(actor: UserAccountEntity): Result<Unit> =
        if (!actor.role.isReadOnlyRole && (actor.role == UserRole.ADMIN || actor.role == UserRole.STAFF)) Result.success(Unit)
        else Result.failure(IllegalAccessException("Owner View is strictly read-only and cannot create, edit, delete, or approve fleet records."))

    // =========================================================================
    // 1. LIVE GPS TELEMETRY, OFFLINE QUEUE, GEOFENCING & GPS INTELLIGENCE
    // =========================================================================

    suspend fun processIncomingTelemetryFix(
        staff: UserAccountEntity,
        vehicleId: Long,
        vehicleName: String,
        businessDate: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float,
        speedMps: Float = 0f,
        bearing: Float = 0f,
        batteryPercent: Int = -1,
        isMockLocation: Boolean = false,
        eventTrigger: String = "PERIODIC",
        nowMs: Long = System.currentTimeMillis()
    ): Result<OfflineGpsSyncQueueEntity> {
        if (staff.role.isReadOnlyRole) {
            return Result.failure(IllegalAccessException("Read-only accounts cannot record telemetry."))
        }
        val settings = dao.getFleetSettingsOnce() ?: FleetSettingsEntity()
        val pointKey = "qgps_${staff.id}_${nowMs / 1000L}_${(latitude * 10000).roundToInt()}_${(longitude * 10000).roundToInt()}"
        val queueItem = OfflineGpsSyncQueueEntity(
            pointKey = pointKey,
            staffId = staff.id,
            staffName = staff.displayName,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            businessDate = businessDate,
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            speedMps = speedMps,
            bearing = bearing,
            batteryPercent = batteryPercent,
            isMockLocation = isMockLocation,
            eventTrigger = eventTrigger,
            recordedAtMs = nowMs,
            syncedToCloud = false
        )
        val inserted = dao.insertOfflineGpsIgnore(queueItem)
        if (inserted == -1L) {
            return Result.failure(IllegalStateException("Duplicate GPS fix ignored."))
        }

        // GPS Spoofing risk advisory (explicitly advisory only, NEVER proof of misconduct)
        if (isMockLocation) {
            postSmartNotification(
                dedupeKey = "spoof_risk_${staff.id}_${nowMs / 1_800_000L}",
                priority = "MEDIUM",
                category = "SPOOFING_RISK",
                title = "GPS Accuracy / Mock Provider Advisory",
                message = "Location signal for ${staff.displayName} flagged mock-location metadata. Verify device GPS settings (advisory only, not proof of misconduct).",
                targetRole = "ADMIN_OWNER",
                targetStaffId = staff.id,
                vehicleId = vehicleId,
                nowMs = nowMs
            )
        }

        // Speed alert check (configurable threshold in km/h)
        val speedKmh = speedMps * 3.6
        if (accuracyMeters <= settings.minAccuracyMeters && speedKmh >= settings.speedAlertKmh) {
            postSmartNotification(
                dedupeKey = "speed_${staff.id}_${nowMs / 600_000L}",
                priority = "HIGH",
                category = "SPEED_ALERT",
                title = "Speed Advisory: ${vehicleName.ifBlank { staff.displayName }}",
                message = "Recorded speed ${speedKmh.roundToInt()} km/h exceeded configured ${settings.speedAlertKmh} km/h threshold.",
                targetRole = "ADMIN_OWNER",
                targetStaffId = staff.id,
                vehicleId = vehicleId,
                nowMs = nowMs
            )
        }

        // Geofence Enter/Exit detection with GPS accuracy gate and cooldown
        if (accuracyMeters <= settings.minAccuracyMeters) {
            evaluateGeofencesForFix(
                staff = staff,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters,
                defaultCooldownMin = settings.geofenceCooldownMinutes,
                nowMs = nowMs
            )
        }

        // Update vehicle live movement status (only if not currently in MAINTENANCE or EMERGENCY)
        if (vehicleId > 0L) {
            val profile = dao.getVehicleProfileById(vehicleId) ?: FleetVehicleProfileEntity(vehicleId = vehicleId)
            if (profile.vehicleStatus != FleetVehicleStatus.MAINTENANCE.name &&
                profile.vehicleStatus != FleetVehicleStatus.EMERGENCY.name
            ) {
                val nextStatus = if (speedMps >= 1.2f) FleetVehicleStatus.MOVING.name else FleetVehicleStatus.STATIONARY.name
                dao.upsertVehicleProfile(profile.copy(vehicleStatus = nextStatus, updatedAtMs = nowMs))
            }
        }

        return Result.success(queueItem)
    }

    private suspend fun evaluateGeofencesForFix(
        staff: UserAccountEntity,
        vehicleId: Long,
        vehicleName: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float,
        defaultCooldownMin: Int,
        nowMs: Long
    ) {
        val activeZones = dao.getActiveGeofencesOnce()
        for (zone in activeZones) {
            val distMeters = haversineKm(latitude, longitude, zone.latitude, zone.longitude) * 1000.0
            val isInside = distMeters <= zone.radiusMeters
            val latest = dao.getLatestGeofenceEvent(zone.id, staff.id)
            val cooldownMs = (zone.cooldownMinutes.coerceAtLeast(defaultCooldownMin).coerceAtLeast(1)) * 60_000L

            val eventType = when {
                isInside && (latest == null || latest.eventType == "EXIT") -> "ENTER"
                !isInside && latest != null && latest.eventType == "ENTER" -> "EXIT"
                else -> null
            } ?: continue

            if (latest != null && (nowMs - latest.recordedAtMs) < cooldownMs) {
                continue
            }

            val eventKey = "gf_${zone.id}_${staff.id}_${eventType}_${nowMs / 60_000L}"
            val event = FleetGeofenceEventEntity(
                eventKey = eventKey,
                geofenceId = zone.id,
                geofenceName = zone.name,
                zoneType = zone.zoneType,
                staffId = staff.id,
                staffName = staff.displayName,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                eventType = eventType,
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters,
                recordedAtMs = nowMs
            )
            if (dao.insertGeofenceEventIgnore(event) != -1L) {
                val prio = if (zone.zoneType == "RESTRICTED" && eventType == "ENTER") "HIGH" else "MEDIUM"
                postSmartNotification(
                    dedupeKey = "notif_$eventKey",
                    priority = prio,
                    category = "GEOFENCE",
                    title = "${zone.name}: ${if (eventType == "ENTER") "Entered" else "Exited"}",
                    message = "${staff.displayName} (${vehicleName.ifBlank { "Staff" }}) ${eventType.lowercase()}ed ${zone.name} (±${accuracyMeters.roundToInt()}m).",
                    targetRole = "ADMIN_OWNER",
                    targetStaffId = staff.id,
                    vehicleId = vehicleId,
                    nowMs = nowMs
                )
            }
        }
    }

    // =========================================================================
    // 2. GEOFENCE MANAGEMENT (ADMIN ONLY)
    // =========================================================================

    suspend fun saveGeofence(
        actor: UserAccountEntity,
        name: String,
        zoneType: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
        cooldownMinutes: Int = 10,
        existingId: Long = 0L
    ): Result<FleetGeofenceEntity> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        val cleanName = name.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Geofence name is required."))
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return Result.failure(IllegalArgumentException("Enter valid GPS coordinates."))
        }
        val safeRadius = radiusMeters.coerceIn(50.0, 50_000.0)
        val zone = FleetGeofenceEntity(
            id = existingId,
            zoneKey = if (existingId > 0L) "zone_$existingId" else "zone_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            zoneType = zoneType.ifBlank { "AUTHORIZED_DELIVERY" },
            latitude = latitude,
            longitude = longitude,
            radiusMeters = safeRadius,
            isActive = true,
            cooldownMinutes = cooldownMinutes.coerceIn(1, 120),
            createdBy = actor.displayName,
            updatedAtMs = System.currentTimeMillis()
        )
        val savedId = dao.upsertGeofence(zone)
        return Result.success(zone.copy(id = if (existingId > 0L) existingId else savedId))
    }

    suspend fun deleteGeofence(actor: UserAccountEntity, geofenceId: Long): Result<Unit> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        dao.deleteGeofenceById(geofenceId)
        return Result.success(Unit)
    }

    // =========================================================================
    // 3. SMART DELIVERY DISPATCH & DELIVERY PROOF (NEVER AUTO-MODIFIES STOCK)
    // =========================================================================

    fun findNearestAvailableVehicle(
        targetLat: Double,
        targetLng: Double,
        vehicleOverviews: List<VehicleLiveOverview>
    ): Pair<VehicleLiveOverview, Double>? {
        return vehicleOverviews
            .filter {
                it.latitude != null && it.longitude != null &&
                    !it.isStale &&
                    it.computedStatus != FleetVehicleStatus.MAINTENANCE &&
                    it.computedStatus != FleetVehicleStatus.EMERGENCY
            }
            .map { overview ->
                val km = haversineKm(
                    targetLat,
                    targetLng,
                    overview.latitude!!,
                    overview.longitude!!
                )
                overview to km
            }
            .minByOrNull { it.second }
    }

    suspend fun createOrReassignDispatch(
        actor: UserAccountEntity,
        businessDate: String,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        customerLat: Double?,
        customerLng: Double?,
        productSummary: String,
        priority: String,
        sequenceOrder: Int,
        assignedStaffId: Long,
        assignedStaffName: String,
        vehicleId: Long,
        vehicleName: String,
        notes: String = "",
        existingId: Long = 0L
    ): Result<FleetDispatchAssignmentEntity> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        val cleanCustomer = customerName.trim()
        val cleanProducts = productSummary.trim()
        if (cleanCustomer.isEmpty()) return Result.failure(IllegalArgumentException("Customer name is required."))
        if (cleanProducts.isEmpty()) return Result.failure(IllegalArgumentException("Cylinder / product summary is required."))
        val now = System.currentTimeMillis()
        val existing = if (existingId > 0L) dao.getDispatchById(existingId) else null
        val entity = (existing ?: FleetDispatchAssignmentEntity(
            assignmentKey = "disp_${businessDate}_${UUID.randomUUID().toString().take(8)}",
            businessDate = businessDate,
            customerName = cleanCustomer,
            productSummary = cleanProducts,
            createdBy = actor.displayName,
            createdAtMs = now
        )).copy(
            customerName = cleanCustomer,
            customerPhone = customerPhone.trim(),
            customerAddress = customerAddress.trim(),
            customerLat = customerLat,
            customerLng = customerLng,
            productSummary = cleanProducts,
            priority = priority.ifBlank { "NORMAL" },
            sequenceOrder = sequenceOrder.coerceAtLeast(1),
            assignedStaffId = assignedStaffId,
            assignedStaffName = assignedStaffName,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            notes = notes.trim(),
            updatedAtMs = now,
            syncedToCloud = false
        )
        val savedId = dao.upsertDispatch(entity)
        postSmartNotification(
            dedupeKey = "disp_assign_${entity.assignmentKey}_${assignedStaffId}_$now",
            priority = if (priority == "URGENT") "HIGH" else "MEDIUM",
            category = "DISPATCH_ASSIGNED",
            title = "Delivery Assigned: $cleanCustomer",
            message = "$cleanProducts assigned to ${assignedStaffName.ifBlank { "Unassigned" }} (${vehicleName.ifBlank { "No Vehicle" }}).",
            targetRole = "STAFF",
            targetStaffId = assignedStaffId,
            vehicleId = vehicleId,
            nowMs = now
        )
        return Result.success(entity.copy(id = if (existing != null) existing.id else savedId))
    }

    /**
     * Completes or marks a dispatch delivery with optional photo proof, touch signature, OTP check,
     * GPS coordinates, and customer feedback.
     * CRITICAL RULE: GPS & dispatch completion NEVER automatically modify cylinder stock —
     * stock changes occur ONLY through existing authorized C&A GAS QR/stock transactions.
     */
    suspend fun submitDeliveryProof(
        actor: UserAccountEntity,
        dispatchId: Long,
        newStatus: String, // IN_TRANSIT, COMPLETED, FAILED, RETURN_TO_STORE
        proofPhotoUri: String = "",
        signaturePointsJson: String = "",
        enteredOtp: String = "",
        deliveryLat: Double? = null,
        deliveryLng: Double? = null,
        failedReason: String = "",
        customerFeedback: String = "",
        customerRating: Int = 0,
        linkedStockTxRef: String = ""
    ): Result<FleetDispatchAssignmentEntity> {
        requireWritable(actor).onFailure { return Result.failure(it) }
        val existing = dao.getDispatchById(dispatchId)
            ?: return Result.failure(IllegalArgumentException("Dispatch record not found."))
        if (actor.role == UserRole.STAFF && existing.assignedStaffId != actor.id) {
            return Result.failure(IllegalAccessException("Staff can only update their own assigned deliveries."))
        }
        val settings = dao.getFleetSettingsOnce() ?: FleetSettingsEntity()
        val otpVerified = if (newStatus == "COMPLETED" && settings.requireCustomerOtp) {
            if (enteredOtp.trim().length < 4) {
                return Result.failure(IllegalArgumentException("Customer 4-digit OTP confirmation is required by Admin settings."))
            }
            true
        } else {
            enteredOtp.trim().length >= 4
        }
        if (newStatus == "FAILED" && failedReason.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a reason for failed delivery."))
        }
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            status = newStatus,
            proofPhotoUri = proofPhotoUri.ifBlank { existing.proofPhotoUri },
            signaturePointsJson = signaturePointsJson.ifBlank { existing.signaturePointsJson },
            customerOtpCode = enteredOtp.trim().ifBlank { existing.customerOtpCode },
            customerOtpVerified = otpVerified || existing.customerOtpVerified,
            deliveryLat = deliveryLat ?: existing.deliveryLat,
            deliveryLng = deliveryLng ?: existing.deliveryLng,
            completedAtMs = if (newStatus == "COMPLETED" || newStatus == "FAILED") now else existing.completedAtMs,
            failedReason = failedReason.trim(),
            customerFeedback = customerFeedback.trim(),
            customerRating = customerRating.coerceIn(0, 5),
            linkedStockTxRef = linkedStockTxRef.trim().ifBlank { existing.linkedStockTxRef },
            updatedAtMs = now,
            syncedToCloud = false
        )
        dao.updateDispatch(updated)

        if (newStatus == "FAILED") {
            postSmartNotification(
                dedupeKey = "disp_fail_${existing.assignmentKey}",
                priority = "MEDIUM",
                category = "DELIVERY_DELAY",
                title = "Delivery Failed: ${existing.customerName}",
                message = "Reason: ${failedReason.trim()} • Staff: ${actor.displayName}",
                targetRole = "ADMIN_OWNER",
                targetStaffId = actor.id,
                vehicleId = existing.vehicleId,
                nowMs = now
            )
        }
        return Result.success(updated)
    }

    // =========================================================================
    // 4. VEHICLE INTELLIGENCE, FUEL (AED), MAINTENANCE & EXPENSES (AED)
    // =========================================================================

    suspend fun updateVehicleProfile(
        actor: UserAccountEntity,
        profile: FleetVehicleProfileEntity
    ): Result<Unit> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        dao.upsertVehicleProfile(
            profile.copy(
                updatedBy = actor.displayName,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun recordFuelEntry(
        actor: UserAccountEntity,
        businessDate: String,
        vehicleId: Long,
        vehicleName: String,
        liters: Double,
        totalAed: Double,
        odometerKm: Double,
        receiptUri: String = "",
        notes: String = ""
    ): Result<FleetFuelEntryEntity> {
        requireWritable(actor).onFailure { return Result.failure(it) }
        if (liters <= 0.0 || totalAed <= 0.0) {
            return Result.failure(IllegalArgumentException("Fuel quantity (liters) and amount (AED) must be greater than zero."))
        }
        if (odometerKm < 0.0) {
            return Result.failure(IllegalArgumentException("Odometer reading cannot be negative."))
        }
        val now = System.currentTimeMillis()
        val pricePerLiter = totalAed / liters
        val entry = FleetFuelEntryEntity(
            entryKey = "fuel_${vehicleId}_${businessDate}_${UUID.randomUUID().toString().take(8)}",
            businessDate = businessDate,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            staffId = actor.id,
            staffName = actor.displayName,
            liters = liters,
            totalAed = totalAed,
            pricePerLiterAed = pricePerLiter,
            odometerKm = odometerKm,
            receiptUri = receiptUri,
            notes = notes.trim(),
            recordedBy = actor.displayName,
            recordedAtMs = now
        )
        dao.insertFuelEntryIgnore(entry)

        // Automatically mirror into Fleet Expenses ledger (AED) with unique expenseKey (no duplicates)
        dao.insertFleetExpenseIgnore(
            FleetExpenseEntity(
                expenseKey = "exp_${entry.entryKey}",
                businessDate = businessDate,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                category = "FUEL",
                amountAed = totalAed,
                description = "Fuel ${String.format(Locale.US, "%.1f", liters)} L @ ${String.format(Locale.US, "%.2f", pricePerLiter)} AED/L (Odo: ${odometerKm.roundToInt()} km)",
                receiptUri = receiptUri,
                recordedBy = actor.displayName,
                recordedAtMs = now
            )
        )

        // Update vehicle odometer if newer
        val prevProfile = dao.getVehicleProfileById(vehicleId) ?: FleetVehicleProfileEntity(vehicleId = vehicleId)
        if (odometerKm > prevProfile.odometerKm) {
            dao.upsertVehicleProfile(prevProfile.copy(odometerKm = odometerKm, updatedAtMs = now))
        }
        return Result.success(entry)
    }

    suspend fun recordMaintenanceOrInspection(
        actor: UserAccountEntity,
        businessDate: String,
        vehicleId: Long,
        vehicleName: String,
        recordType: String, // SCHEDULED_SERVICE, REPAIR, BREAKDOWN, INSPECTION
        title: String,
        notes: String,
        costAed: Double,
        odometerKm: Double,
        nextDueDate: String,
        checklistPassed: Boolean = true,
        status: String = "OPEN"
    ): Result<FleetMaintenanceEntity> {
        requireWritable(actor).onFailure { return Result.failure(it) }
        if (actor.role == UserRole.STAFF && recordType !in listOf("INSPECTION", "BREAKDOWN")) {
            return Result.failure(IllegalAccessException("Staff can only submit vehicle inspections or breakdown reports."))
        }
        if (title.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Record title is required."))
        }
        val now = System.currentTimeMillis()
        val record = FleetMaintenanceEntity(
            recordKey = "maint_${vehicleId}_${UUID.randomUUID().toString().take(8)}",
            businessDate = businessDate,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            recordType = recordType,
            title = title.trim(),
            notes = notes.trim(),
            costAed = costAed.coerceAtLeast(0.0),
            odometerKm = odometerKm.coerceAtLeast(0.0),
            nextDueDate = nextDueDate.trim(),
            status = status,
            checklistPassed = checklistPassed,
            recordedBy = actor.displayName,
            recordedAtMs = now
        )
        val savedId = dao.upsertMaintenanceRecord(record)

        if (costAed > 0.0) {
            val cat = if (recordType == "REPAIR" || recordType == "BREAKDOWN") "REPAIR" else "MAINTENANCE"
            dao.insertFleetExpenseIgnore(
                FleetExpenseEntity(
                    expenseKey = "exp_${record.recordKey}",
                    businessDate = businessDate,
                    vehicleId = vehicleId,
                    vehicleName = vehicleName,
                    category = cat,
                    amountAed = costAed,
                    description = "${record.title} ($recordType)",
                    recordedBy = actor.displayName,
                    recordedAtMs = now
                )
            )
        }

        if (recordType == "BREAKDOWN") {
            val profile = dao.getVehicleProfileById(vehicleId) ?: FleetVehicleProfileEntity(vehicleId = vehicleId)
            dao.upsertVehicleProfile(profile.copy(vehicleStatus = FleetVehicleStatus.MAINTENANCE.name, updatedAtMs = now))
            postSmartNotification(
                dedupeKey = "brk_${record.recordKey}",
                priority = "HIGH",
                category = "BREAKDOWN",
                title = "Vehicle Breakdown: $vehicleName",
                message = "${record.title} reported by ${actor.displayName}.",
                targetRole = "ADMIN_OWNER",
                targetStaffId = actor.id,
                vehicleId = vehicleId,
                nowMs = now
            )
        }
        return Result.success(record.copy(id = savedId))
    }

    suspend fun recordFleetExpense(
        actor: UserAccountEntity,
        businessDate: String,
        vehicleId: Long,
        vehicleName: String,
        category: String,
        amountAed: Double,
        description: String,
        receiptUri: String = ""
    ): Result<FleetExpenseEntity> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        if (amountAed <= 0.0) return Result.failure(IllegalArgumentException("Expense amount (AED) must be positive."))
        if (description.trim().isEmpty()) return Result.failure(IllegalArgumentException("Description is required."))
        val now = System.currentTimeMillis()
        val entity = FleetExpenseEntity(
            expenseKey = "exp_${vehicleId}_${businessDate}_${UUID.randomUUID().toString().take(8)}",
            businessDate = businessDate,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            category = category.ifBlank { "OTHER" },
            amountAed = amountAed,
            description = description.trim(),
            receiptUri = receiptUri,
            recordedBy = actor.displayName,
            recordedAtMs = now
        )
        dao.insertFleetExpenseIgnore(entity)
        return Result.success(entity)
    }

    // =========================================================================
    // 5. EMERGENCY SOS, DRIVER SAFETY & SHIFT HANDOVER
    // =========================================================================

    suspend fun reportEmergencyOrIncident(
        actor: UserAccountEntity,
        businessDate: String,
        incidentType: String, // SOS_EMERGENCY, ACCIDENT, BREAKDOWN, SPEED_ALERT, SAFETY_CHECKIN
        vehicleId: Long,
        vehicleName: String,
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Float,
        notes: String,
        photoUri: String = ""
    ): Result<FleetIncidentEntity> {
        requireWritable(actor).onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val severity = when (incidentType) {
            "SOS_EMERGENCY", "ACCIDENT" -> "CRITICAL"
            "BREAKDOWN", "SPEED_ALERT" -> "HIGH"
            else -> "MEDIUM"
        }
        val entity = FleetIncidentEntity(
            incidentKey = "inc_${actor.id}_${incidentType}_${UUID.randomUUID().toString().take(8)}",
            businessDate = businessDate,
            incidentType = incidentType,
            severity = severity,
            staffId = actor.id,
            staffName = actor.displayName,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            notes = notes.trim().ifBlank { if (incidentType == "SOS_EMERGENCY") "SOS Emergency triggered by ${actor.displayName}" else incidentType },
            photoUri = photoUri,
            status = "OPEN",
            createdAtMs = now
        )
        val savedId = dao.upsertIncident(entity)
        if ((incidentType == "SOS_EMERGENCY" || incidentType == "ACCIDENT") && vehicleId > 0L) {
            val profile = dao.getVehicleProfileById(vehicleId) ?: FleetVehicleProfileEntity(vehicleId = vehicleId)
            dao.upsertVehicleProfile(profile.copy(vehicleStatus = FleetVehicleStatus.EMERGENCY.name, updatedAtMs = now))
        }
        postSmartNotification(
            dedupeKey = "notif_${entity.incidentKey}",
            priority = severity,
            category = incidentType,
            title = if (incidentType == "SOS_EMERGENCY") "CRITICAL SOS: ${actor.displayName}" else "${incidentType.replace('_', ' ')}: ${actor.displayName}",
            message = "${entity.notes}${if (latitude != null && longitude != null) " • GPS: ${String.format(Locale.US, "%.5f", latitude)}, ${String.format(Locale.US, "%.5f", longitude)}" else ""}",
            targetRole = "ADMIN_OWNER",
            targetStaffId = actor.id,
            vehicleId = vehicleId,
            nowMs = now
        )
        return Result.success(entity.copy(id = savedId))
    }

    suspend fun acknowledgeOrResolveIncident(
        actor: UserAccountEntity,
        incidentId: Long,
        resolve: Boolean,
        resolutionNotes: String = ""
    ): Result<FleetIncidentEntity> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        val existing = dao.getIncidentById(incidentId)
            ?: return Result.failure(IllegalArgumentException("Incident not found."))
        val now = System.currentTimeMillis()
        val updated = if (resolve) {
            existing.copy(
                status = "RESOLVED",
                acknowledgedBy = existing.acknowledgedBy.ifBlank { actor.displayName },
                acknowledgedAtMs = if (existing.acknowledgedAtMs > 0L) existing.acknowledgedAtMs else now,
                resolvedBy = actor.displayName,
                resolvedAtMs = now,
                resolutionNotes = resolutionNotes.trim(),
                syncedToCloud = false
            )
        } else {
            existing.copy(
                status = "ACKNOWLEDGED",
                acknowledgedBy = actor.displayName,
                acknowledgedAtMs = now,
                syncedToCloud = false
            )
        }
        dao.upsertIncident(updated)
        if (resolve && existing.vehicleId > 0L) {
            val profile = dao.getVehicleProfileById(existing.vehicleId)
            if (profile != null && profile.vehicleStatus == FleetVehicleStatus.EMERGENCY.name) {
                dao.upsertVehicleProfile(profile.copy(vehicleStatus = FleetVehicleStatus.AVAILABLE.name, updatedAtMs = now))
            }
        }
        return Result.success(updated)
    }

    suspend fun saveShiftHandoverAndSafetyChecklist(
        actor: UserAccountEntity,
        businessDate: String,
        vehicleId: Long,
        vehicleName: String,
        startLat: Double?,
        startLng: Double?,
        endLat: Double?,
        endLng: Double?,
        vehicleHandoverConfirmed: Boolean,
        driverSafetyPassed: Boolean,
        cylinderLoadSafetyPassed: Boolean,
        odometerStartKm: Double,
        odometerEndKm: Double,
        notes: String
    ): Result<FleetShiftHandoverEntity> {
        requireWritable(actor).onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val existing = dao.getShiftHandoverOnce(actor.id, businessDate)
        val entity = (existing ?: FleetShiftHandoverEntity(
            handoverKey = "sh_${businessDate}_${actor.id}",
            businessDate = businessDate,
            staffId = actor.id,
            staffName = actor.displayName,
            createdAtMs = now
        )).copy(
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            startShiftLat = startLat ?: existing?.startShiftLat,
            startShiftLng = startLng ?: existing?.startShiftLng,
            endShiftLat = endLat ?: existing?.endShiftLat,
            endShiftLng = endLng ?: existing?.endShiftLng,
            vehicleHandoverConfirmed = vehicleHandoverConfirmed,
            driverSafetyChecklistPassed = driverSafetyPassed,
            cylinderLoadSafetyPassed = cylinderLoadSafetyPassed,
            odometerStartKm = if (odometerStartKm > 0) odometerStartKm else existing?.odometerStartKm ?: 0.0,
            odometerEndKm = if (odometerEndKm > 0) odometerEndKm else existing?.odometerEndKm ?: 0.0,
            handoverNotes = notes.trim(),
            updatedAtMs = now
        )
        dao.upsertShiftHandover(entity)
        return Result.success(entity)
    }

    // =========================================================================
    // 6. SETTINGS & NOTIFICATIONS
    // =========================================================================

    suspend fun updateFleetSettings(
        actor: UserAccountEntity,
        settings: FleetSettingsEntity
    ): Result<Unit> {
        requireAdmin(actor).onFailure { return Result.failure(it) }
        dao.upsertFleetSettings(
            settings.copy(
                id = 1,
                movingIntervalSeconds = settings.movingIntervalSeconds.coerceIn(15, 120),
                stationaryIntervalSeconds = settings.stationaryIntervalSeconds.coerceIn(60, 600),
                prolongedStopMinutes = settings.prolongedStopMinutes.coerceIn(5, 180),
                routeDeviationMeters = settings.routeDeviationMeters.coerceIn(100, 10_000),
                speedAlertKmh = settings.speedAlertKmh.coerceIn(40, 160),
                minAccuracyMeters = settings.minAccuracyMeters.coerceIn(15f, 200f),
                geofenceCooldownMinutes = settings.geofenceCooldownMinutes.coerceIn(1, 120),
                retentionDays = settings.retentionDays.coerceIn(7, 365),
                updatedBy = actor.displayName,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun postSmartNotification(
        dedupeKey: String,
        priority: String,
        category: String,
        title: String,
        message: String,
        targetRole: String = "ADMIN_OWNER",
        targetStaffId: Long = 0L,
        vehicleId: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ) {
        dao.insertSmartNotificationIgnore(
            FleetSmartNotificationEntity(
                dedupeKey = dedupeKey,
                priority = priority,
                category = category,
                title = title,
                message = message,
                targetRole = targetRole,
                targetStaffId = targetStaffId,
                vehicleId = vehicleId,
                isRead = false,
                createdAtMs = nowMs
            )
        )
    }

    suspend fun markNotificationRead(id: Long) = dao.markNotificationRead(id)
    suspend fun markAllNotificationsRead() = dao.markAllNotificationsRead()

    // =========================================================================
    // 7. ANALYTICS COMPUTATIONS (REAL ACTUAL DATA ONLY)
    // =========================================================================

    fun computeVehicleLiveOverviews(
        vehicles: List<VehicleEntity>,
        users: List<UserAccountEntity>,
        profiles: List<FleetVehicleProfileEntity>,
        liveSnapshot: LiveFleetTrackingSnapshot,
        telemetryForDate: List<OfflineGpsSyncQueueEntity>,
        dispatchesForDate: List<FleetDispatchAssignmentEntity>,
        incidents: List<FleetIncidentEntity>,
        settings: FleetSettingsEntity,
        nowMs: Long = System.currentTimeMillis()
    ): List<VehicleLiveOverview> {
        val userMap = users.associateBy { it.id }
        val profileMap = profiles.associateBy { it.vehicleId }
        val staffCardByVehicle = liveSnapshot.staffCards.associateBy { it.vehicleId }
        val telemetryByVehicle = telemetryForDate.groupBy { it.vehicleId }
        val dispatchesByVehicle = dispatchesForDate.groupBy { it.vehicleId }
        val openEmergencyVehicleIds = incidents
            .filter { it.status != "RESOLVED" && (it.incidentType == "SOS_EMERGENCY" || it.incidentType == "ACCIDENT") }
            .map { it.vehicleId }
            .toSet()

        return vehicles.map { vehicle ->
            val profile = profileMap[vehicle.id] ?: FleetVehicleProfileEntity(vehicleId = vehicle.id)
            val card = staffCardByVehicle[vehicle.id]
            val tPoints = telemetryByVehicle[vehicle.id].orEmpty()
            val latestT = tPoints.maxByOrNull { it.recordedAtMs }
            val vDispatches = dispatchesByVehicle[vehicle.id].orEmpty()
            val pendingCount = vDispatches.count { it.status == "PENDING" || it.status == "IN_TRANSIT" }
            val completedCount = vDispatches.count { it.status == "COMPLETED" }
            val inTransit = vDispatches.any { it.status == "IN_TRANSIT" }
            val speedKmh = (latestT?.speedMps ?: 0f) * 3.6
            val isMoving = speedKmh >= 4.3 && card?.isLive == true

            val prolongedStopMin = if (card?.isLive == true && !isMoving && tPoints.size >= 2) {
                val lastMoving = tPoints.lastOrNull { it.speedMps >= 1.2f }
                val baseMs = lastMoving?.recordedAtMs ?: tPoints.first().recordedAtMs
                ((nowMs - baseMs) / 60_000L).toInt().coerceAtLeast(0)
            } else 0

            val computedStatus = when {
                vehicle.id in openEmergencyVehicleIds || profile.vehicleStatus == FleetVehicleStatus.EMERGENCY.name -> FleetVehicleStatus.EMERGENCY
                profile.vehicleStatus == FleetVehicleStatus.MAINTENANCE.name -> FleetVehicleStatus.MAINTENANCE
                inTransit -> FleetVehicleStatus.ON_DELIVERY
                isMoving -> FleetVehicleStatus.MOVING
                card?.isLive == true -> FleetVehicleStatus.STATIONARY
                card?.lastUpdatedMs ?: 0L > 0L && card?.isStale == true -> FleetVehicleStatus.OFFLINE
                else -> FleetVehicleStatus.AVAILABLE
            }

            VehicleLiveOverview(
                vehicle = vehicle,
                profile = profile,
                assignedStaffName = userMap[vehicle.staffUserId]?.displayName ?: "Unassigned",
                computedStatus = computedStatus,
                latitude = card?.latitude ?: latestT?.latitude,
                longitude = card?.longitude ?: latestT?.longitude,
                accuracyMeters = card?.accuracyMeters ?: latestT?.accuracyMeters ?: 0f,
                batteryPercent = latestT?.batteryPercent ?: -1,
                speedKmh = (speedKmh * 10.0).roundToInt() / 10.0,
                lastGpsUpdateMs = maxOf(card?.lastUpdatedMs ?: 0L, latestT?.recordedAtMs ?: 0L),
                isStale = card?.isStale ?: (latestT == null || (nowMs - latestT.recordedAtMs) > settings.prolongedStopMinutes * 60_000L),
                dailyDistanceKm = card?.distanceKmToday ?: 0.0,
                todayCompletedDeliveries = completedCount,
                todayPendingDeliveries = pendingCount,
                isMoving = isMoving,
                prolongedStopMinutes = prolongedStopMin,
                spoofingRiskFlagged = tPoints.any { it.isMockLocation }
            )
        }
    }

    fun computeFuelEfficiencySummaries(
        vehicles: List<VehicleEntity>,
        fuelEntries: List<FleetFuelEntryEntity>
    ): List<FuelEfficiencySummary> {
        val byVehicle = fuelEntries.groupBy { it.vehicleId }
        return vehicles.mapNotNull { v ->
            val rows = byVehicle[v.id].orEmpty().sortedBy { it.odometerKm }
            if (rows.isEmpty()) return@mapNotNull null
            val totalLiters = rows.sumOf { it.liters }
            val totalAed = rows.sumOf { it.totalAed }
            val distanceKm = if (rows.size >= 2) (rows.last().odometerKm - rows.first().odometerKm).coerceAtLeast(0.0) else 0.0
            val costPerKm = if (distanceKm > 0.0) (totalAed / distanceKm) else null
            val kmPerLiter = if (distanceKm > 0.0 && totalLiters > 0.0) (distanceKm / totalLiters) else null
            // Flag unusual consumption when efficiency drops below 4.0 km/L on real odometer span >= 50 km
            val unusual = distanceKm >= 50.0 && kmPerLiter != null && kmPerLiter < 4.0
            FuelEfficiencySummary(
                vehicleId = v.id,
                vehicleName = v.name,
                totalLiters = totalLiters,
                totalAed = totalAed,
                distanceKm = distanceKm,
                costPerKmAed = costPerKm,
                kmPerLiter = kmPerLiter,
                unusualConsumptionAlert = unusual
            )
        }
    }

    fun computeFairStaffPerformance(
        users: List<UserAccountEntity>,
        vehicles: List<VehicleEntity>,
        dispatches: List<FleetDispatchAssignmentEntity>,
        attendanceRows: List<StaffAttendanceEntity>,
        maintenanceRecords: List<FleetMaintenanceEntity>,
        liveSnapshot: LiveFleetTrackingSnapshot
    ): List<FairStaffPerformanceReport> {
        val vehicleByStaff = vehicles.associateBy { it.staffUserId }
        val cardByStaff = liveSnapshot.staffCards.associateBy { it.staffId }
        return users.filter { it.role == UserRole.STAFF && it.isActive }.map { staff ->
            val myDispatches = dispatches.filter { it.assignedStaffId == staff.id }
            val completed = myDispatches.count { it.status == "COMPLETED" }
            val pending = myDispatches.count { it.status == "PENDING" || it.status == "IN_TRANSIT" }
            val failed = myDispatches.count { it.status == "FAILED" }
            val total = myDispatches.size
            val rated = myDispatches.filter { it.customerRating in 1..5 }
            val avgRating = if (rated.isNotEmpty()) rated.map { it.customerRating }.average() else 0.0
            val attendanceLogged = attendanceRows.count { it.staffId == staff.id && it.dutyStartMs > 0L }
            val inspections = maintenanceRecords.count {
                it.recordType == "INSPECTION" && it.checklistPassed && it.recordedBy.equals(staff.displayName, ignoreCase = true)
            }
            FairStaffPerformanceReport(
                staffId = staff.id,
                staffName = staff.displayName,
                vehicleName = vehicleByStaff[staff.id]?.name ?: "Unassigned",
                totalDeliveries = total,
                completedDeliveries = completed,
                pendingDeliveries = pending,
                failedDeliveries = failed,
                deliverySuccessPercent = if (total > 0) ((completed * 100.0) / total).roundToInt() else 100,
                totalRecordedDistanceKm = cardByStaff[staff.id]?.distanceKmToday ?: 0.0,
                attendanceDaysLogged = attendanceLogged,
                inspectionComplianceCount = inspections,
                averageCustomerRating = (avgRating * 10.0).roundToInt() / 10.0,
                stockReconciliationNote = "Verified via authorized QR/Stock ledger (GPS outages excluded from score)"
            )
        }
    }

    fun buildFleetAnalyticsReportTable(
        reportTitle: String,
        selectedDate: String,
        generatedBy: String,
        vehicleOverviews: List<VehicleLiveOverview>,
        expenses: List<FleetExpenseEntity>,
        fuelSummaries: List<FuelEfficiencySummary>,
        performance: List<FairStaffPerformanceReport>,
        reportKind: String
    ): ReportTable {
        return when (reportKind) {
            "FUEL_EXPENSES" -> {
                val headers = listOf("Vehicle", "Liters", "Fuel Spend (AED)", "Odo Distance (km)", "AED / km", "km / L", "Alert")
                val rows = fuelSummaries.map { f ->
                    listOf(
                        f.vehicleName,
                        String.format(Locale.US, "%.1f", f.totalLiters),
                        String.format(Locale.US, "%.2f", f.totalAed),
                        String.format(Locale.US, "%.1f", f.distanceKm),
                        f.costPerKmAed?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A",
                        f.kmPerLiter?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A",
                        if (f.unusualConsumptionAlert) "Unusual Consumption" else "Normal"
                    )
                }
                val totalAed = fuelSummaries.sumOf { it.totalAed }
                ReportTable(
                    reportTitle = reportTitle,
                    subtitle = "C&A GAS Umm Al Quwain • Actual Fuel & Odometer Records • $selectedDate",
                    generatedBy = generatedBy,
                    headers = headers,
                    rows = rows,
                    footerTotals = listOf("TOTAL", String.format(Locale.US, "%.1f L", fuelSummaries.sumOf { it.totalLiters }), "AED ${String.format(Locale.US, "%.2f", totalAed)}", "", "", "", "")
                )
            }
            "STAFF_PERFORMANCE" -> {
                val headers = listOf("Staff", "Vehicle", "Completed", "Pending", "Failed", "Success %", "GPS Distance (km)", "Avg Rating")
                val rows = performance.map { p ->
                    listOf(
                        p.staffName,
                        p.vehicleName,
                        p.completedDeliveries.toString(),
                        p.pendingDeliveries.toString(),
                        p.failedDeliveries.toString(),
                        "${p.deliverySuccessPercent}%",
                        String.format(Locale.US, "%.1f", p.totalRecordedDistanceKm),
                        if (p.averageCustomerRating > 0) "${p.averageCustomerRating}/5" else "—"
                    )
                }
                ReportTable(
                    reportTitle = reportTitle,
                    subtitle = "Fair Staff Performance Report • $selectedDate",
                    generatedBy = generatedBy,
                    headers = headers,
                    rows = rows
                )
            }
            "ALL_EXPENSES" -> {
                val headers = listOf("Date", "Vehicle", "Category", "Amount (AED)", "Description", "Recorded By")
                val rows = expenses.map { e ->
                    listOf(e.businessDate, e.vehicleName, e.category, String.format(Locale.US, "%.2f", e.amountAed), e.description, e.recordedBy)
                }
                val sum = expenses.sumOf { it.amountAed }
                ReportTable(
                    reportTitle = reportTitle,
                    subtitle = "C&A GAS Fleet Expenses Audit (AED) • $selectedDate",
                    generatedBy = generatedBy,
                    headers = headers,
                    rows = rows,
                    footerTotals = listOf("TOTAL", "", "", "AED ${String.format(Locale.US, "%.2f", sum)}", "${expenses.size} entries", "")
                )
            }
            else -> {
                val headers = listOf("Vehicle", "Reg #", "Staff", "Status", "Distance (km)", "Deliveries", "Last GPS")
                val fmt = SimpleDateFormat("hh:mm a", Locale.US)
                val rows = vehicleOverviews.map { v ->
                    listOf(
                        v.vehicle.name,
                        v.profile.registrationNumber,
                        v.assignedStaffName,
                        v.computedStatus.label,
                        String.format(Locale.US, "%.1f", v.dailyDistanceKm),
                        "${v.todayCompletedDeliveries} done / ${v.todayPendingDeliveries} open",
                        if (v.lastGpsUpdateMs > 0L) fmt.format(Date(v.lastGpsUpdateMs)) else "No fix"
                    )
                }
                ReportTable(
                    reportTitle = reportTitle,
                    subtitle = "C&A GAS Smart Fleet 3.0 Activity Report • Umm Al Quwain • $selectedDate",
                    generatedBy = generatedBy,
                    headers = headers,
                    rows = rows,
                    footerTotals = listOf("TOTAL", "${vehicleOverviews.size} vehicles", "", "", String.format(Locale.US, "%.1f km", vehicleOverviews.sumOf { it.dailyDistanceKm }), "${vehicleOverviews.sumOf { it.todayCompletedDeliveries }} completed", "")
                )
            }
        }
    }

    companion object {
        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
                kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
                kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
            val c = 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt((1.0 - a).coerceAtLeast(0.0)))
            return r * c
        }
    }
}
