package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CylinderCoinLedgerEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.model.CylinderCoinLedgerStage
import com.example.data.model.StaffPersonalCoinsSummary
import com.example.data.repository.BonusEmergencyCoordinator
import com.example.ui.theme.CategoryEmeraldGreen
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.RoyalElectricBlue

/**
 * Compact Expandable / Collapsible Staff Dashboard card: MY COINS & REWARDS (Part 22).
 *
 * STRICT PRIVACY GUARANTEE (Parts 20.1 & 22):
 * - Displays ONLY this Staff's own Coins & cylinder settlement status.
 * - NEVER displays AED, conversion rates, salary values, company totals, or other Staff Coins.
 */
@Composable
fun StaffMyCoinsCard(
    summary: StaffPersonalCoinsSummary,
    ownTransactions: List<VehicleCoinTransactionEntity>,
    ownLedgerEntries: List<CylinderCoinLedgerEntity>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("staff_my_coins_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, CategoryEmeraldGreen.copy(alpha = 0.40f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Header Row (always visible, minimum 48dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("staff_my_coins_expand_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CategoryEmeraldGreen.copy(alpha = 0.14f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stars,
                            contentDescription = "My Coins and Rewards",
                            tint = CategoryEmeraldGreen,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "MY COINS & REWARDS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${summary.assignedVehicleName} • Tap to ${if (expanded) "collapse" else "view details"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CategoryEmeraldGreen.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${BonusEmergencyCoordinator.formatCoins(summary.currentMonthCoins)} Coins",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = CategoryEmeraldGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StaffCoinMiniMetric(
                            label = "Total Coins",
                            value = BonusEmergencyCoordinator.formatCoins(summary.totalCoinsEarned),
                            accent = CategoryEmeraldGreen,
                            modifier = Modifier.weight(1f)
                        )
                        StaffCoinMiniMetric(
                            label = "This Month",
                            value = BonusEmergencyCoordinator.formatCoins(summary.currentMonthCoins),
                            accent = RoyalElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                        StaffCoinMiniMetric(
                            label = "Pending Neg.",
                            value = BonusEmergencyCoordinator.formatCoins(summary.pendingNegativeCoins),
                            accent = CategoryMetallicOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Pending Empty Awaiting Store Scan: ${summary.pendingEmptyAwaitingStoreCount} • Verified & Settled Cylinders: ${summary.settledCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Note: Provisional negative Coins clear automatically once the returned Empty cylinder is physically scanned at Main Store.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (ownLedgerEntries.isNotEmpty()) {
                        Text(
                            text = "Cylinder Return Status (Recent)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        ownLedgerEntries.take(5).forEach { entry ->
                            val stageEnum = CylinderCoinLedgerStage.entries.firstOrNull { it.name == entry.stage }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${entry.qrCodeId} • ${entry.productName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        stageEnum?.label ?: entry.stage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (entry.isNegativeCleared) {
                                        "+${BonusEmergencyCoordinator.formatCoins(entry.settledPositiveCoins)} Coins"
                                    } else {
                                        "${BonusEmergencyCoordinator.formatCoins(entry.provisionalNegativeCoins)} (Pending)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entry.isNegativeCleared) CategoryEmeraldGreen else CategoryMetallicOrange
                                )
                            }
                        }
                    }

                    if (ownTransactions.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Recent Earned Coins",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        ownTransactions.take(5).forEach { tx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        tx.productName.ifBlank { tx.referenceId },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${tx.businessDate} • ${tx.rewardCategory.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${if (tx.coinsDelta >= 0) "+" else ""}${BonusEmergencyCoordinator.formatCoins(tx.coinsDelta)} Coins",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.coinsDelta >= 0) CategoryEmeraldGreen else CategoryMetallicOrange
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
private fun StaffCoinMiniMetric(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.10f)
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
