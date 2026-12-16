package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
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
import com.example.data.model.AuthSession
import com.example.data.model.UserRole
import com.example.data.remote.SmartFleetCloudSync
import com.example.data.repository.BrandSeparatedEmptyPendingSummary
import com.example.data.repository.FairStaffPerformanceReport
import com.example.data.repository.FleetVehicleStatus
import com.example.data.repository.FuelEfficiencySummary
import com.example.data.repository.InventoryRepository
import com.example.data.repository.LiveFleetTrackingSnapshot
import com.example.data.repository.SmartFleetCommandMetrics
import com.example.data.repository.SmartFleetCoordinator
import com.example.data.repository.VehicleLiveOverview
import com.example.export.ReportExporter
import com.example.location.StaffDutyLocationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class SmartFleetController(
    private val scope: CoroutineScope,
    private val repository: InventoryRepository,
    private val coordinator: SmartFleetCoordinator,
    private val nextUpdate: NextUpdateController,
    private val cloudSyncProvider: () -> SmartFleetCloudSync?,
    private val sessionFlow: StateFlow<AuthSession?>,
    private val selectedDateFlow: StateFlow<String>,
    private val onFeedback: (isError: Boolean, title: String, message: String) -> Unit
) {
    val vehicleProfiles: StateFlow<List<FleetVehicleProfileEntity>> =
        coordinator.observeVehicleProfiles()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val geofences: StateFlow<List<FleetGeofenceEntity>> =
        coordinator.observeGeofences()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val geofenceEvents: StateFlow<List<FleetGeofenceEventEntity>> =
        coordinator.observeGeofenceEvents()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val dispatchesForDate: StateFlow<List<FleetDispatchAssignmentEntity>> =
        selectedDateFlow.flatMapLatest { date -> coordinator.observeDispatchesForDate(date) }
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val allDispatches: StateFlow<List<FleetDispatchAssignmentEntity>> =
        coordinator.observeAllDispatches()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val fuelEntries: StateFlow<List<FleetFuelEntryEntity>> =
        coordinator.observeFuelEntries()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val maintenanceRecords: StateFlow<List<FleetMaintenanceEntity>> =
        coordinator.observeMaintenanceRecords()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val fleetExpenses: StateFlow<List<FleetExpenseEntity>> =
        coordinator.observeFleetExpenses()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val incidents: StateFlow<List<FleetIncidentEntity>> =
        coordinator.observeIncidents()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val shiftHandoversForDate: StateFlow<List<FleetShiftHandoverEntity>> =
        selectedDateFlow.flatMapLatest { date -> coordinator.observeShiftHandoversForDate(date) }
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val smartNotifications: StateFlow<List<FleetSmartNotificationEntity>> =
        coordinator.observeSmartNotifications()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val fleetSettings: StateFlow<FleetSettingsEntity> =
        coordinator.observeFleetSettings()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), FleetSettingsEntity(), "SmartFleetCtrl")

    val pendingOfflineGpsCount: StateFlow<Int> =
        coordinator.observePendingOfflineGpsCount()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), 0, "SmartFleetCtrl")

    val telemetryForDate: StateFlow<List<OfflineGpsSyncQueueEntity>> =
        selectedDateFlow.flatMapLatest { date -> coordinator.observeTelemetryForDate(date) }
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val vehicleOverviews: StateFlow<List<VehicleLiveOverview>> = combine(
        combine(repository.vehiclesFlow, repository.usersFlow, vehicleProfiles) { v, u, p -> Triple(v, u, p) },
        combine(nextUpdate.liveFleetSnapshot, telemetryForDate, dispatchesForDate) { snap, tel, disp -> Triple(snap, tel, disp) },
        combine(incidents, fleetSettings) { inc, cfg -> inc to cfg }
    ) { vup, std, ic ->
        coordinator.computeVehicleLiveOverviews(
            vehicles = vup.first,
            users = vup.second,
            profiles = vup.third,
            liveSnapshot = std.first,
            telemetryForDate = std.second,
            dispatchesForDate = std.third,
            incidents = ic.first,
            settings = ic.second
        )
    }.safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val fuelEfficiencySummaries: StateFlow<List<FuelEfficiencySummary>> = combine(
        repository.vehiclesFlow,
        fuelEntries
    ) { vehicles, entries ->
        coordinator.computeFuelEfficiencySummaries(vehicles, entries)
    }.safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val fairStaffPerformance: StateFlow<List<FairStaffPerformanceReport>> = combine(
        combine(repository.usersFlow, repository.vehiclesFlow, allDispatches) { u, v, d -> Triple(u, v, d) },
        combine(
            selectedDateFlow.flatMapLatest { repository.observeAttendanceByDate(it) },
            maintenanceRecords,
            nextUpdate.liveFleetSnapshot
        ) { att, maint, snap -> Triple(att, maint, snap) }
    ) { uvd, ams ->
        coordinator.computeFairStaffPerformance(
            users = uvd.first,
            vehicles = uvd.second,
            dispatches = uvd.third,
            attendanceRows = ams.first,
            maintenanceRecords = ams.second,
            liveSnapshot = ams.third
        )
    }.safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "SmartFleetCtrl")

    val commandMetrics: StateFlow<SmartFleetCommandMetrics> = combine(
        combine(nextUpdate.liveFleetSnapshot, vehicleOverviews, dispatchesForDate) { snap, vov, disp -> Triple(snap, vov, disp) },
        combine(fleetExpenses, incidents, maintenanceRecords) { exp, inc, maint -> Triple(exp, inc, maint) },
        combine(pendingOfflineGpsCount, nextUpdate.brandEmptyPending) { q, b -> q to b }
    ) { svd, eim, qb ->
        val snap: LiveFleetTrackingSnapshot = svd.first
        val vov: List<VehicleLiveOverview> = svd.second
        val disp: List<FleetDispatchAssignmentEntity> = svd.third
        val exp: List<FleetExpenseEntity> = eim.first
        val inc: List<FleetIncidentEntity> = eim.second
        val maint: List<FleetMaintenanceEntity> = eim.third
        val queueCount: Int = qb.first
        val brandPending: List<BrandSeparatedEmptyPendingSummary> = qb.second

        val arabPending = brandPending
            .filter { it.brandTag.contains("Arab", ignoreCase = true) }
            .sumOf { it.emptyPending }
        val emiratesPending = brandPending
            .filter { it.brandTag.contains("Emirates", ignoreCase = true) }
            .sumOf { it.emptyPending }

        SmartFleetCommandMetrics(
            totalStaff = snap.staffCards.size,
            activeStaff = snap.onlineCount,
            offlineStaff = snap.offlineCount,
            totalVehicles = vov.size,
            movingVehicles = vov.count { it.computedStatus == FleetVehicleStatus.MOVING },
            vehiclesOnDelivery = vov.count { it.computedStatus == FleetVehicleStatus.ON_DELIVERY },
            availableVehicles = vov.count { it.computedStatus == FleetVehicleStatus.AVAILABLE || it.computedStatus == FleetVehicleStatus.STATIONARY },
            completedDeliveries = disp.count { it.status == "COMPLETED" },
            pendingDeliveries = disp.count { it.status == "PENDING" || it.status == "IN_TRANSIT" },
            totalDistanceKm = vov.sumOf { it.dailyDistanceKm },
            totalExpensesAed = exp.sumOf { it.amountAed },
            openEmergencyAlerts = inc.count { it.status != "RESOLVED" },
            openGpsAlerts = snap.openAlerts.size,
            maintenanceDueCount = maint.count { it.status == "OPEN" || it.status == "OVERDUE" || it.status == "IN_PROGRESS" },
            pendingOfflineQueueCount = queueCount,
            arabGasPendingEmpties = arabPending,
            emiratesGasPendingEmpties = emiratesPending
        )
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5000),
        SmartFleetCommandMetrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0.0, 0.0, 0, 0, 0, 0, 0, 0),
        "SmartFleetCtrl"
    )

    fun findNearestVehicle(lat: Double, lng: Double): Pair<VehicleLiveOverview, Double>? =
        coordinator.findNearestAvailableVehicle(lat, lng, vehicleOverviews.value)

    fun saveGeofence(
        name: String,
        zoneType: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
        cooldownMinutes: Int = 10,
        existingId: Long = 0L
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = coordinator.saveGeofence(actor, name, zoneType, latitude, longitude, radiusMeters, cooldownMinutes, existingId)
            res.fold(
                onSuccess = { onFeedback(false, "Geofence Saved", "${it.name} (${it.radiusMeters.toInt()}m) saved.") },
                onFailure = { onFeedback(true, "Geofence Error", it.message ?: "Unable to save geofence.") }
            )
        }
    }

    fun deleteGeofence(geofenceId: Long) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            coordinator.deleteGeofence(actor, geofenceId).fold(
                onSuccess = { onFeedback(false, "Geofence Removed", "Geofence zone deleted.") },
                onFailure = { onFeedback(true, "Permission Required", it.message ?: "Cannot delete geofence.") }
            )
        }
    }

    fun createOrReassignDispatch(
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
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        scope.launch {
            val res = coordinator.createOrReassignDispatch(
                actor = actor,
                businessDate = date,
                customerName = customerName,
                customerPhone = customerPhone,
                customerAddress = customerAddress,
                customerLat = customerLat,
                customerLng = customerLng,
                productSummary = productSummary,
                priority = priority,
                sequenceOrder = sequenceOrder,
                assignedStaffId = assignedStaffId,
                assignedStaffName = assignedStaffName,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                notes = notes,
                existingId = existingId
            )
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushDispatchRecord(saved)
                    onFeedback(false, "Dispatch Saved", "Delivery assigned to ${saved.assignedStaffName.ifBlank { "Staff" }} (${saved.customerName}).")
                },
                onFailure = { onFeedback(true, "Dispatch Error", it.message ?: "Failed to save dispatch.") }
            )
        }
    }

    fun submitDeliveryProof(
        context: Context?,
        dispatchId: Long,
        newStatus: String,
        proofPhotoUri: String = "",
        signaturePointsJson: String = "",
        enteredOtp: String = "",
        deliveryLat: Double? = null,
        deliveryLng: Double? = null,
        failedReason: String = "",
        customerFeedback: String = "",
        customerRating: Int = 0,
        linkedStockTxRef: String = ""
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = coordinator.submitDeliveryProof(
                actor = actor,
                dispatchId = dispatchId,
                newStatus = newStatus,
                proofPhotoUri = proofPhotoUri,
                signaturePointsJson = signaturePointsJson,
                enteredOtp = enteredOtp,
                deliveryLat = deliveryLat,
                deliveryLng = deliveryLng,
                failedReason = failedReason,
                customerFeedback = customerFeedback,
                customerRating = customerRating,
                linkedStockTxRef = linkedStockTxRef
            )
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushDispatchRecord(saved)
                    if (context != null && (newStatus == "COMPLETED" || newStatus == "FAILED")) {
                        runCatching { StaffDutyLocationService.captureDeliveryLocationEvent(context) }
                    }
                    onFeedback(false, "Delivery Updated", "${saved.customerName} marked as ${saved.status}. Stock changes remain via QR/Stock ledger.")
                },
                onFailure = { onFeedback(true, "Delivery Proof Error", it.message ?: "Unable to update delivery.") }
            )
        }
    }

    fun updateVehicleProfile(profile: FleetVehicleProfileEntity) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            coordinator.updateVehicleProfile(actor, profile).fold(
                onSuccess = { onFeedback(false, "Vehicle Updated", "Vehicle profile & compliance updated.") },
                onFailure = { onFeedback(true, "Permission Required", it.message ?: "Cannot update vehicle profile.") }
            )
        }
    }

    fun recordFuelEntry(
        vehicleId: Long,
        vehicleName: String,
        liters: Double,
        totalAed: Double,
        odometerKm: Double,
        receiptUri: String = "",
        notes: String = ""
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        scope.launch {
            val res = coordinator.recordFuelEntry(actor, date, vehicleId, vehicleName, liters, totalAed, odometerKm, receiptUri, notes)
            res.fold(
                onSuccess = { entry ->
                    cloudSyncProvider()?.pushExpense(
                        FleetExpenseEntity(
                            expenseKey = "exp_${entry.entryKey}",
                            businessDate = date,
                            vehicleId = vehicleId,
                            vehicleName = vehicleName,
                            category = "FUEL",
                            amountAed = totalAed,
                            description = "Fuel ${entry.liters}L (Odo: ${odometerKm.toInt()} km)",
                            receiptUri = receiptUri,
                            recordedBy = actor.displayName,
                            recordedAtMs = entry.recordedAtMs
                        )
                    )
                    onFeedback(false, "Fuel Logged (AED)", "Logged AED ${String.format("%.2f", totalAed)} (${liters} L) for $vehicleName.")
                },
                onFailure = { onFeedback(true, "Fuel Entry Error", it.message ?: "Unable to log fuel entry.") }
            )
        }
    }

    fun recordMaintenanceOrInspection(
        vehicleId: Long,
        vehicleName: String,
        recordType: String,
        title: String,
        notes: String,
        costAed: Double,
        odometerKm: Double,
        nextDueDate: String,
        checklistPassed: Boolean = true,
        status: String = "OPEN"
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        scope.launch {
            val res = coordinator.recordMaintenanceOrInspection(
                actor, date, vehicleId, vehicleName, recordType, title, notes, costAed, odometerKm, nextDueDate, checklistPassed, status
            )
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushMaintenanceOrInspection(saved)
                    onFeedback(false, "Fleet Record Saved", "${saved.title} saved for $vehicleName.")
                },
                onFailure = { onFeedback(true, "Maintenance Error", it.message ?: "Unable to save maintenance record.") }
            )
        }
    }

    fun recordFleetExpense(
        vehicleId: Long,
        vehicleName: String,
        category: String,
        amountAed: Double,
        description: String,
        receiptUri: String = ""
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        scope.launch {
            val res = coordinator.recordFleetExpense(actor, date, vehicleId, vehicleName, category, amountAed, description, receiptUri)
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushExpense(saved)
                    onFeedback(false, "Expense Logged", "AED ${String.format("%.2f", saved.amountAed)} ($category) recorded.")
                },
                onFailure = { onFeedback(true, "Expense Error", it.message ?: "Unable to save fleet expense.") }
            )
        }
    }

    fun reportEmergencyOrIncident(
        incidentType: String,
        vehicleId: Long,
        vehicleName: String,
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Float,
        notes: String,
        photoUri: String = ""
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        scope.launch {
            val res = coordinator.reportEmergencyOrIncident(
                actor, date, incidentType, vehicleId, vehicleName, latitude, longitude, accuracyMeters, notes, photoUri
            )
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushIncident(saved)
                    onFeedback(false, "Alert Sent", "${saved.incidentType.replace('_', ' ')} sent to Admin Command Center.")
                },
                onFailure = { onFeedback(true, "Emergency Error", it.message ?: "Unable to send alert.") }
            )
        }
    }

    fun acknowledgeOrResolveIncident(incidentId: Long, resolve: Boolean, resolutionNotes: String = "") {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = coordinator.acknowledgeOrResolveIncident(actor, incidentId, resolve, resolutionNotes)
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushIncident(saved)
                    onFeedback(false, if (resolve) "Incident Resolved" else "Incident Acknowledged", "Incident status updated to ${saved.status}.")
                },
                onFailure = { onFeedback(true, "Permission Required", it.message ?: "Cannot update incident.") }
            )
        }
    }

    fun saveShiftHandoverAndSafetyChecklist(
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
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        scope.launch {
            val res = coordinator.saveShiftHandoverAndSafetyChecklist(
                actor, date, vehicleId, vehicleName, startLat, startLng, endLat, endLng,
                vehicleHandoverConfirmed, driverSafetyPassed, cylinderLoadSafetyPassed,
                odometerStartKm, odometerEndKm, notes
            )
            res.fold(
                onSuccess = { saved ->
                    cloudSyncProvider()?.pushShiftHandover(saved)
                    onFeedback(false, "Shift Handover Saved", "Vehicle handover & cylinder load safety checklist saved.")
                },
                onFailure = { onFeedback(true, "Shift Error", it.message ?: "Unable to save shift handover.") }
            )
        }
    }

    fun updateFleetSettings(settings: FleetSettingsEntity) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = coordinator.updateFleetSettings(actor, settings)
            res.fold(
                onSuccess = {
                    cloudSyncProvider()?.pushFleetSettings(settings)
                    onFeedback(false, "Fleet Settings Saved", "Smart Fleet 3.0 thresholds and tracking intervals updated.")
                },
                onFailure = { onFeedback(true, "Admin Only", it.message ?: "Only Admin can update fleet settings.") }
            )
        }
    }

    fun markNotificationRead(id: Long) {
        val actor = sessionFlow.value?.user ?: return
        if (actor.role.isReadOnlyRole) return
        scope.launch { coordinator.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val actor = sessionFlow.value?.user ?: return
        if (actor.role.isReadOnlyRole) return
        scope.launch { coordinator.markAllNotificationsRead() }
    }

    fun syncOfflineQueueNow() {
        scope.launch {
            val sync = cloudSyncProvider()
            if (sync == null) {
                onFeedback(true, "Cloud Sync Unavailable", "Sign in with Google Workspace to synchronize queued GPS logs.")
                return@launch
            }
            val res = sync.syncPendingOfflineGpsQueue()
            res.fold(
                onSuccess = { count ->
                    onFeedback(false, "GPS Sync Complete", if (count > 0) "Synced $count queued GPS events to cloud." else "All GPS events are already synchronized.")
                },
                onFailure = { onFeedback(true, "GPS Sync Failed", it.message ?: "Will retry automatically when online.") }
            )
        }
    }

    fun exportFleetReport(
        context: Context,
        reportKind: String,
        format: String // "PDF" or "EXCEL"
    ) {
        val actor = sessionFlow.value?.user ?: return
        val date = selectedDateFlow.value
        val title = when (reportKind) {
            "FUEL_EXPENSES" -> "C&A GAS Fuel Efficiency Report (AED)"
            "STAFF_PERFORMANCE" -> "C&A GAS Fair Staff Performance Report"
            "ALL_EXPENSES" -> "C&A GAS Fleet Expenses Audit (AED)"
            else -> "C&A GAS Smart Fleet 3.0 Daily Activity"
        }
        val table = coordinator.buildFleetAnalyticsReportTable(
            reportTitle = title,
            selectedDate = date,
            generatedBy = actor.displayName,
            vehicleOverviews = vehicleOverviews.value,
            expenses = fleetExpenses.value,
            fuelSummaries = fuelEfficiencySummaries.value,
            performance = fairStaffPerformance.value,
            reportKind = reportKind
        )

        scope.launch {
            try {
                val (file, mime) = withContext(Dispatchers.IO) {
                    if (format.equals("EXCEL", ignoreCase = true)) {
                        val f = ReportExporter.createExportFile(context, "ca_gas_fleet_${reportKind.lowercase()}", "xlsx")
                        FileOutputStream(f).use { out -> ReportExporter.writeXlsx(table, out) }
                        f to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    } else {
                        val f = ReportExporter.createExportFile(context, "ca_gas_fleet_${reportKind.lowercase()}", "pdf")
                        FileOutputStream(f).use { out -> ReportExporter.writePdf(table, out) }
                        f to "application/pdf"
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share $title"))
                onFeedback(false, "Report Exported", "$title exported as $format.")
            } catch (e: Exception) {
                onFeedback(true, "Export Error", e.message ?: "Unable to export fleet report.")
            }
        }
    }
}
