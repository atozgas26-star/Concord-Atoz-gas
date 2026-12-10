package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BonusRuleAuditLogEntity
import com.example.data.local.BonusRuleConfigEntity
import com.example.data.local.CylinderCoinLedgerEntity
import com.example.data.local.MonthlyRewardApprovalEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.ProductBonusRateEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.model.CoinRewardCategory
import com.example.data.model.CylinderCoinLedgerStage
import com.example.data.model.StaffSalesPerformanceRow
import com.example.data.model.UserRole
import com.example.data.model.VehicleCoinAccountSummary
import com.example.data.repository.BonusEmergencyCoordinator
import com.example.ui.components.EnterpriseExpandableSection
import com.example.ui.components.rememberSingleAccordionState
import com.example.ui.theme.CategoryElectricBlue
import com.example.ui.theme.CategoryEmeraldGreen
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.CategoryVioletBlue
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.viewmodel.MasterReportExportKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CoinsRewardsSubSection(val label: String) {
    OVERVIEW("1. Overview"),
    VEHICLE_ACCOUNTS("2. Vehicle Accounts"),
    CYLINDER_LEDGER("3. Cylinder Ledger"),
    EMPTY_COLLECTION("4. Empty Bonus"),
    FULL_RETURN_BONUS("5. Full+Return"),
    EMERGENCY_REWARDS("6. Emergency"),
    SALES_PERFORMANCE("7. Sales Perf."),
    PENDING_HOLDS("8. Pending Holds"),
    CONVERSION_SETTINGS("9. AED & Rules"),
    PRODUCT_RATES("10. Product Rates"),
    MONTHLY_APPROVAL("11. Monthly Salary"),
    AUDIT_AND_EXPORT("12. Audit & Export")
}

