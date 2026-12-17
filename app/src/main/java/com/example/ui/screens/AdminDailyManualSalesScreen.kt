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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PendingActions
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.FilterChip
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.ManualAllowedExchangeComboEntity
import com.example.data.local.ManualComplaintReplacementEntity
import com.example.data.local.ManualCustomerExchangeEntity
import com.example.data.local.ManualCustomerPendingEntity
import com.example.data.local.ManualFinalClosingEntity
import com.example.data.local.ManualOldEmptyCollectionEntity
import com.example.data.local.ManualOpeningStockSnapshotEntity
import com.example.data.local.ManualPendingClearanceEntity
import com.example.data.local.ManualPurchaseEntity
import com.example.data.local.ManualQuarantineStockEntity
import com.example.data.local.ManualTripEntity
import com.example.data.local.ManualTripItemEntity
import com.example.data.local.ManualVehicleComplaintStockEntity
import com.example.data.local.ManualVehicleTransferEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.DailyManualSalesReportEngine
import com.example.data.model.DailyManualSalesReportSnapshot
import com.example.data.model.DailyManualUnifiedEntry
import com.example.data.model.StoreStockRow
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.CustomerPendingAllocationInput
import com.example.data.repository.DailyManualCatalogLineInput
import com.example.data.repository.DailyManualDeliveryReturnLineInput
import com.example.data.repository.DailyManualSaleLineInput
import com.example.data.repository.ExpectedClosingSummary
import com.example.data.repository.ManualPurchaseInput
import com.example.data.repository.ManualTripInput
import com.example.data.repository.ManualTripLineInput
import com.example.data.repository.NightSalesClosingLineInput
import com.example.data.repository.SimplifiedNightClosingLineInput
import com.example.ui.components.DateSelectorBar
import com.example.ui.viewmodel.AppViewModel
import java.util.Locale

val LocalOpenDailyManualSalesEntry = staticCompositionLocalOf<(() -> Unit)?> { null }

private enum class DailyManualModuleTab(val label: String, val tag: String) {
    ENTRY("Entry", "daily_manual_tab_entry"),
    PENDING("Pending Empty", "daily_manual_tab_pending"),
    REPORTS("Reports", "daily_manual_tab_reports"),
    HISTORY("History", "daily_manual_tab_history")
}

private enum class DailyManualEntrySubMode(val label: String, val tag: String) {
    NIGHT_CLOSING("Night Sales & Closing", "daily_manual_mode_night_closing"),
    TRIPS("Manual Trips", "daily_manual_mode_trips"),
    PURCHASE("Manual Purchase", "daily_manual_mode_purchase"),
    OPENING_CLOSING("Opening & Final Close", "daily_manual_mode_opening_closing"),
    FIFO_PENDING("Return & FIFO Pending", "daily_manual_mode_fifo_pending"),
    EXCEPTIONS("V2V / Exch / Comp", "daily_manual_mode_exceptions"),
    DIRECT_DISPATCH("Direct Dispatch", "daily_manual_mode_direct_dispatch")
}

