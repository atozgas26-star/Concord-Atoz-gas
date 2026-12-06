package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.VehicleEntity
import com.example.data.local.VehicleQrScannedCylinder
import com.example.data.local.VehicleQrTransferEntity
import com.example.data.local.VehicleTransferBatchAggregator
import com.example.data.local.VehicleTransferEntryMode
import com.example.data.local.VehicleTransferProductLine
import com.example.data.local.VehicleTransferScanLeg
import com.example.data.local.VehicleTransferSyncStatus
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.data.model.VehicleOverview
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MidnightNavyBrand
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.StatusAvailableGreen
import com.example.ui.theme.StatusOutRed
import kotlinx.coroutines.launch

/**
 * Dedicated C&A GAS Vehicle-to-Vehicle Smart QR Cylinder Transfer Screen (v9.4.0).
 *
 * Role-based experience:
 * - Owner (`OWNER_VIEW`): Strictly view-only monitoring of Vehicle Stock & Transfer History.
 * - Staff (`STAFF`): QR Scanning ONLY (camera scanner + batch summary + accidental scan removal + Save Transfer).
 * - Admin (`ADMIN`): Smart QR Scan + Manual Asymmetric Entry + Optional Negative-Stock Override + Audited Corrections.
 */
@Composable
fun VehicleStockTransferScreen(
    role: UserRole,
    canStaffScanQr: Boolean,
    defaultFromVehicleId: Long?,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    vehicleOverviews: List<VehicleOverview>,
    transfers: List<VehicleQrTransferEntity>,
    onResolveQr: suspend (
        rawQr: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        activeLeg: VehicleTransferScanLeg,
        existingScans: List<VehicleQrScannedCylinder>
    ) -> Pair<VehicleQrScannedCylinder?, String?>,
    onCommitTransfer: suspend (
        fromVehicleId: Long,
        toVehicleId: Long,
        lines: List<VehicleTransferProductLine>,
        entryMode: VehicleTransferEntryMode,
        scannedQrCount: Int,
        notes: String,
        allowAdminNegativeOverride: Boolean,
        overrideReason: String
    ) -> OperationResult,
    onRecordAdminCorrection: suspend (
        originalRef: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        lines: List<VehicleTransferProductLine>,
        reason: String,
        allowNegativeOverride: Boolean
    ) -> OperationResult,
    onSyncPendingTransfers: suspend () -> String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val isOwnerReadOnly = role.isReadOnlyRole || role == UserRole.GUEST
    val isAdmin = role == UserRole.ADMIN
    val canWriteQr = isAdmin || (canStaffScanQr && !isOwnerReadOnly)

    val activeVehicles = remember(vehicles) { vehicles.filter { it.isActive } }
    var fromVehicleId by remember(activeVehicles, defaultFromVehicleId) {
        mutableStateOf(
            defaultFromVehicleId?.takeIf { id -> activeVehicles.any { it.id == id } }
                ?: activeVehicles.firstOrNull()?.id
        )
    }
    var toVehicleId by remember(activeVehicles, fromVehicleId) {
        mutableStateOf(
            activeVehicles.firstOrNull { it.id != fromVehicleId }?.id
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var independentLegMode by remember { mutableStateOf(false) }
    var activeLeg by remember { mutableStateOf(VehicleTransferScanLeg.LINKED_FULL_SEND) }

    val scannedCylinders = remember { mutableStateListOf<VehicleQrScannedCylinder>() }
    var lastScanned by remember { mutableStateOf<VehicleQrScannedCylinder?>(null) }
    var scanFeedback by remember { mutableStateOf<String?>(null) }
    var isScanError by remember { mutableStateOf(false) }
    var transferNotes by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }

    // Admin-only Manual Entry & Override state
    val manualLines = remember { mutableStateListOf<VehicleTransferProductLine>() }
    var selectedManualProduct by remember(products) { mutableStateOf(products.firstOrNull { it.isActive }) }
    var showManualProductMenu by remember { mutableStateOf(false) }
    var manualFromFullInput by remember { mutableStateOf("0") }
    var manualFromEmptyInput by remember { mutableStateOf("0") }
    var manualToFullInput by remember { mutableStateOf("0") }
    var manualToEmptyInput by remember { mutableStateOf("0") }
    var adminNegativeOverride by remember { mutableStateOf(false) }
    var adminOverrideReason by remember { mutableStateOf("") }

    // Admin-only Audited Correction dialog state
    var correctionTarget by remember { mutableStateOf<VehicleQrTransferEntity?>(null) }
    var correctionReason by remember { mutableStateOf("") }
    var correctionProduct by remember(products) { mutableStateOf(products.firstOrNull { it.isActive }) }
    var showCorrectionProductMenu by remember { mutableStateOf(false) }
    var corrFromFull by remember { mutableStateOf("0") }
    var corrFromEmpty by remember { mutableStateOf("0") }
    var corrToFull by remember { mutableStateOf("0") }
    var corrToEmpty by remember { mutableStateOf("0") }

    val aggregatedQrLines = remember(scannedCylinders.toList()) {
        VehicleTransferBatchAggregator.aggregateScans(scannedCylinders.toList())
    }
    val fromVehicleName = activeVehicles.firstOrNull { it.id == fromVehicleId }?.name ?: "From Vehicle"
    val toVehicleName = activeVehicles.firstOrNull { it.id == toVehicleId }?.name ?: "To Vehicle"
    val pendingSyncCount = remember(transfers) {
        transfers.count { it.parsedSyncStatus != VehicleTransferSyncStatus.SYNCED }
    }

    LaunchedEffect(independentLegMode) {
        activeLeg = if (independentLegMode) {
            VehicleTransferScanLeg.FROM_FULL_SENT_ONLY
        } else {
            VehicleTransferScanLeg.LINKED_FULL_SEND
        }
    }

    fun handleQrDetected(rawQr: String) {
        val fId = fromVehicleId
        val tId = toVehicleId
        if (fId == null || tId == null || fId == tId) {
            isScanError = true
            scanFeedback = "Select two different vehicles before scanning."
            return
        }
        scope.launch {
            val (resolved, err) = onResolveQr(rawQr, fId, tId, activeLeg, scannedCylinders.toList())
            if (resolved != null) {
                scannedCylinders.add(resolved)
                lastScanned = resolved
                isScanError = false
                scanFeedback = "Added ${resolved.productName} (${resolved.stockType.label}) • ${resolved.normalizedQrId}"
            } else {
                isScanError = true
                scanFeedback = err ?: "Invalid QR code."
            }
        }
    }

    val isQrTab = selectedTab == 0
    val isManualTab = isAdmin && selectedTab == 1
    val isHistoryTab = (isAdmin && selectedTab == 2) || (!isAdmin && selectedTab == 1)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = PlatinumWhiteBg,
        topBar = {
            Column {
                VehicleTransferTopHeader(
                    role = role,
                    pendingSyncCount = pendingSyncCount,
                    isSyncing = isSyncing,
                    onBack = onBack,
                    onSyncNow = if (!isOwnerReadOnly) {
                        {
                            if (!isSyncing) {
                                isSyncing = true
                                scope.launch {
                                    val msg = onSyncPendingTransfers()
                                    isScanError = msg.contains("fail", ignoreCase = true)
                                    scanFeedback = msg
                                    isSyncing = false
                                }
                            }
                        }
                    } else null
                )
                if (!isOwnerReadOnly && canWriteQr) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = PureWhite,
                        contentColor = RoyalBluePrimary
                    ) {
                        Tab(
                            selected = isQrTab,
                            onClick = { selectedTab = 0 },
                            text = { Text("Smart QR Scan", fontWeight = FontWeight.Bold) },
                            icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("vtf_tab_qr")
                        )
                        if (isAdmin) {
                            Tab(
                                selected = isManualTab,
                                onClick = { selectedTab = 1 },
                                text = { Text("Admin Manual", fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("vtf_tab_manual")
                            )
                        }
                        Tab(
                            selected = isHistoryTab,
                            onClick = { selectedTab = if (isAdmin) 2 else 1 },
                            text = { Text("History (${transfers.size})", fontWeight = FontWeight.Bold) },
                            icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("vtf_tab_history")
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (!isOwnerReadOnly && canWriteQr && (isQrTab || isManualTab)) {
                val activeLines = if (isManualTab) manualLines.toList() else aggregatedQrLines
                val canSave = !isSaving && activeLines.isNotEmpty() && fromVehicleId != null && toVehicleId != null && fromVehicleId != toVehicleId
                Surface(
                    color = PureWhite,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, IceBlueBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                val fId = fromVehicleId ?: return@Button
                                val tId = toVehicleId ?: return@Button
                                isSaving = true
                                scope.launch {
                                    val result = onCommitTransfer(
                                        fId,
                                        tId,
                                        activeLines,
                                        if (isManualTab) VehicleTransferEntryMode.MANUAL else VehicleTransferEntryMode.QR_SCAN,
                                        if (isManualTab) 0 else scannedCylinders.size,
                                        transferNotes,
                                        isAdmin && adminNegativeOverride,
                                        if (isAdmin && adminNegativeOverride) adminOverrideReason else ""
                                    )
                                    when (result) {
                                        is OperationResult.Success -> {
                                            isScanError = false
                                            scanFeedback = result.message
                                            scannedCylinders.clear()
                                            manualLines.clear()
                                            lastScanned = null
                                            transferNotes = ""
                                            adminNegativeOverride = false
                                            adminOverrideReason = ""
                                        }
                                        is OperationResult.InsufficientStock -> {
                                            isScanError = true
                                            scanFeedback = result.message
                                        }
                                        is OperationResult.ValidationError -> {
                                            isScanError = true
                                            scanFeedback = result.message
                                        }
                                    }
                                    isSaving = false
                                }
                            },
                            enabled = canSave,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalBluePrimary,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("vtf_save_transfer_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSaving) "SAVING TRANSFER..." else "SAVE TRANSFER",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PlatinumWhiteBg),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isOwnerReadOnly) {
                item {
                    OwnerReadOnlyMonitorSection(
                        vehicleOverviews = vehicleOverviews,
                        transfers = transfers
                    )
                }
            } else if (!canWriteQr) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vtf_staff_restricted_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, IceBlueBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MetallicOrange, modifier = Modifier.size(36.dp))
                            Text(
                                text = "Vehicle Stock Transfer Not Authorized",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MidnightNavyBrand
                            )
                            Text(
                                text = "Ask Admin to enable both Smart QR Scanner and Vehicle Transfer permissions for your account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkSlateSecondary
                            )
                        }
                    }
                }
            } else if (isQrTab) {
                item {
                    VehiclePairSelectorCard(
                        vehicles = activeVehicles,
                        fromVehicleId = fromVehicleId,
                        toVehicleId = toVehicleId,
                        onSelectFrom = { newFrom ->
                            fromVehicleId = newFrom
                            if (toVehicleId == newFrom) {
                                toVehicleId = activeVehicles.firstOrNull { it.id != newFrom }?.id
                            }
                            scannedCylinders.clear()
                            lastScanned = null
                        },
                        onSelectTo = { newTo ->
                            toVehicleId = newTo
                            if (fromVehicleId == newTo) {
                                fromVehicleId = activeVehicles.firstOrNull { it.id != newTo }?.id
                            }
                            scannedCylinders.clear()
                            lastScanned = null
                        },
                        onSwapVehicles = {
                            val oldFrom = fromVehicleId
                            fromVehicleId = toVehicleId
                            toVehicleId = oldFrom
                            scannedCylinders.clear()
                            lastScanned = null
                        }
                    )
                }

                item {
                    ScanLegSelectorCard(
                        activeLeg = activeLeg,
                        independentMode = independentLegMode,
                        fromVehicleName = fromVehicleName,
                        toVehicleName = toVehicleName,
                        onToggleIndependentMode = { independentLegMode = it },
                        onSelectLeg = { activeLeg = it }
                    )
                }

                item {
                    // Large central Smart QR Camera Scanner (reuse real CameraX + ML Kit scanner)
                    LiveQrCameraScannerBox(
                        accentColor = RoyalBluePrimary,
                        isScanningActive = !isSaving,
                        onQrCodeDetected = { qr -> handleQrDetected(qr) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .testTag("vtf_camera_scanner")
                    )
                }

                item {
                    LastScannedCylinderCard(
                        lastScan = lastScanned,
                        feedbackMessage = scanFeedback,
                        isErrorFeedback = isScanError,
                        fromVehicleName = fromVehicleName,
                        toVehicleName = toVehicleName
                    )
                }

                item {
                    TransferBatchSummaryCard(
                        fromVehicleName = fromVehicleName,
                        toVehicleName = toVehicleName,
                        lines = aggregatedQrLines,
                        scans = scannedCylinders.toList(),
                        onRemoveScan = { scanKey ->
                            val updated = VehicleTransferBatchAggregator.removeScan(scannedCylinders.toList(), scanKey)
                            scannedCylinders.clear()
                            scannedCylinders.addAll(updated)
                            scanFeedback = "Removed accidental scan from batch."
                            isScanError = false
                        }
                    )
                }

                item {
                    OutlinedTextField(
                        value = transferNotes,
                        onValueChange = { transferNotes = it.take(200) },
                        label = { Text("Transfer Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vtf_notes_input")
                    )
                }
            } else if (isManualTab) {
                // ADMIN-ONLY Manual Entry Tab (never rendered for Staff or Owner)
                item {
                    VehiclePairSelectorCard(
                        vehicles = activeVehicles,
                        fromVehicleId = fromVehicleId,
                        toVehicleId = toVehicleId,
                        onSelectFrom = { fromVehicleId = it },
                        onSelectTo = { toVehicleId = it },
                        onSwapVehicles = {
                            val oldFrom = fromVehicleId
                            fromVehicleId = toVehicleId
                            toVehicleId = oldFrom
                        }
                    )
                }

                item {
                    LastScannedCylinderCard(
                        lastScan = null,
                        feedbackMessage = scanFeedback,
                        isErrorFeedback = isScanError,
                        fromVehicleName = fromVehicleName,
                        toVehicleName = toVehicleName
                    )
                }

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vtf_admin_manual_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, IceBlueBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Admin Independent Manual Entry",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MidnightNavyBrand
                            )
                            Text(
                                text = "Record exact real-world Full & Empty counts independently for each vehicle (e.g., $fromVehicleName sends 20F & receives 18E; $toVehicleName receives 18F & sends 18E).",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkSlateSecondary
                            )

                            Box {
                                OutlinedButton(
                                    onClick = { showManualProductMenu = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vtf_manual_product_picker")
                                ) {
                                    Text(selectedManualProduct?.name ?: "Select Gas Product")
                                }
                                DropdownMenu(
                                    expanded = showManualProductMenu,
                                    onDismissRequest = { showManualProductMenu = false }
                                ) {
                                    products.filter { it.isActive }.forEach { prod ->
                                        DropdownMenuItem(
                                            text = { Text(prod.name) },
                                            onClick = {
                                                selectedManualProduct = prod
                                                showManualProductMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = manualFromFullInput,
                                    onValueChange = { manualFromFullInput = it.filter(Char::isDigit).take(4) },
                                    label = { Text("$fromVehicleName Full Out") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vtf_manual_from_full")
                                )
                                OutlinedTextField(
                                    value = manualFromEmptyInput,
                                    onValueChange = { manualFromEmptyInput = it.filter(Char::isDigit).take(4) },
                                    label = { Text("$fromVehicleName Empty In") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vtf_manual_from_empty")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = manualToFullInput,
                                    onValueChange = { manualToFullInput = it.filter(Char::isDigit).take(4) },
                                    label = { Text("$toVehicleName Full In") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vtf_manual_to_full")
                                )
                                OutlinedTextField(
                                    value = manualToEmptyInput,
                                    onValueChange = { manualToEmptyInput = it.filter(Char::isDigit).take(4) },
                                    label = { Text("$toVehicleName Empty Out") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vtf_manual_to_empty")
                                )
                            }

                            Button(
                                onClick = {
                                    val prod = selectedManualProduct ?: return@Button
                                    val ff = manualFromFullInput.toIntOrNull() ?: 0
                                    val fe = manualFromEmptyInput.toIntOrNull() ?: 0
                                    val tf = manualToFullInput.toIntOrNull() ?: 0
                                    val te = manualToEmptyInput.toIntOrNull() ?: 0
                                    if (ff + fe + tf + te <= 0) {
                                        isScanError = true
                                        scanFeedback = "Enter at least one quantity greater than 0."
                                        return@Button
                                    }
                                    manualLines.removeAll { it.productId == prod.id }
                                    manualLines.add(
                                        VehicleTransferProductLine(
                                            productId = prod.id,
                                            productName = prod.name,
                                            categoryName = prod.category.displayName,
                                            productCategory = prod.category,
                                            cylinderSize = prod.cylinderSizeKg,
                                            companyBrand = "C&A GAS",
                                            fromFullSent = ff,
                                            fromEmptyReceived = fe,
                                            toFullReceived = tf,
                                            toEmptySent = te
                                        )
                                    )
                                    manualFromFullInput = "0"
                                    manualFromEmptyInput = "0"
                                    manualToFullInput = "0"
                                    manualToEmptyInput = "0"
                                    isScanError = false
                                    scanFeedback = "Added ${prod.name} to manual transfer."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vtf_manual_add_line_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Product Line")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Admin Negative-Stock Override",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusOutRed
                                    )
                                    Text(
                                        text = "Logged as high-priority security audit event",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DarkSlateSecondary
                                    )
                                }
                                Switch(
                                    checked = adminNegativeOverride,
                                    onCheckedChange = { adminNegativeOverride = it },
                                    modifier = Modifier.testTag("vtf_admin_override_switch")
                                )
                            }

                            if (adminNegativeOverride) {
                                OutlinedTextField(
                                    value = adminOverrideReason,
                                    onValueChange = { adminOverrideReason = it.take(200) },
                                    label = { Text("Mandatory Override Reason *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vtf_admin_override_reason")
                                )
                            }
                        }
                    }
                }

                if (manualLines.isNotEmpty()) {
                    item {
                        TransferBatchSummaryCard(
                            fromVehicleName = fromVehicleName,
                            toVehicleName = toVehicleName,
                            lines = manualLines.toList(),
                            scans = emptyList(),
                            onRemoveScan = null
                        )
                    }
                    items(manualLines, key = { it.productId }) { line ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PureWhite,
                            border = BorderStroke(1.dp, IceBlueBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${line.productName} (-${line.fromFullSent}F/+${line.fromEmptyReceived}E | +${line.toFullReceived}F/-${line.toEmptySent}E)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepNavyText,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { manualLines.remove(line) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove line", tint = StatusOutRed)
                                }
                            }
                        }
                    }
                }
            } else {
                // TRANSFER HISTORY TAB
                if (transfers.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, IceBlueBorder)
                        ) {
                            Text(
                                text = "No Vehicle Stock Transfers saved yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DarkSlateSecondary,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(transfers, key = { it.transferKey }) { rec ->
                        VehicleTransferHistoryItemCard(
                            record = rec,
                            canAdminCorrect = isAdmin,
                            onRequestCorrection = if (isAdmin) {
                                {
                                    correctionTarget = rec
                                    correctionReason = ""
                                    corrFromFull = "0"
                                    corrFromEmpty = "0"
                                    corrToFull = "0"
                                    corrToEmpty = "0"
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }

    // Admin Audited Correction Dialog (never deletes historical transfer)
    val targetForCorrection = correctionTarget
    if (isAdmin && targetForCorrection != null) {
        AlertDialog(
            onDismissRequest = { correctionTarget = null },
            title = { Text("Audited Correction (${targetForCorrection.referenceNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Original record stays preserved in audit history. Enter adjustment counts between ${targetForCorrection.fromVehicleName} and ${targetForCorrection.toVehicleName}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlateSecondary
                    )
                    Box {
                        OutlinedButton(
                            onClick = { showCorrectionProductMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(correctionProduct?.name ?: "Select Product")
                        }
                        DropdownMenu(
                            expanded = showCorrectionProductMenu,
                            onDismissRequest = { showCorrectionProductMenu = false }
                        ) {
                            products.filter { it.isActive }.forEach { prod ->
                                DropdownMenuItem(
                                    text = { Text(prod.name) },
                                    onClick = {
                                        correctionProduct = prod
                                        showCorrectionProductMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = corrFromFull,
                            onValueChange = { corrFromFull = it.filter(Char::isDigit).take(4) },
                            label = { Text("From -F") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = corrFromEmpty,
                            onValueChange = { corrFromEmpty = it.filter(Char::isDigit).take(4) },
                            label = { Text("From +E") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = corrToFull,
                            onValueChange = { corrToFull = it.filter(Char::isDigit).take(4) },
                            label = { Text("To +F") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = corrToEmpty,
                            onValueChange = { corrToEmpty = it.filter(Char::isDigit).take(4) },
                            label = { Text("To -E") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = correctionReason,
                        onValueChange = { correctionReason = it.take(200) },
                        label = { Text("Audit Correction Reason *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val prod = correctionProduct ?: return@Button
                        val line = VehicleTransferProductLine(
                            productId = prod.id,
                            productName = prod.name,
                            categoryName = prod.category.displayName,
                            productCategory = prod.category,
                            cylinderSize = prod.cylinderSizeKg,
                            companyBrand = "C&A GAS",
                            fromFullSent = corrFromFull.toIntOrNull() ?: 0,
                            fromEmptyReceived = corrFromEmpty.toIntOrNull() ?: 0,
                            toFullReceived = corrToFull.toIntOrNull() ?: 0,
                            toEmptySent = corrToEmpty.toIntOrNull() ?: 0
                        )
                        scope.launch {
                            val res = onRecordAdminCorrection(
                                targetForCorrection.referenceNumber,
                                targetForCorrection.fromVehicleId,
                                targetForCorrection.toVehicleId,
                                listOf(line),
                                correctionReason,
                                false
                            )
                            when (res) {
                                is OperationResult.Success -> {
                                    isScanError = false
                                    scanFeedback = res.message
                                    correctionTarget = null
                                }
                                is OperationResult.InsufficientStock -> {
                                    isScanError = true
                                    scanFeedback = res.message
                                }
                                is OperationResult.ValidationError -> {
                                    isScanError = true
                                    scanFeedback = res.message
                                }
                            }
                        }
                    }
                ) {
                    Text("Save Correction")
                }
            },
            dismissButton = {
                TextButton(onClick = { correctionTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
