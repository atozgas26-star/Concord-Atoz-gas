package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.model.DailyManualSalesReportSnapshot
import com.example.data.model.DailyManualUnifiedEntry
import com.example.ui.components.DateSelectorBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun DailyManualHistoryTab(
    snapshot: DailyManualSalesReportSnapshot,
    selectedDate: String,
    onDateSelected: (String) -> Unit,
    productsById: Map<Long, ProductEntity>,
    allTransactions: List<StockTransactionEntity>,
    canWrite: Boolean = true,
    onEditStaffEntry: (DailyManualUnifiedEntry) -> Unit,
    onDeleteStaffEntry: (DailyManualUnifiedEntry) -> Unit,
    onEditLegacyTx: (StockTransactionEntity) -> Unit,
    onDeleteLegacyTx: (StockTransactionEntity) -> Unit,
    onGoToEntryTab: () -> Unit
) {
    var selectedDateOnly by remember { mutableStateOf(false) }
    var filterKind by remember { mutableStateOf<DailyManualEntryKind?>(null) }
    var filterStaffId by remember { mutableStateOf<Long?>(null) }

    val distinctStaff = remember(snapshot.unifiedEntries) {
        snapshot.unifiedEntries
            .map { it.staffId to it.staffName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase(Locale.ROOT) }
    }

    val filtered = remember(snapshot.unifiedEntries, selectedDateOnly, selectedDate, filterKind, filterStaffId) {
        snapshot.unifiedEntries.filter { entry ->
            (!selectedDateOnly || entry.businessDate == selectedDate) &&
                (filterKind == null || entry.entryKind == filterKind) &&
                (filterStaffId == null || entry.staffId == filterStaffId)
        }
    }
    val grouped = remember(filtered) {
        filtered.groupBy { it.businessDate }.entries.sortedByDescending { it.key }
    }
    val txById = remember(allTransactions) { allTransactions.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("daily_manual_history_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "history_filter_controls") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = !selectedDateOnly,
                                onClick = { selectedDateOnly = false },
                                label = { Text("All Dates (${snapshot.unifiedEntries.size})") },
                                modifier = Modifier.testTag("daily_manual_filter_all_dates")
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedDateOnly,
                                onClick = { selectedDateOnly = true },
                                label = { Text("Date: $selectedDate") },
                                modifier = Modifier.testTag("daily_manual_filter_selected_date")
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterKind == DailyManualEntryKind.FULL_SALE,
                                onClick = {
                                    filterKind = if (filterKind == DailyManualEntryKind.FULL_SALE) null else DailyManualEntryKind.FULL_SALE
                                },
                                label = { Text("Full Delivered") },
                                modifier = Modifier.testTag("daily_manual_filter_full_sales")
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterKind == DailyManualEntryKind.EMPTY_RETURN,
                                onClick = {
                                    filterKind = if (filterKind == DailyManualEntryKind.EMPTY_RETURN) null else DailyManualEntryKind.EMPTY_RETURN
                                },
                                label = { Text("Empty Returned") },
                                modifier = Modifier.testTag("daily_manual_filter_empty_returns")
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterKind == DailyManualEntryKind.PENDING_SETTLEMENT,
                                onClick = {
                                    filterKind = if (filterKind == DailyManualEntryKind.PENDING_SETTLEMENT) null else DailyManualEntryKind.PENDING_SETTLEMENT
                                },
                                label = { Text("Settled") },
                                modifier = Modifier.testTag("daily_manual_filter_settlements")
                            )
                        }
                    }

                    if (distinctStaff.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = filterStaffId == null,
                                    onClick = { filterStaffId = null },
                                    label = { Text("All Staff") }
                                )
                            }
                            items(distinctStaff) { (sId, sName) ->
                                FilterChip(
                                    selected = filterStaffId == sId,
                                    onClick = { filterStaffId = if (filterStaffId == sId) null else sId },
                                    label = { Text(sName) }
                                )
                            }
                        }
                    }

                    if (selectedDateOnly) {
                        DateSelectorBar(selectedDate = selectedDate, onDateSelected = onDateSelected)
                    }
                }
            }
        }

        if (grouped.isEmpty()) {
            item(key = "empty_history_placeholder") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_history_empty"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Transactions Recorded",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (canWrite) {
                            OutlinedButton(onClick = onGoToEntryTab) {
                                Text("Go to Entry")
                            }
                        }
                    }
                }
            }
        } else {
            grouped.forEach { (dateIso, entries) ->
                val fullSum = entries.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity }
                val emptySum = entries.filter { it.entryKind.isEmptyInward }.sumOf { it.quantity }
                val pendingDay = (fullSum - emptySum).coerceAtLeast(0)

                item(key = "date_group_$dateIso") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = Color(0xFF0B63CE),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = dateIso,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricChipBadge("F:$fullSum", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                                    MetricChipBadge("E:$emptySum", Color(0xFFD1FAE5), Color(0xFF065F46))
                                    if (pendingDay > 0) {
                                        MetricChipBadge("P:$pendingDay", Color(0xFFFEF3C7), Color(0xFF92400E))
                                    }
                                }
                            }

                            HorizontalDivider()

                            entries.forEachIndexed { idx, entry ->
                                val timeLabel = remember(entry.timestampMs) {
                                    SimpleDateFormat("hh:mm a", Locale.US).format(Date(entry.timestampMs))
                                }
                                val rowTag = if (entry.isLegacyTransactionOnly && entry.transactionId != null) {
                                    "daily_manual_history_row_${entry.transactionId}"
                                } else {
                                    "daily_manual_staff_entry_row_${entry.entryId ?: entry.transactionId ?: idx}"
                                }
                                val displayName = if (entry.isLegacyTransactionOnly) {
                                    val pName = entry.productId?.let { productsById[it]?.name } ?: entry.productName
                                    DailyManualCatalog.normalizeProductDisplayName(pName)
                                } else {
                                    DailyManualCatalog.normalizeProductDisplayName(entry.productName)
                                }

                                val (badgeLabel, badgeBg, badgeFg) = when (entry.entryKind) {
                                    DailyManualEntryKind.FULL_SALE -> Triple(
                                        "FULL DELIVERED",
                                        Color(0xFFDBEAFE),
                                        Color(0xFF0A4DA2)
                                    )
                                    DailyManualEntryKind.EMPTY_RETURN -> Triple(
                                        "EMPTY RETURNED",
                                        Color(0xFFD1FAE5),
                                        Color(0xFF065F46)
                                    )
                                    DailyManualEntryKind.PENDING_SETTLEMENT -> Triple(
                                        "PENDING SETTLED",
                                        Color(0xFFFEF3C7),
                                        Color(0xFF92400E)
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(rowTag),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            MetricChipBadge(badgeLabel, badgeBg, badgeFg)
                                            Text(
                                                text = entry.category.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "$displayName – ${entry.quantity}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Staff: ${entry.staffName} • $timeLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (entry.remarks.isNotBlank()) {
                                            Text(
                                                text = "Remarks: ${entry.remarks}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (canWrite) {
                                        if (entry.isLegacyTransactionOnly && entry.transactionId != null) {
                                            val rawTx = txById[entry.transactionId]
                                            if (rawTx != null) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = { onEditLegacyTx(rawTx) },
                                                        modifier = Modifier.testTag("daily_manual_sale_edit_${rawTx.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit entry", tint = Color(0xFF0B63CE))
                                                    }
                                                    IconButton(
                                                        onClick = { onDeleteLegacyTx(rawTx) },
                                                        modifier = Modifier.testTag("daily_manual_sale_delete_${rawTx.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                        } else if (entry.entryKind == DailyManualEntryKind.FULL_SALE && entry.entryId != null) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onEditStaffEntry(entry) },
                                                    modifier = Modifier.testTag("daily_manual_staff_entry_edit_${entry.entryId}")
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = "Edit full delivery", tint = Color(0xFF0B63CE))
                                                }
                                                IconButton(
                                                    onClick = { onDeleteStaffEntry(entry) },
                                                    modifier = Modifier.testTag("daily_manual_staff_entry_delete_${entry.entryId}")
                                                ) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete full delivery", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                                if (idx < entries.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditDailyManualSaleDialog(
    transaction: StockTransactionEntity,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (newDate: String, newProductId: Long, newQuantity: Int, newRemarks: String) -> Unit
) {
    var editDate by remember(transaction.id) { mutableStateOf(transaction.businessDate) }
    var editProductId by remember(transaction.id) { mutableStateOf(transaction.productId) }
    var editQtyText by remember(transaction.id) { mutableStateOf(transaction.quantity.toString()) }
    var editRemarks by remember(transaction.id) { mutableStateOf(transaction.notes) }
    var productMenuExpanded by remember { mutableStateOf(false) }

    val selectedProduct = products.firstOrNull { it.id == editProductId }
    val parsedQty = editQtyText.toIntOrNull() ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("daily_manual_edit_dialog"),
        title = { Text("Edit Daily Manual Sale", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DateSelectorBar(selectedDate = editDate, onDateSelected = { editDate = it })

                ExposedDropdownMenuBox(
                    expanded = productMenuExpanded,
                    onExpandedChange = { productMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.let { DailyManualCatalog.normalizeProductDisplayName(it.name) } ?: "Product #$editProductId",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Gas Product") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = productMenuExpanded,
                        onDismissRequest = { productMenuExpanded = false }
                    ) {
                        products.forEach { product ->
                            DropdownMenuItem(
                                text = { Text("${DailyManualCatalog.normalizeProductDisplayName(product.name)} (${product.category.displayName})") },
                                onClick = {
                                    editProductId = product.id
                                    productMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = editQtyText,
                    onValueChange = { editQtyText = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("Quantity") },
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
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_edit_remarks_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(editDate, editProductId, parsedQty, editRemarks) },
                enabled = parsedQty > 0,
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
