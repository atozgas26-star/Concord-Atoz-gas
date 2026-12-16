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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ManualComplaintReplacementEntity
import com.example.data.local.ManualCustomerExchangeEntity
import com.example.data.local.ManualCustomerPendingEntity
import com.example.data.local.ManualPendingClearanceEntity
import com.example.data.local.ManualQuarantineStockEntity
import com.example.data.local.ManualTripEntity
import com.example.data.local.ManualVehicleTransferEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.repository.CustomerPendingAllocationInput
import com.example.data.repository.ManualTripInput
import com.example.data.repository.ManualTripLineInput
import com.example.ui.components.DateSelectorBar

@Composable
fun ManualTripsPanel(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    activeProducts: List<ProductEntity>,
    trips: List<ManualTripEntity>,
    isBusy: Boolean,
    onCreateTrip: (ManualTripInput, () -> Unit) -> Unit,
    onDeleteTrip: (Long, String) -> Unit
) {
    var shiftLabel by remember { mutableStateOf("MORNING") }
    var selectedStaffId by remember(staffList) { mutableStateOf(staffList.firstOrNull()?.id ?: 0L) }
    val matchedVeh = vehicles.firstOrNull { it.staffUserId == selectedStaffId && it.isActive }
        ?: vehicles.firstOrNull { it.isActive }
    var selectedVehicleId by remember(matchedVeh) { mutableStateOf(matchedVeh?.id ?: 0L) }
    val fullInputs = remember { mutableStateMapOf<Long, String>() }
    val emptyInputs = remember { mutableStateMapOf<Long, String>() }
    var remarks by remember { mutableStateOf("") }

    val parsedLines = activeProducts.mapNotNull { p ->
        val f = fullInputs[p.id]?.toIntOrNull() ?: 0
        val e = emptyInputs[p.id]?.toIntOrNull() ?: 0
        if (f > 0 || e > 0) ManualTripLineInput(p.id, f, e) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("manual_trips_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "mt_header") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Unlimited Manual Trips (Morning / Afternoon / Evening)", fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Saving a trip keeps the day open for unlimited additional trips until Night Final Closing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MORNING", "AFTERNOON", "EVENING").forEach { sh ->
                            FilterChip(
                                selected = shiftLabel == sh,
                                onClick = { shiftLabel = sh },
                                label = { Text(sh) },
                                modifier = Modifier.height(48.dp).testTag("manual_trip_shift_${sh.lowercase()}")
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { st ->
                            FilterChip(
                                selected = selectedStaffId == st.id,
                                onClick = {
                                    selectedStaffId = st.id
                                    vehicles.firstOrNull { it.staffUserId == st.id && it.isActive }?.let { selectedVehicleId = it.id }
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

        items(activeProducts, key = { it.id }) { prod ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1.3f)) {
                        Text(prod.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text(prod.category.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = fullInputs[prod.id] ?: "",
                        onValueChange = { fullInputs[prod.id] = it.filter(Char::isDigit).take(5) },
                        label = { Text("Full") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = emptyInputs[prod.id] ?: "",
                        onValueChange = { emptyInputs[prod.id] = it.filter(Char::isDigit).take(5) },
                        label = { Text("Empty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }

        item(key = "mt_save") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it.take(240) },
                    label = { Text("Trip Remarks") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !isBusy && selectedStaffId > 0L && selectedVehicleId > 0L && parsedLines.isNotEmpty(),
                    onClick = {
                        onCreateTrip(
                            ManualTripInput(
                                businessDate = businessDate,
                                shiftLabel = shiftLabel,
                                staffId = selectedStaffId,
                                vehicleId = selectedVehicleId,
                                lines = parsedLines,
                                remarks = remarks
                            )
                        ) {
                            fullInputs.clear()
                            emptyInputs.clear()
                            remarks = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("manual_trip_save_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save $shiftLabel Trip (${parsedLines.size} item${if (parsedLines.size == 1) "" else "s"})", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        items(trips.filter { !it.isDeleted }, key = { it.id }) { trip ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${trip.tripReference} • ${trip.shiftLabel} • ${trip.staffName}", fontWeight = FontWeight.Bold)
                        Text("${trip.businessDate} (${trip.vehicleName}) | Full=${trip.totalFullLoaded}, Empty=${trip.totalEmptyReturned}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteTrip(trip.id, "Admin trip delete") }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Trip", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun ManualPendingFifoPanel(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    activeProducts: List<ProductEntity>,
    pendings: List<ManualCustomerPendingEntity>,
    clearances: List<ManualPendingClearanceEntity>,
    isBusy: Boolean,
    onConfirmReturnAndPendingFifo: (String, Long, Long, Long, Int, Int, List<CustomerPendingAllocationInput>, Boolean, String, () -> Unit) -> Unit,
    onSettlePendingFifo: (String, Long, Long, Long, Int, String, () -> Unit) -> Unit
) {
    var selectedStaffId by remember(staffList) { mutableStateOf(staffList.firstOrNull()?.id ?: 0L) }
    val matchedVeh = vehicles.firstOrNull { it.staffUserId == selectedStaffId && it.isActive }
        ?: vehicles.firstOrNull { it.isActive }
    var selectedVehicleId by remember(matchedVeh) { mutableStateOf(matchedVeh?.id ?: 0L) }
    var selectedProductId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var productMenuOpen by remember { mutableStateOf(false) }

    var expectedText by remember { mutableStateOf("") }
    var returnedText by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var markUnresolved by remember { mutableStateOf(false) }
    var confirmShortage by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }

    val expQty = expectedText.toIntOrNull() ?: 0
    val retQty = returnedText.toIntOrNull() ?: 0
    val shortage = (expQty - retQty).coerceAtLeast(0)
    val selectedProd = activeProducts.firstOrNull { it.id == selectedProductId }
    val openFifo = remember(pendings) {
        pendings
            .filter { it.remainingQty > 0 && it.status in setOf("PENDING", "PARTIALLY_CLEARED", "UNRESOLVED") }
            .sortedWith(compareBy<ManualCustomerPendingEntity>({ it.createdAtMs }, { it.id }))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("manual_fifo_pending_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "mfifo_form") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Empty Return Shortage & Strict FIFO Clearance", fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Only physically returned empties enter Manual Store Empty. Shortages create FIFO Pending without inflating Store Empty.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { st ->
                            FilterChip(
                                selected = selectedStaffId == st.id,
                                onClick = {
                                    selectedStaffId = st.id
                                    vehicles.firstOrNull { it.staffUserId == st.id && it.isActive }?.let { selectedVehicleId = it.id }
                                },
                                label = { Text(st.displayName) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { productMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(selectedProd?.name ?: "Select Product", fontWeight = FontWeight.Bold)
                        }
                        DropdownMenu(expanded = productMenuOpen, onDismissRequest = { productMenuOpen = false }) {
                            activeProducts.forEach { p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                    selectedProductId = p.id
                                    productMenuOpen = false
                                })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = expectedText,
                            onValueChange = { expectedText = it.filter(Char::isDigit).take(5) },
                            label = { Text("Expected Empty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("fifo_expected_empty_input")
                        )
                        OutlinedTextField(
                            value = returnedText,
                            onValueChange = { returnedText = it.filter(Char::isDigit).take(5) },
                            label = { Text("Returned Empty *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("fifo_returned_empty_input")
                        )
                    }
                    if (shortage > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF3C7),
                            modifier = Modifier.fillMaxWidth().testTag("empty_shortage_warning_banner")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFF92400E))
                                    Text("Return Shortage Warning: $shortage empty short", fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                                }
                                OutlinedTextField(
                                    value = customerName,
                                    onValueChange = { customerName = it.take(80) },
                                    label = { Text("Customer Name (or check Unresolved)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("fifo_shortage_customer_input")
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = markUnresolved, onCheckedChange = { markUnresolved = it })
                                    Text("Mark as Unresolved Pending", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = confirmShortage, onCheckedChange = { confirmShortage = it })
                                    Text("Confirm Empty Shortage ($shortage)", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it.take(200) },
                        label = { Text("Remarks") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val canSubmit = !isBusy && selectedStaffId > 0L && selectedVehicleId > 0L && selectedProductId > 0L &&
                        (retQty > 0 || shortage > 0) &&
                        (shortage == 0 || (confirmShortage && (markUnresolved || customerName.isNotBlank())))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = canSubmit,
                            onClick = {
                                val allocs = if (shortage > 0) {
                                    listOf(CustomerPendingAllocationInput(customerName, shortage, markUnresolved))
                                } else emptyList()
                                onConfirmReturnAndPendingFifo(
                                    businessDate, selectedStaffId, selectedVehicleId, selectedProductId,
                                    expQty, retQty, allocs, shortage == 0 || confirmShortage, remarks
                                ) {
                                    expectedText = ""
                                    returnedText = ""
                                    customerName = ""
                                    markUnresolved = false
                                    confirmShortage = false
                                    remarks = ""
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("manual_fifo_confirm_btn")
                        ) { Text("Confirm Return & FIFO", fontWeight = FontWeight.Bold) }
                        if (shortage == 0 && retQty > 0) {
                            OutlinedButton(
                                enabled = !isBusy && selectedStaffId > 0L && selectedVehicleId > 0L && selectedProductId > 0L,
                                onClick = {
                                    onSettlePendingFifo(businessDate, selectedStaffId, selectedVehicleId, selectedProductId, retQty, remarks) {
                                        returnedText = ""
                                        remarks = ""
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) { Text("Quick FIFO Settle") }
                        }
                    }
                }
            }
        }

        item(key = "mfifo_q_hdr") {
            Text("FIFO Pending Queue (${openFifo.size} open)", fontWeight = FontWeight.ExtraBold)
        }
        items(openFifo, key = { it.id }) { p ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${p.businessDate} • ${p.customerName} [${p.status}]", fontWeight = FontWeight.Bold)
                    Text("${p.staffName} • ${p.productName} | Orig=${p.originalQty}, Cleared=${p.clearedQty}, Rem=${p.remainingQty}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (clearances.isNotEmpty()) {
            item(key = "mfifo_clr_hdr") {
                Text("Recent FIFO Clearances (${clearances.size})", fontWeight = FontWeight.Bold)
            }
            items(clearances.take(15), key = { it.id }) { clr ->
                Text(
                    text = "${clr.businessDate} • ${clr.productName} • ${clr.clearanceType}: Cleared=${clr.clearedQty}, Extra=${clr.extraEmptyQty} (${clr.customerName})",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun ManualExceptionsPanel(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    vehicles: List<VehicleEntity>,
    activeProducts: List<ProductEntity>,
    transfers: List<ManualVehicleTransferEntity>,
    exchanges: List<ManualCustomerExchangeEntity>,
    complaints: List<ManualComplaintReplacementEntity>,
    quarantineStock: List<ManualQuarantineStockEntity>,
    isBusy: Boolean,
    onCreateV2VTransfer: (String, Long, Long, Long, Int, Int, String, () -> Unit) -> Unit,
    onDeleteV2VTransfer: (Long, String) -> Unit,
    onCreateExchange: (String, String, Long, String, Int, Long, String, Int, Boolean, String, () -> Unit) -> Unit,
    onDeleteExchange: (Long, String) -> Unit,
    onCreateComplaint: (String, String, Long, Int, String, String, Long?, Int, String, Long?, String, () -> Unit) -> Unit,
    onDeleteComplaint: (Long, String) -> Unit
) {
    var modeIdx by remember { mutableStateOf(0) } // 0 = V2V, 1 = Exchange, 2 = Complaint
    val activeVehs = vehicles.filter { it.isActive }
    var srcVehId by remember(activeVehs) { mutableStateOf(activeVehs.firstOrNull()?.id ?: 0L) }
    var dstVehId by remember(activeVehs) { mutableStateOf(activeVehs.drop(1).firstOrNull()?.id ?: activeVehs.firstOrNull()?.id ?: 0L) }
    var prodId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var delProdId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var prodMenuOpen by remember { mutableStateOf(false) }
    var delProdMenuOpen by remember { mutableStateOf(false) }

    var qtyA by remember { mutableStateOf("") }
    var qtyB by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var reasonText by remember { mutableStateOf("") }
    var recStatus by remember { mutableStateOf("EMPTY") }
    var delStatus by remember { mutableStateOf("FULL") }
    var bucket by remember { mutableStateOf("COMPLAINT") }
    var showExchangeMismatchDialog by remember { mutableStateOf(false) }

    val selectedProd = activeProducts.firstOrNull { it.id == prodId }
    val selectedDelProd = activeProducts.firstOrNull { it.id == delProdId }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("manual_exceptions_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "mex_tabs") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("V2V Transfer", "Gas Exchange", "Complaint / Quarantine").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = modeIdx == idx,
                            onClick = { modeIdx = idx },
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        if (modeIdx == 0) {
            item(key = "mex_v2v") {
                Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Manual Vehicle-to-Vehicle Transfer", fontWeight = FontWeight.ExtraBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeVehs.forEach { v ->
                                FilterChip(selected = srcVehId == v.id, onClick = { srcVehId = v.id }, label = { Text("From ${v.name}") }, modifier = Modifier.height(48.dp))
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeVehs.forEach { v ->
                                FilterChip(selected = dstVehId == v.id, onClick = { dstVehId = v.id }, label = { Text("To ${v.name}") }, modifier = Modifier.height(48.dp))
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text(selectedProd?.name ?: "Select Product")
                            }
                            DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                                activeProducts.forEach { p ->
                                    DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyA, onValueChange = { qtyA = it.filter(Char::isDigit).take(5) }, label = { Text("Full Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = qtyB, onValueChange = { qtyB = it.filter(Char::isDigit).take(5) }, label = { Text("Empty Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = reasonText, onValueChange = { reasonText = it.take(180) }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            enabled = !isBusy && srcVehId != dstVehId && ((qtyA.toIntOrNull() ?: 0) > 0 || (qtyB.toIntOrNull() ?: 0) > 0),
                            onClick = {
                                onCreateV2VTransfer(businessDate, srcVehId, dstVehId, prodId, qtyA.toIntOrNull() ?: 0, qtyB.toIntOrNull() ?: 0, reasonText) {
                                    qtyA = ""; qtyB = ""; reasonText = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Transfer Vehicle Stock") }
                    }
                }
            }
            items(transfers.filter { !it.isDeleted }, key = { it.id }) { tr ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${tr.transferRef}: ${tr.sourceVehicleName} -> ${tr.destVehicleName}", fontWeight = FontWeight.Bold)
                            Text("${tr.productName} | Full=${tr.fullQty}, Empty=${tr.emptyQty}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onDeleteV2VTransfer(tr.id, "Admin delete") }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Transfer", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        } else if (modeIdx == 1) {
            item(key = "mex_exch") {
                Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Customer Gas Type Exchange", fontWeight = FontWeight.ExtraBold)
                        OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Box {
                            OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Received: ${selectedProd?.name ?: "Select"} ($recStatus)")
                            }
                            DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                                activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false }) }
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { delProdMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Delivered: ${selectedDelProd?.name ?: "Select"} ($delStatus)")
                            }
                            DropdownMenu(expanded = delProdMenuOpen, onDismissRequest = { delProdMenuOpen = false }) {
                                activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { delProdId = p.id; delProdMenuOpen = false }) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyA, onValueChange = { qtyA = it.filter(Char::isDigit).take(5) }, label = { Text("Rec Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = qtyB, onValueChange = { qtyB = it.filter(Char::isDigit).take(5) }, label = { Text("Del Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        }
                        val rq = qtyA.toIntOrNull() ?: 0
                        val dq = qtyB.toIntOrNull() ?: 0
                        val hasMismatch = prodId != delProdId || rq != dq
                        Button(
                            enabled = !isBusy && customerName.isNotBlank() && rq > 0 && dq > 0,
                            onClick = {
                                if (hasMismatch) {
                                    showExchangeMismatchDialog = true
                                } else {
                                    onCreateExchange(businessDate, customerName, prodId, recStatus, rq, delProdId, delStatus, dq, true, reasonText) {
                                        customerName = ""; qtyA = ""; qtyB = ""; reasonText = ""
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save Gas Exchange")
                        }
                    }
                }
            }
            items(exchanges.filter { !it.isDeleted }, key = { it.id }) { ex ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${ex.exchangeRef} • ${ex.customerName}", fontWeight = FontWeight.Bold)
                            Text("In: ${ex.receivedProductName} (${ex.receivedStatus})×${ex.receivedQty} -> Out: ${ex.deliveredProductName} (${ex.deliveredStatus})×${ex.deliveredQty}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onDeleteExchange(ex.id, "Admin delete") }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Exchange", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        } else {
            item(key = "mex_comp") {
                Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Complaint / Quarantine / Damaged Replacement", fontWeight = FontWeight.ExtraBold)
                        Text("Defective returns enter isolated Quarantine Stock — NEVER reusable Store Empty.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("COMPLAINT", "QUARANTINE", "DAMAGED").forEach { b ->
                                FilterChip(selected = bucket == b, onClick = { bucket = b }, label = { Text(b) }, modifier = Modifier.height(48.dp))
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Defective Gas: ${selectedProd?.name ?: "Select"}")
                            }
                            DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                                activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false }) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyA, onValueChange = { qtyA = it.filter(Char::isDigit).take(5) }, label = { Text("Defective Qty *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = qtyB, onValueChange = { qtyB = it.filter(Char::isDigit).take(5) }, label = { Text("Replace Full Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = reasonText, onValueChange = { reasonText = it.take(180) }, label = { Text("Defect / Complaint Reason *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        val dq = qtyA.toIntOrNull() ?: 0
                        val repQ = qtyB.toIntOrNull() ?: 0
                        Button(
                            enabled = !isBusy && customerName.isNotBlank() && dq > 0 && reasonText.isNotBlank(),
                            onClick = {
                                onCreateComplaint(
                                    businessDate, customerName, prodId, dq, reasonText, bucket,
                                    if (repQ > 0) prodId else null, repQ, "STORE", null, reasonText
                                ) {
                                    customerName = ""; qtyA = ""; qtyB = ""; reasonText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Record $bucket Return & Isolate") }
                    }
                }
            }
            if (quarantineStock.any { it.quantity > 0 }) {
                item(key = "mex_quar_summary") {
                    Text(
                        text = "Isolated Quarantine Balances: " + quarantineStock.filter { it.quantity > 0 }.joinToString { "${it.bucket}:${it.productName}=${it.quantity}" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            items(complaints.filter { !it.isDeleted }, key = { it.id }) { cmp ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${cmp.complaintRef} [${cmp.quarantineBucket}] • ${cmp.customerName}", fontWeight = FontWeight.Bold)
                            Text("${cmp.returnedProductName} × ${cmp.returnedQty} | Repl=${cmp.replacementQty} (${cmp.fulfillmentStatus})", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onDeleteComplaint(cmp.id, "Admin delete") }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Complaint", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showExchangeMismatchDialog) {
        val rq = qtyA.toIntOrNull() ?: 0
        val dq = qtyB.toIntOrNull() ?: 0
        AlertDialog(
            onDismissRequest = { showExchangeMismatchDialog = false },
            title = { Text("Confirm Gas Type / Qty Mismatch", fontWeight = FontWeight.Bold) },
            text = {
                Text("Received ${selectedProd?.name} ($recStatus)×$rq differs from Delivered ${selectedDelProd?.name} ($delStatus)×$dq. Confirm mismatch?")
            },
            confirmButton = {
                Button(onClick = {
                    showExchangeMismatchDialog = false
                    onCreateExchange(businessDate, customerName, prodId, recStatus, rq, delProdId, delStatus, dq, true, reasonText) {
                        customerName = ""; qtyA = ""; qtyB = ""; reasonText = ""
                    }
                }) { Text("Confirm Mismatch") }
            },
            dismissButton = { TextButton(onClick = { showExchangeMismatchDialog = false }) { Text("Cancel") } }
        )
    }
}
