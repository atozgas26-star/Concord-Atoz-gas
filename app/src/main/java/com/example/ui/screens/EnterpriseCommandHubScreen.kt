package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.UserRole
import com.example.data.repository.EnterpriseBiSnapshot
import com.example.data.repository.OrderItemDraft
import com.example.data.repository.UaeVatMode
import com.example.ui.viewmodel.Enterprise4Controller
import java.util.Locale

private val HubNavy = Color(0xFF0A1D4A)
private val HubBlue = Color(0xFF1D4ED8)
private val HubCyan = Color(0xFF0284C7)
private val HubOrange = Color(0xFFEA580C)
private val HubEmerald = Color(0xFF047857)
private val HubBg = Color(0xFFF8FAFC)
private val HubBorder = Color(0xFFE2E8F0)

enum class EnterpriseHubTab(val label: String, val icon: ImageVector) {
    BI_OVERVIEW("BI Overview", Icons.Filled.BarChart),
    CUSTOMERS("Customers 360", Icons.Filled.People),
    ORDERS("Orders", Icons.Filled.ShoppingCart),
    BILLING_VAT("Billing & VAT", Icons.Filled.ReceiptLong),
    ACCOUNTING("Accounting", Icons.Filled.AccountBalance),
    REPORTS_AUDIT("Reports & Audit", Icons.Filled.Assessment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnterpriseCommandHubScreen(
    session: AuthSession,
    controller: Enterprise4Controller,
    products: List<ProductEntity>,
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val customers by controller.customers.collectAsStateWithLifecycle()
    val selected360 by controller.selectedCustomer360.collectAsStateWithLifecycle()
    val loyaltyConfig by controller.loyaltyConfig.collectAsStateWithLifecycle()
    val notificationLogs by controller.notificationLogs.collectAsStateWithLifecycle()
    val orders by controller.orders.collectAsStateWithLifecycle()
    val vatConfig by controller.vatConfig.collectAsStateWithLifecycle()
    val invoices by controller.invoices.collectAsStateWithLifecycle()
    val payments by controller.payments.collectAsStateWithLifecycle()
    val expenses by controller.expenses.collectAsStateWithLifecycle()
    val payables by controller.supplierPayables.collectAsStateWithLifecycle()
    val journals by controller.journals.collectAsStateWithLifecycle()
    val trialBalance by controller.trialBalance.collectAsStateWithLifecycle()
    val profitAndLoss by controller.profitAndLoss.collectAsStateWithLifecycle()
    val balanceSheet by controller.balanceSheet.collectAsStateWithLifecycle()
    val cashFlow by controller.cashFlow.collectAsStateWithLifecycle()
    val vatReturn by controller.vatReturn.collectAsStateWithLifecycle()
    val biSnapshot by controller.biSnapshot.collectAsStateWithLifecycle()
    val auditLogs by controller.auditLogs.collectAsStateWithLifecycle()
    val preset by controller.reportPreset.collectAsStateWithLifecycle()
    val dateRange by controller.activeDateRange.collectAsStateWithLifecycle()

    val availableTabs = remember(session.role) {
        if (session.role == UserRole.STAFF) {
            listOf(EnterpriseHubTab.CUSTOMERS, EnterpriseHubTab.ORDERS, EnterpriseHubTab.BILLING_VAT)
        } else {
            EnterpriseHubTab.entries.toList()
        }
    }
    var activeTab by remember(session.role) { mutableStateOf(availableTabs.first()) }
    var showRevenueChart by remember { mutableStateOf(true) }
    var showExpenseChart by remember { mutableStateOf(true) }

    Scaffold(
        containerColor = HubBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("C&A GAS Enterprise 4.0", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 17.sp)
                        Text(
                            "CRM • Orders • UAE VAT 5% • Accounting • BI (${session.role.name})",
                            color = Color(0xFFBFDBFE),
                            fontSize = 11.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("enterprise_hub_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = HubNavy)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (session.role == UserRole.OWNER_VIEW) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
                        .testTag("enterprise_owner_readonly_banner")
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, tint = HubBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Owner Executive View — Strictly Read-Only Access", fontWeight = FontWeight.SemiBold, color = HubNavy, fontSize = 12.sp)
                    }
                }
            }

            // Module Navigation Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableTabs.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        leadingIcon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("enterprise_tab_${tab.name}")
                    )
                }
            }

            when (activeTab) {
                EnterpriseHubTab.BI_OVERVIEW -> {
                    EnterpriseBiOverviewSection(
                        bi = biSnapshot,
                        dateRange = dateRange,
                        showRevenueChart = showRevenueChart,
                        showExpenseChart = showExpenseChart,
                        onToggleRevenueChart = { showRevenueChart = !showRevenueChart },
                        onToggleExpenseChart = { showExpenseChart = !showExpenseChart }
                    )
                }

                EnterpriseHubTab.CUSTOMERS -> {
                    EnterpriseCustomersPanel(
                        role = session.role,
                        customers = customers,
                        selected360 = selected360,
                        loyaltyConfig = loyaltyConfig,
                        notificationLogs = notificationLogs,
                        onSelectCustomer360 = { controller.loadCustomer360(it) },
                        onCreateCustomer = { name, mob, wa, addr, cat, area, lim, trn, ref ->
                            controller.createCustomer(name, mob, wa, addr, cat, area, lim, trn, ref)
                        },
                        onUpdateCreditLimit = { id, lim, reason -> controller.updateCustomerCreditLimit(id, lim, reason) },
                        onRecordFeedback = { id, type, rating, msg -> controller.recordCustomerFeedback(id, type, rating, msg) },
                        onQueueNotification = { id, evt, lang -> controller.queueCustomerNotification(id, evt, lang) },
                        onUpdateLoyaltyConfig = { controller.updateLoyaltyConfig(it) }
                    )
                }

                EnterpriseHubTab.ORDERS -> {
                    EnterpriseOrdersPanel(
                        role = session.role,
                        customers = customers,
                        products = products,
                        staffUsers = staffUsers,
                        vehicles = vehicles,
                        orders = orders,
                        onCreateOrder = { custId, items, disc, deliv, urg, date, instr, mode ->
                            controller.createOrder(custId, items, disc, deliv, urg, date, instr, mode)
                        },
                        onRepeatOrder = { controller.repeatOrder(it) },
                        onUpdateOrderStatus = { id, st, sId, sName, vId, vName, reason ->
                            controller.updateOrderStatus(id, st, sId, sName, vId, vName, reason)
                        },
                        onConvertOrderToInvoice = { order ->
                            val mode = runCatching { UaeVatMode.valueOf(order.taxMode) }.getOrDefault(UaeVatMode.EXCLUSIVE)
                            controller.createInvoice(
                                customerId = order.customerId,
                                items = listOf(OrderItemDraft(0L, order.itemsSummary.ifBlank { order.orderNumber }, "", 1, order.subtotalAed)),
                                invoiceType = "CASH",
                                discountAed = order.discountAed,
                                deliveryChargeAed = order.deliveryChargeAed,
                                taxMode = mode,
                                orderId = order.id,
                                notes = "Order ${order.orderNumber}: ${order.itemsSummary}"
                            )
                        }
                    )
                }

                EnterpriseHubTab.BILLING_VAT -> {
                    EnterpriseBillingVatPanel(
                        role = session.role,
                        vatConfig = vatConfig,
                        customers = customers,
                        products = products,
                        invoices = invoices,
                        payments = payments,
                        onUpdateVatConfig = { controller.updateVatConfig(it) },
                        onCreateInvoice = { custId, items, type, disc, deliv, mode, notes ->
                            controller.createInvoice(custId, items, type, disc, deliv, mode, null, notes)
                        },
                        onRecordPayment = { invId, amt, method, notes -> controller.recordPayment(invId, amt, method, notes) },
                        onIssueCreditNote = { invId, reason -> controller.issueCreditNote(invId, reason) },
                        onShareInvoicePdf = { inv -> controller.shareTaxInvoicePdf(context, inv) }
                    )
                }

                EnterpriseHubTab.ACCOUNTING -> {
                    EnterpriseAccountingPanel(
                        role = session.role,
                        trialBalance = trialBalance,
                        profitAndLoss = profitAndLoss,
                        balanceSheet = balanceSheet,
                        cashFlow = cashFlow,
                        vatReturn = vatReturn,
                        journals = journals,
                        expenses = expenses,
                        supplierPayables = payables,
                        onRecordExpense = { cat, desc, net, vat, method, uri ->
                            controller.recordExpense(cat, desc, net, vat, method, uri)
                        },
                        onApproveExpense = { controller.approveExpense(it) },
                        onRecordSupplierPurchase = { sup, invNo, items, net, vat ->
                            controller.recordSupplierPurchase(sup, invNo, items, net, vat)
                        },
                        onPaySupplier = { id, amt, method -> controller.paySupplierPayable(id, amt, method) },
                        onReverseJournal = { id, reason -> controller.reverseJournal(id, reason) }
                    )
                }

                EnterpriseHubTab.REPORTS_AUDIT -> {
                    EnterpriseReportsAndAuditPanel(
                        role = session.role,
                        preset = preset,
                        dateRange = dateRange,
                        auditLogs = auditLogs,
                        onSelectPreset = { controller.setReportPreset(it) },
                        onExportReport = { key, asExcel -> controller.exportEnterpriseReport(context, key, asExcel) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EnterpriseBiOverviewSection(
    bi: EnterpriseBiSnapshot,
    dateRange: Pair<String, String>,
    showRevenueChart: Boolean,
    showExpenseChart: Boolean,
    onToggleRevenueChart: () -> Unit,
    onToggleExpenseChart: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Branded BI Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(HubNavy, HubBlue, HubCyan)))
                .padding(16.dp)
                .testTag("enterprise_bi_hero")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("C&A GAS SMART BUSINESS INTELLIGENCE", color = Color(0xFFBFDBFE), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("AED ${String.format(Locale.US, "%.2f", bi.totalSalesAed)}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Period: ${dateRange.first} → ${dateRange.second} • Collected: AED ${String.format(Locale.US, "%.2f", bi.totalCollectedAed)}",
                    color = Color(0xFFE0F2FE),
                    fontSize = 12.sp
                )
            }
        }

        // KPI Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BiKpiCard("Customers", "${bi.totalCustomers}", "360° Profiles", HubBlue, Modifier.weight(1f))
            BiKpiCard("Active Orders", "${bi.activeOrdersCount}", "${bi.deliveredOrdersCount} delivered", HubCyan, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BiKpiCard("Receivables", "AED ${String.format(Locale.US, "%.0f", bi.totalReceivableAed)}", "Customer Credit", HubOrange, Modifier.weight(1f))
            BiKpiCard("Net Profit", "AED ${String.format(Locale.US, "%.0f", bi.netProfitAed)}", "VAT Due: AED ${String.format(Locale.US, "%.0f", bi.netVatPayableAed)}", HubEmerald, Modifier.weight(1f))
        }

        // Customizable Chart Toggles
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = showRevenueChart, onClick = onToggleRevenueChart, label = { Text("Sales Trend Chart", fontSize = 11.sp) })
            FilterChip(selected = showExpenseChart, onClick = onToggleExpenseChart, label = { Text("Expense Breakdown", fontSize = 11.sp) })
        }

        if (showRevenueChart) {
            BiBarChartCard(
                title = "Daily Sales Revenue Trend (AED)",
                bars = bi.dailyRevenueTrend,
                barColor = HubBlue,
                emptyMessage = "Issue UAE Tax Invoices to visualize daily sales revenue bars."
            )
        }
        if (showExpenseChart) {
            BiBarChartCard(
                title = "Operating Expense Breakdown (AED)",
                bars = bi.categoryBreakdown,
                barColor = HubOrange,
                emptyMessage = "Record operating expenses to compare cost categories."
            )
        }
    }
}

@Composable
private fun BiKpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, HubBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 11.sp, color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(subtitle, fontSize = 11.sp, color = Color(0xFF475569))
        }
    }
}

@Composable
private fun BiBarChartCard(
    title: String,
    bars: List<Pair<String, Double>>,
    barColor: Color,
    emptyMessage: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HubBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = HubNavy, fontSize = 14.sp)
            if (bars.isEmpty()) {
                Text(emptyMessage, fontSize = 12.sp, color = Color(0xFF64748B))
            } else {
                val maxVal = (bars.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val slotW = size.width / bars.size.coerceAtLeast(1)
                    val barW = (slotW * 0.56f).coerceAtLeast(12f)
                    bars.forEachIndexed { idx, (_, value) ->
                        val ratio = (value / maxVal).toFloat().coerceIn(0.05f, 1f)
                        val h = size.height * ratio
                        val left = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    bars.forEach { (label, value) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label.take(8), fontSize = 10.sp, color = Color(0xFF475569))
                            Text(String.format(Locale.US, "%.0f", value), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = HubNavy)
                        }
                    }
                }
            }
        }
    }
}
