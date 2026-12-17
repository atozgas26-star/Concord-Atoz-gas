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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ManualAllowedExchangeComboEntity
import com.example.data.local.ManualComplaintReplacementEntity
import com.example.data.local.ManualCustomerExchangeEntity
import com.example.data.local.ManualCustomerPendingEntity
import com.example.data.local.ManualOldEmptyCollectionEntity
import com.example.data.local.ManualPendingClearanceEntity
import com.example.data.local.ManualQuarantineStockEntity
import com.example.data.local.ManualTripEntity
import com.example.data.local.ManualTripItemEntity
import com.example.data.local.ManualVehicleComplaintStockEntity
import com.example.data.local.ManualVehicleTransferEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.repository.CustomerPendingAllocationInput
import com.example.data.repository.ManualTripInput
import com.example.data.repository.ManualTripLineInput
import com.example.ui.components.DateSelectorBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val COMPLAINT_REASON_PRESETS = listOf("No Gas", "Gas Leakage", "Damaged Cylinder", "Other")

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
    onDeleteTrip: (Long, String) -> Unit,
    isAdmin: Boolean = true,
    tripItems: List<ManualTripItemEntity> = emptyList(),
    onUpdateTrip: (
        tripId: Long,
        updatedLines: List<ManualTripLineInput>,
        newRemarks: String,
        correctionReason: String,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onToggleProductManualTrip: (productId: Long, enabled: Boolean) -> Unit = { _, _ -> }
) {
    var selectedStaffId by remember(staffList) { mutableStateOf(staffList.firstOrNull()?.id ?: 0L) }
    val matchedVeh = vehicles.firstOrNull { it.staffUserId == selectedStaffId && it.isActive }
        ?: vehicles.firstOrNull { it.isActive }
    var selectedVehicleId by remember(matchedVeh) { mutableStateOf(matchedVeh?.id ?: 0L) }
    var selectedCategoryName by remember { mutableStateOf<String?>(null) }
    var showCustomizeProducts by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<ManualTripEntity?>(null) }

    val fullInputs = remember { mutableStateMapOf<Long, String>() }
    val emptyInputs = remember { mutableStateMapOf<Long, String>() }
    var remarks by remember { mutableStateOf("") }

    val nextTripNumber = remember(trips, businessDate, selectedStaffId, selectedVehicleId) {
        val maxExisting = trips
            .filter {
                !it.isDeleted &&
                    it.businessDate == businessDate &&
                    it.staffId == selectedStaffId &&
                    it.vehicleId == selectedVehicleId
            }
            .maxOfOrNull { it.tripNumber } ?: 0
        maxExisting + 1
    }

    val visibleProducts = remember(activeProducts, isAdmin, selectedCategoryName) {
        activeProducts
            .filter { it.isActive && (isAdmin || it.enabledInManualTrips) }
            .filter { selectedCategoryName == null || it.category.displayName == selectedCategoryName }
    }

    val categoryLabels = remember(activeProducts) {
        activeProducts.filter { it.isActive }.map { it.category.displayName }.distinct()
    }

    val parsedLines = activeProducts.mapNotNull { p ->
        val f = fullInputs[p.id]?.toIntOrNull() ?: 0
        val e = emptyInputs[p.id]?.toIntOrNull() ?: 0
        if (f > 0 || e > 0) ManualTripLineInput(p.id, f, e) else null
    }

    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("manual_trips_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "mt_header") {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sequential Manual Trips", fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "Unload Empties to Store & Load Full Cylinders. Unlimited daily trips.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0B63CE),
                            modifier = Modifier.testTag("manual_trip_next_badge")
                        ) {
                            Text(
                                text = "Next: Trip $nextTripNumber",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vehicles.filter { it.isActive }.forEach { v ->
                            FilterChip(
                                selected = selectedVehicleId == v.id,
                                onClick = { selectedVehicleId = v.id },
                                label = { Text(v.name) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryName == null,
                            onClick = { selectedCategoryName = null },
                            label = { Text("All Categories") },
                            modifier = Modifier.height(48.dp)
                        )
                        categoryLabels.forEach { catName ->
                            FilterChip(
                                selected = selectedCategoryName == catName,
                                onClick = {
                                    selectedCategoryName = if (selectedCategoryName == catName) null else catName
                                },
                                label = { Text(catName) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    if (isAdmin) {
                        OutlinedButton(
                            onClick = { showCustomizeProducts = !showCustomizeProducts },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("manual_trip_customize_products_btn"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (showCustomizeProducts) {
                                    "Hide Staff Product Visibility Customization"
                                } else {
                                    "Customize Staff Trip Products (${activeProducts.count { it.enabledInManualTrips }}/${activeProducts.size} Enabled)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (isAdmin && showCustomizeProducts) {
            item(key = "mt_customize_card") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0A4DA2).copy(alpha = 0.06f)),
                    border = BorderStroke(1.dp, Color(0xFF0A4DA2).copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("manual_trip_customize_panel")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Admin: Enable / Disable Products Shown to Staff in Manual Trips",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0A4DA2)
                        )
                        activeProducts.filter { it.isActive }.forEach { prod ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(prod.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                    Text(prod.category.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = prod.enabledInManualTrips,
                                    onCheckedChange = { checked -> onToggleProductManualTrip(prod.id, checked) },
                                    modifier = Modifier.testTag("trip_product_toggle_${prod.id}")
                                )
                            }
                        }
                    }
                }
            }
        }

        items(visibleProducts, key = { it.id }) { prod ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1.25f)) {
                        Text(prod.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = buildString {
                                append(prod.category.displayName)
                                if (!prod.enabledInManualTrips) append(" • Hidden from Staff")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!prod.enabledInManualTrips) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = emptyInputs[prod.id] ?: "",
                        onValueChange = { emptyInputs[prod.id] = it.filter(Char::isDigit).take(5) },
                        label = { Text("Empty Unload") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("trip_empty_unload_${prod.id}")
                    )
                    OutlinedTextField(
                        value = fullInputs[prod.id] ?: "",
                        onValueChange = { fullInputs[prod.id] = it.filter(Char::isDigit).take(5) },
                        label = { Text("Full Load") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("trip_full_load_${prod.id}")
                    )
                }
            }
        }

        item(key = "mt_save") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it.take(240) },
                    label = { Text("Trip Remarks (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !isBusy && selectedStaffId > 0L && selectedVehicleId > 0L && parsedLines.isNotEmpty(),
                    onClick = {
                        onCreateTrip(
                            ManualTripInput(
                                businessDate = businessDate,
                                shiftLabel = "TRIP_$nextTripNumber",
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
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("manual_trip_save_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Save Trip $nextTripNumber (${parsedLines.size} item${if (parsedLines.size == 1) "" else "s"})",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        item(key = "mt_hist_hdr") {
            Text(
                text = "Saved Trip History (${trips.count { !it.isDeleted }})",
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall
            )
        }

        items(trips.filter { !it.isDeleted }, key = { it.id }) { trip ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Trip ${trip.tripNumber} • ${trip.tripReference} [${trip.saveStatus}]",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${trip.businessDate} ${timeFmt.format(Date(trip.createdAtMs))} • ${trip.staffName} (${trip.vehicleName})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Empty Unloaded: ${trip.totalEmptyReturned} • Full Loaded: ${trip.totalFullLoaded} • By: ${trip.createdByRole}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0A4DA2),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { editingTrip = trip },
                            modifier = Modifier.testTag("edit_trip_btn_${trip.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Trip", tint = Color(0xFF0B63CE))
                        }
                        IconButton(
                            onClick = { onDeleteTrip(trip.id, "Admin trip delete") },
                            modifier = Modifier.testTag("delete_trip_btn_${trip.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Trip", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    editingTrip?.let { trip ->
        val existingItems = remember(trip.id, tripItems) {
            tripItems.filter { it.tripId == trip.id && it.isActive }
        }
        EditManualTripDialog(
            trip = trip,
            existingItems = existingItems,
            activeProducts = activeProducts,
            onDismiss = { editingTrip = null },
            onSave = { updatedLines, newRemarks, reason ->
                onUpdateTrip(trip.id, updatedLines, newRemarks, reason) {
                    editingTrip = null
                }
            }
        )
    }
}

@Composable
private fun EditManualTripDialog(
    trip: ManualTripEntity,
    existingItems: List<ManualTripItemEntity>,
    activeProducts: List<ProductEntity>,
    onDismiss: () -> Unit,
    onSave: (lines: List<ManualTripLineInput>, remarks: String, reason: String) -> Unit
) {
    val fullEdits = remember(trip.id, existingItems) {
        mutableStateMapOf<Long, String>().apply {
            existingItems.forEach { if (it.fullLoadedQty > 0) put(it.productId, it.fullLoadedQty.toString()) }
        }
    }
    val emptyEdits = remember(trip.id, existingItems) {
        mutableStateMapOf<Long, String>().apply {
            existingItems.forEach { if (it.emptyReturnedQty > 0) put(it.productId, it.emptyReturnedQty.toString()) }
        }
    }
    var remarks by remember(trip.id) { mutableStateOf(trip.remarks) }
    var correctionReason by remember(trip.id) { mutableStateOf("") }

    val candidateProducts = remember(activeProducts, existingItems) {
        val ids = (existingItems.map { it.productId } + activeProducts.map { it.id }).toSet()
        activeProducts.filter { it.id in ids }
    }
    val updatedLines = candidateProducts.mapNotNull { prod ->
        val f = fullEdits[prod.id]?.toIntOrNull() ?: 0
        val e = emptyEdits[prod.id]?.toIntOrNull() ?: 0
        if (f > 0 || e > 0) ManualTripLineInput(prod.id, f, e) else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("edit_manual_trip_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Edit Trip ${trip.tripNumber} (${trip.tripReference})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0A4DA2)
                )
                Text(
                    text = "${trip.staffName} • ${trip.vehicleName} • ${trip.businessDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                candidateProducts.forEach { prod ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(prod.name, modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = emptyEdits[prod.id] ?: "",
                            onValueChange = { emptyEdits[prod.id] = it.filter(Char::isDigit).take(5) },
                            label = { Text("Empty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                        OutlinedTextField(
                            value = fullEdits[prod.id] ?: "",
                            onValueChange = { fullEdits[prod.id] = it.filter(Char::isDigit).take(5) },
                            label = { Text("Full") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it.take(240) },
                    label = { Text("Trip Remarks") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = correctionReason,
                    onValueChange = { correctionReason = it.take(200) },
                    label = { Text("Audit Correction Reason *") },
                    placeholder = { Text("Why is this trip being edited?") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_trip_reason_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Cancel") }
                    Button(
                        enabled = updatedLines.isNotEmpty() && correctionReason.isNotBlank(),
                        onClick = { onSave(updatedLines, remarks, correctionReason) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("edit_trip_save_btn")
                    ) { Text("Save Audit Edit", fontWeight = FontWeight.Bold) }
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
    onDeleteComplaint: (Long, String) -> Unit,
    staffUsers: List<UserAccountEntity> = emptyList(),
    vehicleComplaintStock: List<ManualVehicleComplaintStockEntity> = emptyList(),
    allowedExchangeCombos: List<ManualAllowedExchangeComboEntity> = emptyList(),
    oldEmptyCollections: List<ManualOldEmptyCollectionEntity> = emptyList(),
    onRecordStaffComplaintReturn: (String, Long, Long, String, Long, Int, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onApproveStoreComplaintReplacement: (Long, Long?, Int?, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onCreateCrossCategoryExchange: (String, Long, Long, String, Long, Int, Long, Int, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onSaveAllowedExchangeCombo: (Long, Long, Boolean, () -> Unit) -> Unit = { _, _, _, _ -> },
    onDeleteAllowedExchangeCombo: (Long) -> Unit = {},
    onRecordOldEmptyCollection: (String, Long, Long, Long, Int, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteOldEmptyCollection: (Long, String) -> Unit = { _, _ -> }
) {
    var modeIdx by remember { mutableStateOf(0) } // 0 = V2V, 1 = Cross Exchange, 2 = 2-Step Complaint, 3 = Old Empty
    val activeVehs = vehicles.filter { it.isActive }
    var selectedStaffId by remember(staffUsers) { mutableStateOf(staffUsers.firstOrNull()?.id ?: 0L) }
    var srcVehId by remember(activeVehs) { mutableStateOf(activeVehs.firstOrNull()?.id ?: 0L) }
    var dstVehId by remember(activeVehs) { mutableStateOf(activeVehs.drop(1).firstOrNull()?.id ?: activeVehs.firstOrNull()?.id ?: 0L) }
    var prodId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var delProdId by remember(activeProducts) { mutableStateOf(activeProducts.drop(1).firstOrNull()?.id ?: activeProducts.firstOrNull()?.id ?: 0L) }
    var prodMenuOpen by remember { mutableStateOf(false) }
    var delProdMenuOpen by remember { mutableStateOf(false) }
    var showRuleConfig by remember { mutableStateOf(false) }

    var qtyA by remember { mutableStateOf("") }
    var qtyB by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var reasonText by remember { mutableStateOf("") }
    var selectedReasonPreset by remember { mutableStateOf(COMPLAINT_REASON_PRESETS.first()) }
    var comboFullProdId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var comboEmptyProdId by remember(activeProducts) { mutableStateOf(activeProducts.drop(1).firstOrNull()?.id ?: activeProducts.firstOrNull()?.id ?: 0L) }
    var comboFullMenuOpen by remember { mutableStateOf(false) }
    var comboEmptyMenuOpen by remember { mutableStateOf(false) }

    val selectedProd = activeProducts.firstOrNull { it.id == prodId }
    val selectedDelProd = activeProducts.firstOrNull { it.id == delProdId }
    val selectedComboFull = activeProducts.firstOrNull { it.id == comboFullProdId }
    val selectedComboEmpty = activeProducts.firstOrNull { it.id == comboEmptyProdId }
    val pendingComplaints = remember(complaints) {
        complaints.filter { !it.isDeleted && !it.receivedAtStore }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("manual_exceptions_panel"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "mex_tabs") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "V2V Transfer",
                        "Cross Exchange",
                        "Complaint (${pendingComplaints.size})",
                        "Old Empty"
                    ).forEachIndexed { idx, label ->
                        FilterChip(
                            selected = modeIdx == idx,
                            onClick = { modeIdx = idx },
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp).testTag("mex_subtab_$idx")
                        )
                    }
                }
            }
        }

        when (modeIdx) {
            0 -> {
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
            }

            1 -> {
                item(key = "mex_cross_exch") {
                    Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.35f))) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Cross-Category Full-to-Empty Exchange", fontWeight = FontWeight.ExtraBold)
                                TextButton(onClick = { showRuleConfig = !showRuleConfig }) {
                                    Text(if (showRuleConfig) "Hide Rules" else "Allowed Rules (${allowedExchangeCombos.count { it.isEnabled }})")
                                }
                            }
                            Text(
                                text = "Give Full of Product A & receive Empty of Product B cleanly in Vehicle Stock (e.g., Oxygen Full 1 ↔ Nitrogen Empty 1).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                staffUsers.forEach { st ->
                                    FilterChip(
                                        selected = selectedStaffId == st.id,
                                        onClick = {
                                            selectedStaffId = st.id
                                            activeVehs.firstOrNull { it.staffUserId == st.id }?.let { srcVehId = it.id }
                                        },
                                        label = { Text(st.displayName) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeVehs.forEach { v ->
                                    FilterChip(selected = srcVehId == v.id, onClick = { srcVehId = v.id }, label = { Text(v.name) }, modifier = Modifier.height(48.dp))
                                }
                            }

                            OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Box {
                                OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text("Full Product Given: ${selectedProd?.name ?: "Select"}")
                                }
                                DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                                    activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false }) }
                                }
                            }
                            Box {
                                OutlinedButton(onClick = { delProdMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text("Empty Product Received: ${selectedDelProd?.name ?: "Select"}")
                                }
                                DropdownMenu(expanded = delProdMenuOpen, onDismissRequest = { delProdMenuOpen = false }) {
                                    activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { delProdId = p.id; delProdMenuOpen = false }) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = qtyA, onValueChange = { qtyA = it.filter(Char::isDigit).take(5) }, label = { Text("Full Given Qty *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = qtyB, onValueChange = { qtyB = it.filter(Char::isDigit).take(5) }, label = { Text("Empty Recd Qty *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            val fgq = qtyA.toIntOrNull() ?: 0
                            val erq = qtyB.toIntOrNull() ?: 0
                            Button(
                                enabled = !isBusy && selectedStaffId > 0L && srcVehId > 0L && prodId != delProdId && fgq > 0 && erq > 0,
                                onClick = {
                                    onCreateCrossCategoryExchange(
                                        businessDate, selectedStaffId, srcVehId,
                                        customerName.ifBlank { "Customer Exchange" },
                                        prodId, fgq, delProdId, erq, reasonText
                                    ) {
                                        customerName = ""; qtyA = ""; qtyB = ""; reasonText = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_save_cross_exchange_btn")
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save Cross-Category Exchange", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (showRuleConfig) {
                    item(key = "mex_combo_rules") {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A4DA2).copy(alpha = 0.06f)),
                            border = BorderStroke(1.dp, Color(0xFF0A4DA2).copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("allowed_exchange_combos_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Admin: Allowed Full ↔ Empty Exchange Combinations", fontWeight = FontWeight.ExtraBold, color = Color(0xFF0A4DA2))
                                Box {
                                    OutlinedButton(onClick = { comboFullMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text("Rule Full Given: ${selectedComboFull?.name ?: "Select"}")
                                    }
                                    DropdownMenu(expanded = comboFullMenuOpen, onDismissRequest = { comboFullMenuOpen = false }) {
                                        activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { comboFullProdId = p.id; comboFullMenuOpen = false }) }
                                    }
                                }
                                Box {
                                    OutlinedButton(onClick = { comboEmptyMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text("Rule Empty Received: ${selectedComboEmpty?.name ?: "Select"}")
                                    }
                                    DropdownMenu(expanded = comboEmptyMenuOpen, onDismissRequest = { comboEmptyMenuOpen = false }) {
                                        activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { comboEmptyProdId = p.id; comboEmptyMenuOpen = false }) }
                                    }
                                }
                                Button(
                                    enabled = comboFullProdId != comboEmptyProdId,
                                    onClick = { onSaveAllowedExchangeCombo(comboFullProdId, comboEmptyProdId, true) {} },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Allow Exchange Combination")
                                }
                                allowedExchangeCombos.forEach { combo ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${combo.fullProductName} (Full) ↔ ${combo.emptyProductName} (Empty)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Switch(
                                            checked = combo.isEnabled,
                                            onCheckedChange = { enabled ->
                                                onSaveAllowedExchangeCombo(combo.fullProductId, combo.emptyProductId, enabled) {}
                                            }
                                        )
                                        IconButton(onClick = { onDeleteAllowedExchangeCombo(combo.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Rule", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                items(exchanges.filter { !it.isDeleted }, key = { it.id }) { ex ->
                    Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${ex.exchangeRef} • ${ex.customerName} [${ex.vehicleName.ifBlank { ex.exchangeScope }}]", fontWeight = FontWeight.Bold)
                                Text("Full Out: ${ex.deliveredProductName}×${ex.deliveredQty} | Empty In: ${ex.receivedProductName}×${ex.receivedQty}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDeleteExchange(ex.id, "Admin delete") }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Exchange", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            2 -> {
                if (pendingComplaints.isNotEmpty()) {
                    item(key = "mex_comp_pending_hdr") {
                        Text(
                            text = "Step 2 (Admin): Pending Store Replacements (${pendingComplaints.size})",
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    items(pendingComplaints, key = { "pend_cmp_${it.id}" }) { cmp ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("pending_complaint_card_${cmp.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${cmp.complaintRef} • ${cmp.customerName} (${cmp.vehicleName})",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF991B1B)
                                )
                                Text(
                                    text = "Staff: ${cmp.staffName} • ${cmp.returnedQty} × ${cmp.returnedProductName} • Reason: ${cmp.complaintReason}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Button(
                                    enabled = !isBusy,
                                    onClick = { onApproveStoreComplaintReplacement(cmp.id, null, null, "Store received & replaced") {} },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("approve_complaint_replacement_btn_${cmp.id}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Receive at Store & Issue Full Replacement", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item(key = "mex_comp_step1_form") {
                    Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Step 1: Log Defective / Complaint Cylinder Return", fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "Goes to Vehicle Complaint Stock (never Normal Empty). Normal Store Empty stays unchanged after Store Replacement approval.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                staffUsers.forEach { st ->
                                    FilterChip(
                                        selected = selectedStaffId == st.id,
                                        onClick = {
                                            selectedStaffId = st.id
                                            activeVehs.firstOrNull { it.staffUserId == st.id }?.let { srcVehId = it.id }
                                        },
                                        label = { Text(st.displayName) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Box {
                                OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text("Defective Gas: ${selectedProd?.name ?: "Select"}")
                                }
                                DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                                    activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false }) }
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                COMPLAINT_REASON_PRESETS.forEach { preset ->
                                    FilterChip(
                                        selected = selectedReasonPreset == preset,
                                        onClick = { selectedReasonPreset = preset },
                                        label = { Text(preset) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            OutlinedTextField(value = qtyA, onValueChange = { qtyA = it.filter(Char::isDigit).take(5) }, label = { Text("Defective Qty *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = reasonText, onValueChange = { reasonText = it.take(180) }, label = { Text("Additional Complaint Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            val dq = qtyA.toIntOrNull() ?: 0
                            val effectiveReason = if (selectedReasonPreset == "Other" && reasonText.isNotBlank()) reasonText else selectedReasonPreset
                            Button(
                                enabled = !isBusy && selectedStaffId > 0L && srcVehId > 0L && customerName.isNotBlank() && dq > 0,
                                onClick = {
                                    onRecordStaffComplaintReturn(
                                        businessDate, selectedStaffId, srcVehId, customerName, prodId, dq, effectiveReason, reasonText
                                    ) {
                                        customerName = ""; qtyA = ""; reasonText = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_log_complaint_btn")
                            ) { Text("Log Complaint Return to Vehicle Stock") }
                        }
                    }
                }

                if (vehicleComplaintStock.any { it.quantity > 0 }) {
                    item(key = "mex_veh_cmp_stock") {
                        Text(
                            text = "Vehicle Pending Complaint Stock: " + vehicleComplaintStock.filter { it.quantity > 0 }.joinToString { "${it.vehicleName}:${it.productName}=${it.quantity}" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                    }
                }
                if (quarantineStock.any { it.quantity > 0 }) {
                    item(key = "mex_quar_summary") {
                        Text(
                            text = "Store Complaint / Quarantine Balances: " + quarantineStock.filter { it.quantity > 0 }.joinToString { "${it.bucket}:${it.productName}=${it.quantity}" },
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
                                Text("${cmp.complaintRef} [${cmp.fulfillmentStatus}] • ${cmp.customerName}", fontWeight = FontWeight.Bold)
                                Text("${cmp.returnedProductName} × ${cmp.returnedQty} (${cmp.complaintReason}) | Repl=${cmp.replacementQty}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDeleteComplaint(cmp.id, "Admin delete") }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Complaint", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            else -> {
                item(key = "mex_old_empty_form") {
                    Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.35f))) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Old Empty Collection (Vehicle Empty First)", fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "Collected empties enter Vehicle Empty Stock first. Store Empty increases only when unloaded in Manual Trips.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                staffUsers.forEach { st ->
                                    FilterChip(
                                        selected = selectedStaffId == st.id,
                                        onClick = {
                                            selectedStaffId = st.id
                                            activeVehs.firstOrNull { it.staffUserId == st.id }?.let { srcVehId = it.id }
                                        },
                                        label = { Text(st.displayName) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            Box {
                                OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text("Product: ${selectedProd?.name ?: "Select"}")
                                }
                                DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                                    activeProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false }) }
                                }
                            }
                            OutlinedTextField(value = qtyA, onValueChange = { qtyA = it.filter(Char::isDigit).take(5) }, label = { Text("Empty Quantity *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer / Location (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            val oeq = qtyA.toIntOrNull() ?: 0
                            Button(
                                enabled = !isBusy && selectedStaffId > 0L && srcVehId > 0L && oeq > 0,
                                onClick = {
                                    onRecordOldEmptyCollection(businessDate, selectedStaffId, srcVehId, prodId, oeq, customerName, reasonText) {
                                        qtyA = ""; customerName = ""; reasonText = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Recycling, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save Old Empty Collection")
                            }
                        }
                    }
                }
                items(oldEmptyCollections.filter { !it.isDeleted }, key = { it.id }) { col ->
                    Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${col.collectionRef} • ${col.staffName} (${col.vehicleName})", fontWeight = FontWeight.Bold)
                                Text("${col.businessDate} • ${col.productName} × ${col.quantity} Empty", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDeleteOldEmptyCollection(col.id, "Admin delete") }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Collection", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
