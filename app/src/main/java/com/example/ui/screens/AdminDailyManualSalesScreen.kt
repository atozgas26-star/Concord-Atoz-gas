package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.AuthSession
import com.example.data.model.DailyManualSalesReportEngine
import com.example.data.model.DailyManualSalesReportSnapshot
import com.example.data.model.DailyManualUnifiedEntry
import com.example.data.model.StoreStockRow
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.DailyManualCatalogLineInput
import com.example.data.repository.DailyManualSaleLineInput
import com.example.ui.components.DateSelectorBar
import com.example.ui.viewmodel.AppViewModel
import java.util.Locale

val LocalOpenDailyManualSalesEntry = staticCompositionLocalOf<(() -> Unit)?> { null }

private enum class DailyManualModuleTab(val label: String, val tag: String) {
    FULL_SALES("Full Sales", "daily_manual_tab_entry"),
    RETURN_ONE_TIME("Return (1-Time)", "daily_manual_tab_return"),
    HISTORY("History", "daily_manual_tab_history"),
    REPORTS("Reports", "daily_manual_tab_reports")
}

@Composable
fun AdminDailyManualSalesOverlayHost(
    viewModel: AppViewModel,
    session: AuthSession?,
    selectedDate: String
) {
    val isOpen by viewModel.showAdminDailyManualSalesEntry.collectAsStateWithLifecycle()
    val canView = session != null &&
        session.user.isActive &&
        AdminDailyManualSalesCoordinator.canViewDailyManualSales(session.user.role)
    if (!isOpen || !canView) {
        return
    }
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val storeRows by viewModel.storeRows.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val displayTransactions by viewModel.allTransactionDisplayItems.collectAsStateWithLifecycle()
    val staffEntries by viewModel.dailyManualStaffEntries.collectAsStateWithLifecycle()
    val returnSubmissions by viewModel.dailyManualReturnSubmissions.collectAsStateWithLifecycle()
    val auditLogs by viewModel.dailyManualAuditLogs.collectAsStateWithLifecycle()
    val reportSnapshot by viewModel.dailyManualReportSnapshot.collectAsStateWithLifecycle()
    val isBusy by viewModel.dailyManualBusy.collectAsStateWithLifecycle()

    val rawTransactions = remember(displayTransactions) {
        displayTransactions.map { it.transaction }
    }
    val activeStaffUsers = remember(users) {
        users.filter { it.role == UserRole.STAFF && it.isActive }
    }

    AdminDailyManualSalesScreen(
        viewerRole = session.user.role,
        isReadOnly = !AdminDailyManualSalesCoordinator.canWriteDailyManualSales(session.user.role),
        initialDate = selectedDate,
        products = allProducts,
        storeRows = storeRows,
        allTransactions = rawTransactions,
        staffUsers = activeStaffUsers,
        adminUser = session.user,
        staffEntries = staffEntries,
        returnSubmissions = returnSubmissions,
        auditLogs = auditLogs,
        reportSnapshot = reportSnapshot,
        isBusy = isBusy,
        onSaveDailyManualSales = viewModel::saveDailyManualSales,
        onUpdateDailyManualSale = viewModel::updateDailyManualSale,
        onDeleteDailyManualSale = viewModel::deleteDailyManualSale,
        onSaveStaffFullSales = viewModel::saveStaffDailyFullSales,
        onUpdateStaffFullSale = viewModel::updateStaffDailyFullSale,
        onDeleteStaffFullSale = viewModel::deleteStaffDailyFullSale,
        onSubmitStaffOneTimeReturn = viewModel::submitStaffOneTimeReturn,
        onEditStaffOneTimeReturn = viewModel::editStaffOneTimeReturn,
        onBack = viewModel::closeAdminDailyManualSalesEntry
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDailyManualSalesScreen(
    viewerRole: UserRole,
    isReadOnly: Boolean,
    initialDate: String,
    products: List<ProductEntity>,
    storeRows: List<StoreStockRow>,
    allTransactions: List<StockTransactionEntity>,
    onSaveDailyManualSales: (
        businessDate: String,
        lines: List<DailyManualSaleLineInput>,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit,
    onUpdateDailyManualSale: (
        transactionId: Long,
        newBusinessDate: String,
        newProductId: Long,
        newQuantity: Int,
        newRemarks: String,
        onUpdated: () -> Unit
    ) -> Unit,
    onDeleteDailyManualSale: (
        transactionId: Long,
        onDeleted: () -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    staffUsers: List<UserAccountEntity> = emptyList(),
    adminUser: UserAccountEntity? = null,
    staffEntries: List<DailyManualStaffEntryEntity> = emptyList(),
    returnSubmissions: List<DailyManualReturnSubmissionEntity> = emptyList(),
    auditLogs: List<DailyManualEntryAuditLogEntity> = emptyList(),
    reportSnapshot: DailyManualSalesReportSnapshot? = null,
    isBusy: Boolean = false,
    onSaveStaffFullSales: (
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualCatalogLineInput>,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onUpdateStaffFullSale: (
        entryId: Long,
        newBusinessDate: String,
        newStaffId: Long,
        newCategory: DailyManualGasCategory,
        newBrand: String,
        newGasType: String,
        newQuantity: Int,
        newRemarks: String,
        reason: String,
        onUpdated: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteStaffFullSale: (
        entryId: Long,
        reason: String,
        onDeleted: () -> Unit
    ) -> Unit = { _, _, _ -> },
    onSubmitStaffOneTimeReturn: (
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualCatalogLineInput>,
        remarks: String,
        onSubmitted: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onEditStaffOneTimeReturn: (
        businessDate: String,
        staffId: Long,
        updatedLines: List<DailyManualCatalogLineInput>,
        remarks: String,
        correctionReason: String,
        onUpdated: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)

    // Strict UI RBAC: STAFF & GUEST have zero access; OWNER_VIEW & SUPERVISOR get View-Only.
    if (!AdminDailyManualSalesCoordinator.canViewDailyManualSales(viewerRole)) {
        DailyManualAccessDeniedView(onBack = onBack)
        return
    }

    val effectiveReadOnly = isReadOnly || !AdminDailyManualSalesCoordinator.canWriteDailyManualSales(viewerRole)
    val canWrite = !effectiveReadOnly

    val visibleTabs = remember(canWrite) {
        if (canWrite) DailyManualModuleTab.entries
        else listOf(DailyManualModuleTab.REPORTS, DailyManualModuleTab.HISTORY)
    }
    var activeTab by remember(canWrite) {
        mutableStateOf(if (canWrite) DailyManualModuleTab.FULL_SALES else DailyManualModuleTab.REPORTS)
    }
    val resolvedTab = if (activeTab in visibleTabs) activeTab else visibleTabs.first()

    var salesDate by remember(initialDate) { mutableStateOf(initialDate) }
    val selectableStaff = remember(staffUsers, adminUser) {
        if (staffUsers.isNotEmpty()) staffUsers
        else listOfNotNull(adminUser)
    }
    var selectedFullStaffId by remember(selectableStaff) {
        mutableStateOf(selectableStaff.firstOrNull()?.id)
    }
    var selectedReturnStaffId by remember(selectableStaff) {
        mutableStateOf(selectableStaff.firstOrNull()?.id)
    }
    var jumpReturnEditNonce by remember { mutableLongStateOf(0L) }

    var selectedFullCategory by remember { mutableStateOf<DailyManualGasCategory?>(null) }
    val catalogQtyInputs = remember { mutableStateMapOf<String, String>() }
    val directProductQtyInputs = remember { mutableStateMapOf<Long, String>() }
    var remarks by remember { mutableStateOf("") }

    var editingStaffEntry by remember { mutableStateOf<DailyManualUnifiedEntry?>(null) }
    var deletingStaffEntry by remember { mutableStateOf<DailyManualUnifiedEntry?>(null) }
    var editingLegacyTx by remember { mutableStateOf<StockTransactionEntity?>(null) }
    var deletingLegacyTx by remember { mutableStateOf<StockTransactionEntity?>(null) }

    val activeProducts = remember(products) {
        products
            .filter { it.isActive }
            .distinctBy { it.id }
            .sortedWith(compareBy<ProductEntity>({ it.category.ordinal }, { it.name.lowercase(Locale.ROOT) }))
    }
    val productsById = remember(products) { products.associateBy { it.id } }
    val storeFullByProductId = remember(storeRows) {
        storeRows.associate { it.product.id to it.storeFullBalance }
    }

    val effectiveSnapshot = remember(
        reportSnapshot,
        salesDate,
        staffEntries,
        returnSubmissions,
        allTransactions,
        products
    ) {
        if (reportSnapshot != null && reportSnapshot.selectedDate == salesDate) {
            reportSnapshot
        } else {
            val computed = DailyManualSalesReportEngine.computeSnapshot(
                selectedDate = salesDate,
                staffEntries = staffEntries,
                returnSubmissions = returnSubmissions,
                allTransactions = allTransactions,
                products = products
            )
            if (reportSnapshot != null) {
                computed.copy(legacyArchive = reportSnapshot.legacyArchive)
            } else {
                computed
            }
        }
    }

    val enteredCatalogLines by remember {
        derivedStateOf {
            DailyManualCatalog.allOptions.mapNotNull { opt ->
                val q = catalogQtyInputs[opt.optionKey]?.toIntOrNull() ?: 0
                if (q > 0) DailyManualCatalogLineInput(opt.category, opt.brand, opt.gasType, q) else null
            }
        }
    }
    val enteredDirectProductLines by remember {
        derivedStateOf {
            directProductQtyInputs.entries.mapNotNull { (pid, raw) ->
                val q = raw.trim().toIntOrNull() ?: 0
                if (q > 0) DailyManualSaleLineInput(pid, q) else null
            }
        }
    }
    val totalFullEnteredQty by remember {
        derivedStateOf {
            enteredCatalogLines.sumOf { it.quantity } + enteredDirectProductLines.sumOf { it.quantity }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Daily Manual Sales Entry",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (canWrite) {
                                "Admin Only • Staff Full Sales & One-Time Returns"
                            } else {
                                "View Only (${viewerRole.displayLabel}) • Reports & History"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("daily_manual_sales_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A4DA2),
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (!canWrite) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("daily_manual_view_only_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color(0xFF0A4DA2))
                        Text(
                            text = "View-Only Access • Only Admin can create, edit, or delete manual entries and returns.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0A4DA2)
                        )
                    }
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleTabs, key = { it.name }) { tab ->
                    val selected = resolvedTab == tab
                    val icon = when (tab) {
                        DailyManualModuleTab.FULL_SALES -> Icons.Filled.Save
                        DailyManualModuleTab.RETURN_ONE_TIME -> Icons.AutoMirrored.Filled.AssignmentReturn
                        DailyManualModuleTab.HISTORY -> Icons.Filled.History
                        DailyManualModuleTab.REPORTS -> Icons.Filled.Assessment
                    }
                    Button(
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag(tab.tag),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Color(0xFF0B63CE) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tab.label, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            when (resolvedTab) {
                DailyManualModuleTab.FULL_SALES -> {
                    DailyFullSalesEntryTab(
                        salesDate = salesDate,
                        onSalesDateChange = { salesDate = it },
                        staffList = selectableStaff,
                        selectedStaffId = selectedFullStaffId,
                        onSelectStaff = { selectedFullStaffId = it },
                        selectedCategory = selectedFullCategory,
                        onSelectCategory = { selectedFullCategory = it },
                        catalogQtyInputs = catalogQtyInputs,
                        directProductQtyInputs = directProductQtyInputs,
                        activeProducts = activeProducts,
                        productsById = productsById,
                        storeFullByProductId = storeFullByProductId,
                        remarks = remarks,
                        onRemarksChange = { remarks = it },
                        enteredCatalogLines = enteredCatalogLines,
                        enteredDirectProductLines = enteredDirectProductLines,
                        totalEnteredCylinders = totalFullEnteredQty,
                        isBusy = isBusy,
                        onSave = {
                            val clearInputs = {
                                catalogQtyInputs.clear()
                                directProductQtyInputs.clear()
                                remarks = ""
                            }
                            val staffIdForSave = selectedFullStaffId
                            if (staffIdForSave != null && (staffUsers.isNotEmpty() || enteredCatalogLines.isNotEmpty())) {
                                val convertedDirect = enteredDirectProductLines.mapNotNull { line ->
                                    val prod = productsById[line.productId] ?: return@mapNotNull null
                                    val (cat, brand, gasType) = DailyManualCatalog.inferCatalogSpec(prod)
                                    DailyManualCatalogLineInput(cat, brand, gasType, line.quantity, explicitProductId = prod.id)
                                }
                                val allLines = enteredCatalogLines + convertedDirect
                                if (allLines.isNotEmpty()) {
                                    onSaveStaffFullSales(
                                        salesDate,
                                        staffIdForSave,
                                        allLines,
                                        remarks,
                                        clearInputs
                                    )
                                }
                            } else if (enteredDirectProductLines.isNotEmpty()) {
                                onSaveDailyManualSales(salesDate, enteredDirectProductLines, remarks, clearInputs)
                            }
                        }
                    )
                }

                DailyManualModuleTab.RETURN_ONE_TIME -> {
                    DailyOneTimeReturnTab(
                        returnDate = salesDate,
                        onReturnDateChange = { salesDate = it },
                        staffList = selectableStaff,
                        selectedStaffId = selectedReturnStaffId,
                        onSelectStaff = { selectedReturnStaffId = it },
                        returnSubmissions = returnSubmissions,
                        staffEntries = staffEntries,
                        auditLogs = auditLogs,
                        products = products,
                        storeFullByProductId = storeFullByProductId,
                        isBusy = isBusy,
                        onSubmitOneTimeReturn = onSubmitStaffOneTimeReturn,
                        onEditOneTimeReturn = onEditStaffOneTimeReturn,
                        initialEditModeRequestKey = jumpReturnEditNonce,
                        onClearEditModeRequest = { jumpReturnEditNonce = 0L }
                    )
                }

                DailyManualModuleTab.HISTORY -> {
                    DailyManualHistoryTab(
                        snapshot = effectiveSnapshot,
                        selectedDate = salesDate,
                        onDateSelected = { salesDate = it },
                        productsById = productsById,
                        canWrite = canWrite,
                        allTransactions = allTransactions,
                        onEditStaffEntry = { if (canWrite) editingStaffEntry = it },
                        onDeleteStaffEntry = { if (canWrite) deletingStaffEntry = it },
                        onEditLegacyTx = { if (canWrite) editingLegacyTx = it },
                        onDeleteLegacyTx = { if (canWrite) deletingLegacyTx = it },
                        onJumpEditReturn = { staffId, date ->
                            if (canWrite) {
                                salesDate = date
                                selectedReturnStaffId = staffId
                                jumpReturnEditNonce = System.nanoTime()
                                activeTab = DailyManualModuleTab.RETURN_ONE_TIME
                            }
                        },
                        onGoToEntryTab = {
                            if (canWrite) activeTab = DailyManualModuleTab.FULL_SALES
                        }
                    )
                }

                DailyManualModuleTab.REPORTS -> {
                    DailyManualSalesReportsPanel(
                        snapshot = effectiveSnapshot,
                        selectedDate = salesDate,
                        onDateSelected = { salesDate = it }
                    )
                }
            }
        }
    }

    if (canWrite) {
        val editDialogStaff = remember(staffUsers, adminUser) {
            (staffUsers + listOfNotNull(adminUser)).distinctBy { it.id }
        }
        editingStaffEntry?.let { entry ->
            EditStaffFullSaleDialog(
                entry = entry,
                staffList = editDialogStaff,
                onDismiss = { editingStaffEntry = null },
                onConfirm = { newDate, newStaffId, newCat, newBrand, newGasType, newQty, newRemarks, reason ->
                    val entryId = entry.entryId ?: return@EditStaffFullSaleDialog
                    onUpdateStaffFullSale(
                        entryId,
                        newDate,
                        newStaffId,
                        newCat,
                        newBrand,
                        newGasType,
                        newQty,
                        newRemarks,
                        reason
                    ) {
                        editingStaffEntry = null
                    }
                }
            )
        }

        deletingStaffEntry?.let { entry ->
            AlertDialog(
                onDismissRequest = { deletingStaffEntry = null },
                modifier = Modifier.testTag("daily_manual_delete_dialog"),
                title = { Text("Delete Staff Full Sale?", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Remove ${entry.quantity} × ${entry.productName} for ${entry.staffName} (${entry.businessDate})? " +
                            "Store Full stock will be restored if linked."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val id = entry.entryId ?: return@Button
                            onDeleteStaffFullSale(id, "Admin delete") {
                                deletingStaffEntry = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("daily_manual_confirm_delete_btn")
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deletingStaffEntry = null }) { Text("Cancel") }
                }
            )
        }

        editingLegacyTx?.let { tx ->
            EditDailyManualSaleDialog(
                transaction = tx,
                products = activeProducts,
                onDismiss = { editingLegacyTx = null },
                onConfirm = { newDate, newPid, newQty, newRemarks ->
                    onUpdateDailyManualSale(tx.id, newDate, newPid, newQty, newRemarks) {
                        editingLegacyTx = null
                    }
                }
            )
        }

        deletingLegacyTx?.let { tx ->
            val pName = productsById[tx.productId]?.name ?: "Product #${tx.productId}"
            AlertDialog(
                onDismissRequest = { deletingLegacyTx = null },
                modifier = Modifier.testTag("daily_manual_delete_dialog"),
                title = { Text("Delete Daily Manual Sale?", fontWeight = FontWeight.Bold) },
                text = {
                    Text("Remove ${tx.quantity} × $pName recorded on ${tx.businessDate}? Store Full stock will be restored.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onDeleteDailyManualSale(tx.id) { deletingLegacyTx = null }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("daily_manual_confirm_delete_btn")
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deletingLegacyTx = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyManualAccessDeniedView(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily Manual Sales Entry", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("daily_manual_sales_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .testTag("daily_manual_sales_access_denied"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Access Denied",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Admin Access Required",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Daily Manual Sales Entry is restricted to Admin (and View-Only for Owner/Supervisor).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Button(onClick = onBack) { Text("Go Back") }
                }
            }
        }
    }
}

@Composable
private fun DailyFullSalesEntryTab(
    salesDate: String,
    onSalesDateChange: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    selectedStaffId: Long?,
    onSelectStaff: (Long) -> Unit,
    selectedCategory: DailyManualGasCategory?,
    onSelectCategory: (DailyManualGasCategory?) -> Unit,
    catalogQtyInputs: MutableMap<String, String>,
    directProductQtyInputs: MutableMap<Long, String>,
    activeProducts: List<ProductEntity>,
    productsById: Map<Long, ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    remarks: String,
    onRemarksChange: (String) -> Unit,
    enteredCatalogLines: List<DailyManualCatalogLineInput>,
    enteredDirectProductLines: List<DailyManualSaleLineInput>,
    totalEnteredCylinders: Int,
    isBusy: Boolean,
    onSave: () -> Unit
) {
    val categoriesToShow = if (selectedCategory == null) {
        DailyManualGasCategory.entries
    } else {
        listOf(selectedCategory)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("daily_manual_entry_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sales_date_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFF0B63CE),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Sales Date",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    DateSelectorBar(
                        selectedDate = salesDate,
                        onDateSelected = onSalesDateChange,
                        modifier = Modifier.testTag("daily_manual_sales_date_bar")
                    )
                }
            }
        }

        item(key = "full_staff_selector") {
            StaffSelectorCard(
                title = "Staff Member (Full Cylinder Sales)",
                staffList = staffList,
                selectedStaffId = selectedStaffId,
                onSelectStaff = onSelectStaff,
                dropdownTestTag = "daily_manual_full_staff_dropdown"
            )
        }

        item(key = "full_category_filter") {
            CategoryFilterChipBar(
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                tagPrefix = "daily_manual_full"
            )
        }

        categoriesToShow.forEach { cat ->
            item(key = "full_cat_card_${cat.name}") {
                CatalogCategoryGroupCard(
                    category = cat,
                    options = DailyManualCatalog.optionsForCategory(cat),
                    quantityMap = catalogQtyInputs,
                    isReturnMode = false,
                    products = activeProducts,
                    storeFullByProductId = storeFullByProductId,
                    tagPrefix = "daily_manual_full"
                )
            }
        }

        if (activeProducts.isNotEmpty()) {
            item(key = "direct_product_header") {
                Text(
                    text = "Store Gas Products (Direct Product Totals)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(activeProducts, key = { "product_qty_row_${it.id}" }) { product ->
                val availableFull = storeFullByProductId[product.id] ?: 0
                val currentValue = directProductQtyInputs[product.id].orEmpty()
                val enteredQty = currentValue.toIntOrNull() ?: 0
                val exceedsStock = enteredQty > availableFull

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (enteredQty > 0) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (enteredQty > 0) 1.5.dp else 1.dp,
                        color = if (exceedsStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = DailyManualCatalog.normalizeProductDisplayName(product.name),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${product.category.displayName} • Store Full: $availableFull",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (exceedsStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = currentValue,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(6)
                                if (digits.isEmpty()) directProductQtyInputs.remove(product.id)
                                else directProductQtyInputs[product.id] = digits
                            },
                            placeholder = { Text("0") },
                            singleLine = true,
                            isError = exceedsStock,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .width(96.dp)
                                .testTag("daily_manual_qty_product_${product.id}")
                        )
                    }
                }
            }
        }

        item(key = "remarks_and_save_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { onRemarksChange(it.take(300)) },
                        label = { Text("Remarks (Optional)") },
                        placeholder = { Text("e.g., Staff route full cylinder sales") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_manual_remarks_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val lineCount = enteredCatalogLines.size + enteredDirectProductLines.size
                        Text(
                            text = "$lineCount line(s) • $totalEnteredCylinders Full cylinders",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0A4DA2)
                        )
                        if (totalEnteredCylinders > 0 || remarks.isNotBlank()) {
                            TextButton(onClick = {
                                catalogQtyInputs.clear()
                                directProductQtyInputs.clear()
                                onRemarksChange("")
                            }) {
                                Text("Clear")
                            }
                        }
                    }

                    Button(
                        onClick = onSave,
                        enabled = !isBusy && totalEnteredCylinders > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("daily_manual_sales_save_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0B63CE),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (totalEnteredCylinders > 0) {
                                "Save Full Sales ($totalEnteredCylinders)"
                            } else {
                                "Save Full Sales"
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
