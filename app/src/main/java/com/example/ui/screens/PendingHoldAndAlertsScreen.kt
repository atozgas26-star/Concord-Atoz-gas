package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import com.example.data.local.InvalidQrScanAlertEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.QrRegistrationRequestEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.InvalidScanReviewStatus
import com.example.data.model.PendingEmptyReturnStatus
import com.example.data.model.UserRole
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.CategoryElectricBlue
import com.example.ui.theme.CategoryEmeraldGreen
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Operational Verification & Security Center (Parts 7, 9, 10):
 * - Tab 0: PENDING / HOLD EMPTY RETURNS + Physical Store QR Receiving Confirmation
 * - Tab 1: QR Registration Requests (Admin Approve / Reject; Owner View-Only; Staff Own Status)
 * - Tab 2: INVALID SCAN ALERTS / SECURITY ACTIVITY HISTORY (Admin Review/Resolve; Owner View-Only)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingHoldAndAlertsScreen(
    viewerRole: UserRole,
    viewerUserId: Long,
    initialTab: Int = 0,
    pendingEmptyReturns: List<PendingEmptyReturnEntity>,
    registrationRequests: List<QrRegistrationRequestEntity>,
    invalidScanAlerts: List<InvalidQrScanAlertEntity>,
    onConfirmStorePhysicalReceiving: (qrCodeId: String) -> Unit,
    onApproveQrRegistration: (requestId: Long, fillStatus: CylinderFillStatus) -> Unit,
    onRejectQrRegistration: (requestId: Long, reason: String) -> Unit,
    onUpdateInvalidScanReview: (alertId: Long, status: InvalidScanReviewStatus) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isAdmin = viewerRole == UserRole.ADMIN
    val isStaff = viewerRole == UserRole.STAFF
    val isOwner = viewerRole.isReadOnlyRole
    val canConfirmPhysicalStoreReceiving = isAdmin || isStaff

    val tabs = if (isStaff) {
        listOf("Pending / Hold Empty", "My QR Registrations")
    } else {
        listOf("Pending / Hold Empty", "QR Registrations", "Invalid Scan Alerts")
    }
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }
    var showStoreScanner by remember { mutableStateOf(false) }
    var manualReceiveQrInput by remember { mutableStateOf("") }
    var rejectingRequest by remember { mutableStateOf<QrRegistrationRequestEntity?>(null) }
    var rejectionReasonText by remember { mutableStateOf("") }

    val visibleHolds = remember(pendingEmptyReturns, isStaff, viewerUserId) {
        if (isStaff) pendingEmptyReturns.filter { it.staffId == viewerUserId } else pendingEmptyReturns
    }
    val visibleRegs = remember(registrationRequests, isStaff, viewerUserId) {
        if (isStaff) registrationRequests.filter { it.staffId == viewerUserId } else registrationRequests
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("QR Approvals, Hold & Alerts", fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                isOwner -> "${viewerRole.displayLabel} Read-Only Monitoring"
                                isAdmin -> "Admin Store Verification & Security History"
                                else -> "Staff Pending Hold & Registration Status"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pending_alerts_back")) {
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
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("pending_alerts_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                // =============================================================
                // TAB 0: PENDING / HOLD EMPTY RETURNS + PHYSICAL STORE RECEIVING
                // =============================================================
                0 -> {
                    val activeHolds = visibleHolds.filter { it.status == PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name }
                    val completedHolds = visibleHolds.filter { it.status != PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (canConfirmPhysicalStoreReceiving) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.2.dp, CategoryEmeraldGreen.copy(alpha = 0.45f))
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            "Physical Store Empty Receiving Confirmation",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Scan the SAME permanent QR on a Pending/Hold Empty cylinder when it physically arrives at Main Store. Main Store Empty Stock (+1) and Vehicle Coins update ONLY after physical confirmation.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (showStoreScanner) {
                                            LiveQrCameraScannerBox(
                                                accentColor = CategoryEmeraldGreen,
                                                isScanningActive = true,
                                                onQrCodeDetected = { raw ->
                                                    manualReceiveQrInput = raw.trim().uppercase(Locale.US)
                                                    showStoreScanner = false
                                                }
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedTextField(
                                                value = manualReceiveQrInput,
                                                onValueChange = { manualReceiveQrInput = it.uppercase(Locale.US) },
                                                label = { Text("Scan / Enter Hold QR ID") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("store_physical_receive_qr_input")
                                            )
                                            OutlinedButton(
                                                onClick = { showStoreScanner = !showStoreScanner },
                                                modifier = Modifier.height(54.dp)
                                            ) {
                                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR")
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                if (manualReceiveQrInput.isNotBlank()) {
                                                    onConfirmStorePhysicalReceiving(manualReceiveQrInput)
                                                    manualReceiveQrInput = ""
                                                }
                                            },
                                            enabled = manualReceiveQrInput.isNotBlank(),
                                            colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("confirm_physical_store_receiving_button")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Confirm Physical Store Receiving (+1 Empty)", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "PENDING / HOLD EMPTY RETURNS (${activeHolds.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CategoryMetallicOrange
                            )
                        }
                        if (activeHolds.isEmpty()) {
                            item {
                                Text(
                                    "No cylinders currently waiting in Pending / Hold Empty Returns.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(activeHolds, key = { it.id }) { hold ->
                                HoldEmptyCard(
                                    hold = hold,
                                    canQuickConfirm = canConfirmPhysicalStoreReceiving,
                                    onConfirmNow = { onConfirmStorePhysicalReceiving(hold.qrCodeId) }
                                )
                            }
                        }

                        if (completedHolds.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "CONFIRMED BY STORE (${completedHolds.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CategoryEmeraldGreen
                                )
                            }
                            items(completedHolds.take(30), key = { it.id }) { hold ->
                                HoldEmptyCard(hold = hold, canQuickConfirm = false, onConfirmNow = {})
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 1: FIRST-TIME QR REGISTRATION REQUESTS
                // =============================================================
                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (visibleRegs.isEmpty()) {
                            item {
                                Text(
                                    "No first-time Cylinder QR registration requests yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(visibleRegs, key = { it.id }) { req ->
                                val time = remember(req.scannedAtMs) {
                                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(req.scannedAtMs))
                                }
                                val statusColor = when (req.status) {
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
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(req.qrCodeId, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                            Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.14f)) {
                                                Text(
                                                    req.status,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text("${req.productName} • ${req.gasCategory} • ${req.brandCompany} (${req.cylinderSize})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("Location: ${req.physicalLocation}${if (req.vehicleName.isNotBlank()) " (${req.vehicleName})" else ""} • Submitted by ${req.staffName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Scanned: $time • Zero stock balance change", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (req.rejectionReason.isNotBlank()) {
                                            Text("Rejection reason: ${req.rejectionReason}", style = MaterialTheme.typography.labelMedium, color = ErrorDarkRed)
                                        }
                                        if (isAdmin && req.status == "PENDING") {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onApproveQrRegistration(req.id, CylinderFillStatus.FULL) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                        .testTag("approve_qr_reg_${req.id}")
                                                ) {
                                                    Text("Approve (Full)", fontWeight = FontWeight.Bold)
                                                }
                                                OutlinedButton(
                                                    onClick = { onApproveQrRegistration(req.id, CylinderFillStatus.EMPTY) },
                                                    modifier = Modifier.height(44.dp)
                                                ) {
                                                    Text("Approve (Empty)", fontWeight = FontWeight.Bold)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        rejectingRequest = req
                                                        rejectionReasonText = ""
                                                    },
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
                // TAB 2: INVALID SCAN ALERTS / SECURITY ACTIVITY HISTORY
                // =============================================================
                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                "INVALID SCAN ALERTS / SECURITY ACTIVITY HISTORY (${invalidScanAlerts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ErrorDarkRed
                            )
                        }
                        if (invalidScanAlerts.isEmpty()) {
                            item {
                                Text(
                                    "No invalid cylinder scan alerts recorded.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(invalidScanAlerts, key = { it.id }) { alert ->
                                val time = remember(alert.timestampMs) {
                                    SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date(alert.timestampMs))
                                }
                                val badgeColor = when (alert.reviewStatus) {
                                    InvalidScanReviewStatus.RESOLVED.name -> CategoryEmeraldGreen
                                    InvalidScanReviewStatus.REVIEWED.name -> CategoryElectricBlue
                                    else -> ErrorDarkRed
                                }
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.2.dp, badgeColor.copy(alpha = 0.45f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.GppBad, contentDescription = null, tint = ErrorDarkRed, modifier = Modifier.size(20.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(alert.incidentCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            }
                                            Surface(shape = RoundedCornerShape(50), color = badgeColor.copy(alpha = 0.14f)) {
                                                Text(
                                                    alert.reviewStatus,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text("${alert.qrCodeId} • ${alert.productName} (${alert.gasCategory}, ${alert.brandCompany})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        Text("Staff: ${alert.staffName}${if (alert.vehicleName.isNotBlank()) " (${alert.vehicleName})" else ""} • Attempt: ${alert.scanAttemptType}", style = MaterialTheme.typography.bodySmall)
                                        Text("Expected: ${alert.expectedStatus} | Actual: ${alert.actualStatus} | ${alert.resultSummary}", style = MaterialTheme.typography.labelMedium, color = ErrorDarkRed, fontWeight = FontWeight.SemiBold)
                                        Text("Time: $time • Delivery: ${alert.notificationDeliveryStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (alert.reviewedByAdminName.isNotBlank()) {
                                            Text("Reviewed by ${alert.reviewedByAdminName} (original audit & stock preserved)", style = MaterialTheme.typography.labelSmall, color = CategoryElectricBlue)
                                        }
                                        if (isAdmin && alert.reviewStatus != InvalidScanReviewStatus.RESOLVED.name) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (alert.reviewStatus == InvalidScanReviewStatus.OPEN.name) {
                                                    OutlinedButton(
                                                        onClick = { onUpdateInvalidScanReview(alert.id, InvalidScanReviewStatus.REVIEWED) },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Mark Reviewed")
                                                    }
                                                }
                                                Button(
                                                    onClick = { onUpdateInvalidScanReview(alert.id, InvalidScanReviewStatus.RESOLVED) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Mark Resolved")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectingRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { rejectingRequest = null },
            title = { Text("Reject QR Registration (${req.qrCodeId})") },
            text = {
                OutlinedTextField(
                    value = rejectionReasonText,
                    onValueChange = { rejectionReasonText = it },
                    label = { Text("Rejection Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectQrRegistration(req.id, rejectionReasonText.ifBlank { "Rejected by Admin" })
                        rejectingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorDarkRed)
                ) {
                    Text("Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingRequest = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HoldEmptyCard(
    hold: PendingEmptyReturnEntity,
    canQuickConfirm: Boolean,
    onConfirmNow: () -> Unit
) {
    val isPending = hold.status == PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name
    val accent = if (isPending) CategoryMetallicOrange else CategoryEmeraldGreen
    val time = remember(hold.returnedAtMs) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(hold.returnedAtMs))
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isPending) Icons.Default.HourglassTop else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${hold.qrCodeId} • ${hold.productName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.14f)) {
                    Text(
                        if (isPending) "HOLD" else "RECEIVED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                "Staff: ${hold.staffName}${if (hold.vehicleName.isNotBlank()) " (${hold.vehicleName})" else ""}${if (hold.customerName.isNotBlank()) " • Customer: ${hold.customerName}" else ""}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                if (isPending) "Returned: $time • Main Store Empty NOT yet updated"
                else "Confirmed at Store by ${hold.receivedByStoreActorName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isPending && canQuickConfirm) {
                Button(
                    onClick = onConfirmNow,
                    colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("confirm_hold_${hold.id}")
                ) {
                    Text("Confirm Physical Store Receiving (${hold.qrCodeId})", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
