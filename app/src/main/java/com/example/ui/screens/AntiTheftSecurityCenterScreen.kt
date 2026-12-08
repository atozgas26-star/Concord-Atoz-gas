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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.OfflineQrScanQueueEntity
import com.example.data.local.OfflineQueueSyncStatus
import com.example.data.local.PermanentCylinderAuditEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleClosingStatus
import com.example.data.local.VehicleClosingVerificationEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.data.repository.AntiTheftSecurityCoordinator
import com.example.data.repository.AntiTheftValidationResult
import com.example.data.repository.CylinderIdentitySnapshot
import com.example.data.repository.OfflineSyncSummary
import com.example.data.repository.VehicleClosingCheckResult
import com.example.ui.theme.CaGasBorderSubtle
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasErrorSoft
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasSuccessSoft
import com.example.ui.theme.CaGasTextPrimary
import com.example.ui.theme.CaGasTextSecondary
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.CaGasWarningSoft
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * C&A GAS – SMART QR ANTI-THEFT & CYLINDER ACCOUNTABILITY CENTER V1
 *
 * Role-enforced operational security console:
 * - Tab 0: Identity Check & Live Security Alerts (Wrong Cylinder Blocker + Admin Resolve)
 * - Tab 1: Daily Vehicle Closing Security Check (Physical vs System Reconciliation)
 * - Tab 2: Verified QR Delivery, Empty Return & 5-Step Vehicle Transfer Handshake
 * - Tab 3: Physical Serial / QR Replacement, Offline Pending Sync Queue & Permanent Append-Only Audit Log
 */
