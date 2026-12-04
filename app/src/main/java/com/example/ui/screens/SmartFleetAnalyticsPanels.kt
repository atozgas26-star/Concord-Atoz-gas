package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FleetExpenseEntity
import com.example.data.local.FleetFuelEntryEntity
import com.example.data.local.FleetIncidentEntity
import com.example.data.local.FleetMaintenanceEntity
import com.example.data.local.FleetSettingsEntity
import com.example.data.local.FleetSmartNotificationEntity
import com.example.data.local.FleetVehicleProfileEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.data.repository.FairStaffPerformanceReport
import com.example.data.repository.FleetVehicleStatus
import com.example.data.repository.FuelEfficiencySummary
import com.example.data.repository.VehicleLiveOverview
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.GlossyCardWhite
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SuccessDarkGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StaffPerformancePanel(
    currentUser: UserAccountEntity,
    reports: List<FairStaffPerformanceReport>
) {
    val visible = remember(currentUser, reports) {
        if (currentUser.role == UserRole.STAFF) reports.filter { it.staffId == currentUser.id } else reports
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FleetInfoBanner("Fair Performance Policy: GPS signal loss or network delays are never penalized. Cylinder balances are verified via QR/Stock ledger.")
        if (visible.isEmpty()) {
            FleetEmptyStateCard("No active staff performance records yet.")
        } else {
            visible.forEach { p ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(p.staffName, fontWeight = FontWeight.Bold, color = DeepNavyText)
                                Text("Vehicle: ${p.vehicleName}", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                            }
                            FleetStatusChip(label = "${p.deliverySuccessPercent}% Success", color = SuccessDarkGreen)
                        }
                        Text(
                            text = "Deliveries: ${p.completedDeliveries} done • ${p.pendingDeliveries} open • ${p.failedDeliveries} failed",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeepNavyText
                        )
                        Text(
                            text = "Recorded GPS Distance: ${String.format(Locale.US, "%.1f", p.totalRecordedDistanceKm)} km • Shift Days: ${p.attendanceDaysLogged} • Safety Inspections: ${p.inspectionComplianceCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                        if (p.averageCustomerRating > 0.0) {
                            Text("Customer Rating: ${p.averageCustomerRating} / 5.0", style = MaterialTheme.typography.labelSmall, color = RoyalElectricBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleManagementPanel(
    currentUser: UserAccountEntity,
    vehicleOverviews: List<VehicleLiveOverview>,
    onUpdateProfile: (FleetVehicleProfileEntity) -> Unit
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    var editingOverview by remember { mutableStateOf<VehicleLiveOverview?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        vehicleOverviews.forEach { v ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = GlossyCardWhite,
                border = BorderStroke(1.dp, ChromeBorderLight)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(v.vehicle.name, fontWeight = FontWeight.Bold, color = DeepNavyText)
                            Text("Reg #: ${v.profile.registrationNumber.ifBlank { "Not set" }} • Next Service: ${v.profile.nextServiceDueDate.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = DarkSlateSecondary)
                        }
                        FleetStatusChip(label = v.computedStatus.label, color = RoyalElectricBlue)
                    }
                    Text(
                        text = "Odometer: ${v.profile.odometerKm.toInt()} km • Service Odo: ${v.profile.nextServiceOdometerKm.toInt()} km • Ins Exp: ${v.profile.insuranceExpiryDate.ifBlank { "—" }} • Reg Exp: ${v.profile.registrationExpiryDate.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkSlateSecondary
                    )
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = { editingOverview = v },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Registration, Insurance & Status")
                        }
                    }
                }
            }
        }
    }

    editingOverview?.let { target ->
        var regNo by remember(target.vehicle.id) { mutableStateOf(target.profile.registrationNumber) }
        var nextSvcDate by remember(target.vehicle.id) { mutableStateOf(target.profile.nextServiceDueDate) }
        var nextSvcOdo by remember(target.vehicle.id) { mutableStateOf(target.profile.nextServiceOdometerKm.toInt().toString()) }
        var odo by remember(target.vehicle.id) { mutableStateOf(target.profile.odometerKm.toInt().toString()) }
        var insExp by remember(target.vehicle.id) { mutableStateOf(target.profile.insuranceExpiryDate) }
        var regExp by remember(target.vehicle.id) { mutableStateOf(target.profile.registrationExpiryDate) }
        var notes by remember(target.vehicle.id) { mutableStateOf(target.profile.notes) }
        var status by remember(target.vehicle.id) { mutableStateOf(target.profile.vehicleStatus) }

        AlertDialog(
            onDismissRequest = { editingOverview = null },
            title = { Text("Manage ${target.vehicle.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = regNo, onValueChange = { regNo = it }, label = { Text("Registration Plate (UAQ)") }, singleLine = true)
                    OutlinedTextField(value = nextSvcDate, onValueChange = { nextSvcDate = it }, label = { Text("Next Service Date (YYYY-MM-DD)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = odo, onValueChange = { odo = it }, label = { Text("Odo (km)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                        OutlinedTextField(value = nextSvcOdo, onValueChange = { nextSvcOdo = it }, label = { Text("Next Svc (km)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    }
                    OutlinedTextField(value = insExp, onValueChange = { insExp = it }, label = { Text("Insurance Expiry (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = regExp, onValueChange = { regExp = it }, label = { Text("Registration Expiry (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Compliance Notes") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(FleetVehicleStatus.AVAILABLE, FleetVehicleStatus.MAINTENANCE, FleetVehicleStatus.EMERGENCY).forEach { st ->
                            FilterChip(selected = status == st.name, onClick = { status = st.name }, label = { Text(st.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(
                        target.profile.copy(
                            registrationNumber = regNo.trim(),
                            nextServiceDueDate = nextSvcDate.trim(),
                            nextServiceOdometerKm = nextSvcOdo.toDoubleOrNull() ?: target.profile.nextServiceOdometerKm,
                            odometerKm = odo.toDoubleOrNull() ?: target.profile.odometerKm,
                            insuranceExpiryDate = insExp.trim(),
                            registrationExpiryDate = regExp.trim(),
                            notes = notes.trim(),
                            vehicleStatus = status
                        )
                    )
                    editingOverview = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingOverview = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FuelManagementPanel(
    currentUser: UserAccountEntity,
    vehicles: List<VehicleEntity>,
    fuelEntries: List<FleetFuelEntryEntity>,
    summaries: List<FuelEfficiencySummary>,
    onRecordFuel: (vehicleId: Long, vehicleName: String, liters: Double, totalAed: Double, odoKm: Double, receiptUri: String, notes: String) -> Unit
) {
    val isReadOnly = currentUser.role.isReadOnlyRole
    var showAddDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isReadOnly) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_add_fuel_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
            ) {
                Icon(Icons.Default.LocalGasStation, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Log Fuel Refill (AED)", fontWeight = FontWeight.Bold)
            }
        }

        summaries.forEach { s ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = GlossyCardWhite,
                border = BorderStroke(1.dp, if (s.unusualConsumptionAlert) ErrorDarkRed else ChromeBorderLight)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.vehicleName, fontWeight = FontWeight.Bold, color = DeepNavyText)
                        FleetStatusChip(
                            label = if (s.unusualConsumptionAlert) "UNUSUAL FUEL" else "AED ${String.format(Locale.US, "%.2f", s.totalAed)}",
                            color = if (s.unusualConsumptionAlert) ErrorDarkRed else SuccessDarkGreen
                        )
                    }
                    Text(
                        text = "${String.format(Locale.US, "%.1f", s.totalLiters)} L • Odo Distance: ${String.format(Locale.US, "%.1f", s.distanceKm)} km • Cost/km: ${s.costPerKmAed?.let { "AED ${String.format(Locale.US, "%.2f", it)}" } ?: "Need 2+ odo entries"} • Eff: ${s.kmPerLiter?.let { "${String.format(Locale.US, "%.1f", it)} km/L" } ?: "—"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkSlateSecondary
                    )
                }
            }
        }

        val visibleEntries = if (currentUser.role == UserRole.STAFF) fuelEntries.filter { it.staffId == currentUser.id } else fuelEntries
        if (visibleEntries.isEmpty()) {
            FleetEmptyStateCard("No fuel refill logs yet. Fuel entries automatically post to Fleet Expenses (AED).")
        } else {
            visibleEntries.take(25).forEach { f ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${f.vehicleName} • ${f.businessDate} • AED ${String.format(Locale.US, "%.2f", f.totalAed)}", fontWeight = FontWeight.SemiBold, color = DeepNavyText)
                        Text("${String.format(Locale.US, "%.1f", f.liters)} L @ AED ${String.format(Locale.US, "%.2f", f.pricePerLiterAed)}/L • Odo ${f.odometerKm.toInt()} km • By ${f.recordedBy}", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                    }
                }
            }
        }
    }

    if (showAddDialog && !isReadOnly) {
        val scopedVehicles = if (currentUser.role == UserRole.STAFF) {
            vehicles.filter { it.staffUserId == currentUser.id }.ifEmpty { vehicles }
        } else vehicles
        var vIdx by remember { mutableIntStateOf(0) }
        var litersText by remember { mutableStateOf("") }
        var aedText by remember { mutableStateOf("") }
        var odoText by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var receiptUri by remember { mutableStateOf("") }
        val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) receiptUri = uri.toString()
        }
        val selectedVeh = scopedVehicles.getOrNull(vIdx)

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Log Fuel Entry (AED)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (scopedVehicles.isNotEmpty()) {
                        OutlinedButton(onClick = { vIdx = (vIdx + 1) % scopedVehicles.size }, modifier = Modifier.fillMaxWidth()) {
                            Text("Vehicle: ${selectedVeh?.name ?: "Select"}")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = litersText, onValueChange = { litersText = it }, label = { Text("Liters *") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                        OutlinedTextField(value = aedText, onValueChange = { aedText = it }, label = { Text("Total AED *") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                    OutlinedTextField(value = odoText, onValueChange = { odoText = it }, label = { Text("Odometer (km) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Station / Notes") }, singleLine = true)
                    OutlinedButton(
                        onClick = { receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (receiptUri.isNotBlank()) "Fuel Receipt Attached ✓" else "Attach Receipt Photo")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRecordFuel(
                            selectedVeh?.id ?: 0L,
                            selectedVeh?.name ?: "Fleet Vehicle",
                            litersText.toDoubleOrNull() ?: 0.0,
                            aedText.toDoubleOrNull() ?: 0.0,
                            odoText.toDoubleOrNull() ?: 0.0,
                            receiptUri,
                            notes
                        )
                        showAddDialog = false
                    },
                    enabled = (litersText.toDoubleOrNull() ?: 0.0) > 0 && (aedText.toDoubleOrNull() ?: 0.0) > 0
                ) { Text("Save Fuel Log") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MaintenanceAndInspectionPanel(
    currentUser: UserAccountEntity,
    vehicles: List<VehicleEntity>,
    records: List<FleetMaintenanceEntity>,
    onRecordMaintenance: (vehicleId: Long, vehicleName: String, recordType: String, title: String, notes: String, costAed: Double, odoKm: Double, nextDueDate: String, checklistPassed: Boolean) -> Unit
) {
    val isReadOnly = currentUser.role.isReadOnlyRole
    var showAddDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isReadOnly) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_add_maintenance_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
            ) {
                Icon(Icons.Default.Build, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (currentUser.role == UserRole.ADMIN) "Log Service / Repair / Inspection" else "Submit Vehicle Inspection / Breakdown", fontWeight = FontWeight.Bold)
            }
        }
        if (records.isEmpty()) {
            FleetEmptyStateCard("No maintenance or vehicle inspection records yet.")
        } else {
            records.forEach { m ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, if (m.recordType == "BREAKDOWN") ErrorDarkRed else ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${m.vehicleName} — ${m.title}", fontWeight = FontWeight.Bold, color = DeepNavyText)
                            FleetStatusChip(label = m.recordType, color = if (m.recordType == "BREAKDOWN") ErrorDarkRed else RoyalElectricBlue)
                        }
                        Text(
                            text = "${m.businessDate} • Cost: AED ${String.format(Locale.US, "%.2f", m.costAed)} • Odo: ${m.odometerKm.toInt()} km • Checklist: ${if (m.checklistPassed) "PASS" else "ISSUE"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                        if (m.nextDueDate.isNotBlank()) {
                            Text("Next Due: ${m.nextDueDate}", style = MaterialTheme.typography.labelSmall, color = MetallicOrange)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && !isReadOnly) {
        val allowedTypes = if (currentUser.role == UserRole.ADMIN) listOf("SCHEDULED_SERVICE", "REPAIR", "BREAKDOWN", "INSPECTION") else listOf("INSPECTION", "BREAKDOWN")
        var vIdx by remember { mutableIntStateOf(0) }
        var recType by remember { mutableStateOf(allowedTypes.first()) }
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var costText by remember { mutableStateOf("0") }
        var odoText by remember { mutableStateOf("") }
        var nextDue by remember { mutableStateOf("") }
        var passed by remember { mutableStateOf(true) }
        val veh = vehicles.getOrNull(vIdx)

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Log Maintenance / Inspection", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vehicles.isNotEmpty()) {
                        OutlinedButton(onClick = { vIdx = (vIdx + 1) % vehicles.size }, modifier = Modifier.fillMaxWidth()) {
                            Text("Vehicle: ${veh?.name ?: "Select"}")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        allowedTypes.forEach { t ->
                            FilterChip(selected = recType == t, onClick = { recType = t }, label = { Text(t.take(9)) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title * (e.g. Oil Change / Tyre Check)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("Cost (AED)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                        OutlinedTextField(value = odoText, onValueChange = { odoText = it }, label = { Text("Odo (km)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                    OutlinedTextField(value = nextDue, onValueChange = { nextDue = it }, label = { Text("Next Due Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Details") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = passed, onCheckedChange = { passed = it })
                        Text("Safety checklist passed", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRecordMaintenance(
                            veh?.id ?: 0L,
                            veh?.name ?: "Fleet Vehicle",
                            recType,
                            title,
                            notes,
                            costText.toDoubleOrNull() ?: 0.0,
                            odoText.toDoubleOrNull() ?: 0.0,
                            nextDue,
                            passed
                        )
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("Save Record") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun EmergencyManagementPanel(
    currentUser: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    currentLat: Double?,
    currentLng: Double?,
    incidents: List<FleetIncidentEntity>,
    onReportIncident: (incidentType: String, vehicleId: Long, vehicleName: String, lat: Double?, lng: Double?, notes: String, photoUri: String) -> Unit,
    onAcknowledgeOrResolve: (incidentId: Long, resolve: Boolean, notes: String) -> Unit
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    val isReadOnly = currentUser.role.isReadOnlyRole
    var showSosDialog by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isReadOnly) {
            Button(
                onClick = { showSosDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("fleet_trigger_sos_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ErrorDarkRed)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("REPORT EMERGENCY / SOS ALERT", fontWeight = FontWeight.ExtraBold)
            }
        }

        val visible = if (currentUser.role == UserRole.STAFF) incidents.filter { it.staffId == currentUser.id } else incidents
        if (visible.isEmpty()) {
            FleetEmptyStateCard("No emergency or safety incidents reported. All fleet operations normal.")
        } else {
            visible.forEach { inc ->
                val isResolved = inc.status == "RESOLVED"
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("fleet_incident_card_${inc.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (!isResolved && inc.severity == "CRITICAL") BrandRedContainer else GlossyCardWhite,
                    border = BorderStroke(1.dp, if (!isResolved) ErrorDarkRed else ChromeBorderLight)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${inc.incidentType.replace('_', ' ')} • ${inc.staffName}", fontWeight = FontWeight.Bold, color = DeepNavyText)
                            FleetStatusChip(
                                label = inc.status,
                                color = when (inc.status) {
                                    "RESOLVED" -> SuccessDarkGreen
                                    "ACKNOWLEDGED" -> MetallicOrange
                                    else -> ErrorDarkRed
                                }
                            )
                        }
                        Text(inc.notes, style = MaterialTheme.typography.bodySmall, color = DeepNavyText)
                        Text(
                            text = "${inc.vehicleName.ifBlank { "Staff" }} • ${timeFmt.format(Date(inc.createdAtMs))}${if (inc.latitude != null && inc.longitude != null) " • GPS ${String.format(Locale.US, "%.4f", inc.latitude)}, ${String.format(Locale.US, "%.4f", inc.longitude)}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                        if (isAdmin && !isResolved) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (inc.status == "OPEN") {
                                    OutlinedButton(
                                        onClick = { onAcknowledgeOrResolve(inc.id, false, "Acknowledged by Admin") },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("fleet_ack_incident_${inc.id}"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("Acknowledge") }
                                }
                                Button(
                                    onClick = { onAcknowledgeOrResolve(inc.id, true, "Resolved by Admin") },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("fleet_resolve_incident_${inc.id}"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessDarkGreen)
                                ) { Text("Resolve") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSosDialog && !isReadOnly) {
        var incType by remember { mutableStateOf("SOS_EMERGENCY") }
        var notes by remember { mutableStateOf("") }
        var photoUri by remember { mutableStateOf("") }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) photoUri = uri.toString()
        }
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            title = { Text("Send Emergency / Safety Alert", fontWeight = FontWeight.Bold, color = ErrorDarkRed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("SOS_EMERGENCY", "BREAKDOWN", "ACCIDENT").forEach { t ->
                            FilterChip(selected = incType == t, onClick = { incType = t }, label = { Text(t.take(9)) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Describe Emergency / Location Details") })
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoUri.isNotBlank()) "Incident Photo Attached ✓" else "Attach Photo (Optional)")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportIncident(incType, assignedVehicle?.id ?: 0L, assignedVehicle?.name ?: "", currentLat, currentLng, notes, photoUri)
                        showSosDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorDarkRed)
                ) { Text("SEND ALERT NOW") }
            },
            dismissButton = { TextButton(onClick = { showSosDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FleetExpensesPanel(
    currentUser: UserAccountEntity,
    vehicles: List<VehicleEntity>,
    expenses: List<FleetExpenseEntity>,
    onAddExpense: (vehicleId: Long, vehicleName: String, category: String, amountAed: Double, description: String) -> Unit
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    var showAdd by remember { mutableStateOf(false) }
    val totalAed = remember(expenses) { expenses.sumOf { it.amountAed } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = GlossyCardWhite,
            border = BorderStroke(1.dp, ChromeBorderLight)
        ) {
            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Total Recorded Fleet Expenses", fontWeight = FontWeight.SemiBold, color = DeepNavyText)
                Text("AED ${String.format(Locale.US, "%.2f", totalAed)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = RoyalElectricBlue)
            }
        }
        if (isAdmin) {
            Button(
                onClick = { showAdd = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_add_expense_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
            ) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Fleet Expense (AED)", fontWeight = FontWeight.Bold)
            }
        }
        if (expenses.isEmpty()) {
            FleetEmptyStateCard("No fleet expenses logged yet.")
        } else {
            expenses.forEach { e ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = GlossyCardWhite,
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${e.vehicleName} • ${e.category}", fontWeight = FontWeight.Bold, color = DeepNavyText)
                            Text("${e.businessDate} • ${e.description}", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                        }
                        Text("AED ${String.format(Locale.US, "%.2f", e.amountAed)}", fontWeight = FontWeight.Bold, color = MetallicOrange)
                    }
                }
            }
        }
    }

    if (showAdd && isAdmin) {
        var vIdx by remember { mutableIntStateOf(0) }
        var cat by remember { mutableStateOf("REPAIR") }
        var amt by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        val veh = vehicles.getOrNull(vIdx)

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Fleet Expense (AED)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vehicles.isNotEmpty()) {
                        OutlinedButton(onClick = { vIdx = (vIdx + 1) % vehicles.size }, modifier = Modifier.fillMaxWidth()) {
                            Text("Vehicle: ${veh?.name ?: "Select"}")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("REPAIR", "TYRE", "TOLL_PARKING", "INSURANCE").forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.take(7)) })
                        }
                    }
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount (AED) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddExpense(veh?.id ?: 0L, veh?.name ?: "Fleet Vehicle", cat, amt.toDoubleOrNull() ?: 0.0, desc)
                        showAdd = false
                    },
                    enabled = (amt.toDoubleOrNull() ?: 0.0) > 0 && desc.isNotBlank()
                ) { Text("Save Expense") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FleetTrackingReportsPanel(
    onExportReport: (reportKind: String, format: String) -> Unit
) {
    val items = listOf(
        Triple("DAILY_ACTIVITY", "Daily Fleet & GPS Activity Report", "Actual recorded distances, statuses & deliveries"),
        Triple("FUEL_EXPENSES", "Fuel Efficiency & AED/km Report", "Actual liters, AED spend & odometer efficiency"),
        Triple("STAFF_PERFORMANCE", "Fair Staff Performance Report", "Delivery completion, inspections & customer ratings"),
        Triple("ALL_EXPENSES", "Fleet Expenses Audit Ledger (AED)", "Fuel, repairs, maintenance, tyres, tolls & insurance")
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FleetInfoBanner("Reports use verified actual records only. Zero fabricated distances or estimates.")
        items.forEach { (kind, title, subtitle) ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = GlossyCardWhite,
                border = BorderStroke(1.dp, ChromeBorderLight)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, color = DeepNavyText)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExportReport(kind, "PDF") },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_$kind"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export PDF")
                        }
                        OutlinedButton(
                            onClick = { onExportReport(kind, "EXCEL") },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_excel_$kind"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export Excel")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmartNotificationCenterPanel(
    currentUser: UserAccountEntity,
    notifications: List<FleetSmartNotificationEntity>,
    onMarkRead: (Long) -> Unit,
    onMarkAllRead: () -> Unit
) {
    var priorityFilter by remember { mutableStateOf<String?>(null) }
    val scoped = remember(currentUser, notifications, priorityFilter) {
        notifications.filter { n ->
            val roleOk = if (currentUser.role == UserRole.STAFF) n.targetStaffId == currentUser.id else true
            val prioOk = priorityFilter == null || n.priority == priorityFilter
            roleOk && prioOk
        }
    }
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(null to "All", "CRITICAL" to "Critical", "HIGH" to "High", "MEDIUM" to "Medium").forEach { (k, label) ->
                FilterChip(selected = priorityFilter == k, onClick = { priorityFilter = k }, label = { Text(label) })
            }
        }
        if (!currentUser.role.isReadOnlyRole && scoped.any { !it.isRead }) {
            OutlinedButton(onClick = onMarkAllRead, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Mark All Notifications Read")
            }
        }
        if (scoped.isEmpty()) {
            FleetEmptyStateCard("No smart fleet alerts in this category.")
        } else {
            scoped.forEach { n ->
                val color = when (n.priority) {
                    "CRITICAL" -> ErrorDarkRed
                    "HIGH" -> MetallicOrange
                    "MEDIUM" -> RoyalElectricBlue
                    else -> DarkSlateSecondary
                }
                Surface(
                    onClick = { if (!currentUser.role.isReadOnlyRole) onMarkRead(n.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (n.isRead) GlossyCardWhite else color.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, if (n.isRead) ChromeBorderLight else color.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                                Text(n.title, fontWeight = FontWeight.Bold, color = DeepNavyText)
                            }
                            FleetStatusChip(label = n.priority, color = color)
                        }
                        Text(n.message, style = MaterialTheme.typography.bodySmall, color = DeepNavyText)
                        Text("${n.category} • ${timeFmt.format(Date(n.createdAtMs))}", style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun FleetSettingsPanel(
    currentUser: UserAccountEntity,
    settings: FleetSettingsEntity,
    onSaveSettings: (FleetSettingsEntity) -> Unit
) {
    val isAdmin = currentUser.role == UserRole.ADMIN
    var storeName by remember(settings) { mutableStateOf(settings.storeName) }
    var storeLat by remember(settings) { mutableStateOf(settings.storeLat.toString()) }
    var storeLng by remember(settings) { mutableStateOf(settings.storeLng.toString()) }
    var movingSec by remember(settings) { mutableStateOf(settings.movingIntervalSeconds.toString()) }
    var stationarySec by remember(settings) { mutableStateOf(settings.stationaryIntervalSeconds.toString()) }
    var prolongedMin by remember(settings) { mutableStateOf(settings.prolongedStopMinutes.toString()) }
    var speedKmh by remember(settings) { mutableStateOf(settings.speedAlertKmh.toString()) }
    var retentionDays by remember(settings) { mutableStateOf(settings.retentionDays.toString()) }
    var requireOtp by remember(settings) { mutableStateOf(settings.requireCustomerOtp) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GlossyCardWhite,
        border = BorderStroke(1.dp, ChromeBorderLight)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Smart Fleet 3.0 Settings (Umm Al Quwain)", fontWeight = FontWeight.Bold, color = DeepNavyText)
            if (!isAdmin) {
                Text("Read-Only: Only Admin can modify fleet intervals and alert thresholds.", style = MaterialTheme.typography.labelSmall, color = MetallicOrange)
            }
            OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Main Store Name") }, enabled = isAdmin, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = storeLat, onValueChange = { storeLat = it }, label = { Text("Store Lat") }, enabled = isAdmin, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(value = storeLng, onValueChange = { storeLng = it }, label = { Text("Store Lng") }, enabled = isAdmin, modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = movingSec, onValueChange = { movingSec = it }, label = { Text("Moving GPS (s)") }, enabled = isAdmin, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = stationarySec, onValueChange = { stationarySec = it }, label = { Text("Stationary (s)") }, enabled = isAdmin, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = prolongedMin, onValueChange = { prolongedMin = it }, label = { Text("Stop Alert (m)") }, enabled = isAdmin, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = speedKmh, onValueChange = { speedKmh = it }, label = { Text("Speed Alert km/h") }, enabled = isAdmin, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
            OutlinedTextField(value = retentionDays, onValueChange = { retentionDays = it }, label = { Text("GPS History Retention (Days)") }, enabled = isAdmin, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Require Customer OTP on Delivery Proof", style = MaterialTheme.typography.bodySmall, color = DeepNavyText)
                Switch(checked = requireOtp, onCheckedChange = { if (isAdmin) requireOtp = it }, enabled = isAdmin)
            }
            if (isAdmin) {
                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                storeName = storeName.trim().ifBlank { settings.storeName },
                                storeLat = storeLat.toDoubleOrNull() ?: settings.storeLat,
                                storeLng = storeLng.toDoubleOrNull() ?: settings.storeLng,
                                movingIntervalSeconds = movingSec.toIntOrNull() ?: settings.movingIntervalSeconds,
                                stationaryIntervalSeconds = stationarySec.toIntOrNull() ?: settings.stationaryIntervalSeconds,
                                prolongedStopMinutes = prolongedMin.toIntOrNull() ?: settings.prolongedStopMinutes,
                                speedAlertKmh = speedKmh.toIntOrNull() ?: settings.speedAlertKmh,
                                retentionDays = retentionDays.toIntOrNull() ?: settings.retentionDays,
                                requireCustomerOtp = requireOtp
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fleet_save_settings_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Save Fleet Settings", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
