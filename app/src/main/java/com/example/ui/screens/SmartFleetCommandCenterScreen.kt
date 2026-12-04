package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.data.local.StaffTrackingSessionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.data.repository.AttendanceStep
import com.example.data.repository.FairStaffPerformanceReport
import com.example.data.repository.FuelEfficiencySummary
import com.example.data.repository.LiveFleetTrackingSnapshot
import com.example.data.repository.SmartFleetCommandMetrics
import com.example.data.repository.VehicleLiveOverview
import com.example.ui.components.MapFocusTarget
import com.example.ui.components.SmartFleetGoogleMapCard
import com.example.ui.theme.BrightIceBottom
import com.example.ui.theme.BrightSilverTop
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.GlossyCardWhite
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeSoft
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SuccessDarkGreen
import java.util.Locale

enum class SmartFleetSection(val label: String, val staffAllowed: Boolean) {
    LIVE_TRACKING("Live Tracking", true),
    STAFF_LOCATIONS("Staff Locations", true),
    VEHICLE_TRACKING("Vehicles", true),
    DELIVERY_DISPATCH("Dispatch", true),
    ATTENDANCE("Attendance", true),
    GEOFENCES("Geofences", false),
    TRIP_HISTORY("Trip Replay", true),
    PERFORMANCE("Performance", true),
    VEHICLE_MANAGEMENT("Fleet Master", false),
    FUEL_MANAGEMENT("Fuel (AED)", true),
    MAINTENANCE("Maintenance", true),
    EMERGENCY("Emergency SOS", true),
    EXPENSES("Expenses (AED)", false),
    REPORTS("Reports", false),
    NOTIFICATIONS("Alerts", true),
    SETTINGS("Fleet Settings", false)
}

