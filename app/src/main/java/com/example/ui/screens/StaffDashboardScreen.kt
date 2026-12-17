package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.PendingStoreTransferEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.ApprovalStatus
import com.example.data.model.AutoLogoutMode
import com.example.data.model.BatchProductEntry
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CustomerPendingRow
import com.example.data.model.ProductCategory
import com.example.data.model.QrOperationCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StoreStockRow
import com.example.data.model.StoreTransferDirection
import com.example.data.model.TransactionDisplayItem
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.model.VehicleStockRow
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.CategoryFolderGrid
import com.example.ui.components.CategoryFolderStat
import com.example.ui.components.CustomerProductChangeDialog
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.DynamicCategoryFolderGrid
import com.example.ui.components.DynamicCategoryFolderStat
import com.example.ui.components.HeaderBellIconButton
import com.example.ui.components.HeaderChatIconButton
import com.example.ui.components.HeaderUpdateIconButton
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.OpenedCategoryFolderHeader
import com.example.ui.components.OpenedDynamicCategoryFolderHeader
import com.example.ui.components.PendingCustomerCard
import com.example.util.StaffGuideLanguage
import com.example.util.StaffVoicePrompt
import com.example.util.rememberStaffVoiceGuidance
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.StaffDutyAttendanceCard
import com.example.ui.components.StaffEmptyPendingLiveCard
import com.example.ui.components.TransactionEntryDialog
import com.example.ui.components.VehicleTransferDialog
import com.example.ui.components.categoryVisualStyle
import com.example.ui.components.luxuryTapScale
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandGreenOnContainer
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.BrandRedOnContainer
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DarkGreenContainer
import com.example.ui.theme.DarkGreenOnContainer
import com.example.ui.theme.DarkRedContainer
import com.example.ui.theme.DarkRedOnContainer
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueOnSoft
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.MetallicOrangeOnSoft
import com.example.ui.theme.MetallicOrangeSoft
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.RoyalElectricBlue
import com.example.update.AppUpdateStatus
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.OutlinedTextFieldDefaults

private data class StaffProductSaleSummary(
    val product: ProductEntity,
    val fullRecd: Int,
    val regSales: Int,
    val newCustSales: Int,
    val custEmpty: Int,
    val compRepl: Int
) {
    val totalSold: Int get() = regSales + newCustSales
}

