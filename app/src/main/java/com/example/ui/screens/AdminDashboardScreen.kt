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
import com.example.ui.components.ManualStockLockControlCard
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
import com.example.ui.components.PendingDeliveriesSummaryCard
import com.example.ui.components.PendingStoreTransferCard
import com.example.ui.components.RecentStoreActivityCard
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.StockPill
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
    onQuickActionSales: () -> Unit = onOpenVehicles,
    onQuickActionStaffEntry: () -> Unit = onOpenVehicles,
    onQuickActionEmptyReturn: () -> Unit = onOpenDifferentGasReturn,
    onQuickActionStockTransfer: () -> Unit = onOpenStore,
    onQuickActionStockAdjustment: () -> Unit = onOpenStore,
    onLogout: () -> Unit
) {
    var editingTransaction by remember { mutableStateOf<StockTransactionEntity?>(null) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var selectedIndustrialSalesPeriod by remember { mutableStateOf(IndustrialSalesPeriod.DAILY) }
    var smartAlertsExpanded by remember { mutableStateOf(false) }
    var utilityBarExpanded by remember { mutableStateOf(false) }
    val dashboardAccordion = rememberSingleAccordionState(initialOpenKey = null)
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
        BrandHeaderBanner(
            title = "C&A GAS",
            subtitle = when {
                isSupervisor -> "Supervisor Operations • $adminName"
                isOwnerView -> "Owner View (Read-Only) • No Entry or Modification"
                else -> "Admin Command Centre • Welcome, $adminName"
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
            } else if (isOwnerView && summary != null) {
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
            } else if (isOwnerView) {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showExecKpis) {
                        LuxurySectionHeader(
                            eyebrow = "LIVE TELEMETRY • UMM AL QUWAIN",
                            title = "Executive Stock & Operations",
                            accentColor = RoyalBluePrimary
                        )

                        // Compact Executive Telemetry Rows (Above-the-Fold 6 Core KPIs: Inventory, Store Stock, Vehicle Stock, LPG Exchange, Today's Sales, Pending Ops)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExecutiveOverviewKpiTile(
                                title = "Inventory",
                                primaryValue = "${totalInvFull}F / ${totalInvEmpty}E",
                                secondaryValue = "Total ${totalInvFull + totalInvEmpty} cyl",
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
                                secondaryValue = "$activeVehicleCount Trucks",
                                icon = Icons.Default.LocalShipping,
                                accentColor = MetallicOrange,
                                onClick = onOpenVehicles,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_vehicles")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExecutiveOverviewKpiTile(
                                title = "LPG Exchange",
                                primaryValue = "${lpgExchanges.size}",
                                secondaryValue = "$todayExchangeCount on $selectedDate",
                                icon = Icons.Default.SwapHoriz,
                                accentColor = MetallicOrange,
                                onClick = if (isReadOnly) onOpenReturnHistory else onOpenDifferentGasReturn,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_lpg_exchange")
                            )
                            ExecutiveOverviewKpiTile(
                                title = "Today's Sales",
                                primaryValue = "$todaySales cyl",
                                secondaryValue = "Sold $selectedDate",
                                icon = Icons.Default.Sell,
                                accentColor = StatusAvailableGreen,
                                onClick = onOpenReports,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_sales")
                            )
                            ExecutiveOverviewKpiTile(
                                title = "Pending Ops",
                                primaryValue = "$totalPendingOps",
                                secondaryValue = "${pendingStoreTransfers.size} Appr • $totalPendingEmptyCount Emp",
                                icon = Icons.Default.WarningAmber,
                                accentColor = if (totalPendingOps > 0) StatusOutRed else StatusAvailableGreen,
                                onClick = onOpenPendingHoldAndAlerts,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exec_kpi_pending_ops")
                            )
                        }

                        // Row 3: Total LPG Stock • Total Industrial Gas Stock
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PremiumDashboardKpiCard(
                                title = "Total LPG Stock",
                                value = "${lpgFull}F / ${lpgEmpty}E",
                                subtitle = "11 • 22 • 44 KG (Arab & Emirates)",
                                icon = Icons.Default.PropaneTank,
                                accentColor = RoyalBluePrimary,
                                statusBadge = classifyCylinderStockStatus(lpgFull, lowThreshold, todaySales),
                                onClick = onOpenInventory,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_total_lpg_stock")
                            )
                            PremiumDashboardKpiCard(
                                title = "Industrial Gas Stock",
                                value = "${indFull}F / ${indEmpty}E",
                                subtitle = "O2, C2H2, Ar, CO2, N2, MCG",
                                icon = Icons.Default.Factory,
                                accentColor = SkyBlueSecondary,
                                statusBadge = classifyCylinderStockStatus(indFull, lowThreshold),
                                onClick = onOpenInventory,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_total_industrial_stock")
                            )
                        }

                        // Row 4: Total Stock Value (AED) • Today's Purchases
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PremiumDashboardKpiCard(
                                title = "Total Stock Value",
                                value = formatAedAmount(stockValueAed),
                                subtitle = "${totalInvFull + totalInvEmpty} Total Cylinders",
                                icon = Icons.Default.AccountBalanceWallet,
                                accentColor = RoyalBluePrimary,
                                onClick = onOpenInventory,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_total_stock_value")
                            )
                            PremiumDashboardKpiCard(
                                title = "Today's Purchases",
                                value = "$todayPurchases cyl",
                                subtitle = "${summary?.todayFullPurchases ?: 0}F • ${summary?.todayEmptyPurchases ?: 0}E Received",
                                icon = Icons.Default.AddShoppingCart,
                                accentColor = SkyBlueSecondary,
                                onClick = onOpenStore,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_today_purchases")
                            )
                        }

                        // Row 5: Low Stock Alerts • Empty Cylinder Stock
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PremiumDashboardKpiCard(
                                title = "Low Stock Alerts",
                                value = "$lowStockCount items",
                                subtitle = if (outOfStockCount > 0) "$outOfStockCount Out of Stock" else "Threshold ≤ $lowThreshold",
                                icon = Icons.Default.WarningAmber,
                                accentColor = if (outOfStockCount > 0) StatusOutRed else if (lowStockCount > 0) StatusLowOrange else StatusAvailableGreen,
                                statusBadge = when {
                                    outOfStockCount > 0 -> CylinderStockStatus.OUT_OF_STOCK
                                    lowStockCount > 0 -> CylinderStockStatus.LOW_STOCK
                                    else -> CylinderStockStatus.AVAILABLE
                                },
                                onClick = onOpenInventory,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_low_stock_alerts")
                            )
                            PremiumDashboardKpiCard(
                                title = "Empty Cylinder Stock",
                                value = "$totalInvEmpty cyl",
                                subtitle = "Store $storeEmpty • Fleet $vehEmpty • Cust $totalPendingEmptyCount",
                                icon = Icons.Default.Recycling,
                                accentColor = StatusFastMovingPurple,
                                onClick = onOpenInventory,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kpi_empty_cylinder_stock")
                            )
                        }

                        // Row 6: Staff & Vehicle Activity (Full-Width Live Telemetry Card)
                        PremiumDashboardKpiCard(
                            title = "Staff & Vehicle Activity",
                            value = "$onDutyStaffCount On Duty • $activeVehicleCount Trucks",
                            subtitle = "$onlineGpsStaffCount Live GPS Active • Tap for Fleet & Live Map",
                            icon = Icons.Default.Groups,
                            accentColor = RoyalBluePrimary,
                            statusBadge = if (onlineGpsStaffCount > 0 || onDutyStaffCount > 0) CylinderStockStatus.AVAILABLE else CylinderStockStatus.NORMAL,
                            onClick = onOpenLiveGpsTracking,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kpi_staff_vehicle_activity")
                        )

                        // Dedicated Arab Gas vs Emirates Gas Company-Wise Tracking Card
                        ArabVsEmiratesTrackingCard(
                            stockRows = companyStockRows,
                            onSelectBrandFilter = { onOpenInventory() }
                        )
                    }

                    // =============================================================
                    // LARGE PREMIUM QUICK ACTIONS (ROLE-GATED 3×3 GRID)
                    // =============================================================
                    if (showExecKpis) {
                        val canWriteStore = !isReadOnly && (!isSupervisor || com.example.data.model.SupervisorPermission.VIEW_INVENTORY_AND_STORE in supervisorPermissions)
                        val canWriteVehicles = !isReadOnly && (!isSupervisor || com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET in supervisorPermissions)
                        val canOpenReports = !isSupervisor || com.example.data.model.SupervisorPermission.VIEW_REPORTS in supervisorPermissions
                        val canOpenProductMaster = !isReadOnly && !isSupervisor

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_premium_quick_actions"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LuxurySectionHeader(
                                eyebrow = if (isReadOnly) "VIEW-ONLY TOOLS" else "MULTI-PRODUCT BATCH ENTRY",
                                title = "Quick Actions",
                                accentColor = MetallicOrange
                            )

                            if (!isReadOnly) {
                                // Row 1: Purchase Entry • Sales Entry • Staff Entry
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PremiumQuickActionButton(
                                        title = "Purchase Entry",
                                        subtitle = "Multi-Product",
                                        icon = Icons.Default.AddShoppingCart,
                                        accentColor = RoyalBluePrimary,
                                        enabled = canWriteStore,
                                        onClick = onQuickActionPurchase,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_purchase_entry")
                                    )
                                    PremiumQuickActionButton(
                                        title = "Sales Entry",
                                        subtitle = "Customer Sale",
                                        icon = Icons.Default.Sell,
                                        accentColor = StatusAvailableGreen,
                                        highlightOrange = true,
                                        enabled = canWriteVehicles,
                                        onClick = onQuickActionSales,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_sales_entry")
                                    )
                                    PremiumQuickActionButton(
                                        title = "Staff Entry",
                                        subtitle = "Fleet & Route",
                                        icon = Icons.Default.Badge,
                                        accentColor = SkyBlueSecondary,
                                        enabled = canWriteVehicles,
                                        onClick = onQuickActionStaffEntry,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_staff_entry")
                                    )
                                }

                                // Row 2: Empty Return • Stock Transfer • Stock Adjustment
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PremiumQuickActionButton(
                                        title = "Empty Return",
                                        subtitle = "LPG & Ind.",
                                        icon = Icons.Default.Recycling,
                                        accentColor = MetallicOrange,
                                        highlightOrange = true,
                                        enabled = canWriteStore,
                                        onClick = onQuickActionEmptyReturn,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_empty_return")
                                    )
                                    PremiumQuickActionButton(
                                        title = "Stock Transfer",
                                        subtitle = "Store ↔ Fleet",
                                        icon = Icons.Default.CompareArrows,
                                        accentColor = RoyalBluePrimary,
                                        enabled = canWriteStore,
                                        onClick = onQuickActionStockTransfer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_stock_transfer")
                                    )
                                    PremiumQuickActionButton(
                                        title = "Adjustment",
                                        subtitle = "Audit Entry",
                                        icon = Icons.Default.Tune,
                                        accentColor = StatusFastMovingPurple,
                                        enabled = canWriteStore,
                                        onClick = onQuickActionStockAdjustment,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_stock_adjustment")
                                    )
                                }
                            }

                            // Row 3: Product Master (Admin) • Reports • Calculator
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canOpenProductMaster) {
                                    PremiumQuickActionButton(
                                        title = "Product Master",
                                        subtitle = "Categories",
                                        icon = Icons.Default.Inventory2,
                                        accentColor = RoyalBluePrimary,
                                        onClick = onOpenProductMaster,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_product_master")
                                    )
                                }
                                if (canOpenReports) {
                                    PremiumQuickActionButton(
                                        title = "Reports",
                                        subtitle = "PDF & Excel",
                                        icon = Icons.Default.Assessment,
                                        accentColor = SkyBlueSecondary,
                                        onClick = onOpenReports,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_action_reports")
                                    )
                                }
                                PremiumQuickActionButton(
                                    title = "Calculator",
                                    subtitle = "Quick Calc",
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
                    }

                    // =============================================================
                    // PROMINENT C&A SMART EXCHANGE HIGHLIGHT CARD (ABOVE THE FOLD)
                    // =============================================================
                    val isDarkHero = LocalIsDarkTheme.current
                    val supervisorAllowsSmartExchange = !isSupervisor ||
                        com.example.data.model.SupervisorPermission.VIEW_SMART_EXCHANGE in supervisorPermissions
                    if (showSmartExchangeCard && supervisorAllowsSmartExchange) {
                    Surface(
                        onClick = onOpenSmartExchange,
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDarkHero) Color(0xFF0A241E) else Color(0xFFECFDF5),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.horizontalGradient(listOf(BrandGreenPrimary, RoyalElectricBlue))
                        ),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_open_smart_exchange")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        Brush.linearGradient(listOf(BrandGreenPrimary, RoyalElectricBlue))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "C&A Smart Exchange",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "C&A SMART EXCHANGE",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkHero) ArcticWhite else DeepNavyText
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = BrandGreenPrimary.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = if (isReadOnly) "VIEW ONLY" else "QR LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BrandGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isReadOnly) {
                                        "Monitor Full/Empty exchanges & $customerEmptyPendingCount pending customer returns"
                                    } else {
                                        "Full Sale + Empty Return + Auto Pending ($customerEmptyPendingCount open)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDarkHero) TextSecondaryDark else BrandGreenOnContainer
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Smart Exchange",
                                tint = BrandGreenPrimary
                            )
                        }
                    }
                    }

                    // Admin-Only QR SCAN Folder (Strictly hidden for Owner View)
                    if (!isReadOnly) {
                        Surface(
                            onClick = onOpenQrScanFolder,
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDarkHero) Color(0xFF0A2036) else Color(0xFFEFF6FF),
                            border = BorderStroke(
                                1.3.dp,
                                Brush.horizontalGradient(
                                    listOf(RoyalElectricBlue, Color(0xFF0F766E), MetallicOrangeBright)
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_open_qr_scan_folder")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            Brush.linearGradient(listOf(RoyalElectricBlue, Color(0xFF0F766E)))
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Open Admin QR SCAN Folder",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "QR SCAN",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkHero) ArcticWhite else DeepNavyText
                                    )
                                    Text(
                                        text = "13 Store Actions + Direct Cylinder Linking • $qrRegisteredCount QRs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDarkHero) ElectricBlueGlow else RoyalElectricBlue
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open QR SCAN",
                                    tint = if (isDarkHero) ElectricBlueGlow else RoyalElectricBlue
                                )
                            }
                        }
                    }
                }
            }
            }

            // =====================================================================
            // 2. QUICK NAVIGATION — CLEAN 2-ROW × 4-COLUMN ENTERPRISE GRID
            // =====================================================================
            if (dashboardConfig == null ||
                dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_QUICK_NAV) ||
                dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_LIVE_GPS_CARD) ||
                dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_STAFF_OPS_CARD) ||
                dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_SAD_EMPTY_REMINDERS)
            ) {
            item(key = "executive_quick_navigation_2rows") {
                val isDarkNav = LocalIsDarkTheme.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_quick_nav_grid"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LuxurySectionHeader(
                        eyebrow = if (isReadOnly) "OWNER MONITORING" else "EXECUTIVE COMMAND",
                        title = "Quick Navigation",
                        accentColor = RoyalElectricBlue
                    )
                    // Row 1: Inventory • Store • Vehicles • LPG Exchange (Owner -> Reports)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EnterpriseCompactNavTile(
                            title = "Inventory",
                            icon = Icons.Default.Inventory2,
                            accentColor = RoyalElectricBlue,
                            onClick = onOpenInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_nav_inventory")
                        )
                        EnterpriseCompactNavTile(
                            title = "Store",
                            icon = Icons.Default.Store,
                            accentColor = BrandGreenPrimary,
                            onClick = onOpenStore,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_nav_store")
                        )
                        EnterpriseCompactNavTile(
                            title = "Vehicles",
                            icon = Icons.Default.LocalShipping,
                            accentColor = MetallicOrange,
                            onClick = onOpenVehicles,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_nav_vehicles")
                        )
                        if (!isReadOnly) {
                            EnterpriseCompactNavTile(
                                title = "LPG Exch",
                                icon = Icons.Default.SwapHoriz,
                                accentColor = CategoryMetallicOrange,
                                onClick = onOpenDifferentGasReturn,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_nav_different_gas_return")
                            )
                        } else {
                            EnterpriseCompactNavTile(
                                title = "Reports",
                                icon = Icons.Default.Assessment,
                                accentColor = RoyalElectricBlue,
                                onClick = onOpenReports,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_reports_button")
                            )
                        }
                    }
                    // Row 2: Exchange History • Security • Staff Rewards • Emergency & Duty
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EnterpriseCompactNavTile(
                            title = "Exch Log",
                            icon = Icons.Default.History,
                            accentColor = RoyalElectricBlue,
                            onClick = onOpenReturnHistory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_nav_return_history")
                        )
                        if (!isSupervisor) {
                            EnterpriseCompactNavTile(
                                title = "Security",
                                icon = Icons.Default.Security,
                                accentColor = if (openInvalidScanCount > 0) ErrorDarkRed else RoyalElectricBlue,
                                badgeCount = openInvalidScanCount,
                                onClick = onOpenSecurityCenter,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_nav_security_center")
                            )
                        }
                        EnterpriseCompactNavTile(
                            title = "Rewards",
                            icon = Icons.Default.Stars,
                            accentColor = CategoryEmeraldGreen,
                            onClick = onOpenStaffCoinsRewards,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_staff_coins_rewards")
                        )
                        EnterpriseCompactNavTile(
                            title = "Emergency",
                            icon = Icons.Default.NotificationsActive,
                            accentColor = ErrorDarkRed,
                            onClick = onOpenEmergencyOrders,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_emergency_orders")
                        )
                    }

                    // Compact 4-Tile QR & Analytics Utility Bar (single horizontal row)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EnterpriseCompactNavTile(
                            title = "QR Hub",
                            icon = Icons.Default.QrCode2,
                            accentColor = RoyalElectricBlue,
                            onClick = onOpenCentralQrDashboard,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_central_qr_dashboard")
                        )
                        EnterpriseCompactNavTile(
                            title = "JINU",
                            icon = Icons.Default.LocalGasStation,
                            accentColor = BrandGreenPrimary,
                            badgeCount = jinuPendingCount,
                            onClick = onOpenJinuRefilling,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_jinu_refilling")
                        )
                        EnterpriseCompactNavTile(
                            title = "Old Emp",
                            icon = Icons.Default.Inventory,
                            accentColor = CategoryMetallicOrange,
                            badgeCount = oldEmptyHoldCount,
                            onClick = onOpenOldEmptyCollector,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_old_empty_collector")
                        )
                        EnterpriseCompactNavTile(
                            title = "QR Repl",
                            icon = Icons.Default.VerifiedUser,
                            accentColor = RoyalElectricBlue,
                            badgeCount = pendingQrReplaceCount,
                            onClick = onOpenQrReplacementAndPending,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_open_qr_replace_pending")
                        )
                    }

                    // Module 3, 5, 7 & 9 Enterprise Command Strip: Live GPS • Staff Ops • Customize
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_LIVE_GPS_CARD)) {
                            EnterpriseCompactNavTile(
                                title = "Live GPS",
                                icon = Icons.Default.MyLocation,
                                accentColor = BrandGreenPrimary,
                                badgeCount = onlineGpsStaffCount,
                                onClick = onOpenLiveGpsTracking,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_live_gps_tracking")
                            )
                        }
                        if (dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_STAFF_OPS_CARD)) {
                            EnterpriseCompactNavTile(
                                title = "Staff Ops",
                                icon = Icons.Default.Badge,
                                accentColor = RoyalElectricBlue,
                                badgeCount = pendingStoreTransfers.size,
                                onClick = onOpenStaffOperations,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_staff_operations")
                            )
                        }
                        if (!isReadOnly) {
                            EnterpriseCompactNavTile(
                                title = "Customize",
                                icon = Icons.Default.DashboardCustomize,
                                accentColor = MetallicOrange,
                                onClick = onOpenCustomizeDashboard,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_customize_dashboard_btn")
                            )
                        }
                        val canOpenAiAssistant = !isSupervisor ||
                            com.example.data.model.SupervisorPermission.VIEW_AI_ASSISTANT in supervisorPermissions
                        if (canOpenAiAssistant) {
                            EnterpriseCompactNavTile(
                                title = "AI Insights",
                                icon = Icons.Default.AutoAwesome,
                                accentColor = CategoryVioletBlue,
                                onClick = onOpenAiAssistant,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_open_ai_assistant")
                            )
                        }
                    }

                    // C&A GAS Enterprise 4.0 Hub Launch Card (CRM, Orders, UAE VAT 5%, Accounting, BI & Audit)
                    Surface(
                        onClick = onOpenEnterpriseHub,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDarkNav) Color(0xFF0F2238) else Color(0xFFF0F7FF),
                        border = BorderStroke(
                            1.3.dp,
                            Brush.horizontalGradient(listOf(RoyalElectricBlue, BrandGreenPrimary))
                        ),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_enterprise_4_hub_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(listOf(RoyalElectricBlue, BrandGreenPrimary))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Assessment,
                                    contentDescription = "C&A GAS Enterprise 4.0 Hub",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "ENTERPRISE 4.0 HUB",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkNav) ArcticWhite else DeepNavyText
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = RoyalElectricBlue.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (isReadOnly) "VIEW ONLY" else "UAE VAT 5%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RoyalElectricBlue,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Customer 360° • Orders • Smart Billing • Double-Entry Accounting • BI Reports",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDarkNav) TextSecondaryDark else Color(0xFF475569)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Enterprise 4.0 Hub",
                                tint = RoyalElectricBlue
                            )
                        }
                    }

                    if ((dashboardConfig == null || dashboardConfig.isVisible(com.example.data.repository.DashboardWidgetId.ADMIN_SAD_EMPTY_REMINDERS)) &&
                        (brandEmptyPending.isNotEmpty() || activeSadReminders.isNotEmpty())
                    ) {
                        com.example.ui.components.SadEmptyCylinderReminderCard(
                            pendingSummaries = brandEmptyPending,
                            activeReminders = activeSadReminders,
                            onOpenPendingRecord = onOpenSmartExchange
                        )
                    }

                    // Compact Live LPG Analytics & Reports Shortcut Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onOpenLpgAnalytics,
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkNav) Color(0xFF0E1D34) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MetallicOrangeBright.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("dashboard_open_lpg_analytics_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ShowChart,
                                    contentDescription = "Open Live LPG Analytics",
                                    tint = MetallicOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Live LPG Trends",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkNav) ArcticWhite else DeepNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (!isReadOnly) {
                            FilledTonalButton(
                                onClick = onOpenReports,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_reports_button")
                            ) {
                                Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reports", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { showThresholdDialog = true },
                                modifier = Modifier.testTag("dashboard_threshold_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Low Stock Threshold", modifier = Modifier.size(16.dp))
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

            item(key = "automated_live_stock_summary") {
                EnterpriseExpandableSection(
                    title = "Live Automated QR Stock Reconciliation",
                    subtitle = "8-Bucket real-time cylinder location & fill status",
                    icon = Icons.Default.QrCodeScanner,
                    expanded = dashboardAccordion.isExpanded("automated_qr"),
                    onToggle = { dashboardAccordion.toggle("automated_qr") },
                    headerTestTag = "accordion_automated_qr_header",
                    contentTestTag = "accordion_automated_qr_content",
                    accentColor = BrandGreenPrimary,
                    badgeText = "$qrRegisteredCount QRs"
                ) {
                    AutomatedLiveStockCard(
                        summary = automatedStockSummary,
                        onOpenSmartBatchQr = if (isReadOnly) null else onOpenSmartBatchQr
                    )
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

            item(key = "admin_manual_stock_lock_control") {
                val unlockedCount = remember(manualStockPermissions) {
                    manualStockPermissions.count { it.isUnlocked }
                }
                EnterpriseExpandableSection(
                    title = "Manual Stock Entry Security & Audit",
                    subtitle = "Admin-only lock controls & staff unlock history",
                    icon = Icons.Default.Security,
                    expanded = dashboardAccordion.isExpanded("manual_lock"),
                    onToggle = { dashboardAccordion.toggle("manual_lock") },
                    headerTestTag = "accordion_manual_lock_header",
                    contentTestTag = "accordion_manual_lock_content",
                    accentColor = if (unlockedCount > 0) MetallicOrange else RoyalElectricBlue,
                    badgeText = if (unlockedCount > 0) "$unlockedCount UNLOCKED" else "LOCKED"
                ) {
                    ManualStockLockControlCard(
                        users = users,
                        permissions = manualStockPermissions,
                        auditLogs = manualStockAuditLogs,
                        isReadOnly = isReadOnly,
                        onGrantUnlock = onGrantManualStockUnlock,
                        onRevokeUnlock = onRevokeManualStockUnlock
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
