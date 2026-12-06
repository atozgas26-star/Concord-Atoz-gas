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
                        onOpenUpdateDialog = onOpenAppUpdate,
                        onDismiss = onDismissAppUpdateBanner
                    )
                }
            }
            if (isSupervisor) {
                item(key = "supervisor_role_banner") {
                    val isDarkBanner = LocalIsDarkTheme.current
                    Surface(
                        color = if (isDarkBanner) Color(0xFF1F163D) else Color(0xFFF5F3FF),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RoleHeaderPalettes.SupervisorAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supervisor_role_permissions_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Supervisor Role Active",
                                tint = RoleHeaderPalettes.SupervisorAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SUPERVISOR ROLE • ${supervisorPermissions.size} AUTHORIZED PERMISSIONS",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkBanner) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "Access is strictly limited to Admin-authorized modules & actions. All activity is audit-logged.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDarkBanner) TextSecondaryDark else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (isOwnerView && summary == null) {
                item {
                    val isDarkBanner = LocalIsDarkTheme.current
                    Surface(
                        color = if (isDarkBanner) DarkGreenContainer else BrandGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkBanner) ElectricBlueBright.copy(alpha = 0.5f) else BrandGreenPrimary.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_view_readonly_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Owner Read-Only Mode",
                                tint = if (isDarkBanner) ElectricBlueGlow else BrandGreenOnContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "OWNER VIEW • READ ONLY",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkBanner) ArcticWhite else BrandGreenOnContainer
                                )
                                Text(
                                    text = "Live monitoring active. Data entry, editing, and settings are locked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = (if (isDarkBanner) DarkGreenOnContainer else BrandGreenOnContainer).copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }
            // v9.5.0: BIG BOLD QR SMART SCAN Hero Action (Hidden for strictly View-Only Owner)
            if (!isOwnerView && !isReadOnly) {
                item(key = "v95_hero_qr_smart_scan") {
                    com.example.ui.components.BigBoldQrSmartScanButton(
                        subtitle = "Instant Full / Empty cylinder QR & barcode scanning with live stock updates",
                        badgeText = if (isSupervisor) "SUPERVISOR QR SCAN" else "C&A GAS SMART SCANNER",
                        onClick = onOpenQrSmartScan
                    )
                }
            }
            // v9.5.0: Clean 8-Shortcut Dashboard Quick Access Grid
            item(key = "v95_dashboard_quick_access_grid") {
                com.example.ui.components.DashboardQuickAccessGrid(
                    viewerRole = viewerRole,
                    onQrSmartScan = if (isOwnerView || isReadOnly) onOpenReports else onOpenQrSmartScan,
                    onSmartExchange = onOpenSmartExchange,
                    onStoreStock = onOpenStore,
                    onVehicleStock = onOpenVehicles,
                    onStoreEntries = onOpenAdminStoreOperations,
                    onVehicleTransfer = onOpenVehicleQrTransfer,
                    onTransactionHistory = onOpenTransactionHistory,
                    onReports = onOpenReports
                )
            }
            // v9.6.0: Simple Live Inventory Overview (Full, Empty, Store, Vehicle + Low Stock Notifications)
            item(key = "v96_simple_inventory_overview") {
                val sFull = summary?.storeFullBalance ?: storeRows.sumOf { it.storeFullBalance }
                val sEmpty = summary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance }
                val vFull = summary?.allVehiclesFullBalance ?: 0
                val vEmpty = summary?.allVehiclesEmptyBalance ?: 0
                val tFull = summary?.totalFullCylinders ?: (sFull + vFull)
                val tEmpty = summary?.totalEmptyCylinders ?: (sEmpty + vEmpty)
                com.example.ui.components.SimpleInventoryOverviewCard(
                    totalFullStock = tFull,
                    totalEmptyStock = tEmpty,
                    storeFullStock = sFull,
                    storeEmptyStock = sEmpty,
                    vehicleFullStock = vFull,
                    vehicleEmptyStock = vEmpty,
                    lowStockCount = lowStockAlert.lowStockItems.size,
                    onOpenStoreStock = onOpenStore,
                    onOpenVehicleStock = onOpenVehicles,
                    onOpenLowStock = onOpenStore
                )
            }
            // v9.6.0: Dedicated Admin/Owner/Supervisor Section — Vehicle Empty Returns – Pending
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
            if (isOwnerView && summary != null) {
                item(key = "owner_executive_monitoring") {
                    OwnerExecutiveDashboardSection(
                        summary = summary,
                        companyStockRows = companyStockRows,
                        transactions = allTransactions,
                        lpgExchanges = lpgExchanges,
                        registeredDevices = registeredDevices,
                        securityLogs = securityLogs,
                        onOpenReports = onOpenReports,
                        onOpenExchangeHistory = onOpenReturnHistory,
                        onOpenSecurityMonitor = onOpenSecurityCenter
                    )
                }
            }

            if (latestStaffLoginBanner != null) {
                item {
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
                            containerColor = if (isDarkLoginBanner) DarkGreenContainer else BrandGreenContainer
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            if (isDarkLoginBanner) ElectricBlueBright else BrandGreenPrimary
                        )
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
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (isDarkLoginBanner) RoyalElectricBlue else BrandGreenPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Staff App Login Notification",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Staff App Login Notification",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkLoginBanner) ArcticWhite else BrandGreenOnContainer
                                    )
                                    Text(
                                        text = "${latestStaffLoginBanner.staffName}$vehicleSuffix signed in at $bannerTime",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDarkLoginBanner) DarkGreenOnContainer else BrandGreenOnContainer
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismissStaffLoginBanner,
                                modifier = Modifier.testTag("dismiss_staff_login_banner")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss staff login alert",
                                    tint = if (isDarkLoginBanner) ArcticWhite else BrandGreenOnContainer
                                )
                            }
                        }
                    }
                }
            }

            item {
                DateSelectorBar(
                    selectedDate = selectedDate,
                    onDateSelected = onDateSelected
                )
            }

            // =====================================================================
            // 1. PREMIUM BLUE EXECUTIVE SUMMARY — ALL 10 LIVE KPI CARDS + STATUS BADGES
            // =====================================================================
            if (dashboardConfig == null ||
                dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_EXECUTIVE_OVERVIEW) ||
                dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_SMART_EXCHANGE)
            ) {
            item(key = "executive_overview_6cards") {
                val showExecKpis = dashboardConfig == null ||
                    dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_EXECUTIVE_OVERVIEW)
                val showSmartExchangeCard = dashboardConfig == null ||
                    dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_SMART_EXCHANGE)
                val totalInvFull = summary?.totalFullCylinders ?: companyStockRows.sumOf { it.totalFull }
                val totalInvEmpty = summary?.totalEmptyCylinders ?: companyStockRows.sumOf { it.totalEmpty }
                val storeFull = summary?.storeFullBalance ?: storeRows.sumOf { it.storeFullBalance }
                val storeEmpty = summary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance }
                val vehFull = summary?.allVehiclesFullBalance ?: 0
                val vehEmpty = summary?.allVehiclesEmptyBalance ?: 0
                val activeVehicleCount = summary?.vehicleOverviews?.size ?: vehicles.size
                val todaySales = summary?.todaySales ?: 0
                val todayPurchases = (summary?.todayFullPurchases ?: 0) + (summary?.todayEmptyPurchases ?: 0)
                val todayExchangeCount = remember(lpgExchanges, selectedDate) {
                    lpgExchanges.count { it.businessDate == selectedDate }
                }
                val totalPendingOps = pendingStoreTransfers.size + pendingHoldCount + totalPendingEmptyCount

                val lpgRows = remember(companyStockRows) {
                    companyStockRows.filter {
                        it.product.category == com.example.data.model.ProductCategory.COOKING_GAS ||
                            it.product.name.contains("LPG", ignoreCase = true) ||
                            it.product.name.contains("Arab", ignoreCase = true) ||
                            it.product.name.contains("Emirates", ignoreCase = true)
                    }
                }
                val industrialRows = remember(companyStockRows) {
                    companyStockRows.filter {
                        it.product.category == com.example.data.model.ProductCategory.INDUSTRIAL_GAS ||
                            it.product.category == com.example.data.model.ProductCategory.SMALL_48_CFT ||
                            it.product.category == com.example.data.model.ProductCategory.MCG_CUTTING_GAS
                    }
                }
                val lpgFull = lpgRows.sumOf { it.totalFull }
                val lpgEmpty = lpgRows.sumOf { it.totalEmpty }
                val indFull = industrialRows.sumOf { it.totalFull }
                val indEmpty = industrialRows.sumOf { it.totalEmpty }
                val stockValueAed = remember(companyStockRows) { estimateStockValuationAed(companyStockRows) }
                val lowThreshold = lowStockAlert.threshold.coerceAtLeast(1)
                val lowStockCount = remember(companyStockRows, lowThreshold) {
                    companyStockRows.count { it.totalFull <= lowThreshold }
                }
                val outOfStockCount = remember(companyStockRows) {
                    companyStockRows.count { it.totalFull <= 0 }
                }
                val onDutyStaffCount = remember(todayAttendance) {
                    todayAttendance.count { it.dutyStartMs > 0L && it.dutyCloseMs <= 0L }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_executive_overview_grid"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showExecKpis) {
                        LuxurySectionHeader(
                            eyebrow = "SMART GAS MANAGEMENT • BUSINESS OVERVIEW",
                            title = when {
                                isOwnerView -> "Executive Overview (View Only)"
                                isSupervisor -> "Assigned Operational Overview"
                                else -> "Business Overview"
                            },
                            accentColor = RoyalBluePrimary
                        )

                        // 6 Core Real-Database Overview Items (2 Clean Rows × 3 Cards)
                        // Row 1: 1. Total Inventory • 2. Store Stock • 3. Vehicle Stock
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExecutiveOverviewKpiTile(
                                title = "Total Inventory",
                                primaryValue = "${totalInvFull}F / ${totalInvEmpty}E",
                                secondaryValue = "${totalInvFull + totalInvEmpty} cyl",
                                icon = Icons.Default.Inventory2,
                                accentColor = RoyalBluePrimary,
                                onClick = onOpenInventory,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_inventory")
                            )
                            ExecutiveOverviewKpiTile(
                                title = "Store Stock",
                                primaryValue = "${storeFull}F / ${storeEmpty}E",
                                secondaryValue = "Main Yard",
                                icon = Icons.Default.Store,
                                accentColor = StatusAvailableGreen,
                                onClick = onOpenStore,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_store")
                            )
                            ExecutiveOverviewKpiTile(
                                title = "Vehicle Stock",
                                primaryValue = "${vehFull}F / ${vehEmpty}E",
                                secondaryValue = "$activeVehicleCount Vehicles",
                                icon = Icons.Default.LocalShipping,
                                accentColor = MetallicOrange,
                                onClick = onOpenVehicles,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_vehicles")
                            )
                        }

                        // Row 2: 4. Today's Sales • 5. Low Stock Alerts • 6. Cloud Sync Status
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExecutiveOverviewKpiTile(
                                title = "Today's Sales",
                                primaryValue = "$todaySales cyl",
                                secondaryValue = selectedDate,
                                icon = Icons.Default.Sell,
                                accentColor = StatusAvailableGreen,
                                onClick = onOpenReports,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_sales")
                            )
                            ExecutiveOverviewKpiTile(
                                title = "Low Stock Alerts",
                                primaryValue = "$lowStockCount",
                                secondaryValue = if (outOfStockCount > 0) "$outOfStockCount Out" else "≤ $lowThreshold cyl",
                                icon = Icons.Default.WarningAmber,
                                accentColor = if (outOfStockCount > 0) StatusOutRed else if (lowStockCount > 0) MetallicOrange else StatusAvailableGreen,
                                onClick = { smartAlertsExpanded = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_low_stock_alerts")
                            )
                            ExecutiveOverviewKpiTile(
                                title = "Cloud Sync",
                                primaryValue = if (pendingCloudSyncCount > 0) "$pendingCloudSyncCount Queued" else if (isCloudSynced) "Synced" else "Offline",
                                secondaryValue = if (pendingCloudSyncCount > 0) "Auto-sync on" else "Firebase Live",
                                icon = if (pendingCloudSyncCount > 0 || !isCloudSynced) Icons.Default.CloudSync else Icons.Default.CloudDone,
                                accentColor = if (pendingCloudSyncCount > 0) MetallicOrange else if (isCloudSynced) RoyalBluePrimary else StatusOutRed,
                                onClick = onOpenPendingHoldAndAlerts,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_cloud_sync_status")
                            )
                        }
                    }
                }
            }

            // =============================================================
            // OWNER MONITORING BANNER (STRICTLY VIEW-ONLY)
            // =============================================================
            if (isOwnerView) {
                item(key = "owner_readonly_monitoring_card") {
                    val todaySales = summary?.todaySales ?: 0
                    val todayPurchases = (summary?.todayFullPurchases ?: 0) + (summary?.todayEmptyPurchases ?: 0)
                    val stockValueAed = remember(companyStockRows) { estimateStockValuationAed(companyStockRows) }
                    val onDutyStaffCount = remember(todayAttendance) {
                        todayAttendance.count { it.dutyStartMs > 0L && it.dutyCloseMs <= 0L }
                    }
                    Premium3DBlueCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_readonly_governance_card"),
                        accentColor = RoyalBluePrimary,
                        showTopAccentStripe = true
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "OWNER MONITORING • STRICTLY VIEW-ONLY",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = RoyalBluePrimary
                            )
                            Text(
                                text = "Today: $todayPurchases Purchases • $todaySales Sales • $onDutyStaffCount Staff On Duty",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkRoot) ArcticWhite else DeepNavyText
                            )
                            Text(
                                text = "Stock Value: ${formatAedAmount(stockValueAed)} • Editing, deletions & approvals are disabled for Owner View.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDarkRoot) TextSecondaryDark else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =============================================================
            // 6 CLEAN QUICK ACTIONS (ROLE-GATED 2×3 GRID)
            // =============================================================
            item(key = "dashboard_premium_quick_actions_item") {
                val showExecKpis = dashboardConfig == null ||
                    dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_EXECUTIVE_OVERVIEW)
                if (showExecKpis) {
                    val canWriteStore = !isReadOnly && (!isSupervisor || com.example.data.model.SupervisorPermission.VIEW_INVENTORY_AND_STORE in supervisorPermissions)
                    val canWriteVehicles = !isReadOnly && (!isSupervisor || com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET in supervisorPermissions)
                    val canOpenReports = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_REPORTS in supervisorPermissions
                    val canOpenExchange = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_SMART_EXCHANGE in supervisorPermissions

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_premium_quick_actions"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LuxurySectionHeader(
                            eyebrow = if (isOwnerView) "VIEW-ONLY SHORTCUTS" else "FAST OPERATIONS",
                            title = "Quick Actions",
                            accentColor = MetallicOrange
                        )

                        if (!isOwnerView) {
                            // Row 1: Purchase • Stock In • Stock Out
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Purchase",
                                    subtitle = "Supplier In",
                                    icon = Icons.Default.AddShoppingCart,
                                    accentColor = RoyalBluePrimary,
                                    enabled = canWriteStore,
                                    onClick = onQuickActionPurchase,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_purchase_entry")
                                )
                                PremiumQuickActionButton(
                                    title = "Stock In",
                                    subtitle = "Receive Yard",
                                    icon = Icons.AutoMirrored.Filled.Input,
                                    accentColor = StatusAvailableGreen,
                                    enabled = canWriteStore,
                                    onClick = onQuickActionStockIn,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_stock_in")
                                )
                                PremiumQuickActionButton(
                                    title = "Stock Out",
                                    subtitle = "Sale / Issue",
                                    icon = Icons.Default.Output,
                                    accentColor = MetallicOrange,
                                    highlightOrange = true,
                                    enabled = canWriteVehicles,
                                    onClick = onQuickActionStockOut,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_stock_out")
                                )
                            }

                            // Row 2: Cylinder Exchange • Vehicle Transfer • Reports
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Cylinder Exchange",
                                    subtitle = "Arab / Emirates",
                                    icon = Icons.Default.SwapHoriz,
                                    accentColor = MetallicOrange,
                                    highlightOrange = true,
                                    enabled = canOpenExchange,
                                    onClick = onOpenSmartExchange,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_cylinder_exchange")
                                )
                                PremiumQuickActionButton(
                                    title = "Vehicle Transfer",
                                    subtitle = "Store ↔ Fleet",
                                    icon = Icons.AutoMirrored.Filled.CompareArrows,
                                    accentColor = RoyalBluePrimary,
                                    enabled = canWriteStore,
                                    onClick = onQuickActionStockTransfer,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_stock_transfer")
                                )
                                PremiumQuickActionButton(
                                    title = "Reports",
                                    subtitle = "PDF & Excel",
                                    icon = Icons.Default.Assessment,
                                    accentColor = SkyBlueSecondary,
                                    enabled = canOpenReports,
                                    onClick = onOpenReports,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_reports")
                                )
                            }
                        } else {
                            // Strictly View-Only Owner Actions (ZERO mutating controls)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumQuickActionButton(
                                    title = "Reports",
                                    subtitle = "PDF & Excel",
                                    icon = Icons.Default.Assessment,
                                    accentColor = RoyalBluePrimary,
                                    onClick = onOpenReports,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_reports")
                                )
                                PremiumQuickActionButton(
                                    title = "Security Log",
                                    subtitle = "Audit View",
                                    icon = Icons.Default.Security,
                                    accentColor = SkyBlueSecondary,
                                    onClick = onOpenSecurityCenter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nav_security_center")
                                )
                                PremiumQuickActionButton(
                                    title = "Calculator",
                                    subtitle = "AED Helper",
                                    icon = Icons.Default.Calculate,
                                    accentColor = MetallicOrange,
                                    highlightOrange = true,
                                    onClick = onOpenCalculator,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_action_calculator")
                                )
                            }
                        }
                        if (viewerRole == UserRole.ADMIN || isOwnerView) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                onClick = onOpenVehicleQrTransfer,
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkRoot) ObsidianElevated else com.example.ui.theme.SkyBlueSoft,
                                border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_action_vehicle_qr_transfer")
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
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                            contentDescription = "Vehicle Stock Transfer Smart QR",
                                            tint = RoyalBluePrimary
                                        )
                                        Column {
                                            Text(
                                                text = if (isOwnerView) {
                                                    "Vehicle Stock Transfers (View-Only)"
                                                } else {
                                                    "Vehicle Stock Transfer (Smart QR & Manual)"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkRoot) Color.White else com.example.ui.theme.MidnightNavyBrand
                                            )
                                            Text(
                                                text = if (isOwnerView) {
                                                    "Monitor live vehicle-to-vehicle Full & Empty history"
                                                } else {
                                                    "Vehicle ↔ Vehicle QR scan, asymmetric counts & auto stock sync"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDarkRoot) Color.White.copy(alpha = 0.78f) else com.example.ui.theme.DarkSlateSecondary
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open Vehicle Stock Transfer",
                                        tint = RoyalBluePrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =============================================================
            // SINGLE SIMPLE AI BUSINESS ASSISTANT ENTRY (ADVISORY ONLY)
            // =============================================================
            item(key = "admin_ai_assistant_card_item") {
                val canOpenAiAssistant = !isSupervisor ||
                    com.example.data.model.SupervisorPermission.VIEW_AI_ASSISTANT in supervisorPermissions
                if (canOpenAiAssistant) {
                    Premium3DBlueCard(
                        onClick = onOpenAiAssistant,
                        accentColor = RoyalBluePrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_open_ai_assistant")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(listOf(RoyalBluePrimary, SkyBlueSecondary))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "C&A GAS AI Business Assistant",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Business Assistant",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkRoot) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "Today's Summary • Low Stock Suggestions • Sales & Closing Insights",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDarkRoot) TextSecondaryDark else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open AI Business Assistant",
                                tint = RoyalBluePrimary
                            )
                        }
                    }
                }
            }
            }

            // =====================================================================
            // 2. CLEAN EXPAND & COLLAPSE MODULES (ONE-CLICK OPEN/CLOSE, REMEMBERED)
            // =====================================================================
            item(key = "organized_expandable_modules") {
                val canViewStore = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_INVENTORY_AND_STORE in supervisorPermissions
                val canViewFleet = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET in supervisorPermissions
                val canViewExchange = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_SMART_EXCHANGE in supervisorPermissions
                val canViewReports = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_REPORTS in supervisorPermissions

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_expandable_directory"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LuxurySectionHeader(
                        eyebrow = "ORGANIZED OPERATIONS",
                        title = "Business Modules",
                        accentColor = RoyalBluePrimary
                    )

                    if (canViewStore) {
                        EnterpriseExpandableSection(
                            title = "Inventory Management",
                            subtitle = "LPG (11/22/44 KG) • Arab & Emirates • Industrial • 48 CFT • MCG",
                            icon = Icons.Default.Inventory2,
                            expanded = dashboardAccordion.isExpanded("sec_inventory"),
                            onToggle = { toggleSavedSection("sec_inventory") },
                            headerTestTag = "expand_inventory_management_header",
                            contentTestTag = "expand_inventory_management_content",
                            accentColor = RoyalBluePrimary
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
                                    onClick = onOpenInventory,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nav_inventory")
                                ) {
                                    Text("Open Inventory")
                                }
                                if (!isReadOnly && !isSupervisor) {
                                    FilledTonalButton(
                                        onClick = onOpenProductMaster,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_product_master")
                                    ) {
                                        Text("Product Master")
                                    }
                                }
                            }
                        }

                        EnterpriseExpandableSection(
                            title = "Store Operations",
                            subtitle = "Purchases • Stock In/Out • Empty Returns • Adjustments",
                            icon = Icons.Default.Store,
                            expanded = dashboardAccordion.isExpanded("sec_store"),
                            onToggle = { toggleSavedSection("sec_store") },
                            headerTestTag = "expand_store_operations_header",
                            contentTestTag = "expand_store_operations_content",
                            accentColor = StatusAvailableGreen
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenStore,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nav_store")
                                ) {
                                    Text("Open Store")
                                }
                                if (!isReadOnly) {
                                    FilledTonalButton(
                                        onClick = onQuickActionStockAdjustment,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_stock_adjustment")
                                    ) {
                                        Text("Adjustment")
                                    }
                                }
                            }
                        }
                    }

                    if (canViewFleet) {
                        EnterpriseExpandableSection(
                            title = "Vehicle Management",
                            subtitle = "${vehicles.size} Vehicles • $onlineGpsStaffCount Live GPS • Fleet Transfers",
                            icon = Icons.Default.LocalShipping,
                            expanded = dashboardAccordion.isExpanded("sec_vehicles"),
                            onToggle = { toggleSavedSection("sec_vehicles") },
                            headerTestTag = "expand_vehicle_management_header",
                            contentTestTag = "expand_vehicle_management_content",
                            accentColor = MetallicOrange
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenVehicles,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nav_vehicles")
                                ) {
                                    Text("Vehicle Stock")
                                }
                                FilledTonalButton(
                                    onClick = onOpenLiveGpsTracking,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_live_gps_tracking")
                                ) {
                                    Text("Live GPS ($onlineGpsStaffCount)")
                                }
                            }
                        }
                    }

                    if (canViewExchange) {
                        EnterpriseExpandableSection(
                            title = "Exchange Management",
                            subtitle = "C&A Smart Exchange • LPG & Industrial Returns • Exchange History • JINU Refill",
                            icon = Icons.Default.SwapHoriz,
                            expanded = dashboardAccordion.isExpanded("sec_exchange"),
                            onToggle = { toggleSavedSection("sec_exchange") },
                            headerTestTag = "expand_exchange_management_header",
                            contentTestTag = "expand_exchange_management_content",
                            accentColor = MetallicOrange,
                            badgeText = if (customerEmptyPendingCount > 0) "$customerEmptyPendingCount OPEN" else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenSmartExchange,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_smart_exchange")
                                ) {
                                    Text("Smart Exchange")
                                }
                                FilledTonalButton(
                                    onClick = onOpenReturnHistory,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nav_return_history")
                                ) {
                                    Text("Exchange Log")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenJinuRefilling,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_jinu_refilling")
                                ) {
                                    Text("JINU Refill")
                                }
                                FilledTonalButton(
                                    onClick = onOpenOldEmptyCollector,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_open_old_empty_collector")
                                ) {
                                    Text("Old Empty")
                                }
                            }
                        }
                    }

                    EnterpriseExpandableSection(
                        title = "Staff Management",
                        subtitle = "Staff Attendance • Rewards • Emergency Orders • Enterprise 4.0 Hub",
                        icon = Icons.Default.Badge,
                        expanded = dashboardAccordion.isExpanded("sec_staff"),
                        onToggle = { toggleSavedSection("sec_staff") },
                        headerTestTag = "expand_staff_management_header",
                        contentTestTag = "expand_staff_management_content",
                        accentColor = SkyBlueSecondary
                    ) {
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
                            FilledTonalButton(
                                onClick = onOpenEnterpriseHub,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_enterprise_4_hub_btn")
                            ) {
                                Text("Enterprise Hub")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenStaffCoinsRewards,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_staff_coins_rewards")
                            ) {
                                Text("Staff Rewards")
                            }
                            FilledTonalButton(
                                onClick = onOpenEmergencyOrders,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_emergency_orders")
                            ) {
                                Text("Emergency")
                            }
                        }
                    }

                    if (canViewReports) {
                        EnterpriseExpandableSection(
                            title = "Reports",
                            subtitle = "Daily & Monthly Reports • LPG Trends • PDF & Excel Export",
                            icon = Icons.Default.Assessment,
                            expanded = dashboardAccordion.isExpanded("sec_reports"),
                            onToggle = { toggleSavedSection("sec_reports") },
                            headerTestTag = "expand_reports_header",
                            contentTestTag = "expand_reports_content",
                            accentColor = RoyalBluePrimary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenReports,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_reports_button")
                                ) {
                                    Text("Daily & Monthly")
                                }
                                FilledTonalButton(
                                    onClick = onOpenLpgAnalytics,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_open_lpg_analytics_button")
                                ) {
                                    Text("LPG Trends")
                                }
                            }
                        }
                    }

                    if (!isSupervisor) {
                        EnterpriseExpandableSection(
                            title = "Security Settings",
                            subtitle = "Security & Audit Center • Low Stock Threshold • Dashboard Layout",
                            icon = Icons.Default.Security,
                            expanded = dashboardAccordion.isExpanded("sec_security"),
                            onToggle = { toggleSavedSection("sec_security") },
                            headerTestTag = "expand_security_settings_header",
                            contentTestTag = "expand_security_settings_content",
                            accentColor = if (openInvalidScanCount > 0) StatusOutRed else RoyalBluePrimary,
                            badgeText = if (openInvalidScanCount > 0) "$openInvalidScanCount ALERTS" else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenSecurityCenter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nav_security_center_panel")
                                ) {
                                    Text("Security Center")
                                }
                                if (!isReadOnly) {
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
                            if (!isReadOnly) {
                                FilledTonalButton(
                                    onClick = onOpenCustomizeDashboard,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_customize_dashboard_btn")
                                ) {
                                    Text("Customize Dashboard Widgets")
                                }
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
