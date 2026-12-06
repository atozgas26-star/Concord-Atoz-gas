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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AdminStoreOpBatchEntity
import com.example.data.local.AdminStoreOpLineItem
import com.example.data.local.AdminStoreOpSyncStatus
import com.example.data.local.AdminStoreOpType
import com.example.data.local.ProductEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.OperationResult
import com.example.data.model.StoreStockRow
import com.example.data.model.UserRole
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dedicated **Admin Store Operations** Screen (v9.5.0 Section 4).
 *
 * Supports all 14 Store Operations with QR/Barcode live scanning + Admin manual batch builder,
 * automatic Full / Empty / Exchange Balance calculations, ONE final `SAVE ENTRY` button,
 * and complete Store Stock History with offline sync status.
 *
 * Owner accounts automatically open in strictly View-Only History mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminStoreOperationsScreen(
    viewerRole: UserRole,
    selectedDate: String,
    products: List<ProductEntity>,
    storeRows: List<StoreStockRow>,
    vehicles: List<VehicleEntity>,
    batches: List<AdminStoreOpBatchEntity>,
    onResolveQrCode: suspend (
        rawCode: String,
        opType: AdminStoreOpType,
        vehicleId: Long?,
        existingLines: List<AdminStoreOpLineItem>
    ) -> Pair<AdminStoreOpLineItem?, String?>,
    onCommitBatch: suspend (
        opType: AdminStoreOpType,
        items: List<AdminStoreOpLineItem>,
        vehicleId: Long?,
        partyName: String,
        notes: String
    ) -> OperationResult,
    onSyncPendingNow: suspend () -> String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val isDark = LocalIsDarkTheme.current
    val isAdmin = viewerRole == UserRole.ADMIN
    val scope = rememberCoroutineScope()

    var selectedOp by remember(isAdmin) {
        mutableStateOf(if (isAdmin) AdminStoreOpType.STORE_STOCK_IN else AdminStoreOpType.STORE_STOCK_HISTORY)
    }
    var showQrScanner by remember { mutableStateOf(false) }
    var quickQrInput by remember { mutableStateOf("") }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var selectedVehicleId by remember(vehicles) { mutableStateOf(vehicles.firstOrNull()?.id) }
    var vehicleMenuExpanded by remember { mutableStateOf(false) }
    var partyName by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    var selectedProductId by remember(products) { mutableStateOf(products.firstOrNull()?.id) }
    var productMenuExpanded by remember { mutableStateOf(false) }
    var fullQtyInput by remember { mutableStateOf("1") }
    var emptyQtyInput by remember { mutableStateOf("0") }
    var isAdjustIncrease by remember { mutableStateOf(true) }

    var batchLines by remember { mutableStateOf<List<AdminStoreOpLineItem>>(emptyList()) }
    var isSaving by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }

    val storeRowByProductId = remember(storeRows) { storeRows.associateBy { it.product.id } }
    val timeFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }

    fun mergeLineItem(incoming: AdminStoreOpLineItem) {
        val existingIdx = batchLines.indexOfFirst {
            it.productId == incoming.productId && it.isAdjustmentIncrease == incoming.isAdjustmentIncrease
        }
        batchLines = if (existingIdx >= 0) {
            batchLines.toMutableList().also { list ->
                val cur = list[existingIdx]
                list[existingIdx] = cur.copy(
                    fullQty = cur.fullQty + incoming.fullQty,
                    emptyQty = cur.emptyQty + incoming.emptyQty,
                    scannedQrCodes = (cur.scannedQrCodes + incoming.scannedQrCodes).distinct(),
                    entrySource = if (cur.entrySource == incoming.entrySource) cur.entrySource else "MIXED"
                )
            }
        } else {
            batchLines + incoming
        }
    }

    fun handleQrDetected(raw: String) {
        if (!isAdmin || selectedOp.isHistoryTab) return
        scope.launch {
            val (resolved, err) = onResolveQrCode(raw, selectedOp, selectedVehicleId, batchLines)
            if (resolved != null) {
                mergeLineItem(resolved)
                feedbackBanner = true to "Scanned ${resolved.productName} (+${resolved.fullQty} Full, +${resolved.emptyQty} Empty)"
                quickQrInput = ""
            } else {
                feedbackBanner = false to (err ?: "Invalid QR / barcode.")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isAdmin) "Admin Store Operations" else "Store Operations History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = ArcticWhite
                        )
                        Text(
                            text = if (isAdmin) "14 Store Workflows • $selectedDate" else "Owner View-Only • $selectedDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcticWhite.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_store_ops_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ArcticWhite
                        )
                    }
                },
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = {
                                if (!isSyncing) {
                                    isSyncing = true
                                    scope.launch {
                                        val msg = onSyncPendingNow()
                                        feedbackBanner = true to msg
                                        isSyncing = false
                                    }
                                }
                            },
                            modifier = Modifier.testTag("admin_store_ops_sync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = "Sync Store Operations",
                                tint = ArcticWhite
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RoyalBlueDeep)
            )
        },
        containerColor = if (isDark) MaterialTheme.colorScheme.background else PlatinumWhiteBg
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isAdmin) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MetallicOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = "View Only", tint = MetallicOrange)
                            Text(
                                text = "Read-Only Monitoring Mode: Store stock history is visible, while entry and edit controls are restricted to Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            } else {
                // 14 Admin Store Operations selector strip
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "SELECT STORE OPERATION (14 MODULES)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdminStoreOpType.entries.forEach { op ->
                                val selected = op == selectedOp
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (selectedOp != op) {
                                            selectedOp = op
                                            batchLines = emptyList()
                                            feedbackBanner = null
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = op.shortTitle,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (op.isHistoryTab) MetallicOrange else RoyalElectricBlue,
                                        selectedLabelColor = ArcticWhite
                                    ),
                                    modifier = Modifier.testTag("store_op_chip_${op.name.lowercase(Locale.US)}")
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) ObsidianElevated else ElectricBlueSoft.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedOp.isHistoryTab) Icons.Default.History else Icons.Default.Store,
                                    contentDescription = null,
                                    tint = RoyalElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${selectedOp.title}: ${selectedOp.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (feedbackBanner != null) {
                item {
                    val (ok, msg) = feedbackBanner!!
                    val tint = if (ok) BrandGreenPrimary else BrandRedSecondary
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tint.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (isAdmin && !selectedOp.isHistoryTab) {
                // Context Inputs (Vehicle / Party / Notes)
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.22f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (selectedOp.requiresVehicle) {
                                val activeVeh = vehicles.firstOrNull { it.id == selectedVehicleId }
                                ExposedDropdownMenuBox(
                                    expanded = vehicleMenuExpanded,
                                    onExpandedChange = { vehicleMenuExpanded = !vehicleMenuExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = activeVeh?.name ?: "Select Vehicle",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Vehicle") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vehicleMenuExpanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = vehicleMenuExpanded,
                                        onDismissRequest = { vehicleMenuExpanded = false }
                                    ) {
                                        vehicles.forEach { v ->
                                            DropdownMenuItem(
                                                text = { Text(v.name) },
                                                onClick = {
                                                    selectedVehicleId = v.id
                                                    vehicleMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (selectedOp.requiresPartyName) {
                                OutlinedTextField(
                                    value = partyName,
                                    onValueChange = { partyName = it },
                                    label = { Text(selectedOp.partyLabel) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_store_ops_party_input")
                                )
                            }

                            OutlinedTextField(
                                value = notesInput,
                                onValueChange = { notesInput = it },
                                label = {
                                    Text(if (selectedOp.isAdjustmentOrLoss) "Mandatory Audit Reason *" else "Notes / Reference (Optional)")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_store_ops_notes_input")
                            )
                        }
                    }
                }

                // QR / Barcode Scanner + Admin Manual Product Adder
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                        border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.28f))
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
                                    text = "ADD PRODUCTS (QR SCAN OR MANUAL)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RoyalElectricBlue
                                )
                                OutlinedButton(
                                    onClick = { showQrScanner = !showQrScanner },
                                    modifier = Modifier.testTag("admin_store_ops_toggle_camera")
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (showQrScanner) "Hide Camera" else "Open QR Camera")
                                }
                            }

                            if (showQrScanner) {
                                LiveQrCameraScannerBox(
                                    accentColor = ElectricBlueBright,
                                    isScanningActive = !isSaving,
                                    onQrCodeDetected = { handleQrDetected(it) }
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
                                    label = { Text("Scan / Enter QR or Barcode") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_store_ops_qr_input")
                                )
                                Button(
                                    onClick = { handleQrDetected(quickQrInput) },
                                    enabled = quickQrInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    modifier = Modifier.testTag("admin_store_ops_qr_submit")
                                ) {
                                    Text("Scan")
                                }
                            }

                            HorizontalDivider()

                            val activeProduct = products.firstOrNull { it.id == selectedProductId }
                            val liveStoreRow = activeProduct?.let { storeRowByProductId[it.id] }
                            ExposedDropdownMenuBox(
                                expanded = productMenuExpanded,
                                onExpandedChange = { productMenuExpanded = !productMenuExpanded }
                            ) {
                                OutlinedTextField(
                                    value = activeProduct?.let { p ->
                                        "${p.name} (Store: ${liveStoreRow?.storeFullBalance ?: 0}F / ${liveStoreRow?.storeEmptyBalance ?: 0}E)"
                                    } ?: "Select Product",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Product") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = productMenuExpanded,
                                    onDismissRequest = { productMenuExpanded = false }
                                ) {
                                    products.forEach { p ->
                                        val row = storeRowByProductId[p.id]
                                        DropdownMenuItem(
                                            text = { Text("${p.name} (${row?.storeFullBalance ?: 0}F / ${row?.storeEmptyBalance ?: 0}E)") },
                                            onClick = {
                                                selectedProductId = p.id
                                                productMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (selectedOp == AdminStoreOpType.STOCK_ADJUSTMENT) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = isAdjustIncrease,
                                        onClick = { isAdjustIncrease = true },
                                        label = { Text("Increase (+)") }
                                    )
                                    FilterChip(
                                        selected = !isAdjustIncrease,
                                        onClick = { isAdjustIncrease = false },
                                        label = { Text("Decrease (-)") }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (selectedOp.supportsFullQty) {
                                    OutlinedTextField(
                                        value = fullQtyInput,
                                        onValueChange = { fullQtyInput = it.filter(Char::isDigit).take(4) },
                                        label = { Text(if (selectedOp.isExchange) "Full Out Qty" else "Full Qty") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_store_ops_full_qty")
                                    )
                                }
                                if (selectedOp.supportsEmptyQty) {
                                    OutlinedTextField(
                                        value = emptyQtyInput,
                                        onValueChange = { emptyQtyInput = it.filter(Char::isDigit).take(4) },
                                        label = { Text(if (selectedOp.isExchange) "Empty In Qty" else "Empty Qty") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_store_ops_empty_qty")
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val prod = activeProduct ?: return@Button
                                    val f = if (selectedOp.supportsFullQty) fullQtyInput.toIntOrNull() ?: 0 else 0
                                    val e = if (selectedOp.supportsEmptyQty) emptyQtyInput.toIntOrNull() ?: 0 else 0
                                    if (f <= 0 && e <= 0) {
                                        feedbackBanner = false to "Enter a Full or Empty quantity greater than 0."
                                        return@Button
                                    }
                                    mergeLineItem(
                                        AdminStoreOpLineItem(
                                            productId = prod.id,
                                            productName = prod.name,
                                            categoryName = prod.category.displayName,
                                            productCategory = prod.category,
                                            fullQty = f,
                                            emptyQty = e,
                                            isAdjustmentIncrease = isAdjustIncrease,
                                            currentStoreFull = liveStoreRow?.storeFullBalance ?: 0,
                                            currentStoreEmpty = liveStoreRow?.storeEmptyBalance ?: 0,
                                            entrySource = "MANUAL"
                                        )
                                    )
                                    feedbackBanner = true to "Added ${prod.name} to batch."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_store_ops_add_line")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Product to Batch", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Multi-product Batch Summary & Single SAVE ENTRY button
                item {
                    val totalFull = batchLines.sumOf { it.fullQty }
                    val totalEmpty = batchLines.sumOf { it.emptyQty }
                    val totalExchBal = batchLines.sumOf { it.exchangeBalance }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                        border = BorderStroke(1.4.dp, RoyalElectricBlue.copy(alpha = 0.45f))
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
                                    text = "BATCH SUMMARY (${batchLines.size} Products)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "Full: $totalFull • Empty: $totalEmpty",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalElectricBlue
                                )
                            }

                            if (selectedOp.isExchange && batchLines.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MetallicOrange.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Auto Exchange Balance: Full Out $totalFull − Empty In $totalEmpty = $totalExchBal Outstanding Empty",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MetallicOrange,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (batchLines.isEmpty()) {
                                Text(
                                    text = "Scan QR stickers or add products above to build a multi-product Store batch.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                batchLines.forEachIndexed { idx, line ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDark) Color.White.copy(alpha = 0.04f) else ElectricBlueSoft.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = line.productName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = buildString {
                                                        append("Full: ${line.fullQty}  •  Empty: ${line.emptyQty}")
                                                        if (selectedOp.isExchange) append("  •  Balance: ${line.exchangeBalance}")
                                                        if (line.scannedQrCodes.isNotEmpty()) append("  •  QR: ${line.scannedQrCodes.size}")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    batchLines = batchLines.filterIndexed { i, _ -> i != idx }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove product",
                                                    tint = BrandRedSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (isSaving) return@Button
                                    isSaving = true
                                    scope.launch {
                                        val res = onCommitBatch(
                                            selectedOp,
                                            batchLines,
                                            selectedVehicleId,
                                            partyName,
                                            notesInput
                                        )
                                        isSaving = false
                                        when (res) {
                                            is OperationResult.Success -> {
                                                feedbackBanner = true to res.message
                                                batchLines = emptyList()
                                                notesInput = ""
                                            }
                                            is OperationResult.InsufficientStock -> feedbackBanner = false to res.message
                                            is OperationResult.ValidationError -> feedbackBanner = false to res.message
                                        }
                                    }
                                },
                                enabled = batchLines.isNotEmpty() && !isSaving,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("admin_store_ops_save_entry")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isSaving) "SAVING ENTRY..." else "SAVE ENTRY",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            // Store Stock History (shown on History tab OR always below for quick verification)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STORE STOCK HISTORY (${batches.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                    )
                }
            }

            if (batches.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) ObsidianElevated else ArcticWhite,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No Admin Store Operation batches recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(batches, key = { it.batchKey }) { batch ->
                    val syncColor = when (batch.parsedSyncStatus) {
                        AdminStoreOpSyncStatus.SYNCED -> BrandGreenPrimary
                        AdminStoreOpSyncStatus.PENDING -> MetallicOrange
                        AdminStoreOpSyncStatus.FAILED -> BrandRedSecondary
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
                        border = BorderStroke(1.dp, syncColor.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${batch.parsedOperationType.title} • ${batch.referenceNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = syncColor.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (batch.parsedSyncStatus == AdminStoreOpSyncStatus.SYNCED) Icons.Default.CloudDone else Icons.Default.CloudSync,
                                            contentDescription = null,
                                            tint = syncColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = batch.parsedSyncStatus.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = syncColor
                                        )
                                    }
                                }
                            }
                            Text(
                                text = batch.summaryText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${batch.sourceLabel} → ${batch.destinationLabel} • By ${batch.actorName} (${batch.actorRole}) • ${timeFmt.format(Date(batch.timestampMs))} • ${batch.deviceInfo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
