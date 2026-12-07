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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseQrBatchEntity
import com.example.data.local.QrSupplyChainSyncStatus
import com.example.data.local.SupplierEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.UserRole
import com.example.data.repository.PurchaseQrScanValidation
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

private enum class PurchaseQrTab(val label: String) {
    SCANNER("Purchase QR Scanner"),
    HISTORY("Purchase QR History")
}

/**
 * Admin Purchase — Cylinder QR Scanner (v9.8.0).
 *
 * Allows Admin to select Supplier, Category, Gas Product, Brand, Cylinder Condition (Full/Empty),
 * and Purchase Reference/Invoice, then scan each physical cylinder QR individually or in a batch.
 * Every QR is validated against the global QR registry; duplicates and mismatches are rejected.
 * Confirming atomically adds the verified cylinders to Store Full or Store Empty.
 * Owner & Supervisor get strict View-Only access to Purchase QR History.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPurchaseQrScreen(
    viewerRole: UserRole,
    selectedDate: String,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    purchaseBatches: List<PurchaseQrBatchEntity>,
    onValidatePurchaseQr: suspend (
        rawQrInput: String,
        productId: Long,
        brandName: String,
        condition: CylinderFillStatus,
        alreadyScannedQrs: Set<String>
    ) -> PurchaseQrScanValidation,
    onConfirmPurchaseQr: suspend (
        supplierId: Long?,
        supplierName: String,
        categoryName: String,
        productId: Long,
        brandName: String,
        condition: CylinderFillStatus,
        referenceNumber: String,
        acceptedQrCodes: List<String>,
        rejectedCount: Int,
        duplicateCount: Int,
        notes: String
    ) -> OperationResult,
    onOpenSupplierEmptyReturn: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val isAdmin = viewerRole == UserRole.ADMIN
    var activeTab by remember(isAdmin) {
        mutableStateOf(if (isAdmin) PurchaseQrTab.SCANNER else PurchaseQrTab.HISTORY)
    }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    // Purchase header fields
    var supplierName by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()?.companyName ?: "") }
    var supplierMenuExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(ProductCategory.COOKING_GAS) }
    val productsInCategory = remember(products, selectedCategory) {
        products.filter { it.isActive && it.category == selectedCategory }.ifEmpty { products.filter { it.isActive } }
    }
    var selectedProductId by remember(productsInCategory) {
        mutableStateOf(productsInCategory.firstOrNull()?.id ?: 0L)
    }
    var productMenuExpanded by remember { mutableStateOf(false) }
    var selectedBrand by remember(selectedCategory) {
        mutableStateOf(if (selectedCategory == ProductCategory.COOKING_GAS) "Arab Gas" else "C&A GAS")
    }
    var selectedCondition by remember { mutableStateOf(CylinderFillStatus.FULL) }
    var referenceNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Batch QR scanning state
    var showCamera by remember { mutableStateOf(false) }
    var qrInput by remember { mutableStateOf("") }
    var acceptedQrs by remember { mutableStateOf<List<String>>(emptyList()) }
    var rejectedCount by remember { mutableIntStateOf(0) }
    var duplicateCount by remember { mutableIntStateOf(0) }
    var lastScanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    // History search
    var historyQuery by remember { mutableStateOf("") }

    val selectedProduct = remember(productsInCategory, selectedProductId) {
        productsInCategory.firstOrNull { it.id == selectedProductId } ?: productsInCategory.firstOrNull()
    }
    val selectedSupplier = remember(suppliers, supplierName) {
        suppliers.firstOrNull { it.companyName.equals(supplierName.trim(), ignoreCase = true) }
    }

    val filteredHistory = remember(purchaseBatches, historyQuery) {
        val q = historyQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) purchaseBatches
        else purchaseBatches.filter {
            it.referenceNumber.lowercase(Locale.US).contains(q) ||
                it.supplierName.lowercase(Locale.US).contains(q) ||
                it.productName.lowercase(Locale.US).contains(q) ||
                it.brandName.lowercase(Locale.US).contains(q) ||
                it.qrSerialsCsv.lowercase(Locale.US).contains(q)
        }
    }

    fun handleQrScan(rawCode: String) {
        val prod = selectedProduct ?: run {
            lastScanFeedback = false to "Select a gas product before scanning QRs."
            return
        }
        scope.launch {
            val validation = onValidatePurchaseQr(
                rawCode,
                prod.id,
                selectedBrand,
                selectedCondition,
                acceptedQrs.toSet()
            )
            if (validation.accepted) {
                acceptedQrs = acceptedQrs + validation.qrCodeId
                lastScanFeedback = true to validation.message
            } else if (validation.isDuplicate) {
                duplicateCount += 1
                lastScanFeedback = false to validation.message
            } else {
                rejectedCount += 1
                lastScanFeedback = false to validation.message
            }
        }
    }

    Scaffold(
        containerColor = CaGasLightBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Admin Purchase — Cylinder QR",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = CaGasPureWhite
                        )
                        Text(
                            text = if (isAdmin) "Scan physical cylinder QRs into Store • $selectedDate"
                            else "View-Only Purchase QR History • $selectedDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = CaGasPureWhite.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_purchase_qr_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = CaGasPureWhite
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CaGasDeepBlue)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Mode chips + shortcut to Empty Cylinder Return to Supplier
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAdmin) {
                    FilterChip(
                        selected = activeTab == PurchaseQrTab.SCANNER,
                        onClick = { activeTab = PurchaseQrTab.SCANNER },
                        label = { Text(PurchaseQrTab.SCANNER.label, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("purchase_qr_tab_scanner")
                    )
                }
                FilterChip(
                    selected = activeTab == PurchaseQrTab.HISTORY,
                    onClick = { activeTab = PurchaseQrTab.HISTORY },
                    label = { Text("${PurchaseQrTab.HISTORY.label} (${purchaseBatches.size})", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("purchase_qr_tab_history")
                )
                OutlinedButton(
                    onClick = onOpenSupplierEmptyReturn,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("purchase_open_supplier_empty_return_btn")
                ) {
                    Text("Empty Return to Supplier", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            feedbackBanner?.let { (ok, msg) ->
                Surface(
                    color = if (ok) CaGasSuccess.copy(alpha = 0.12f) else CaGasError.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, if (ok) CaGasSuccess else CaGasError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.Close,
                            contentDescription = null,
                            tint = if (ok) CaGasSuccess else CaGasError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CaGasTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (activeTab == PurchaseQrTab.SCANNER && isAdmin) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: Purchase Details
                    item(key = "purchase_details_card") {
                        Surface(
                            color = CaGasPureWhite,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = CaGasPrimaryBlue)
                                    Text(
                                        text = "1. Purchase Details",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CaGasTextPrimary
                                    )
                                }

                                // Supplier Selector
                                ExposedDropdownMenuBox(
                                    expanded = supplierMenuExpanded,
                                    onExpandedChange = { supplierMenuExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = supplierName,
                                        onValueChange = { supplierName = it },
                                        label = { Text("Supplier Name *") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierMenuExpanded) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryEditable, true)
                                            .testTag("purchase_qr_supplier_input")
                                    )
                                    if (suppliers.isNotEmpty()) {
                                        ExposedDropdownMenu(
                                            expanded = supplierMenuExpanded,
                                            onDismissRequest = { supplierMenuExpanded = false }
                                        ) {
                                            suppliers.forEach { sup ->
                                                DropdownMenuItem(
                                                    text = { Text(sup.companyName) },
                                                    onClick = {
                                                        supplierName = sup.companyName
                                                        supplierMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Category selector
                                Text(
                                    text = "Product Category",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CaGasTextPrimary
                                )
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
                                                acceptedQrs = emptyList()
                                            },
                                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) }
                                        )
                                    }
                                }

                                // Gas Product dropdown
                                ExposedDropdownMenuBox(
                                    expanded = productMenuExpanded,
                                    onExpandedChange = { productMenuExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = selectedProduct?.name ?: "Select Product",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Gas Product *") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuExpanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                            .testTag("purchase_qr_product_selector")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = productMenuExpanded,
                                        onDismissRequest = { productMenuExpanded = false }
                                    ) {
                                        productsInCategory.forEach { prod ->
                                            DropdownMenuItem(
                                                text = { Text(prod.name) },
                                                onClick = {
                                                    selectedProductId = prod.id
                                                    acceptedQrs = emptyList()
                                                    productMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // Brand selector (Arab Gas / Emirates Gas / C&A GAS)
                                Text(
                                    text = "Brand / Company",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CaGasTextPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Arab Gas", "Emirates Gas", "C&A GAS").forEach { brand ->
                                        FilterChip(
                                            selected = selectedBrand.equals(brand, ignoreCase = true),
                                            onClick = {
                                                selectedBrand = brand
                                                acceptedQrs = emptyList()
                                            },
                                            label = { Text(brand, fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }

                                // Condition: FULL vs EMPTY
                                Text(
                                    text = "Cylinder Condition",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CaGasTextPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilterChip(
                                        selected = selectedCondition == CylinderFillStatus.FULL,
                                        onClick = { selectedCondition = CylinderFillStatus.FULL },
                                        label = { Text("FULL (Store Full +)", fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("purchase_qr_condition_full")
                                    )
                                    FilterChip(
                                        selected = selectedCondition == CylinderFillStatus.EMPTY,
                                        onClick = { selectedCondition = CylinderFillStatus.EMPTY },
                                        label = { Text("EMPTY (Store Empty +)", fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("purchase_qr_condition_empty")
                                    )
                                }

                                OutlinedTextField(
                                    value = referenceNumber,
                                    onValueChange = { referenceNumber = it },
                                    label = { Text("Purchase Reference / Invoice No.") },
                                    placeholder = { Text("e.g., INV-2026-0142 (auto-generated if blank)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("purchase_qr_reference_input")
                                )

                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text("Purchase Notes (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Section 2: Cylinder QR Scanner & Live Batch Validation
                    item(key = "purchase_scanner_card") {
                        Surface(
                            color = CaGasPureWhite,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.22f)),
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = CaGasPrimaryBlue)
                                        Text(
                                            text = "2. Scan Cylinder QRs",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CaGasTextPrimary
                                        )
                                    }
                                    Button(
                                        onClick = { showCamera = !showCamera },
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("purchase_qr_toggle_camera_btn")
                                    ) {
                                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (showCamera) "Close Camera" else "Open QR Scanner")
                                    }
                                }

                                if (showCamera) {
                                    LiveQrCameraScannerBox(
                                        accentColor = CaGasPrimaryBlue,
                                        isScanningActive = true,
                                        onQrCodeDetected = { scanned -> handleQrScan(scanned) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(230.dp)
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
                                        label = { Text("Scan / Enter Cylinder QR Serial") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("purchase_qr_manual_input")
                                    )
                                    Button(
                                        onClick = {
                                            val code = qrInput.trim()
                                            if (code.isNotEmpty()) {
                                                handleQrScan(code)
                                                qrInput = ""
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasDeepBlue),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("purchase_qr_verify_btn")
                                    ) {
                                        Text("Verify QR")
                                    }
                                }

                                // Counters strip
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PurchaseCounterBadge(
                                        label = "Accepted",
                                        value = acceptedQrs.size,
                                        accent = CaGasSuccess,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PurchaseCounterBadge(
                                        label = "Rejected",
                                        value = rejectedCount,
                                        accent = CaGasError,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PurchaseCounterBadge(
                                        label = "Duplicate",
                                        value = duplicateCount,
                                        accent = CaGasWarning,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                lastScanFeedback?.let { (ok, msg) ->
                                    Surface(
                                        color = if (ok) CaGasSuccess.copy(alpha = 0.1f) else CaGasError.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (ok) CaGasSuccess else CaGasError,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                if (acceptedQrs.isNotEmpty()) {
                                    HorizontalDivider()
                                    Text(
                                        text = "Verified Cylinder QR Serials (${acceptedQrs.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = CaGasTextPrimary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        acceptedQrs.forEachIndexed { idx, qr ->
                                            Surface(
                                                color = CaGasLightBg,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}. $qr • ${selectedProduct?.name.orEmpty()} ($selectedBrand • ${selectedCondition.label})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CaGasTextPrimary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = { acceptedQrs = acceptedQrs.filterNot { it == qr } },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.Close,
                                                            contentDescription = "Remove QR",
                                                            tint = CaGasError,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val prod = selectedProduct ?: return@Button
                                        isSubmitting = true
                                        scope.launch {
                                            val result = onConfirmPurchaseQr(
                                                selectedSupplier?.id,
                                                supplierName,
                                                selectedCategory.displayName,
                                                prod.id,
                                                selectedBrand,
                                                selectedCondition,
                                                referenceNumber,
                                                acceptedQrs,
                                                rejectedCount,
                                                duplicateCount,
                                                notes
                                            )
                                            isSubmitting = false
                                            when (result) {
                                                is OperationResult.Success -> {
                                                    feedbackBanner = true to result.message
                                                    acceptedQrs = emptyList()
                                                    rejectedCount = 0
                                                    duplicateCount = 0
                                                    referenceNumber = ""
                                                    notes = ""
                                                    lastScanFeedback = null
                                                    showCamera = false
                                                }
                                                is OperationResult.ValidationError -> {
                                                    feedbackBanner = false to result.message
                                                }
                                                is OperationResult.InsufficientStock -> {
                                                    feedbackBanner = false to result.message
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isSubmitting && acceptedQrs.isNotEmpty() && supplierName.isNotBlank() && selectedProduct != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("admin_purchase_qr_confirm_button")
                                ) {
                                    Text(
                                        text = if (isSubmitting) "Saving Purchase..."
                                        else "Confirm Purchase • Add ${acceptedQrs.size} to Store ${selectedCondition.label}",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Purchase QR History Tab
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    OutlinedTextField(
                        value = historyQuery,
                        onValueChange = { historyQuery = it },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        label = { Text("Search Purchase Ref, Supplier, Product, or QR Serial") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("purchase_qr_history_search")
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredHistory.isEmpty()) {
                            item {
                                Surface(
                                    color = CaGasPureWhite,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No QR Purchase batches recorded yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CaGasTextPrimary.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(filteredHistory, key = { it.batchKey }) { batch ->
                                PurchaseQrBatchHistoryCard(batch = batch)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchaseCounterBadge(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = CaGasTextPrimary
            )
        }
    }
}

@Composable
private fun PurchaseQrBatchHistoryCard(batch: PurchaseQrBatchEntity) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    val synced = batch.parsedSyncStatus == QrSupplyChainSyncStatus.SYNCED
    Surface(
        color = CaGasPureWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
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
                    text = "${batch.referenceNumber} • ${batch.supplierName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = CaGasTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (synced) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                        contentDescription = batch.parsedSyncStatus.label,
                        tint = if (synced) CaGasSuccess else CaGasWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = batch.parsedSyncStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (synced) CaGasSuccess else CaGasWarning
                    )
                }
            }
            Text(
                text = "${batch.categoryName} • ${batch.productName} (${batch.brandName}) • ${batch.conditionStatus}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = CaGasPrimaryBlue
            )
            Text(
                text = "Accepted: ${batch.acceptedCount} • Rejected: ${batch.rejectedCount} • Duplicate: ${batch.duplicateCount}",
                style = MaterialTheme.typography.labelMedium,
                color = CaGasTextPrimary
            )
            if (batch.qrSerialList.isNotEmpty()) {
                Text(
                    text = "QRs: ${batch.qrSerialList.take(6).joinToString(", ")}" +
                        if (batch.qrSerialList.size > 6) " +${batch.qrSerialList.size - 6} more" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = CaGasTextPrimary.copy(alpha = 0.72f)
                )
            }
            Text(
                text = "By ${batch.actorName} • ${dateFmt.format(Date(batch.timestampMs))}",
                style = MaterialTheme.typography.labelSmall,
                color = CaGasTextPrimary.copy(alpha = 0.65f)
            )
        }
    }
}
