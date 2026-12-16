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
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyManualGasCategory
import com.example.data.model.DailyManualPendingBalance
import com.example.data.model.DailyManualSalesReportSnapshot
import com.example.data.model.StaffVehiclePendingEmptyRow
import com.example.ui.components.DateSelectorBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Staff-wise and Product-wise Pending Empty Management tab inside Daily Manual Sales Entry.
 * Displays active pending balances, lets Admin record returned empty cylinders to reduce the
 * matching pending balance, and preserves the complete settlement history below.
 */
@Composable
internal fun DailyManualPendingEmptyTab(
    snapshot: DailyManualSalesReportSnapshot,
    defaultSettlementDate: String,
    isBusy: Boolean,
    canWrite: Boolean = true,
    onSettlePendingEmpty: (
        businessDate: String,
        staffId: Long,
        category: DailyManualGasCategory,
        gasType: String,
        settleQuantity: Int,
        remarks: String,
        onSettled: () -> Unit
    ) -> Unit,
    staffVehiclePendingRows: List<StaffVehiclePendingEmptyRow> = emptyList(),
    onReceiveVehicleEmptyAtStore: (
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        quantity: Int,
        brand: String,
        remarks: String,
        onReceived: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    var selectedStaffFilter by remember { mutableStateOf<Long?>(null) }
    var activeSettleKey by remember { mutableStateOf<String?>(null) }
    var activeVehicleReceiveKey by remember { mutableStateOf<String?>(null) }

    val staffWithPending = remember(snapshot.pendingBalances, staffVehiclePendingRows) {
        (snapshot.pendingBalances.map { it.staffId to it.staffName } +
            staffVehiclePendingRows.map { it.staffId to it.staffName })
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase(Locale.ROOT) }
    }
    val filteredVehiclePending = remember(staffVehiclePendingRows, selectedStaffFilter) {
        staffVehiclePendingRows.filter {
            selectedStaffFilter == null || it.staffId == selectedStaffFilter
        }
    }
    val totalCombinedPending = remember(snapshot.totalPendingEmpty, staffVehiclePendingRows) {
        snapshot.totalPendingEmpty + staffVehiclePendingRows.sumOf { it.pendingEmptyBalance }
    }

    val filteredPending = remember(snapshot.pendingBalances, selectedStaffFilter) {
        snapshot.pendingBalances.filter {
            selectedStaffFilter == null || it.staffId == selectedStaffFilter
        }
    }

    val filteredSettlements = remember(snapshot.settlementHistory, selectedStaffFilter) {
        snapshot.settlementHistory.filter {
            selectedStaffFilter == null || it.staffId == selectedStaffFilter
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("daily_manual_pending_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "pending_summary_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (totalCombinedPending > 0) Color(0xFFF59E0B).copy(alpha = 0.55f)
                    else Color(0xFF047857).copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_manual_pending_summary_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Pending Empty Cylinders",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${staffWithPending.size} staff • ${snapshot.pendingBalances.size + staffVehiclePendingRows.size} product balance(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (totalCombinedPending > 0) Color(0xFFFEF3C7) else Color(0xFFD1FAE5)
                    ) {
                        Text(
                            text = "$totalCombinedPending Pending",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (totalCombinedPending > 0) Color(0xFF92400E) else Color(0xFF065F46)
                        )
                    }
                }
            }
        }

        if (staffWithPending.size > 1) {
            item(key = "pending_staff_filter") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedStaffFilter == null,
                            onClick = { selectedStaffFilter = null },
                            label = { Text("All Staff") },
                            modifier = Modifier.testTag("daily_manual_pending_staff_all")
                        )
                    }
                    items(staffWithPending) { (staffId, staffName) ->
                        FilterChip(
                            selected = selectedStaffFilter == staffId,
                            onClick = {
                                selectedStaffFilter = if (selectedStaffFilter == staffId) null else staffId
                            },
                            label = { Text(staffName) },
                            modifier = Modifier.testTag("daily_manual_pending_staff_$staffId")
                        )
                    }
                }
            }
        }

        if (filteredVehiclePending.isNotEmpty()) {
            items(
                items = filteredVehiclePending,
                key = { "veh_pending_${it.staffId}_${it.vehicleId}_${it.productId}" }
            ) { row ->
                val vKey = "${row.staffId}_${row.vehicleId}_${row.productId}"
                val isExpanded = activeVehicleReceiveKey == vKey
                var recvDate by remember(vKey, row.pendingEmptyBalance) { mutableStateOf(defaultSettlementDate) }
                var qtyText by remember(vKey, row.pendingEmptyBalance) { mutableStateOf(row.pendingEmptyBalance.toString()) }
                var note by remember(vKey, row.pendingEmptyBalance) { mutableStateOf("") }
                val parsedQty = qtyText.toIntOrNull() ?: 0
                val exceeds = parsedQty > row.pendingEmptyBalance

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isExpanded) 1.5.dp else 1.dp,
                        color = if (isExpanded) Color(0xFF047857) else Color(0xFF0B63CE).copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_pending_empty_card_$vKey")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${row.productName} (${row.categoryName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Staff: ${row.staffName} • Vehicle: ${row.vehicleName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MetricChipBadge(
                                label = "Pending: ${row.pendingEmptyBalance}",
                                containerColor = Color(0xFFFEF3C7),
                                contentColor = Color(0xFF92400E)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricChipBadge("Collected: ${row.totalEmptyCollected}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                            MetricChipBadge("To Store: ${row.totalEmptyReturnedToStore}", Color(0xFFD1FAE5), Color(0xFF065F46))
                        }

                        if (canWrite) {
                            if (!isExpanded) {
                                Button(
                                    onClick = { activeVehicleReceiveKey = vKey },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF047857),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("vehicle_receive_empty_btn_$vKey")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Receive Empty at Main Store", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFECFDF5).copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, Color(0xFF047857).copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DateSelectorBar(selectedDate = recvDate, onDateSelected = { recvDate = it })
                                        OutlinedTextField(
                                            value = qtyText,
                                            onValueChange = { qtyText = it.filter { ch -> ch.isDigit() }.take(6) },
                                            label = { Text("Empty Received at Main Store") },
                                            isError = exceeds,
                                            supportingText = {
                                                Text(
                                                    if (exceeds) "Cannot exceed vehicle pending empty (${row.pendingEmptyBalance})."
                                                    else "Remaining vehicle pending after receipt: ${(row.pendingEmptyBalance - parsedQty).coerceAtLeast(0)}"
                                                )
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("vehicle_receive_empty_qty_$vKey")
                                        )
                                        OutlinedTextField(
                                            value = note,
                                            onValueChange = { note = it.take(300) },
                                            label = { Text("Remarks (Optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { activeVehicleReceiveKey = null },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            ) {
                                                Text("Cancel")
                                            }
                                            Button(
                                                onClick = {
                                                    onReceiveVehicleEmptyAtStore(
                                                        recvDate,
                                                        row.staffId,
                                                        row.vehicleId,
                                                        row.productId,
                                                        parsedQty,
                                                        "",
                                                        note
                                                    ) {
                                                        activeVehicleReceiveKey = null
                                                    }
                                                },
                                                enabled = !isBusy && parsedQty in 1..row.pendingEmptyBalance,
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                                modifier = Modifier
                                                    .weight(1.4f)
                                                    .height(48.dp)
                                                    .testTag("vehicle_receive_empty_confirm_$vKey")
                                            ) {
                                                Text("Confirm Receipt", fontWeight = FontWeight.Bold)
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

        if (filteredPending.isEmpty() && filteredVehiclePending.isEmpty()) {
            item(key = "pending_empty_clear") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                    border = BorderStroke(1.dp, Color(0xFF047857).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_pending_none")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF047857),
                            modifier = Modifier.size(28.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "All Empty Cylinders Settled",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF065F46)
                            )
                            Text(
                                text = "No pending empty cylinder balances remain.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF065F46)
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = filteredPending,
                key = { "${it.staffId}_${it.category.name}_${it.gasType}" }
            ) { balance ->
                val balanceKey = "${balance.staffId}_${balance.category.name}_${balance.gasType}"
                val isExpanded = activeSettleKey == balanceKey
                val sanitizedGas = remember(balance.gasType) {
                    balance.gasType.lowercase(Locale.ROOT).replace(" ", "_")
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isExpanded) 1.5.dp else 1.dp,
                        color = if (isExpanded) Color(0xFF047857) else Color(0xFFF59E0B).copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_pending_card_${balance.staffId}_$sanitizedGas")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = balance.productName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Staff: ${balance.staffName} • ${balance.category.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MetricChipBadge(
                                label = "Pending: ${balance.pendingEmpty}",
                                containerColor = Color(0xFFFEF3C7),
                                contentColor = Color(0xFF92400E)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricChipBadge(
                                label = "Full: ${balance.totalFullDelivered}",
                                containerColor = Color(0xFFDBEAFE),
                                contentColor = Color(0xFF0A4DA2)
                            )
                            MetricChipBadge(
                                label = "Returned: ${balance.totalEmptyReturned}",
                                containerColor = Color(0xFFD1FAE5),
                                contentColor = Color(0xFF065F46)
                            )
                        }

                        if (canWrite) {
                            if (!isExpanded) {
                                Button(
                                    onClick = { activeSettleKey = balanceKey },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF047857),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("daily_manual_settle_btn_${balance.staffId}_$sanitizedGas")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Record Returned Empty", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                InlineSettlePendingForm(
                                    balance = balance,
                                    initialDate = defaultSettlementDate,
                                    isBusy = isBusy,
                                    onCancel = { activeSettleKey = null },
                                    onConfirm = { settleDate, qty, note ->
                                        onSettlePendingEmpty(
                                            settleDate,
                                            balance.staffId,
                                            balance.category,
                                            balance.gasType,
                                            qty,
                                            note
                                        ) {
                                            activeSettleKey = null
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "settlement_history_section") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_manual_settlement_history_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = Color(0xFF0A4DA2),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Settlement History (${filteredSettlements.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    if (filteredSettlements.isEmpty()) {
                        Text(
                            text = "No pending empty settlements recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        filteredSettlements.take(40).forEachIndexed { idx, record ->
                            val timeStr = remember(record.timestampMs) {
                                SimpleDateFormat("hh:mm a", Locale.US).format(Date(record.timestampMs))
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_manual_settlement_row_${record.entryId}"),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${record.productName} • ${record.staffName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    MetricChipBadge(
                                        label = "+${record.settledQuantity} Returned",
                                        containerColor = Color(0xFFD1FAE5),
                                        contentColor = Color(0xFF065F46)
                                    )
                                }
                                Text(
                                    text = "${record.businessDate} • $timeStr • ${record.category.displayName} • By ${record.recordedByAdminName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (record.remarks.isNotBlank()) {
                                    Text(
                                        text = "Remarks: ${record.remarks}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < filteredSettlements.take(40).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineSettlePendingForm(
    balance: DailyManualPendingBalance,
    initialDate: String,
    isBusy: Boolean,
    onCancel: () -> Unit,
    onConfirm: (businessDate: String, settleQty: Int, remarks: String) -> Unit
) {
    var settleDate by remember(balance.staffId, balance.gasType, balance.pendingEmpty) { mutableStateOf(initialDate) }
    var qtyText by remember(balance.staffId, balance.gasType, balance.pendingEmpty) { mutableStateOf(balance.pendingEmpty.toString()) }
    var remarks by remember(balance.staffId, balance.gasType, balance.pendingEmpty) { mutableStateOf("") }

    val parsedQty = qtyText.toIntOrNull() ?: 0
    val exceedsPending = parsedQty > balance.pendingEmpty
    val remainingAfter = (balance.pendingEmpty - parsedQty).coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFECFDF5).copy(alpha = 0.55f),
        border = BorderStroke(1.dp, Color(0xFF047857).copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_manual_settle_dialog")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Record Returned Empty",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF065F46)
            )
            DateSelectorBar(selectedDate = settleDate, onDateSelected = { settleDate = it })

            OutlinedTextField(
                value = qtyText,
                onValueChange = { qtyText = it.filter { ch -> ch.isDigit() }.take(6) },
                label = { Text("Returned Empty Quantity") },
                isError = exceedsPending,
                supportingText = {
                    Text(
                        text = if (exceedsPending) {
                            "Cannot exceed pending balance (${balance.pendingEmpty})."
                        } else {
                            "Remaining pending after return: $remainingAfter"
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_manual_settle_qty_input")
            )

            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it.take(300) },
                label = { Text("Remarks (Optional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_manual_settle_remarks_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onConfirm(settleDate, parsedQty, remarks) },
                    enabled = !isBusy && parsedQty in 1..balance.pendingEmpty,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("daily_manual_settle_confirm_btn")
                ) {
                    Text("Confirm Return", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
