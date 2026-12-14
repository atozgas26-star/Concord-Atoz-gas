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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.sp
import com.example.data.local.AdminManualSaleAuditLogEntity
import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.AdminManualSaleItemEntity
import com.example.data.local.AdminManualStockAdjustmentEntity
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualSaleStatus
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.ManualSalesReportSnapshot
import com.example.data.model.StockCalculator
import com.example.data.repository.AdminManualSalesCoordinator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun ManualTodaysSalesPanel(
    selectedDate: String,
    isAdmin: Boolean,
    reportSnapshot: ManualSalesReportSnapshot,
    allSales: List<AdminManualSaleEntity>,
    allSaleItems: List<AdminManualSaleItemEntity>,
    onStartNewSale: () -> Unit,
    onRequestCorrect: (AdminManualSaleEntity) -> Unit,
    onRequestCancel: (AdminManualSaleEntity) -> Unit,
    onRequestCollectPayment: (AdminManualSaleEntity) -> Unit
) {
    var showAllDates by remember { mutableStateOf(false) }
    val salesList = remember(allSales, selectedDate, showAllDates) {
        if (showAllDates) allSales else allSales.filter { it.businessDate == selectedDate }
    }
    val daily = reportSnapshot.dailySummary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_todays_sales_panel"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Daily KPI Summary Grid
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CaBrandBlueSoft),
                border = BorderStroke(1.dp, CaBrandBlueBright.copy(alpha = 0.25f))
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
                            text = "Daily Summary • $selectedDate",
                            fontWeight = FontWeight.ExtraBold,
                            color = CaBrandBlueDark,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${daily.activeSalesCount} Active Sales",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CaBrandBlueBright
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniKpiBox("Total Sales", "AED ${fmtMoney(daily.totalSalesAed)}", CaBrandBlueDark, Modifier.weight(1f))
                        MiniKpiBox("Cash Recv", "AED ${fmtMoney(daily.cashReceivedAed)}", CaBrandGreen, Modifier.weight(1f))
                        MiniKpiBox("Credit/Pend", "AED ${fmtMoney(daily.creditPendingAed)}", CaBrandRed, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniKpiBox("Full Delivered", "${daily.totalFullDelivered} Cyl", CaBrandBlueBright, Modifier.weight(1f))
                        MiniKpiBox("Empty Collected", "${daily.totalEmptyCollected} Cyl", Color(0xFF0E7490), Modifier.weight(1f))
                        MiniKpiBox("Cancel/Corr", "${daily.cancelledCount}/${daily.correctedCount}", CaBrandAmber, Modifier.weight(1f))
                    }
                }
            }
        }

        // Filter & Admin Quick Add Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showAllDates,
                        onClick = { showAllDates = false },
                        label = { Text("Selected Date") },
                        modifier = Modifier.height(48.dp)
                    )
                    FilterChip(
                        selected = showAllDates,
                        onClick = { showAllDates = true },
                        label = { Text("All History (${allSales.size})") },
                        modifier = Modifier.height(48.dp)
                    )
                }
                if (isAdmin) {
                    Button(
                        onClick = onStartNewSale,
                        colors = ButtonDefaults.buttonColors(containerColor = CaBrandBlueBright),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Sale")
                    }
                }
            }
        }

        if (salesList.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Manual Sales Recorded",
                    subtitle = if (isAdmin) {
                        "Tap 'New Sale' to record a daily staff delivery and update vehicle stock automatically."
                    } else {
                        "No manual sales entries recorded for this period yet."
                    }
                )
            }
        } else {
            items(salesList, key = { it.id }) { sale ->
                val saleItems = remember(sale.id, allSaleItems) {
                    allSaleItems.filter { it.saleId == sale.id }
                }
                ManualSaleRecordCard(
                    sale = sale,
                    items = saleItems,
                    isAdmin = isAdmin,
                    onCorrect = { onRequestCorrect(sale) },
                    onCancel = { onRequestCancel(sale) },
                    onCollectPayment = { onRequestCollectPayment(sale) }
                )
            }
        }
    }
}

