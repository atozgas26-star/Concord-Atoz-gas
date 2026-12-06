package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.VehicleEmptyReturnBatchEntity
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.StatusAvailableGreen

/**
 * Simple Inventory Overview Card (v9.6.0):
 * Crisp, bold live summary of **Full Stock**, **Empty Stock**, **Store Stock**, **Vehicle Stock**,
 * plus **Low Stock Notifications** with 1-tap navigation.
 */
@Composable
fun SimpleInventoryOverviewCard(
    totalFullStock: Int,
    totalEmptyStock: Int,
    storeFullStock: Int,
    storeEmptyStock: Int,
    vehicleFullStock: Int,
    vehicleEmptyStock: Int,
    lowStockCount: Int,
    onOpenStoreStock: () -> Unit,
    onOpenVehicleStock: () -> Unit,
    onOpenLowStock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
        border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("simple_inventory_overview_card")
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
                    text = "LIVE INVENTORY OVERVIEW",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ElectricBlueBright else RoyalBlueDeep
                )
                if (lowStockCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ErrorDarkRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ErrorDarkRed.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clickable(onClick = onOpenLowStock)
                            .testTag("simple_low_stock_alert_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Low Stock Alert",
                                tint = ErrorDarkRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$lowStockCount Low Stock",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ErrorDarkRed
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimpleMetricBox(
                    label = "Full Stock",
                    primary = totalFullStock.toString(),
                    secondary = "All Locations",
                    accent = RoyalElectricBlue,
                    isDark = isDark,
                    onClick = onOpenStoreStock,
                    modifier = Modifier.weight(1f)
                )
                SimpleMetricBox(
                    label = "Empty Stock",
                    primary = totalEmptyStock.toString(),
                    secondary = "All Locations",
                    accent = MetallicOrange,
                    isDark = isDark,
                    onClick = onOpenStoreStock,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimpleMetricBox(
                    label = "Store Stock",
                    primary = "${storeFullStock}F / ${storeEmptyStock}E",
                    secondary = "Main Store",
                    accent = StatusAvailableGreen,
                    isDark = isDark,
                    onClick = onOpenStoreStock,
                    modifier = Modifier.weight(1f)
                )
                SimpleMetricBox(
                    label = "Vehicle Stock",
                    primary = "${vehicleFullStock}F / ${vehicleEmptyStock}E",
                    secondary = "Active Fleet",
                    accent = ElectricBlueBright,
                    isDark = isDark,
                    onClick = onOpenVehicleStock,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SimpleMetricBox(
    label: String,
    primary: String,
    secondary: String,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) RoyalBlueDeep.copy(alpha = 0.35f) else PlatinumWhiteBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = primary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Dedicated Admin/Owner Dashboard Section: **Vehicle Empty Returns – Pending** (v9.6.0).
 * Displays live Vehicle Empty Stock, Empty Return Pending, Store Empty Stock, Today's Vehicle Returns,
 * and clickable pending return items to open Return Details & Confirm Store Receive.
 */
@Composable
fun VehicleEmptyReturnsPendingDashboardSection(
    batches: List<VehicleEmptyReturnBatchEntity>,
    selectedDate: String,
    vehicleEmptyStockTotal: Int,
    storeEmptyStockTotal: Int,
    isReadOnly: Boolean,
    onOpenVehicleEmptyReturns: (focusBatchKey: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val pendingBatches = batches.filter {
        it.parsedStatus == VehicleEmptyReturnStatus.PENDING ||
            it.parsedStatus == VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED
    }
    val pendingCylinderCount = pendingBatches.sumOf { it.pendingQty }
    val todayReturnsCount = batches.filter { it.businessDate == selectedDate }.sumOf { it.totalScannedQty }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
        border = BorderStroke(
            1.4.dp,
            if (pendingBatches.isNotEmpty()) MetallicOrange.copy(alpha = 0.65f)
            else RoyalElectricBlue.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_vehicle_empty_returns_pending_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PendingActions,
                        contentDescription = null,
                        tint = if (pendingBatches.isNotEmpty()) MetallicOrange else RoyalElectricBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Vehicle Empty Returns – Pending",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                        Text(
                            text = if (isReadOnly) "View-Only • Live Vehicle → Store Empty Returns"
                            else "Scan, verify & confirm Store Empty Stock receipt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (pendingCylinderCount > 0) MetallicOrange.copy(alpha = 0.16f)
                    else StatusAvailableGreen.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (pendingCylinderCount > 0) "$pendingCylinderCount PENDING" else "ALL CLEAR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (pendingCylinderCount > 0) MetallicOrange else StatusAvailableGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 4 live compact counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactCounterPill("Veh Empty", vehicleEmptyStockTotal.toString(), RoyalElectricBlue, Modifier.weight(1f))
                CompactCounterPill("Pending", pendingCylinderCount.toString(), MetallicOrange, Modifier.weight(1f))
                CompactCounterPill("Store Empty", storeEmptyStockTotal.toString(), StatusAvailableGreen, Modifier.weight(1f))
                CompactCounterPill("Today Ret.", todayReturnsCount.toString(), ElectricBlueBright, Modifier.weight(1f))
            }

            // Show up to 2 latest pending return rows right on the dashboard
            pendingBatches.take(2).forEach { b ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) RoyalBlueDeep.copy(alpha = 0.35f) else PlatinumWhiteBg,
                    border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenVehicleEmptyReturns(b.returnKey) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${b.vehicleName} • ${b.staffName} (${b.pendingQty} Empty)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${b.productSummary} • ${b.brandSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Open →",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoyalElectricBlue
                        )
                    }
                }
            }

            Button(
                onClick = { onOpenVehicleEmptyReturns(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("dashboard_open_vehicle_empty_returns_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (pendingBatches.isNotEmpty()) MetallicOrange else RoyalElectricBlue
                )
            ) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (pendingBatches.isNotEmpty()) "OPEN PENDING EMPTY RETURNS (${pendingBatches.size})"
                    else "VEHICLE → STORE EMPTY RETURNS & REPORTS",
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactCounterPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isDark) RoyalBlueDeep.copy(alpha = 0.28f) else PlatinumWhiteBg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
