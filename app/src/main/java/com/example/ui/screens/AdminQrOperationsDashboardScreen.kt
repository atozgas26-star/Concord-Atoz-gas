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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Outbox
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.data.model.UserRole
import com.example.data.repository.AdminQrOperationsDashboardSnapshot
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasTextPrimary
import com.example.ui.theme.CaGasWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Admin Dashboard — Dedicated QR Operations Dashboard (v9.8.0).
 *
 * 100% live Room DB-driven figures (zero hardcoded values):
 * 1. Purchase QR Summary
 * 2. Store to Vehicle Loading (Vehicle-wise, Staff-wise, Product-wise & QR Serial History)
 * 3. Customer Empty Return (Vehicle Empty & Customer Pending Empty reconciliation)
 * 4. Store Empty Receive (Pending, Verified, Total Empty Received & Vehicle-wise)
 * 5. Supplier Empty Return (Prepared Pending, Handover Scanned, Completed & Supplier-wise)
 * 6. Offline / Cloud Sync Status (Sync Pending vs Sync Completed)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminQrOperationsDashboardScreen(
    viewerRole: UserRole,
    selectedDate: String,
    snapshot: AdminQrOperationsDashboardSnapshot,
    onRefreshSnapshot: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenPurchaseQrScanner: () -> Unit,
    onOpenStoreReceiving: () -> Unit,
    onOpenSupplierEmptyReturn: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val isAdmin = viewerRole == UserRole.ADMIN
    val dateFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)

    Scaffold(
        containerColor = CaGasLightBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Admin QR Operations Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = CaGasPureWhite
                        )
                        Text(
                            text = "Live Supply-Chain QR Totals • $selectedDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = CaGasPureWhite.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("qr_ops_dashboard_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = CaGasPureWhite
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshSnapshot,
                        modifier = Modifier.testTag("qr_ops_dashboard_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh QR figures",
                            tint = CaGasPureWhite
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CaGasDeepBlue)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("admin_qr_operations_dashboard_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sync Status Banner
            item(key = "qr_ops_sync_banner") {
                val allSynced = snapshot.syncPendingCount == 0
                Surface(
                    color = if (allSynced) CaGasSuccess.copy(alpha = 0.12f) else CaGasWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, if (allSynced) CaGasSuccess else CaGasWarning),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (allSynced) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = if (allSynced) CaGasSuccess else CaGasWarning
                            )
                            Column {
                                Text(
                                    text = if (allSynced) "Cloud Sync Completed" else "Sync Pending (${snapshot.syncPendingCount} queued)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CaGasTextPrimary
                                )
                                Text(
                                    text = "Completed: ${snapshot.syncCompletedCount} • Pending: ${snapshot.syncPendingCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CaGasTextPrimary.copy(alpha = 0.72f)
                                )
                            }
                        }
                        if (isAdmin) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("qr_ops_sync_now_btn")
                            ) {
                                Text("Sync Now", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Admin Quick Action Strip (hidden for Read-Only Owner & Supervisor)
            if (isAdmin) {
                item(key = "qr_ops_admin_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenPurchaseQrScanner,
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_ops_open_purchase_qr_btn")
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Purchase QR", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Button(
                            onClick = onOpenStoreReceiving,
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_ops_open_store_receive_btn")
                        ) {
                            Icon(Icons.Outlined.Store, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Store Receive", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Button(
                            onClick = onOpenSupplierEmptyReturn,
                            colors = ButtonDefaults.buttonColors(containerColor = CaGasDeepBlue),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_ops_open_supplier_return_btn")
                        ) {
                            Icon(Icons.Outlined.Outbox, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Supplier Ret", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            // 1. Purchase QR Summary
            item(key = "qr_ops_section_1_purchase") {
                QrDashboardSectionCard(
                    title = "1. Purchase QR Summary",
                    icon = Icons.Outlined.ShoppingCart,
                    accent = CaGasPrimaryBlue,
                    testTag = "qr_ops_section_purchase"
                ) {
                    MetricGridRow(
                        Triple("Purchased", snapshot.totalPurchasedCylinders.toString(), CaGasDeepBlue),
                        Triple("QR Accepted", snapshot.purchaseQrAccepted.toString(), CaGasSuccess),
                        Triple("Rejected", snapshot.purchaseQrRejected.toString(), CaGasError)
                    )
                    MetricGridRow(
                        Triple("QR Scanned", snapshot.purchaseQrScanned.toString(), CaGasPrimaryBlue),
                        Triple("Store Full +", snapshot.storeFullAddedFromPurchase.toString(), CaGasSuccess),
                        Triple("Store Empty +", snapshot.storeEmptyAddedFromPurchase.toString(), CaGasWarning)
                    )
                }
            }

            // 2. Store to Vehicle Loading
            item(key = "qr_ops_section_2_loading") {
                QrDashboardSectionCard(
                    title = "2. Store to Vehicle Loading",
                    icon = Icons.Outlined.LocalShipping,
                    accent = CaGasDeepBlue,
                    testTag = "qr_ops_section_loading"
                ) {
                    MetricGridRow(
                        Triple("Full Loaded", snapshot.totalFullCylindersLoaded.toString(), CaGasDeepBlue),
                        Triple("Vehicles", snapshot.vehicleWiseLoading.size.toString(), CaGasPrimaryBlue),
                        Triple("Staff Active", snapshot.staffWiseLoading.size.toString(), CaGasSuccess)
                    )
                    BreakdownList("Vehicle-Wise Loading", snapshot.vehicleWiseLoading)
                    BreakdownList("Staff-Wise Loading", snapshot.staffWiseLoading)
                    BreakdownList("Product-Wise Loading", snapshot.productWiseLoading)
                    if (snapshot.loadingQrSerialHistory.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Recent Loading QR Serial History",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CaGasTextPrimary
                        )
                        snapshot.loadingQrSerialHistory.take(6).forEach { log ->
                            Text(
                                text = "• ${log.qrCodeId} • ${log.productName} → ${log.counterpartyName} (${log.actorName}, ${dateFmt.format(Date(log.timestampMs))})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CaGasTextPrimary.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // 3. Customer Empty Return
            item(key = "qr_ops_section_3_customer_empty") {
                QrDashboardSectionCard(
                    title = "3. Customer Empty Return",
                    icon = Icons.Outlined.SwapHoriz,
                    accent = CaGasSuccess,
                    testTag = "qr_ops_section_customer_empty"
                ) {
                    MetricGridRow(
                        Triple("Cust Returns", snapshot.customerEmptyReturnsCount.toString(), CaGasSuccess),
                        Triple("Veh Empty", snapshot.vehicleEmptyStockTotal.toString(), CaGasPrimaryBlue),
                        Triple("Cust Pending", snapshot.customerPendingEmptyTotal.toString(), CaGasWarning)
                    )
                    Text(
                        text = "Verified Customer Empty Return Batches: ${snapshot.verifiedCustomerReturnCount}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CaGasTextPrimary.copy(alpha = 0.78f)
                    )
                }
            }

            // 4. Store Empty Receive
            item(key = "qr_ops_section_4_store_receive") {
                QrDashboardSectionCard(
                    title = "4. Store Empty Receive",
                    icon = Icons.Outlined.Store,
                    accent = CaGasWarning,
                    testTag = "qr_ops_section_store_receive"
                ) {
                    MetricGridRow(
                        Triple("Pending", snapshot.storeReceivePendingCount.toString(), CaGasWarning),
                        Triple("Verified", snapshot.storeReceiveVerifiedCount.toString(), CaGasSuccess),
                        Triple("Received Qty", snapshot.totalEmptyReceivedAtStore.toString(), CaGasDeepBlue)
                    )
                    BreakdownList("Vehicle-Wise Empty Returns to Store", snapshot.vehicleWiseEmptyReturns)
                }
            }

            // 5. Supplier Empty Return
            item(key = "qr_ops_section_5_supplier_return") {
                QrDashboardSectionCard(
                    title = "5. Empty Cylinder Return to Supplier",
                    icon = Icons.Outlined.Outbox,
                    accent = CaGasDeepBlue,
                    testTag = "qr_ops_section_supplier_return"
                ) {
                    MetricGridRow(
                        Triple("Prepared", snapshot.supplierReturnPendingCount.toString(), CaGasWarning),
                        Triple("Handover QR", snapshot.supplierHandoverScannedCount.toString(), CaGasPrimaryBlue),
                        Triple("Completed", snapshot.supplierReturnCompletedCount.toString(), CaGasSuccess)
                    )
                    Text(
                        text = "Total Empty Cylinders Returned to Suppliers: ${snapshot.totalEmptyReturnedToSupplier}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = CaGasDeepBlue
                    )
                    BreakdownList("Supplier-Wise Return History", snapshot.supplierWiseReturnHistory)
                }
            }
        }
    }
}

@Composable
private fun QrDashboardSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = CaGasPureWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = CaGasTextPrimary
                )
            }
            content()
        }
    }
}

@Composable
private fun MetricGridRow(
    first: Triple<String, String, Color>,
    second: Triple<String, String, Color>,
    third: Triple<String, String, Color>
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(first, second, third).forEach { (label, value, color) ->
            Surface(
                color = color.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = color
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CaGasTextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownList(
    title: String,
    rows: List<Pair<String, Int>>
) {
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = CaGasTextPrimary
        )
        rows.take(6).forEach { (name, qty) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "• $name",
                    style = MaterialTheme.typography.bodySmall,
                    color = CaGasTextPrimary.copy(alpha = 0.85f)
                )
                Text(
                    text = "$qty cyl",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = CaGasPrimaryBlue
                )
            }
        }
    }
}
