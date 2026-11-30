package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EmergencyDeliveryClaimEntity
import com.example.data.local.EmergencyOrderEntity
import com.example.data.local.EmergencyOrderResponseEntity
import com.example.data.local.StaffDutyScheduleEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.EmergencyOrderStatus
import com.example.data.model.EmergencyStaffResponseStatus
import com.example.data.model.UserRole
import com.example.data.repository.BonusEmergencyCoordinator
import com.example.ui.theme.CategoryElectricBlue
import com.example.ui.theme.CategoryEmeraldGreen
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Parts 12, 13 & 14: Emergency Orders, Verified Delivery Proof & Staff Duty Schedules.
 * - Uses zero-permission Android Photo Picker (ActivityResultContracts.PickVisualMedia) for Bill Photo upload.
 * - Admin & Owner can create Emergency Orders (broadcast simultaneously to ALL active Staff).
 * - Each Staff responds independently (including Off-Duty "I can complete this delivery during my next shift.").
 * - Admin configures individual Staff duty schedules & notification-only reminders (never auto-punches attendance).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmergencyOrdersAndDutyScreen(
    viewerRole: UserRole,
    viewerUserId: Long,
    initialTab: Int = 0,
    staffUsers: List<UserAccountEntity>,
    dutySchedules: List<StaffDutyScheduleEntity>,
    emergencyOrders: List<EmergencyOrderEntity>,
    emergencyResponses: List<EmergencyOrderResponseEntity>,
    emergencyClaims: List<EmergencyDeliveryClaimEntity>,
    onCreateEmergencyOrder: (message: String) -> Unit,
    onRespondToEmergencyOrder: (
        orderId: Long,
        status: EmergencyStaffResponseStatus,
        message: String,
        availability: String,
        eta: String,
        isNextShift: Boolean
    ) -> Unit,
    onSubmitDeliveryClaim: (orderId: Long, billNumber: String, photoUri: String, customerName: String) -> Unit,
    onReviewDeliveryClaim: (claimId: Long, approve: Boolean, note: String) -> Unit,
    onSaveDutySchedule: (StaffDutyScheduleEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isAdmin = viewerRole == UserRole.ADMIN
    val isOwner = viewerRole == UserRole.OWNER_VIEW
    val isSupervisor = viewerRole == UserRole.SUPERVISOR
    val isStaff = viewerRole == UserRole.STAFF
    val canCreateOrder = isAdmin || isOwner

    val tabs = listOf("Emergency Orders", "Delivery Claims", "Duty Schedules")
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }

    var newOrderMsg by remember { mutableStateOf("") }
    var respondingOrder by remember { mutableStateOf<EmergencyOrderEntity?>(null) }
    var claimingOrder by remember { mutableStateOf<EmergencyOrderEntity?>(null) }

    // Staff claim form state
    var billNumberInput by remember { mutableStateOf("") }
    var customerNameInput by remember { mutableStateOf("") }
    var billPhotoUri by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            billPhotoUri = uri.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Emergency Orders & Duty", fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                isAdmin -> "Broadcast, Verify Claims & Manage Staff Schedules"
                                isOwner -> "Broadcast Emergency Orders & Monitor Live Responses"
                                isSupervisor -> "Supervisor Read-Only Monitoring"
                                else -> "Live Emergency Dispatch & My Duty Schedule"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("emergency_duty_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("emergency_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                // =============================================================
                // TAB 0: EMERGENCY ORDERS (BROADCAST & INDEPENDENT RESPONSES)
                // =============================================================
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (canCreateOrder) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.2.dp, ErrorDarkRed.copy(alpha = 0.45f))
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Campaign, contentDescription = null, tint = ErrorDarkRed)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Create Emergency Order", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            "Sends immediately and simultaneously to ALL active Staff. Deactivated Staff are automatically excluded.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = newOrderMsg,
                                            onValueChange = { newOrderMsg = it },
                                            label = { Text("Emergency Order Details (Customer, Gas, Location)") },
                                            minLines = 2,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("emergency_order_message_input")
                                        )
                                        Button(
                                            onClick = {
                                                if (newOrderMsg.isNotBlank()) {
                                                    onCreateEmergencyOrder(newOrderMsg)
                                                    newOrderMsg = ""
                                                }
                                            },
                                            enabled = newOrderMsg.trim().length >= 4,
                                            colors = ButtonDefaults.buttonColors(containerColor = ErrorDarkRed),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("send_emergency_order_button")
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Dispatch to All Active Staff Now", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (emergencyOrders.isEmpty()) {
                            item {
                                Text(
                                    "No Emergency Orders dispatched yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(emergencyOrders, key = { it.id }) { order ->
                                val orderResponses = emergencyResponses.filter { it.orderId == order.id }
                                val myResponse = orderResponses.firstOrNull { it.staffId == viewerUserId }
                                val time = remember(order.createdAtMs) {
                                    SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(order.createdAtMs))
                                }
                                val accent = when (order.status) {
                                    EmergencyOrderStatus.COMPLETED.name -> CategoryEmeraldGreen
                                    EmergencyOrderStatus.DELIVERED_PENDING_VERIFY.name -> CategoryElectricBlue
                                    else -> ErrorDarkRed
                                }

                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(order.orderCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.14f)) {
                                                Text(
                                                    order.status.replace('_', ' '),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(order.message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "By ${order.createdByName} (${order.createdByRole}) • $time • Sent to ${order.activeRecipientCount} active Staff",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        if (isStaff) {
                                            myResponse?.let { r ->
                                                Text(
                                                    "My Status: ${r.responseStatus.replace('_', ' ')}${if (r.staffMessage.isNotBlank()) " — \"${r.staffMessage}\"" else ""}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = RoyalElectricBlue,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            if (order.status != EmergencyOrderStatus.COMPLETED.name) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = { respondingOrder = order },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(44.dp)
                                                            .testTag("staff_respond_order_${order.id}")
                                                    ) {
                                                        Text("Respond / Shift")
                                                    }
                                                    Button(
                                                        onClick = {
                                                            claimingOrder = order
                                                            billNumberInput = ""
                                                            customerNameInput = ""
                                                            billPhotoUri = ""
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(44.dp)
                                                            .testTag("staff_claim_order_${order.id}")
                                                    ) {
                                                        Text("Submit Bill Proof", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        } else {
                                            // Admin & Owner see independent live per-Staff response matrix
                                            HorizontalDivider()
                                            Text(
                                                "Individual Staff Responses (${orderResponses.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            orderResponses.forEach { resp ->
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text(
                                                            "${resp.staffName}${if (resp.vehicleName.isNotBlank()) " (${resp.vehicleName})" else ""}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (resp.staffMessage.isNotBlank() || resp.estimatedCompletionTime.isNotBlank()) {
                                                            Text(
                                                                listOfNotNull(
                                                                    resp.staffMessage.takeIf { it.isNotBlank() },
                                                                    resp.estimatedCompletionTime.takeIf { it.isNotBlank() }?.let { "ETA: $it" }
                                                                ).joinToString(" • "),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        resp.responseStatus.replace('_', ' '),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = when (resp.responseStatus) {
                                                            EmergencyStaffResponseStatus.ACCEPTED.name -> CategoryEmeraldGreen
                                                            EmergencyStaffResponseStatus.REJECTED.name -> ErrorDarkRed
                                                            EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT.name -> CategoryMetallicOrange
                                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 1: VERIFIED EMERGENCY DELIVERY CLAIMS (BILL + PHOTO)
                // =============================================================
                1 -> {
                    val visibleClaims = if (isStaff) emergencyClaims.filter { it.staffId == viewerUserId } else emergencyClaims
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (visibleClaims.isEmpty()) {
                            item {
                                Text(
                                    "No Emergency Order delivery claims submitted yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(visibleClaims, key = { it.id }) { claim ->
                                val statusColor = when (claim.claimStatus) {
                                    "APPROVED" -> CategoryEmeraldGreen
                                    "REJECTED" -> ErrorDarkRed
                                    else -> CategoryMetallicOrange
                                }
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${claim.orderCode} • Bill #${claim.billNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            Text(claim.claimStatus, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = statusColor)
                                        }
                                        Text(
                                            "Delivered by: ${claim.staffName} (${claim.vehicleName}) • Reward: ${BonusEmergencyCoordinator.formatCoins(claim.calculatedRewardCoins)} Coin(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "${claim.dutyEvaluationNote} • Bill Photo Attached: ${if (claim.billPhotoUri.isNotBlank()) "Yes" else "Missing"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isAdmin && claim.claimStatus == "PENDING_VERIFICATION") {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onReviewDeliveryClaim(claim.id, true, "Bill verified by Admin") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                        .testTag("approve_emg_claim_${claim.id}")
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Approve & Credit", fontWeight = FontWeight.Bold)
                                                }
                                                OutlinedButton(
                                                    onClick = { onReviewDeliveryClaim(claim.id, false, "Bill proof rejected by Admin") },
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorDarkRed),
                                                    modifier = Modifier.height(44.dp)
                                                ) {
                                                    Text("Reject")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 2: INDIVIDUAL STAFF DUTY SCHEDULES & REMINDERS (PART 12)
                // =============================================================
                2 -> {
                    val visibleStaff = if (isStaff) staffUsers.filter { it.id == viewerUserId } else staffUsers.filter { it.role == UserRole.STAFF }
                    val scheduleByStaff = dutySchedules.associateBy { it.staffUserId }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                "Authoritative Staff Duty Schedules & Notification-Only Reminders",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Duty/Break reminders notify Staff only and NEVER auto-punch attendance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(visibleStaff, key = { it.id }) { staff ->
                            val schedule = scheduleByStaff[staff.id] ?: StaffDutyScheduleEntity(
                                staffUserId = staff.id,
                                staffName = staff.displayName
                            )
                            DutyScheduleCard(
                                staff = staff,
                                schedule = schedule,
                                canEdit = isAdmin,
                                onSave = onSaveDutySchedule
                            )
                        }
                    }
                }
            }
        }
    }

    // Staff Independent Response Dialog (supports Off-Duty Next Shift option!)
    respondingOrder?.let { order ->
        var respStatus by remember { mutableStateOf(EmergencyStaffResponseStatus.ACCEPTED) }
        var msg by remember { mutableStateOf("") }
        var eta by remember { mutableStateOf("") }
        var nextShift by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { respondingOrder = null },
            title = { Text("Respond to ${order.orderCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            EmergencyStaffResponseStatus.ACKNOWLEDGED,
                            EmergencyStaffResponseStatus.ACCEPTED,
                            EmergencyStaffResponseStatus.REJECTED,
                            EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT
                        ).forEach { st ->
                            FilterChip(
                                selected = respStatus == st,
                                onClick = {
                                    respStatus = st
                                    nextShift = (st == EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT)
                                },
                                label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (nextShift) {
                        Text(
                            "\"I can complete this delivery during my next shift.\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = CategoryMetallicOrange,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedTextField(
                        value = msg,
                        onValueChange = { msg = it },
                        label = { Text("Message / Availability Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = eta,
                        onValueChange = { eta = it },
                        label = { Text("Estimated Completion Time (e.g., 30 mins)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRespondToEmergencyOrder(order.id, respStatus, msg, "", eta, nextShift)
                        respondingOrder = null
                    }
                ) { Text("Send Response") }
            },
            dismissButton = {
                TextButton(onClick = { respondingOrder = null }) { Text("Cancel") }
            }
        )
    }

    // Staff Emergency Delivery Proof Dialog (Bill Number + Android Photo Picker Original Bill Photo)
    claimingOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { claimingOrder = null },
            title = { Text("Submit Delivery Proof (${order.orderCode})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter Bill Number and attach the Original Bill Photo. Reward (1 Coin Duty / 2 Coins Off-Duty) is credited to your assigned Vehicle Account after Admin verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = billNumberInput,
                        onValueChange = { billNumberInput = it },
                        label = { Text("Bill Number (Mandatory)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("claim_bill_number_input")
                    )
                    OutlinedTextField(
                        value = customerNameInput,
                        onValueChange = { customerNameInput = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("claim_pick_bill_photo_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (billPhotoUri.isBlank()) "Attach Original Bill Photo" else "Bill Photo Attached ✓")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitDeliveryClaim(order.id, billNumberInput, billPhotoUri, customerNameInput)
                        claimingOrder = null
                    },
                    enabled = billNumberInput.trim().length >= 2 && billPhotoUri.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen)
                ) { Text("Submit Proof") }
            },
            dismissButton = {
                TextButton(onClick = { claimingOrder = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DutyScheduleCard(
    staff: UserAccountEntity,
    schedule: StaffDutyScheduleEntity,
    canEdit: Boolean,
    onSave: (StaffDutyScheduleEntity) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var dutyStart by remember(schedule) { mutableStateOf(schedule.dutyStartTime) }
    var dutyEnd by remember(schedule) { mutableStateOf(schedule.dutyEndTime) }
    var breakStart by remember(schedule) { mutableStateOf(schedule.breakStartTime) }
    var breakEnd by remember(schedule) { mutableStateOf(schedule.breakEndTime) }
    var weeklyOff by remember(schedule) { mutableStateOf(schedule.weeklyOffDaysCsv) }
    var leaveDates by remember(schedule) { mutableStateOf(schedule.leaveDatesCsv) }
    var holidayDates by remember(schedule) { mutableStateOf(schedule.holidayDatesCsv) }
    var remindersEnabled by remember(schedule) { mutableStateOf(schedule.remindersEnabled) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = RoyalElectricBlue)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(staff.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (staff.isActive) "Active Staff" else "Deactivated (Excluded from Emergency Orders)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (staff.isActive) CategoryEmeraldGreen else ErrorDarkRed
                        )
                    }
                }
                if (canEdit) {
                    TextButton(onClick = { editing = !editing }) {
                        Text(if (editing) "Close" else "Edit")
                    }
                }
            }
            Text(
                "Duty: ${schedule.dutyStartTime} – ${schedule.dutyEndTime} • Break: ${schedule.breakStartTime} – ${schedule.breakEndTime} • Weekly Off: ${schedule.weeklyOffDaysCsv.ifBlank { "None" }}",
                style = MaterialTheme.typography.bodySmall
            )
            if (schedule.leaveDatesCsv.isNotBlank() || schedule.holidayDatesCsv.isNotBlank()) {
                Text(
                    "Leaves: ${schedule.leaveDatesCsv.ifBlank { "-" }} • Holidays: ${schedule.holidayDatesCsv.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (editing && canEdit) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dutyStart, onValueChange = { dutyStart = it }, label = { Text("Duty Start") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = dutyEnd, onValueChange = { dutyEnd = it }, label = { Text("Duty End") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = breakStart, onValueChange = { breakStart = it }, label = { Text("Break Start") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = breakEnd, onValueChange = { breakEnd = it }, label = { Text("Break End") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = weeklyOff, onValueChange = { weeklyOff = it.uppercase(Locale.US) }, label = { Text("Weekly Off (e.g., SUNDAY)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = leaveDates, onValueChange = { leaveDates = it }, label = { Text("Leave Dates (yyyy-MM-dd, comma sep)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = holidayDates, onValueChange = { holidayDates = it }, label = { Text("Holiday Dates (yyyy-MM-dd, comma sep)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Notification-Only Duty Reminders", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = remindersEnabled, onCheckedChange = { remindersEnabled = it })
                }
                Button(
                    onClick = {
                        onSave(
                            schedule.copy(
                                staffUserId = staff.id,
                                staffName = staff.displayName,
                                dutyStartTime = dutyStart.trim(),
                                dutyEndTime = dutyEnd.trim(),
                                breakStartTime = breakStart.trim(),
                                breakEndTime = breakEnd.trim(),
                                weeklyOffDaysCsv = weeklyOff.trim(),
                                leaveDatesCsv = leaveDates.trim(),
                                holidayDatesCsv = holidayDates.trim(),
                                remindersEnabled = remindersEnabled
                            )
                        )
                        editing = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Duty Schedule", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
