package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AnomalyVerificationStatus
import com.example.data.local.CentralSmartAuditLogEntity
import com.example.data.local.DailyStockReconciliationEntity
import com.example.data.local.ReconciliationVerificationStatus
import com.example.data.local.SmartAnomalyAlertEntity
import com.example.data.local.SmartAnomalyType
import com.example.data.local.SmartLowStockThresholdEntity
import com.example.data.repository.BusinessIntelligenceSecurityCoordinator
import com.example.data.repository.BusinessIntelligenceSnapshot
import com.example.data.repository.CustomerOutstandingRow
import com.example.data.repository.SmartLowStockAlertRow
import com.example.data.repository.StaffPerformanceAttendanceRow
import com.example.data.repository.StaffVehicleTrackingRow
import com.example.ui.theme.CaGasPrimaryBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SuccessGreen = Color(0xFF16A36A)
private val WarningAmber = Color(0xFFF59E0B)
private val AlertRed = Color(0xFFE54848)
private val ElectricCyan = Color(0xFF16C7E8)
private val DarkNavy = Color(0xFF172B45)

internal fun formatBiTime(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(ms))
}

@Composable
internal fun BiSectionCard(
    title: String,
    subtitle: String? = null,
    accentColor: Color = CaGasPrimaryBlue,
    testTagValue: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (testTagValue != null) it.testTag(testTagValue) else it },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
