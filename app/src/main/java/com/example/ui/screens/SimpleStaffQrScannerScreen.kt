package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import com.example.data.local.ProductEntity
import com.example.data.local.StaffQrBatchDraftItem
import com.example.data.local.StaffQrBatchEntryEntity
import com.example.data.local.StaffQrBatchGrouper
import com.example.data.local.StaffQrBatchSyncStatus
import com.example.data.local.StaffQrOperationType
import com.example.data.local.StaffQrScannedProductInfo
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.LpgReturnCompany
import com.example.data.model.UserRole
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MidnightNavyBrand
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * C&A GAS – Simple Staff Smart QR Scanner & Batch Entry Screen (v9.3.0).
 *
 * One scanner. One smart batch system. One reusable transaction form.
 * - Opens camera immediately for continuous QR scanning.
 * - Auto-fills Staff Name, Staff ID, Date, Time, Scanned Product, Category, Vehicle, and Available Stock.
 * - Groups repeated product scans automatically and calculates live totals.
 * - Supports quantity +/-/edit/remove, review summary, and one-click SAVE BATCH ENTRY.
 * - Displays only Admin-authorized operations; hides Admin Settings & Admin PIN completely.
 */
@Composable
fun SimpleStaffQrScannerScreen(
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    allVehicles: List<VehicleEntity>,
    businessDate: String,
    authorizedOperations: List<StaffQrOperationType>,
    recentBatches: List<StaffQrBatchEntryEntity>,
    onResolveQrCode: suspend (rawQr: String) -> Pair<StaffQrScannedProductInfo?, String?>,
    onSaveBatchEntry: (
        operationType: StaffQrOperationType,
        items: List<StaffQrBatchDraftItem>,
        targetVehicleId: Long?,
        customerName: String,
        customerPhone: String,
        lpgReturnCompany: String,
        notes: String,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onSyncPendingBatches: () -> Unit = {},
    onBack: () -> Unit,
    availableProductsForQuickSelect: List<ProductEntity> = emptyList()
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val nowTimeText = remember(businessDate) {
        SimpleDateFormat("hh:mm a", Locale.US).format(Date())
    }

    var selectedOperation by remember(authorizedOperations) {
        mutableStateOf(authorizedOperations.firstOrNull())
    }
    var cameraActive by remember { mutableStateOf(true) }
    var lastScannedProduct by remember { mutableStateOf<StaffQrScannedProductInfo?>(null) }
    var scannedQtyDraft by remember { mutableStateOf("1") }
    var scanStatusMessage by remember { mutableStateOf<String?>(null) }
    var scanIsError by remember { mutableStateOf(false) }

    var batchItems by remember { mutableStateOf<List<StaffQrBatchDraftItem>>(emptyList()) }
    var editingItem by remember { mutableStateOf<StaffQrBatchDraftItem?>(null) }
    var editingQtyText by remember { mutableStateOf("") }

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var selectedLpgCompany by remember { mutableStateOf(LpgReturnCompany.ARAB_GAS.displayName) }
    var selectedTargetVehicleId by remember(allVehicles, assignedVehicle) {
        mutableStateOf(allVehicles.firstOrNull { it.id != assignedVehicle?.id }?.id)
    }
    var notes by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var saveFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val isAdminActor = staffUser.role == UserRole.ADMIN
    val isStaffQrOnly = staffUser.role == UserRole.STAFF
    val totalProducts = StaffQrBatchGrouper.totalProducts(batchItems)
    val totalQuantity = StaffQrBatchGrouper.totalQuantity(batchItems)
    val pendingCount = remember(recentBatches) {
        recentBatches.count { it.parsedSyncStatus == StaffQrBatchSyncStatus.PENDING }
    }
    val failedCount = remember(recentBatches) {
        recentBatches.count { it.parsedSyncStatus == StaffQrBatchSyncStatus.FAILED }
    }

    fun handleQrDetected(rawCode: String, autoAddSingleScan: Boolean = true) {
        scope.launch {
            val (info, err) = onResolveQrCode(rawCode)
            if (info != null) {
                lastScannedProduct = info
                scannedQtyDraft = "1"
                scanIsError = false
                if (autoAddSingleScan) {
                    batchItems = StaffQrBatchGrouper.addOrGroupScan(batchItems, info, addQuantity = 1)
                    val updatedQty = batchItems.firstOrNull { it.productId == info.productId }?.quantity ?: 1
                    scanStatusMessage = "Scanned ${info.productName} • Batch qty: $updatedQty"
                } else {
                    scanStatusMessage = "Identified ${info.productName} • Ready to add"
                }
            } else {
                scanIsError = true
                scanStatusMessage = err ?: "Unrecognized product QR code."
            }
        }
    }

    Scaffold(
        containerColor = PlatinumWhiteBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = MidnightNavyBrand,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("staff_qr_scanner_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Staff Home",
                                tint = PureWhite
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "SMART QR SCANNER",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = PureWhite
                            )
                            Text(
                                text = "${staffUser.displayName} (ID:${staffUser.id}) • ${assignedVehicle?.name ?: "No Vehicle"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBAE6FD),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ElectricBlueBright.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "$businessDate • $nowTimeText",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (authorizedOperations.isNotEmpty()) {
                Surface(
                    color = PureWhite,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, IceBlueBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Products: $totalProducts  •  Total Qty: $totalQuantity",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = DeepNavyText,
                                modifier = Modifier.testTag("staff_batch_totals_text")
                            )
                            selectedOperation?.let { op ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = RoyalBluePrimary.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = op.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RoyalBluePrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val op = selectedOperation ?: return@Button
                                isSaving = true
                                saveFeedback = null
                                onSaveBatchEntry(
                                    op,
                                    batchItems,
                                    if (op.requiresTargetVehicle) selectedTargetVehicleId else null,
                                    customerName,
                                    customerPhone,
                                    if (op.requiresLpgCompany) selectedLpgCompany else "",
                                    notes
                                ) { ok, msg ->
                                    isSaving = false
                                    saveFeedback = ok to msg
                                    if (ok) {
                                        batchItems = emptyList()
                                        lastScannedProduct = null
                                        customerName = ""
                                        customerPhone = ""
                                        notes = ""
                                    }
                                }
                            },
                            enabled = !isSaving && batchItems.isNotEmpty() && selectedOperation != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MetallicOrange,
                                disabledContainerColor = Color(0xFFCBD5E1)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("staff_save_batch_entry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isSaving) "SAVING BATCH..." else "SAVE BATCH ENTRY",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = PureWhite
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (authorizedOperations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
                    .testTag("staff_qr_disabled_notice"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, IceBlueBorder),
                    shadowElevation = 3.dp
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = RoyalBluePrimary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "QR Scanner Disabled by Admin",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = DeepNavyText
                        )
                        Text(
                            text = "Contact your Admin to authorize Smart QR operations for your account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeepNavyText.copy(alpha = 0.72f)
                        )
                        OutlinedButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                            Text("Back to Home", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("staff_qr_scanner_list"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Camera Scanner Viewport (opens immediately, continuous multi-product scanning)
            item(key = "qr_camera_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, IceBlueBorder),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = "Live QR Scanner",
                                    tint = RoyalBluePrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Continuous Product QR Scanner",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DeepNavyText
                                    )
                                    Text(
                                        text = "Scan product QRs one after another — repeated products group automatically",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeepNavyText.copy(alpha = 0.68f)
                                    )
                                }
                            }
                            FilterChip(
                                selected = cameraActive,
                                onClick = { cameraActive = !cameraActive },
                                label = {
                                    Text(
                                        text = if (cameraActive) "LIVE" else "PAUSED",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandGreenPrimary.copy(alpha = 0.16f),
                                    selectedLabelColor = BrandGreenPrimary
                                ),
                                modifier = Modifier.testTag("staff_qr_camera_toggle")
                            )
                        }

                        LiveQrCameraScannerBox(
                            accentColor = ElectricBlueBright,
                            isScanningActive = cameraActive,
                            onQrCodeDetected = { raw -> handleQrDetected(raw, autoAddSingleScan = true) }
                        )

                        scanStatusMessage?.let { msg ->
                            val bg = if (scanIsError) BrandRedSecondary.copy(alpha = 0.10f) else BrandGreenPrimary.copy(alpha = 0.12f)
                            val fg = if (scanIsError) BrandRedSecondary else BrandGreenPrimary
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("staff_qr_scan_feedback"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (scanIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }

                        // Last Scanned Product quick quantity booster card
                        lastScannedProduct?.let { scanned ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = IceBlueTint,
                                border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_last_scanned_product_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = scanned.productName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = DeepNavyText
                                            )
                                            Text(
                                                text = "${scanned.categoryName} • Vehicle: ${scanned.vehicleFullStock} Full / ${scanned.vehicleEmptyStock} Empty • Store: ${scanned.storeFullStock} Full",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RoyalBluePrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (isAdminActor) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = scannedQtyDraft,
                                                onValueChange = { raw ->
                                                    scannedQtyDraft = raw.filter { it.isDigit() }.take(4)
                                                },
                                                label = { Text("Add Qty (Admin)") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("staff_scanned_qty_input")
                                            )
                                            Button(
                                                onClick = {
                                                    val addQty = scannedQtyDraft.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                                    batchItems = StaffQrBatchGrouper.addOrGroupScan(
                                                        batchItems,
                                                        scanned,
                                                        addQuantity = addQty
                                                    )
                                                    scanIsError = false
                                                    scanStatusMessage = "Added +$addQty ${scanned.productName} to batch"
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .height(52.dp)
                                                    .testTag("staff_add_scanned_to_batch_button")
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Add to Batch", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = IceBlueTint,
                                            border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("staff_qr_only_guard_badge")
                                        ) {
                                            Text(
                                                text = "Staff QR Scan Only • Scan each cylinder QR to count automatically (manual quantity typing locked).",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MidnightNavyBrand,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Authorized Operation Selector (Only Admin-Authorized Operations)
            item(key = "qr_operation_selector") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, IceBlueBorder),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "SELECT AUTHORIZED OPERATION",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightNavyBrand
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            authorizedOperations.forEach { op ->
                                val isSelected = selectedOperation == op
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedOperation = op },
                                    label = {
                                        Text(
                                            text = op.label,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalBluePrimary,
                                        selectedLabelColor = PureWhite
                                    ),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("staff_qr_op_chip_${op.name}")
                                )
                            }
                        }

                        // Conditional fields ONLY when required by selected operation
                        val activeOp = selectedOperation
                        AnimatedVisibility(visible = activeOp?.requiresCustomer == true) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customerName,
                                    onValueChange = { customerName = it.take(120) },
                                    label = { Text("Customer Name *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("staff_qr_customer_name_input")
                                )
                                OutlinedTextField(
                                    value = customerPhone,
                                    onValueChange = { customerPhone = it.take(24) },
                                    label = { Text("Customer Phone (Optional)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("staff_qr_customer_phone_input")
                                )
                            }
                        }

                        AnimatedVisibility(visible = activeOp?.requiresLpgCompany == true) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Returned Empty LPG Company",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavyText
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LpgReturnCompany.entries.forEach { company ->
                                        val selected = selectedLpgCompany == company.displayName
                                        FilterChip(
                                            selected = selected,
                                            onClick = { selectedLpgCompany = company.displayName },
                                            label = { Text(company.displayName, fontWeight = FontWeight.Bold) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MetallicOrange,
                                                selectedLabelColor = PureWhite
                                            ),
                                            modifier = Modifier.testTag("staff_qr_lpg_company_${company.name}")
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = activeOp?.requiresTargetVehicle == true) {
                            val otherVehicles = allVehicles.filter { it.id != assignedVehicle?.id }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Target Vehicle",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavyText
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    otherVehicles.forEach { v ->
                                        val selected = selectedTargetVehicleId == v.id
                                        FilterChip(
                                            selected = selected,
                                            onClick = { selectedTargetVehicleId = v.id },
                                            label = { Text(v.name, fontWeight = FontWeight.Bold) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = RoyalBluePrimary,
                                                selectedLabelColor = PureWhite
                                            ),
                                            modifier = Modifier.testTag("staff_qr_target_vehicle_${v.id}")
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(180) },
                            label = { Text("Notes (Optional)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_qr_notes_input")
                        )
                    }
                }
            }

            // Save feedback banner
            saveFeedback?.let { (ok, message) ->
                item(key = "qr_save_feedback") {
                    val accent = if (ok) BrandGreenPrimary else BrandRedSecondary
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_qr_save_feedback")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = DeepNavyText
                            )
                        }
                    }
                }
            }

            // 3. Smart Batch Entry Summary List (grouped products with +/-/edit/remove)
            item(key = "qr_batch_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SMART BATCH SUMMARY ($totalProducts Products • $totalQuantity Qty)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightNavyBrand
                    )
                    if (batchItems.isNotEmpty()) {
                        TextButton(
                            onClick = { batchItems = emptyList() },
                            modifier = Modifier.testTag("staff_batch_clear_all")
                        ) {
                            Text("Clear", color = BrandRedSecondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (batchItems.isEmpty()) {
                item(key = "qr_batch_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, IceBlueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = RoyalBluePrimary.copy(alpha = 0.6f),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Scan product QRs to build your batch",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DeepNavyText
                            )
                            Text(
                                text = "Repeated scans automatically group (e.g., Oxygen – 10, Argon – 5, CO2 20 KG – 4).",
                                style = MaterialTheme.typography.bodySmall,
                                color = DeepNavyText.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            } else {
                items(batchItems, key = { it.productId }) { item ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.22f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_batch_item_${item.productId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (isAdminActor) {
                                            Modifier.clickable {
                                                editingItem = item
                                                editingQtyText = item.quantity.toString()
                                            }
                                        } else Modifier
                                    )
                            ) {
                                Text(
                                    text = "${item.productName} – ${item.quantity}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DeepNavyText
                                )
                                Text(
                                    text = "${item.categoryName} • Stock: ${item.availableVehicleFull}F / ${item.availableVehicleEmpty}E",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepNavyText.copy(alpha = 0.65f)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isAdminActor) {
                                    IconButton(
                                        onClick = {
                                            batchItems = StaffQrBatchGrouper.updateQuantity(
                                                batchItems,
                                                item.productId,
                                                item.quantity - 1
                                            )
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("staff_batch_dec_${item.productId}")
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = RoyalBluePrimary)
                                    }
                                    Surface(
                                        onClick = {
                                            editingItem = item
                                            editingQtyText = item.quantity.toString()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = IceBlueTint,
                                        border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.35f)),
                                        modifier = Modifier.testTag("staff_batch_edit_qty_${item.productId}")
                                    ) {
                                        Text(
                                            text = item.quantity.toString(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MidnightNavyBrand,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            batchItems = StaffQrBatchGrouper.updateQuantity(
                                                batchItems,
                                                item.productId,
                                                item.quantity + 1
                                            )
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("staff_batch_inc_${item.productId}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = RoyalBluePrimary)
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = IceBlueTint,
                                        border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.35f)),
                                        modifier = Modifier.testTag("staff_batch_readonly_qty_${item.productId}")
                                    ) {
                                        Text(
                                            text = "QR ×${item.quantity}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MidnightNavyBrand,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        batchItems = StaffQrBatchGrouper.removeProduct(batchItems, item.productId)
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("staff_batch_remove_${item.productId}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove product", tint = BrandRedSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // 4. Recent Batches & Offline Sync Queue Status (Pending / Synced / Failed)
            if (recentBatches.isNotEmpty()) {
                item(key = "qr_recent_batches_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "RECENT QR BATCHES & SYNC STATUS",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MidnightNavyBrand
                            )
                            Text(
                                text = "Pending: $pendingCount • Failed: $failedCount • Total: ${recentBatches.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepNavyText.copy(alpha = 0.65f)
                            )
                        }
                        if (pendingCount > 0 || failedCount > 0) {
                            OutlinedButton(
                                onClick = onSyncPendingBatches,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("staff_qr_sync_now_button")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sync Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                items(recentBatches.take(15), key = { it.batchKey }) { batch ->
                    StaffQrBatchRecordCard(batch = batch)
                }
            }
        }
    }

    // Quantity Edit Dialog
    editingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Edit Quantity — ${item.productName}", fontWeight = FontWeight.ExtraBold) },
            text = {
                OutlinedTextField(
                    value = editingQtyText,
                    onValueChange = { editingQtyText = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text("Quantity") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_batch_edit_dialog_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = editingQtyText.toIntOrNull() ?: item.quantity
                        batchItems = StaffQrBatchGrouper.updateQuantity(batchItems, item.productId, parsed)
                        editingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                    modifier = Modifier.testTag("staff_batch_edit_dialog_save")
                ) {
                    Text("Update", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Reusable Batch History Card displaying operation, items, totals, discrepancies, and
 * Pending / Synced / Failed cloud sync status badge.
 */
@Composable
fun StaffQrBatchRecordCard(
    batch: StaffQrBatchEntryEntity,
    modifier: Modifier = Modifier
) {
    val syncStatus = batch.parsedSyncStatus
    val (badgeColor, badgeIcon) = when (syncStatus) {
        StaffQrBatchSyncStatus.SYNCED -> BrandGreenPrimary to Icons.Default.CloudDone
        StaffQrBatchSyncStatus.PENDING -> MetallicOrange to Icons.Default.CloudSync
        StaffQrBatchSyncStatus.FAILED -> BrandRedSecondary to Icons.Default.CloudOff
    }
    val timeText = remember(batch.timestampMs) {
        SimpleDateFormat("dd MMM • hh:mm a", Locale.US).format(Date(batch.timestampMs))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PureWhite,
        border = BorderStroke(
            width = if (batch.hasDiscrepancy) 1.5.dp else 1.dp,
            color = if (batch.hasDiscrepancy) MetallicOrange else IceBlueBorder
        ),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("qr_batch_card_${batch.batchKey}")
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
                Column(Modifier.weight(1f)) {
                    Text(
                        text = batch.parsedOperationType?.label ?: batch.operationType,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = DeepNavyText
                    )
                    Text(
                        text = "${batch.staffName} (ID:${batch.staffId}) • ${batch.vehicleName} • $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepNavyText.copy(alpha = 0.68f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("qr_batch_sync_badge_${syncStatus.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(badgeIcon, contentDescription = syncStatus.label, tint = badgeColor, modifier = Modifier.size(14.dp))
                        Text(
                            text = syncStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = badgeColor
                        )
                    }
                }
            }

            Text(
                text = batch.itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MidnightNavyBrand
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Products: ${batch.totalProducts}  •  Total Qty: ${batch.totalQuantity}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = RoyalBluePrimary
                )
                if (batch.customerName.isNotBlank()) {
                    Text(
                        text = "Customer: ${batch.customerName}" +
                            if (batch.lpgReturnCompany.isNotBlank()) " (${batch.lpgReturnCompany})" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepNavyText.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (batch.hasDiscrepancy && batch.discrepancySummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MetallicOrange.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Discrepancy: ${batch.discrepancySummary}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MetallicOrange,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (syncStatus == StaffQrBatchSyncStatus.FAILED && batch.syncError.isNotBlank()) {
                Text(
                    text = "Sync Error: ${batch.syncError}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandRedSecondary
                )
            }
        }
    }
}

/**
 * Admin & Owner (Strictly Read-Only) Batch History & Stock Discrepancy Review Screen.
 * - Owner can view QR Transactions, Batch History, Staff Activity, and Discrepancies with ZERO write controls.
 * - Admin can also trigger cloud sync retry for Pending/Failed batches.
 */
@Composable
fun StaffQrBatchHistoryScreen(
    viewerRole: UserRole,
    batches: List<StaffQrBatchEntryEntity>,
    onSyncPendingBatches: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isReadOnly = viewerRole.isReadOnlyRole
    var onlyDiscrepancies by remember { mutableStateOf(false) }

    val filtered = remember(batches, onlyDiscrepancies) {
        if (onlyDiscrepancies) batches.filter { it.hasDiscrepancy } else batches
    }
    val pendingOrFailedCount = remember(batches) {
        batches.count { it.parsedSyncStatus != StaffQrBatchSyncStatus.SYNCED }
    }

    Scaffold(
        containerColor = PlatinumWhiteBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(color = MidnightNavyBrand, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("qr_batch_history_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                        }
                        Column {
                            Text(
                                text = "STAFF QR BATCH HISTORY",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = PureWhite
                            )
                            Text(
                                text = if (isReadOnly) "Owner Executive View • Strictly Read-Only" else "Admin Control • Entries, Sync & Discrepancies",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBAE6FD)
                            )
                        }
                    }
                    if (!isReadOnly && pendingOrFailedCount > 0) {
                        Button(
                            onClick = onSyncPendingBatches,
                            colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("admin_qr_batch_sync_button")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync ($pendingOrFailedCount)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("qr_batch_history_list"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "batch_history_filters") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !onlyDiscrepancies,
                        onClick = { onlyDiscrepancies = false },
                        label = { Text("All Batches (${batches.size})", fontWeight = FontWeight.Bold) }
                    )
                    FilterChip(
                        selected = onlyDiscrepancies,
                        onClick = { onlyDiscrepancies = true },
                        label = {
                            Text(
                                "Discrepancies (${batches.count { it.hasDiscrepancy }})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(key = "batch_history_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, IceBlueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, tint = RoyalBluePrimary, modifier = Modifier.size(36.dp))
                            Text("No QR batch records found", fontWeight = FontWeight.Bold, color = DeepNavyText)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.batchKey }) { batch ->
                    StaffQrBatchRecordCard(batch = batch)
                }
            }
        }
    }
}
