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
import com.example.data.local.ManualTripEntity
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
import com.example.data.repository.SimplifiedNightClosingLineInput
import com.example.ui.components.DateSelectorBar
import java.util.Locale

private val LPG_BRANDS = listOf("Arab Gas", "Emirates Gas")

/**
 * Simplified Admin Night Sales Closing panel inside Daily Manual Sales Entry:
 *
 * - Automatically displays:
 *   • Previous Full Balance
 *   • Previous Empty Balance
 *   • Today's Full Loaded (automatically summed from Manual Trips)
 *   • Today's Empty Unloaded (automatically summed from Manual Trips)
 *   • Remaining Full Balance
 *   • Remaining Empty Balance
 * - Full Sold is the ONLY manual quantity entry required per product/brand.
 * - Unnecessary duplicate fields (duplicate Empty Collection & To Store inputs and
 *   Morning/Afternoon/Evening badges) are removed.
 * - Never double-posts Manual Trips, Old Empty Collections, Replacements, or Exchanges.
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
    manualTrips: List<ManualTripEntity> = emptyList(),
    onSaveSimplifiedNightClosing: ((
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<SimplifiedNightClosingLineInput>,
        notes: String,
        onSaved: () -> Unit
    ) -> Unit)? = null,
    onSaveNightSalesAndClosing: (
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<NightSalesClosingLineInput>,
        confirmDailyClosing: Boolean,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _ -> }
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

    // ONLY Full Sold is entered manually at Night Closing (keyed by "${productId}|${brand}")
    val fullSoldInputs = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(selectedStaff?.id, selectedVehicle?.id, salesDate) {
        fullSoldInputs.clear()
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

    val todayTripsForVehicle = remember(manualTrips, salesDate, selectedStaff?.id, selectedVehicle?.id) {
        manualTrips.filter { t ->
            !t.isDeleted &&
                t.businessDate == salesDate &&
                (selectedVehicle == null || t.vehicleId == selectedVehicle.id)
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

    val enteredSimplifiedLines by remember(closingSnapshot) {
        derivedStateOf {
            val rows = closingSnapshot?.rows.orEmpty()
            buildList {
                for (row in rows) {
                    val brands = if (row.legacyCategory == ProductCategory.COOKING_GAS) LPG_BRANDS else listOf("")
                    for (brand in brands) {
                        val key = "${row.productId}|$brand"
                        val sold = fullSoldInputs[key]?.toIntOrNull() ?: 0
                        if (sold > 0) {
                            add(
                                SimplifiedNightClosingLineInput(
                                    productId = row.productId,
                                    brand = brand,
                                    fullSoldQty = sold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    val enteredFullSoldTotal by remember { derivedStateOf { enteredSimplifiedLines.sumOf { it.fullSoldQty } } }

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
                    todayTripsCount = todayTripsForVehicle.size,
                    enteredFullSold = enteredFullSoldTotal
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
                                modifier = Modifier.height(48.dp).testTag("vnc_cat_all")
                            )
                        }
                        items(categoryGroups, key = { it.first }) { (catId, catName, _) ->
                            FilterChip(
                                selected = selectedCategoryId == catId,
                                onClick = {
                                    selectedCategoryId = if (selectedCategoryId == catId) null else catId
                                },
                                label = { Text(catName) },
                                modifier = Modifier.height(48.dp).testTag("vnc_cat_$catId")
                            )
                        }
                    }
                }
            }

            items(visibleGroups, key = { "vnc_group_${it.first}" }) { (_, catName, groupRows) ->
                VehicleNightCategoryCard(
                    categoryName = catName,
                    rows = groupRows,
                    fullSoldInputs = fullSoldInputs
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
                                        text = "Night Sales Closing Confirmed by ${closingSnapshot.closingConfirmedBy.ifBlank { "Admin" }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46)
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    val st = selectedStaff ?: return@Button
                                    val vh = selectedVehicle ?: return@Button
                                    if (onSaveSimplifiedNightClosing != null) {
                                        onSaveSimplifiedNightClosing(
                                            salesDate,
                                            st.id,
                                            vh.id,
                                            enteredSimplifiedLines,
                                            remarks
                                        ) {
                                            fullSoldInputs.clear()
                                            remarks = ""
                                        }
                                    } else {
                                        val legacyLines = enteredSimplifiedLines.map {
                                            NightSalesClosingLineInput(
                                                productId = it.productId,
                                                brand = it.brand,
                                                fullSoldQty = it.fullSoldQty,
                                                emptyCollectedQty = 0,
                                                emptyReturnedToStoreQty = 0
                                            )
                                        }
                                        onSaveNightSalesAndClosing(
                                            salesDate,
                                            st.id,
                                            vh.id,
                                            legacyLines,
                                            true,
                                            remarks
                                        ) {
                                            fullSoldInputs.clear()
                                            remarks = ""
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("vnc_confirm_closing_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (enteredFullSoldTotal > 0) {
                                        "Confirm Night Sales Closing (Sold: $enteredFullSoldTotal)"
                                    } else {
                                        "Confirm Night Sales Closing & Carry Forward"
                                    },
                                    fontWeight = FontWeight.ExtraBold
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
    todayTripsCount: Int,
    enteredFullSold: Int
) {
    val projRemainingFull = snapshot.totalClosingFull - enteredFullSold
    val projRemainingEmpty = snapshot.totalClosingEmpty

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
                    text = "${snapshot.vehicleName} • Night Closing Balance",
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

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricChipBadge("Manual Trips: $todayTripsCount", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                MetricChipBadge("Full Loaded: ${snapshot.totalDailyLoading}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                MetricChipBadge("Empty Unloaded: ${snapshot.totalEmptyReturnedToStore}", Color(0xFFD1FAE5), Color(0xFF065F46))
            }

            Text(
                text = "Previous Full: ${snapshot.totalOpeningFull} + Loaded: ${snapshot.totalDailyLoading} - Full Sold: ${snapshot.totalCustomerFullSales + enteredFullSold} = Remaining Full: $projRemainingFull",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (projRemainingFull < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Previous Empty: ${snapshot.totalOpeningEmpty} + Empty Recd: ${snapshot.totalCustomerEmptyCollected} - Unloaded: ${snapshot.totalEmptyReturnedToStore} = Remaining Empty: $projRemainingEmpty",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (projRemainingEmpty < 0) MaterialTheme.colorScheme.error else Color(0xFF065F46)
            )
            Text(
                text = "Only Full Sold entry is required. Trips, Collections, Replacements & Exchanges are auto-synced.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VehicleNightCategoryCard(
    categoryName: String,
    rows: List<VehicleProductClosingRow>,
    fullSoldInputs: MutableMap<String, String>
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
                        fullSoldInputs = fullSoldInputs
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
    fullSoldInputs: MutableMap<String, String>
) {
    val inputKey = "${row.productId}|$brand"
    val rawSold = fullSoldInputs[inputKey].orEmpty()
    val soldQty = rawSold.toIntOrNull() ?: 0

    // Aggregate across both LPG brands when validating shared productId vehicle stock
    val totalSoldForProd = if (brand.isNotBlank()) {
        LPG_BRANDS.sumOf { b -> fullSoldInputs["${row.productId}|$b"]?.toIntOrNull() ?: 0 }
    } else soldQty

    val projRemainingFull = row.closingFull - totalSoldForProd
    val projRemainingEmpty = row.closingEmpty
    val fullError = projRemainingFull < 0

    val titleLabel = if (brand.isNotBlank()) "$brand • ${row.productName}" else row.productName
    val tagSuffix = "${row.productId}_${brand.lowercase(Locale.ROOT).replace(" ", "_")}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vnc_product_row_$tagSuffix"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    text = "Prev Full: ${row.openingFull} | Today Full Loaded: ${row.totalDailyLoading} | Prev Sold: ${row.customerFullSales}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fullError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Prev Empty: ${row.openingEmpty} | Empty Unloaded: ${row.emptyReturnedToStore} | Recd: ${row.customerEmptyCollected}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF065F46)
                )
            }
            MetricChipBadge(
                label = "Rem F:$projRemainingFull | E:$projRemainingEmpty",
                containerColor = if (fullError || projRemainingEmpty < 0) Color(0xFFFEE2E2) else Color(0xFFDBEAFE),
                contentColor = if (fullError || projRemainingEmpty < 0) Color(0xFF991B1B) else Color(0xFF0A4DA2)
            )
        }

        // ONLY manual quantity field: Full Sold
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
                .fillMaxWidth()
                .testTag("vnc_full_sold_$tagSuffix")
        )
    }
}
