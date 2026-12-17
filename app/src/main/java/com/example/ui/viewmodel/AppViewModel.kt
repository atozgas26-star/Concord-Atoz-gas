package com.example.ui.viewmodel

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.StartupSoundStyle
import com.example.auth.AdminCredentialCrypto
import com.example.auth.AdminRecoveryUiState
import com.example.auth.BiometricAuthManager
import com.example.auth.BiometricAvailability
import com.example.auth.GmailAuthResult
import com.example.auth.GmailVerificationManager
import com.example.auth.PhoneOtpAuthManager
import com.example.auth.PhoneOtpUiState
import com.example.auth.RecoveryPurpose
import com.example.auth.RecoveryStep
import com.example.auth.UaePhoneValidator
import com.example.data.local.AdminCredentialsState
import com.example.data.local.AdminUpdatePolicy
import com.example.data.local.AppNotificationEntity
import com.example.data.local.AuthorizedMobileEntity
import com.example.data.local.BiometricUnlockState
import com.example.data.local.ChatMessageEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.ManualStockPermissionEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.PendingStoreTransferEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.RegisteredDeviceEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.ApprovalStatus
import com.example.data.model.AuthSession
import com.example.data.model.AutoLogoutMode
import com.example.data.model.AutomatedStockSummary
import com.example.data.model.BatchProductEntry
import com.example.data.model.ChatChannel
import com.example.data.model.CompanyStockRow
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CustomerPendingRow
import com.example.data.model.CustomerReturnHistoryGroup
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.DashboardSummary
import com.example.data.model.ExchangePeriodFilter
import com.example.data.model.ExchangeSectionFilter
import com.example.data.model.LowStockAlertState
import com.example.data.model.LowStockProductItem
import com.example.data.model.MonthlyDailySaleRow
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationTargetScope
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.ProductSalesRow
import com.example.data.model.ProductUnitType
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrScanPreviewResult
import com.example.data.model.QrStockAdjustmentMode
import com.example.data.model.ReportType
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StaffReturnHistoryGroup
import com.example.data.model.StaffSalesRow
import com.example.data.model.StockCalculator
import com.example.data.model.StoreStockRow
import com.example.data.model.StoreTransferDirection
import com.example.data.model.ThemePreset
import com.example.data.model.TransactionDisplayItem
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.model.VehicleStockRow
import com.example.data.remote.CloudLoginMetadata
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.CloudTypingStatus
import com.example.data.remote.WorkspaceConnectionState
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.export.DriveAuthResult
import com.example.export.DriveBackupState
import com.example.export.GoogleDriveBackupManager
import com.example.export.ReportExporter
import com.example.export.ReportTable
import com.example.notifications.StaffLoginNotificationItem
import com.example.notifications.StaffLoginNotificationManager
import com.example.permissions.AppPermissionsManager
import com.example.permissions.AppPermissionsStatus
import com.example.update.ApkInstallSecurity
import com.example.update.AppDownloadStage
import com.example.update.AppDownloadVerifyResult
import com.example.update.AppUpdateCheckResult
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateStatus
import com.example.update.AppUpdateUiState
import com.example.update.InstallLaunchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.plus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WarningAlert(
    val title: String,
    val message: String
)

enum class FirstTimeRegStep {
    MOBILE_INPUT,
    OTP_VERIFY,
    EXISTING_PIN_VERIFY,
    COMPLETED
}

data class FirstTimeRegUiState(
    val step: FirstTimeRegStep = FirstTimeRegStep.MOBILE_INPUT,
    val normalizedPhone: String = "",
    val matchedMobileId: Long = 0L,
    val matchedDisplayName: String = "",
    val matchedRole: UserRole? = null,
    val matchedStaffUserId: Long? = null,
    val otpVerifiedAtMs: Long = 0L,
    val error: String? = null,
    val isBusy: Boolean = false
)

private enum class PendingDriveConsentAction {
    NONE,
    ENABLE_AUTO_AND_BACKUP,
    BACKUP_NOW,
    RESTORE_NOW
}

private data class ActiveRecoveryChallenge(
    val purpose: RecoveryPurpose,
    val email: String,
    val codeSalt: String,
    val codeHash: String,
    val expiresAtMs: Long,
    val attemptsUsed: Int = 0
)

