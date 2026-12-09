package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CentralSmartAuditLogEntity
import com.example.data.local.DailyStockReconciliationEntity
import com.example.data.local.SmartAnomalyAlertEntity
import com.example.data.local.SmartLowStockThresholdEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.data.repository.BusinessIntelligenceSnapshot
import com.example.data.repository.SmartLowStockAlertRow
import com.example.ui.theme.CaGasPrimaryBlue
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessIntelligenceHubScreen(
    currentUser: UserAccountEntity,
    initialTab: Int = 0,
    snapshot: BusinessIntelligenceSnapshot?,
    anomalyAlerts: List<SmartAnomalyAlertEntity>,
    reconciliationRows: List<DailyStockReconciliationEntity>,
    lowStockAlerts: List<SmartLowStockAlertRow>,
    lowStockThresholds: List<SmartLowStockThresholdEntity>,
    centralAuditLogs: List<CentralSmartAuditLogEntity>,
    onRefresh: () -> Unit,
    onRunAnomalyScan: suspend () -> OperationResult,
    onVerifyAnomalyAlert: suspend (Long, String, String) -> OperationResult,
    onComputeReconciliation: suspend () -> OperationResult,
    onVerifyReconciliation: suspend (String, String) -> OperationResult,
    onSaveLowStockThreshold: suspend (String, String, String, String, Long, Int, Int, Boolean) -> OperationResult,
    onExportAuditCsv: suspend () -> Result<File>,
    onOpenLiveTracking: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val isAdmin = currentUser.role == UserRole.ADMIN
    val isReadOnlyExecutive = currentUser.role == UserRole.OWNER_VIEW || currentUser.role == UserRole.SUPERVISOR

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var editingThreshold by remember { mutableStateOf<SmartLowStockThresholdEntity?>(null) }
    var editMinFull by remember { mutableStateOf("") }
    var editMinEmpty by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val tabs = listOf(
        "BI Reports",
        "Smart Alerts",
        "Reconciliation",
        "Customers",
        "Staff & GPS",
        "Audit Log"
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("business_intelligence_hub_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "C&A GAS Business Intelligence",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isAdmin) "Admin Control & Security Hub" else "Executive View-Only Mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("bi_hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("bi_hub_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Business Intelligence",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CaGasPrimaryBlue,
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isReadOnlyExecutive) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bi_readonly_executive_banner"),
                    color = CaGasPrimaryBlue.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "View-Only Executive Access (${currentUser.role.name}) — Administrative edits and verification controls are locked.",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CaGasPrimaryBlue
                    )
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.testTag("bi_hub_tab_$index"),
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            statusBanner?.let { msg ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    color = CaGasPrimaryBlue.copy(alpha = 0.10f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { statusBanner = null }) { Text("OK") }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "bi_tab_body_$selectedTab") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (selectedTab) {
                            0 -> BiOverviewTabContent(snapshot = snapshot)
                            1 -> BiSmartAlertsAndLowStockTab(
                                isAdmin = isAdmin,
                                alerts = anomalyAlerts,
                                lowStockAlerts = lowStockAlerts,
                                thresholds = lowStockThresholds,
                                onRunScan = {
                                    scope.launch {
                                        val res = onRunAnomalyScan()
                                        statusBanner = formatOpResult(res)
                                    }
                                },
                                onVerifyAlert = { alertId, status ->
                                    scope.launch {
                                        val res = onVerifyAnomalyAlert(alertId, status, "Verified by Admin in BI Hub")
                                        statusBanner = formatOpResult(res)
                                    }
                                },
                                onEditThreshold = { t ->
                                    editingThreshold = t
                                    editMinFull = t.minFullQty.toString()
                                    editMinEmpty = t.minEmptyQty.toString()
                                }
                            )
                            2 -> BiReconciliationTab(
                                isAdmin = isAdmin,
                                rows = reconciliationRows,
                                onCompute = {
                                    scope.launch {
                                        val res = onComputeReconciliation()
                                        statusBanner = formatOpResult(res)
                                    }
                                },
                                onVerifyRow = { key ->
                                    scope.launch {
                                        val res = onVerifyReconciliation(key, "Verified by Admin in BI Hub")
                                        statusBanner = formatOpResult(res)
                                    }
                                }
                            )
                            3 -> BiCustomerOutstandingTab(
                                rows = snapshot?.customerOutstanding.orEmpty()
                            )
                            4 -> BiStaffPerformanceAndTrackingTab(
                                performanceRows = snapshot?.staffPerformance.orEmpty(),
                                trackingRows = snapshot?.staffTracking.orEmpty(),
                                onOpenLiveTracking = onOpenLiveTracking
                            )
                            5 -> BiSecureAuditLogTab(
                                isAdmin = isAdmin,
                                logs = centralAuditLogs,
                                onExportCsv = {
                                    scope.launch {
                                        val res = onExportAuditCsv()
                                        statusBanner = res.fold(
                                            onSuccess = { f -> "Audit CSV exported: ${f.name} (${f.length()} bytes)" },
                                            onFailure = { e -> "Export failed: ${e.message ?: "Unknown error"}" }
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
                item { Spacer(Modifier.padding(bottom = 24.dp)) }
            }
        }
    }

    editingThreshold?.let { threshold ->
        AlertDialog(
            onDismissRequest = { editingThreshold = null },
            title = { Text("Edit Minimum Stock: ${threshold.targetName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editMinFull,
                        onValueChange = { editMinFull = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Minimum Full Cylinders") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editMinEmpty,
                        onValueChange = { editMinEmpty = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Minimum Empty Cylinders") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val minF = editMinFull.toIntOrNull() ?: threshold.minFullQty
                        val minE = editMinEmpty.toIntOrNull() ?: threshold.minEmptyQty
                        scope.launch {
                            val res = onSaveLowStockThreshold(
                                threshold.thresholdKey,
                                threshold.scopeType,
                                threshold.targetName,
                                threshold.gasCategory,
                                threshold.productId,
                                minF,
                                minE,
                                true
                            )
                            statusBanner = formatOpResult(res)
                            editingThreshold = null
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingThreshold = null }) { Text("Cancel") }
            }
        )
    }
}

private fun formatOpResult(res: OperationResult): String = when (res) {
    is OperationResult.Success -> res.message
    is OperationResult.ValidationError -> res.message
    is OperationResult.InsufficientStock -> res.message
}
