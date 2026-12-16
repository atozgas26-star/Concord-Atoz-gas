package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.data.local.ManualFinalClosingEntity
import com.example.data.local.ManualOpeningStockSnapshotEntity
import com.example.data.local.ManualPurchaseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.repository.ExpectedClosingSummary
import com.example.data.repository.ManualPurchaseInput
import com.example.ui.components.DateSelectorBar
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ManualPurchasePanel(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    activeProducts: List<ProductEntity>,
    suppliers: List<SupplierEntity>,
    purchases: List<ManualPurchaseEntity>,
    isBusy: Boolean,
    onRecordPurchase: (ManualPurchaseInput, () -> Unit) -> Unit,
    onUpdatePurchase: (Long, String, String, Long, String, Int, Double, String, String, () -> Unit) -> Unit,
    onDeletePurchase: (Long, String) -> Unit
) {
    var supplierName by remember { mutableStateOf(suppliers.firstOrNull { it.isActive }?.companyName ?: "") }
    var supplierDropdownOpen by remember { mutableStateOf(false) }
    var invoiceNumber by remember { mutableStateOf("") }
    var selectedProductId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var productDropdownOpen by remember { mutableStateOf(false) }
    var conditionStatus by remember { mutableStateOf("FULL") }
    var qtyText by remember { mutableStateOf("") }
    var unitCostText by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    var editingPurchase by remember { mutableStateOf<ManualPurchaseEntity?>(null) }
    var deletingPurchase by remember { mutableStateOf<ManualPurchaseEntity?>(null) }
    var deleteReason by remember { mutableStateOf("") }

    val selectedProduct = activeProducts.firstOrNull { it.id == selectedProductId }
    val parsedQty = qtyText.toIntOrNull() ?: 0
    val parsedCost = unitCostText.toDoubleOrNull() ?: 0.0
    val totalAed = parsedQty * parsedCost

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("manual_purchase_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "mpur_form") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Manual Purchase Department (Manual Mode Ledger)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Updates Manual Store Full/Empty Stock only — never mixed with QR Store stock.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = supplierName,
                            onValueChange = { supplierName = it.take(100) },
                            label = { Text("Supplier Name *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("manual_purchase_supplier_input")
                        )
                        if (suppliers.any { it.isActive }) {
                            Box {
                                OutlinedButton(
                                    onClick = { supplierDropdownOpen = true },
                                    modifier = Modifier.height(52.dp)
                                ) { Text("Pick") }
                                DropdownMenu(
                                    expanded = supplierDropdownOpen,
                                    onDismissRequest = { supplierDropdownOpen = false }
                                ) {
                                    suppliers.filter { it.isActive }.forEach { sup ->
                                        DropdownMenuItem(
                                            text = { Text(sup.companyName) },
                                            onClick = {
                                                supplierName = sup.companyName
                                                supplierDropdownOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { invoiceNumber = it.take(64) },
                        label = { Text("Invoice # / Ref") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_purchase_invoice_input")
                    )

                    Box {
                        OutlinedButton(
                            onClick = { productDropdownOpen = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("manual_purchase_product_btn")
                        ) {
                            Text(
                                text = selectedProduct?.let { "Gas Product: ${it.name} (${it.cylinderSizeKg})" }
                                    ?: "Select Gas Product",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        DropdownMenu(
                            expanded = productDropdownOpen,
                            onDismissRequest = { productDropdownOpen = false }
                        ) {
                            activeProducts.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} (${p.category.shortCode})") },
                                    onClick = {
                                        selectedProductId = p.id
                                        productDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("FULL" to "Full Cylinders", "EMPTY" to "Empty Cylinders").forEach { (code, label) ->
                            FilterChip(
                                selected = conditionStatus == code,
                                onClick = { conditionStatus = code },
                                label = { Text(label) },
                                modifier = Modifier.height(48.dp).testTag("manual_purchase_status_${code.lowercase()}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it.filter(Char::isDigit).take(6) },
                            label = { Text("Qty *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("manual_purchase_qty_input")
                        )
                        OutlinedTextField(
                            value = unitCostText,
                            onValueChange = { unitCostText = it.take(10) },
                            label = { Text("Unit Cost (AED)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("manual_purchase_cost_input")
                        )
                    }

                    Text(
                        text = "Total Cost: AED ${String.format(Locale.US, "%.2f", totalAed)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it.take(250) },
                        label = { Text("Remarks (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = !isBusy && supplierName.isNotBlank() && selectedProduct != null && parsedQty > 0,
                        onClick = {
                            onRecordPurchase(
                                ManualPurchaseInput(
                                    businessDate = businessDate,
                                    supplierName = supplierName,
                                    invoiceNumber = invoiceNumber,
                                    productId = selectedProductId,
                                    conditionStatus = conditionStatus,
                                    quantity = parsedQty,
                                    unitCostAed = parsedCost,
                                    totalAmountAed = totalAed,
                                    remarks = remarks
                                )
                            ) {
                                qtyText = ""
                                unitCostText = ""
                                invoiceNumber = ""
                                remarks = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("manual_purchase_save_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Manual Purchase", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item(key = "mpur_list_hdr") {
            Text(
                text = "Manual Purchase Ledger (${purchases.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold
            )
        }

        items(purchases, key = { it.id }) { p ->
            Card(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${p.purchaseRef} • ${p.supplierName}", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${p.businessDate} | ${p.productName} (${p.conditionStatus}) × ${p.quantity} | AED ${String.format(Locale.US, "%.2f", p.totalAmountAed)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (p.invoiceNumber.isNotBlank()) {
                            Text("Inv: ${p.invoiceNumber}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = { editingPurchase = p }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Manual Purchase")
                    }
                    IconButton(onClick = {
                        deleteReason = ""
                        deletingPurchase = p
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Manual Purchase", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    editingPurchase?.let { pur ->
        var edQty by remember(pur.id) { mutableStateOf(pur.quantity.toString()) }
        var edCost by remember(pur.id) { mutableStateOf(pur.unitCostAed.toString()) }
        var edStatus by remember(pur.id) { mutableStateOf(pur.conditionStatus) }
        var edReason by remember(pur.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editingPurchase = null },
            title = { Text("Edit ${pur.purchaseRef}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("FULL", "EMPTY").forEach { code ->
                            FilterChip(
                                selected = edStatus == code,
                                onClick = { edStatus = code },
                                label = { Text(code) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = edQty,
                        onValueChange = { edQty = it.filter(Char::isDigit).take(6) },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = edCost,
                        onValueChange = { edCost = it.take(10) },
                        label = { Text("Unit Cost (AED)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = edReason,
                        onValueChange = { edReason = it.take(160) },
                        label = { Text("Audit Reason") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = (edQty.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        onUpdatePurchase(
                            pur.id,
                            pur.supplierName,
                            pur.invoiceNumber,
                            pur.productId,
                            edStatus,
                            edQty.toIntOrNull() ?: pur.quantity,
                            edCost.toDoubleOrNull() ?: pur.unitCostAed,
                            pur.remarks,
                            edReason.ifBlank { "Admin edit" }
                        ) { editingPurchase = null }
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { editingPurchase = null }) { Text("Cancel") } }
        )
    }

    deletingPurchase?.let { pur ->
        AlertDialog(
            onDismissRequest = { deletingPurchase = null },
            title = { Text("Delete ${pur.purchaseRef}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reverses ${pur.quantity} × ${pur.productName} (${pur.conditionStatus}) from Manual Store Stock.")
                    OutlinedTextField(
                        value = deleteReason,
                        onValueChange = { deleteReason = it.take(160) },
                        label = { Text("Reason") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePurchase(pur.id, deleteReason.ifBlank { "Admin delete" })
                        deletingPurchase = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.height(48.dp)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingPurchase = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ManualOpeningAndClosingPanel(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    activeProducts: List<ProductEntity>,
    closings: List<ManualFinalClosingEntity>,
    isBusy: Boolean,
    onLoadOrCarryForwardOpening: suspend (String, Long, Long) -> List<ManualOpeningStockSnapshotEntity>,
    onSaveOpeningOverride: (String, Long, Long, Long, Int, Int, String, () -> Unit) -> Unit,
    onComputeExpectedClosing: suspend (String, Long, Long) -> ExpectedClosingSummary?,
    onConfirmNightFinalClosing: (String, Long, Long, Int, Int, String, String, () -> Unit) -> Unit,
    onRevokeFinalClosing: (Long, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedStaffId by remember(staffList) { mutableStateOf(staffList.firstOrNull()?.id ?: 0L) }
    val matchedVehicle = vehicles.firstOrNull { it.staffUserId == selectedStaffId && it.isActive }
        ?: vehicles.firstOrNull { it.isActive }
    var selectedVehicleId by remember(matchedVehicle) { mutableStateOf(matchedVehicle?.id ?: 0L) }

    var openingSnapshots by remember { mutableStateOf<List<ManualOpeningStockSnapshotEntity>>(emptyList()) }
    var expectedClosing by remember { mutableStateOf<ExpectedClosingSummary?>(null) }
    var physicalFullText by remember { mutableStateOf("") }
    var physicalEmptyText by remember { mutableStateOf("") }
    var correctionReason by remember { mutableStateOf("") }
    var approvalNotes by remember { mutableStateOf("") }
    var editingSnapshot by remember { mutableStateOf<ManualOpeningStockSnapshotEntity?>(null) }

    LaunchedEffect(businessDate, selectedStaffId, selectedVehicleId) {
        if (selectedStaffId > 0L && selectedVehicleId > 0L) {
            openingSnapshots = onLoadOrCarryForwardOpening(businessDate, selectedStaffId, selectedVehicleId)
            val exp = onComputeExpectedClosing(businessDate, selectedStaffId, selectedVehicleId)
            expectedClosing = exp
            if (exp != null) {
                physicalFullText = exp.expectedFull.toString()
                physicalEmptyText = exp.expectedEmpty.toString()
            }
        }
    }

    val activeClosingForSelection = closings.firstOrNull {
        !it.isDeleted && it.businessDate == businessDate && it.staffId == selectedStaffId && it.vehicleId == selectedVehicleId
    }
    val physFull = physicalFullText.toIntOrNull() ?: 0
    val physEmpty = physicalEmptyText.toIntOrNull() ?: 0
    val expFull = expectedClosing?.expectedFull ?: 0
    val expEmpty = expectedClosing?.expectedEmpty ?: 0
    val hasVariance = physFull != expFull || physEmpty != expEmpty

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("manual_opening_and_closing_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "moc_selectors") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Staff & Vehicle Selection", fontWeight = FontWeight.ExtraBold)
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { st ->
                            FilterChip(
                                selected = selectedStaffId == st.id,
                                onClick = {
                                    selectedStaffId = st.id
                                    vehicles.firstOrNull { it.staffUserId == st.id && it.isActive }?.let {
                                        selectedVehicleId = it.id
                                    }
                                },
                                label = { Text(st.displayName) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        vehicles.filter { it.isActive }.forEach { v ->
                            FilterChip(
                                selected = selectedVehicleId == v.id,
                                onClick = { selectedVehicleId = v.id },
                                label = { Text(v.name) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "moc_opening_section") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF1570EF).copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("1. Staff Opening Stock (Auto Carry-Forward)", fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "Total Full: ${openingSnapshots.sumOf { it.openingFull }} | Total Empty: ${openingSnapshots.sumOf { it.openingEmpty }} | Unresolved Pending: ${openingSnapshots.sumOf { it.unresolvedPendingQty }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                if (selectedStaffId > 0L && selectedVehicleId > 0L) {
                                    openingSnapshots = onLoadOrCarryForwardOpening(businessDate, selectedStaffId, selectedVehicleId)
                                }
                            }
                        }) {
                            Icon(Icons.Default.Autorenew, contentDescription = "Refresh Carry Forward")
                        }
                    }
                    val nonZeroOrFirst = openingSnapshots.filter {
                        it.openingFull > 0 || it.openingEmpty > 0 || it.unresolvedPendingQty > 0
                    }.ifEmpty { openingSnapshots.take(4) }
                    nonZeroOrFirst.forEach { snap ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${snap.productName}: ${snap.openingFull}F / ${snap.openingEmpty}E" +
                                    if (snap.unresolvedPendingQty > 0) " (Pend:${snap.unresolvedPendingQty})" else "",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { editingSnapshot = snap }) {
                                Icon(Icons.Default.Edit, contentDescription = "Override Opening for ${snap.productName}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (activeProducts.isNotEmpty() && openingSnapshots.size > 4) {
                        Text(
                            text = "Showing key lines (${openingSnapshots.size} total active products tracked).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "moc_final_closing") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.2.dp, Color(0xFF0E8A4E).copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("2. Night Final Closing (Admin Approval)", fontWeight = FontWeight.ExtraBold)
                    if (activeClosingForSelection != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF3C7),
                            modifier = Modifier.fillMaxWidth().testTag("manual_closing_locked_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "Already Closed", tint = Color(0xFF92400E))
                                Text(
                                    text = "Duplicate Closing Blocked: ${activeClosingForSelection.closingRef} already approved for $businessDate. Carry Forward -> ${activeClosingForSelection.carriedForwardNextDate}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "System Expected Closing: Full = $expFull, Empty = $expEmpty, Unresolved Pending = ${expectedClosing?.unresolvedPendingQty ?: 0}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = physicalFullText,
                                onValueChange = { physicalFullText = it.filter(Char::isDigit).take(6) },
                                label = { Text("Physical Full *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("closing_physical_full_input")
                            )
                            OutlinedTextField(
                                value = physicalEmptyText,
                                onValueChange = { physicalEmptyText = it.filter(Char::isDigit).take(6) },
                                label = { Text("Physical Empty *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("closing_physical_empty_input")
                            )
                        }
                        if (hasVariance) {
                            val shortF = (expFull - physFull).coerceAtLeast(0)
                            val excessF = (physFull - expFull).coerceAtLeast(0)
                            val shortE = (expEmpty - physEmpty).coerceAtLeast(0)
                            val excessE = (physEmpty - expEmpty).coerceAtLeast(0)
                            Text(
                                text = "Variance Detected -> Shortage: ${shortF}F/${shortE}E | Excess: ${excessF}F/${excessE}E (Reason required)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            OutlinedTextField(
                                value = correctionReason,
                                onValueChange = { correctionReason = it.take(200) },
                                label = { Text("Correction / Variance Reason *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("closing_correction_reason_input")
                            )
                        }
                        OutlinedTextField(
                            value = approvalNotes,
                            onValueChange = { approvalNotes = it.take(200) },
                            label = { Text("Night Closing Approval Notes") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = !isBusy && selectedStaffId > 0L && selectedVehicleId > 0L && (!hasVariance || correctionReason.isNotBlank()),
                            onClick = {
                                onConfirmNightFinalClosing(
                                    businessDate, selectedStaffId, selectedVehicleId, physFull, physEmpty, approvalNotes, correctionReason
                                ) {
                                    correctionReason = ""
                                    approvalNotes = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E8A4E)),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("confirm_night_final_closing_btn")
                        ) {
                            Text("Confirm Night Final Closing & Carry Forward", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        items(closings.filter { !it.isDeleted }, key = { it.id }) { cls ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${cls.closingRef} • ${cls.staffName} (${cls.businessDate})", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Expected: ${cls.expectedFull}F/${cls.expectedEmpty}E | Physical: ${cls.physicalFull}F/${cls.physicalEmpty}E -> Next: ${cls.carriedForwardNextDate}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = { onRevokeFinalClosing(cls.id, "Admin revoked closing") }) {
                        Icon(Icons.Default.Delete, contentDescription = "Revoke Final Closing", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    editingSnapshot?.let { snap ->
        var edFull by remember(snap.id) { mutableStateOf(snap.openingFull.toString()) }
        var edEmpty by remember(snap.id) { mutableStateOf(snap.openingEmpty.toString()) }
        var edReason by remember(snap.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editingSnapshot = null },
            title = { Text("Adjust Opening: ${snap.productName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = edFull,
                        onValueChange = { edFull = it.filter(Char::isDigit).take(6) },
                        label = { Text("Opening Full") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = edEmpty,
                        onValueChange = { edEmpty = it.filter(Char::isDigit).take(6) },
                        label = { Text("Opening Empty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = edReason,
                        onValueChange = { edReason = it.take(160) },
                        label = { Text("Reason") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveOpeningOverride(
                            snap.businessDate,
                            snap.staffId,
                            snap.vehicleId,
                            snap.productId,
                            edFull.toIntOrNull() ?: 0,
                            edEmpty.toIntOrNull() ?: 0,
                            edReason.ifBlank { "Admin opening override" }
                        ) {
                            editingSnapshot = null
                            scope.launch {
                                openingSnapshots = onLoadOrCarryForwardOpening(businessDate, selectedStaffId, selectedVehicleId)
                            }
                        }
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save Opening") }
            },
            dismissButton = { TextButton(onClick = { editingSnapshot = null }) { Text("Cancel") } }
        )
    }
}