@Composable
fun AntiTheftSecurityCenterScreen(
    actor: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    allVehicles: List<VehicleEntity>,
    allUsers: List<UserAccountEntity>,
    products: List<ProductEntity>,
    alerts: List<AntiTheftSecurityAlertEntity>,
    closingChecks: List<VehicleClosingVerificationEntity>,
    auditLogs: List<PermanentCylinderAuditEntity>,
    offlineQueue: List<OfflineQrScanQueueEntity>,
    businessDate: String,
    onLookupQr: suspend (String) -> CylinderIdentitySnapshot?,
    onResolveAlert: suspend (alertId: Long, notes: String) -> OperationResult,
    onRunVehicleClosingCheck: suspend (
        vehicleId: Long,
        scannedFullQrs: List<String>,
        scannedEmptyQrs: List<String>
    ) -> VehicleClosingCheckResult,
    onResolveClosingByAdmin: suspend (closingId: Long, note: String) -> OperationResult,
    onExecuteVerifiedDelivery: suspend (
        vehicleId: Long,
        customerName: String,
        qrCode: String,
        expectedProductId: Long?,
        expectedBrand: String?,
        physicalSerial: String?,
        receiverOtpOrAck: String
    ) -> OperationResult,
    onExecuteVerifiedEmptyReturn: suspend (
        vehicleId: Long,
        customerName: String,
        returnedQr: String,
        expectedProductId: Long?,
        expectedBrand: String?
    ) -> OperationResult,
    onCommitFiveStepTransfer: suspend (
        sourceVehicleId: Long,
        sourceVehicleQr: String,
        destVehicleId: Long,
        destVehicleQr: String,
        cylinderQrs: List<String>,
        sourceStaffConfirmed: Boolean,
        receivingStaffId: Long,
        receivingStaffConfirmed: Boolean
    ) -> OperationResult,
    onLinkPhysicalSerial: suspend (qrCode: String, physicalSerial: String) -> OperationResult,
    onRequestOrApproveQrReplacement: suspend (oldQr: String, newQr: String, reason: String) -> OperationResult,
    onEnqueueOfflineScan: suspend (
        operationType: String,
        qrCode: String,
        vehicleId: Long?,
        customerName: String
    ) -> OperationResult,
    onReconcileOfflineQueue: suspend () -> OfflineSyncSummary,
    onRecordAdminCorrection: suspend (
        originalAuditKey: String,
        qrCode: String,
        newLocation: CylinderLocationType,
        newStatus: CylinderFillStatus,
        reason: String
    ) -> OperationResult,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    val isAdmin = actor.role == UserRole.ADMIN
    val isReadOnly = actor.role.isReadOnlyRole
    val isStaff = actor.role == UserRole.STAFF

    val bgColor = if (isDark) ObsidianMidnight else CaGasLightBg
    val cardBg = if (isDark) ObsidianSurface else CaGasPureWhite
    val borderCol = if (isDark) ObsidianBorder else CaGasBorderSubtle
    val primaryText = if (isDark) Color.White else CaGasTextPrimary
    val secondaryText = if (isDark) Color(0xFFA7C1DB) else CaGasTextSecondary

    var selectedTab by remember { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val accessibleVehicles = remember(actor, assignedVehicle, allVehicles) {
        if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else allVehicles
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    Scaffold(
        containerColor = bgColor,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("anti_theft_security_center_root")
        ) {
            // Top Brand Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(listOf(CaGasDeepBlue, CaGasPrimaryBlue, CaGasElectricCyan))
                    )
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("anti_theft_back_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "C&A SMART EXCHANGE — ANTI-THEFT V1",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "${actor.displayName} (${actor.role.displayLabel}) • $businessDate",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            // Tab Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    "Alerts (${alerts.count { !it.isResolved }})" to "at_tab_alerts",
                    "Vehicle Closing" to "at_tab_closing",
                    "Verified Ops" to "at_tab_ops",
                    "Audit & Offline (${offlineQueue.count { it.syncStatus == OfflineQueueSyncStatus.PENDING_SYNC }})" to "at_tab_audit"
                )
                tabs.forEachIndexed { idx, (label, tag) ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                        modifier = Modifier.testTag(tag),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CaGasPrimaryBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Live Result / Wrong Cylinder / Mismatch Warning Banner
            statusBanner?.let { (isSuccess, msg) ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("anti_theft_status_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSuccess) CaGasSuccessSoft else CaGasErrorSoft,
                    border = BorderStroke(1.5.dp, if (isSuccess) CaGasSuccess else CaGasError)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Filled.CheckCircle else Icons.Filled.GppBad,
                            contentDescription = null,
                            tint = if (isSuccess) CaGasSuccess else CaGasError
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSuccess) CaGasSuccess else CaGasError,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> AlertsAndIdentityTab(
                    isAdmin = isAdmin,
                    alerts = alerts,
                    cardBg = cardBg,
                    borderCol = borderCol,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    dateFmt = dateFmt,
                    onLookupQr = onLookupQr,
                    onResolveAlert = { id, note ->
                        scope.launch {
                            val res = onResolveAlert(id, note)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    }
                )
                1 -> VehicleClosingCheckTab(
                    isAdmin = isAdmin,
                    isReadOnly = isReadOnly,
                    vehicles = accessibleVehicles,
                    closingChecks = closingChecks,
                    cardBg = cardBg,
                    borderCol = borderCol,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    onRunCheck = { vehId, fullQrs, emptyQrs ->
                        scope.launch {
                            val result = onRunVehicleClosingCheck(vehId, fullQrs, emptyQrs)
                            statusBanner = result.isMatched to buildString {
                                append(result.headline)
                                append("\n")
                                append(result.record.investigationNote)
                                if (result.missingQrIds.isNotEmpty()) {
                                    append("\nMissing QRs: ${result.missingQrIds.joinToString(", ")}")
                                }
                            }
                        }
                    },
                    onResolveByAdmin = { closingId, note ->
                        scope.launch {
                            val res = onResolveClosingByAdmin(closingId, note)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    }
                )
                2 -> VerifiedOperationsTab(
                    isReadOnly = isReadOnly,
                    vehicles = accessibleVehicles,
                    allVehicles = allVehicles,
                    allUsers = allUsers,
                    products = products,
                    cardBg = cardBg,
                    borderCol = borderCol,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    onDeliver = { vehId, cust, qr, prodId, brand, serial, otp ->
                        scope.launch {
                            val res = onExecuteVerifiedDelivery(vehId, cust, qr, prodId, brand, serial, otp)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    },
                    onEmptyReturn = { vehId, cust, qr, prodId, brand ->
                        scope.launch {
                            val res = onExecuteVerifiedEmptyReturn(vehId, cust, qr, prodId, brand)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    },
                    onTransfer = { srcVeh, srcQr, dstVeh, dstQr, cylQrs, srcConf, recvStaffId, dstConf ->
                        scope.launch {
                            val res = onCommitFiveStepTransfer(
                                srcVeh, srcQr, dstVeh, dstQr, cylQrs, srcConf, recvStaffId, dstConf
                            )
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    }
                )
                else -> AuditIdentityAndOfflineTab(
                    isAdmin = isAdmin,
                    isReadOnly = isReadOnly,
                    vehicles = accessibleVehicles,
                    auditLogs = auditLogs,
                    offlineQueue = offlineQueue,
                    cardBg = cardBg,
                    borderCol = borderCol,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    dateFmt = dateFmt,
                    onLinkSerial = { qr, serial ->
                        scope.launch {
                            val res = onLinkPhysicalSerial(qr, serial)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    },
                    onReplaceQr = { oldQr, newQr, reason ->
                        scope.launch {
                            val res = onRequestOrApproveQrReplacement(oldQr, newQr, reason)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    },
                    onQueueOffline = { op, qr, vehId, cust ->
                        scope.launch {
                            val res = onEnqueueOfflineScan(op, qr, vehId, cust)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    },
                    onSyncOffline = {
                        scope.launch {
                            val summary = onReconcileOfflineQueue()
                            statusBanner = (summary.conflictBlockedCount == 0 && summary.duplicateBlockedCount == 0) to
                                "Offline Sync Completed: ${summary.syncedCount} synced, ${summary.duplicateBlockedCount} duplicate blocked, ${summary.conflictBlockedCount} conflict blocked."
                        }
                    },
                    onRecordAdminCorrection = { origKey, qr, loc, status, reason ->
                        scope.launch {
                            val res = onRecordAdminCorrection(origKey, qr, loc, status, reason)
                            statusBanner = (res is OperationResult.Success) to when (res) {
                                is OperationResult.Success -> res.message
                                is OperationResult.ValidationError -> res.message
                                is OperationResult.InsufficientStock -> res.message
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AlertsAndIdentityTab(
    isAdmin: Boolean,
    alerts: List<AntiTheftSecurityAlertEntity>,
    cardBg: Color,
    borderCol: Color,
    primaryText: Color,
    secondaryText: Color,
    dateFmt: SimpleDateFormat,
    onLookupQr: suspend (String) -> CylinderIdentitySnapshot?,
    onResolveAlert: (Long, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var lookupQrInput by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf<CylinderIdentitySnapshot?>(null) }
    var lookupNotFound by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderCol)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Smart Cylinder QR Identity Lookup",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = lookupQrInput,
                            onValueChange = { lookupQrInput = it },
                            label = { Text("Scan or Enter QR Serial") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("at_identity_qr_input")
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    val found = onLookupQr(lookupQrInput)
                                    snapshot = found
                                    lookupNotFound = found == null
                                }
                            },
                            modifier = Modifier.height(52.dp).testTag("at_identity_lookup_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
                        ) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = "Verify QR")
                        }
                    }
                    if (lookupNotFound) {
                        Text(
                            AntiTheftValidationResult.WRONG_CYLINDER_HEADLINE,
                            color = CaGasError,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                    snapshot?.let { snap ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CaGasLightBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("QR: ${snap.qrCodeId} (${if (snap.isActive) "ACTIVE" else "RETIRED"})", fontWeight = FontWeight.Bold, color = CaGasDeepBlue)
                                Text("Product: ${snap.productName} • Brand: ${snap.brandName} • Size: ${snap.capacity.ifBlank { "-" }}", fontSize = 12.sp)
                                Text("Status: ${snap.fillStatus.label} • Location: ${snap.locationLabel}", fontSize = 12.sp)
                                if (snap.physicalSerialNumber.isNotBlank()) {
                                    Text("Physical Serial: ${snap.physicalSerialNumber}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text("Responsible Staff: ${snap.responsibleStaffName.ifBlank { "Main Store" }} • Last Tx: ${snap.previousTransactionSummary}", fontSize = 11.sp, color = secondaryText)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Live Security Alerts (${alerts.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryText
            )
        }

        if (alerts.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = CaGasSuccessSoft, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No anti-theft alerts recorded. All scanned cylinder movements are verified.",
                        color = CaGasSuccess,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(alerts, key = { it.id }) { alert ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, if (alert.isResolved) borderCol else CaGasError.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                alert.alertType.replace('_', ' '),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (alert.isResolved) CaGasSuccess else CaGasError,
                                fontSize = 13.sp
                            )
                            Text(dateFmt.format(Date(alert.timestampMs)), fontSize = 11.sp, color = secondaryText)
                        }
                        Text(alert.details, style = MaterialTheme.typography.bodySmall, color = primaryText)
                        if (alert.expectedInfo.isNotBlank() || alert.scannedInfo.isNotBlank()) {
                            Text("Expected: ${alert.expectedInfo}", fontSize = 11.sp, color = CaGasPrimaryBlue)
                            Text("Scanned: ${alert.scannedInfo}", fontSize = 11.sp, color = CaGasError)
                        }
                        Text(
                            "Staff: ${alert.staffName} • Vehicle: ${alert.vehicleName.ifBlank { alert.locationLabel }} • QR: ${alert.qrCodeId.ifBlank { "-" }}",
                            fontSize = 11.sp,
                            color = secondaryText
                        )
                        if (isAdmin && !alert.isResolved) {
                            OutlinedButton(
                                onClick = { onResolveAlert(alert.id, "Verified & resolved by Admin") },
                                modifier = Modifier.testTag("at_resolve_alert_${alert.id}")
                            ) {
                                Text("Mark Reviewed (Admin)", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleClosingCheckTab(
    isAdmin: Boolean,
    isReadOnly: Boolean,
    vehicles: List<VehicleEntity>,
    closingChecks: List<VehicleClosingVerificationEntity>,
    cardBg: Color,
    borderCol: Color,
    primaryText: Color,
    secondaryText: Color,
    onRunCheck: (Long, List<String>, List<String>) -> Unit,
    onResolveByAdmin: (Long, String) -> Unit
) {
    var selectedVehicleId by remember(vehicles) { mutableStateOf(vehicles.firstOrNull()?.id) }
    var fullQrsInput by remember { mutableStateOf("") }
    var emptyQrsInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isReadOnly) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Daily Vehicle Closing Security Check",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            vehicles.forEach { v ->
                                FilterChip(
                                    selected = selectedVehicleId == v.id,
                                    onClick = { selectedVehicleId = v.id },
                                    label = { Text(v.name, fontSize = 12.sp) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = fullQrsInput,
                            onValueChange = { fullQrsInput = it },
                            label = { Text("Scanned Remaining FULL Cylinder QRs (comma-separated)") },
                            modifier = Modifier.fillMaxWidth().testTag("at_closing_full_qrs")
                        )
                        OutlinedTextField(
                            value = emptyQrsInput,
                            onValueChange = { emptyQrsInput = it },
                            label = { Text("Scanned Remaining EMPTY Cylinder QRs (comma-separated)") },
                            modifier = Modifier.fillMaxWidth().testTag("at_closing_empty_qrs")
                        )
                        Button(
                            onClick = {
                                val vId = selectedVehicleId ?: return@Button
                                val fulls = fullQrsInput.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }
                                val empties = emptyQrsInput.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }
                                onRunCheck(vId, fulls, empties)
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("at_run_closing_check_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
                        ) {
                            Icon(Icons.Filled.FactCheck, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Verify End-of-Day Physical Stock", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Vehicle Closing Reconciliation History (${closingChecks.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryText
            )
        }

        items(closingChecks, key = { it.id }) { check ->
            val isPending = check.status == VehicleClosingStatus.PENDING_ADMIN_VERIFICATION
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, if (isPending) CaGasError else borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${check.vehicleName} • ${check.businessDate}", fontWeight = FontWeight.ExtraBold, color = primaryText)
                        Text(
                            check.status.replace('_', ' '),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (isPending) CaGasError else CaGasSuccess
                        )
                    }
                    Text(
                        "Expected: Full=${check.expectedFullQty}, Empty=${check.expectedEmptyQty} | Physical: Full=${check.physicalScannedFullQty}, Empty=${check.physicalScannedEmptyQty}",
                        fontSize = 12.sp,
                        color = primaryText
                    )
                    if (check.missingQrIdsCsv.isNotBlank()) {
                        Text("Missing QRs: ${check.missingQrIdsCsv}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CaGasError)
                    }
                    Text(check.investigationNote, fontSize = 11.sp, color = secondaryText)
                    if (isAdmin && isPending) {
                        OutlinedButton(
                            onClick = { onResolveByAdmin(check.id, "Admin physical audit completed") },
                            modifier = Modifier.testTag("at_resolve_closing_${check.id}")
                        ) {
                            Text("Admin Verify & Resolve", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedOperationsTab(
    isReadOnly: Boolean,
    vehicles: List<VehicleEntity>,
    allVehicles: List<VehicleEntity>,
    allUsers: List<UserAccountEntity>,
    products: List<ProductEntity>,
    cardBg: Color,
    borderCol: Color,
    primaryText: Color,
    secondaryText: Color,
    onDeliver: (Long, String, String, Long?, String?, String?, String) -> Unit,
    onEmptyReturn: (Long, String, String, Long?, String?) -> Unit,
    onTransfer: (Long, String, Long, String, List<String>, Boolean, Long, Boolean) -> Unit
) {
    if (isReadOnly) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Text(
                "View-Only Mode: Owner and Supervisor accounts cannot execute deliveries or transfers.",
                color = secondaryText,
                fontWeight = FontWeight.SemiBold
            )
        }
        return
    }

    var selectedVehicleId by remember(vehicles) { mutableStateOf(vehicles.firstOrNull()?.id) }
    var customerName by remember { mutableStateOf("") }
    var deliveryQr by remember { mutableStateOf("") }
    var deliveryPhysicalSerial by remember { mutableStateOf("") }
    var receiverOtp by remember { mutableStateOf("") }
    var emptyReturnQr by remember { mutableStateOf("") }

    // 5-Step Transfer state
    var destVehicleId by remember(allVehicles) {
        mutableStateOf(allVehicles.firstOrNull { it.id != selectedVehicleId }?.id)
    }
    var sourceVehicleQr by remember { mutableStateOf("") }
    var destVehicleQr by remember { mutableStateOf("") }
    var transferCylinderQrs by remember { mutableStateOf("") }
    var sourceStaffConfirmed by remember { mutableStateOf(false) }
    var receivingStaffConfirmed by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card 1: Mandatory QR Delivery & Empty Return
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("QR-Verified Delivery & Empty Return", fontWeight = FontWeight.ExtraBold, color = primaryText)
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("at_delivery_customer_input")
                    )
                    OutlinedTextField(
                        value = deliveryQr,
                        onValueChange = { deliveryQr = it },
                        label = { Text("Scan FULL Cylinder QR (Mandatory)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("at_delivery_qr_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = deliveryPhysicalSerial,
                            onValueChange = { deliveryPhysicalSerial = it },
                            label = { Text("Physical Serial (Optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = receiverOtp,
                            onValueChange = { receiverOtp = it },
                            label = { Text("Customer OTP / Ack") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val vId = selectedVehicleId ?: return@Button
                            onDeliver(
                                vId,
                                customerName,
                                deliveryQr,
                                null,
                                null,
                                deliveryPhysicalSerial.ifBlank { null },
                                receiverOtp
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("at_confirm_delivery_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Confirm QR-Verified Delivery", fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = emptyReturnQr,
                        onValueChange = { emptyReturnQr = it },
                        label = { Text("Scan Returned EMPTY Cylinder QR") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("at_empty_return_qr_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val vId = selectedVehicleId ?: return@OutlinedButton
                            onEmptyReturn(vId, customerName, emptyReturnQr, null, null)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("at_confirm_empty_return_btn")
                    ) {
                        Text("Record Verified Empty Return (Dual-QR Tracked)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Card 2: 5-Step Vehicle-to-Vehicle Transfer Handshake
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("5-Step Verified Vehicle → Vehicle Transfer", fontWeight = FontWeight.ExtraBold, color = primaryText)
                    val srcVeh = vehicles.firstOrNull { it.id == selectedVehicleId }
                    val dstVeh = allVehicles.firstOrNull { it.id == destVehicleId }
                    Text(
                        "1. Source QR (${srcVeh?.let { AntiTheftSecurityCoordinator.buildVehicleQrToken(it.id) } ?: "-"})  •  2. Dest QR (${dstVeh?.let { AntiTheftSecurityCoordinator.buildVehicleQrToken(it.id) } ?: "-"})",
                        fontSize = 11.sp,
                        color = secondaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sourceVehicleQr,
                            onValueChange = { sourceVehicleQr = it },
                            label = { Text("1. Source Vehicle QR") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = destVehicleQr,
                            onValueChange = { destVehicleQr = it },
                            label = { Text("2. Dest Vehicle QR") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = transferCylinderQrs,
                        onValueChange = { transferCylinderQrs = it },
                        label = { Text("3. Cylinder QRs (comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sourceStaffConfirmed, onCheckedChange = { sourceStaffConfirmed = it })
                        Text("4. Source Staff Confirmed", fontSize = 12.sp, color = primaryText)
                        Spacer(Modifier.width(12.dp))
                        Checkbox(checked = receivingStaffConfirmed, onCheckedChange = { receivingStaffConfirmed = it })
                        Text("5. Receiving Staff Confirmed", fontSize = 12.sp, color = primaryText)
                    }
                    Button(
                        onClick = {
                            val sId = selectedVehicleId ?: return@Button
                            val dId = destVehicleId ?: return@Button
                            val recvStaffId = dstVeh?.staffUserId ?: allUsers.firstOrNull()?.id ?: return@Button
                            val qrs = transferCylinderQrs.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            onTransfer(sId, sourceVehicleQr, dId, destVehicleQr, qrs, sourceStaffConfirmed, recvStaffId, receivingStaffConfirmed)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("at_commit_5step_transfer_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = CaGasDeepBlue)
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Commit 5-Step Vehicle Transfer", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditIdentityAndOfflineTab(
    isAdmin: Boolean,
    isReadOnly: Boolean,
    vehicles: List<VehicleEntity>,
    auditLogs: List<PermanentCylinderAuditEntity>,
    offlineQueue: List<OfflineQrScanQueueEntity>,
    cardBg: Color,
    borderCol: Color,
    primaryText: Color,
    secondaryText: Color,
    dateFmt: SimpleDateFormat,
    onLinkSerial: (String, String) -> Unit,
    onReplaceQr: (String, String, String) -> Unit,
    onQueueOffline: (String, String, Long?, String) -> Unit,
    onSyncOffline: () -> Unit,
    onRecordAdminCorrection: (String, String, CylinderLocationType, CylinderFillStatus, String) -> Unit
) {
    var serialQr by remember { mutableStateOf("") }
    var physicalSerial by remember { mutableStateOf("") }
    var oldQr by remember { mutableStateOf("") }
    var newQr by remember { mutableStateOf("") }
    var replaceReason by remember { mutableStateOf("Damaged QR sticker") }
    var offlineQr by remember { mutableStateOf("") }
    var offlineCustomer by remember { mutableStateOf("") }
    var corrQr by remember { mutableStateOf("") }
    var corrReason by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isReadOnly) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Offline Pending Sync Queue (${offlineQueue.count { it.syncStatus == OfflineQueueSyncStatus.PENDING_SYNC }})", fontWeight = FontWeight.ExtraBold, color = primaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = offlineQr, onValueChange = { offlineQr = it }, label = { Text("Offline QR") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = offlineCustomer, onValueChange = { offlineCustomer = it }, label = { Text("Customer") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onQueueOffline("CUSTOMER_DELIVERY", offlineQr, vehicles.firstOrNull()?.id, offlineCustomer) },
                                modifier = Modifier.weight(1f).testTag("at_queue_offline_btn")
                            ) { Text("Queue Offline", fontSize = 12.sp) }
                            Button(
                                onClick = onSyncOffline,
                                modifier = Modifier.weight(1f).testTag("at_reconcile_offline_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
                            ) {
                                Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Validate & Sync", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Admin Physical Serial & QR Sticker Replacement", fontWeight = FontWeight.ExtraBold, color = primaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = serialQr, onValueChange = { serialQr = it }, label = { Text("Active QR") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = physicalSerial, onValueChange = { physicalSerial = it }, label = { Text("Physical Serial") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedButton(onClick = { onLinkSerial(serialQr, physicalSerial) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Link Permanent Physical Serial")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = oldQr, onValueChange = { oldQr = it }, label = { Text("Old Damaged QR") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = newQr, onValueChange = { newQr = it }, label = { Text("New Active QR") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Button(
                            onClick = { onReplaceQr(oldQr, newQr, replaceReason) },
                            modifier = Modifier.fillMaxWidth().testTag("at_admin_replace_qr_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasDeepBlue)
                        ) { Text("Approve Admin QR Replacement (Retire Old QR)") }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, borderCol)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Admin Append-Only Correction Record", fontWeight = FontWeight.ExtraBold, color = primaryText)
                        OutlinedTextField(value = corrQr, onValueChange = { corrQr = it }, label = { Text("Cylinder QR to Correct") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = corrReason, onValueChange = { corrReason = it }, label = { Text("Mandatory Correction Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { onRecordAdminCorrection("", corrQr, CylinderLocationType.MAIN_STORE, CylinderFillStatus.EMPTY, corrReason) },
                            modifier = Modifier.fillMaxWidth().testTag("at_admin_correction_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasWarning)
                        ) { Text("Append Correction Record (Preserves Original)") }
                    }
                }
            }
        }

        item {
            Text(
                "Permanent Append-Only Cylinder Audit Log (${auditLogs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryText
            )
        }

        items(auditLogs, key = { it.id }) { log ->
            Surface(shape = RoundedCornerShape(14.dp), color = cardBg, border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${log.operationType} • ${log.qrCodeId}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (log.isAdminCorrection) CaGasWarning else CaGasPrimaryBlue
                        )
                        Text(dateFmt.format(Date(log.timestampMs)), fontSize = 11.sp, color = secondaryText)
                    }
                    Text("${log.previousLocation} (${log.previousStatus}) → ${log.newLocation} (${log.newStatus})", fontSize = 11.sp, color = primaryText)
                    Text(
                        "Ref: ${log.transactionRef} • Staff: ${log.staffName.ifBlank { "-" }} • Admin: ${log.adminName.ifBlank { "-" }}",
                        fontSize = 11.sp,
                        color = secondaryText
                    )
                    if (log.correctionReason.isNotBlank()) {
                        Text("Correction Reason: ${log.correctionReason}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CaGasWarning)
                    }
                }
            }
        }
    }
}
