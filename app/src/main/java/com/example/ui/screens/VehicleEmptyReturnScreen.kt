package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.VehicleEmptyReturnBatchEntity
import com.example.data.local.VehicleEmptyReturnItemDecision
import com.example.data.local.VehicleEmptyReturnItemEntity
import com.example.data.local.VehicleEmptyReturnScanDraft
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.data.local.VehicleEntity
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.data.repository.VehicleEmptyReturnCoordinator
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.StatusAvailableGreen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.data.local.VehicleReturnKind

private enum class VehicleEmptyReturnTab(val label: String) {
    PENDING_FULL("Pending Full"),
    PENDING_EMPTY("Pending Empty"),
    COMPLETED_RECEIPTS("Completed"),
    REJECTED_RETURNS("Rejected"),
    SCAN_SUBMIT("QR Return"),
    REPORTS_HISTORY("Reports")
}

private data class StoreReceivingTabSpec(
    val heading: String,
    val batches: List<VehicleEmptyReturnBatchEntity>,
    val emptyTitle: String,
    val emptySubtitle: String
)

/**
 * Unified role-aware screen for **Vehicle to Store – Empty Return** (v9.6.0).
 *
 * - **Staff**: QR-only scanning of EMPTY cylinders from assigned vehicle, auto quantity calculation,
 *   product/brand display, submit to Store, and My Return History (no manual quantity editing).
 * - **Admin**: Live dashboard KPIs, `Vehicle Empty Returns – Pending` queue, `Open Return Details`
 *   with QR verification scanner, `Accept All`, `Accept Selected`, `Reject Incorrect`, `Reject Damaged`,
 *   `Confirm Store Receive`, Admin-only manual return entry, and Vehicle-wise / Staff-wise reports.
 * - **Owner / Supervisor**: Strictly View-Only monitoring of Live KPIs, Pending Returns, Return Details,
 *   and Vehicle/Staff Return History (zero write/scan/confirm controls).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleEmptyReturnScreen(
    viewerRole: UserRole,
    currentUserId: Long,
    selectedDate: String,
    assignedVehicle: VehicleEntity?,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    batches: List<VehicleEmptyReturnBatchEntity>,
    allItems: List<VehicleEmptyReturnItemEntity>,
    vehicleEmptyStockTotal: Int,
    storeEmptyStockTotal: Int,
    initialFocusBatchKey: String? = null,
    onResolveQrForReturn: suspend (
        rawQr: String,
        vehicleId: Long,
        existingScans: List<VehicleEmptyReturnScanDraft>
    ) -> Pair<VehicleEmptyReturnScanDraft?, String?>,
    onSubmitReturn: suspend (
        vehicleId: Long,
        scannedItems: List<VehicleEmptyReturnScanDraft>,
        notes: String
    ) -> OperationResult,
    onSubmitAdminManualReturn: suspend (
        vehicleId: Long,
        productId: Long,
        brandName: String,
        quantity: Int,
        notes: String
    ) -> OperationResult,
    onVerifyItemByAdminQr: suspend (returnKey: String, rawQr: String) -> Pair<Boolean, String>,
    onConfirmStoreReceive: suspend (
        returnKey: String,
        acceptedItemIds: Set<Long>,
        rejectedIncorrectItemIds: Set<Long>,
        rejectedDamagedItemIds: Set<Long>,
        rejectionReason: String
    ) -> OperationResult,
    onBack: () -> Unit,
    onResolveQrForReturnWithKind: (suspend (
        rawQr: String,
        vehicleId: Long,
        existingScans: List<VehicleEmptyReturnScanDraft>,
        returnKind: VehicleReturnKind
    ) -> Pair<VehicleEmptyReturnScanDraft?, String?>)? = null,
    onSubmitReturnWithKind: (suspend (
        vehicleId: Long,
        scannedItems: List<VehicleEmptyReturnScanDraft>,
        notes: String,
        returnKind: VehicleReturnKind
    ) -> OperationResult)? = null
) {
    val isAdmin = viewerRole == UserRole.ADMIN
    val isStaff = viewerRole == UserRole.STAFF
    val isReadOnly = viewerRole.isReadOnlyRole || viewerRole == UserRole.GUEST
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()

    var selectedBatchKeyForDetails by remember(initialFocusBatchKey) {
        mutableStateOf(initialFocusBatchKey)
    }
    var activeScanReturnKind by remember { mutableStateOf(VehicleReturnKind.EMPTY) }

    BackHandler {
        if (selectedBatchKeyForDetails != null) {
            selectedBatchKeyForDetails = null
        } else {
            onBack()
        }
    }

    val availableTabs = remember(isAdmin, isStaff) {
        when {
            isStaff -> listOf(
                VehicleEmptyReturnTab.SCAN_SUBMIT,
                VehicleEmptyReturnTab.PENDING_EMPTY,
                VehicleEmptyReturnTab.PENDING_FULL,
                VehicleEmptyReturnTab.REPORTS_HISTORY
            )
            isAdmin -> listOf(
                VehicleEmptyReturnTab.PENDING_FULL,
                VehicleEmptyReturnTab.PENDING_EMPTY,
                VehicleEmptyReturnTab.COMPLETED_RECEIPTS,
                VehicleEmptyReturnTab.REJECTED_RETURNS,
                VehicleEmptyReturnTab.SCAN_SUBMIT,
                VehicleEmptyReturnTab.REPORTS_HISTORY
            )
            else -> listOf(
                VehicleEmptyReturnTab.PENDING_FULL,
                VehicleEmptyReturnTab.PENDING_EMPTY,
                VehicleEmptyReturnTab.COMPLETED_RECEIPTS,
                VehicleEmptyReturnTab.REJECTED_RETURNS,
                VehicleEmptyReturnTab.REPORTS_HISTORY
            )
        }
    }
    var activeTab by remember(viewerRole) {
        mutableStateOf(
            if (isStaff) VehicleEmptyReturnTab.SCAN_SUBMIT else VehicleEmptyReturnTab.PENDING_EMPTY
        )
    }

    // Live dashboard metrics & 4 canonical Store Receiving queues
    val pendingBatches = remember(batches) {
        batches.filter {
            it.parsedStatus == VehicleEmptyReturnStatus.PENDING ||
                it.parsedStatus == VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED
        }
    }
    val pendingFullBatches = remember(pendingBatches) {
        pendingBatches.filter { it.parsedReturnKind == VehicleReturnKind.FULL }
    }
    val pendingEmptyBatches = remember(pendingBatches) {
        pendingBatches.filter { it.parsedReturnKind == VehicleReturnKind.EMPTY }
    }
    val completedReceiptBatches = remember(batches) {
        batches.filter { it.parsedStatus == VehicleEmptyReturnStatus.CONFIRMED }
    }
    val rejectedReturnBatches = remember(batches) {
        batches.filter { it.parsedStatus == VehicleEmptyReturnStatus.REJECTED || it.rejectedQty > 0 }
    }
    val emptyReturnPendingCount = remember(pendingEmptyBatches) { pendingEmptyBatches.sumOf { it.pendingQty } }
    val todaysVehicleReturnsQty = remember(batches, selectedDate) {
        batches.filter { it.businessDate == selectedDate }.sumOf { it.totalScannedQty }
    }

    // Staff scan state
    val selectableVehicles = remember(isStaff, assignedVehicle, vehicles) {
        if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else vehicles
    }
    var selectedVehicleId by remember(assignedVehicle, vehicles) {
        mutableStateOf(assignedVehicle?.id ?: vehicles.firstOrNull()?.id)
    }
    val activeVehicle = remember(selectedVehicleId, selectableVehicles) {
        selectableVehicles.firstOrNull { it.id == selectedVehicleId } ?: selectableVehicles.firstOrNull()
    }
    var showScanCamera by remember { mutableStateOf(false) }
    var quickQrInput by remember { mutableStateOf("") }
    var returnNotes by remember { mutableStateOf("") }
    var scannedDrafts by remember { mutableStateOf<List<VehicleEmptyReturnScanDraft>>(emptyList()) }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    // Admin Manual Entry modal state (ADMIN ONLY)
    var showAdminManualDialog by remember { mutableStateOf(false) }

    val detailBatch = remember(selectedBatchKeyForDetails, batches) {
        selectedBatchKeyForDetails?.let { key -> batches.firstOrNull { it.returnKey == key } }
    }
    val detailItems = remember(detailBatch, allItems) {
        detailBatch?.let { b -> allItems.filter { it.returnKey == b.returnKey } }.orEmpty()
    }

    fun handleStaffQrScan(raw: String) {
        val veh = activeVehicle ?: run {
            feedbackBanner = false to "Select an assigned vehicle before scanning."
            return
        }
        scope.launch {
            val (draft, error) = if (onResolveQrForReturnWithKind != null) {
                onResolveQrForReturnWithKind(raw, veh.id, scannedDrafts, activeScanReturnKind)
            } else {
                onResolveQrForReturn(raw, veh.id, scannedDrafts)
            }
            if (error != null || draft == null) {
                feedbackBanner = false to (error ?: "Unable to verify QR code.")
            } else {
                scannedDrafts = scannedDrafts + draft
                feedbackBanner = true to "Scanned ${activeScanReturnKind.shortLabel} ${draft.productName} (${draft.brandName}) • QR: ${draft.qrCodeId}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (detailBatch != null) "Return Details • ${detailBatch.referenceNumber}"
                            else if (isStaff) "Vehicle to Store – Cylinder Return"
                            else "Store Receiving & Returns",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArcticWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isReadOnly -> "${viewerRole.displayLabel} • View-Only Monitoring"
                                isStaff -> "Staff QR Return (${activeScanReturnKind.shortLabel}) • ${activeVehicle?.name ?: "Select Vehicle"}"
                                else -> "Pending Full (${pendingFullBatches.size}) • Pending Empty (${pendingEmptyBatches.size}) • $selectedDate"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcticWhite.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedBatchKeyForDetails != null) selectedBatchKeyForDetails = null
                            else onBack()
                        },
                        modifier = Modifier.testTag("ver_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ArcticWhite
                        )
                    }
                },
                actions = {
                    if (isAdmin && detailBatch == null) {
                        TextButton(
                            onClick = { showAdminManualDialog = true },
                            modifier = Modifier.testTag("ver_admin_manual_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Admin Manual Return",
                                tint = ArcticWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Manual",
                                color = ArcticWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RoyalBlueDeep)
            )
        },
        containerColor = if (isDark) MaterialTheme.colorScheme.background else PlatinumWhiteBg
    ) { padding ->
        if (detailBatch != null) {
            VehicleEmptyReturnDetailsPane(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                batch = detailBatch,
                items = detailItems,
                isAdmin = isAdmin,
                onVerifyByQr = { rawQr -> onVerifyItemByAdminQr(detailBatch.returnKey, rawQr) },
                onConfirmStoreReceive = { acceptedIds, rejectedIncorrectIds, rejectedDamagedIds, reason ->
                    onConfirmStoreReceive(
                        detailBatch.returnKey,
                        acceptedIds,
                        rejectedIncorrectIds,
                        rejectedDamagedIds,
                        reason
                    )
                },
                onClose = { selectedBatchKeyForDetails = null }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Read-Only Banner for Owner & Supervisor
                if (isReadOnly) {
                    item(key = "readonly_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MetallicOrange.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ver_readonly_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = "View Only", tint = MetallicOrange)
                                Text(
                                    text = "${viewerRole.displayLabel}: View-Only monitoring. Scanning, submitting, accepting, rejecting, and manual stock edits are locked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Live 4-KPI Dashboard Strip
                item(key = "live_kpi_strip") {
                    VehicleEmptyReturnLiveKpiStrip(
                        vehicleEmptyStock = vehicleEmptyStockTotal,
                        emptyReturnPending = emptyReturnPendingCount,
                        storeEmptyStock = storeEmptyStockTotal,
                        todaysReturns = todaysVehicleReturnsQty
                    )
                }

                // Role-appropriate Store Receiving Tab Bar (Pending Full, Pending Empty, Completed, Rejected)
                item(key = "ver_tabs") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableTabs.forEach { tab ->
                            val badge = when (tab) {
                                VehicleEmptyReturnTab.PENDING_FULL -> if (pendingFullBatches.isNotEmpty()) " (${pendingFullBatches.size})" else ""
                                VehicleEmptyReturnTab.PENDING_EMPTY -> if (pendingEmptyBatches.isNotEmpty()) " (${pendingEmptyBatches.size})" else ""
                                VehicleEmptyReturnTab.COMPLETED_RECEIPTS -> if (completedReceiptBatches.isNotEmpty()) " (${completedReceiptBatches.size})" else ""
                                VehicleEmptyReturnTab.REJECTED_RETURNS -> if (rejectedReturnBatches.isNotEmpty()) " (${rejectedReturnBatches.size})" else ""
                                else -> ""
                            }
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = {
                                    Text(
                                        text = "${tab.label}$badge",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("ver_tab_${tab.name.lowercase(Locale.US)}")
                            )
                        }
                    }
                }

                // Feedback Banner
                feedbackBanner?.let { (isSuccess, msg) ->
                    item(key = "ver_feedback") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSuccess) StatusAvailableGreen.copy(alpha = 0.13f) else ErrorDarkRed.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, if (isSuccess) StatusAvailableGreen else ErrorDarkRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ver_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ReportProblem,
                                    contentDescription = null,
                                    tint = if (isSuccess) StatusAvailableGreen else ErrorDarkRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSuccess) StatusAvailableGreen else ErrorDarkRed,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { feedbackBanner = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // TAB 1: STAFF / ADMIN QR SCAN & SUBMIT
                if (activeTab == VehicleEmptyReturnTab.SCAN_SUBMIT && !isReadOnly) {
                    item(key = "vehicle_selector") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) ObsidianElevated else ArcticWhite
                            ),
                            border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LocalShipping,
                                        contentDescription = null,
                                        tint = RoyalElectricBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isStaff) "ASSIGNED VEHICLE" else "SELECT VEHICLE",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    selectableVehicles.take(4).forEach { v ->
                                        FilterChip(
                                            selected = activeVehicle?.id == v.id,
                                            onClick = {
                                                if (!isStaff || assignedVehicle?.id == v.id) {
                                                    selectedVehicleId = v.id
                                                    scannedDrafts = emptyList()
                                                }
                                            },
                                            label = { Text(v.name, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.testTag("ver_vehicle_chip_${v.id}")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VehicleReturnKind.entries.forEach { kind ->
                                        FilterChip(
                                            selected = activeScanReturnKind == kind,
                                            onClick = {
                                                if (activeScanReturnKind != kind) {
                                                    activeScanReturnKind = kind
                                                    scannedDrafts = emptyList()
                                                    feedbackBanner = null
                                                }
                                            },
                                            label = { Text(kind.label, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.testTag("ver_return_kind_${kind.name.lowercase(Locale.US)}")
                                        )
                                    }
                                }
                                Text(
                                    text = if (activeScanReturnKind == VehicleReturnKind.FULL) {
                                        "FULL cylinders only • EMPTY cylinders & duplicate QRs are blocked. Store Full increases only after Admin approval."
                                    } else {
                                        "EMPTY cylinders only • FULL cylinders & duplicate QRs are blocked. Store Empty increases only after Admin approval."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item(key = "qr_scanner_panel") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) ObsidianElevated else ArcticWhite
                            ),
                            border = BorderStroke(1.5.dp, RoyalElectricBlue.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showScanCamera = !showScanCamera },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("ver_toggle_camera_scan"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (showScanCamera) "CLOSE QR CAMERA" else "SCAN EMPTY CYLINDER QR",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                if (showScanCamera) {
                                    LiveQrCameraScannerBox(
                                        accentColor = RoyalElectricBlue,
                                        isScanningActive = showScanCamera,
                                        onQrCodeDetected = { code -> handleStaffQrScan(code) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = quickQrInput,
                                        onValueChange = { quickQrInput = it },
                                        label = { Text("Scan / Verify Empty QR Serial") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ver_quick_qr_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (quickQrInput.isNotBlank()) {
                                                handleStaffQrScan(quickQrInput)
                                                quickQrInput = ""
                                            }
                                        },
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("ver_add_qr_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange)
                                    ) {
                                        Text("SCAN", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }

                    // Automatic Product-wise & Brand-wise Scanned Summary
                    item(key = "scanned_batch_summary") {
                        val productGroups = remember(scannedDrafts) {
                            scannedDrafts.groupBy { it.productName to it.brandName }
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) ObsidianElevated else ArcticWhite
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (scannedDrafts.isNotEmpty()) StatusAvailableGreen.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("ver_scanned_batch_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "SCANNED EMPTY CYLINDERS",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                                        )
                                        Text(
                                            text = "Vehicle: ${activeVehicle?.name ?: "—"} • Auto-counted from QR scans",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = RoyalElectricBlue.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "QTY: ${scannedDrafts.size}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RoyalElectricBlue,
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                                .testTag("ver_scanned_qty_badge")
                                        )
                                    }
                                }

                                if (scannedDrafts.isEmpty()) {
                                    Text(
                                        text = "No EMPTY cylinders scanned yet. Tap SCAN EMPTY CYLINDER QR above to build your return batch.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    // Product + Brand grouped breakdown
                                    productGroups.forEach { (key, list) ->
                                        val (prodName, brandName) = key
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDark) RoyalBlueDeep.copy(alpha = 0.35f) else PlatinumWhiteBg,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = prodName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "Brand: $brandName • Empty Available: ${list.first().vehicleEmptyAvailable}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = "${list.size} EMPTY",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = StatusAvailableGreen
                                                )
                                            }
                                        }
                                    }

                                    // Individual QR serial chips with remove button
                                    scannedDrafts.forEach { draft ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${draft.qrCodeId} • ${draft.productName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${draft.brandName} • ${draft.cylinderSize} • EMPTY",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scannedDrafts = scannedDrafts.filterNot { it.qrCodeId == draft.qrCodeId }
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove scanned QR",
                                                    tint = ErrorDarkRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = returnNotes,
                                        onValueChange = { returnNotes = it },
                                        label = { Text("Return Notes (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {
                                            val veh = activeVehicle ?: return@Button
                                            if (!isSubmitting) {
                                                isSubmitting = true
                                                scope.launch {
                                                    val res = if (onSubmitReturnWithKind != null) {
                                                        onSubmitReturnWithKind(veh.id, scannedDrafts, returnNotes, activeScanReturnKind)
                                                    } else {
                                                        onSubmitReturn(veh.id, scannedDrafts, returnNotes)
                                                    }
                                                    when (res) {
                                                        is OperationResult.Success -> {
                                                            scannedDrafts = emptyList()
                                                            returnNotes = ""
                                                            showScanCamera = false
                                                            feedbackBanner = true to res.message
                                                        }
                                                        is OperationResult.InsufficientStock -> {
                                                            feedbackBanner = false to res.message
                                                        }
                                                        is OperationResult.ValidationError -> {
                                                            feedbackBanner = false to res.message
                                                        }
                                                    }
                                                    isSubmitting = false
                                                }
                                            }
                                        },
                                        enabled = scannedDrafts.isNotEmpty() && !isSubmitting,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .testTag("ver_staff_submit_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusAvailableGreen)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isSubmitting) "SUBMITTING..."
                                            else "SUBMIT ${activeScanReturnKind.shortLabel} RETURN (${scannedDrafts.size})",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // CANONICAL STORE RECEIVING QUEUES: Pending Full, Pending Empty, Completed Receipts, Rejected Returns
                if (activeTab == VehicleEmptyReturnTab.PENDING_FULL ||
                    activeTab == VehicleEmptyReturnTab.PENDING_EMPTY ||
                    activeTab == VehicleEmptyReturnTab.COMPLETED_RECEIPTS ||
                    activeTab == VehicleEmptyReturnTab.REJECTED_RETURNS
                ) {
                    val tabSpec = when (activeTab) {
                        VehicleEmptyReturnTab.PENDING_FULL -> StoreReceivingTabSpec(
                            heading = "PENDING FULL RETURNS (${pendingFullBatches.size})",
                            batches = pendingFullBatches,
                            emptyTitle = "No Pending Full Cylinder Returns",
                            emptySubtitle = "Vehicle Full Returns awaiting Admin Store Receiving approval appear here."
                        )
                        VehicleEmptyReturnTab.PENDING_EMPTY -> StoreReceivingTabSpec(
                            heading = "PENDING EMPTY RETURNS (${pendingEmptyBatches.size})",
                            batches = pendingEmptyBatches,
                            emptyTitle = "No Pending Empty Cylinder Returns",
                            emptySubtitle = "All submitted Vehicle Empty Returns have been verified and received by Store."
                        )
                        VehicleEmptyReturnTab.COMPLETED_RECEIPTS -> StoreReceivingTabSpec(
                            heading = "COMPLETED STORE RECEIPTS (${completedReceiptBatches.size})",
                            batches = completedReceiptBatches,
                            emptyTitle = "No Completed Store Receipts Yet",
                            emptySubtitle = "Confirmed Full and Empty returns received into Main Store appear here."
                        )
                        else -> StoreReceivingTabSpec(
                            heading = "REJECTED RETURNS (${rejectedReturnBatches.size})",
                            batches = rejectedReturnBatches,
                            emptyTitle = "No Rejected Returns",
                            emptySubtitle = "Any incorrect or damaged cylinder returns rejected by Admin appear here."
                        )
                    }
                    val displayedBatches = tabSpec.batches

                    item(key = "store_receiving_section_header_${activeTab.name}") {
                        Text(
                            text = tabSpec.heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ElectricBlueBright else RoyalBlueDeep,
                            modifier = Modifier.testTag("ver_pending_section_title")
                        )
                    }

                    if (displayedBatches.isEmpty()) {
                        item(key = "no_batches_${activeTab.name}") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) ObsidianElevated else ArcticWhite,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = StatusAvailableGreen,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = tabSpec.emptyTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = tabSpec.emptySubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedBatches, key = { it.returnKey }) { batch ->
                            PendingReturnBatchCard(
                                batch = batch,
                                isDark = isDark,
                                onOpenDetails = { selectedBatchKeyForDetails = batch.returnKey }
                            )
                        }
                    }
                }

                // TAB 3: REPORTS & RETURN HISTORY (Vehicle-wise, Staff-wise, Complete Ledger)
                if (activeTab == VehicleEmptyReturnTab.REPORTS_HISTORY) {
                    val visibleBatches = if (isStaff) {
                        batches.filter { it.staffId == currentUserId }
                    } else {
                        batches
                    }
                    val staffReports = VehicleEmptyReturnCoordinator.buildStaffReports(visibleBatches)
                    val vehicleReports = VehicleEmptyReturnCoordinator.buildVehicleReports(visibleBatches)

                    if (!isStaff) {
                        item(key = "vehicle_reports_header") {
                            Text(
                                text = "VEHICLE-WISE EMPTY RETURN REPORT",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                            )
                        }
                        if (vehicleReports.isEmpty()) {
                            item {
                                Text(
                                    text = "No vehicle empty return records yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(vehicleReports, key = { "veh_${it.vehicleId}" }) { row ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDark) ObsidianElevated else ArcticWhite,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(row.vehicleName, fontWeight = FontWeight.ExtraBold)
                                            Text(
                                                text = "${row.totalBatches} Batch(es)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RoyalElectricBlue,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "Submitted: ${row.totalSubmittedQty}  •  Accepted: ${row.totalAcceptedQty}  •  Pending: ${row.totalPendingQty}  •  Rejected: ${row.totalRejectedQty}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (row.brandBreakdown.isNotBlank()) {
                                            Text(
                                                text = "Brands: ${row.brandBreakdown}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "staff_reports_header") {
                            Text(
                                text = "STAFF-WISE RETURN HISTORY",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                            )
                        }
                        items(staffReports, key = { "staff_${it.staffId}" }) { row ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) ObsidianElevated else ArcticWhite,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${row.staffName} (ID: ${row.staffId})", fontWeight = FontWeight.ExtraBold)
                                        Text(
                                            text = row.vehicleNames,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MetallicOrange,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Submitted: ${row.totalSubmittedQty}  •  Accepted: ${row.totalAcceptedQty}  •  Pending: ${row.totalPendingQty}  •  Rejected: ${row.totalRejectedQty}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    item(key = "history_list_header") {
                        Text(
                            text = if (isStaff) "MY EMPTY RETURN HISTORY (${visibleBatches.size})"
                            else "COMPLETE EMPTY RETURN LOG (${visibleBatches.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                        )
                    }
                    items(visibleBatches, key = { "hist_${it.returnKey}" }) { batch ->
                        PendingReturnBatchCard(
                            batch = batch,
                            isDark = isDark,
                            onOpenDetails = { selectedBatchKeyForDetails = batch.returnKey }
                        )
                    }
                }
            }
        }
    }

    // ADMIN-ONLY MANUAL EMPTY RETURN DIALOG
    if (showAdminManualDialog && isAdmin) {
        AdminManualVehicleEmptyReturnDialog(
            vehicles = vehicles,
            products = products.filter { it.isActive },
            onDismiss = { showAdminManualDialog = false },
            onSubmit = { vehId, prodId, brand, qty, notes ->
                scope.launch {
                    val res = onSubmitAdminManualReturn(vehId, prodId, brand, qty, notes)
                    when (res) {
                        is OperationResult.Success -> {
                            showAdminManualDialog = false
                            feedbackBanner = true to res.message
                        }
                        is OperationResult.InsufficientStock -> feedbackBanner = false to res.message
                        is OperationResult.ValidationError -> feedbackBanner = false to res.message
                    }
                }
            }
        )
    }
}

@Composable
private fun VehicleEmptyReturnLiveKpiStrip(
    vehicleEmptyStock: Int,
    emptyReturnPending: Int,
    storeEmptyStock: Int,
    todaysReturns: Int
) {
    val isDark = LocalIsDarkTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiveReturnMetricTile(
                title = "Vehicle Empty Stock",
                value = vehicleEmptyStock.toString(),
                accent = RoyalElectricBlue,
                isDark = isDark,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ver_kpi_vehicle_empty")
            )
            LiveReturnMetricTile(
                title = "Empty Return Pending",
                value = emptyReturnPending.toString(),
                accent = MetallicOrange,
                isDark = isDark,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ver_kpi_pending")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiveReturnMetricTile(
                title = "Store Empty Stock",
                value = storeEmptyStock.toString(),
                accent = StatusAvailableGreen,
                isDark = isDark,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ver_kpi_store_empty")
            )
            LiveReturnMetricTile(
                title = "Today's Returns",
                value = todaysReturns.toString(),
                accent = ElectricBlueBright,
                isDark = isDark,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ver_kpi_today_returns")
            )
        }
    }
}

@Composable
private fun LiveReturnMetricTile(
    title: String,
    value: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianElevated else ArcticWhite,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
        }
    }
}

@Composable
private fun PendingReturnBatchCard(
    batch: VehicleEmptyReturnBatchEntity,
    isDark: Boolean,
    onOpenDetails: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
    val statusColor = when (batch.parsedStatus) {
        VehicleEmptyReturnStatus.PENDING -> MetallicOrange
        VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED -> RoyalElectricBlue
        VehicleEmptyReturnStatus.CONFIRMED -> StatusAvailableGreen
        VehicleEmptyReturnStatus.REJECTED -> ErrorDarkRed
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
        border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .testTag("ver_batch_card_${batch.returnKey}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${batch.vehicleName} • ${batch.referenceNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                    Text(
                        text = "Staff: ${batch.staffName} (ID:${batch.staffId}) • ${timeFmt.format(Date(batch.submittedAtMs))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = batch.parsedStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Products: ${batch.productSummary}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Brands: ${batch.brandSummary}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total: ${batch.totalScannedQty}  •  Pending: ${batch.pendingQty}  •  Accepted: ${batch.acceptedQty}  •  Rejected: ${batch.rejectedQty}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                )
                TextButton(
                    onClick = onOpenDetails,
                    modifier = Modifier.testTag("ver_open_details_${batch.returnKey}")
                ) {
                    Text("Open Details", fontWeight = FontWeight.ExtraBold)
                }
            }
            if (batch.adminReceiverName.isNotBlank()) {
                Text(
                    text = "Store Receiver: ${batch.adminReceiverName} (AdminID:${batch.adminReceiverId ?: 0})",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusAvailableGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun VehicleEmptyReturnDetailsPane(
    modifier: Modifier,
    batch: VehicleEmptyReturnBatchEntity,
    items: List<VehicleEmptyReturnItemEntity>,
    isAdmin: Boolean,
    onVerifyByQr: suspend (String) -> Pair<Boolean, String>,
    onConfirmStoreReceive: suspend (
        acceptedItemIds: Set<Long>,
        rejectedIncorrectItemIds: Set<Long>,
        rejectedDamagedItemIds: Set<Long>,
        rejectionReason: String
    ) -> OperationResult,
    onClose: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val pendingItems = remember(items) {
        items.filter { it.parsedDecision == VehicleEmptyReturnItemDecision.PENDING }
    }
    var selectedIds by remember(items) {
        mutableStateOf(pendingItems.map { it.id }.toSet())
    }
    var showVerifyCamera by remember { mutableStateOf(false) }
    var verifyQrInput by remember { mutableStateOf("") }
    var rejectionReason by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.testTag("ver_admin_return_details"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "details_header") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${batch.vehicleName} → Main Store Empty Return",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Ref: ${batch.referenceNumber} • Staff: ${batch.staffName} (ID:${batch.staffId})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Products: ${batch.productSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Brands: ${batch.brandSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Submitted: ${batch.totalScannedQty} • Pending: ${batch.pendingQty} • Accepted: ${batch.acceptedQty} • Rejected: ${batch.rejectedQty}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalElectricBlue
                    )
                }
            }
        }

        feedback?.let { (ok, msg) ->
            item(key = "details_feedback") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (ok) StatusAvailableGreen.copy(alpha = 0.14f) else ErrorDarkRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, if (ok) StatusAvailableGreen else ErrorDarkRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (ok) StatusAvailableGreen else ErrorDarkRed,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Admin Store QR Verification Scanner
        if (isAdmin && pendingItems.isNotEmpty()) {
            item(key = "admin_verify_scanner") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                    border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SCAN & VERIFY RETURNED CYLINDERS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoyalElectricBlue
                        )
                        Button(
                            onClick = { showVerifyCamera = !showVerifyCamera },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ver_admin_verify_camera_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (showVerifyCamera) "Hide Verification Scanner" else "Scan Cylinder QR to Verify")
                        }
                        if (showVerifyCamera) {
                            LiveQrCameraScannerBox(
                                accentColor = RoyalElectricBlue,
                                isScanningActive = showVerifyCamera,
                                onQrCodeDetected = { code ->
                                    scope.launch {
                                        feedback = onVerifyByQr(code)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = verifyQrInput,
                                onValueChange = { verifyQrInput = it },
                                label = { Text("Enter / Scan QR to Verify") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ver_admin_verify_qr_input")
                            )
                            Button(
                                onClick = {
                                    if (verifyQrInput.isNotBlank()) {
                                        val code = verifyQrInput
                                        verifyQrInput = ""
                                        scope.launch { feedback = onVerifyByQr(code) }
                                    }
                                },
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("VERIFY", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Individual Cylinder Lines
        items(items, key = { it.id }) { item ->
            val isPending = item.parsedDecision == VehicleEmptyReturnItemDecision.PENDING
            val isChecked = item.id in selectedIds
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) ObsidianElevated else ArcticWhite,
                border = BorderStroke(
                    1.dp,
                    when {
                        item.parsedDecision == VehicleEmptyReturnItemDecision.ACCEPTED -> StatusAvailableGreen
                        item.parsedDecision != VehicleEmptyReturnItemDecision.PENDING -> ErrorDarkRed
                        item.verifiedByAdminQrScan -> RoyalElectricBlue
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isAdmin && isPending) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                            },
                            modifier = Modifier.testTag("ver_item_checkbox_${item.id}")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.qrCodeId} • ${item.productName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Brand: ${item.brandName} • ${item.cylinderSize} • EMPTY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.verifiedByAdminQrScan) {
                            Text(
                                text = "✓ QR Verified at Store",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusAvailableGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (item.rejectionReason.isNotBlank()) {
                            Text(
                                text = "Reason: ${item.rejectionReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ErrorDarkRed
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (item.parsedDecision) {
                            VehicleEmptyReturnItemDecision.ACCEPTED -> StatusAvailableGreen.copy(alpha = 0.14f)
                            VehicleEmptyReturnItemDecision.PENDING -> MetallicOrange.copy(alpha = 0.14f)
                            else -> ErrorDarkRed.copy(alpha = 0.14f)
                        }
                    ) {
                        Text(
                            text = item.parsedDecision.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (item.parsedDecision) {
                                VehicleEmptyReturnItemDecision.ACCEPTED -> StatusAvailableGreen
                                VehicleEmptyReturnItemDecision.PENDING -> MetallicOrange
                                else -> ErrorDarkRed
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Admin Store Confirmation Action Panel (Accept All / Accept Selected / Reject Incorrect / Reject Damaged)
        if (isAdmin && pendingItems.isNotEmpty()) {
            item(key = "admin_confirm_actions") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                    border = BorderStroke(1.5.dp, StatusAvailableGreen.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "STORE RECEIVE CONFIRMATION",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = StatusAvailableGreen
                        )

                        Button(
                            onClick = {
                                if (!isProcessing) {
                                    isProcessing = true
                                    scope.launch {
                                        val res = onConfirmStoreReceive(
                                            pendingItems.map { it.id }.toSet(),
                                            emptySet(),
                                            emptySet(),
                                            ""
                                        )
                                        feedback = when (res) {
                                            is OperationResult.Success -> true to res.message
                                            is OperationResult.InsufficientStock -> false to res.message
                                            is OperationResult.ValidationError -> false to res.message
                                        }
                                        isProcessing = false
                                    }
                                }
                            },
                            enabled = !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("ver_admin_accept_all_confirm"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAvailableGreen)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ACCEPT ALL & CONFIRM STORE RECEIVE (${pendingItems.size})",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (!isProcessing && selectedIds.isNotEmpty()) {
                                    isProcessing = true
                                    scope.launch {
                                        val res = onConfirmStoreReceive(
                                            selectedIds,
                                            emptySet(),
                                            emptySet(),
                                            ""
                                        )
                                        feedback = when (res) {
                                            is OperationResult.Success -> true to res.message
                                            is OperationResult.InsufficientStock -> false to res.message
                                            is OperationResult.ValidationError -> false to res.message
                                        }
                                        isProcessing = false
                                    }
                                }
                            },
                            enabled = selectedIds.isNotEmpty() && !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ver_admin_accept_selected"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "ACCEPT SELECTED (${selectedIds.size}) & UPDATE STORE STOCK",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedTextField(
                            value = rejectionReason,
                            onValueChange = { rejectionReason = it },
                            label = { Text("Rejection Reason (required to reject incorrect/damaged)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ver_admin_rejection_reason")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!isProcessing && selectedIds.isNotEmpty()) {
                                        isProcessing = true
                                        scope.launch {
                                            val res = onConfirmStoreReceive(
                                                emptySet(),
                                                selectedIds,
                                                emptySet(),
                                                rejectionReason
                                            )
                                            feedback = when (res) {
                                                is OperationResult.Success -> true to res.message
                                                is OperationResult.InsufficientStock -> false to res.message
                                                is OperationResult.ValidationError -> false to res.message
                                            }
                                            isProcessing = false
                                        }
                                    }
                                },
                                enabled = selectedIds.isNotEmpty() && !isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ver_admin_reject_incorrect"),
                                border = BorderStroke(1.dp, MetallicOrange)
                            ) {
                                Text(
                                    text = "Reject Incorrect",
                                    color = MetallicOrange,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!isProcessing && selectedIds.isNotEmpty()) {
                                        isProcessing = true
                                        scope.launch {
                                            val res = onConfirmStoreReceive(
                                                emptySet(),
                                                emptySet(),
                                                selectedIds,
                                                rejectionReason
                                            )
                                            feedback = when (res) {
                                                is OperationResult.Success -> true to res.message
                                                is OperationResult.InsufficientStock -> false to res.message
                                                is OperationResult.ValidationError -> false to res.message
                                            }
                                            isProcessing = false
                                        }
                                    }
                                },
                                enabled = selectedIds.isNotEmpty() && !isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ver_admin_reject_damaged"),
                                border = BorderStroke(1.dp, ErrorDarkRed)
                            ) {
                                Text(
                                    text = "Reject Damaged",
                                    color = ErrorDarkRed,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminManualVehicleEmptyReturnDialog(
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onSubmit: (vehicleId: Long, productId: Long, brand: String, qty: Int, notes: String) -> Unit
) {
    var selectedVehicleId by remember { mutableStateOf(vehicles.firstOrNull()?.id ?: 0L) }
    var selectedProductId by remember { mutableStateOf(products.firstOrNull()?.id ?: 0L) }
    var brandInput by remember { mutableStateOf("C&A GAS") }
    var qtyInput by remember { mutableStateOf("1") }
    var notesInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Admin Manual Empty Return", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vehicle:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    vehicles.take(3).forEach { v ->
                        FilterChip(
                            selected = selectedVehicleId == v.id,
                            onClick = { selectedVehicleId = v.id },
                            label = { Text(v.name, maxLines = 1) }
                        )
                    }
                }
                Text("Product:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    products.take(3).forEach { p ->
                        FilterChip(
                            selected = selectedProductId == p.id,
                            onClick = { selectedProductId = p.id },
                            label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                OutlinedTextField(
                    value = brandInput,
                    onValueChange = { brandInput = it },
                    label = { Text("Brand (C&A GAS / Arab Gas / Emirates Gas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter(Char::isDigit) },
                    label = { Text("Empty Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Audit Reason / Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyInput.toIntOrNull() ?: 0
                    if (selectedVehicleId > 0 && selectedProductId > 0 && qty > 0) {
                        onSubmit(selectedVehicleId, selectedProductId, brandInput, qty, notesInput)
                    }
                }
            ) {
                Text("Save Manual Return")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
