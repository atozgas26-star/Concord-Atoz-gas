package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AdminManualSaleAuditLogEntity
import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.AdminManualSaleItemEntity
import com.example.data.local.AdminManualStockAdjustmentEntity
import com.example.data.local.AppOperatingMode
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualPaymentMethod
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.ManualSaleDraftInput
import com.example.data.model.ManualSalesReportSnapshot
import com.example.data.model.UserRole
import com.example.data.repository.AdminManualSalesCoordinator
import com.example.i18n.StrKey
import com.example.i18n.tr
import java.util.Locale

enum class AdminManualSalesTab(
    val labelKey: StrKey,
    val icon: ImageVector,
    val adminWriteOnly: Boolean
) {
    NEW_SALE(StrKey.MANUAL_NEW_SALE, Icons.Filled.AddCircle, true),
    TODAYS_SALES(StrKey.MANUAL_TODAYS_SALES, Icons.Filled.ReceiptLong, false),
    REPORTS(StrKey.MANUAL_STAFF_SALES, Icons.Filled.Assessment, false),
    CUSTOMERS_PENDING(StrKey.MANUAL_PENDING_PAYMENTS, Icons.Filled.People, false),
    STOCK_ADJUSTMENT(StrKey.MANUAL_STOCK_ADJUSTMENT, Icons.Filled.Inventory, true),
    AUDIT_HISTORY(StrKey.MANUAL_AUDIT_HISTORY, Icons.Filled.History, false)
}

internal val CaBrandBlueDark = Color(0xFF0A4DA2)
internal val CaBrandBlueBright = Color(0xFF1570EF)
internal val CaBrandBlueSoft = Color(0xFFEAF3FF)
internal val CaBrandGreen = Color(0xFF0E8A4E)
internal val CaBrandAmber = Color(0xFFD97706)
internal val CaBrandRed = Color(0xFFC62828)

