package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToDrive
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.StartupSoundStyle
import androidx.compose.material.icons.filled.CreateNewFolder
import com.example.data.local.AdminCredentialsState
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.local.SupervisorPermissionConfigEntity
import com.example.data.model.AutoLogoutMode
import com.example.data.model.CompanyStockRow
import com.example.data.model.ProductCategory
import com.example.data.model.ProductUnitType
import com.example.data.model.SupervisorPermission
import com.example.data.model.ThemePreset
import com.example.data.model.TransactionDisplayItem
import com.example.data.model.UserRole
import com.example.data.remote.WorkspaceConnectionState
import com.example.export.DriveBackupState
import com.example.permissions.AppPermissionsStatus
import com.example.ui.components.AddStaffVehicleDialog
import com.example.ui.components.AppUpdateSettingsCard
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.CategoryEditorDialog
import com.example.ui.components.CategoryFolderGrid
import com.example.ui.components.CategoryFolderStat
import com.example.ui.components.DynamicCategoryFolderGrid
import com.example.ui.components.DynamicCategoryFolderStat
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.OpenedCategoryFolderHeader
import com.example.ui.components.OpenedDynamicCategoryFolderHeader
import com.example.ui.components.OpenedSectionFolderHeader
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.components.AdminReorderableProductRow
import com.example.ui.components.ProductDeleteConfirmDialog
import com.example.ui.components.ProductEditorDialog
import com.example.ui.components.ProductSearchEngine
import com.example.ui.components.QuickItemSearchBar
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.SupplierFormInput
import com.example.ui.components.SupplierManagementSection
import com.example.ui.components.categoryIconForKey
import com.example.ui.components.categoryVisualStyle
import com.example.ui.components.luxuryTapScale
import com.example.update.AppUpdateUiState
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandGreenOnContainer
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSettingsScreen(
    users: List<UserAccountEntity>,
    vehicles: List<VehicleEntity> = emptyList(),
    products: List<ProductEntity>,
    categories: List<ProductCategoryEntity> = emptyList(),
    companyStockRows: List<CompanyStockRow> = emptyList(),
    googleEmail: String = "",
    workspaceState: WorkspaceConnectionState = WorkspaceConnectionState.Checking,
    driveBackupState: DriveBackupState = DriveBackupState(),
    permissionsStatus: AppPermissionsStatus = AppPermissionsStatus(),
    pendingDriveRestoreJson: String? = null,
    themePreset: ThemePreset = ThemePreset.EMERALD_CORPORATE,
    darkModeEnabled: Boolean = false,
    soundEnabled: Boolean = true,
    startupSoundStyle: StartupSoundStyle = StartupSoundStyle.ROYAL_FANFARE,
    autoLoginEnabled: Boolean = true,
    autoLogoutMode: AutoLogoutMode = AutoLogoutMode.OFF,
    adminCredentials: AdminCredentialsState = AdminCredentialsState(),
    adminPinState: com.example.data.local.AdminPinState = com.example.data.local.AdminPinState(),
    onSetupAdminPin: (newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(true, "Saved") },
    onChangeAdminPin: (currentPin: String, newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit = { _, _, _, cb -> cb(true, "Updated") },
    onRecoverAdminPin: (verificationInput: String, newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit = { _, _, _, cb -> cb(true, "Recovered") },
    authorizedMobiles: List<com.example.data.local.AuthorizedMobileEntity> = emptyList(),
    onUpdateStaffPermissions: (targetStaffUserId: Long, permissions: Set<com.example.data.model.StaffFeaturePermission>) -> Unit = { _, _ -> },
    ownerViewConfigured: Boolean = false,
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckForAppUpdate: () -> Unit = {},
    onOpenAppUpdate: () -> Unit = {},
    onThemePresetChanged: (ThemePreset) -> Unit = {},
    onDarkModeChanged: (Boolean) -> Unit = {},
    onSoundEnabledChanged: (Boolean) -> Unit = {},
    onStartupSoundStyleChanged: (StartupSoundStyle) -> Unit = {},
    onAutoLoginChanged: (Boolean) -> Unit = {},
    onAutoLogoutModeChanged: (AutoLogoutMode) -> Unit = {},
    onUpdateAdminCredentials: (currentPassword: String, newUsername: String, newPassword: String, newRecoveryEmail: String) -> Unit = { _, _, _, _ -> },
    onUpdateOwnerViewPassword: (currentAdminPassword: String, newOwnerPassword: String, confirmOwnerPassword: String) -> Unit = { _, _, _ -> },
    onPreviewStartupSplash: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onRegenerateInviteCode: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    onGrantAllPermissionsAndDrive: () -> Unit = {},
    onToggleAutoDriveBackup: (Boolean) -> Unit = {},
    onBackUpToDriveNow: () -> Unit = {},
    onRestoreFromDriveNow: () -> Unit = {},
    onConfirmDriveRestore: () -> Unit = {},
    onDismissDriveRestore: () -> Unit = {},
    onRefreshPermissions: () -> Unit = {},
    onAddStaffAndVehicle: (staffName: String, vehicleName: String, pin: String) -> Unit = { _, _, _ -> },
    onAddSupervisor: (supervisorName: String, pin: String) -> Unit = { _, _ -> },
    allSupervisorPermissions: List<SupervisorPermissionConfigEntity> = emptyList(),
    onUpdateSupervisorPermissions: (supervisorUserId: Long, permissions: Set<SupervisorPermission>) -> Unit = { _, _ -> },
    onUpdateStaffName: (userId: Long, newDisplayName: String, newVehicleName: String?) -> Unit = { _, _, _ -> },
    onUpdatePin: (userId: Long, newPin: String) -> Unit,
    onCreateCategory: (name: String, description: String, iconKey: String, categoryType: String, isActive: Boolean) -> Unit = { _, _, _, _, _ -> },
    onUpdateCategory: (categoryId: Long, name: String, description: String, iconKey: String, categoryType: String, isActive: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteOrArchiveCategory: (ProductCategoryEntity) -> Unit = {},
    onMoveCategoryOrder: (categoryId: Long, delta: Int) -> Unit = { _, _ -> },
    onAddProduct: (ProductCategory, String, String) -> Unit,
    onAddProductExtended: ((category: ProductCategory, categoryId: Long, name: String, cylinderSizeKg: String, unit: String, description: String, iconKey: String, isActive: Boolean, unitType: ProductUnitType) -> Unit)? = null,
    onUpdateProduct: (productId: Long, category: ProductCategory, name: String, cylinderSizeKg: String, isActive: Boolean) -> Unit = { _, _, _, _, _ -> },
    onUpdateProductExtended: ((productId: Long, category: ProductCategory, categoryId: Long, name: String, cylinderSizeKg: String, unit: String, description: String, iconKey: String, isActive: Boolean, unitType: ProductUnitType) -> Unit)? = null,
    onDeleteOrDeactivateProduct: (productId: Long) -> Unit = {},
    onReorderProducts: (orderedProductIds: List<Long>) -> Unit = {},
    onToggleProductActive: (ProductEntity) -> Unit,
    onToggleProductManualTrips: ((productId: Long, enabled: Boolean) -> Unit)? = null,
    onExportBackupJson: suspend () -> String,
    onRestoreBackupJson: (String) -> Unit,
    activeLanguage: com.example.i18n.AppLanguage = com.example.i18n.AppLanguage.ENGLISH,
    onSelectLanguage: (com.example.i18n.AppLanguage) -> Unit = {},
    onOpenLiveGpsTracking: () -> Unit = {},
    onOpenStaffOperations: () -> Unit = {},
    onMessage: (String) -> Unit,
    authorizedMobileCount: Int = 0,
    activeDeviceCount: Int = 0,
    securityAlertCount: Int = 0,
    suppliers: List<SupplierEntity> = emptyList(),
    allTransactions: List<TransactionDisplayItem> = emptyList(),
    onAddSupplier: (SupplierFormInput) -> Unit = {},
    onUpdateSupplier: (Long, SupplierFormInput) -> Unit = { _, _ -> },
    onToggleSupplierActive: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteOrArchiveSupplier: (Long) -> Unit = {},
    externalProductSearch: String? = null,
    onConsumeExternalProductSearch: () -> Unit = {},
    onOpenSecurityCenter: () -> Unit = {},
    onOpenQrStickerSettings: () -> Unit = {},
    onOpenStaffQrBatchHistory: () -> Unit = {},
    onOpenVehicleQrTransfer: () -> Unit = {},
    manualStockPermissions: List<com.example.data.local.ManualStockPermissionEntity> = emptyList(),
    manualStockAuditLogs: List<com.example.data.local.ManualStockAuditLogEntity> = emptyList(),
    onUnlockStaffManualWithPassword: suspend (
        rawPassword: String,
        targetStaffId: Long,
        allowedScopesCsv: String,
        reason: String,
        durationMinutes: Long
    ) -> com.example.data.model.OperationResult = { _, _, _, _, _ ->
        com.example.data.model.OperationResult.ValidationError("Unavailable")
    },
    onLockStaffManualImmediately: suspend (targetStaffId: Long, reason: String) -> com.example.data.model.OperationResult = { _, _ ->
        com.example.data.model.OperationResult.ValidationError("Unavailable")
    },
    notificationPreferences: com.example.data.local.NotificationPreferences = com.example.data.local.NotificationPreferences(),
    onUpdateNotificationPreferences: (com.example.data.local.NotificationPreferences) -> Unit = {},
    operatingMode: com.example.data.local.AppOperatingMode = com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
    onOperatingModeChanged: (com.example.data.local.AppOperatingMode) -> Unit = {},
    resetBackups: List<com.example.data.local.ResetSnapshotBackupEntity> = emptyList(),
    onVerifyAdminPinForReset: suspend (String) -> com.example.data.model.OperationResult = {
        com.example.data.model.OperationResult.ValidationError("Unavailable")
    },
    onExecuteTestingDataReset: (
        adminPin: String,
        typedConfirmation: String,
        finalConfirmed: Boolean,
        onComplete: (com.example.data.model.OperationResult) -> Unit
    ) -> Unit = { _, _, _, cb ->
        cb(com.example.data.model.OperationResult.ValidationError("Unavailable"))
    },
    initialTab: Int = 0,
    onBack: (() -> Unit)? = null,
    onLogout: () -> Unit
) {
    if (onBack != null) {
        androidx.activity.compose.BackHandler(onBack = onBack)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedSettingsFolder by remember { mutableStateOf<SettingsFolderSection?>(null) }
    var selectedProductCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var selectedDynamicCategoryId by remember { mutableStateOf<Long?>(null) }
    var productSearchQuery by remember { mutableStateOf("") }
    var productStatusFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Active, 2 = Inactive
    var editingPinUser by remember { mutableStateOf<UserAccountEntity?>(null) }
    var editingNameUser by remember { mutableStateOf<UserAccountEntity?>(null) }
    var showAddStaffDialog by remember { mutableStateOf(false) }
    var showAddSupervisorDialog by remember { mutableStateOf(false) }
    var configuringSupervisorUser by remember { mutableStateOf<UserAccountEntity?>(null) }
    var configuringStaffPermissionsUser by remember { mutableStateOf<UserAccountEntity?>(null) }
    var showAdminPinManageDialog by remember { mutableStateOf(false) }
    var showAdminPinRecoveryDialog by remember { mutableStateOf(false) }
    var pendingOperatingModeConfirm by remember { mutableStateOf<com.example.data.local.AppOperatingMode?>(null) }

    LaunchedEffect(externalProductSearch) {
        if (!externalProductSearch.isNullOrBlank()) {
            activeTab = 1
            productSearchQuery = externalProductSearch
            selectedProductCategory = null
            selectedDynamicCategoryId = null
            onConsumeExternalProductSearch()
        }
    }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ProductCategoryEntity?>(null) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showEditAdminCredentialsDialog by remember { mutableStateOf(false) }
    var showEditOwnerViewPasswordDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val stockByProductId = remember(companyStockRows) {
        companyStockRows.associateBy { it.product.id }
    }

    val dynamicFolderStats = remember(categories, products, stockByProductId) {
        categories.map { cat ->
            val catProds = products.filter {
                it.categoryId == cat.id || (it.categoryId == 0L && it.category == cat.legacyEnum)
            }
            val fullSum = catProds.sumOf { stockByProductId[it.id]?.totalFull ?: 0 }
            val emptySum = catProds.sumOf { stockByProductId[it.id]?.totalEmpty ?: 0 }
            DynamicCategoryFolderStat(
                category = cat,
                itemCount = catProds.size,
                activeItemCount = catProds.count { it.isActive },
                fullTotal = fullSum,
                emptyTotal = emptySum
            )
        }
    }

    val productFolderStats = remember(products) {
        ProductCategory.activeEntries.map { cat ->
            val catProds = products.filter { it.category == cat }
            CategoryFolderStat(
                category = cat,
                itemCount = catProds.size,
                fullTotal = catProds.count { it.isActive },
                emptyTotal = catProds.count { !it.isActive }
            )
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        onMessage(
            if (granted) "Notification permission granted! Connecting Google Drive..."
            else "Notifications optional. Connecting Google Drive backup..."
        )
        onGrantAllPermissionsAndDrive()
    }

    val quickActionNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted) {
            onMessage("Notification permission denied. Enable Android notifications to use Quick Notification Actions.")
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onExportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    onMessage("Database backup exported successfully.")
                } catch (e: Exception) {
                    onMessage("Backup failed: ${e.message}")
                }
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    pendingRestoreJson = json
                }
            } catch (e: Exception) {
                onMessage("Could not read backup file: ${e.message}")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BrandHeaderBanner(
            title = if (activeTab == 1) "Product & Category Master" else "Admin Settings",
            subtitle = "Category Folders • PIN Security, Cloud Backup & Product Master",
            headerGradient = RoleHeaderPalettes.AdminGradient,
            accentBarColor = RoleHeaderPalettes.AdminAccent,
            trailingContent = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }
            }
        )

        val isDarkTabs = LocalIsDarkTheme.current
        TabRow(
            selectedTabIndex = activeTab,
            containerColor = if (isDarkTabs) ObsidianDeep else PureWhite,
            contentColor = if (isDarkTabs) ArcticWhite else MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                if (activeTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                        height = 2.5.dp,
                        color = if (isDarkTabs) MetallicOrangeBright else MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                selectedContentColor = if (isDarkTabs) ArcticWhite else MaterialTheme.colorScheme.primary,
                unselectedContentColor = if (isDarkTabs) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text("Settings Folders", fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                selectedContentColor = if (isDarkTabs) ArcticWhite else MaterialTheme.colorScheme.primary,
                unselectedContentColor = if (isDarkTabs) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text("Product Master (${products.size})", fontWeight = FontWeight.SemiBold) }
            )
        }

        if (activeTab == 0) {
            val isDark = LocalIsDarkTheme.current
            val showCloudBackup = selectedSettingsFolder == SettingsFolderSection.CLOUD_BACKUP
            val showSecurityPins = selectedSettingsFolder == SettingsFolderSection.SECURITY_PINS
            val showAppTheme = selectedSettingsFolder == SettingsFolderSection.APP_THEME
            val showSupplierMaster = selectedSettingsFolder == SettingsFolderSection.SUPPLIER_MASTER

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Admin-Only OPERATING MODE Setting (Temporary Manual Operations vs QR Operations Ready)
                item(key = "admin_operating_mode_setting_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) ObsidianElevated else Color(0xFFEAF3FF),
                        border = BorderStroke(1.4.dp, Color(0xFF1570EF).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_operating_mode_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = com.example.i18n.tr(com.example.i18n.StrKey.OPERATING_MODE_TITLE),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ArcticWhite else Color(0xFF0A4DA2)
                            )
                            Text(
                                text = "Admin-only setting. All QR modules stay preserved and switching modes never deletes manual sales history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDark) PlatinumMuted else DarkSlateSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val isManual = operatingMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
                                Button(
                                    onClick = {
                                        if (!isManual) {
                                            pendingOperatingModeConfirm = com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isManual) Color(0xFF1570EF) else Color.White,
                                        contentColor = if (isManual) Color.White else Color(0xFF0A4DA2)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("operating_mode_temporary_manual")
                                ) {
                                    Text(
                                        text = com.example.i18n.tr(com.example.i18n.StrKey.OPERATING_MODE_TEMPORARY_MANUAL),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (isManual) {
                                            pendingOperatingModeConfirm = com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!isManual) Color(0xFF0E8A4E) else Color.White,
                                        contentColor = if (!isManual) Color.White else Color(0xFF0E8A4E)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("operating_mode_qr_ready")
                                ) {
                                    Text(
                                        text = com.example.i18n.tr(com.example.i18n.StrKey.OPERATING_MODE_QR_READY),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "admin_reset_testing_data_section") {
                    AdminTestingDataResetCard(
                        resetBackups = resetBackups,
                        onVerifyAdminPin = onVerifyAdminPinForReset,
                        onExecuteReset = onExecuteTestingDataReset
                    )
                }

                item(key = "settings_category_folders") {
                    SettingsCategoryFolderGrid(
                        selectedFolder = selectedSettingsFolder,
                        staffCount = users.count { it.role == UserRole.STAFF },
                        productCount = products.size,
                        supplierCount = suppliers.size,
                        onSelectFolder = { folder ->
                            if (folder == SettingsFolderSection.PRODUCT_MASTER) {
                                activeTab = 1
                            } else {
                                selectedSettingsFolder = if (selectedSettingsFolder == folder) null else folder
                            }
                        }
                    )
                }

                // v9.5.0 Section 6: STAFF MANUAL ENTRY ACCESS (Admin Password Verification & Lock/Unlock)
                item(key = "v95_staff_manual_entry_access_admin_card") {
                    com.example.ui.components.StaffManualEntryAccessAdminCard(
                        staffUsers = users.filter { it.role == UserRole.STAFF && it.isActive },
                        permissions = manualStockPermissions,
                        auditLogs = manualStockAuditLogs,
                        onUnlockWithAdminPassword = onUnlockStaffManualWithPassword,
                        onLockImmediately = onLockStaffManualImmediately
                    )
                }

                item(key = "language_and_enterprise_controls_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) ObsidianElevated else PureWhite,
                        border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_language_and_ops_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "App Language & RTL (6 Languages)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else DeepNavyText
                                    )
                                    Text(
                                        text = "English • മലയാളം • العربية (RTL) • தமிழ் • پښتو (RTL) • हिन्दी",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) PlatinumMuted else DarkSlateSecondary
                                    )
                                }
                                com.example.ui.components.LanguageSelectorPill(
                                    currentLanguage = activeLanguage,
                                    onSelectLanguage = onSelectLanguage,
                                    testTag = "settings_language_selector"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenLiveGpsTracking,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_open_live_gps")
                                ) {
                                    Text("Live GPS & Retention", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenStaffOperations,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_open_staff_ops")
                                ) {
                                    Text("Attendance & Reminders", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                item(key = "qr_sticker_settings_card") {
                    Surface(
                        onClick = onOpenQrStickerSettings,
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) ObsidianElevated else ElectricBlueSoft,
                        border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_open_qr_sticker_settings")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "QR Sticker Settings",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "Continuous QR serial generation (CAG-0001…), 40×40 mm PDF printing & damaged sticker reprints",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDark) PlatinumMuted else DarkSlateSecondary
                                )
                            }
                            Text(
                                text = "OPEN",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = RoyalElectricBlue
                            )
                        }
                    }
                }

                item(key = "notification_preferences_and_quick_actions") {
                    com.example.ui.components.NotificationPreferencesPanel(
                        preferences = notificationPreferences,
                        onPreferencesChange = onUpdateNotificationPreferences,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !com.example.notifications.OperationsQuickNotificationManager.hasNotificationPermission(context)
                            ) {
                                quickActionNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }

                selectedSettingsFolder?.let { openFolder ->
                    item(key = "settings_opened_folder_header_${openFolder.name}") {
                        OpenedSectionFolderHeader(
                            title = openFolder.title,
                            subtitle = openFolder.subtitle,
                            accentColor = openFolder.primaryColor,
                            containerColor = if (isDark) openFolder.darkContainer else openFolder.lightContainer,
                            onContainerColor = if (isDark) openFolder.darkOnContainer else openFolder.lightOnContainer,
                            icon = openFolder.icon,
                            onClose = { selectedSettingsFolder = null }
                        )
                    }
                }

                if (showSupplierMaster) {
                    item(key = "settings_supplier_master_section") {
                        SupplierManagementSection(
                            suppliers = suppliers,
                            allTransactions = allTransactions,
                            onAddSupplier = onAddSupplier,
                            onUpdateSupplier = onUpdateSupplier,
                            isAdmin = true,
                            onToggleSupplierActive = { sup, active -> onToggleSupplierActive(sup.id, active) },
                            onDeleteOrArchiveSupplier = { sup -> onDeleteOrArchiveSupplier(sup.id) }
                        )
                    }
                }

                if (showAppTheme) {
                    item {
                        AppUpdateSettingsCard(
                            state = appUpdateState,
                            onCheckForUpdate = onCheckForAppUpdate,
                            onOpenUpdateDialog = onOpenAppUpdate
                        )
                    }
                }
                if (showCloudBackup) {
                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = BrandGreenPrimary
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = BrandGreenPrimary.copy(alpha = 0.14f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.CloudSync, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Online Cloud Sync (${vehicles.size} Vehicles)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (googleEmail.isNotBlank()) {
                                Text(
                                    text = "Signed in as: $googleEmail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (workspaceState is WorkspaceConnectionState.Connected) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, BrandGreenPrimary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_only_staff_invite_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "ADMIN-ONLY STAFF INVITE CODE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = workspaceState.inviteCode,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BrandGreenPrimary,
                                            modifier = Modifier.testTag("admin_staff_invite_code_value")
                                        )
                                        Text(
                                            text = "Connected devices: ${workspaceState.memberCount} • Hidden from public Login screen for security",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cb?.setPrimaryClip(
                                                        ClipData.newPlainText("C&A GAS Staff Invite Code", workspaceState.inviteCode)
                                                    )
                                                    onMessage("Staff Invite Code copied: ${workspaceState.inviteCode}")
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("admin_copy_invite_code_btn")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite code", modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Copy", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(
                                                                Intent.EXTRA_TEXT,
                                                                "C&A GAS Staff Workspace Invite Code: ${workspaceState.inviteCode}"
                                                            )
                                                        }
                                                        context.startActivity(Intent.createChooser(sendIntent, "Share Staff Invite Code"))
                                                    }.onFailure {
                                                        onMessage("Unable to share invite code on this device.")
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("admin_share_invite_code_btn")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = "Share invite code", modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Share", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = onRegenerateInviteCode,
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .weight(1.2f)
                                                    .testTag("admin_regenerate_invite_code_btn")
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = "Regenerate invite code", modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Regenerate", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_sync_now_button")
                                ) {
                                    Text("Sync All Now", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = onGoogleSignOut,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_google_signout_button")
                                ) {
                                    Text("Sign Out Google")
                                }
                            }
                        }
                    }
                }

                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = RoyalElectricBlue
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.AddToDrive, contentDescription = null, tint = BrandGreenPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "App Permissions & Auto Google Drive",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Play-compliant permissions & automatic Drive cloud backup",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AssistChip(
                                    onClick = {
                                        if (permissionsStatus.requiresNotificationPrompt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (permissionsStatus.notificationsGranted) Icons.Default.CheckCircle else Icons.Default.Security,
                                            contentDescription = null,
                                            tint = if (permissionsStatus.notificationsGranted) BrandGreenPrimary else BrandRedSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            if (permissionsStatus.notificationsGranted) "Notifications: OK" else "Notifications: Grant"
                                        )
                                    },
                                    modifier = Modifier.testTag("perm_chip_notifications")
                                )
                                AssistChip(
                                    onClick = onGrantAllPermissionsAndDrive,
                                    leadingIcon = {
                                        Icon(
                                            if (driveBackupState.driveAuthorized) Icons.Default.CloudDone else Icons.Default.AddToDrive,
                                            contentDescription = null,
                                            tint = if (driveBackupState.driveAuthorized) BrandGreenPrimary else BrandRedSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(if (driveBackupState.driveAuthorized) "Google Drive: Connected" else "Google Drive: Authorize")
                                    },
                                    modifier = Modifier.testTag("perm_chip_drive")
                                )
                                AssistChip(
                                    onClick = onRefreshPermissions,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (permissionsStatus.networkConnected) BrandGreenPrimary else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(if (permissionsStatus.networkConnected) "Internet: Online" else "Internet: Offline")
                                    }
                                )
                                AssistChip(
                                    onClick = {},
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = BrandGreenPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Storage Picker: SAF Ready") }
                                )
                            }

                            Button(
                                onClick = {
                                    if (permissionsStatus.requiresNotificationPrompt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onGrantAllPermissionsAndDrive()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_all_permissions_drive_button")
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (permissionsStatus.allCoreGranted)
                                        "All App Permissions & Auto Drive Active"
                                    else
                                        "Enable All Permissions & Auto Google Drive"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto Backup to Google Drive",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Automatically saves CONCORD_ATOZ_GAS_AUTO_BACKUP.json on changes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = driveBackupState.autoBackupEnabled,
                                    onCheckedChange = onToggleAutoDriveBackup,
                                    modifier = Modifier.testTag("auto_drive_backup_switch")
                                )
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = driveBackupState.lastStatusMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (driveBackupState.lastBackupAtMs > 0L) {
                                        val timeLabel = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                                            .format(Date(driveBackupState.lastBackupAtMs))
                                        Text(
                                            text = "Last Drive Backup: $timeLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onBackUpToDriveNow,
                                    enabled = !driveBackupState.isBackingUp && !driveBackupState.isRestoring,
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("drive_backup_now_button")
                                ) {
                                    if (driveBackupState.isBackingUp) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backup Drive")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onRestoreFromDriveNow,
                                    enabled = !driveBackupState.isBackingUp && !driveBackupState.isRestoring,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("drive_restore_now_button")
                                ) {
                                    if (driveBackupState.isRestoring) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore Drive")
                                    }
                                }
                            }
                        }
                    }
                }
                } // end if (showCloudBackup)

                if (showSecurityPins) {
                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = MetallicOrange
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
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Security, contentDescription = null, tint = MetallicOrange)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Corporate Security Center (+971 & Devices)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "$authorizedMobileCount +971 Authorized • $activeDeviceCount Active Devices • $securityAlertCount Alerts",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Button(
                                    onClick = onOpenSecurityCenter,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("settings_open_security_center_btn")
                                ) {
                                    Text("Manage", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                item {
                    LuxuryGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_qr_batch_history_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Staff Smart QR Batch History & Discrepancies",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Monitor staff QR batch entries, offline sync queue & verification audits",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onOpenStaffQrBatchHistory,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("settings_open_qr_batch_history_btn")
                            ) {
                                Text("View", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item {
                    LuxuryGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Vehicle Stock Transfer (Smart QR & Manual)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Vehicle-to-Vehicle Full/Empty transfers, independent counts, overrides & audited corrections",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onOpenVehicleQrTransfer,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("settings_open_vehicle_qr_transfer_btn")
                            ) {
                                Text("Open", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item {
                    LuxurySectionHeader(
                        eyebrow = "ACCESS CONTROL",
                        title = "Admin & Staff Name / PIN (${users.size})",
                        accentColor = RoyalElectricBlue,
                        trailing = {
                            Button(
                                onClick = { showAddStaffDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                modifier = Modifier.testTag("settings_add_staff_button")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Staff", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                }

                item {
                    AdminPinManagementCard(
                        adminPinState = adminPinState,
                        onOpenSetOrChangePin = { showAdminPinManageDialog = true },
                        onOpenRecoverPin = { showAdminPinRecoveryDialog = true }
                    )
                }

                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = RoyalElectricBlue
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
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = BrandGreenPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Admin Username, Password & Gmail Recovery",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (adminCredentials.isConfigured) {
                                                "Username: ${adminCredentials.username}  •  Gmail: ${adminCredentials.recoveryEmail}"
                                            } else {
                                                "Not configured yet — set Admin username & password"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showEditAdminCredentialsDialog = true },
                                    modifier = Modifier.testTag("edit_admin_credentials_button")
                                ) {
                                    Text("Update")
                                }
                            }
                        }
                    }
                }

                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = MetallicOrange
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
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = BrandGreenPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Owner View (Read-Only) 4-Digit PIN",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (ownerViewConfigured) {
                                                "Active • Single 4-digit view-only PIN (no entry or modification)"
                                            } else {
                                                "Not created yet — set one 4-digit view-only PIN for Owner"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showEditOwnerViewPasswordDialog = true },
                                    modifier = Modifier.testTag("edit_owner_view_password_button")
                                ) {
                                    Text(if (ownerViewConfigured) "Change" else "Create")
                                }
                            }
                        }
                    }
                }

                items(users.filter { it.role == UserRole.STAFF }, key = { it.id }) { user ->
                    val linkedVehicle = vehicles.firstOrNull { it.staffUserId == user.id }
                    val staffMobile = authorizedMobiles.firstOrNull { it.isActive && it.staffUserId == user.id }
                    val staffPerms = if (staffMobile != null) {
                        com.example.data.model.StaffFeaturePermission.parseCsv(staffMobile.allowedFeaturesCsv)
                    } else {
                        com.example.data.model.StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
                    }
                    val hasPinConfigured = user.pinHash.isNotBlank() || user.pin.isNotBlank()
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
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
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = BrandGreenPrimary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (linkedVehicle != null) {
                                            Text(
                                                text = "Vehicle: ${linkedVehicle.name}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrandGreenPrimary
                                            )
                                        }
                                        Text(
                                            text = "${if (hasPinConfigured) "PIN: Configured" else "PIN: Not Set"} • ${staffPerms.size}/${com.example.data.model.StaffFeaturePermission.entries.size} permissions",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { editingNameUser = user },
                                    modifier = Modifier.testTag("edit_name_${user.username}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit name for ${user.displayName}",
                                        tint = BrandGreenPrimary
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { configuringStaffPermissionsUser = user },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("configure_staff_permissions_${user.username}")
                                ) {
                                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Permissions", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { editingPinUser = user },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("change_pin_${user.username}")
                                ) {
                                    Text("Change PIN")
                                }
                            }
                        }
                    }
                }

                // Supervisor Role Account & Permission Management Section (Admin-Only)
                item {
                    Spacer(Modifier.height(6.dp))
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        accentGlow = RoleHeaderPalettes.SupervisorAccent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Supervisor Accounts & Permissions",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Admin-configurable module & toolbar access • Least-privilege default • Every action audit-logged",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { showAddSupervisorDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = RoleHeaderPalettes.SupervisorAccent),
                                modifier = Modifier.testTag("add_supervisor_account_button")
                            ) {
                                Text("+ Supervisor", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                items(users.filter { it.role == UserRole.SUPERVISOR }, key = { "sup_${it.id}" }) { supUser ->
                    val supConfig = allSupervisorPermissions.firstOrNull { it.supervisorUserId == supUser.id }
                    val grantedPerms = SupervisorPermission.parseCsv(supConfig?.grantedPermissionsCsv)
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        accentGlow = RoleHeaderPalettes.SupervisorAccent.copy(alpha = 0.35f)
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
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = RoleHeaderPalettes.SupervisorAccent
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "${supUser.displayName} (SUPERVISOR)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val supHasPin = supUser.pinHash.isNotBlank() || supUser.pin.isNotBlank()
                                        Text(
                                            text = "${if (supHasPin) "PIN: Configured" else "PIN: Not Set"} • ${grantedPerms.size}/${SupervisorPermission.entries.size} permissions granted",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { configuringSupervisorUser = supUser },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoleHeaderPalettes.SupervisorAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("configure_supervisor_permissions_${supUser.username}")
                                ) {
                                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Permissions", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { editingPinUser = supUser },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("change_pin_${supUser.username}")
                                ) {
                                    Text("Change PIN")
                                }
                            }
                        }
                    }
                }

                } // end if (showSecurityPins)

                if (showCloudBackup) {
                item {
                    Spacer(Modifier.height(4.dp))
                    LuxurySectionHeader(
                        eyebrow = "LOCAL ARCHIVE",
                        title = "Offline Backup & Restore",
                        accentColor = MetallicOrange
                    )
                }

                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = MetallicOrange
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Save a complete offline copy of all staff accounts, products, opening stocks, and transactions, or restore from an earlier backup file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        backupExportLauncher.launch("concord_gas_backup_$stamp.json")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("backup_export_button")
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Backup Data")
                                }
                                OutlinedButton(
                                    onClick = { backupImportLauncher.launch(arrayOf("application/json", "*/*")) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("backup_restore_button")
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore Data")
                                }
                            }
                        }
                    }
                }
                } // end if (showCloudBackup)

                if (showAppTheme) {
                item {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = RoyalElectricBlue
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Appearance, Sound & Auto-Login",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (darkModeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Warehouse Dark Mode", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "High-contrast dark theme for dim storage & loading bays",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = darkModeEnabled,
                                    onCheckedChange = onDarkModeChanged,
                                    modifier = Modifier.testTag("settings_dark_mode_switch")
                                )
                            }

                            Text("App Color Theme", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ThemePreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = themePreset == preset,
                                        onClick = { onThemePresetChanged(preset) },
                                        label = { Text(preset.title) },
                                        modifier = Modifier.testTag("theme_chip_${preset.name}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("App Alert & Bell Sounds", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Play notification bell & save feedback tones",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = soundEnabled,
                                    onCheckedChange = onSoundEnabledChanged,
                                    modifier = Modifier.testTag("settings_sound_switch")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.LockClock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("One-Time PIN Auto-Login", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Keep Admin/Staff signed in on reopen",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = autoLoginEnabled,
                                    onCheckedChange = onAutoLoginChanged,
                                    modifier = Modifier.testTag("settings_autologin_switch")
                                )
                            }

                            Text("Auto-Logout Security Mode", style = MaterialTheme.typography.labelMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AutoLogoutMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = autoLogoutMode == mode,
                                        onClick = { onAutoLogoutModeChanged(mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onPreviewStartupSplash,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("preview_10s_launch_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Preview Signature Launch Screen", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                } // end if (showAppTheme)

                item {
                    Button(
                        onClick = onLogout,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Logout of Admin Session")
                    }
                }

                item {
                    val aboutLogo = com.example.ui.components.rememberBrandEmblemBitmap()
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, com.example.ui.theme.CaGasLogoGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_about_ca_gas_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (aboutLogo != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = aboutLogo,
                                    contentDescription = "C&A GAS Official Logo",
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .testTag("settings_about_ca_gas_logo")
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "C&A GAS",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = com.example.ui.theme.CaGasLogoBlue
                                )
                                Text(
                                    text = "Smart Gas Management • Built by Ragavan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = com.example.ui.theme.CaGasLogoBlue.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "v${com.example.BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = com.example.ui.theme.CaGasLogoBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "settings_bottom_spacer") {
                    Spacer(Modifier.height(68.dp))
                }
            }
        } else {
            val useDynamicFolders = categories.isNotEmpty()
            val openedDynamicCategory = remember(categories, selectedDynamicCategoryId) {
                categories.firstOrNull { it.id == selectedDynamicCategoryId }
            }
            val categoryById = remember(categories) { categories.associateBy { it.id } }
            val hasFolderOpen = if (useDynamicFolders) openedDynamicCategory != null else selectedProductCategory != null
            val showProducts = hasFolderOpen || productSearchQuery.isNotBlank() || productStatusFilter != 0
            val canReorder = hasFolderOpen && productSearchQuery.isBlank() && productStatusFilter == 0
            val sortedProducts = remember(products) {
                products.sortedWith(compareBy({ it.categoryId }, { it.category.sortOrder }, { it.sortOrder }, { it.id }))
            }
            val matchingProducts = remember(
                sortedProducts,
                useDynamicFolders,
                openedDynamicCategory,
                selectedProductCategory,
                productSearchQuery,
                productStatusFilter,
                categoryById
            ) {
                sortedProducts.filter { prod ->
                    val matchesFolder = if (useDynamicFolders) {
                        openedDynamicCategory == null ||
                            prod.categoryId == openedDynamicCategory.id ||
                            (prod.categoryId == 0L && prod.category == openedDynamicCategory.legacyEnum)
                    } else {
                        selectedProductCategory == null || prod.category == selectedProductCategory
                    }
                    val matchesStatus = when (productStatusFilter) {
                        1 -> prod.isActive
                        2 -> !prod.isActive
                        else -> true
                    }
                    val cat = categoryById[prod.categoryId]
                    val matchesQuery = ProductSearchEngine.matches(
                        product = prod,
                        rawQuery = productSearchQuery,
                        categoryName = cat?.name,
                        categoryCode = cat?.code
                    )
                    matchesFolder && matchesStatus && matchesQuery
                }
            }

            // Local editable order for smooth Admin drag-and-drop & move up/down before saving
            var editableOrder by remember(selectedDynamicCategoryId, selectedProductCategory, products) {
                mutableStateOf(matchingProducts)
            }
            var hasUnsavedOrderChanges by remember(selectedDynamicCategoryId, selectedProductCategory, products) {
                mutableStateOf(false)
            }

            LaunchedEffect(matchingProducts) {
                if (!hasUnsavedOrderChanges) {
                    editableOrder = matchingProducts
                }
            }

            val displayedProducts = if (canReorder) editableOrder else matchingProducts

            fun moveProduct(fromIdx: Int, toIdx: Int) {
                if (fromIdx !in editableOrder.indices || toIdx !in editableOrder.indices || fromIdx == toIdx) return
                val mutable = editableOrder.toMutableList()
                val item = mutable.removeAt(fromIdx)
                mutable.add(toIdx, item)
                editableOrder = mutable
                hasUnsavedOrderChanges = true
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Primary Admin Actions: CREATE NEW CATEGORY + ADD NEW PRODUCT
                item(key = "product_master_primary_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateCategoryDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_category_button")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CREATE NEW CATEGORY", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showAddProductDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_product_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ADD NEW PRODUCT", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                item(key = "product_master_folders") {
                    if (useDynamicFolders) {
                        DynamicCategoryFolderGrid(
                            stats = dynamicFolderStats,
                            selectedCategoryId = selectedDynamicCategoryId,
                            onSelectCategoryId = { id ->
                                selectedDynamicCategoryId = id
                                selectedProductCategory = categories.firstOrNull { it.id == id }?.legacyEnum
                                hasUnsavedOrderChanges = false
                            },
                            onEditCategory = { cat -> editingCategory = cat },
                            canReorder = true,
                            onMoveCategoryUp = { catId -> onMoveCategoryOrder(catId, -1) },
                            onMoveCategoryDown = { catId -> onMoveCategoryOrder(catId, 1) },
                            onDragSwapCategory = { catId, delta -> onMoveCategoryOrder(catId, delta) },
                            sectionTitle = "Product Master Category Folders (${categories.size})"
                        )
                    } else {
                        CategoryFolderGrid(
                            stats = productFolderStats,
                            selectedCategory = selectedProductCategory,
                            onSelectCategory = {
                                selectedProductCategory = it
                                hasUnsavedOrderChanges = false
                            },
                            sectionTitle = "Product Master Category Folders"
                        )
                    }
                }

                item(key = "product_master_search_field") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickItemSearchBar(
                            query = productSearchQuery,
                            onQueryChange = { productSearchQuery = it },
                            placeholder = "Quick Item Search (name, code, ID, size, PCS, M, folder)...",
                            testTag = "product_master_search_input",
                            clearTestTag = "product_master_search_clear"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                0 to "All (${products.size})",
                                1 to "Active (${products.count { it.isActive }})",
                                2 to "Inactive (${products.count { !it.isActive }})"
                            ).forEach { (idx, label) ->
                                FilterChip(
                                    selected = productStatusFilter == idx,
                                    onClick = { productStatusFilter = idx },
                                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalElectricBlue,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("product_status_filter_$idx")
                                )
                            }
                        }
                    }
                }

                if (showProducts) {
                    if (useDynamicFolders && openedDynamicCategory != null) {
                        item(key = "product_master_opened_dynamic_${openedDynamicCategory.id}") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OpenedDynamicCategoryFolderHeader(
                                    category = openedDynamicCategory,
                                    itemCount = displayedProducts.size,
                                    subtitle = "${displayedProducts.count { it.isActive }} active / ${displayedProducts.size} total • ID #${openedDynamicCategory.id}",
                                    onClose = {
                                        selectedDynamicCategoryId = null
                                        selectedProductCategory = null
                                        hasUnsavedOrderChanges = false
                                    }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showAddProductDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .testTag("add_product_in_folder_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("ADD NEW PRODUCT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { editingCategory = openedDynamicCategory },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .testTag("edit_opened_folder_button")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit Folder", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        selectedProductCategory?.let { openCat ->
                            item(key = "product_master_opened_header_${openCat.name}") {
                                OpenedCategoryFolderHeader(
                                    category = openCat,
                                    itemCount = displayedProducts.size,
                                    subtitle = "${displayedProducts.count { it.isActive }} active • Long-press drag handle or arrows to reorder",
                                    onClose = {
                                        selectedProductCategory = null
                                        hasUnsavedOrderChanges = false
                                    }
                                )
                            }
                        }
                    }

                    if (canReorder && displayedProducts.size > 1) {
                        item(key = "product_master_reorder_banner") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (hasUnsavedOrderChanges) MetallicOrange.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasUnsavedOrderChanges) MetallicOrangeBright else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Default.DragIndicator,
                                            contentDescription = null,
                                            tint = if (hasUnsavedOrderChanges) MetallicOrangeBright else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (hasUnsavedOrderChanges) {
                                                "Custom order modified — tap Save Order to sync to Staff & Store."
                                            } else {
                                                "Admin Product Ordering: Drag handle or use arrows, then Save."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (hasUnsavedOrderChanges) {
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                onReorderProducts(editableOrder.map { it.id })
                                                hasUnsavedOrderChanges = false
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                                            modifier = Modifier.testTag("save_product_order_button")
                                        ) {
                                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save Order", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (displayedProducts.isEmpty()) {
                        item(key = "product_master_empty_notice") {
                            Text(
                                text = "No matching gas products in this folder.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        itemsIndexed(displayedProducts, key = { _, prod -> prod.id }) { idx, prod ->
                            val stockRow = stockByProductId[prod.id]
                            val stockLabel = stockRow?.let {
                                "Store F:${it.storeFull}/E:${it.storeEmpty} • Fleet F:${it.vehiclesFull}/E:${it.vehiclesEmpty}"
                            }
                            AdminReorderableProductRow(
                                product = prod,
                                index = idx,
                                totalCount = displayedProducts.size,
                                canReorder = canReorder,
                                showCategoryLabel = !hasFolderOpen,
                                categoryDisplayLabel = categoryById[prod.categoryId]?.name,
                                stockSummaryText = stockLabel,
                                onMoveUp = { moveProduct(idx, idx - 1) },
                                onMoveDown = { moveProduct(idx, idx + 1) },
                                onDragSwap = { delta ->
                                    val target = (idx + delta).coerceIn(0, displayedProducts.lastIndex)
                                    moveProduct(idx, target)
                                },
                                onEdit = { editingProduct = prod },
                                onDelete = { deletingProduct = prod },
                                onToggleActive = { onToggleProductActive(prod) }
                            )
                        }
                    }
                }

                item(key = "product_master_bottom_spacer") {
                    Spacer(Modifier.height(68.dp))
                }
            }
        }
    }

    editingPinUser?.let { user ->
        ChangePinDialog(
            user = user,
            onDismiss = { editingPinUser = null },
            onConfirm = { newPin ->
                onUpdatePin(user.id, newPin)
                editingPinUser = null
            }
        )
    }

    editingNameUser?.let { user ->
        val linkedVehicle = if (user.role == UserRole.STAFF) {
            vehicles.firstOrNull { it.staffUserId == user.id }
        } else {
            null
        }
        EditStaffNameDialog(
            user = user,
            linkedVehicle = linkedVehicle,
            onDismiss = { editingNameUser = null },
            onConfirm = { newName, newVehicleName ->
                onUpdateStaffName(user.id, newName, newVehicleName)
                editingNameUser = null
            }
        )
    }

    if (showAddStaffDialog) {
        AddStaffVehicleDialog(
            nextVehicleNumber = vehicles.size + 1,
            onDismiss = { showAddStaffDialog = false },
            onConfirm = onAddStaffAndVehicle
        )
    }

    if (showAddSupervisorDialog) {
        var supervisorName by remember { mutableStateOf("") }
        var supervisorPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSupervisorDialog = false },
            title = { Text("Add Supervisor (View-Only)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Supervisors have strictly read-only visibility identical to Owner View (stock, QR dashboard, JINU refill, old empty collector & all reports). No edit or approval access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = supervisorName,
                        onValueChange = { supervisorName = it },
                        label = { Text("Supervisor Name") },
                        placeholder = { Text("e.g., SUPERVISOR 1") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supervisor_name_input")
                    )
                    OutlinedTextField(
                        value = supervisorPin,
                        onValueChange = { supervisorPin = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("4-Digit Login PIN") },
                        placeholder = { Text("e.g., 5566") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supervisor_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSupervisor(supervisorName.trim(), supervisorPin.trim())
                        showAddSupervisorDialog = false
                    },
                    enabled = supervisorName.isNotBlank() && supervisorPin.length == 4,
                    modifier = Modifier.testTag("confirm_add_supervisor_button")
                ) {
                    Text("Create Supervisor")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSupervisorDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    configuringSupervisorUser?.let { supUser ->
        val existingConfig = allSupervisorPermissions.firstOrNull { it.supervisorUserId == supUser.id }
        val initialSet = remember(supUser.id, existingConfig?.grantedPermissionsCsv) {
            SupervisorPermission.parseCsv(existingConfig?.grantedPermissionsCsv)
        }
        var selectedPerms by remember(supUser.id, existingConfig?.grantedPermissionsCsv) {
            mutableStateOf(initialSet)
        }
        val groups = remember {
            listOf(
                "Toolbar Actions" to listOf(
                    SupervisorPermission.TOOLBAR_SEARCH,
                    SupervisorPermission.TOOLBAR_NOTIFICATIONS,
                    SupervisorPermission.TOOLBAR_TEAM_CHAT,
                    SupervisorPermission.TOOLBAR_APP_UPDATE,
                    SupervisorPermission.TOOLBAR_THEME_TOGGLE
                ),
                "Modules & Visibility" to listOf(
                    SupervisorPermission.VIEW_INVENTORY_AND_STORE,
                    SupervisorPermission.VIEW_VEHICLES_AND_FLEET,
                    SupervisorPermission.VIEW_REPORTS,
                    SupervisorPermission.VIEW_SMART_EXCHANGE,
                    SupervisorPermission.VIEW_AI_ASSISTANT
                ),
                "Authorized Operations" to listOf(
                    SupervisorPermission.APPROVE_STORE_TRANSFERS,
                    SupervisorPermission.MANAGE_CUSTOMERS,
                    SupervisorPermission.MANAGE_ORDERS_AND_DISPATCH,
                    SupervisorPermission.RECORD_BILLING_PAYMENTS,
                    SupervisorPermission.RECORD_OPERATING_EXPENSES
                )
            )
        }
        AlertDialog(
            onDismissRequest = { configuringSupervisorUser = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Supervisor Permissions", fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = supUser.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = RoleHeaderPalettes.SupervisorAccent
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Security Policy: Supervisors never receive Admin privileges automatically and cannot manage Admin accounts, system security, VAT/journals, or permissions. All Supervisor actions are audit-logged.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    groups.forEach { (groupTitle, perms) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = groupTitle.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = RoleHeaderPalettes.SupervisorAccent
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                perms.forEach { perm ->
                                    val isChecked = perm in selectedPerms
                                    FilterChip(
                                        selected = isChecked,
                                        onClick = {
                                            selectedPerms = if (isChecked) {
                                                selectedPerms - perm
                                            } else {
                                                selectedPerms + perm
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = perm.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        modifier = Modifier.testTag("supervisor_perm_chip_${perm.name}")
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSupervisorPermissions(supUser.id, selectedPerms)
                        configuringSupervisorUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoleHeaderPalettes.SupervisorAccent),
                    modifier = Modifier.testTag("save_supervisor_permissions_button")
                ) {
                    Text("Save Permissions", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { configuringSupervisorUser = null },
                    modifier = Modifier.testTag("cancel_supervisor_permissions_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateCategoryDialog) {
        CategoryEditorDialog(
            existingCategory = null,
            onDismiss = { showCreateCategoryDialog = false },
            onSave = { name, desc, iconKey, catType, active ->
                onCreateCategory(name, desc, iconKey, catType, active)
                showCreateCategoryDialog = false
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            existingCategory = cat,
            onDismiss = { editingCategory = null },
            onSave = { name, desc, iconKey, catType, active ->
                onUpdateCategory(cat.id, name, desc, iconKey, catType, active)
                editingCategory = null
            },
            onDeleteOrArchive = { target ->
                onDeleteOrArchiveCategory(target)
                editingCategory = null
            }
        )
    }

    if (showAddProductDialog) {
        ProductEditorDialog(
            existingProduct = null,
            initialCategory = selectedProductCategory ?: ProductCategory.INDUSTRIAL_GAS,
            categories = categories,
            initialCategoryId = selectedDynamicCategoryId,
            onDismiss = { showAddProductDialog = false },
            onSave = { cat, name, sizeKg, _ ->
                onAddProduct(cat, name, sizeKg)
                showAddProductDialog = false
            },
            onSaveExtended = onAddProductExtended?.let { ext ->
                { cat, catId, name, sizeKg, unit, desc, iconKey, active, unitType ->
                    ext(cat, catId, name, sizeKg, unit, desc, iconKey, active, unitType)
                    showAddProductDialog = false
                }
            }
        )
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            existingProduct = prod,
            categories = categories,
            initialCategoryId = prod.categoryId,
            onDismiss = { editingProduct = null },
            onSave = { cat, name, sizeKg, active ->
                onUpdateProduct(prod.id, cat, name, sizeKg, active)
                editingProduct = null
            },
            onSaveExtended = onUpdateProductExtended?.let { ext ->
                { cat, catId, name, sizeKg, unit, desc, iconKey, active, unitType ->
                    ext(prod.id, cat, catId, name, sizeKg, unit, desc, iconKey, active, unitType)
                    editingProduct = null
                }
            },
            onToggleManualTrips = onToggleProductManualTrips?.let { toggle ->
                { enabled -> toggle(prod.id, enabled) }
            }
        )
    }

    deletingProduct?.let { prod ->
        ProductDeleteConfirmDialog(
            product = prod,
            onDismiss = { deletingProduct = null },
            onConfirmDelete = {
                onDeleteOrDeactivateProduct(prod.id)
                deletingProduct = null
            }
        )
    }

    if (showEditAdminCredentialsDialog) {
        EditAdminCredentialsDialog(
            adminCredentials = adminCredentials,
            fallbackEmail = googleEmail.ifBlank { "atozgas26@gmail.com" },
            onDismiss = { showEditAdminCredentialsDialog = false },
            onConfirm = { currentPwd, newUser, newPwd, recoveryGmail ->
                onUpdateAdminCredentials(currentPwd, newUser, newPwd, recoveryGmail)
                showEditAdminCredentialsDialog = false
            }
        )
    }

    if (showEditOwnerViewPasswordDialog) {
        EditOwnerViewPasswordDialog(
            adminCredentialsConfigured = adminCredentials.isConfigured,
            ownerViewConfigured = ownerViewConfigured,
            onDismiss = { showEditOwnerViewPasswordDialog = false },
            onConfirm = { currentAdminPwd, newOwnerPwd, confirmOwnerPwd ->
                onUpdateOwnerViewPassword(currentAdminPwd, newOwnerPwd, confirmOwnerPwd)
                showEditOwnerViewPasswordDialog = false
            }
        )
    }

    if (showAdminPinManageDialog) {
        AdminPinChangeOrSetupDialog(
            isAlreadyConfigured = adminPinState.isConfigured,
            onDismiss = { showAdminPinManageDialog = false },
            onSetupAdminPin = onSetupAdminPin,
            onChangeAdminPin = onChangeAdminPin
        )
    }

    if (showAdminPinRecoveryDialog) {
        val masked = com.example.auth.AdminCredentialCrypto.maskEmail(
            adminCredentials.recoveryEmail.ifBlank { googleEmail.ifBlank { "atozgas26@gmail.com" } }
        )
        AdminPinRecoveryDialog(
            maskedRecoveryEmail = masked,
            onDismiss = { showAdminPinRecoveryDialog = false },
            onRecoverAdminPin = onRecoverAdminPin
        )
    }

    configuringStaffPermissionsUser?.let { targetStaff ->
        val existingMobile = authorizedMobiles.firstOrNull { it.isActive && it.staffUserId == targetStaff.id }
        val currentPerms = if (existingMobile != null) {
            com.example.data.model.StaffFeaturePermission.parseCsv(existingMobile.allowedFeaturesCsv)
        } else {
            com.example.data.model.StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
        }
        StaffPermissionsConfigDialog(
            staffUser = targetStaff,
            initialPermissions = currentPerms,
            onDismiss = { configuringStaffPermissionsUser = null },
            onSave = { updatedPerms ->
                onUpdateStaffPermissions(targetStaff.id, updatedPerms)
                configuringStaffPermissionsUser = null
            }
        )
    }

    pendingOperatingModeConfirm?.let { targetMode ->
        val switchingToManual = targetMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
        AlertDialog(
            onDismissRequest = { pendingOperatingModeConfirm = null },
            modifier = Modifier.testTag("operating_mode_confirm_dialog"),
            title = {
                Text(
                    text = if (switchingToManual) {
                        "Switch to Manual Operations Mode?"
                    } else {
                        "Switch to QR Operations Mode?"
                    },
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (switchingToManual) {
                            "Unlocks: Daily Manual Sales Entry hub (Manual Purchase, Opening Stock + Carry-Forward, Unlimited Trips, FIFO Pending, V2V Transfers, Gas Exchanges, Complaints, Night Closing), Manual Reports & Staff Old Empty Collection."
                        } else {
                            "Unlocks: QR Purchase Department, SIVAN QR, Smart QR Scanner, Cylinder QR Registration, Store→Vehicle QR Load, Customer QR Exchange, Vehicle QR Transfer, QR Reports & History."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Strict Isolation Guarantee: Existing Manual & QR data stays completely preserved with ZERO data loss and ZERO automatic stock transfer between ledgers.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingOperatingModeConfirm = null
                        onOperatingModeChanged(targetMode)
                    },
                    modifier = Modifier.height(48.dp).testTag("operating_mode_confirm_btn")
                ) {
                    Text("Confirm Switch", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingOperatingModeConfirm = null },
                    modifier = Modifier.height(48.dp).testTag("operating_mode_cancel_btn")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingRestoreJson?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Confirm Restore Backup") },
            text = { Text("Restoring this backup will replace all current store, vehicle, user PIN, and transaction data on this phone. Continue?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackupJson(json)
                        pendingRestoreJson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary)
                ) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) { Text("Cancel") }
            }
        )
    }

    if (pendingDriveRestoreJson != null) {
        AlertDialog(
            onDismissRequest = onDismissDriveRestore,
            title = { Text("Restore from Google Drive") },
            text = { Text("Downloaded your Google Drive cloud backup. Restoring will replace current store, vehicle, user PIN, and transaction records. Continue?") },
            confirmButton = {
                Button(
                    onClick = onConfirmDriveRestore,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary)
                ) { Text("Restore Drive Backup") }
            },
            dismissButton = {
                TextButton(onClick = onDismissDriveRestore) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EditAdminCredentialsDialog(
    adminCredentials: AdminCredentialsState,
    fallbackEmail: String,
    onDismiss: () -> Unit,
    onConfirm: (currentPassword: String, newUsername: String, newPassword: String, newRecoveryEmail: String) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var username by remember(adminCredentials.username) {
        mutableStateOf(adminCredentials.username.ifBlank { "admin_ragavan" })
    }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var recoveryEmail by remember(adminCredentials.recoveryEmail, fallbackEmail) {
        mutableStateOf(adminCredentials.recoveryEmail.ifBlank { fallbackEmail })
    }
    var showPasswords by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = BrandGreenPrimary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (adminCredentials.isConfigured) {
                        "Update Admin Credentials"
                    } else {
                        "Set Up Admin Credentials"
                    }
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Manage your Admin login username, password, and Gmail address used for 6-digit recovery verification codes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (adminCredentials.isConfigured) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = {
                            currentPassword = it
                            error = null
                        },
                        label = { Text("Current Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPasswords = !showPasswords }) {
                                Icon(
                                    imageVector = if (showPasswords) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                                )
                            }
                        },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_admin_current_password_input")
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        error = null
                    },
                    label = { Text("Admin Username") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_admin_username_input")
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        error = null
                    },
                    label = {
                        Text(
                            if (adminCredentials.isConfigured) {
                                "New Password (optional)"
                            } else {
                                "New Password (min 6 chars)"
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    trailingIcon = if (!adminCredentials.isConfigured) {
                        {
                            IconButton(onClick = { showPasswords = !showPasswords }) {
                                Icon(
                                    imageVector = if (showPasswords) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                                )
                            }
                        }
                    } else {
                        null
                    },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_admin_new_password_input")
                )

                if (newPassword.isNotEmpty() || !adminCredentials.isConfigured) {
                    OutlinedTextField(
                        value = confirmNewPassword,
                        onValueChange = {
                            confirmNewPassword = it
                            error = null
                        },
                        label = { Text("Confirm New Password") },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_admin_confirm_password_input")
                    )
                }

                OutlinedTextField(
                    value = recoveryEmail,
                    onValueChange = {
                        recoveryEmail = it
                        error = null
                    },
                    label = { Text("Recovery Gmail Address") },
                    leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_admin_recovery_email_input")
                )

                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUser = username.trim()
                    val trimmedEmail = recoveryEmail.trim()
                    if (adminCredentials.isConfigured && currentPassword.isEmpty()) {
                        error = "Enter your current Admin password to confirm changes."
                        return@Button
                    }
                    if (trimmedUser.length < 3) {
                        error = "Username must be at least 3 characters."
                        return@Button
                    }
                    if (!adminCredentials.isConfigured && newPassword.length < 6) {
                        error = "Password must be at least 6 characters."
                        return@Button
                    }
                    if (newPassword.isNotEmpty()) {
                        if (newPassword.length < 6) {
                            error = "New password must be at least 6 characters."
                            return@Button
                        }
                        if (newPassword != confirmNewPassword) {
                            error = "New password and confirmation do not match."
                            return@Button
                        }
                    }
                    if (!trimmedEmail.contains("@") || !trimmedEmail.contains(".")) {
                        error = "Enter a valid Gmail address for recovery codes."
                        return@Button
                    }
                    onConfirm(currentPassword, trimmedUser, newPassword, trimmedEmail)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                modifier = Modifier.testTag("settings_admin_credentials_save_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun EditOwnerViewPasswordDialog(
    adminCredentialsConfigured: Boolean,
    ownerViewConfigured: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (currentAdminPassword: String, newOwnerPassword: String, confirmOwnerPassword: String) -> Unit
) {
    var currentAdminPassword by remember { mutableStateOf("") }
    var newOwnerPassword by remember { mutableStateOf("") }
    var confirmOwnerPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Visibility, contentDescription = null, tint = RoyalElectricBlue)
                Spacer(Modifier.width(8.dp))
                Text(if (ownerViewConfigured) "Change Owner View 4-Digit PIN" else "Create Owner View 4-Digit PIN")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Owner View uses one 4-digit read-only numeric PIN. Anyone signed into Owner View can see live stock, vehicles, staff logins, and reports, with zero entry or modification access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (adminCredentialsConfigured) {
                    OutlinedTextField(
                        value = currentAdminPassword,
                        onValueChange = {
                            currentAdminPassword = it
                            error = null
                        },
                        label = { Text("Current Admin Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPasswords = !showPasswords }) {
                                Icon(
                                    imageVector = if (showPasswords) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                                )
                            }
                        },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_owner_admin_pwd_input")
                    )
                }

                OutlinedTextField(
                    value = newOwnerPassword,
                    onValueChange = { raw ->
                        newOwnerPassword = raw.filter { it.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text("Owner View 4-Digit PIN") },
                    placeholder = { Text("4 digits (e.g. 2468)") },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    trailingIcon = if (!adminCredentialsConfigured) {
                        {
                            IconButton(onClick = { showPasswords = !showPasswords }) {
                                Icon(
                                    imageVector = if (showPasswords) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPasswords) "Hide PIN" else "Show PIN"
                                )
                            }
                        }
                    } else null,
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_owner_new_pwd_input")
                )

                OutlinedTextField(
                    value = confirmOwnerPassword,
                    onValueChange = { raw ->
                        confirmOwnerPassword = raw.filter { it.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text("Confirm 4-Digit Owner PIN") },
                    placeholder = { Text("Re-enter 4-digit PIN") },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_owner_confirm_pwd_input")
                )

                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (adminCredentialsConfigured && currentAdminPassword.isEmpty()) {
                        error = "Enter your current Admin password to confirm."
                        return@Button
                    }
                    if (newOwnerPassword.length != 4 || !newOwnerPassword.all { it.isDigit() }) {
                        error = "Owner View PIN must be exactly 4 digits."
                        return@Button
                    }
                    if (newOwnerPassword != confirmOwnerPassword) {
                        error = "Owner View PIN and confirmation do not match."
                        return@Button
                    }
                    onConfirm(currentAdminPassword, newOwnerPassword, confirmOwnerPassword)
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                modifier = Modifier.testTag("settings_owner_pwd_save_button")
            ) {
                Text("Save 4-Digit PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private enum class SettingsFolderSection(
    val shortCode: String,
    val title: String,
    val subtitle: String,
    val primaryColor: Color,
    val lightContainer: Color,
    val darkContainer: Color,
    val lightOnContainer: Color,
    val darkOnContainer: Color,
    val icon: ImageVector
) {
    SECURITY_PINS(
        shortCode = "SEC",
        title = "Security & PINs",
        subtitle = "Admin, Owner, Staff",
        primaryColor = RoyalElectricBlue,
        lightContainer = Color(0xFFE5EEFF),
        darkContainer = Color(0xFF0E1E42),
        lightOnContainer = Color(0xFF0A2E7A),
        darkOnContainer = Color(0xFFBFDBFE),
        icon = Icons.Default.Lock
    ),
    CLOUD_BACKUP(
        shortCode = "CLD",
        title = "Cloud & Backup",
        subtitle = "Sync, Drive, JSON",
        primaryColor = Color(0xFF0D9488),
        lightContainer = Color(0xFFCCFBF1),
        darkContainer = Color(0xFF0D3B38),
        lightOnContainer = Color(0xFF115E59),
        darkOnContainer = Color(0xFF99F6E4),
        icon = Icons.Default.CloudSync
    ),
    APP_THEME(
        shortCode = "APP",
        title = "App & Theme",
        subtitle = "Updates, Dark, Lock",
        primaryColor = MetallicOrange,
        lightContainer = Color(0xFFFFEDE1),
        darkContainer = Color(0xFF3D1906),
        lightOnContainer = Color(0xFF8A2E07),
        darkOnContainer = Color(0xFFFFD8BD),
        icon = Icons.Default.Palette
    ),
    PRODUCT_MASTER(
        shortCode = "GAS",
        title = "Product Master",
        subtitle = "Gas Categories",
        primaryColor = ElectricBlueBright,
        lightContainer = Color(0xFFE0F2FE),
        darkContainer = Color(0xFF0C2D4D),
        lightOnContainer = Color(0xFF075985),
        darkOnContainer = Color(0xFFBAE6FD),
        icon = Icons.Default.Inventory2
    ),
    SUPPLIER_MASTER(
        shortCode = "SUP",
        title = "Supplier Master",
        subtitle = "Purchase Companies & History",
        primaryColor = BrandGreenPrimary,
        lightContainer = Color(0xFFDCFCE7),
        darkContainer = Color(0xFF064E3B),
        lightOnContainer = Color(0xFF166534),
        darkOnContainer = Color(0xFFA7F3D0),
        icon = Icons.Default.Business
    )
}

@Composable
private fun SettingsCategoryFolderGrid(
    selectedFolder: SettingsFolderSection?,
    staffCount: Int,
    productCount: Int,
    supplierCount: Int = 0,
    onSelectFolder: (SettingsFolderSection?) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = if (isDark) ElectricBlueGlow else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Settings Category Folders",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) ArcticWhite else MaterialTheme.colorScheme.onSurface
                )
            }
            if (selectedFolder != null) {
                val closeColor = if (isDark) MetallicOrangeBright else com.example.ui.theme.WarningDarkOrange
                TextButton(
                    onClick = { onSelectFolder(null) },
                    modifier = Modifier.testTag("settings_folder_show_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close folder",
                        tint = closeColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("Close", fontWeight = FontWeight.Bold, color = closeColor)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsFolderSection.entries.forEach { folder ->
                val isSelected = selectedFolder == folder
                val cardBrush = when {
                    isSelected -> Brush.horizontalGradient(
                        listOf(
                            RoyalBlueDeep,
                            RoyalElectricBlue,
                            folder.primaryColor
                        )
                    )
                    isDark -> Brush.horizontalGradient(
                        listOf(
                            ObsidianSurface,
                            ObsidianElevated,
                            RoyalBlueDeep.copy(alpha = 0.72f)
                        )
                    )
                    else -> Brush.horizontalGradient(
                        listOf(
                            com.example.ui.theme.PureWhite,
                            com.example.ui.theme.GlossyCardBlueTint
                        )
                    )
                }
                val badgeText = when (folder) {
                    SettingsFolderSection.SECURITY_PINS -> "$staffCount Staff"
                    SettingsFolderSection.PRODUCT_MASTER -> "$productCount Items"
                    SettingsFolderSection.SUPPLIER_MASTER -> "$supplierCount Companies"
                    else -> folder.shortCode
                }
                val titleColor = if (isSelected || isDark) com.example.ui.theme.PureWhite else com.example.ui.theme.DeepNavyText
                val subtitleColor = if (isSelected || isDark) com.example.ui.theme.TextSecondaryDark else com.example.ui.theme.DarkSlateSecondary
                val iconTint = when {
                    isSelected -> com.example.ui.theme.PureWhite
                    isDark -> ElectricBlueGlow
                    else -> folder.primaryColor
                }
                val iconBoxBg = when {
                    isSelected -> MetallicOrange
                    isDark -> ObsidianMidnight
                    else -> folder.primaryColor.copy(alpha = 0.14f)
                }
                val badgeBg = when {
                    isSelected -> MetallicOrange
                    isDark -> ObsidianMidnight
                    else -> com.example.ui.theme.ElectricBlueSoft
                }
                val badgeFg = when {
                    isSelected -> com.example.ui.theme.PureWhite
                    isDark -> ElectricBlueGlow
                    else -> com.example.ui.theme.ElectricBlueTextLight
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .luxuryTapScale()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (folder == SettingsFolderSection.PRODUCT_MASTER) {
                                onSelectFolder(folder)
                            } else {
                                onSelectFolder(if (isSelected) null else folder)
                            }
                        }
                        .testTag("settings_folder_${folder.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.1.dp,
                        color = when {
                            isSelected -> MetallicOrange
                            isDark -> ObsidianBorder
                            else -> com.example.ui.theme.ChromeBorderLight
                        }
                    ),
                    shadowElevation = if (isSelected) 6.dp else 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardBrush)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(iconBoxBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = folder.icon,
                                contentDescription = folder.title,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = folder.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Icon(
                            imageVector = if (isSelected) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isSelected) "Collapse folder" else "Open folder",
                            tint = if (isSelected) com.example.ui.theme.PureWhite else if (isDark) ElectricBlueGlow else com.example.ui.theme.DeepNavyText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangePinDialog(
    user: UserAccountEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pinText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change PIN — ${user.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (user.role == UserRole.ADMIN) "Admin Account" else "Staff / Vehicle Account",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pinText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 4) {
                            pinText = input
                            error = null
                        }
                    },
                    label = { Text("New 4-Digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_pin_input")
                )
                if (error != null) {
                    Text(error!!, color = BrandRedSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pinText.length != 4) {
                        error = "PIN must be 4 digits."
                    } else {
                        onConfirm(pinText)
                    }
                },
                modifier = Modifier.testTag("save_pin_button")
            ) { Text("Save PIN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditStaffNameDialog(
    user: UserAccountEntity,
    linkedVehicle: VehicleEntity?,
    onDismiss: () -> Unit,
    onConfirm: (newDisplayName: String, newVehicleName: String?) -> Unit
) {
    var displayName by remember(user.id) { mutableStateOf(user.displayName) }
    var vehicleName by remember(user.id, linkedVehicle?.id) {
        mutableStateOf(linkedVehicle?.name ?: "")
    }
    var syncVehicleWithStaff by remember(user.id, linkedVehicle?.id) {
        mutableStateOf(
            linkedVehicle != null && linkedVehicle.name.equals(user.displayName, ignoreCase = true)
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (user.role == UserRole.ADMIN) "Edit Admin Name" else "Edit Staff Name"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { input ->
                        if (input.length <= 100) {
                            displayName = input
                            if (syncVehicleWithStaff && linkedVehicle != null) {
                                vehicleName = input.trim().uppercase().take(64)
                            }
                            error = null
                        }
                    },
                    label = { Text(if (user.role == UserRole.ADMIN) "Admin Name" else "Staff Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_staff_name_input")
                )

                if (linkedVehicle != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = syncVehicleWithStaff,
                            onCheckedChange = { checked ->
                                syncVehicleWithStaff = checked
                                if (checked) {
                                    vehicleName = displayName.trim().uppercase().take(64)
                                }
                            }
                        )
                        Text(
                            text = "Also update Vehicle Name automatically",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedTextField(
                        value = vehicleName,
                        onValueChange = { input ->
                            if (input.length <= 64) {
                                vehicleName = input
                                syncVehicleWithStaff = false
                                error = null
                            }
                        },
                        label = { Text("Assigned Vehicle Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_vehicle_name_input")
                    )
                }

                if (error != null) {
                    Text(error!!, color = BrandRedSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = displayName.trim()
                    val cleanVehicle = if (linkedVehicle != null) vehicleName.trim() else null
                    if (cleanName.isEmpty()) {
                        error = "Name cannot be empty."
                    } else if (linkedVehicle != null && cleanVehicle.isNullOrEmpty()) {
                        error = "Vehicle name cannot be empty."
                    } else {
                        onConfirm(cleanName, cleanVehicle)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                modifier = Modifier.testTag("save_staff_name_button")
            ) {
                Text("Save Name")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProductDialog(
    onDismiss: () -> Unit,
    onConfirm: (ProductCategory, String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(ProductCategory.INDUSTRIAL_GAS) }
    var expanded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Gas Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCategory.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        ProductCategory.activeEntries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.displayName) },
                                onClick = {
                                    selectedCategory = cat
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Cylinder / Gas Name (e.g., Helium 40L)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(selectedCategory, name) }
            ) { Text("Add Product") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
