package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.sp
import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.AdminManualSaleItemEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualPaymentMethod
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.ManualSaleDraftInput
import com.example.data.model.ManualSaleLineInput
import com.example.data.model.StockCalculator
import com.example.data.model.roundMoney
import com.example.data.repository.AdminManualSalesCoordinator
import com.example.i18n.StrKey
import com.example.i18n.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class DraftLineRow(
    val id: String = UUID.randomUUID().toString(),
    val gasCategory: ManualGasCategory,
    val productId: Long,
    val productName: String,
    val fullDeliveredQty: Int,
    val emptyCollectedQty: Int,
    val unitPriceAed: Double
) {
    val lineTotalAed: Double get() = roundMoney(fullDeliveredQty * unitPriceAed)
}

@Composable
fun AdminManualSaleEntryForm(
    selectedDate: String,
    isBusy: Boolean,
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerProfileEntity>,
    openings: List<OpeningStockEntity>,
    transactions: List<StockTransactionEntity>,
    correctingSale: AdminManualSaleEntity?,
    correctingSaleItems: List<AdminManualSaleItemEntity>,
    onCancelCorrectionMode: () -> Unit,
    onSubmitNewSale: (ManualSaleDraftInput, () -> Unit) -> Unit,
    onSubmitCorrection: (Long, ManualSaleDraftInput, String, () -> Unit) -> Unit
) {
    var submissionKey by remember(correctingSale?.id) {
        mutableStateOf("msale_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}")
    }
    var dateInput by remember(correctingSale?.id, selectedDate) {
        mutableStateOf(correctingSale?.businessDate ?: selectedDate)
    }
    var timeInput by remember(correctingSale?.id) {
        val ts = correctingSale?.saleTimestampMs ?: System.currentTimeMillis()
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.US).format(Date(ts)))
    }
    var selectedStaffId by remember(correctingSale?.id, staffUsers) {
        mutableStateOf(correctingSale?.staffId ?: staffUsers.firstOrNull()?.id ?: 0L)
    }
    var selectedVehicleId by remember(correctingSale?.id, vehicles) {
        val defaultVehicle = correctingSale?.vehicleId
            ?: vehicles.firstOrNull { it.staffUserId == selectedStaffId }?.id
            ?: vehicles.firstOrNull()?.id
            ?: 0L
        mutableStateOf(defaultVehicle)
    }
    var selectedCustomerId by remember(correctingSale?.id) { mutableStateOf(correctingSale?.customerId) }
    var customerName by remember(correctingSale?.id) { mutableStateOf(correctingSale?.customerName.orEmpty()) }
    var customerPhone by remember(correctingSale?.id) { mutableStateOf(correctingSale?.customerPhone.orEmpty()) }
    var customerSearch by remember { mutableStateOf("") }

    // Active line builder controls
    var selectedGasCategory by remember { mutableStateOf(ManualGasCategory.LPG_ARAB_GAS) }
    val categoryProducts = remember(selectedGasCategory, products) {
        products.filter { selectedGasCategory.matchesProduct(it) }
    }
    var selectedProductId by remember(selectedGasCategory, categoryProducts) {
        mutableStateOf(categoryProducts.firstOrNull()?.id ?: 0L)
    }
    var fullQtyText by remember { mutableStateOf("1") }
    var emptyQtyText by remember { mutableStateOf("1") }
    var unitPriceText by remember { mutableStateOf("0") }

    val draftLines = remember(correctingSale?.id) { mutableStateListOf<DraftLineRow>() }
    LaunchedEffect(correctingSale?.id, correctingSaleItems) {
        draftLines.clear()
        if (correctingSale != null) {
            correctingSaleItems.forEach { item ->
                draftLines.add(
                    DraftLineRow(
                        gasCategory = item.parsedGasCategory,
                        productId = item.productId,
                        productName = item.productName,
                        fullDeliveredQty = item.fullDeliveredQty,
                        emptyCollectedQty = item.emptyCollectedQty,
                        unitPriceAed = item.unitSellingPriceAed
                    )
                )
            }
        }
    }

    var amountReceivedText by remember(correctingSale?.id) {
        mutableStateOf(
            if (correctingSale != null) String.format(Locale.US, "%.2f", correctingSale.amountReceivedAed)
            else ""
        )
    }
    var paymentMethod by remember(correctingSale?.id) {
        mutableStateOf(correctingSale?.parsedPaymentMethod ?: ManualPaymentMethod.CASH)
    }
    var notes by remember(correctingSale?.id) { mutableStateOf(correctingSale?.notes.orEmpty()) }
    var allowNegativeOverride by remember { mutableStateOf(false) }
    var overrideReason by remember { mutableStateOf("") }
    var correctionReason by remember(correctingSale?.id) { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val grandTotalAed = roundMoney(draftLines.sumOf { it.lineTotalAed })
    val receivedAed = roundMoney((amountReceivedText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0))
    val outstandingAed = roundMoney((grandTotalAed - receivedAed).coerceAtLeast(0.0))

    val filteredCustomers = remember(customerSearch, customers) {
        val q = customerSearch.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) customers.take(8)
        else customers.filter {
            it.name.lowercase(Locale.ROOT).contains(q) ||
                it.mobileNumber.contains(q) ||
                it.customerCode.lowercase(Locale.ROOT).contains(q)
        }.take(8)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_sale_entry_form"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (correctingSale != null) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                    border = BorderStroke(1.dp, CaBrandAmber)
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
                            Text(
                                text = "Correcting Sale ${correctingSale.saleReference}",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                            TextButton(onClick = onCancelCorrectionMode) {
                                Text("Exit Correction")
                            }
                        }
                        Text(
                            text = "Original sale stays preserved in history as CORRECTED; stock reverses and recalculates atomically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                        OutlinedTextField(
                            value = correctionReason,
                            onValueChange = { correctionReason = it },
                            label = { Text("Mandatory Correction Reason *") },
                            placeholder = { Text("Explain why this sale is being corrected...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_sale_correction_reason_input")
                        )
                    }
                }
            }
        }

        // Section 1: Date & Time (Automatic, Editable by Admin)
        item {
            FormSectionCard(title = "1. Date & Time (Editable by Admin)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = { dateInput = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("manual_sale_date_input")
                    )
                    OutlinedTextField(
                        value = timeInput,
                        onValueChange = { timeInput = it },
                        label = { Text("Time (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_sale_time_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val now = Date()
                            dateInput = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
                            timeInput = SimpleDateFormat("HH:mm", Locale.US).format(now)
                        },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Now")
                    }
                }
            }
        }

        // Section 2: Staff & Vehicle Selection
        item {
            FormSectionCard(title = "2. Staff Member & Vehicle") {
                Text(
                    text = "Select Staff",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaBrandBlueDark
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(staffUsers, key = { it.id }) { staff ->
                        val selected = staff.id == selectedStaffId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedStaffId = staff.id
                                vehicles.firstOrNull { it.staffUserId == staff.id }?.let { assigned ->
                                    selectedVehicleId = assigned.id
                                }
                            },
                            label = { Text(staff.displayName) },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaBrandBlueBright,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("manual_sale_staff_${staff.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Select Vehicle (Stock Deducted/Added Here)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaBrandBlueDark
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vehicles, key = { it.id }) { vehicle ->
                        val selected = vehicle.id == selectedVehicleId
                        FilterChip(
                            selected = selected,
                            onClick = { selectedVehicleId = vehicle.id },
                            label = { Text(vehicle.name) },
                            leadingIcon = { Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaBrandBlueDark,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("manual_sale_vehicle_${vehicle.id}")
                        )
                    }
                }
            }
        }

        // Section 3: Customer Selection / Entry
        item {
            FormSectionCard(title = "3. Customer Details") {
                if (customers.isNotEmpty()) {
                    OutlinedTextField(
                        value = customerSearch,
                        onValueChange = { customerSearch = it },
                        label = { Text("Quick Search Saved Customers") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filteredCustomers, key = { it.id }) { cust ->
                            val isChosen = selectedCustomerId == cust.id
                            FilterChip(
                                selected = isChosen,
                                onClick = {
                                    selectedCustomerId = cust.id
                                    customerName = cust.name
                                    customerPhone = cust.mobileNumber
                                },
                                label = { Text("${cust.name} (${cust.customerCode})") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customerName,
                    onValueChange = {
                        customerName = it
                        selectedCustomerId = null
                    },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_sale_customer_name_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Customer Phone (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_sale_customer_phone_input")
                )
            }
        }

        // Section 4: Gas Category & Multi-Product Line Builder
        item {
            FormSectionCard(title = "4. Gas Category & Cylinder Products (Multiple Allowed)") {
                Text(
                    text = "Gas Category (Strictly Separated)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaBrandBlueDark
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ManualGasCategory.entries) { category ->
                        val selected = category == selectedGasCategory
                        FilterChip(
                            selected = selected,
                            onClick = { selectedGasCategory = category },
                            label = { Text(category.displayName, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = categoryAccentColor(category),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("manual_sale_category_${category.name.lowercase(Locale.US)}")
                        )
                    }
                }

                Text(
                    text = "Select Product (Live Vehicle Balance Shown)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaBrandBlueDark
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryProducts, key = { it.id }) { prod ->
                        val selected = prod.id == selectedProductId
                        val (vehFull, vehEmpty) = if (selectedVehicleId > 0L) {
                            StockCalculator.currentVehicleBalance(selectedVehicleId, prod.id, openings, transactions)
                        } else (0 to 0)
                        FilterChip(
                            selected = selected,
                            onClick = { selectedProductId = prod.id },
                            label = { Text("${prod.name} (F:$vehFull / E:$vehEmpty)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaBrandBlueBright,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("manual_sale_product_${prod.id}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = fullQtyText,
                        onValueChange = { fullQtyText = it.filter(Char::isDigit) },
                        label = { Text("Full Delivered") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_sale_full_qty_input")
                    )
                    OutlinedTextField(
                        value = emptyQtyText,
                        onValueChange = { emptyQtyText = it.filter(Char::isDigit) },
                        label = { Text("Empty Collected") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_sale_empty_qty_input")
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text("Unit Price (AED)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("manual_sale_unit_price_input")
                    )
                }

                Button(
                    onClick = {
                        val prod = categoryProducts.firstOrNull { it.id == selectedProductId }
                        val fQty = fullQtyText.toIntOrNull() ?: 0
                        val eQty = emptyQtyText.toIntOrNull() ?: 0
                        val price = unitPriceText.toDoubleOrNull() ?: 0.0
                        if (prod == null) {
                            localError = "Please select a product."
                        } else if (fQty == 0 && eQty == 0) {
                            localError = "Enter Full Delivered or Empty Collected quantity."
                        } else if (price < 0.0) {
                            localError = "Unit selling price cannot be negative."
                        } else {
                            localError = null
                            draftLines.add(
                                DraftLineRow(
                                    gasCategory = selectedGasCategory,
                                    productId = prod.id,
                                    productName = prod.name,
                                    fullDeliveredQty = fQty,
                                    emptyCollectedQty = eQty,
                                    unitPriceAed = roundMoney(price)
                                )
                            )
                            val updatedTotal = roundMoney(draftLines.sumOf { it.lineTotalAed })
                            if (amountReceivedText.isBlank()) {
                                amountReceivedText = String.format(Locale.US, "%.2f", updatedTotal)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CaBrandBlueBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("manual_sale_add_line_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Product Line to Sale", fontWeight = FontWeight.Bold)
                }

                if (draftLines.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    draftLines.forEach { row ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CaBrandBlueSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${row.gasCategory.displayName} • ${row.productName}",
                                        fontWeight = FontWeight.Bold,
                                        color = CaBrandBlueDark,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Full Out: ${row.fullDeliveredQty}  |  Empty In: ${row.emptyCollectedQty}  |  Unit: AED ${fmtMoney(row.unitPriceAed)}  |  Line: AED ${fmtMoney(row.lineTotalAed)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF334155)
                                    )
                                }
                                IconButton(
                                    onClick = { draftLines.remove(row) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove line",
                                        tint = CaBrandRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Totals, Payment & Notes
        item {
            FormSectionCard(title = "5. Payment, Balance & Notes") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CaBrandBlueSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Amount (Auto)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                            Text(
                                text = "AED ${fmtMoney(grandTotalAed)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = CaBrandBlueDark
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Outstanding Balance (Auto)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                            Text(
                                text = "AED ${fmtMoney(outstandingAed)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (outstandingAed > 0.009) CaBrandRed else CaBrandGreen
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = amountReceivedText,
                        onValueChange = { amountReceivedText = it },
                        label = { Text("Amount Received (AED)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_sale_amount_received_input")
                    )
                    OutlinedButton(
                        onClick = { amountReceivedText = fmtMoney(grandTotalAed) },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Full Paid")
                    }
                    OutlinedButton(
                        onClick = {
                            amountReceivedText = "0.00"
                            paymentMethod = ManualPaymentMethod.CREDIT
                        },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Credit")
                    }
                }

                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaBrandBlueDark
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ManualPaymentMethod.entries) { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(method.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaBrandBlueBright,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_sale_notes_input")
                )
            }
        }

        // Section 6: Admin Negative-Stock Override Control
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (allowNegativeOverride) Color(0xFFFFF7ED) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.dp,
                    if (allowNegativeOverride) CaBrandAmber else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = CaBrandAmber)
                            Column {
                                Text(
                                    text = "Admin Negative-Stock Override",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "OFF by default. Only enable with a mandatory written reason if physical truck stock differs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                        Switch(
                            checked = allowNegativeOverride,
                            onCheckedChange = { allowNegativeOverride = it },
                            modifier = Modifier.testTag("manual_sale_override_switch")
                        )
                    }
                    if (allowNegativeOverride) {
                        OutlinedTextField(
                            value = overrideReason,
                            onValueChange = { overrideReason = it },
                            label = { Text("Mandatory Override Reason *") },
                            placeholder = { Text("Min 5 characters...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_sale_override_reason_input")
                        )
                    }
                }
            }
        }

        if (localError != null) {
            item {
                Text(
                    text = localError!!,
                    color = CaBrandRed,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Submit Button
        item {
            Button(
                onClick = {
                    val linesToSubmit = if (draftLines.isNotEmpty()) {
                        draftLines.map {
                            ManualSaleLineInput(
                                gasCategory = it.gasCategory,
                                productId = it.productId,
                                fullDeliveredQty = it.fullDeliveredQty,
                                emptyCollectedQty = it.emptyCollectedQty,
                                unitSellingPriceAed = it.unitPriceAed
                            )
                        }
                    } else {
                        // Convenience: if Admin typed quantities without pressing "+ Add Line", include current line
                        val prod = categoryProducts.firstOrNull { it.id == selectedProductId }
                        val fQty = fullQtyText.toIntOrNull() ?: 0
                        val eQty = emptyQtyText.toIntOrNull() ?: 0
                        val price = unitPriceText.toDoubleOrNull() ?: 0.0
                        if (prod != null && (fQty > 0 || eQty > 0)) {
                            listOf(
                                ManualSaleLineInput(
                                    gasCategory = selectedGasCategory,
                                    productId = prod.id,
                                    fullDeliveredQty = fQty,
                                    emptyCollectedQty = eQty,
                                    unitSellingPriceAed = roundMoney(price)
                                )
                            )
                        } else emptyList()
                    }

                    if (linesToSubmit.isEmpty()) {
                        localError = "Add at least one gas product line before saving."
                        return@Button
                    }
                    if (customerName.trim().isBlank()) {
                        localError = "Enter customer name."
                        return@Button
                    }
                    if (correctingSale != null && correctionReason.trim().length < AdminManualSalesCoordinator.MIN_REASON_LENGTH) {
                        localError = "Correction reason must be at least ${AdminManualSalesCoordinator.MIN_REASON_LENGTH} characters."
                        return@Button
                    }
                    localError = null

                    val parsedTimestamp = parseDateTimeMs(dateInput.trim(), timeInput.trim())
                    val effectiveTotal = roundMoney(linesToSubmit.sumOf { it.lineTotalAed })
                    val effectiveReceived = amountReceivedText.toDoubleOrNull()?.let { roundMoney(it) } ?: effectiveTotal

                    val draft = ManualSaleDraftInput(
                        saleKey = submissionKey,
                        businessDate = dateInput.trim(),
                        saleTimestampMs = parsedTimestamp,
                        staffId = selectedStaffId,
                        vehicleId = selectedVehicleId,
                        customerId = selectedCustomerId,
                        customerName = customerName.trim(),
                        customerPhone = customerPhone.trim(),
                        lines = linesToSubmit,
                        amountReceivedAed = effectiveReceived,
                        paymentMethod = paymentMethod,
                        notes = notes.trim(),
                        allowNegativeStockOverride = allowNegativeOverride,
                        overrideReason = overrideReason.trim()
                    )

                    val resetAfterSave = {
                        submissionKey = "msale_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
                        draftLines.clear()
                        customerName = ""
                        customerPhone = ""
                        selectedCustomerId = null
                        amountReceivedText = ""
                        notes = ""
                        allowNegativeOverride = false
                        overrideReason = ""
                        correctionReason = ""
                    }

                    if (correctingSale != null) {
                        onSubmitCorrection(correctingSale.id, draft, correctionReason.trim(), resetAfterSave)
                    } else {
                        onSubmitNewSale(draft, resetAfterSave)
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CaBrandBlueBright),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("manual_sale_submit_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (correctingSale != null) "Save Corrected Manual Sale" else tr(StrKey.MANUAL_SAVE_SALE),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = CaBrandBlueDark
            )
            content()
        }
    }
}

internal fun categoryAccentColor(category: ManualGasCategory): Color = when (category) {
    ManualGasCategory.LPG_ARAB_GAS -> Color(0xFF0E7490)
    ManualGasCategory.LPG_EMIRATES_GAS -> Color(0xFF1570EF)
    ManualGasCategory.INDUSTRIAL_GAS -> Color(0xFF4338CA)
    ManualGasCategory.MCG -> Color(0xFFD97706)
}

internal fun fmtMoney(amount: Double): String = String.format(Locale.US, "%.2f", amount)

private fun parseDateTimeMs(dateStr: String, timeStr: String): Long {
    return try {
        val cleanTime = if (Regex("^\\d{2}:\\d{2}$").matches(timeStr)) timeStr else "12:00"
        val parser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        parser.parse("$dateStr $cleanTime")?.time ?: System.currentTimeMillis()
    } catch (_: Exception) {
        System.currentTimeMillis()
    }
}
