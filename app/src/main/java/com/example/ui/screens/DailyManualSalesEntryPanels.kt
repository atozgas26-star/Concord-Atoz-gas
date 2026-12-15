package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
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
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.DailyManualUnifiedEntry
import com.example.ui.components.DateSelectorBar
import java.text.SimpleDateFormat
import java.util.Date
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
                    text = "No staff accounts found. Recording under Admin account.",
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
                        value = selected?.let { "${it.displayName} (${it.role.displayLabel})" } ?: "Select Staff Member",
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
                                        text = "${user.displayName} (${user.role.displayLabel})",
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
        items(DailyManualGasCategory.entries) { cat ->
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

@Composable
internal fun CatalogCategoryGroupCard(
    category: DailyManualGasCategory,
    options: List<DailyManualCatalogOption>,
    quantityMap: MutableMap<String, String>,
    isReturnMode: Boolean,
    products: List<ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    tagPrefix: String
) {
    val accent = when {
        isReturnMode -> Color(0xFF047857)
        category == DailyManualGasCategory.LPG -> Color(0xFF0B63CE)
        category == DailyManualGasCategory.INDUSTRIAL_GAS -> Color(0xFF0A4DA2)
        else -> Color(0xFFB45309)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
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
                    text = if (isReturnMode) {
                        "${category.displayName} — Empty Return"
                    } else {
                        "${category.displayName} — Full Cylinders"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                val catTotal = options.sumOf { quantityMap[it.optionKey]?.toIntOrNull() ?: 0 }
                if (catTotal > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$catTotal cyl",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
            }

            if (category == DailyManualGasCategory.LPG) {
                DailyManualCatalog.lpgBrands.forEach { brand ->
                    val brandOptions = options.filter { it.brand == brand }
                    if (brandOptions.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = brand,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent
                                )
                                brandOptions.forEach { opt ->
                                    CatalogOptionQuantityRow(
                                        option = opt,
                                        quantityMap = quantityMap,
                                        isReturnMode = isReturnMode,
                                        products = products,
                                        storeFullByProductId = storeFullByProductId,
                                        tagPrefix = tagPrefix
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                options.forEach { opt ->
                    CatalogOptionQuantityRow(
                        option = opt,
                        quantityMap = quantityMap,
                        isReturnMode = isReturnMode,
                        products = products,
                        storeFullByProductId = storeFullByProductId,
                        tagPrefix = tagPrefix
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogOptionQuantityRow(
    option: DailyManualCatalogOption,
    quantityMap: MutableMap<String, String>,
    isReturnMode: Boolean,
    products: List<ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    tagPrefix: String
) {
    val rawVal = quantityMap[option.optionKey].orEmpty()
    val qty = rawVal.toIntOrNull() ?: 0
    val matchedProduct = remember(products, option) {
        DailyManualCatalog.resolveMatchingProduct(
            products = products,
            category = option.category,
            brand = option.brand,
            gasType = option.gasType
        )
    }
    val storeFullAvail = matchedProduct?.let { storeFullByProductId[it.id] }
    val exceedsFull = !isReturnMode && storeFullAvail != null && qty > storeFullAvail
    val sanitizedTagKey = remember(option.optionKey) {
        option.optionKey.lowercase(Locale.ROOT)
            .replace("|", "_")
            .replace(" ", "_")
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (option.category == DailyManualGasCategory.LPG) option.gasType else option.displayLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val hint = when {
                isReturnMode && matchedProduct != null ->
                    "Empty return (${option.category.displayName}) • ${DailyManualCatalog.normalizeProductDisplayName(matchedProduct.name)}"
                isReturnMode -> "Empty return (${option.category.displayName})"
                storeFullAvail != null ->
                    "Store Full: $storeFullAvail • ${DailyManualCatalog.normalizeProductDisplayName(matchedProduct.name)}"
                else -> "Catalog item (${option.category.displayName})"
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = if (exceedsFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedTextField(
            value = rawVal,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(6)
                if (digits.isEmpty()) quantityMap.remove(option.optionKey) else quantityMap[option.optionKey] = digits
            },
            placeholder = { Text("0") },
            singleLine = true,
            isError = exceedsFull,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .width(94.dp)
                .testTag("${tagPrefix}_qty_${sanitizedTagKey}")
        )
    }
}

@Composable
internal fun AuditLogsSectionCard(
    auditLogs: List<DailyManualEntryAuditLogEntity>
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_manual_audit_history_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = Color(0xFF0A4DA2))
                Text(
                    text = "Audit History (${auditLogs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (auditLogs.isEmpty()) {
                Text(
                    text = "No audit events recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                auditLogs.take(25).forEachIndexed { idx, log ->
                    val ts = remember(log.timestampMs) {
                        SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US).format(Date(log.timestampMs))
                    }
                    val badgeColor = when {
                        log.actionType.contains("BLOCKED") -> MaterialTheme.colorScheme.error
                        log.actionType.contains("EDITED") || log.actionType.contains("UPDATED") -> Color(0xFFB45309)
                        log.actionType.contains("DELETED") -> MaterialTheme.colorScheme.error
                        else -> Color(0xFF047857)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = log.actionType.replace("_", " "),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor
                            )
                            Text(
                                text = ts,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Date: ${log.businessDate} • Staff: ${log.staffName.ifBlank { "-" }} • By: ${log.actorName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (log.previousValuesSummary.isNotBlank()) {
                            Text(
                                text = "Before: ${log.previousValuesSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (log.updatedValuesSummary.isNotBlank()) {
                            Text(
                                text = "After: ${log.updatedValuesSummary}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (log.reason.isNotBlank()) {
                            Text(
                                text = "Reason: ${log.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (idx < auditLogs.take(25).lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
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
    var editCategory by remember(entry.entryId) { mutableStateOf(entry.category) }
    var editBrand by remember(entry.entryId) { mutableStateOf(entry.brand) }
    var editGasType by remember(entry.entryId) {
        mutableStateOf(DailyManualCatalog.normalizeGasType(entry.category, entry.gasType))
    }
    var editQtyText by remember(entry.entryId) { mutableStateOf(entry.quantity.toString()) }
    var editRemarks by remember(entry.entryId) { mutableStateOf(entry.remarks) }
    var editReason by remember(entry.entryId) { mutableStateOf("") }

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
        title = { Text("Edit Staff Full Sale", fontWeight = FontWeight.Bold) },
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
                    items(DailyManualGasCategory.entries) { cat ->
                        FilterChip(
                            selected = editCategory == cat,
                            onClick = {
                                editCategory = cat
                                val firstOpt = DailyManualCatalog.optionsForCategory(cat).first()
                                editBrand = firstOpt.brand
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
                        value = DailyManualCatalog.displayNameFor(editCategory, editBrand, editGasType),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Gas / Brand / Size") },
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
                                    editBrand = opt.brand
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
                    label = { Text("Full Quantity Sold") },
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

                OutlinedTextField(
                    value = editReason,
                    onValueChange = { editReason = it.take(200) },
                    label = { Text("Edit Reason (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                        editBrand,
                        editGasType,
                        parsedQty,
                        editRemarks,
                        editReason.ifBlank { "Admin edit" }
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