@Composable
fun AdminManualSalesHubScreen(
    session: AuthSession?,
    operatingMode: AppOperatingMode,
    selectedDate: String,
    initialTab: AdminManualSalesTab = AdminManualSalesTab.NEW_SALE,
    initialCustomerSubTabPending: Boolean = true,
    isBusy: Boolean,
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerProfileEntity>,
    openings: List<OpeningStockEntity>,
    transactions: List<StockTransactionEntity>,
    allSales: List<AdminManualSaleEntity>,
    allSaleItems: List<AdminManualSaleItemEntity>,
    allAdjustments: List<AdminManualStockAdjustmentEntity>,
    auditLogs: List<AdminManualSaleAuditLogEntity>,
    reportSnapshot: ManualSalesReportSnapshot,
    onCreateSale: (ManualSaleDraftInput, () -> Unit) -> Unit,
    onCorrectSale: (Long, ManualSaleDraftInput, String, () -> Unit) -> Unit,
    onCancelSale: (Long, String, () -> Unit) -> Unit,
    onRecordPayment: (Long, Double, ManualPaymentMethod, String, () -> Unit) -> Unit,
    onPerformStockAdjustment: (
        adjustmentKey: String,
        businessDate: String,
        scope: String,
        vehicleId: Long?,
        gasCategory: ManualGasCategory,
        productId: Long,
        fullDelta: Int,
        emptyDelta: Int,
        reason: String,
        allowOverride: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    // HARD UI SECURITY GUARD: STAFF & GUEST ARE STRICTLY BLOCKED
    val canView = AdminManualSalesCoordinator.canViewManualSales(session?.role)
    val isAdmin = AdminManualSalesCoordinator.canWriteManualSales(session?.role)
    if (!canView) {
        StaffManualSalesAccessDeniedView(
            roleLabel = session?.role?.displayLabel ?: "Unauthorized",
            onBack = onBack
        )
        return
    }

    val visibleTabs = remember(isAdmin) {
        AdminManualSalesTab.entries.filter { isAdmin || !it.adminWriteOnly }
    }
    val safeInitialTab = if (initialTab in visibleTabs) initialTab else AdminManualSalesTab.TODAYS_SALES
    var activeTabName by rememberSaveable(safeInitialTab.name) { mutableStateOf(safeInitialTab.name) }
    val activeTab = AdminManualSalesTab.entries.firstOrNull { it.name == activeTabName && it in visibleTabs }
        ?: visibleTabs.first()

    var editingSaleForCorrection by remember { mutableStateOf<AdminManualSaleEntity?>(null) }
    var cancellingSale by remember { mutableStateOf<AdminManualSaleEntity?>(null) }
    var collectingPaymentSale by remember { mutableStateOf<AdminManualSaleEntity?>(null) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_manual_sales_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Bright Blue C&A GAS Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(CaBrandBlueDark, CaBrandBlueBright)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("manual_sales_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr(StrKey.BACK_LABEL),
                                    tint = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr(StrKey.MANUAL_SALES_TITLE),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${tr(StrKey.MANUAL_SALES_SUBTITLE)} • $selectedDate",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (operatingMode == AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS) {
                                    Color(0xFFFFF3C4)
                                } else {
                                    Color(0xFFD1FAE5)
                                }
                            ) {
                                Text(
                                    text = if (operatingMode == AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS) {
                                        "TEMP MANUAL"
                                    } else {
                                        "QR READY"
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }

                        // View-Only Banner for Owner & Supervisor
                        if (!isAdmin) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_sales_view_only_banner"),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFFF8E1)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Visibility,
                                        contentDescription = null,
                                        tint = CaBrandAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${session?.role?.displayLabel}: ${tr(StrKey.MANUAL_VIEW_ONLY_BANNER)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        }
                    }
                }

                // Navigation Tabs
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleTabs) { tab ->
                        val selected = tab == activeTab
                        FilterChip(
                            selected = selected,
                            onClick = {
                                editingSaleForCorrection = null
                                activeTabName = tab.name
                            },
                            label = {
                                Text(
                                    text = tr(tab.labelKey),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaBrandBlueBright,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("manual_sales_tab_${tab.name.lowercase(Locale.US)}")
                        )
                    }
                }

                // Active Tab Body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (activeTab) {
                        AdminManualSalesTab.NEW_SALE -> {
                            if (isAdmin) {
                                val correctionSale = editingSaleForCorrection
                                val correctionItems = remember(correctionSale, allSaleItems) {
                                    if (correctionSale == null) emptyList()
                                    else allSaleItems.filter { it.saleId == correctionSale.id }
                                }
                                AdminManualSaleEntryForm(
                                    selectedDate = selectedDate,
                                    isBusy = isBusy,
                                    staffUsers = staffUsers.filter { it.role == UserRole.STAFF && it.isActive },
                                    vehicles = vehicles.filter { it.isActive },
                                    products = products.filter { it.isActive },
                                    customers = customers,
                                    openings = openings,
                                    transactions = transactions,
                                    correctingSale = correctionSale,
                                    correctingSaleItems = correctionItems,
                                    onCancelCorrectionMode = { editingSaleForCorrection = null },
                                    onSubmitNewSale = { draft, onDone ->
                                        onCreateSale(draft) {
                                            onDone()
                                            activeTabName = AdminManualSalesTab.TODAYS_SALES.name
                                        }
                                    },
                                    onSubmitCorrection = { origId, draft, reason, onDone ->
                                        onCorrectSale(origId, draft, reason) {
                                            editingSaleForCorrection = null
                                            onDone()
                                            activeTabName = AdminManualSalesTab.TODAYS_SALES.name
                                        }
                                    }
                                )
                            }
                        }

                        AdminManualSalesTab.TODAYS_SALES -> {
                            ManualTodaysSalesPanel(
                                selectedDate = selectedDate,
                                isAdmin = isAdmin,
                                reportSnapshot = reportSnapshot,
                                allSales = allSales,
                                allSaleItems = allSaleItems,
                                onStartNewSale = {
                                    if (isAdmin) {
                                        editingSaleForCorrection = null
                                        activeTabName = AdminManualSalesTab.NEW_SALE.name
                                    }
                                },
                                onRequestCorrect = { sale ->
                                    if (isAdmin) {
                                        editingSaleForCorrection = sale
                                        activeTabName = AdminManualSalesTab.NEW_SALE.name
                                    }
                                },
                                onRequestCancel = { sale ->
                                    if (isAdmin) cancellingSale = sale
                                },
                                onRequestCollectPayment = { sale ->
                                    if (isAdmin) collectingPaymentSale = sale
                                }
                            )
                        }

                        AdminManualSalesTab.REPORTS -> {
                            ManualSalesReportsPanel(
                                reportSnapshot = reportSnapshot
                            )
                        }

                        AdminManualSalesTab.CUSTOMERS_PENDING -> {
                            ManualCustomersPendingPanel(
                                isAdmin = isAdmin,
                                defaultToPending = initialCustomerSubTabPending,
                                reportSnapshot = reportSnapshot,
                                onRequestCollectPayment = { sale ->
                                    if (isAdmin) collectingPaymentSale = sale
                                }
                            )
                        }

                        AdminManualSalesTab.STOCK_ADJUSTMENT -> {
                            if (isAdmin) {
                                ManualStockAdjustmentPanel(
                                    selectedDate = selectedDate,
                                    isBusy = isBusy,
                                    vehicles = vehicles.filter { it.isActive },
                                    products = products.filter { it.isActive },
                                    openings = openings,
                                    transactions = transactions,
                                    recentAdjustments = allAdjustments,
                                    onSubmitAdjustment = onPerformStockAdjustment
                                )
                            }
                        }

                        AdminManualSalesTab.AUDIT_HISTORY -> {
                            ManualAuditHistoryPanel(auditLogs = auditLogs)
                        }
                    }
                }
            }
        }
    }

    // Admin Cancel Sale Dialog (Mandatory Reason — Preserves History)
    if (isAdmin && cancellingSale != null) {
        val target = cancellingSale!!
        var reason by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { cancellingSale = null },
            icon = { Icon(Icons.Filled.FactCheck, contentDescription = null, tint = CaBrandRed) },
            title = { Text("Cancel Sale ${target.saleReference}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This sale will be marked CANCELLED (never deleted) and vehicle stock (${target.vehicleName}) will be restored automatically.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Mandatory Cancellation Reason *") },
                        placeholder = { Text("Min 5 characters...") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_sale_cancel_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelSale(target.id, reason.trim()) {
                            cancellingSale = null
                        }
                    },
                    enabled = reason.trim().length >= AdminManualSalesCoordinator.MIN_REASON_LENGTH && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = CaBrandRed),
                    modifier = Modifier.testTag("manual_sale_confirm_cancel_button")
                ) {
                    Text("Confirm Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancellingSale = null }) {
                    Text(tr(StrKey.CLOSE_LABEL))
                }
            }
        )
    }

    // Admin Collect Pending Payment Dialog
    if (isAdmin && collectingPaymentSale != null) {
        val target = collectingPaymentSale!!
        var amountText by remember(target.id) {
            mutableStateOf(String.format(Locale.US, "%.2f", target.outstandingBalanceAed))
        }
        var paymentMethod by remember(target.id) { mutableStateOf(ManualPaymentMethod.CASH) }
        var noteText by remember(target.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { collectingPaymentSale = null },
            title = { Text("Collect Payment • ${target.customerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Ref: ${target.saleReference} • Outstanding: AED ${String.format(Locale.US, "%.2f", target.outstandingBalanceAed)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CaBrandBlueDark
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount Collected (AED)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_payment_amount_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ManualPaymentMethod.entries.filter { it != ManualPaymentMethod.CREDIT }) { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Payment Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val parsed = amountText.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onRecordPayment(target.id, parsed, paymentMethod, noteText) {
                            collectingPaymentSale = null
                        }
                    },
                    enabled = parsed > 0.0 && parsed <= target.outstandingBalanceAed + 0.01 && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = CaBrandGreen),
                    modifier = Modifier.testTag("manual_payment_confirm_button")
                ) {
                    Text("Save Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = { collectingPaymentSale = null }) {
                    Text(tr(StrKey.CLOSE_LABEL))
                }
            }
        )
    }
}

@Composable
private fun StaffManualSalesAccessDeniedView(
    roleLabel: String,
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manual_sales_staff_access_denied"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5F5)),
                modifier = Modifier.widthIn(max = 440.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = null,
                        tint = CaBrandRed,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = tr(StrKey.MANUAL_ACCESS_DENIED_STAFF),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = CaBrandRed,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Current role ($roleLabel) is not authorized to view or enter Admin Manual Sales or Manual Stock Adjustments. This restriction is enforced across UI, local database, and cloud rules.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF334155),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("manual_sales_denied_back_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tr(StrKey.BACK_LABEL), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
