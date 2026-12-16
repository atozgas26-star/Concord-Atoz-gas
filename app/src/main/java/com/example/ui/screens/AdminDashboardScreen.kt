package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Security
import com.example.ui.components.AnimatedStockStatusBadge
import com.example.ui.components.ArabVsEmiratesTrackingCard
import com.example.ui.components.CylinderStockStatus
import com.example.ui.components.PremiumBlueBackdrop
import com.example.ui.components.PremiumDashboardKpiCard
import com.example.ui.components.PremiumQuickActionButton
import com.example.ui.components.classifyCylinderStockStatus
import com.example.ui.components.estimateStockValuationAed
import com.example.ui.components.formatAedAmount
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SkyBlueSecondary
import com.example.ui.theme.StatusAvailableGreen
import com.example.ui.theme.StatusFastMovingPurple
import com.example.ui.theme.StatusLowOrange
import com.example.ui.theme.StatusOutRed
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.ManualStockPermissionEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.PendingStoreTransferEntity
import com.example.data.local.ProductEntity
import com.example.data.local.RegisteredDeviceEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AutomatedStockSummary
import com.example.data.model.DashboardSummary
import com.example.data.model.IndustrialGasAnalyticsEngine
import com.example.data.model.IndustrialSalesPeriod
import com.example.data.model.LowStockAlertState
import com.example.data.model.UserRole
import com.example.data.remote.WorkspaceConnectionState
import com.example.notifications.StaffLoginNotificationItem
import com.example.ui.components.AdminDailyWorkHoursCard
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.AutomatedLiveStockCard
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.EnterpriseCompactNavTile
import com.example.ui.components.EnterpriseExpandableSection
import com.example.ui.components.ExecutiveOverviewKpiTile
import com.example.ui.components.IndustrialGasSalesTrendsSection
import com.example.ui.components.LiveIndustrialGasInventorySection
import com.example.ui.components.OwnerExecutiveDashboardSection
import com.example.ui.components.StaffEmptyPendingLiveCard
import com.example.ui.components.rememberSingleAccordionState
import com.example.update.AppUpdateStatus
import com.example.update.AppUpdateUiState
import com.example.data.model.CompanyStockRow
import com.example.data.model.StoreStockRow
import com.example.ui.components.CurrentInventoryTotalsCard
import com.example.ui.components.DashboardInsideOutsideFolderCard
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.EditTransactionDialog
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.HeaderBellIconButton
import com.example.ui.components.HeaderChatIconButton
import com.example.ui.components.HeaderUpdateIconButton
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.LuxurySectionReveal
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Output
import com.example.ui.components.PendingDeliveriesSummaryCard
import com.example.ui.components.PendingStoreTransferCard
import com.example.ui.components.Premium3DBlueCard
import com.example.ui.components.RecentStoreActivityCard
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.StockPill
import com.example.ui.components.corporateTimeGreeting
import com.example.ui.components.luxuryTapScale
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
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
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueOnSoft
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.CategoryEmeraldGreen
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.CategoryVioletBlue
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.MetallicOrangeSoft
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SlateContainer
import com.example.ui.theme.SlateOnContainer
import com.example.ui.theme.SlateTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    adminName: String,
    selectedDate: String,
    summary: DashboardSummary?,
    storeRows: List<StoreStockRow> = emptyList(),
    companyStockRows: List<CompanyStockRow> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    pendingCustomerCount: Int = 0,
    totalPendingEmptyCount: Int = 0,
    lowStockAlert: LowStockAlertState = LowStockAlertState(),
    isReadOnly: Boolean = false,
    viewerRole: UserRole = if (isReadOnly) UserRole.OWNER_VIEW else UserRole.ADMIN,
    supervisorPermissions: Set<com.example.data.model.SupervisorPermission> = emptySet(),
    onAuditSupervisorAction: (actionType: String, target: String, details: String, authorized: Boolean) -> Unit = { _, _, _, _ -> },
    staffLoginNotifications: List<StaffLoginNotificationItem> = emptyList(),
    latestStaffLoginBanner: StaffLoginNotificationItem? = null,
    onDismissStaffLoginBanner: () -> Unit = {},
    darkModeEnabled: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onOpenAppUpdate: () -> Unit = {},
    onOpenAppUpdateBanner: () -> Unit = onOpenAppUpdate,
    onDismissAppUpdateBanner: () -> Unit = {},
    onDateSelected: (String) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenVehicles: () -> Unit,
    onOpenVehicleDetail: (Long) -> Unit,
    onOpenReports: () -> Unit,
    onOpenWorkHoursReport: () -> Unit = onOpenReports,
    users: List<UserAccountEntity> = emptyList(),
    vehicles: List<VehicleEntity> = emptyList(),
    todayAttendance: List<StaffAttendanceEntity> = emptyList(),
    pendingStoreTransfers: List<PendingStoreTransferEntity> = emptyList(),
    unreadNotificationCount: Int = 0,
    unreadChatCount: Int = 0,
    onOpenNotificationsBell: () -> Unit = {},
    onOpenTeamChat: () -> Unit = {},
    onApproveStoreTransfer: (Long) -> Unit = {},
    onRejectStoreTransfer: (Long) -> Unit = {},
    onUpdateLowStockThreshold: (Int) -> Unit = {},
    onDismissLowStockAlert: () -> Unit = {},
    onUpdateTransaction: (txId: Long, productId: Long, qty: Int, purchaseCompany: String, customerName: String, notes: String) -> Unit = { _, _, _, _, _, _ -> },
    onOpenDifferentGasReturn: () -> Unit = {},
    onOpenReturnHistory: () -> Unit = {},
    lpgExchanges: List<DifferentGasReturnEntity> = emptyList(),
    registeredDevices: List<RegisteredDeviceEntity> = emptyList(),
    securityLogs: List<SecurityAuditLogEntity> = emptyList(),
    allTransactions: List<StockTransactionEntity> = emptyList(),
    openings: List<OpeningStockEntity> = emptyList(),
    workspaceState: WorkspaceConnectionState = WorkspaceConnectionState.Checking,
    onOpenSecurityCenter: () -> Unit = {},
    onOpenLpgAnalytics: () -> Unit = {},
    onOpenGlobalQuickSearch: () -> Unit = {},
    qrRegisteredCount: Int = 0,
    onOpenQrScanFolder: () -> Unit = {},
    onOpenStaffCoinsRewards: () -> Unit = {},
    onOpenEmergencyOrders: () -> Unit = {},
    onOpenPendingHoldAndAlerts: () -> Unit = {},
    pendingHoldCount: Int = 0,
    pendingQrRegCount: Int = 0,
    openInvalidScanCount: Int = 0,
    jinuPendingCount: Int = 0,
    customerEmptyPendingCount: Int = 0,
    oldEmptyHoldCount: Int = 0,
    pendingQrReplaceCount: Int = 0,
    onOpenCentralQrDashboard: () -> Unit = {},
    onOpenSmartExchange: () -> Unit = {},
    onOpenSmartExchangeOperation: (com.example.data.model.SmartExchangeOperation) -> Unit = { onOpenSmartExchange() },
    pendingStoreReceiveCount: Int = pendingHoldCount + oldEmptyHoldCount,
    onOpenSmartBatchQr: () -> Unit = {},
    onOpenJinuRefilling: () -> Unit = {},
    onOpenOldEmptyCollector: () -> Unit = {},
    onOpenQrReplacementAndPending: () -> Unit = {},
    automatedStockSummary: AutomatedStockSummary = AutomatedStockSummary(),
    activeStaffEmptyPending: List<PendingEmptyReturnEntity> = emptyList(),
    manualStockPermissions: List<ManualStockPermissionEntity> = emptyList(),
    manualStockAuditLogs: List<ManualStockAuditLogEntity> = emptyList(),
    onConfirmStoreReceiveQr: (String) -> Unit = {},
    onConfirmStoreReceiveBatch: (List<String>) -> Unit = {},
    onGrantManualStockUnlock: (Long, String, Int?) -> Unit = { _, _, _ -> },
    onRevokeManualStockUnlock: (Long, String) -> Unit = { _, _ -> },
    dashboardConfig: com.example.data.repository.ResolvedDashboardConfig? = null,
    brandEmptyPending: List<com.example.data.repository.BrandSeparatedEmptyPendingSummary> = emptyList(),
    activeSadReminders: List<com.example.data.local.SadEmptyReminderLogEntity> = emptyList(),
    onlineGpsStaffCount: Int = 0,
    onOpenLiveGpsTracking: () -> Unit = {},
    onOpenStaffOperations: () -> Unit = {},
    onOpenCustomizeDashboard: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenEnterpriseHub: () -> Unit = {},
    onOpenProductMaster: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onQuickActionPurchase: () -> Unit = onOpenStore,
    onQuickActionStockIn: () -> Unit = onOpenStore,
    onQuickActionStockOut: () -> Unit = onOpenVehicles,
    onQuickActionSales: () -> Unit = onOpenVehicles,
    onQuickActionStaffEntry: () -> Unit = onOpenVehicles,
    onQuickActionEmptyReturn: () -> Unit = onOpenDifferentGasReturn,
    onQuickActionStockTransfer: () -> Unit = onOpenStore,
    onQuickActionStockAdjustment: () -> Unit = onOpenStore,
    onOpenVehicleQrTransfer: () -> Unit = {},
    onOpenQrSmartScan: () -> Unit = onOpenSmartExchange,
    onOpenAdminStoreOperations: () -> Unit = onOpenStore,
    onOpenTransactionHistory: () -> Unit = onOpenReports,
    vehicleEmptyReturnBatches: List<com.example.data.local.VehicleEmptyReturnBatchEntity> = emptyList(),
    onOpenVehicleEmptyReturns: (focusBatchKey: String?) -> Unit = {},
    pendingCloudSyncCount: Int = 0,
    isCloudSynced: Boolean = true,
    lastExpandedSectionKey: String = "",
    onSaveExpandedSectionKey: (String) -> Unit = {},
    onOpenPurchaseQrScanner: () -> Unit = onOpenStore,
    onOpenSupplierEmptyReturn: () -> Unit = onOpenStore,
    onOpenQrOperationsDashboard: () -> Unit = onOpenReports,
    onOpenStoreToVehicleQrLoading: () -> Unit = onQuickActionStockTransfer,
    antiTheftCylinders: List<com.example.data.local.CylinderQrEntity> = emptyList(),
    antiTheftPendingEmpty: List<com.example.data.local.CustomerEmptyPendingRecordEntity> = emptyList(),
    antiTheftAlerts: List<com.example.data.local.AntiTheftSecurityAlertEntity> = emptyList(),
    antiTheftClosingChecks: List<com.example.data.local.VehicleClosingVerificationEntity> = emptyList(),
    antiTheftStaffUsers: List<com.example.data.local.UserAccountEntity> = emptyList(),
    onOpenAntiTheftSecurityCenter: () -> Unit = onOpenQrOperationsDashboard,
    onOpenCustomerMaster: () -> Unit = {},
    onOpenSivanPurchase: () -> Unit = {},
    sivanPendingReceivingCount: Int = 0,
    smartPendingAnomalyCount: Int = 0,
    smartLowStockAlertCount: Int = 0,
    reconciliationDiscrepancyCount: Int = 0,
    onOpenBusinessIntelligenceHub: (initialTab: Int) -> Unit = {},
    dailyManualFullTotal: Int? = null,
    dailyManualEmptyTotal: Int? = null,
    dailyManualPendingTotal: Int? = null,
    operatingMode: com.example.data.local.AppOperatingMode? = null,
    onLogout: () -> Unit
) {
    var editingTransaction by remember { mutableStateOf<StockTransactionEntity?>(null) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var selectedIndustrialSalesPeriod by remember { mutableStateOf(IndustrialSalesPeriod.DAILY) }
    var smartAlertsExpanded by remember { mutableStateOf(false) }
    var utilityBarExpanded by remember { mutableStateOf(false) }
    val dashboardAccordion = rememberSingleAccordionState(
        initialOpenKey = lastExpandedSectionKey.takeIf { it.isNotBlank() }
    )
    fun toggleSavedSection(sectionKey: String) {
        dashboardAccordion.toggle(sectionKey)
        onSaveExpandedSectionKey(if (dashboardAccordion.isExpanded(sectionKey)) sectionKey else "")
    }
    val isDarkRoot = LocalIsDarkTheme.current
    val isSupervisor = viewerRole == UserRole.SUPERVISOR
    val isOwnerView = viewerRole == UserRole.OWNER_VIEW
    val isManualMode = operatingMode != com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY
    val isQrMode = operatingMode != com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
    val headerGradient = when {
        isSupervisor -> RoleHeaderPalettes.SupervisorGradient
        isOwnerView -> RoleHeaderPalettes.OwnerGradient
        else -> RoleHeaderPalettes.AdminGradient
    }
    val headerAccent = when {
        isSupervisor -> RoleHeaderPalettes.SupervisorAccent
        isOwnerView -> RoleHeaderPalettes.OwnerAccent
        else -> RoleHeaderPalettes.AdminAccent
    }

    val industrialDashboardSnapshot = remember(
        selectedDate,
        selectedIndustrialSalesPeriod,
        products,
        vehicles,
        openings,
        allTransactions,
        viewerRole
    ) {
        IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = selectedDate,
            selectedPeriod = selectedIndustrialSalesPeriod,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = allTransactions,
            userRole = viewerRole
        )
    }

    PremiumBlueBackdrop(
        modifier = Modifier.fillMaxSize()
    ) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        val hasUpdate = appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE
        val greetingPrefix = remember { corporateTimeGreeting() }
        BrandHeaderBanner(
            title = "C&A GAS",
            subtitle = when {
                isSupervisor -> "$greetingPrefix, Supervisor • $adminName"
                isOwnerView -> "$greetingPrefix, Owner • Business Overview (View Only)"
                else -> "$greetingPrefix, Admin • Business Overview"
            },
            headerGradient = headerGradient,
            accentBarColor = headerAccent,
            trailingContent = {
                com.example.ui.components.CollapsibleUtilityToggleButton(
                    expanded = utilityBarExpanded,
                    onToggle = { utilityBarExpanded = !utilityBarExpanded },
                    accentColor = headerAccent,
                    unreadBadgeCount = unreadNotificationCount + unreadChatCount,
                    hasUpdateAvailable = hasUpdate
                )
            },
            bottomExpandedContent = {
                com.example.ui.components.CollapsibleUtilityActionTray(
                    expanded = utilityBarExpanded,
                    onCollapse = { utilityBarExpanded = false },
                    role = viewerRole,
                    supervisorPermissions = supervisorPermissions,
                    tagPrefix = "admin",
                    accentColor = headerAccent,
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
                    onLogout = onLogout,
                    onAuditSupervisorAction = onAuditSupervisorAction
                )
            }
        )

        val adminItemSpacing = when (dashboardConfig?.layoutStyle) {
            com.example.data.repository.DashboardLayoutStyle.COMPACT -> 8.dp
            com.example.data.repository.DashboardLayoutStyle.FOCUS -> 16.dp
            else -> 12.dp
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_dashboard_lazy_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(adminItemSpacing)
        ) {
            if (appUpdateState.shouldShowBanner) {
                item {
                    AppUpdateBanner(
                        state = appUpdateState,
                        onOpenUpdateDialog = onOpenAppUpdateBanner,
                        onDismiss = onDismissAppUpdateBanner
                    )
                }
            }
            if (isSupervisor || isOwnerView) {
                item(key = if (isSupervisor) "supervisor_role_banner" else "owner_view_readonly_banner_item") {
                    val isDarkBanner = LocalIsDarkTheme.current
                    Surface(
                        color = if (isDarkBanner) Color(0xFF0E2540) else Color(0xFFEAF3FB),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (isSupervisor) "supervisor_role_permissions_banner" else "owner_view_readonly_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = com.example.ui.components.CaGasIcons.ViewOnly,
                                contentDescription = if (isSupervisor) "Supervisor View-Only Mode" else "Owner View-Only Mode",
                                tint = com.example.ui.theme.CaGasPrimaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSupervisor) {
                                        "SUPERVISOR VIEW • STRICTLY READ ONLY"
                                    } else {
                                        "OWNER VIEW • STRICTLY READ ONLY"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkBanner) ArcticWhite else com.example.ui.theme.CaGasDeepBlue
                                )
                                Text(
                                    text = "Live inventory, returns, and reports monitoring. Editing, approvals, and settings are locked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDarkBanner) TextSecondaryDark else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (latestStaffLoginBanner != null) {
                item(key = "staff_login_alert_banner_item") {
                    val isDarkLoginBanner = LocalIsDarkTheme.current
                    val bannerTime = SimpleDateFormat("hh:mm a", Locale.US)
                        .format(Date(latestStaffLoginBanner.loginTimestampMs))
                    val vehicleSuffix = latestStaffLoginBanner.vehicleName
                        .takeIf { it.isNotBlank() }
                        ?.let { " • Vehicle: $it" }
                        .orEmpty()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_login_alert_banner"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkLoginBanner) ObsidianElevated else Color(0xFFEAF3FB)
                        ),
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = com.example.ui.components.CaGasIcons.Notifications,
                                    contentDescription = "Staff App Login Notification",
                                    tint = com.example.ui.theme.CaGasPrimaryBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Staff Login",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkLoginBanner) ArcticWhite else com.example.ui.theme.CaGasTextPrimary
                                    )
                                    Text(
                                        text = "${latestStaffLoginBanner.staffName}$vehicleSuffix signed in at $bannerTime",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDarkLoginBanner) TextSecondaryDark else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismissStaffLoginBanner,
                                modifier = Modifier.testTag("dismiss_staff_login_banner")
                            ) {
                                Icon(
                                    imageVector = com.example.ui.components.CaGasIcons.Close,
                                    contentDescription = "Dismiss staff login alert",
                                    tint = if (isDarkLoginBanner) ArcticWhite else com.example.ui.theme.CaGasDeepBlue
                                )
                            }
                        }
                    }
                }
            }

            item(key = "admin_date_selector") {
                DateSelectorBar(
                    selectedDate = selectedDate,
                    onDateSelected = onDateSelected
                )
            }

            if (operatingMode != null) {
                item(key = "admin_operating_mode_badge") {
                    val isManualBadge = operatingMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_operating_mode_badge"),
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
                                text = if (isManualBadge) "Manual Ledger" else "QR Ledger",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isManualBadge) Color(0xFFB45309) else com.example.ui.theme.CaGasPrimaryBlue
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // 1. ONE CLEAN C&A GAS DASHBOARD SUMMARY — EXACT 8 NON-REPEATING KPIs
            // =====================================================================
            item(key = "cagas_admin_kpi_summary") {
                val storeFull = summary?.storeFullBalance ?: storeRows.sumOf { it.storeFullBalance }
                val storeEmpty = summary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance }
                val vehFull = summary?.allVehiclesFullBalance ?: 0
                val vehEmpty = summary?.allVehiclesEmptyBalance ?: 0
                val totalFull = summary?.totalFullCylinders ?: (storeFull + vehFull)
                val totalEmpty = summary?.totalEmptyCylinders ?: (storeEmpty + vehEmpty)
                val activeVehicleCount = summary?.vehicleOverviews?.size ?: vehicles.size
                val pendingFullReturns = vehicleEmptyReturnBatches.count {
                    (it.parsedStatus == com.example.data.local.VehicleEmptyReturnStatus.PENDING ||
                        it.parsedStatus == com.example.data.local.VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED) &&
                        it.parsedReturnKind == com.example.data.local.VehicleReturnKind.FULL
                }
                val pendingEmptyReturns = vehicleEmptyReturnBatches.count {
                    (it.parsedStatus == com.example.data.local.VehicleEmptyReturnStatus.PENDING ||
                        it.parsedStatus == com.example.data.local.VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED) &&
                        it.parsedReturnKind == com.example.data.local.VehicleReturnKind.EMPTY
                }
                val todayTxCount = summary?.recentTransactions?.size
                    ?: allTransactions.count { it.businessDate == selectedDate }
                val lowThreshold = lowStockAlert.threshold.coerceAtLeast(1)
                val lowStockCount = remember(companyStockRows, lowStockAlert, lowThreshold) {
                    if (lowStockAlert.lowStockItems.isNotEmpty()) lowStockAlert.lowStockItems.size
                    else companyStockRows.count { it.totalFull <= lowThreshold }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_executive_overview_grid"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = when {
                            isOwnerView -> "LIVE INVENTORY SUMMARY (OWNER VIEW)"
                            isSupervisor -> "LIVE INVENTORY SUMMARY (SUPERVISOR VIEW)"
                            else -> "LIVE INVENTORY SUMMARY"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkRoot) ElectricBlueGlow else com.example.ui.theme.CaGasDeepBlue,
                        modifier = Modifier.testTag("cagas_admin_summary_title")
                    )

                    // Row 1: Total Full Cylinders • Total Empty Cylinders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExecutiveOverviewKpiTile(
                            title = "Total Full Cylinders",
                            primaryValue = "$totalFull",
                            secondaryValue = "Store $storeFull • Fleet $vehFull",
                            icon = com.example.ui.components.CaGasIcons.CylinderFull,
                            accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                            onClick = onOpenInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_total_full")
                        )
                        ExecutiveOverviewKpiTile(
                            title = "Total Empty Cylinders",
                            primaryValue = "$totalEmpty",
                            secondaryValue = "Store $storeEmpty • Fleet $vehEmpty",
                            icon = com.example.ui.components.CaGasIcons.CylinderEmpty,
                            accentColor = com.example.ui.theme.CaGasDeepBlue,
                            onClick = onOpenInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_total_empty")
                        )
                    }

                    // Row 2: Store Stock • Vehicle Stock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExecutiveOverviewKpiTile(
                            title = "Store Stock",
                            primaryValue = "${storeFull}F / ${storeEmpty}E",
                            secondaryValue = "Main Store Yard",
                            icon = com.example.ui.components.CaGasIcons.Store,
                            accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                            onClick = onOpenStore,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("exec_kpi_store")
                        )
                        ExecutiveOverviewKpiTile(
                            title = "Vehicle Stock",
                            primaryValue = "${vehFull}F / ${vehEmpty}E",
                            secondaryValue = "$activeVehicleCount Active Vehicles",
                            icon = com.example.ui.components.CaGasIcons.Vehicles,
                            accentColor = com.example.ui.theme.CaGasSuccess,
                            onClick = onOpenVehicles,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("exec_kpi_vehicles")
                        )
                    }

                    // Row 3: Pending Full Returns • Pending Empty Returns
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExecutiveOverviewKpiTile(
                            title = "Pending Full Returns",
                            primaryValue = "$pendingFullReturns",
                            secondaryValue = "Awaiting Store Receive",
                            icon = com.example.ui.components.CaGasIcons.StoreReceiving,
                            accentColor = if (pendingFullReturns > 0) com.example.ui.theme.CaGasWarning else com.example.ui.theme.CaGasPrimaryBlue,
                            onClick = { onOpenVehicleEmptyReturns(null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_pending_full_returns")
                        )
                        ExecutiveOverviewKpiTile(
                            title = "Pending Empty Returns",
                            primaryValue = "$pendingEmptyReturns",
                            secondaryValue = "Awaiting Store Receive",
                            icon = com.example.ui.components.CaGasIcons.Pending,
                            accentColor = if (pendingEmptyReturns > 0) com.example.ui.theme.CaGasWarning else com.example.ui.theme.CaGasPrimaryBlue,
                            onClick = { onOpenVehicleEmptyReturns(null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_pending_empty_returns")
                        )
                    }

                    // Row 4: Today's Transactions • Low Stock Alerts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExecutiveOverviewKpiTile(
                            title = "Today's Transactions",
                            primaryValue = "$todayTxCount",
                            secondaryValue = selectedDate,
                            icon = com.example.ui.components.CaGasIcons.Transactions,
                            accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                            onClick = onOpenTransactionHistory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_todays_transactions")
                        )
                        ExecutiveOverviewKpiTile(
                            title = "Low Stock Alerts",
                            primaryValue = "$lowStockCount",
                            secondaryValue = if (lowStockCount > 0) "Threshold ≤ $lowThreshold" else "All Stock Healthy",
                            icon = com.example.ui.components.CaGasIcons.Warning,
                            accentColor = if (lowStockCount > 0) com.example.ui.theme.CaGasError else com.example.ui.theme.CaGasSuccess,
                            onClick = { smartAlertsExpanded = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_low_stock_alerts")
                        )
                    }
                }
            }

            // =====================================================================
            // 1A-0. DAILY MANUAL SALES ENTRY (ADMIN FULL • OWNER/SUPERVISOR VIEW-ONLY)
            // =====================================================================
            val canAccessDailyManualSales =
                com.example.data.repository.AdminDailyManualSalesCoordinator.canViewDailyManualSales(viewerRole)
            val canWriteDailyManualSales =
                com.example.data.repository.AdminDailyManualSalesCoordinator.canWriteDailyManualSales(viewerRole) &&
                    !isReadOnly
            if (canAccessDailyManualSales && isManualMode) {
                item(key = "admin_daily_manual_sales_entry_card_section") {
                    val fallbackFullQty = remember(allTransactions, selectedDate) {
                        allTransactions
                            .filter {
                                it.businessDate == selectedDate &&
                                    it.type == com.example.data.model.TransactionType.STORE_FULL_DISPATCH_DIRECT &&
                                    it.remoteId?.startsWith(
                                        com.example.data.repository.AdminDailyManualSalesCoordinator.REMOTE_ID_PREFIX
                                    ) == true
                            }
                            .sumOf { it.quantity }
                    }
                    val fallbackEmptyQty = remember(allTransactions, selectedDate) {
                        allTransactions
                            .filter {
                                it.businessDate == selectedDate &&
                                    it.type == com.example.data.model.TransactionType.STORE_EMPTY_INWARD &&
                                    (
                                        it.remoteId?.startsWith(
                                            com.example.data.repository.AdminDailyManualSalesCoordinator.RETURN_REMOTE_ID_PREFIX
                                        ) == true ||
                                            it.remoteId?.startsWith(
                                                com.example.data.repository.AdminDailyManualSalesCoordinator.SETTLEMENT_REMOTE_ID_PREFIX
                                            ) == true
                                        )
                            }
                            .sumOf { it.quantity }
                    }
                    val fullTodayQty = dailyManualFullTotal ?: fallbackFullQty
                    val emptyTodayQty = dailyManualEmptyTotal ?: fallbackEmptyQty
                    val pendingTotalQty = dailyManualPendingTotal ?: (fullTodayQty - emptyTodayQty).coerceAtLeast(0)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_daily_manual_sales_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0A4DA2),
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Daily Manual Sales Entry",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Full: $fullTodayQty • Empty: $emptyTodayQty • Pending: $pendingTotalQty",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.92f)
                                    )
                                    Text(
                                        text = if (canWriteDailyManualSales) {
                                            "Multi-Product Delivery • Empty Return • Pending & Reports"
                                        } else {
                                            "Read-Only Reports • Pending Empty & History"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (canWriteDailyManualSales) Color(0xFFD1FAE5) else Color(0xFFFEF3C7)
                                ) {
                                    Text(
                                        text = if (canWriteDailyManualSales) "ADMIN ONLY" else "VIEW ONLY",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (canWriteDailyManualSales) Color(0xFF065F46) else Color(0xFF92400E)
                                    )
                                }
                            }
                            val openDailyManualSalesEntry = LocalOpenDailyManualSalesEntry.current
                            Button(
                                onClick = { openDailyManualSalesEntry?.invoke() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0A4DA2)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_open_daily_manual_sales_btn")
                            ) {
                                Icon(
                                    imageVector = if (canWriteDailyManualSales) Icons.Filled.AddCircle else Icons.Filled.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (canWriteDailyManualSales) {
                                        "Open Daily Manual Sales Entry"
                                    } else {
                                        "View Daily Manual Sales & Reports"
                                    },
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // 1A. COMPACT SMART ALERTS & SIMPLE STOCK CONTROL SUMMARY (BI & SECURITY HUB)
            // =====================================================================
            item(key = "admin_compact_bi_security_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Compact Smart Alerts Section
                    Surface(
                        onClick = { onOpenBusinessIntelligenceHub(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_compact_smart_alerts_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (smartPendingAnomalyCount > 0 || smartLowStockAlertCount > 0)
                            Color(0xFFFEF3C7) else Color(0xFFECFDF5),
                        border = BorderStroke(
                            1.dp,
                            if (smartPendingAnomalyCount > 0 || smartLowStockAlertCount > 0)
                                Color(0xFFF59E0B).copy(alpha = 0.55f)
                            else Color(0xFF16A36A).copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "SMART ALERTS & SECURITY",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF172B45)
                                )
                                Text(
                                    text = "Anomalies: $smartPendingAnomalyCount pending • Low Stock: $smartLowStockAlertCount alerts",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (smartPendingAnomalyCount > 0 || smartLowStockAlertCount > 0)
                                        Color(0xFFB45309) else Color(0xFF047857)
                                )
                            }
                            Text(
                                text = "Inspect →",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.CaGasPrimaryBlue
                            )
                        }
                    }

                    // Simple Stock Control & Business Intelligence Summary
                    Surface(
                        onClick = { onOpenBusinessIntelligenceHub(0) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_simple_stock_control_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "STOCK CONTROL & BUSINESS INTELLIGENCE",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = com.example.ui.theme.CaGasDeepBlue
                                )
                                Text(
                                    text = if (isOwnerView || isSupervisor || isReadOnly) "View Only" else "Open Hub →",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = com.example.ui.theme.CaGasPrimaryBlue
                                )
                            }
                            Text(
                                text = "Reconciliation diffs: $reconciliationDiscrepancyCount • Customers • Staff GPS & Performance • Append-Only Audit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenBusinessIntelligenceHub(2) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_reconciliation_shortcut")
                                ) { Text("Reconcile") }
                                OutlinedButton(
                                    onClick = { onOpenBusinessIntelligenceHub(4) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_staff_perf_shortcut")
                                ) { Text("Staff & GPS") }
                                OutlinedButton(
                                    onClick = { onOpenBusinessIntelligenceHub(5) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_audit_log_shortcut")
                                ) { Text("Audit Log") }
                            }
                        }
                    }
                }
            }

            // (Standalone Smart Exchange card removed in v11.0.0 — unified inside ONE Smart QR Scan system)

            // =====================================================================
            // 1B. PREMIUM V1 ANALYTICS: PURCHASE / SALES / EXCHANGE + STOCK CHARTS
            // =====================================================================
            item(key = "cagas_v1_admin_analytics_chart") {
                val storeFull = summary?.storeFullBalance ?: storeRows.sumOf { it.storeFullBalance }
                val storeEmpty = summary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance }
                val vehFull = summary?.allVehiclesFullBalance ?: 0
                val vehEmpty = summary?.allVehiclesEmptyBalance ?: 0
                val todayPurchases = (summary?.todayFullPurchases ?: 0) + (summary?.todayEmptyPurchases ?: 0)
                val todaySales = summary?.todaySales ?: 0
                val todayExchanges = remember(lpgExchanges, selectedDate) {
                    lpgExchanges.count { it.businessDate == selectedDate }
                }
                val lowThreshold = lowStockAlert.threshold.coerceAtLeast(1)
                val lowCount = if (lowStockAlert.lowStockItems.isNotEmpty()) lowStockAlert.lowStockItems.size
                else companyStockRows.count { it.totalFull <= lowThreshold }

                com.example.ui.components.PremiumV1AdminAnalyticsChartCard(
                    storeFull = storeFull,
                    storeEmpty = storeEmpty,
                    vehicleFull = vehFull,
                    vehicleEmpty = vehEmpty,
                    todayPurchases = todayPurchases,
                    todaySales = todaySales,
                    todayExchanges = todayExchanges,
                    lowStockCount = lowCount,
                    selectedDate = selectedDate
                )
            }

            // =====================================================================
            // 1C. ANTI-THEFT SECURITY V1 — 10-CARD ACCOUNTABILITY DASHBOARD + FILTERS
            // =====================================================================
            if (isQrMode) {
                item(key = "cagas_v1_anti_theft_security_dashboard") {
                    com.example.ui.components.AntiTheftSecurityDashboardCard(
                        selectedDate = selectedDate,
                        cylinders = antiTheftCylinders,
                        pendingEmptyRecords = antiTheftPendingEmpty,
                        alerts = antiTheftAlerts,
                        closingChecks = antiTheftClosingChecks,
                        staffUsers = antiTheftStaffUsers,
                        vehicles = vehicles,
                        products = products,
                        onOpenSecurityCenter = onOpenAntiTheftSecurityCenter
                    )
                }
            }

            // =====================================================================
            // 2. ONE QUICK ACTIONS GRID — 6 ADMIN ACTIONS (STRICTLY HIDDEN FOR VIEW-ONLY OWNER & SUPERVISOR)
            // =====================================================================
            item(key = "dashboard_premium_quick_actions_item") {
                val isStrictlyReadOnly = isOwnerView || isSupervisor || isReadOnly
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_premium_quick_actions"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isStrictlyReadOnly) "VIEW-ONLY MONITORING" else "ADMIN QUICK ACTIONS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkRoot) ElectricBlueGlow else com.example.ui.theme.CaGasDeepBlue
                    )

                    if (!isStrictlyReadOnly) {
                        val openDailyManualSalesEntry = LocalOpenDailyManualSalesEntry.current
                        if (operatingMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS) {
                            // Strictly Manual Operations Quick Actions (No QR shortcuts)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Manual Entry",
                                    subtitle = "Trips & Closing",
                                    icon = Icons.Filled.AddCircle,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = { openDailyManualSalesEntry?.invoke() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_manual_entry")
                                )
                                PremiumQuickActionButton(
                                    title = "Customers",
                                    subtitle = "Master & Merge",
                                    icon = Icons.Default.People,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = onOpenCustomerMaster,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_customers")
                                )
                                PremiumQuickActionButton(
                                    title = "Purchase",
                                    subtitle = "Manual Stock In",
                                    icon = com.example.ui.components.CaGasIcons.Purchase,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = { openDailyManualSalesEntry?.invoke() ?: onQuickActionPurchase() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_purchase_entry")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Manual Adjust",
                                    subtitle = "Audited Edit",
                                    icon = com.example.ui.components.CaGasIcons.ManualAdjust,
                                    accentColor = com.example.ui.theme.CaGasWarning,
                                    onClick = onQuickActionStockAdjustment,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_manual_adjustment")
                                )
                                PremiumQuickActionButton(
                                    title = "Products",
                                    subtitle = "LPG & Industrial",
                                    icon = com.example.ui.components.CaGasIcons.Inventory,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = onOpenProductMaster,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_products_admin")
                                )
                                PremiumQuickActionButton(
                                    title = "Reports",
                                    subtitle = "Manual Ledger",
                                    icon = com.example.ui.components.CaGasIcons.Reports,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = onOpenReports,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_reports_admin")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Audit & Logs",
                                    subtitle = "Security Center",
                                    icon = com.example.ui.components.CaGasIcons.Security,
                                    accentColor = com.example.ui.theme.CaGasSuccess,
                                    onClick = onOpenSecurityCenter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_audit_admin")
                                )
                                PremiumQuickActionButton(
                                    title = "AI Assistant",
                                    subtitle = "Gemini Insights",
                                    icon = Icons.Default.AutoAwesome,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = onOpenAiAssistant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_ai_assistant")
                                )
                                PremiumQuickActionButton(
                                    title = "Old Empty",
                                    subtitle = "Separate Hold",
                                    icon = Icons.Default.Recycling,
                                    accentColor = com.example.ui.theme.CaGasSuccess,
                                    onClick = onOpenOldEmptyCollector,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_old_empty_collector")
                                )
                            }
                        } else {
                            // QR Operations Mode (or null legacy default)
                            // Row 1: Smart QR Scan • Customers • Purchase
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Smart QR Scan",
                                    subtitle = "QR-First • All Ops",
                                    icon = com.example.ui.components.CaGasIcons.QrScan,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = onOpenQrSmartScan,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_smart_qr_scan")
                                )
                                PremiumQuickActionButton(
                                    title = "Customers",
                                    subtitle = "Master & Merge",
                                    icon = Icons.Default.People,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = onOpenCustomerMaster,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_customers")
                                )
                                PremiumQuickActionButton(
                                    title = "Purchase",
                                    subtitle = if (operatingMode == com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY) "Purchase QR In" else "Supplier In",
                                    icon = com.example.ui.components.CaGasIcons.Purchase,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = {
                                        if (operatingMode == com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY) {
                                            onOpenPurchaseQrScanner()
                                        } else {
                                            onQuickActionPurchase()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_purchase_entry")
                                )
                            }

                            // Row 2: Store Receiving • Vehicle Loading • Reports
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Store Receiving",
                                    subtitle = "Approve Returns",
                                    icon = com.example.ui.components.CaGasIcons.StoreReceiving,
                                    accentColor = com.example.ui.theme.CaGasSuccess,
                                    onClick = { onOpenVehicleEmptyReturns(null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_store_receiving")
                                )
                                PremiumQuickActionButton(
                                    title = "Vehicle Loading",
                                    subtitle = if (operatingMode == com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY) "QR Loading" else "QR & Manual",
                                    icon = com.example.ui.components.CaGasIcons.Vehicles,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = onOpenStoreToVehicleQrLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_vehicle_loading")
                                )
                                PremiumQuickActionButton(
                                    title = "Reports",
                                    subtitle = "Stock & Audit",
                                    icon = com.example.ui.components.CaGasIcons.Reports,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = onOpenReports,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_reports_admin")
                                )
                            }

                            // Row 3: Manual Adjustment (only if not strict QR mode) • Products • Audit & Logs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isManualMode) {
                                    PremiumQuickActionButton(
                                        title = "Manual Adjust",
                                        subtitle = "Audited Edit",
                                        icon = com.example.ui.components.CaGasIcons.ManualAdjust,
                                        accentColor = com.example.ui.theme.CaGasWarning,
                                        onClick = onQuickActionStockAdjustment,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_manual_adjustment")
                                    )
                                } else {
                                    PremiumQuickActionButton(
                                        title = "Old Empty",
                                        subtitle = "Separate Hold",
                                        icon = Icons.Default.Recycling,
                                        accentColor = com.example.ui.theme.CaGasWarning,
                                        onClick = onOpenOldEmptyCollector,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_old_empty_collector")
                                    )
                                }
                                PremiumQuickActionButton(
                                    title = "Products",
                                    subtitle = "LPG & Industrial",
                                    icon = com.example.ui.components.CaGasIcons.Inventory,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = onOpenProductMaster,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_products_admin")
                                )
                                PremiumQuickActionButton(
                                    title = "Audit & Logs",
                                    subtitle = "Security Center",
                                    icon = com.example.ui.components.CaGasIcons.Security,
                                    accentColor = com.example.ui.theme.CaGasSuccess,
                                    onClick = onOpenSecurityCenter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_audit_admin")
                                )
                            }

                            // Row 4: AI Assistant • Rewards Coins
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "AI Assistant",
                                    subtitle = "Gemini Insights",
                                    icon = Icons.Default.AutoAwesome,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = onOpenAiAssistant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_ai_assistant")
                                )
                                PremiumQuickActionButton(
                                    title = "Rewards Coins",
                                    subtitle = "Add & Manage",
                                    icon = Icons.Default.Stars,
                                    accentColor = com.example.ui.theme.CaGasSuccess,
                                    onClick = onOpenStaffCoinsRewards,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_rewards_coins")
                                )
                            }

                            // Row 5: SIVAN Purchase QR Store Receiving & 6-Staff Distribution
                            Surface(
                                onClick = onOpenSivanPurchase,
                                shape = RoundedCornerShape(14.dp),
                                color = com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, com.example.ui.theme.CaGasPrimaryBlue.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("admin_open_sivan_purchase")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QrCodeScanner,
                                            contentDescription = "SIVAN Purchase Store Receiving",
                                            tint = com.example.ui.theme.CaGasPrimaryBlue
                                        )
                                        Column {
                                            Text(
                                                text = "SIVAN PURCHASE & 6-STAFF DISTRIBUTION",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = com.example.ui.theme.CaGasPrimaryBlue
                                            )
                                            Text(
                                                text = "Arab Gas & Emirates Gas • Pending Receiving: $sivanPendingReceivingCount",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open SIVAN Purchase",
                                        tint = com.example.ui.theme.CaGasPrimaryBlue
                                    )
                                }
                            }
                        }
                    } else {
                        // Strictly Equal View-Only shortcuts for Owner & Supervisor (ZERO mutating actions)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PremiumQuickActionButton(
                                title = "Reports",
                                subtitle = "PDF & Excel",
                                icon = com.example.ui.components.CaGasIcons.Reports,
                                accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                onClick = onOpenReports,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_reports")
                            )
                            PremiumQuickActionButton(
                                title = "Customers",
                                subtitle = "View-Only",
                                icon = Icons.Default.People,
                                accentColor = com.example.ui.theme.CaGasDeepBlue,
                                onClick = onOpenCustomerMaster,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_customers_view")
                            )
                            if (isQrMode) {
                                PremiumQuickActionButton(
                                    title = "Store Receiving",
                                    subtitle = "View Queue",
                                    icon = com.example.ui.components.CaGasIcons.StoreReceiving,
                                    accentColor = com.example.ui.theme.CaGasDeepBlue,
                                    onClick = { onOpenVehicleEmptyReturns(null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_store_receiving_view")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PremiumQuickActionButton(
                                title = "Audit & Logs",
                                subtitle = "Read-Only",
                                icon = com.example.ui.components.CaGasIcons.Security,
                                accentColor = com.example.ui.theme.CaGasSuccess,
                                onClick = onOpenSecurityCenter,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_nav_security_center")
                            )
                            if (isQrMode) {
                                PremiumQuickActionButton(
                                    title = "Smart QR Logs",
                                    subtitle = "Read-Only",
                                    icon = com.example.ui.components.CaGasIcons.QrScan,
                                    accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                    onClick = onOpenQrSmartScan,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_smart_qr_view")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PremiumQuickActionButton(
                                title = "AI Assistant",
                                subtitle = "Gemini Brief",
                                icon = Icons.Default.AutoAwesome,
                                accentColor = com.example.ui.theme.CaGasPrimaryBlue,
                                onClick = onOpenAiAssistant,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_ai_assistant_view")
                            )
                            PremiumQuickActionButton(
                                title = "Rewards Coins",
                                subtitle = "View-Only AED",
                                icon = Icons.Default.Stars,
                                accentColor = com.example.ui.theme.CaGasSuccess,
                                onClick = onOpenStaffCoinsRewards,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_rewards_coins_view")
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // 3. ONE LIVE STORE RECEIVING QUEUE PREVIEW (PENDING FULL & EMPTY)
            // =====================================================================
            if (isQrMode) {
                item(key = "v96_vehicle_empty_returns_pending") {
                    val sEmpty = summary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance }
                    val vEmpty = summary?.allVehiclesEmptyBalance ?: 0
                    com.example.ui.components.VehicleEmptyReturnsPendingDashboardSection(
                        batches = vehicleEmptyReturnBatches,
                        selectedDate = selectedDate,
                        vehicleEmptyStockTotal = vEmpty,
                        storeEmptyStockTotal = sEmpty,
                        isReadOnly = isOwnerView || isSupervisor || isReadOnly,
                        onOpenVehicleEmptyReturns = onOpenVehicleEmptyReturns
                    )
                }
            }

            // =====================================================================
            // 4. ONE CLEAN EXPANDABLE OPERATIONS DIRECTORY (PRESERVED MODULES, ZERO DUPLICATES)
            // =====================================================================
            item(key = "organized_expandable_modules") {
                val isStrictlyReadOnly = isOwnerView || isSupervisor || isReadOnly
                EnterpriseExpandableSection(
                    title = "Additional Operations & Brand Tracking",
                    subtitle = "Arab vs Emirates Gas • JINU Refill • Live GPS • AI Insights",
                    icon = com.example.ui.components.CaGasIcons.Inventory,
                    expanded = dashboardAccordion.isExpanded("sec_more_modules"),
                    onToggle = { toggleSavedSection("sec_more_modules") },
                    headerTestTag = "expand_more_modules_header",
                    contentTestTag = "expand_more_modules_content",
                    accentColor = com.example.ui.theme.CaGasPrimaryBlue
                ) {
                    ArabVsEmiratesTrackingCard(
                        stockRows = companyStockRows,
                        onSelectBrandFilter = { onOpenInventory() }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenLiveGpsTracking,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_live_gps_tracking")
                        ) {
                            Text("Live GPS ($onlineGpsStaffCount)")
                        }
                        if (isQrMode) {
                            FilledTonalButton(
                                onClick = onOpenJinuRefilling,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_jinu_refilling")
                            ) {
                                Text("JINU Refill")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onOpenCalculator,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_calculator")
                            ) {
                                Text("Calculator")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenStaffOperations,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_staff_operations")
                        ) {
                            Text("Staff Ops")
                        }
                        if (isQrMode) {
                            FilledTonalButton(
                                onClick = onOpenCalculator,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_calculator")
                            ) {
                                Text("Calculator")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onOpenOldEmptyCollector,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_old_empty_collector_btn")
                            ) {
                                Text("Old Empty ($oldEmptyHoldCount)")
                            }
                        }
                    }
                    if (isQrMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenQrOperationsDashboard,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_qr_operations_dashboard_btn")
                            ) {
                                Text("QR Ops Dashboard")
                            }
                            FilledTonalButton(
                                onClick = onOpenSupplierEmptyReturn,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_supplier_empty_return_btn")
                            ) {
                                Text("Supplier Empty Ret")
                            }
                        }
                    }
                    if (!isStrictlyReadOnly) {
                        if (isQrMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenPurchaseQrScanner,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_purchase_qr_scanner_btn")
                                ) {
                                    Text("Purchase QR Scan")
                                }
                                FilledTonalButton(
                                    onClick = onOpenAdminStoreOperations,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_store_operations_btn")
                                ) {
                                    Text("Store QR Ops")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { showThresholdDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_threshold_button")
                            ) {
                                Text("Low Stock Rule")
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // 4. COMPACT SMART ALERTS — ONE-TAP EXPAND / COLLAPSE
            // =====================================================================
            if (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_SMART_ALERTS)) {
            item(key = "dashboard_smart_alerts_section") {
                val securityAlertCount = remember(securityLogs) { securityLogs.count { it.isAlert } }
                val totalAlertSignals = pendingStoreTransfers.size +
                    pendingHoldCount +
                    openInvalidScanCount +
                    pendingQrReplaceCount +
                    (if (lowStockAlert.shouldShowBanner) lowStockAlert.lowStockItems.size else 0) +
                    securityAlertCount

                EnterpriseExpandableSection(
                    title = "Smart Operational Alerts",
                    subtitle = "Store Pending: $pendingHoldCount • Approvals: ${pendingStoreTransfers.size} • QR: ${openInvalidScanCount + pendingQrReplaceCount} • Low Stock: ${lowStockAlert.lowStockItems.size}",
                    icon = Icons.Default.WarningAmber,
                    expanded = smartAlertsExpanded,
                    onToggle = { smartAlertsExpanded = !smartAlertsExpanded },
                    headerTestTag = "dashboard_smart_alerts_header",
                    contentTestTag = "dashboard_smart_alerts_content",
                    accentColor = if (totalAlertSignals > 0) MetallicOrange else BrandGreenPrimary,
                    badgeText = if (totalAlertSignals > 0) "$totalAlertSignals ACTIVE" else "ALL CLEAR",
                    badgeColor = if (totalAlertSignals > 0) ErrorDarkRed else BrandGreenPrimary
                ) {
                    // Quick jump to full Pending Hold & Alerts console
                    QuickNavCard(
                        title = "Staff Empty Pending & Security Alerts",
                        subtitle = "Store Receive Pending: $pendingHoldCount • Invalid Scan Alerts: $openInvalidScanCount • Security: $securityAlertCount",
                        icon = Icons.Default.VerifiedUser,
                        accentColor = CategoryMetallicOrange,
                        containerColor = if (isDarkRoot) ObsidianElevated else MetallicOrangeSoft.copy(alpha = 0.55f),
                        onContainerColor = if (isDarkRoot) ArcticWhite else DeepNavyText,
                        onClick = onOpenPendingHoldAndAlerts,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_open_pending_hold_alerts")
                    )

                    if (lowStockAlert.shouldShowBanner) {
                        LowStockAlertBannerCard(
                            alertState = lowStockAlert,
                            isReadOnly = isReadOnly,
                            onOpenStore = onOpenStore,
                            onConfigureThreshold = { if (!isReadOnly) showThresholdDialog = true },
                            onDismiss = onDismissLowStockAlert
                        )
                    }

                    if (pendingStoreTransfers.isNotEmpty()) {
                        Text(
                            text = "Pending Store Cylinder Approvals (${pendingStoreTransfers.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = BrandRedSecondary
                        )
                        pendingStoreTransfers.forEach { req ->
                            PendingStoreTransferCard(
                                request = req,
                                canApprove = !isReadOnly,
                                onApprove = { onApproveStoreTransfer(req.id) },
                                onReject = { onRejectStoreTransfer(req.id) }
                            )
                        }
                    }

                    if (totalAlertSignals == 0) {
                        Text(
                            text = "All store transfers, empty cylinder returns, QR checks, and stock levels are healthy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandGreenPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            }

            // =====================================================================
            // 5. ONE-TAP EXPAND / COLLAPSE ENTERPRISE SECTIONS (ZERO SCROLL BLOAT)
            // =====================================================================
            if (companyStockRows.isNotEmpty() && (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_STOCK_AND_LEDGER))) {
                item(key = "inside_outside_category_folders") {
                    EnterpriseExpandableSection(
                        title = "Inside (Store) & Outside (Fleet) Stock",
                        subtitle = "Category breakdown across Main Store & Vehicles",
                        icon = Icons.Default.Inventory2,
                        expanded = dashboardAccordion.isExpanded("inside_outside"),
                        onToggle = { dashboardAccordion.toggle("inside_outside") },
                        headerTestTag = "accordion_inside_outside_header",
                        contentTestTag = "accordion_inside_outside_content",
                        accentColor = RoyalElectricBlue,
                        badgeText = "${companyStockRows.size} ITEMS"
                    ) {
                        DashboardInsideOutsideFolderCard(
                            companyStockRows = companyStockRows,
                            onOpenStore = onOpenStore,
                            onOpenVehicles = onOpenVehicles
                        )
                    }
                }
            }

            if (isQrMode) {
                item(key = "admin_staff_empty_pending_live") {
                    EnterpriseExpandableSection(
                        title = "Staff Empty Receiving Pending",
                        subtitle = "Confirm physical empty cylinders returned by drivers to Main Store",
                        icon = Icons.Default.Recycling,
                        expanded = dashboardAccordion.isExpanded("staff_empty_pending"),
                        onToggle = { dashboardAccordion.toggle("staff_empty_pending") },
                        headerTestTag = "accordion_staff_empty_header",
                        contentTestTag = "accordion_staff_empty_content",
                        accentColor = MetallicOrange,
                        badgeText = "${activeStaffEmptyPending.size} HOLD"
                    ) {
                        StaffEmptyPendingLiveCard(
                            pendingList = activeStaffEmptyPending,
                            isAdmin = true,
                            isReadOnly = isReadOnly,
                            onConfirmStoreReceive = onConfirmStoreReceiveQr,
                            onConfirmBatchStoreReceive = onConfirmStoreReceiveBatch,
                            onOpenAll = onOpenPendingHoldAndAlerts
                        )
                    }
                }
            }

            if (industrialDashboardSnapshot.inventoryItems.isNotEmpty()) {
                item(key = "live_industrial_gas_inventory_section") {
                    EnterpriseExpandableSection(
                        title = "Live Industrial Gas Inventory",
                        subtitle = "Oxygen, Nitrogen, Argon, CO2, Acetylene & Heliox live balances",
                        icon = Icons.Default.PropaneTank,
                        expanded = dashboardAccordion.isExpanded("industrial_inv"),
                        onToggle = { dashboardAccordion.toggle("industrial_inv") },
                        headerTestTag = "accordion_industrial_inv_header",
                        contentTestTag = "accordion_industrial_inv_content",
                        accentColor = RoyalElectricBlue,
                        badgeText = "${industrialDashboardSnapshot.inventoryItems.size} GASES"
                    ) {
                        LiveIndustrialGasInventorySection(
                            snapshot = industrialDashboardSnapshot,
                            vehicles = vehicles,
                            workspaceState = workspaceState,
                            onOpenStore = onOpenStore,
                            onOpenVehicleDetail = onOpenVehicleDetail
                        )
                    }
                }
            }

            if (industrialDashboardSnapshot.canViewSalesTrends && industrialDashboardSnapshot.salesTrends != null) {
                item(key = "industrial_gas_sales_trends_section") {
                    EnterpriseExpandableSection(
                        title = "Industrial Gas Sales Trends",
                        subtitle = "Daily, Weekly, Monthly & Yearly industrial cylinder charts",
                        icon = Icons.Default.ShowChart,
                        expanded = dashboardAccordion.isExpanded("industrial_trends"),
                        onToggle = { dashboardAccordion.toggle("industrial_trends") },
                        headerTestTag = "accordion_industrial_trends_header",
                        contentTestTag = "accordion_industrial_trends_content",
                        accentColor = MetallicOrange,
                        badgeText = selectedIndustrialSalesPeriod.label.uppercase(Locale.US)
                    ) {
                        IndustrialGasSalesTrendsSection(
                            snapshot = industrialDashboardSnapshot,
                            selectedPeriod = selectedIndustrialSalesPeriod,
                            onPeriodSelected = { selectedIndustrialSalesPeriod = it },
                            workspaceState = workspaceState
                        )
                    }
                }
            }

            if (summary != null) {
                item(key = "accordion_fleet_overview") {
                    EnterpriseExpandableSection(
                        title = "Fleet Vehicle-Wise Stock",
                        subtitle = "Full & Empty balances across ${summary.vehicleOverviews.size} active vehicles",
                        icon = Icons.Default.LocalShipping,
                        expanded = dashboardAccordion.isExpanded("fleet_overview"),
                        onToggle = { dashboardAccordion.toggle("fleet_overview") },
                        headerTestTag = "accordion_fleet_overview_header",
                        contentTestTag = "accordion_fleet_overview_content",
                        accentColor = MetallicOrange,
                        badgeText = "${summary.vehicleOverviews.size} FLEET"
                    ) {
                        PendingDeliveriesSummaryCard(
                            summary = summary,
                            pendingCustomerCount = pendingCustomerCount,
                            totalPendingEmptyCount = totalPendingEmptyCount,
                            onOpenVehicles = onOpenVehicles,
                            onOpenVehicleDetail = onOpenVehicleDetail,
                            onOpenReports = onOpenReports
                        )
                        summary.vehicleOverviews.forEach { overview ->
                            LuxuryGlassCard(
                                onClick = { onOpenVehicleDetail(overview.vehicle.id) },
                                accentGlow = RoyalElectricBlue,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_vehicle_${overview.vehicle.name}")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = overview.vehicle.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StockPill(label = "Full", value = overview.totalFullBalance, isFull = true)
                                            StockPill(label = "Empty", value = overview.totalEmptyBalance, isFull = false)
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Recd: ${overview.totalFullReceived} • Sold: ${overview.totalCustomerSales} • Cust Emp: ${overview.totalCustomerEmptyReceived} • Ret: ${overview.totalEmptyReturnedToStore}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (users.isNotEmpty() || staffLoginNotifications.isNotEmpty()) {
                item(key = "accordion_staff_duty_activity") {
                    EnterpriseExpandableSection(
                        title = "Staff Work Hours & Login Activity",
                        subtitle = "${todayAttendance.size} attendance records • ${staffLoginNotifications.size} login events",
                        icon = Icons.Default.VerifiedUser,
                        expanded = dashboardAccordion.isExpanded("staff_duty"),
                        onToggle = { dashboardAccordion.toggle("staff_duty") },
                        headerTestTag = "accordion_staff_duty_header",
                        contentTestTag = "accordion_staff_duty_content",
                        accentColor = BrandGreenPrimary,
                        badgeText = "${todayAttendance.size} ON DUTY"
                    ) {
                        if (users.isNotEmpty()) {
                            AdminDailyWorkHoursCard(
                                selectedDate = selectedDate,
                                users = users,
                                vehicles = vehicles,
                                attendanceList = todayAttendance,
                                onOpenWorkHoursReport = onOpenWorkHoursReport
                            )
                        }
                        if (staffLoginNotifications.isNotEmpty()) {
                            StaffLoginActivityCard(events = staffLoginNotifications)
                        }
                    }
                }
            }

            if (summary != null) {
                item(key = "accordion_recent_ledger") {
                    EnterpriseExpandableSection(
                        title = "Daily Store & Staff Ledger ($selectedDate)",
                        subtitle = "Purchases: ${summary.todayFullPurchases + summary.todayEmptyPurchases} • Dispatch: ${summary.todayFullDispatch} • Sales: ${summary.todaySales}",
                        icon = Icons.Default.History,
                        expanded = dashboardAccordion.isExpanded("recent_ledger"),
                        onToggle = { dashboardAccordion.toggle("recent_ledger", lockOpen = editingTransaction != null) },
                        headerTestTag = "accordion_recent_ledger_header",
                        contentTestTag = "accordion_recent_ledger_content",
                        accentColor = RoyalElectricBlue,
                        badgeText = "${summary.recentTransactions.size} TXS",
                        lockOpenWhileEditing = editingTransaction != null
                    ) {
                        CurrentInventoryTotalsCard(
                            summary = summary,
                            onOpenInventory = onOpenInventory
                        )
                        RecentStoreActivityCard(
                            summary = summary,
                            selectedDate = selectedDate,
                            canEdit = !isReadOnly && products.isNotEmpty(),
                            onOpenStore = onOpenStore,
                            onEditTransaction = { tx -> if (!isReadOnly) editingTransaction = tx }
                        )
                        if (summary.recentTransactions.isEmpty()) {
                            Text(
                                text = "No transactions recorded for $selectedDate yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        } else {
                            summary.recentTransactions.take(25).forEach { item ->
                                val tx = item.transaction
                                val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date(tx.timestamp))
                                LuxuryGlassCard(accentGlow = RoyalElectricBlue) {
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
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${item.productCategory.displayName} • By ${tx.staffName}" +
                                                    (tx.vehicleName?.let { " • Veh: $it" } ?: "") +
                                                    " • $timeStr",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (tx.purchaseCompanyName.isNotBlank()) {
                                                Text(
                                                    text = "Company: ${tx.purchaseCompanyName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = BrandGreenPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (tx.customerName.isNotBlank()) {
                                                Text(
                                                    text = "Customer: ${tx.customerName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MetallicOrange,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val isDarkTx = LocalIsDarkTheme.current
                                            Surface(
                                                color = if (isDarkTx) ObsidianMidnight.copy(alpha = 0.72f) else ElectricBlueSoft,
                                                shape = RoundedCornerShape(8.dp),
                                                border = if (isDarkTx) BorderStroke(0.8.dp, ElectricBlueBright.copy(alpha = 0.4f)) else null
                                            ) {
                                                Text(
                                                    text = "×${tx.quantity}",
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDarkTx) ElectricBlueGlow else ElectricBlueOnSoft,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                            if (!isReadOnly && products.isNotEmpty()) {
                                                IconButton(onClick = { editingTransaction = tx }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "Edit transaction",
                                                        tint = if (isDarkTx) MetallicOrangeBright else RoyalElectricBlue,
                                                        modifier = Modifier.size(18.dp)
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
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "C&A GAS • Built by Ragavan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    )
                }
            }
        }
    }
    }

    if (showThresholdDialog && !isReadOnly) {
        LowStockThresholdDialog(
            currentThreshold = lowStockAlert.threshold,
            onDismiss = { showThresholdDialog = false },
            onSave = { newVal ->
                onUpdateLowStockThreshold(newVal)
                showThresholdDialog = false
            }
        )
    }

    if (!isReadOnly) {
        editingTransaction?.let { tx ->
            EditTransactionDialog(
                transaction = tx,
                products = products,
                onDismiss = { editingTransaction = null },
                onConfirm = { prodId, qty, company, custName, notes ->
                    onUpdateTransaction(tx.id, prodId, qty, company, custName, notes)
                }
            )
        }
    }
}

@Composable
private fun StaffLoginActivityCard(
    events: List<StaffLoginNotificationItem>
) {
    val visibleEvents = events.take(5)
    LuxuryGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_login_activity_card"),
        shape = RoundedCornerShape(18.dp),
        accentGlow = RoyalElectricBlue
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Staff App Logins",
                        tint = BrandGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Staff App Login Notifications",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                val isDarkLoginBadge = LocalIsDarkTheme.current
                Surface(
                    color = if (isDarkLoginBadge) ObsidianMidnight.copy(alpha = 0.72f) else BrandGreenContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = if (isDarkLoginBadge) BorderStroke(0.8.dp, ElectricBlueBright.copy(alpha = 0.4f)) else null
                ) {
                    Text(
                        text = "${events.size} Logins",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkLoginBadge) ElectricBlueGlow else BrandGreenOnContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            HorizontalDivider()
            visibleEvents.forEach { ev ->
                val timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
                    .format(Date(ev.loginTimestampMs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ev.staffName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ev.vehicleName.isNotBlank()) {
                            Text(
                                text = "Vehicle: ${ev.vehicleName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandGreenPrimary
                            )
                        }
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LowStockAlertBannerCard(
    alertState: LowStockAlertState,
    isReadOnly: Boolean = false,
    onOpenStore: () -> Unit,
    onConfigureThreshold: () -> Unit,
    onDismiss: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val visibleItems = if (expanded) alertState.lowStockItems else alertState.lowStockItems.take(3)
    val hasOutOfStock = alertState.outOfStockCount > 0
    val isDarkAlert = LocalIsDarkTheme.current
    val alertCardBg = if (isDarkAlert) Color(0xFF281A08) else AmberContainer
    val alertTitleColor = if (isDarkAlert) ArcticWhite else AmberOnContainer
    val alertTextColor = if (isDarkAlert) PlatinumSilver else AmberOnContainer
    val alertAccent = if (isDarkAlert) MetallicOrangeBright else AmberOnContainer

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_low_stock_alert_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = alertCardBg),
        border = BorderStroke(1.5.dp, if (hasOutOfStock) BrandRedSecondary else MetallicOrangeBright)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (hasOutOfStock) BrandRedSecondary else MetallicOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Low Stock Alert",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Low Stock Alert",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = alertTitleColor
                            )
                            Surface(
                                color = if (hasOutOfStock) BrandRedSecondary else MetallicOrange,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${alertState.activeAlertCount} Low",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Store full stock below ${alertState.threshold} cylinders" +
                                if (hasOutOfStock) " • ${alertState.outOfStockCount} out of stock" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = alertTextColor
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_low_stock_alert")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss low stock alert",
                        tint = alertAccent
                    )
                }
            }

            HorizontalDivider(color = MetallicOrangeBright.copy(alpha = 0.35f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                visibleItems.forEach { item ->
                    val isZero = item.storeFullBalance <= 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.category.shortCode} • ${item.productName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = alertTitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Fleet: ${item.vehiclesFullBalance} Full • Total: ${item.totalFullBalance}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Medium,
                                color = alertTextColor
                            )
                        }
                        Surface(
                            color = if (isZero) BrandRedSecondary else MetallicOrange,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isZero) "OUT (0)" else "Store: ${item.storeFullBalance}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (alertState.lowStockItems.size > 3) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.testTag("low_stock_expand_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = alertAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (expanded) "Show fewer products" else "Show all ${alertState.lowStockItems.size} low-stock products",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = alertAccent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenStore,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkAlert) RoyalElectricBlue else BrandGreenPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("low_stock_restock_button")
                ) {
                    Icon(
                        if (isReadOnly) Icons.Default.Store else Icons.Default.AddShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isReadOnly) "View Store Stock" else "Restock Store")
                }
                if (!isReadOnly) {
                    OutlinedButton(
                        onClick = onConfigureThreshold,
                        border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("low_stock_threshold_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = alertAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Min: ${alertState.threshold}", color = alertAccent)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LowStockThresholdDialog(
    currentThreshold: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var thresholdText by remember(currentThreshold) { mutableStateOf(currentThreshold.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Low Stock Alert Threshold") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Alert on Dashboard whenever any active product's Store Full balance drops below this number (set 0 to disable alerts).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { input ->
                        if (input.length <= 3 && input.all { it.isDigit() }) {
                            thresholdText = input
                            errorText = null
                        }
                    },
                    label = { Text("Minimum Full Cylinders") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = errorText != null,
                    supportingText = errorText?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("low_stock_threshold_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Off (0)", 3 to "3", 5 to "5", 10 to "10", 20 to "20").forEach { (preset, label) ->
                        FilterChip(
                            selected = thresholdText == preset.toString(),
                            onClick = {
                                thresholdText = preset.toString()
                                errorText = null
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = thresholdText.toIntOrNull()
                    if (parsed == null || parsed < 0 || parsed > 999) {
                        errorText = "Enter a number between 0 and 999"
                    } else {
                        onSave(parsed)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                modifier = Modifier.testTag("save_low_stock_threshold_button")
            ) {
                Text("Save Threshold")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun QuickNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    onContainerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LuxuryGlassCard(
        onClick = onClick,
        accentGlow = accentColor,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .luxuryTapScale()
            .minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accentColor, MetallicOrangeBright)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                shadowElevation = 4.dp,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = onContainerColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
