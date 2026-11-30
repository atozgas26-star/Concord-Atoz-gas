package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CylinderQrEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.model.CentralQrDashboardFilter
import com.example.data.model.CentralQrDashboardMetrics
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderFullDrilldown
import com.example.data.model.CylinderLocationType
import com.example.data.model.ProductCategory
import com.example.data.model.SmartQrReportKind
import com.example.data.model.StaffQrAllocationSummary
import com.example.data.model.UserRole
import com.example.data.repository.QrSmartDashboardReportBuilder
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch

/**
 * Central QR Management Dashboard (Sections 17 & 20).
 * - Admin: Full monitoring, filtering, drill-down & PDF/Excel report export.
 * - Owner View & Supervisor: Strictly Read-Only visibility to all 18 live KPIs, filters, cylinder drill-down & all 14 reports.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CentralQrManagementDashboardScreen(
    viewerRole: UserRole,
    metrics: CentralQrDashboardMetrics,
    allCylinders: List<CylinderQrEntity>,
    staffAllocations: List<StaffQrAllocationSummary>,
    auditEvents: List<QrSmartAuditEventEntity>,
    onRefreshMetrics: () -> Unit,
    onLoadCylinderDrilldown: suspend (String) -> CylinderFullDrilldown?,
    onExportSmartQrReport: (SmartQrReportKind, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf(CentralQrDashboardFilter()) }
    var activeDrilldown by remember { mutableStateOf<CylinderFullDrilldown?>(null) }

    val filteredCylinders = remember(allCylinders, filter) {
        QrSmartDashboardReportBuilder.filterCylinders(allCylinders, filter)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Central QR Dashboard", fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${viewerRole.displayLabel} • Live 18-KPI Tracking & 14 Reports",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("central_qr_dashboard_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshMetrics) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Metrics")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Cylinders (${filteredCylinders.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("14 Reports") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Audit") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item { Text("QR Sticker & Serial Lifecycle (8 KPIs)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold) }
                        item {
                            KpiGridRow("Generated", metrics.totalQrGenerated, RoyalElectricBlue, "Printed", metrics.totalQrPrinted, BrandGreenPrimary)
                        }
                        item {
                            KpiGridRow("Allocated Staff", metrics.totalQrAllocatedToStaff, RoyalElectricBlue, "Unused QR", metrics.totalUnusedQr, CategoryMetallicOrange)
                        }
                        item {
                            KpiGridRow("Spare Available", metrics.totalSpareQrAvailable, BrandGreenPrimary, "Assigned QR", metrics.totalAssignedQr, RoyalElectricBlue)
                        }
                        item {
                            KpiGridRow("Replaced QR", metrics.totalReplacedQr, CategoryMetallicOrange, "Retired QR", metrics.totalRetiredQr, BrandRedBright)
                        }

                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("Live Cylinder Status & Locations (10 KPIs)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        }
                        item {
                            KpiGridRow("Active Cylinders", metrics.totalActiveCylinders, RoyalElectricBlue, "Full / Empty", metrics.totalFullCylinders, BrandGreenPrimary, subtitle2 = "Empty: ${metrics.totalEmptyCylinders}")
                        }
                        item {
                            KpiGridRow("In Store", metrics.cylindersInStore, BrandGreenPrimary, "In Vehicles", metrics.cylindersInVehicles, RoyalElectricBlue)
                        }
                        item {
                            KpiGridRow("With Customers", metrics.cylindersWithCustomers, CategoryMetallicOrange, "At Refill Plant", metrics.cylindersInExternalRefill, CategoryMetallicOrange)
                        }
                        item {
                            KpiGridRow("JINU Pending", metrics.jinuPendingRefillCount, CategoryMetallicOrange, "Cust Empty Pending", metrics.customerEmptyPendingTotal, BrandRedBright)
                        }
                        item {
                            KpiGridRow("Old Empty Hold", metrics.oldEmptyCollectionCount, CategoryMetallicOrange, "Total Empty Active", metrics.totalEmptyCylinders, RoyalElectricBlue)
                        }

                        if (staffAllocations.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Staff-Wise QR Allocation Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            }
                            items(staffAllocations, key = { "alloc_${it.staffId}" }) { row ->
                                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(row.staffName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Allocated: ${row.totalAllocated} (Std ${row.standardAllocated} + Spare ${row.spareAllocated}) • Used: ${row.usedCount} • Unused Spare: ${row.unusedSpareCount} • Replaced: ${row.replacedCount} • Retired: ${row.retiredCount}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = filter.searchQuery,
                                        onValueChange = { filter = filter.copy(searchQuery = it) },
                                        label = { Text("Search QR Serial, Cylinder ID, Product, Brand, Customer, Vehicle") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("central_qr_search_input")
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        FilterChip(
                                            selected = filter.fillStatusFilter == null,
                                            onClick = { filter = filter.copy(fillStatusFilter = null) },
                                            label = { Text("All Fill", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        CylinderFillStatus.entries.forEach { st ->
                                            FilterChip(
                                                selected = filter.fillStatusFilter == st,
                                                onClick = { filter = filter.copy(fillStatusFilter = if (filter.fillStatusFilter == st) null else st) },
                                                label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                        FilterChip(
                                            selected = filter.qrStatusFilter == "ACTIVE",
                                            onClick = { filter = filter.copy(qrStatusFilter = if (filter.qrStatusFilter == "ACTIVE") "" else "ACTIVE") },
                                            label = { Text("Active Only", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        FilterChip(
                                            selected = filter.qrStatusFilter == "RETIRED",
                                            onClick = { filter = filter.copy(qrStatusFilter = if (filter.qrStatusFilter == "RETIRED") "" else "RETIRED") },
                                            label = { Text("Retired Only", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CylinderLocationType.entries.forEach { loc ->
                                            FilterChip(
                                                selected = filter.locationFilter == loc,
                                                onClick = { filter = filter.copy(locationFilter = if (filter.locationFilter == loc) null else loc) },
                                                label = { Text(loc.label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ProductCategory.entries.forEach { cat ->
                                            FilterChip(
                                                selected = filter.categoryFilter == cat,
                                                onClick = { filter = filter.copy(categoryFilter = if (filter.categoryFilter == cat) null else cat) },
                                                label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(filteredCylinders.take(150), key = { it.qrCodeId }) { cyl ->
                            val color = if (!cyl.isActive) BrandRedBright else if (cyl.fillStatus == CylinderFillStatus.FULL) BrandGreenPrimary else CategoryMetallicOrange
                            Card(
                                onClick = {
                                    scope.launch {
                                        activeDrilldown = onLoadCylinderDrilldown(cyl.qrCodeId)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(cyl.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                                        Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.16f)) {
                                            Text(
                                                text = if (!cyl.isActive) "RETIRED → ${cyl.replacedByQrCodeId}" else "${cyl.fillStatus.label.uppercase()} • ${cyl.locationType.label}",
                                                color = color,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "${cyl.productName} • ${cyl.companyName} • ${cyl.cylinderSize}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Identity: ${cyl.effectiveCylinderId} • Holder: ${cyl.locationDisplayLabel} • Tap for full drill-down",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Text(
                                "All 14 Smart QR Tracking & Stock Reports (PDF & Excel)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        items(SmartQrReportKind.entries, key = { it.name }) { kind ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.Assessment, contentDescription = null, tint = RoyalElectricBlue)
                                        Column(Modifier.weight(1f)) {
                                            Text(kind.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(kind.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onExportSmartQrReport(kind, true) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("export_pdf_${kind.name}")
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { onExportSmartQrReport(kind, false) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("export_excel_${kind.name}")
                                        ) {
                                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Excel (.xlsx)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item {
                            Text(
                                "Immutable QR Audit Trail (${auditEvents.size} events)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        items(auditEvents.take(150), key = { it.id }) { ev ->
                            val color = if (ev.eventType.contains("REJECT", ignoreCase = true) || ev.eventType.contains("RETIRED", ignoreCase = true)) BrandRedBright else RoyalElectricBlue
                            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, color.copy(alpha = 0.35f))) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(ev.eventType, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = color)
                                        Text(ev.businessDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (ev.activeQrCodeId.isNotBlank()) {
                                        Text("QR: ${ev.activeQrCodeId}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(ev.details, style = MaterialTheme.typography.bodySmall)
                                    Text("Actor: ${ev.actorName} (${ev.actorRole})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Individual Cylinder Full Drill-Down Dialog (across all QR replacements!)
    activeDrilldown?.let { drill ->
        AlertDialog(
            onDismissRequest = { activeDrilldown = null },
            title = {
                Column {
                    Text(drill.activeCylinder.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Cylinder Identity: ${drill.activeCylinder.effectiveCylinderId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            "${drill.activeCylinder.productName} • ${drill.activeCylinder.companyName} • ${drill.activeCylinder.cylinderSize}\n" +
                                "Status: ${drill.activeCylinder.fillStatus.label} • Location: ${drill.activeCylinder.locationDisplayLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (drill.previousQrIds.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Previous Retired QRs: ${drill.previousQrIds.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CategoryMetallicOrange,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Text("Complete Movement History (${drill.scanLogs.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    items(drill.scanLogs.take(40), key = { it.id }) { log ->
                        Text(
                            "• [${log.businessDate}] ${log.qrCodeId} • ${log.operationTitle}: ${log.beforeStatus} → ${log.afterStatus} by ${log.actorName}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (drill.replacements.isNotEmpty()) {
                        item {
                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            Text("QR Replacements (${drill.replacements.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        items(drill.replacements, key = { "dr_${it.id}" }) { rep ->
                            Text(
                                "• ${rep.oldQrCodeId} → ${rep.newQrCodeId} (${rep.status}) • ${rep.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CategoryMetallicOrange
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeDrilldown = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun KpiGridRow(
    title1: String,
    val1: Int,
    color1: Color,
    title2: String,
    val2: Int,
    color2: Color,
    subtitle2: String? = null
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = color1.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, color1.copy(alpha = 0.35f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(val1.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color1)
                Text(title1, style = MaterialTheme.typography.labelSmall, color = color1)
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = color2.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, color2.copy(alpha = 0.35f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(val2.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color2)
                Text(subtitle2 ?: title2, style = MaterialTheme.typography.labelSmall, color = color2)
            }
        }
    }
}
