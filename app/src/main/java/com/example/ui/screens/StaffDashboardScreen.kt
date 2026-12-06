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
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Search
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
    pendingEmptyReturnCount: Int = 0,
    staffQrBatches: List<com.example.data.local.StaffQrBatchEntryEntity> = emptyList(),
    onLogout: () -> Unit
) {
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

            // Extra-large full-width 3D Royal Blue QR SCAN Hero Button at top of Staff Home Screen
            if (canUseQrScanner) {
                item(key = "staff_hero_main_qr_scan") {
                    val todayBatchCount = staffQrBatches.count { it.businessDate == selectedDate }
                    val pendingBatchCount = staffQrBatches.count {
                        it.parsedSyncStatus == com.example.data.local.StaffQrBatchSyncStatus.PENDING ||
                            it.parsedSyncStatus == com.example.data.local.StaffQrBatchSyncStatus.FAILED
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                    ) {
                        // Simple 3D depth rim beneath the button
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .padding(top = 6.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = com.example.ui.theme.MidnightNavyBrand
                        ) {}
                        Surface(
                            onClick = onOpenSimpleQrScanner,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(82.dp)
                                .testTag("staff_main_qr_scan_button"),
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.5.dp, ElectricBlueGlow.copy(alpha = 0.85f)),
                            shadowElevation = 8.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                com.example.ui.theme.RoyalBluePrimary,
                                                RoyalElectricBlue,
                                                ElectricBlueBright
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
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.QrCodeScanner,
                                                contentDescription = "QR Scan",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .padding(12.dp)
                                                    .size(34.dp)
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "QR SMART SCAN",
                                                color = Color.White,
                                                fontSize = 23.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 1.2.sp
                                            )
                                            Text(
                                                text = buildString {
                                                    append(
                                                        if (pendingBatchCount > 0) {
                                                            "$todayBatchCount today • $pendingBatchCount pending sync"
                                                        } else {
                                                            "One-tap live camera QR & barcode scan"
                                                        }
                                                    )
                                                    append(if (isManualStockUnlocked) " • Manual: UNLOCKED" else " • Manual: LOCKED")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.92f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open QR Scanner",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dedicated Staff Smart QR Vehicle-to-Vehicle Transfer Shortcut (QR Scan Only)
            if (canVehicleTransferQr) {
                item(key = "staff_vehicle_qr_transfer_shortcut") {
                    Surface(
                        onClick = onOpenVehicleQrTransfer,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.5.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_open_vehicle_qr_transfer")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                    color = RoyalElectricBlue.copy(alpha = 0.14f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = "Vehicle Stock Transfer QR",
                                            tint = RoyalElectricBlue,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "VEHICLE STOCK TRANSFER (QR)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) Color.White else com.example.ui.theme.MidnightNavyBrand
                                    )
                                    Text(
                                        text = "Scan Full & Empty cylinders between vehicles • Auto stock update",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDark) Color.White.copy(alpha = 0.78f) else com.example.ui.theme.DarkSlateSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Vehicle Stock Transfer",
                                tint = RoyalElectricBlue
                            )
                        }
                    }
                }
            }

            // Dedicated Staff Vehicle -> Store Empty Cylinder Return Shortcut (EMPTY QR Scan Only)
            if (canUseQrScanner) {
                item(key = "staff_vehicle_empty_return_shortcut") {
                    Surface(
                        onClick = onOpenVehicleEmptyReturn,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.5.dp, MetallicOrange.copy(alpha = 0.55f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_open_vehicle_empty_return")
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
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MetallicOrange.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalShipping,
                                        contentDescription = "Vehicle to Store Empty Return",
                                        tint = MetallicOrange,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (pendingEmptyReturnCount > 0)
                                            "VEHICLE → STORE EMPTY RETURN ($pendingEmptyReturnCount PENDING)"
                                        else
                                            "VEHICLE → STORE EMPTY RETURN",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) Color.White else com.example.ui.theme.MidnightNavyBrand
                                    )
                                    Text(
                                        text = "Scan EMPTY cylinder QR codes to return to Store • Auto vehicle stock",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDark) Color.White.copy(alpha = 0.78f) else com.example.ui.theme.DarkSlateSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Vehicle to Store Empty Return",
                                tint = MetallicOrange
                            )
                        }
                    }
                }
            }

            // Clean Staff Home Shortcuts (showing only Admin-authorized functions)
            val showVehicleStockShortcut = canViewVehicleStock
            val showTodaysEntriesShortcut = canDeliveries || canFullOut || canEmptyIn || canUseQrScanner
            val showTxHistoryShortcut = canActivityHistory || canExchangeHistory
            val showMyActivityShortcut = canActivityHistory || canDailyReport
            if (showVehicleStockShortcut || showTodaysEntriesShortcut || showTxHistoryShortcut || showMyActivityShortcut) {
                item(key = "staff_home_shortcuts_grid") {
                    val todayBatchCount = staffQrBatches.count { it.businessDate == selectedDate }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_home_shortcuts_grid"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showVehicleStockShortcut || showTodaysEntriesShortcut) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (showVehicleStockShortcut) {
                                    Surface(
                                        onClick = { activeTab = 0 },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isDark) ObsidianElevated else Color.White,
                                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.25f)),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 58.dp)
                                            .testTag("staff_shortcut_vehicle_stock")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PropaneTank,
                                                contentDescription = "My Vehicle Stock",
                                                tint = RoyalElectricBlue,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "My Vehicle Stock",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "${closingFull}F / ${closingEmpty}E",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                if (showTodaysEntriesShortcut) {
                                    Surface(
                                        onClick = { activeTab = 1 },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isDark) ObsidianElevated else Color.White,
                                        border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.25f)),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 58.dp)
                                            .testTag("staff_shortcut_todays_entries")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ReceiptLong,
                                                contentDescription = "Today's Entries",
                                                tint = ElectricBlueBright,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Today's Entries",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "$todayBatchCount QR • ${myVehicleTransactions.size} Tx",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (showTxHistoryShortcut || showMyActivityShortcut) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (showTxHistoryShortcut) {
                                    Surface(
                                        onClick = { activeTab = 1 },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isDark) ObsidianElevated else Color.White,
                                        border = BorderStroke(1.dp, BrandGreenPrimary.copy(alpha = 0.25f)),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 58.dp)
                                            .testTag("staff_shortcut_tx_history")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = "Transaction History",
                                                tint = BrandGreenPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Transaction History",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "${staffQrBatches.size} QR batches",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                if (showMyActivityShortcut) {
                                    Surface(
                                        onClick = onOpenStaffOperations,
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isDark) ObsidianElevated else Color.White,
                                        border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.25f)),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 58.dp)
                                            .testTag("staff_shortcut_my_activity")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.TrendingUp,
                                                contentDescription = "My Activity",
                                                tint = MetallicOrange,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "My Activity",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "Shift & duty log",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "staff_search_box_top") {
                com.example.ui.components.QuickItemSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Quick Item Search in my vehicle (name, code, ID, size, PCS, M)...",
                    testTag = "staff_search_field",
                    clearTestTag = "staff_search_clear_button"
                )
            }

            // Clean Staff Core Quick Operations Grid (Authorized normal business entries — zero QR forcing)
            item(key = "staff_simplified_quick_operations") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_simplified_quick_actions"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "STAFF QUICK OPERATIONS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ElectricBlueGlow else com.example.ui.theme.MidnightNavyBrand
                    )
                    if (canFullOut || canDeliveries) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canDeliveries) {
                                OutlinedButton(
                                    onClick = {
                                        prefillCustomerName = ""
                                        prefillQuantity = 1
                                        activeTxType = TransactionType.VEHICLE_FULL_RECEIVED
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_quick_receive_full")
                                ) {
                                    Text("Receive Full", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (canFullOut) {
                                Button(
                                    onClick = {
                                        prefillCustomerName = ""
                                        prefillQuantity = 1
                                        activeTxType = TransactionType.VEHICLE_CUSTOMER_SALE
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_quick_customer_sale")
                                ) {
                                    Text("Customer Sale", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (canSmartExchange || canLpgExchange || canEmptyIn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canSmartExchange || canLpgExchange) {
                                OutlinedButton(
                                    onClick = onOpenSmartExchange,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_quick_cylinder_exchange")
                                ) {
                                    Text("Cylinder Exchange", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (canEmptyIn) {
                                OutlinedButton(
                                    onClick = {
                                        prefillCustomerName = ""
                                        prefillQuantity = 1
                                        activeTxType = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("staff_quick_empty_return")
                                ) {
                                    Text("Empty Return", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (canPurchaseEntry) {
                        Button(
                            onClick = {
                                prefillCustomerName = ""
                                prefillQuantity = 1
                                activeTxType = TransactionType.STORE_PURCHASE_FULL
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("staff_quick_purchase_entry")
                        ) {
                            Text("Purchase Entry (Assigned)", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canActivityHistory) {
                            OutlinedButton(
                                onClick = { activeTab = 1 },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_quick_my_transactions")
                            ) {
                                Text("My Transactions (${myVehicleTransactions.size})", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        if (canViewVehicleStock && assignedVehicle != null) {
                            OutlinedButton(
                                onClick = { activeTab = 0 },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_quick_my_vehicle_stock")
                            ) {
                                Text("My Vehicle (${closingFull}F/${closingEmpty}E)", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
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
                        accentColor = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                        containerColor = if (isDark) ObsidianElevated else ElectricBlueSoft,
                        onContainerColor = if (isDark) ElectricBlueGlow else ElectricBlueOnSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "MY VEHICLE EMPTY",
                        value = closingEmpty.toString(),
                        subtitle = "Cust $totalCustEmpty • Ret $totalRetEmpty",
                        icon = Icons.Default.Recycling,
                        accentColor = if (isDark) MetallicOrangeBright else MetallicOrange,
                        containerColor = if (isDark) Color(0xFF3A1A0B) else MetallicOrangeSoft,
                        onContainerColor = if (isDark) MetallicOrangeBright else MetallicOrangeOnSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            }

            // Module 3, 4, 5, 7 & 9: Smart Staff Operations Strip (dynamically ordered & toggled by dashboardConfig)
            item(key = "staff_smart_ops_next_update_strip") {
                val stripWidgets = remember(dashboardConfig) {
                    val order = dashboardConfig?.orderedWidgets ?: com.example.data.repository.DashboardWidgetId.defaultStaffOrder
                    order.filter {
                        it == com.example.data.repository.DashboardWidgetId.STAFF_TODAY_ATTENDANCE ||
                            it == com.example.data.repository.DashboardWidgetId.STAFF_LIVE_LOCATION ||
                            it == com.example.data.repository.DashboardWidgetId.STAFF_EMPTY_PENDING
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    stripWidgets.forEach { widgetId ->
                        when (widgetId) {
                            com.example.data.repository.DashboardWidgetId.STAFF_TODAY_ATTENDANCE -> {
                                if (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.STAFF_TODAY_ATTENDANCE)) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("staff_today_attendance_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = com.example.i18n.tr(com.example.i18n.StrKey.ATTENDANCE_TITLE),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                    Text(
                                                        text = todayAttendance?.statusLabel() ?: "Not Punched In",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RoyalElectricBlue,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        onClick = onOpenStaffOperations,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.testTag("staff_open_operations_hub")
                                                    ) {
                                                        Text("Ops & Transfers", fontWeight = FontWeight.Bold)
                                                    }
                                                    OutlinedButton(
                                                        onClick = onOpenCustomizeDashboard,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.testTag("staff_customize_dashboard_btn")
                                                    ) {
                                                        Text(com.example.i18n.tr(com.example.i18n.StrKey.CUSTOMIZE_EDIT), fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            if (nextAttendanceStep != null) {
                                                Button(
                                                    onClick = { onExecuteAttendanceStep(nextAttendanceStep) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("staff_next_attendance_action_btn")
                                                ) {
                                                    Text(
                                                        text = "${com.example.i18n.tr(com.example.i18n.StrKey.ATTENDANCE_NEXT_ACTION)}: ${com.example.i18n.tr(nextAttendanceStep.strKey)}",
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            com.example.data.repository.DashboardWidgetId.STAFF_LIVE_LOCATION -> {
                                if (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.STAFF_LIVE_LOCATION)) {
                                    val isSharing = myTrackingSession?.isActive == true
                                    val gpsAccent = when {
                                        !hasGpsPermission -> BrandRedSecondary
                                        isSharing -> BrandGreenPrimary
                                        else -> Color(0xFF64748B)
                                    }
                                    Surface(
                                        onClick = onOpenLiveGpsStatus,
                                        shape = RoundedCornerShape(16.dp),
                                        color = gpsAccent.copy(alpha = 0.10f),
                                        border = BorderStroke(1.dp, gpsAccent.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("staff_live_location_status_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isSharing && hasGpsPermission) {
                                                        com.example.i18n.tr(com.example.i18n.StrKey.GPS_DUTY_SHARING_ACTIVE)
                                                    } else {
                                                        com.example.i18n.tr(com.example.i18n.StrKey.GPS_DUTY_SHARING_STOPPED)
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = gpsAccent
                                                )
                                                Text(
                                                    text = com.example.i18n.tr(com.example.i18n.StrKey.GPS_PRIVACY_NOTICE_BODY),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (!hasGpsPermission) {
                                                TextButton(
                                                    onClick = onRequestGpsPermission,
                                                    modifier = Modifier.testTag("staff_enable_gps_permission_btn")
                                                ) {
                                                    Text(
                                                        text = com.example.i18n.tr(com.example.i18n.StrKey.GPS_ENABLE_PERMISSION),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = BrandRedSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            com.example.data.repository.DashboardWidgetId.STAFF_EMPTY_PENDING -> {
                                if ((dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.STAFF_EMPTY_PENDING)) &&
                                    (brandEmptyPending.isNotEmpty() || activeSadReminders.isNotEmpty())
                                ) {
                                    com.example.ui.components.SadEmptyCylinderReminderCard(
                                        pendingSummaries = brandEmptyPending,
                                        activeReminders = activeSadReminders,
                                        onOpenPendingRecord = onOpenSmartExchange
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }

            if (staffPersonalCoins != null && (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.STAFF_BONUS_COINS))) {
                item(key = "staff_my_coins_rewards_card") {
                    com.example.ui.components.StaffMyCoinsCard(
                        summary = staffPersonalCoins,
                        ownTransactions = staffOwnCoinTransactions,
                        ownLedgerEntries = staffOwnCoinLedger
                    )
                }
            }

            item(key = "staff_emergency_and_hold_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenEmergencyOrders,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("staff_open_emergency_orders")
                    ) {
                        Text("Emergency & Duty", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenPendingHoldAndAlerts,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("staff_open_pending_hold")
                    ) {
                        Text("Pending Hold", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenAiAssistant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("staff_open_ai_assistant")
                    ) {
                        Text("AI Help", fontWeight = FontWeight.ExtraBold, maxLines = 1, color = RoyalElectricBlue)
                    }
                }
            }

            item(key = "staff_enterprise_4_hub_entry") {
                Surface(
                    onClick = onOpenEnterpriseHub,
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) Color(0xFF0F2238) else Color(0xFFF0F7FF),
                    border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_enterprise_4_hub_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = "Customer Orders and Billing",
                            tint = RoyalElectricBlue,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Customers, Orders & UAE VAT Billing",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enterprise 4.0 • Customer 360°, Delivery Orders & Invoices",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Open Enterprise Hub",
                            tint = RoyalElectricBlue
                        )
                    }
                }
            }


            // Dedicated JINU – REFILLING Folder (visible specifically to Staff JINU)
            if (com.example.data.repository.QrSmartWorkflowCoordinator.canAccessJinuRefilling(staffUser)) {
                item(key = "staff_jinu_refilling_card") {
                    Surface(
                        onClick = onOpenJinuRefilling,
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0xFF1A2210) else Color(0xFFF0FDF4),
                        border = BorderStroke(1.5.dp, BrandGreenPrimary),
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
                                    text = "JINU – REFILLING",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BrandGreenPrimary
                                )
                                Text(
                                    text = "Take Empty for Refill • Return Refilled Full to Store • Pending: $jinuPendingCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "Open JINU Refilling", tint = BrandGreenPrimary)
                        }
                    }
                }
            }

            // C&A Smart Exchange Visual QR-First Hero Card (Smart Batch QR removed from Dashboard only)
            item(key = "staff_smart_qr_tools") {
                val staffVoice = rememberStaffVoiceGuidance()
                var staffVoiceOn by remember { mutableStateOf(false) }
                var staffGuideLang by remember { mutableStateOf(StaffGuideLanguage.ENGLISH) }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Quick Accessibility Bar: 6 Languages (EN / TA / ML / AR / PS / HI) + Customize + Optional Voice Guidance
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = staffGuideLang == StaffGuideLanguage.ENGLISH,
                            onClick = {
                                staffGuideLang = StaffGuideLanguage.ENGLISH
                                onSelectLanguage(com.example.i18n.AppLanguage.ENGLISH)
                            },
                            label = { Text("English", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("staff_lang_en_chip")
                        )
                        FilterChip(
                            selected = staffGuideLang == StaffGuideLanguage.TAMIL,
                            onClick = {
                                staffGuideLang = StaffGuideLanguage.TAMIL
                                onSelectLanguage(com.example.i18n.AppLanguage.TAMIL)
                            },
                            label = { Text("தமிழ்", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("staff_lang_ta_chip")
                        )
                        com.example.ui.components.LanguageSelectorPill(
                            currentLanguage = activeLanguage,
                            onSelectLanguage = onSelectLanguage,
                            testTag = "staff_language_selector"
                        )
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = {
                                val next = !staffVoiceOn
                                staffVoiceOn = next
                                if (next) {
                                    staffVoice.speak(StaffVoicePrompt.SCAN_CYLINDER, staffGuideLang, enabled = true)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (staffVoiceOn) BrandGreenPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (staffVoiceOn) BrandGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("staff_voice_guide_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (staffVoiceOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = if (staffVoiceOn) "Voice Guide On" else "Voice Guide Off",
                                    tint = if (staffVoiceOn) BrandGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (staffGuideLang == StaffGuideLanguage.TAMIL) {
                                        if (staffVoiceOn) "குரல் ON" else "குரல்"
                                    } else {
                                        if (staffVoiceOn) "Voice ON" else "Voice"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (staffVoiceOn) BrandGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Prominent Large-Icon C&A SMART EXCHANGE Hero Card
                    Surface(
                        onClick = {
                            staffVoice.speak(StaffVoicePrompt.SCAN_CYLINDER, staffGuideLang, enabled = staffVoiceOn)
                            onOpenSmartExchange()
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = BrandGreenPrimary,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_open_smart_exchange")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.size(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = "Open C&A Smart Exchange",
                                        tint = Color.White,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (staffGuideLang == StaffGuideLanguage.TAMIL) {
                                        "C&A ஸ்மார்ட் எக்ஸ்சேஞ்ச்"
                                    } else {
                                        "C&A SMART EXCHANGE"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (staffGuideLang == StaffGuideLanguage.TAMIL) {
                                        "முழு + காலி + நிலுவை ($customerEmptyPendingCount) • எக்ஸ்சேஞ்ச்"
                                    } else {
                                        "Full + Empty + Pending ($customerEmptyPendingCount) • Cylinder Exchange"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Smart Exchange",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenOldEmptyCollector,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("staff_open_old_empty_collector")
                        ) {
                            Text(
                                text = if (staffGuideLang == StaffGuideLanguage.TAMIL) "பழைய காலி" else "Old Empty Collect",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenQrReplacementAndPending,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("staff_open_qr_replace_pending")
                        ) {
                            Text(
                                text = if (staffGuideLang == StaffGuideLanguage.TAMIL) "நிலுவை ($customerEmptyPendingCount)" else "Pending ($customerEmptyPendingCount)",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Staff Live Own Vehicle Empty Cylinder Pending (Store Receive Pending) Card
            item(key = "staff_my_empty_pending_live") {
                StaffEmptyPendingLiveCard(
                    pendingList = myActiveEmptyPending,
                    isAdmin = false,
                    onOpenAll = onOpenPendingHoldAndAlerts
                )
            }

            // Quick Cylinder Entries Card — Normal Authorized Staff Vehicle Operations (No Admin PIN lock)
            item(key = "staff_quick_actions") {
                LuxuryGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    accentGlow = RoyalElectricBlue
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LuxurySectionHeader(
                            eyebrow = "VEHICLE OPERATIONS • NORMAL TRANSACTION FORMS",
                            title = "Quick Cylinder Entries",
                            accentColor = RoyalElectricBlue
                        )

                        Spacer(Modifier.height(2.dp))
                        if (canDeliveries || canFullOut) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canDeliveries) {
                                    StaffBigActionButton(
                                        label = "Receive Full\nfrom Store",
                                        icon = Icons.AutoMirrored.Filled.Input,
                                        containerColor = Color(0xFF0F766E),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_FULL_RECEIVED
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_receive_full")
                                    )
                                }
                                if (canFullOut) {
                                    StaffBigActionButton(
                                        label = "Customer\nSale",
                                        icon = Icons.Default.Sell,
                                        containerColor = Color(0xFFDC2626),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_CUSTOMER_SALE
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_customer_sale")
                                    )
                                }
                            }
                        }
                        if (canEmptyIn || canDeliveries) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canEmptyIn) {
                                    StaffBigActionButton(
                                        label = "Empty Recd\n(Customer)",
                                        icon = Icons.Default.Recycling,
                                        containerColor = Color(0xFF1D4ED8),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_empty_customer")
                                    )
                                }
                                if (canDeliveries) {
                                    StaffBigActionButton(
                                        label = "Return Empty\nto Store",
                                        icon = Icons.Default.Output,
                                        containerColor = Color(0xFFC2410C),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_return_empty")
                                    )
                                }
                            }
                        }
                        if (canFullOut || canDeliveries) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canFullOut) {
                                    StaffBigActionButton(
                                        label = "New Cust\nFull Set",
                                        icon = Icons.Default.PersonAddAlt1,
                                        containerColor = Color(0xFF4338CA),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_NEW_CUSTOMER_SALE
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_new_customer_sale")
                                    )
                                }
                                if (canDeliveries) {
                                    StaffBigActionButton(
                                        label = "Complaint\nReplace",
                                        icon = Icons.Default.SwapHoriz,
                                        containerColor = Color(0xFF7E22CE),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_complaint_replace")
                                    )
                                }
                            }
                        }
                        if (canFullReturnToStore || canCustomerExchange) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canFullReturnToStore) {
                                    StaffBigActionButton(
                                        label = "Full Return\nto Store",
                                        icon = Icons.Default.Output,
                                        containerColor = Color(0xFF047857),
                                        isLocked = false,
                                        onClick = {
                                            prefillCustomerName = ""
                                            prefillQuantity = 1
                                            activeTxType = TransactionType.VEHICLE_FULL_RETURN_TO_STORE
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_return_full")
                                    )
                                }
                                if (canCustomerExchange) {
                                    StaffBigActionButton(
                                        label = "Customer Change\n(Full / Empty)",
                                        icon = Icons.Default.SwapHoriz,
                                        containerColor = Color(0xFF9333EA),
                                        isLocked = false,
                                        onClick = {
                                            showCustomerChangeDialog = true
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_customer_change")
                                    )
                                }
                            }
                        }
                        if (canLpgExchange || canIndustrialDelivery || canExchangeHistory) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canLpgExchange || canIndustrialDelivery) {
                                    StaffBigActionButton(
                                        label = "LPG & Industrial Gas\nExchange Empty",
                                        icon = Icons.Default.SwapHoriz,
                                        containerColor = MetallicOrange,
                                        isLocked = false,
                                        onClick = onOpenDifferentGasReturn,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_different_gas_return")
                                    )
                                }
                                if (canExchangeHistory) {
                                    StaffBigActionButton(
                                        label = "Exchange\nHistory",
                                        icon = Icons.Default.History,
                                        containerColor = RoyalElectricBlue,
                                        isLocked = false,
                                        onClick = onOpenReturnHistory,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("staff_action_return_history")
                                    )
                                }
                            }
                        }
                        if (canDeliveries && assignedVehicle != null && allVehicles.any { it.id != assignedVehicle.id }) {
                            Button(
                                onClick = { showVehicleTransferDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("staff_action_vehicle_transfer")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CompareArrows,
                                    contentDescription = "Vehicle Transfer",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Vehicle → Vehicle Transfer (Full & Empty)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Staff Duty Attendance 4-Stage Punch Card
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
                    item(key = "staff_add_pending_btn") {
                        Button(
                            onClick = {
                                prefillCustomerName = ""
                                prefillQuantity = 1
                                activeTxType = TransactionType.CUSTOMER_EMPTY_PENDING_ADD
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_add_pending_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Customer Pending Empty")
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