/**
 * C&A GAS SMART FLEET & STAFF MANAGEMENT SYSTEM 3.0 — Digital Fleet Command Center.
 * Light-first corporate palette (Midnight Navy, Royal Blue, Electric Blue, Metallic Orange, Platinum White).
 * Strictly enforces Role Security: Admin (full), Owner View (strictly READ-ONLY), Staff (own authorized records only).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartFleetCommandCenterScreen(
    currentUser: UserAccountEntity,
    selectedDate: String,
    users: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    liveSnapshot: LiveFleetTrackingSnapshot,
    myTrackingSession: StaffTrackingSessionEntity?,
    nextValidAttendanceStep: AttendanceStep?,
    attendanceRows: List<StaffAttendanceEntity>,
    vehicleOverviews: List<VehicleLiveOverview>,
    commandMetrics: SmartFleetCommandMetrics,
    geofences: List<FleetGeofenceEntity>,
    geofenceEvents: List<FleetGeofenceEventEntity>,
    dispatches: List<FleetDispatchAssignmentEntity>,
    fuelEntries: List<FleetFuelEntryEntity>,
    fuelSummaries: List<FuelEfficiencySummary>,
    maintenanceRecords: List<FleetMaintenanceEntity>,
    expenses: List<FleetExpenseEntity>,
    incidents: List<FleetIncidentEntity>,
    shiftHandovers: List<FleetShiftHandoverEntity>,
    smartNotifications: List<FleetSmartNotificationEntity>,
    fleetSettings: FleetSettingsEntity,
    fairPerformance: List<FairStaffPerformanceReport>,
    telemetryForDate: List<OfflineGpsSyncQueueEntity>,
    onRequestLocationPermissionAndStartShift: () -> Unit,
    onStopShiftTracking: () -> Unit,
    onExecuteAttendanceStep: (AttendanceStep) -> Unit,
    onFindNearestVehicle: (Double, Double) -> Pair<VehicleLiveOverview, Double>?,
    onCreateDispatch: (String, String, String, Double?, Double?, String, String, Int, Long, String, Long, String, String) -> Unit,
    onSubmitDeliveryProof: (Long, String, String, String, String, String, String, Int) -> Unit,
    onUpdateVehicleProfile: (FleetVehicleProfileEntity) -> Unit,
    onSaveGeofence: (String, String, Double, Double, Double, Int) -> Unit,
    onDeleteGeofence: (Long) -> Unit,
    onRecordFuel: (Long, String, Double, Double, Double, String, String) -> Unit,
    onRecordMaintenance: (Long, String, String, String, String, Double, Double, String, Boolean) -> Unit,
    onRecordExpense: (Long, String, String, Double, String) -> Unit,
    onReportIncident: (String, Long, String, Double?, Double?, String, String) -> Unit,
    onAcknowledgeOrResolveIncident: (Long, Boolean, String) -> Unit,
    onSaveShiftHandover: (Long, String, Boolean, Boolean, Boolean, Double, Double, String) -> Unit,
    onUpdateFleetSettings: (FleetSettingsEntity) -> Unit,
    onMarkNotificationRead: (Long) -> Unit,
    onMarkAllNotificationsRead: () -> Unit,
    onSyncOfflineQueueNow: () -> Unit,
    onExportFleetReport: (reportKind: String, format: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val availableSections = remember(currentUser.role) {
        if (currentUser.role == UserRole.STAFF) SmartFleetSection.entries.filter { it.staffAllowed }
        else SmartFleetSection.entries
    }
    var activeSection by remember { mutableStateOf(SmartFleetSection.LIVE_TRACKING) }
    var mapFocusTarget by remember { mutableStateOf<MapFocusTarget?>(null) }
    var selectedVehicleDetail by remember { mutableStateOf<VehicleLiveOverview?>(null) }
    var tripReplayStaffId by remember { mutableStateOf<Long?>(if (currentUser.role == UserRole.STAFF) currentUser.id else null) }

    val myVehicle = remember(currentUser, vehicles) { vehicles.firstOrNull { it.staffUserId == currentUser.id } }
    val myCard = remember(currentUser, liveSnapshot) { liveSnapshot.staffCards.firstOrNull { it.staffId == currentUser.id } }
    val isTrackingActive = myTrackingSession?.isActive == true

    // Privacy-enforced map inputs
    val mapVehicles = remember(currentUser, vehicleOverviews) {
        if (currentUser.role == UserRole.STAFF) vehicleOverviews.filter { it.vehicle.staffUserId == currentUser.id }
        else vehicleOverviews
    }
    val mapDispatches = remember(currentUser, dispatches) {
        if (currentUser.role == UserRole.STAFF) dispatches.filter { it.assignedStaffId == currentUser.id }
        else dispatches
    }
    val mapRoutePoints = remember(currentUser, telemetryForDate, tripReplayStaffId) {
        val scoped = if (currentUser.role == UserRole.STAFF) {
            telemetryForDate.filter { it.staffId == currentUser.id }
        } else {
            tripReplayStaffId?.let { id -> telemetryForDate.filter { it.staffId == id } } ?: emptyList()
        }
        scoped.sortedBy { it.recordedAtMs }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "C&A GAS Smart Fleet 3.0",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = DeepNavyText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Umm Al Quwain, UAE • $selectedDate • ${if (currentUser.role.isReadOnlyRole) "OWNER READ-ONLY" else currentUser.role.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("smart_fleet_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepNavyText)
                    }
                },
                actions = {
                    if (commandMetrics.pendingOfflineQueueCount > 0 && !currentUser.role.isReadOnlyRole) {
                        IconButton(onClick = onSyncOfflineQueueNow, modifier = Modifier.testTag("fleet_sync_queue_btn")) {
                            Icon(Icons.Default.CloudSync, contentDescription = "Sync Offline GPS Queue", tint = MetallicOrange)
                        }
                    }
                    if (!currentUser.role.isReadOnlyRole) {
                        IconButton(
                            onClick = { activeSection = SmartFleetSection.EMERGENCY },
                            modifier = Modifier.testTag("fleet_top_sos_btn")
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "Emergency SOS", tint = ErrorDarkRed)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = GlossyCardWhite)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BrightSilverTop, BrightIceBottom)))
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("smart_fleet_command_center_list"),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Role Protection Banner for Owner View
                if (currentUser.role.isReadOnlyRole) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth().testTag("fleet_owner_readonly_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MetallicOrangeSoft,
                            border = BorderStroke(1.dp, MetallicOrange)
                        ) {
                            Text(
                                text = "Executive Owner View (Strictly Read-Only) — Live fleet analytics, GPS maps, fuel/expense ledgers, and reports are visible without modification permissions.",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepNavyText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // 2. Digital Fleet Command Center KPI Strip (including SEPARATE Arab Gas vs Emirates Gas Pending)
                item {
                    FleetCommandKpiStrip(
                        metrics = commandMetrics,
                        isStaff = currentUser.role == UserRole.STAFF
                    )
                }

                // 3. 16-Section Horizontal Command Navigator
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableSections.forEach { sec ->
                            val badge = when (sec) {
                                SmartFleetSection.EMERGENCY -> commandMetrics.openEmergencyAlerts
                                SmartFleetSection.NOTIFICATIONS -> smartNotifications.count { !it.isRead }
                                SmartFleetSection.DELIVERY_DISPATCH -> commandMetrics.pendingDeliveries
                                else -> 0
                            }
                            FilterChip(
                                selected = activeSection == sec,
                                onClick = { activeSection = sec },
                                label = {
                                    Text(
                                        text = if (badge > 0) "${sec.label} ($badge)" else sec.label,
                                        fontWeight = if (activeSection == sec) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RoyalElectricBlue,
                                    selectedLabelColor = Color.White,
                                    containerColor = GlossyCardWhite,
                                    labelColor = DeepNavyText
                                ),
                                modifier = Modifier.testTag("fleet_tab_${sec.name.lowercase()}")
                            )
                        }
                    }
                }

                // 4. Interactive Google Maps Card (Always visible on Live Tracking, Staff, Vehicles, Dispatch, Geofences, Trip Replay)
                if (activeSection in setOf(
                        SmartFleetSection.LIVE_TRACKING,
                        SmartFleetSection.STAFF_LOCATIONS,
                        SmartFleetSection.VEHICLE_TRACKING,
                        SmartFleetSection.GEOFENCES,
                        SmartFleetSection.TRIP_HISTORY
                    )
                ) {
                    item {
                        SmartFleetGoogleMapCard(
                            storeName = fleetSettings.storeName,
                            storeLat = fleetSettings.storeLat,
                            storeLng = fleetSettings.storeLng,
                            vehicles = mapVehicles,
                            geofences = geofences,
                            dispatches = mapDispatches,
                            routePoints = mapRoutePoints,
                            selectedTarget = mapFocusTarget,
                            onSelectVehicle = { selectedVehicleDetail = it }
                        )
                    }
                }

                // 5. Staff Shift Tracking Explicit Consent Control Banner (visible on Live Tracking for Staff)
                if (activeSection == SmartFleetSection.LIVE_TRACKING && currentUser.role == UserRole.STAFF) {
                    item {
                        StaffLiveShiftConsentCard(
                            isTrackingActive = isTrackingActive,
                            vehicleName = myVehicle?.name ?: "Assigned Vehicle",
                            queuedOfflineCount = commandMetrics.pendingOfflineQueueCount,
                            onStartShiftTracking = onRequestLocationPermissionAndStartShift,
                            onStopShiftTracking = onStopShiftTracking,
                            onSyncNow = onSyncOfflineQueueNow
                        )
                    }
                }

                // 6. Active Section Content
                item {
                    when (activeSection) {
                        SmartFleetSection.LIVE_TRACKING -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Active Fleet & Staff Overview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepNavyText)
                                StaffLocationsPanel(
                                    currentUser = currentUser,
                                    staffCards = liveSnapshot.staffCards,
                                    telemetryForDate = telemetryForDate,
                                    onFocusMap = { mapFocusTarget = it },
                                    onOpenTripHistory = { staffId ->
                                        tripReplayStaffId = staffId
                                        activeSection = SmartFleetSection.TRIP_HISTORY
                                    }
                                )
                            }
                        }

                        SmartFleetSection.STAFF_LOCATIONS -> StaffLocationsPanel(
                            currentUser = currentUser,
                            staffCards = liveSnapshot.staffCards,
                            telemetryForDate = telemetryForDate,
                            onFocusMap = { mapFocusTarget = it },
                            onOpenTripHistory = { staffId ->
                                tripReplayStaffId = staffId
                                activeSection = SmartFleetSection.TRIP_HISTORY
                            }
                        )

                        SmartFleetSection.VEHICLE_TRACKING -> VehicleTrackingPanel(
                            currentUser = currentUser,
                            vehicles = vehicleOverviews,
                            onSelectVehicleDetail = { selectedVehicleDetail = it },
                            onFocusMap = { mapFocusTarget = it }
                        )

                        SmartFleetSection.DELIVERY_DISPATCH -> DispatchControlCenterPanel(
                            currentUser = currentUser,
                            dispatches = dispatches,
                            staffUsers = users,
                            vehicles = vehicles,
                            vehicleOverviews = vehicleOverviews,
                            requireCustomerOtp = fleetSettings.requireCustomerOtp,
                            findNearestVehicle = onFindNearestVehicle,
                            onCreateDispatch = onCreateDispatch,
                            onSubmitProof = onSubmitDeliveryProof
                        )

                        SmartFleetSection.ATTENDANCE -> AttendanceAndShiftHandoverPanel(
                            currentUser = currentUser,
                            attendanceRows = attendanceRows,
                            handovers = shiftHandovers,
                            nextStep = nextValidAttendanceStep,
                            assignedVehicle = myVehicle,
                            onExecuteAttendanceStep = onExecuteAttendanceStep,
                            onSaveShiftHandover = onSaveShiftHandover
                        )

                        SmartFleetSection.GEOFENCES -> GeofenceManagementPanel(
                            currentUser = currentUser,
                            geofences = geofences,
                            events = geofenceEvents,
                            onSaveGeofence = onSaveGeofence,
                            onDeleteGeofence = onDeleteGeofence,
                            onFocusMap = { mapFocusTarget = it }
                        )

                        SmartFleetSection.TRIP_HISTORY -> TripHistoryReplayPanel(
                            currentUser = currentUser,
                            telemetryForDate = telemetryForDate,
                            selectedStaffId = tripReplayStaffId,
                            onSelectStaffId = { tripReplayStaffId = it },
                            onFocusMap = { mapFocusTarget = it }
                        )

                        SmartFleetSection.PERFORMANCE -> StaffPerformancePanel(
                            currentUser = currentUser,
                            reports = fairPerformance
                        )

                        SmartFleetSection.VEHICLE_MANAGEMENT -> VehicleManagementPanel(
                            currentUser = currentUser,
                            vehicleOverviews = vehicleOverviews,
                            onUpdateProfile = onUpdateVehicleProfile
                        )

                        SmartFleetSection.FUEL_MANAGEMENT -> FuelManagementPanel(
                            currentUser = currentUser,
                            vehicles = vehicles,
                            fuelEntries = fuelEntries,
                            summaries = fuelSummaries,
                            onRecordFuel = onRecordFuel
                        )

                        SmartFleetSection.MAINTENANCE -> MaintenanceAndInspectionPanel(
                            currentUser = currentUser,
                            vehicles = vehicles,
                            records = maintenanceRecords,
                            onRecordMaintenance = onRecordMaintenance
                        )

                        SmartFleetSection.EMERGENCY -> EmergencyManagementPanel(
                            currentUser = currentUser,
                            assignedVehicle = myVehicle,
                            currentLat = myCard?.latitude,
                            currentLng = myCard?.longitude,
                            incidents = incidents,
                            onReportIncident = onReportIncident,
                            onAcknowledgeOrResolve = onAcknowledgeOrResolveIncident
                        )

                        SmartFleetSection.EXPENSES -> FleetExpensesPanel(
                            currentUser = currentUser,
                            vehicles = vehicles,
                            expenses = expenses,
                            onAddExpense = onRecordExpense
                        )

                        SmartFleetSection.REPORTS -> FleetTrackingReportsPanel(
                            onExportReport = onExportFleetReport
                        )

                        SmartFleetSection.NOTIFICATIONS -> SmartNotificationCenterPanel(
                            currentUser = currentUser,
                            notifications = smartNotifications,
                            onMarkRead = onMarkNotificationRead,
                            onMarkAllRead = onMarkAllNotificationsRead
                        )

                        SmartFleetSection.SETTINGS -> FleetSettingsPanel(
                            currentUser = currentUser,
                            settings = fleetSettings,
                            onSaveSettings = onUpdateFleetSettings
                        )
                    }
                }
            }
        }
    }

    selectedVehicleDetail?.let { detail ->
        VehicleDetailDialog(
            overview = detail,
            onDismiss = { selectedVehicleDetail = null }
        )
    }
}

@Composable
private fun FleetCommandKpiStrip(
    metrics: SmartFleetCommandMetrics,
    isStaff: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isStaff) {
                FleetKpiMiniCard("Active Staff", "${metrics.activeStaff}/${metrics.totalStaff}", SuccessDarkGreen)
                FleetKpiMiniCard("Moving / Deliv", "${metrics.movingVehicles + metrics.vehiclesOnDelivery}/${metrics.totalVehicles}", RoyalElectricBlue)
            }
            FleetKpiMiniCard("Deliveries", "${metrics.completedDeliveries} done / ${metrics.pendingDeliveries} open", MetallicOrange)
            FleetKpiMiniCard("Distance", "${String.format(Locale.US, "%.1f", metrics.totalDistanceKm)} km", RoyalElectricBlue)
            if (!isStaff) {
                FleetKpiMiniCard("Expenses", "AED ${String.format(Locale.US, "%.0f", metrics.totalExpensesAed)}", DeepNavyText)
            }
            FleetKpiMiniCard("Alerts / SOS", "${metrics.openEmergencyAlerts + metrics.openGpsAlerts}", if (metrics.openEmergencyAlerts > 0) ErrorDarkRed else SuccessDarkGreen)
        }

        // Strict Brand Separation Card (Arab Gas vs Emirates Gas NEVER mixed)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f).testTag("fleet_arab_gas_pending_card"),
                shape = RoundedCornerShape(12.dp),
                color = ElectricBlueSoft,
                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Arab Gas Empty Pending", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = DeepNavyText)
                    Text("${metrics.arabGasPendingEmpties}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = RoyalElectricBlue)
                }
            }
            Surface(
                modifier = Modifier.weight(1f).testTag("fleet_emirates_gas_pending_card"),
                shape = RoundedCornerShape(12.dp),
                color = MetallicOrangeSoft,
                border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Emirates Gas Pending", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = DeepNavyText)
                    Text("${metrics.emiratesGasPendingEmpties}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MetallicOrange)
                }
            }
        }
    }
}

@Composable
private fun FleetKpiMiniCard(label: String, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GlossyCardWhite,
        border = BorderStroke(1.dp, ChromeBorderLight),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
private fun StaffLiveShiftConsentCard(
    isTrackingActive: Boolean,
    vehicleName: String,
    queuedOfflineCount: Int,
    onStartShiftTracking: () -> Unit,
    onStopShiftTracking: () -> Unit,
    onSyncNow: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("staff_shift_gps_consent_card"),
        shape = RoundedCornerShape(16.dp),
        color = GlossyCardWhite,
        border = BorderStroke(1.dp, if (isTrackingActive) SuccessDarkGreen else ChromeBorderLight)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.GpsFixed, contentDescription = null, tint = if (isTrackingActive) SuccessDarkGreen else DarkSlateSecondary)
                    Column {
                        Text(
                            text = if (isTrackingActive) "Shift Live GPS Active ($vehicleName)" else "Shift GPS Tracking Off",
                            fontWeight = FontWeight.Bold,
                            color = DeepNavyText
                        )
                        Text(
                            text = if (isTrackingActive) "Visible notification active during shift. Stops automatically on End Shift." else "Explicit consent required. Tracking runs only during your active shift.",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                    }
                }
                FleetStatusChip(label = if (isTrackingActive) "LIVE" else "OFF", color = if (isTrackingActive) SuccessDarkGreen else DarkSlateSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isTrackingActive) {
                    Button(
                        onClick = onStartShiftTracking,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("fleet_start_shift_gps_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessDarkGreen)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Start Shift GPS", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onStopShiftTracking,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("fleet_stop_shift_gps_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorDarkRed)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("End Shift GPS", fontWeight = FontWeight.Bold)
                    }
                }
                if (queuedOfflineCount > 0) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Sync ($queuedOfflineCount)")
                    }
                }
            }
        }
    }
}
