package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FleetDispatchAssignmentEntity
import com.example.data.local.FleetGeofenceEntity
import com.example.data.local.FleetGeofenceEventEntity
import com.example.data.local.FleetShiftHandoverEntity
import com.example.data.local.OfflineGpsSyncQueueEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.data.repository.AttendanceStep
import com.example.data.repository.FleetVehicleStatus
import com.example.data.repository.LiveStaffTrackingCardModel
import com.example.data.repository.VehicleLiveOverview
import com.example.location.GoogleMapsNavigator
import com.example.ui.components.MapFocusTarget
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandRedContainer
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StaffLocationsPanel(
    currentUser: UserAccountEntity,
    staffCards: List<LiveStaffTrackingCardModel>,
    telemetryForDate: List<OfflineGpsSyncQueueEntity>,
    onFocusMap: (MapFocusTarget) -> Unit,
    onOpenTripHistory: (Long) -> Unit
) {
    val context = LocalContext.current
    val visibleCards = remember(currentUser, staffCards) {
        if (currentUser.role == UserRole.STAFF) staffCards.filter { it.staffId == currentUser.id }
        else staffCards
    }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (currentUser.role == UserRole.STAFF) {
            FleetInfoBanner(
                text = "Privacy Guard Active: You can view only your own shift GPS location and history."
            )
        }
        if (visibleCards.isEmpty()) {
            FleetEmptyStateCard("No staff location records yet. Location updates appear after authorized Start Shift.")
        } else {
            visibleCards.forEach { card ->
                val latestTel = telemetryForDate.filter { it.staffId == card.staffId }.maxByOrNull { it.recordedAtMs }
                val statusColor = when {
                    card.isLive && !card.isStale -> SuccessDarkGreen
                    card.lastUpdatedMs > 0L -> MetallicOrange
                    else -> DarkSlateSecondary
                }
                val freshnessLabel = when {
                    card.lastUpdatedMs == 0L -> "No GPS fix yet"
                    card.isStale -> "Last Known (Stale) • ${timeFmt.format(Date(card.lastUpdatedMs))}"
                    else -> "Live • ${timeFmt.format(Date(card.lastUpdatedMs))}"
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fleet_staff_card_${card.staffId}"),
                    shape = RoundedCornerShape(16.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(card.staffName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepNavyText)
                                Text(
                                    text = "${card.vehicleName.ifBlank { "No Vehicle" }} • ${card.dutyStatus}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkSlateSecondary
                                )
                            }
                            FleetStatusChip(
                                label = if (card.isLive && !card.isStale) "LIVE" else if (card.lastUpdatedMs > 0L) "STALE" else "OFFLINE",
                                color = statusColor
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = freshnessLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (latestTel != null && latestTel.batteryPercent in 0..100) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.BatteryStd, contentDescription = "Battery", tint = DarkSlateSecondary, modifier = Modifier.size(14.dp))
                                    Text("${latestTel.batteryPercent}%", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                                }
                            }
                            if (card.accuracyMeters > 0f) {
                                Text("±${card.accuracyMeters.toInt()}m", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                            }
                        }

                        if (card.latitude != null && card.longitude != null) {
                            Text(
                                text = "GPS: ${String.format(Locale.US, "%.5f", card.latitude)}, ${String.format(Locale.US, "%.5f", card.longitude)} • ${String.format(Locale.US, "%.1f", card.distanceKmToday)} km today",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepNavyText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onFocusMap(MapFocusTarget(card.staffName, card.latitude, card.longitude))
                                        GoogleMapsNavigator.openLocationInGoogleMaps(context, card.latitude, card.longitude, card.staffName)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Map", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { onOpenTripHistory(card.staffId) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Trip History", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleTrackingPanel(
    currentUser: UserAccountEntity,
    vehicles: List<VehicleLiveOverview>,
    onSelectVehicleDetail: (VehicleLiveOverview) -> Unit,
    onFocusMap: (MapFocusTarget) -> Unit
) {
    val context = LocalContext.current
    val visibleVehicles = remember(currentUser, vehicles) {
        if (currentUser.role == UserRole.STAFF) vehicles.filter { it.vehicle.staffUserId == currentUser.id }
        else vehicles
    }
    var statusFilter by remember { mutableStateOf<FleetVehicleStatus?>(null) }
    val filtered = remember(visibleVehicles, statusFilter) {
        if (statusFilter == null) visibleVehicles else visibleVehicles.filter { it.computedStatus == statusFilter }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 7-status quick filter chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = statusFilter == null,
                onClick = { statusFilter = null },
                label = { Text("All (${visibleVehicles.size})") }
            )
            FilterChip(
                selected = statusFilter == FleetVehicleStatus.MOVING,
                onClick = { statusFilter = FleetVehicleStatus.MOVING },
                label = { Text("Moving") }
            )
            FilterChip(
                selected = statusFilter == FleetVehicleStatus.ON_DELIVERY,
                onClick = { statusFilter = FleetVehicleStatus.ON_DELIVERY },
                label = { Text("Delivery") }
            )
            FilterChip(
                selected = statusFilter == FleetVehicleStatus.EMERGENCY,
                onClick = { statusFilter = FleetVehicleStatus.EMERGENCY },
                label = { Text("Alert") }
            )
        }

        if (filtered.isEmpty()) {
            FleetEmptyStateCard("No vehicles match the selected status filter.")
        } else {
            filtered.forEach { v ->
                val badgeColor = when (v.computedStatus) {
                    FleetVehicleStatus.EMERGENCY -> ErrorDarkRed
                    FleetVehicleStatus.MOVING, FleetVehicleStatus.ON_DELIVERY -> SuccessDarkGreen
                    FleetVehicleStatus.MAINTENANCE -> MetallicOrange
                    FleetVehicleStatus.OFFLINE -> DarkSlateSecondary
                    else -> RoyalElectricBlue
                }
                Surface(
                    onClick = { onSelectVehicleDetail(v) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fleet_vehicle_card_${v.vehicle.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, if (v.computedStatus == FleetVehicleStatus.EMERGENCY) ErrorDarkRed else ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = badgeColor)
                                Column {
                                    Text(v.vehicle.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepNavyText)
                                    Text(
                                        text = "${v.profile.registrationNumber.ifBlank { "UAQ Fleet" }} • Driver: ${v.assignedStaffName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkSlateSecondary
                                    )
                                }
                            }
                            FleetStatusChip(label = v.computedStatus.label.uppercase(), color = badgeColor)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Distance: ${String.format(Locale.US, "%.1f", v.dailyDistanceKm)} km", style = MaterialTheme.typography.labelSmall, color = DeepNavyText)
                            Text("Deliveries: ${v.todayCompletedDeliveries} done / ${v.todayPendingDeliveries} open", style = MaterialTheme.typography.labelSmall, color = DeepNavyText)
                            Text("Odo: ${v.profile.odometerKm.toInt()} km", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                        }

                        if (v.prolongedStopMinutes >= 15) {
                            Text(
                                text = "Stationary for ${v.prolongedStopMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MetallicOrange,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onSelectVehicleDetail(v) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Vehicle Details")
                            }
                            if (v.latitude != null && v.longitude != null) {
                                Button(
                                    onClick = {
                                        onFocusMap(MapFocusTarget(v.vehicle.name, v.latitude, v.longitude))
                                        GoogleMapsNavigator.openLocationInGoogleMaps(context, v.latitude, v.longitude, v.vehicle.name)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Map")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleDetailDialog(
    overview: VehicleLiveOverview,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${overview.vehicle.name} — Live Vehicle Card", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status: ${overview.computedStatus.label}", fontWeight = FontWeight.SemiBold, color = RoyalElectricBlue)
                Text("Registration: ${overview.profile.registrationNumber.ifBlank { "Not configured" }}")
                Text("Assigned Staff: ${overview.assignedStaffName}")
                Text("Next Service Due: ${overview.profile.nextServiceDueDate.ifBlank { "Not scheduled" }} (${overview.profile.nextServiceOdometerKm.toInt()} km)")
                Text("Insurance Expiry: ${overview.profile.insuranceExpiryDate.ifBlank { "Not set" }}")
                Text("Registration Expiry: ${overview.profile.registrationExpiryDate.ifBlank { "Not set" }}")
                Text("Odometer: ${overview.profile.odometerKm.toInt()} km • Daily GPS: ${String.format(Locale.US, "%.1f", overview.dailyDistanceKm)} km")
                Text("Deliveries Today: ${overview.todayCompletedDeliveries} completed, ${overview.todayPendingDeliveries} pending")
                Text("Last GPS: ${if (overview.lastGpsUpdateMs > 0L) timeFmt.format(Date(overview.lastGpsUpdateMs)) else "No fix recorded"}")
                if (overview.latitude != null && overview.longitude != null) {
                    Text("Coordinates: ${String.format(Locale.US, "%.5f", overview.latitude)}, ${String.format(Locale.US, "%.5f", overview.longitude)} (±${overview.accuracyMeters.toInt()}m)")
                }
                if (overview.spoofingRiskFlagged) {
                    Text("Advisory: Mock-location flag observed in device telemetry (verify GPS settings).", color = MetallicOrange)
                }
            }
        },
        confirmButton = {
            if (overview.latitude != null && overview.longitude != null) {
                Button(onClick = {
                    GoogleMapsNavigator.openLocationInGoogleMaps(context, overview.latitude, overview.longitude, overview.vehicle.name)
                }) {
                    Text("Open Google Maps")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DispatchControlCenterPanel(
    currentUser: UserAccountEntity,
    dispatches: List<FleetDispatchAssignmentEntity>,
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    vehicleOverviews: List<VehicleLiveOverview>,
    requireCustomerOtp: Boolean,
    findNearestVehicle: (Double, Double) -> Pair<VehicleLiveOverview, Double>?,
    onCreateDispatch: (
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
        notes: String
    ) -> Unit,
    onSubmitProof: (
        dispatchId: Long,
        newStatus: String,
        photoUri: String,
        signatureJson: String,
        otp: String,
        failedReason: String,
        feedback: String,
        rating: Int
    ) -> Unit
) {
    val context = LocalContext.current
    val isAdmin = currentUser.role == UserRole.ADMIN
    val isReadOnly = currentUser.role.isReadOnlyRole
    val visibleDispatches = remember(currentUser, dispatches) {
        if (currentUser.role == UserRole.STAFF) dispatches.filter { it.assignedStaffId == currentUser.id }
        else dispatches
    }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeProofDispatch by remember { mutableStateOf<FleetDispatchAssignmentEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FleetInfoBanner(
            text = "Stock Safety Rule: GPS and dispatch proof never auto-modify cylinder stock. Record full/empty stock changes only via the C&A GAS QR/Stock ledger."
        )

        if (isAdmin) {
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("fleet_create_dispatch_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Assign New Delivery (Smart Dispatch)", fontWeight = FontWeight.Bold)
            }
        }

        if (visibleDispatches.isEmpty()) {
            FleetEmptyStateCard("No delivery assignments scheduled for this date.")
        } else {
            visibleDispatches.forEach { d ->
                val statusColor = when (d.status) {
                    "COMPLETED" -> SuccessDarkGreen
                    "FAILED" -> ErrorDarkRed
                    "IN_TRANSIT" -> MetallicOrange
                    else -> RoyalElectricBlue
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fleet_dispatch_card_${d.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("#${d.sequenceOrder} • ${d.customerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepNavyText)
                                Text(d.productSummary, style = MaterialTheme.typography.bodySmall, color = DarkSlateSecondary)
                            }
                            FleetStatusChip(label = "${d.priority} • ${d.status}", color = statusColor)
                        }
                        Text(
                            text = "Driver: ${d.assignedStaffName.ifBlank { "Unassigned" }} (${d.vehicleName.ifBlank { "No Vehicle" }})",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepNavyText
                        )
                        if (d.customerAddress.isNotBlank()) {
                            Text("Address: ${d.customerAddress}", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                        }
                        if (d.proofPhotoUri.isNotBlank() || d.signaturePointsJson.isNotBlank() || d.customerOtpVerified) {
                            Text(
                                text = "Proof: ${if (d.proofPhotoUri.isNotBlank()) "Photo ✓ " else ""}${if (d.signaturePointsJson.isNotBlank()) "Signature ✓ " else ""}${if (d.customerOtpVerified) "OTP ✓" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessDarkGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (d.failedReason.isNotBlank()) {
                            Text("Failed Reason: ${d.failedReason}", style = MaterialTheme.typography.labelSmall, color = ErrorDarkRed)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (d.customerLat != null && d.customerLng != null) {
                                OutlinedButton(
                                    onClick = { GoogleMapsNavigator.openDirectionsInGoogleMaps(context, d.customerLat, d.customerLng) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Navigate")
                                }
                            }
                            if (!isReadOnly && d.status != "COMPLETED") {
                                Button(
                                    onClick = { activeProofDispatch = d },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("fleet_delivery_proof_btn_${d.id}"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange)
                                ) {
                                    Text("Update / Proof", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && isAdmin) {
        CreateDispatchDialog(
            staffUsers = staffUsers.filter { it.role == UserRole.STAFF && it.isActive },
            vehicles = vehicles,
            nextSequence = visibleDispatches.size + 1,
            findNearestVehicle = findNearestVehicle,
            onDismiss = { showCreateDialog = false },
            onSave = { name, phone, addr, lat, lng, summary, prio, seq, staffId, staffName, vehId, vehName, notes ->
                onCreateDispatch(name, phone, addr, lat, lng, summary, prio, seq, staffId, staffName, vehId, vehName, notes)
                showCreateDialog = false
            }
        )
    }

    activeProofDispatch?.let { target ->
        DeliveryProofDialog(
            dispatch = target,
            requireCustomerOtp = requireCustomerOtp,
            onDismiss = { activeProofDispatch = null },
            onSubmit = { status, photoUri, sigJson, otp, failReason, feedback, rating ->
                onSubmitProof(target.id, status, photoUri, sigJson, otp, failReason, feedback, rating)
                activeProofDispatch = null
            }
        )
    }
}

@Composable
private fun CreateDispatchDialog(
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    nextSequence: Int,
    findNearestVehicle: (Double, Double) -> Pair<VehicleLiveOverview, Double>?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double?, Double?, String, String, Int, Long, String, Long, String, String) -> Unit
) {
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("Umm Al Quwain Industrial Area") }
    var latText by remember { mutableStateOf("25.5647") }
    var lngText by remember { mutableStateOf("55.5552") }
    var productSummary by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("NORMAL") }
    var selectedStaffIdx by remember { mutableIntStateOf(0) }
    var nearestHint by remember { mutableStateOf<String?>(null) }

    val selectedStaff = staffUsers.getOrNull(selectedStaffIdx)
    val assignedVehicle = vehicles.firstOrNull { it.staffUserId == selectedStaff?.id } ?: vehicles.firstOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Smart Delivery Dispatch", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Customer Name *") }, singleLine = true)
                OutlinedTextField(value = productSummary, onValueChange = { productSummary = it }, label = { Text("Cylinders / Gas Summary *") }, singleLine = true)
                OutlinedTextField(value = customerAddress, onValueChange = { customerAddress = it }, label = { Text("Delivery Address (UAQ)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Lng") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedButton(
                    onClick = {
                        val lat = latText.toDoubleOrNull()
                        val lng = lngText.toDoubleOrNull()
                        if (lat != null && lng != null) {
                            val nearest = findNearestVehicle(lat, lng)
                            if (nearest != null) {
                                nearestHint = "Nearest live vehicle: ${nearest.first.vehicle.name} (${String.format(Locale.US, "%.1f", nearest.second)} km away)"
                                val idx = staffUsers.indexOfFirst { it.id == nearest.first.vehicle.staffUserId }
                                if (idx >= 0) selectedStaffIdx = idx
                            } else {
                                nearestHint = "No active live vehicle GPS fix available right now."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Find Nearest Available Vehicle")
                }
                nearestHint?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = RoyalElectricBlue) }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NORMAL", "HIGH", "URGENT").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                    }
                }

                if (staffUsers.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { selectedStaffIdx = (selectedStaffIdx + 1) % staffUsers.size },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Driver: ${selectedStaff?.displayName ?: "Select"} (${assignedVehicle?.name ?: "No Vehicle"})")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        customerName,
                        customerPhone,
                        customerAddress,
                        latText.toDoubleOrNull(),
                        lngText.toDoubleOrNull(),
                        productSummary,
                        priority,
                        nextSequence,
                        selectedStaff?.id ?: 0L,
                        selectedStaff?.displayName ?: "",
                        assignedVehicle?.id ?: 0L,
                        assignedVehicle?.name ?: "",
                        ""
                    )
                },
                enabled = customerName.isNotBlank() && productSummary.isNotBlank()
            ) {
                Text("Assign Delivery")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeliveryProofDialog(
    dispatch: FleetDispatchAssignmentEntity,
    requireCustomerOtp: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, Int) -> Unit
) {
    var selectedStatus by remember { mutableStateOf("COMPLETED") }
    var photoUri by remember { mutableStateOf(dispatch.proofPhotoUri) }
    var otpText by remember { mutableStateOf("") }
    var failedReason by remember { mutableStateOf("") }
    var feedbackText by remember { mutableStateOf("") }
    var rating by remember { mutableIntStateOf(5) }
    val signatureStrokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delivery Proof — ${dispatch.customerName}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("IN_TRANSIT", "COMPLETED", "FAILED").forEach { st ->
                        FilterChip(selected = selectedStatus == st, onClick = { selectedStatus = st }, label = { Text(st.replace('_', ' ')) })
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoUri.isNotBlank()) "Delivery Photo Attached ✓" else "Attach Delivery Proof Photo")
                }

                // Touch Signature Pad
                Text("Customer Signature (Sign below):", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .background(ElectricBlueSoft, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start -> activeStroke = listOf(start) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activeStroke = activeStroke + change.position
                                },
                                onDragEnd = {
                                    if (activeStroke.size >= 2) signatureStrokes.add(activeStroke)
                                    activeStroke = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        (signatureStrokes + listOf(activeStroke)).forEach { pts ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(path, color = DeepNavyText, style = Stroke(width = 4f, cap = StrokeCap.Round))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = otpText,
                    onValueChange = { otpText = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text(if (requireCustomerOtp) "Customer 4-Digit OTP *" else "Customer OTP (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (selectedStatus == "FAILED") {
                    OutlinedTextField(
                        value = failedReason,
                        onValueChange = { failedReason = it },
                        label = { Text("Failed Delivery Reason *") },
                        singleLine = true
                    )
                } else {
                    OutlinedTextField(
                        value = feedbackText,
                        onValueChange = { feedbackText = it },
                        label = { Text("Customer Feedback (Optional)") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val sigJson = if (signatureStrokes.isNotEmpty()) {
                    "{\"strokes\":${signatureStrokes.size},\"points\":${signatureStrokes.sumOf { it.size }}}"
                } else ""
                onSubmit(selectedStatus, photoUri, sigJson, otpText, failedReason, feedbackText, rating)
            }) {
                Text("Save Proof")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AttendanceAndShiftHandoverPanel(
    currentUser: UserAccountEntity,
    attendanceRows: List<StaffAttendanceEntity>,
    handovers: List<FleetShiftHandoverEntity>,
    nextStep: AttendanceStep?,
    assignedVehicle: VehicleEntity?,
    onExecuteAttendanceStep: (AttendanceStep) -> Unit,
    onSaveShiftHandover: (
        vehicleId: Long,
        vehicleName: String,
        vehicleHandoverConfirmed: Boolean,
        driverSafetyPassed: Boolean,
        cylinderLoadSafetyPassed: Boolean,
        odoStart: Double,
        odoEnd: Double,
        notes: String
    ) -> Unit
) {
    val isReadOnly = currentUser.role.isReadOnlyRole
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }
    var handoverConfirmed by remember { mutableStateOf(true) }
    var driverSafetyOk by remember { mutableStateOf(true) }
    var cylinderSafetyOk by remember { mutableStateOf(true) }
    var odoStartText by remember { mutableStateOf("") }
    var odoEndText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isReadOnly && currentUser.role == UserRole.STAFF) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = GlossyCardWhite,
                border = BorderStroke(1.dp, ChromeBorderLight)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shift Duty & Safety Handover", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepNavyText)
                    if (nextStep != null) {
                        Button(
                            onClick = { onExecuteAttendanceStep(nextStep) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_next_attendance_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessDarkGreen)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Record: ${nextStep.name.replace('_', ' ')}", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("All 4 daily shift steps completed for today.", style = MaterialTheme.typography.bodySmall, color = SuccessDarkGreen)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = handoverConfirmed, onCheckedChange = { handoverConfirmed = it })
                        Text("Vehicle key & documents handover confirmed", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = driverSafetyOk, onCheckedChange = { driverSafetyOk = it })
                        Text("Driver safety checklist (brakes, lights, fire extinguisher)", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = cylinderSafetyOk, onCheckedChange = { cylinderSafetyOk = it })
                        Text("LPG cylinder valves, caps & straps safety verified", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = odoStartText,
                            onValueChange = { odoStartText = it },
                            label = { Text("Start Odo (km)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = odoEndText,
                            onValueChange = { odoEndText = it },
                            label = { Text("End Odo (km)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Handover Notes") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            onSaveShiftHandover(
                                assignedVehicle?.id ?: 0L,
                                assignedVehicle?.name ?: "",
                                handoverConfirmed,
                                driverSafetyOk,
                                cylinderSafetyOk,
                                odoStartText.toDoubleOrNull() ?: 0.0,
                                odoEndText.toDoubleOrNull() ?: 0.0,
                                notes
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_save_handover_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Confirm Vehicle Handover & Safety", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val visibleAtt = if (currentUser.role == UserRole.STAFF) attendanceRows.filter { it.staffId == currentUser.id } else attendanceRows
        if (visibleAtt.isEmpty()) {
            FleetEmptyStateCard("No shift attendance records logged for this date.")
        } else {
            visibleAtt.forEach { att ->
                val ho = handovers.firstOrNull { it.staffId == att.staffId }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${att.staffName} (${att.vehicleName.ifBlank { "Staff" }})", fontWeight = FontWeight.Bold, color = DeepNavyText)
                        Text(
                            text = "In: ${if (att.dutyStartMs > 0L) timeFmt.format(Date(att.dutyStartMs)) else "—"} • Lunch: ${if (att.lunchOutMs > 0L) timeFmt.format(Date(att.lunchOutMs)) else "—"}/${if (att.lunchInMs > 0L) timeFmt.format(Date(att.lunchInMs)) else "—"} • Close: ${if (att.dutyCloseMs > 0L) timeFmt.format(Date(att.dutyCloseMs)) else "—"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                        if (ho != null) {
                            Text(
                                text = "Handover: ${if (ho.vehicleHandoverConfirmed) "✓" else "—"} • Driver Safety: ${if (ho.driverSafetyChecklistPassed) "✓" else "—"} • Cylinder Load Safety: ${if (ho.cylinderLoadSafetyPassed) "✓" else "—"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessDarkGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeofenceManagementPanel(
    currentUser: UserAccountEntity,
    geofences: List<FleetGeofenceEntity>,
    events: List<FleetGeofenceEventEntity>,
    onSaveGeofence: (name: String, zoneType: String, lat: Double, lng: Double, radiusMeters: Double, cooldownMin: Int) -> Unit,
    onDeleteGeofence: (Long) -> Unit,
    onFocusMap: (MapFocusTarget) -> Unit
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    var showAddDialog by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isAdmin) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_add_geofence_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
            ) {
                Icon(Icons.Default.Radar, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Geofence Zone", fontWeight = FontWeight.Bold)
            }
        }

        geofences.forEach { gf ->
            Surface(
                onClick = { onFocusMap(MapFocusTarget(gf.name, gf.latitude, gf.longitude)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = GlossyCardWhite,
                border = BorderStroke(1.dp, ChromeBorderLight)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(gf.name, fontWeight = FontWeight.Bold, color = DeepNavyText)
                        Text(
                            text = "${gf.zoneType} • Radius ${gf.radiusMeters.toInt()}m • Cooldown ${gf.cooldownMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.5f", gf.latitude)}, ${String.format(Locale.US, "%.5f", gf.longitude)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoyalElectricBlue
                        )
                    }
                    if (isAdmin) {
                        IconButton(onClick = { onDeleteGeofence(gf.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Geofence", tint = ErrorDarkRed)
                        }
                    }
                }
            }
        }

        Text("Recent Geofence Entry / Exit Events", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepNavyText)
        val visibleEvents = if (currentUser.role == UserRole.STAFF) events.filter { it.staffId == currentUser.id } else events
        if (visibleEvents.isEmpty()) {
            FleetEmptyStateCard("No geofence entry/exit events recorded yet.")
        } else {
            visibleEvents.take(20).forEach { ev ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ev.staffName} • ${ev.geofenceName}", fontWeight = FontWeight.SemiBold, color = DeepNavyText)
                            Text("${timeFmt.format(Date(ev.recordedAtMs))} • Accuracy ±${ev.accuracyMeters.toInt()}m", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                        }
                        FleetStatusChip(label = ev.eventType, color = if (ev.eventType == "ENTER") SuccessDarkGreen else MetallicOrange)
                    }
                }
            }
        }
    }

    if (showAddDialog && isAdmin) {
        var name by remember { mutableStateOf("") }
        var zoneType by remember { mutableStateOf("AUTHORIZED_DELIVERY") }
        var latStr by remember { mutableStateOf("25.5647") }
        var lngStr by remember { mutableStateOf("55.5552") }
        var radiusStr by remember { mutableStateOf("300") }
        var cooldownStr by remember { mutableStateOf("10") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Create Geofence Zone", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Zone Name *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("STORE", "AUTHORIZED_DELIVERY", "RESTRICTED").forEach { z ->
                            FilterChip(selected = zoneType == z, onClick = { zoneType = z }, label = { Text(z.take(10)) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = latStr, onValueChange = { latStr = it }, label = { Text("Latitude") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = lngStr, onValueChange = { lngStr = it }, label = { Text("Longitude") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = radiusStr, onValueChange = { radiusStr = it }, label = { Text("Radius (m)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                        OutlinedTextField(value = cooldownStr, onValueChange = { cooldownStr = it }, label = { Text("Cooldown (m)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveGeofence(
                            name,
                            zoneType,
                            latStr.toDoubleOrNull() ?: 25.5647,
                            lngStr.toDoubleOrNull() ?: 55.5552,
                            radiusStr.toDoubleOrNull() ?: 300.0,
                            cooldownStr.toIntOrNull() ?: 10
                        )
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Save Zone") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun TripHistoryReplayPanel(
    currentUser: UserAccountEntity,
    telemetryForDate: List<OfflineGpsSyncQueueEntity>,
    selectedStaffId: Long?,
    onSelectStaffId: (Long?) -> Unit,
    onFocusMap: (MapFocusTarget) -> Unit
) {
    val scopedPoints = remember(currentUser, telemetryForDate, selectedStaffId) {
        val allowed = if (currentUser.role == UserRole.STAFF) {
            telemetryForDate.filter { it.staffId == currentUser.id }
        } else {
            if (selectedStaffId != null) telemetryForDate.filter { it.staffId == selectedStaffId }
            else telemetryForDate
        }
        allowed.sortedBy { it.recordedAtMs }
    }
    var replayIndex by remember(scopedPoints.size) { mutableFloatStateOf(0f) }
    val timeFmt = remember { SimpleDateFormat("hh:mm:ss a", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (currentUser.role != UserRole.STAFF && selectedStaffId != null) {
            OutlinedButton(onClick = { onSelectStaffId(null) }) {
                Text("Showing Selected Staff • Tap to Show All Fleet Points")
            }
        }
        if (scopedPoints.isEmpty()) {
            FleetEmptyStateCard("No recorded GPS trip points for this date. Real points appear automatically during active shifts.")
        } else {
            val idx = replayIndex.toInt().coerceIn(0, scopedPoints.lastIndex)
            val currentPt = scopedPoints[idx]
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = GlossyCardWhite,
                border = BorderStroke(1.dp, ChromeBorderLight)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trip Replay (${idx + 1} / ${scopedPoints.size} real GPS points)", fontWeight = FontWeight.Bold, color = DeepNavyText)
                    if (scopedPoints.size > 1) {
                        Slider(
                            value = replayIndex,
                            onValueChange = {
                                replayIndex = it
                                val pt = scopedPoints[it.toInt().coerceIn(0, scopedPoints.lastIndex)]
                                onFocusMap(MapFocusTarget("${pt.staffName} Replay", pt.latitude, pt.longitude))
                            },
                            valueRange = 0f..scopedPoints.lastIndex.toFloat()
                        )
                    }
                    Text(
                        text = "${currentPt.staffName} (${currentPt.vehicleName.ifBlank { "Staff" }}) • ${timeFmt.format(Date(currentPt.recordedAtMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = RoyalElectricBlue
                    )
                    Text(
                        text = "GPS: ${String.format(Locale.US, "%.5f", currentPt.latitude)}, ${String.format(Locale.US, "%.5f", currentPt.longitude)} • Speed: ${String.format(Locale.US, "%.1f", currentPt.speedMps * 3.6)} km/h • Accuracy: ±${currentPt.accuracyMeters.toInt()}m • Sync: ${if (currentPt.syncedToCloud) "Synced" else "Queued Offline"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkSlateSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun FleetStatusChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun FleetInfoBanner(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ElectricBlueSoft,
        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.LocationOn, contentDescription = null, tint = RoyalElectricBlue, modifier = Modifier.size(18.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = DeepNavyText)
        }
    }
}

@Composable
fun FleetEmptyStateCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = GlossyCardWhite,
        border = BorderStroke(1.dp, ChromeBorderLight)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = DarkSlateSecondary,
            modifier = Modifier.padding(16.dp)
        )
    }
}
