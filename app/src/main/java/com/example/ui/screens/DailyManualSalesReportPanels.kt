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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyManualGasCategory
import com.example.data.model.DailyManualSalesReportSnapshot
import com.example.ui.components.DateSelectorBar
import java.util.Locale

private data class ProductWisePendingRow(
    val category: DailyManualGasCategory,
    val gasType: String,
    val productName: String,
    val totalFull: Int,
    val totalReturned: Int,
    val totalPending: Int,
    val staffBreakdown: String
)

@Composable
internal fun DailyManualSalesReportsPanel(
    snapshot: DailyManualSalesReportSnapshot,
    selectedDate: String,
    onDateSelected: (String) -> Unit
) {
    var showLegacyArchive by remember { mutableStateOf(false) }

    val productWisePending = remember(snapshot.pendingBalances) {
        snapshot.pendingBalances
            .groupBy { it.category to it.gasType.lowercase(Locale.ROOT) }
            .values
            .map { group ->
                val first = group.first()
                val staffSummary = group
                    .sortedByDescending { it.pendingEmpty }
                    .joinToString(" • ") { "${it.staffName}: ${it.pendingEmpty}" }
                ProductWisePendingRow(
                    category = first.category,
                    gasType = first.gasType,
                    productName = first.productName,
                    totalFull = group.sumOf { it.totalFullDelivered },
                    totalReturned = group.sumOf { it.totalEmptyReturned },
                    totalPending = group.sumOf { it.pendingEmpty },
                    staffBreakdown = staffSummary
                )
            }
            .sortedWith(
                compareByDescending<ProductWisePendingRow> { it.totalPending }
                    .thenBy { it.category.ordinal }
                    .thenBy { it.productName.lowercase(Locale.ROOT) }
            )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("daily_manual_reports_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "report_date_filter") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Report Date",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    DateSelectorBar(selectedDate = selectedDate, onDateSelected = onDateSelected)
                }
            }
        }

        // Overall KPI Summary: Daily Full Delivered, Daily Empty Returned, Total Pending Empties
        item(key = "overall_daily_totals") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_daily_full_total_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0A4DA2)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "DAILY FULL DELIVERED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "${snapshot.dailyFullSalesTotal} cyl",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "All Dates: ${snapshot.allDatesFullSalesTotal} cyl",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_daily_empty_total_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF047857)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "DAILY EMPTY RETURNED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "${snapshot.dailyEmptyReturnTotal} cyl",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "All Dates: ${snapshot.allDatesEmptyReturnTotal} cyl",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_total_pending_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (snapshot.totalPendingEmpty > 0) Color(0xFFFEF3C7) else Color(0xFFECFDF5),
                    border = BorderStroke(
                        1.dp,
                        if (snapshot.totalPendingEmpty > 0) Color(0xFFF59E0B).copy(alpha = 0.55f)
                        else Color(0xFF047857).copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "TOTAL PENDING EMPTIES",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (snapshot.totalPendingEmpty > 0) Color(0xFF92400E) else Color(0xFF065F46)
                            )
                            Text(
                                text = "${productWisePending.size} product(s) • Today's Pending: ${snapshot.dailyPendingEmptyTotal}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (snapshot.totalPendingEmpty > 0) Color(0xFF78350F) else Color(0xFF047857)
                            )
                        }
                        Text(
                            text = "${snapshot.totalPendingEmpty} cyl",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snapshot.totalPendingEmpty > 0) Color(0xFF92400E) else Color(0xFF065F46)
                        )
                    }
                }
            }
        }

        // 1. Staff-Wise Daily Full Delivery & Empty Returns
        item(key = "staff_wise_report_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_staff_wise_card"),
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
                            imageVector = Icons.Filled.Group,
                            contentDescription = null,
                            tint = Color(0xFF0B63CE),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Staff-Wise Delivery & Returns ($selectedDate)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (snapshot.staffTotalsForSelectedDate.isEmpty()) {
                        Text(
                            text = "No staff deliveries or returns recorded for $selectedDate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.staffTotalsForSelectedDate.forEachIndexed { idx, row ->
                            val staffLivePending = snapshot.pendingBalances
                                .filter { it.staffId == row.staffId }
                                .sumOf { it.pendingEmpty }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = row.staffName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Live Pending: $staffLivePending",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (staffLivePending > 0) Color(0xFF92400E) else Color(0xFF065F46)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricChipBadge("Full: ${row.fullSalesTotal}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                                    MetricChipBadge("Empty: ${row.emptyReturnTotal}", Color(0xFFD1FAE5), Color(0xFF065F46))
                                    MetricChipBadge(
                                        label = "Pending: ${row.pendingEmptyTotal}",
                                        containerColor = if (row.pendingEmptyTotal > 0) Color(0xFFFEF3C7) else Color(0xFFE5E7EB),
                                        contentColor = if (row.pendingEmptyTotal > 0) Color(0xFF92400E) else Color(0xFF374151)
                                    )
                                }
                            }
                            if (idx < snapshot.staffTotalsForSelectedDate.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // 2. Product-Wise Pending Empties
        item(key = "product_wise_pending_report_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_product_wise_pending_card"),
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
                            imageVector = Icons.Filled.PendingActions,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Product-Wise Pending Empties",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (productWisePending.isEmpty()) {
                        Text(
                            text = "No pending empties across any product.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        productWisePending.forEachIndexed { idx, item ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${item.category.displayName} • Full: ${item.totalFull} • Returned: ${item.totalReturned}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    MetricChipBadge(
                                        label = "Pending: ${item.totalPending}",
                                        containerColor = Color(0xFFFEF3C7),
                                        contentColor = Color(0xFF92400E)
                                    )
                                }
                                Text(
                                    text = item.staffBreakdown,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (idx < productWisePending.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // 3. Category-Wise Breakdown (LPG, Industrial Gas, 48 CFT Small)
        item(key = "category_wise_report_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_category_wise_card"),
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
                            imageVector = Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = Color(0xFF0B63CE),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Category-Wise Summary ($selectedDate)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    snapshot.categoryTotalsForSelectedDate.forEachIndexed { idx, catRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = catRow.category.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MetricChipBadge("Full: ${catRow.fullSalesTotal}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                                MetricChipBadge("Empty: ${catRow.emptyReturnTotal}", Color(0xFFD1FAE5), Color(0xFF065F46))
                            }
                        }
                        if (idx < snapshot.categoryTotalsForSelectedDate.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }

        // 4. Date-Wise Transaction & Settlement History
        item(key = "date_wise_summary_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_date_wise_card"),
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
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFF0B63CE),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Date-Wise Transaction & Settlement History",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (snapshot.dateWiseTotals.isEmpty()) {
                        Text(
                            text = "No daily manual entries recorded across dates yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.dateWiseTotals.forEachIndexed { idx, dt ->
                            val settledOnDate = snapshot.settlementHistory
                                .filter { it.businessDate == dt.businessDate }
                                .sumOf { it.settledQuantity }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dt.businessDate,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = buildString {
                                            append("${dt.staffCount} staff • ${dt.entriesCount} line(s)")
                                            if (settledOnDate > 0) append(" • Settled: $settledOnDate")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricChipBadge("Full: ${dt.fullSalesTotal}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                                    MetricChipBadge("Empty: ${dt.emptyReturnTotal}", Color(0xFFD1FAE5), Color(0xFF065F46))
                                }
                            }
                            if (idx < snapshot.dateWiseTotals.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }

                    if (snapshot.settlementHistory.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("report_recent_settlements_section")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = Color(0xFF047857),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Recent Pending Settlements (${snapshot.settlementHistory.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF065F46)
                            )
                        }
                        snapshot.settlementHistory.take(10).forEach { rec ->
                            Text(
                                text = "${rec.businessDate} • ${rec.staffName} • ${rec.productName}: +${rec.settledQuantity} empty returned",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 5. Read-Only Legacy Temporary Manual Sales Archive (preserves historical data)
        if (snapshot.legacyArchive.totalActiveSalesCount > 0) {
            item(key = "legacy_manual_archive_card") {
                val legacy = snapshot.legacyArchive
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_legacy_archive_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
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
                                    text = "Archived Legacy Manual Sales (Read-Only)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${legacy.totalActiveSalesCount} invoice(s) • Full: ${legacy.totalFullDelivered} • Empty: ${legacy.totalEmptyCollected} • AED ${String.format(Locale.US, "%.2f", legacy.totalSalesAed)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { showLegacyArchive = !showLegacyArchive }) {
                                Text(if (showLegacyArchive) "Hide" else "View")
                                Icon(
                                    imageVector = if (showLegacyArchive) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }
                        if (showLegacyArchive) {
                            Spacer(Modifier.height(4.dp))
                            legacy.recentSales.forEach { sale ->
                                Text(
                                    text = "${sale.businessDate} • ${sale.customerName} (${sale.staffName}): Full ${sale.totalFullDelivered} / Empty ${sale.totalEmptyCollected} • AED ${String.format(Locale.US, "%.2f", sale.totalAmountAed)}",
                                    style = MaterialTheme.typography.bodySmall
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
internal fun MetricChipBadge(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = contentColor
        )
    }
}
