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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SivanCylinderSize
import com.example.data.local.SivanDistributionRecordEntity
import com.example.data.local.SivanItemOutcome
import com.example.data.local.SivanPurchaseBatchEntity
import com.example.data.local.SivanPurchaseBrand
import com.example.data.local.SivanPurchaseItemEntity
import com.example.data.local.SivanPurchaseStatus
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.OperationResult
import com.example.data.model.StaffFeaturePermission
import com.example.data.repository.SivanPurchaseCoordinator
import com.example.data.repository.SivanPurchaseQrScanValidation
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SivanReceivingDecision(val label: String) {
    ACCEPT("Accept"),
    MISSING("Missing"),
    REJECT("Reject")
}

@Composable
fun SivanPurchaseQrScreen(
    currentUser: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    allUsers: List<UserAccountEntity>,
    allVehicles: List<VehicleEntity>,
    batches: List<SivanPurchaseBatchEntity>,
    items: List<SivanPurchaseItemEntity>,
    distributions: List<SivanDistributionRecordEntity>,
    staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
    initialTab: Int = 0,
    onValidateQr: suspend (
        rawQr: String,
        brand: SivanPurchaseBrand?,
        size: SivanCylinderSize?,
        alreadyScanned: Set<String>
    ) -> SivanPurchaseQrScanValidation,
    onSubmitPurchaseBatch: suspend (
        brand: SivanPurchaseBrand,
        size: SivanCylinderSize,
        qrIds: List<String>,
        vehicleId: Long?,
        vehicleName: String,
        duplicateAttempts: Int,
        notes: String
    ) -> OperationResult,
    onConfirmStoreReceiving: suspend (
        batchKey: String,
        confirmedQrIds: List<String>,
        missingQrIds: List<String>,
        rejectedQrIds: List<String>,
        notes: String
    ) -> OperationResult,
    onAdminVerifyBatch: suspend (batchKey: String, notes: String) -> OperationResult,
    onDistributeToStaff: suspend (
        batchKey: String,
        targetVehicleId: Long,
        qrIds: List<String>,
        notes: String
    ) -> OperationResult,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()

    val canScan = SivanPurchaseCoordinator.canScanPurchase(currentUser.role, staffPermissions)
    val canReceive = SivanPurchaseCoordinator.canConfirmStoreReceiving(currentUser.role, staffPermissions)
    val isAdmin = SivanPurchaseCoordinator.canAdminVerifyOrDistribute(currentUser.role)

    var activeTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    var selectedBrandName by rememberSaveable { mutableStateOf("") }
    var selectedSizeName by rememberSaveable { mutableStateOf("") }
    val selectedBrand = SivanPurchaseBrand.fromRaw(selectedBrandName)
    val selectedSize = SivanCylinderSize.fromRaw(selectedSizeName)

    var qrInput by rememberSaveable { mutableStateOf("") }
    var notesInput by rememberSaveable { mutableStateOf("") }
    var showCamera by rememberSaveable { mutableStateOf(false) }
    var scannedQrs by remember { mutableStateOf<List<String>>(emptyList()) }
    var totalAttempts by rememberSaveable { mutableIntStateOf(0) }
    var duplicateCount by rememberSaveable { mutableIntStateOf(0) }
    var invalidCount by rememberSaveable { mutableIntStateOf(0) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val receivingDecisions = remember { mutableStateMapOf<String, SivanReceivingDecision>() }
    var receivingNotes by rememberSaveable { mutableStateOf("") }

    val distributionTargets = remember(allUsers, allVehicles) {
        SivanPurchaseCoordinator.resolveDistributionTargets(allUsers, allVehicles)
    }
    var selectedDistBatchKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTargetVehicleId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedDistQrs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var distNotes by rememberSaveable { mutableStateOf("") }

    val pendingBatches = remember(batches) {
        batches.filter { it.parsedStatus == SivanPurchaseStatus.PENDING_STORE_RECEIVING }
    }
    val itemsByBatch = remember(items) { items.groupBy { it.batchKey } }
    val distributionsByBatch = remember(distributions) { distributions.groupBy { it.batchKey } }
    val distributableBatches = remember(batches, itemsByBatch) {
        batches.filter { b ->
            b.parsedStatus != SivanPurchaseStatus.PENDING_STORE_RECEIVING &&
                itemsByBatch[b.batchKey].orEmpty().any { it.parsedOutcome == SivanItemOutcome.CONFIRMED_MAIN_STORE }
        }
    }

    val timeFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    fun scanSingleQr(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || isBusy) return
        scope.launch {
            isBusy = true
            try {
                totalAttempts++
                val res = onValidateQr(trimmed, selectedBrand, selectedSize, scannedQrs.toSet())
                if (res.accepted) {
                    scannedQrs = scannedQrs + res.qrCodeId
                    feedbackMessage = res.message
                    feedbackIsError = false
                    qrInput = ""
                } else {
                    if (res.isDuplicate) duplicateCount++ else invalidCount++
                    feedbackMessage = res.message
                    feedbackIsError = true
                }
            } finally {
                isBusy = false
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = if (isDark) ObsidianMidnight else CaGasLightBg,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(CaGasDeepBlue, CaGasPrimaryBlue, CaGasElectricCyan)))
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sivan_purchase_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ArcticWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SIVAN PURCHASE QR SCAN",
                            color = ArcticWhite,
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Cooking Gas Refill • Arab Gas & Emirates Gas • 2-Phase Store Receiving",
                            color = ArcticWhite.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ArcticWhite.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "Pending ${pendingBatches.size}",
                            color = ArcticWhite,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("QR Scan") },
                    leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sivan_tab_scan")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Store Receiving (${pendingBatches.size})") },
                    leadingIcon = { Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sivan_tab_receiving")
                )
                if (isAdmin) {
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        label = { Text("6-Staff Distribution") },
                        leadingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("sivan_tab_distribute")
                    )
                }
                FilterChip(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    label = { Text("History (${batches.size})") },
                    leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sivan_tab_history")
                )
            }

            feedbackMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (feedbackIsError) CaGasError.copy(alpha = 0.14f) else CaGasSuccess.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, if (feedbackIsError) CaGasError else CaGasSuccess),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("sivan_scan_feedback_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (feedbackIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (feedbackIsError) CaGasError else CaGasSuccess
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().testTag("sivan_scan_lazy_column")
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) ObsidianSurface else ArcticWhite,
                                border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "1. SELECT COOKING GAS BRAND (REQUIRED — ONLY 2 BRANDS)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CaGasPrimaryBlue
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SivanPurchaseCoordinator.ALLOWED_BRANDS.forEach { brand ->
                                            val isSelected = selectedBrand == brand
                                            val tag = if (brand == SivanPurchaseBrand.ARAB_GAS) "sivan_brand_arab_gas" else "sivan_brand_emirates_gas"
                                            Button(
                                                onClick = {
                                                    selectedBrandName = brand.name
                                                    feedbackMessage = "Selected brand: ${brand.displayName}"
                                                    feedbackIsError = false
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isSelected) CaGasPrimaryBlue else if (isDark) ObsidianElevated else CaGasLightBg,
                                                    contentColor = if (isSelected) ArcticWhite else MaterialTheme.colorScheme.onSurface
                                                ),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                                    .testTag(tag)
                                            ) {
                                                Text(brand.displayName, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }

                                    Text(
                                        text = "2. SELECT LPG CYLINDER SIZE (REQUIRED)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CaGasPrimaryBlue
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SivanPurchaseCoordinator.ALLOWED_SIZES.forEach { size ->
                                            val isSelected = selectedSize == size
                                            val tag = when (size) {
                                                SivanCylinderSize.KG_11 -> "sivan_size_11kg"
                                                SivanCylinderSize.KG_22 -> "sivan_size_22kg"
                                                SivanCylinderSize.KG_44 -> "sivan_size_44kg"
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    selectedSizeName = size.name
                                                    feedbackMessage = "Selected LPG size: ${size.label}"
                                                    feedbackIsError = false
                                                },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = if (isSelected) CaGasPrimaryBlue.copy(alpha = 0.16f) else Color.Transparent,
                                                    contentColor = if (isSelected) CaGasPrimaryBlue else MaterialTheme.colorScheme.onSurface
                                                ),
                                                border = BorderStroke(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) CaGasPrimaryBlue else MaterialTheme.colorScheme.outline
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag(tag)
                                            ) {
                                                Text(size.label, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) ObsidianSurface else ArcticWhite,
                                border = BorderStroke(1.dp, CaGasElectricCyan.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().testTag("sivan_scan_counters_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    SivanCounterChip("Scanned", totalAttempts, CaGasPrimaryBlue)
                                    SivanCounterChip("Accepted", scannedQrs.size, CaGasSuccess)
                                    SivanCounterChip("Duplicate", duplicateCount, CaGasWarning)
                                    SivanCounterChip("Pending", scannedQrs.size, CaGasElectricCyan)
                                }
                            }
                        }

                        if (canScan) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDark) ObsidianSurface else ArcticWhite,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "3. SCAN INDIVIDUAL OR MULTIPLE CYLINDER QR CODES",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = CaGasPrimaryBlue,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedButton(
                                                onClick = { showCamera = !showCamera },
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("sivan_toggle_camera_button")
                                            ) {
                                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.size(6.dp))
                                                Text(if (showCamera) "Hide Camera" else "Camera Scan")
                                            }
                                        }

                                        if (showCamera) {
                                            LiveQrCameraScannerBox(
                                                accentColor = CaGasPrimaryBlue,
                                                isScanningActive = !isBusy,
                                                onQrCodeDetected = { detected -> scanSingleQr(detected) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = qrInput,
                                                onValueChange = { qrInput = it },
                                                label = { Text("Cylinder QR Serial (e.g. CAGAS-0001)") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("sivan_qr_input")
                                            )
                                            Button(
                                                onClick = { scanSingleQr(qrInput) },
                                                enabled = !isBusy && qrInput.isNotBlank(),
                                                colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                                modifier = Modifier
                                                    .heightIn(min = 52.dp)
                                                    .testTag("sivan_qr_add_button")
                                            ) {
                                                Text("ADD QR", fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        OutlinedTextField(
                                            value = notesInput,
                                            onValueChange = { notesInput = it },
                                            label = { Text("Vehicle / Refill Plant Notes (optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("sivan_notes_input")
                                        )

                                        if (scannedQrs.isNotEmpty()) {
                                            HorizontalDivider()
                                            Text(
                                                text = "Scanned Queue (${scannedQrs.size} — Pending Store Receiving until confirmed)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            scannedQrs.forEach { qr ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 2.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "• $qr (${selectedBrand?.displayName.orEmpty()} ${selectedSize?.label.orEmpty()})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = { scannedQrs = scannedQrs.filterNot { it == qr } },
                                                        modifier = Modifier.size(40.dp).testTag("sivan_remove_qr_$qr")
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = "Remove $qr", tint = CaGasError)
                                                    }
                                                }
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                val b = selectedBrand
                                                val s = selectedSize
                                                if (b == null || s == null) {
                                                    feedbackMessage = "Select Arab Gas or Emirates Gas and LPG size before submitting."
                                                    feedbackIsError = true
                                                    return@Button
                                                }
                                                scope.launch {
                                                    isBusy = true
                                                    try {
                                                        when (
                                                            val res = onSubmitPurchaseBatch(
                                                                b,
                                                                s,
                                                                scannedQrs,
                                                                assignedVehicle?.id,
                                                                assignedVehicle?.name ?: "SIVAN",
                                                                duplicateCount,
                                                                notesInput
                                                            )
                                                        ) {
                                                            is OperationResult.Success -> {
                                                                scannedQrs = emptyList()
                                                                notesInput = ""
                                                                totalAttempts = 0
                                                                duplicateCount = 0
                                                                invalidCount = 0
                                                                feedbackMessage = res.message
                                                                feedbackIsError = false
                                                            }
                                                            is OperationResult.ValidationError -> {
                                                                feedbackMessage = res.message
                                                                feedbackIsError = true
                                                            }
                                                            is OperationResult.InsufficientStock -> {
                                                                feedbackMessage = res.message
                                                                feedbackIsError = true
                                                            }
                                                        }
                                                    } finally {
                                                        isBusy = false
                                                    }
                                                }
                                            },
                                            enabled = !isBusy && scannedQrs.isNotEmpty() && selectedBrand != null && selectedSize != null,
                                            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("sivan_submit_pending_button")
                                        ) {
                                            Text(
                                                text = "SUBMIT FOR STORE RECEIVING (${scannedQrs.size})",
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().testTag("sivan_receiving_lazy_column")
                    ) {
                        if (batches.isEmpty()) {
                            item {
                                Text(
                                    text = "No SIVAN Purchase batches recorded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(batches, key = { it.batchKey }) { batch ->
                                val batchItems = itemsByBatch[batch.batchKey].orEmpty()
                                val isPending = batch.parsedStatus == SivanPurchaseStatus.PENDING_STORE_RECEIVING
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDark) ObsidianSurface else ArcticWhite,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPending) CaGasWarning else CaGasSuccess.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("sivan_rcv_batch_${batch.batchKey}")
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${batch.purchaseReference} • ${batch.brandName} ${batch.cylinderSize}",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = "Driver: ${batch.sivanStaffName} (${batch.vehicleName}) • ${timeFmt.format(Date(batch.timestampMs))}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isPending) CaGasWarning.copy(alpha = 0.16f) else CaGasSuccess.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = batch.parsedStatus.label,
                                                    color = if (isPending) CaGasWarning else CaGasSuccess,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        if (isPending && canReceive) {
                                            Text(
                                                text = "Tap any QR to cycle Accept / Missing / Reject before confirming Main Store Stock:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CaGasPrimaryBlue
                                            )
                                            batchItems.forEach { item ->
                                                val mapKey = "${batch.batchKey}|${item.qrCodeId}"
                                                val decision = receivingDecisions[mapKey] ?: SivanReceivingDecision.ACCEPT
                                                val color = when (decision) {
                                                    SivanReceivingDecision.ACCEPT -> CaGasSuccess
                                                    SivanReceivingDecision.MISSING -> CaGasWarning
                                                    SivanReceivingDecision.REJECT -> CaGasError
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        receivingDecisions[mapKey] = when (decision) {
                                                            SivanReceivingDecision.ACCEPT -> SivanReceivingDecision.MISSING
                                                            SivanReceivingDecision.MISSING -> SivanReceivingDecision.REJECT
                                                            SivanReceivingDecision.REJECT -> SivanReceivingDecision.ACCEPT
                                                        }
                                                    },
                                                    border = BorderStroke(1.dp, color),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("sivan_rcv_item_${item.qrCodeId}")
                                                ) {
                                                    Text(
                                                        text = "${item.qrCodeId}  →  ${decision.label}",
                                                        color = color,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = receivingNotes,
                                                onValueChange = { receivingNotes = it },
                                                label = { Text("Receiving / Missing / Rejection Notes") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )

                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        isBusy = true
                                                        try {
                                                            val accepted = mutableListOf<String>()
                                                            val missing = mutableListOf<String>()
                                                            val rejected = mutableListOf<String>()
                                                            batchItems.forEach { item ->
                                                                when (receivingDecisions["${batch.batchKey}|${item.qrCodeId}"] ?: SivanReceivingDecision.ACCEPT) {
                                                                    SivanReceivingDecision.ACCEPT -> accepted.add(item.qrCodeId)
                                                                    SivanReceivingDecision.MISSING -> missing.add(item.qrCodeId)
                                                                    SivanReceivingDecision.REJECT -> rejected.add(item.qrCodeId)
                                                                }
                                                            }
                                                            when (
                                                                val res = onConfirmStoreReceiving(
                                                                    batch.batchKey,
                                                                    accepted,
                                                                    missing,
                                                                    rejected,
                                                                    receivingNotes
                                                                )
                                                            ) {
                                                                is OperationResult.Success -> {
                                                                    feedbackMessage = res.message
                                                                    feedbackIsError = false
                                                                    receivingNotes = ""
                                                                }
                                                                is OperationResult.ValidationError -> {
                                                                    feedbackMessage = res.message
                                                                    feedbackIsError = true
                                                                }
                                                                is OperationResult.InsufficientStock -> {
                                                                    feedbackMessage = res.message
                                                                    feedbackIsError = true
                                                                }
                                                            }
                                                        } finally {
                                                            isBusy = false
                                                        }
                                                    }
                                                },
                                                enabled = !isBusy,
                                                colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("sivan_confirm_receiving_${batch.batchKey}")
                                            ) {
                                                Text("CONFIRM STORE RECEIVING -> MAIN STORE STOCK", fontWeight = FontWeight.ExtraBold)
                                            }
                                        } else {
                                            Text(
                                                text = "Accepted: ${batch.acceptedCount} • Missing: ${batch.missingCount} • Rejected: ${batch.rejectedCount} • Distributed: ${batch.distributedCount}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (batch.receivedByUserName.isNotBlank()) {
                                                Text(
                                                    text = "Received by: ${batch.receivedByUserName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CaGasSuccess
                                                )
                                            }
                                            if (isAdmin && batch.parsedStatus != SivanPurchaseStatus.ADMIN_VERIFIED && !isPending) {
                                                OutlinedButton(
                                                    onClick = {
                                                        scope.launch {
                                                            isBusy = true
                                                            try {
                                                                val res = onAdminVerifyBatch(batch.batchKey, receivingNotes)
                                                                feedbackMessage = when (res) {
                                                                    is OperationResult.Success -> res.message
                                                                    is OperationResult.ValidationError -> res.message
                                                                    is OperationResult.InsufficientStock -> res.message
                                                                }
                                                                feedbackIsError = res !is OperationResult.Success
                                                            } finally {
                                                                isBusy = false
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("sivan_admin_verify_${batch.batchKey}")
                                                ) {
                                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.size(6.dp))
                                                    Text("ADMIN VERIFY BATCH", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val activeBatch = distributableBatches.firstOrNull { it.batchKey == selectedDistBatchKey }
                        ?: distributableBatches.firstOrNull()
                    val availableItems = activeBatch?.let { b ->
                        itemsByBatch[b.batchKey].orEmpty().filter { it.parsedOutcome == SivanItemOutcome.CONFIRMED_MAIN_STORE }
                    }.orEmpty()

                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().testTag("sivan_distribute_lazy_column")
                    ) {
                        if (distributableBatches.isEmpty()) {
                            item {
                                Text(
                                    text = "Confirm physical Store Receiving first so Main Store cylinders are ready for distribution to the 6 Staff members.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            item {
                                Text(
                                    text = "1. SELECT CONFIRMED MAIN STORE BATCH",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaGasPrimaryBlue
                                )
                            }
                            items(distributableBatches, key = { it.batchKey }) { b ->
                                val isSelected = activeBatch?.batchKey == b.batchKey
                                val availCount = itemsByBatch[b.batchKey].orEmpty()
                                    .count { it.parsedOutcome == SivanItemOutcome.CONFIRMED_MAIN_STORE }
                                OutlinedButton(
                                    onClick = {
                                        selectedDistBatchKey = b.batchKey
                                        selectedDistQrs = emptySet()
                                    },
                                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) CaGasPrimaryBlue else MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sivan_dist_batch_${b.batchKey}")
                                ) {
                                    Text("${b.purchaseReference} • ${b.brandName} ${b.cylinderSize} • Ready: $availCount")
                                }
                            }

                            item {
                                Text(
                                    text = "2. SELECT TARGET STAFF MEMBER (${distributionTargets.size} STAFF)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaGasPrimaryBlue
                                )
                            }
                            items(distributionTargets, key = { it.second.id }) { (staff, vehicle) ->
                                val isSelected = (selectedTargetVehicleId ?: distributionTargets.firstOrNull()?.second?.id) == vehicle.id
                                OutlinedButton(
                                    onClick = { selectedTargetVehicleId = vehicle.id },
                                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) CaGasPrimaryBlue else MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sivan_dist_staff_${vehicle.id}")
                                ) {
                                    Text("${staff?.displayName ?: vehicle.name} (${vehicle.name})", fontWeight = FontWeight.Bold)
                                }
                            }

                            if (activeBatch != null && availableItems.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "3. SELECT CONFIRMED MAIN STORE QR(S) TO DISTRIBUTE",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CaGasPrimaryBlue
                                    )
                                }
                                items(availableItems, key = { it.qrCodeId }) { item ->
                                    val checked = item.qrCodeId in selectedDistQrs
                                    OutlinedButton(
                                        onClick = {
                                            selectedDistQrs = if (checked) selectedDistQrs - item.qrCodeId else selectedDistQrs + item.qrCodeId
                                        },
                                        border = BorderStroke(if (checked) 2.dp else 1.dp, if (checked) CaGasSuccess else MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sivan_dist_qr_${item.qrCodeId}")
                                    ) {
                                        Text("${if (checked) "[✓] " else "[ ] "}${item.qrCodeId} • ${item.brandName} ${item.cylinderSize}")
                                    }
                                }

                                item {
                                    OutlinedTextField(
                                        value = distNotes,
                                        onValueChange = { distNotes = it },
                                        label = { Text("Distribution Notes (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Button(
                                        onClick = {
                                            val targetVehId = selectedTargetVehicleId
                                                ?: distributionTargets.firstOrNull()?.second?.id
                                            val qrsToSend = selectedDistQrs.toList()
                                                .ifEmpty { availableItems.take(1).map { it.qrCodeId } }
                                            if (targetVehId == null || qrsToSend.isEmpty()) return@Button
                                            scope.launch {
                                                isBusy = true
                                                try {
                                                    when (
                                                        val res = onDistributeToStaff(
                                                            activeBatch.batchKey,
                                                            targetVehId,
                                                            qrsToSend,
                                                            distNotes
                                                        )
                                                    ) {
                                                        is OperationResult.Success -> {
                                                            selectedDistQrs = emptySet()
                                                            distNotes = ""
                                                            feedbackMessage = res.message
                                                            feedbackIsError = false
                                                        }
                                                        is OperationResult.ValidationError -> {
                                                            feedbackMessage = res.message
                                                            feedbackIsError = true
                                                        }
                                                        is OperationResult.InsufficientStock -> {
                                                            feedbackMessage = res.message
                                                            feedbackIsError = true
                                                        }
                                                    }
                                                } finally {
                                                    isBusy = false
                                                }
                                            }
                                        },
                                        enabled = !isBusy && availableItems.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("sivan_distribute_confirm_button")
                                    ) {
                                        Text("DISTRIBUTE FROM MAIN STORE TO STAFF", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize().testTag("sivan_history_lazy_column")
                    ) {
                        items(batches, key = { it.batchKey }) { b ->
                            val batchDists = distributionsByBatch[b.batchKey].orEmpty()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) ObsidianSurface else ArcticWhite,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("sivan_history_batch_${b.batchKey}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${b.purchaseReference} • ${b.brandName} • ${b.cylinderSize}",
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "SIVAN Staff: ${b.sivanStaffName} (${b.vehicleName}) • ${timeFmt.format(Date(b.timestampMs))}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = "Status: ${b.parsedStatus.label} • Scanned: ${b.scannedCount} • Accepted: ${b.acceptedCount} • Missing: ${b.missingCount} • Rejected: ${b.rejectedCount} • Distributed: ${b.distributedCount}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "QR Serials: ${b.qrSerialsCsv}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CaGasPrimaryBlue
                                    )
                                    if (b.adminVerifiedByName.isNotBlank()) {
                                        Text(
                                            text = "Admin Verified by ${b.adminVerifiedByName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    batchDists.forEach { d ->
                                        Text(
                                            text = "→ Distributed x${d.quantity} to ${d.targetStaffName} (${d.targetVehicleName}) • QRs: ${d.qrSerialsCsv}",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.testTag("sivan_history_dist_${d.distributionKey}")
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
}

@Composable
private fun SivanCounterChip(label: String, count: Int, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            fontWeight = FontWeight.Black,
            fontSize = 18.sp,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