internal fun BiMiniBarChart(
    items: List<Pair<String, Int>>,
    barColor: Color = CaGasPrimaryBlue
) {
    if (items.isEmpty()) {
        Text(
            text = "No movement records available yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val maxVal = (items.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val count = items.size.coerceAtLeast(1)
            val gap = 10f
            val barWidth = ((size.width - gap * (count + 1)) / count).coerceAtLeast(10f)
            items.forEachIndexed { idx, (_, value) ->
                val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                val barHeight = size.height * ratio
                val x = gap + idx * (barWidth + gap)
                val y = size.height - barHeight
                drawRoundRect(
                    color = barColor.copy(alpha = 0.14f),
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            items.forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                    Text(
                        text = label.take(6),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun BiOverviewTabContent(
    snapshot: BusinessIntelligenceSnapshot?
) {
    if (snapshot == null) {
        BiSectionCard(title = "Loading Business Intelligence", subtitle = "Computing live stock, movement and performance...") {}
        return
    }

    BiSectionCard(
        title = "Daily Operations & Cylinder Balance",
        subtitle = "Business Date: ${snapshot.businessDate}",
        testTagValue = "bi_overview_summary_card"
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiMetricPill("Today Deliveries", "${snapshot.dailySalesAndDeliveries}", CaGasPrimaryBlue, Modifier.weight(1f))
            BiMetricPill("Empty Collected", "${snapshot.dailyEmptyCollected}", SuccessGreen, Modifier.weight(1f))
            BiMetricPill("Today Purchases", "${snapshot.dailyPurchases}", ElectricCyan, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiMetricPill("Weekly Deliv.", "${snapshot.weeklyDeliveriesTotal}", CaGasPrimaryBlue, Modifier.weight(1f))
            BiMetricPill("Monthly Deliv.", "${snapshot.monthlyDeliveriesTotal}", DarkNavy, Modifier.weight(1f))
            BiMetricPill("Store F/E", "${snapshot.storeFullBalance}/${snapshot.storeEmptyBalance}", WarningAmber, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiMetricPill("Total Full Stock", "${snapshot.totalFullBalance}", SuccessGreen, Modifier.weight(1f))
            BiMetricPill("Total Empty Stock", "${snapshot.totalEmptyBalance}", CaGasPrimaryBlue, Modifier.weight(1f))
            BiMetricPill("Vehicle F/E", "${snapshot.vehicleFullBalance}/${snapshot.vehicleEmptyBalance}", ElectricCyan, Modifier.weight(1f))
        }
    }

    BiSectionCard(
        title = "7-Day Delivery Trend",
        subtitle = "Full cylinders delivered across the last 7 business days"
    ) {
        BiMiniBarChart(
            items = snapshot.weeklySeries.map { it.label to it.deliveriesQty },
            barColor = CaGasPrimaryBlue
        )
    }

    BiSectionCard(
        title = "Monthly Performance Trend",
        subtitle = "Weekly delivery volume over the current month"
    ) {
        BiMiniBarChart(
            items = snapshot.monthlySeries.map { it.label to it.deliveriesQty },
            barColor = DarkNavy
        )
    }

    BiSectionCard(
        title = "Brand-Wise Stock Breakdown",
        subtitle = "Arab Gas, Emirates Gas & Industrial/Specialty stock"
    ) {
        snapshot.brandWiseStock.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(row.brandName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Full: ${row.fullCount}  •  Empty: ${row.emptyCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CaGasPrimaryBlue,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    BiSectionCard(
        title = "Gas Category Movement",
        subtitle = "LPG, Industrial Gas & MCG stock & movement"
    ) {
        BiMiniBarChart(
            items = snapshot.categoryMovements.map { it.categoryName to (it.deliveredQty + it.emptyReturnedQty) },
            barColor = SuccessGreen
        )
        snapshot.categoryMovements.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(row.categoryName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Stock F:${row.currentFullStock}/E:${row.currentEmptyStock} • Deliv:${row.deliveredQty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    BiSectionCard(
        title = "Vehicle-Wise Stock Summary",
        subtitle = "Live Full & Empty stock across active fleet vehicles"
    ) {
        snapshot.vehicleWiseStock.forEach { v ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${v.vehicleName} (${v.staffName})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Full: ${v.fullStock} • Empty: ${v.emptyStock}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CaGasPrimaryBlue
                )
            }
        }
    }

    BiSectionCard(
        title = "Purchase & Distribution History (${snapshot.purchaseAndDistributionHistory.size})",
        subtitle = "Verified Sivan Refill Purchases, Purchase QR & Fleet Distributions"
    ) {
        if (snapshot.purchaseAndDistributionHistory.isEmpty()) {
            Text("No purchase or distribution records yet.", style = MaterialTheme.typography.bodySmall)
        } else {
            snapshot.purchaseAndDistributionHistory.take(12).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${row.brandName} • ${row.detail}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        Text("${row.businessDate} • ${row.reference} • ${row.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Qty ${row.quantity}", fontWeight = FontWeight.Bold, color = CaGasPrimaryBlue, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    BiSectionCard(
        title = "Profitability Verification",
        accentColor = if (snapshot.hasValidProfitData) SuccessGreen else WarningAmber,
        testTagValue = "bi_profit_guard_card"
    ) {
        Text(
            text = snapshot.profitSummaryLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun BiMetricPill(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontWeight = FontWeight.ExtraBold, color = tint, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun BiSmartAlertsAndLowStockTab(
    isAdmin: Boolean,
    alerts: List<SmartAnomalyAlertEntity>,
    lowStockAlerts: List<SmartLowStockAlertRow>,
    thresholds: List<SmartLowStockThresholdEntity>,
    onRunScan: () -> Unit,
    onVerifyAlert: (Long, String) -> Unit,
    onEditThreshold: (SmartLowStockThresholdEntity) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bi_anomaly_disclaimer_banner"),
        shape = RoundedCornerShape(14.dp),
        color = WarningAmber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.GppMaybe, contentDescription = "Investigation Disclaimer", tint = WarningAmber)
            Text(
                text = BusinessIntelligenceSecurityCoordinator.ANOMALY_DISCLAIMER,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (isAdmin) {
        Button(
            onClick = onRunScan,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bi_run_anomaly_scan_button"),
            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
        ) {
            Icon(Icons.Default.FactCheck, contentDescription = "Run Anomaly Scan")
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("Run Smart Theft & Anomaly Scan")
        }
    }

    BiSectionCard(
        title = "Detected Anomaly Alerts (${alerts.size})",
        subtitle = "Duplicate QR, Unauthorized Transfers, Mismatches, Unexpected Drops & Failed Operations",
        accentColor = AlertRed
    ) {
        if (alerts.isEmpty()) {
            Text("No active security anomalies detected.", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
        } else {
            alerts.take(25).forEach { alert ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (alert.severity == "CRITICAL") AlertRed.copy(alpha = 0.4f) else WarningAmber.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(SmartAnomalyType.labelOf(alert.alertType), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(AnomalyVerificationStatus.labelOf(alert.verificationStatus), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CaGasPrimaryBlue)
                        }
                        Text(alert.details, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Staff: ${alert.staffName.ifBlank { "System" }} • Vehicle: ${alert.vehicleName.ifBlank { "Main Store" }} • QR: ${alert.qrSerialNumber.ifBlank { "N/A" }} • ${formatBiTime(alert.timestampMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (alert.previousStockSummary.isNotBlank() || alert.currentStockSummary.isNotBlank()) {
                            Text(
                                "Stock: ${alert.previousStockSummary.ifBlank { "—" }} → ${alert.currentStockSummary.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (isAdmin && alert.verificationStatus == AnomalyVerificationStatus.PENDING_INVESTIGATION) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { onVerifyAlert(alert.id, AnomalyVerificationStatus.UNDER_INVESTIGATION) },
                                    modifier = Modifier.testTag("bi_verify_alert_investigate_${alert.id}")
                                ) { Text("Investigate") }
                                OutlinedButton(
                                    onClick = { onVerifyAlert(alert.id, AnomalyVerificationStatus.DISMISSED_FALSE_POSITIVE) }
                                ) { Text("Dismiss") }
                                Button(
                                    onClick = { onVerifyAlert(alert.id, AnomalyVerificationStatus.CONFIRMED_ISSUE) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed)
                                ) { Text("Confirm") }
                            }
                        }
                    }
                }
            }
        }
    }

    BiSectionCard(
        title = "Smart Low Stock Alerts (${lowStockAlerts.size})",
        subtitle = "Alerts only — never creates automatic purchases",
        accentColor = WarningAmber,
        testTagValue = "bi_low_stock_section"
    ) {
        if (lowStockAlerts.isEmpty()) {
            Text("All configured brands and categories are above minimum stock levels.", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
        } else {
            lowStockAlerts.forEach { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = WarningAmber.copy(alpha = 0.10f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${item.targetName} (${item.cylinderState})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Current: ${item.currentStock} / Min: ${item.minimumStock} • Shortage: ${item.shortage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertRed
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text("Configured Minimum Stock Levels", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        thresholds.forEach { t ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(t.targetName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text("Min Full: ${t.minFullQty} • Min Empty: ${t.minEmptyQty}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = { onEditThreshold(t) },
                        modifier = Modifier.testTag("bi_edit_threshold_${t.thresholdKey}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Threshold")
                        Text("Edit")
                    }
                }
            }
        }
    }
}

@Composable
internal fun BiReconciliationTab(
    isAdmin: Boolean,
    rows: List<DailyStockReconciliationEntity>,
    onCompute: () -> Unit,
    onVerifyRow: (String) -> Unit
) {
    BiSectionCard(
        title = "Daily Stock Reconciliation Formula",
        subtitle = "Opening Stock + Received + Transfers In - Deliveries - Transfers Out = Expected Closing Stock",
        accentColor = CaGasPrimaryBlue
    ) {
        Text(
            text = "Safeguard: Reconciliation NEVER overwrites existing cylinder ownership, QR registrations, or stock balances. Admin verification is mandatory.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isAdmin) {
            Button(
                onClick = onCompute,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bi_compute_reconciliation_button"),
                colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
            ) {
                Icon(Icons.Default.FactCheck, contentDescription = "Compute Daily Reconciliation")
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Compute Today's Stock Reconciliation")
            }
        }
    }

    BiSectionCard(
        title = "Reconciliation Ledger (${rows.size} rows)",
        subtitle = "Main Store & Vehicles across Full/Empty, Brands & Gas Categories"
    ) {
        if (rows.isEmpty()) {
            Text("No reconciliation snapshot recorded yet for this date.", style = MaterialTheme.typography.bodySmall)
        } else {
            rows.take(40).forEach { row ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (row.hasDiscrepancy) WarningAmber.copy(alpha = 0.10f) else SuccessGreen.copy(alpha = 0.08f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${row.vehicleName} • ${row.groupName} (${row.gasCategory.ifBlank { row.brandName }})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text(row.verificationStatus, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (row.hasDiscrepancy) WarningAmber else SuccessGreen)
                        }
                        Text(
                            "Full — Open:${row.openingFull} +Rec:${row.receivedFull} +In:${row.transfersInFull} -Del:${row.deliveriesFull} -Out:${row.transfersOutFull} = Exp:${row.expectedClosingFull} vs Rec:${row.recordedClosingFull} (Diff ${row.discrepancyFull})",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            "Empty — Open:${row.openingEmpty} +Rec:${row.receivedEmpty} +In:${row.transfersInEmpty} -Del:${row.deliveriesEmpty} -Out:${row.transfersOutEmpty} = Exp:${row.expectedClosingEmpty} vs Rec:${row.recordedClosingEmpty} (Diff ${row.discrepancyEmpty})",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (isAdmin && row.verificationStatus == ReconciliationVerificationStatus.PENDING_ADMIN_VERIFICATION) {
                            OutlinedButton(
                                onClick = { onVerifyRow(row.reconciliationKey) }
                            ) {
                                Icon(
                                    imageVector = if (row.hasDiscrepancy) Icons.Default.Warning else Icons.Default.CheckCircle,
                                    contentDescription = "Verify Reconciliation"
                                )
                                Text(if (row.hasDiscrepancy) "Verify Discrepancy" else "Verify Matched")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BiCustomerOutstandingTab(
    rows: List<CustomerOutstandingRow>
) {
    BiSectionCard(
        title = "Customer Outstanding Management (${rows.size})",
        subtitle = "Unified from existing Customer Master & delivery records — no duplicate customer accounts",
        testTagValue = "bi_customer_outstanding_card"
    ) {
        if (rows.isEmpty()) {
            Text("No customer records found yet.", style = MaterialTheme.typography.bodySmall)
        } else {
            rows.take(40).forEach { c ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(c.customerName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("Pending Empty: ${c.pendingEmptyReturns}", fontWeight = FontWeight.Bold, color = if (c.pendingEmptyReturns > 0) AlertRed else SuccessGreen, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "Full Held: ${c.fullCylindersHeld} • Empty Collected: ${c.emptyCylindersCollected} • Exchanges: ${c.exchangeHistoryCount} • Txs: ${c.transactionHistoryCount}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        val paymentLabel = if (c.hasPaymentRecords) {
                            "Outstanding Payment: AED ${"%.2f".format(c.outstandingPaymentAed)}"
                        } else {
                            "No invoice/payment records on file"
                        }
                        Text(paymentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BiStaffPerformanceAndTrackingTab(
    performanceRows: List<StaffPerformanceAttendanceRow>,
    trackingRows: List<StaffVehicleTrackingRow>,
    onOpenLiveTracking: () -> Unit
) {
    BiSectionCard(
        title = "Staff Vehicle Tracking (On-Duty Only)",
        subtitle = "Transparent foreground tracking — automatically stops when Staff ends duty",
        testTagValue = "bi_staff_tracking_card"
    ) {
        OutlinedButton(
            onClick = onOpenLiveTracking,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.LocationOn, contentDescription = "Open Live Staff Tracking")
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("Open Live Fleet Tracking Map & Route History")
        }
        trackingRows.forEach { t ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${t.staffName} (${t.vehicleName})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Status: ${t.dutyStatusLabel} • Points: ${t.routePointsToday} • Last: ${formatBiTime(t.lastUpdateMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    if (t.isOnDuty) "ON DUTY" else "STOPPED",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (t.isOnDuty) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    BiSectionCard(
        title = "Staff Performance, Attendance & Bonus Coins",
        subtitle = "Bonus rules preserved: Oxygen/Nitrogen = 0.10 coin • Other gases = 0.20 coin",
        testTagValue = "bi_staff_performance_card"
    ) {
        performanceRows.forEach { s ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.staffName} • ${s.vehicleName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(s.attendanceStatus, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CaGasPrimaryBlue)
                    }
                    Text(
                        "Today: ${s.dailyDeliveryCount} deliv (F:${s.dailyFullDelivered} / E:${s.dailyEmptyCollected}) • Month: ${s.monthlyDeliveryCount} • Return: ${s.returnPerformancePercent}%",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        "Vehicle Stock: Full ${s.vehicleFullStock} / Empty ${s.vehicleEmptyStock}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    val bonusText = if (s.bonusValueAedVisible != null) {
                        "Bonus Coins: ${"%.2f".format(s.bonusCoinBalance)} (Value: AED ${"%.2f".format(s.bonusValueAedVisible)})"
                    } else {
                        "Bonus Coins: ${"%.2f".format(s.bonusCoinBalance)}"
                    }
                    Text(bonusText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SuccessGreen)
                }
            }
        }
    }
}

@Composable
internal fun BiSecureAuditLogTab(
    isAdmin: Boolean,
    logs: List<CentralSmartAuditLogEntity>,
    onExportCsv: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bi_append_only_audit_banner"),
        shape = RoundedCornerShape(14.dp),
        color = CaGasPrimaryBlue.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Append-Only Security", tint = CaGasPrimaryBlue)
            Text(
                text = "Strictly Append-Only Smart Audit Log. Historical entries cannot be edited or deleted by ordinary users.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (isAdmin) {
        Button(
            onClick = onExportCsv,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bi_export_audit_csv_button"),
            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
        ) {
            Icon(Icons.Default.Download, contentDescription = "Export Audit CSV")
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("Export Audit Log Report (CSV)")
        }
    }

    BiSectionCard(
        title = "Centralized Audit Trail (${logs.size} entries)",
        subtitle = "Newest records first"
    ) {
        if (logs.isEmpty()) {
            Text("No audit entries recorded yet.", style = MaterialTheme.typography.bodySmall)
        } else {
            logs.take(50).forEach { log ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.actionPerformed, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text(formatBiTime(log.timestampMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "User: ${log.userName} (${log.userRole}) • Vehicle: ${log.vehicleName.ifBlank { "Store" }} • QR: ${log.qrSerialNumber.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (log.previousValue.isNotBlank() || log.newValue.isNotBlank()) {
                            Text(
                                "Prev: ${log.previousValue.ifBlank { "—" }} → New: ${log.newValue.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CaGasPrimaryBlue
                            )
                        }
                    }
                }
            }
        }
    }
}