@Composable
fun AdminDailyManualSalesOverlayHost(
    viewModel: AppViewModel,
    session: AuthSession?,
    selectedDate: String
) {
    val isOpen by viewModel.showAdminDailyManualSalesEntry.collectAsStateWithLifecycle()
    val canAccess = session != null &&
        session.user.isActive &&
        AdminDailyManualSalesCoordinator.canViewDailyManualSales(session.user.role)
    if (!isOpen || !canAccess) {
        return
    }
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val allCategories by viewModel.categories.collectAsStateWithLifecycle()
    val allVehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val allOpenings by viewModel.openings.collectAsStateWithLifecycle()
    val storeRows by viewModel.storeRows.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val displayTransactions by viewModel.allTransactionDisplayItems.collectAsStateWithLifecycle()
    val staffEntries by viewModel.dailyManualStaffEntries.collectAsStateWithLifecycle()
    val returnSubmissions by viewModel.dailyManualReturnSubmissions.collectAsStateWithLifecycle()
    val auditLogs by viewModel.dailyManualAuditLogs.collectAsStateWithLifecycle()
    val reportSnapshot by viewModel.dailyManualReportSnapshot.collectAsStateWithLifecycle()
    val isBusy by viewModel.dailyManualBusy.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val manualPurchases by viewModel.manualPurchases.collectAsStateWithLifecycle()
    val manualTrips by viewModel.manualTrips.collectAsStateWithLifecycle()
    val manualTripItems by viewModel.manualTripItems.collectAsStateWithLifecycle()
    val manualCustomerPendings by viewModel.manualCustomerPendings.collectAsStateWithLifecycle()
    val manualPendingClearances by viewModel.manualPendingClearances.collectAsStateWithLifecycle()
    val manualVehicleTransfers by viewModel.manualVehicleTransfers.collectAsStateWithLifecycle()
    val manualCustomerExchanges by viewModel.manualCustomerExchanges.collectAsStateWithLifecycle()
    val manualComplaints by viewModel.manualComplaints.collectAsStateWithLifecycle()
    val manualQuarantineStock by viewModel.manualQuarantineStock.collectAsStateWithLifecycle()
    val manualFinalClosings by viewModel.manualFinalClosings.collectAsStateWithLifecycle()
    val manualVehicleComplaintStock by viewModel.manualVehicleComplaintStock.collectAsStateWithLifecycle()
    val manualAllowedExchangeCombos by viewModel.manualAllowedExchangeCombos.collectAsStateWithLifecycle()
    val manualOldEmptyCollections by viewModel.manualOldEmptyCollections.collectAsStateWithLifecycle()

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
        categories = allCategories,
        vehicles = allVehicles,
        openings = allOpenings,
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
        onSaveStaffDeliveryAndReturn = viewModel::saveStaffDailyDeliveryAndReturn,
        onSettlePendingEmpty = viewModel::settleStaffPendingEmpty,
        onSaveVehicleNightSalesAndClosing = { date, staffId, vehicleId, lines, confirmClosing, rem, onSaved ->
            viewModel.saveVehicleNightSalesAndClosing(
                businessDate = date,
                staffId = staffId,
                vehicleId = vehicleId,
                lines = lines,
                confirmDailyClosing = confirmClosing,
                remarks = rem,
                onSaved = onSaved
            )
        },
        onReceiveVehicleEmptyReturnAtStore = { date, staffId, vehicleId, productId, qty, brand, rem, onReceived ->
            viewModel.receiveVehicleEmptyReturnAtStore(
                businessDate = date,
                staffId = staffId,
                vehicleId = vehicleId,
                productId = productId,
                quantity = qty,
                brand = brand,
                remarks = rem,
                onReceived = onReceived
            )
        },
        suppliers = suppliers,
        manualPurchases = manualPurchases,
        manualTrips = manualTrips,
        manualTripItems = manualTripItems,
        manualCustomerPendings = manualCustomerPendings,
        manualPendingClearances = manualPendingClearances,
        manualVehicleTransfers = manualVehicleTransfers,
        manualCustomerExchanges = manualCustomerExchanges,
        manualComplaints = manualComplaints,
        manualQuarantineStock = manualQuarantineStock,
        manualFinalClosings = manualFinalClosings,
        manualVehicleComplaintStock = manualVehicleComplaintStock,
        manualAllowedExchangeCombos = manualAllowedExchangeCombos,
        manualOldEmptyCollections = manualOldEmptyCollections,
        onRecordManualPurchase = viewModel::recordManualPurchase,
        onUpdateManualPurchase = viewModel::updateManualPurchase,
        onDeleteManualPurchase = viewModel::deleteManualPurchase,
        onLoadOrCarryForwardOpening = viewModel::loadOrCarryForwardManualOpening,
        onSaveOpeningOverride = viewModel::saveManualOpeningOverride,
        onComputeExpectedClosing = viewModel::computeManualExpectedClosing,
        onConfirmNightFinalClosing = viewModel::confirmNightFinalClosing,
        onRevokeNightFinalClosing = viewModel::revokeNightFinalClosing,
        onCreateManualTrip = viewModel::createManualTrip,
        onUpdateManualTrip = viewModel::updateManualTrip,
        onDeleteManualTrip = viewModel::deleteManualTrip,
        onToggleProductManualTrip = { pid, enabled ->
            viewModel.setProductEnabledInManualTrips(pid, enabled)
        },
        onSaveSimplifiedNightClosing = viewModel::saveSimplifiedNightSalesClosing,
        onConfirmManualReturnFifo = viewModel::confirmManualReturnAndPendingWithFifo,
        onSettleManualPendingFifo = viewModel::settleManualPendingFifo,
        onCreateManualV2VTransfer = viewModel::createManualVehicleTransfer,
        onDeleteManualV2VTransfer = viewModel::deleteManualVehicleTransfer,
        onCreateManualExchange = viewModel::createManualCustomerExchange,
        onDeleteManualExchange = viewModel::deleteManualCustomerExchange,
        onCreateManualComplaint = viewModel::createManualComplaintReplacement,
        onDeleteManualComplaint = viewModel::deleteManualComplaintReplacement,
        onRecordStaffComplaintReturn = { date, staffId, vehId, cust, prodId, qty, reason, rem, onDone ->
            viewModel.recordStaffComplaintReturn(date, staffId, vehId, cust, prodId, qty, reason, rem, null, onDone)
        },
        onApproveStoreComplaintReplacement = viewModel::approveStoreComplaintReplacement,
        onCreateCrossCategoryExchange = { date, staffId, vehId, cust, fgId, fgQty, erId, erQty, rem, onDone ->
            viewModel.createCrossCategoryExchange(date, staffId, vehId, cust, fgId, fgQty, erId, erQty, rem, null, onDone)
        },
        onSaveAllowedExchangeCombo = viewModel::saveAllowedExchangeCombo,
        onDeleteAllowedExchangeCombo = viewModel::deleteAllowedExchangeCombo,
        onRecordOldEmptyCollection = { date, staffId, vehId, prodId, qty, cust, rem, onDone ->
            viewModel.recordManualOldEmptyCollection(date, staffId, vehId, prodId, qty, cust, rem, null, onDone)
        },
        onDeleteOldEmptyCollection = viewModel::deleteManualOldEmptyCollection,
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
    ) -> Unit = { _, _, _, _ -> },
    onUpdateDailyManualSale: (
        transactionId: Long,
        newBusinessDate: String,
        newProductId: Long,
        newQuantity: Int,
        newRemarks: String,
        onUpdated: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteDailyManualSale: (
        transactionId: Long,
        onDeleted: () -> Unit
    ) -> Unit = { _, _ -> },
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
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSaveStaffDeliveryAndReturn: (
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualDeliveryReturnLineInput>,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onSettlePendingEmpty: (
        businessDate: String,
        staffId: Long,
        category: DailyManualGasCategory,
        gasType: String,
        settleQuantity: Int,
        remarks: String,
        onSettled: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    categories: List<ProductCategoryEntity> = emptyList(),
    vehicles: List<VehicleEntity> = emptyList(),
    openings: List<OpeningStockEntity> = emptyList(),
    onSaveVehicleNightSalesAndClosing: (
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<NightSalesClosingLineInput>,
        confirmDailyClosing: Boolean,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onReceiveVehicleEmptyReturnAtStore: (
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        quantity: Int,
        brand: String,
        remarks: String,
        onReceived: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    suppliers: List<SupplierEntity> = emptyList(),
    manualPurchases: List<ManualPurchaseEntity> = emptyList(),
    manualTrips: List<ManualTripEntity> = emptyList(),
    manualTripItems: List<ManualTripItemEntity> = emptyList(),
    manualCustomerPendings: List<ManualCustomerPendingEntity> = emptyList(),
    manualPendingClearances: List<ManualPendingClearanceEntity> = emptyList(),
    manualVehicleTransfers: List<ManualVehicleTransferEntity> = emptyList(),
    manualCustomerExchanges: List<ManualCustomerExchangeEntity> = emptyList(),
    manualComplaints: List<ManualComplaintReplacementEntity> = emptyList(),
    manualQuarantineStock: List<ManualQuarantineStockEntity> = emptyList(),
    manualFinalClosings: List<ManualFinalClosingEntity> = emptyList(),
    manualVehicleComplaintStock: List<ManualVehicleComplaintStockEntity> = emptyList(),
    manualAllowedExchangeCombos: List<ManualAllowedExchangeComboEntity> = emptyList(),
    manualOldEmptyCollections: List<ManualOldEmptyCollectionEntity> = emptyList(),
    onRecordManualPurchase: (ManualPurchaseInput, () -> Unit) -> Unit = { _, _ -> },
    onUpdateManualPurchase: (Long, String, String, Long, String, Int, Double, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteManualPurchase: (Long, String) -> Unit = { _, _ -> },
    onLoadOrCarryForwardOpening: suspend (String, Long, Long) -> List<ManualOpeningStockSnapshotEntity> = { _, _, _ -> emptyList() },
    onSaveOpeningOverride: (String, Long, Long, Long, Int, Int, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onComputeExpectedClosing: suspend (String, Long, Long) -> ExpectedClosingSummary? = { _, _, _ -> null },
    onConfirmNightFinalClosing: (String, Long, Long, Int, Int, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onRevokeNightFinalClosing: (Long, String) -> Unit = { _, _ -> },
    onCreateManualTrip: (ManualTripInput, () -> Unit) -> Unit = { _, _ -> },
    onUpdateManualTrip: (Long, List<ManualTripLineInput>, String, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onDeleteManualTrip: (Long, String) -> Unit = { _, _ -> },
    onToggleProductManualTrip: (Long, Boolean) -> Unit = { _, _ -> },
    onSaveSimplifiedNightClosing: ((String, Long, Long, List<SimplifiedNightClosingLineInput>, String, () -> Unit) -> Unit)? = null,
    onConfirmManualReturnFifo: (String, Long, Long, Long, Int, Int, List<CustomerPendingAllocationInput>, Boolean, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onSettleManualPendingFifo: (String, Long, Long, Long, Int, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onCreateManualV2VTransfer: (String, Long, Long, Long, Int, Int, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteManualV2VTransfer: (Long, String) -> Unit = { _, _ -> },
    onCreateManualExchange: (String, String, Long, String, Int, Long, String, Int, Boolean, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteManualExchange: (Long, String) -> Unit = { _, _ -> },
    onCreateManualComplaint: (String, String, Long, Int, String, String, Long?, Int, String, Long?, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteManualComplaint: (Long, String) -> Unit = { _, _ -> },
    onRecordStaffComplaintReturn: (String, Long, Long, String, Long, Int, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onApproveStoreComplaintReplacement: (Long, Long?, Int?, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onCreateCrossCategoryExchange: (String, Long, Long, String, Long, Int, Long, Int, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onSaveAllowedExchangeCombo: (Long, Long, Boolean, () -> Unit) -> Unit = { _, _, _, _ -> },
    onDeleteAllowedExchangeCombo: (Long) -> Unit = {},
    onRecordOldEmptyCollection: (String, Long, Long, Long, Int, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteOldEmptyCollection: (Long, String) -> Unit = { _, _ -> }
) {
    BackHandler(onBack = onBack)

    // Access control: Admin = full access; Owner & Supervisor = view-only; Staff & Guest = denied.
    val canView = AdminDailyManualSalesCoordinator.canViewDailyManualSales(viewerRole)
    if (!canView) {
        DailyManualAccessDeniedView(onBack = onBack)
        return
    }
    val canWrite = !isReadOnly && AdminDailyManualSalesCoordinator.canWriteDailyManualSales(viewerRole)
    val visibleTabs = remember(canWrite) {
        if (canWrite) {
            listOf(
                DailyManualModuleTab.ENTRY,
                DailyManualModuleTab.PENDING,
                DailyManualModuleTab.REPORTS,
                DailyManualModuleTab.HISTORY
            )
        } else {
            listOf(
                DailyManualModuleTab.REPORTS,
                DailyManualModuleTab.PENDING,
                DailyManualModuleTab.HISTORY
            )
        }
    }

    var activeTab by remember(canWrite) {
        mutableStateOf(if (canWrite) DailyManualModuleTab.ENTRY else DailyManualModuleTab.REPORTS)
    }
    var salesDate by remember(initialDate) { mutableStateOf(initialDate) }

    val selectableStaff = remember(staffUsers, adminUser) {
        if (staffUsers.isNotEmpty()) staffUsers
        else listOfNotNull(adminUser)
    }
    var selectedStaffId by remember(selectableStaff) {
        mutableStateOf(selectableStaff.firstOrNull()?.id)
    }

    var selectedCategory by remember { mutableStateOf<DailyManualGasCategory?>(null) }
    val fullQtyInputs = remember { mutableStateMapOf<String, String>() }
    val emptyQtyInputs = remember { mutableStateMapOf<String, String>() }
    var remarks by remember { mutableStateOf("") }
    var entrySubMode by remember(vehicles.isNotEmpty()) {
        mutableStateOf(
            if (vehicles.any { it.isActive }) DailyManualEntrySubMode.NIGHT_CLOSING
            else DailyManualEntrySubMode.DIRECT_DISPATCH
        )
    }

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

    val staffEntriesSnapshot = staffEntries.toList()
    val returnSubmissionsSnapshot = returnSubmissions.toList()
    val effectiveSnapshot = remember(
        reportSnapshot,
        salesDate,
        staffEntriesSnapshot,
        returnSubmissionsSnapshot,
        allTransactions,
        products
    ) {
        if (reportSnapshot != null && reportSnapshot.selectedDate == salesDate) {
            reportSnapshot
        } else {
            DailyManualSalesReportEngine.computeSnapshot(
                selectedDate = salesDate,
                staffEntries = staffEntriesSnapshot,
                returnSubmissions = returnSubmissionsSnapshot,
                allTransactions = allTransactions,
                products = products
            )
        }
    }

    val existingPendingByOptionKey = remember(effectiveSnapshot.pendingBalances, selectedStaffId) {
        val sid = selectedStaffId ?: return@remember emptyMap<String, Int>()
        effectiveSnapshot.pendingBalances
            .filter { it.staffId == sid }
            .associate { bal ->
                val optKey = "${bal.category.name}|${DailyManualCatalog.normalizeGasType(bal.category, bal.gasType)}"
                optKey to bal.pendingEmpty
            }
    }

    val staffVehiclePendingRows = remember(
        selectableStaff,
        vehicles,
        categories,
        products,
        openings,
        allTransactions
    ) {
        if (vehicles.isEmpty()) emptyList()
        else DailyManualSalesReportEngine.computeAllStaffVehiclePendingEmpty(
            staffUsers = selectableStaff,
            vehicles = vehicles,
            categories = categories,
            products = products,
            openings = openings,
            allTransactions = allTransactions
        )
    }
    val combinedPendingCount = remember(effectiveSnapshot.totalPendingEmpty, staffVehiclePendingRows) {
        effectiveSnapshot.totalPendingEmpty + staffVehiclePendingRows.sumOf { it.pendingEmptyBalance }
    }

    val enteredLines by remember {
        derivedStateOf {
            DailyManualCatalog.allOptions.mapNotNull { opt ->
                val fullQty = fullQtyInputs[opt.optionKey]?.toIntOrNull() ?: 0
                val emptyQty = emptyQtyInputs[opt.optionKey]?.toIntOrNull() ?: 0
                if (fullQty > 0 || emptyQty > 0) {
                    DailyManualDeliveryReturnLineInput(
                        category = opt.category,
                        gasType = opt.gasType,
                        fullDeliveredQty = fullQty,
                        emptyReturnedQty = emptyQty
                    )
                } else null
            }
        }
    }
    val totalFullEntered by remember { derivedStateOf { enteredLines.sumOf { it.fullDeliveredQty } } }
    val totalEmptyEntered by remember { derivedStateOf { enteredLines.sumOf { it.emptyReturnedQty } } }
    val totalPendingEntered by remember { derivedStateOf { enteredLines.sumOf { it.pendingEmptyQty } } }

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
                                "Admin • Delivery, Empty Return, Pending & Reports"
                            } else {
                                "${viewerRole.displayLabel} • View-Only Reports & History"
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
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                        .testTag("daily_manual_view_only_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = "View Only",
                            tint = Color(0xFF92400E),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "View-Only Access (${viewerRole.displayLabel}): Reports, Pending Empty, and History are read-only.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E)
                        )
                    }
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleTabs, key = { it.name }) { tab ->
                    val selected = activeTab == tab
                    val icon = when (tab) {
                        DailyManualModuleTab.ENTRY -> Icons.Filled.Save
                        DailyManualModuleTab.PENDING -> Icons.Filled.PendingActions
                        DailyManualModuleTab.REPORTS -> Icons.Filled.Assessment
                        DailyManualModuleTab.HISTORY -> Icons.Filled.History
                    }
                    val labelText = if (tab == DailyManualModuleTab.PENDING && combinedPendingCount > 0) {
                        "Pending ($combinedPendingCount)"
                    } else {
                        tab.label
                    }
                    Button(
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag(tab.tag),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Color(0xFF0B63CE) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = labelText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when (activeTab) {
                DailyManualModuleTab.ENTRY -> {
                    if (canWrite) {
                        val hasVehicles = vehicles.any { it.isActive }
                        val availableSubModes = remember(hasVehicles) {
                            if (hasVehicles) {
                                listOf(
                                    DailyManualEntrySubMode.NIGHT_CLOSING,
                                    DailyManualEntrySubMode.TRIPS,
                                    DailyManualEntrySubMode.PURCHASE,
                                    DailyManualEntrySubMode.OPENING_CLOSING,
                                    DailyManualEntrySubMode.FIFO_PENDING,
                                    DailyManualEntrySubMode.EXCEPTIONS,
                                    DailyManualEntrySubMode.DIRECT_DISPATCH
                                )
                            } else {
                                listOf(
                                    DailyManualEntrySubMode.DIRECT_DISPATCH,
                                    DailyManualEntrySubMode.PURCHASE,
                                    DailyManualEntrySubMode.FIFO_PENDING,
                                    DailyManualEntrySubMode.EXCEPTIONS
                                )
                            }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(availableSubModes, key = { it.name }) { subMode ->
                                    FilterChip(
                                        selected = entrySubMode == subMode,
                                        onClick = { entrySubMode = subMode },
                                        label = { Text(subMode.label) },
                                        modifier = Modifier.height(48.dp).testTag(subMode.tag)
                                    )
                                }
                            }
                            when (entrySubMode) {
                                DailyManualEntrySubMode.NIGHT_CLOSING -> {
                                    VehicleNightClosingEntryTab(
                                        salesDate = salesDate,
                                        onSalesDateChange = { salesDate = it },
                                        staffList = selectableStaff,
                                        vehicles = vehicles,
                                        selectedStaffId = selectedStaffId,
                                        onSelectStaff = { selectedStaffId = it },
                                        categories = categories,
                                        products = products,
                                        openings = openings,
                                        allTransactions = allTransactions,
                                        returnSubmissions = returnSubmissionsSnapshot,
                                        isBusy = isBusy,
                                        manualTrips = manualTrips,
                                        onSaveSimplifiedNightClosing = onSaveSimplifiedNightClosing,
                                        onSaveNightSalesAndClosing = onSaveVehicleNightSalesAndClosing
                                    )
                                }
                                DailyManualEntrySubMode.TRIPS -> {
                                    ManualTripsPanel(
                                        businessDate = salesDate,
                                        onDateChanged = { salesDate = it },
                                        staffList = selectableStaff,
                                        vehicles = vehicles,
                                        activeProducts = activeProducts,
                                        trips = manualTrips,
                                        isBusy = isBusy,
                                        onCreateTrip = onCreateManualTrip,
                                        onDeleteTrip = onDeleteManualTrip,
                                        isAdmin = true,
                                        tripItems = manualTripItems,
                                        onUpdateTrip = onUpdateManualTrip,
                                        onToggleProductManualTrip = onToggleProductManualTrip
                                    )
                                }
                                DailyManualEntrySubMode.PURCHASE -> {
                                    ManualPurchasePanel(
                                        businessDate = salesDate,
                                        onDateChanged = { salesDate = it },
                                        activeProducts = activeProducts,
                                        suppliers = suppliers,
                                        purchases = manualPurchases,
                                        isBusy = isBusy,
                                        onRecordPurchase = onRecordManualPurchase,
                                        onUpdatePurchase = onUpdateManualPurchase,
                                        onDeletePurchase = onDeleteManualPurchase
                                    )
                                }
                                DailyManualEntrySubMode.OPENING_CLOSING -> {
                                    ManualOpeningAndClosingPanel(
                                        businessDate = salesDate,
                                        onDateChanged = { salesDate = it },
                                        staffList = selectableStaff,
                                        vehicles = vehicles,
                                        activeProducts = activeProducts,
                                        closings = manualFinalClosings,
                                        isBusy = isBusy,
                                        onLoadOrCarryForwardOpening = onLoadOrCarryForwardOpening,
                                        onSaveOpeningOverride = onSaveOpeningOverride,
                                        onComputeExpectedClosing = onComputeExpectedClosing,
                                        onConfirmNightFinalClosing = onConfirmNightFinalClosing,
                                        onRevokeFinalClosing = onRevokeNightFinalClosing
                                    )
                                }
                                DailyManualEntrySubMode.FIFO_PENDING -> {
                                    ManualPendingFifoPanel(
                                        businessDate = salesDate,
                                        onDateChanged = { salesDate = it },
                                        staffList = selectableStaff,
                                        vehicles = vehicles,
                                        activeProducts = activeProducts,
                                        pendings = manualCustomerPendings,
                                        clearances = manualPendingClearances,
                                        isBusy = isBusy,
                                        onConfirmReturnAndPendingFifo = onConfirmManualReturnFifo,
                                        onSettlePendingFifo = onSettleManualPendingFifo
                                    )
                                }
                                DailyManualEntrySubMode.EXCEPTIONS -> {
                                    ManualExceptionsPanel(
                                        businessDate = salesDate,
                                        onDateChanged = { salesDate = it },
                                        vehicles = vehicles,
                                        activeProducts = activeProducts,
                                        transfers = manualVehicleTransfers,
                                        exchanges = manualCustomerExchanges,
                                        complaints = manualComplaints,
                                        quarantineStock = manualQuarantineStock,
                                        isBusy = isBusy,
                                        onCreateV2VTransfer = onCreateManualV2VTransfer,
                                        onDeleteV2VTransfer = onDeleteManualV2VTransfer,
                                        onCreateExchange = onCreateManualExchange,
                                        onDeleteExchange = onDeleteManualExchange,
                                        onCreateComplaint = onCreateManualComplaint,
                                        onDeleteComplaint = onDeleteManualComplaint,
                                        staffUsers = selectableStaff,
                                        vehicleComplaintStock = manualVehicleComplaintStock,
                                        allowedExchangeCombos = manualAllowedExchangeCombos,
                                        oldEmptyCollections = manualOldEmptyCollections,
                                        onRecordStaffComplaintReturn = onRecordStaffComplaintReturn,
                                        onApproveStoreComplaintReplacement = onApproveStoreComplaintReplacement,
                                        onCreateCrossCategoryExchange = onCreateCrossCategoryExchange,
                                        onSaveAllowedExchangeCombo = onSaveAllowedExchangeCombo,
                                        onDeleteAllowedExchangeCombo = onDeleteAllowedExchangeCombo,
                                        onRecordOldEmptyCollection = onRecordOldEmptyCollection,
                                        onDeleteOldEmptyCollection = onDeleteOldEmptyCollection
                                    )
                                }
                                DailyManualEntrySubMode.DIRECT_DISPATCH -> {
                                    DailyDeliveryAndReturnEntryTab(
                                        salesDate = salesDate,
                                        onSalesDateChange = { salesDate = it },
                                        staffList = selectableStaff,
                                        selectedStaffId = selectedStaffId,
                                        onSelectStaff = { selectedStaffId = it },
                                        selectedCategory = selectedCategory,
                                        onSelectCategory = { selectedCategory = it },
                                        fullQtyInputs = fullQtyInputs,
                                        emptyQtyInputs = emptyQtyInputs,
                                        products = activeProducts,
                                        storeFullByProductId = storeFullByProductId,
                                        existingPendingByOptionKey = existingPendingByOptionKey,
                                        remarks = remarks,
                                        onRemarksChange = { remarks = it },
                                        enteredLineCount = enteredLines.size,
                                        totalFullEntered = totalFullEntered,
                                        totalEmptyEntered = totalEmptyEntered,
                                        totalPendingEntered = totalPendingEntered,
                                        isBusy = isBusy,
                                        onSave = {
                                            val staffIdForSave = selectedStaffId ?: return@DailyDeliveryAndReturnEntryTab
                                            if (enteredLines.isEmpty()) return@DailyDeliveryAndReturnEntryTab
                                            onSaveStaffDeliveryAndReturn(
                                                salesDate,
                                                staffIdForSave,
                                                enteredLines,
                                                remarks
                                            ) {
                                                fullQtyInputs.clear()
                                                emptyQtyInputs.clear()
                                                remarks = ""
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        DailyManualSalesReportsPanel(
                            snapshot = effectiveSnapshot,
                            selectedDate = salesDate,
                            onDateSelected = { salesDate = it }
                        )
                    }
                }

                DailyManualModuleTab.PENDING -> {
                    DailyManualPendingEmptyTab(
                        snapshot = effectiveSnapshot,
                        defaultSettlementDate = salesDate,
                        isBusy = isBusy,
                        canWrite = canWrite,
                        onSettlePendingEmpty = onSettlePendingEmpty,
                        staffVehiclePendingRows = staffVehiclePendingRows,
                        onReceiveVehicleEmptyAtStore = onReceiveVehicleEmptyReturnAtStore
                    )
                }

                DailyManualModuleTab.REPORTS -> {
                    DailyManualSalesReportsPanel(
                        snapshot = effectiveSnapshot,
                        selectedDate = salesDate,
                        onDateSelected = { salesDate = it }
                    )
                }

                DailyManualModuleTab.HISTORY -> {
                    DailyManualHistoryTab(
                        snapshot = effectiveSnapshot,
                        selectedDate = salesDate,
                        onDateSelected = { salesDate = it },
                        productsById = productsById,
                        allTransactions = allTransactions,
                        canWrite = canWrite,
                        onEditStaffEntry = { if (canWrite) editingStaffEntry = it },
                        onDeleteStaffEntry = { if (canWrite) deletingStaffEntry = it },
                        onEditLegacyTx = { if (canWrite) editingLegacyTx = it },
                        onDeleteLegacyTx = { if (canWrite) deletingLegacyTx = it },
                        onGoToEntryTab = { if (canWrite) activeTab = DailyManualModuleTab.ENTRY }
                    )
                }
            }
        }
    }

    val editDialogStaff = remember(staffUsers, adminUser) {
        (staffUsers + listOfNotNull(adminUser)).distinctBy { it.id }
    }

    if (canWrite) {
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
                title = { Text("Delete Full Delivery Entry?", fontWeight = FontWeight.Bold) },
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
                        text = "Access Restricted",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Daily Manual Sales Entry is restricted to Admin (and View-Only for Owner and Supervisor). Staff continue using QR Scan.",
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
private fun DailyDeliveryAndReturnEntryTab(
    salesDate: String,
    onSalesDateChange: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    selectedStaffId: Long?,
    onSelectStaff: (Long) -> Unit,
    selectedCategory: DailyManualGasCategory?,
    onSelectCategory: (DailyManualGasCategory?) -> Unit,
    fullQtyInputs: MutableMap<String, String>,
    emptyQtyInputs: MutableMap<String, String>,
    products: List<ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    existingPendingByOptionKey: Map<String, Int> = emptyMap(),
    remarks: String,
    onRemarksChange: (String) -> Unit,
    enteredLineCount: Int,
    totalFullEntered: Int,
    totalEmptyEntered: Int,
    totalPendingEntered: Int,
    isBusy: Boolean,
    onSave: () -> Unit
) {
    val categoriesToShow = if (selectedCategory == null) {
        DailyManualGasCategory.entryCategories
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
                            text = "Date",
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

        item(key = "staff_selector") {
            StaffSelectorCard(
                title = "Staff Member",
                staffList = staffList,
                selectedStaffId = selectedStaffId,
                onSelectStaff = onSelectStaff,
                dropdownTestTag = "daily_manual_full_staff_dropdown"
            )
        }

        item(key = "category_filter") {
            CategoryFilterChipBar(
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                tagPrefix = "daily_manual_full"
            )
        }

        categoriesToShow.forEach { cat ->
            item(key = "cat_card_${cat.name}") {
                DeliveryReturnCategoryCard(
                    category = cat,
                    options = DailyManualCatalog.optionsForCategory(cat),
                    fullQtyInputs = fullQtyInputs,
                    emptyQtyInputs = emptyQtyInputs,
                    products = products,
                    storeFullByProductId = storeFullByProductId,
                    existingPendingByOptionKey = existingPendingByOptionKey
                )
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
                        placeholder = { Text("e.g., Route delivery and empty collection") },
                        minLines = 1,
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_manual_remarks_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MetricChipBadge("Full: $totalFullEntered", Color(0xFFDBEAFE), Color(0xFF0A4DA2))
                            MetricChipBadge("Empty: $totalEmptyEntered", Color(0xFFD1FAE5), Color(0xFF065F46))
                            MetricChipBadge(
                                label = "Pending: $totalPendingEntered",
                                containerColor = if (totalPendingEntered > 0) Color(0xFFFEF3C7) else Color(0xFFE5E7EB),
                                contentColor = if (totalPendingEntered > 0) Color(0xFF92400E) else Color(0xFF374151)
                            )
                        }
                        if (enteredLineCount > 0 || remarks.isNotBlank()) {
                            TextButton(onClick = {
                                fullQtyInputs.clear()
                                emptyQtyInputs.clear()
                                onRemarksChange("")
                            }) {
                                Text("Clear")
                            }
                        }
                    }

                    Button(
                        onClick = onSave,
                        enabled = !isBusy && selectedStaffId != null && enteredLineCount > 0,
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
                            text = if (enteredLineCount > 0) {
                                "Save Entry ($enteredLineCount product${if (enteredLineCount == 1) "" else "s"})"
                            } else {
                                "Save Entry"
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