private data class PendingGmailConsentAction(
    val purpose: RecoveryPurpose,
    val email: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val repository: InventoryRepository,
    private val backupManager: BackupManager,
    private val cloudSync: CloudSyncRepository? = null,
    private val sessionPreferences: SessionPreferences? = null,
    private val driveBackupManager: GoogleDriveBackupManager? = null,
    private val appContext: Context? = null,
    private val gmailVerificationManager: GmailVerificationManager? = null,
    private val appUpdateManager: AppUpdateManager = AppUpdateManager()
) : ViewModel() {

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _authSession = MutableStateFlow<AuthSession?>(null)
    val authSession: StateFlow<AuthSession?> = _authSession.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _selectedDate = MutableStateFlow(InventoryRepository.todayIsoDate())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _selectedYearMonth = MutableStateFlow(InventoryRepository.currentYearMonth())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _selectedVehicleId = MutableStateFlow<Long?>(null)
    val selectedVehicleId: StateFlow<Long?> = _selectedVehicleId.asStateFlow()

    private val _warningAlert = MutableStateFlow<WarningAlert?>(null)
    val warningAlert: StateFlow<WarningAlert?> = _warningAlert.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _successFeedbackMessage = MutableStateFlow<String?>(null)
    val successFeedbackMessage: StateFlow<String?> = _successFeedbackMessage.asStateFlow()

    private val safeViewModelScope = viewModelScope + nonFatalCoroutineExceptionHandler("AppViewModel")

    val master: MasterUpdateController = MasterUpdateController(
        scope = safeViewModelScope,
        repository = repository,
        sessionFlow = authSession,
        selectedDateFlow = selectedDate,
        onFeedback = { isError, title, message ->
            if (isError) {
                _warningAlert.value = WarningAlert(title, message)
            } else {
                _snackbarMessage.value = message
                _successFeedbackMessage.value = message
                scheduleAutoDriveBackup()
            }
        }
    )

    val nextUpdate: NextUpdateController = NextUpdateController(
        scope = safeViewModelScope,
        repository = repository,
        coordinator = repository.nextUpdateCoordinator,
        sessionPreferences = sessionPreferences,
        sessionFlow = authSession,
        selectedDateFlow = selectedDate,
        onFeedback = { isError, title, message ->
            if (isError) {
                _warningAlert.value = WarningAlert(title, message)
            } else {
                _snackbarMessage.value = message
                _successFeedbackMessage.value = message
            }
        }
    )

    val smartFleet: SmartFleetController = SmartFleetController(
        scope = safeViewModelScope,
        repository = repository,
        coordinator = repository.smartFleetCoordinator,
        nextUpdate = nextUpdate,
        cloudSyncProvider = { (appContext?.applicationContext as? com.example.ConcordGasApp)?.container?.smartFleetCloudSync },
        sessionFlow = authSession,
        selectedDateFlow = selectedDate,
        onFeedback = { isError, title, message ->
            if (isError) {
                _warningAlert.value = WarningAlert(title, message)
            } else {
                _snackbarMessage.value = message
                _successFeedbackMessage.value = message
            }
        }
    )

    val enterprise4: Enterprise4Controller = Enterprise4Controller(
        scope = safeViewModelScope,
        coordinator = repository.enterprise4Coordinator,
        cloudSyncProvider = { (appContext?.applicationContext as? com.example.ConcordGasApp)?.container?.enterprise4CloudSync },
        sessionFlow = authSession,
        onFeedback = { isError, title, message ->
            if (isError) {
                _warningAlert.value = WarningAlert(title, message)
            } else {
                _snackbarMessage.value = message
                _successFeedbackMessage.value = message
            }
        }
    )

    val qrSmart: QrSmartUpdateController = QrSmartUpdateController(
        scope = safeViewModelScope,
        repository = repository,
        sessionFlow = authSession,
        selectedDateFlow = selectedDate,
        onFeedback = { isError, title, message ->
            if (isError) {
                _warningAlert.value = WarningAlert(title, message)
            } else {
                _snackbarMessage.value = message
                _successFeedbackMessage.value = message
                scheduleAutoDriveBackup()
            }
        }
    )

    val adminManualSales: AdminManualSalesController = AdminManualSalesController(
        scope = safeViewModelScope,
        coordinator = repository.adminManualSalesCoordinator,
        cloudSync = cloudSync,
        sessionPreferences = sessionPreferences,
        sessionFlow = authSession,
        selectedDateFlow = selectedDate,
        onFeedback = { isError, title, message ->
            if (isError) {
                _warningAlert.value = WarningAlert(title, message)
            } else {
                _snackbarMessage.value = message
                _successFeedbackMessage.value = message
                scheduleAutoDriveBackup()
            }
        }
    )

    private val inFlightReturnKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val phoneOtpAuthManager = PhoneOtpAuthManager()
    val phoneOtpState: StateFlow<PhoneOtpUiState> = phoneOtpAuthManager.state

    private val _firstTimeRegState = MutableStateFlow(FirstTimeRegUiState())
    val firstTimeRegState: StateFlow<FirstTimeRegUiState> = _firstTimeRegState.asStateFlow()

    private val _appUpdateState = MutableStateFlow(AppUpdateUiState())
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    val workspaceConnectionState: StateFlow<WorkspaceConnectionState> =
        cloudSync?.connectionState ?: MutableStateFlow(WorkspaceConnectionState.Checking).asStateFlow()

    val cloudLoginMetadata: StateFlow<CloudLoginMetadata> =
        cloudSync?.loginMetadata ?: MutableStateFlow(CloudLoginMetadata()).asStateFlow()

    private val _cloudActionBusy = MutableStateFlow(false)
    val cloudActionBusy: StateFlow<Boolean> = _cloudActionBusy.asStateFlow()

    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating: StateFlow<Boolean> = _isAuthenticating.asStateFlow()

    val themePreset: StateFlow<ThemePreset> =
        (sessionPreferences?.themePresetFlow ?: flowOf(ThemePreset.EMERALD_CORPORATE))
            .catch { err ->
                Log.w("AppViewModel", "themePresetFlow error", err)
                emit(ThemePreset.EMERALD_CORPORATE)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ThemePreset.EMERALD_CORPORATE)

    val darkModeEnabled: StateFlow<Boolean> =
        (sessionPreferences?.darkModeEnabledFlow ?: flowOf(false))
            .catch { err ->
                Log.w("AppViewModel", "darkModeEnabledFlow error", err)
                emit(false)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val soundEnabled: StateFlow<Boolean> =
        (sessionPreferences?.soundEnabledFlow ?: flowOf(true))
            .catch { err ->
                Log.w("AppViewModel", "soundEnabledFlow error", err)
                emit(true)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val startupSoundStyle: StateFlow<StartupSoundStyle> =
        (sessionPreferences?.startupSoundStyleFlow ?: flowOf(StartupSoundStyle.ROYAL_FANFARE))
            .catch { err ->
                Log.w("AppViewModel", "startupSoundStyleFlow error", err)
                emit(StartupSoundStyle.ROYAL_FANFARE)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, StartupSoundStyle.ROYAL_FANFARE)

    val autoLoginEnabled: StateFlow<Boolean> =
        (sessionPreferences?.autoLoginEnabledFlow ?: flowOf(true))
            .catch { err ->
                Log.w("AppViewModel", "autoLoginEnabledFlow error", err)
                emit(true)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val autoLogoutMode: StateFlow<AutoLogoutMode> =
        (sessionPreferences?.autoLogoutModeFlow ?: flowOf(AutoLogoutMode.OFF))
            .catch { err ->
                Log.w("AppViewModel", "autoLogoutModeFlow error", err)
                emit(AutoLogoutMode.OFF)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, AutoLogoutMode.OFF)

    private val _driveBackupState = MutableStateFlow(DriveBackupState())
    val driveBackupState: StateFlow<DriveBackupState> = _driveBackupState.asStateFlow()

    private val _driveConsentRequest = MutableStateFlow<PendingIntent?>(null)
    val driveConsentRequest: StateFlow<PendingIntent?> = _driveConsentRequest.asStateFlow()

    private val _pendingDriveRestoreJson = MutableStateFlow<String?>(null)
    val pendingDriveRestoreJson: StateFlow<String?> = _pendingDriveRestoreJson.asStateFlow()

    private val _permissionsStatus = MutableStateFlow(AppPermissionsStatus())
    val permissionsStatus: StateFlow<AppPermissionsStatus> = _permissionsStatus.asStateFlow()

    private val _lowStockThreshold = MutableStateFlow(LowStockAlertState.DEFAULT_LOW_STOCK_THRESHOLD)
    val lowStockThreshold: StateFlow<Int> = _lowStockThreshold.asStateFlow()

    private val _lowStockAlertState = MutableStateFlow(LowStockAlertState())
    val lowStockAlertState: StateFlow<LowStockAlertState> = _lowStockAlertState.asStateFlow()

    val adminCredentialsState: StateFlow<AdminCredentialsState> =
        (sessionPreferences?.adminCredentialsFlow ?: flowOf(AdminCredentialsState()))
            .catch { err ->
                Log.w("AppViewModel", "adminCredentialsFlow error", err)
                emit(AdminCredentialsState())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, AdminCredentialsState())

    private val _adminPinStateLoaded = MutableStateFlow(sessionPreferences == null)

    val adminPinState: StateFlow<com.example.data.local.AdminPinState> =
        (sessionPreferences?.adminPinStateFlow ?: flowOf(com.example.data.local.AdminPinState()))
            .catch { err ->
                Log.w("AppViewModel", "adminPinStateFlow error", err)
                emit(com.example.data.local.AdminPinState())
            }
            .onEach { _adminPinStateLoaded.value = true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.data.local.AdminPinState())

    val isAdminPinConfigured: StateFlow<Boolean> = adminPinState
        .map { it.isConfigured }
        .catch { err ->
            Log.w("AppViewModel", "isAdminPinConfigured error", err)
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val requiresFirstTimeAdminPinSetup: StateFlow<Boolean> = combine(
        _authSession,
        adminPinState,
        _adminPinStateLoaded
    ) { session, pinState, loaded ->
        loaded && session != null && session.user.role == UserRole.ADMIN && !pinState.isConfigured
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false, "AppViewModel")

    val ownerViewConfigured: StateFlow<Boolean> =
        (sessionPreferences?.ownerViewConfiguredFlow ?: flowOf(false))
            .catch { err ->
                Log.w("AppViewModel", "ownerViewConfiguredFlow error", err)
                emit(false)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val biometricUnlockState: StateFlow<BiometricUnlockState> =
        (sessionPreferences?.biometricUnlockStateFlow ?: flowOf(BiometricUnlockState()))
            .catch { err ->
                Log.w("AppViewModel", "biometricUnlockStateFlow error", err)
                emit(BiometricUnlockState())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, BiometricUnlockState())

    private val _biometricAvailability = MutableStateFlow(BiometricAvailability.UNAVAILABLE)
    val biometricAvailability: StateFlow<BiometricAvailability> = _biometricAvailability.asStateFlow()

    private val _shouldAutoPromptBiometric = MutableStateFlow(false)
    val shouldAutoPromptBiometric: StateFlow<Boolean> = _shouldAutoPromptBiometric.asStateFlow()

    private val _adminRecoveryState = MutableStateFlow(AdminRecoveryUiState())
    val adminRecoveryState: StateFlow<AdminRecoveryUiState> = _adminRecoveryState.asStateFlow()

    private val _gmailConsentRequest = MutableStateFlow<PendingIntent?>(null)
    val gmailConsentRequest: StateFlow<PendingIntent?> = _gmailConsentRequest.asStateFlow()

    private val _localStaffLoginEvents = MutableStateFlow<List<StaffLoginNotificationItem>>(emptyList())
    private val _latestStaffLoginBanner = MutableStateFlow<StaffLoginNotificationItem?>(null)
    val latestStaffLoginBanner: StateFlow<StaffLoginNotificationItem?> = _latestStaffLoginBanner.asStateFlow()

    val staffLoginNotifications: StateFlow<List<StaffLoginNotificationItem>> = combine(
        _localStaffLoginEvents,
        cloudSync?.staffLoginEvents ?: flowOf(emptyList())
    ) { localEvents, cloudEvents ->
        val mappedCloud = cloudEvents.map { ev ->
            StaffLoginNotificationItem(
                eventId = ev.eventId.ifBlank { ev.id },
                staffId = ev.staffId,
                staffName = ev.staffName,
                vehicleName = ev.vehicleName,
                loginTimestampMs = ev.loginTimestampMs
            )
        }
        (localEvents + mappedCloud)
            .distinctBy { "${it.staffId}_${it.loginTimestampMs / 2000L}" }
            .sortedByDescending { it.loginTimestampMs }
            .take(30)
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "staffLoginNotifications error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeRecoveryChallenge: ActiveRecoveryChallenge? = null
    private var pendingGmailConsentAction: PendingGmailConsentAction? = null
    private var failedAdminLoginAttempts: Int = 0
    private var adminLoginLockoutUntilMs: Long = 0L
    private var failedOwnerLoginAttempts: Int = 0
    private var ownerLoginLockoutUntilMs: Long = 0L
    private val staffPinFailedAttempts: MutableMap<Long, Int> = mutableMapOf()
    private val staffPinLockoutUntilMs: MutableMap<Long, Long> = mutableMapOf()
    private var seenCloudLoginEventIds: MutableSet<String> = mutableSetOf()
    private var initialCloudLoginSnapshotLoaded: Boolean = false

    private var lastAlertSignature: List<Pair<Long, Int>> = emptyList()
    private var latestCompanyStockRows: List<CompanyStockRow> = emptyList()

    private var pendingDriveConsentAction = PendingDriveConsentAction.NONE
    private var autoDriveBackupJob: Job? = null

    val users: StateFlow<List<UserAccountEntity>> = repository.usersFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val vehicles: StateFlow<List<VehicleEntity>> = repository.vehiclesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val categories: StateFlow<List<ProductCategoryEntity>> = repository.categoriesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val activeCategories: StateFlow<List<ProductCategoryEntity>> = repository.activeCategoriesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val activeProducts: StateFlow<List<ProductEntity>> = repository.activeProductsFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val allProducts: StateFlow<List<ProductEntity>> = repository.allProductsFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val openings: StateFlow<List<OpeningStockEntity>> = repository.openingsFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val qrCylinders: StateFlow<List<CylinderQrEntity>> = repository.qrCoordinator.activeCylindersFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val qrScanLogs: StateFlow<List<CylinderQrScanLogEntity>> = repository.qrCoordinator.recentScanLogsFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val dashboardSummary: StateFlow<DashboardSummary?> = _selectedDate
        .flatMapLatest { date -> repository.observeDashboardSummary(date) }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null, "AppViewModel")

    val storeRows: StateFlow<List<StoreStockRow>> = _selectedDate
        .flatMapLatest { date -> repository.observeStoreStock(date) }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val selectedVehicleRows: StateFlow<List<VehicleStockRow>> = combine(_selectedVehicleId, _selectedDate) { vId, date ->
        vId to date
    }.flatMapLatest { (vId, date) ->
        if (vId == null) flowOf(emptyList()) else repository.observeVehicleStock(vId, date)
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val staffVehicleRows: StateFlow<List<VehicleStockRow>> = combine(_authSession, _selectedDate) { session, date ->
        session?.assignedVehicle?.id to date
    }.flatMapLatest { (vId, date) ->
        if (vId == null) flowOf(emptyList()) else repository.observeVehicleStock(vId, date)
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val allTransactionDisplayItems: StateFlow<List<TransactionDisplayItem>> = combine(
        repository.activeModeTransactionsFlow,
        repository.allProductsFlow
    ) { txs, products ->
        val pMap = products.associateBy { it.id }
        txs.mapNotNull { tx ->
            val product = pMap[tx.productId] ?: return@mapNotNull null
            TransactionDisplayItem(
                transaction = tx,
                productName = product.name,
                productCategory = product.category
            )
        }
    }.flowOn(Dispatchers.Default)
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val recentPurchaseCompanies: StateFlow<List<String>> = repository.recentPurchaseCompaniesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val suppliers: StateFlow<List<com.example.data.local.SupplierEntity>> = repository.suppliersFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val reportFolders: StateFlow<List<com.example.data.local.ReportFolderEntity>> = repository.reportFoldersFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val recentCustomerNames: StateFlow<List<String>> = repository.recentCustomerNamesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val allCustomerPendingRows: StateFlow<List<CustomerPendingRow>> = repository.observeCustomerPendingBalances(null)
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val selectedVehiclePendingRows: StateFlow<List<CustomerPendingRow>> = _selectedVehicleId
        .flatMapLatest { vId ->
            if (vId == null) flowOf(emptyList()) else repository.observeCustomerPendingBalances(vId)
        }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val staffVehiclePendingRows: StateFlow<List<CustomerPendingRow>> = _authSession
        .flatMapLatest { session ->
            val vId = session?.assignedVehicle?.id
            if (vId == null) flowOf(emptyList()) else repository.observeCustomerPendingBalances(vId)
        }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val differentGasReturns: StateFlow<List<DifferentGasReturnEntity>> = repository.differentGasReturnsFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val authorizedMobiles: StateFlow<List<AuthorizedMobileEntity>> = repository.authorizedMobilesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val registeredDevices: StateFlow<List<RegisteredDeviceEntity>> = repository.registeredDevicesFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val securityAuditLogs: StateFlow<List<SecurityAuditLogEntity>> = repository.securityAuditLogsFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val currentStaffPermissions: StateFlow<Set<StaffFeaturePermission>> = combine(
        _authSession,
        repository.authorizedMobilesFlow
    ) { session, mobiles ->
        if (session == null || session.user.role != UserRole.STAFF) {
            StaffFeaturePermission.entries.toSet()
        } else {
            val matched = mobiles.firstOrNull { it.isActive && it.staffUserId == session.user.id }
            if (matched != null) {
                StaffFeaturePermission.parseCsv(matched.allowedFeaturesCsv)
            } else {
                StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
            }
        }
    }.safeStateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS,
        "AppViewModel"
    )

    val staffQrBatches: StateFlow<List<com.example.data.local.StaffQrBatchEntryEntity>> =
        repository.staffQrBatchesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val vehicleQrTransfers: StateFlow<List<com.example.data.local.VehicleQrTransferEntity>> =
        repository.vehicleQrTransfersFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val authorizedStaffQrOperations: StateFlow<List<com.example.data.local.StaffQrOperationType>> = combine(
        _authSession,
        currentStaffPermissions
    ) { session, perms ->
        repository.staffQrBatchCoordinator.authorizedOperationsFor(session?.user, perms)
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val allSupervisorPermissions: StateFlow<List<com.example.data.local.SupervisorPermissionConfigEntity>> =
        repository.enterprise4Coordinator.supervisorPermissionsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val currentSupervisorPermissions: StateFlow<Set<com.example.data.model.SupervisorPermission>> = combine(
        _authSession,
        allSupervisorPermissions
    ) { session, configs ->
        when {
            session == null -> emptySet()
            session.user.role == UserRole.ADMIN -> com.example.data.model.SupervisorPermission.entries.toSet()
            session.user.role == UserRole.SUPERVISOR -> {
                val matched = configs.firstOrNull { it.supervisorUserId == session.user.id }
                com.example.data.model.SupervisorPermission.parseCsv(matched?.grantedPermissionsCsv)
            }
            else -> emptySet()
        }
    }.safeStateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.model.SupervisorPermission.DEFAULT_PERMISSIONS,
        "AppViewModel"
    )

    fun updateSupervisorPermissions(
        targetSupervisorId: Long,
        grantedPermissions: Set<com.example.data.model.SupervisorPermission>,
        reason: String = ""
    ) {
        val session = _authSession.value ?: return
        viewModelScope.launch {
            val result = repository.enterprise4Coordinator.updateSupervisorPermissions(
                session = session,
                targetSupervisorId = targetSupervisorId,
                grantedPermissions = grantedPermissions,
                reason = reason
            )
            handleOperationResult(result)
            if (result is OperationResult.Success) {
                val cfg = allSupervisorPermissions.value.firstOrNull { it.supervisorUserId == targetSupervisorId }
                    ?: com.example.data.local.SupervisorPermissionConfigEntity(
                        supervisorUserId = targetSupervisorId,
                        grantedPermissionsCsv = com.example.data.model.SupervisorPermission.toCsv(grantedPermissions),
                        updatedByAdminName = session.user.displayName
                    )
                val sync = (appContext?.applicationContext as? com.example.ConcordGasApp)?.container?.enterprise4CloudSync
                runCatching { sync?.pushSupervisorPermissions(cfg) }
            }
        }
    }

    fun auditSupervisorAction(
        actionType: String,
        target: String,
        details: String,
        authorized: Boolean = true
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.SUPERVISOR) return
        viewModelScope.launch {
            repository.recordSupervisorActionAudit(
                actor = session.user,
                actionType = actionType,
                target = target,
                details = details,
                authorized = authorized
            )
        }
    }

    // --- Manual Stock Entry Lock (DEFAULT LOCKED) & 8-Bucket Automated Live Stock Summary ---
    val manualStockPermissions: StateFlow<List<ManualStockPermissionEntity>> =
        repository.manualStockPermissionsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualStockAuditLogs: StateFlow<List<ManualStockAuditLogEntity>> =
        repository.manualStockAuditLogsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val isCurrentUserManualStockUnlocked: StateFlow<Boolean> = combine(
        _authSession,
        repository.manualStockPermissionsFlow
    ) { session, perms ->
        val user = session?.user ?: return@combine false
        if (user.role.isReadOnlyRole || user.role == UserRole.GUEST) return@combine false
        val rec = perms.firstOrNull { it.targetUserId == user.id } ?: return@combine false
        if (!rec.isUnlocked) return@combine false
        rec.expiresAtMs == 0L || rec.expiresAtMs > System.currentTimeMillis()
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false, "AppViewModel")

    val automatedStockSummary: StateFlow<AutomatedStockSummary> = qrSmart.automatedStockSummary

    fun grantManualStockPermission(
        targetUserId: Long,
        reason: String,
        durationMinutes: Int? = 60
    ) {
        val admin = _authSession.value?.user ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.grantManualStockPermission(
                    admin = admin,
                    targetUserId = targetUserId,
                    reason = reason,
                    durationMinutes = (durationMinutes ?: 0).toLong()
                )
            }
            handleOperationResult(res)
        }
    }

    fun revokeManualStockPermission(
        targetUserId: Long,
        reason: String = "Locked by Admin"
    ) {
        val admin = _authSession.value?.user ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.revokeManualStockPermission(
                    admin = admin,
                    targetUserId = targetUserId,
                    reason = reason
                )
            }
            handleOperationResult(res)
        }
    }

    fun recordManualStockEntry(
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        quantity: Int,
        reason: String,
        purchaseCompanyName: String = "",
        customerName: String = ""
    ) {
        val session = _authSession.value ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.recordManualStockTransaction(
                    businessDate = _selectedDate.value,
                    type = type,
                    productId = productId,
                    vehicleId = vehicleId,
                    actor = session.user,
                    quantity = quantity,
                    reason = reason,
                    purchaseCompanyName = purchaseCompanyName,
                    customerName = customerName
                )
            }
            handleOperationResult(res)
        }
    }

    val customerReturnHistory: StateFlow<List<CustomerReturnHistoryGroup>> = repository.customerReturnHistoryFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val staffReturnHistory: StateFlow<List<StaffReturnHistoryGroup>> = repository.staffReturnHistoryFlow
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val monthlySalesReport: StateFlow<List<MonthlyDailySaleRow>> = _selectedYearMonth
        .flatMapLatest { ym -> repository.observeMonthlySalesReport(ym) }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val productWiseSales: StateFlow<List<ProductSalesRow>> = _selectedYearMonth
        .flatMapLatest { ym -> repository.observeProductWiseSales(ym) }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val staffWiseSales: StateFlow<List<StaffSalesRow>> = combine(_selectedYearMonth, _selectedDate) { ym, date ->
        ym to date
    }.flatMapLatest { (ym, date) ->
        repository.observeStaffWiseSales(ym, date)
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val companyStockReport: StateFlow<List<CompanyStockRow>> = _selectedDate
        .flatMapLatest { date -> repository.observeCompanyStockReport(date) }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    // --- Staff Daily Duty Attendance (Morning In / Lunch Out / Break In / Duty Close) ---
    val allAttendance: StateFlow<List<StaffAttendanceEntity>> = repository.allAttendanceFlow
        .catch { err ->
            Log.w("AppViewModel", "allAttendanceFlow error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedDateAttendance: StateFlow<List<StaffAttendanceEntity>> = _selectedDate
        .flatMapLatest { date -> repository.observeAttendanceByDate(date) }
        .catch { err ->
            Log.w("AppViewModel", "selectedDateAttendance error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myTodayAttendance: StateFlow<StaffAttendanceEntity?> = combine(
        selectedDateAttendance,
        _authSession
    ) { rows, session ->
        val uid = session?.user?.id ?: return@combine null
        rows.firstOrNull { it.staffId == uid }
    }.catch { err ->
        Log.w("AppViewModel", "myTodayAttendance error", err)
        emit(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Staff Store-to-Vehicle Full & Vehicle-to-Store Empty Admin Approval Queue ---
    val allStoreTransferRequests: StateFlow<List<PendingStoreTransferEntity>> = repository.allPendingStoreTransfersFlow
        .catch { err ->
            Log.w("AppViewModel", "allStoreTransferRequests error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingStoreTransferRequests: StateFlow<List<PendingStoreTransferEntity>> = combine(
        allStoreTransferRequests,
        _authSession
    ) { list, _ ->
        list.filter { it.status == ApprovalStatus.PENDING.name }
    }.catch { err ->
        Log.w("AppViewModel", "pendingStoreTransferRequests error", err)
        emit(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myStoreTransferRequests: StateFlow<List<PendingStoreTransferEntity>> = combine(
        allStoreTransferRequests,
        _authSession
    ) { list, session ->
        val staffId = session?.user?.id ?: return@combine emptyList()
        list.filter { it.staffId == staffId }.take(20)
    }.catch { err ->
        Log.w("AppViewModel", "myStoreTransferRequests error", err)
        emit(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Universal Notifications Bell (Admin, Owner View, Staff) ---
    val visibleNotifications: StateFlow<List<AppNotificationEntity>> = combine(
        repository.allNotificationsFlow,
        _authSession
    ) { allNotifs, session ->
        val role = session?.user?.role ?: return@combine emptyList()
        val uid = session.user.id
        allNotifs.filter { n ->
            when (role) {
                UserRole.ADMIN, UserRole.OWNER_VIEW, UserRole.SUPERVISOR ->
                    n.targetScope == NotificationTargetScope.ALL.name ||
                        n.targetScope == NotificationTargetScope.ADMIN_OWNER.name
                UserRole.STAFF ->
                    n.targetScope == NotificationTargetScope.ALL.name ||
                        (n.targetScope == NotificationTargetScope.STAFF.name &&
                            (n.targetStaffId == 0L || n.targetStaffId == uid))
                UserRole.GUEST -> false
            }
        }
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "visibleNotifications error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationCount: StateFlow<Int> = combine(
        visibleNotifications,
        pendingStoreTransferRequests,
        _authSession
    ) { notifs, pendingReqs, session ->
        val unreadAlerts = notifs.count { !it.isRead }
        val pendingCount = if (session?.user?.role == UserRole.ADMIN) pendingReqs.size else 0
        if (unreadAlerts == 0 && pendingCount > 0) pendingCount else unreadAlerts
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "unreadNotificationCount error", err)
            emit(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // --- Team & Admin-Owner Conversation Chat + Live Typing Indicators ---
    private val _lastSeenChatMs = MutableStateFlow(0L)
    private val _localTypingStatuses = MutableStateFlow<Map<String, CloudTypingStatus>>(emptyMap())

    val teamChatMessages: StateFlow<List<ChatMessageEntity>> = combine(
        repository.allChatMessagesFlow,
        _authSession
    ) { msgs, _ ->
        msgs.filter { it.channel == ChatChannel.TEAM_CHAT.name }
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "teamChatMessages error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminOwnerChatMessages: StateFlow<List<ChatMessageEntity>> = combine(
        repository.allChatMessagesFlow,
        _authSession
    ) { msgs, session ->
        val role = session?.user?.role
        if (role == UserRole.ADMIN || role?.isReadOnlyRole == true) {
            msgs.filter { it.channel == ChatChannel.ADMIN_OWNER.name }
        } else {
            emptyList()
        }
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "adminOwnerChatMessages error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadChatCount: StateFlow<Int> = combine(
        repository.allChatMessagesFlow,
        _lastSeenChatMs,
        _authSession
    ) { msgs, lastSeen, session ->
        val role = session?.user?.role ?: return@combine 0
        val myName = session.user.displayName
        msgs.count { m ->
            val allowed = m.channel == ChatChannel.TEAM_CHAT.name ||
                role == UserRole.ADMIN || role.isReadOnlyRole
            allowed && m.createdAtMs > lastSeen && !m.senderName.equals(myName, ignoreCase = true)
        }
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "unreadChatCount error", err)
            emit(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val activeTypingStatuses: StateFlow<List<CloudTypingStatus>> = combine(
        _localTypingStatuses,
        cloudSync?.typingStatuses ?: flowOf(emptyList()),
        _authSession
    ) { localMap, cloudList, session ->
        val now = System.currentTimeMillis()
        val myId = currentTypingId(session)
        val merged = LinkedHashMap<String, CloudTypingStatus>()
        cloudList.forEach { merged[it.typingId.ifBlank { it.id }] = it }
        localMap.forEach { (k, v) -> merged[k] = v }
        merged.values.filter { st ->
            st.isTyping &&
                (now - st.updatedAtMs) <= 15_000L &&
                st.typingId != myId
        }
    }.flowOn(Dispatchers.Default)
        .catch { err ->
            Log.w("AppViewModel", "activeTypingStatuses error", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        safeViewModelScope.launch {
            try {
                val startupResult = withContext(Dispatchers.IO) {
                    repository.initializeDatabase()
                    val bioAvail = runCatching {
                        appContext?.let { BiometricAuthManager.checkAvailability(it) }
                    }.getOrNull() ?: BiometricAvailability.UNAVAILABLE
                    val bioState = runCatching {
                        sessionPreferences?.biometricUnlockStateFlow?.first()
                    }.getOrNull() ?: BiometricUnlockState()
                    val shouldAutoLogin = runCatching {
                        sessionPreferences?.autoLoginEnabledFlow?.first()
                    }.getOrNull() ?: true
                    val logoutMode = runCatching {
                        sessionPreferences?.autoLogoutModeFlow?.first()
                    }.getOrNull() ?: AutoLogoutMode.OFF
                    val ownerConfigured = runCatching {
                        sessionPreferences?.ownerViewConfiguredFlow?.first() == true
                    }.getOrNull() ?: false

                    val canRestoreWithoutPrompt = shouldAutoLogin &&
                        logoutMode != AutoLogoutMode.ON_MINIMIZE &&
                        !bioState.passwordRequiredAfterLogout
                    val savedRole = if (canRestoreWithoutPrompt) {
                        runCatching { sessionPreferences?.getLoggedInRole() }.getOrNull()
                    } else {
                        null
                    }
                    val savedUserId = if (canRestoreWithoutPrompt) {
                        runCatching { sessionPreferences?.getLoggedInUserId() }.getOrNull()
                    } else {
                        null
                    }
                    val restoredSession = if (savedRole != UserRole.OWNER_VIEW && savedUserId != null) {
                        runCatching { repository.getSessionForUserId(savedUserId) }.getOrNull()
                    } else {
                        null
                    }
                    if (savedRole != UserRole.OWNER_VIEW && savedUserId != null && restoredSession == null) {
                        runCatching { sessionPreferences?.clearLoggedInUserId() }
                    }
                    Triple(bioAvail, bioState, Triple(savedRole, ownerConfigured, restoredSession))
                }

                val bioAvail = startupResult.first
                val bioState = startupResult.second
                val (savedRole, ownerConfigured, restored) = startupResult.third
                _biometricAvailability.value = bioAvail

                if (bioState.isReadyForBiometric && bioAvail == BiometricAvailability.AVAILABLE) {
                    // Armed after first-time password login: require Fingerprint / Face Unlock on next app open
                    _authSession.value = null
                    _shouldAutoPromptBiometric.value = true
                } else if (savedRole == UserRole.OWNER_VIEW && ownerConfigured) {
                    _authSession.value = buildOwnerViewSession()
                } else if (restored != null) {
                    _authSession.value = restored
                    if (restored.assignedVehicle != null) {
                        _selectedVehicleId.value = restored.assignedVehicle.id
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("AppViewModel", "Startup initialization encountered a non-fatal error", t)
            } finally {
                _isInitialized.value = true
            }
            launch(Dispatchers.IO) {
                try {
                    cloudSync?.connectForSignedInUser()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w("AppViewModel", "Cloud sync connect failed during startup", t)
                }
            }
            launch(Dispatchers.IO) {
                try {
                    loadDriveAndPermissionState()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w("AppViewModel", "Drive/permission state load failed during startup", t)
                }
            }
        }

        if (sessionPreferences != null) {
            safeViewModelScope.launch {
                sessionPreferences.lowStockThresholdFlow
                    .catch { Log.w("AppViewModel", "lowStockThresholdFlow error", it) }
                    .collect { savedThreshold ->
                        _lowStockThreshold.value = savedThreshold
                    }
            }
            safeViewModelScope.launch {
                sessionPreferences.adminUpdatePolicyFlow
                    .catch { Log.w("AppViewModel", "adminUpdatePolicyFlow error", it) }
                    .collect { savedPolicy ->
                        _appUpdateState.value = _appUpdateState.value.copy(adminPolicy = savedPolicy)
                    }
            }
            safeViewModelScope.launch {
                try {
                    val lastChecked = withContext(Dispatchers.IO) {
                        sessionPreferences.getLastAutoUpdateCheckMs()
                    }
                    if (lastChecked > 0L && _appUpdateState.value.lastCheckedAtMs == 0L) {
                        _appUpdateState.value = _appUpdateState.value.copy(lastCheckedAtMs = lastChecked)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w("AppViewModel", "Failed reading last auto-update check timestamp", t)
                }
            }
            if (cloudSync != null) {
                safeViewModelScope.launch {
                    try {
                        cloudSync.adminSettings.collect { cloudSettings ->
                            if (cloudSettings != null) {
                                try {
                                    if (cloudSettings.adminLoginUsername.isNotBlank() &&
                                        cloudSettings.adminPasswordHash.isNotBlank()
                                    ) {
                                        val localCreds = sessionPreferences.adminCredentialsFlow.first()
                                        if (localCreds.username != cloudSettings.adminLoginUsername ||
                                            localCreds.passwordHash != cloudSettings.adminPasswordHash ||
                                            localCreds.recoveryEmail != cloudSettings.adminRecoveryEmail
                                        ) {
                                            sessionPreferences.saveAdminCredentials(
                                                username = cloudSettings.adminLoginUsername,
                                                passwordHash = cloudSettings.adminPasswordHash,
                                                recoveryEmail = cloudSettings.adminRecoveryEmail.ifBlank {
                                                    CloudSyncRepository.ADMIN_EMAIL
                                                }
                                            )
                                        }
                                    }
                                    if (cloudSettings.ownerViewPasswordHash.isNotBlank()) {
                                        val localOwnerHash = sessionPreferences.ownerViewPasswordHashFlow.first()
                                        if (localOwnerHash != cloudSettings.ownerViewPasswordHash) {
                                            sessionPreferences.saveOwnerViewPasswordHash(cloudSettings.ownerViewPasswordHash)
                                        }
                                    }
                                    if (cloudSettings.adminPinHash.isNotBlank()) {
                                        val localPinState = sessionPreferences.adminPinStateFlow.first()
                                        if (localPinState.pinHash != cloudSettings.adminPinHash) {
                                            sessionPreferences.saveAdminPinHash(
                                                pinHash = cloudSettings.adminPinHash,
                                                configuredAtMs = cloudSettings.adminPinUpdatedAtMs.takeIf { it > 0L }
                                                    ?: System.currentTimeMillis()
                                            )
                                        }
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    Log.w("AppViewModel", "Failed applying cloud admin settings", t)
                                }
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        Log.w("AppViewModel", "adminSettings flow error", t)
                    }
                }
                safeViewModelScope.launch {
                    try {
                        cloudSync.staffLoginEvents.collect { events ->
                            if (!initialCloudLoginSnapshotLoaded) {
                                seenCloudLoginEventIds.addAll(events.map { it.eventId.ifBlank { it.id } })
                                initialCloudLoginSnapshotLoaded = true
                                return@collect
                            }
                            val fresh = events.filter { ev ->
                                val id = ev.eventId.ifBlank { ev.id }
                                id.isNotBlank() && seenCloudLoginEventIds.add(id)
                            }
                            if (fresh.isNotEmpty()) {
                                val newest = fresh.maxBy { it.loginTimestampMs }
                                val item = StaffLoginNotificationItem(
                                    eventId = newest.eventId.ifBlank { newest.id },
                                    staffId = newest.staffId,
                                    staffName = newest.staffName,
                                    vehicleName = newest.vehicleName,
                                    loginTimestampMs = newest.loginTimestampMs
                                )
                                _latestStaffLoginBanner.value = item
                                appContext?.let { ctx ->
                                    runCatching {
                                        StaffLoginNotificationManager.notifyStaffLogin(
                                            context = ctx,
                                            staffName = item.staffName,
                                            vehicleName = item.vehicleName,
                                            loginTimestampMs = item.loginTimestampMs
                                        )
                                    }
                                }
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        Log.w("AppViewModel", "staffLoginEvents flow error", t)
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(
                _selectedDate.flatMapLatest { date -> repository.observeCompanyStockReport(date) },
                _lowStockThreshold
            ) { stockRows, threshold ->
                stockRows to threshold
            }
                .catch { Log.w("AppViewModel", "companyStockReport monitor error", it) }
                .collect { (stockRows, threshold) ->
                    latestCompanyStockRows = stockRows
                    checkLowStockLevels(stockRows = stockRows, threshold = threshold)
                }
        }
    }

    /**
     * Checks whether active product store stock levels drop below the pre-set threshold
     * and updates [lowStockAlertState] so the Dashboard can surface an actionable alert.
     */
    fun checkLowStockLevels(
        stockRows: List<CompanyStockRow> = latestCompanyStockRows.ifEmpty { companyStockReport.value },
        threshold: Int = _lowStockThreshold.value
    ): LowStockAlertState {
        val safeThreshold = threshold.coerceIn(0, 999)
        val lowItems = if (safeThreshold <= 0) {
            emptyList()
        } else {
            stockRows
                .filter { it.product.isActive && it.storeFull < safeThreshold }
                .sortedWith(compareBy<CompanyStockRow> { it.storeFull }.thenBy { it.product.name })
                .map { row ->
                    LowStockProductItem(
                        productId = row.product.id,
                        productName = row.product.name,
                        category = row.product.category,
                        storeFullBalance = row.storeFull,
                        vehiclesFullBalance = row.vehiclesFull,
                        totalFullBalance = row.totalFull,
                        threshold = safeThreshold
                    )
                }
        }

        val currentSignature = lowItems.map { it.productId to it.storeFullBalance }
        val previousState = _lowStockAlertState.value
        val keepDismissed = previousState.isDismissedForCurrentAlert &&
            previousState.threshold == safeThreshold &&
            currentSignature == lastAlertSignature &&
            lowItems.isNotEmpty()

        lastAlertSignature = currentSignature
        val updatedState = LowStockAlertState(
            isAlertVisible = lowItems.isNotEmpty(),
            threshold = safeThreshold,
            lowStockItems = lowItems,
            isDismissedForCurrentAlert = keepDismissed
        )
        _lowStockAlertState.value = updatedState
        return updatedState
    }

    fun updateLowStockThreshold(newThreshold: Int) {
        val session = _authSession.value
        if (session != null && session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Only Admin can change the low stock alert threshold."
            )
            return
        }
        val safeThreshold = newThreshold.coerceIn(0, 999)
        _lowStockThreshold.value = safeThreshold
        lastAlertSignature = emptyList()
        checkLowStockLevels(threshold = safeThreshold)
        viewModelScope.launch {
            sessionPreferences?.setLowStockThreshold(safeThreshold)
            _snackbarMessage.value = if (safeThreshold == 0) {
                "Low stock alert muted (threshold set to 0)."
            } else {
                "Low stock alert threshold updated to $safeThreshold full cylinders."
            }
        }
    }

    fun dismissLowStockAlert() {
        val current = _lowStockAlertState.value
        if (current.isAlertVisible) {
            _lowStockAlertState.value = current.copy(isDismissedForCurrentAlert = true)
        }
    }

    private suspend fun loadDriveAndPermissionState() {
        val (enabled, lastAt, lastId) = withContext(Dispatchers.IO) {
            Triple(
                sessionPreferences?.autoDriveBackupEnabledFlow?.first() ?: false,
                sessionPreferences?.lastDriveBackupAtMsFlow?.first() ?: 0L,
                sessionPreferences?.lastDriveFileIdFlow?.first() ?: ""
            )
        }
        val authorized = withContext(Dispatchers.IO) {
            when (driveBackupManager?.authorizeDriveAccess(allowConsentPrompt = false)) {
                is DriveAuthResult.Authorized -> true
                else -> false
            }
        }
        val statusMsg = when {
            enabled && authorized && lastAt > 0L -> "Auto Drive Backup active"
            authorized -> "Google Drive connected"
            enabled -> "Tap Authorize Google Drive to resume auto backup"
            else -> "Google Drive backup not yet connected"
        }
        _driveBackupState.value = _driveBackupState.value.copy(
            autoBackupEnabled = enabled,
            driveAuthorized = authorized,
            lastBackupAtMs = lastAt,
            lastFileId = lastId,
            lastStatusMessage = statusMsg
        )
        refreshPermissionsStatus(authorized)
    }

    fun refreshPermissionsStatus(driveAuthorizedOverride: Boolean? = null) {
        val ctx = appContext ?: return
        val driveOk = driveAuthorizedOverride ?: _driveBackupState.value.driveAuthorized
        viewModelScope.launch(Dispatchers.IO) {
            _permissionsStatus.value = AppPermissionsManager.evaluateStatus(ctx, driveAuthorized = driveOk)
        }
    }

    fun requestGoogleDriveAuthorizationAndEnable() {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can configure Google Drive backup storage.")
            return
        }
        setAutoDriveBackupEnabled(true)
    }

    fun setAutoDriveBackupEnabled(enabled: Boolean) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can manage Google Drive auto-backup.")
            return
        }
        viewModelScope.launch {
            if (!enabled) {
                sessionPreferences?.setAutoDriveBackupEnabled(false)
                _driveBackupState.value = _driveBackupState.value.copy(
                    autoBackupEnabled = false,
                    lastStatusMessage = "Auto Google Drive backup paused"
                )
                syncAdminDriveSettingsToCloud()
                return@launch
            }

            val mgr = driveBackupManager
            if (mgr == null) {
                _snackbarMessage.value = "Google Drive backup manager unavailable."
                return@launch
            }

            when (val authRes = mgr.authorizeDriveAccess(allowConsentPrompt = true)) {
                is DriveAuthResult.Authorized -> {
                    sessionPreferences?.setAutoDriveBackupEnabled(true)
                    _driveBackupState.value = _driveBackupState.value.copy(
                        autoBackupEnabled = true,
                        driveAuthorized = true,
                        lastStatusMessage = "Auto Drive backup enabled"
                    )
                    refreshPermissionsStatus(true)
                    backUpToGoogleDriveNow(accessTokenOverride = authRes.accessToken)
                }
                is DriveAuthResult.NeedsConsent -> {
                    pendingDriveConsentAction = PendingDriveConsentAction.ENABLE_AUTO_AND_BACKUP
                    _driveConsentRequest.value = authRes.pendingIntent
                }
                is DriveAuthResult.Error -> {
                    _driveBackupState.value = _driveBackupState.value.copy(
                        lastStatusMessage = authRes.message
                    )
                    _warningAlert.value = WarningAlert("Google Drive Setup", authRes.message)
                }
            }
        }
    }

    fun backUpToGoogleDriveNow(accessTokenOverride: String? = null) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can back up company data to Google Drive.")
            return
        }
        val mgr = driveBackupManager ?: return
        if (_driveBackupState.value.isBackingUp) return

        viewModelScope.launch {
            _driveBackupState.value = _driveBackupState.value.copy(
                isBackingUp = true,
                lastStatusMessage = "Uploading backup to Google Drive..."
            )
            try {
                val token = accessTokenOverride ?: when (val authRes = mgr.authorizeDriveAccess(allowConsentPrompt = true)) {
                    is DriveAuthResult.Authorized -> authRes.accessToken
                    is DriveAuthResult.NeedsConsent -> {
                        pendingDriveConsentAction = PendingDriveConsentAction.BACKUP_NOW
                        _driveConsentRequest.value = authRes.pendingIntent
                        _driveBackupState.value = _driveBackupState.value.copy(
                            isBackingUp = false,
                            lastStatusMessage = "Waiting for Google Drive consent..."
                        )
                        return@launch
                    }
                    is DriveAuthResult.Error -> {
                        _driveBackupState.value = _driveBackupState.value.copy(
                            isBackingUp = false,
                            driveAuthorized = false,
                            lastStatusMessage = authRes.message
                        )
                        refreshPermissionsStatus(false)
                        _warningAlert.value = WarningAlert("Google Drive Auth", authRes.message)
                        return@launch
                    }
                }

                val json = backupManager.exportBackupJson()
                val uploadRes = mgr.uploadJsonBackup(jsonContent = json, accessTokenOverride = token)
                uploadRes.onSuccess { receipt ->
                    sessionPreferences?.saveDriveBackupReceipt(receipt.uploadedAtMs, receipt.fileId)
                    _driveBackupState.value = _driveBackupState.value.copy(
                        isBackingUp = false,
                        driveAuthorized = true,
                        lastBackupAtMs = receipt.uploadedAtMs,
                        lastFileId = receipt.fileId,
                        lastStatusMessage = "Backed up to Google Drive (${receipt.fileName})"
                    )
                    refreshPermissionsStatus(true)
                    syncAdminDriveSettingsToCloud()
                    appContext?.let { ctx ->
                        AppPermissionsManager.postDriveBackupNotification(
                            context = ctx,
                            title = "C&A GAS Backup",
                            message = "Google Drive cloud backup saved automatically."
                        )
                    }
                    _snackbarMessage.value = "Backed up to Google Drive."
                }.onFailure { err ->
                    _driveBackupState.value = _driveBackupState.value.copy(
                        isBackingUp = false,
                        lastStatusMessage = err.localizedMessage ?: "Google Drive upload failed"
                    )
                    _warningAlert.value = WarningAlert(
                        "Google Drive Backup Failed",
                        err.localizedMessage ?: "Unable to upload backup to Google Drive."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (_driveBackupState.value.isBackingUp) {
                    _driveBackupState.value = _driveBackupState.value.copy(isBackingUp = false)
                }
            }
        }
    }

    fun restoreFromGoogleDriveNow(accessTokenOverride: String? = null) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can restore from Google Drive.")
            return
        }
        val mgr = driveBackupManager ?: return
        if (_driveBackupState.value.isRestoring) return

        viewModelScope.launch {
            _driveBackupState.value = _driveBackupState.value.copy(
                isRestoring = true,
                lastStatusMessage = "Downloading backup from Google Drive..."
            )
            try {
                val token = accessTokenOverride ?: when (val authRes = mgr.authorizeDriveAccess(allowConsentPrompt = true)) {
                    is DriveAuthResult.Authorized -> authRes.accessToken
                    is DriveAuthResult.NeedsConsent -> {
                        pendingDriveConsentAction = PendingDriveConsentAction.RESTORE_NOW
                        _driveConsentRequest.value = authRes.pendingIntent
                        _driveBackupState.value = _driveBackupState.value.copy(isRestoring = false)
                        return@launch
                    }
                    is DriveAuthResult.Error -> {
                        _driveBackupState.value = _driveBackupState.value.copy(
                            isRestoring = false,
                            lastStatusMessage = authRes.message
                        )
                        _warningAlert.value = WarningAlert("Google Drive Auth", authRes.message)
                        return@launch
                    }
                }

                mgr.downloadLatestBackupJson(accessTokenOverride = token)
                    .onSuccess { json ->
                        _driveBackupState.value = _driveBackupState.value.copy(
                            isRestoring = false,
                            driveAuthorized = true,
                            lastStatusMessage = "Drive backup downloaded — confirm restore"
                        )
                        refreshPermissionsStatus(true)
                        _pendingDriveRestoreJson.value = json
                    }
                    .onFailure { err ->
                        _driveBackupState.value = _driveBackupState.value.copy(
                            isRestoring = false,
                            lastStatusMessage = err.localizedMessage ?: "Drive restore failed"
                        )
                        _warningAlert.value = WarningAlert(
                            "Google Drive Restore",
                            err.localizedMessage ?: "Could not fetch backup from Google Drive."
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (_driveBackupState.value.isRestoring) {
                    _driveBackupState.value = _driveBackupState.value.copy(isRestoring = false)
                }
            }
        }
    }

    fun confirmPendingDriveRestore() {
        val json = _pendingDriveRestoreJson.value ?: return
        _pendingDriveRestoreJson.value = null
        restoreBackupJson(json)
    }

    fun dismissPendingDriveRestore() {
        _pendingDriveRestoreJson.value = null
    }

    fun handleDriveConsentResult(resultCode: Int, data: Intent?) {
        _driveConsentRequest.value = null
        val action = pendingDriveConsentAction
        pendingDriveConsentAction = PendingDriveConsentAction.NONE

        val mgr = driveBackupManager ?: return
        if (resultCode != Activity.RESULT_OK) {
            _driveBackupState.value = _driveBackupState.value.copy(
                lastStatusMessage = "Google Drive authorization cancelled"
            )
            _snackbarMessage.value = "Google Drive permission was not granted."
            return
        }

        val token = mgr.extractTokenFromConsentResult(data)
        if (token.isNullOrBlank()) {
            _driveBackupState.value = _driveBackupState.value.copy(
                lastStatusMessage = "Google Drive authorization returned no token"
            )
            return
        }

        viewModelScope.launch {
            _driveBackupState.value = _driveBackupState.value.copy(
                driveAuthorized = true,
                lastStatusMessage = "Google Drive authorized"
            )
            refreshPermissionsStatus(true)
            when (action) {
                PendingDriveConsentAction.ENABLE_AUTO_AND_BACKUP -> {
                    sessionPreferences?.setAutoDriveBackupEnabled(true)
                    _driveBackupState.value = _driveBackupState.value.copy(autoBackupEnabled = true)
                    backUpToGoogleDriveNow(accessTokenOverride = token)
                }
                PendingDriveConsentAction.BACKUP_NOW -> backUpToGoogleDriveNow(accessTokenOverride = token)
                PendingDriveConsentAction.RESTORE_NOW -> restoreFromGoogleDriveNow(accessTokenOverride = token)
                PendingDriveConsentAction.NONE -> syncAdminDriveSettingsToCloud()
            }
        }
    }

    fun dismissDriveConsentRequest() {
        _driveConsentRequest.value = null
        pendingDriveConsentAction = PendingDriveConsentAction.NONE
    }

    private fun scheduleAutoDriveBackup() {
        if (driveBackupManager == null || !_driveBackupState.value.autoBackupEnabled) return
        val session = _authSession.value
        val conn = workspaceConnectionState.value
        val canAdminBackup = session?.user?.role == UserRole.ADMIN ||
            (conn is WorkspaceConnectionState.Connected && conn.isOwnerOrAdmin)
        if (!canAdminBackup) return

        autoDriveBackupJob?.cancel()
        autoDriveBackupJob = viewModelScope.launch {
            delay(2500L)
            val authRes = driveBackupManager.authorizeDriveAccess(allowConsentPrompt = false)
            if (authRes is DriveAuthResult.Authorized) {
                val json = backupManager.exportBackupJson()
                driveBackupManager.uploadJsonBackup(json, accessTokenOverride = authRes.accessToken)
                    .onSuccess { receipt ->
                        sessionPreferences?.saveDriveBackupReceipt(receipt.uploadedAtMs, receipt.fileId)
                        _driveBackupState.value = _driveBackupState.value.copy(
                            driveAuthorized = true,
                            lastBackupAtMs = receipt.uploadedAtMs,
                            lastFileId = receipt.fileId,
                            lastStatusMessage = "Auto-saved to Google Drive"
                        )
                        syncAdminDriveSettingsToCloud()
                    }
                    .onFailure { err ->
                        _driveBackupState.value = _driveBackupState.value.copy(
                            lastStatusMessage = "Auto-backup deferred: ${err.localizedMessage ?: "Offline"}"
                        )
                    }
            } else {
                _driveBackupState.value = _driveBackupState.value.copy(
                    driveAuthorized = false,
                    lastStatusMessage = "Auto-backup paused: re-authorize Google Drive"
                )
                refreshPermissionsStatus(false)
            }
        }
    }

    private suspend fun syncAdminDriveSettingsToCloud() {
        val conn = workspaceConnectionState.value
        if (conn !is WorkspaceConnectionState.Connected || !conn.isOwnerOrAdmin) return
        val st = _driveBackupState.value
        cloudSync?.saveAdminDriveSettings(
            autoDriveBackupEnabled = st.autoBackupEnabled,
            lastDriveBackupAtMs = st.lastBackupAtMs,
            lastDriveFileId = st.lastFileId,
            lastDriveBackupStatus = st.lastStatusMessage,
            themePreset = themePreset.value.name,
            autoLogoutMode = autoLogoutMode.value.name
        )
    }

    fun saveReportToCloudAndDrive(reportType: ReportType, table: ReportTable, uploadPdfToDrive: Boolean) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Restricted: Only Admin can archive company reports.")
            return
        }
        viewModelScope.launch {
            var driveFileId = ""
            if (uploadPdfToDrive && driveBackupManager != null) {
                when (val authRes = driveBackupManager.authorizeDriveAccess(allowConsentPrompt = true)) {
                    is DriveAuthResult.Authorized -> {
                        val out = ByteArrayOutputStream()
                        ReportExporter.writePdf(table, out)
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        val fileName = "Concord_${reportType.name.lowercase()}_$stamp.pdf"
                        val uploadRes = driveBackupManager.uploadReportDocument(
                            fileName = fileName,
                            mimeType = "application/pdf",
                            bytes = out.toByteArray(),
                            accessTokenOverride = authRes.accessToken
                        )
                        uploadRes.onSuccess { receipt ->
                            driveFileId = receipt.fileId
                        }.onFailure { err ->
                            _snackbarMessage.value = "Drive report upload failed: ${err.localizedMessage}"
                        }
                    }
                    is DriveAuthResult.NeedsConsent -> {
                        pendingDriveConsentAction = PendingDriveConsentAction.NONE
                        _driveConsentRequest.value = authRes.pendingIntent
                    }
                    is DriveAuthResult.Error -> {
                        _snackbarMessage.value = authRes.message
                    }
                }
            }

            val totalsStr = table.footerTotals?.joinToString(" | ").orEmpty()
            val reportId = "${reportType.name}_${_selectedDate.value.replace("-", "_")}"
            val cloudRes = cloudSync?.saveAdminReportSnapshot(
                reportId = reportId,
                reportType = reportType.name,
                reportTitle = table.reportTitle,
                subtitle = table.subtitle,
                businessDate = _selectedDate.value,
                yearMonth = _selectedYearMonth.value,
                generatedBy = session.user.displayName,
                rowCount = table.rows.size,
                summaryTotals = totalsStr,
                driveFileId = driveFileId
            )

            _snackbarMessage.value = when {
                driveFileId.isNotBlank() && cloudRes?.isSuccess == true ->
                    "Report saved to Google Drive & Admin Cloud!"
                driveFileId.isNotBlank() ->
                    "Report uploaded to Google Drive!"
                cloudRes?.isSuccess == true ->
                    "Report snapshot synced to Admin Cloud."
                else -> cloudRes?.exceptionOrNull()?.localizedMessage ?: "Report save attempted."
            }
        }
    }

    fun setThemePreset(preset: ThemePreset) {
        viewModelScope.launch {
            sessionPreferences?.setThemePreset(preset)
            if (preset == ThemePreset.MIDNIGHT_DARK) {
                sessionPreferences?.setDarkModeEnabled(true)
            }
        }
    }

    fun setDarkModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences?.setDarkModeEnabled(enabled)
            if (!enabled && themePreset.value == ThemePreset.MIDNIGHT_DARK) {
                sessionPreferences?.setThemePreset(ThemePreset.EMERALD_CORPORATE)
            }
        }
    }

    fun toggleDarkMode() {
        val currentlyDark = darkModeEnabled.value || themePreset.value == ThemePreset.MIDNIGHT_DARK
        setDarkModeEnabled(!currentlyDark)
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { sessionPreferences?.setSoundEnabled(enabled) }
    }

    fun setStartupSoundStyle(style: StartupSoundStyle) {
        viewModelScope.launch { sessionPreferences?.setStartupSoundStyle(style) }
    }

    fun setAutoLoginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences?.setAutoLoginEnabled(enabled)
            if (!enabled) {
                sessionPreferences?.clearLoggedInUserId()
            } else {
                _authSession.value?.user?.let { u ->
                    sessionPreferences?.saveLoggedInUserId(u.id, u.role)
                }
            }
        }
    }

    fun setAutoLogoutMode(mode: AutoLogoutMode) {
        viewModelScope.launch { sessionPreferences?.setAutoLogoutMode(mode) }
    }

    fun lockSessionOnAutoLogout(reason: String = "Session locked by Auto-Logout.") {
        if (_authSession.value != null) {
            _authSession.value = null
            _loginError.value = reason
            val bioState = biometricUnlockState.value
            if (bioState.isReadyForBiometric && _biometricAvailability.value == BiometricAvailability.AVAILABLE) {
                _shouldAutoPromptBiometric.value = true
            }
            viewModelScope.launch {
                sessionPreferences?.clearLoggedInUserId()
                cloudSync?.clearLinkedStaffMetadata()
            }
        }
    }

    fun refreshBiometricAvailability() {
        val ctx = appContext ?: run {
            _biometricAvailability.value = BiometricAvailability.UNAVAILABLE
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _biometricAvailability.value = BiometricAuthManager.checkAvailability(ctx)
        }
    }

    fun consumeAutoPromptBiometric() {
        _shouldAutoPromptBiometric.value = false
    }

    fun completeBiometricUnlock() {
        if (_isAuthenticating.value) return
        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val bioState = sessionPreferences?.biometricUnlockStateFlow?.first() ?: biometricUnlockState.value
                if (!bioState.isReadyForBiometric) {
                    _loginError.value = "Sign in once with Password / PIN first to unlock with Fingerprint or Face."
                    return@launch
                }
                val role = bioState.role ?: return@launch
                if (role == UserRole.ADMIN && isStaffRestrictedDevice()) {
                    _loginError.value = "Admin login is restricted on this Staff device."
                    return@launch
                }
                val session = when (role) {
                    UserRole.OWNER_VIEW -> {
                        val configured = sessionPreferences?.ownerViewConfiguredFlow?.first() ?: ownerViewConfigured.value
                        if (!configured) {
                            _loginError.value = "Owner View password is not configured."
                            return@launch
                        }
                        buildOwnerViewSession()
                    }
                    UserRole.ADMIN, UserRole.STAFF, UserRole.SUPERVISOR -> {
                        val restored = repository.getSessionForUserId(bioState.userId)
                        if (restored == null || !restored.user.isActive || restored.user.role != role) {
                            _loginError.value = "Saved account is unavailable. Please sign in with Password / PIN."
                            return@launch
                        }
                        restored
                    }
                    UserRole.GUEST -> {
                        _loginError.value = "Guest Demo Mode uses demo PIN 1234."
                        return@launch
                    }
                }
                if (autoLoginEnabled.value) {
                    sessionPreferences?.saveLoggedInUserId(session.user.id, session.user.role)
                }
                _shouldAutoPromptBiometric.value = false
                _authSession.value = session
                _loginError.value = null
                _selectedDate.value = InventoryRepository.todayIsoDate()
                if (session.assignedVehicle != null) {
                    _selectedVehicleId.value = session.assignedVehicle.id
                }
                if (session.user.role == UserRole.STAFF) {
                    emitStaffLoginNotification(session)
                }
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    private fun emitStaffLoginNotification(session: AuthSession) {
        val nowMs = System.currentTimeMillis()
        val vehicleName = session.assignedVehicle?.name.orEmpty()
        val localEvent = StaffLoginNotificationItem(
            eventId = "local_login_${session.user.id}_$nowMs",
            staffId = session.user.id,
            staffName = session.user.displayName,
            vehicleName = vehicleName,
            loginTimestampMs = nowMs
        )
        _localStaffLoginEvents.value = (listOf(localEvent) + _localStaffLoginEvents.value).take(30)
        _latestStaffLoginBanner.value = localEvent
        appContext?.let { ctx ->
            StaffLoginNotificationManager.notifyStaffLogin(
                context = ctx,
                staffName = session.user.displayName,
                vehicleName = vehicleName,
                loginTimestampMs = nowMs
            )
        }
        val vehicleLabel = vehicleName.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        _snackbarMessage.value = "Staff Login Alert: ${session.user.displayName}$vehicleLabel signed in"
        viewModelScope.launch {
            cloudSync?.recordStaffLoginEvent(
                staffId = session.user.id,
                staffName = session.user.displayName,
                vehicleName = vehicleName,
                loginTimestampMs = nowMs
            )
        }
    }

    fun retryCloudConnect() {
        viewModelScope.launch {
            _cloudActionBusy.value = true
            val res = cloudSync?.connectForSignedInUser()
            _cloudActionBusy.value = false
            if (res?.isFailure == true) {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Cloud connection failed."
            }
        }
    }

    fun joinWorkspace(inviteCode: String) {
        viewModelScope.launch {
            _cloudActionBusy.value = true
            val res = cloudSync?.joinWorkspaceWithInviteCode(inviteCode)
            _cloudActionBusy.value = false
            if (res?.isSuccess == true) {
                _snackbarMessage.value = "Joined C&A GAS Online Sync!"
            } else if (res?.isFailure == true) {
                _warningAlert.value = WarningAlert(
                    "Could Not Join Workspace",
                    res.exceptionOrNull()?.localizedMessage ?: "Invalid or inactive invite code."
                )
            }
        }
    }

    fun createStandaloneWorkspace() {
        viewModelScope.launch {
            _cloudActionBusy.value = true
            val res = cloudSync?.createStandaloneOrCompanyWorkspace()
            _cloudActionBusy.value = false
            if (res?.isSuccess == true) {
                _snackbarMessage.value = "Cloud workspace ready!"
            } else if (res?.isFailure == true) {
                _warningAlert.value = WarningAlert(
                    "Workspace Error",
                    res.exceptionOrNull()?.localizedMessage ?: "Could not create cloud workspace."
                )
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _cloudActionBusy.value = true
            val res = cloudSync?.pushAllLocalDataToCloud()
            _cloudActionBusy.value = false
            if (res?.isSuccess == true) {
                _snackbarMessage.value = "All data synced to cloud."
            } else if (res?.isFailure == true) {
                _snackbarMessage.value = "Sync failed: ${res.exceptionOrNull()?.localizedMessage ?: "Offline"}"
            }
        }
    }

    fun stopCloudSyncBeforeSignOut() {
        _authSession.value = null
        viewModelScope.launch { sessionPreferences?.clearLoggedInUserId() }
        cloudSync?.stopSync()
    }

    override fun onCleared() {
        super.onCleared()
        cloudSync?.stopSync()
    }

    fun login(userId: Long, pin: String, expectedRole: UserRole? = null) {
        if (_isAuthenticating.value) return
        viewModelScope.launch {
            _isAuthenticating.value = true
            _loginError.value = null
            try {
                // Fast parallel Room lookups off the UI thread
                val (localUser, existingDevice) = withContext(Dispatchers.IO) {
                    repository.getUserById(userId) to repository.getRegisteredDeviceById(currentDeviceId())
                }
                if (localUser == null || !localUser.isActive) {
                    _loginError.value = "Selected account was not found or is inactive."
                    return@launch
                }

                val targetRole = expectedRole ?: localUser.role
                if (localUser.role != targetRole) {
                    _loginError.value = "Account '${localUser.displayName}' belongs to ${localUser.role.name}. Select the ${localUser.role.name} tab."
                    return@launch
                }

                // If this device was explicitly revoked by Admin for Staff, block access immediately
                if (targetRole == UserRole.STAFF && existingDevice != null && existingDevice.isRevoked) {
                    _loginError.value = "This device was revoked by Admin. Please contact Admin to re-authorize this device."
                    return@launch
                }

                // Enforce temporary PIN lockout (PIN-only authentication, zero OTP/mobile requirement)
                val linkedMobile = authorizedMobiles.value.firstOrNull {
                    it.role == UserRole.STAFF && (it.staffUserId == localUser.id || it.displayName.equals(localUser.displayName, ignoreCase = true))
                }
                val nowMs = System.currentTimeMillis()
                val localLockoutUntil = staffPinLockoutUntilMs[localUser.id] ?: 0L
                if (localLockoutUntil > nowMs) {
                    val waitSec = ((localLockoutUntil - nowMs) / 1000L).coerceAtLeast(1L)
                    _loginError.value = "Too many failed PIN attempts. Account temporarily locked for ${waitSec}s. Contact Admin."
                    return@launch
                }
                if (linkedMobile != null && linkedMobile.lockedUntilMs > nowMs) {
                    val waitMins = ((linkedMobile.lockedUntilMs - nowMs) / 60_000L).coerceAtLeast(1L)
                    _loginError.value = "Too many failed PIN attempts. Account locked for ${waitMins}m. Contact Admin."
                    return@launch
                }

                // Single salted PBKDF2 verification on Dispatchers.Default (eliminates 2–5s main-thread freeze).
                // If local verification fails while cloudSync is enabled, fall back to bounded cloud check (handles fresh remote PIN change).
                var session = repository.authenticate(userId, pin, targetRole)
                if (session == null && cloudSync != null) {
                    val cloudCheck = kotlinx.coroutines.withTimeoutOrNull(1_800L) {
                        withContext(Dispatchers.IO) {
                            cloudSync.verifyRolePinAndSyncProfile(
                                localUser = localUser,
                                expectedRole = targetRole,
                                pin = pin
                            )
                        }
                    }
                    if (cloudCheck != null && cloudCheck.isSuccess) {
                        session = repository.authenticate(userId, pin, targetRole)
                    } else if (cloudCheck != null && cloudCheck.isFailure) {
                        val nextAttempts = (staffPinFailedAttempts[localUser.id] ?: 0) + 1
                        if (nextAttempts >= MAX_LOGIN_ATTEMPTS) {
                            staffPinLockoutUntilMs[localUser.id] = System.currentTimeMillis() + LOGIN_LOCKOUT_MS
                            staffPinFailedAttempts[localUser.id] = 0
                        } else {
                            staffPinFailedAttempts[localUser.id] = nextAttempts
                        }
                        _loginError.value = cloudCheck.exceptionOrNull()?.localizedMessage ?: "Invalid PIN."
                        viewModelScope.launch(Dispatchers.IO) {
                            linkedMobile?.let { repository.recordMobilePinFailure(it.id) }
                            repository.logSecurityEvent(
                                eventType = "FAILED_PIN_LOGIN",
                                role = targetRole.name,
                                actorName = localUser.displayName,
                                phoneE164 = "",
                                deviceLabel = currentDeviceLabel(),
                                details = "Failed PIN attempt for ${localUser.displayName}.",
                                isAlert = true
                            )
                        }
                        return@launch
                    }
                }

                if (session != null) {
                    staffPinFailedAttempts.remove(localUser.id)
                    staffPinLockoutUntilMs.remove(localUser.id)

                    // Immediately open Dashboard — zero blocking I/O before navigation!
                    _shouldAutoPromptBiometric.value = false
                    _selectedDate.value = InventoryRepository.todayIsoDate()
                    if (session.assignedVehicle != null) {
                        _selectedVehicleId.value = session.assignedVehicle.id
                    }
                    _authSession.value = session
                    _loginError.value = null

                    val verifiedSession = session
                    val persistAutoLogin = autoLoginEnabled.value
                    val deviceId = currentDeviceId()
                    val deviceLabel = currentDeviceLabel()

                    // Non-blocking background post-login persistence, audit log, cloud profile sync & offline alert flush
                    viewModelScope.launch(Dispatchers.IO) {
                        linkedMobile?.let { repository.resetMobilePinFailures(it.id) }
                        if (persistAutoLogin) {
                            sessionPreferences?.saveLoggedInUserId(verifiedSession.user.id, verifiedSession.user.role)
                        } else {
                            sessionPreferences?.clearLoggedInUserId()
                        }
                        sessionPreferences?.armBiometricUnlock(
                            userId = verifiedSession.user.id,
                            role = verifiedSession.user.role,
                            displayName = verifiedSession.user.displayName
                        )
                        repository.registerOrTouchDevice(
                            deviceId = deviceId,
                            deviceLabel = deviceLabel,
                            phoneE164 = "",
                            userId = verifiedSession.user.id,
                            displayName = verifiedSession.user.displayName,
                            role = verifiedSession.user.role
                        )
                        repository.logSecurityEvent(
                            eventType = "PIN_LOGIN_SUCCESS",
                            role = verifiedSession.user.role.name,
                            actorName = verifiedSession.user.displayName,
                            phoneE164 = "",
                            deviceLabel = deviceLabel,
                            details = "Signed in via optimized secure individual PIN.",
                            isAlert = false
                        )
                        if (verifiedSession.user.role == UserRole.STAFF) {
                            emitStaffLoginNotification(verifiedSession)
                        }
                        // Flush any offline-queued notifications on successful login
                        runCatching { repository.bonusEmergencyCoordinator.flushOfflineNotificationQueue() }
                        // Asynchronous background check for remote deactivation without stalling login UI
                        if (cloudSync != null) {
                            val remoteCheck = kotlinx.coroutines.withTimeoutOrNull(2_000L) {
                                cloudSync.verifyRolePinAndSyncProfile(localUser, targetRole, pin)
                            }
                            if (remoteCheck != null && remoteCheck.isFailure) {
                                val latestLocal = repository.getUserById(verifiedSession.user.id)
                                if (latestLocal != null && !latestLocal.isActive) {
                                    withContext(Dispatchers.Main) {
                                        _authSession.value = null
                                        _loginError.value = "Your Staff account was deactivated by Admin."
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val nextAttempts = (staffPinFailedAttempts[localUser.id] ?: 0) + 1
                    val lockedNow = nextAttempts >= MAX_LOGIN_ATTEMPTS
                    if (lockedNow) {
                        staffPinLockoutUntilMs[localUser.id] = System.currentTimeMillis() + LOGIN_LOCKOUT_MS
                        staffPinFailedAttempts[localUser.id] = 0
                    } else {
                        staffPinFailedAttempts[localUser.id] = nextAttempts
                    }
                    val remainingMsg = if (lockedNow) {
                        " Too many failed attempts. Locked temporarily."
                    } else {
                        val left = (MAX_LOGIN_ATTEMPTS - nextAttempts).coerceAtLeast(1)
                        " ($left attempt(s) remaining)."
                    }
                    _loginError.value = "Invalid PIN for ${targetRole.name} '${localUser.displayName}'.${remainingMsg}"

                    val devLabel = currentDeviceLabel()
                    viewModelScope.launch(Dispatchers.IO) {
                        linkedMobile?.let { repository.recordMobilePinFailure(it.id) }
                        repository.logSecurityEvent(
                            eventType = if (lockedNow) "PIN_LOCKOUT" else "FAILED_PIN_LOGIN",
                            role = targetRole.name,
                            actorName = localUser.displayName,
                            phoneE164 = "",
                            deviceLabel = devLabel,
                            details = if (lockedNow) {
                                "Account temporarily locked after $MAX_LOGIN_ATTEMPTS failed PIN attempts for ${localUser.displayName}."
                            } else {
                                "Invalid PIN entered for ${localUser.displayName} ($nextAttempts/$MAX_LOGIN_ATTEMPTS)."
                            },
                            isAlert = true
                        )
                    }
                }
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun dismissStaffLoginBanner() {
        _latestStaffLoginBanner.value = null
    }

    private fun buildOwnerViewSession(): AuthSession = AuthSession(
        user = UserAccountEntity(
            id = OWNER_VIEW_SYNTHETIC_USER_ID,
            username = "owner_view",
            displayName = "Owner (View Only)",
            role = UserRole.OWNER_VIEW,
            pin = "0000",
            isActive = true
        ),
        assignedVehicle = null
    )

    fun setupOwnerViewPassword(
        password: String,
        confirmPassword: String
    ) {
        if (_isAuthenticating.value) return
        if (isStaffRestrictedDevice()) {
            _loginError.value = "Only Admin can create the Owner View password."
            return
        }
        if (!AdminCredentialCrypto.isValidOwnerViewPin(password)) {
            _loginError.value = "Owner View PIN must be 4 digits."
            return
        }
        if (password != confirmPassword) {
            _loginError.value = "Owner View PIN and confirmation do not match."
            return
        }

        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val hash = withContext(Dispatchers.Default) {
                    AdminCredentialCrypto.hashPassword(password)
                }
                sessionPreferences?.saveOwnerViewPasswordHash(hash)
                cloudSync?.saveOwnerViewPasswordHashToCloud(hash)

                val ownerSession = buildOwnerViewSession()
                if (autoLoginEnabled.value) {
                    sessionPreferences?.saveLoggedInUserId(OWNER_VIEW_SYNTHETIC_USER_ID, UserRole.OWNER_VIEW)
                } else {
                    sessionPreferences?.clearLoggedInUserId()
                }
                sessionPreferences?.armBiometricUnlock(
                    userId = OWNER_VIEW_SYNTHETIC_USER_ID,
                    role = UserRole.OWNER_VIEW,
                    displayName = ownerSession.user.displayName
                )
                _shouldAutoPromptBiometric.value = false
                _authSession.value = ownerSession
                _loginError.value = null
                _selectedDate.value = InventoryRepository.todayIsoDate()
                _snackbarMessage.value = "Owner View 4-digit PIN created. Fingerprint & Face Unlock enabled for next open."
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun loginOwnerViewWithPassword(password: String) {
        if (_isAuthenticating.value) return
        val now = System.currentTimeMillis()
        if (ownerLoginLockoutUntilMs > now) {
            val waitSec = ((ownerLoginLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            _loginError.value = "Too many failed attempts. Please wait ${waitSec}s before trying again."
            return
        }
        if (password.isEmpty()) {
            _loginError.value = "Enter the 4-digit Owner View PIN."
            return
        }

        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val existingDevice = repository.getRegisteredDeviceById(currentDeviceId())
                if (existingDevice != null && existingDevice.isRevoked && existingDevice.role == UserRole.OWNER_VIEW) {
                    _loginError.value = "This device session was revoked by Admin. Please contact Admin to re-authorize this device."
                    return@launch
                }
                val savedHash = sessionPreferences?.ownerViewPasswordHashFlow?.first().orEmpty()
                if (savedHash.isBlank()) {
                    _loginError.value = "Owner View PIN has not been created yet."
                    return@launch
                }
                val matches = withContext(Dispatchers.Default) {
                    AdminCredentialCrypto.verifyPassword(password, savedHash)
                }
                if (!matches) {
                    failedOwnerLoginAttempts++
                    repository.logSecurityEvent(
                        eventType = "FAILED_OWNER_LOGIN",
                        role = UserRole.OWNER_VIEW.name,
                        actorName = "Owner View",
                        deviceLabel = currentDeviceLabel(),
                        details = "Failed Owner View PIN attempt ($failedOwnerLoginAttempts/$MAX_LOGIN_ATTEMPTS).",
                        isAlert = true
                    )
                    if (failedOwnerLoginAttempts >= MAX_LOGIN_ATTEMPTS) {
                        ownerLoginLockoutUntilMs = System.currentTimeMillis() + LOGIN_LOCKOUT_MS
                        failedOwnerLoginAttempts = 0
                        _loginError.value = "Too many failed Owner View attempts. Locked for 30 seconds."
                    } else {
                        val remaining = MAX_LOGIN_ATTEMPTS - failedOwnerLoginAttempts
                        _loginError.value = "Incorrect Owner View PIN ($remaining attempt(s) left)."
                    }
                    return@launch
                }

                failedOwnerLoginAttempts = 0
                ownerLoginLockoutUntilMs = 0L
                val ownerSession = buildOwnerViewSession()
                if (autoLoginEnabled.value) {
                    sessionPreferences?.saveLoggedInUserId(OWNER_VIEW_SYNTHETIC_USER_ID, UserRole.OWNER_VIEW)
                } else {
                    sessionPreferences?.clearLoggedInUserId()
                }
                sessionPreferences?.armBiometricUnlock(
                    userId = OWNER_VIEW_SYNTHETIC_USER_ID,
                    role = UserRole.OWNER_VIEW,
                    displayName = ownerSession.user.displayName
                )
                repository.registerOrTouchDevice(
                    deviceId = currentDeviceId(),
                    deviceLabel = currentDeviceLabel(),
                    phoneE164 = "",
                    userId = OWNER_VIEW_SYNTHETIC_USER_ID,
                    displayName = ownerSession.user.displayName,
                    role = UserRole.OWNER_VIEW
                )
                repository.logSecurityEvent(
                    eventType = "OWNER_LOGIN_SUCCESS",
                    role = UserRole.OWNER_VIEW.name,
                    actorName = ownerSession.user.displayName,
                    deviceLabel = currentDeviceLabel(),
                    details = "Executive Owner View session opened (strictly read-only).",
                    isAlert = false
                )
                _shouldAutoPromptBiometric.value = false
                _authSession.value = ownerSession
                _loginError.value = null
                _selectedDate.value = InventoryRepository.todayIsoDate()
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    private fun currentDeviceId(): String {
        val androidId = runCatching {
            appContext?.let {
                Settings.Secure.getString(it.contentResolver, Settings.Secure.ANDROID_ID)
            }
        }.getOrNull()
        val raw = androidId?.takeIf { it.isNotBlank() } ?: "${Build.MANUFACTURER}_${Build.MODEL}"
        return "dev_${raw.replace(Regex("[^a-zA-Z0-9_]"), "_").take(40)}"
    }

    private fun currentDeviceLabel(): String {
        val mfr = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val joined = if (model.startsWith(mfr, ignoreCase = true)) model else "$mfr $model".trim()
        return joined.ifBlank { "Android Device" }.take(80)
    }

    fun resetPhoneOtpState() {
        phoneOtpAuthManager.reset()
        _firstTimeRegState.value = FirstTimeRegUiState()
        _loginError.value = null
    }

    fun startUaePhoneOtp(activity: Activity, rawPhone: String, isResend: Boolean = false) {
        val normalized = UaePhoneValidator.normalizeUaePhone(rawPhone)
        if (normalized == null) {
            val msg = "Enter a valid UAE mobile number (+971 5X XXX XXXX)."
            _loginError.value = msg
            _firstTimeRegState.value = _firstTimeRegState.value.copy(error = msg)
            phoneOtpAuthManager.setError(rawPhone, msg)
            return
        }
        viewModelScope.launch {
            val authorized = repository.findAuthorizedMobileByPhone(normalized)
            if (authorized == null || !authorized.isActive) {
                val msg = "This UAE mobile number is not authorized. Contact Admin to register access."
                _loginError.value = msg
                _firstTimeRegState.value = FirstTimeRegUiState(error = msg)
                phoneOtpAuthManager.setError(normalized, msg)
                repository.logSecurityEvent(
                    eventType = "UNAUTHORIZED_MOBILE_ATTEMPT",
                    role = "UNKNOWN",
                    actorName = "Unregistered Device",
                    phoneE164 = normalized,
                    deviceLabel = currentDeviceLabel(),
                    details = "Blocked first-time registration attempt from unregistered or deactivated UAE mobile $normalized.",
                    isAlert = true
                )
                return@launch
            }
            if (!authorized.firstTimeRegEnabled) {
                val msg = "First-time device registration is disabled for this mobile number. Ask Admin to enable registration."
                _loginError.value = msg
                _firstTimeRegState.value = FirstTimeRegUiState(error = msg)
                phoneOtpAuthManager.setError(normalized, msg)
                repository.logSecurityEvent(
                    eventType = "REGISTRATION_DISABLED_BLOCKED",
                    role = authorized.role.name,
                    actorName = authorized.displayName,
                    phoneE164 = normalized,
                    deviceLabel = currentDeviceLabel(),
                    details = "Blocked OTP request because first-time registration is disabled by Admin.",
                    isAlert = true
                )
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            if (authorized.lockedUntilMs > nowMs) {
                val waitMins = ((authorized.lockedUntilMs - nowMs) / 60_000L).coerceAtLeast(1L)
                val msg = "Account temporarily locked due to failed attempts. Try again in ${waitMins}m."
                _loginError.value = msg
                _firstTimeRegState.value = FirstTimeRegUiState(error = msg)
                phoneOtpAuthManager.setError(normalized, msg)
                return@launch
            }

            _loginError.value = null
            _firstTimeRegState.value = FirstTimeRegUiState(
                step = FirstTimeRegStep.OTP_VERIFY,
                normalizedPhone = normalized,
                matchedMobileId = authorized.id,
                matchedDisplayName = authorized.displayName,
                matchedRole = authorized.role,
                matchedStaffUserId = authorized.staffUserId
            )
            phoneOtpAuthManager.sendOtp(
                activity = activity,
                normalizedPhoneE164 = normalized,
                isResend = isResend,
                onAutoVerified = { verifiedPhone ->
                    onOtpVerifiedForFirstTimeRegistration(verifiedPhone)
                },
                onFailure = { errMsg ->
                    _loginError.value = errMsg
                    _firstTimeRegState.value = _firstTimeRegState.value.copy(error = errMsg)
                    viewModelScope.launch {
                        repository.logSecurityEvent(
                            eventType = "OTP_SEND_FAILED",
                            role = authorized.role.name,
                            actorName = authorized.displayName,
                            phoneE164 = normalized,
                            deviceLabel = currentDeviceLabel(),
                            details = errMsg.take(250),
                            isAlert = true
                        )
                    }
                }
            )
        }
    }

    fun verifyUaePhoneOtp(code: String) {
        phoneOtpAuthManager.verifyOtpCode(
            code = code,
            onVerified = { verifiedPhone ->
                onOtpVerifiedForFirstTimeRegistration(verifiedPhone)
            },
            onFailure = { errMsg ->
                _loginError.value = errMsg
                _firstTimeRegState.value = _firstTimeRegState.value.copy(error = errMsg)
                viewModelScope.launch {
                    repository.logSecurityEvent(
                        eventType = "FAILED_OTP_VERIFY",
                        role = _firstTimeRegState.value.matchedRole?.name ?: "UNKNOWN",
                        actorName = _firstTimeRegState.value.matchedDisplayName.ifBlank { "OTP Verification" },
                        phoneE164 = phoneOtpState.value.normalizedPhone,
                        deviceLabel = currentDeviceLabel(),
                        details = errMsg.take(250),
                        isAlert = true
                    )
                }
            }
        )
    }

    /**
     * Step 2 -> Step 3 of First-Time Device Registration (Owner & Staff):
     * After SMS OTP verification succeeds, match the EXISTING authorized account without creating
     * duplicate accounts or generating/replacing PINs, then require the user's ALREADY ASSIGNED
     * individual PIN to complete registration and unlock their role dashboard.
     */
    fun onOtpVerifiedForFirstTimeRegistration(normalizedPhone: String) {
        viewModelScope.launch {
            val authorized = repository.findAuthorizedMobileByPhone(normalizedPhone)
            if (authorized == null || !authorized.isActive) {
                val msg = "Mobile authorization is missing or revoked. Contact Admin."
                _loginError.value = msg
                _firstTimeRegState.value = FirstTimeRegUiState(error = msg)
                return@launch
            }
            if (!authorized.firstTimeRegEnabled) {
                val msg = "First-time registration is currently disabled for this mobile number."
                _loginError.value = msg
                _firstTimeRegState.value = FirstTimeRegUiState(error = msg)
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            repository.logSecurityEvent(
                eventType = "OTP_VERIFIED_AWAITING_PIN",
                role = authorized.role.name,
                actorName = authorized.displayName,
                phoneE164 = normalizedPhone,
                deviceLabel = currentDeviceLabel(),
                details = "SMS OTP verified; awaiting existing individual PIN verification to register device.",
                isAlert = false
            )
            _firstTimeRegState.value = FirstTimeRegUiState(
                step = FirstTimeRegStep.EXISTING_PIN_VERIFY,
                normalizedPhone = normalizedPhone,
                matchedMobileId = authorized.id,
                matchedDisplayName = authorized.displayName,
                matchedRole = authorized.role,
                matchedStaffUserId = authorized.staffUserId,
                otpVerifiedAtMs = nowMs,
                error = null,
                isBusy = false
            )
            _loginError.value = null
        }
    }

    /**
     * Step 3 of First-Time Device Registration:
     * Verifies the user's ALREADY ASSIGNED individual PIN against the existing account (NEVER creates
     * a new account or replaces/overwrites the PIN), marks the mobile & device as registered, and
     * opens the role dashboard. Subsequent logins on this device require PIN only until revoked.
     */
    fun completeFirstTimeRegistrationWithExistingPin(pinInput: String) {
        val current = _firstTimeRegState.value
        if (current.step != FirstTimeRegStep.EXISTING_PIN_VERIFY || current.isBusy) return
        val cleanPin = pinInput.trim()
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            val msg = "Enter your existing 4-digit individual PIN."
            _firstTimeRegState.value = current.copy(error = msg)
            _loginError.value = msg
            return
        }
        viewModelScope.launch {
            _firstTimeRegState.value = current.copy(isBusy = true, error = null)
            try {
                val authorized = repository.findAuthorizedMobileByPhone(current.normalizedPhone)
                if (authorized == null || !authorized.isActive) {
                    val msg = "Mobile authorization was revoked. Contact Admin."
                    _firstTimeRegState.value = current.copy(isBusy = false, error = msg)
                    _loginError.value = msg
                    return@launch
                }
                val nowMs = System.currentTimeMillis()
                if (authorized.lockedUntilMs > nowMs) {
                    val waitMins = ((authorized.lockedUntilMs - nowMs) / 60_000L).coerceAtLeast(1L)
                    val msg = "Too many failed PIN attempts. Account locked for ${waitMins}m."
                    _firstTimeRegState.value = current.copy(isBusy = false, error = msg)
                    _loginError.value = msg
                    return@launch
                }

                val verifiedSession: AuthSession? = when (authorized.role) {
                    UserRole.OWNER_VIEW -> {
                        val savedHash = sessionPreferences?.ownerViewPasswordHashFlow?.first().orEmpty()
                        val pinMatches = savedHash.isNotBlank() && withContext(Dispatchers.Default) {
                            AdminCredentialCrypto.verifyPassword(cleanPin, savedHash)
                        }
                        if (pinMatches) buildOwnerViewSession() else null
                    }
                    UserRole.ADMIN -> {
                        val adminUser = repository.usersFlow.first().firstOrNull { it.role == UserRole.ADMIN && it.isActive }
                        if (adminUser != null && repository.verifyUserPin(adminUser, cleanPin)) {
                            AuthSession(user = adminUser, assignedVehicle = null)
                        } else {
                            null
                        }
                    }
                    UserRole.STAFF, UserRole.SUPERVISOR -> {
                        val allUsers = repository.usersFlow.first()
                        val targetUser = authorized.staffUserId?.let { id -> allUsers.firstOrNull { it.id == id && it.isActive } }
                            ?: allUsers.firstOrNull { it.role == authorized.role && it.displayName.equals(authorized.displayName, ignoreCase = true) && it.isActive }
                        if (targetUser != null) {
                            repository.authenticate(targetUser.id, cleanPin, authorized.role)
                        } else {
                            null
                        }
                    }
                    UserRole.GUEST -> null
                }

                if (verifiedSession == null) {
                    val (attempts, lockedUntil) = repository.recordMobilePinFailure(authorized.id)
                    repository.logSecurityEvent(
                        eventType = "FAILED_FIRST_TIME_PIN",
                        role = authorized.role.name,
                        actorName = authorized.displayName,
                        phoneE164 = authorized.phoneE164,
                        deviceLabel = currentDeviceLabel(),
                        details = "Incorrect existing individual PIN during first-time registration (attempt $attempts/${InventoryRepository.MAX_PIN_ATTEMPTS}).",
                        isAlert = true
                    )
                    val msg = if (lockedUntil > System.currentTimeMillis()) {
                        "Too many failed PIN attempts. Account locked for 15 minutes."
                    } else {
                        val left = (InventoryRepository.MAX_PIN_ATTEMPTS - attempts).coerceAtLeast(1)
                        "Incorrect existing individual PIN ($left attempt(s) remaining)."
                    }
                    _firstTimeRegState.value = current.copy(isBusy = false, error = msg)
                    _loginError.value = msg
                    return@launch
                }

                val devId = currentDeviceId()
                val devLabel = currentDeviceLabel()
                repository.markMobileRegistered(
                    mobileId = authorized.id,
                    deviceId = devId,
                    otpVerifiedAtMs = current.otpVerifiedAtMs.takeIf { it > 0L } ?: nowMs
                )
                repository.registerOrTouchDevice(
                    deviceId = devId,
                    deviceLabel = devLabel,
                    phoneE164 = authorized.phoneE164,
                    userId = verifiedSession.user.id,
                    displayName = verifiedSession.user.displayName,
                    role = verifiedSession.user.role
                )
                repository.logSecurityEvent(
                    eventType = "FIRST_TIME_DEVICE_REGISTERED",
                    role = verifiedSession.user.role.name,
                    actorName = verifiedSession.user.displayName,
                    phoneE164 = authorized.phoneE164,
                    deviceLabel = devLabel,
                    details = "First-time device registration completed (UAE Mobile + SMS OTP + Existing Individual PIN). Next logins require PIN only.",
                    isAlert = false
                )
                if (autoLoginEnabled.value) {
                    sessionPreferences?.saveLoggedInUserId(verifiedSession.user.id, verifiedSession.user.role)
                }
                sessionPreferences?.armBiometricUnlock(
                    userId = verifiedSession.user.id,
                    role = verifiedSession.user.role,
                    displayName = verifiedSession.user.displayName
                )
                _authSession.value = verifiedSession
                _loginError.value = null
                _selectedDate.value = InventoryRepository.todayIsoDate()
                if (verifiedSession.assignedVehicle != null) {
                    _selectedVehicleId.value = verifiedSession.assignedVehicle.id
                }
                if (verifiedSession.user.role == UserRole.STAFF) {
                    emitStaffLoginNotification(verifiedSession)
                }
                _firstTimeRegState.value = FirstTimeRegUiState(step = FirstTimeRegStep.COMPLETED)
                phoneOtpAuthManager.reset()
                _snackbarMessage.value = "Device registered for ${verifiedSession.user.displayName}. Future logins on this device require PIN only."
            } finally {
                if (_firstTimeRegState.value.step != FirstTimeRegStep.COMPLETED) {
                    _firstTimeRegState.value = _firstTimeRegState.value.copy(isBusy = false)
                }
            }
        }
    }

    fun updateOwnerViewPasswordFromSettings(
        currentAdminPassword: String,
        newOwnerPassword: String,
        confirmOwnerPassword: String
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can create or change the Owner View password.")
            return
        }
        if (!AdminCredentialCrypto.isValidOwnerViewPin(newOwnerPassword)) {
            _warningAlert.value = WarningAlert("Invalid PIN", "Owner View PIN must be 4 digits.")
            return
        }
        if (newOwnerPassword != confirmOwnerPassword) {
            _warningAlert.value = WarningAlert("PIN Mismatch", "Owner View PIN and confirmation do not match.")
            return
        }

        viewModelScope.launch {
            val adminCreds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
            val adminPasswordValid = !adminCreds.isConfigured || withContext(Dispatchers.Default) {
                AdminCredentialCrypto.verifyPassword(currentAdminPassword, adminCreds.passwordHash)
            }
            if (!adminPasswordValid) {
                _warningAlert.value = WarningAlert("Incorrect Password", "Current Admin password does not match.")
                return@launch
            }
            val hash = withContext(Dispatchers.Default) {
                AdminCredentialCrypto.hashPassword(newOwnerPassword)
            }
            sessionPreferences?.saveOwnerViewPasswordHash(hash)
            cloudSync?.saveOwnerViewPasswordHashToCloud(hash)
            _snackbarMessage.value = "Owner View (Read-Only) 4-digit PIN saved."
        }
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    private fun isStaffRestrictedDevice(): Boolean {
        val conn = workspaceConnectionState.value
        return conn is WorkspaceConnectionState.Connected &&
            !conn.isOwnerOrAdmin &&
            cloudLoginMetadata.value.linkedStaffRole != UserRole.ADMIN
    }

    fun setupInitialAdminCredentials(
        username: String,
        password: String,
        confirmPassword: String,
        recoveryEmail: String
    ) {
        if (_isAuthenticating.value) return
        if (isStaffRestrictedDevice()) {
            _loginError.value = "Admin setup is restricted to the Admin Google account."
            return
        }
        val cleanUser = username.trim()
        val cleanEmail = recoveryEmail.trim().lowercase()
        when {
            !AdminCredentialCrypto.isValidUsername(cleanUser) -> {
                _loginError.value = "Username must be 3–40 characters (letters, numbers, ., _, -)."
                return
            }
            !AdminCredentialCrypto.isValidPassword(password) -> {
                _loginError.value = "Password must be 6–64 characters."
                return
            }
            password != confirmPassword -> {
                _loginError.value = "Passwords do not match."
                return
            }
            !AdminCredentialCrypto.isValidEmail(cleanEmail) -> {
                _loginError.value = "Enter a valid Recovery Gmail address."
                return
            }
        }

        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val adminUser = repository.usersFlow.first().firstOrNull { it.role == UserRole.ADMIN && it.isActive }
                if (adminUser == null) {
                    _loginError.value = "Admin account was not found."
                    return@launch
                }
                val hash = withContext(Dispatchers.Default) {
                    AdminCredentialCrypto.hashPassword(password)
                }
                sessionPreferences?.saveAdminCredentials(
                    username = cleanUser,
                    passwordHash = hash,
                    recoveryEmail = cleanEmail
                )
                cloudSync?.saveAdminCredentialsToCloud(
                    adminLoginUsername = cleanUser,
                    adminPasswordHash = hash,
                    adminRecoveryEmail = cleanEmail
                )
                val session = repository.getSessionForUserId(adminUser.id)
                if (session != null) {
                    if (autoLoginEnabled.value) {
                        sessionPreferences?.saveLoggedInUserId(session.user.id, UserRole.ADMIN)
                    } else {
                        sessionPreferences?.clearLoggedInUserId()
                    }
                    sessionPreferences?.armBiometricUnlock(
                        userId = session.user.id,
                        role = UserRole.ADMIN,
                        displayName = session.user.displayName
                    )
                    _shouldAutoPromptBiometric.value = false
                    _authSession.value = session
                    _loginError.value = null
                    _selectedDate.value = InventoryRepository.todayIsoDate()
                    _snackbarMessage.value = "Admin credentials saved. Fingerprint & Face Unlock enabled for next open."
                }
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun loginAdminWithPassword(username: String, password: String) {
        if (_isAuthenticating.value) return
        if (isStaffRestrictedDevice()) {
            _loginError.value = "Admin login is restricted to the authorized Admin Google account."
            return
        }
        val now = System.currentTimeMillis()
        if (now < adminLoginLockoutUntilMs) {
            val remainingSec = ((adminLoginLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            _loginError.value = "Too many failed attempts. Wait ${remainingSec}s or use Forgot Password via Gmail."
            return
        }

        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            _loginError.value = "Enter both Admin username and password."
            return
        }

        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
                if (!creds.isConfigured) {
                    _loginError.value = "Set up your Admin username and password first."
                    return@launch
                }

                val usernameMatches = creds.username.equals(cleanUser, ignoreCase = true)
                val passwordMatches = withContext(Dispatchers.Default) {
                    AdminCredentialCrypto.verifyPassword(password, creds.passwordHash)
                }
                if (!usernameMatches || !passwordMatches) {
                    failedAdminLoginAttempts += 1
                    if (failedAdminLoginAttempts >= 5) {
                        adminLoginLockoutUntilMs = System.currentTimeMillis() + 30_000L
                        failedAdminLoginAttempts = 0
                        _loginError.value = "5 failed attempts. Locked for 30s — use Forgot Password or Forgot Username via Gmail."
                    } else {
                        _loginError.value = "Invalid Admin username or password."
                    }
                    return@launch
                }

                val adminUser = repository.usersFlow.first().firstOrNull { it.role == UserRole.ADMIN && it.isActive }
                if (adminUser == null) {
                    _loginError.value = "Admin account is unavailable."
                    return@launch
                }

                failedAdminLoginAttempts = 0
                adminLoginLockoutUntilMs = 0L

                val session = repository.getSessionForUserId(adminUser.id)
                if (session != null) {
                    if (autoLoginEnabled.value) {
                        sessionPreferences?.saveLoggedInUserId(session.user.id, UserRole.ADMIN)
                    } else {
                        sessionPreferences?.clearLoggedInUserId()
                    }
                    sessionPreferences?.armBiometricUnlock(
                        userId = session.user.id,
                        role = UserRole.ADMIN,
                        displayName = session.user.displayName
                    )
                    _shouldAutoPromptBiometric.value = false
                    _authSession.value = session
                    _loginError.value = null
                    _selectedDate.value = InventoryRepository.todayIsoDate()
                }
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun openAdminRecovery(purpose: RecoveryPurpose, defaultGoogleEmail: String = "") {
        val creds = adminCredentialsState.value
        val suggestedEmail = creds.recoveryEmail
            .ifBlank { defaultGoogleEmail }
            .ifBlank { CloudSyncRepository.ADMIN_EMAIL }
        _adminRecoveryState.value = AdminRecoveryUiState(
            activePurpose = purpose,
            step = RecoveryStep.REQUEST_CODE,
            targetEmail = suggestedEmail,
            maskedEmail = AdminCredentialCrypto.maskEmail(suggestedEmail)
        )
    }

    fun dismissAdminRecovery() {
        activeRecoveryChallenge = null
        pendingGmailConsentAction = null
        _adminRecoveryState.value = AdminRecoveryUiState()
    }

    fun clearAdminRecoveryError() {
        _adminRecoveryState.value = _adminRecoveryState.value.copy(errorMessage = null)
    }

    fun sendAdminRecoveryCode(
        emailInput: String,
        accessTokenOverride: String? = null
    ) {
        val current = _adminRecoveryState.value
        val purpose = current.activePurpose ?: return
        if (current.isSending) return
        if (isStaffRestrictedDevice()) {
            _adminRecoveryState.value = current.copy(
                errorMessage = "Admin recovery is restricted to the Admin Google account."
            )
            return
        }

        val cleanEmail = emailInput.trim().lowercase()
        if (!AdminCredentialCrypto.isValidEmail(cleanEmail)) {
            _adminRecoveryState.value = current.copy(errorMessage = "Enter a valid Gmail address.")
            return
        }

        val now = System.currentTimeMillis()
        if (accessTokenOverride == null && current.resendAvailableAtMs > now) {
            val waitSec = ((current.resendAvailableAtMs - now) / 1000L).coerceAtLeast(1L)
            _adminRecoveryState.value = current.copy(
                errorMessage = "Please wait ${waitSec}s before requesting another Gmail code."
            )
            return
        }

        val mgr = gmailVerificationManager
        if (mgr == null) {
            _adminRecoveryState.value = current.copy(errorMessage = "Gmail verification service is unavailable.")
            return
        }

        viewModelScope.launch {
            val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
            val registeredEmail = creds.recoveryEmail.trim().lowercase()
                .ifBlank { CloudSyncRepository.ADMIN_EMAIL.lowercase() }
            if (cleanEmail != registeredEmail && !cleanEmail.equals(CloudSyncRepository.ADMIN_EMAIL, ignoreCase = true)) {
                _adminRecoveryState.value = current.copy(
                    errorMessage = "Gmail address does not match the registered Admin recovery Gmail (${AdminCredentialCrypto.maskEmail(registeredEmail)})."
                )
                return@launch
            }

            _adminRecoveryState.value = current.copy(
                targetEmail = cleanEmail,
                maskedEmail = AdminCredentialCrypto.maskEmail(cleanEmail),
                isSending = true,
                errorMessage = null
            )

            try {
                val token = accessTokenOverride ?: when (val authRes = mgr.authorizeGmailSend(allowConsentPrompt = true)) {
                    is GmailAuthResult.Authorized -> authRes.accessToken
                    is GmailAuthResult.NeedsConsent -> {
                        pendingGmailConsentAction = PendingGmailConsentAction(purpose, cleanEmail)
                        _gmailConsentRequest.value = authRes.pendingIntent
                        _adminRecoveryState.value = _adminRecoveryState.value.copy(
                            isSending = false,
                            statusMessage = "Waiting for Gmail permission to send verification code..."
                        )
                        return@launch
                    }
                    is GmailAuthResult.Error -> {
                        _adminRecoveryState.value = _adminRecoveryState.value.copy(
                            isSending = false,
                            errorMessage = authRes.message
                        )
                        return@launch
                    }
                }

                val code = AdminCredentialCrypto.generateSixDigitCode()
                val salt = AdminCredentialCrypto.generateRandomSalt()
                val codeHash = AdminCredentialCrypto.hashVerificationCode(
                    code = code,
                    salt = salt,
                    purpose = purpose.name,
                    email = cleanEmail
                )
                val sendRes = mgr.sendVerificationCodeEmail(
                    recipientEmail = cleanEmail,
                    verificationCode = code,
                    purpose = purpose,
                    accessTokenOverride = token
                )
                sendRes.onSuccess { receipt ->
                    val sentNow = receipt.sentAtMs
                    val expiresAt = sentNow + OTP_EXPIRY_MS
                    activeRecoveryChallenge = ActiveRecoveryChallenge(
                        purpose = purpose,
                        email = cleanEmail,
                        codeSalt = salt,
                        codeHash = codeHash,
                        expiresAtMs = expiresAt,
                        attemptsUsed = 0
                    )
                    _adminRecoveryState.value = _adminRecoveryState.value.copy(
                        step = RecoveryStep.VERIFY_CODE,
                        targetEmail = cleanEmail,
                        maskedEmail = AdminCredentialCrypto.maskEmail(cleanEmail),
                        isSending = false,
                        errorMessage = null,
                        statusMessage = "6-digit verification code sent to ${AdminCredentialCrypto.maskEmail(cleanEmail)}",
                        codeExpiresAtMs = expiresAt,
                        resendAvailableAtMs = sentNow + OTP_RESEND_COOLDOWN_MS
                    )
                }.onFailure { err ->
                    _adminRecoveryState.value = _adminRecoveryState.value.copy(
                        isSending = false,
                        errorMessage = err.localizedMessage ?: "Failed to send verification code via Gmail."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (_adminRecoveryState.value.isSending) {
                    _adminRecoveryState.value = _adminRecoveryState.value.copy(isSending = false)
                }
            }
        }
    }

    fun handleGmailConsentResult(resultCode: Int, data: Intent?) {
        _gmailConsentRequest.value = null
        val pending = pendingGmailConsentAction
        pendingGmailConsentAction = null

        val mgr = gmailVerificationManager ?: return
        if (resultCode != Activity.RESULT_OK) {
            _adminRecoveryState.value = _adminRecoveryState.value.copy(
                isSending = false,
                errorMessage = "Gmail send permission was cancelled."
            )
            return
        }
        val token = mgr.extractTokenFromConsentResult(data)
        if (token.isNullOrBlank()) {
            _adminRecoveryState.value = _adminRecoveryState.value.copy(
                isSending = false,
                errorMessage = "Gmail authorization did not return an access token."
            )
            return
        }
        if (pending != null) {
            sendAdminRecoveryCode(emailInput = pending.email, accessTokenOverride = token)
        }
    }

    fun dismissGmailConsentRequest() {
        _gmailConsentRequest.value = null
        pendingGmailConsentAction = null
    }

    fun verifyCodeAndResetAdminPassword(
        codeInput: String,
        newPassword: String,
        confirmPassword: String
    ) {
        val current = _adminRecoveryState.value
        if (current.activePurpose != RecoveryPurpose.FORGOT_PASSWORD || current.isVerifying) return

        val challenge = activeRecoveryChallenge
        if (challenge == null || challenge.purpose != RecoveryPurpose.FORGOT_PASSWORD) {
            _adminRecoveryState.value = current.copy(errorMessage = "Request a Gmail verification code first.")
            return
        }
        if (System.currentTimeMillis() > challenge.expiresAtMs) {
            activeRecoveryChallenge = null
            _adminRecoveryState.value = current.copy(
                errorMessage = "Verification code expired. Tap Resend Gmail Code."
            )
            return
        }
        if (!AdminCredentialCrypto.isValidPassword(newPassword)) {
            _adminRecoveryState.value = current.copy(errorMessage = "New password must be 6–64 characters.")
            return
        }
        if (newPassword != confirmPassword) {
            _adminRecoveryState.value = current.copy(errorMessage = "New passwords do not match.")
            return
        }

        val matches = AdminCredentialCrypto.verifyVerificationCode(
            inputCode = codeInput,
            expectedHash = challenge.codeHash,
            salt = challenge.codeSalt,
            purpose = challenge.purpose.name,
            email = challenge.email
        )
        if (!matches) {
            val attempts = challenge.attemptsUsed + 1
            if (attempts >= OTP_MAX_ATTEMPTS) {
                activeRecoveryChallenge = null
                _adminRecoveryState.value = current.copy(
                    errorMessage = "Too many wrong codes. Please request a new Gmail verification code."
                )
            } else {
                activeRecoveryChallenge = challenge.copy(attemptsUsed = attempts)
                _adminRecoveryState.value = current.copy(
                    errorMessage = "Invalid verification code (${OTP_MAX_ATTEMPTS - attempts} attempts left)."
                )
            }
            return
        }

        viewModelScope.launch {
            _adminRecoveryState.value = current.copy(isVerifying = true, errorMessage = null)
            try {
                val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
                val newHash = withContext(Dispatchers.Default) {
                    AdminCredentialCrypto.hashPassword(newPassword)
                }
                val finalUsername = creds.username.ifBlank { "admin_ragavan" }
                val finalEmail = creds.recoveryEmail.ifBlank { challenge.email }
                sessionPreferences?.saveAdminCredentials(
                    username = finalUsername,
                    passwordHash = newHash,
                    recoveryEmail = finalEmail
                )
                cloudSync?.saveAdminCredentialsToCloud(
                    adminLoginUsername = finalUsername,
                    adminPasswordHash = newHash,
                    adminRecoveryEmail = finalEmail
                )
                activeRecoveryChallenge = null
                failedAdminLoginAttempts = 0
                adminLoginLockoutUntilMs = 0L
                _adminRecoveryState.value = AdminRecoveryUiState()
                _snackbarMessage.value = "Admin password reset successfully! Sign in with your new password."
            } finally {
                if (_adminRecoveryState.value.isVerifying) {
                    _adminRecoveryState.value = _adminRecoveryState.value.copy(isVerifying = false)
                }
            }
        }
    }

    fun verifyCodeAndRecoverAdminUsername(codeInput: String) {
        val current = _adminRecoveryState.value
        if (current.activePurpose != RecoveryPurpose.FORGOT_USERNAME || current.isVerifying) return

        val challenge = activeRecoveryChallenge
        if (challenge == null || challenge.purpose != RecoveryPurpose.FORGOT_USERNAME) {
            _adminRecoveryState.value = current.copy(errorMessage = "Request a Gmail verification code first.")
            return
        }
        if (System.currentTimeMillis() > challenge.expiresAtMs) {
            activeRecoveryChallenge = null
            _adminRecoveryState.value = current.copy(
                errorMessage = "Verification code expired. Tap Resend Gmail Code."
            )
            return
        }

        val matches = AdminCredentialCrypto.verifyVerificationCode(
            inputCode = codeInput,
            expectedHash = challenge.codeHash,
            salt = challenge.codeSalt,
            purpose = challenge.purpose.name,
            email = challenge.email
        )
        if (!matches) {
            val attempts = challenge.attemptsUsed + 1
            if (attempts >= OTP_MAX_ATTEMPTS) {
                activeRecoveryChallenge = null
                _adminRecoveryState.value = current.copy(
                    errorMessage = "Too many wrong codes. Please request a new Gmail verification code."
                )
            } else {
                activeRecoveryChallenge = challenge.copy(attemptsUsed = attempts)
                _adminRecoveryState.value = current.copy(
                    errorMessage = "Invalid verification code (${OTP_MAX_ATTEMPTS - attempts} attempts left)."
                )
            }
            return
        }

        viewModelScope.launch {
            _adminRecoveryState.value = current.copy(isVerifying = true, errorMessage = null)
            try {
                val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
                val recoveredUsername = creds.username.ifBlank { "admin_ragavan" }
                activeRecoveryChallenge = null
                _adminRecoveryState.value = current.copy(
                    step = RecoveryStep.USERNAME_REVEALED,
                    isVerifying = false,
                    errorMessage = null,
                    revealedUsername = recoveredUsername,
                    statusMessage = "Gmail verified! Your Admin username is shown below."
                )
            } finally {
                if (_adminRecoveryState.value.isVerifying) {
                    _adminRecoveryState.value = _adminRecoveryState.value.copy(isVerifying = false)
                }
            }
        }
    }

    fun updateAdminUsernameAfterRecovery(newUsername: String) {
        val current = _adminRecoveryState.value
        if (current.step != RecoveryStep.USERNAME_REVEALED) return
        val cleanUser = newUsername.trim()
        if (!AdminCredentialCrypto.isValidUsername(cleanUser)) {
            _adminRecoveryState.value = current.copy(
                errorMessage = "Username must be 3–40 characters (letters, numbers, ., _, -)."
            )
            return
        }
        viewModelScope.launch {
            val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
            sessionPreferences?.updateAdminUsername(cleanUser)
            if (creds.passwordHash.isNotBlank()) {
                cloudSync?.saveAdminCredentialsToCloud(
                    adminLoginUsername = cleanUser,
                    adminPasswordHash = creds.passwordHash,
                    adminRecoveryEmail = creds.recoveryEmail.ifBlank { current.targetEmail }
                )
            }
            _adminRecoveryState.value = current.copy(
                revealedUsername = cleanUser,
                errorMessage = null,
                statusMessage = "Admin username updated to $cleanUser."
            )
            _snackbarMessage.value = "Admin username updated to $cleanUser."
        }
    }

    fun updateAdminCredentialsFromSettings(
        currentPassword: String,
        newUsername: String,
        newPassword: String,
        newRecoveryEmail: String
    ) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can update Admin login credentials.")
            return
        }
        val cleanUser = newUsername.trim()
        val cleanEmail = newRecoveryEmail.trim().lowercase()
        when {
            !AdminCredentialCrypto.isValidUsername(cleanUser) -> {
                _warningAlert.value = WarningAlert("Invalid Username", "Username must be 3–40 characters (letters, numbers, ., _, -).")
                return
            }
            !AdminCredentialCrypto.isValidEmail(cleanEmail) -> {
                _warningAlert.value = WarningAlert("Invalid Gmail", "Enter a valid Recovery Gmail address.")
                return
            }
            newPassword.isNotEmpty() && !AdminCredentialCrypto.isValidPassword(newPassword) -> {
                _warningAlert.value = WarningAlert("Invalid Password", "New password must be 6–64 characters.")
                return
            }
        }

        viewModelScope.launch {
            val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
            val currentPasswordOk = !creds.isConfigured || withContext(Dispatchers.Default) {
                AdminCredentialCrypto.verifyPassword(currentPassword, creds.passwordHash)
            }
            if (!currentPasswordOk) {
                _warningAlert.value = WarningAlert("Wrong Current Password", "Enter your current Admin password to confirm changes.")
                return@launch
            }
            val finalHash = if (newPassword.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    AdminCredentialCrypto.hashPassword(newPassword)
                }
            } else if (creds.passwordHash.isNotBlank()) {
                creds.passwordHash
            } else {
                _warningAlert.value = WarningAlert("Password Required", "Enter a new Admin password (min 6 characters).")
                return@launch
            }
            sessionPreferences?.saveAdminCredentials(
                username = cleanUser,
                passwordHash = finalHash,
                recoveryEmail = cleanEmail
            )
            cloudSync?.saveAdminCredentialsToCloud(
                adminLoginUsername = cleanUser,
                adminPasswordHash = finalHash,
                adminRecoveryEmail = cleanEmail
            )
            _snackbarMessage.value = "Admin username, password & recovery Gmail updated."
        }
    }

    // =========================================================================
    // ADMIN PIN SETUP, CHANGE, RECOVERY & CENTRALIZED RBAC PERMISSIONS
    // =========================================================================

    fun setupAdminPin(
        newPin: String,
        confirmPin: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            viewModelScope.launch {
                repository.enforceRoleAccess(
                    actor = session?.user,
                    module = com.example.security.AppModule.ADMIN_PIN_MANAGEMENT,
                    action = com.example.security.AppAction.CONFIGURE,
                    reference = "setup_admin_pin"
                )
            }
            val msg = "Access Denied: Only Admin can configure the Admin PIN."
            _warningAlert.value = WarningAlert("Admin Only", msg)
            onResult(false, msg)
            return
        }
        val cleanNew = newPin.trim()
        val cleanConfirm = confirmPin.trim()
        if (!AdminCredentialCrypto.isValidAdminPin(cleanNew)) {
            onResult(false, "Admin PIN must be 4 to 8 numeric digits.")
            return
        }
        if (cleanNew != cleanConfirm) {
            onResult(false, "Admin PIN and Confirm PIN do not match.")
            return
        }
        viewModelScope.launch {
            val currentPinState = sessionPreferences?.adminPinStateFlow?.first() ?: adminPinState.value
            if (currentPinState.isConfigured) {
                val msg = "Admin PIN is already configured. Use Change Admin PIN instead."
                onResult(false, msg)
                return@launch
            }
            val saltedHash = withContext(Dispatchers.Default) {
                AdminCredentialCrypto.hashPassword(cleanNew)
            }
            val nowMs = System.currentTimeMillis()
            sessionPreferences?.saveAdminPinHash(saltedHash, nowMs)
            cloudSync?.saveAdminPinHashToCloud(saltedHash, nowMs)
            repository.logSecurityEvent(
                eventType = "ADMIN_PIN_CONFIGURED",
                role = session.user.role.name,
                actorName = "${session.user.displayName} (ID:${session.user.id})",
                deviceLabel = currentDeviceLabel(),
                details = "Admin configured secure salted Admin PIN for the first time.",
                isAlert = false
            )
            _snackbarMessage.value = "Admin PIN set up securely."
            onResult(true, "Admin PIN has been configured securely.")
        }
    }

    fun changeAdminPin(
        currentPin: String,
        newPin: String,
        confirmPin: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            viewModelScope.launch {
                repository.enforceRoleAccess(
                    actor = session?.user,
                    module = com.example.security.AppModule.ADMIN_PIN_MANAGEMENT,
                    action = com.example.security.AppAction.CONFIGURE,
                    reference = "change_admin_pin"
                )
            }
            val msg = "Access Denied: Only Admin can change the Admin PIN."
            _warningAlert.value = WarningAlert("Admin Only", msg)
            onResult(false, msg)
            return
        }
        val cleanCurrent = currentPin.trim()
        val cleanNew = newPin.trim()
        val cleanConfirm = confirmPin.trim()
        if (!AdminCredentialCrypto.isValidAdminPin(cleanNew)) {
            onResult(false, "New Admin PIN must be 4 to 8 numeric digits.")
            return
        }
        if (cleanNew != cleanConfirm) {
            onResult(false, "New Admin PIN and Confirm PIN do not match.")
            return
        }
        viewModelScope.launch {
            val state = sessionPreferences?.adminPinStateFlow?.first() ?: adminPinState.value
            val check = repository.verifyConfiguredAdminPin(
                inputPin = cleanCurrent,
                configuredPinHash = state.pinHash,
                failedAttempts = state.failedAttempts,
                lockoutUntilMs = state.lockoutUntilMs,
                actionLabel = "Change Admin PIN",
                requestedByActor = session.user
            )
            when (check) {
                is InventoryRepository.AdminPinCheckResult.NotConfigured -> {
                    onResult(false, "Admin PIN is not configured yet. Use Set Admin PIN first.")
                    return@launch
                }
                is InventoryRepository.AdminPinCheckResult.LockedOut -> {
                    onResult(false, "Too many failed PIN attempts. Try again in ${check.remainingSeconds} seconds or use Recovery.")
                    return@launch
                }
                is InventoryRepository.AdminPinCheckResult.InvalidPin -> {
                    val (attempts, lockUntil) = sessionPreferences?.recordAdminPinFailedAttempt()
                        ?: (check.attemptsUsed to 0L)
                    val remaining = (check.maxAttempts - attempts).coerceAtLeast(0)
                    val msg = if (lockUntil > System.currentTimeMillis()) {
                        "Current Admin PIN incorrect. Temporarily locked for 5 minutes."
                    } else {
                        "Current Admin PIN is incorrect ($remaining attempts left)."
                    }
                    onResult(false, msg)
                    return@launch
                }
                is InventoryRepository.AdminPinCheckResult.Verified -> {
                    val saltedHash = withContext(Dispatchers.Default) {
                        AdminCredentialCrypto.hashPassword(cleanNew)
                    }
                    val nowMs = System.currentTimeMillis()
                    sessionPreferences?.saveAdminPinHash(saltedHash, nowMs)
                    cloudSync?.saveAdminPinHashToCloud(saltedHash, nowMs)
                    repository.logSecurityEvent(
                        eventType = "ADMIN_PIN_CHANGED",
                        role = session.user.role.name,
                        actorName = "${session.user.displayName} (ID:${session.user.id})",
                        deviceLabel = currentDeviceLabel(),
                        details = "Admin updated the secure Admin PIN.",
                        isAlert = false
                    )
                    _snackbarMessage.value = "Admin PIN changed successfully."
                    onResult(true, "Admin PIN updated securely.")
                }
            }
        }
    }

    fun recoverAdminPinWithAccountVerification(
        verificationInput: String,
        newPin: String,
        confirmPin: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            viewModelScope.launch {
                repository.enforceRoleAccess(
                    actor = session?.user,
                    module = com.example.security.AppModule.ADMIN_PIN_MANAGEMENT,
                    action = com.example.security.AppAction.CONFIGURE,
                    reference = "recover_admin_pin"
                )
            }
            val msg = "Access Denied: Only Admin can recover the Admin PIN."
            _warningAlert.value = WarningAlert("Admin Only", msg)
            onResult(false, msg)
            return
        }
        val cleanVerify = verificationInput.trim()
        val cleanNew = newPin.trim()
        val cleanConfirm = confirmPin.trim()
        if (cleanVerify.isEmpty()) {
            onResult(false, "Enter your Admin account password or Recovery Gmail to verify ownership.")
            return
        }
        if (!AdminCredentialCrypto.isValidAdminPin(cleanNew)) {
            onResult(false, "New Admin PIN must be 4 to 8 numeric digits.")
            return
        }
        if (cleanNew != cleanConfirm) {
            onResult(false, "New Admin PIN and Confirm PIN do not match.")
            return
        }
        viewModelScope.launch {
            val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
            val expectedEmail = creds.recoveryEmail.ifBlank { CloudSyncRepository.ADMIN_EMAIL }.trim().lowercase()
            val passwordMatches = creds.passwordHash.isNotBlank() && withContext(Dispatchers.Default) {
                AdminCredentialCrypto.verifyPassword(cleanVerify, creds.passwordHash)
            }
            val emailMatches = cleanVerify.lowercase() == expectedEmail
            val loginPinMatches = withContext(Dispatchers.Default) {
                repository.verifyUserPin(session.user, cleanVerify)
            }
            if (!passwordMatches && !emailMatches && !loginPinMatches) {
                repository.logSecurityEvent(
                    eventType = "ADMIN_PIN_RECOVERY_FAILED",
                    role = session.user.role.name,
                    actorName = "${session.user.displayName} (ID:${session.user.id})",
                    deviceLabel = currentDeviceLabel(),
                    details = "Admin PIN recovery verification failed.",
                    isAlert = true
                )
                onResult(false, "Account verification failed. Enter your Recovery Gmail or Admin password.")
                return@launch
            }
            val saltedHash = withContext(Dispatchers.Default) {
                AdminCredentialCrypto.hashPassword(cleanNew)
            }
            val nowMs = System.currentTimeMillis()
            sessionPreferences?.saveAdminPinHash(saltedHash, nowMs)
            cloudSync?.saveAdminPinHashToCloud(saltedHash, nowMs)
            repository.logSecurityEvent(
                eventType = "ADMIN_PIN_RECOVERED",
                role = session.user.role.name,
                actorName = "${session.user.displayName} (ID:${session.user.id})",
                deviceLabel = currentDeviceLabel(),
                details = "Admin PIN reset securely via authorized account recovery.",
                isAlert = true
            )
            _snackbarMessage.value = "Admin PIN recovered and updated securely."
            onResult(true, "Admin PIN recovered successfully.")
        }
    }

    fun verifyRestrictedAdminPin(
        inputPin: String,
        actionLabel: String,
        onResult: (InventoryRepository.AdminPinCheckResult, String) -> Unit
    ) {
        val session = _authSession.value
        if (session == null || session.user.role != UserRole.ADMIN) {
            viewModelScope.launch {
                repository.enforceRoleAccess(
                    actor = session?.user,
                    module = com.example.security.AppModule.ADMIN_APPROVALS,
                    action = com.example.security.AppAction.APPROVE,
                    reference = actionLabel
                )
            }
            onResult(
                InventoryRepository.AdminPinCheckResult.InvalidPin(1, 5),
                "Access Denied: Only Admin can execute '$actionLabel'."
            )
            return
        }
        viewModelScope.launch {
            val state = sessionPreferences?.adminPinStateFlow?.first() ?: adminPinState.value
            val result = repository.verifyConfiguredAdminPin(
                inputPin = inputPin,
                configuredPinHash = state.pinHash,
                failedAttempts = state.failedAttempts,
                lockoutUntilMs = state.lockoutUntilMs,
                actionLabel = actionLabel,
                requestedByActor = session.user
            )
            when (result) {
                is InventoryRepository.AdminPinCheckResult.Verified -> {
                    sessionPreferences?.resetAdminPinFailures()
                    onResult(result, "Admin PIN verified.")
                }
                is InventoryRepository.AdminPinCheckResult.NotConfigured -> {
                    onResult(result, "Admin PIN is not configured yet. Please set up your Admin PIN in Admin Settings.")
                }
                is InventoryRepository.AdminPinCheckResult.LockedOut -> {
                    onResult(result, "Admin PIN temporarily locked. Try again in ${result.remainingSeconds} seconds.")
                }
                is InventoryRepository.AdminPinCheckResult.InvalidPin -> {
                    val (attempts, lockUntil) = sessionPreferences?.recordAdminPinFailedAttempt()
                        ?: (result.attemptsUsed to 0L)
                    val remaining = (result.maxAttempts - attempts).coerceAtLeast(0)
                    val msg = if (lockUntil > System.currentTimeMillis()) {
                        "Too many incorrect attempts. Admin PIN locked for 5 minutes."
                    } else {
                        "Invalid Admin PIN ($remaining attempts remaining)."
                    }
                    onResult(result, msg)
                }
            }
        }
    }

    fun updateStaffFeaturePermissions(
        targetStaffUserId: Long,
        allowedFeatures: Set<StaffFeaturePermission>,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val session = _authSession.value
        if (session == null) {
            onResult(false, "Please sign in first.")
            return
        }
        viewModelScope.launch {
            when (val res = repository.updateStaffFeaturePermissions(session.user, targetStaffUserId, allowedFeatures)) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    onResult(true, res.message)
                }
                is OperationResult.ValidationError -> {
                    _warningAlert.value = WarningAlert("Access Control", res.message)
                    onResult(false, res.message)
                }
                is OperationResult.InsufficientStock -> {
                    _warningAlert.value = WarningAlert("Access Control", res.message)
                    onResult(false, res.message)
                }
            }
        }
    }

    fun enforceDirectRouteGuard(routeName: String) {
        val session = _authSession.value
        viewModelScope.launch {
            val decision = repository.enforceRouteAccess(session?.user, routeName)
            if (decision is com.example.security.AccessDecision.Denied) {
                _warningAlert.value = WarningAlert("Access Denied", decision.reason)
            }
        }
    }

    /**
     * Secure Guest Demo Login (Issue 9).
     * - Fixed Demo PIN: "1234"
     * - No mobile number, no SMS OTP, no production database read/write, no Firestore access.
     * - Completely isolated synthetic session that is NEVER persisted to SessionPreferences.
     */
    fun loginAsGuestDemo(pin: String) {
        val cleanPin = pin.trim()
        if (cleanPin != GUEST_DEMO_PIN) {
            _loginError.value = "Invalid Guest Demo PIN. Enter Demo PIN 1234 to explore the demo."
            return
        }
        _loginError.value = null
        cloudSync?.setGuestIsolationLocked(true)
        val guestUser = UserAccountEntity(
            id = GUEST_DEMO_USER_ID,
            username = "guest_demo",
            displayName = "Guest Demo",
            role = UserRole.GUEST,
            pin = "",
            isActive = true,
            pinHash = ""
        )
        _authSession.value = AuthSession(user = guestUser, assignedVehicle = null)
    }

    /**
     * Admin-Only Staff Invite Code Regeneration (Issue 10).
     */
    fun regenerateStaffInviteCode() {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can regenerate the Staff Invite Code.")
            return
        }
        val sync = cloudSync ?: run {
            _snackbarMessage.value = "Cloud sync is not active on this device."
            return
        }
        viewModelScope.launch {
            _cloudActionBusy.value = true
            val res = sync.regenerateStaffInviteCode()
            _cloudActionBusy.value = false
            res.onSuccess { newCode ->
                _snackbarMessage.value = "New Staff Invite Code generated: $newCode"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to regenerate invite code."
            }
        }
    }

    fun logout() {
        val prev = _authSession.value
        _authSession.value = null
        _loginError.value = null
        _shouldAutoPromptBiometric.value = false
        _verifiedVehicleOpsAdminPin = null
        _verifiedVehicleOpsAdminName.value = null
        _showAdminDailyManualSalesEntry.value = false
        _showStaffManualOperations.value = false
        if (prev?.user?.role == UserRole.GUEST) {
            // Completely isolated demo exit — never touch production audit logs, prefs, or cloud
            cloudSync?.setGuestIsolationLocked(false)
            return
        }
        viewModelScope.launch {
            if (prev != null) {
                repository.logSecurityEvent(
                    eventType = "LOGOUT",
                    role = prev.user.role.name,
                    actorName = prev.user.displayName,
                    deviceLabel = currentDeviceLabel(),
                    details = "User signed out securely.",
                    isAlert = false
                )
            }
            sessionPreferences?.disarmBiometricUnlockOnLogout()
            cloudSync?.clearLinkedStaffMetadata()
        }
    }

    fun setSelectedDate(date: String) {
        _selectedDate.value = date
        if (date.length >= 7) {
            _selectedYearMonth.value = date.substring(0, 7)
        }
    }

    fun setSelectedYearMonth(yearMonth: String) {
        _selectedYearMonth.value = yearMonth
    }

    fun selectVehicle(vehicleId: Long) {
        _selectedVehicleId.value = vehicleId
    }

    fun dismissWarningAlert() {
        _warningAlert.value = null
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun recordTransaction(
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        quantity: Int,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        emptyCollectedNow: Int = 0,
        enforceManualLock: Boolean = false
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert(
                title = "Owner View (Read-Only)",
                message = "Owner View is view-only. Entries and modifications are disabled."
            )
            return
        }
        // Enforce centralized RBAC permissions for Staff & Owner on backend ViewModel boundary
        val txDecision = com.example.security.RoleBasedAccessEngine.authorizeTransaction(
            actor = session.user,
            type = type,
            vehicleId = vehicleId,
            assignedVehicleId = session.assignedVehicle?.id,
            staffPermissions = currentStaffPermissions.value
        )
        if (txDecision is com.example.security.AccessDecision.Denied) {
            viewModelScope.launch {
                repository.logSecurityEvent(
                    eventType = txDecision.auditEventType,
                    role = session.user.role.name,
                    actorName = "${session.user.displayName} (ID:${session.user.id})",
                    deviceLabel = "Stock Transaction Guard",
                    details = "Blocked ${type.name} (qty=$quantity, vehicleId=$vehicleId): ${txDecision.reason}",
                    isAlert = true
                )
            }
            _warningAlert.value = WarningAlert(
                title = "Permission Denied",
                message = txDecision.reason
            )
            return
        }

        viewModelScope.launch {
            val result = if (enforceManualLock) {
                repository.recordManualStockTransaction(
                    businessDate = _selectedDate.value,
                    type = type,
                    productId = productId,
                    vehicleId = vehicleId,
                    actor = session.user,
                    quantity = quantity,
                    reason = notes.ifBlank { "Manual stock entry (${type.name})" },
                    purchaseCompanyName = purchaseCompanyName,
                    customerName = customerName
                )
            } else if (type == TransactionType.VEHICLE_CUSTOMER_SALE && emptyCollectedNow > 0 && vehicleId != null) {
                repository.recordCustomerSaleWithEmpty(
                    businessDate = _selectedDate.value,
                    productId = productId,
                    vehicleId = vehicleId,
                    actor = session.user,
                    saleQty = quantity,
                    emptyCollectedNow = emptyCollectedNow,
                    customerName = customerName,
                    notes = notes
                )
            } else {
                repository.recordTransaction(
                    businessDate = _selectedDate.value,
                    type = type,
                    productId = productId,
                    vehicleId = vehicleId,
                    actor = session.user,
                    quantity = quantity,
                    notes = notes,
                    purchaseCompanyName = purchaseCompanyName,
                    customerName = customerName
                )
            }
            handleOperationResult(result)
        }
    }

    fun recordBatchTransactions(
        type: TransactionType,
        items: List<BatchProductEntry>,
        vehicleId: Long?,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        enforceManualLock: Boolean = false
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert(
                title = "Owner View (Read-Only)",
                message = "Owner View is view-only. Entries and modifications are disabled."
            )
            return
        }
        if (session.user.role == UserRole.STAFF) {
            val isAuthorizedPurchase = (type == TransactionType.STORE_PURCHASE_FULL ||
                type == TransactionType.STORE_PURCHASE_EMPTY) &&
                vehicleId == null &&
                com.example.data.model.StaffFeaturePermission.PURCHASE_ENTRY in currentStaffPermissions.value
            val allowedStaffTypes = setOf(
                TransactionType.VEHICLE_FULL_RECEIVED,
                TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
                TransactionType.VEHICLE_CUSTOMER_SALE,
                TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
                TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,
                TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_IN,
                TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT,
                TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN,
                TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT,
                TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                TransactionType.VEHICLE_TRANSFER_FULL_IN,
                TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                TransactionType.VEHICLE_TRANSFER_EMPTY_IN,
                TransactionType.CUSTOMER_EMPTY_PENDING_ADD
            )
            if (!isAuthorizedPurchase && (type !in allowedStaffTypes || vehicleId != session.assignedVehicle?.id)) {
                _warningAlert.value = WarningAlert(
                    title = "Permission Denied",
                    message = "Staff accounts can only record authorized transactions for their own assigned vehicle."
                )
                return
            }
        }
        viewModelScope.launch {
            if (enforceManualLock && !repository.isManualStockUnlockedFor(session.user.id)) {
                _warningAlert.value = WarningAlert(
                    title = "Manual Stock Entry Locked",
                    message = "Manual stock entry is LOCKED by default. Use Smart Batch QR, or ask Admin to grant Manual Stock Unlock."
                )
                return@launch
            }
            val result = repository.recordBatchTransactions(
                businessDate = _selectedDate.value,
                type = type,
                vehicleId = vehicleId,
                actor = session.user,
                items = items,
                notes = notes,
                purchaseCompanyName = purchaseCompanyName,
                customerName = customerName
            )
            handleOperationResult(result)
        }
    }

    fun recordCustomerProductChange(
        mode: CustomerChangeMode,
        returnedProductId: Long,
        givenProductId: Long?,
        vehicleId: Long?,
        quantity: Int,
        customerName: String = "",
        notes: String = ""
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert(
                title = "Owner View (Read-Only)",
                message = "Owner View is view-only. Entries and modifications are disabled."
            )
            return
        }
        if (session.user.role == UserRole.STAFF) {
            val assignedId = session.assignedVehicle?.id
            if (assignedId == null || vehicleId != assignedId) {
                _warningAlert.value = WarningAlert(
                    title = "Permission Denied",
                    message = "Staff accounts can only record customer product changes on their assigned vehicle."
                )
                return
            }
        }
        viewModelScope.launch {
            val result = repository.recordCustomerProductChange(
                businessDate = _selectedDate.value,
                mode = mode,
                returnedProductId = returnedProductId,
                givenProductId = givenProductId,
                vehicleId = vehicleId,
                actor = session.user,
                quantity = quantity,
                customerName = customerName,
                notes = notes
            )
            handleOperationResult(result)
        }
    }

    fun recordMultiCustomerProductChange(
        mode: CustomerChangeMode,
        returnedItems: List<CustomerExchangeItem>,
        givenItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String = "",
        notes: String = ""
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert(
                title = "Owner View (Read-Only)",
                message = "Owner View is view-only. Entries and modifications are disabled."
            )
            return
        }
        if (session.user.role == UserRole.STAFF) {
            val assignedId = session.assignedVehicle?.id
            if (assignedId == null || vehicleId != assignedId) {
                _warningAlert.value = WarningAlert(
                    title = "Permission Denied",
                    message = "Staff accounts can only record customer product changes on their assigned vehicle."
                )
                return
            }
        }
        viewModelScope.launch {
            val result = repository.recordMultiCustomerProductChange(
                businessDate = _selectedDate.value,
                mode = mode,
                returnedItems = returnedItems,
                givenItems = givenItems,
                vehicleId = vehicleId,
                actor = session.user,
                customerName = customerName,
                notes = notes
            )
            handleOperationResult(result)
        }
    }

    fun transferBetweenVehicles(
        sourceVehicleId: Long,
        targetVehicleId: Long,
        productId: Long,
        fullQuantity: Int,
        emptyQuantity: Int,
        notes: String = "",
        extraFullQuantity: Int = 0,
        extraEmptyQuantity: Int = 0
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert(
                title = "Owner View (Read-Only)",
                message = "Owner View is view-only. Vehicle transfers and entries are disabled."
            )
            return
        }
        if (session.user.role == UserRole.STAFF && sourceVehicleId != session.assignedVehicle?.id) {
            _warningAlert.value = WarningAlert(
                title = "Permission Denied",
                message = "Staff can only transfer cylinders out of their own assigned vehicle."
            )
            return
        }
        viewModelScope.launch {
            val result = repository.transferBetweenVehicles(
                businessDate = _selectedDate.value,
                sourceVehicleId = sourceVehicleId,
                targetVehicleId = targetVehicleId,
                productId = productId,
                fullQuantity = fullQuantity,
                emptyQuantity = emptyQuantity,
                actor = session.user,
                notes = notes,
                extraFullQuantity = extraFullQuantity,
                extraEmptyQuantity = extraEmptyQuantity
            )
            if (result is OperationResult.Success) {
                val srcVeh = repository.getVehicleById(sourceVehicleId)
                val dstVeh = repository.getVehicleById(targetVehicleId)
                val prod = repository.getProductById(productId)
                if (srcVeh != null && dstVeh != null && prod != null) {
                    val totalFull = fullQuantity + extraFullQuantity
                    val totalEmpty = emptyQuantity + extraEmptyQuantity
                    val hasExtra = extraFullQuantity > 0 || extraEmptyQuantity > 0
                    val detailParts = buildList {
                        if (totalFull > 0) {
                            add(
                                if (extraFullQuantity > 0) "Full: $fullQuantity + Extra $extraFullQuantity = $totalFull"
                                else "Full: $totalFull"
                            )
                        }
                        if (totalEmpty > 0) {
                            add(
                                if (extraEmptyQuantity > 0) "Empty: $emptyQuantity + Extra $extraEmptyQuantity = $totalEmpty"
                                else "Empty: $totalEmpty"
                            )
                        }
                    }.joinToString(" | ")
                    val grandTotal = totalFull + totalEmpty
                    val title = if (hasExtra) {
                        "Extra Cylinder Transfer → ${dstVeh.name}"
                    } else {
                        "Vehicle Transfer → ${dstVeh.name}"
                    }
                    val body = "${session.user.displayName} (${srcVeh.name}) transferred ${prod.name} ($detailParts • Total: $grandTotal) to ${dstVeh.name}."
                    repository.createAppNotification(
                        AppNotificationEntity(
                            remoteId = CloudSyncRepository.generateRemoteId("notif"),
                            targetScope = NotificationTargetScope.STAFF.name,
                            targetStaffId = dstVeh.staffUserId,
                            category = NotificationCategory.TRANSFER_EXTRA.name,
                            title = title,
                            message = body,
                            isUrgent = true,
                            isRead = false,
                            createdAtMs = System.currentTimeMillis()
                        )
                    )
                    if (hasExtra) {
                        repository.createAppNotification(
                            AppNotificationEntity(
                                remoteId = CloudSyncRepository.generateRemoteId("notif"),
                                targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                                targetStaffId = 0L,
                                category = NotificationCategory.TRANSFER_EXTRA.name,
                                title = "Extra Cylinder V2V Transfer",
                                message = body,
                                isUrgent = true,
                                isRead = false,
                                createdAtMs = System.currentTimeMillis() + 1L
                            )
                        )
                    }
                }
            }
            handleOperationResult(result)
        }
    }

    // --- Staff Daily Duty Attendance (Morning In / Lunch Out / After Break In / Duty Close) ---
    fun punchStaffDuty(stage: String) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.STAFF) {
            _warningAlert.value = WarningAlert(
                title = "Staff Duty Only",
                message = "Duty attendance punch in/out is recorded from Staff accounts."
            )
            return
        }
        val businessDate = _selectedDate.value
        val nowMs = System.currentTimeMillis()
        val vehicleName = session.assignedVehicle?.name.orEmpty()

        viewModelScope.launch {
            val existing = repository.getAttendanceForStaffAndDate(businessDate, session.user.id)
            val base = existing ?: StaffAttendanceEntity(
                remoteId = "att_${businessDate.replace("-", "")}_staff_${session.user.id}",
                businessDate = businessDate,
                staffId = session.user.id,
                staffName = session.user.displayName,
                vehicleName = vehicleName,
                updatedAtMs = nowMs
            )

            val updated: StaffAttendanceEntity
            val stageLabel: String
            when (stage) {
                "DUTY_START" -> {
                    if (base.dutyStartMs > 0L) {
                        _warningAlert.value = WarningAlert("Already Punched In", "Morning Duty Start is already recorded for $businessDate.")
                        return@launch
                    }
                    updated = base.copy(dutyStartMs = nowMs, updatedAtMs = nowMs, staffName = session.user.displayName, vehicleName = vehicleName)
                    stageLabel = "Morning Duty Start (Punch In)"
                }
                "LUNCH_OUT" -> {
                    if (base.dutyStartMs <= 0L) {
                        _warningAlert.value = WarningAlert("Punch In First", "Please record Morning Duty Start before Lunch / Break Punch Out.")
                        return@launch
                    }
                    if (base.lunchOutMs > 0L) {
                        _warningAlert.value = WarningAlert("Already Recorded", "Lunch / Break Punch Out is already recorded for today.")
                        return@launch
                    }
                    if (base.dutyCloseMs > 0L) {
                        _warningAlert.value = WarningAlert("Duty Already Closed", "Today's duty is already closed.")
                        return@launch
                    }
                    updated = base.copy(lunchOutMs = nowMs, updatedAtMs = nowMs)
                    stageLabel = "Lunch / Break Rest (Punch Out)"
                }
                "LUNCH_IN" -> {
                    if (base.lunchOutMs <= 0L) {
                        _warningAlert.value = WarningAlert("Lunch Out First", "Please record Lunch / Break Punch Out before punching back in.")
                        return@launch
                    }
                    if (base.lunchInMs > 0L) {
                        _warningAlert.value = WarningAlert("Already Recorded", "After-Break Punch In is already recorded.")
                        return@launch
                    }
                    if (base.dutyCloseMs > 0L) {
                        _warningAlert.value = WarningAlert("Duty Already Closed", "Today's duty is already closed.")
                        return@launch
                    }
                    updated = base.copy(lunchInMs = nowMs, updatedAtMs = nowMs)
                    stageLabel = "After Lunch / Break (Punch In)"
                }
                "DUTY_CLOSE" -> {
                    if (base.dutyStartMs <= 0L) {
                        _warningAlert.value = WarningAlert("Punch In First", "Please record Morning Duty Start before closing duty.")
                        return@launch
                    }
                    if (base.dutyCloseMs > 0L) {
                        _warningAlert.value = WarningAlert("Already Closed", "Duty Close Punch Out is already recorded for $businessDate.")
                        return@launch
                    }
                    val fixedLunchIn = if (base.lunchOutMs > 0L && base.lunchInMs <= 0L) nowMs else base.lunchInMs
                    updated = base.copy(lunchInMs = fixedLunchIn, dutyCloseMs = nowMs, updatedAtMs = nowMs)
                    stageLabel = "Duty Close (Punch Out)"
                }
                else -> return@launch
            }

            repository.upsertStaffAttendance(updated)
            if (stage == "DUTY_CLOSE") {
                runCatching {
                    appContext?.let { com.example.location.StaffDutyLocationService.stopDutyTracking(it) }
                }
                runCatching {
                    repository.biSecurityCoordinator.closeActiveTrackingSessionOnDutyEnd(
                        staffId = session.user.id,
                        businessDate = businessDate,
                        stoppedAtMs = nowMs
                    )
                }
            }
            runCatching {
                repository.biSecurityCoordinator.appendCentralAudit(
                    actor = session.user,
                    actionPerformed = "STAFF_ATTENDANCE_$stage",
                    vehicleName = vehicleName,
                    previousValue = "Duty stage prior to $stage",
                    newValue = stageLabel + if (stage == "DUTY_CLOSE") " (GPS Tracking Auto-Stopped)" else "",
                    transactionRef = "ATT-${session.user.id}-$businessDate-$stage",
                    verificationStatus = "RECORDED",
                    businessDate = businessDate
                )
            }
            val timeStr = formatClockTime(nowMs)
            repository.createAppNotification(
                AppNotificationEntity(
                    remoteId = CloudSyncRepository.generateRemoteId("notif"),
                    targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                    targetStaffId = 0L,
                    category = NotificationCategory.ATTENDANCE.name,
                    title = "Staff Duty: ${session.user.displayName}",
                    message = "$stageLabel at $timeStr (${vehicleName.ifBlank { "Staff" }} • $businessDate).",
                    isUrgent = false,
                    isRead = false,
                    createdAtMs = nowMs
                )
            )
            _snackbarMessage.value = "$stageLabel recorded at $timeStr."
        }
    }

    // --- Staff Store-to-Vehicle Full & Vehicle-to-Store Empty Approval Workflow ---
    fun submitStaffStoreTransferRequest(
        direction: StoreTransferDirection,
        productId: Long,
        quantity: Int,
        notes: String = ""
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.STAFF) {
            _warningAlert.value = WarningAlert("Staff Request Only", "Only Staff submits Store transfer verification requests.")
            return
        }
        val vehicle = session.assignedVehicle
        if (vehicle == null) {
            _warningAlert.value = WarningAlert("No Vehicle Assigned", "Your staff account is not linked to a vehicle.")
            return
        }
        if (quantity <= 0 || quantity > 100000) {
            _warningAlert.value = WarningAlert("Invalid Quantity", "Enter a cylinder quantity between 1 and 100,000.")
            return
        }

        viewModelScope.launch {
            val product = repository.getProductById(productId)
            if (product == null) {
                _warningAlert.value = WarningAlert("Product Not Found", "Please select a valid gas cylinder.")
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            val req = PendingStoreTransferEntity(
                remoteId = CloudSyncRepository.generateRemoteId("req"),
                businessDate = _selectedDate.value,
                direction = direction.name,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                productId = product.id,
                productName = product.name,
                productCategory = product.category.displayName,
                quantity = quantity,
                staffId = session.user.id,
                staffName = session.user.displayName,
                notes = notes.trim().take(300),
                status = ApprovalStatus.PENDING.name,
                requestedAtMs = nowMs
            )
            repository.createPendingStoreTransfer(req)

            val actionText = when (direction) {
                StoreTransferDirection.STORE_TO_VEHICLE_FULL -> "Full Received from Store → ${vehicle.name}"
                StoreTransferDirection.VEHICLE_TO_STORE_FULL -> "Full Returned to Store ← ${vehicle.name}"
                StoreTransferDirection.VEHICLE_TO_STORE_EMPTY -> "Empty Returned to Store ← ${vehicle.name}"
            }
            repository.createAppNotification(
                AppNotificationEntity(
                    remoteId = CloudSyncRepository.generateRemoteId("notif"),
                    targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                    targetStaffId = 0L,
                    category = NotificationCategory.STORE_APPROVAL.name,
                    title = "Admin Approval Needed: $quantity × ${product.name}",
                    message = "${session.user.displayName} submitted $actionText ($quantity × ${product.name}). Tap Bell to check & accept.",
                    isUrgent = true,
                    isRead = false,
                    createdAtMs = nowMs
                )
            )
            _snackbarMessage.value = "Sent $quantity × ${product.name} ($actionText) to Admin for approval."
        }
    }

    fun submitStaffStoreTransferRequests(
        direction: StoreTransferDirection,
        items: List<BatchProductEntry>,
        notes: String = ""
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.STAFF) {
            _warningAlert.value = WarningAlert("Staff Request Only", "Only Staff submits Store transfer verification requests.")
            return
        }
        val vehicle = session.assignedVehicle
        if (vehicle == null) {
            _warningAlert.value = WarningAlert("No Vehicle Assigned", "Your staff account is not linked to a vehicle.")
            return
        }
        val validItems = items
            .filter { it.quantity > 0 }
            .groupBy { it.productId }
            .map { (pId, list) -> BatchProductEntry(pId, list.sumOf { it.quantity }) }
        if (validItems.isEmpty() || validItems.any { it.quantity !in 1..100000 }) {
            _warningAlert.value = WarningAlert("Invalid Quantity", "Select at least one product with quantity between 1 and 100,000.")
            return
        }
        if (validItems.size == 1) {
            submitStaffStoreTransferRequest(
                direction = direction,
                productId = validItems.first().productId,
                quantity = validItems.first().quantity,
                notes = notes
            )
            return
        }

        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val summaryParts = mutableListOf<String>()
            var totalQty = 0
            val cleanNote = notes.trim().take(300)

            validItems.forEachIndexed { idx, entry ->
                val product = repository.getProductById(entry.productId) ?: return@forEachIndexed
                val req = PendingStoreTransferEntity(
                    remoteId = CloudSyncRepository.generateRemoteId("req"),
                    businessDate = _selectedDate.value,
                    direction = direction.name,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    productId = product.id,
                    productName = product.name,
                    productCategory = product.category.displayName,
                    quantity = entry.quantity,
                    staffId = session.user.id,
                    staffName = session.user.displayName,
                    notes = cleanNote,
                    status = ApprovalStatus.PENDING.name,
                    requestedAtMs = nowMs + idx
                )
                repository.createPendingStoreTransfer(req)
                totalQty += entry.quantity
                summaryParts.add("${entry.quantity}×${product.name}")
            }

            if (summaryParts.isEmpty()) {
                _warningAlert.value = WarningAlert("Product Not Found", "Please select valid gas cylinders.")
                return@launch
            }

            val actionText = when (direction) {
                StoreTransferDirection.STORE_TO_VEHICLE_FULL -> "Full Received from Store → ${vehicle.name}"
                StoreTransferDirection.VEHICLE_TO_STORE_FULL -> "Full Returned to Store ← ${vehicle.name}"
                StoreTransferDirection.VEHICLE_TO_STORE_EMPTY -> "Empty Returned to Store ← ${vehicle.name}"
            }
            repository.createAppNotification(
                AppNotificationEntity(
                    remoteId = CloudSyncRepository.generateRemoteId("notif"),
                    targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                    targetStaffId = 0L,
                    category = NotificationCategory.STORE_APPROVAL.name,
                    title = "Admin Approval Needed: ${summaryParts.size} items ($totalQty cyl)",
                    message = "${session.user.displayName} submitted $actionText (${summaryParts.joinToString(", ")}). Tap Bell to check & accept.",
                    isUrgent = true,
                    isRead = false,
                    createdAtMs = nowMs
                )
            )
            _snackbarMessage.value = "Sent ${summaryParts.size} products ($totalQty cyl, $actionText) to Admin for approval."
        }
    }

    fun approvePendingStoreTransfer(requestId: Long, reviewNotes: String = "") {
        val session = _authSession.value ?: return
        val isAuthorizedSupervisor = session.user.role == UserRole.SUPERVISOR &&
            com.example.data.model.SupervisorPermission.APPROVE_STORE_TRANSFERS in currentSupervisorPermissions.value
        if (session.user.role != UserRole.ADMIN && !isAuthorizedSupervisor) {
            if (session.user.role == UserRole.SUPERVISOR) {
                auditSupervisorAction(
                    actionType = "SUPERVISOR_UNAUTHORIZED_ATTEMPT",
                    target = "STORE_TRANSFER_APPROVAL",
                    details = "Blocked attempt to approve transfer request #$requestId without APPROVE_STORE_TRANSFERS permission.",
                    authorized = false
                )
            }
            _warningAlert.value = WarningAlert(
                title = "Approval Authorization Required",
                message = "Only Admin or an explicitly authorized Supervisor can accept or reject staff Store-to-Vehicle and Store Return entries."
            )
            return
        }
        viewModelScope.launch {
            val req = repository.getPendingStoreTransferById(requestId)
            if (req == null) {
                _warningAlert.value = WarningAlert("Request Not Found", "This transfer request no longer exists.")
                return@launch
            }
            if (req.status != ApprovalStatus.PENDING.name) {
                _snackbarMessage.value = "Request already ${req.status.lowercase()}."
                return@launch
            }

            val txType = when (req.direction) {
                StoreTransferDirection.STORE_TO_VEHICLE_FULL.name -> TransactionType.VEHICLE_FULL_RECEIVED
                StoreTransferDirection.VEHICLE_TO_STORE_FULL.name -> TransactionType.VEHICLE_FULL_RETURN_TO_STORE
                else -> TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
            }
            val cleanReview = reviewNotes.trim()
            val combinedNotes = buildString {
                append("Admin Accepted (${session.user.displayName})")
                if (req.notes.isNotBlank()) append(" • ${req.notes}")
                if (cleanReview.isNotBlank()) append(" • $cleanReview")
            }.take(300)

            val txResult = repository.recordTransaction(
                businessDate = req.businessDate,
                type = txType,
                productId = req.productId,
                vehicleId = req.vehicleId,
                actor = session.user,
                quantity = req.quantity,
                notes = combinedNotes
            )

            if (txResult is OperationResult.Success) {
                if (session.user.role == UserRole.SUPERVISOR) {
                    repository.recordSupervisorActionAudit(
                        actor = session.user,
                        actionType = "SUPERVISOR_TRANSFER_APPROVED",
                        target = "PENDING_STORE_TRANSFER",
                        details = "Approved ${req.quantity} × ${req.productName} for ${req.vehicleName} (Request #${req.id}).",
                        authorized = true
                    )
                }
                val nowMs = System.currentTimeMillis()
                repository.updatePendingStoreTransferStatus(
                    entity = req,
                    newStatus = ApprovalStatus.APPROVED.name,
                    reviewedAtMs = nowMs,
                    reviewedBy = session.user.displayName,
                    reviewNotes = cleanReview.ifBlank { "Verified & accepted by Admin" }
                )
                val dirLabel = when (req.direction) {
                    StoreTransferDirection.STORE_TO_VEHICLE_FULL.name -> "Full Received from Store"
                    StoreTransferDirection.VEHICLE_TO_STORE_FULL.name -> "Full Returned to Store"
                    else -> "Empty Returned to Store"
                }
                repository.createAppNotification(
                    AppNotificationEntity(
                        remoteId = CloudSyncRepository.generateRemoteId("notif"),
                        targetScope = NotificationTargetScope.STAFF.name,
                        targetStaffId = req.staffId,
                        category = NotificationCategory.STORE_APPROVAL.name,
                        title = "Entry Accepted by Admin",
                        message = "Admin accepted $dirLabel: ${req.quantity} × ${req.productName} for ${req.vehicleName}. Stock updated.",
                        isUrgent = true,
                        isRead = false,
                        createdAtMs = nowMs
                    )
                )
                _snackbarMessage.value = "Accepted ${req.quantity} × ${req.productName} for ${req.vehicleName}."
                scheduleAutoDriveBackup()
            } else {
                handleOperationResult(txResult)
            }
        }
    }

    fun rejectPendingStoreTransfer(requestId: Long, reviewNotes: String = "") {
        val session = _authSession.value ?: return
        val isAuthorizedSupervisor = session.user.role == UserRole.SUPERVISOR &&
            com.example.data.model.SupervisorPermission.APPROVE_STORE_TRANSFERS in currentSupervisorPermissions.value
        if (session.user.role != UserRole.ADMIN && !isAuthorizedSupervisor) {
            if (session.user.role == UserRole.SUPERVISOR) {
                auditSupervisorAction(
                    actionType = "SUPERVISOR_UNAUTHORIZED_ATTEMPT",
                    target = "STORE_TRANSFER_REJECTION",
                    details = "Blocked attempt to reject transfer request #$requestId without APPROVE_STORE_TRANSFERS permission.",
                    authorized = false
                )
            }
            _warningAlert.value = WarningAlert(
                title = "Approval Authorization Required",
                message = "Only Admin or an explicitly authorized Supervisor can accept or reject staff store cylinder entries."
            )
            return
        }
        viewModelScope.launch {
            val req = repository.getPendingStoreTransferById(requestId) ?: return@launch
            if (req.status != ApprovalStatus.PENDING.name) return@launch
            val nowMs = System.currentTimeMillis()
            val reason = reviewNotes.trim().ifBlank { "Rejected by ${session.user.role.displayLabel}" }
            repository.updatePendingStoreTransferStatus(
                entity = req,
                newStatus = ApprovalStatus.REJECTED.name,
                reviewedAtMs = nowMs,
                reviewedBy = session.user.displayName,
                reviewNotes = reason
            )
            if (session.user.role == UserRole.SUPERVISOR) {
                repository.recordSupervisorActionAudit(
                    actor = session.user,
                    actionType = "SUPERVISOR_TRANSFER_REJECTED",
                    target = "PENDING_STORE_TRANSFER",
                    details = "Rejected ${req.quantity} × ${req.productName} for ${req.vehicleName} (Request #${req.id}): $reason",
                    authorized = true
                )
            }
            repository.createAppNotification(
                AppNotificationEntity(
                    remoteId = CloudSyncRepository.generateRemoteId("notif"),
                    targetScope = NotificationTargetScope.STAFF.name,
                    targetStaffId = req.staffId,
                    category = NotificationCategory.STORE_APPROVAL.name,
                    title = "Store Entry Rejected by Admin",
                    message = "${req.quantity} × ${req.productName} (${req.vehicleName}) was not accepted: $reason",
                    isUrgent = true,
                    isRead = false,
                    createdAtMs = nowMs
                )
            )
            _snackbarMessage.value = "Rejected store request from ${req.staffName}."
        }
    }

    // --- Universal Bell Notifications ---
    fun markNotificationRead(notificationId: Long) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
        }
    }

    // --- Team & Admin-Owner Conversation Chat + Live Typing Indicators ---
    fun markChatRead() {
        _lastSeenChatMs.value = System.currentTimeMillis()
    }

    fun sendChatMessage(
        channel: ChatChannel,
        rawText: String,
        isImportant: Boolean
    ) {
        val session = _authSession.value ?: return
        val cleanText = rawText.trim().take(1000)
        if (cleanText.isEmpty()) return
        if (channel == ChatChannel.ADMIN_OWNER &&
            session.user.role != UserRole.ADMIN &&
            !session.user.role.isReadOnlyRole
        ) {
            _warningAlert.value = WarningAlert(
                title = "Restricted Channel",
                message = "Admin & Owner Direct Chat is available only to Admin and Owner."
            )
            return
        }
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            val entity = ChatMessageEntity(
                remoteId = CloudSyncRepository.generateRemoteId("chat"),
                channel = channel.name,
                senderId = session.user.id.coerceAtLeast(0L),
                senderName = session.user.displayName,
                senderRole = session.user.role.name,
                message = cleanText,
                isImportant = isImportant,
                createdAtMs = nowMs
            )
            repository.sendChatMessage(entity)
            _lastSeenChatMs.value = nowMs
            updateTypingStatus(channel, isTyping = false)

            if (isImportant) {
                val scope = if (channel == ChatChannel.ADMIN_OWNER) {
                    NotificationTargetScope.ADMIN_OWNER.name
                } else {
                    NotificationTargetScope.ALL.name
                }
                repository.createAppNotification(
                    AppNotificationEntity(
                        remoteId = CloudSyncRepository.generateRemoteId("notif"),
                        targetScope = scope,
                        targetStaffId = 0L,
                        category = NotificationCategory.CHAT_IMPORTANT.name,
                        title = "IMPORTANT from ${session.user.displayName}",
                        message = cleanText.take(450),
                        isUrgent = true,
                        isRead = false,
                        createdAtMs = nowMs
                    )
                )
            }
        }
    }

    fun updateTypingStatus(channel: ChatChannel, isTyping: Boolean) {
        val session = _authSession.value ?: return
        val typingId = currentTypingId(session)
        val nowMs = System.currentTimeMillis()
        val localStatus = CloudTypingStatus(
            id = typingId,
            typingId = typingId,
            channel = channel.name,
            senderName = session.user.displayName,
            senderRole = session.user.role.name,
            isTyping = isTyping,
            updatedAtMs = nowMs
        )
        _localTypingStatuses.value = _localTypingStatuses.value.toMutableMap().apply {
            if (isTyping) put(typingId, localStatus) else remove(typingId)
        }
        viewModelScope.launch {
            cloudSync?.setTypingStatus(
                typingId = typingId,
                channel = channel.name,
                senderName = session.user.displayName,
                senderRole = session.user.role.name,
                isTyping = isTyping
            )
        }
    }

    private fun currentTypingId(session: AuthSession?): String {
        val role = session?.user?.role?.name ?: "GUEST"
        val uid = (session?.user?.id ?: 0L).coerceAtLeast(0L)
        return "typing_${role.lowercase(Locale.US)}_$uid"
    }

    private fun formatClockTime(epochMs: Long): String {
        if (epochMs <= 0L) return "—"
        return SimpleDateFormat("hh:mm a", Locale.US).format(Date(epochMs))
    }

    private fun formatMinutesAsHours(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val hrs = safe / 60L
        val mins = safe % 60L
        return String.format(Locale.US, "%dh %02dm", hrs, mins)
    }

    fun updateOpeningStock(
        scope: String,
        vehicleId: Long,
        productId: Long,
        openingFull: Int,
        openingEmpty: Int
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Staff cannot modify opening stock.")
            return
        }
        viewModelScope.launch {
            val result = repository.setOpeningStockForDate(
                scope = scope,
                vehicleId = vehicleId,
                productId = productId,
                date = _selectedDate.value,
                desiredOpeningFull = openingFull,
                desiredOpeningEmpty = openingEmpty,
                admin = session.user
            )
            handleOperationResult(result)
        }
    }

    fun deleteTransaction(transactionId: Long) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Staff cannot delete transactions.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteTransaction(transactionId, session.user)
            handleOperationResult(result)
        }
    }

    fun updateTransaction(
        transactionId: Long,
        newProductId: Long,
        newQuantity: Int,
        newPurchaseCompanyName: String,
        newCustomerName: String,
        newNotes: String
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can edit recorded transactions.")
            return
        }
        viewModelScope.launch {
            val result = repository.updateTransaction(
                transactionId = transactionId,
                newProductId = newProductId,
                newQuantity = newQuantity,
                newPurchaseCompanyName = newPurchaseCompanyName,
                newCustomerName = newCustomerName,
                newNotes = newNotes,
                admin = session.user
            )
            handleOperationResult(result)
        }
    }

    private val _showAdminDailyManualSalesEntry = MutableStateFlow(false)
    val showAdminDailyManualSalesEntry: StateFlow<Boolean> = _showAdminDailyManualSalesEntry.asStateFlow()

    private val _showStaffManualOperations = MutableStateFlow(false)
    val showStaffManualOperations: StateFlow<Boolean> = _showStaffManualOperations.asStateFlow()

    private val _dailyManualBusy = MutableStateFlow(false)
    val dailyManualBusy: StateFlow<Boolean> = _dailyManualBusy.asStateFlow()

    val dailyManualStaffEntries: StateFlow<List<com.example.data.local.DailyManualStaffEntryEntity>> =
        repository.adminDailyManualSalesCoordinator.observeAllStaffEntries()
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val dailyManualReturnSubmissions: StateFlow<List<com.example.data.local.DailyManualReturnSubmissionEntity>> =
        repository.adminDailyManualSalesCoordinator.observeAllReturnSubmissions()
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val dailyManualAuditLogs: StateFlow<List<com.example.data.local.DailyManualEntryAuditLogEntity>> =
        repository.adminDailyManualSalesCoordinator.observeAuditLogs()
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val dailyManualReportSnapshot: StateFlow<com.example.data.model.DailyManualSalesReportSnapshot> = combine(
        combine(_selectedDate, dailyManualStaffEntries, dailyManualReturnSubmissions) { date, entries, returns ->
            Triple(date, entries, returns)
        },
        combine(
            repository.transactionsFlow.map { com.example.data.model.StockCalculator.transactionsForMode(it, com.example.data.model.StockCalculator.LEDGER_MODE_MANUAL) },
            allProducts,
            adminManualSales.allSales
        ) { txs, prods, legacy ->
            Triple(txs, prods, legacy)
        }
    ) { (date, entries, returns), (txs, prods, legacy) ->
        com.example.data.model.DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = date,
            staffEntries = entries,
            returnSubmissions = returns,
            allTransactions = txs,
            products = prods,
            legacyManualSales = legacy
        )
    }.flowOn(Dispatchers.Default).safeStateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.model.DailyManualSalesReportSnapshot(selectedDate = InventoryRepository.todayIsoDate()),
        "AppViewModel"
    )

    fun openAdminDailyManualSalesEntry() {
        val session = _authSession.value
        val canView = session != null &&
            session.user.isActive &&
            com.example.data.repository.AdminDailyManualSalesCoordinator.canViewDailyManualSales(session.user.role)
        if (!canView) {
            if (session != null) {
                viewModelScope.launch {
                    repository.logSecurityEvent(
                        eventType = "UNAUTHORIZED_DAILY_MANUAL_SALES_OPEN",
                        role = session.user.role.name,
                        actorName = session.user.displayName,
                        deviceLabel = currentDeviceLabel(),
                        details = "Blocked unauthorized ${session.user.role.name} attempt to open Daily Manual Sales Entry.",
                        isAlert = true
                    )
                }
            }
            _warningAlert.value = WarningAlert(
                "Access Denied",
                "Daily Manual Sales Entry is restricted to Admin (and View-Only for Owner/Supervisor)."
            )
            return
        }
        _showAdminDailyManualSalesEntry.value = true
    }

    fun closeAdminDailyManualSalesEntry() {
        _showAdminDailyManualSalesEntry.value = false
    }

    fun openStaffManualOperations() {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.STAFF) {
            _warningAlert.value = WarningAlert(
                "Staff Access Only",
                "Staff Manual Operations is available to active Staff accounts."
            )
            return
        }
        if (session.assignedVehicle == null) {
            _warningAlert.value = WarningAlert(
                "No Assigned Vehicle",
                "Please ask Admin to assign a vehicle to your Staff account before recording Manual Trips or Stock Operations."
            )
            return
        }
        _showStaffManualOperations.value = true
    }

    fun closeStaffManualOperations() {
        _showStaffManualOperations.value = false
    }

    private fun handleDailyManualSalesResult(
        result: com.example.data.repository.DailyManualSalesResult,
        onSuccess: () -> Unit
    ) {
        when (result) {
            is com.example.data.repository.DailyManualSalesResult.Success -> {
                _snackbarMessage.value = result.message
                _successFeedbackMessage.value = result.message
                scheduleAutoDriveBackup()
                onSuccess()
            }
            is com.example.data.repository.DailyManualSalesResult.PermissionDenied -> {
                _warningAlert.value = WarningAlert("Access Denied", result.message)
            }
            is com.example.data.repository.DailyManualSalesResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
            is com.example.data.repository.DailyManualSalesResult.DuplicateBlocked -> {
                _warningAlert.value = WarningAlert("Duplicate Return Blocked", result.message)
            }
            is com.example.data.repository.DailyManualSalesResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Validation Error", result.message)
            }
        }
    }

    fun saveStaffDailyDeliveryAndReturn(
        businessDate: String,
        staffId: Long,
        lines: List<com.example.data.repository.DailyManualDeliveryReturnLineInput>,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can record Daily Manual Sales Entry."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.saveStaffDeliveryAndReturnAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    lines = lines,
                    remarks = remarks
                )
                handleDailyManualSalesResult(result, onSaved)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun settleStaffPendingEmpty(
        businessDate: String,
        staffId: Long,
        category: com.example.data.local.DailyManualGasCategory,
        gasType: String,
        settleQuantity: Int,
        remarks: String = "",
        onSettled: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can settle pending empty cylinders."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.settlePendingEmptyAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    category = category,
                    gasType = gasType,
                    settleQuantity = settleQuantity,
                    remarks = remarks
                )
                handleDailyManualSalesResult(result, onSettled)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun saveVehicleNightSalesAndClosing(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<com.example.data.repository.NightSalesClosingLineInput>,
        confirmDailyClosing: Boolean = false,
        remarks: String = "",
        idempotencyKey: String? = null,
        onSaved: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can enter Night Sales Reports or confirm Daily Vehicle Closing."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.saveVehicleNightSalesAndClosingAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    lines = lines,
                    confirmDailyClosing = confirmDailyClosing,
                    remarks = remarks,
                    idempotencyKey = idempotencyKey
                )
                handleDailyManualSalesResult(result, onSaved)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun receiveVehicleEmptyReturnAtStore(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        quantity: Int,
        brand: String = "",
        remarks: String = "",
        idempotencyKey: String? = null,
        onReceived: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can receive empty cylinders from Staff Vehicles into Main Store."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.receiveVehicleEmptyReturnAtStoreAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    productId = productId,
                    quantity = quantity,
                    brand = brand,
                    remarks = remarks,
                    idempotencyKey = idempotencyKey
                )
                handleDailyManualSalesResult(result, onReceived)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun saveStaffDailyFullSales(
        businessDate: String,
        staffId: Long,
        lines: List<com.example.data.repository.DailyManualCatalogLineInput>,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can record Daily Manual Full Sales."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.saveStaffFullSalesAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    lines = lines,
                    remarks = remarks
                )
                handleDailyManualSalesResult(result, onSaved)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun updateStaffDailyFullSale(
        entryId: Long,
        newBusinessDate: String,
        newStaffId: Long,
        newCategory: com.example.data.local.DailyManualGasCategory,
        newBrand: String,
        newGasType: String,
        newQuantity: Int,
        newRemarks: String,
        reason: String = "Admin edit",
        onUpdated: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can edit Daily Manual Full Sales."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.updateStaffFullSaleEntryAtomic(
                    actor = session.user,
                    entryId = entryId,
                    newBusinessDate = newBusinessDate,
                    newStaffId = newStaffId,
                    newCategory = newCategory,
                    newBrand = newBrand,
                    newGasType = newGasType,
                    newQuantity = newQuantity,
                    newRemarks = newRemarks,
                    reason = reason
                )
                handleDailyManualSalesResult(result, onUpdated)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun deleteStaffDailyFullSale(
        entryId: Long,
        reason: String = "Admin delete",
        onDeleted: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can delete Daily Manual Full Sales."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.deleteStaffFullSaleEntryAtomic(
                    actor = session.user,
                    entryId = entryId,
                    reason = reason
                )
                handleDailyManualSalesResult(result, onDeleted)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun submitStaffOneTimeReturn(
        businessDate: String,
        staffId: Long,
        lines: List<com.example.data.repository.DailyManualCatalogLineInput>,
        remarks: String = "",
        onSubmitted: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can submit One-Time Empty Returns."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.submitStaffOneTimeReturnAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    lines = lines,
                    remarks = remarks
                )
                handleDailyManualSalesResult(result, onSubmitted)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun editStaffOneTimeReturn(
        businessDate: String,
        staffId: Long,
        updatedLines: List<com.example.data.repository.DailyManualCatalogLineInput>,
        remarks: String = "",
        correctionReason: String,
        onUpdated: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can edit One-Time Empty Returns."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.editStaffOneTimeReturnAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    staffId = staffId,
                    updatedLines = updatedLines,
                    remarks = remarks,
                    correctionReason = correctionReason
                )
                handleDailyManualSalesResult(result, onUpdated)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun saveDailyManualSales(
        businessDate: String,
        lines: List<com.example.data.repository.DailyManualSaleLineInput>,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Daily Manual Sales Entry is strictly restricted to Admin accounts."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.saveDailyManualSalesAtomic(
                    actor = session.user,
                    businessDate = businessDate,
                    lines = lines,
                    remarks = remarks
                )
                handleDailyManualSalesResult(result, onSaved)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun updateDailyManualSale(
        transactionId: Long,
        newBusinessDate: String,
        newProductId: Long,
        newQuantity: Int,
        newRemarks: String,
        onUpdated: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can edit Daily Manual Sales entries."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.updateDailyManualSaleAtomic(
                    actor = session.user,
                    transactionId = transactionId,
                    newBusinessDate = newBusinessDate,
                    newProductId = newProductId,
                    newQuantity = newQuantity,
                    newRemarks = newRemarks
                )
                handleDailyManualSalesResult(result, onUpdated)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun deleteDailyManualSale(
        transactionId: Long,
        onDeleted: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                "Admin Only",
                "Access Denied: Only Admin can delete Daily Manual Sales entries."
            )
            return
        }
        if (_dailyManualBusy.value) return
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val result = repository.adminDailyManualSalesCoordinator.deleteDailyManualSaleAtomic(
                    actor = session.user,
                    transactionId = transactionId
                )
                handleDailyManualSalesResult(result, onDeleted)
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    // =========================================================================
    // C&A GAS COMPLETE MANUAL OPERATIONS & ADMIN TESTING RESET WIRING
    // =========================================================================

    val manualPurchases: StateFlow<List<com.example.data.local.ManualPurchaseEntity>> =
        repository.manualPurchasesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualOpeningSnapshots: StateFlow<List<com.example.data.local.ManualOpeningStockSnapshotEntity>> =
        repository.manualOpeningSnapshotsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualTrips: StateFlow<List<com.example.data.local.ManualTripEntity>> =
        repository.manualTripsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualTripItems: StateFlow<List<com.example.data.local.ManualTripItemEntity>> =
        repository.manualTripItemsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualCustomerPendings: StateFlow<List<com.example.data.local.ManualCustomerPendingEntity>> =
        repository.manualCustomerPendingsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualPendingClearances: StateFlow<List<com.example.data.local.ManualPendingClearanceEntity>> =
        repository.manualPendingClearancesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualVehicleTransfers: StateFlow<List<com.example.data.local.ManualVehicleTransferEntity>> =
        repository.manualVehicleTransfersFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualCustomerExchanges: StateFlow<List<com.example.data.local.ManualCustomerExchangeEntity>> =
        repository.manualCustomerExchangesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualComplaints: StateFlow<List<com.example.data.local.ManualComplaintReplacementEntity>> =
        repository.manualComplaintsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualQuarantineStock: StateFlow<List<com.example.data.local.ManualQuarantineStockEntity>> =
        repository.manualQuarantineStockFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualFinalClosings: StateFlow<List<com.example.data.local.ManualFinalClosingEntity>> =
        repository.manualFinalClosingsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualVehicleComplaintStock: StateFlow<List<com.example.data.local.ManualVehicleComplaintStockEntity>> =
        repository.manualVehicleComplaintStockFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualAllowedExchangeCombos: StateFlow<List<com.example.data.local.ManualAllowedExchangeComboEntity>> =
        repository.manualAllowedExchangeCombosFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val manualOldEmptyCollections: StateFlow<List<com.example.data.local.ManualOldEmptyCollectionEntity>> =
        repository.manualOldEmptyCollectionsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val resetSnapshotBackups: StateFlow<List<com.example.data.local.ResetSnapshotBackupEntity>> =
        repository.resetSnapshotBackupsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    fun recordManualPurchase(
        input: com.example.data.repository.ManualPurchaseInput,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualPurchaseCoordinator.recordManualPurchase(actor, input)
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun updateManualPurchase(
        purchaseId: Long,
        supplierName: String,
        invoiceNumber: String,
        productId: Long,
        conditionStatus: String,
        quantity: Int,
        unitCostAed: Double,
        remarks: String,
        reason: String,
        onUpdated: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualPurchaseCoordinator.updateManualPurchase(
                    actor = actor,
                    purchaseId = purchaseId,
                    newSupplierName = supplierName,
                    newInvoiceNumber = invoiceNumber,
                    newProductId = productId,
                    newConditionStatus = conditionStatus,
                    newQuantity = quantity,
                    newUnitCostAed = unitCostAed,
                    newRemarks = remarks,
                    reason = reason
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onUpdated()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun deleteManualPurchase(purchaseId: Long, reason: String = "Admin purchase delete") {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualPurchaseCoordinator.deleteManualPurchase(actor, purchaseId, reason)
            handleOperationResult(res)
        }
    }

    suspend fun loadOrCarryForwardManualOpening(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): List<com.example.data.local.ManualOpeningStockSnapshotEntity> =
        repository.manualPurchaseCoordinator.getOrAutoCarryForwardOpening(businessDate, staffId, vehicleId)

    fun saveManualOpeningOverride(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        openingFull: Int,
        openingEmpty: Int,
        reason: String = "Admin manual opening adjustment",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualPurchaseCoordinator.saveOpeningOverride(
                actor = actor,
                businessDate = businessDate,
                staffId = staffId,
                vehicleId = vehicleId,
                productId = productId,
                openingFull = openingFull,
                openingEmpty = openingEmpty,
                reason = reason
            )
            handleOperationResult(res)
            if (res is OperationResult.Success) onSaved()
        }
    }

    fun createManualTrip(
        input: com.example.data.repository.ManualTripInput,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualPurchaseCoordinator.createManualTrip(actor, input)
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun deleteManualTrip(tripId: Long, reason: String = "Admin trip delete") {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualPurchaseCoordinator.deleteManualTrip(actor, tripId, reason)
            handleOperationResult(res)
        }
    }

    suspend fun getNextManualTripNumber(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): Int = repository.manualPurchaseCoordinator.getNextTripNumber(businessDate, staffId, vehicleId)

    fun updateManualTrip(
        tripId: Long,
        updatedLines: List<com.example.data.repository.ManualTripLineInput>,
        newRemarks: String,
        correctionReason: String,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualPurchaseCoordinator.updateManualTrip(
                    actor = actor,
                    tripId = tripId,
                    updatedLines = updatedLines,
                    newRemarks = newRemarks,
                    correctionReason = correctionReason
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun setProductEnabledInManualTrips(
        productId: Long,
        enabled: Boolean,
        onUpdated: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualPurchaseCoordinator.setProductEnabledInManualTrips(actor, productId, enabled)
            handleOperationResult(res)
            if (res is OperationResult.Success) onUpdated()
        }
    }

    suspend fun computeSimplifiedClosingRows(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): List<com.example.data.repository.SimplifiedClosingProductRow> =
        repository.manualClosingCoordinator.computeSimplifiedClosingRows(businessDate, staffId, vehicleId)

    fun saveSimplifiedNightSalesClosing(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        lines: List<com.example.data.repository.SimplifiedNightClosingLineInput>,
        notes: String = "",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.saveSimplifiedNightSalesClosing(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    fullSoldLines = lines,
                    remarks = notes
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun recordManualOldEmptyCollection(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        quantity: Int,
        customerName: String = "",
        remarks: String = "",
        idempotencyKey: String? = null,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.recordManualOldEmptyCollection(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    productId = productId,
                    quantity = quantity,
                    customerName = customerName,
                    remarks = remarks,
                    collectionKey = idempotencyKey ?: "MOEC-${java.util.UUID.randomUUID()}"
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun deleteManualOldEmptyCollection(collectionId: Long, reason: String = "Admin delete old empty collection") {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.deleteManualOldEmptyCollection(actor, collectionId, reason)
            handleOperationResult(res)
        }
    }

    fun recordStaffComplaintReturn(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        customerName: String,
        returnedProductId: Long,
        returnedQty: Int,
        complaintReason: String,
        remarks: String = "",
        idempotencyKey: String? = null,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.recordStaffComplaintReturn(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    customerName = customerName,
                    productId = returnedProductId,
                    complaintQty = returnedQty,
                    complaintReason = complaintReason,
                    remarks = remarks,
                    complaintKey = idempotencyKey ?: "SCMP-${java.util.UUID.randomUUID()}"
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun approveStoreComplaintReplacement(
        complaintId: Long,
        replacementProductId: Long? = null,
        replacementQty: Int? = null,
        adminNotes: String = "",
        onApproved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.approveStoreComplaintReplacement(
                    actor = actor,
                    complaintId = complaintId,
                    replacementProductId = replacementProductId,
                    replacementQty = replacementQty,
                    approvalRemarks = adminNotes
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onApproved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun saveAllowedExchangeCombo(
        fullGivenProductId: Long,
        emptyReceivedProductId: Long,
        isEnabled: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.saveAllowedExchangeCombo(
                actor = actor,
                fullProductId = fullGivenProductId,
                emptyProductId = emptyReceivedProductId,
                isEnabled = isEnabled
            )
            handleOperationResult(res)
            if (res is OperationResult.Success) onSaved()
        }
    }

    fun deleteAllowedExchangeCombo(comboId: Long) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.deleteAllowedExchangeCombo(actor, comboId)
            handleOperationResult(res)
        }
    }

    fun createCrossCategoryExchange(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        customerName: String,
        fullGivenProductId: Long,
        fullGivenQty: Int,
        emptyReceivedProductId: Long,
        emptyReceivedQty: Int,
        remarks: String = "",
        idempotencyKey: String? = null,
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.createCrossCategoryExchange(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    customerName = customerName,
                    fullProductGivenId = fullGivenProductId,
                    fullGivenQty = fullGivenQty,
                    emptyProductReceivedId = emptyReceivedProductId,
                    emptyReceivedQty = emptyReceivedQty,
                    remarks = remarks,
                    exchangeKey = idempotencyKey ?: "CCEX-${java.util.UUID.randomUUID()}"
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun confirmManualReturnAndPendingWithFifo(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        expectedEmptyQty: Int,
        returnedEmptyQty: Int,
        allocations: List<com.example.data.repository.CustomerPendingAllocationInput>,
        shortageConfirmed: Boolean,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.confirmEmptyReturnAndPendingWithFifo(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    productId = productId,
                    expectedEmptyQty = expectedEmptyQty,
                    returnedEmptyQty = returnedEmptyQty,
                    allocations = allocations,
                    shortageConfirmed = shortageConfirmed,
                    remarks = remarks
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun settleManualPendingFifo(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long,
        returnedQty: Int,
        remarks: String = "",
        onSettled: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.settlePendingEmptyFifo(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    productId = productId,
                    returnedQty = returnedQty,
                    remarks = remarks
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSettled()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun createManualVehicleTransfer(
        businessDate: String,
        sourceVehicleId: Long,
        destVehicleId: Long,
        productId: Long,
        fullQty: Int,
        emptyQty: Int,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.createVehicleTransfer(
                actor = actor,
                businessDate = businessDate,
                sourceVehicleId = sourceVehicleId,
                destVehicleId = destVehicleId,
                productId = productId,
                fullQty = fullQty,
                emptyQty = emptyQty,
                remarks = remarks
            )
            handleOperationResult(res)
            if (res is OperationResult.Success) onSaved()
        }
    }

    fun deleteManualVehicleTransfer(transferId: Long, reason: String = "Admin transfer delete") {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.deleteVehicleTransfer(actor, transferId, reason)
            handleOperationResult(res)
        }
    }

    fun createManualCustomerExchange(
        businessDate: String,
        customerName: String,
        receivedProductId: Long,
        receivedStatus: String,
        receivedQty: Int,
        deliveredProductId: Long,
        deliveredStatus: String,
        deliveredQty: Int,
        mismatchConfirmed: Boolean,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.createCustomerExchange(
                actor = actor,
                businessDate = businessDate,
                customerName = customerName,
                receivedProductId = receivedProductId,
                receivedStatus = receivedStatus,
                receivedQty = receivedQty,
                deliveredProductId = deliveredProductId,
                deliveredStatus = deliveredStatus,
                deliveredQty = deliveredQty,
                mismatchConfirmed = mismatchConfirmed,
                remarks = remarks
            )
            handleOperationResult(res)
            if (res is OperationResult.Success) onSaved()
        }
    }

    fun deleteManualCustomerExchange(exchangeId: Long, reason: String = "Admin exchange delete") {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.deleteCustomerExchange(actor, exchangeId, reason)
            handleOperationResult(res)
        }
    }

    fun createManualComplaintReplacement(
        businessDate: String,
        customerName: String,
        returnedProductId: Long,
        returnedQty: Int,
        complaintReason: String,
        quarantineBucket: String = "COMPLAINT",
        replacementProductId: Long? = null,
        replacementQty: Int = 0,
        replacementSource: String = "STORE",
        replacementVehicleId: Long? = null,
        remarks: String = "",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.createComplaintReplacement(
                actor = actor,
                businessDate = businessDate,
                customerName = customerName,
                returnedProductId = returnedProductId,
                returnedQty = returnedQty,
                complaintReason = complaintReason,
                quarantineBucket = quarantineBucket,
                replacementProductId = replacementProductId,
                replacementQty = replacementQty,
                replacementSource = replacementSource,
                replacementVehicleId = replacementVehicleId,
                remarks = remarks
            )
            handleOperationResult(res)
            if (res is OperationResult.Success) onSaved()
        }
    }

    fun deleteManualComplaintReplacement(complaintId: Long, reason: String = "Admin complaint delete") {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.deleteComplaintReplacement(actor, complaintId, reason)
            handleOperationResult(res)
        }
    }

    suspend fun computeManualExpectedClosing(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): com.example.data.repository.ExpectedClosingSummary? =
        repository.manualClosingCoordinator.computeExpectedClosing(businessDate, staffId, vehicleId)

    fun confirmNightFinalClosing(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        physicalFull: Int,
        physicalEmpty: Int,
        approvalNotes: String = "",
        correctionReason: String = "",
        onSaved: () -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            _dailyManualBusy.value = true
            try {
                val res = repository.manualClosingCoordinator.confirmNightFinalClosing(
                    actor = actor,
                    businessDate = businessDate,
                    staffId = staffId,
                    vehicleId = vehicleId,
                    physicalFull = physicalFull,
                    physicalEmpty = physicalEmpty,
                    approvalNotes = approvalNotes,
                    correctionReason = correctionReason
                )
                handleOperationResult(res)
                if (res is OperationResult.Success) onSaved()
            } finally {
                _dailyManualBusy.value = false
            }
        }
    }

    fun revokeNightFinalClosing(closingId: Long, reason: String) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.manualClosingCoordinator.deleteFinalClosing(actor, closingId, reason)
            handleOperationResult(res)
        }
    }

    suspend fun verifyAdminPinForTestingReset(pin: String): OperationResult =
        repository.testingDataResetCoordinator.verifyAdminPinForReset(_authSession.value?.user, pin)

    fun executeTestingDataReset(
        adminPin: String,
        typedConfirmation: String,
        finalConfirmed: Boolean,
        onComplete: (OperationResult) -> Unit
    ) {
        val actor = _authSession.value?.user
        viewModelScope.launch {
            val res = repository.testingDataResetCoordinator.executeResetTestingData(
                actor = actor,
                adminPin = adminPin,
                typedConfirmation = typedConfirmation,
                finalConfirmed = finalConfirmed
            )
            handleOperationResult(res)
            onComplete(res)
        }
    }


    fun updateUserPin(targetUserId: Long, newPin: String) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) return
        viewModelScope.launch {
            val result = repository.updateUserPin(targetUserId, newPin)
            handleOperationResult(result)
        }
    }

    fun updateStaffName(
        targetUserId: Long,
        newDisplayName: String,
        newVehicleName: String? = null
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) return
        viewModelScope.launch {
            val result = repository.updateStaffName(targetUserId, newDisplayName, newVehicleName)
            if (result is OperationResult.Success && targetUserId == session.user.id) {
                _authSession.value = session.copy(
                    user = session.user.copy(displayName = newDisplayName.trim().take(100))
                )
            }
            handleOperationResult(result)
        }
    }

    fun addSupervisorAccount(
        supervisorName: String,
        pin: String
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            if (session.user.role == UserRole.SUPERVISOR) {
                auditSupervisorAction(
                    actionType = "SUPERVISOR_UNAUTHORIZED_ATTEMPT",
                    target = "USER_MANAGEMENT",
                    details = "Blocked Supervisor attempt to create Supervisor account '$supervisorName'.",
                    authorized = false
                )
            }
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can create Supervisor accounts.")
            return
        }
        viewModelScope.launch {
            val result = repository.addSupervisorAccount(session.user, supervisorName, pin)
            handleOperationResult(result)
        }
    }

    fun addStaffAndVehicle(
        staffName: String,
        vehicleName: String,
        pin: String
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can add new staff logins or vehicles.")
            return
        }
        viewModelScope.launch {
            val result = repository.addStaffAndVehicle(staffName, vehicleName, pin)
            handleOperationResult(result)
        }
    }

    fun createCategory(
        name: String,
        description: String = "",
        iconKey: String = "GAS_CYLINDER",
        categoryType: String = "INDUSTRIAL_REGULAR",
        isActive: Boolean = true
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can create category folders.")
            return
        }
        viewModelScope.launch {
            val result = repository.createCategory(
                name = name,
                description = description,
                iconKey = iconKey,
                categoryType = categoryType,
                isActive = isActive,
                actor = session.user
            )
            handleOperationResult(result)
        }
    }

    fun updateCategory(
        categoryId: Long,
        name: String,
        description: String,
        iconKey: String,
        categoryType: String,
        isActive: Boolean
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can edit category folders.")
            return
        }
        viewModelScope.launch {
            val result = repository.updateCategory(
                categoryId = categoryId,
                name = name,
                description = description,
                iconKey = iconKey,
                categoryType = categoryType,
                isActive = isActive,
                actor = session.user
            )
            handleOperationResult(result)
        }
    }

    fun toggleCategoryActive(category: ProductCategoryEntity) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can activate or deactivate categories.")
            return
        }
        viewModelScope.launch {
            val result = repository.toggleCategoryActive(category, session.user)
            handleOperationResult(result)
        }
    }

    fun deleteOrArchiveCategory(category: ProductCategoryEntity) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can delete or archive categories.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteOrArchiveCategory(category.id, session.user)
            handleOperationResult(result)
        }
    }

    fun reorderCategories(orderedCategoryIds: List<Long>) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can reorder category folders.")
            return
        }
        viewModelScope.launch {
            val result = repository.reorderCategories(orderedCategoryIds, session.user)
            handleOperationResult(result)
        }
    }

    fun moveCategoryOrder(categoryId: Long, delta: Int) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can reorder category folders.")
            return
        }
        val currentIds = categories.value.sortedWith(compareBy<ProductCategoryEntity> { it.sortOrder }.thenBy { it.id }).map { it.id }.toMutableList()
        val fromIdx = currentIds.indexOf(categoryId)
        if (fromIdx == -1) return
        val toIdx = (fromIdx + delta).coerceIn(0, currentIds.lastIndex)
        if (toIdx == fromIdx) return
        val moved = currentIds.removeAt(fromIdx)
        currentIds.add(toIdx, moved)
        reorderCategories(currentIds)
    }

    fun addProduct(
        category: ProductCategory,
        name: String,
        cylinderSizeKg: String = "",
        categoryId: Long = category.defaultCategoryId,
        unit: String = "Cylinder",
        description: String = "",
        iconKey: String = "CYLINDER",
        isActive: Boolean = true,
        unitType: ProductUnitType = ProductUnitType.fromRaw(unit)
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can add gas products.")
            return
        }
        viewModelScope.launch {
            val result = repository.addProduct(
                category = category,
                name = name,
                cylinderSizeKg = cylinderSizeKg,
                categoryId = categoryId,
                unit = unit,
                description = description,
                iconKey = iconKey,
                isActive = isActive,
                unitType = unitType,
                actor = session.user
            )
            handleOperationResult(result)
        }
    }

    fun updateProduct(
        productId: Long,
        category: ProductCategory,
        name: String,
        cylinderSizeKg: String,
        isActive: Boolean,
        categoryId: Long? = null,
        unit: String? = null,
        description: String? = null,
        iconKey: String? = null,
        unitType: ProductUnitType? = null
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can edit gas products.")
            return
        }
        viewModelScope.launch {
            val result = repository.updateProduct(
                productId = productId,
                category = category,
                name = name,
                cylinderSizeKg = cylinderSizeKg,
                isActive = isActive,
                actor = session.user,
                categoryId = categoryId,
                unit = unit,
                description = description,
                iconKey = iconKey,
                unitType = unitType
            )
            handleOperationResult(result)
        }
    }

    fun deleteOrDeactivateProduct(productId: Long) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can delete gas products.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteOrDeactivateProduct(productId, session.user)
            handleOperationResult(result)
        }
    }

    fun reorderProducts(orderedProductIds: List<Long>) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can reorder products.")
            return
        }
        viewModelScope.launch {
            val result = repository.reorderProducts(orderedProductIds, session.user)
            handleOperationResult(result)
        }
    }

    fun recordDifferentGasReturn(
        deliveredItems: List<CustomerExchangeItem>,
        returnedItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String,
        customerPhone: String,
        notes: String = "",
        submissionKey: String = java.util.UUID.randomUUID().toString(),
        returnedEmptyCompany: String = ""
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert("Read-Only Access", "Owner View cannot record cylinder returns.")
            return
        }
        val effectiveVehicleId = if (session.user.role == UserRole.STAFF) {
            session.assignedVehicle?.id
        } else {
            vehicleId
        }
        if (!inFlightReturnKeys.add(submissionKey)) {
            return
        }
        viewModelScope.launch {
            try {
                val result = repository.recordDifferentGasReturn(
                    businessDate = _selectedDate.value,
                    deliveredItems = deliveredItems,
                    returnedItems = returnedItems,
                    vehicleId = effectiveVehicleId,
                    actor = session.user,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    notes = notes,
                    submissionKey = submissionKey,
                    returnedEmptyCompany = returnedEmptyCompany
                )
                handleOperationResult(result)
            } finally {
                inFlightReturnKeys.remove(submissionKey)
            }
        }
    }

    fun updateDifferentGasReturn(
        recordId: Long,
        deliveredItems: List<CustomerExchangeItem>,
        returnedItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String,
        customerPhone: String,
        notes: String = "",
        returnedEmptyCompany: String = ""
    ) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert("Read-Only Access", "Owner View cannot edit gas exchanges.")
            return
        }
        val effectiveVehicleId = if (session.user.role == UserRole.STAFF) session.assignedVehicle?.id else vehicleId
        viewModelScope.launch {
            val result = repository.updateDifferentGasReturn(
                recordId = recordId,
                deliveredItems = deliveredItems,
                returnedItems = returnedItems,
                vehicleId = effectiveVehicleId,
                actor = session.user,
                customerName = customerName,
                customerPhone = customerPhone,
                notes = notes,
                returnedEmptyCompany = returnedEmptyCompany
            )
            handleOperationResult(result)
        }
    }

    fun deleteDifferentGasReturn(recordId: Long) {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _warningAlert.value = WarningAlert("Read-Only Access", "Owner View cannot delete gas exchanges.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteDifferentGasReturn(recordId, session.user)
            handleOperationResult(result)
        }
    }

    fun upsertAuthorizedMobile(
        phoneRaw: String,
        displayName: String,
        role: UserRole,
        staffUserId: Long?,
        allowedFeatures: Set<StaffFeaturePermission>,
        isActive: Boolean = true,
        isProtectedOwner: Boolean = false,
        mobileId: Long? = null,
        firstTimeRegEnabled: Boolean = true
    ) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can register or update authorized mobile access.")
            return
        }
        viewModelScope.launch {
            val result = repository.upsertAuthorizedMobile(
                phoneRaw = phoneRaw,
                displayName = displayName,
                role = role,
                staffUserId = staffUserId,
                allowedFeatures = allowedFeatures,
                isActive = isActive,
                isProtectedOwner = isProtectedOwner,
                actor = session.user,
                mobileId = mobileId,
                firstTimeRegEnabled = firstTimeRegEnabled
            )
            handleOperationResult(result)
        }
    }

    fun setStaffAccountActiveStatus(targetUserId: Long, isActive: Boolean) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can activate or deactivate accounts.")
            return
        }
        viewModelScope.launch {
            val result = repository.setUserActiveStatus(targetUserId, isActive, session.user)
            handleOperationResult(result)
        }
    }

    fun deleteAuthorizedMobile(mobileId: Long) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can remove authorized mobiles.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteAuthorizedMobile(mobileId, session.user)
            handleOperationResult(result)
        }
    }

    fun revokeRegisteredDevice(deviceId: String) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can revoke registered devices.")
            return
        }
        viewModelScope.launch {
            val result = repository.revokeDevice(deviceId, session.user)
            handleOperationResult(result)
        }
    }

    fun logoutAllRegisteredDevices() {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can sign out all devices.")
            return
        }
        viewModelScope.launch {
            val result = repository.logoutAllDevices(session.user)
            handleOperationResult(result)
        }
    }

    fun toggleProductActive(product: ProductEntity) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) return
        viewModelScope.launch {
            val result = repository.toggleProductActive(product)
            handleOperationResult(result)
        }
    }

    suspend fun exportBackupJson(): String = backupManager.exportBackupJson()

    fun restoreBackupJson(jsonText: String) {
        val session = _authSession.value ?: return
        if (session.user.role != UserRole.ADMIN) return
        viewModelScope.launch {
            val result = backupManager.restoreBackupJson(jsonText)
            if (result is OperationResult.Success) {
                cloudSync?.pushAllLocalDataToCloud()
            }
            handleOperationResult(result)
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearSuccessFeedback() {
        _successFeedbackMessage.value = null
    }

    private fun handleOperationResult(result: OperationResult) {
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                _successFeedbackMessage.value = result.message
                scheduleAutoDriveBackup()
            }
            is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert(result.title, result.message)
            is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Validation Warning", result.message)
        }
    }

    fun buildReportTable(
        reportType: ReportType,
        vehicleFilterId: Long? = null,
        purchaseDailyMode: Boolean = false,
        purchaseCompanyFilter: String? = null,
        exchangePeriod: ExchangePeriodFilter? = null,
        exchangeSection: ExchangeSectionFilter = ExchangeSectionFilter.ALL
    ): ReportTable {
        val date = _selectedDate.value
        val ym = _selectedYearMonth.value
        val actorName = _authSession.value?.user?.displayName ?: "Admin"
        val categoryById = categories.value.associateBy { it.id }
        fun liveCatName(product: ProductEntity): String =
            categoryById[product.categoryId]?.name ?: product.category.displayName
        fun liveCatShortOrName(product: ProductEntity): String {
            val cat = categoryById[product.categoryId]
            return if (cat != null && !cat.name.equals(product.category.displayName, ignoreCase = true)) {
                cat.name
            } else {
                product.category.shortCode
            }
        }
        fun liveCatSort(product: ProductEntity): Int =
            categoryById[product.categoryId]?.sortOrder ?: (product.category.sortOrder * 10)

        return when (reportType) {
            ReportType.DAILY_STORE -> {
                val rows = storeRows.value.sortedWith(
                    compareBy({ liveCatSort(it.product) }, { it.product.sortOrder }, { it.product.name })
                )
                ReportTable(
                    reportTitle = "Daily Store Report",
                    subtitle = "Business Date: $date",
                    generatedBy = actorName,
                    headers = listOf(
                        "Product", "Op.Full", "Pur.Full", "Inward", "Disp.Full",
                        "Bal.Full", "Op.Empty", "Pur.Empty", "Ret.Empty", "Disp.Empty", "Bal.Empty", "Damaged"
                    ),
                    rows = rows.map { r ->
                        val isCyl = r.product.isCylinderType
                        val fmt: (Int) -> String = { qty -> r.product.formatQuantityWithUnit(qty) }
                        listOf(
                            "${liveCatShortOrName(r.product)} - ${r.product.name}${if (!isCyl) " [${r.product.effectiveUnitLabel}]" else ""}",
                            fmt(r.openingFull),
                            fmt(r.fullPurchases),
                            fmt(r.fullReturns),
                            fmt(r.fullDispatch),
                            fmt(r.storeFullBalance),
                            if (isCyl) r.openingEmpty.toString() else "—",
                            if (isCyl) r.emptyPurchases.toString() else "—",
                            if (isCyl) r.emptyReturnsToStore.toString() else "—",
                            if (isCyl) r.emptyDispatch.toString() else "—",
                            if (isCyl) r.storeEmptyBalance.toString() else "—",
                            fmt(r.damagedBalance)
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        rows.sumOf { it.openingFull }.toString(),
                        rows.sumOf { it.fullPurchases }.toString(),
                        rows.sumOf { it.fullReturns }.toString(),
                        rows.sumOf { it.fullDispatch }.toString(),
                        rows.sumOf { it.storeFullBalance }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.openingEmpty }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.emptyPurchases }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.emptyReturnsToStore }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.emptyDispatch }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.storeEmptyBalance }.toString(),
                        rows.sumOf { it.damagedBalance }.toString()
                    )
                )
            }

            ReportType.DAILY_VEHICLE -> {
                val selectedVeh = vehicles.value.firstOrNull { it.id == vehicleFilterId }
                if (selectedVeh != null && vehicleFilterId == _selectedVehicleId.value) {
                    val vRows = selectedVehicleRows.value.sortedWith(
                        compareBy({ liveCatSort(it.product) }, { it.product.sortOrder }, { it.product.name })
                    )
                    ReportTable(
                        reportTitle = "Daily Vehicle Report — ${selectedVeh.name}",
                        subtitle = "Business Date: $date",
                        generatedBy = actorName,
                        headers = listOf(
                            "Product", "Old Full", "Recd", "Tot.Full", "Sales", "Full Bal",
                            "Old Emp", "Cust Emp", "Ret.Store", "Emp Bal"
                        ),
                        rows = vRows.map { r ->
                            val isCyl = r.product.isCylinderType
                            val fmt: (Int) -> String = { qty -> r.product.formatQuantityWithUnit(qty) }
                            listOf(
                                "${liveCatShortOrName(r.product)} - ${r.product.name}${if (!isCyl) " [${r.product.effectiveUnitLabel}]" else ""}",
                                fmt(r.oldFull),
                                fmt(r.fullReceived),
                                fmt(r.totalFull),
                                fmt(r.customerSales),
                                fmt(r.fullBalance),
                                if (isCyl) r.oldEmpty.toString() else "—",
                                if (isCyl) r.customerEmptyReceived.toString() else "—",
                                if (isCyl) r.emptyReturnedToStore.toString() else "—",
                                if (isCyl) r.emptyBalance.toString() else "—"
                            )
                        },
                        footerTotals = listOf(
                            "TOTAL",
                            vRows.sumOf { it.oldFull }.toString(),
                            vRows.sumOf { it.fullReceived }.toString(),
                            vRows.sumOf { it.totalFull }.toString(),
                            vRows.sumOf { it.customerSales }.toString(),
                            vRows.sumOf { it.fullBalance }.toString(),
                            vRows.sumOf { it.oldEmpty }.toString(),
                            vRows.sumOf { it.customerEmptyReceived }.toString(),
                            vRows.sumOf { it.emptyReturnedToStore }.toString(),
                            vRows.sumOf { it.emptyBalance }.toString()
                        )
                    )
                } else {
                    val overviews = dashboardSummary.value?.vehicleOverviews.orEmpty()
                    ReportTable(
                        reportTitle = "Daily Vehicle Summary Report (All Vehicles)",
                        subtitle = "Business Date: $date",
                        generatedBy = actorName,
                        headers = listOf(
                            "Vehicle", "Old Full", "Recd", "Tot.Full", "Sales", "Full Bal",
                            "Old Emp", "Cust Emp", "Ret.Store", "Emp Bal"
                        ),
                        rows = overviews.map { v ->
                            listOf(
                                v.vehicle.name,
                                v.totalOldFull.toString(),
                                v.totalFullReceived.toString(),
                                v.totalFull.toString(),
                                v.totalCustomerSales.toString(),
                                v.totalFullBalance.toString(),
                                v.totalOldEmpty.toString(),
                                v.totalCustomerEmptyReceived.toString(),
                                v.totalEmptyReturnedToStore.toString(),
                                v.totalEmptyBalance.toString()
                            )
                        },
                        footerTotals = listOf(
                            "TOTAL",
                            overviews.sumOf { it.totalOldFull }.toString(),
                            overviews.sumOf { it.totalFullReceived }.toString(),
                            overviews.sumOf { it.totalFull }.toString(),
                            overviews.sumOf { it.totalCustomerSales }.toString(),
                            overviews.sumOf { it.totalFullBalance }.toString(),
                            overviews.sumOf { it.totalOldEmpty }.toString(),
                            overviews.sumOf { it.totalCustomerEmptyReceived }.toString(),
                            overviews.sumOf { it.totalEmptyReturnedToStore }.toString(),
                            overviews.sumOf { it.totalEmptyBalance }.toString()
                        )
                    )
                }
            }

            ReportType.STAFF_PRODUCT_SALES -> {
                val selectedVeh = vehicles.value.firstOrNull { it.id == vehicleFilterId }
                val periodLabel = if (purchaseDailyMode) "Daily ($date)" else "Monthly ($ym)"
                val productMap = allProducts.value.associateBy { it.id }
                val vehicleMap = vehicles.value.associateBy { it.id }

                val relevantTxs = allTransactionDisplayItems.value.map { it.transaction }.filter { t ->
                    val periodMatch = if (purchaseDailyMode) {
                        t.businessDate == date
                    } else {
                        t.businessDate.startsWith(ym)
                    }
                    val vehMatch = t.vehicleId != null && (selectedVeh == null || t.vehicleId == selectedVeh.id)
                    periodMatch && vehMatch
                }

                data class StaffProdAgg(
                    var fullRecd: Int = 0,
                    var regSales: Int = 0,
                    var newCustSales: Int = 0,
                    var custEmpty: Int = 0,
                    var compRepl: Int = 0
                ) {
                    val totalSold: Int get() = regSales + newCustSales
                    val hasAny: Boolean get() = fullRecd > 0 || totalSold > 0 || custEmpty > 0 || compRepl > 0
                }

                val aggMap = linkedMapOf<Pair<Long, Long>, StaffProdAgg>()
                relevantTxs.forEach { t ->
                    val vId = t.vehicleId ?: return@forEach
                    val agg = aggMap.getOrPut(vId to t.productId) { StaffProdAgg() }
                    when (t.type) {
                        TransactionType.VEHICLE_FULL_RECEIVED -> agg.fullRecd += t.quantity
                        TransactionType.VEHICLE_CUSTOMER_SALE -> agg.regSales += t.quantity
                        TransactionType.VEHICLE_NEW_CUSTOMER_SALE -> agg.newCustSales += t.quantity
                        TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER -> agg.custEmpty += t.quantity
                        TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE -> agg.compRepl += t.quantity
                        else -> Unit
                    }
                }

                val sortedProducts = allProducts.value.sortedWith(
                    compareBy({ liveCatSort(it) }, { it.sortOrder }, { it.name })
                )

                var grandRecd = 0
                var grandReg = 0
                var grandNew = 0
                var grandSold = 0
                var grandEmp = 0
                var grandComp = 0

                if (selectedVeh != null) {
                    val productRows = sortedProducts.filter { p ->
                        p.isActive || (aggMap[selectedVeh.id to p.id]?.hasAny == true)
                    }.map { p ->
                        val a = aggMap[selectedVeh.id to p.id] ?: StaffProdAgg()
                        grandRecd += a.fullRecd
                        grandReg += a.regSales
                        grandNew += a.newCustSales
                        grandSold += a.totalSold
                        grandEmp += a.custEmpty
                        grandComp += a.compRepl
                        listOf(
                            liveCatName(p),
                            p.name,
                            a.fullRecd.toString(),
                            a.regSales.toString(),
                            a.newCustSales.toString(),
                            a.totalSold.toString(),
                            a.custEmpty.toString(),
                            a.compRepl.toString()
                        )
                    }
                    ReportTable(
                        reportTitle = "Staff Sales (Product-Wise) — ${selectedVeh.name}",
                        subtitle = "$periodLabel • Sold: $grandSold (Reg: $grandReg, New: $grandNew) | Empty: $grandEmp | Repl: $grandComp",
                        generatedBy = actorName,
                        headers = listOf(
                            "Category", "Product / Cylinder", "Full Recd", "Reg. Sales",
                            "New Cust", "Total Sold", "Cust Empty", "Comp. Repl"
                        ),
                        rows = productRows,
                        footerTotals = listOf(
                            "TOTAL",
                            "${productRows.size} Cylinders",
                            grandRecd.toString(),
                            grandReg.toString(),
                            grandNew.toString(),
                            grandSold.toString(),
                            grandEmp.toString(),
                            grandComp.toString()
                        )
                    )
                } else {
                    val allPairs = aggMap.entries
                        .filter { it.value.hasAny }
                        .sortedWith(
                            compareBy<Map.Entry<Pair<Long, Long>, StaffProdAgg>>(
                                { vehicleMap[it.key.first]?.name ?: "Vehicle #${it.key.first}" },
                                { productMap[it.key.second]?.let { p -> liveCatSort(p) } ?: Int.MAX_VALUE },
                                { productMap[it.key.second]?.sortOrder ?: Int.MAX_VALUE },
                                { productMap[it.key.second]?.name ?: "" }
                            )
                        )
                    val builtRows = allPairs.map { (key, a) ->
                        val vName = vehicleMap[key.first]?.name ?: "Vehicle #${key.first}"
                        val prod = productMap[key.second]
                        val prodLabel = if (prod != null) "${liveCatShortOrName(prod)} - ${prod.name}" else "Product #${key.second}"
                        grandRecd += a.fullRecd
                        grandReg += a.regSales
                        grandNew += a.newCustSales
                        grandSold += a.totalSold
                        grandEmp += a.custEmpty
                        grandComp += a.compRepl
                        listOf(
                            vName,
                            prodLabel,
                            a.fullRecd.toString(),
                            a.regSales.toString(),
                            a.newCustSales.toString(),
                            a.totalSold.toString(),
                            a.custEmpty.toString(),
                            a.compRepl.toString()
                        )
                    }
                    val displayRows = builtRows.ifEmpty {
                        listOf(listOf("No Staff Sales", "No entries in period", "0", "0", "0", "0", "0", "0"))
                    }
                    ReportTable(
                        reportTitle = "Staff Sales Report — Product / Cylinder Wise",
                        subtitle = "$periodLabel • All Staff • Sold: $grandSold (Reg: $grandReg, New: $grandNew) | Empty: $grandEmp",
                        generatedBy = actorName,
                        headers = listOf(
                            "Staff / Vehicle", "Product / Cylinder", "Full Recd", "Reg. Sales",
                            "New Cust", "Total Sold", "Cust Empty", "Comp. Repl"
                        ),
                        rows = displayRows,
                        footerTotals = listOf(
                            "TOTAL",
                            "${builtRows.size} Entries",
                            grandRecd.toString(),
                            grandReg.toString(),
                            grandNew.toString(),
                            grandSold.toString(),
                            grandEmp.toString(),
                            grandComp.toString()
                        )
                    )
                }
            }

            ReportType.PURCHASE_COMPANY_PRODUCT -> {
                val cleanCompanyFilter = purchaseCompanyFilter?.trim().orEmpty()
                val periodLabel = if (purchaseDailyMode) "Daily ($date)" else "Monthly ($ym)"
                val productMap = allProducts.value.associateBy { it.id }

                val purchaseTxs = allTransactionDisplayItems.value.map { it.transaction }.filter { t ->
                    val periodMatch = if (purchaseDailyMode) {
                        t.businessDate == date
                    } else {
                        t.businessDate.startsWith(ym)
                    }
                    val typeMatch = t.type == TransactionType.STORE_PURCHASE_FULL ||
                        t.type == TransactionType.STORE_PURCHASE_EMPTY ||
                        t.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE
                    val companyMatch = cleanCompanyFilter.isEmpty() ||
                        t.purchaseCompanyName.trim().equals(cleanCompanyFilter, ignoreCase = true)
                    periodMatch && typeMatch && companyMatch
                }

                data class PurchaseProdAgg(
                    var displayCompany: String,
                    var fullPur: Int = 0,
                    var emptyPur: Int = 0,
                    var compRepl: Int = 0,
                    var entries: Int = 0
                ) {
                    val totalCyl: Int get() = fullPur + emptyPur + compRepl
                }

                val aggMap = linkedMapOf<Pair<String, Long>, PurchaseProdAgg>()
                purchaseTxs.forEach { t ->
                    val companyDisplay = t.purchaseCompanyName.trim().ifBlank { "Unspecified Supplier" }
                    val key = companyDisplay.lowercase() to t.productId
                    val agg = aggMap.getOrPut(key) { PurchaseProdAgg(displayCompany = companyDisplay) }
                    agg.entries += 1
                    when (t.type) {
                        TransactionType.STORE_PURCHASE_FULL -> agg.fullPur += t.quantity
                        TransactionType.STORE_PURCHASE_EMPTY -> agg.emptyPur += t.quantity
                        TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE -> agg.compRepl += t.quantity
                        else -> Unit
                    }
                }

                val sortedEntries = aggMap.entries.sortedWith(
                    compareBy<Map.Entry<Pair<String, Long>, PurchaseProdAgg>>(
                        { it.value.displayCompany.lowercase() },
                        { productMap[it.key.second]?.category?.sortOrder ?: Int.MAX_VALUE },
                        { productMap[it.key.second]?.sortOrder ?: Int.MAX_VALUE },
                        { productMap[it.key.second]?.name ?: "" }
                    )
                )

                var grandFull = 0
                var grandEmpty = 0
                var grandComp = 0
                var grandTotal = 0
                var grandEntries = 0

                val builtRows = sortedEntries.map { (key, a) ->
                    val prod = productMap[key.second]
                    grandFull += a.fullPur
                    grandEmpty += a.emptyPur
                    grandComp += a.compRepl
                    grandTotal += a.totalCyl
                    grandEntries += a.entries
                    if (cleanCompanyFilter.isNotEmpty()) {
                        listOf(
                            prod?.category?.displayName ?: "GAS",
                            prod?.name ?: "Product #${key.second}",
                            a.fullPur.toString(),
                            a.emptyPur.toString(),
                            a.compRepl.toString(),
                            a.totalCyl.toString(),
                            a.entries.toString()
                        )
                    } else {
                        val prodLabel = if (prod != null) "${prod.category.shortCode} - ${prod.name}" else "Product #${key.second}"
                        listOf(
                            a.displayCompany,
                            prodLabel,
                            a.fullPur.toString(),
                            a.emptyPur.toString(),
                            a.compRepl.toString(),
                            a.totalCyl.toString(),
                            a.entries.toString()
                        )
                    }
                }

                val displayRows = builtRows.ifEmpty {
                    listOf(listOf("No Purchases", "No entries in period", "0", "0", "0", "0", "0"))
                }
                val companySuffix = if (cleanCompanyFilter.isNotEmpty()) " • $cleanCompanyFilter" else " • All Suppliers"
                val reportTitle = if (cleanCompanyFilter.isNotEmpty()) {
                    "Purchase Co. Product Report — $cleanCompanyFilter"
                } else {
                    "Purchase Company Report — Product / Cylinder Wise"
                }
                val headers = if (cleanCompanyFilter.isNotEmpty()) {
                    listOf("Category", "Product / Cylinder", "Full Pur", "Empty Pur", "Comp. Repl", "Total Cyl", "Entries")
                } else {
                    listOf("Purchase Company", "Product / Cylinder", "Full Pur", "Empty Pur", "Comp. Repl", "Total Cyl", "Entries")
                }

                ReportTable(
                    reportTitle = reportTitle,
                    subtitle = "$periodLabel$companySuffix • Full: $grandFull | Empty: $grandEmpty | Comp.Repl: $grandComp | Total: $grandTotal",
                    generatedBy = actorName,
                    headers = headers,
                    rows = displayRows,
                    footerTotals = listOf(
                        "TOTAL",
                        "${builtRows.size} Cylinders",
                        grandFull.toString(),
                        grandEmpty.toString(),
                        grandComp.toString(),
                        grandTotal.toString(),
                        grandEntries.toString()
                    )
                )
            }

            ReportType.MONTHLY_SALES -> {
                val rows = monthlySalesReport.value
                ReportTable(
                    reportTitle = "Monthly Sales Report",
                    subtitle = "Month: $ym",
                    generatedBy = actorName,
                    headers = listOf("Date", "Cylinders Sold", "Purchases", "Full Dispatched", "Empty Returned"),
                    rows = rows.map {
                        listOf(
                            it.date,
                            it.totalSold.toString(),
                            it.totalPurchases.toString(),
                            it.totalDispatch.toString(),
                            it.totalEmptyReturned.toString()
                        )
                    },
                    footerTotals = listOf(
                        "MONTH TOTAL",
                        rows.sumOf { it.totalSold }.toString(),
                        rows.sumOf { it.totalPurchases }.toString(),
                        rows.sumOf { it.totalDispatch }.toString(),
                        rows.sumOf { it.totalEmptyReturned }.toString()
                    )
                )
            }

            ReportType.PRODUCT_WISE_SALES -> {
                val rows = productWiseSales.value.sortedWith(
                    compareBy({ liveCatSort(it.product) }, { it.product.sortOrder }, { it.product.name })
                )
                ReportTable(
                    reportTitle = "Product-Wise Sales Report",
                    subtitle = "Month: $ym",
                    generatedBy = actorName,
                    headers = listOf("Category", "Product", "Sold / Qty Out", "Empty Collected"),
                    rows = rows.map {
                        listOf(
                            liveCatName(it.product),
                            if (it.product.isCylinderType) it.product.name else "${it.product.name} [${it.product.effectiveUnitLabel}]",
                            it.product.formatQuantityWithUnit(it.totalSold),
                            if (it.product.isCylinderType) it.emptyCollected.toString() else "—"
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${rows.size} Products",
                        rows.sumOf { it.totalSold }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.emptyCollected }.toString()
                    )
                )
            }

            ReportType.STAFF_WISE_SALES -> {
                if (purchaseDailyMode) {
                    val overviews = dashboardSummary.value?.vehicleOverviews.orEmpty()
                    ReportTable(
                        reportTitle = "Staff-Wise Sales Report (Daily)",
                        subtitle = "Business Date: $date",
                        generatedBy = actorName,
                        headers = listOf(
                            "Staff / Vehicle", "Full Recd", "Sales", "Cust Empty",
                            "Ret.Store", "Closing Full", "Closing Empty"
                        ),
                        rows = overviews.map {
                            listOf(
                                it.vehicle.name,
                                it.totalFullReceived.toString(),
                                it.totalCustomerSales.toString(),
                                it.totalCustomerEmptyReceived.toString(),
                                it.totalEmptyReturnedToStore.toString(),
                                it.totalFullBalance.toString(),
                                it.totalEmptyBalance.toString()
                            )
                        },
                        footerTotals = listOf(
                            "TOTAL",
                            overviews.sumOf { it.totalFullReceived }.toString(),
                            overviews.sumOf { it.totalCustomerSales }.toString(),
                            overviews.sumOf { it.totalCustomerEmptyReceived }.toString(),
                            overviews.sumOf { it.totalEmptyReturnedToStore }.toString(),
                            overviews.sumOf { it.totalFullBalance }.toString(),
                            overviews.sumOf { it.totalEmptyBalance }.toString()
                        )
                    )
                } else {
                    val rows = staffWiseSales.value
                    ReportTable(
                        reportTitle = "Staff-Wise Sales Report (Monthly)",
                        subtitle = "Month: $ym | Closing as of: $date",
                        generatedBy = actorName,
                        headers = listOf(
                            "Staff / Vehicle", "Full Recd", "Sales", "Cust Empty",
                            "Ret.Store", "Closing Full", "Closing Empty"
                        ),
                        rows = rows.map {
                            listOf(
                                it.vehicle.name,
                                it.totalFullReceived.toString(),
                                it.totalSold.toString(),
                                it.totalEmptyCollected.toString(),
                                it.totalEmptyReturned.toString(),
                                it.closingFullBalance.toString(),
                                it.closingEmptyBalance.toString()
                            )
                        },
                        footerTotals = listOf(
                            "TOTAL",
                            rows.sumOf { it.totalFullReceived }.toString(),
                            rows.sumOf { it.totalSold }.toString(),
                            rows.sumOf { it.totalEmptyCollected }.toString(),
                            rows.sumOf { it.totalEmptyReturned }.toString(),
                            rows.sumOf { it.closingFullBalance }.toString(),
                            rows.sumOf { it.closingEmptyBalance }.toString()
                        )
                    )
                }
            }

            ReportType.FULL_EMPTY_STOCK -> {
                val rows = companyStockReport.value.sortedWith(
                    compareBy({ liveCatSort(it.product) }, { it.product.sortOrder }, { it.product.name })
                )
                ReportTable(
                    reportTitle = "Full & Empty Stock Report",
                    subtitle = "As of Date: $date",
                    generatedBy = actorName,
                    headers = listOf(
                        "Category", "Product", "Store Qty/Full", "Vehicles Qty/Full",
                        "Total Qty/Full", "Store Empty", "Vehicles Empty", "Total Empty"
                    ),
                    rows = rows.map {
                        val isCyl = it.product.isCylinderType
                        val fmt: (Int) -> String = { q -> it.product.formatQuantityWithUnit(q) }
                        listOf(
                            liveCatName(it.product),
                            if (isCyl) it.product.name else "${it.product.name} [${it.product.effectiveUnitLabel}]",
                            fmt(it.storeFull),
                            fmt(it.vehiclesFull),
                            fmt(it.totalFull),
                            if (isCyl) it.storeEmpty.toString() else "—",
                            if (isCyl) it.vehiclesEmpty.toString() else "—",
                            if (isCyl) it.totalEmpty.toString() else "—"
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${rows.size} Items",
                        rows.sumOf { it.storeFull }.toString(),
                        rows.sumOf { it.vehiclesFull }.toString(),
                        rows.sumOf { it.totalFull }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.storeEmpty }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.vehiclesEmpty }.toString(),
                        rows.filter { it.product.isCylinderType }.sumOf { it.totalEmpty }.toString()
                    )
                )
            }

            ReportType.PURCHASE_REGISTER -> {
                val cleanCompanyFilter = purchaseCompanyFilter?.trim().orEmpty()
                val purchaseItems = allTransactionDisplayItems.value.filter { item ->
                    val t = item.transaction
                    val periodMatch = if (purchaseDailyMode) {
                        t.businessDate == date
                    } else {
                        t.businessDate.startsWith(ym)
                    }
                    val typeMatch = t.type == TransactionType.STORE_PURCHASE_FULL ||
                        t.type == TransactionType.STORE_PURCHASE_EMPTY ||
                        t.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE
                    val companyMatch = cleanCompanyFilter.isEmpty() ||
                        t.purchaseCompanyName.trim().equals(cleanCompanyFilter, ignoreCase = true)
                    periodMatch && typeMatch && companyMatch
                }.sortedByDescending { it.transaction.businessDate }

                val totalFullPur = purchaseItems
                    .filter { it.transaction.type == TransactionType.STORE_PURCHASE_FULL }
                    .sumOf { it.transaction.quantity }
                val totalEmptyPur = purchaseItems
                    .filter { it.transaction.type == TransactionType.STORE_PURCHASE_EMPTY }
                    .sumOf { it.transaction.quantity }
                val totalCompRepl = purchaseItems
                    .filter { it.transaction.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE }
                    .sumOf { it.transaction.quantity }

                val periodLabel = if (purchaseDailyMode) "Daily ($date)" else "Monthly ($ym)"
                val companySuffix = if (cleanCompanyFilter.isNotEmpty()) " • $cleanCompanyFilter" else ""

                ReportTable(
                    reportTitle = "Purchase & Complaint Report ($periodLabel)",
                    subtitle = "$periodLabel$companySuffix • Full: $totalFullPur | Empty: $totalEmptyPur | Comp.Repl: $totalCompRepl",
                    generatedBy = actorName,
                    headers = listOf("Company Name", "Date", "Entry Type", "Product", "Qty", "Entered By", "Notes"),
                    rows = purchaseItems.map { item ->
                        val t = item.transaction
                        val typeLabel = when (t.type) {
                            TransactionType.STORE_PURCHASE_FULL -> "Full Pur"
                            TransactionType.STORE_PURCHASE_EMPTY -> "Empty Pur"
                            TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE -> "Comp.Repl"
                            else -> t.type.label
                        }
                        listOf(
                            t.purchaseCompanyName.ifBlank { "Unspecified Supplier" },
                            t.businessDate,
                            typeLabel,
                            "${item.productCategory.shortCode} - ${item.productName}",
                            t.quantity.toString(),
                            t.staffName,
                            t.notes
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${purchaseItems.size} Entries",
                        "F:$totalFullPur E:$totalEmptyPur",
                        "Repl:$totalCompRepl",
                        (totalFullPur + totalEmptyPur + totalCompRepl).toString(),
                        "",
                        ""
                    )
                )
            }

            ReportType.CUSTOMER_PENDING -> {
                val pendingRows = allCustomerPendingRows.value.let { list ->
                    if (vehicleFilterId != null) {
                        list.filter { it.primaryVehicleId == vehicleFilterId }
                    } else {
                        list
                    }
                }
                ReportTable(
                    reportTitle = "Customer Empty Pending Balance",
                    subtitle = "As of: $date • Total Pending Empty: ${pendingRows.sumOf { it.pendingEmptyBalance }}",
                    generatedBy = actorName,
                    headers = listOf("Customer Name", "Vehicle", "Full Sold", "+Added", "Emp Recd", "Pending Bal", "Last Date"),
                    rows = pendingRows.map { r ->
                        listOf(
                            r.customerName,
                            r.primaryVehicleName,
                            r.fullSold.toString(),
                            r.manualPendingAdded.toString(),
                            r.emptyCollected.toString(),
                            r.pendingEmptyBalance.toString(),
                            r.lastActivityDate
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${pendingRows.size} Cust",
                        pendingRows.sumOf { it.fullSold }.toString(),
                        pendingRows.sumOf { it.manualPendingAdded }.toString(),
                        pendingRows.sumOf { it.emptyCollected }.toString(),
                        pendingRows.sumOf { it.pendingEmptyBalance }.toString(),
                        ""
                    )
                )
            }

            ReportType.STAFF_WORK_HOURS -> {
                val staffUsers = users.value.filter { it.role == UserRole.STAFF && it.isActive }
                val vehicleByStaff = vehicles.value.associateBy { it.staffUserId }
                val attendanceByStaff = selectedDateAttendance.value.associateBy { it.staffId }
                var totalBreakMins = 0L
                var totalWorkMins = 0L
                val rows = staffUsers.map { staff ->
                    val att = attendanceByStaff[staff.id]
                    val vehName = att?.vehicleName?.ifBlank { null }
                        ?: vehicleByStaff[staff.id]?.name
                        ?: "—"
                    val breakMins = att?.breakDurationMinutes() ?: 0L
                    val workMins = att?.netWorkMinutes() ?: 0L
                    totalBreakMins += breakMins
                    totalWorkMins += workMins
                    listOf(
                        staff.displayName,
                        vehName,
                        formatClockTime(att?.dutyStartMs ?: 0L),
                        formatClockTime(att?.lunchOutMs ?: 0L),
                        formatClockTime(att?.lunchInMs ?: 0L),
                        formatClockTime(att?.dutyCloseMs ?: 0L),
                        if (breakMins > 0L) formatMinutesAsHours(breakMins) else "0h 00m",
                        if (workMins > 0L) formatMinutesAsHours(workMins) else "0h 00m",
                        att?.statusLabel() ?: "Not Punched In"
                    )
                }
                val activeCount = attendanceByStaff.values.count { it.dutyStartMs > 0L }
                ReportTable(
                    reportTitle = "Staff Daily Work Hours Report",
                    subtitle = "Business Date: $date • Punched In: $activeCount / ${staffUsers.size} • Admin & Owner Only",
                    generatedBy = actorName,
                    headers = listOf(
                        "Staff", "Vehicle", "Morning In", "Lunch Out",
                        "Break In", "Duty Close", "Break", "Work Hrs", "Status"
                    ),
                    rows = rows.ifEmpty {
                        listOf(listOf("No Staff", "—", "—", "—", "—", "—", "0h 00m", "0h 00m", "—"))
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${staffUsers.size} Staff",
                        "$activeCount Active",
                        "",
                        "",
                        "",
                        formatMinutesAsHours(totalBreakMins),
                        formatMinutesAsHours(totalWorkMins),
                        ""
                    )
                )
            }

            ReportType.LPG_EXCHANGE_REPORT -> {
                val selectedVeh = vehicles.value.firstOrNull { it.id == vehicleFilterId }
                val effectivePeriod = exchangePeriod ?: if (purchaseDailyMode) ExchangePeriodFilter.DAILY else ExchangePeriodFilter.MONTHLY
                val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val anchorDateObj = runCatching { isoFmt.parse(date) }.getOrNull() ?: Date()
                val weekStartIso = isoFmt.format(Date(anchorDateObj.time - 6L * 24L * 60L * 60L * 1000L))
                val periodLabel = when (effectivePeriod) {
                    ExchangePeriodFilter.DAILY -> "Daily ($date)"
                    ExchangePeriodFilter.WEEKLY -> "Weekly ($weekStartIso to $date)"
                    ExchangePeriodFilter.MONTHLY -> "Monthly ($ym)"
                }
                val productById = allProducts.value.associateBy { it.id }

                fun recordCategories(rec: DifferentGasReturnEntity): Set<ProductCategory> {
                    val cats = mutableSetOf<ProductCategory>()
                    fun parseJson(json: String) {
                        runCatching {
                            val arr = org.json.JSONArray(json)
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                val pid = obj.optLong("productId", 0L)
                                val p = productById[pid]
                                if (p != null) {
                                    cats.add(p.category)
                                } else {
                                    val cName = obj.optString("categoryName", "")
                                    when {
                                        cName.contains("48 CFT", ignoreCase = true) || cName.contains("Small", ignoreCase = true) -> cats.add(ProductCategory.SMALL_48_CFT)
                                        cName.contains("Cutting", ignoreCase = true) || cName.contains("MCG", ignoreCase = true) -> cats.add(ProductCategory.MCG_CUTTING_GAS)
                                        cName.contains("LPG", ignoreCase = true) || cName.contains("Cooking", ignoreCase = true) -> cats.add(ProductCategory.COOKING_GAS)
                                        cName.isNotBlank() -> cats.add(ProductCategory.INDUSTRIAL_GAS)
                                    }
                                }
                            }
                        }
                    }
                    parseJson(rec.deliveredItemsJson)
                    parseJson(rec.returnedItemsJson)
                    return cats
                }

                val filtered = differentGasReturns.value.filter { rec ->
                    val periodMatch = when (effectivePeriod) {
                        ExchangePeriodFilter.DAILY -> rec.businessDate == date
                        ExchangePeriodFilter.WEEKLY -> rec.businessDate in weekStartIso..date
                        ExchangePeriodFilter.MONTHLY -> rec.businessDate.startsWith(ym)
                    }
                    val vehMatch = selectedVeh == null || rec.vehicleId == selectedVeh.id
                    val cats = recordCategories(rec)
                    val sectionMatch = when (exchangeSection) {
                        ExchangeSectionFilter.ALL -> true
                        ExchangeSectionFilter.LPG -> ProductCategory.COOKING_GAS in cats
                        ExchangeSectionFilter.INDUSTRIAL_REGULAR -> ProductCategory.INDUSTRIAL_GAS in cats
                        ExchangeSectionFilter.SMALL_48_CFT -> ProductCategory.SMALL_48_CFT in cats
                        ExchangeSectionFilter.CUTTING_GAS -> ProductCategory.MCG_CUTTING_GAS in cats
                        ExchangeSectionFilter.ARAB_GAS_RETURNS -> rec.returnedEmptyCompany.equals("Arab Gas", ignoreCase = true)
                        ExchangeSectionFilter.EMIRATES_GAS_RETURNS -> rec.returnedEmptyCompany.equals("Emirates Gas", ignoreCase = true)
                    }
                    periodMatch && vehMatch && sectionMatch
                }
                val arabReturnsQty = filtered
                    .filter { it.returnedEmptyCompany.equals("Arab Gas", ignoreCase = true) }
                    .sumOf { it.totalReturnedQty }
                val emiratesReturnsQty = filtered
                    .filter { it.returnedEmptyCompany.equals("Emirates Gas", ignoreCase = true) }
                    .sumOf { it.totalReturnedQty }
                val timeFmt = SimpleDateFormat("dd MMM HH:mm", Locale.US)
                ReportTable(
                    reportTitle = "LPG & Industrial Gas Exchange Empty — ${exchangeSection.label}",
                    subtitle = "$periodLabel • ${selectedVeh?.name ?: "All Vehicles & Store"} • Arab Gas Empty: $arabReturnsQty | Emirates Gas Empty: $emiratesReturnsQty",
                    generatedBy = actorName,
                    headers = listOf(
                        "Date/Time", "Customer", "Staff", "Vehicle", "Delivered Full", "Empty Co.", "Returned Empty", "Del Qty", "Ret Qty", "Notes"
                    ),
                    rows = filtered.map { rec ->
                        listOf(
                            "${rec.businessDate} (${timeFmt.format(Date(rec.timestamp))})",
                            if (rec.customerPhone.isNotBlank()) "${rec.customerName} (${rec.customerPhone})" else rec.customerName,
                            rec.staffName,
                            rec.vehicleName ?: "Main Store",
                            rec.deliveredSummary,
                            rec.returnedEmptyCompany.ifBlank { "—" },
                            rec.returnedSummary,
                            rec.totalDeliveredQty.toString(),
                            rec.totalReturnedQty.toString(),
                            rec.notes.ifBlank { "—" }
                        )
                    }.ifEmpty {
                        listOf(listOf("No Exchanges", "—", "—", "—", "—", "—", "—", "0", "0", "—"))
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${filtered.size} Entries",
                        "",
                        "",
                        "",
                        "A:$arabReturnsQty E:$emiratesReturnsQty",
                        "",
                        filtered.sumOf { it.totalDeliveredQty }.toString(),
                        filtered.sumOf { it.totalReturnedQty }.toString(),
                        ""
                    )
                )
            }

            ReportType.QR_SCAN_HISTORY -> {
                val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                val qrLogs = qrScanLogs.value
                val staffBatches = staffQrBatches.value
                val storeBatches = adminStoreOpBatches.value.filter { it.scannedQrCount > 0 }
                val rows = buildList {
                    qrLogs.forEach { log ->
                        add(
                            listOf(
                                timeFmt.format(Date(log.timestampMs)),
                                log.qrCodeId,
                                log.operationTitle,
                                log.actorName,
                                log.counterpartyName.ifBlank { log.afterStatus },
                                log.notes.ifBlank { log.stockMovementSummary.ifBlank { "Verified" } }
                            )
                        )
                    }
                    staffBatches.forEach { b ->
                        add(
                            listOf(
                                timeFmt.format(Date(b.timestampMs)),
                                b.batchKey,
                                b.operationType,
                                b.staffName,
                                b.vehicleName.ifBlank { "Store" },
                                "${b.totalProducts} prod / ${b.totalQuantity} qty (${b.syncStatus})"
                            )
                        )
                    }
                    storeBatches.forEach { b ->
                        add(
                            listOf(
                                timeFmt.format(Date(b.timestampMs)),
                                b.referenceNumber,
                                b.parsedOperationType.title,
                                b.actorName,
                                "${b.sourceLabel} -> ${b.destinationLabel}",
                                "${b.scannedQrCount} QR | ${b.totalFullQty}F / ${b.totalEmptyQty}E"
                            )
                        )
                    }
                }
                ReportTable(
                    reportTitle = "QR Scan History Report",
                    subtitle = "Date: $date • Live QR & Barcode scans across Store, Exchange & Vehicles",
                    generatedBy = actorName,
                    headers = listOf("Timestamp", "QR / Ref", "Operation", "User", "Location", "Details"),
                    rows = rows.ifEmpty {
                        listOf(listOf(date, "—", "No QR Scans", "—", "—", "—"))
                    },
                    footerTotals = listOf("TOTAL", "${rows.size} Records", "", "", "", "")
                )
            }

            ReportType.VEHICLE_TRANSFER_REPORT -> {
                val isManualMode = adminManualSales.operatingMode.value == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
                if (isManualMode) {
                    val mTransfers = manualVehicleTransfers.value.filter { !it.isDeleted }
                    val mRows = mTransfers.map { tr ->
                        listOf(
                            tr.businessDate,
                            tr.transferRef,
                            tr.sourceVehicleName,
                            tr.destVehicleName,
                            tr.fullQty.toString(),
                            tr.emptyQty.toString(),
                            tr.createdByAdminName,
                            "MANUAL"
                        )
                    }
                    ReportTable(
                        reportTitle = "Manual Vehicle Transfer Report",
                        subtitle = "Date: $date • Manual Ledger Vehicle-to-Vehicle Transfers Only",
                        generatedBy = actorName,
                        headers = listOf("Date", "Reference", "From", "To", "Full", "Empty", "Admin", "Mode"),
                        rows = mRows.ifEmpty {
                            listOf(listOf(date, "—", "No Manual Transfers", "—", "0", "0", "—", "MANUAL"))
                        },
                        footerTotals = listOf(
                            "TOTAL",
                            "${mRows.size} Transfers",
                            "",
                            "",
                            mTransfers.sumOf { it.fullQty }.toString(),
                            mTransfers.sumOf { it.emptyQty }.toString(),
                            "",
                            ""
                        )
                    )
                } else {
                    val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                    val vTransfers = vehicleQrTransfers.value
                    val storeVehBatches = adminStoreOpBatches.value.filter {
                        it.parsedOperationType == com.example.data.local.AdminStoreOpType.STORE_TO_VEHICLE_TRANSFER ||
                            it.parsedOperationType == com.example.data.local.AdminStoreOpType.VEHICLE_TO_STORE_TRANSFER
                    }
                    val rows = buildList {
                        vTransfers.forEach { tr ->
                            add(
                                listOf(
                                    timeFmt.format(Date(tr.timestampMs)),
                                    tr.referenceNumber,
                                    tr.fromVehicleName,
                                    tr.toVehicleName,
                                    tr.totalFromFullSent.toString(),
                                    tr.totalFromEmptyReceived.toString(),
                                    tr.staffName,
                                    tr.syncStatus
                                )
                            )
                        }
                        storeVehBatches.forEach { b ->
                            add(
                                listOf(
                                    timeFmt.format(Date(b.timestampMs)),
                                    b.referenceNumber,
                                    b.sourceLabel,
                                    b.destinationLabel,
                                    b.totalFullQty.toString(),
                                    b.totalEmptyQty.toString(),
                                    b.actorName,
                                    b.syncStatus
                                )
                            )
                        }
                    }
                    val totalFull = vTransfers.sumOf { it.totalFromFullSent } + storeVehBatches.sumOf { it.totalFullQty }
                    val totalEmpty = vTransfers.sumOf { it.totalFromEmptyReceived } + storeVehBatches.sumOf { it.totalEmptyQty }
                    ReportTable(
                        reportTitle = "QR Vehicle Transfer Report",
                        subtitle = "Date: $date • QR Vehicle-to-Vehicle & Store-to-Vehicle Atomic Transfers",
                        generatedBy = actorName,
                        headers = listOf("Timestamp", "Reference", "From", "To", "Full", "Empty", "Actor", "Sync"),
                        rows = rows.ifEmpty {
                            listOf(listOf(date, "—", "No Transfers", "—", "0", "0", "—", "—"))
                        },
                        footerTotals = listOf("TOTAL", "${rows.size} Transfers", "", "", totalFull.toString(), totalEmpty.toString(), "", "")
                    )
                }
            }

            ReportType.MANUAL_ENTRY_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildManualEntryAndTripsTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    actorName = actorName,
                    trips = manualTrips.value,
                    transfers = manualVehicleTransfers.value,
                    exchanges = manualCustomerExchanges.value,
                    dailyAuditLogs = dailyManualAuditLogs.value,
                    legacyManualLogs = manualStockAuditLogs.value
                )
            }

            ReportType.VEHICLE_EMPTY_RETURNS -> {
                val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                val batches = vehicleEmptyReturnBatches.value
                val rows = batches.map { b ->
                    listOf(
                        timeFmt.format(Date(b.submittedAtMs)),
                        b.referenceNumber,
                        b.vehicleName,
                        "${b.staffName} (#${b.staffId})",
                        b.productSummary,
                        b.brandSummary,
                        b.totalScannedQty.toString(),
                        b.acceptedQty.toString(),
                        b.pendingQty.toString(),
                        b.rejectedQty.toString(),
                        if (b.adminReceiverName.isNotBlank()) "${b.adminReceiverName} (#${b.adminReceiverId ?: 0})" else "Pending",
                        b.parsedStatus.label
                    )
                }
                ReportTable(
                    reportTitle = "Vehicle to Store – Empty Cylinder Returns Report",
                    subtitle = "Date: $date • Vehicle-wise & Staff-wise Empty Returns, Pending Queue & Admin Store Confirmations",
                    generatedBy = actorName,
                    headers = listOf(
                        "Submitted", "Ref #", "Vehicle", "Staff (ID)", "Products", "Brands",
                        "Submitted", "Accepted", "Pending", "Rejected", "Admin Receiver", "Status"
                    ),
                    rows = rows.ifEmpty {
                        listOf(listOf(date, "—", "No Returns", "—", "—", "—", "0", "0", "0", "0", "—", "—"))
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "${batches.size} Batches",
                        "",
                        "",
                        "",
                        "",
                        batches.sumOf { it.totalScannedQty }.toString(),
                        batches.sumOf { it.acceptedQty }.toString(),
                        batches.sumOf { it.pendingQty }.toString(),
                        batches.sumOf { it.rejectedQty }.toString(),
                        "",
                        ""
                    )
                )
            }

            ReportType.MANUAL_PURCHASE_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildManualPurchaseReportTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    companyFilter = purchaseCompanyFilter,
                    actorName = actorName,
                    purchases = manualPurchases.value
                )
            }

            ReportType.MANUAL_PENDING_FIFO_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildManualPendingFifoReportTable(
                    date = date,
                    actorName = actorName,
                    vehicleFilterId = vehicleFilterId,
                    pendings = manualCustomerPendings.value,
                    clearances = manualPendingClearances.value
                )
            }

            ReportType.MANUAL_CLOSING_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildManualClosingReportTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    vehicleFilterId = vehicleFilterId,
                    actorName = actorName,
                    closings = manualFinalClosings.value
                )
            }

            ReportType.MANUAL_QUARANTINE_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildManualQuarantineReportTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    actorName = actorName,
                    quarantineRows = manualQuarantineStock.value,
                    complaints = manualComplaints.value
                )
            }

            ReportType.STAFF_TRIP_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildStaffTripReportTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    vehicleFilterId = vehicleFilterId,
                    actorName = actorName,
                    trips = manualTrips.value
                )
            }

            ReportType.DAILY_EMPTY_COLLECTION_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildDailyEmptyCollectionReportTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    vehicleFilterId = vehicleFilterId,
                    actorName = actorName,
                    collections = manualOldEmptyCollections.value
                )
            }

            ReportType.CROSS_CATEGORY_EXCHANGE_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildCrossCategoryExchangeReportTable(
                    date = date,
                    yearMonth = ym,
                    dailyMode = purchaseDailyMode,
                    vehicleFilterId = vehicleFilterId,
                    actorName = actorName,
                    exchanges = manualCustomerExchanges.value
                )
            }

            ReportType.COMPLAINT_PENDING_REPORT -> {
                com.example.export.ManualReportTableBuilder.buildComplaintPendingReportTable(
                    date = date,
                    actorName = actorName,
                    vehicleFilterId = vehicleFilterId,
                    vehicleComplaintStock = manualVehicleComplaintStock.value,
                    complaints = manualComplaints.value
                )
            }
        }
    }

    fun checkForAppUpdateIfDue(force: Boolean = false) {
        if (_appUpdateState.value.isChecking) return
        viewModelScope.launch {
            try {
                val persistedLastCheck = withContext(Dispatchers.IO) {
                    runCatching { sessionPreferences?.getLastAutoUpdateCheckMs() }.getOrNull() ?: 0L
                }
                val effectiveLastCheck = maxOf(_appUpdateState.value.lastCheckedAtMs, persistedLastCheck)
                if (force || AppUpdateManager.shouldAutoCheck(effectiveLastCheck)) {
                    checkForAppUpdate(silent = true)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w("AppViewModel", "Auto update check skipped due to error", t)
            }
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_appUpdateState.value.isChecking) return
        viewModelScope.launch {
            _appUpdateState.value = _appUpdateState.value.copy(
                isChecking = true,
                errorMessage = null
            )
            try {
                val currentState = _appUpdateState.value
                val res = appUpdateManager.checkForUpdate(
                    currentVersionName = currentState.currentVersion,
                    currentVersionCode = currentState.currentVersionCode
                )
                val nowMs = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    runCatching { sessionPreferences?.saveLastAutoUpdateCheckMs(nowMs) }
                }
                when (res) {
                    is AppUpdateCheckResult.Success -> {
                        val prev = _appUpdateState.value
                        val releaseChanged = res.latestVersion != prev.latestVersion ||
                            res.latestVersionCode != prev.latestVersionCode
                        val newStatus = if (res.isUpdateAvailable) {
                            AppUpdateStatus.UPDATE_AVAILABLE
                        } else {
                            AppUpdateStatus.UP_TO_DATE
                        }
                        val updatedState = prev.copy(
                            currentVersion = res.currentVersion,
                            currentVersionCode = res.currentVersionCode,
                            latestVersion = res.latestVersion,
                            latestVersionCode = res.latestVersionCode,
                            releaseTitle = res.releaseTitle,
                            releaseNotes = res.releaseNotes,
                            publishedAt = res.publishedAt,
                            downloadUrl = res.downloadUrl,
                            sha256AssetUrl = res.sha256AssetUrl,
                            apkSha256 = res.apkSha256,
                            expectedCertSha256 = res.expectedCertSha256,
                            isMandatoryRelease = res.isMandatoryRelease,
                            releasePageUrl = res.releasePageUrl,
                            apkSizeMb = res.apkSizeMb,
                            isChecking = false,
                            status = newStatus,
                            errorMessage = null,
                            lastCheckedAtMs = nowMs,
                            bannerDismissed = if (res.isUpdateAvailable) false else prev.bannerDismissed,
                            downloadStage = if (releaseChanged) AppDownloadStage.IDLE else prev.downloadStage,
                            downloadProgressPct = if (releaseChanged) 0 else prev.downloadProgressPct,
                            downloadedBytes = if (releaseChanged) 0L else prev.downloadedBytes,
                            totalBytes = if (releaseChanged) 0L else prev.totalBytes,
                            verifiedApkPath = if (releaseChanged) null else prev.verifiedApkPath,
                            verifiedSha256 = if (releaseChanged) "" else prev.verifiedSha256,
                            verifiedSignerSha256 = if (releaseChanged) "" else prev.verifiedSignerSha256,
                            downloadErrorMessage = if (releaseChanged) null else prev.downloadErrorMessage
                        )
                        _appUpdateState.value = updatedState

                        val shouldCreateAlert = res.isUpdateAvailable &&
                            (updatedState.adminPolicy.notificationsEnabled || updatedState.isMandatoryEffective)
                        if (shouldCreateAlert) {
                            val lastNotifiedCode = withContext(Dispatchers.IO) {
                                runCatching { sessionPreferences?.getLastNotifiedUpdateVersionCode() }.getOrNull() ?: 0
                            }
                            val versionTagCode = res.latestVersionCode
                            val alreadyNotifiedSameCode = versionTagCode > 0 && lastNotifiedCode == versionTagCode
                            if (!alreadyNotifiedSameCode) {
                                val safeVer = res.latestVersion.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "latest" }
                                val dateSuffix = res.publishedAt.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                val notesPreview = res.releaseNotes.lineSequence()
                                    .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                                    ?.trim()
                                    ?.take(110)
                                    .orEmpty()
                                runCatching {
                                    repository.createAppNotification(
                                        AppNotificationEntity(
                                            remoteId = "sys_update_$safeVer",
                                            targetScope = NotificationTargetScope.ALL.name,
                                            targetStaffId = 0L,
                                            category = NotificationCategory.SYSTEM_UPDATE.name,
                                            title = if (updatedState.isMandatoryEffective) {
                                                "Mandatory Update v${res.latestVersion}$dateSuffix"
                                            } else {
                                                "System Update v${res.latestVersion} Available$dateSuffix"
                                            },
                                            message = if (notesPreview.isNotBlank()) {
                                                "$notesPreview — Tap Update Now to install."
                                            } else {
                                                "A newer version of C&A GAS (v${res.latestVersion}) is ready. Tap Update Now to install."
                                            },
                                            isUrgent = true,
                                            isRead = false,
                                            createdAtMs = nowMs
                                        )
                                    )
                                }
                                if (versionTagCode > 0) {
                                    withContext(Dispatchers.IO) {
                                        runCatching { sessionPreferences?.saveLastNotifiedUpdateVersionCode(versionTagCode) }
                                    }
                                }
                            }
                        }
                        if (!silent) {
                            _snackbarMessage.value = if (res.isUpdateAvailable) {
                                "New version v${res.latestVersion} is available!"
                            } else {
                                "C&A GAS v${res.currentVersion} is up to date."
                            }
                        }
                    }
                    is AppUpdateCheckResult.Error -> {
                        _appUpdateState.value = _appUpdateState.value.copy(
                            isChecking = false,
                            status = if (silent && _appUpdateState.value.status != AppUpdateStatus.IDLE) {
                                _appUpdateState.value.status
                            } else {
                                AppUpdateStatus.ERROR
                            },
                            errorMessage = if (silent) null else res.message,
                            lastCheckedAtMs = nowMs
                        )
                    }
                }
            } catch (ce: CancellationException) {
                _appUpdateState.value = _appUpdateState.value.copy(isChecking = false)
                throw ce
            } catch (t: Throwable) {
                Log.w("AppViewModel", "Unexpected error while checking for updates", t)
                _appUpdateState.value = _appUpdateState.value.copy(
                    isChecking = false,
                    status = if (silent && _appUpdateState.value.status != AppUpdateStatus.IDLE) {
                        _appUpdateState.value.status
                    } else {
                        AppUpdateStatus.ERROR
                    },
                    errorMessage = if (silent) null else (t.message ?: "Unable to check for updates.")
                )
            }
        }
    }

    fun dismissAppUpdateBanner() {
        if (_appUpdateState.value.isMandatoryEffective) return
        _appUpdateState.value = _appUpdateState.value.copy(bannerDismissed = true)
    }

    fun downloadAndVerifyAppUpdate() {
        val current = _appUpdateState.value
        if (current.downloadStage == AppDownloadStage.DOWNLOADING ||
            current.downloadStage == AppDownloadStage.VERIFYING
        ) {
            return
        }
        val ctx = appContext
        if (ctx == null) {
            _appUpdateState.value = current.copy(
                downloadStage = AppDownloadStage.DOWNLOAD_ERROR,
                downloadErrorMessage = "Application context unavailable for update download."
            )
            return
        }

        viewModelScope.launch {
            _appUpdateState.value = _appUpdateState.value.copy(
                downloadStage = AppDownloadStage.DOWNLOADING,
                downloadProgressPct = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                verifiedApkPath = null,
                verifiedSha256 = "",
                verifiedSignerSha256 = "",
                downloadErrorMessage = null
            )

            val result = appUpdateManager.downloadAndVerifyApk(
                context = ctx,
                downloadUrl = current.downloadUrl,
                sha256AssetUrl = current.sha256AssetUrl,
                expectedApkSha256Hint = current.apkSha256,
                expectedCertSha256Hint = current.expectedCertSha256,
                currentVersionCode = current.currentVersionCode,
                onProgress = { dl, total, pct ->
                    val latest = _appUpdateState.value
                    val nextStage = if (pct >= 100 && total > 0L) {
                        AppDownloadStage.VERIFYING
                    } else {
                        AppDownloadStage.DOWNLOADING
                    }
                    _appUpdateState.value = latest.copy(
                        downloadStage = nextStage,
                        downloadedBytes = dl,
                        totalBytes = total,
                        downloadProgressPct = pct
                    )
                }
            )

            when (result) {
                is AppDownloadVerifyResult.Ready -> {
                    val canInstallNow = ApkInstallSecurity.canRequestPackageInstalls(ctx)
                    _appUpdateState.value = _appUpdateState.value.copy(
                        downloadStage = if (canInstallNow) {
                            AppDownloadStage.READY_TO_INSTALL
                        } else {
                            AppDownloadStage.NEEDS_INSTALL_PERMISSION
                        },
                        downloadProgressPct = 100,
                        verifiedApkPath = result.apkFile.absolutePath,
                        verifiedSha256 = result.sha256Hex,
                        verifiedSignerSha256 = result.signerSha256Hex,
                        downloadErrorMessage = null
                    )
                    _snackbarMessage.value = "APK verified (SHA-256 & trusted certificate matched)."
                }
                is AppDownloadVerifyResult.Failed -> {
                    _appUpdateState.value = _appUpdateState.value.copy(
                        downloadStage = if (result.isSecurityFailure) {
                            AppDownloadStage.VERIFICATION_FAILED
                        } else {
                            AppDownloadStage.DOWNLOAD_ERROR
                        },
                        verifiedApkPath = null,
                        downloadErrorMessage = result.message
                    )
                    _warningAlert.value = WarningAlert(
                        title = if (result.isSecurityFailure) "Security Verification Failed" else "Download Failed",
                        message = result.message
                    )
                }
            }
        }
    }

    fun installVerifiedAppUpdate() {
        val ctx = appContext ?: return
        val path = _appUpdateState.value.verifiedApkPath
        if (path.isNullOrBlank()) {
            _warningAlert.value = WarningAlert(
                title = "Update Not Ready",
                message = "Download and verify the signed APK before installing."
            )
            return
        }
        val apkFile = java.io.File(path)
        when (val launchRes = ApkInstallSecurity.launchPackageInstaller(ctx, apkFile)) {
            is InstallLaunchResult.Launched -> {
                _appUpdateState.value = _appUpdateState.value.copy(
                    downloadStage = AppDownloadStage.INSTALLING,
                    downloadErrorMessage = null
                )
            }
            is InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                _appUpdateState.value = _appUpdateState.value.copy(
                    downloadStage = AppDownloadStage.NEEDS_INSTALL_PERMISSION
                )
                runCatching { ctx.startActivity(launchRes.settingsIntent) }
            }
            is InstallLaunchResult.Failed -> {
                _appUpdateState.value = _appUpdateState.value.copy(
                    downloadStage = AppDownloadStage.DOWNLOAD_ERROR,
                    downloadErrorMessage = launchRes.reason
                )
                _warningAlert.value = WarningAlert("Installer Error", launchRes.reason)
            }
        }
    }

    fun openUnknownSourcesPermissionSettings() {
        val ctx = appContext ?: return
        runCatching {
            ctx.startActivity(ApkInstallSecurity.buildManageUnknownSourcesIntent(ctx))
        }.onFailure {
            _snackbarMessage.value = "Open Android Settings > Apps > Special app access > Install unknown apps."
        }
    }

    fun refreshInstallPermissionAfterSettingsReturn() {
        val ctx = appContext ?: return
        val st = _appUpdateState.value
        if (st.downloadStage == AppDownloadStage.NEEDS_INSTALL_PERMISSION &&
            !st.verifiedApkPath.isNullOrBlank() &&
            ApkInstallSecurity.canRequestPackageInstalls(ctx)
        ) {
            _appUpdateState.value = st.copy(downloadStage = AppDownloadStage.READY_TO_INSTALL)
        }
    }

    fun updateAdminUpdatePolicy(policy: AdminUpdatePolicy): OperationResult {
        val actor = _authSession.value?.user
        if (actor?.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert(
                title = "Admin Only",
                message = "Only Admin can configure system update controls."
            )
            return OperationResult.ValidationError("Only Admin can configure system update controls.")
        }
        val sanitized = policy.copy(
            minSupportedVersionCode = policy.minSupportedVersionCode.coerceAtLeast(0)
        )
        _appUpdateState.value = _appUpdateState.value.copy(adminPolicy = sanitized)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                sessionPreferences?.saveAdminUpdatePolicy(sanitized)
            }
            _snackbarMessage.value = "System Update controls saved."
        }
        return OperationResult.Success("System Update controls saved.")
    }

    fun addSupplier(
        companyName: String,
        contactPerson: String = "",
        mobileNumber: String = "",
        whatsAppNumber: String = "",
        email: String = "",
        address: String = "",
        trnVatNumber: String = "",
        notes: String = "",
        onCreated: (com.example.data.local.SupplierEntity) -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can create suppliers.")
            return
        }
        viewModelScope.launch {
            val (res, saved) = repository.addSupplier(
                companyName = companyName,
                contactPerson = contactPerson,
                mobileNumber = mobileNumber,
                whatsAppNumber = whatsAppNumber,
                email = email,
                address = address,
                trnVatNumber = trnVatNumber,
                notes = notes,
                actor = actor
            )
            when (res) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    saved?.let { onCreated(it) }
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
            }
        }
    }

    fun updateSupplier(
        supplierId: Long,
        companyName: String,
        contactPerson: String,
        mobileNumber: String,
        whatsAppNumber: String,
        email: String,
        address: String,
        trnVatNumber: String,
        notes: String,
        isActive: Boolean
    ) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can edit supplier details.")
            return
        }
        viewModelScope.launch {
            when (
                val res = repository.updateSupplier(
                    supplierId = supplierId,
                    companyName = companyName,
                    contactPerson = contactPerson,
                    mobileNumber = mobileNumber,
                    whatsAppNumber = whatsAppNumber,
                    email = email,
                    address = address,
                    trnVatNumber = trnVatNumber,
                    notes = notes,
                    isActive = isActive,
                    actor = actor
                )
            ) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
            }
        }
    }

    fun toggleSupplierActive(supplierId: Long, isActive: Boolean) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can update supplier status.")
            return
        }
        viewModelScope.launch {
            when (val res = repository.toggleSupplierActive(supplierId, isActive, actor)) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
            }
        }
    }

    fun deleteOrArchiveSupplier(supplierId: Long) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can delete or archive suppliers.")
            return
        }
        viewModelScope.launch {
            when (val res = repository.deleteOrArchiveSupplier(supplierId, actor)) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Supplier Master", res.message)
            }
        }
    }

    fun saveReportFolderOrder(orderedFolderKeys: List<String>) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can customize report folder order.")
            return
        }
        viewModelScope.launch {
            when (val res = repository.saveReportFolderOrder(orderedFolderKeys, actor)) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Report Folders", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Report Folders", res.message)
            }
        }
    }

    fun addCustomReportFolder(
        title: String,
        subtitle: String,
        reportType: ReportType
    ) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can add report folders.")
            return
        }
        viewModelScope.launch {
            val (res, _) = repository.addCustomReportFolder(
                title = title,
                subtitle = subtitle,
                reportType = reportType,
                actor = actor
            )
            when (res) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Report Folders", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Report Folders", res.message)
            }
        }
    }

    fun updateReportFolder(
        folderKey: String,
        title: String,
        subtitle: String,
        isVisible: Boolean
    ) {
        val actor = _authSession.value?.user
        if (actor == null) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can edit, hide, or restore report folders.")
            return
        }
        viewModelScope.launch {
            when (
                val res = repository.updateReportFolder(
                    folderKey = folderKey,
                    title = title,
                    subtitle = subtitle,
                    isVisible = isVisible,
                    actor = actor
                )
            ) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("Report Folders", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Report Folders", res.message)
            }
        }
    }

    // =========================================================================
    // SEPARATE QR SCAN SYSTEM (ONE PERMANENT QR PER PHYSICAL CYLINDER)
    // =========================================================================

    suspend fun lookupQrCylinder(rawCode: String): CylinderQrEntity? =
        repository.qrCoordinator.lookupCylinder(rawCode)

    suspend fun getQrCylinderHistory(qrCodeId: String): List<CylinderQrScanLogEntity> =
        repository.qrCoordinator.getCylinderHistoryOnce(qrCodeId)

    suspend fun generateNextQrCodeId(product: ProductEntity): String =
        repository.qrCoordinator.generateNextQrCodeId(product)

    suspend fun previewQrScan(
        rawQrCodeId: String,
        operation: QrOperationCategory,
        selectedVehicleId: Long?,
        targetVehicleId: Long?,
        exchangeProductId: Long?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String
    ): Pair<QrScanPreviewResult?, String?> {
        val session = _authSession.value
            ?: return null to "Please log in first."
        return repository.qrCoordinator.previewQrScan(
            rawQrCodeId = rawQrCodeId,
            operation = operation,
            actor = session.user,
            staffPermissions = currentStaffPermissions.value,
            assignedVehicleId = session.assignedVehicle?.id,
            selectedVehicleId = selectedVehicleId,
            targetVehicleId = targetVehicleId,
            exchangeProductId = exchangeProductId,
            exchangeMode = exchangeMode,
            adjustmentMode = adjustmentMode,
            customerName = customerName,
            supplierName = supplierName
        )
    }

    fun registerPermanentQrCylinder(
        rawQrCodeId: String,
        companyName: String,
        productId: Long,
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String = "",
        onRegistered: (String) -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        if (actor == null || actor.role != UserRole.ADMIN) {
            _warningAlert.value = WarningAlert("Admin Only", "Only Admin can register permanent cylinder QR stickers.")
            return
        }
        viewModelScope.launch {
            when (
                val res = repository.qrCoordinator.registerPermanentCylinder(
                    actor = actor,
                    rawQrCodeId = rawQrCodeId,
                    companyName = companyName,
                    productId = productId,
                    initialFillStatus = initialFillStatus,
                    initialLocationType = initialLocationType,
                    initialVehicleId = initialVehicleId,
                    supplierOrCustomerName = supplierOrCustomerName,
                    businessDate = _selectedDate.value
                )
            ) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    _successFeedbackMessage.value = res.message
                    scheduleAutoDriveBackup()
                    onRegistered(com.example.data.repository.QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId))
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("QR Registration", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("QR Registration", res.message)
            }
        }
    }

    fun confirmQrScanOperation(
        scanSessionKey: String,
        rawQrCodeId: String,
        operation: QrOperationCategory,
        selectedVehicleId: Long?,
        targetVehicleId: Long?,
        exchangeProductId: Long?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String,
        returnedEmptyCompany: String = "",
        notes: String = "",
        onConfirmed: () -> Unit = {}
    ) {
        val session = _authSession.value
        if (session == null || session.user.role.isReadOnlyRole || session.user.role == UserRole.GUEST) {
            _warningAlert.value = WarningAlert("Read-Only Account", "Owner View / Guest accounts cannot scan or modify stock.")
            return
        }
        viewModelScope.launch {
            when (
                val res = repository.qrCoordinator.confirmQrOperation(
                    scanSessionKey = scanSessionKey,
                    businessDate = _selectedDate.value,
                    rawQrCodeId = rawQrCodeId,
                    operation = operation,
                    actor = session.user,
                    staffPermissions = currentStaffPermissions.value,
                    assignedVehicleId = session.assignedVehicle?.id,
                    selectedVehicleId = selectedVehicleId,
                    targetVehicleId = targetVehicleId,
                    exchangeProductId = exchangeProductId,
                    exchangeMode = exchangeMode,
                    adjustmentMode = adjustmentMode,
                    customerName = customerName,
                    supplierName = supplierName,
                    returnedEmptyCompany = returnedEmptyCompany,
                    notes = notes
                )
            ) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    _successFeedbackMessage.value = res.message
                    scheduleAutoDriveBackup()
                    onConfirmed()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("QR Scan Blocked", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("Insufficient Stock", res.message)
            }
        }
    }

    /**
     * Admin-only direct QR cylinder linking inside the normal QR Scan workflow.
     * Enforces Admin-only permission and duplicate QR rejection on the backend.
     */
    fun linkUnlinkedCylinderQr(
        rawQrCodeId: String,
        productId: Long,
        companyName: String,
        cylinderSize: String = "",
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String = "",
        onResult: (OperationResult) -> Unit = {}
    ) {
        val actor = _authSession.value?.user
        if (actor == null) {
            val err = OperationResult.ValidationError("Please sign in as Admin to link cylinder QR codes.")
            _warningAlert.value = WarningAlert("Admin Required", err.message)
            onResult(err)
            return
        }
        viewModelScope.launch {
            val res = repository.qrCoordinator.linkUnlinkedCylinderQr(
                actor = actor,
                rawQrCodeId = rawQrCodeId,
                productId = productId,
                companyName = companyName,
                cylinderSize = cylinderSize,
                initialFillStatus = initialFillStatus,
                initialLocationType = initialLocationType,
                initialVehicleId = initialVehicleId,
                supplierOrCustomerName = supplierOrCustomerName,
                businessDate = _selectedDate.value
            )
            when (res) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = res.message
                    _successFeedbackMessage.value = res.message
                    scheduleAutoDriveBackup()
                }
                is OperationResult.ValidationError -> _warningAlert.value = WarningAlert("QR Linking", res.message)
                is OperationResult.InsufficientStock -> _warningAlert.value = WarningAlert("QR Linking", res.message)
            }
            onResult(res)
        }
    }

    // =========================================================================
    // ADMIN-ONLY VEHICLE OPERATIONS (QUICK CYLINDER ENTRIES) — PIN AUTH & EXEC
    // =========================================================================

    private var _verifiedVehicleOpsAdminPin: String? = null
    private val _verifiedVehicleOpsAdminName = MutableStateFlow<String?>(null)
    val verifiedVehicleOpsAdminName: StateFlow<String?> = _verifiedVehicleOpsAdminName.asStateFlow()

    fun lockVehicleOpsAdminSession() {
        _verifiedVehicleOpsAdminPin = null
        _verifiedVehicleOpsAdminName.value = null
    }

    fun authorizeVehicleOpsWithAdminPin(
        adminPin: String,
        actionLabel: String = "Vehicle Operations",
        onResult: (Boolean, String) -> Unit
    ) {
        val session = _authSession.value
        if (session == null) {
            onResult(false, "Please sign in first.")
            return
        }
        if (session.user.role.isReadOnlyRole || session.user.role == UserRole.GUEST) {
            onResult(false, "Owner View / Guest accounts are strictly read-only.")
            return
        }
        viewModelScope.launch {
            val (admin, err) = repository.verifyAdminPinForVehicleOps(
                adminPin = adminPin,
                actionLabel = actionLabel,
                requestedByActor = session.user
            )
            if (admin != null) {
                _verifiedVehicleOpsAdminPin = adminPin.trim()
                _verifiedVehicleOpsAdminName.value = admin.displayName
                _snackbarMessage.value = "Admin PIN verified (${admin.displayName}) for Vehicle Operations."
                onResult(true, "Admin ${admin.displayName} verified.")
            } else {
                onResult(false, err ?: "Invalid Admin PIN.")
            }
        }
    }

    fun verifyVehicleExchangeHistoryAccess(
        adminPinOverride: String? = null,
        onResult: (Boolean, String) -> Unit
    ) {
        val session = _authSession.value
        if (session == null) {
            onResult(false, "Please sign in first.")
            return
        }
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        viewModelScope.launch {
            val res = repository.verifyVehicleExchangeHistoryAccess(
                actor = session.user,
                adminPin = effectivePin
            )
            when (res) {
                is OperationResult.Success -> onResult(true, res.message)
                is OperationResult.ValidationError -> {
                    _warningAlert.value = WarningAlert("Admin Only", res.message)
                    onResult(false, res.message)
                }
                is OperationResult.InsufficientStock -> {
                    _warningAlert.value = WarningAlert("Admin Only", res.message)
                    onResult(false, res.message)
                }
            }
        }
    }

    fun executeAdminVehicleQuickTransaction(
        type: TransactionType,
        productId: Long,
        vehicleId: Long?,
        quantity: Int,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        emptyCollectedNow: Int = 0,
        adminPinOverride: String? = null
    ) {
        val session = _authSession.value ?: return
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        viewModelScope.launch {
            val result = repository.executeAdminVehicleQuickTransaction(
                businessDate = _selectedDate.value,
                type = type,
                productId = productId,
                vehicleId = vehicleId,
                actor = session.user,
                quantity = quantity,
                notes = notes,
                purchaseCompanyName = purchaseCompanyName,
                customerName = customerName,
                emptyCollectedNow = emptyCollectedNow,
                adminPin = effectivePin
            )
            handleOperationResult(result)
        }
    }

    fun executeAdminVehicleQuickBatchTransactions(
        type: TransactionType,
        items: List<BatchProductEntry>,
        vehicleId: Long?,
        notes: String = "",
        purchaseCompanyName: String = "",
        customerName: String = "",
        adminPinOverride: String? = null
    ) {
        val session = _authSession.value ?: return
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        viewModelScope.launch {
            val result = repository.executeAdminVehicleQuickBatchTransactions(
                businessDate = _selectedDate.value,
                type = type,
                items = items,
                vehicleId = vehicleId,
                actor = session.user,
                notes = notes,
                purchaseCompanyName = purchaseCompanyName,
                customerName = customerName,
                adminPin = effectivePin
            )
            handleOperationResult(result)
        }
    }

    fun executeAdminVehicleQuickCustomerChange(
        mode: CustomerChangeMode,
        returnedProductId: Long,
        givenProductId: Long?,
        vehicleId: Long?,
        quantity: Int,
        customerName: String = "",
        notes: String = "",
        adminPinOverride: String? = null
    ) {
        val session = _authSession.value ?: return
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        viewModelScope.launch {
            val result = repository.executeAdminVehicleQuickCustomerChange(
                businessDate = _selectedDate.value,
                mode = mode,
                returnedProductId = returnedProductId,
                givenProductId = givenProductId,
                vehicleId = vehicleId,
                actor = session.user,
                quantity = quantity,
                customerName = customerName,
                notes = notes,
                adminPin = effectivePin
            )
            handleOperationResult(result)
        }
    }

    fun executeAdminVehicleQuickMultiCustomerChange(
        mode: CustomerChangeMode,
        returnedItems: List<CustomerExchangeItem>,
        givenItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String = "",
        notes: String = "",
        adminPinOverride: String? = null
    ) {
        val session = _authSession.value ?: return
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        viewModelScope.launch {
            val result = repository.executeAdminVehicleQuickMultiCustomerChange(
                businessDate = _selectedDate.value,
                mode = mode,
                returnedItems = returnedItems,
                givenItems = givenItems,
                vehicleId = vehicleId,
                actor = session.user,
                customerName = customerName,
                notes = notes,
                adminPin = effectivePin
            )
            handleOperationResult(result)
        }
    }

    fun executeAdminVehicleQuickGasExchange(
        deliveredItems: List<CustomerExchangeItem>,
        returnedItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String,
        customerPhone: String,
        notes: String = "",
        submissionKey: String = java.util.UUID.randomUUID().toString(),
        returnedEmptyCompany: String = "",
        adminPinOverride: String? = null
    ) {
        val session = _authSession.value ?: return
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        if (!inFlightReturnKeys.add(submissionKey)) return
        viewModelScope.launch {
            try {
                val result = repository.executeAdminVehicleQuickGasExchange(
                    businessDate = _selectedDate.value,
                    deliveredItems = deliveredItems,
                    returnedItems = returnedItems,
                    vehicleId = vehicleId,
                    actor = session.user,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    notes = notes,
                    submissionKey = submissionKey,
                    returnedEmptyCompany = returnedEmptyCompany,
                    adminPin = effectivePin
                )
                handleOperationResult(result)
            } finally {
                inFlightReturnKeys.remove(submissionKey)
            }
        }
    }

    fun executeAdminVehicleQuickTransfer(
        sourceVehicleId: Long,
        targetVehicleId: Long,
        productId: Long,
        fullQuantity: Int,
        emptyQuantity: Int,
        notes: String = "",
        extraFullQuantity: Int = 0,
        extraEmptyQuantity: Int = 0,
        adminPinOverride: String? = null
    ) {
        val session = _authSession.value ?: return
        val effectivePin = adminPinOverride ?: _verifiedVehicleOpsAdminPin
        viewModelScope.launch {
            val result = repository.executeAdminVehicleQuickTransfer(
                businessDate = _selectedDate.value,
                sourceVehicleId = sourceVehicleId,
                targetVehicleId = targetVehicleId,
                productId = productId,
                fullQuantity = fullQuantity,
                emptyQuantity = emptyQuantity,
                actor = session.user,
                notes = notes,
                extraFullQuantity = extraFullQuantity,
                extraEmptyQuantity = extraEmptyQuantity,
                adminPin = effectivePin
            )
            handleOperationResult(result)
        }
    }

    // -------------------------------------------------------------------------
    // C&A GAS Simple Staff Smart QR System (v9.3.0)
    // -------------------------------------------------------------------------

    suspend fun resolveStaffQrProduct(
        rawQr: String
    ): Pair<com.example.data.local.StaffQrScannedProductInfo?, String?> {
        val vehicleId = _authSession.value?.assignedVehicle?.id
        return repository.staffQrBatchCoordinator.resolveProductFromQr(rawQr, vehicleId)
    }

    fun commitStaffQrBatch(
        operationType: com.example.data.local.StaffQrOperationType,
        items: List<com.example.data.local.StaffQrBatchDraftItem>,
        targetVehicleId: Long?,
        customerName: String,
        customerPhone: String,
        lpgReturnCompany: String,
        notes: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val session = _authSession.value
        if (session == null) {
            onResult(false, "Please sign in first.")
            return
        }
        viewModelScope.launch {
            val result = repository.staffQrBatchCoordinator.commitStaffQrBatch(
                businessDate = _selectedDate.value,
                operationType = operationType,
                items = items,
                actor = session.user,
                assignedVehicleId = session.assignedVehicle?.id,
                targetVehicleId = targetVehicleId,
                customerName = customerName,
                customerPhone = customerPhone,
                lpgReturnCompany = lpgReturnCompany,
                notes = notes
            )
            when (result) {
                is OperationResult.Success -> {
                    _snackbarMessage.value = result.message
                    onResult(true, result.message)
                    cloudSync?.syncPendingLocalTransactions()
                }
                is OperationResult.ValidationError -> {
                    _warningAlert.value = WarningAlert("QR Batch Entry Blocked", result.message)
                    onResult(false, result.message)
                }
                is OperationResult.InsufficientStock -> {
                    _warningAlert.value = WarningAlert("Insufficient Stock", result.message)
                    onResult(false, result.message)
                }
            }
        }
    }

    fun syncPendingStaffQrBatches() {
        val session = _authSession.value ?: return
        if (session.user.role.isReadOnlyRole) {
            _snackbarMessage.value = "Owner View is read-only."
            return
        }
        viewModelScope.launch {
            val sync = cloudSync
            if (sync == null) {
                _snackbarMessage.value = "Saved offline. Cloud sync will run when workspace is connected."
                return@launch
            }
            val result = sync.syncPendingLocalTransactions()
            result.onSuccess { count ->
                _snackbarMessage.value = if (count > 0) {
                    "Synced $count queued record(s) to cloud."
                } else {
                    "All QR batches and stock transactions are up to date."
                }
            }.onFailure { err ->
                _snackbarMessage.value = "Offline queue retained: ${err.localizedMessage ?: "retry when online"}"
            }
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // v9.4.0 SMART QR VEHICLE-TO-VEHICLE CYLINDER TRANSFER
    // ═════════════════════════════════════════════════════════════════════════

    suspend fun resolveVehicleTransferQr(
        rawQr: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        activeLeg: com.example.data.local.VehicleTransferScanLeg,
        existingScans: List<com.example.data.local.VehicleQrScannedCylinder>
    ): Pair<com.example.data.local.VehicleQrScannedCylinder?, String?> {
        return repository.vehicleQrTransferCoordinator.resolveQrForTransfer(
            rawQrInput = rawQr,
            fromVehicleId = fromVehicleId,
            toVehicleId = toVehicleId,
            activeLeg = activeLeg,
            existingScans = existingScans
        )
    }

    suspend fun commitVehicleQrTransfer(
        fromVehicleId: Long,
        toVehicleId: Long,
        lines: List<com.example.data.local.VehicleTransferProductLine>,
        entryMode: com.example.data.local.VehicleTransferEntryMode,
        scannedQrCount: Int,
        notes: String,
        allowAdminNegativeOverride: Boolean,
        overrideReason: String
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in before saving a Vehicle Stock Transfer.")
        val result = repository.vehicleQrTransferCoordinator.commitVehicleTransfer(
            businessDate = _selectedDate.value,
            fromVehicleId = fromVehicleId,
            toVehicleId = toVehicleId,
            lines = lines,
            actor = session.user,
            entryMode = entryMode,
            scannedQrCount = scannedQrCount,
            notes = notes,
            allowAdminNegativeOverride = allowAdminNegativeOverride,
            overrideReason = overrideReason
        )
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch {
                    cloudSync?.syncPendingLocalTransactions()
                }
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert("Insufficient Vehicle Stock", result.message)
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Vehicle Transfer Blocked", result.message)
            }
        }
        return result
    }

    suspend fun recordAdminVehicleTransferCorrection(
        originalRef: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        lines: List<com.example.data.local.VehicleTransferProductLine>,
        reason: String,
        allowNegativeOverride: Boolean
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in as Admin.")
        val result = repository.vehicleQrTransferCoordinator.recordAdminTransferCorrection(
            businessDate = _selectedDate.value,
            originalReferenceNumber = originalRef,
            fromVehicleId = fromVehicleId,
            toVehicleId = toVehicleId,
            adjustmentLines = lines,
            actor = session.user,
            correctionReason = reason,
            allowAdminNegativeOverride = allowNegativeOverride
        )
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch {
                    cloudSync?.syncPendingLocalTransactions()
                }
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert("Insufficient Vehicle Stock", result.message)
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Correction Blocked", result.message)
            }
        }
        return result
    }

    suspend fun syncPendingVehicleQrTransfersNow(): String {
        val session = _authSession.value ?: return "Sign in required to sync."
        if (session.user.role.isReadOnlyRole) return "Owner View is read-only."
        val sync = cloudSync ?: return "Saved offline. Cloud sync runs automatically when workspace is connected."
        val result = sync.syncPendingLocalTransactions()
        return result.fold(
            onSuccess = { count ->
                val msg = if (count > 0) {
                    "Synced $count queued record(s) to cloud."
                } else {
                    "All Vehicle Stock Transfers are synced."
                }
                _snackbarMessage.value = msg
                msg
            },
            onFailure = { err ->
                val msg = "Sync failed (queued offline): ${err.localizedMessage ?: "retry when online"}"
                _snackbarMessage.value = msg
                msg
            }
        )
    }

    // =========================================================================
    // v9.5.0: ADMIN STORE OPERATIONS & PASSWORD-VERIFIED STAFF MANUAL ACCESS
    // =========================================================================

    val adminStoreOpBatches: StateFlow<List<com.example.data.local.AdminStoreOpBatchEntity>> =
        repository.adminStoreOpBatchesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    // =========================================================================
    // VEHICLE -> STORE EMPTY CYLINDER RETURN (v9.6.0)
    // =========================================================================

    val vehicleEmptyReturnBatches: StateFlow<List<com.example.data.local.VehicleEmptyReturnBatchEntity>> =
        repository.vehicleEmptyReturnBatchesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val vehicleEmptyReturnItems: StateFlow<List<com.example.data.local.VehicleEmptyReturnItemEntity>> =
        repository.vehicleEmptyReturnItemsFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    suspend fun resolveQrForVehicleEmptyReturn(
        rawQrInput: String,
        vehicleId: Long,
        existingScans: List<com.example.data.local.VehicleEmptyReturnScanDraft>,
        returnKind: com.example.data.local.VehicleReturnKind = com.example.data.local.VehicleReturnKind.EMPTY
    ): Pair<com.example.data.local.VehicleEmptyReturnScanDraft?, String?> {
        val session = _authSession.value
            ?: return null to "Please sign in first."
        return withContext(Dispatchers.IO) {
            repository.vehicleEmptyReturnCoordinator.resolveCylinderQrForReturn(
                rawQrInput = rawQrInput,
                vehicleId = vehicleId,
                existingScans = existingScans,
                actor = session.user,
                returnKind = returnKind
            )
        }
    }

    suspend fun submitVehicleEmptyReturn(
        vehicleId: Long,
        scannedItems: List<com.example.data.local.VehicleEmptyReturnScanDraft>,
        notes: String = "",
        returnKind: com.example.data.local.VehicleReturnKind = com.example.data.local.VehicleReturnKind.EMPTY
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in first.")
        val result = withContext(Dispatchers.IO) {
            repository.vehicleEmptyReturnCoordinator.submitVehicleReturn(
                actor = session.user,
                vehicleId = vehicleId,
                assignedVehicleIdForStaff = session.assignedVehicle?.id,
                scannedItems = scannedItems,
                returnKind = returnKind,
                businessDate = _selectedDate.value,
                notes = notes
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Return Blocked", result.message)
            }
        }
        return result
    }

    suspend fun submitAdminManualVehicleEmptyReturn(
        vehicleId: Long,
        productId: Long,
        brandName: String,
        quantity: Int,
        notes: String = ""
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.vehicleEmptyReturnCoordinator.submitAdminManualEmptyReturn(
                actor = session.user,
                vehicleId = vehicleId,
                productId = productId,
                brandName = brandName,
                quantity = quantity,
                businessDate = _selectedDate.value,
                notes = notes
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Manual Empty Return Blocked", result.message)
            }
        }
        return result
    }

    suspend fun verifyVehicleEmptyReturnCylinderQr(
        returnKey: String,
        rawQrInput: String
    ): Pair<Boolean, String> {
        val session = _authSession.value
            ?: return false to "Please sign in as Admin first."
        return withContext(Dispatchers.IO) {
            repository.vehicleEmptyReturnCoordinator.verifyReturnedCylinderByAdminQrScan(
                actor = session.user,
                returnKey = returnKey,
                rawQrInput = rawQrInput
            )
        }
    }

    suspend fun confirmVehicleEmptyReturnStoreReceive(
        returnKey: String,
        acceptedItemIds: Set<Long>,
        rejectedIncorrectItemIds: Set<Long> = emptySet(),
        rejectedDamagedItemIds: Set<Long> = emptySet(),
        rejectionReason: String = ""
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.vehicleEmptyReturnCoordinator.confirmStoreReceive(
                actor = session.user,
                returnKey = returnKey,
                acceptedItemIds = acceptedItemIds,
                rejectedIncorrectItemIds = rejectedIncorrectItemIds,
                rejectedDamagedItemIds = rejectedDamagedItemIds,
                rejectionReason = rejectionReason,
                businessDate = _selectedDate.value
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Store Confirmation Blocked", result.message)
            }
        }
        return result
    }

    suspend fun resolveQrForAdminStoreOp(
        rawCode: String,
        operationType: com.example.data.local.AdminStoreOpType,
        vehicleId: Long?,
        existingLines: List<com.example.data.local.AdminStoreOpLineItem>
    ): Pair<com.example.data.local.AdminStoreOpLineItem?, String?> {
        return withContext(Dispatchers.IO) {
            repository.adminStoreOpsCoordinator.resolveQrOrBarcodeForStoreOp(
                rawCode = rawCode,
                operationType = operationType,
                vehicleId = vehicleId,
                existingLines = existingLines,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun commitAdminStoreOpBatch(
        operationType: com.example.data.local.AdminStoreOpType,
        items: List<com.example.data.local.AdminStoreOpLineItem>,
        vehicleId: Long? = null,
        partyName: String = "",
        notes: String = ""
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.adminStoreOpsCoordinator.commitStoreOperationBatch(
                actor = session.user,
                operationType = operationType,
                businessDate = _selectedDate.value,
                items = items,
                vehicleId = vehicleId,
                partyName = partyName,
                notes = notes
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch {
                    cloudSync?.syncPendingLocalTransactions()
                }
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Store Entry Blocked", result.message)
            }
        }
        return result
    }

    suspend fun syncPendingAdminStoreOpsNow(): String {
        val session = _authSession.value ?: return "Sign in required to sync."
        if (session.user.role.isReadOnlyRole) return "Owner View is strictly read-only."
        val sync = cloudSync ?: return "Saved offline. Cloud sync runs automatically when workspace is connected."
        val result = sync.syncPendingLocalTransactions()
        return result.fold(
            onSuccess = { count ->
                val msg = if (count > 0) "Synced $count queued record(s) to cloud." else "All Store Operations are synced."
                _snackbarMessage.value = msg
                msg
            },
            onFailure = { err ->
                val msg = "Sync failed (queued offline): ${err.localizedMessage ?: "retry when online"}"
                _snackbarMessage.value = msg
                msg
            }
        )
    }

    suspend fun verifyAdminPasswordAndSetStaffManualAccess(
        rawAdminPassword: String,
        targetStaffId: Long,
        enableManualEntry: Boolean,
        allowedOperationsCsv: String = com.example.data.local.StaffManualOperationScope.ALL_CSV,
        reason: String = "",
        durationMinutes: Long = 0L
    ): OperationResult {
        val actor = _authSession.value?.user
            ?: return OperationResult.ValidationError("Please sign in as Admin.")
        val creds = sessionPreferences?.adminCredentialsFlow?.first() ?: adminCredentialsState.value
        val deviceInfo = repository.adminStoreOpsCoordinator.currentDeviceInfo()
        val result = withContext(Dispatchers.IO) {
            repository.verifyAdminPasswordAndSetStaffManualAccess(
                actor = actor,
                rawAdminPassword = rawAdminPassword,
                configuredAdminPasswordHash = creds.passwordHash,
                targetStaffId = targetStaffId,
                enableManualEntry = enableManualEntry,
                allowedOperationsCsv = allowedOperationsCsv,
                reason = reason,
                durationMinutes = durationMinutes,
                deviceInfo = deviceInfo
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch {
                    cloudSync?.syncPendingLocalTransactions()
                }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Security Verification", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    suspend fun lockStaffManualEntryImmediately(
        targetStaffId: Long,
        reason: String = "Locked immediately by Admin"
    ): OperationResult {
        val actor = _authSession.value?.user
            ?: return OperationResult.ValidationError("Please sign in as Admin.")
        val deviceInfo = repository.adminStoreOpsCoordinator.currentDeviceInfo()
        val result = withContext(Dispatchers.IO) {
            repository.lockStaffManualEntryImmediately(
                actor = actor,
                targetStaffId = targetStaffId,
                reason = reason,
                deviceInfo = deviceInfo
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                viewModelScope.launch {
                    cloudSync?.syncPendingLocalTransactions()
                }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Access Control", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    // =========================================================================
    // v9.8.0 QR SUPPLY CHAIN: ADMIN PURCHASE QR, SUPPLIER EMPTY RETURN & QR OPS DASHBOARD
    // =========================================================================

    val purchaseQrBatches: StateFlow<List<com.example.data.local.PurchaseQrBatchEntity>> =
        repository.purchaseQrBatchesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val supplierEmptyReturnBatches: StateFlow<List<com.example.data.local.SupplierEmptyReturnBatchEntity>> =
        repository.supplierEmptyReturnBatchesFlow
            .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    private val _adminQrOperationsSnapshot = MutableStateFlow(
        com.example.data.repository.AdminQrOperationsDashboardSnapshot()
    )
    val adminQrOperationsSnapshot: StateFlow<com.example.data.repository.AdminQrOperationsDashboardSnapshot> =
        _adminQrOperationsSnapshot.asStateFlow()

    fun refreshAdminQrOperationsSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val snap = repository.qrSupplyChainCoordinator.computeQrOperationsSnapshot()
                _adminQrOperationsSnapshot.value = snap
            }
        }
    }

    suspend fun validateAdminPurchaseQrScan(
        rawQrInput: String,
        productId: Long,
        brandName: String,
        condition: com.example.data.model.CylinderFillStatus,
        alreadyScannedQrs: Set<String>
    ): com.example.data.repository.PurchaseQrScanValidation {
        val actor = _authSession.value?.user
            ?: return com.example.data.repository.PurchaseQrScanValidation(rawQrInput, false, false, "Please sign in as Admin first.")
        return withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.validatePurchaseQrScan(
                rawQrInput = rawQrInput,
                productId = productId,
                brandName = brandName,
                condition = condition,
                alreadyScannedQrs = alreadyScannedQrs,
                actor = actor
            )
        }
    }

    suspend fun confirmAdminPurchaseQrBatch(
        supplierId: Long?,
        supplierName: String,
        categoryName: String,
        productId: Long,
        brandName: String,
        condition: com.example.data.model.CylinderFillStatus,
        referenceNumber: String,
        acceptedQrCodes: List<String>,
        rejectedCount: Int = 0,
        duplicateCount: Int = 0,
        notes: String = ""
    ): OperationResult {
        val actor = _authSession.value?.user
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.confirmAdminPurchaseQrBatch(
                actor = actor,
                supplierId = supplierId,
                supplierName = supplierName,
                categoryName = categoryName,
                productId = productId,
                brandName = brandName,
                condition = condition,
                referenceNumber = referenceNumber,
                acceptedQrCodes = acceptedQrCodes,
                rejectedCount = rejectedCount,
                duplicateCount = duplicateCount,
                businessDate = _selectedDate.value,
                notes = notes
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                refreshAdminQrOperationsSnapshot()
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Purchase QR Blocked", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    suspend fun prepareSupplierEmptyReturn(
        supplierId: Long?,
        supplierName: String,
        originalPurchaseRef: String,
        categoryName: String,
        productId: Long,
        brandName: String,
        returnReason: String,
        plannedQty: Int
    ): OperationResult {
        val actor = _authSession.value?.user
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.prepareSupplierEmptyReturn(
                actor = actor,
                supplierId = supplierId,
                supplierName = supplierName,
                originalPurchaseRef = originalPurchaseRef,
                categoryName = categoryName,
                productId = productId,
                brandName = brandName,
                returnReason = returnReason,
                plannedQty = plannedQty,
                businessDate = _selectedDate.value
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                refreshAdminQrOperationsSnapshot()
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Supplier Return Blocked", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    suspend fun validateSupplierReturnHandoverQr(
        rawQrInput: String,
        returnKey: String,
        alreadyScannedQrs: Set<String>
    ): com.example.data.repository.SupplierHandoverQrValidation {
        val actor = _authSession.value?.user
            ?: return com.example.data.repository.SupplierHandoverQrValidation(rawQrInput, false, false, "Please sign in as Admin first.")
        return withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.validateSupplierHandoverQr(
                rawQrInput = rawQrInput,
                returnKey = returnKey,
                alreadyScannedQrs = alreadyScannedQrs,
                actor = actor
            )
        }
    }

    suspend fun confirmSupplierReturnHandover(
        returnKey: String,
        scannedQrCodes: List<String>,
        supplierReceivedByName: String
    ): OperationResult {
        val actor = _authSession.value?.user
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.confirmSupplierReturnHandover(
                actor = actor,
                returnKey = returnKey,
                scannedQrCodes = scannedQrCodes,
                supplierReceivedByName = supplierReceivedByName,
                businessDate = _selectedDate.value
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                refreshAdminQrOperationsSnapshot()
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Handover Confirmation Blocked", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    // =========================================================================
    // PREMIUM BRAND UPDATE V1 — STORE TO VEHICLE QR LOADING (RBAC + FULL/EMPTY)
    // =========================================================================

    suspend fun validateStoreToVehicleQrLoading(
        rawQrInput: String,
        targetVehicleId: Long,
        expectedCondition: com.example.data.model.CylinderFillStatus?,
        alreadyScannedQrs: Set<String>
    ): com.example.data.repository.QrMovementValidation {
        val session = _authSession.value
            ?: return com.example.data.repository.QrMovementValidation(
                qrCodeId = rawQrInput.trim(),
                accepted = false,
                isDuplicate = false,
                message = "Please sign in first."
            )
        return withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.validateStoreToVehicleLoadingQr(
                rawQrInput = rawQrInput,
                targetVehicleId = targetVehicleId,
                assignedVehicleIdForStaff = session.assignedVehicle?.id,
                expectedCondition = expectedCondition,
                alreadyScannedQrs = alreadyScannedQrs,
                actor = session.user
            )
        }
    }

    suspend fun commitStoreToVehicleQrLoading(
        targetVehicleId: Long,
        qrCodes: List<String>,
        expectedCondition: com.example.data.model.CylinderFillStatus?,
        notes: String
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in first.")
        val result = withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.commitStoreToVehicleQrLoadingBatch(
                actor = session.user,
                targetVehicleId = targetVehicleId,
                assignedVehicleIdForStaff = session.assignedVehicle?.id,
                qrCodes = qrCodes,
                expectedCondition = expectedCondition,
                businessDate = _selectedDate.value,
                notes = notes
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                _successFeedbackMessage.value = result.message
                refreshAdminQrOperationsSnapshot()
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Store → Vehicle Load Blocked", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    suspend fun commitAdminManualStoreToVehicleLoading(
        targetVehicleId: Long,
        productId: Long,
        condition: com.example.data.model.CylinderFillStatus,
        quantity: Int,
        brandName: String,
        notes: String
    ): OperationResult {
        val session = _authSession.value
            ?: return OperationResult.ValidationError("Please sign in as Admin first.")
        val result = withContext(Dispatchers.IO) {
            repository.qrSupplyChainCoordinator.commitAdminManualStoreToVehicleLoading(
                actor = session.user,
                targetVehicleId = targetVehicleId,
                productId = productId,
                condition = condition,
                quantity = quantity,
                brandName = brandName,
                businessDate = _selectedDate.value,
                notes = notes
            )
        }
        when (result) {
            is OperationResult.Success -> {
                _snackbarMessage.value = result.message
                _successFeedbackMessage.value = result.message
                refreshAdminQrOperationsSnapshot()
                viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
            }
            is OperationResult.ValidationError -> {
                _warningAlert.value = WarningAlert("Manual Loading Blocked", result.message)
            }
            is OperationResult.InsufficientStock -> {
                _warningAlert.value = WarningAlert(result.title, result.message)
            }
        }
        return result
    }

    // =========================================================================
    // SMART QR ANTI-THEFT & CYLINDER ACCOUNTABILITY SYSTEM V1 (v10.0.0)
    // =========================================================================

    val antiTheftAlerts: StateFlow<List<com.example.data.local.AntiTheftSecurityAlertEntity>> =
        repository.antiTheftAlertsFlow.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val vehicleClosingVerifications: StateFlow<List<com.example.data.local.VehicleClosingVerificationEntity>> =
        repository.vehicleClosingVerificationsFlow.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val permanentCylinderAuditLogs: StateFlow<List<com.example.data.local.PermanentCylinderAuditEntity>> =
        repository.permanentCylinderAuditLogsFlow.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    val offlineQrScanQueue: StateFlow<List<com.example.data.local.OfflineQrScanQueueEntity>> =
        repository.offlineQrScanQueueFlow.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(), "AppViewModel")

    suspend fun lookupAntiTheftQr(rawQr: String): com.example.data.repository.CylinderIdentitySnapshot? =
        withContext(Dispatchers.IO) { repository.antiTheftCoordinator.lookupCylinderIdentity(rawQr) }

    suspend fun resolveAntiTheftAlert(alertId: Long, notes: String): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.resolveSecurityAlertByAdmin(session.user, alertId, notes)
        }
    }

    suspend fun runDailyVehicleClosingCheck(
        vehicleId: Long,
        scannedFullQrs: List<String>,
        scannedEmptyQrs: List<String>
    ): com.example.data.repository.VehicleClosingCheckResult {
        val session = _authSession.value
            ?: throw IllegalStateException("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.runDailyVehicleClosingCheck(
                actor = session.user,
                vehicleId = vehicleId,
                scannedFullQrInputs = scannedFullQrs,
                scannedEmptyQrInputs = scannedEmptyQrs,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun resolveVehicleClosingByAdmin(closingId: Long, note: String): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.resolveClosingVerificationByAdmin(
                actor = session.user,
                closingId = closingId,
                adminNote = note,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun executeVerifiedAntiTheftDelivery(
        vehicleId: Long,
        customerName: String,
        qrCode: String,
        expectedProductId: Long?,
        expectedBrand: String?,
        physicalSerial: String?,
        receiverOtpOrAck: String
    ): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        val res = withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.executeVerifiedCustomerDelivery(
                actor = session.user,
                vehicleId = vehicleId,
                customerName = customerName,
                rawQrInput = qrCode,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                expectedPhysicalSerial = physicalSerial,
                receiverOtpOrAck = receiverOtpOrAck,
                businessDate = _selectedDate.value
            )
        }
        if (res is OperationResult.Success) {
            _snackbarMessage.value = res.message
            viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
        }
        return res
    }

    suspend fun executeVerifiedAntiTheftEmptyReturn(
        vehicleId: Long,
        customerName: String,
        returnedQr: String,
        expectedProductId: Long?,
        expectedBrand: String?
    ): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        val res = withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.executeVerifiedEmptyCylinderReturn(
                actor = session.user,
                vehicleId = vehicleId,
                customerName = customerName,
                rawReturnedQrInput = returnedQr,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                businessDate = _selectedDate.value
            )
        }
        if (res is OperationResult.Success) {
            _snackbarMessage.value = res.message
            viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
        }
        return res
    }

    suspend fun commitFiveStepVehicleTransfer(
        sourceVehicleId: Long,
        sourceVehicleQr: String,
        destVehicleId: Long,
        destVehicleQr: String,
        cylinderQrs: List<String>,
        sourceStaffConfirmed: Boolean,
        receivingStaffId: Long,
        receivingStaffConfirmed: Boolean
    ): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        val recvUser = users.value.firstOrNull { it.id == receivingStaffId }
            ?: return OperationResult.ValidationError("Receiving staff account not found.")
        val res = withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.commitVerifiedVehicleToVehicleTransfer(
                sourceVehicleId = sourceVehicleId,
                sourceVehicleQrInput = sourceVehicleQr,
                destVehicleId = destVehicleId,
                destVehicleQrInput = destVehicleQr,
                cylinderQrInputs = cylinderQrs,
                sourceStaff = session.user,
                sourceStaffConfirmed = sourceStaffConfirmed,
                receivingStaff = recvUser,
                receivingStaffConfirmed = receivingStaffConfirmed,
                businessDate = _selectedDate.value
            )
        }
        if (res is OperationResult.Success) {
            _snackbarMessage.value = res.message
            viewModelScope.launch { cloudSync?.syncPendingLocalTransactions() }
        }
        return res
    }

    suspend fun linkAntiTheftPhysicalSerial(qrCode: String, physicalSerial: String): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.linkPhysicalSerialNumber(
                actor = session.user,
                rawQrInput = qrCode,
                physicalSerial = physicalSerial,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun requestOrApproveAntiTheftQrReplacement(
        oldQr: String,
        newQr: String,
        reason: String
    ): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.requestOrApproveQrReplacement(
                actor = session.user,
                oldQrInput = oldQr,
                newQrInput = newQr,
                reason = reason,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun enqueueOfflineAntiTheftScan(
        operationType: String,
        qrCode: String,
        vehicleId: Long?,
        customerName: String
    ): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.enqueueOfflineQrScan(
                actor = session.user,
                operationType = operationType,
                rawQrInput = qrCode,
                vehicleId = vehicleId,
                vehicleName = session.assignedVehicle?.name.orEmpty(),
                customerName = customerName,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun reconcileOfflineAntiTheftQueue(): com.example.data.repository.OfflineSyncSummary {
        val session = _authSession.value
            ?: return com.example.data.repository.OfflineSyncSummary(0, 0, 0, 0, listOf("Not signed in"))
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.reconcileOfflineScanQueue(
                reconcilingActor = session.user,
                businessDate = _selectedDate.value
            )
        }
    }

    suspend fun recordAdminAntiTheftCorrection(
        originalAuditKey: String,
        qrCode: String,
        newLocation: com.example.data.model.CylinderLocationType,
        newStatus: com.example.data.model.CylinderFillStatus,
        reason: String
    ): OperationResult {
        val session = _authSession.value ?: return OperationResult.ValidationError("Please sign in first.")
        return withContext(Dispatchers.IO) {
            repository.antiTheftCoordinator.recordAdminStockCorrection(
                actor = session.user,
                originalAuditKey = originalAuditKey,
                qrCodeId = qrCode,
                correctedLocation = newLocation,
                correctedFillStatus = newStatus,
                reason = reason,
                businessDate = _selectedDate.value
            )
        }
    }

    companion object {
        private const val OTP_EXPIRY_MS = 10 * 60 * 1000L
        private const val OTP_RESEND_COOLDOWN_MS = 30 * 1000L
        private const val OTP_MAX_ATTEMPTS = 5
        private const val MAX_LOGIN_ATTEMPTS = 5
        private const val LOGIN_LOCKOUT_MS = 30_000L
        private const val OWNER_VIEW_SYNTHETIC_USER_ID = -100L
        const val GUEST_DEMO_USER_ID = -999L
        const val GUEST_DEMO_PIN = "1234"
    }

    class Factory(
        private val repository: InventoryRepository,
        private val backupManager: BackupManager,
        private val cloudSync: CloudSyncRepository? = null,
        private val sessionPreferences: SessionPreferences? = null,
        private val driveBackupManager: GoogleDriveBackupManager? = null,
        private val appContext: Context? = null,
        private val gmailVerificationManager: GmailVerificationManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(
                repository = repository,
                backupManager = backupManager,
                cloudSync = cloudSync,
                sessionPreferences = sessionPreferences,
                driveBackupManager = driveBackupManager,
                appContext = appContext,
                gmailVerificationManager = gmailVerificationManager
            ) as T
        }
    }
}