/**
 * Admin & Owner STAFF COINS & REWARDS Dashboard (Parts 15–24) with ALL 12 sub-sections.
 * - Admin: Full configuration, manual adjustments, monthly salary approval, reversals & exports.
 * - Owner: Strictly View-Only monitoring + exports (cannot edit rules, rates, or approvals).
 * - Staff: NEVER permitted to access this screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffCoinsRewardsDashboardScreen(
    viewerRole: UserRole,
    selectedYearMonth: String,
    bonusConfig: BonusRuleConfigEntity,
    productBonusRates: List<ProductBonusRateEntity>,
    vehicleCoinAccounts: List<VehicleCoinAccountSummary>,
    cylinderCoinLedger: List<CylinderCoinLedgerEntity>,
    vehicleCoinTransactions: List<VehicleCoinTransactionEntity>,
    staffSalesPerformance: List<StaffSalesPerformanceRow>,
    activePendingEmptyHolds: List<PendingEmptyReturnEntity>,
    monthlyApprovals: List<MonthlyRewardApprovalEntity>,
    bonusAuditLogs: List<BonusRuleAuditLogEntity>,
    onSelectYearMonth: (String) -> Unit,
    onUpdateBonusConfig: (BonusRuleConfigEntity, String) -> Unit,
    onUpdateProductRate: (productId: Long, rate: Double, eligible: Boolean, reason: String) -> Unit,
    onAddManualAdjustment: (vehicleId: Long, delta: Double, reason: String) -> Unit,
    onApproveMonthlyReward: (yearMonth: String, vehicleId: Long, approve: Boolean, notes: String) -> Unit,
    onReverseLedgerEntry: (ledgerId: Long, reason: String) -> Unit,
    onExportReport: (MasterReportExportKind, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    // Hard UI defense-in-depth: Staff must never view financial AED / Admin rewards dashboard
    if (viewerRole != UserRole.ADMIN && !viewerRole.isReadOnlyRole) {
        onBack()
        return
    }

    val isAdmin = viewerRole == UserRole.ADMIN
    var selectedSection by remember { mutableStateOf(CoinsRewardsSubSection.OVERVIEW) }
    var searchQuery by remember { mutableStateOf("") }
    var adjustingVehicle by remember { mutableStateOf<VehicleCoinAccountSummary?>(null) }
    var showQuickAddCoinsDialog by remember { mutableStateOf(false) }
    var editingProductRate by remember { mutableStateOf<ProductBonusRateEntity?>(null) }
    val staffInfoAccordion = rememberSingleAccordionState()
    var staffInfoAccordionInitialized by remember { mutableStateOf(false) }

    val totalMonthCoins = remember(vehicleCoinAccounts) {
        BonusEmergencyCoordinator.roundCoins(vehicleCoinAccounts.sumOf { it.currentMonthCoins })
    }
    val totalPendingNegative = remember(vehicleCoinAccounts) {
        BonusEmergencyCoordinator.roundCoins(vehicleCoinAccounts.sumOf { it.pendingNegativeCoins })
    }
    val totalMonthAed = remember(totalMonthCoins, bonusConfig.coinToAedRate) {
        BonusEmergencyCoordinator.roundAed(totalMonthCoins * bonusConfig.coinToAedRate)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("STAFF COINS & REWARDS", fontWeight = FontWeight.ExtraBold)
                        Text(
                            if (isAdmin) "Admin Control • 1 Coin = AED ${String.format(Locale.US, "%.2f", bonusConfig.coinToAedRate)} • $selectedYearMonth"
                            else "${viewerRole.displayLabel} • 1 Coin = AED ${String.format(Locale.US, "%.2f", bonusConfig.coinToAedRate)} • $selectedYearMonth",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("coins_dashboard_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Horizontal selector for all 12 required sub-sections
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoinsRewardsSubSection.entries.forEach { section ->
                    FilterChip(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        label = { Text(section.label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("coins_section_${section.ordinal}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Global Month & Search Filter bar
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedYearMonth,
                            onValueChange = { if (it.length <= 7) onSelectYearMonth(it) },
                            label = { Text("Month (yyyy-MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.42f)
                        )
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Filter Staff / Vehicle / QR") },
                            singleLine = true,
                            modifier = Modifier.weight(0.58f)
                        )
                    }
                }

                when (selectedSection) {
                    // 1. OVERVIEW
                    CoinsRewardsSubSection.OVERVIEW -> {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CoinsKpiBox("Month Coins", BonusEmergencyCoordinator.formatCoins(totalMonthCoins), CategoryEmeraldGreen, Modifier.weight(1f))
                                CoinsKpiBox("AED Value", "AED ${String.format(Locale.US, "%.2f", totalMonthAed)}", RoyalElectricBlue, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CoinsKpiBox("Provisional Neg.", BonusEmergencyCoordinator.formatCoins(totalPendingNegative), CategoryMetallicOrange, Modifier.weight(1f))
                                CoinsKpiBox("Pending Holds", "${activePendingEmptyHolds.size}", ErrorDarkRed, Modifier.weight(1f))
                            }
                        }
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Active Reward Rules Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("• Coin-to-AED Conversion: 1 Coin = AED ${String.format(Locale.US, "%.2f", bonusConfig.coinToAedRate)}", style = MaterialTheme.typography.bodySmall)
                                    Text("• Empty Collection Bonus: ${BonusEmergencyCoordinator.formatCoins(bonusConfig.emptyCollectionCoinsPerCylinder)} Coin / physically confirmed Empty", style = MaterialTheme.typography.bodySmall)
                                    Text("• Full Delivery & Empty Return Bonus: Oxygen/Nitrogen = 0.10 Coin • Other Products = ${BonusEmergencyCoordinator.formatCoins(bonusConfig.defaultNewProductFullReturnCoins)} Coin", style = MaterialTheme.typography.bodySmall)
                                    Text("• Emergency Order Reward: ${BonusEmergencyCoordinator.formatCoins(bonusConfig.emergencyDutyCoins)} Coin (Duty) / ${BonusEmergencyCoordinator.formatCoins(bonusConfig.emergencyOffDutyCoins)} Coins (Off-Duty)", style = MaterialTheme.typography.bodySmall)
                                    Text("• Privacy Policy: Staff view Coins ONLY — AED & conversion rates are hidden from Staff everywhere.", style = MaterialTheme.typography.labelSmall, color = RoyalElectricBlue)
                                }
                            }
                        }
                        if (isAdmin && vehicleCoinAccounts.isNotEmpty()) {
                            item {
                                Button(
                                    onClick = { showQuickAddCoinsDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("admin_quick_add_rewards_coins_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddCircle,
                                        contentDescription = "Add Rewards Coins",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Add / Adjust Staff Rewards Coins", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }

                    // 2. VEHICLE COIN ACCOUNTS (CENTRAL ACCOUNTS + STAFF ATTRIBUTION)
                    CoinsRewardsSubSection.VEHICLE_ACCOUNTS -> {
                        val filtered = vehicleCoinAccounts.filter {
                            searchQuery.isBlank() ||
                                it.vehicleName.contains(searchQuery, ignoreCase = true) ||
                                it.assignedStaffName.contains(searchQuery, ignoreCase = true)
                        }
                        itemsIndexed(filtered, key = { _, it -> it.vehicleId }) { idx, acc ->
                            val accKey = "staff_acc_${acc.vehicleId}"
                            val isExpanded = if (!staffInfoAccordionInitialized) idx == 0 else staffInfoAccordion.isExpanded(accKey)
                            EnterpriseExpandableSection(
                                title = "${acc.vehicleName} • ${acc.assignedStaffName}",
                                subtitle = "${BonusEmergencyCoordinator.formatCoins(acc.currentMonthCoins)} Coins • AED ${String.format(Locale.US, "%.2f", acc.aedEquivalent ?: 0.0)}",
                                icon = Icons.Default.LocalShipping,
                                accentColor = CategoryEmeraldGreen,
                                badgeText = "${BonusEmergencyCoordinator.formatCoins(acc.currentMonthCoins)}c",
                                expanded = isExpanded,
                                onToggle = {
                                    staffInfoAccordionInitialized = true
                                    staffInfoAccordion.toggle(accKey)
                                },
                                headerTestTag = "staff_info_account_${acc.vehicleId}",
                                contentTestTag = "staff_info_account_content_${acc.vehicleId}"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "Assigned Staff: ${acc.assignedStaffName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Empty: ${BonusEmergencyCoordinator.formatCoins(acc.emptyCollectionCoins)} • Full+Return: ${BonusEmergencyCoordinator.formatCoins(acc.fullDeliveryEmptyReturnCoins)} • Emergency: ${BonusEmergencyCoordinator.formatCoins(acc.emergencyOrderCoins)} • Adj: ${BonusEmergencyCoordinator.formatCoins(acc.adjustmentCoins)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        "Provisional Negative: ${BonusEmergencyCoordinator.formatCoins(acc.pendingNegativeCoins)} (${acc.unreturnedCylinderCount} unreturned) • Settled: ${acc.settledNegativeCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CategoryMetallicOrange
                                    )
                                    if (isAdmin) {
                                        OutlinedButton(
                                            onClick = { adjustingVehicle = acc },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Post Admin Adjustment (Audited)")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. CYLINDER-WISE 5-STAGE NEGATIVE-TO-POSITIVE LEDGER
                    CoinsRewardsSubSection.CYLINDER_LEDGER -> {
                        val filtered = cylinderCoinLedger.filter {
                            searchQuery.isBlank() ||
                                it.qrCodeId.contains(searchQuery, ignoreCase = true) ||
                                it.staffName.contains(searchQuery, ignoreCase = true) ||
                                it.vehicleName.contains(searchQuery, ignoreCase = true) ||
                                it.productName.contains(searchQuery, ignoreCase = true)
                        }
                        if (filtered.isEmpty()) {
                            item { Text("No cylinder Coin ledger entries recorded yet.", style = MaterialTheme.typography.bodySmall) }
                        } else {
                            items(filtered, key = { it.id }) { entry ->
                                val stage = CylinderCoinLedgerStage.entries.firstOrNull { it.name == entry.stage }
                                val accent = when {
                                    entry.stage == CylinderCoinLedgerStage.REVERSED_CANCELLED.name -> ErrorDarkRed
                                    entry.isNegativeCleared -> CategoryEmeraldGreen
                                    else -> CategoryMetallicOrange
                                }
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${entry.qrCodeId} • ${entry.productName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (entry.isNegativeCleared) "+${BonusEmergencyCoordinator.formatCoins(entry.settledPositiveCoins)} Coins"
                                                else "${BonusEmergencyCoordinator.formatCoins(entry.provisionalNegativeCoins)} Neg.",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = accent
                                            )
                                        }
                                        Text("${entry.vehicleName} • ${entry.staffName} • ${entry.businessDate}", style = MaterialTheme.typography.bodySmall)
                                        Text("Stage ${stage?.stepNumber ?: 0}/5: ${stage?.label ?: entry.stage}", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
                                        if (entry.returnedEmptyQrCodeId.isNotBlank() && entry.returnedEmptyQrCodeId != entry.qrCodeId) {
                                            Text("Cross-QR Exchange Settled by Empty QR: ${entry.returnedEmptyQrCodeId}", style = MaterialTheme.typography.labelSmall, color = RoyalElectricBlue)
                                        }
                                        if (isAdmin && entry.stage != CylinderCoinLedgerStage.REVERSED_CANCELLED.name) {
                                            TextButton(onClick = { onReverseLedgerEntry(entry.id, "Admin cancelled cylinder transaction") }) {
                                                Text("Record Auditable Reversal", color = ErrorDarkRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4, 5, 6: SEPARATE CATEGORY TRANSACTION LEDGERS
                    CoinsRewardsSubSection.EMPTY_COLLECTION,
                    CoinsRewardsSubSection.FULL_RETURN_BONUS,
                    CoinsRewardsSubSection.EMERGENCY_REWARDS -> {
                        val targetCategory = when (selectedSection) {
                            CoinsRewardsSubSection.EMPTY_COLLECTION -> CoinRewardCategory.EMPTY_COLLECTION_BONUS
                            CoinsRewardsSubSection.FULL_RETURN_BONUS -> CoinRewardCategory.FULL_DELIVERY_EMPTY_RETURN_BONUS
                            else -> CoinRewardCategory.EMERGENCY_ORDER_BONUS
                        }
                        val filtered = vehicleCoinTransactions.filter {
                            it.rewardCategory == targetCategory.name &&
                                (searchQuery.isBlank() ||
                                    it.staffName.contains(searchQuery, ignoreCase = true) ||
                                    it.vehicleName.contains(searchQuery, ignoreCase = true) ||
                                    it.productName.contains(searchQuery, ignoreCase = true) ||
                                    it.qrCodeId.contains(searchQuery, ignoreCase = true))
                        }
                        item {
                            Text(
                                "${targetCategory.label} (${filtered.size} entries • ${BonusEmergencyCoordinator.formatCoins(filtered.sumOf { it.coinsDelta })} Coins)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(filtered, key = { it.id }) { tx ->
                            val aed = BonusEmergencyCoordinator.roundAed(tx.coinsDelta * bonusConfig.coinToAedRate)
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${tx.vehicleName} • ${tx.staffName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "+${BonusEmergencyCoordinator.formatCoins(tx.coinsDelta)} Coins (AED ${String.format(Locale.US, "%.2f", aed)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CategoryEmeraldGreen
                                        )
                                    }
                                    Text("${tx.businessDate} • ${tx.productName.ifBlank { tx.referenceId }} ${if (tx.qrCodeId.isNotBlank()) "• QR ${tx.qrCodeId}" else ""}", style = MaterialTheme.typography.bodySmall)
                                    Text(tx.reasonOrNotes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // 7. STAFF SALES PERFORMANCE (MONITORING ONLY — ZERO AUTO COINS)
                    CoinsRewardsSubSection.SALES_PERFORMANCE -> {
                        item {
                            Text(
                                "Staff Sales Performance (Monitoring Only — Zero Automatic Coins)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(staffSalesPerformance, key = { it.staffId }) { row ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${row.staffName} (${row.vehicleName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Full Issued to Vehicle: ${row.fullIssuedToVehicle} • Actual Deliveries: ${row.actualCustomerDeliveries}", style = MaterialTheme.typography.bodySmall)
                                    Text("Empty Collected: ${row.emptyCollectedFromCustomer} • Store Physically Confirmed: ${row.emptyPhysicallyReceivedByStore} • Pending Hold: ${row.pendingHoldEmptyCount}", style = MaterialTheme.typography.bodySmall)
                                    Text("QR Tx: ${row.qrTransactionCount} • Manual Entry Tx: ${row.manualEntryTransactionCount} • Cancelled: ${row.cancelledTransactionCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // 8. PENDING / HOLD EMPTY RETURNS
                    CoinsRewardsSubSection.PENDING_HOLDS -> {
                        item {
                            Text(
                                "Active Pending / Hold Empty Returns (${activePendingEmptyHolds.size}) — Zero Coins until Physical Store Scan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = CategoryMetallicOrange
                            )
                        }
                        items(activePendingEmptyHolds, key = { it.id }) { hold ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, CategoryMetallicOrange.copy(alpha = 0.4f))
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("${hold.qrCodeId} • ${hold.productName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${hold.staffName} (${hold.vehicleName}) • ${hold.businessDate} • Customer: ${hold.customerName.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    // 9. COIN-TO-AED CONVERSION & BONUS RULE SETTINGS
                    CoinsRewardsSubSection.CONVERSION_SETTINGS -> {
                        item {
                            BonusRulesSettingsEditorCard(
                                config = bonusConfig,
                                canEdit = isAdmin,
                                onSave = onUpdateBonusConfig
                            )
                        }
                    }

                    // 10. PRODUCT-WISE FULL DELIVERY & EMPTY RETURN BONUS RATES
                    CoinsRewardsSubSection.PRODUCT_RATES -> {
                        item {
                            Text(
                                "Product-Wise Full Delivery & Empty Return Bonus Rates (Prospective Only)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(productBonusRates, key = { it.productId }) { pr ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pr.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${pr.gasCategory} • ${if (pr.isEligible) "Eligible" else "Disabled"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${BonusEmergencyCoordinator.formatCoins(pr.coinRate)} Coin", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = CategoryEmeraldGreen)
                                        if (isAdmin) {
                                            Spacer(Modifier.width(8.dp))
                                            TextButton(onClick = { editingProductRate = pr }) { Text("Edit") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 11. MONTHLY SALARY REWARD APPROVAL
                    CoinsRewardsSubSection.MONTHLY_APPROVAL -> {
                        val approvalByVeh = monthlyApprovals.filter { it.yearMonth == selectedYearMonth }.associateBy { it.vehicleId }
                        item {
                            Text(
                                "Monthly Salary Reward Review ($selectedYearMonth) • 1 Coin = AED ${String.format(Locale.US, "%.2f", bonusConfig.coinToAedRate)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(vehicleCoinAccounts, key = { it.vehicleId }) { acc ->
                            val approval = approvalByVeh[acc.vehicleId]
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${acc.vehicleName} (${acc.assignedStaffName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            approval?.status ?: "PENDING",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (approval?.status == "APPROVED") CategoryEmeraldGreen else CategoryMetallicOrange
                                        )
                                    }
                                    Text(
                                        "Earned: ${BonusEmergencyCoordinator.formatCoins(acc.currentMonthCoins)} Coins = AED ${String.format(Locale.US, "%.2f", acc.aedEquivalent ?: 0.0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RoyalElectricBlue
                                    )
                                    if (isAdmin) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onApproveMonthlyReward(selectedYearMonth, acc.vehicleId, true, "Approved for monthly salary") },
                                                colors = ButtonDefaults.buttonColors(containerColor = CategoryEmeraldGreen),
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Approve Salary Reward") }
                                            OutlinedButton(
                                                onClick = { onApproveMonthlyReward(selectedYearMonth, acc.vehicleId, false, "Held for review") },
                                                modifier = Modifier.weight(0.55f)
                                            ) { Text("Hold") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 12. AUDIT LOGS & MONTHLY PDF / EXCEL EXPORTS
                    CoinsRewardsSubSection.AUDIT_AND_EXPORT -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Export Monthly Master Reports (PDF & Excel)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    MasterReportExportKind.entries.forEach { kind ->
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(kind.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = { onExportReport(kind, true) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("PDF", style = MaterialTheme.typography.labelSmall)
                                                }
                                                OutlinedButton(
                                                    onClick = { onExportReport(kind, false) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Excel", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Text("Immutable Bonus & Conversion Audit Log (${bonusAuditLogs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        items(bonusAuditLogs, key = { it.id }) { log ->
                            val time = remember(log.timestampMs) {
                                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(log.timestampMs))
                            }
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${log.ruleKey} • By ${log.adminName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("${log.previousValue} → ${log.newValue}", style = MaterialTheme.typography.bodySmall, color = RoyalElectricBlue)
                                    Text("Reason: ${log.changeReason} • $time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Admin Manual Adjustment Dialog
    adjustingVehicle?.let { acc ->
        var deltaText by remember { mutableStateOf("") }
        var reasonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adjustingVehicle = null },
            title = { Text("Manual Coin Adjustment (${acc.vehicleName})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = deltaText,
                        onValueChange = { deltaText = it },
                        label = { Text("Coins Delta (e.g., 1.50 or -0.50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Mandatory Audit Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delta = deltaText.toDoubleOrNull()
                        if (delta != null && delta != 0.0 && reasonText.trim().length >= 3) {
                            onAddManualAdjustment(acc.vehicleId, delta, reasonText)
                            adjustingVehicle = null
                        }
                    }
                ) { Text("Post Adjustment") }
            },
            dismissButton = { TextButton(onClick = { adjustingVehicle = null }) { Text("Cancel") } }
        )
    }

    // Admin Quick Add / Adjust Rewards Coins Dialog (with Vehicle/Staff Picker + Preset Chips)
    if (showQuickAddCoinsDialog && isAdmin && vehicleCoinAccounts.isNotEmpty()) {
        var selectedVehicleId by remember { mutableStateOf(vehicleCoinAccounts.first().vehicleId) }
        var deltaText by remember { mutableStateOf("1.00") }
        var reasonText by remember { mutableStateOf("Admin Rewards Coin Bonus") }
        val selectedAcc = vehicleCoinAccounts.firstOrNull { it.vehicleId == selectedVehicleId } ?: vehicleCoinAccounts.first()
        AlertDialog(
            onDismissRequest = { showQuickAddCoinsDialog = false },
            title = { Text("Add / Adjust Rewards Coins", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Select Staff / Vehicle Account",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vehicleCoinAccounts.forEach { acc ->
                            FilterChip(
                                selected = acc.vehicleId == selectedAcc.vehicleId,
                                onClick = { selectedVehicleId = acc.vehicleId },
                                label = {
                                    Text("${acc.vehicleName} (${acc.assignedStaffName})", style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                    }
                    Text(
                        text = "Current Month: ${BonusEmergencyCoordinator.formatCoins(selectedAcc.currentMonthCoins)} Coins • AED ${String.format(Locale.US, "%.2f", selectedAcc.aedEquivalent ?: 0.0)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CategoryEmeraldGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("0.10", "0.20", "1.00", "5.00").forEach { preset ->
                            FilterChip(
                                selected = deltaText == preset,
                                onClick = { deltaText = preset },
                                label = { Text("+$preset", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = deltaText,
                        onValueChange = { deltaText = it },
                        label = { Text("Coins to Add / Deduct (e.g., 1.00 or -0.50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_coins_delta_input")
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Mandatory Audit Reason") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_coins_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delta = deltaText.toDoubleOrNull()
                        if (delta != null && delta != 0.0 && reasonText.trim().length >= 3) {
                            onAddManualAdjustment(selectedAcc.vehicleId, delta, reasonText.trim())
                            showQuickAddCoinsDialog = false
                        }
                    },
                    modifier = Modifier.testTag("quick_add_coins_confirm_btn")
                ) { Text("Save Coins") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickAddCoinsDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Admin Product Bonus Rate Edit Dialog
    editingProductRate?.let { pr ->
        var rateText by remember { mutableStateOf(pr.coinRate.toString()) }
        var eligible by remember { mutableStateOf(pr.isEligible) }
        var reasonText by remember { mutableStateOf("Admin product bonus adjustment") }
        AlertDialog(
            onDismissRequest = { editingProductRate = null },
            title = { Text("Edit Bonus Rate: ${pr.productName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Coins per Full Delivery + Empty Return") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Eligible for Bonus")
                        Switch(checked = eligible, onCheckedChange = { eligible = it })
                    }
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Audit Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val r = rateText.toDoubleOrNull()
                        if (r != null && r >= 0.0) {
                            onUpdateProductRate(pr.productId, r, eligible, reasonText)
                            editingProductRate = null
                        }
                    }
                ) { Text("Save Rate") }
            },
            dismissButton = { TextButton(onClick = { editingProductRate = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BonusRulesSettingsEditorCard(
    config: BonusRuleConfigEntity,
    canEdit: Boolean,
    onSave: (BonusRuleConfigEntity, String) -> Unit
) {
    var aedRate by remember(config) { mutableStateOf(config.coinToAedRate.toString()) }
    var emgDuty by remember(config) { mutableStateOf(config.emergencyDutyCoins.toString()) }
    var emgOff by remember(config) { mutableStateOf(config.emergencyOffDutyCoins.toString()) }
    var emptyColl by remember(config) { mutableStateOf(config.emptyCollectionCoinsPerCylinder.toString()) }
    var defaultFull by remember(config) { mutableStateOf(config.defaultNewProductFullReturnCoins.toString()) }
    var emgEnabled by remember(config) { mutableStateOf(config.emergencyBonusEnabled) }
    var emptyEnabled by remember(config) { mutableStateOf(config.emptyCollectionBonusEnabled) }
    var fullEnabled by remember(config) { mutableStateOf(config.fullDeliveryEmptyReturnEnabled) }
    var reason by remember { mutableStateOf("Admin Bonus & AED Rate Update") }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.4f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (canEdit) "Admin Bonus Rules & Coin-to-AED Conversion" else "Bonus Rules & Coin-to-AED Conversion (Owner View-Only)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = aedRate,
                onValueChange = { if (canEdit) aedRate = it },
                enabled = canEdit,
                label = { Text("1 Coin = AED Value (Default 0.25)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coin_to_aed_rate_input")
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = emgDuty,
                    onValueChange = { if (canEdit) emgDuty = it },
                    enabled = canEdit,
                    label = { Text("Emergency Duty Coins") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = emgOff,
                    onValueChange = { if (canEdit) emgOff = it },
                    enabled = canEdit,
                    label = { Text("Emergency Off-Duty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = emptyColl,
                    onValueChange = { if (canEdit) emptyColl = it },
                    enabled = canEdit,
                    label = { Text("Empty Collection Coins") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = defaultFull,
                    onValueChange = { if (canEdit) defaultFull = it },
                    enabled = canEdit,
                    label = { Text("New Product Full+Ret") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Emergency Order Rewards Enabled", style = MaterialTheme.typography.bodySmall)
                Switch(checked = emgEnabled, onCheckedChange = { if (canEdit) emgEnabled = it }, enabled = canEdit)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Empty Collection Bonus Enabled", style = MaterialTheme.typography.bodySmall)
                Switch(checked = emptyEnabled, onCheckedChange = { if (canEdit) emptyEnabled = it }, enabled = canEdit)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Full Delivery & Empty Return Bonus Enabled", style = MaterialTheme.typography.bodySmall)
                Switch(checked = fullEnabled, onCheckedChange = { if (canEdit) fullEnabled = it }, enabled = canEdit)
            }
            if (canEdit) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Change Reason (Immutable Audit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSave(
                            config.copy(
                                coinToAedRate = aedRate.toDoubleOrNull() ?: config.coinToAedRate,
                                emergencyDutyCoins = emgDuty.toDoubleOrNull() ?: config.emergencyDutyCoins,
                                emergencyOffDutyCoins = emgOff.toDoubleOrNull() ?: config.emergencyOffDutyCoins,
                                emptyCollectionCoinsPerCylinder = emptyColl.toDoubleOrNull() ?: config.emptyCollectionCoinsPerCylinder,
                                defaultNewProductFullReturnCoins = defaultFull.toDoubleOrNull() ?: config.defaultNewProductFullReturnCoins,
                                emergencyBonusEnabled = emgEnabled,
                                emptyCollectionBonusEnabled = emptyEnabled,
                                fullDeliveryEmptyReturnEnabled = fullEnabled
                            ),
                            reason
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_bonus_rules_button")
                ) {
                    Text("Save Bonus Rules & AED Conversion", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CoinsKpiBox(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
