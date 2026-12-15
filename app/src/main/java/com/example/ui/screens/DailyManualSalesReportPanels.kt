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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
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
import com.example.data.model.DailyManualSalesReportSnapshot
import com.example.ui.components.DateSelectorBar
import java.util.Locale

@Composable
internal fun DailyManualSalesReportsPanel(
    snapshot: DailyManualSalesReportSnapshot,
    selectedDate: String,
    onDateSelected: (String) -> Unit
) {
    var showLegacyArchive by remember { mutableStateOf(false) }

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

        // Overall Daily Totals — Full Sales & Empty Returns ALWAYS separated
        item(key = "overall_daily_totals") {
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
                            text = "DAILY FULL SALES",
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
                            text = "DAILY EMPTY RETURNS",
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
        }

        // 1. Staff-Wise Totals (Full Sales vs Empty Returns)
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
                        Icon(Icons.Filled.Group, contentDescription = null, tint = Color(0xFF0B63CE))
                        Text(
                            text = "Staff-Wise Totals ($selectedDate)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (snapshot.staffTotalsForSelectedDate.isEmpty()) {
                        Text(
                            text = "No staff entries recorded for $selectedDate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.staffTotalsForSelectedDate.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.staffName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (row.hasReturnSubmission) "One-Time Return: Submitted" else "One-Time Return: Pending",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (row.hasReturnSubmission) Color(0xFF047857) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricChipBadge("Full: ${row.fullSalesTotal}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                                    MetricChipBadge("Empty: ${row.emptyReturnTotal}", Color(0xFFD1FAE5), Color(0xFF065F46))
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

        // 2. Category-Wise Totals (LPG, Industrial Gas, MCG)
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
                        Icon(Icons.Filled.Inventory2, contentDescription = null, tint = Color(0xFF0B63CE))
                        Text(
                            text = "Category-Wise Totals ($selectedDate)",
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

                    if (snapshot.lpgBrandTotalsForSelectedDate.any { it.fullSalesTotal > 0 || it.emptyReturnTotal > 0 }) {
                        HorizontalDivider()
                        Text(
                            text = "LPG Brand Breakdown",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0B63CE)
                        )
                        snapshot.lpgBrandTotalsForSelectedDate.forEach { brand ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(brand.brandName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Full: ${brand.fullSalesTotal} • Empty: ${brand.emptyReturnTotal}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Gas Type & Brand-Wise Totals
        item(key = "gas_brand_wise_report_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_gas_brand_wise_card"),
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
                        Icon(Icons.Filled.Assessment, contentDescription = null, tint = Color(0xFF0B63CE))
                        Text(
                            text = "Gas-Type & Brand Report ($selectedDate)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (snapshot.gasAndBrandTotalsForSelectedDate.isEmpty()) {
                        Text(
                            text = "No gas items recorded for $selectedDate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.gasAndBrandTotalsForSelectedDate.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.category.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricChipBadge("Full: ${item.fullSalesTotal}", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                                    MetricChipBadge("Empty: ${item.emptyReturnTotal}", Color(0xFFD1FAE5), Color(0xFF065F46))
                                }
                            }
                            if (idx < snapshot.gasAndBrandTotalsForSelectedDate.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // 4. Date-Wise Totals Summary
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
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Color(0xFF0B63CE))
                        Text(
                            text = "Date-Wise Summary",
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
                                        text = "${dt.staffCount} staff • ${dt.entriesCount} line(s)",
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
