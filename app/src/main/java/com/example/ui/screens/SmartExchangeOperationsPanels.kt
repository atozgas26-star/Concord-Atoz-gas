package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.sp
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SmartExchangeDirectSaleEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.DirectSalePaymentMethod
import com.example.data.model.DirectSalePaymentStatus
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.SmartExchangeOperation
import com.example.data.model.UserRole
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch
import java.util.Locale

private enum class SmartGasCategory(val label: String, val tag: String) {
    LPG("LPG GAS", "lpg"),
    INDUSTRIAL("INDUSTRIAL GAS", "industrial"),
    MCG("MCG GAS", "mcg")
}

private fun filterProductsBySmartCategory(
    products: List<ProductEntity>,
    category: SmartGasCategory
): List<ProductEntity> {
    val active = products.filter { it.isActive && it.isCylinderType }.ifEmpty { products.filter { it.isActive } }
    return when (category) {
        SmartGasCategory.LPG -> active.filter { it.category == ProductCategory.COOKING_GAS }
        SmartGasCategory.INDUSTRIAL -> active.filter {
            it.category == ProductCategory.INDUSTRIAL_GAS || it.category == ProductCategory.SMALL_48_CFT
        }
        SmartGasCategory.MCG -> active.filter { it.category == ProductCategory.MCG_CUTTING_GAS }
    }
}

/**
 * Shared Horizontal Operation Switcher allowing both Admin and Staff to switch seamlessly between:
 * 1. Full Cylinder Delivery
 * 2. Empty Cylinder Collection
 * 3. Direct Full Cylinder Sale
 * 4. Old Empty Collection – Customer
 * 5. Store Physical Receive
 */
