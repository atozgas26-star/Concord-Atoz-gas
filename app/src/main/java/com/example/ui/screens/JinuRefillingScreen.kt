package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.JinuRefillOrderEntity
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.UserRole
import com.example.data.repository.QrSmartWorkflowCoordinator
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue

/**
 * Dedicated JINU – REFILLING module (Section 6).
 * - Dedicated to Staff JINU (write), Admin (full), Owner & Supervisor (strictly view-only).
 * - Supports ALL existing & future LPG and Industrial Gas products from Product Master.
 * - Tracks Empty Take-Out for Refill -> Refilled Full Return to Store -> Pending Refill Balance & History.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JinuRefillingScreen(
    viewerRole: UserRole,
    actorDisplayName: String,
    allRefillOrders: List<JinuRefillOrderEntity>,
    pendingRefillOrders: List<JinuRefillOrderEntity>,
    onOpenBatchScanner: (SmartQrBatchWorkflow) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val canView = QrSmartWorkflowCoordinator.canAccessJinuRefilling(viewerRole, actorDisplayName)
    val canWrite = QrSmartWorkflowCoordinator.canExecuteJinuRefillingWrite(viewerRole, actorDisplayName)
    var selectedTab by remember { mutableIntStateOf(0) }

    val returnedCount = remember(allRefillOrders) { allRefillOrders.count { it.status == "RETURNED_FULL" } }
    val pendingByProduct = remember(pendingRefillOrders) {
        pendingRefillOrders.groupBy { "${it.productName} (${it.brandCompany} ${it.cylinderSize})" }
            .mapValues { it.value.size }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("JINU – REFILLING", fontWeight = FontWeight.ExtraBold)
                        Text(
                            if (canWrite) "LPG & Industrial Refill Plant Tracking" else "${viewerRole.displayLabel} • Read-Only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("jinu_refill_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (!canView) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Restricted", tint = CategoryMetallicOrange, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(10.dp))
                Text("JINU – REFILLING Restricted", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Only Staff JINU, Admin, Owner View, and Supervisor can open the Refilling module.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Operations & Pending (${pendingRefillOrders.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Refill History (${allRefillOrders.size})") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // KPI Summary Row
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JinuKpiCard("Pending at Plant", pendingRefillOrders.size, CategoryMetallicOrange, Modifier.weight(1f))
                        JinuKpiCard("Returned Full", returnedCount, BrandGreenPrimary, Modifier.weight(1f))
                        JinuKpiCard("Total Cycles", allRefillOrders.size, RoyalElectricBlue, Modifier.weight(1f))
                    }
                }

                if (selectedTab == 0) {
                    if (canWrite) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.4f))
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Batch QR Refill Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        "Supports ALL current & future LPG and Industrial Gas cylinders from Product Master. Scan multiple cylinders and press SAVE ENTRY once.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { onOpenBatchScanner(SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("jinu_take_empty_out_button")
                                    ) {
                                        Icon(Icons.Default.LocalGasStation, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("1. Take Empty for Refill (QR Batch)", fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = { onOpenBatchScanner(SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("jinu_return_full_store_button")
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("2. Return Refilled Full to Store (QR Batch)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (pendingByProduct.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = CategoryMetallicOrange.copy(alpha = 0.1f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Pending Refill Balance by Product", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    pendingByProduct.forEach { (label, qty) ->
                                        Text("• $label: $qty cylinder(s) at Refill Plant", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Cylinders Currently Out for Refilling (${pendingRefillOrders.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (pendingRefillOrders.isEmpty()) {
                        item {
                            Text(
                                "No cylinders currently pending at refill plant.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(pendingRefillOrders, key = { it.id }) { order ->
                            JinuRefillOrderCard(order)
                        }
                    }
                } else {
                    if (allRefillOrders.isEmpty()) {
                        item {
                            Text(
                                "No refill history recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(allRefillOrders, key = { it.id }) { order ->
                            JinuRefillOrderCard(order)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JinuKpiCard(title: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
            Text(title, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
private fun JinuRefillOrderCard(order: JinuRefillOrderEntity) {
    val isPending = order.status == "SENT_FOR_REFILL"
    val badgeColor = if (isPending) CategoryMetallicOrange else BrandGreenPrimary
    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
                    Text(order.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.16f)) {
                    Text(
                        text = if (isPending) "OUT FOR REFILL" else "RETURNED FULL",
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                "${order.productName} • ${order.brandCompany} • ${order.cylinderSize} (${order.categoryName})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Plant/Supplier: ${order.supplierPlantName.ifBlank { "External Refill Plant" }} • Out: ${order.businessDate} by ${order.staffName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isPending && order.returnedAtMs > 0L) {
                Text(
                    "Returned Full by ${order.returnedByStaffName.ifBlank { order.staffName }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandGreenPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
