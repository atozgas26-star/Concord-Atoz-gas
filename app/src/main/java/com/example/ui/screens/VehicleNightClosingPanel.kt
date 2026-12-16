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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.DailyManualSalesReportEngine
import com.example.data.model.ProductCategory
import com.example.data.model.VehicleDailyClosingSnapshot
import com.example.data.model.VehicleProductClosingRow
import com.example.data.repository.NightSalesClosingLineInput
import com.example.ui.components.DateSelectorBar
import java.util.Locale

private val LPG_BRANDS = listOf("Arab Gas", "Emirates Gas")

/**
 * Admin-Only Night Sales Report & Daily Vehicle Closing panel inside the existing
 * Daily Manual Sales Entry screen.
 *
 * - Dynamically lists ALL active categories & products from Product Master (never combining products
 *   or LPG brands: Arab Gas and Emirates Gas have separate rows per LPG cylinder size).
 * - Automatically aggregates Morning / Afternoon / Evening Store Loading from existing
 *   VEHICLE_FULL_RECEIVED transactions (Admin never re-enters loading).
 * - Live formula preview:
 *   Closing Full = Opening Full + Total Daily Loading - Customer Full Sales
 *   Closing Empty = Opening Empty + Customer Empty Collection - Empty Returned to Main Store
 * - Customer Full Sales deduct Staff Vehicle Full Stock ONLY (never Main Store again).
 * - Empty Returned to Main Store decreases Vehicle Empty & Staff Pending Empty and increases Main Store Empty.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VehicleNightClosingEntryTab(
    salesDate: String,
    onSalesDateChange: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    selectedStaffId: Long?,
    onSelectStaff: (Long) -> Unit,
    categories: List<ProductCategoryEntity>,
    products: List<ProductEntity>,
    openings: List<OpeningStockEntity>,
    allTransactions: List<StockTransactionEntity>,
    returnSubmissions: List<DailyManualReturnSubmissionEntity>,
    isBusy: Boolean,
    onSaveNightSalesAndClosing: (
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<NightSalesClosingLineInput>,
        confirmDailyClosing: Boolean,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit
) {
    val activeVehicles = remember(vehicles) { vehicles.filter { it.isActive } }
    val selectedStaff = remember(staffList, selectedStaffId) {
        staffList.firstOrNull { it.id == selectedStaffId } ?: staffList.firstOrNull()
    }

    var selectedVehicleId by remember(selectedStaff?.id, activeVehicles) {
        mutableStateOf(
            activeVehicles.firstOrNull { it.staffUserId == selectedStaff?.id }?.id
                ?: activeVehicles.firstOrNull()?.id
        )
    }
    LaunchedEffect(selectedStaff?.id, activeVehicles) {
        val assigned = activeVehicles.firstOrNull { it.staffUserId == selectedStaff?.id }
        if (assigned != null) {
            selectedVehicleId = assigned.id
        } else if (selectedVehicleId == null || activeVehicles.none { it.id == selectedVehicleId }) {
            selectedVehicleId = activeVehicles.firstOrNull()?.id
        }
    }

    val selectedVehicle = remember(activeVehicles, selectedVehicleId) {
        activeVehicles.firstOrNull { it.id == selectedVehicleId }
    }

    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var remarks by remember { mutableStateOf("") }
    var vehicleMenuExpanded by remember { mutableStateOf(false) }

    // Input maps keyed by "${productId}|${brand}" so LPG Arab Gas and Emirates Gas remain strictly separate
    val fullSoldInputs = remember { mutableStateMapOf<String, String>() }
    val emptyCollectedInputs = remember { mutableStateMapOf<String, String>() }
    val emptyToStoreInputs = remember { mutableStateMapOf<String, String>() }

    // Reset inputs when switching staff, vehicle, or date
    LaunchedEffect(selectedStaff?.id, selectedVehicle?.id, salesDate) {
        fullSoldInputs.clear()
        emptyCollectedInputs.clear()
        emptyToStoreInputs.clear()
        remarks = ""
    }

    val closingSnapshot: VehicleDailyClosingSnapshot? = remember(
        salesDate,
        selectedStaff,
        selectedVehicle,
        categories,
        products,
        openings,
        allTransactions,
        returnSubmissions
    ) {
        if (selectedStaff != null && selectedVehicle != null) {
            DailyManualSalesReportEngine.computeVehicleClosingSnapshot(
                businessDate = salesDate,
                staff = selectedStaff,
                vehicle = selectedVehicle,
                categories = categories,
                products = products,
                openings = openings,
                allTransactions = allTransactions,
                returnSubmissions = returnSubmissions
            )
        } else {
            null
        }
    }

    val categoryGroups = remember(closingSnapshot, categories) {
        val rows = closingSnapshot?.rows.orEmpty()
        val catById = categories.associateBy { it.id }
        rows.groupBy { it.categoryId }
            .entries
            .sortedBy { (catId, groupRows) ->
                catById[catId]?.sortOrder ?: groupRows.first().legacyCategory.sortOrder
            }
            .map { (catId, groupRows) ->
                Triple(catId, groupRows.first().categoryName, groupRows)
            }
    }

    val visibleGroups = remember(categoryGroups, selectedCategoryId) {
        if (selectedCategoryId == null) categoryGroups
        else categoryGroups.filter { it.first == selectedCategoryId }
    }

    val enteredLines by remember(closingSnapshot) {
        derivedStateOf {
            val rows = closingSnapshot?.rows.orEmpty()
            buildList {
                for (row in rows) {
                    val brands = if (row.legacyCategory == ProductCategory.COOKING_GAS) LPG_BRANDS else listOf("")
                    for (brand in brands) {
                        val key = "${row.productId}|$brand"
                        val sold = fullSoldInputs[key]?.toIntOrNull() ?: 0
                        val collected = emptyCollectedInputs[key]?.toIntOrNull() ?: 0
                        val toStore = emptyToStoreInputs[key]?.toIntOrNull() ?: 0
                        if (sold > 0 || collected > 0 || toStore > 0) {
                            add(
                                NightSalesClosingLineInput(
                                    productId = row.productId,
                                    brand = brand,
                                    fullSoldQty = sold,
                                    emptyCollectedQty = collected,
                                    emptyReturnedToStoreQty = toStore
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    val enteredFullSoldTotal by remember { derivedStateOf { enteredLines.sumOf { it.fullSoldQty } } }
    val enteredEmptyCollectedTotal by remember { derivedStateOf { enteredLines.sumOf { it.emptyCollectedQty } } }
    val enteredEmptyToStoreTotal by remember { derivedStateOf { enteredLines.sumOf { it.emptyReturnedToStoreQty } } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("vehicle_night_closing_list"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "vnc_date_bar") {
            DateSelectorBar(selectedDate = salesDate, onDateSelected = onSalesDateChange)
        }

        item(key = "vnc_staff_vehicle_selector") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StaffSelectorCard(
                        title = "1. Select Staff & Vehicle",
                        staffList = staffList,
                        selectedStaffId = selectedStaff?.id,
                        onSelectStaff = onSelectStaff,
                        dropdownTestTag = "vnc_staff_dropdown"
                    )
                    if (activeVehicles.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = vehicleMenuExpanded,
                            onExpandedChange = { vehicleMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedVehicle?.name ?: "Select Vehicle",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Assigned Vehicle") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocalShipping,
                                        contentDescription = null,
                                        tint = Color(0xFF0A4DA2)
                                    )
                                },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vehicleMenuExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .testTag("vnc_vehicle_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = vehicleMenuExpanded,
                                onDismissRequest = { vehicleMenuExpanded = false }
                            ) {
                                activeVehicles.forEach { veh ->
                                    DropdownMenuItem(
                                        text = { Text(veh.name) },
                                        onClick = {
                                            selectedVehicleId = veh.id
                                            vehicleMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (closingSnapshot != null) {
            item(key = "vnc_loading_and_closing_summary") {
                VehicleLoadingAndBalanceSummaryCard(
                    snapshot = closingSnapshot,
                    enteredFullSold = enteredFullSoldTotal,
                    enteredEmptyCollected = enteredEmptyCollectedTotal,
                    enteredEmptyToStore = enteredEmptyToStoreTotal
                )
            }

            if (categoryGroups.size > 1) {
                item(key = "vnc_category_filter") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null },
                                label = { Text("All Categories (${categoryGroups.size})") },
                                modifier = Modifier.testTag("vnc_cat_all")
                            )
                        }
                        items(categoryGroups, key = { it.first }) { (catId, catName, _) ->
                            FilterChip(
                                selected = selectedCategoryId == catId,
                                onClick = {
                                    selectedCategoryId = if (selectedCategoryId == catId) null else catId
                                },
                                label = { Text(catName) },
                                modifier = Modifier.testTag("vnc_cat_$catId")
                            )
                        }
                    }
                }
            }

            items(visibleGroups, key = { "vnc_group_${it.first}" }) { (_, catName, groupRows) ->
                VehicleNightCategoryCard(
                    categoryName = catName,
                    rows = groupRows,
                    fullSoldInputs = fullSoldInputs,
                    emptyCollectedInputs = emptyCollectedInputs,
                    emptyToStoreInputs = emptyToStoreInputs
                )
            }

            item(key = "vnc_remarks_and_actions") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it.take(300) },
                            label = { Text("Night Closing Remarks (Optional)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vnc_remarks_input")
                        )

                        Button(
                            onClick = {
                                val st = selectedStaff ?: return@Button
                                val vh = selectedVehicle ?: return@Button
                                onSaveNightSalesAndClosing(
                                    salesDate,
                                    st.id,
                                    vh.id,
                                    enteredLines,
                                    false,
                                    remarks
                                ) {
                                    fullSoldInputs.clear()
                                    emptyCollectedInputs.clear()
                                    emptyToStoreInputs.clear()
                                    remarks = ""
                                }
                            },
                            enabled = !isBusy && enteredLines.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vnc_save_sales_btn")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Save Night Sales & Empty Return",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        if (closingSnapshot.isDailyClosingConfirmed) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFECFDF5),
                                border = BorderStroke(1.dp, Color(0xFF047857).copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vnc_closing_confirmed_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "Confirmed",
                                        tint = Color(0xFF047857),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Daily Vehicle Closing Confirmed by ${closingSnapshot.closingConfirmedBy.ifBlank { "Admin" }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46)
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    val st = selectedStaff ?: return@OutlinedButton
                                    val vh = selectedVehicle ?: return@OutlinedButton
                                    onSaveNightSalesAndClosing(
                                        salesDate,
                                        st.id,
                                        vh.id,
                                        enteredLines,
                                        true,
                                        remarks
                                    ) {
                                        fullSoldInputs.clear()
                                        emptyCollectedInputs.clear()
                                        emptyToStoreInputs.clear()
                                        remarks = ""
                                    }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, Color(0xFF047857)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("vnc_confirm_closing_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFF047857),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Save & Confirm Daily Vehicle Closing",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF047857)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleLoadingAndBalanceSummaryCard(
    snapshot: VehicleDailyClosingSnapshot,
    enteredFullSold: Int,
    enteredEmptyCollected: Int,
    enteredEmptyToStore: Int
) {
    val projClosingFull = snapshot.totalClosingFull - enteredFullSold
    val projClosingEmpty = snapshot.totalClosingEmpty + enteredEmptyCollected - enteredEmptyToStore

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A4DA2).copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, Color(0xFF0A4DA2).copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vnc_summary_card")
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
                    text = "${snapshot.vehicleName} • Auto Daily Loading & Balance",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0A4DA2)
                )
                if (snapshot.isDailyClosingConfirmed) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Closing Confirmed",
                        tint = Color(0xFF047857),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Multi-shift automatic Store Loading aggregation (Morning + Afternoon + Evening = Total)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricChipBadge("Morning: ${snapshot.totalMorningLoading}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                MetricChipBadge("Afternoon: ${snapshot.totalAfternoonLoading}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                MetricChipBadge("Evening: ${snapshot.totalEveningLoading}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
            }

            Text(
                text = "Full: Open ${snapshot.totalOpeningFull} + Load ${snapshot.totalDailyLoading} - Sold ${snapshot.totalCustomerFullSales + enteredFullSold} = Close $projClosingFull",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (projClosingFull < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Empty: Open ${snapshot.totalOpeningEmpty} + Collected ${snapshot.totalCustomerEmptyCollected + enteredEmptyCollected} - To Store ${snapshot.totalEmptyReturnedToStore + enteredEmptyToStore} = Pending $projClosingEmpty",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (projClosingEmpty < 0) MaterialTheme.colorScheme.error else Color(0xFF065F46)
            )
        }
    }
}

@Composable
private fun VehicleNightCategoryCard(
    categoryName: String,
    rows: List<VehicleProductClosingRow>,
    fullSoldInputs: MutableMap<String, String>,
    emptyCollectedInputs: MutableMap<String, String>,
    emptyToStoreInputs: MutableMap<String, String>
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vnc_category_card_${categoryName.lowercase(Locale.ROOT).replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = categoryName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0B63CE)
            )

            rows.forEachIndexed { idx, row ->
                val brands = if (row.legacyCategory == ProductCategory.COOKING_GAS) LPG_BRANDS else listOf("")
                brands.forEachIndexed { bIdx, brand ->
                    VehicleNightProductInputRow(
                        row = row,
                        brand = brand,
                        fullSoldInputs = fullSoldInputs,
                        emptyCollectedInputs = emptyCollectedInputs,
                        emptyToStoreInputs = emptyToStoreInputs
                    )
                    if (bIdx < brands.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
private fun VehicleNightProductInputRow(
    row: VehicleProductClosingRow,
    brand: String,
    fullSoldInputs: MutableMap<String, String>,
    emptyCollectedInputs: MutableMap<String, String>,
    emptyToStoreInputs: MutableMap<String, String>
) {
    val inputKey = "${row.productId}|$brand"
    val rawSold = fullSoldInputs[inputKey].orEmpty()
    val rawCollected = emptyCollectedInputs[inputKey].orEmpty()
    val rawToStore = emptyToStoreInputs[inputKey].orEmpty()

    val soldQty = rawSold.toIntOrNull() ?: 0
    val collectedQty = rawCollected.toIntOrNull() ?: 0
    val toStoreQty = rawToStore.toIntOrNull() ?: 0

    // Aggregate across both LPG brands when validating shared productId vehicle stock
    val totalSoldForProd = if (brand.isNotBlank()) {
        LPG_BRANDS.sumOf { b -> fullSoldInputs["${row.productId}|$b"]?.toIntOrNull() ?: 0 }
    } else soldQty
    val totalCollectedForProd = if (brand.isNotBlank()) {
        LPG_BRANDS.sumOf { b -> emptyCollectedInputs["${row.productId}|$b"]?.toIntOrNull() ?: 0 }
    } else collectedQty
    val totalToStoreForProd = if (brand.isNotBlank()) {
        LPG_BRANDS.sumOf { b -> emptyToStoreInputs["${row.productId}|$b"]?.toIntOrNull() ?: 0 }
    } else toStoreQty

    val projClosingFull = row.closingFull - totalSoldForProd
    val projClosingEmpty = row.closingEmpty + totalCollectedForProd - totalToStoreForProd
    val fullError = projClosingFull < 0
    val emptyError = projClosingEmpty < 0

    val titleLabel = if (brand.isNotBlank()) "$brand • ${row.productName}" else row.productName
    val tagSuffix = "${row.productId}_${brand.lowercase(Locale.ROOT).replace(" ", "_")}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vnc_product_row_$tagSuffix"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = titleLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Open F:${row.openingFull} + Load:${row.totalDailyLoading} (M${row.morningLoading}/A${row.afternoonLoading}/E${row.eveningLoading}) • Sold:${row.customerFullSales} • Close F:$projClosingFull",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fullError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Empty Open:${row.openingEmpty} + Col:${row.customerEmptyCollected} - Store:${row.emptyReturnedToStore} • Pending E:$projClosingEmpty",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (emptyError) MaterialTheme.colorScheme.error else Color(0xFF065F46)
                )
            }
            MetricChipBadge(
                label = "Veh F:$projClosingFull | E:$projClosingEmpty",
                containerColor = if (fullError || emptyError) Color(0xFFFEE2E2) else Color(0xFFDBEAFE),
                contentColor = if (fullError || emptyError) Color(0xFF991B1B) else Color(0xFF0A4DA2)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = rawSold,
                onValueChange = { raw ->
                    val d = raw.filter { it.isDigit() }.take(6)
                    if (d.isEmpty()) fullSoldInputs.remove(inputKey) else fullSoldInputs[inputKey] = d
                },
                label = { Text("Full Sold") },
                placeholder = { Text("0") },
                singleLine = true,
                isError = fullError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("vnc_full_sold_$tagSuffix")
            )
            OutlinedTextField(
                value = rawCollected,
                onValueChange = { raw ->
                    val d = raw.filter { it.isDigit() }.take(6)
                    if (d.isEmpty()) emptyCollectedInputs.remove(inputKey) else emptyCollectedInputs[inputKey] = d
                },
                label = { Text("Empty Col.") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("vnc_empty_col_$tagSuffix")
            )
            OutlinedTextField(
                value = rawToStore,
                onValueChange = { raw ->
                    val d = raw.filter { it.isDigit() }.take(6)
                    if (d.isEmpty()) emptyToStoreInputs.remove(inputKey) else emptyToStoreInputs[inputKey] = d
                },
                label = { Text("To Store") },
                placeholder = { Text("0") },
                singleLine = true,
                isError = emptyError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("vnc_empty_store_$tagSuffix")
            )
        }
    }
}
