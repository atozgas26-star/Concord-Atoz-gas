package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseQrBatchEntity
import com.example.data.local.QrSupplyChainSyncStatus
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEmptyReturnStatus
import com.example.data.local.SupplierEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.UserRole
import com.example.data.repository.SupplierHandoverQrValidation
import com.example.export.SupplierReturnReceiptPdfExporter
import com.example.ui.components.CaGasIcons
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasTextPrimary
import com.example.ui.theme.CaGasWarning
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SupplierReturnTab(val label: String) {
    PREPARE("Prepare Return"),
    HANDOVER_SCAN("Handover QR Scan"),
    HISTORY("Receipts & History")
}

/**
 * Purchase Department → **Empty Cylinder Return to Supplier** (v9.8.0).
 *
 * Strictly two-phase stock accounting:
 * - Phase A: Admin prepares return & reviews available Store Empty cylinders (Store stock NOT deducted).
 * - Phase B: Admin physically scans every Empty Cylinder QR at Supplier Handover and confirms handover
 *   -> Store Empty decreases atomically, QR moves to Supplier Returned, and printable PDF Receipt is enabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierEmptyReturnScreen(
    viewerRole: UserRole,
    selectedDate: String,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    activeCylinders: List<CylinderQrEntity>,
    purchaseBatches: List<PurchaseQrBatchEntity>,
    supplierReturns: List<SupplierEmptyReturnBatchEntity>,
    onPrepareSupplierReturn: suspend (
        supplierId: Long?,
        supplierName: String,
        originalPurchaseRef: String,
        categoryName: String,
        productId: Long,
        brandName: String,
        returnReason: String,
        plannedQty: Int
    ) -> OperationResult,
    onValidateHandoverQr: suspend (
        rawQrInput: String,
        returnKey: String,
        alreadyScannedQrs: Set<String>
    ) -> SupplierHandoverQrValidation,
    onConfirmHandover: suspend (
        returnKey: String,
        scannedQrCodes: List<String>,
        supplierReceivedByName: String
    ) -> OperationResult,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = viewerRole == UserRole.ADMIN

    var activeTab by remember(isAdmin) {
        mutableStateOf(if (isAdmin) SupplierReturnTab.PREPARE else SupplierReturnTab.HISTORY)
    }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    // Prepare form states
    var supplierName by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()?.companyName ?: "") }
    var supplierMenuExpanded by remember { mutableStateOf(false) }
    var originalPurchaseRef by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ProductCategory.COOKING_GAS) }
    val productsInCategory = remember(products, selectedCategory) {
        products.filter { it.isActive && it.category == selectedCategory }.ifEmpty { products.filter { it.isActive } }
    }
    var selectedProductId by remember(productsInCategory) { mutableStateOf(productsInCategory.firstOrNull()?.id ?: 0L) }
    var productMenuExpanded by remember { mutableStateOf(false) }
    var selectedBrand by remember(selectedCategory) {
        mutableStateOf(if (selectedCategory == ProductCategory.COOKING_GAS) "Arab Gas" else "C&A GAS")
    }
    var returnReason by remember { mutableStateOf("Regular Empty Return for Refilling") }
    var plannedQtyInput by remember { mutableStateOf("1") }
    var isSaving by remember { mutableStateOf(false) }

    // Handover QR scanner states
    val preparedReturns = remember(supplierReturns) {
        supplierReturns.filter { it.parsedStatus == SupplierEmptyReturnStatus.PREPARED }
    }
    var selectedReturnKey by remember(preparedReturns) { mutableStateOf(preparedReturns.firstOrNull()?.returnKey ?: "") }
    var showHandoverCamera by remember { mutableStateOf(false) }
    var qrManualInput by remember { mutableStateOf("") }
    var scannedHandoverQrs by remember(selectedReturnKey) { mutableStateOf<List<String>>(emptyList()) }
    var rejectedHandoverCount by remember(selectedReturnKey) { mutableStateOf(0) }
    var supplierReceivedBy by remember { mutableStateOf("") }

    // History search & Receipt Preview states
    var searchQuery by remember { mutableStateOf("") }
    var previewBatch by remember { mutableStateOf<SupplierEmptyReturnBatchEntity?>(null) }

    val availableStoreEmpties = remember(activeCylinders, selectedProductId, selectedBrand) {
        activeCylinders.filter { cyl ->
            cyl.isActive &&
                cyl.locationType == CylinderLocationType.MAIN_STORE &&
                cyl.fillStatus == CylinderFillStatus.EMPTY &&
                (selectedProductId == 0L || cyl.productId == selectedProductId)
        }
    }

    Scaffold(
        containerColor = CaGasLightBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Empty Cylinder Return to Supplier",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = CaGasPureWhite
                        )
                        Text(
                            text = "Purchase Department • Store Empty Handover & Receipts",
                            style = MaterialTheme.typography.labelSmall,
                            color = CaGasPureWhite.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("supplier_return_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CaGasPureWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CaGasPrimaryBlue)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("supplier_return_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isAdmin) {
                item(key = "sup_ret_readonly") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CaGasPrimaryBlue.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supplier_return_readonly_banner")
                    ) {
                        Text(
                            text = "${viewerRole.displayLabel} • View-Only Access (Receipts & Supplier Return History)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CaGasDeepBlue,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Tab Strip
            item(key = "sup_ret_tabs") {
                val tabs = if (isAdmin) SupplierReturnTab.entries else listOf(SupplierReturnTab.HISTORY)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { tab ->
                        val suffix = when (tab) {
                            SupplierReturnTab.HANDOVER_SCAN -> if (preparedReturns.isNotEmpty()) " (${preparedReturns.size})" else ""
                            SupplierReturnTab.HISTORY -> " (${supplierReturns.size})"
                            else -> ""
                        }
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text("${tab.label}$suffix", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("supplier_return_tab_${tab.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }

            feedbackBanner?.let { (ok, msg) ->
                item(key = "sup_ret_feedback") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (ok) CaGasSuccess.copy(alpha = 0.12f) else CaGasError.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (ok) CaGasSuccess else CaGasError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supplier_return_feedback_banner")
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (ok) CaGasSuccess else CaGasError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            when (activeTab) {
                SupplierReturnTab.PREPARE -> {
                    item(key = "sup_ret_prepare_form") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CaGasPureWhite,
                            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.18f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "A. Prepare Empty Cylinder Supplier Return",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaGasDeepBlue
                                )
                                Text(
                                    text = "Store Empty stock is NOT deducted until physical handover QR scanning is confirmed.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CaGasTextPrimary.copy(alpha = 0.72f)
                                )

                                // Supplier Picker / Input
                                ExposedDropdownMenuBox(
                                    expanded = supplierMenuExpanded,
                                    onExpandedChange = { supplierMenuExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = supplierName,
                                        onValueChange = { supplierName = it },
                                        label = { Text("Supplier Name *") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierMenuExpanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryEditable, true)
                                            .testTag("supplier_return_supplier_input"),
                                        singleLine = true
                                    )
                                    ExposedDropdownMenu(
                                        expanded = supplierMenuExpanded,
                                        onDismissRequest = { supplierMenuExpanded = false }
                                    ) {
                                        val opts = (suppliers.map { it.companyName } + listOf("Arab Gas", "Emirates Gas", "Industrial Gas Plant")).distinct()
                                        opts.forEach { name ->
                                            DropdownMenuItem(
                                                text = { Text(name) },
                                                onClick = {
                                                    supplierName = name
                                                    supplierMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // Original Purchase Reference (Optional)
                                OutlinedTextField(
                                    value = originalPurchaseRef,
                                    onValueChange = { originalPurchaseRef = it },
                                    label = { Text("Original Purchase Ref / Invoice (Optional)") },
                                    placeholder = {
                                        Text(purchaseBatches.firstOrNull()?.referenceNumber ?: "e.g. PUR-20261207-A1B2")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("supplier_return_purchase_ref_input"),
                                    singleLine = true
                                )

                                // Category Chips (LPG / Industrial Gas / Cutting / 48 CFT)
                                Text("Gas Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = CaGasDeepBlue)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProductCategory.activeEntries.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = {
                                                selectedCategory = cat
                                                val first = products.firstOrNull { it.isActive && it.category == cat }
                                                if (first != null) selectedProductId = first.id
                                            },
                                            label = { Text(cat.shortCode, fontWeight = FontWeight.Bold) }
                                        )
                                    }
                                }

                                // Gas Product selector
                                val activeProduct = productsInCategory.firstOrNull { it.id == selectedProductId }
                                    ?: productsInCategory.firstOrNull()
                                ExposedDropdownMenuBox(
                                    expanded = productMenuExpanded,
                                    onExpandedChange = { productMenuExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = activeProduct?.name ?: "Select Product",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Gas Product *") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuExpanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                            .testTag("supplier_return_product_selector")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = productMenuExpanded,
                                        onDismissRequest = { productMenuExpanded = false }
                                    ) {
                                        productsInCategory.forEach { p ->
                                            DropdownMenuItem(
                                                text = { Text(p.name) },
                                                onClick = {
                                                    selectedProductId = p.id
                                                    productMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // Brand Selector (Arab Gas / Emirates Gas / C&A GAS)
                                Text("Brand", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = CaGasDeepBlue)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Arab Gas", "Emirates Gas", "C&A GAS").forEach { brand ->
                                        FilterChip(
                                            selected = selectedBrand == brand,
                                            onClick = { selectedBrand = brand },
                                            label = { Text(brand, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier.testTag("supplier_return_brand_${brand.replace(" ", "_").lowercase(Locale.US)}")
                                        )
                                    }
                                }

                                // Locked Condition + Available Store Empty Cylinders badge
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CaGasLightBg,
                                    border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Condition: EMPTY ONLY",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CaGasDeepBlue
                                        )
                                        Text(
                                            text = "Store Empty QRs Available: ${availableStoreEmpties.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = CaGasPrimaryBlue
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = returnReason,
                                    onValueChange = { returnReason = it },
                                    label = { Text("Return Reason *") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("supplier_return_reason_input"),
                                    singleLine = true
                                )

                                OutlinedTextField(
                                    value = plannedQtyInput,
                                    onValueChange = { plannedQtyInput = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Expected Empty Qty (Verified by QR at Handover)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Button(
                                    onClick = {
                                        val prod = activeProduct ?: return@Button
                                        val supId = suppliers.firstOrNull { it.companyName.equals(supplierName.trim(), true) }?.id
                                        isSaving = true
                                        scope.launch {
                                            val res = onPrepareSupplierReturn(
                                                supId,
                                                supplierName,
                                                originalPurchaseRef,
                                                selectedCategory.displayName,
                                                prod.id,
                                                selectedBrand,
                                                returnReason,
                                                plannedQtyInput.toIntOrNull() ?: 0
                                            )
                                            isSaving = false
                                            when (res) {
                                                is OperationResult.Success -> {
                                                    feedbackBanner = true to res.message
                                                    activeTab = SupplierReturnTab.HANDOVER_SCAN
                                                }
                                                is OperationResult.ValidationError -> feedbackBanner = false to res.message
                                                is OperationResult.InsufficientStock -> feedbackBanner = false to res.message
                                                else -> feedbackBanner = false to "Unable to prepare supplier return."
                                            }
                                        }
                                    },
                                    enabled = !isSaving && supplierName.isNotBlank() && returnReason.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("supplier_return_prepare_submit_btn")
                                ) {
                                    Text("Prepare Return & Open Handover QR Scanner", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }

                SupplierReturnTab.HANDOVER_SCAN -> {
                    item(key = "sup_ret_handover_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CaGasPureWhite,
                            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "B. Physical Supplier Handover QR Scanner",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaGasDeepBlue
                                )
                                if (preparedReturns.isEmpty()) {
                                    Text(
                                        text = "No Prepared Supplier Returns awaiting handover. Prepare a return first.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CaGasTextPrimary.copy(alpha = 0.7f)
                                    )
                                } else {
                                    // Return Reference Selector
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        preparedReturns.forEach { ret ->
                                            FilterChip(
                                                selected = selectedReturnKey == ret.returnKey,
                                                onClick = { selectedReturnKey = ret.returnKey },
                                                label = { Text("${ret.returnReference} • ${ret.supplierName}") },
                                                modifier = Modifier.testTag("supplier_handover_select_${ret.returnKey}")
                                            )
                                        }
                                    }

                                    val activeReturn = preparedReturns.firstOrNull { it.returnKey == selectedReturnKey }
                                        ?: preparedReturns.first()

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CaGasLightBg,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "${activeReturn.returnReference} → ${activeReturn.supplierName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = CaGasDeepBlue
                                            )
                                            Text(
                                                text = "${activeReturn.productName} • ${activeReturn.brandName} • Condition: EMPTY",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CaGasTextPrimary
                                            )
                                            Text(
                                                text = "Scanned: ${scannedHandoverQrs.size}  •  Rejected: $rejectedHandoverCount",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = CaGasPrimaryBlue,
                                                modifier = Modifier.testTag("supplier_handover_scan_counter")
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { showHandoverCamera = !showHandoverCamera },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("supplier_handover_camera_toggle")
                                    ) {
                                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (showHandoverCamera) "Hide Camera Scanner" else "Open Handover Camera QR Scanner")
                                    }

                                    if (showHandoverCamera) {
                                        LiveQrCameraScannerBox(
                                            accentColor = CaGasPrimaryBlue,
                                            isScanningActive = true,
                                            onQrCodeDetected = { code ->
                                                scope.launch {
                                                    val res = onValidateHandoverQr(code, activeReturn.returnKey, scannedHandoverQrs.toSet())
                                                    if (res.accepted) {
                                                        scannedHandoverQrs = scannedHandoverQrs + res.qrCodeId
                                                        feedbackBanner = true to res.message
                                                    } else {
                                                        rejectedHandoverCount++
                                                        feedbackBanner = false to res.message
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(210.dp)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = qrManualInput,
                                            onValueChange = { qrManualInput = it },
                                            label = { Text("Scan / Verify Empty QR Serial") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("supplier_handover_qr_input")
                                        )
                                        Button(
                                            onClick = {
                                                val raw = qrManualInput.trim()
                                                if (raw.isNotEmpty()) {
                                                    scope.launch {
                                                        val res = onValidateHandoverQr(raw, activeReturn.returnKey, scannedHandoverQrs.toSet())
                                                        if (res.accepted) {
                                                            scannedHandoverQrs = scannedHandoverQrs + res.qrCodeId
                                                            qrManualInput = ""
                                                            feedbackBanner = true to res.message
                                                        } else {
                                                            rejectedHandoverCount++
                                                            feedbackBanner = false to res.message
                                                        }
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CaGasDeepBlue),
                                            modifier = Modifier
                                                .height(52.dp)
                                                .testTag("supplier_handover_qr_add_btn")
                                        ) {
                                            Text("Verify")
                                        }
                                    }

                                    if (scannedHandoverQrs.isNotEmpty()) {
                                        Text(
                                            text = "Verified Serials (${scannedHandoverQrs.size}): ${scannedHandoverQrs.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CaGasSuccess
                                        )
                                    }

                                    OutlinedTextField(
                                        value = supplierReceivedBy,
                                        onValueChange = { supplierReceivedBy = it },
                                        label = { Text("Supplier Received-By Name *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("supplier_handover_receiver_input")
                                    )

                                    Button(
                                        onClick = {
                                            isSaving = true
                                            scope.launch {
                                                val res = onConfirmHandover(
                                                    activeReturn.returnKey,
                                                    scannedHandoverQrs,
                                                    supplierReceivedBy
                                                )
                                                isSaving = false
                                                when (res) {
                                                    is OperationResult.Success -> {
                                                        scannedHandoverQrs = emptyList()
                                                        supplierReceivedBy = ""
                                                        rejectedHandoverCount = 0
                                                        feedbackBanner = true to res.message
                                                        activeTab = SupplierReturnTab.HISTORY
                                                    }
                                                    is OperationResult.ValidationError -> feedbackBanner = false to res.message
                                                    is OperationResult.InsufficientStock -> feedbackBanner = false to res.message
                                                    else -> feedbackBanner = false to "Handover confirmation failed."
                                                }
                                            }
                                        },
                                        enabled = !isSaving && scannedHandoverQrs.isNotEmpty() && supplierReceivedBy.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("supplier_handover_confirm_btn")
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Confirm Physical Handover (${scannedHandoverQrs.size} Empty)",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SupplierReturnTab.HISTORY -> {
                    item(key = "sup_ret_search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            placeholder = { Text("Search supplier, product, date, or return ref...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_return_history_search")
                        )
                    }

                    val filtered = supplierReturns.filter { b ->
                        val q = searchQuery.trim()
                        q.isEmpty() ||
                            b.supplierName.contains(q, true) ||
                            b.productName.contains(q, true) ||
                            b.brandName.contains(q, true) ||
                            b.businessDate.contains(q, true) ||
                            b.returnReference.contains(q, true)
                    }

                    if (filtered.isEmpty()) {
                        item(key = "sup_ret_empty") {
                            Text(
                                text = "No Empty Cylinder Supplier Returns recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CaGasTextPrimary.copy(alpha = 0.65f),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    } else {
                        items(filtered, key = { it.returnKey }) { batch ->
                            val isConfirmed = batch.parsedStatus == SupplierEmptyReturnStatus.HANDOVER_CONFIRMED
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CaGasPureWhite,
                                border = BorderStroke(
                                    1.dp,
                                    if (isConfirmed) CaGasSuccess.copy(alpha = 0.35f) else CaGasWarning.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("supplier_return_card_${batch.returnReference}")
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
                                        Text(
                                            text = "${batch.returnReference} • ${batch.supplierName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CaGasDeepBlue
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(
                                                imageVector = if (batch.parsedSyncStatus == QrSupplyChainSyncStatus.SYNCED) {
                                                    Icons.Outlined.CloudDone
                                                } else {
                                                    Icons.Outlined.CloudSync
                                                },
                                                contentDescription = batch.parsedSyncStatus.label,
                                                tint = if (batch.parsedSyncStatus == QrSupplyChainSyncStatus.SYNCED) CaGasSuccess else CaGasPrimaryBlue,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = batch.parsedStatus.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isConfirmed) CaGasSuccess else CaGasWarning
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${batch.productName} (${batch.brandName}) • Qty: ${if (isConfirmed) batch.handoverScannedQty else batch.plannedQty} Empty • ${batch.businessDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CaGasTextPrimary
                                    )
                                    if (batch.originalPurchaseRef.isNotBlank()) {
                                        Text(
                                            text = "Original Purchase Ref: ${batch.originalPurchaseRef}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasPrimaryBlue
                                        )
                                    }
                                    if (isConfirmed) {
                                        Text(
                                            text = "QRs: ${batch.qrSerialsCsv} • Received by: ${batch.supplierReceivedByName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasTextPrimary.copy(alpha = 0.78f)
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { previewBatch = batch },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("supplier_receipt_preview_${batch.returnReference}")
                                            ) {
                                                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Preview", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val res = SupplierReturnReceiptPdfExporter.saveReceiptToDownloads(context, batch)
                                                    feedbackBanner = res.success to res.message
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("supplier_receipt_pdf_${batch.returnReference}")
                                            ) {
                                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("PDF", maxLines = 1)
                                            }
                                            Button(
                                                onClick = {
                                                    val res = SupplierReturnReceiptPdfExporter.printReceiptPdf(context, batch)
                                                    feedbackBanner = res.success to res.message
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("supplier_receipt_print_${batch.returnReference}")
                                            ) {
                                                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Print", maxLines = 1)
                                            }
                                        }
                                    } else if (isAdmin) {
                                        Button(
                                            onClick = {
                                                selectedReturnKey = batch.returnKey
                                                activeTab = SupplierReturnTab.HANDOVER_SCAN
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(CaGasIcons.QrScan, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Proceed to Physical Handover QR Scan")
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

    previewBatch?.let { batch ->
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US) }
        AlertDialog(
            onDismissRequest = { previewBatch = null },
            title = {
                Text(
                    text = "Empty Cylinder Supplier Return Receipt",
                    fontWeight = FontWeight.ExtraBold,
                    color = CaGasDeepBlue
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Company: C&A GAS", fontWeight = FontWeight.Bold)
                    Text("Supplier: ${batch.supplierName}", fontWeight = FontWeight.Bold)
                    Text("Return Ref: ${batch.returnReference}")
                    if (batch.originalPurchaseRef.isNotBlank()) {
                        Text("Original Purchase Ref: ${batch.originalPurchaseRef}")
                    }
                    Text("Category: ${batch.categoryName}")
                    Text("Product & Brand: ${batch.productName} • ${batch.brandName}")
                    Text("Condition: EMPTY")
                    Text("Total Returned Qty: ${batch.handoverScannedQty}")
                    Text("Reason: ${batch.returnReason}")
                    Text("Handover Date/Time: ${if (batch.handoverConfirmedAtMs > 0) fmt.format(Date(batch.handoverConfirmedAtMs)) else batch.businessDate}")
                    Text("Prepared By: ${batch.preparedByName}")
                    Text("Verified By: ${batch.verifiedByName}")
                    Text("Supplier Received By: ${batch.supplierReceivedByName}")
                    HorizontalDivider()
                    Text("QR Serials: ${batch.qrSerialsCsv}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = SupplierReturnReceiptPdfExporter.printReceiptPdf(context, batch)
                        feedbackBanner = res.success to res.message
                        previewBatch = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
                ) {
                    Text("Print Receipt")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewBatch = null }) {
                    Text("Close")
                }
            }
        )
    }
}
