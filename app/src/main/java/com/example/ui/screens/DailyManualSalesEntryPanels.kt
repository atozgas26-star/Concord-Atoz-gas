package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualCatalogOption
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.DailyManualUnifiedEntry
import com.example.ui.components.DateSelectorBar
import java.util.Locale

@Composable
internal fun StaffSelectorCard(
    title: String,
    staffList: List<UserAccountEntity>,
    selectedStaffId: Long?,
    onSelectStaff: (Long) -> Unit,
    dropdownTestTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = staffList.firstOrNull { it.id == selectedStaffId }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = Color(0xFF0B63CE),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (staffList.isEmpty()) {
                Text(
                    text = "No active staff accounts found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                @OptIn(ExperimentalMaterial3Api::class)
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = it }
                ) {
                    OutlinedTextField(
                        value = selected?.displayName ?: "Select Staff Member",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Staff Member") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag(dropdownTestTag)
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        staffList.forEach { user ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = user.displayName,
                                        fontWeight = if (user.id == selectedStaffId) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSelectStaff(user.id)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategoryFilterChipBar(
    selectedCategory: DailyManualGasCategory?,
    onSelectCategory: (DailyManualGasCategory?) -> Unit,
    tagPrefix: String
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All Categories") },
                modifier = Modifier.testTag("${tagPrefix}_cat_all")
            )
        }
        items(DailyManualGasCategory.entryCategories) { cat ->
            FilterChip(
                selected = selectedCategory == cat,
                onClick = {
                    onSelectCategory(if (selectedCategory == cat) null else cat)
                },
                label = { Text(cat.displayName) },
                modifier = Modifier.testTag("${tagPrefix}_cat_${cat.name.lowercase(Locale.ROOT)}")
            )
        }
    }
}

/**
 * Clean multi-product entry card for a single category (LPG, Industrial Gas, or 48 CFT Small).
 * Each product row captures Full Delivered and Empty Returned and automatically computes
 * Pending Empty = (Full Delivered - Empty Returned).coerceAtLeast(0).
 */
@Composable
internal fun DeliveryReturnCategoryCard(
    category: DailyManualGasCategory,
    options: List<DailyManualCatalogOption>,
    fullQtyInputs: MutableMap<String, String>,
    emptyQtyInputs: MutableMap<String, String>,
    products: List<ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    existingPendingByOptionKey: Map<String, Int> = emptyMap()
) {
    val accent = when (category) {
        DailyManualGasCategory.LPG -> Color(0xFF0B63CE)
        DailyManualGasCategory.INDUSTRIAL_GAS -> Color(0xFF0A4DA2)
        DailyManualGasCategory.SMALL_48_CFT -> Color(0xFF047857)
        DailyManualGasCategory.MCG -> Color(0xFFB45309)
    }

    val categoryFullSum = options.sumOf { fullQtyInputs[it.optionKey]?.toIntOrNull() ?: 0 }
    val categoryEmptySum = options.sumOf { emptyQtyInputs[it.optionKey]?.toIntOrNull() ?: 0 }
    val categoryPendingSum = options.sumOf { opt ->
        val f = fullQtyInputs[opt.optionKey]?.toIntOrNull() ?: 0
        val e = emptyQtyInputs[opt.optionKey]?.toIntOrNull() ?: 0
        (f - e).coerceAtLeast(0)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_manual_category_card_${category.name.lowercase(Locale.ROOT)}")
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
                    text = category.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                if (categoryFullSum > 0 || categoryEmptySum > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetricChipBadge("F:$categoryFullSum", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                        MetricChipBadge("E:$categoryEmptySum", Color(0xFFD1FAE5), Color(0xFF065F46))
                        if (categoryPendingSum > 0) {
                            MetricChipBadge("P:$categoryPendingSum", Color(0xFFFEF3C7), Color(0xFF92400E))
                        }
                    }
                }
            }

            options.forEachIndexed { idx, opt ->
                DeliveryReturnProductRow(
                    option = opt,
                    fullQtyInputs = fullQtyInputs,
                    emptyQtyInputs = emptyQtyInputs,
                    products = products,
                    storeFullByProductId = storeFullByProductId,
                    existingPending = existingPendingByOptionKey[opt.optionKey] ?: 0
                )
                if (idx < options.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun DeliveryReturnProductRow(
    option: DailyManualCatalogOption,
    fullQtyInputs: MutableMap<String, String>,
    emptyQtyInputs: MutableMap<String, String>,
    products: List<ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    existingPending: Int = 0
) {
    val rawFull = fullQtyInputs[option.optionKey].orEmpty()
    val rawEmpty = emptyQtyInputs[option.optionKey].orEmpty()
    val fullQty = rawFull.toIntOrNull() ?: 0
    val emptyQty = rawEmpty.toIntOrNull() ?: 0
    val newPendingQty = (fullQty - emptyQty).coerceAtLeast(0)
    val projectedPending = (existingPending + fullQty - emptyQty).coerceAtLeast(0)

    val matchedProduct = remember(products, option) {
        DailyManualCatalog.resolveMatchingProduct(
            products = products,
            category = option.category,
            brand = "",
            gasType = option.gasType
        )
    }
    val storeFullAvail = matchedProduct?.let { storeFullByProductId[it.id] }
    val exceedsStock = storeFullAvail != null && fullQty > storeFullAvail

    val sanitizedKey = remember(option.optionKey) {
        option.optionKey.lowercase(Locale.ROOT)
            .replace("|", "_")
            .replace(" ", "_")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_manual_product_row_$sanitizedKey"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = option.displayLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (storeFullAvail != null || existingPending > 0) {
                    val metaParts = buildList {
                        if (storeFullAvail != null) add("Store Full: $storeFullAvail")
                        if (existingPending > 0) add("Prev Pending: $existingPending")
                    }.joinToString(" • ")
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (exceedsStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val displayPending = if (fullQty > 0 || emptyQty > 0) {
                if (existingPending > 0) projectedPending else newPendingQty
            } else {
                existingPending
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = when {
                    displayPending > 0 -> Color(0xFFFEF3C7)
                    fullQty > 0 || emptyQty > 0 -> Color(0xFFD1FAE5)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.testTag("daily_manual_pending_pill_$sanitizedKey")
            ) {
                Text(
                    text = "Pending: $displayPending",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = when {
                        displayPending > 0 -> Color(0xFF92400E)
                        fullQty > 0 || emptyQty > 0 -> Color(0xFF065F46)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = rawFull,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(6)
                    if (digits.isEmpty()) fullQtyInputs.remove(option.optionKey)
                    else fullQtyInputs[option.optionKey] = digits
                },
                label = { Text("Full Delivered") },
                placeholder = { Text("0") },
                singleLine = true,
                isError = exceedsStock,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("daily_manual_full_qty_$sanitizedKey")
            )
            OutlinedTextField(
                value = rawEmpty,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(6)
                    if (digits.isEmpty()) emptyQtyInputs.remove(option.optionKey)
                    else emptyQtyInputs[option.optionKey] = digits
                },
                label = { Text("Empty Returned") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("daily_manual_empty_qty_$sanitizedKey")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditStaffFullSaleDialog(
    entry: DailyManualUnifiedEntry,
    staffList: List<UserAccountEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        newDate: String,
        newStaffId: Long,
        newCategory: DailyManualGasCategory,
        newBrand: String,
        newGasType: String,
        newQuantity: Int,
        newRemarks: String,
        reason: String
    ) -> Unit
) {
    var editDate by remember(entry.entryId) { mutableStateOf(entry.businessDate) }
    var editStaffId by remember(entry.entryId) { mutableStateOf(entry.staffId) }
    var editCategory by remember(entry.entryId) {
        mutableStateOf(
            if (entry.category in DailyManualGasCategory.entryCategories) entry.category
            else DailyManualGasCategory.INDUSTRIAL_GAS
        )
    }
    var editGasType by remember(entry.entryId) {
        mutableStateOf(DailyManualCatalog.normalizeGasType(editCategory, entry.gasType))
    }
    var editQtyText by remember(entry.entryId) { mutableStateOf(entry.quantity.toString()) }
    var editRemarks by remember(entry.entryId) { mutableStateOf(entry.remarks) }

    var staffExpanded by remember { mutableStateOf(false) }
    var optionExpanded by remember { mutableStateOf(false) }

    val availableOptions = remember(editCategory) {
        DailyManualCatalog.optionsForCategory(editCategory)
    }
    val parsedQty = editQtyText.toIntOrNull() ?: 0
    val selectedStaffName = staffList.firstOrNull { it.id == editStaffId }?.displayName ?: entry.staffName

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("daily_manual_staff_edit_dialog"),
        title = { Text("Edit Full Delivery Entry", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateSelectorBar(selectedDate = editDate, onDateSelected = { editDate = it })

                if (staffList.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = staffExpanded,
                        onExpandedChange = { staffExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedStaffName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Staff Member") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = staffExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = staffExpanded,
                            onDismissRequest = { staffExpanded = false }
                        ) {
                            staffList.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.displayName) },
                                    onClick = {
                                        editStaffId = st.id
                                        staffExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DailyManualGasCategory.entryCategories) { cat ->
                        FilterChip(
                            selected = editCategory == cat,
                            onClick = {
                                editCategory = cat
                                val firstOpt = DailyManualCatalog.optionsForCategory(cat).first()
                                editGasType = firstOpt.gasType
                            },
                            label = { Text(cat.displayName) }
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = optionExpanded,
                    onExpandedChange = { optionExpanded = it }
                ) {
                    OutlinedTextField(
                        value = DailyManualCatalog.displayNameFor(editCategory, "", editGasType),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Product") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = optionExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = optionExpanded,
                        onDismissRequest = { optionExpanded = false }
                    ) {
                        availableOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.displayLabel) },
                                onClick = {
                                    editGasType = opt.gasType
                                    optionExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = editQtyText,
                    onValueChange = { editQtyText = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Full Delivered Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_edit_qty_input")
                )

                OutlinedTextField(
                    value = editRemarks,
                    onValueChange = { editRemarks = it.take(300) },
                    label = { Text("Remarks (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_edit_remarks_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        editDate,
                        editStaffId,
                        editCategory,
                        "",
                        editGasType,
                        parsedQty,
                        editRemarks,
                        "Admin edit"
                    )
                },
                enabled = parsedQty > 0 && editGasType.isNotBlank(),
                modifier = Modifier.testTag("daily_manual_confirm_edit_btn")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