@Composable
private fun ManualSaleRecordCard(
    sale: AdminManualSaleEntity,
    items: List<AdminManualSaleItemEntity>,
    isAdmin: Boolean,
    onCorrect: () -> Unit,
    onCancel: () -> Unit,
    onCollectPayment: () -> Unit
) {
    val statusColor = when (sale.parsedStatus) {
        ManualSaleStatus.ACTIVE -> CaBrandGreen
        ManualSaleStatus.CORRECTED -> CaBrandAmber
        ManualSaleStatus.CANCELLED -> CaBrandRed
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manual_sale_card_${sale.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sale.customerName,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${sale.saleReference} • ${sale.businessDate} • ${formatTime(sale.saleTimestampMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = sale.parsedStatus.label.uppercase(Locale.US),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                }
            }

            Text(
                text = "Staff: ${sale.staffName}  •  Vehicle: ${sale.vehicleName}  •  Method: ${sale.parsedPaymentMethod.label}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = CaBrandBlueDark
            )

            items.forEach { item ->
                Text(
                    text = "• ${item.parsedGasCategory.displayName} ${item.productName}: Full ${item.fullDeliveredQty} | Empty ${item.emptyCollectedQty} | AED ${fmtMoney(item.lineTotalAed)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF334155)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Total: AED ${fmtMoney(sale.totalAmountAed)}",
                    fontWeight = FontWeight.ExtraBold,
                    color = CaBrandBlueDark
                )
                Text(
                    text = "Paid: AED ${fmtMoney(sale.amountReceivedAed)}",
                    fontWeight = FontWeight.SemiBold,
                    color = CaBrandGreen
                )
                Text(
                    text = "Bal: AED ${fmtMoney(sale.outstandingBalanceAed)}",
                    fontWeight = FontWeight.ExtraBold,
                    color = if (sale.outstandingBalanceAed > 0.009) CaBrandRed else CaBrandGreen
                )
            }

            if (sale.adminOverrideUsed) {
                Text(
                    text = "Admin Override Used: ${sale.adminOverrideReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CaBrandAmber,
                    fontWeight = FontWeight.Bold
                )
            }
            if (sale.cancellationOrCorrectionReason.isNotBlank()) {
                Text(
                    text = "Audit Note: ${sale.cancellationOrCorrectionReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B)
                )
            }

            if (isAdmin && sale.parsedStatus == ManualSaleStatus.ACTIVE) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sale.outstandingBalanceAed > 0.009) {
                        OutlinedButton(
                            onClick = onCollectPayment,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("manual_sale_collect_btn_${sale.id}")
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pay", fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onCorrect,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manual_sale_correct_btn_${sale.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Correct", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CaBrandRed),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manual_sale_cancel_btn_${sale.id}")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ManualSalesReportsPanel(
    reportSnapshot: ManualSalesReportSnapshot
) {
    var showAllTime by remember { mutableStateOf(false) }
    val staffRows = if (showAllTime) reportSnapshot.staffWiseAllTime else reportSnapshot.staffWiseToday
    val vehicleRows = if (showAllTime) reportSnapshot.vehicleWiseAllTime else reportSnapshot.vehicleWiseToday
    val productRows = if (showAllTime) reportSnapshot.productWiseAllTime else reportSnapshot.productWiseToday
    val categoryRows = if (showAllTime) reportSnapshot.categorySummariesAllTime else reportSnapshot.categorySummariesToday

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_sales_reports_panel"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showAllTime,
                    onClick = { showAllTime = false },
                    label = { Text("Daily (${reportSnapshot.selectedDate})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CaBrandBlueBright,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = showAllTime,
                    onClick = { showAllTime = true },
                    label = { Text("All-Time Totals") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CaBrandBlueBright,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        // Separated Gas Category & Brand Summary
        item {
            FormSectionCard(title = "Separated Gas Category & Brand Balances") {
                categoryRows.forEach { cat ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = categoryAccentColor(cat.gasCategory).copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cat.gasCategory.displayName,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = categoryAccentColor(cat.gasCategory)
                                )
                                Text(
                                    text = "AED ${fmtMoney(cat.totalSalesAed)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaBrandBlueDark
                                )
                            }
                            Text(
                                text = "Delivered Full: ${cat.totalFullDelivered}  |  Collected Empty: ${cat.totalEmptyCollected}  |  Sales: ${cat.salesCount}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Live Stock → Store (F:${cat.currentStoreFullBalance} / E:${cat.currentStoreEmptyBalance}) • Vehicles (F:${cat.currentVehiclesFullBalance} / E:${cat.currentVehiclesEmptyBalance})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }
            }
        }

        // Staff-wise Sales
        item {
            FormSectionCard(title = "Staff-wise Sales") {
                if (staffRows.isEmpty()) {
                    Text("No staff sales recorded for this period.", style = MaterialTheme.typography.bodySmall)
                } else {
                    staffRows.forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.staffName, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${s.salesCount} sales • Full ${s.totalFullDelivered} • Empty ${s.totalEmptyCollected}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("AED ${fmtMoney(s.totalSalesAed)}", fontWeight = FontWeight.ExtraBold, color = CaBrandBlueDark)
                                Text(
                                    text = "Cash ${fmtMoney(s.cashReceivedAed)} • Bal ${fmtMoney(s.pendingBalanceAed)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (s.pendingBalanceAed > 0.009) CaBrandRed else CaBrandGreen
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }

        // Vehicle-wise Sales
        item {
            FormSectionCard(title = "Vehicle-wise Sales") {
                if (vehicleRows.isEmpty()) {
                    Text("No vehicle sales recorded for this period.", style = MaterialTheme.typography.bodySmall)
                } else {
                    vehicleRows.forEach { v ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.vehicleName, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${v.salesCount} sales • Full ${v.totalFullDelivered} • Empty ${v.totalEmptyCollected}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("AED ${fmtMoney(v.totalSalesAed)}", fontWeight = FontWeight.ExtraBold, color = CaBrandBlueDark)
                                Text(
                                    text = "Recv ${fmtMoney(v.totalReceivedAed)} • Bal ${fmtMoney(v.pendingBalanceAed)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }

        // Product-wise Sales
        item {
            FormSectionCard(title = "Product-wise Sales") {
                if (productRows.isEmpty()) {
                    Text("No product sales recorded for this period.", style = MaterialTheme.typography.bodySmall)
                } else {
                    productRows.forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${p.gasCategory.displayName} • ${p.productName}", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Full Delivered: ${p.totalFullDelivered} • Empty Collected: ${p.totalEmptyCollected}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B)
                                )
                            }
                            Text(
                                text = "AED ${fmtMoney(p.totalSalesAed)}",
                                fontWeight = FontWeight.ExtraBold,
                                color = CaBrandBlueDark
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun ManualCustomersPendingPanel(
    isAdmin: Boolean,
    defaultToPending: Boolean,
    reportSnapshot: ManualSalesReportSnapshot,
    onRequestCollectPayment: (AdminManualSaleEntity) -> Unit
) {
    var showPendingOnly by remember(defaultToPending) { mutableStateOf(defaultToPending) }
    var search by remember { mutableStateOf("") }
    val q = search.trim().lowercase(Locale.ROOT)

    val filteredPending = remember(reportSnapshot.pendingPaymentSales, q) {
        reportSnapshot.pendingPaymentSales.filter {
            q.isBlank() || it.customerName.lowercase(Locale.ROOT).contains(q) || it.saleReference.lowercase(Locale.ROOT).contains(q)
        }
    }
    val filteredCustomers = remember(reportSnapshot.customerHistories, q) {
        reportSnapshot.customerHistories.filter {
            q.isBlank() || it.customerName.lowercase(Locale.ROOT).contains(q) || it.customerPhone.contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_customers_pending_panel"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showPendingOnly,
                    onClick = { showPendingOnly = true },
                    label = { Text("Pending Payments (${reportSnapshot.pendingPaymentSales.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CaBrandRed,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = !showPendingOnly,
                    onClick = { showPendingOnly = false },
                    label = { Text("Customer History (${reportSnapshot.customerHistories.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CaBrandBlueBright,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search Customer Name / Phone / Ref") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showPendingOnly) {
            if (filteredPending.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Pending Payments",
                        subtitle = "All active manual sales balances are settled."
                    )
                }
            } else {
                items(filteredPending, key = { it.id }) { sale ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CaBrandRed.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sale.customerName, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        text = "${sale.saleReference} • ${sale.businessDate} • Staff: ${sale.staffName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF64748B)
                                    )
                                }
                                Text(
                                    text = "AED ${fmtMoney(sale.outstandingBalanceAed)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaBrandRed,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "Total AED ${fmtMoney(sale.totalAmountAed)} • Paid AED ${fmtMoney(sale.amountReceivedAed)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (isAdmin) {
                                Button(
                                    onClick = { onRequestCollectPayment(sale) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CaBrandGreen),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Collect Pending Payment", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (filteredCustomers.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Customer Sales History",
                        subtitle = "Manual customer sales will appear here automatically."
                    )
                }
            } else {
                items(filteredCustomers, key = { it.customerKey }) { cust ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cust.customerName, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = "AED ${fmtMoney(cust.totalSalesAed)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaBrandBlueDark
                                )
                            }
                            if (cust.customerPhone.isNotBlank()) {
                                Text(cust.customerPhone, style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
                            }
                            Text(
                                text = "${cust.activeSalesCount} sales • Full ${cust.totalFullDelivered} • Empty ${cust.totalEmptyCollected}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Paid: AED ${fmtMoney(cust.totalReceivedAed)}  |  Pending: AED ${fmtMoney(cust.totalOutstandingAed)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (cust.totalOutstandingAed > 0.009) CaBrandRed else CaBrandGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManualStockAdjustmentPanel(
    selectedDate: String,
    isBusy: Boolean,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    openings: List<OpeningStockEntity>,
    transactions: List<StockTransactionEntity>,
    recentAdjustments: List<AdminManualStockAdjustmentEntity>,
    onSubmitAdjustment: (
        adjustmentKey: String,
        businessDate: String,
        scope: String,
        vehicleId: Long?,
        gasCategory: ManualGasCategory,
        productId: Long,
        fullDelta: Int,
        emptyDelta: Int,
        reason: String,
        allowOverride: Boolean,
        onSuccess: () -> Unit
    ) -> Unit
) {
    var adjustmentKey by remember { mutableStateOf("madj_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}") }
    var scope by remember { mutableStateOf(StockCalculator.SCOPE_VEHICLE) }
    var selectedVehicleId by remember(vehicles) { mutableStateOf(vehicles.firstOrNull()?.id ?: 0L) }
    var selectedCategory by remember { mutableStateOf(ManualGasCategory.LPG_ARAB_GAS) }
    val matchingProducts = remember(selectedCategory, products) {
        products.filter { selectedCategory.matchesProduct(it) }
    }
    var selectedProductId by remember(selectedCategory, matchingProducts) {
        mutableStateOf(matchingProducts.firstOrNull()?.id ?: 0L)
    }
    var fullDeltaText by remember { mutableStateOf("0") }
    var emptyDeltaText by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("") }
    var allowNegativeOverride by remember { mutableStateOf(false) }

    val (currentFull, currentEmpty) = if (selectedProductId > 0L) {
        if (scope == StockCalculator.SCOPE_VEHICLE && selectedVehicleId > 0L) {
            StockCalculator.currentVehicleBalance(selectedVehicleId, selectedProductId, openings, transactions)
        } else {
            StockCalculator.currentStoreBalance(selectedProductId, openings, transactions)
        }
    } else (0 to 0)

    val fullDelta = fullDeltaText.toIntOrNull() ?: 0
    val emptyDelta = emptyDeltaText.toIntOrNull() ?: 0
    val projectedFull = currentFull + fullDelta
    val projectedEmpty = currentEmpty + emptyDelta

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_stock_adjustment_panel"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FormSectionCard(title = "Admin-Only Manual Stock Adjustment") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scope == StockCalculator.SCOPE_VEHICLE,
                        onClick = { scope = StockCalculator.SCOPE_VEHICLE },
                        label = { Text("Vehicle Stock") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CaBrandBlueBright,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                    FilterChip(
                        selected = scope == StockCalculator.SCOPE_STORE,
                        onClick = { scope = StockCalculator.SCOPE_STORE },
                        label = { Text("Main Store Stock") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CaBrandBlueBright,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }

                if (scope == StockCalculator.SCOPE_VEHICLE) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vehicles, key = { it.id }) { v ->
                            FilterChip(
                                selected = v.id == selectedVehicleId,
                                onClick = { selectedVehicleId = v.id },
                                label = { Text(v.name) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ManualGasCategory.entries) { cat ->
                        FilterChip(
                            selected = cat == selectedCategory,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = categoryAccentColor(cat),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(matchingProducts, key = { it.id }) { p ->
                        FilterChip(
                            selected = p.id == selectedProductId,
                            onClick = { selectedProductId = p.id },
                            label = { Text(p.name) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CaBrandBlueSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Full Balance", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "$currentFull → $projectedFull",
                                fontWeight = FontWeight.ExtraBold,
                                color = if (projectedFull < 0) CaBrandRed else CaBrandBlueDark
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Empty Balance", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "$currentEmpty → $projectedEmpty",
                                fontWeight = FontWeight.ExtraBold,
                                color = if (projectedEmpty < 0) CaBrandRed else CaBrandBlueDark
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fullDeltaText,
                        onValueChange = { fullDeltaText = it },
                        label = { Text("Full Delta (+ / -)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_adjust_full_delta_input")
                    )
                    OutlinedTextField(
                        value = emptyDeltaText,
                        onValueChange = { emptyDeltaText = it },
                        label = { Text("Empty Delta (+ / -)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_adjust_empty_delta_input")
                    )
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Mandatory Adjustment Reason *") },
                    placeholder = { Text("Explain stock reconciliation / physical count difference...") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_adjust_reason_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Allow Admin Negative Stock Override",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = allowNegativeOverride,
                        onCheckedChange = { allowNegativeOverride = it }
                    )
                }

                Button(
                    onClick = {
                        onSubmitAdjustment(
                            adjustmentKey,
                            selectedDate,
                            scope,
                            if (scope == StockCalculator.SCOPE_VEHICLE) selectedVehicleId else null,
                            selectedCategory,
                            selectedProductId,
                            fullDelta,
                            emptyDelta,
                            reason.trim(),
                            allowNegativeOverride
                        ) {
                            adjustmentKey = "madj_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
                            fullDeltaText = "0"
                            emptyDeltaText = "0"
                            reason = ""
                            allowNegativeOverride = false
                        }
                    },
                    enabled = !isBusy && (fullDelta != 0 || emptyDelta != 0) &&
                        reason.trim().length >= AdminManualSalesCoordinator.MIN_REASON_LENGTH &&
                        selectedProductId > 0L,
                    colors = ButtonDefaults.buttonColors(containerColor = CaBrandBlueBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("manual_stock_adjust_submit_button")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Apply Admin Stock Adjustment", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (recentAdjustments.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Manual Stock Adjustments (${recentAdjustments.size})",
                    fontWeight = FontWeight.ExtraBold,
                    color = CaBrandBlueDark
                )
            }
            items(recentAdjustments.take(25), key = { it.id }) { adj ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${adj.referenceNumber} • ${adj.vehicleName} • ${adj.parsedGasCategory.displayName} ${adj.productName}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Full: ${adj.previousFull} → ${adj.newFull} (${signed(adj.fullDelta)})  |  Empty: ${adj.previousEmpty} → ${adj.newEmpty} (${signed(adj.emptyDelta)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = CaBrandBlueDark
                        )
                        Text(
                            text = "Reason: ${adj.reason} • By ${adj.adminName} (${adj.businessDate})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ManualAuditHistoryPanel(
    auditLogs: List<AdminManualSaleAuditLogEntity>
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_audit_history_panel"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (auditLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Manual Sales Audit Entries",
                    subtitle = "All sales, corrections, cancellations, stock adjustments, and mode switches are recorded here permanently."
                )
            }
        } else {
            items(auditLogs, key = { it.id }) { log ->
                val accent = when (log.actionType) {
                    "SALE_CREATED" -> CaBrandGreen
                    "SALE_CANCELLED", "UNAUTHORIZED_ACCESS_BLOCKED" -> CaBrandRed
                    "SALE_CORRECTED", "MANUAL_STOCK_ADJUSTMENT" -> CaBrandAmber
                    else -> CaBrandBlueBright
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = log.actionType.replace('_', ' '),
                                fontWeight = FontWeight.ExtraBold,
                                color = accent,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "${log.businessDate} ${formatTime(log.timestampMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B)
                            )
                        }
                        Text(
                            text = "Actor: ${log.adminName} (ID #${log.adminId} • ${log.actorRole}) • Ref: ${log.saleReference}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (log.reason.isNotBlank()) {
                            Text(text = "Reason: ${log.reason}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (log.previousValuesJson.isNotBlank()) {
                            Text(
                                text = "Before: ${log.previousValuesJson}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B)
                            )
                        }
                        if (log.updatedValuesJson.isNotBlank()) {
                            Text(
                                text = "After: ${log.updatedValuesJson}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CaBrandBlueDark
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, subtitle: String) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
        }
    }
}

private fun formatTime(ms: Long): String =
    SimpleDateFormat("hh:mm a", Locale.US).format(Date(ms))

private fun signed(delta: Int): String = if (delta >= 0) "+$delta" else "$delta"