@Composable
fun StaffDashboardScreen(
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    selectedDate: String,
    vehicleRows: List<VehicleStockRow>,
    storeRows: List<StoreStockRow>,
    products: List<ProductEntity>,
    categories: List<ProductCategoryEntity> = emptyList(),
    allTransactions: List<TransactionDisplayItem>,
    allVehicles: List<VehicleEntity> = emptyList(),
    pendingCustomers: List<CustomerPendingRow> = emptyList(),
    recentCustomerNames: List<String> = emptyList(),
    isOnlineSynced: Boolean = true,
    autoLoginEnabled: Boolean = true,
    autoLogoutMode: AutoLogoutMode = AutoLogoutMode.OFF,
    darkModeEnabled: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    onAutoLoginChanged: (Boolean) -> Unit = {},
    onAutoLogoutModeChanged: (AutoLogoutMode) -> Unit = {},
    onDateSelected: (String) -> Unit,
    onRecordTransaction: (TransactionType, Long, Long?, Int, String, String, Int) -> Unit,
    onRecordBatchTransactions: (
        type: TransactionType,
        items: List<BatchProductEntry>,
        vehicleId: Long?,
        notes: String,
        purchaseCompanyName: String,
        customerName: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onRecordCustomerProductChange: (
        mode: CustomerChangeMode,
        returnedProductId: Long,
        givenProductId: Long?,
        vehicleId: Long?,
        quantity: Int,
        customerName: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onRecordMultiCustomerProductChange: (
        mode: CustomerChangeMode,
        returnedItems: List<CustomerExchangeItem>,
        givenItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSubmitStoreTransferRequest: (StoreTransferDirection, Long, Int, String) -> Unit = { _, _, _, _ -> },
    onSubmitBatchStoreTransferRequests: (StoreTransferDirection, List<BatchProductEntry>, String) -> Unit = { _, _, _ -> },
    onTransferBetweenVehicles: (
        sourceVehicleId: Long,
        targetVehicleId: Long,
        productId: Long,
        fullQty: Int,
        emptyQty: Int,
        extraFullQty: Int,
        extraEmptyQty: Int,
        notes: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    todayAttendance: StaffAttendanceEntity? = null,
    onPunchDutyStage: (String) -> Unit = {},
    myStoreTransferRequests: List<PendingStoreTransferEntity> = emptyList(),
    unreadNotificationCount: Int = 0,
    unreadChatCount: Int = 0,
    onOpenNotificationsBell: () -> Unit = {},
    onOpenTeamChat: () -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onOpenAppUpdate: () -> Unit = {},
    onDismissAppUpdateBanner: () -> Unit = {},
    onOpenDifferentGasReturn: () -> Unit = {},
    onOpenReturnHistory: () -> Unit = {},
    externalSearchQuery: String? = null,
    onConsumeExternalSearch: () -> Unit = {},
    onOpenGlobalQuickSearch: () -> Unit = {},
    allowedFeatures: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
    qrRegisteredCount: Int = 0,
    onOpenQrScanFolder: () -> Unit = {},
    staffPersonalCoins: com.example.data.model.StaffPersonalCoinsSummary? = null,
    staffOwnCoinTransactions: List<com.example.data.local.VehicleCoinTransactionEntity> = emptyList(),
    staffOwnCoinLedger: List<com.example.data.local.CylinderCoinLedgerEntity> = emptyList(),
    onOpenEmergencyOrders: () -> Unit = {},
    onOpenPendingHoldAndAlerts: () -> Unit = {},
    jinuPendingCount: Int = 0,
    customerEmptyPendingCount: Int = 0,
    onOpenSmartExchange: () -> Unit = {},
    onOpenSmartExchangeOperation: (com.example.data.model.SmartExchangeOperation) -> Unit = { onOpenSmartExchange() },
    pendingStoreReceiveCount: Int? = null,
    onOpenSmartBatchQr: () -> Unit = {},
    onOpenJinuRefilling: () -> Unit = {},
    onOpenOldEmptyCollector: () -> Unit = {},
    onOpenQrReplacementAndPending: () -> Unit = {},
    myActiveEmptyPending: List<PendingEmptyReturnEntity> = emptyList(),
    isManualStockUnlocked: Boolean = false,
    verifiedVehicleOpsAdminName: String? = null,
    onAuthorizeVehicleOpsWithAdminPin: (pin: String, actionLabel: String, onResult: (Boolean, String) -> Unit) -> Unit = { _, _, cb ->
        cb(false, "Admin PIN verification required.")
    },
    onLockVehicleOpsAdminSession: () -> Unit = {},
    activeLanguage: com.example.i18n.AppLanguage = com.example.i18n.AppLanguage.ENGLISH,
    onSelectLanguage: (com.example.i18n.AppLanguage) -> Unit = {},
    dashboardConfig: com.example.data.repository.ResolvedDashboardConfig? = null,
    nextAttendanceStep: com.example.data.repository.AttendanceStep? = null,
    brandEmptyPending: List<com.example.data.repository.BrandSeparatedEmptyPendingSummary> = emptyList(),
    activeSadReminders: List<com.example.data.local.SadEmptyReminderLogEntity> = emptyList(),
    myTrackingSession: com.example.data.local.StaffTrackingSessionEntity? = null,
    hasGpsPermission: Boolean = false,
    onExecuteAttendanceStep: (com.example.data.repository.AttendanceStep) -> Unit = {},
    onOpenStaffOperations: () -> Unit = {},
    onOpenLiveGpsStatus: () -> Unit = {},
    onRequestGpsPermission: () -> Unit = {},
    onOpenCustomizeDashboard: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenEnterpriseHub: () -> Unit = {},
    onOpenSimpleQrScanner: () -> Unit = {},
    onOpenVehicleQrTransfer: () -> Unit = {},
    onOpenVehicleEmptyReturn: () -> Unit = {},
    onOpenStoreToVehicleQrLoading: () -> Unit = onOpenSimpleQrScanner,
    onOpenAntiTheftSecurityCenter: () -> Unit = onOpenSimpleQrScanner,
    pendingEmptyReturnCount: Int = 0,
    staffQrBatches: List<com.example.data.local.StaffQrBatchEntryEntity> = emptyList(),
    onOpenCustomerMaster: () -> Unit = {},
    onCreateNewCustomer: () -> Unit = onOpenCustomerMaster,
    onOpenSmartQrOperation: (com.example.data.local.SmartQrMasterOperation) -> Unit = { onOpenSimpleQrScanner() },
    onOpenSivanPurchase: () -> Unit = {},
    sivanPendingReceivingCount: Int = 0,
    operatingMode: com.example.data.local.AppOperatingMode? = null,
    onOpenStaffManualOperations: () -> Unit = {},
    onLogout: () -> Unit
) {
    val isManualMode = operatingMode != com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY
    val isQrMode = operatingMode != com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
    val canUseQrScanner = StaffFeaturePermission.STAFF_QR_SCANNER in allowedFeatures
    val canVehicleTransferQr = canUseQrScanner && StaffFeaturePermission.VEHICLE_TRANSFER in allowedFeatures
    val canViewVehicleStock = StaffFeaturePermission.MY_VEHICLE_STOCK in allowedFeatures
    val canFullOut = StaffFeaturePermission.FULL_OUT in allowedFeatures
    val canEmptyIn = StaffFeaturePermission.EMPTY_IN in allowedFeatures
    val canDeliveries = StaffFeaturePermission.DELIVERY_ENTRIES in allowedFeatures
    val canFullReturnToStore = StaffFeaturePermission.FULL_RETURN_TO_STORE in allowedFeatures
    val canCustomerExchange = StaffFeaturePermission.CUSTOMER_EXCHANGE in allowedFeatures
    val canLpgExchange = StaffFeaturePermission.LPG_EXCHANGE in allowedFeatures
    val canIndustrialDelivery = StaffFeaturePermission.INDUSTRIAL_DELIVERY in allowedFeatures
    val canExchangeHistory = StaffFeaturePermission.EXCHANGE_HISTORY in allowedFeatures ||
        StaffFeaturePermission.MY_ACTIVITY_HISTORY in allowedFeatures
    val canDailyReport = StaffFeaturePermission.MY_DAILY_REPORT in allowedFeatures
    val canActivityHistory = StaffFeaturePermission.MY_ACTIVITY_HISTORY in allowedFeatures
    val canSmartExchange = StaffFeaturePermission.SMART_EXCHANGE in allowedFeatures
    val canPurchaseEntry = StaffFeaturePermission.PURCHASE_ENTRY in allowedFeatures

    val activeStaffCategories = remember(canIndustrialDelivery) {
        ProductCategory.activeEntries.filter { cat ->
            canIndustrialDelivery || cat != ProductCategory.INDUSTRIAL_GAS
        }
    }
    val sortedDynamicCategories = remember(categories, canIndustrialDelivery) {
        categories.filter { cat ->
            cat.isActive && (canIndustrialDelivery || cat.legacyEnum != ProductCategory.INDUSTRIAL_GAS)
        }.sortedWith(compareBy<ProductCategoryEntity> { it.sortOrder }.thenBy { it.id })
    }
    val useDynamicFolders = sortedDynamicCategories.isNotEmpty()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var activeTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var selectedDynamicCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedSalesCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var selectedDynamicSalesCategoryId by remember { mutableStateOf<Long?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeTxType by remember { mutableStateOf<TransactionType?>(null) }
    var prefillCustomerName by remember { mutableStateOf("") }
    var prefillQuantity by remember { mutableIntStateOf(1) }
    var showVehicleTransferDialog by remember { mutableStateOf(false) }
    var showCustomerChangeDialog by remember { mutableStateOf(false) }
    var showAutoSessionDialog by remember { mutableStateOf(false) }
    var utilityBarExpanded by remember { mutableStateOf(false) }
    var staffSalesDailyMode by remember { mutableStateOf(true) }

    val openedDynamicCategory = remember(sortedDynamicCategories, selectedDynamicCategoryId) {
        sortedDynamicCategories.firstOrNull { it.id == selectedDynamicCategoryId }
    }
    val openedDynamicSalesCategory = remember(sortedDynamicCategories, selectedDynamicSalesCategoryId) {
        sortedDynamicCategories.firstOrNull { it.id == selectedDynamicSalesCategoryId }
    }

    androidx.compose.runtime.LaunchedEffect(externalSearchQuery) {
        if (!externalSearchQuery.isNullOrBlank()) {
            searchQuery = externalSearchQuery
            activeTab = 0
            selectedCategory = null
            selectedDynamicCategoryId = null
            onConsumeExternalSearch()
        }
    }

    val filteredVehicleRows = remember(vehicleRows, selectedCategory, openedDynamicCategory, useDynamicFolders, searchQuery, canIndustrialDelivery, categoryById) {
        vehicleRows.filter { row ->
            val catMatch = if (useDynamicFolders) {
                openedDynamicCategory == null ||
                    row.product.categoryId == openedDynamicCategory.id ||
                    (row.product.categoryId == 0L && row.product.category == openedDynamicCategory.legacyEnum)
            } else {
                selectedCategory == null || row.product.category == selectedCategory
            }
            val cat = categoryById[row.product.categoryId]
            (canIndustrialDelivery || row.product.category != ProductCategory.INDUSTRIAL_GAS) &&
                catMatch &&
                com.example.ui.components.ProductSearchEngine.matches(
                    product = row.product,
                    rawQuery = searchQuery,
                    categoryName = cat?.name,
                    categoryCode = cat?.code
                )
        }
    }

    // Strictly scoped to ONLY this staff member's assigned vehicle
    val myVehicleTransactions = remember(allTransactions, assignedVehicle, selectedDate) {
        if (assignedVehicle == null) emptyList()
        else allTransactions.filter {
            it.transaction.vehicleId == assignedVehicle.id &&
                it.transaction.businessDate == selectedDate
        }
    }

    val closingFull = remember(vehicleRows) { vehicleRows.sumOf { it.fullBalance } }
    val closingEmpty = remember(vehicleRows) { vehicleRows.sumOf { it.emptyBalance } }
    val totalReceived = remember(vehicleRows) { vehicleRows.sumOf { it.fullReceived } }
    val totalSales = remember(vehicleRows) { vehicleRows.sumOf { it.customerSales } }
    val totalCustEmpty = remember(vehicleRows) { vehicleRows.sumOf { it.customerEmptyReceived } }
    val totalRetEmpty = remember(vehicleRows) { vehicleRows.sumOf { it.emptyReturnedToStore } }
    val activePendingCount = remember(pendingCustomers) { pendingCustomers.count { it.pendingEmptyBalance > 0 } }

    val dynamicFolderStats = remember(vehicleRows, sortedDynamicCategories) {
        sortedDynamicCategories.map { cat ->
            val catRows = vehicleRows.filter {
                it.product.categoryId == cat.id || (it.product.categoryId == 0L && it.product.category == cat.legacyEnum)
            }
            DynamicCategoryFolderStat(
                category = cat,
                itemCount = catRows.size,
                fullTotal = catRows.sumOf { it.fullBalance },
                emptyTotal = catRows.sumOf { it.emptyBalance }
            )
        }
    }

    val folderStats = remember(vehicleRows, activeStaffCategories) {
        activeStaffCategories.map { cat ->
            val catRows = vehicleRows.filter { it.product.category == cat }
            CategoryFolderStat(
                category = cat,
                itemCount = catRows.size,
                fullTotal = catRows.sumOf { it.fullBalance },
                emptyTotal = catRows.sumOf { it.emptyBalance }
            )
        }
    }

    // Precompute sales summaries for smooth scroll when Sales section is selected
    val activeYearMonth = selectedDate.take(7)
    val scopedSalesTxs = remember(allTransactions, assignedVehicle, selectedDate, staffSalesDailyMode) {
        if (assignedVehicle == null) emptyList()
        else allTransactions.filter { item ->
            val t = item.transaction
            val periodMatch = if (staffSalesDailyMode) {
                t.businessDate == selectedDate
            } else {
                t.businessDate.startsWith(activeYearMonth)
            }
            t.vehicleId == assignedVehicle.id && periodMatch
        }
    }
    val productSummaries = remember(products, scopedSalesTxs, categoryById) {
        products.sortedWith(
            compareBy(
                { categoryById[it.categoryId]?.sortOrder ?: (it.category.sortOrder * 10) },
                { it.sortOrder },
                { it.name }
            )
        ).map { p ->
            val pTxs = scopedSalesTxs.filter { it.transaction.productId == p.id }.map { it.transaction }
            StaffProductSaleSummary(
                product = p,
                fullRecd = pTxs.filter { it.type == TransactionType.VEHICLE_FULL_RECEIVED }.sumOf { it.quantity },
                regSales = pTxs.filter { it.type == TransactionType.VEHICLE_CUSTOMER_SALE }.sumOf { it.quantity },
                newCustSales = pTxs.filter { it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE }.sumOf { it.quantity },
                custEmpty = pTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }.sumOf { it.quantity },
                compRepl = pTxs.filter { it.type == TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE }.sumOf { it.quantity }
            )
        }.filter { it.totalSold > 0 || it.fullRecd > 0 || it.custEmpty > 0 || it.compRepl > 0 }
    }
    val dynamicSalesFolderStats = remember(productSummaries, sortedDynamicCategories) {
        sortedDynamicCategories.map { cat ->
            val catItems = productSummaries.filter {
                it.product.categoryId == cat.id || (it.product.categoryId == 0L && it.product.category == cat.legacyEnum)
            }
            DynamicCategoryFolderStat(
                category = cat,
                itemCount = catItems.size,
                fullTotal = catItems.sumOf { it.totalSold },
                emptyTotal = catItems.sumOf { it.custEmpty }
            )
        }
    }
    val salesFolderStats = remember(productSummaries, activeStaffCategories) {
        activeStaffCategories.map { cat ->
            val catItems = productSummaries.filter { it.product.category == cat }
            CategoryFolderStat(
                category = cat,
                itemCount = catItems.size,
                fullTotal = catItems.sumOf { it.totalSold },
                emptyTotal = catItems.sumOf { it.custEmpty }
            )
        }
    }
    val filteredSalesSummaries = remember(productSummaries, selectedSalesCategory, openedDynamicSalesCategory, useDynamicFolders) {
        if (useDynamicFolders) {
            if (openedDynamicSalesCategory == null) emptyList()
            else productSummaries.filter {
                it.product.categoryId == openedDynamicSalesCategory.id ||
                    (it.product.categoryId == 0L && it.product.category == openedDynamicSalesCategory.legacyEnum)
            }
        } else {
            if (selectedSalesCategory == null) emptyList()
            else productSummaries.filter { it.product.category == selectedSalesCategory }
        }
    }

    val recentRequests = remember(myStoreTransferRequests) { myStoreTransferRequests.take(3) }

    com.example.ui.components.PremiumBlueBackdrop(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        // Official C&A GAS Staff Header with corporate greeting & collapsible top-right utility toolbar
        val hasUpdate = appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE
        BrandHeaderBanner(
            title = "C&A GAS",
            subtitle = "${com.example.ui.components.corporateTimeGreeting()}, ${staffUser.displayName}  •  Vehicle: ${assignedVehicle?.name ?: "Unassigned"}",
            headerGradient = RoleHeaderPalettes.StaffGradient,
            accentBarColor = RoleHeaderPalettes.StaffAccent,
            trailingContent = {
                com.example.ui.components.CollapsibleUtilityToggleButton(
                    expanded = utilityBarExpanded,
                    onToggle = { utilityBarExpanded = !utilityBarExpanded },
                    accentColor = RoleHeaderPalettes.StaffAccent,
                    unreadBadgeCount = unreadNotificationCount + unreadChatCount,
                    hasUpdateAvailable = hasUpdate
                )
            },
            bottomExpandedContent = {
                com.example.ui.components.CollapsibleUtilityActionTray(
                    expanded = utilityBarExpanded,
                    onCollapse = { utilityBarExpanded = false },
                    role = UserRole.STAFF,
                    tagPrefix = "staff",
                    accentColor = RoleHeaderPalettes.StaffAccent,
                    darkModeEnabled = darkModeEnabled,
                    unreadNotificationCount = unreadNotificationCount,
                    unreadChatCount = unreadChatCount,
                    hasUpdateAvailable = hasUpdate,
                    isCheckingUpdate = appUpdateState.isChecking,
                    onSearch = onOpenGlobalQuickSearch,
                    onNotifications = onOpenNotificationsBell,
                    onTeamChat = onOpenTeamChat,
                    onAppUpdate = onOpenAppUpdate,
                    onToggleTheme = onToggleDarkMode,
                    onLogout = onLogout
                )
            }
        )

        // Single unified smooth vertical scroll up & down container for entire Staff experience
        val isDark = LocalIsDarkTheme.current
        val staffItemSpacing = when (dashboardConfig?.layoutStyle) {
            com.example.data.repository.DashboardLayoutStyle.COMPACT -> 8.dp
            com.example.data.repository.DashboardLayoutStyle.FOCUS -> 16.dp
            else -> 12.dp
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("staff_smooth_scroll_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(staffItemSpacing)
        ) {
            if (appUpdateState.shouldShowBanner) {
                item(key = "staff_update_banner") {
                    AppUpdateBanner(
                        state = appUpdateState,
                        onOpenUpdateDialog = onOpenAppUpdate,
                        onDismiss = onDismissAppUpdateBanner
                    )
                }
            }

            if (operatingMode != null) {
                item(key = "staff_operating_mode_badge") {
                    val isManualBadge = operatingMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_operating_mode_badge"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isManualBadge) Color(0xFFFEF3C7) else Color(0xFFDBEAFE),
                        border = BorderStroke(
                            1.dp,
                            if (isManualBadge) Color(0xFFD97706).copy(alpha = 0.55f) else com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.55f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isManualBadge) "TEMPORARY MANUAL OPERATION MODE" else "QR OPERATIONS MODE",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isManualBadge) Color(0xFF92400E) else com.example.ui.theme.CaGasDeepBlue
                            )
                            Text(
                                text = if (isManualBadge) "Admin Manual Ledger" else "QR Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isManualBadge) Color(0xFFB45309) else com.example.ui.theme.CaGasPrimaryBlue
                            )
                        }
                    }
                }
            }

            if (!isQrMode) {
                item(key = "staff_manual_mode_info_card") {
                    Surface(
                        onClick = onOpenStaffManualOperations,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .testTag("staff_manual_mode_info_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.5.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.55f)),
                        shadowElevation = 4.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            com.example.ui.theme.CaGasDeepBlue,
                                            com.example.ui.theme.CaGasPrimaryBlue,
                                            com.example.ui.theme.CaGasElectricCyan
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ArcticWhite.copy(alpha = 0.22f),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.LocalShipping,
                                            contentDescription = "Staff Manual Operations",
                                            tint = ArcticWhite,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "MANUAL TRIPS & STAFF STOCK OPS",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Black,
                                        color = ArcticWhite
                                    )
                                    Text(
                                        text = "Trip 1, 2, 3... • Old Empty Collection • Complaint Return • Cross Exchange • My History",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ArcticWhite.copy(alpha = 0.92f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open Staff Manual Operations",
                                    tint = ArcticWhite,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // FIRST CARD: SMART EXCHANGE (Top of Staff Dashboard — Old Empty stays INSIDE)
            // =========================================================================
            if (isQrMode && (canSmartExchange || canUseQrScanner)) {
                item(key = "staff_hero_smart_exchange_top") {
                    Surface(
                        onClick = onOpenSmartExchange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 104.dp)
                            .testTag("staff_hero_smart_exchange_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.5.dp, com.example.ui.theme.CaGasElectricCyan.copy(alpha = 0.65f)),
                        shadowElevation = 6.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            com.example.ui.theme.CaGasDeepBlue,
                                            com.example.ui.theme.CaGasPrimaryBlue,
                                            com.example.ui.theme.CaGasElectricCyan
                                        )
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ArcticWhite.copy(alpha = 0.22f),
                                    modifier = Modifier.size(62.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = "Smart Exchange QR Icon",
                                            tint = ArcticWhite,
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "SMART EXCHANGE",
                                        color = ArcticWhite,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp,
                                        letterSpacing = 0.6.sp
                                    )
                                    Text(
                                        text = "Scan & Exchange Cylinders",
                                        color = ArcticWhite.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open Smart Exchange",
                                    tint = ArcticWhite,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // SECOND CARD: SIVAN PURCHASE QR SCAN (Exclusively for Sivan account)
            // =========================================================================
            if (isQrMode && com.example.data.repository.SivanPurchaseCoordinator.isSivanAccount(staffUser) && (canUseQrScanner || canPurchaseEntry)) {
                item(key = "staff_hero_sivan_purchase_second") {
                    Surface(
                        onClick = onOpenSivanPurchase,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 98.dp)
                            .testTag("staff_hero_sivan_purchase_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.5.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.55f)),
                        shadowElevation = 5.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF0E346C),
                                            com.example.ui.theme.CaGasPrimaryBlue,
                                            Color(0xFF0D9488)
                                        )
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ArcticWhite.copy(alpha = 0.22f),
                                    modifier = Modifier.size(58.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.QrCodeScanner,
                                            contentDescription = "SIVAN Purchase QR Scan Icon",
                                            tint = ArcticWhite,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "SIVAN PURCHASE QR SCAN",
                                        color = ArcticWhite,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 17.sp,
                                        letterSpacing = 0.4.sp
                                    )
                                    Text(
                                        text = "Cooking Gas Refill Purchase",
                                        color = ArcticWhite.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (sivanPendingReceivingCount > 0) {
                                        Text(
                                            text = "Pending Store Receiving: $sivanPendingReceivingCount",
                                            color = Color(0xFFFDE68A),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open SIVAN Purchase QR Scan",
                                    tint = ArcticWhite,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ONE LARGE C&A GAS SMART QR SCAN HERO BUTTON (Staff = QR Scan Only)
            if (isQrMode && canUseQrScanner) {
                item(key = "staff_hero_main_qr_scan") {
                    val todayBatchCount = staffQrBatches.count { it.businessDate == selectedDate }
                    val pendingBatchCount = staffQrBatches.count {
                        it.parsedSyncStatus == com.example.data.local.StaffQrBatchSyncStatus.PENDING ||
                            it.parsedSyncStatus == com.example.data.local.StaffQrBatchSyncStatus.FAILED
                    }
                    Surface(
                        onClick = onOpenSimpleQrScanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .testTag("staff_main_qr_scan_button"),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.35f)),
                        shadowElevation = 4.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            com.example.ui.theme.CaGasDeepBlue,
                                            com.example.ui.theme.CaGasPrimaryBlue,
                                            com.example.ui.theme.CaGasElectricCyan
                                        )
                                    )
                                )
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.20f)
                                    ) {
                                        Icon(
                                            imageVector = com.example.ui.components.CaGasIcons.QrScan,
                                            contentDescription = "Smart QR Scan",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .size(32.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "SMART QR SCAN",
                                            color = Color.White,
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.8.sp
                                        )
                                        Text(
                                            text = if (pendingBatchCount > 0) {
                                                "$todayBatchCount batches today • $pendingBatchCount pending sync • All QR Ops"
                                            } else {
                                                "Deliver • Exchange • Empty Return Store • Transfer"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.94f),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = com.example.ui.components.CaGasIcons.ArrowForward,
                                    contentDescription = "Open Smart QR Scan",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }

                // CUSTOMER QUICK SELECTION & CREATE NEW CUSTOMER (SECTION 3 & 4)
                item(key = "staff_customer_master_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_customer_master_strip"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onOpenCustomerMaster,
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) ObsidianElevated else Color.White,
                            border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("staff_open_customer_master")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.People,
                                    contentDescription = "Customer Quick Selection",
                                    tint = com.example.ui.theme.CaGasPrimaryBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Customer Select",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Search & Profile",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = onCreateNewCustomer,
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) ObsidianElevated else Color.White,
                            border = BorderStroke(1.dp, com.example.ui.theme.CaGasSuccess.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("staff_create_new_customer")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = "Create New Customer",
                                    tint = com.example.ui.theme.CaGasSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "+ New Customer",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Save & Deliver",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // CLEAN QR-FIRST STAFF OPERATIONS STRIP (ROUTES INTO ONE SMART QR SCAN SYSTEM)
                item(key = "staff_qr_first_operations_grid") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_qr_first_operations_grid"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { onOpenSmartQrOperation(com.example.data.local.SmartQrMasterOperation.FULL_CYLINDER_DELIVERY) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) ObsidianElevated else Color.White,
                                border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("staff_qr_quick_full_delivery")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Full Delivery", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Scan Full QR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                            Surface(
                                onClick = { onOpenSmartQrOperation(com.example.data.local.SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) ObsidianElevated else Color.White,
                                border = BorderStroke(1.dp, com.example.ui.theme.CaGasDeepBlue.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("staff_qr_quick_full_exchange")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Full Exchange", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Full + Empty QR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { onOpenSmartQrOperation(com.example.data.local.SmartQrMasterOperation.EMPTY_RETURN_STORE) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) ObsidianElevated else Color.White,
                                border = BorderStroke(1.dp, com.example.ui.theme.CaGasSuccess.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .testTag("staff_qr_quick_empty_return_store")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Empty Return Store", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(
                                        if (pendingEmptyReturnCount > 0) "$pendingEmptyReturnCount Pending Store" else "Vehicle → Store",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // PROMINENT STORE → VEHICLE QR LOADING CARD (Assigned Vehicle Only • QR Scan Only)
                item(key = "staff_store_to_vehicle_qr_loading_card") {
                    val ownVehicleLoadCount = remember(staffQrBatches, assignedVehicle?.id) {
                        staffQrBatches.count {
                            it.operationType == com.example.data.local.StaffQrOperationType.VEHICLE_LOADING.name &&
                                assignedVehicle != null &&
                                it.vehicleId == assignedVehicle.id
                        }
                    }
                    Surface(
                        onClick = onOpenStoreToVehicleQrLoading,
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(
                            width = 1.25.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.55f),
                                    com.example.ui.theme.CaGasElectricCyan.copy(alpha = 0.70f)
                                )
                            )
                        ),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .testTag("staff_open_store_to_vehicle_loading")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = com.example.ui.theme.CaGasPrimarySoft
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalShipping,
                                        contentDescription = "Store to Vehicle QR Loading",
                                        tint = com.example.ui.theme.CaGasPrimaryBlue,
                                        modifier = Modifier
                                            .padding(10.dp)
                                            .size(24.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Store → Vehicle Loading (QR)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else com.example.ui.theme.CaGasDeepBlue
                                    )
                                    Text(
                                        text = "${assignedVehicle?.name ?: "Assigned Vehicle Only"} • Full & Empty QR • $ownVehicleLoadCount loads",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Store to Vehicle Loading",
                                tint = com.example.ui.theme.CaGasPrimaryBlue
                            )
                        }
                    }
                }

                // DAILY VEHICLE CLOSING & ANTI-THEFT VERIFICATION (Staff QR Scan Only • Zero Manual Edit)
                item(key = "staff_anti_theft_closing_card") {
                    Surface(
                        onClick = onOpenAntiTheftSecurityCenter,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasDeepBlue.copy(alpha = 0.28f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .testTag("staff_open_anti_theft_closing_check")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = "Anti-Theft Verification",
                                    tint = com.example.ui.theme.CaGasPrimaryBlue
                                )
                                Column {
                                    Text(
                                        text = "Daily Vehicle Closing & QR Security",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) Color.White else com.example.ui.theme.CaGasDeepBlue
                                    )
                                    Text(
                                        text = "Verified Delivery • 5-Step Transfer • End-of-Day Check • Offline Queue",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) Color(0xFFA7C1DB) else com.example.ui.theme.CaGasTextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Anti-Theft Check",
                                tint = com.example.ui.theme.CaGasPrimaryBlue
                            )
                        }
                    }
                }
            }

            // (Duplicate Store QR Return strip removed in v11.0.0 — unified into Empty Return Store inside Smart QR Scan)

            // SINGLE CANONICAL OLD EMPTY CYLINDER COLLECTION (Available in BOTH Manual & QR Modes for Authorized Staff)
            if (canEmptyIn || canUseQrScanner || operatingMode != null) {
                item(key = "staff_old_empty_collector_card") {
                    Surface(
                        onClick = onOpenOldEmptyCollector,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.25.dp, com.example.ui.theme.CaGasWarning.copy(alpha = 0.50f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .testTag("staff_open_old_empty_collector_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = com.example.ui.theme.CaGasWarning.copy(alpha = 0.14f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Recycling,
                                            contentDescription = "Old Empty Cylinder Collection",
                                            tint = com.example.ui.theme.CaGasWarning,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "OLD EMPTY CYLINDER COLLECTION",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) Color.White else com.example.ui.theme.CaGasDeepBlue
                                    )
                                    Text(
                                        text = "Separate Hold • Excluded from Night Closing • Store Empty updates only on physical approval",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) Color(0xFFA7C1DB) else com.example.ui.theme.CaGasTextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Old Empty Collection",
                                tint = com.example.ui.theme.CaGasWarning
                            )
                        }
                    }
                }
            }

            // MY COINS & REWARDS (Strict Staff Coins-Only Privacy — Zero AED / Rates)
            item(key = "staff_my_coins_rewards_card") {
                val effectiveCoinsSummary = staffPersonalCoins ?: com.example.data.model.StaffPersonalCoinsSummary(
                    staffId = staffUser.id,
                    staffName = staffUser.displayName,
                    assignedVehicleId = assignedVehicle?.id,
                    assignedVehicleName = assignedVehicle?.name ?: "Assigned Vehicle",
                    totalCoinsEarned = 0.0,
                    currentMonthCoins = 0.0,
                    pendingNegativeCoins = 0.0,
                    pendingEmptyAwaitingStoreCount = 0,
                    settledCount = 0
                )
                com.example.ui.components.StaffMyCoinsCard(
                    summary = effectiveCoinsSummary,
                    ownTransactions = staffOwnCoinTransactions,
                    ownLedgerEntries = staffOwnCoinLedger
                )
            }

            // AI ASSISTANT (Gemini Operations Chat & Daily Brief — Advisory Only)
            item(key = "staff_ai_assistant_card") {
                Surface(
                    onClick = onOpenAiAssistant,
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) ObsidianElevated else Color.White,
                    border = BorderStroke(
                        width = 1.25.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.55f),
                                com.example.ui.theme.CaGasElectricCyan.copy(alpha = 0.70f)
                            )
                        )
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .testTag("staff_open_ai_assistant_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.14f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "AI Assistant",
                                        tint = com.example.ui.theme.CaGasPrimaryBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "AI ASSISTANT",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color.White else com.example.ui.theme.CaGasDeepBlue
                                )
                                Text(
                                    text = "Ask Gemini about stock, routes & empty returns",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDark) Color(0xFFA7C1DB) else com.example.ui.theme.CaGasTextSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open AI Assistant",
                            tint = com.example.ui.theme.CaGasPrimaryBlue
                        )
                    }
                }
            }

            if (isQrMode && com.example.data.repository.QrSmartWorkflowCoordinator.canAccessJinuRefilling(staffUser)) {
                item(key = "staff_jinu_refilling_card") {
                    Surface(
                        onClick = onOpenJinuRefilling,
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasSuccess.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_open_jinu_refilling")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "JINU – REFILLING (QR)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = com.example.ui.theme.CaGasSuccess
                                )
                                Text(
                                    text = "Empty Out & Refilled Full Return • Pending: $jinuPendingCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(com.example.ui.components.CaGasIcons.ArrowForward, contentDescription = "Open JINU Refilling", tint = com.example.ui.theme.CaGasSuccess)
                        }
                    }
                }
            }

            item(key = "staff_search_box_top") {
                com.example.ui.components.QuickItemSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search my vehicle stock (product, brand, size)...",
                    testTag = "staff_search_field",
                    clearTestTag = "staff_search_clear_button"
                )
            }

            item(key = "staff_date_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DateSelectorBar(
                        selectedDate = selectedDate,
                        onDateSelected = onDateSelected,
                        midnightSurface = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("staff_date_selector")
                    )
                    Surface(
                        onClick = { showAutoSessionDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) ObsidianSurface else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isDark) ObsidianBorder else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("staff_auto_session_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.LockClock,
                                contentDescription = "Auto Login & Logout Settings",
                                tint = RoleHeaderPalettes.StaffAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Live Vehicle Closing Full & Empty KPI Summary
            if (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.STAFF_VEHICLE_STOCK)) {
            item(key = "staff_kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "MY VEHICLE FULL",
                        value = closingFull.toString(),
                        subtitle = "Recd $totalReceived • Sold $totalSales",
                        icon = Icons.Default.PropaneTank,
                        accentColor = if (isDark) com.example.ui.theme.CaGasElectricCyan else com.example.ui.theme.CaGasSuccess,
                        containerColor = if (isDark) ObsidianElevated else com.example.ui.theme.CaGasSuccessSoft,
                        onContainerColor = if (isDark) com.example.ui.theme.CaGasPureWhite else com.example.ui.theme.CaGasDeepBlue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("staff_assigned_vehicle_full_card")
                    )
                    KpiMetricCard(
                        title = "MY VEHICLE EMPTY",
                        value = closingEmpty.toString(),
                        subtitle = "Cust $totalCustEmpty • Ret $totalRetEmpty",
                        icon = Icons.Default.Recycling,
                        accentColor = com.example.ui.theme.CaGasWarning,
                        containerColor = if (isDark) Color(0xFF3A1A0B) else com.example.ui.theme.CaGasWarningSoft,
                        onContainerColor = if (isDark) MetallicOrangeBright else com.example.ui.theme.CaGasDeepBlue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("staff_assigned_vehicle_empty_card")
                    )
                }
            }
            }

            // Own Assigned Vehicle Loading History Card (Strictly Own Vehicle Only - QR Mode)
            if (isQrMode) {
                item(key = "staff_own_vehicle_loading_history") {
                    val ownLoadingBatches = remember(staffQrBatches, assignedVehicle?.id) {
                        if (assignedVehicle == null) emptyList()
                        else staffQrBatches
                            .filter {
                                it.operationType == com.example.data.local.StaffQrOperationType.VEHICLE_LOADING.name &&
                                    it.vehicleId == assignedVehicle.id
                            }
                            .sortedByDescending { it.timestampMs }
                            .take(3)
                    }
                    Surface(
                        onClick = onOpenStoreToVehicleQrLoading,
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) ObsidianSurface else Color.White,
                        border = BorderStroke(1.dp, if (isDark) ObsidianBorder else com.example.ui.theme.CaGasBorderSubtle),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_own_vehicle_loading_history_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = com.example.ui.theme.CaGasPrimaryBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "MY VEHICLE LOADING HISTORY",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else com.example.ui.theme.CaGasDeepBlue
                                    )
                                }
                                Text(
                                    text = "View All",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = com.example.ui.theme.CaGasPrimaryBlue
                                )
                            }
                            if (ownLoadingBatches.isEmpty()) {
                                Text(
                                    text = "No Store → Vehicle QR loads recorded yet for ${assignedVehicle?.name ?: "your vehicle"}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                ownLoadingBatches.forEach { batch ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = batch.itemsSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = com.example.ui.theme.CaGasPrimarySoft
                                        ) {
                                            Text(
                                                text = "×${batch.totalQuantity}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = com.example.ui.theme.CaGasPrimaryBlue,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clean Staff Language Bar (6 languages preserved) + Smart Exchange QR access (Zero manual stock editing buttons)
            item(key = "staff_language_and_qr_exchange_bar") {
                val staffVoice = rememberStaffVoiceGuidance()
                var staffVoiceOn by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.ui.components.LanguageSelectorPill(
                        currentLanguage = activeLanguage,
                        onSelectLanguage = onSelectLanguage,
                        testTag = "staff_language_selector"
                    )
                    if (operatingMode == null) {
                        OutlinedButton(
                            onClick = {
                                staffVoice.speak(StaffVoicePrompt.SCAN_CYLINDER, StaffGuideLanguage.ENGLISH, enabled = staffVoiceOn)
                                onOpenSmartExchange()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("staff_open_smart_exchange")
                        ) {
                            Icon(com.example.ui.components.CaGasIcons.Transfer, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Smart Exchange (QR)", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Surface(
                        onClick = {
                            val next = !staffVoiceOn
                            staffVoiceOn = next
                            if (next) {
                                staffVoice.speak(StaffVoicePrompt.SCAN_CYLINDER, StaffGuideLanguage.ENGLISH, enabled = true)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (staffVoiceOn) com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("staff_voice_guide_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (staffVoiceOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = if (staffVoiceOn) "Voice Guide On" else "Voice Guide Off",
                                tint = if (staffVoiceOn) com.example.ui.theme.CaGasPrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Staff Duty Attendance Punch Card (Compact)
            item(key = "staff_duty_card") {
                StaffDutyAttendanceCard(
                    attendance = todayAttendance,
                    selectedDate = selectedDate,
                    onPunchStage = onPunchDutyStage
                )
            }

            // Store Transfer Admin Approvals Status
            if (recentRequests.isNotEmpty()) {
                item(key = "staff_store_requests") {
                    LuxuryGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_store_requests_card"),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = MetallicOrange
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Store Transfer Admin Approvals",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            recentRequests.forEach { req ->
                                val label = when (req.direction) {
                                    StoreTransferDirection.STORE_TO_VEHICLE_FULL.name -> "Full from Store"
                                    StoreTransferDirection.VEHICLE_TO_STORE_FULL.name -> "Full to Store"
                                    else -> "Empty to Store"
                                }
                                val badgeColor = when (req.status) {
                                    ApprovalStatus.APPROVED.name -> BrandGreenPrimary
                                    ApprovalStatus.REJECTED.name -> BrandRedSecondary
                                    else -> Color(0xFFD97706)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${req.quantity} × ${req.productName} ($label)",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = badgeColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = req.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Smooth Section Switcher Pills (replaces cramped nested TabRow)
            item(key = "staff_section_pills") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canViewVehicleStock) {
                        FilterChip(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            leadingIcon = {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Folders & Stock", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF0F766E),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("staff_tab_stock")
                        )
                    }
                    if (canDailyReport) {
                        FilterChip(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            leadingIcon = {
                                Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Sales", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF1D4ED8),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("staff_tab_sales")
                        )
                    }
                    if (canEmptyIn || canDeliveries) {
                        FilterChip(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            leadingIcon = {
                                Icon(Icons.Default.PendingActions, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Pending ($activePendingCount)", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFC2410C),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("staff_tab_pending")
                        )
                    }
                    if (canActivityHistory) {
                        FilterChip(
                            selected = activeTab == 3,
                            onClick = { activeTab = 3 },
                            leadingIcon = {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Activity (${myVehicleTransactions.size})", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF7E22CE),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("staff_tab_activity")
                        )
                    }
                }
            }

            // Inline Content for Selected Section — all part of the SAME smooth vertical LazyColumn!
            when (activeTab) {
                0 -> {
                    val showVehicleProducts = (if (useDynamicFolders) openedDynamicCategory != null else selectedCategory != null) || searchQuery.isNotBlank()
                    val isDarkFolders = isDark
                    item(key = "staff_category_folders") {
                        if (useDynamicFolders) {
                            DynamicCategoryFolderGrid(
                                stats = dynamicFolderStats,
                                selectedCategoryId = selectedDynamicCategoryId,
                                onSelectCategoryId = { id ->
                                    selectedDynamicCategoryId = id
                                    selectedCategory = sortedDynamicCategories.firstOrNull { it.id == id }?.legacyEnum
                                },
                                sectionTitle = "${assignedVehicle?.name ?: "My Vehicle"} • Category Folders"
                            )
                        } else {
                            CategoryFolderGrid(
                                stats = folderStats,
                                selectedCategory = selectedCategory,
                                onSelectCategory = { selectedCategory = it },
                                sectionTitle = "${assignedVehicle?.name ?: "My Vehicle"} • Category Folders",
                                onMidnightBackground = isDarkFolders
                            )
                        }
                    }

                    // Search Bar is prominently positioned above the Date Selector at top of screen

                    if (showVehicleProducts) {
                        if (useDynamicFolders && openedDynamicCategory != null) {
                            item(key = "staff_opened_dynamic_${openedDynamicCategory.id}") {
                                OpenedDynamicCategoryFolderHeader(
                                    category = openedDynamicCategory,
                                    itemCount = filteredVehicleRows.size,
                                    subtitle = "${assignedVehicle?.name ?: "My Vehicle"} • ${filteredVehicleRows.size} products inside folder",
                                    onClose = {
                                        selectedDynamicCategoryId = null
                                        selectedCategory = null
                                    }
                                )
                            }
                        } else selectedCategory?.let { openCat ->
                            item(key = "staff_opened_folder_header_${openCat.name}") {
                                OpenedCategoryFolderHeader(
                                    category = openCat,
                                    itemCount = filteredVehicleRows.size,
                                    subtitle = "${assignedVehicle?.name ?: "My Vehicle"} • ${filteredVehicleRows.size} products inside folder",
                                    onClose = { selectedCategory = null }
                                )
                            }
                        }
                        if (filteredVehicleRows.isEmpty()) {
                            item(key = "staff_empty_search_notice") {
                                Text(
                                    text = "No matching cylinders found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        } else {
                            items(filteredVehicleRows, key = { "veh_row_${it.product.id}" }) { row ->
                                VehicleProductRowCard(row = row, canEditOpening = false)
                            }
                        }
                    }
                }

                1 -> {
                    val totalSoldSum = productSummaries.sumOf { it.totalSold }
                    val regSoldSum = productSummaries.sumOf { it.regSales }
                    val newSoldSum = productSummaries.sumOf { it.newCustSales }
                    val emptyCollSum = productSummaries.sumOf { it.custEmpty }
                    val compReplSum = productSummaries.sumOf { it.compRepl }

                    item(key = "staff_sales_period_chips") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = staffSalesDailyMode,
                                onClick = { staffSalesDailyMode = true },
                                label = { Text("Daily ($selectedDate)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandRedSecondary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("staff_sales_daily_chip")
                            )
                            FilterChip(
                                selected = !staffSalesDailyMode,
                                onClick = { staffSalesDailyMode = false },
                                label = { Text("Monthly ($activeYearMonth)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandGreenPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("staff_sales_monthly_chip")
                            )
                        }
                    }
                    item(key = "staff_sales_summary_banner") {
                        val isDarkSales = LocalIsDarkTheme.current
                        Surface(
                            color = if (isDarkSales) DarkGreenContainer else BrandGreenContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkSales) ElectricBlueBright.copy(alpha = 0.42f) else BrandGreenPrimary.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (staffSalesDailyMode) {
                                        "Daily Cylinder Sales • ${assignedVehicle?.name ?: "Vehicle"}"
                                    } else {
                                        "Monthly Cylinder Sales ($activeYearMonth) • ${assignedVehicle?.name ?: "Vehicle"}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkSales) ArcticWhite else BrandGreenOnContainer
                                )
                                Text(
                                    text = "Total Sold: $totalSoldSum (Reg $regSoldSum • New $newSoldSum)  •  Cust Empty: $emptyCollSum  •  Comp.Repl: $compReplSum",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isDarkSales) DarkGreenOnContainer else BrandGreenOnContainer
                                )
                            }
                        }
                    }
                    item(key = "staff_sales_category_folders") {
                        if (useDynamicFolders) {
                            DynamicCategoryFolderGrid(
                                stats = dynamicSalesFolderStats,
                                selectedCategoryId = selectedDynamicSalesCategoryId,
                                onSelectCategoryId = { id ->
                                    selectedDynamicSalesCategoryId = id
                                    selectedSalesCategory = sortedDynamicCategories.firstOrNull { it.id == id }?.legacyEnum
                                },
                                sectionTitle = "${assignedVehicle?.name ?: "My Vehicle"} • Sales Category Folders"
                            )
                        } else {
                            CategoryFolderGrid(
                                stats = salesFolderStats,
                                selectedCategory = selectedSalesCategory,
                                onSelectCategory = { selectedSalesCategory = it },
                                sectionTitle = "${assignedVehicle?.name ?: "My Vehicle"} • Sales Category Folders",
                                onMidnightBackground = LocalIsDarkTheme.current
                            )
                        }
                    }
                    if (productSummaries.isEmpty()) {
                        item(key = "staff_sales_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (staffSalesDailyMode) {
                                        "No cylinder sales recorded for ${assignedVehicle?.name ?: "your vehicle"} on $selectedDate."
                                    } else {
                                        "No cylinder sales recorded for ${assignedVehicle?.name ?: "your vehicle"} in $activeYearMonth."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else if ((useDynamicFolders && openedDynamicSalesCategory != null) || (!useDynamicFolders && selectedSalesCategory != null)) {
                        val openSalesLabel = openedDynamicSalesCategory?.name ?: selectedSalesCategory?.displayName.orEmpty()
                        if (useDynamicFolders && openedDynamicSalesCategory != null) {
                            item(key = "staff_sales_opened_dynamic_${openedDynamicSalesCategory.id}") {
                                OpenedDynamicCategoryFolderHeader(
                                    category = openedDynamicSalesCategory,
                                    itemCount = filteredSalesSummaries.size,
                                    subtitle = "${filteredSalesSummaries.size} products sold inside folder",
                                    onClose = {
                                        selectedDynamicSalesCategoryId = null
                                        selectedSalesCategory = null
                                    }
                                )
                            }
                        } else selectedSalesCategory?.let { openSalesCat ->
                            item(key = "staff_sales_opened_header_${openSalesCat.name}") {
                                OpenedCategoryFolderHeader(
                                    category = openSalesCat,
                                    itemCount = filteredSalesSummaries.size,
                                    subtitle = "${filteredSalesSummaries.size} products sold inside folder",
                                    onClose = { selectedSalesCategory = null }
                                )
                            }
                        }
                        if (filteredSalesSummaries.isEmpty()) {
                            item(key = "staff_sales_folder_empty") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No $openSalesLabel sales in this period.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(filteredSalesSummaries, key = { "sale_sum_${it.product.id}" }) { item ->
                                val catStyle = categoryVisualStyle(item.product.category)
                                LuxuryGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    accentGlow = catStyle.primaryColor
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.product.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = item.product.category.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = catStyle.primaryColor,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            val isDarkBadge = LocalIsDarkTheme.current
                                            Surface(
                                                color = if (isDarkBadge) ObsidianMidnight.copy(alpha = 0.72f) else BrandRedContainer,
                                                shape = RoundedCornerShape(8.dp),
                                                border = if (isDarkBadge) BorderStroke(0.8.dp, MetallicOrangeBright.copy(alpha = 0.45f)) else null
                                            ) {
                                                Text(
                                                    text = "Sold: ${item.totalSold}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDarkBadge) MetallicOrangeBright else BrandRedOnContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Recd: ${item.fullRecd}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Reg: ${item.regSales} • New: ${item.newCustSales}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Empty: ${item.custEmpty} • Repl: ${item.compRepl}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (isQrMode) {
                        item(key = "staff_return_status_qr_cta") {
                            Surface(
                                onClick = onOpenVehicleEmptyReturn,
                                shape = RoundedCornerShape(14.dp),
                                color = com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_pending_return_qr_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pending Return Status (Full & Empty)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = com.example.ui.theme.CaGasDeepBlue
                                        )
                                        Text(
                                            text = "Active store holds: ${myActiveEmptyPending.size} • Pending empty returns: $pendingEmptyReturnCount • Tap to scan QR return",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = com.example.ui.components.CaGasIcons.QrScan,
                                        contentDescription = "Open Store QR Return",
                                        tint = com.example.ui.theme.CaGasPrimaryBlue
                                    )
                                }
                            }
                        }
                    }
                    if (myActiveEmptyPending.isNotEmpty()) {
                        item(key = "staff_my_empty_pending_live_tab") {
                            StaffEmptyPendingLiveCard(
                                pendingList = myActiveEmptyPending,
                                isAdmin = false,
                                onOpenAll = onOpenPendingHoldAndAlerts
                            )
                        }
                    }
                    if (pendingCustomers.isEmpty()) {
                        item(key = "staff_pending_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No customer pending empty cylinders recorded for ${assignedVehicle?.name ?: "your vehicle"}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(pendingCustomers, key = { "pending_${it.customerName}" }) { pendingRow ->
                            PendingCustomerCard(
                                row = pendingRow,
                                onCollectEmpty = {
                                    prefillCustomerName = pendingRow.customerName
                                    prefillQuantity = pendingRow.pendingEmptyBalance.coerceAtLeast(1)
                                    activeTxType = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                                }
                            )
                        }
                    }
                }

                else -> {
                    if (myVehicleTransactions.isEmpty()) {
                        item(key = "staff_activity_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No entries recorded for ${assignedVehicle?.name ?: "your vehicle"} on $selectedDate.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(myVehicleTransactions, key = { "tx_${it.transaction.id}" }) { item ->
                            val tx = item.transaction
                            val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date(tx.timestamp))
                            LuxuryGlassCard(
                                shape = RoundedCornerShape(18.dp),
                                accentGlow = ElectricBlueBright
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${tx.type.label} • ${item.productName}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "${item.productCategory.displayName} • Recorded by ${tx.staffName} • $timeStr",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (tx.customerName.isNotBlank()) {
                                            Text(
                                                text = "Customer: ${tx.customerName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BrandRedSecondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (tx.notes.isNotBlank()) {
                                            Text(
                                                text = "Note: ${tx.notes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    val isDarkQty = LocalIsDarkTheme.current
                                    Surface(
                                        color = if (isDarkQty) ObsidianMidnight.copy(alpha = 0.72f) else BrandGreenContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        border = if (isDarkQty) BorderStroke(0.8.dp, ElectricBlueBright.copy(alpha = 0.45f)) else null
                                    ) {
                                        Text(
                                            text = "×${tx.quantity}",
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkQty) ElectricBlueGlow else BrandGreenOnContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Comfortable bottom breathing room so floating calculator never overlaps last card
            item(key = "staff_bottom_spacer") {
                Spacer(Modifier.height(76.dp))
            }
        }
    }

    val isPurchaseEntryType = activeTxType == TransactionType.STORE_PURCHASE_FULL ||
        activeTxType == TransactionType.STORE_PURCHASE_EMPTY
    if (activeTxType != null && (assignedVehicle != null || isPurchaseEntryType)) {
        val type = activeTxType!!
        val showCust = type == TransactionType.VEHICLE_CUSTOMER_SALE ||
            type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE ||
            type == TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE ||
            type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER ||
            type == TransactionType.CUSTOMER_EMPTY_PENDING_ADD
        val requireCust = type == TransactionType.CUSTOMER_EMPTY_PENDING_ADD
        val dialogVehicle = if (isPurchaseEntryType) null else assignedVehicle

        TransactionEntryDialog(
            title = if (isPurchaseEntryType) {
                "Assigned Purchase Entry — ${type.label}"
            } else {
                "${assignedVehicle?.name ?: "Vehicle"} — ${type.label}"
            },
            transactionType = type,
            products = products,
            fixedVehicle = dialogVehicle,
            requireVehicleSelection = false,
            showPurchaseCompanyField = isPurchaseEntryType,
            showCustomerNameField = showCust,
            requireCustomerName = requireCust,
            recentCustomerNames = recentCustomerNames,
            initialCustomerName = prefillCustomerName,
            initialQuantity = prefillQuantity,
            showEmptyCollectedNowField = (type == TransactionType.VEHICLE_CUSTOMER_SALE),
            availableStockHint = { prodId, _ ->
                if (isPurchaseEntryType) {
                    val sRow = storeRows.firstOrNull { it.product.id == prodId }
                    "Store Full: ${sRow?.storeFullBalance ?: 0}  |  Store Empty: ${sRow?.storeEmptyBalance ?: 0}"
                } else {
                    val vRow = vehicleRows.firstOrNull { it.product.id == prodId }
                    when (type) {
                        TransactionType.VEHICLE_FULL_RECEIVED ->
                            "Receive Full from Main Store  |  Current Vehicle Full: ${vRow?.fullBalance ?: 0}"
                        TransactionType.VEHICLE_FULL_RETURN_TO_STORE ->
                            "Return Full to Main Store  |  Vehicle Full Available: ${vRow?.fullBalance ?: 0}"
                        TransactionType.VEHICLE_CUSTOMER_SALE,
                        TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
                        TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE ->
                            "Vehicle Full Available: ${vRow?.fullBalance ?: 0}  |  Empty: ${vRow?.emptyBalance ?: 0}"
                        TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE ->
                            "Vehicle Empty Available: ${vRow?.emptyBalance ?: 0}"
                        TransactionType.CUSTOMER_EMPTY_PENDING_ADD ->
                            "Records opening / missed customer pending empty cylinders"
                        else -> "Vehicle Empty Balance: ${vRow?.emptyBalance ?: 0}"
                    }
                }
            },
            liveCalculationPreview = { prodId, _, qty, empNow ->
                if (isPurchaseEntryType) {
                    val sRow = storeRows.firstOrNull { it.product.id == prodId }
                    if (sRow == null || qty <= 0) null
                    else "Store Full: ${sRow.storeFullBalance} -> ${sRow.storeFullBalance + qty}"
                } else {
                    val vRow = vehicleRows.firstOrNull { it.product.id == prodId }
                    if (vRow == null || qty <= 0) null
                    else when (type) {
                        TransactionType.VEHICLE_FULL_RECEIVED ->
                            "Vehicle Full: ${vRow.fullBalance} -> ${vRow.fullBalance + qty}"
                        TransactionType.VEHICLE_FULL_RETURN_TO_STORE ->
                            "Full Return to Store: Veh Full ${vRow.fullBalance} -> ${vRow.fullBalance - qty}"
                        TransactionType.VEHICLE_CUSTOMER_SALE ->
                            "Veh Full: ${vRow.fullBalance} -> ${vRow.fullBalance - qty}  |  Veh Empty: ${vRow.emptyBalance} -> ${vRow.emptyBalance + empNow}"
                        TransactionType.VEHICLE_NEW_CUSTOMER_SALE ->
                            "New Cust Full Set: Veh Full ${vRow.fullBalance} -> ${vRow.fullBalance - qty}  |  Overall Store/Company -$qty  |  Empty Not Coming (Pending: 0)"
                        TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE ->
                            "Complaint Swap: Full ${vRow.fullBalance} -> ${vRow.fullBalance - qty}  |  Empty ${vRow.emptyBalance} -> ${vRow.emptyBalance + qty}"
                        TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER ->
                            "Veh Empty: ${vRow.emptyBalance} -> ${vRow.emptyBalance + qty}  |  Pending -$qty"
                        TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE ->
                            "Veh Empty: ${vRow.emptyBalance} -> ${vRow.emptyBalance - qty}"
                        TransactionType.CUSTOMER_EMPTY_PENDING_ADD ->
                            "Customer Empty Pending: +$qty"
                        else -> null
                    }
                }
            },
            onDismiss = { activeTxType = null },
            onConfirmBatch = { _, items, notes, company, custName ->
                onRecordBatchTransactions(type, items, dialogVehicle?.id, notes, company, custName)
            },
            onConfirm = { prodId, _, qty, notes, _, custName, empNow ->
                onRecordTransaction(type, prodId, dialogVehicle?.id, qty, notes, custName, empNow)
            }
        )
    }

    if (showCustomerChangeDialog && assignedVehicle != null) {
        CustomerProductChangeDialog(
            vehicle = assignedVehicle,
            products = products,
            vehicleRows = vehicleRows,
            recentCustomerNames = recentCustomerNames,
            onDismiss = { showCustomerChangeDialog = false },
            onConfirmMulti = { mode, retItems, givItems, custName, notes ->
                onRecordMultiCustomerProductChange(mode, retItems, givItems, assignedVehicle.id, custName, notes)
            },
            onConfirm = { mode, retProdId, givProdId, qty, custName, notes ->
                onRecordCustomerProductChange(mode, retProdId, givProdId, assignedVehicle.id, qty, custName, notes)
            }
        )
    }

    if (showVehicleTransferDialog && assignedVehicle != null) {
        VehicleTransferDialog(
            sourceVehicle = assignedVehicle,
            allVehicles = allVehicles,
            products = products,
            sourceVehicleRows = vehicleRows,
            onDismiss = { showVehicleTransferDialog = false },
            onConfirmTransfer = { targetId, prodId, fullQty, emptyQty, extraFullQty, extraEmptyQty, notes ->
                onTransferBetweenVehicles(
                    assignedVehicle.id,
                    targetId,
                    prodId,
                    fullQty,
                    emptyQty,
                    extraFullQty,
                    extraEmptyQty,
                    notes
                )
            }
        )
    }

    if (showAutoSessionDialog) {
        AlertDialog(
            onDismissRequest = { showAutoSessionDialog = false },
            title = { Text("Staff Auto-Login & Auto-Logout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Login (One-Time PIN)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Remember ${staffUser.displayName} when reopening app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoLoginEnabled,
                            onCheckedChange = onAutoLoginChanged
                        )
                    }
                    Text("Auto-Logout Lock", style = MaterialTheme.typography.labelLarge)
                    AutoLogoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = autoLogoutMode == mode,
                            onClick = { onAutoLogoutModeChanged(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAutoSessionDialog = false }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAutoSessionDialog = false
                    onLogout()
                }) { Text("Lock Now") }
            }
        )
    }
    }
}

@Composable
private fun StaffBigActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    isLocked: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveColor = if (isLocked) Color(0xFF475569) else containerColor
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = effectiveColor,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = if (isLocked) 0.28f else 0.42f), effectiveColor.copy(alpha = 0.4f))
            )
        ),
        shadowElevation = if (isLocked) 2.dp else 6.dp,
        modifier = modifier
            .luxuryTapScale()
            .heightIn(min = 74.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            effectiveColor.copy(alpha = 0.96f),
                            effectiveColor.copy(alpha = 0.80f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else icon,
                            contentDescription = if (isLocked) "Admin Only Locked" else null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 17.sp,
                        maxLines = 3,
                        softWrap = true
                    )
                    if (isLocked) {
                        Text(
                            text = "Admin Only",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