@Composable
fun SmartExchangeOperationSelectorBar(
    selectedOperation: SmartExchangeOperation,
    pendingStoreReceiveCount: Int,
    onSelectOperation: (SmartExchangeOperation) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SmartExchangeOperation.entries.forEach { op ->
            val isSelected = op == selectedOperation
            val badge = if (op == SmartExchangeOperation.STORE_EMPTY_RECEIVING && pendingStoreReceiveCount > 0) {
                " ($pendingStoreReceiveCount)"
            } else {
                ""
            }
            FilterChip(
                selected = isSelected,
                onClick = { onSelectOperation(op) },
                label = {
                    Text(
                        text = "${op.shortTitle}$badge",
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    val icon = when (op) {
                        SmartExchangeOperation.FULL_CYLINDER_DELIVERY -> Icons.Default.LocalShipping
                        SmartExchangeOperation.EMPTY_CYLINDER_COLLECTION -> Icons.Default.Recycling
                        SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE -> Icons.Default.PointOfSale
                        SmartExchangeOperation.OLD_EMPTY_COLLECTION_CUSTOMER -> Icons.Default.RestoreFromTrash
                        SmartExchangeOperation.STORE_EMPTY_RECEIVING -> Icons.Default.Inventory2
                    }
                    Icon(icon, contentDescription = op.title, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("op_chip_${op.name.lowercase(Locale.US)}")
            )
        }
    }
}

/**
 * Strict Category-Filtered Product Selector (Section 3):
 * Shows ONLY products belonging to the selected category (LPG GAS, INDUSTRIAL GAS, or MCG GAS)
 * so categories and product stock balances are never mixed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartCategoryProductPicker(
    title: String,
    subtitle: String,
    products: List<ProductEntity>,
    selectedProductIds: Set<Long>,
    onToggleProduct: (Long) -> Unit,
    onCategoryChanged: (Set<Long>) -> Unit,
    accentColor: Color,
    tagPrefix: String
) {
    var selectedCategory by remember { mutableStateOf(SmartGasCategory.LPG) }
    val filteredProducts = remember(products, selectedCategory) {
        filterProductsBySmartCategory(products, selectedCategory)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.2.dp,
            if (selectedProductIds.isNotEmpty()) BrandGreenPrimary.copy(alpha = 0.65f) else accentColor.copy(alpha = 0.55f)
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_picker_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 3 Strict Categories: LPG GAS • INDUSTRIAL GAS • MCG GAS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmartGasCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedCategory = cat
                            // Keep only products from already-selected set or allow multi-category selections without mixing UI lists
                            onCategoryChanged(selectedProductIds)
                        },
                        label = {
                            Text(
                                text = cat.label,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_cat_${cat.tag}")
                    )
                }
            }

            if (selectedCategory == SmartGasCategory.LPG) {
                Text(
                    text = "LPG Brands tracked separately via QR identity: Arab Gas • Emirates Gas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Show ONLY products belonging to the selected category
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                filteredProducts.forEach { product ->
                    val isSelected = product.id in selectedProductIds
                    FilterChip(
                        selected = isSelected,
                        onClick = { onToggleProduct(product.id) },
                        label = {
                            Text(
                                text = product.name,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_prod_${product.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun OperationFeedbackBanner(
    feedback: Pair<Boolean, String>?,
    tag: String
) {
    if (feedback == null) return
    val (isSuccess, message) = feedback
    val tint = if (isSuccess) BrandGreenPrimary else BrandRedBright
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                contentDescription = if (isSuccess) "Success" else "Error",
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ScannedQrItemCard(
    item: BatchScanItemResult,
    badgeLabel: String,
    badgeColor: Color,
    onRemove: () -> Unit,
    removeTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = badgeColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.qrCodeId,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = listOf(item.productName, item.brandCompany, item.cylinderSize)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(removeTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove ${item.qrCodeId}",
                    tint = BrandRedBright
                )
            }
        }
    }
}

// =============================================================================
// OPERATION 1: FULL CYLINDER DELIVERY (FULL + CROSS-PRODUCT EMPTY IN ONE TX)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullCylinderDeliveryPanel(
    viewerRole: UserRole,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    assignedVehicleId: Long?,
    knownCustomerNames: List<String>,
    onValidateFullQr: suspend (rawQr: String, selectedProductIds: Set<Long>, alreadyScanned: Set<String>, sourceVehicleId: Long?) -> BatchScanItemResult,
    onValidateEmptyQr: suspend (rawQr: String, selectedProductIds: Set<Long>, alreadyScanned: Set<String>, isOldEmpty: Boolean) -> BatchScanItemResult,
    onCommitDelivery: suspend (
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrIds: List<String>,
        emptyQrIds: List<String>,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult,
    onLogDraftRemoval: (suspend (qrCodeId: String, direction: String, customerName: String, reason: String) -> OperationResult)? = null
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var sourceVehicleId by remember(viewerRole, assignedVehicleId) {
        mutableStateOf(if (viewerRole == UserRole.STAFF) assignedVehicleId else null)
    }

    var selectedFullProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedEmptyProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var fullQrInput by remember { mutableStateOf("") }
    var emptyQrInput by remember { mutableStateOf("") }
    var activeCameraMode by remember { mutableStateOf("NONE") } // NONE, FULL, EMPTY

    val fullItems = remember { mutableStateListOf<BatchScanItemResult>() }
    val emptyItems = remember { mutableStateListOf<BatchScanItemResult>() }

    var fullScanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var emptyScanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var commitFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showReviewSummary by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun scanFull(raw: String) {
        val code = raw.trim()
        if (code.isBlank()) return
        scope.launch {
            val allAlready = (fullItems.map { it.qrCodeId } + emptyItems.map { it.qrCodeId }).toSet()
            val res = onValidateFullQr(code, selectedFullProductIds, allAlready, sourceVehicleId)
            if (res.status == BatchScanStatus.ACCEPTED) {
                fullItems.add(res)
                fullQrInput = ""
                fullScanFeedback = true to "Added Full: ${res.qrCodeId} (${res.productName})"
            } else {
                fullScanFeedback = false to res.reason
            }
        }
    }

    fun scanEmpty(raw: String) {
        val code = raw.trim()
        if (code.isBlank()) return
        scope.launch {
            val allAlready = (fullItems.map { it.qrCodeId } + emptyItems.map { it.qrCodeId }).toSet()
            val res = onValidateEmptyQr(code, selectedEmptyProductIds, allAlready, false)
            if (res.status == BatchScanStatus.ACCEPTED) {
                emptyItems.add(res)
                emptyQrInput = ""
                emptyScanFeedback = true to "Added Empty: ${res.qrCodeId} (${res.productName})"
            } else {
                emptyScanFeedback = false to res.reason
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("full_delivery_panel_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Customer & Source Selection
        item(key = "fd_customer_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "OPERATION 1 • FULL CYLINDER DELIVERY",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = RoyalElectricBlue
                    )
                    Text(
                        text = "Scan Full cylinders delivered AND any Empty cylinders collected (same or different gas product) in ONE atomic transaction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name *") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fd_customer_name_input")
                    )
                    if (knownCustomerNames.isNotEmpty() && customerName.isBlank()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            knownCustomerNames.take(5).forEach { known ->
                                FilterChip(
                                    selected = false,
                                    onClick = { customerName = known },
                                    label = { Text(known, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Customer Phone (Optional)") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fd_customer_phone_input")
                    )

                    if (viewerRole == UserRole.ADMIN) {
                        Text(
                            text = "Dispatch Full Stock Source",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = sourceVehicleId == null,
                                onClick = { sourceVehicleId = null },
                                label = { Text("Main Store") },
                                modifier = Modifier.testTag("fd_source_store")
                            )
                            vehicles.forEach { v ->
                                FilterChip(
                                    selected = sourceVehicleId == v.id,
                                    onClick = { sourceVehicleId = v.id },
                                    label = { Text(v.name) },
                                    modifier = Modifier.testTag("fd_source_vehicle_${v.id}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // STEP A: FULL CYLINDER DELIVERY SECTION
        item(key = "fd_step_a_full") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SmartCategoryProductPicker(
                    title = "STEP A • FULL CYLINDERS TO DELIVER",
                    subtitle = "Select Category & Full Cylinder Product(s), then scan multiple Full QR codes.",
                    products = products,
                    selectedProductIds = selectedFullProductIds,
                    onToggleProduct = { pid ->
                        selectedFullProductIds = if (pid in selectedFullProductIds) {
                            selectedFullProductIds - pid
                        } else {
                            selectedFullProductIds + pid
                        }
                    },
                    onCategoryChanged = {},
                    accentColor = RoyalElectricBlue,
                    tagPrefix = "fd_full"
                )

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Full Cylinders Scanned: ${fullItems.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = RoyalElectricBlue
                            )
                            OutlinedButton(
                                onClick = {
                                    activeCameraMode = if (activeCameraMode == "FULL") "NONE" else "FULL"
                                },
                                enabled = selectedFullProductIds.isNotEmpty(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fd_scan_next_full_btn")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (activeCameraMode == "FULL") "Stop Camera" else "Scan Next Full Cylinder")
                            }
                        }

                        if (activeCameraMode == "FULL" && selectedFullProductIds.isNotEmpty()) {
                            LiveQrCameraScannerBox(
                                accentColor = RoyalElectricBlue,
                                isScanningActive = true,
                                onQrCodeDetected = { scanFull(it) },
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
                                value = fullQrInput,
                                onValueChange = { fullQrInput = it },
                                label = { Text("Scan / Enter Full QR Serial") },
                                singleLine = true,
                                enabled = selectedFullProductIds.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fd_full_qr_input")
                            )
                            Button(
                                onClick = { scanFull(fullQrInput) },
                                enabled = selectedFullProductIds.isNotEmpty() && fullQrInput.isNotBlank(),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("fd_full_qr_add_btn")
                            ) {
                                Text("Add")
                            }
                        }

                        OperationFeedbackBanner(fullScanFeedback, "fd_full_feedback")
                    }
                }
            }
        }

        // STEP B: EMPTY CYLINDER COLLECTION (INSIDE SAME TRANSACTION — CROSS-PRODUCT ALLOWED!)
        item(key = "fd_step_b_empty") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SmartCategoryProductPicker(
                    title = "STEP B • EMPTY CYLINDERS COLLECTED (SAME TRANSACTION)",
                    subtitle = "Optional or different gas product (e.g., Full Oxygen delivered + Empty Nitrogen collected). Never mixes stock balances.",
                    products = products,
                    selectedProductIds = selectedEmptyProductIds,
                    onToggleProduct = { pid ->
                        selectedEmptyProductIds = if (pid in selectedEmptyProductIds) {
                            selectedEmptyProductIds - pid
                        } else {
                            selectedEmptyProductIds + pid
                        }
                    },
                    onCategoryChanged = {},
                    accentColor = BrandGreenPrimary,
                    tagPrefix = "fd_empty"
                )

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Empty Cylinders Scanned: ${emptyItems.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = BrandGreenPrimary
                            )
                            OutlinedButton(
                                onClick = {
                                    activeCameraMode = if (activeCameraMode == "EMPTY") "NONE" else "EMPTY"
                                },
                                enabled = selectedEmptyProductIds.isNotEmpty(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fd_scan_next_empty_btn")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (activeCameraMode == "EMPTY") "Stop Camera" else "Scan Next Empty Cylinder")
                            }
                        }

                        if (activeCameraMode == "EMPTY" && selectedEmptyProductIds.isNotEmpty()) {
                            LiveQrCameraScannerBox(
                                accentColor = BrandGreenPrimary,
                                isScanningActive = true,
                                onQrCodeDetected = { scanEmpty(it) },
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
                                value = emptyQrInput,
                                onValueChange = { emptyQrInput = it },
                                label = { Text("Scan / Enter Empty QR Serial") },
                                singleLine = true,
                                enabled = selectedEmptyProductIds.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fd_empty_qr_input")
                            )
                            Button(
                                onClick = { scanEmpty(emptyQrInput) },
                                enabled = selectedEmptyProductIds.isNotEmpty() && emptyQrInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("fd_empty_qr_add_btn")
                            ) {
                                Text("Add")
                            }
                        }

                        OperationFeedbackBanner(emptyScanFeedback, "fd_empty_feedback")
                    }
                }
            }
        }

        // STEP C: COMBINED DELIVERY / VENDING LIST (SEPARATED FULL DELIVERED & EMPTY COLLECTED)
        item(key = "fd_step_c_combined_list") {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fd_combined_vending_list")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "COMBINED DELIVERY / VENDING LIST",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = DeepNavyText
                        )
                        OutlinedButton(
                            onClick = { showReviewSummary = !showReviewSummary },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fd_review_transaction_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showReviewSummary) "Hide Review" else "Review Transaction")
                        }
                    }

                    // FULL DELIVERED LIST
                    Text(
                        text = "FULL DELIVERED (${fullItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalElectricBlue
                    )
                    if (fullItems.isEmpty()) {
                        Text(
                            text = "No Full cylinders scanned yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        fullItems.forEach { item ->
                            ScannedQrItemCard(
                                item = item,
                                badgeLabel = "FULL DELIVERED",
                                badgeColor = RoyalElectricBlue,
                                onRemove = {
                                    fullItems.remove(item)
                                    scope.launch {
                                        onLogDraftRemoval?.invoke(item.qrCodeId, "FULL", customerName, "Removed incorrect scan before save")
                                    }
                                },
                                removeTag = "fd_remove_full_${item.qrCodeId}"
                            )
                        }
                    }

                    HorizontalDivider()

                    // EMPTY COLLECTED LIST
                    Text(
                        text = "EMPTY COLLECTED (${emptyItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandGreenPrimary
                    )
                    if (emptyItems.isEmpty()) {
                        Text(
                            text = "No Empty cylinders scanned yet (optional if none returned).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        emptyItems.forEach { item ->
                            ScannedQrItemCard(
                                item = item,
                                badgeLabel = "PENDING STORE SCAN",
                                badgeColor = BrandGreenPrimary,
                                onRemove = {
                                    emptyItems.remove(item)
                                    scope.launch {
                                        onLogDraftRemoval?.invoke(item.qrCodeId, "EMPTY", customerName, "Removed incorrect scan before save")
                                    }
                                },
                                removeTag = "fd_remove_empty_${item.qrCodeId}"
                            )
                        }
                    }

                    if (showReviewSummary) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoyalElectricBlue.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fd_review_summary_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Transaction Review", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
                                Text("Customer: ${customerName.ifBlank { "(Enter customer name)" }}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Full Delivered: ${fullItems.size} (${fullItems.groupBy { it.productName }.entries.joinToString { "${it.key} x${it.value.size}" }.ifBlank { "None" }})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Empty Collected: ${emptyItems.size} (${emptyItems.groupBy { it.productName }.entries.joinToString { "${it.key} x${it.value.size}" }.ifBlank { "None" }})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Stock Rule: Full Stock deducts immediately. Collected Empty cylinders move to CUSTOMER_RETURNED_PENDING_STORE and add to Store Empty Stock ONLY after Store physical receipt scan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // STEP D: NOTES, FEEDBACK & SINGLE FINAL CONFIRMATION BUTTON
        item(key = "fd_step_d_confirm_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, CategoryMetallicOrange.copy(alpha = 0.55f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Delivery Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OperationFeedbackBanner(commitFeedback, "fd_commit_feedback")

                    Button(
                        onClick = {
                            if (isSubmitting) return@Button
                            isSubmitting = true
                            commitFeedback = null
                            scope.launch {
                                val res = onCommitDelivery(
                                    customerName,
                                    customerPhone,
                                    selectedFullProductIds,
                                    selectedEmptyProductIds,
                                    fullItems.map { it.qrCodeId },
                                    emptyItems.map { it.qrCodeId },
                                    sourceVehicleId,
                                    notes
                                )
                                isSubmitting = false
                                when (res) {
                                    is OperationResult.Success -> {
                                        commitFeedback = true to res.message
                                        fullItems.clear()
                                        emptyItems.clear()
                                        fullQrInput = ""
                                        emptyQrInput = ""
                                        notes = ""
                                        showReviewSummary = false
                                        activeCameraMode = "NONE"
                                    }
                                    is OperationResult.ValidationError -> {
                                        commitFeedback = false to res.message
                                    }
                                    is OperationResult.InsufficientStock -> {
                                        commitFeedback = false to res.message
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitting && customerName.isNotBlank() && fullItems.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("fd_confirm_save_delivery_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSubmitting) "SAVING DELIVERY..." else "CONFIRM & SAVE DELIVERY",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// OPERATION 2: EMPTY CYLINDER COLLECTION (INDEPENDENT OPERATION)
// =============================================================================

@Composable
fun EmptyCylinderCollectionPanel(
    viewerRole: UserRole,
    products: List<ProductEntity>,
    assignedVehicleId: Long?,
    onValidateEmptyQr: suspend (rawQr: String, selectedProductIds: Set<Long>, alreadyScanned: Set<String>, isOldEmpty: Boolean) -> BatchScanItemResult,
    onCommitEmptyCollection: suspend (
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        emptyQrIds: List<String>,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult
) {
    val scope = rememberCoroutineScope()
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var qrInput by remember { mutableStateOf("") }
    var cameraActive by remember { mutableStateOf(false) }
    val scannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var scanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var commitFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun scanQr(raw: String) {
        val code = raw.trim()
        if (code.isBlank()) return
        scope.launch {
            val res = onValidateEmptyQr(code, selectedProductIds, scannedItems.map { it.qrCodeId }.toSet(), false)
            if (res.status == BatchScanStatus.ACCEPTED) {
                scannedItems.add(res)
                qrInput = ""
                scanFeedback = true to "Scanned Empty: ${res.qrCodeId} (${res.productName})"
            } else {
                scanFeedback = false to res.reason
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("empty_collection_panel_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ec_header") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "OPERATION 2 • EMPTY CYLINDER COLLECTION",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = BrandGreenPrimary
                    )
                    Text(
                        text = "Collect empty cylinders independently. Status becomes CUSTOMER_RETURNED_PENDING_STORE until Store scans & confirms physical receipt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ec_customer_name_input")
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Customer Phone (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "ec_picker") {
            SmartCategoryProductPicker(
                title = "SELECT CATEGORY & EMPTY PRODUCT",
                subtitle = "Only products from the selected category are shown.",
                products = products,
                selectedProductIds = selectedProductIds,
                onToggleProduct = { pid ->
                    selectedProductIds = if (pid in selectedProductIds) selectedProductIds - pid else selectedProductIds + pid
                },
                onCategoryChanged = {},
                accentColor = BrandGreenPrimary,
                tagPrefix = "ec"
            )
        }

        item(key = "ec_scanner") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Collected Empties: ${scannedItems.size}", fontWeight = FontWeight.ExtraBold)
                        OutlinedButton(
                            onClick = { cameraActive = !cameraActive },
                            enabled = selectedProductIds.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (cameraActive) "Stop Camera" else "Live QR Camera")
                        }
                    }
                    if (cameraActive && selectedProductIds.isNotEmpty()) {
                        LiveQrCameraScannerBox(
                            accentColor = BrandGreenPrimary,
                            isScanningActive = true,
                            onQrCodeDetected = { scanQr(it) },
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = qrInput,
                            onValueChange = { qrInput = it },
                            label = { Text("Scan / Enter Empty QR") },
                            singleLine = true,
                            enabled = selectedProductIds.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ec_qr_input")
                        )
                        Button(
                            onClick = { scanQr(qrInput) },
                            enabled = selectedProductIds.isNotEmpty() && qrInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("ec_qr_add_btn")
                        ) {
                            Text("Add")
                        }
                    }
                    OperationFeedbackBanner(scanFeedback, "ec_scan_feedback")

                    scannedItems.forEach { item ->
                        ScannedQrItemCard(
                            item = item,
                            badgeLabel = "PENDING STORE",
                            badgeColor = BrandGreenPrimary,
                            onRemove = { scannedItems.remove(item) },
                            removeTag = "ec_remove_${item.qrCodeId}"
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OperationFeedbackBanner(commitFeedback, "ec_commit_feedback")

                    Button(
                        onClick = {
                            if (isSubmitting) return@Button
                            isSubmitting = true
                            scope.launch {
                                val res = onCommitEmptyCollection(
                                    customerName,
                                    customerPhone,
                                    selectedProductIds,
                                    scannedItems.map { it.qrCodeId },
                                    if (viewerRole == UserRole.STAFF) assignedVehicleId else null,
                                    notes
                                )
                                isSubmitting = false
                                when (res) {
                                    is OperationResult.Success -> {
                                        commitFeedback = true to res.message
                                        scannedItems.clear()
                                        qrInput = ""
                                        notes = ""
                                        cameraActive = false
                                    }
                                    is OperationResult.ValidationError -> commitFeedback = false to res.message
                                    is OperationResult.InsufficientStock -> commitFeedback = false to res.message
                                }
                            }
                        },
                        enabled = !isSubmitting && scannedItems.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("ec_confirm_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSubmitting) "CONFIRMING..." else "CONFIRM EMPTY COLLECTION", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

// =============================================================================
// OPERATION 3: DIRECT FULL CYLINDER SALE – PAID PURCHASE (NO EMPTY RETURN!)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirectFullSalePanel(
    viewerRole: UserRole,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    assignedVehicleId: Long?,
    recentDirectSales: List<SmartExchangeDirectSaleEntity>,
    onValidateFullQr: suspend (rawQr: String, selectedProductIds: Set<Long>, alreadyScanned: Set<String>, sourceVehicleId: Long?) -> BatchScanItemResult,
    onCommitDirectSale: suspend (
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        fullQrIds: List<String>,
        unitSalePrice: Double,
        paymentMethod: DirectSalePaymentMethod,
        paymentStatus: DirectSalePaymentStatus,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult
) {
    val scope = rememberCoroutineScope()
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var unitPriceText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(DirectSalePaymentMethod.CASH) }
    var paymentStatus by remember { mutableStateOf(DirectSalePaymentStatus.PAID) }
    var sourceVehicleId by remember(viewerRole, assignedVehicleId) {
        mutableStateOf(if (viewerRole == UserRole.STAFF) assignedVehicleId else null)
    }

    var selectedProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var qrInput by remember { mutableStateOf("") }
    var cameraActive by remember { mutableStateOf(false) }
    val scannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var scanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var commitFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val unitPrice = unitPriceText.toDoubleOrNull() ?: 0.0
    val totalAmount = unitPrice * scannedItems.size

    fun scanQr(raw: String) {
        val code = raw.trim()
        if (code.isBlank()) return
        scope.launch {
            val res = onValidateFullQr(code, selectedProductIds, scannedItems.map { it.qrCodeId }.toSet(), sourceVehicleId)
            if (res.status == BatchScanStatus.ACCEPTED) {
                scannedItems.add(res)
                qrInput = ""
                scanFeedback = true to "Verified for Direct Sale: ${res.qrCodeId} (${res.productName})"
            } else {
                scanFeedback = false to res.reason
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_sale_panel_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ds_header") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "OPERATION 3 • DIRECT FULL CYLINDER SALE",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = CategoryMetallicOrange
                    )
                    Text(
                        text = "Direct paid purchase (NOT an exchange). Transfers cylinder ownership to customer, marks SOLD_TO_CUSTOMER, and creates ZERO empty return.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Buyer Customer Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ds_customer_name_input")
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Customer Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (viewerRole == UserRole.ADMIN) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = sourceVehicleId == null,
                                onClick = { sourceVehicleId = null },
                                label = { Text("Main Store") }
                            )
                            vehicles.forEach { v ->
                                FilterChip(
                                    selected = sourceVehicleId == v.id,
                                    onClick = { sourceVehicleId = v.id },
                                    label = { Text(v.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "ds_picker") {
            SmartCategoryProductPicker(
                title = "SELECT CATEGORY & FULL CYLINDER PRODUCT",
                subtitle = "Scan available Full cylinders to sell directly.",
                products = products,
                selectedProductIds = selectedProductIds,
                onToggleProduct = { pid ->
                    selectedProductIds = if (pid in selectedProductIds) selectedProductIds - pid else selectedProductIds + pid
                },
                onCategoryChanged = {},
                accentColor = CategoryMetallicOrange,
                tagPrefix = "ds"
            )
        }

        item(key = "ds_scanner_and_payment") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cylinders to Sell: ${scannedItems.size}", fontWeight = FontWeight.ExtraBold)
                        OutlinedButton(
                            onClick = { cameraActive = !cameraActive },
                            enabled = selectedProductIds.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (cameraActive) "Stop Camera" else "Scan Full QR")
                        }
                    }
                    if (cameraActive && selectedProductIds.isNotEmpty()) {
                        LiveQrCameraScannerBox(
                            accentColor = CategoryMetallicOrange,
                            isScanningActive = true,
                            onQrCodeDetected = { scanQr(it) },
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = qrInput,
                            onValueChange = { qrInput = it },
                            label = { Text("Scan / Enter Full QR Serial") },
                            singleLine = true,
                            enabled = selectedProductIds.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ds_qr_input")
                        )
                        Button(
                            onClick = { scanQr(qrInput) },
                            enabled = selectedProductIds.isNotEmpty() && qrInput.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("ds_qr_add_btn")
                        ) {
                            Text("Add")
                        }
                    }
                    OperationFeedbackBanner(scanFeedback, "ds_scan_feedback")

                    scannedItems.forEach { item ->
                        ScannedQrItemCard(
                            item = item,
                            badgeLabel = "DIRECT SALE",
                            badgeColor = CategoryMetallicOrange,
                            onRemove = { scannedItems.remove(item) },
                            removeTag = "ds_remove_${item.qrCodeId}"
                        )
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Unit Sale Price (AED) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ds_unit_price_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CategoryMetallicOrange.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ds_total_amount_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TOTAL SALE AMOUNT", fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = String.format(Locale.US, "AED %.2f", totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = CategoryMetallicOrange
                            )
                        }
                    }

                    Text("Payment Method", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DirectSalePaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method.label) },
                                modifier = Modifier.testTag("ds_pay_method_${method.name.lowercase(Locale.US)}")
                            )
                        }
                    }

                    Text("Payment Status", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DirectSalePaymentStatus.entries.forEach { status ->
                            FilterChip(
                                selected = paymentStatus == status,
                                onClick = { paymentStatus = status },
                                label = { Text(status.label) },
                                modifier = Modifier.testTag("ds_pay_status_${status.name.lowercase(Locale.US)}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Sale Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OperationFeedbackBanner(commitFeedback, "ds_commit_feedback")

                    Button(
                        onClick = {
                            if (isSubmitting) return@Button
                            isSubmitting = true
                            scope.launch {
                                val res = onCommitDirectSale(
                                    customerName,
                                    customerPhone,
                                    selectedProductIds,
                                    scannedItems.map { it.qrCodeId },
                                    unitPrice,
                                    paymentMethod,
                                    paymentStatus,
                                    sourceVehicleId,
                                    notes
                                )
                                isSubmitting = false
                                when (res) {
                                    is OperationResult.Success -> {
                                        commitFeedback = true to res.message
                                        scannedItems.clear()
                                        qrInput = ""
                                        unitPriceText = ""
                                        notes = ""
                                        cameraActive = false
                                    }
                                    is OperationResult.ValidationError -> commitFeedback = false to res.message
                                    is OperationResult.InsufficientStock -> commitFeedback = false to res.message
                                }
                            }
                        },
                        enabled = !isSubmitting && customerName.isNotBlank() && scannedItems.isNotEmpty() && unitPrice > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("ds_confirm_sale_btn")
                    ) {
                        Icon(Icons.Default.PointOfSale, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSubmitting) "SAVING SALE..." else "CONFIRM SALE", fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        if (recentDirectSales.isNotEmpty()) {
            item(key = "ds_history_card") {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "RECENT DIRECT FULL CYLINDER SALES (${recentDirectSales.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        recentDirectSales.take(10).forEach { sale ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${sale.transactionId} • ${sale.customerName}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "${sale.productName} x${sale.quantity} • AED ${String.format(Locale.US, "%.2f", sale.totalAmount)} • ${sale.paymentMethod} (${sale.paymentStatus})",
                                        style = MaterialTheme.typography.bodySmall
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

// =============================================================================
// OPERATION 4: OLD EMPTY COLLECTION – CUSTOMER (COMPLETELY SEPARATE OPERATION)
// =============================================================================

@Composable
fun OldEmptyCustomerPanel(
    products: List<ProductEntity>,
    oldEmptyHistory: List<OldEmptyCollectionEntity>,
    onValidateOldEmptyQr: suspend (rawQr: String, selectedProductIds: Set<Long>, alreadyScanned: Set<String>, isOldEmpty: Boolean) -> BatchScanItemResult,
    onCommitOldEmpty: suspend (
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        oldEmptyQrIds: List<String>,
        notes: String
    ) -> OperationResult
) {
    val scope = rememberCoroutineScope()
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var qrInput by remember { mutableStateOf("") }
    var cameraActive by remember { mutableStateOf(false) }
    val scannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var scanFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var commitFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun scanQr(raw: String) {
        val code = raw.trim()
        if (code.isBlank()) return
        scope.launch {
            val res = onValidateOldEmptyQr(code, selectedProductIds, scannedItems.map { it.qrCodeId }.toSet(), true)
            if (res.status == BatchScanStatus.ACCEPTED) {
                scannedItems.add(res)
                qrInput = ""
                scanFeedback = true to "Scanned Old Empty: ${res.qrCodeId} (${res.productName})"
            } else {
                scanFeedback = false to res.reason
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("old_empty_panel_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "oe_header") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "OPERATION 4 • OLD EMPTY COLLECTION – CUSTOMER",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF9D174D)
                    )
                    Text(
                        text = "Dedicated separate operation for customer Old Empty cylinders. Marks CUSTOMER_OLD_EMPTY_COLLECTED — Store Empty Stock updates ONLY after Store physical receipt scan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("oe_customer_name_input")
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Customer Phone (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "oe_picker") {
            SmartCategoryProductPicker(
                title = "SELECT CATEGORY & OLD EMPTY PRODUCT",
                subtitle = "Scan customer Old Empty cylinder QRs independently from regular exchanges.",
                products = products,
                selectedProductIds = selectedProductIds,
                onToggleProduct = { pid ->
                    selectedProductIds = if (pid in selectedProductIds) selectedProductIds - pid else selectedProductIds + pid
                },
                onCategoryChanged = {},
                accentColor = Color(0xFF9D174D),
                tagPrefix = "oe"
            )
        }

        item(key = "oe_scanner") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Old Empties Scanned: ${scannedItems.size}", fontWeight = FontWeight.ExtraBold)
                        OutlinedButton(
                            onClick = { cameraActive = !cameraActive },
                            enabled = selectedProductIds.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (cameraActive) "Stop Camera" else "Live QR Camera")
                        }
                    }
                    if (cameraActive && selectedProductIds.isNotEmpty()) {
                        LiveQrCameraScannerBox(
                            accentColor = Color(0xFF9D174D),
                            isScanningActive = true,
                            onQrCodeDetected = { scanQr(it) },
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = qrInput,
                            onValueChange = { qrInput = it },
                            label = { Text("Scan / Enter Old Empty QR") },
                            singleLine = true,
                            enabled = selectedProductIds.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("oe_qr_input")
                        )
                        Button(
                            onClick = { scanQr(qrInput) },
                            enabled = selectedProductIds.isNotEmpty() && qrInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9D174D)),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("oe_qr_add_btn")
                        ) {
                            Text("Add")
                        }
                    }
                    OperationFeedbackBanner(scanFeedback, "oe_scan_feedback")

                    scannedItems.forEach { item ->
                        ScannedQrItemCard(
                            item = item,
                            badgeLabel = "OLD EMPTY PENDING",
                            badgeColor = Color(0xFF9D174D),
                            onRemove = { scannedItems.remove(item) },
                            removeTag = "oe_remove_${item.qrCodeId}"
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OperationFeedbackBanner(commitFeedback, "oe_commit_feedback")

                    Button(
                        onClick = {
                            if (isSubmitting) return@Button
                            isSubmitting = true
                            scope.launch {
                                val res = onCommitOldEmpty(
                                    customerName,
                                    customerPhone,
                                    selectedProductIds,
                                    scannedItems.map { it.qrCodeId },
                                    notes
                                )
                                isSubmitting = false
                                when (res) {
                                    is OperationResult.Success -> {
                                        commitFeedback = true to res.message
                                        scannedItems.clear()
                                        qrInput = ""
                                        notes = ""
                                        cameraActive = false
                                    }
                                    is OperationResult.ValidationError -> commitFeedback = false to res.message
                                    is OperationResult.InsufficientStock -> commitFeedback = false to res.message
                                }
                            }
                        },
                        enabled = !isSubmitting && scannedItems.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9D174D)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("oe_confirm_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSubmitting) "SAVING..." else "CONFIRM OLD EMPTY COLLECTION", fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        if (oldEmptyHistory.isNotEmpty()) {
            item(key = "oe_history") {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "OLD EMPTY COLLECTION HISTORY (${oldEmptyHistory.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        oldEmptyHistory.take(10).forEach { rec ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${rec.qrCodeId} • ${rec.productName} • ${rec.sourceCustomerName}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "Status: ${rec.verificationStatus} • Collected by ${rec.staffName}",
                                        style = MaterialTheme.typography.bodySmall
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

// =============================================================================
// STORE PHYSICAL RECEIVE PANEL (TRANSITIONS PENDING / OLD EMPTIES -> STORE_EMPTY_RECEIVED ONCE)
// =============================================================================

@Composable
fun StorePhysicalReceivePanel(
    pendingStoreReceives: List<PendingEmptyReturnEntity>,
    oldEmptyCollections: List<OldEmptyCollectionEntity>,
    onConfirmStoreReceiveQr: suspend (rawQr: String, notes: String) -> OperationResult
) {
    val scope = rememberCoroutineScope()
    var qrInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var cameraActive by remember { mutableStateOf(false) }
    var receiveFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val pendingOldEmpties = remember(oldEmptyCollections) {
        oldEmptyCollections.filter { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" }
    }

    fun submitReceive(raw: String) {
        val code = raw.trim()
        if (code.isBlank() || isSubmitting) return
        isSubmitting = true
        scope.launch {
            val res = onConfirmStoreReceiveQr(code, notes)
            isSubmitting = false
            when (res) {
                is OperationResult.Success -> {
                    receiveFeedback = true to res.message
                    qrInput = ""
                }
                is OperationResult.ValidationError -> receiveFeedback = false to res.message
                is OperationResult.InsufficientStock -> receiveFeedback = false to res.message
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("store_receive_panel_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sr_scanner_card") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "STORE PHYSICAL EMPTY RECEIVE SCAN",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = BrandGreenPrimary
                    )
                    Text(
                        text = "Scan physically returned or Old Empty cylinders at Store. Each QR updates Store Empty Stock EXACTLY ONCE and blocks duplicate receipt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { cameraActive = !cameraActive },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (cameraActive) "Stop Camera" else "Open Store Receive Camera")
                    }
                    if (cameraActive) {
                        LiveQrCameraScannerBox(
                            accentColor = BrandGreenPrimary,
                            isScanningActive = true,
                            onQrCodeDetected = { submitReceive(it) },
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = qrInput,
                            onValueChange = { qrInput = it },
                            label = { Text("Scan / Enter Empty QR to Receive") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sr_qr_input")
                        )
                        Button(
                            onClick = { submitReceive(qrInput) },
                            enabled = !isSubmitting && qrInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("sr_confirm_receive_btn")
                        ) {
                            Text("Receive")
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Store Receipt Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OperationFeedbackBanner(receiveFeedback, "sr_receive_feedback")
                }
            }
        }

        item(key = "sr_pending_returns") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PENDING RETURNED EMPTIES (${pendingStoreReceives.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalElectricBlue
                    )
                    if (pendingStoreReceives.isEmpty()) {
                        Text(
                            text = "No returned empty cylinders awaiting Store receipt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pendingStoreReceives.forEach { hold ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RoyalElectricBlue.copy(alpha = 0.08f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(hold.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                                        Text("${hold.productName} • ${hold.customerName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(
                                        onClick = { submitReceive(hold.qrCodeId) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("sr_receive_btn_${hold.qrCodeId}")
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Confirm")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "sr_pending_old_empties") {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PENDING OLD EMPTIES – CUSTOMER (${pendingOldEmpties.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF9D174D)
                    )
                    if (pendingOldEmpties.isEmpty()) {
                        Text(
                            text = "No customer Old Empty cylinders awaiting Store receipt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pendingOldEmpties.forEach { old ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF9D174D).copy(alpha = 0.08f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(old.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                                        Text("${old.productName} • ${old.sourceCustomerName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(
                                        onClick = { submitReceive(old.qrCodeId) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("sr_receive_old_btn_${old.qrCodeId}")
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Confirm")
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
