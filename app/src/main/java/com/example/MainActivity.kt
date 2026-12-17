package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.content.FileProvider
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.SoundEffectsManager
import com.example.audio.StartupSoundStyle
import com.example.auth.BiometricAuthManager
import com.example.auth.BiometricAvailability
import com.example.auth.GoogleAuthScreen
import com.example.auth.authStateFlow
import com.example.auth.findActivity
import com.example.auth.signOutGoogle
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.model.AutoLogoutMode
import com.example.data.model.QrOperationCategory
import com.example.data.model.ReportType
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.ThemePreset
import com.example.data.model.UserRole
import com.example.data.remote.WorkspaceConnectionState
import com.example.export.ReportExporter
import com.example.export.ReportTable
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.DifferentGasReturnDialog
import com.example.ui.components.DifferentGasReturnHistoryDialog
import com.example.ui.components.DraggableFloatingCalculatorOverlay
import com.example.ui.components.InsufficientStockWarningDialog
import com.example.ui.components.LuxurySuccessCheckOverlay
import com.example.ui.components.NotificationsBellDialog
import com.example.ui.components.QuickCalculatorPopupDialog
import com.example.ui.components.RoleWelcomeOverlay
import com.example.ui.components.SecurityCenterDialog
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.components.TeamChatDialog
import com.example.data.model.SmartQrBatchWorkflow
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.CentralQrManagementDashboardScreen
import com.example.ui.screens.CompanyInventoryScreen
import com.example.ui.screens.EmergencyOrdersAndDutyScreen
import com.example.ui.screens.JinuRefillingScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.LpgAnalyticsDashboardScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OldEmptyCollectorScreen
import com.example.ui.screens.PendingHoldAndAlertsScreen
import com.example.ui.screens.QrReplacementAndPendingScreen
import com.example.ui.screens.QrStickerSettingsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SmartExchangeScreen
import com.example.ui.screens.StaffCoinsRewardsDashboardScreen
import com.example.ui.screens.SimpleStaffQrScannerScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.StaffQrBatchHistoryScreen
import com.example.ui.screens.StoreManagementScreen
import com.example.ui.screens.UniversalSmartBatchQrScreen
import com.example.ui.screens.VehicleDetailScreen
import com.example.ui.screens.VehicleManagementScreen
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.ConcordGasTheme
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.viewmodel.AppViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AdminNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Dashboard", com.example.ui.components.CaGasIcons.Dashboard, com.example.ui.components.CaGasIcons.Dashboard),
    STORE("Store", com.example.ui.components.CaGasIcons.Store, com.example.ui.components.CaGasIcons.Store),
    VEHICLES("Vehicles", com.example.ui.components.CaGasIcons.Vehicles, com.example.ui.components.CaGasIcons.Vehicles),
    REPORTS("Reports", com.example.ui.components.CaGasIcons.Reports, com.example.ui.components.CaGasIcons.Reports),
    SETTINGS("Settings", com.example.ui.components.CaGasIcons.Settings, com.example.ui.components.CaGasIcons.Settings)
}

private sealed interface FirebaseAuthInitState {
    data object Loading : FirebaseAuthInitState
    data class Ready(val auth: FirebaseAuth) : FirebaseAuthInitState
    data object Unavailable : FirebaseAuthInitState
}

private sealed interface WorkspaceFactoryInitState {
    data object Loading : WorkspaceFactoryInitState
    data class Ready(val factory: AppViewModel.Factory) : WorkspaceFactoryInitState
    data object Failed : WorkspaceFactoryInitState
}

class MainActivity : FragmentActivity() {
    private val pendingQuickNotificationAction = MutableStateFlow<String?>(null)

    private fun captureQuickNotificationAction(intent: Intent?) {
        val action = intent?.getStringExtra(
            com.example.notifications.OperationsQuickNotificationManager.EXTRA_QUICK_ACTION
        )
        if (!action.isNullOrBlank()) {
            pendingQuickNotificationAction.value = action
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureQuickNotificationAction(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        runCatching { com.example.ai.configureAppCheck(this, intent) }
        captureQuickNotificationAction(intent)
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            )
        }
        val app = application as ConcordGasApp
        setContent {
            var themePreset by remember { mutableStateOf(ThemePreset.EMERALD_CORPORATE) }
            var darkModeEnabled by remember { mutableStateOf(false) }
            var soundEnabled by remember { mutableStateOf(true) }
            var startupSoundStyle by remember { mutableStateOf(StartupSoundStyle.ROYAL_FANFARE) }
            val rootScope = rememberCoroutineScope()
            val effectiveDarkMode = darkModeEnabled || themePreset == ThemePreset.MIDNIGHT_DARK
            var showSplash by rememberSaveable { mutableStateOf(true) }
            // Commit Frame 1..3 immediately with a pure solid background matching StartupSplashOverlay's
            // exact starting color (0xFF041432) so Android's SurfaceSyncGroup (wmsSync-VRI[MainActivity]#2
            // and VRI[MainActivity]#3) completes in <20ms before shader compilation or background warmUp.
            var firstFrameCommitted by remember { mutableStateOf(false) }
            var mainContentReady by rememberSaveable { mutableStateOf(false) }
            var firebaseInitAttempt by remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                // Allow initial WindowManager SurfaceSyncGroup frames (#0-#3) to commit cleanly
                // before mounting splash Canvas shaders or kicking off background IO warmUp.
                withFrameNanos { }
                withFrameNanos { }
                delay(80)
                withFrameNanos { }
                firstFrameCommitted = true
                // Defer background warmUp past splash mount & WindowManager sync so CPU/RenderThread
                // are never starved during startup transitions.
                launch(Dispatchers.IO) {
                    delay(450)
                    app.container.warmUp()
                }
                launch {
                    delay(550)
                    val prefs = try {
                        withContext(Dispatchers.IO) { app.container.sessionPreferences }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        android.util.Log.e("MainActivity", "Failed to access SessionPreferences", t)
                        null
                    }
                    if (prefs != null) {
                        launch { prefs.themePresetFlow.catch { }.collect { themePreset = it } }
                        launch { prefs.darkModeEnabledFlow.catch { }.collect { darkModeEnabled = it } }
                        launch { prefs.soundEnabledFlow.catch { }.collect { soundEnabled = it } }
                        launch { prefs.startupSoundStyleFlow.catch { }.collect { startupSoundStyle = it } }
                    }
                }
            }

            ConcordGasTheme(
                themePreset = themePreset,
                darkTheme = effectiveDarkMode,
                applySystemBars = !showSplash
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (showSplash && !firstFrameCommitted) {
                                androidx.compose.ui.graphics.Color(0xFF041432)
                            } else {
                                MaterialTheme.colorScheme.background
                            }
                        )
                ) {
                    if (mainContentReady || !showSplash) {
                        val authInitState by produceState<FirebaseAuthInitState>(
                            initialValue = FirebaseAuthInitState.Loading,
                            firebaseInitAttempt
                        ) {
                            value = withContext(Dispatchers.IO) {
                                try {
                                    if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                                        FirebaseApp.initializeApp(applicationContext)
                                    }
                                    FirebaseAuthInitState.Ready(Firebase.auth)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    android.util.Log.e("MainActivity", "FirebaseAuth unavailable at startup", t)
                                    FirebaseAuthInitState.Unavailable
                                }
                            }
                        }

                        when (val authStateHolder = authInitState) {
                            FirebaseAuthInitState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
                                )
                            }

                            FirebaseAuthInitState.Unavailable -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "Unable to connect to C&A GAS cloud services.",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                                        androidx.compose.material3.Button(
                                            onClick = { firebaseInitAttempt++ },
                                            modifier = Modifier.testTag("firebase_init_retry_button")
                                        ) {
                                            Text("Retry")
                                        }
                                    }
                                }
                            }

                            is FirebaseAuthInitState.Ready -> {
                                val auth = authStateHolder.auth
                                val authState = remember(auth) {
                                    auth.authStateFlow().catch { err ->
                                        android.util.Log.e("MainActivity", "FirebaseAuth authStateFlow error", err)
                                        emit(runCatching { auth.currentUser }.getOrNull())
                                    }
                                }
                                val currentUser by authState.collectAsStateWithLifecycle(
                                    initialValue = runCatching { auth.currentUser }.getOrNull()
                                )
                                val user = currentUser

                                if (user == null || user.uid.isBlank()) {
                                    GoogleAuthScreen(
                                        onAuthSuccess = { /* authStateFlow emits updated user */ },
                                        darkModeEnabled = effectiveDarkMode,
                                        isSplashVisible = showSplash,
                                        onToggleDarkMode = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            val nextDark = !effectiveDarkMode
                                            rootScope.launch {
                                                runCatching {
                                                    app.container.sessionPreferences.setDarkModeEnabled(nextDark)
                                                    if (!nextDark && themePreset == ThemePreset.MIDNIGHT_DARK) {
                                                        app.container.sessionPreferences.setThemePreset(ThemePreset.EMERALD_CORPORATE)
                                                    }
                                                }
                                            }
                                        }
                                    )
                                } else {
                                    val uid = user.uid
                                    key(uid, firebaseInitAttempt) {
                                        val workspaceFactoryState by produceState<WorkspaceFactoryInitState>(
                                            initialValue = WorkspaceFactoryInitState.Loading,
                                            uid,
                                            firebaseInitAttempt
                                        ) {
                                            value = withContext(Dispatchers.IO) {
                                                try {
                                                    val factory = AppViewModel.Factory(
                                                        repository = app.container.repository,
                                                        backupManager = app.container.backupManager,
                                                        cloudSync = app.container.cloudSyncRepository,
                                                        sessionPreferences = app.container.sessionPreferences,
                                                        driveBackupManager = app.container.driveBackupManager,
                                                        appContext = app.applicationContext,
                                                        gmailVerificationManager = app.container.gmailVerificationManager
                                                    )
                                                    WorkspaceFactoryInitState.Ready(factory)
                                                } catch (ce: CancellationException) {
                                                    throw ce
                                                } catch (err: Throwable) {
                                                    android.util.Log.e("MainActivity", "Failed to initialize app workspace container", err)
                                                    WorkspaceFactoryInitState.Failed
                                                }
                                            }
                                        }

                                        when (val factoryHolder = workspaceFactoryState) {
                                            WorkspaceFactoryInitState.Loading -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.background),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (!showSplash) {
                                                        CircularProgressIndicator()
                                                    }
                                                }
                                            }

                                            WorkspaceFactoryInitState.Failed -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.background)
                                                        .padding(24.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Text(
                                                            text = "C&A GAS",
                                                            style = MaterialTheme.typography.headlineSmall,
                                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onBackground
                                                        )
                                                        Text(
                                                            text = "Unable to load workspace data. Please tap Retry.",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                            color = MaterialTheme.colorScheme.onBackground
                                                        )
                                                        androidx.compose.material3.Button(
                                                            onClick = { firebaseInitAttempt++ },
                                                            modifier = Modifier.testTag("workspace_init_retry_button")
                                                        ) {
                                                            Text("Retry")
                                                        }
                                                    }
                                                }
                                            }

                                            is WorkspaceFactoryInitState.Ready -> {
                                                val viewModel: AppViewModel = viewModel(
                                                    key = uid,
                                                    factory = factoryHolder.factory
                                                )
                                                ConcordGasRootApp(
                                                    viewModel = viewModel,
                                                    googleEmail = user.email.orEmpty(),
                                                    isSplashVisible = showSplash,
                                                    pendingQuickActionFlow = pendingQuickNotificationAction.asStateFlow(),
                                                    onConsumeQuickAction = { pendingQuickNotificationAction.value = null },
                                                    onPreviewStartupSplash = { showSplash = true }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showSplash && firstFrameCommitted) {
                        StartupSplashOverlay(
                            themePreset = themePreset,
                            soundEnabled = false,
                            startupSoundStyle = startupSoundStyle,
                            onPrepareNextScreen = { mainContentReady = true },
                            onSplashFinished = {
                                mainContentReady = true
                                showSplash = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConcordGasRootApp(
    viewModel: AppViewModel,
    googleEmail: String = "",
    isSplashVisible: Boolean = false,
    pendingQuickActionFlow: StateFlow<String?> = remember { MutableStateFlow(null) },
    onConsumeQuickAction: () -> Unit = {},
    onPreviewStartupSplash: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContainer = remember(context) { (context.applicationContext as ConcordGasApp).container }
    val sessionPrefs = appContainer.sessionPreferences
    val notificationPreferences by sessionPrefs.notificationPreferencesFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.local.NotificationPreferences()
    )
    val lastExpandedSectionKey by sessionPrefs.lastExpandedSectionKeyFlow.collectAsStateWithLifecycle(
        initialValue = ""
    )
    val pendingQuickAction by pendingQuickActionFlow.collectAsStateWithLifecycle(initialValue = null)

    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
    if (!isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }
    val authSession by viewModel.authSession.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspaceConnectionState.collectAsStateWithLifecycle()
    val cloudLoginMetadata by viewModel.cloudLoginMetadata.collectAsStateWithLifecycle()
    val cloudBusy by viewModel.cloudActionBusy.collectAsStateWithLifecycle()
    val isAuthenticating by viewModel.isAuthenticating.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()
    val darkModeEnabled by viewModel.darkModeEnabled.collectAsStateWithLifecycle()
    val effectiveDarkMode = darkModeEnabled || themePreset == ThemePreset.MIDNIGHT_DARK
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val startupSoundStyle by viewModel.startupSoundStyle.collectAsStateWithLifecycle()
    val autoLoginEnabled by viewModel.autoLoginEnabled.collectAsStateWithLifecycle()
    val autoLogoutMode by viewModel.autoLogoutMode.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val activeProducts by viewModel.activeProducts.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val openings by viewModel.openings.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val selectedYearMonth by viewModel.selectedYearMonth.collectAsStateWithLifecycle()
    val selectedVehicleId by viewModel.selectedVehicleId.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val storeRows by viewModel.storeRows.collectAsStateWithLifecycle()
    val selectedVehicleRows by viewModel.selectedVehicleRows.collectAsStateWithLifecycle()
    val staffVehicleRows by viewModel.staffVehicleRows.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactionDisplayItems.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val reportFolders by viewModel.reportFolders.collectAsStateWithLifecycle()
    val recentPurchaseCompanies by viewModel.recentPurchaseCompanies.collectAsStateWithLifecycle()
    val recentCustomerNames by viewModel.recentCustomerNames.collectAsStateWithLifecycle()
    val allCustomerPendingRows by viewModel.allCustomerPendingRows.collectAsStateWithLifecycle()
    val selectedVehiclePendingRows by viewModel.selectedVehiclePendingRows.collectAsStateWithLifecycle()
    val staffVehiclePendingRows by viewModel.staffVehiclePendingRows.collectAsStateWithLifecycle()
    val warningAlert by viewModel.warningAlert.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val driveBackupState by viewModel.driveBackupState.collectAsStateWithLifecycle()
    val driveConsentRequest by viewModel.driveConsentRequest.collectAsStateWithLifecycle()
    val pendingDriveRestoreJson by viewModel.pendingDriveRestoreJson.collectAsStateWithLifecycle()
    val permissionsStatus by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val lowStockAlert by viewModel.lowStockAlertState.collectAsStateWithLifecycle()
    val adminCredentials by viewModel.adminCredentialsState.collectAsStateWithLifecycle()
    val adminRecoveryState by viewModel.adminRecoveryState.collectAsStateWithLifecycle()
    val gmailConsentRequest by viewModel.gmailConsentRequest.collectAsStateWithLifecycle()
    val ownerViewConfigured by viewModel.ownerViewConfigured.collectAsStateWithLifecycle()
    val staffLoginNotifications by viewModel.staffLoginNotifications.collectAsStateWithLifecycle()
    val latestStaffLoginBanner by viewModel.latestStaffLoginBanner.collectAsStateWithLifecycle()
    val biometricUnlockState by viewModel.biometricUnlockState.collectAsStateWithLifecycle()
    val biometricAvailability by viewModel.biometricAvailability.collectAsStateWithLifecycle()
    val shouldAutoPromptBiometric by viewModel.shouldAutoPromptBiometric.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val selectedDateAttendance by viewModel.selectedDateAttendance.collectAsStateWithLifecycle()
    val myTodayAttendance by viewModel.myTodayAttendance.collectAsStateWithLifecycle()
    val allStoreTransferRequests by viewModel.allStoreTransferRequests.collectAsStateWithLifecycle()
    val pendingStoreTransferRequests by viewModel.pendingStoreTransferRequests.collectAsStateWithLifecycle()
    val myStoreTransferRequests by viewModel.myStoreTransferRequests.collectAsStateWithLifecycle()
    val visibleNotifications by viewModel.visibleNotifications.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val teamChatMessages by viewModel.teamChatMessages.collectAsStateWithLifecycle()
    val adminOwnerChatMessages by viewModel.adminOwnerChatMessages.collectAsStateWithLifecycle()
    val unreadChatCount by viewModel.unreadChatCount.collectAsStateWithLifecycle()
    val activeTypingStatuses by viewModel.activeTypingStatuses.collectAsStateWithLifecycle()
    val customerReturnHistory by viewModel.customerReturnHistory.collectAsStateWithLifecycle()
    val staffReturnHistory by viewModel.staffReturnHistory.collectAsStateWithLifecycle()
    val successFeedbackMessage by viewModel.successFeedbackMessage.collectAsStateWithLifecycle()
    val phoneOtpState by viewModel.phoneOtpState.collectAsStateWithLifecycle()
    val firstTimeRegState by viewModel.firstTimeRegState.collectAsStateWithLifecycle()
    val authorizedMobiles by viewModel.authorizedMobiles.collectAsStateWithLifecycle()
    val registeredDevices by viewModel.registeredDevices.collectAsStateWithLifecycle()
    val securityAuditLogs by viewModel.securityAuditLogs.collectAsStateWithLifecycle()
    val currentStaffPermissions by viewModel.currentStaffPermissions.collectAsStateWithLifecycle()
    val staffQrBatches by viewModel.staffQrBatches.collectAsStateWithLifecycle()
    val vehicleQrTransfers by viewModel.vehicleQrTransfers.collectAsStateWithLifecycle()
    val adminStoreOpBatches by viewModel.adminStoreOpBatches.collectAsStateWithLifecycle()
    val vehicleEmptyReturnBatches by viewModel.vehicleEmptyReturnBatches.collectAsStateWithLifecycle()
    val vehicleEmptyReturnItems by viewModel.vehicleEmptyReturnItems.collectAsStateWithLifecycle()
    val authorizedStaffQrOperations by viewModel.authorizedStaffQrOperations.collectAsStateWithLifecycle()
    val qrCylinders by viewModel.qrCylinders.collectAsStateWithLifecycle()
    val qrScanLogs by viewModel.qrScanLogs.collectAsStateWithLifecycle()
    val purchaseQrBatches by viewModel.purchaseQrBatches.collectAsStateWithLifecycle()
    val supplierEmptyReturnBatches by viewModel.supplierEmptyReturnBatches.collectAsStateWithLifecycle()
    val adminQrOperationsSnapshot by viewModel.adminQrOperationsSnapshot.collectAsStateWithLifecycle()
    val antiTheftAlerts by viewModel.antiTheftAlerts.collectAsStateWithLifecycle()
    val antiTheftClosingChecks by viewModel.vehicleClosingVerifications.collectAsStateWithLifecycle()

    // Complete Master Update reactive state streams
    val masterQrSerialStats by viewModel.master.qrSerialStats.collectAsStateWithLifecycle()
    val masterQrSerialBatches by viewModel.master.qrSerialBatches.collectAsStateWithLifecycle()
    val masterLatestPdfLabel by viewModel.master.latestPdfLabel.collectAsStateWithLifecycle()
    val masterLatestPdfPreviewPages by viewModel.master.latestPdfPreviewPages.collectAsStateWithLifecycle()
    val masterIsGeneratingPdf by viewModel.master.isGeneratingPdf.collectAsStateWithLifecycle()
    val masterQrRegRequests by viewModel.master.qrRegistrationRequests.collectAsStateWithLifecycle()
    val masterPendingQrRegCount by viewModel.master.pendingRegistrationCount.collectAsStateWithLifecycle()
    val masterActivePendingEmptyHolds by viewModel.master.activePendingEmptyHolds.collectAsStateWithLifecycle()
    val masterAllPendingEmptyReturns by viewModel.master.allPendingEmptyReturns.collectAsStateWithLifecycle()
    val masterInvalidScanAlerts by viewModel.master.invalidScanAlerts.collectAsStateWithLifecycle()
    val masterOpenInvalidScanCount by viewModel.master.openInvalidScanCount.collectAsStateWithLifecycle()
    val masterDutySchedules by viewModel.master.dutySchedules.collectAsStateWithLifecycle()
    val masterEmergencyOrders by viewModel.master.emergencyOrders.collectAsStateWithLifecycle()
    val masterEmergencyResponses by viewModel.master.emergencyResponses.collectAsStateWithLifecycle()
    val masterEmergencyClaims by viewModel.master.emergencyClaims.collectAsStateWithLifecycle()
    val masterBonusConfig by viewModel.master.bonusConfig.collectAsStateWithLifecycle()
    val masterProductBonusRates by viewModel.master.productBonusRates.collectAsStateWithLifecycle()
    val masterBonusAuditLogs by viewModel.master.bonusAuditLogs.collectAsStateWithLifecycle()
    val masterCylinderCoinLedger by viewModel.master.cylinderCoinLedger.collectAsStateWithLifecycle()
    val masterVehicleCoinTransactions by viewModel.master.vehicleCoinTransactions.collectAsStateWithLifecycle()
    val masterMonthlyApprovals by viewModel.master.monthlyApprovals.collectAsStateWithLifecycle()
    val masterVehicleCoinAccounts by viewModel.master.vehicleCoinAccounts.collectAsStateWithLifecycle()
    val masterStaffPersonalCoins by viewModel.master.staffPersonalCoins.collectAsStateWithLifecycle()
    val masterStaffSalesPerformance by viewModel.master.staffSalesPerformance.collectAsStateWithLifecycle()
    val masterSelectedYearMonth by viewModel.master.selectedYearMonth.collectAsStateWithLifecycle()

    // Complete Smart QR Scanner, Cylinder Tracking & Stock Update streams
    val smartReplacements by viewModel.qrSmart.replacements.collectAsStateWithLifecycle()
    val smartPendingReplacements by viewModel.qrSmart.pendingReplacements.collectAsStateWithLifecycle()
    val smartJinuOrders by viewModel.qrSmart.jinuRefillOrders.collectAsStateWithLifecycle()
    val smartPendingJinuRefills by viewModel.qrSmart.pendingJinuRefills.collectAsStateWithLifecycle()
    val smartCustomerEmptyPending by viewModel.qrSmart.customerEmptyPendingRecords.collectAsStateWithLifecycle()
    val smartOldEmptyCollections by viewModel.qrSmart.oldEmptyCollections.collectAsStateWithLifecycle()
    val sivanPendingBatches by viewModel.qrSmart.sivanPendingBatches.collectAsStateWithLifecycle()
    val biAnomalyAlerts by viewModel.qrSmart.smartAnomalyAlerts.collectAsStateWithLifecycle()
    val biLowStockAlerts by viewModel.qrSmart.smartLowStockAlerts.collectAsStateWithLifecycle()
    val biReconciliations by viewModel.qrSmart.dailyReconciliations.collectAsStateWithLifecycle()
    val smartAuditEvents by viewModel.qrSmart.auditEvents.collectAsStateWithLifecycle()
    val smartAllCylindersIncludingRetired by viewModel.qrSmart.allCylindersIncludingRetired.collectAsStateWithLifecycle()
    val smartCentralMetrics by viewModel.qrSmart.centralMetrics.collectAsStateWithLifecycle()
    val smartStaffAllocations by viewModel.qrSmart.staffAllocations.collectAsStateWithLifecycle()
    val smartLatestStaffPdfLabel by viewModel.qrSmart.latestStaffAllocPdfLabel.collectAsStateWithLifecycle()
    val smartIsGeneratingStaffPdf by viewModel.qrSmart.isGeneratingStaffPdf.collectAsStateWithLifecycle()
    val dailyManualReportSnapshot by viewModel.dailyManualReportSnapshot.collectAsStateWithLifecycle()
    val automatedStockSummary by viewModel.automatedStockSummary.collectAsStateWithLifecycle()
    val manualStockPermissions by viewModel.manualStockPermissions.collectAsStateWithLifecycle()
    val manualStockAuditLogs by viewModel.manualStockAuditLogs.collectAsStateWithLifecycle()
    val isCurrentUserManualStockUnlocked by viewModel.isCurrentUserManualStockUnlocked.collectAsStateWithLifecycle()
    val verifiedVehicleOpsAdminName by viewModel.verifiedVehicleOpsAdminName.collectAsStateWithLifecycle()
    val allSupervisorPermissions by viewModel.allSupervisorPermissions.collectAsStateWithLifecycle()
    val currentSupervisorPermissions by viewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
    val operatingMode by viewModel.adminManualSales.operatingMode.collectAsStateWithLifecycle()

    val allLpgExchanges = remember(customerReturnHistory) {
        customerReturnHistory.flatMap { it.records }.distinctBy { it.id }.sortedByDescending { it.timestamp }
    }
    val rawTransactions = remember(allTransactions) {
        allTransactions.map { it.transaction }
    }

    var showAppUpdateDialog by rememberSaveable { mutableStateOf(false) }
    var showNotificationsBell by rememberSaveable { mutableStateOf(false) }
    var showTeamChat by rememberSaveable { mutableStateOf(false) }
    var showSecurityCenter by rememberSaveable { mutableStateOf(false) }
    var showDifferentGasReturnDialog by rememberSaveable { mutableStateOf(false) }
    var editingDifferentGasReturn by remember { mutableStateOf<DifferentGasReturnEntity?>(null) }
    var differentGasReturnLockStore by rememberSaveable { mutableStateOf(false) }
    var differentGasReturnVehicleId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDifferentGasReturnHistory by rememberSaveable { mutableStateOf(false) }
    var welcomeShownSessionKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showRoleWelcomeOverlay by remember { mutableStateOf(false) }
    var requestedReportType by rememberSaveable { mutableStateOf(ReportType.DAILY_STORE) }
    var requestedOpenedReport by rememberSaveable { mutableStateOf<ReportType?>(null) }
    var showGlobalQuickSearch by rememberSaveable { mutableStateOf(false) }
    var pendingStoreSearchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStaffSearchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingProductMasterSearch by rememberSaveable { mutableStateOf<String?>(null) }
    var checkedUpdateOnce by rememberSaveable { mutableStateOf(false) }
    var showQuickCalculator by rememberSaveable { mutableStateOf(false) }
    var promptedNotifPermission by rememberSaveable { mutableStateOf(false) }
    var showQrStickerSettings by rememberSaveable { mutableStateOf(false) }
    var showPendingHoldAndAlerts by rememberSaveable { mutableStateOf(false) }
    var showEmergencyOrdersAndDuty by rememberSaveable { mutableStateOf(false) }
    var showStaffCoinsRewards by rememberSaveable { mutableStateOf(false) }
    var showUniversalSmartBatchQr by rememberSaveable { mutableStateOf(false) }
    var initialSmartBatchWorkflowName by rememberSaveable { mutableStateOf(SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE.name) }
    var showJinuRefilling by rememberSaveable { mutableStateOf(false) }
    var showOldEmptyCollector by rememberSaveable { mutableStateOf(false) }
    var showQrReplacementAndPending by rememberSaveable { mutableStateOf(false) }
    var showCentralQrDashboard by rememberSaveable { mutableStateOf(false) }
    var showSmartExchange by rememberSaveable { mutableStateOf(false) }
    var showSmartQrScanMaster by rememberSaveable { mutableStateOf(false) }
    var smartQrInitialOperationName by rememberSaveable {
        mutableStateOf(com.example.data.local.SmartQrMasterOperation.FULL_CYLINDER_DELIVERY.name)
    }
    var smartQrPreselectedCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCustomerMaster by rememberSaveable { mutableStateOf(false) }
    var customerMasterCreateMode by rememberSaveable { mutableStateOf(false) }
    var showSivanPurchase by rememberSaveable { mutableStateOf(false) }
    var sivanPurchaseInitialTab by rememberSaveable { mutableStateOf(0) }
    var showBusinessIntelligenceHub by rememberSaveable { mutableStateOf(false) }
    var biHubInitialTab by rememberSaveable { mutableStateOf(0) }
    var smartExchangeInitialOperationName by rememberSaveable {
        mutableStateOf(com.example.data.model.SmartExchangeOperation.FULL_CYLINDER_DELIVERY.name)
    }
    var showSmartStaffOperations by rememberSaveable { mutableStateOf(false) }
    var showLiveStaffTracking by rememberSaveable { mutableStateOf(false) }
    var showDashboardCustomizer by rememberSaveable { mutableStateOf(false) }
    var showAiAssistant by rememberSaveable { mutableStateOf(false) }
    var showEnterpriseHub by rememberSaveable { mutableStateOf(false) }
    var showSimpleStaffQrScanner by rememberSaveable { mutableStateOf(false) }
    var showStaffQrBatchHistory by rememberSaveable { mutableStateOf(false) }
    var showVehicleQrTransfer by rememberSaveable { mutableStateOf(false) }
    var showAdminStoreOperations by rememberSaveable { mutableStateOf(false) }
    var showVehicleEmptyReturn by rememberSaveable { mutableStateOf(false) }
    var vehicleEmptyReturnFocusKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showAdminPurchaseQr by rememberSaveable { mutableStateOf(false) }
    var showSupplierEmptyReturn by rememberSaveable { mutableStateOf(false) }
    var showAdminQrOperationsDashboard by rememberSaveable { mutableStateOf(false) }
    var showStoreToVehicleQrLoading by rememberSaveable { mutableStateOf(false) }
    var showAntiTheftSecurityCenter by rememberSaveable { mutableStateOf(false) }
    var lastUnreadNotificationCount by remember { mutableStateOf(-1) }
    var lastUnreadChatCount by remember { mutableStateOf(-1) }

    LaunchedEffect(operatingMode) {
        if (operatingMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS) {
            showQrStickerSettings = false
            showQrReplacementAndPending = false
            showCentralQrDashboard = false
            showSmartExchange = false
            showSmartQrScanMaster = false
            showSimpleStaffQrScanner = false
            showStaffQrBatchHistory = false
            showVehicleQrTransfer = false
            showAdminStoreOperations = false
            showVehicleEmptyReturn = false
            showAdminPurchaseQr = false
            showSupplierEmptyReturn = false
            showAdminQrOperationsDashboard = false
            showStoreToVehicleQrLoading = false
            showAntiTheftSecurityCenter = false
            showSivanPurchase = false
            showJinuRefilling = false
            showUniversalSmartBatchQr = false
        } else {
            viewModel.closeAdminDailyManualSalesEntry()
        }
    }

    // Module 2 + Four-Role Collapsible Toolbar Policy: One-Click Open/Close Header Panel Controller
    // Enforces RoleUtilityToolbarPolicy at the controller level (never relying only on hiding buttons)
    // and audit-logs any unauthorized Supervisor access attempts.
    val toggleHeaderPanel: (String) -> Unit = { panelKey ->
        val activeRole = authSession?.user?.role
        val requiredAction = when (panelKey) {
            "notifications" -> com.example.data.model.UtilityToolbarAction.NOTIFICATIONS
            "chat" -> com.example.data.model.UtilityToolbarAction.TEAM_CHAT
            "search" -> com.example.data.model.UtilityToolbarAction.SEARCH
            "update" -> com.example.data.model.UtilityToolbarAction.APP_UPDATE
            else -> null
        }
        val isSecurityBlocked = panelKey == "security" && activeRole != UserRole.ADMIN && activeRole != UserRole.OWNER_VIEW
        val isToolbarBlocked = requiredAction != null && activeRole != null &&
            !com.example.data.model.RoleUtilityToolbarPolicy.isActionAuthorized(
                role = activeRole,
                action = requiredAction,
                supervisorPermissions = currentSupervisorPermissions
            )
        if (isSecurityBlocked || isToolbarBlocked) {
            if (activeRole == UserRole.SUPERVISOR) {
                viewModel.auditSupervisorAction(
                    actionType = "SUPERVISOR_UNAUTHORIZED_PANEL",
                    target = panelKey.uppercase(),
                    details = "Blocked unauthorized Supervisor attempt to open '$panelKey' panel.",
                    authorized = false
                )
            }
            viewModel.showMessage("Access denied: this action is not authorized for your role.")
        } else {
            val wasOpen = when (panelKey) {
                "notifications" -> showNotificationsBell
                "chat" -> showTeamChat
                "search" -> showGlobalQuickSearch
                "calculator" -> showQuickCalculator
                "update" -> showAppUpdateDialog
                "security" -> showSecurityCenter
                else -> false
            }
            showNotificationsBell = false
            showTeamChat = false
            showGlobalQuickSearch = false
            showQuickCalculator = false
            showAppUpdateDialog = false
            showSecurityCenter = false
            if (!wasOpen) {
                when (panelKey) {
                    "notifications" -> showNotificationsBell = true
                    "chat" -> showTeamChat = true
                    "search" -> showGlobalQuickSearch = true
                    "calculator" -> showQuickCalculator = true
                    "update" -> showAppUpdateDialog = true
                    "security" -> showSecurityCenter = true
                }
            }
        }
    }

    val shareExportedFile: (java.io.File, String, String) -> Unit = { file, mime, subject ->
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share $subject"))
        } catch (e: Exception) {
            viewModel.showMessage("Export ready at ${file.name}, share failed: ${e.message ?: "Unable to share"}")
        }
    }

    val shareLpgExchanges: (List<DifferentGasReturnEntity>, Boolean) -> Unit = { records, isPdf ->
        if (records.isEmpty()) {
            viewModel.showMessage("No exchange records match the current filter to export.")
        } else {
            scope.launch {
                try {
                    val actorName = authSession?.user?.displayName ?: "C&A Gas User"
                    val table = ReportTable(
                        reportTitle = "LPG & Gas Exchange Register",
                        subtitle = "Filtered Entries: ${records.size}",
                        generatedBy = actorName,
                        headers = listOf("Date", "Customer", "Phone", "Staff", "Location", "Delivered Full", "Returned Empty", "Empty Co.", "Notes"),
                        rows = records.map { r ->
                            listOf(
                                r.businessDate,
                                r.customerName.ifBlank { "Walk-in Customer" },
                                r.customerPhone.ifBlank { "-" },
                                r.staffName,
                                r.vehicleName ?: "Main Store Yard",
                                "${r.deliveredSummary} (${r.totalDeliveredQty})",
                                "${r.returnedSummary} (${r.totalReturnedQty})",
                                r.returnedEmptyCompany.ifBlank { "-" },
                                r.notes.ifBlank { "-" }
                            )
                        },
                        footerTotals = listOf(
                            "TOTAL (${records.size})",
                            "",
                            "",
                            "",
                            "",
                            records.sumOf { it.totalDeliveredQty }.toString(),
                            records.sumOf { it.totalReturnedQty }.toString(),
                            "",
                            ""
                        )
                    )
                    val file = withContext(Dispatchers.IO) {
                        val ext = if (isPdf) "pdf" else "xlsx"
                        val outFile = ReportExporter.createExportFile(context, "lpg_exchanges", ext)
                        if (isPdf) {
                            ReportExporter.writePdfToFile(table, outFile)
                        } else {
                            ReportExporter.writeXlsxToFile(table, outFile)
                        }
                        outFile
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val mime = if (isPdf) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "C&A GAS — LPG Exchange Report")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, if (isPdf) "Share Exchange PDF" else "Share Exchange Excel"))
                } catch (e: Exception) {
                    viewModel.showMessage("Export failed: ${e.message ?: "Unable to share file"}")
                }
            }
        }
    }

    LaunchedEffect(authSession?.user?.id, authSession?.user?.role, isSplashVisible) {
        val active = authSession
        if (active == null) {
            welcomeShownSessionKey = null
            showRoleWelcomeOverlay = false
            showQrStickerSettings = false
            showPendingHoldAndAlerts = false
            showEmergencyOrdersAndDuty = false
            showStaffCoinsRewards = false
            showUniversalSmartBatchQr = false
            showJinuRefilling = false
            showOldEmptyCollector = false
            showQrReplacementAndPending = false
            showCentralQrDashboard = false
            showSmartExchange = false
            showSmartStaffOperations = false
            showLiveStaffTracking = false
            showDashboardCustomizer = false
            showAiAssistant = false
            showEnterpriseHub = false
            showSivanPurchase = false
            showBusinessIntelligenceHub = false
            viewModel.lockVehicleOpsAdminSession()
        } else if (!isSplashVisible) {
            val key = "${active.user.id}_${active.user.role.name}"
            if (welcomeShownSessionKey != key) {
                welcomeShownSessionKey = key
                showRoleWelcomeOverlay = true
                showQrStickerSettings = false
                showPendingHoldAndAlerts = false
                showEmergencyOrdersAndDuty = false
                showStaffCoinsRewards = false
                showUniversalSmartBatchQr = false
                showJinuRefilling = false
                showOldEmptyCollector = false
                showQrReplacementAndPending = false
                showCentralQrDashboard = false
                showSmartExchange = false
                showSmartStaffOperations = false
                showLiveStaffTracking = false
                showDashboardCustomizer = false
                showAiAssistant = false
                showEnterpriseHub = false
                showSivanPurchase = false
                showBusinessIntelligenceHub = false
            }
        }
    }

    LaunchedEffect(unreadNotificationCount, authSession != null) {
        if (authSession == null) {
            lastUnreadNotificationCount = -1
        } else {
            if (lastUnreadNotificationCount >= 0 && unreadNotificationCount > lastUnreadNotificationCount) {
                SoundEffectsManager.playNotificationBell(soundEnabled)
            }
            lastUnreadNotificationCount = unreadNotificationCount
        }
    }

    LaunchedEffect(unreadChatCount, showTeamChat, authSession != null) {
        if (authSession == null) {
            lastUnreadChatCount = -1
        } else {
            if (lastUnreadChatCount >= 0 && unreadChatCount > lastUnreadChatCount && !showTeamChat) {
                SoundEffectsManager.playChatMessageTone(soundEnabled)
            }
            lastUnreadChatCount = unreadChatCount
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentLifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()

    LaunchedEffect(isSplashVisible) {
        if (isSplashVisible) return@LaunchedEffect
        if (!checkedUpdateOnce) {
            checkedUpdateOnce = true
            runCatching { viewModel.checkForAppUpdateIfDue() }
        }
        while (true) {
            kotlinx.coroutines.delay(com.example.update.AppUpdateManager.AUTO_CHECK_COOLDOWN_MS)
            runCatching { viewModel.checkForAppUpdateIfDue() }
        }
    }

    val triggerBiometricUnlock: () -> Unit = {
        val fragmentActivity = context.findActivity() as? FragmentActivity
        if (fragmentActivity == null ||
            fragmentActivity.isFinishing ||
            fragmentActivity.isDestroyed ||
            !fragmentActivity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        ) {
            viewModel.showMessage("Biometric prompt unavailable right now. Sign in with Password / PIN.")
        } else {
            val roleLabel = when (biometricUnlockState.role) {
                UserRole.ADMIN -> "Admin"
                UserRole.OWNER_VIEW -> "Owner View"
                UserRole.SUPERVISOR -> "Supervisor (View-Only)"
                UserRole.STAFF -> "Staff"
                UserRole.GUEST -> "Guest Demo"
                null -> "User"
            }
            val userDisplay = biometricUnlockState.displayName.ifBlank { roleLabel }
            BiometricAuthManager.authenticate(
                activity = fragmentActivity,
                title = "C&A GAS",
                subtitle = "Unlock $roleLabel ($userDisplay) with Fingerprint or Face",
                negativeButtonText = "Use Password / PIN",
                onSuccess = {
                    SoundEffectsManager.playSuccessChime(soundEnabled)
                    viewModel.completeBiometricUnlock()
                },
                onError = { message ->
                    viewModel.showMessage(message)
                },
                onCancelled = { /* Stay on Login screen so user can tap retry or enter password */ }
            )
        }
    }

    LaunchedEffect(
        authSession == null,
        isSplashVisible,
        shouldAutoPromptBiometric,
        biometricUnlockState.isReadyForBiometric,
        biometricAvailability,
        currentLifecycleState
    ) {
        if (authSession == null &&
            !isSplashVisible &&
            currentLifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
            shouldAutoPromptBiometric &&
            biometricUnlockState.isReadyForBiometric &&
            biometricAvailability == BiometricAvailability.AVAILABLE
        ) {
            viewModel.consumeAutoPromptBiometric()
            triggerBiometricUnlock()
        }
    }

    val companyStockReport by viewModel.companyStockReport.collectAsStateWithLifecycle()
    val requiresFirstTimeAdminPinSetup by viewModel.requiresFirstTimeAdminPinSetup.collectAsStateWithLifecycle()

    // C&A GAS Next Update StateFlows (6-language RTL, Attendance, Customizer, Sad Reminders, Live GPS)
    val activeAppLanguage by viewModel.nextUpdate.activeLanguage.collectAsStateWithLifecycle()
    val dashboardConfig by viewModel.nextUpdate.dashboardConfig.collectAsStateWithLifecycle()
    val brandEmptyPending by viewModel.nextUpdate.brandEmptyPending.collectAsStateWithLifecycle()
    val activeSadReminders by viewModel.nextUpdate.activeSadReminders.collectAsStateWithLifecycle()
    val sadReminderConfig by viewModel.nextUpdate.sadReminderConfig.collectAsStateWithLifecycle()
    val staffBonusLeaderboard by viewModel.nextUpdate.staffLeaderboard.collectAsStateWithLifecycle()
    val gpsTrackingConfig by viewModel.nextUpdate.gpsConfig.collectAsStateWithLifecycle()
    val liveFleetSnapshot by viewModel.nextUpdate.liveFleetSnapshot.collectAsStateWithLifecycle()
    val nextValidAttendanceStep by viewModel.nextUpdate.nextValidAttendanceStep.collectAsStateWithLifecycle()
    val myTrackingSession by viewModel.nextUpdate.myTrackingSession.collectAsStateWithLifecycle()

    var hasGpsPermission by remember {
        mutableStateOf(com.example.location.StaffDutyLocationService.hasLocationPermission(context))
    }
    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (results[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasGpsPermission = granted
        viewModel.nextUpdate.handleGpsPermissionResult(granted, context)
    }

    LaunchedEffect(brandEmptyPending.size, activeAppLanguage) {
        if (brandEmptyPending.isNotEmpty() && authSession != null) {
            viewModel.nextUpdate.syncSadRemindersNow()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionsStatus()
    }

    LaunchedEffect(authSession?.user?.role, permissionsStatus.requiresNotificationPrompt) {
        if (authSession != null &&
            !promptedNotifPermission &&
            permissionsStatus.requiresNotificationPrompt &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            promptedNotifPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        viewModel.handleDriveConsentResult(res.resultCode, res.data)
    }

    val gmailConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        viewModel.handleGmailConsentResult(res.resultCode, res.data)
    }

    LaunchedEffect(driveConsentRequest) {
        driveConsentRequest?.let { pending ->
            try {
                driveConsentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
            } catch (_: Exception) {
                viewModel.dismissDriveConsentRequest()
            }
        }
    }

    LaunchedEffect(gmailConsentRequest) {
        gmailConsentRequest?.let { pending ->
            try {
                gmailConsentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
            } catch (_: Exception) {
                viewModel.dismissGmailConsentRequest()
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            SoundEffectsManager.playSuccessChime(soundEnabled)
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(warningAlert) {
        if (warningAlert != null) {
            SoundEffectsManager.playWarningTone(soundEnabled)
        }
    }

    var backgroundedAtMs by remember { mutableStateOf<Long?>(null) }
    DisposableEffect(lifecycleOwner, autoLogoutMode, authSession != null) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (authSession != null) {
                        backgroundedAtMs = System.currentTimeMillis()
                        if (autoLogoutMode == AutoLogoutMode.ON_MINIMIZE) {
                            SoundEffectsManager.playWarningTone(soundEnabled)
                            viewModel.lockSessionOnAutoLogout("Session locked automatically on minimize.")
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshPermissionsStatus()
                    viewModel.refreshBiometricAvailability()
                    viewModel.refreshInstallPermissionAfterSettingsReturn()
                    if (authSession != null) {
                        viewModel.checkForAppUpdateIfDue()
                    }
                    val pausedAt = backgroundedAtMs
                    backgroundedAtMs = null
                    if (authSession != null && pausedAt != null) {
                        val elapsed = System.currentTimeMillis() - pausedAt
                        val shouldLock = when (autoLogoutMode) {
                            AutoLogoutMode.OFF -> false
                            AutoLogoutMode.ON_MINIMIZE -> true
                            AutoLogoutMode.IDLE_5_MIN,
                            AutoLogoutMode.IDLE_15_MIN -> elapsed >= autoLogoutMode.idleTimeoutMs
                        }
                        if (shouldLock) {
                            SoundEffectsManager.playWarningTone(soundEnabled)
                            viewModel.lockSessionOnAutoLogout("Session locked by ${autoLogoutMode.label}.")
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val handleGoogleSignOut: () -> Unit = {
        signOutGoogle(
            credentialManager = runCatching { CredentialManager.create(context) }.getOrNull(),
            scope = scope,
            onPreSignOutCleanup = { viewModel.stopCloudSyncBeforeSignOut() }
        )
    }

    val session = authSession
    val density = LocalDensity.current
    var rootWidthPx by remember { mutableIntStateOf(0) }
    val useRail = remember(rootWidthPx, density) {
        rootWidthPx > 0 && with(density) { rootWidthPx.toDp() >= 600.dp }
    }
    var viewingVehicleDetail by rememberSaveable { mutableStateOf(false) }
    var viewingCompanyInventory by rememberSaveable { mutableStateOf(false) }
    var viewingLpgAnalytics by rememberSaveable { mutableStateOf(false) }
    var viewingReportsScreen by rememberSaveable { mutableStateOf(false) }
    var viewingAdminSettings by rememberSaveable { mutableStateOf(false) }
    var adminSettingsInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingStoreQuickModal by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAdminTabSwitch by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(authSession?.user?.id, authSession?.user?.role) {
        viewingReportsScreen = false
        viewingAdminSettings = false
        pendingStoreQuickModal = null
        pendingAdminTabSwitch = null
    }

    // Optional silent Android Quick Notification Actions bar synced with session & role permissions
    LaunchedEffect(
        authSession?.user?.id,
        authSession?.user?.role,
        notificationPreferences.quickActionsNotificationEnabled,
        currentSupervisorPermissions
    ) {
        val active = authSession
        if (active != null && notificationPreferences.quickActionsNotificationEnabled) {
            com.example.notifications.OperationsQuickNotificationManager.showOrUpdateOperationsNotification(
                context = context,
                role = active.user.role,
                supervisorPermissions = currentSupervisorPermissions
            )
        } else {
            com.example.notifications.OperationsQuickNotificationManager.dismissOperationsNotification(context)
        }
    }

    // Handle quick actions tapped from the Android notification bar with strict role enforcement
    LaunchedEffect(pendingQuickAction, authSession?.user?.id, authSession?.user?.role, currentSupervisorPermissions) {
        val action = pendingQuickAction ?: return@LaunchedEffect
        val active = authSession ?: return@LaunchedEffect
        val role = active.user.role
        when (action) {
            com.example.notifications.OperationsQuickNotificationManager.ACTION_START_DUTY -> {
                if (role.isReadOnlyRole) {
                    viewModel.showMessage("Owner View is read-only.")
                } else {
                    showSmartStaffOperations = true
                }
            }
            com.example.notifications.OperationsQuickNotificationManager.ACTION_STOCK_IN -> {
                when {
                    role == UserRole.ADMIN -> {
                        pendingStoreQuickModal = "STOCK_IN"
                        pendingAdminTabSwitch = AdminNavTab.STORE.name
                    }
                    role == UserRole.SUPERVISOR && com.example.data.model.SupervisorPermission.VIEW_INVENTORY_AND_STORE in currentSupervisorPermissions -> {
                        pendingAdminTabSwitch = AdminNavTab.STORE.name
                    }
                    else -> viewModel.showMessage("Access denied: Stock In is not authorized for your role.")
                }
            }
            com.example.notifications.OperationsQuickNotificationManager.ACTION_STOCK_OUT -> {
                when {
                    role == UserRole.ADMIN -> pendingAdminTabSwitch = AdminNavTab.VEHICLES.name
                    role == UserRole.SUPERVISOR && com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET in currentSupervisorPermissions -> {
                        pendingAdminTabSwitch = AdminNavTab.VEHICLES.name
                    }
                    role == UserRole.STAFF -> {
                        showSmartExchange = false
                        showSmartStaffOperations = false
                    }
                    else -> viewModel.showMessage("Access denied: Vehicle Operations are not authorized for your role.")
                }
            }
            com.example.notifications.OperationsQuickNotificationManager.ACTION_OPEN_REPORTS -> {
                if (role == UserRole.ADMIN || role == UserRole.OWNER_VIEW ||
                    (role == UserRole.SUPERVISOR && com.example.data.model.SupervisorPermission.VIEW_REPORTS in currentSupervisorPermissions)
                ) {
                    pendingAdminTabSwitch = AdminNavTab.REPORTS.name
                } else {
                    viewModel.showMessage("Access denied: Reports are not authorized for your role.")
                }
            }
        }
        onConsumeQuickAction()
    }

    val inMasterOverlay = showQrStickerSettings ||
        showPendingHoldAndAlerts ||
        showEmergencyOrdersAndDuty ||
        showStaffCoinsRewards ||
        showUniversalSmartBatchQr ||
        showJinuRefilling ||
        showOldEmptyCollector ||
        showQrReplacementAndPending ||
        showCentralQrDashboard ||
        showSmartExchange ||
        showVehicleQrTransfer ||
        showAdminStoreOperations ||
        showVehicleEmptyReturn ||
        showAdminPurchaseQr ||
        showSupplierEmptyReturn ||
        showAdminQrOperationsDashboard ||
        showStoreToVehicleQrLoading ||
        showAntiTheftSecurityCenter ||
        showSmartStaffOperations ||
        showLiveStaffTracking ||
        showAiAssistant ||
        showEnterpriseHub ||
        viewingReportsScreen ||
        viewingAdminSettings

    val showAdminBottomBar = session != null &&
        session.user.role != UserRole.STAFF &&
        session.user.role != UserRole.GUEST &&
        !useRail &&
        !viewingVehicleDetail &&
        !viewingCompanyInventory &&
        !viewingLpgAnalytics &&
        !inMasterOverlay
    val calcBottomClearanceDp = if (showAdminBottomBar) 92.dp else 20.dp

    CompositionLocalProvider(
        com.example.i18n.LocalAppLanguage provides activeAppLanguage,
        LocalLayoutDirection provides activeAppLanguage.layoutDirection,
        com.example.ui.screens.LocalOpenDailyManualSalesEntry provides viewModel::openAdminDailyManualSalesEntry
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.width != rootWidthPx) {
                    rootWidthPx = size.width
                }
            }
    ) {
        if (session == null) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    LoginScreen(
                        users = users,
                        loginError = loginError,
                        googleEmail = googleEmail,
                        workspaceState = workspaceState,
                        cloudBusy = cloudBusy,
                        isAuthenticating = isAuthenticating,
                        linkedStaffUsername = cloudLoginMetadata.linkedStaffUsername,
                        linkedStaffRole = cloudLoginMetadata.linkedStaffRole,
                        themePreset = themePreset,
                        darkModeEnabled = effectiveDarkMode,
                        soundEnabled = soundEnabled,
                        autoLoginEnabled = autoLoginEnabled,
                        adminCredentials = adminCredentials,
                        adminRecoveryState = adminRecoveryState,
                        ownerViewConfigured = ownerViewConfigured,
                        biometricUnlockState = biometricUnlockState,
                        biometricAvailability = biometricAvailability,
                        onRequestBiometricUnlock = triggerBiometricUnlock,
                        onThemeCycle = {
                            SoundEffectsManager.playTapTick(soundEnabled)
                            val next = ThemePreset.entries[(themePreset.ordinal + 1) % ThemePreset.entries.size]
                            viewModel.setThemePreset(next)
                        },
                        onToggleDarkMode = {
                            SoundEffectsManager.playTapTick(soundEnabled)
                            viewModel.toggleDarkMode()
                        },
                        onToggleSound = {
                            val next = !soundEnabled
                            viewModel.setSoundEnabled(next)
                            if (next) SoundEffectsManager.playSuccessChime(true)
                        },
                        onToggleAutoLogin = viewModel::setAutoLoginEnabled,
                        onJoinWorkspace = viewModel::joinWorkspace,
                        onCreateWorkspace = viewModel::createStandaloneWorkspace,
                        onRetryCloud = viewModel::retryCloudConnect,
                        onGoogleSignOut = handleGoogleSignOut,
                        onLogin = viewModel::login,
                        onLoginGuestDemo = viewModel::loginAsGuestDemo,
                        onSetupAdminCredentials = viewModel::setupInitialAdminCredentials,
                        onLoginAdminWithPassword = viewModel::loginAdminWithPassword,
                        onSetupOwnerViewPassword = viewModel::setupOwnerViewPassword,
                        onLoginOwnerViewWithPassword = viewModel::loginOwnerViewWithPassword,
                        onOpenAdminRecovery = { purpose -> viewModel.openAdminRecovery(purpose, googleEmail) },
                        onSendRecoveryCode = { email -> viewModel.sendAdminRecoveryCode(email) },
                        onVerifyPasswordReset = viewModel::verifyCodeAndResetAdminPassword,
                        onVerifyUsernameRecovery = viewModel::verifyCodeAndRecoverAdminUsername,
                        onUpdateRecoveredUsername = viewModel::updateAdminUsernameAfterRecovery,
                        onClearRecoveryError = viewModel::clearAdminRecoveryError,
                        onDismissRecovery = viewModel::dismissAdminRecovery,
                        activeLanguage = activeAppLanguage,
                        onSelectLanguage = viewModel.nextUpdate::selectLanguage,
                        onClearError = viewModel::clearLoginError,
                        phoneOtpState = phoneOtpState,
                        firstTimeRegState = firstTimeRegState,
                        onSendUaeOtp = { phone ->
                            val activity = context.findActivity() as? FragmentActivity
                            if (activity != null) {
                                viewModel.startUaePhoneOtp(activity, phone, isResend = false)
                            } else {
                                viewModel.showMessage("SMS OTP requires an active screen context.")
                            }
                        },
                        onResendUaeOtp = { phone ->
                            val activity = context.findActivity() as? FragmentActivity
                            if (activity != null) {
                                viewModel.startUaePhoneOtp(activity, phone, isResend = true)
                            } else {
                                viewModel.showMessage("SMS OTP requires an active screen context.")
                            }
                        },
                        onVerifyUaeOtp = viewModel::verifyUaePhoneOtp,
                        onCompleteFirstTimeRegWithPin = viewModel::completeFirstTimeRegistrationWithExistingPin,
                        onResetPhoneOtp = viewModel::resetPhoneOtpState
                    )
                }
            }
        } else if (session.user.role == UserRole.GUEST) {
            // STRICT ZERO-DATA-LEAK GUEST DEMO ISOLATION:
            // Never mount production Admin/Owner/Staff dashboards, Room data, Firestore sync, Settings, or Security Center.
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    com.example.ui.screens.GuestDemoRootScreen(
                        darkModeEnabled = effectiveDarkMode,
                        onToggleDarkMode = {
                            SoundEffectsManager.playTapTick(soundEnabled)
                            viewModel.toggleDarkMode()
                        },
                        onLogout = viewModel::logout
                    )
                }
            }
        } else if (session.user.role == UserRole.STAFF) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showEmergencyOrdersAndDuty) {
                        EmergencyOrdersAndDutyScreen(
                            viewerRole = UserRole.STAFF,
                            viewerUserId = session.user.id,
                            staffUsers = users.filter { it.role == UserRole.STAFF },
                            dutySchedules = masterDutySchedules,
                            emergencyOrders = masterEmergencyOrders,
                            emergencyResponses = masterEmergencyResponses,
                            emergencyClaims = masterEmergencyClaims,
                            onCreateEmergencyOrder = viewModel.master::createEmergencyOrder,
                            onRespondToEmergencyOrder = { orderId, status, msg, avail, eta, isNextShift ->
                                viewModel.master.respondToEmergencyOrder(
                                    orderId = orderId,
                                    status = status,
                                    staffMessage = msg,
                                    availabilityNote = avail,
                                    eta = eta,
                                    isNextShift = isNextShift
                                )
                            },
                            onSubmitDeliveryClaim = { orderId, bill, photoUri, customer ->
                                viewModel.master.submitEmergencyDeliveryClaim(
                                    orderId = orderId,
                                    billNumber = bill,
                                    billPhotoUri = photoUri,
                                    customerName = customer
                                )
                            },
                            onReviewDeliveryClaim = { _, _, _ -> },
                            onSaveDutySchedule = { _ -> },
                            onBack = { showEmergencyOrdersAndDuty = false }
                        )
                    } else if (showSmartExchange) {
                        val staffOp = com.example.data.model.SmartExchangeOperation.entries
                            .firstOrNull { it.name == smartExchangeInitialOperationName }
                            ?: com.example.data.model.SmartExchangeOperation.FULL_CYLINDER_DELIVERY
                        SmartExchangeHost(
                            viewModel = viewModel,
                            viewerRole = UserRole.STAFF,
                            actorDisplayName = session.user.displayName,
                            staffPermissions = currentStaffPermissions,
                            products = activeProducts,
                            vehicles = vehicles,
                            assignedVehicleId = session.assignedVehicle?.id,
                            knownCustomerNames = recentCustomerNames,
                            pendingRecords = smartCustomerEmptyPending,
                            auditEvents = smartAuditEvents,
                            isReadOnly = false,
                            initialOperation = staffOp,
                            onBack = { showSmartExchange = false }
                        )
                    } else if (showUniversalSmartBatchQr) {
                        val wf = SmartQrBatchWorkflow.entries.firstOrNull { it.name == initialSmartBatchWorkflowName }
                            ?: SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE
                        UniversalSmartBatchQrScreen(
                            viewerRole = UserRole.STAFF,
                            actorDisplayName = session.user.displayName,
                            initialWorkflow = wf,
                            vehicles = vehicles,
                            users = users,
                            products = activeProducts,
                            assignedVehicleId = session.assignedVehicle?.id,
                            isManualStockUnlocked = isCurrentUserManualStockUnlocked,
                            onValidateQr = viewModel.qrSmart::validateBatchScan,
                            onCommitBatch = { workflow, qrIds, srcVeh, dstVeh, custName, custPhone, supName, note, allowedProdIds, onOk ->
                                viewModel.qrSmart.commitBatchScan(
                                    workflow = workflow,
                                    qrCodeIds = qrIds,
                                    sourceVehicleId = srcVeh,
                                    targetVehicleId = dstVeh,
                                    customerName = custName,
                                    customerPhone = custPhone,
                                    supplierName = supName,
                                    notes = note,
                                    allowedProductIds = allowedProdIds,
                                    onSuccess = onOk
                                )
                            },
                            onGenerateReplacementQrsInline = { prodId, count, oldQr, custName, vehId, reason, onGenerated ->
                                viewModel.qrSmart.generateReplacementQrsInline(
                                    productId = prodId,
                                    count = count,
                                    oldQrCodeId = oldQr,
                                    customerName = custName,
                                    vehicleId = vehId,
                                    reason = reason
                                ) { res ->
                                    if (res.generatedQrIds.isNotEmpty()) onGenerated(res.generatedQrIds)
                                }
                            },
                            onSwitchToManualEntry = { showUniversalSmartBatchQr = false },
                            onBack = { showUniversalSmartBatchQr = false }
                        )
                    } else if (showJinuRefilling) {
                        JinuRefillingScreen(
                            viewerRole = UserRole.STAFF,
                            actorDisplayName = session.user.displayName,
                            allRefillOrders = smartJinuOrders,
                            pendingRefillOrders = smartPendingJinuRefills,
                            onOpenBatchScanner = { wf ->
                                initialSmartBatchWorkflowName = wf.name
                                showJinuRefilling = false
                                showUniversalSmartBatchQr = true
                            },
                            onBack = { showJinuRefilling = false }
                        )
                    } else if (showOldEmptyCollector) {
                        OldEmptyCollectorScreen(
                            viewerRole = UserRole.STAFF,
                            viewerUserId = session.user.id,
                            products = activeProducts,
                            oldEmptyCollections = smartOldEmptyCollections,
                            staffAllocations = smartStaffAllocations,
                            onOpenBatchCollectorScanner = {
                                initialSmartBatchWorkflowName = SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR.name
                                showOldEmptyCollector = false
                                showUniversalSmartBatchQr = true
                            },
                            onRegisterNewOldEmptyWithSpareQr = viewModel.qrSmart::registerNewOldEmptyWithSpareQr,
                            onProcessOldEmptyCollection = viewModel.qrSmart::processOldEmptyCollection,
                            onBack = { showOldEmptyCollector = false }
                        )
                    } else if (showQrReplacementAndPending) {
                        QrReplacementAndPendingScreen(
                            viewerRole = UserRole.STAFF,
                            viewerUserId = session.user.id,
                            activeCylinders = qrCylinders,
                            replacements = smartReplacements,
                            pendingReplacements = smartPendingReplacements,
                            customerEmptyPendingRecords = smartCustomerEmptyPending,
                            staffAllocations = smartStaffAllocations,
                            onSubmitDamagedReplacement = viewModel.qrSmart::submitDamagedQrReplacement,
                            onApprovePendingReplacement = viewModel.qrSmart::approvePendingQrReplacement,
                            onRejectPendingReplacement = viewModel.qrSmart::rejectPendingQrReplacement,
                            onOpenEmptyPendingReturnScanner = {
                                initialSmartBatchWorkflowName = SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN.name
                                showQrReplacementAndPending = false
                                showUniversalSmartBatchQr = true
                            },
                            onBack = { showQrReplacementAndPending = false }
                        )
                    } else if (showPendingHoldAndAlerts) {
                        PendingHoldAndAlertsScreen(
                            viewerRole = UserRole.STAFF,
                            viewerUserId = session.user.id,
                            pendingEmptyReturns = masterAllPendingEmptyReturns.filter { it.staffId == session.user.id },
                            registrationRequests = masterQrRegRequests.filter { it.staffId == session.user.id },
                            invalidScanAlerts = emptyList(),
                            onConfirmStorePhysicalReceiving = { _ -> },
                            onApproveQrRegistration = { _, _ -> },
                            onRejectQrRegistration = { _, _ -> },
                            onUpdateInvalidScanReview = { _, _ -> },
                            onBack = { showPendingHoldAndAlerts = false }
                        )
                    } else if (showSivanPurchase) {
                        SivanPurchaseHost(
                            viewModel = viewModel,
                            currentUser = session.user,
                            assignedVehicle = session.assignedVehicle,
                            allUsers = users,
                            allVehicles = vehicles,
                            staffPermissions = currentStaffPermissions,
                            initialTab = sivanPurchaseInitialTab,
                            onBack = { showSivanPurchase = false }
                        )
                    } else if (showCustomerMaster) {
                        CustomerMasterHost(
                            viewModel = viewModel,
                            currentUser = session.user,
                            startInCreateMode = customerMasterCreateMode,
                            onStartSmartQrForCustomer = { customer, op ->
                                showCustomerMaster = false
                                customerMasterCreateMode = false
                                smartQrPreselectedCustomerId = customer.id
                                smartQrInitialOperationName = op.name
                                showSmartQrScanMaster = true
                            },
                            onBack = {
                                showCustomerMaster = false
                                customerMasterCreateMode = false
                            }
                        )
                    } else if (showSmartQrScanMaster) {
                        SmartQrScanMasterHost(
                            viewModel = viewModel,
                            currentUser = session.user,
                            assignedVehicle = session.assignedVehicle,
                            vehicles = vehicles,
                            products = activeProducts,
                            staffPermissions = currentStaffPermissions,
                            initialOperationName = smartQrInitialOperationName,
                            preselectedCustomerId = smartQrPreselectedCustomerId,
                            onBack = {
                                showSmartQrScanMaster = false
                                smartQrPreselectedCustomerId = null
                            }
                        )
                    } else if (showSimpleStaffQrScanner) {
                        val staffOwnBatches = remember(staffQrBatches, session.user.id) {
                            staffQrBatches.filter { it.staffId == session.user.id }
                        }
                        SimpleStaffQrScannerScreen(
                            staffUser = session.user,
                            assignedVehicle = session.assignedVehicle,
                            allVehicles = vehicles,
                            businessDate = selectedDate,
                            authorizedOperations = authorizedStaffQrOperations,
                            recentBatches = staffOwnBatches,
                            onResolveQrCode = viewModel::resolveStaffQrProduct,
                            onSaveBatchEntry = viewModel::commitStaffQrBatch,
                            onSyncPendingBatches = viewModel::syncPendingStaffQrBatches,
                            onBack = { showSimpleStaffQrScanner = false },
                            availableProductsForQuickSelect = activeProducts
                        )
                    } else if (showVehicleQrTransfer) {
                        val staffCanVtf = StaffFeaturePermission.STAFF_QR_SCANNER in currentStaffPermissions &&
                            StaffFeaturePermission.VEHICLE_TRANSFER in currentStaffPermissions
                        val staffOwnTransfers = remember(vehicleQrTransfers, session.user.id, session.assignedVehicle?.id) {
                            vehicleQrTransfers.filter {
                                it.staffId == session.user.id ||
                                    (session.assignedVehicle != null &&
                                        (it.fromVehicleId == session.assignedVehicle.id || it.toVehicleId == session.assignedVehicle.id))
                            }
                        }
                        com.example.ui.screens.VehicleStockTransferScreen(
                            role = UserRole.STAFF,
                            canStaffScanQr = staffCanVtf,
                            defaultFromVehicleId = session.assignedVehicle?.id,
                            vehicles = vehicles,
                            products = activeProducts,
                            vehicleOverviews = emptyList(),
                            transfers = staffOwnTransfers,
                            onResolveQr = viewModel::resolveVehicleTransferQr,
                            onCommitTransfer = viewModel::commitVehicleQrTransfer,
                            onRecordAdminCorrection = viewModel::recordAdminVehicleTransferCorrection,
                            onSyncPendingTransfers = viewModel::syncPendingVehicleQrTransfersNow,
                            onBack = { showVehicleQrTransfer = false }
                        )
                    } else if (showVehicleEmptyReturn) {
                        val staffVehEmptyTotal = staffVehicleRows.sumOf { it.emptyBalance }
                        val storeEmptyTotal = storeRows.sumOf { it.storeEmptyBalance }
                        com.example.ui.screens.VehicleEmptyReturnScreen(
                            viewerRole = UserRole.STAFF,
                            currentUserId = session.user.id,
                            selectedDate = selectedDate,
                            assignedVehicle = session.assignedVehicle,
                            vehicles = vehicles,
                            products = activeProducts,
                            batches = vehicleEmptyReturnBatches,
                            allItems = vehicleEmptyReturnItems,
                            vehicleEmptyStockTotal = staffVehEmptyTotal,
                            storeEmptyStockTotal = storeEmptyTotal,
                            initialFocusBatchKey = vehicleEmptyReturnFocusKey,
                            onResolveQrForReturn = viewModel::resolveQrForVehicleEmptyReturn,
                            onResolveQrForReturnWithKind = viewModel::resolveQrForVehicleEmptyReturn,
                            onSubmitReturn = viewModel::submitVehicleEmptyReturn,
                            onSubmitReturnWithKind = viewModel::submitVehicleEmptyReturn,
                            onSubmitAdminManualReturn = viewModel::submitAdminManualVehicleEmptyReturn,
                            onVerifyItemByAdminQr = viewModel::verifyVehicleEmptyReturnCylinderQr,
                            onConfirmStoreReceive = viewModel::confirmVehicleEmptyReturnStoreReceive,
                            onBack = {
                                showVehicleEmptyReturn = false
                                vehicleEmptyReturnFocusKey = null
                            }
                        )
                    } else if (showStoreToVehicleQrLoading) {
                        val ownVehicleOverview = remember(session.assignedVehicle, staffVehicleRows) {
                            session.assignedVehicle?.let { v ->
                                listOf(
                                    com.example.data.model.VehicleOverview(
                                        vehicle = v,
                                        totalOldFull = staffVehicleRows.sumOf { it.oldFull },
                                        totalFullReceived = staffVehicleRows.sumOf { it.fullReceived },
                                        totalFull = staffVehicleRows.sumOf { it.totalFull },
                                        totalCustomerSales = staffVehicleRows.sumOf { it.customerSales },
                                        totalFullBalance = staffVehicleRows.sumOf { it.fullBalance },
                                        totalOldEmpty = staffVehicleRows.sumOf { it.oldEmpty },
                                        totalCustomerEmptyReceived = staffVehicleRows.sumOf { it.customerEmptyReceived },
                                        totalEmptyReturnedToStore = staffVehicleRows.sumOf { it.emptyReturnedToStore },
                                        totalEmptyBalance = staffVehicleRows.sumOf { it.emptyBalance }
                                    )
                                )
                            } ?: emptyList()
                        }
                        com.example.ui.screens.StoreToVehicleQrLoadingScreen(
                            actor = session.user,
                            assignedVehicle = session.assignedVehicle,
                            allVehicles = listOfNotNull(session.assignedVehicle),
                            vehicleOverviews = ownVehicleOverview,
                            storeRows = storeRows,
                            products = activeProducts,
                            allLoadingBatches = staffQrBatches.filter {
                                session.assignedVehicle != null && it.vehicleId == session.assignedVehicle.id
                            },
                            businessDate = selectedDate,
                            onValidateQr = viewModel::validateStoreToVehicleQrLoading,
                            onCommitQrLoading = viewModel::commitStoreToVehicleQrLoading,
                            onCommitAdminManualLoading = viewModel::commitAdminManualStoreToVehicleLoading,
                            onBack = { showStoreToVehicleQrLoading = false }
                        )
                    } else if (showAntiTheftSecurityCenter) {
                        AntiTheftSecurityCenterHost(
                            viewModel = viewModel,
                            actor = session.user,
                            assignedVehicle = session.assignedVehicle,
                            allVehicles = vehicles,
                            allUsers = users,
                            activeProducts = activeProducts,
                            selectedDate = selectedDate,
                            filterForStaff = true,
                            onBack = { showAntiTheftSecurityCenter = false }
                        )
                    } else {
                        val staffOwnCoinTxs = remember(masterVehicleCoinTransactions, session.user.id, session.assignedVehicle?.id) {
                            masterVehicleCoinTransactions.filter {
                                it.staffId == session.user.id || (session.assignedVehicle != null && it.vehicleId == session.assignedVehicle.id)
                            }
                        }
                        val staffOwnCoinLedger = remember(masterCylinderCoinLedger, session.user.id, session.assignedVehicle?.id) {
                            masterCylinderCoinLedger.filter {
                                it.staffId == session.user.id || (session.assignedVehicle != null && it.vehicleId == session.assignedVehicle.id)
                            }
                        }
                        StaffDashboardScreen(
                            staffUser = session.user,
                            assignedVehicle = session.assignedVehicle,
                            allVehicles = vehicles,
                            selectedDate = selectedDate,
                            vehicleRows = staffVehicleRows,
                            storeRows = storeRows,
                            products = activeProducts,
                            categories = categories,
                            allTransactions = allTransactions,
                            pendingCustomers = staffVehiclePendingRows,
                            recentCustomerNames = recentCustomerNames,
                            isOnlineSynced = workspaceState is WorkspaceConnectionState.Connected,
                            autoLoginEnabled = autoLoginEnabled,
                            autoLogoutMode = autoLogoutMode,
                            darkModeEnabled = effectiveDarkMode,
                            onToggleDarkMode = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                viewModel.toggleDarkMode()
                            },
                            onAutoLoginChanged = viewModel::setAutoLoginEnabled,
                            onAutoLogoutModeChanged = viewModel::setAutoLogoutMode,
                            onDateSelected = viewModel::setSelectedDate,
                            onRecordTransaction = { type, pId, vId, qty, notes, custName, empNow ->
                                viewModel.recordTransaction(
                                    type = type,
                                    productId = pId,
                                    vehicleId = vId,
                                    quantity = qty,
                                    notes = notes,
                                    customerName = custName,
                                    emptyCollectedNow = empNow,
                                    enforceManualLock = false
                                )
                            },
                            onRecordBatchTransactions = { type, items, vId, notes, company, custName ->
                                viewModel.recordBatchTransactions(
                                    type = type,
                                    items = items,
                                    vehicleId = vId,
                                    notes = notes,
                                    purchaseCompanyName = company,
                                    customerName = custName,
                                    enforceManualLock = false
                                )
                            },
                            onRecordCustomerProductChange = { mode, retId, givId, vId, qty, custName, notes ->
                                viewModel.recordCustomerProductChange(
                                    mode = mode,
                                    returnedProductId = retId,
                                    givenProductId = givId,
                                    vehicleId = vId,
                                    quantity = qty,
                                    customerName = custName,
                                    notes = notes
                                )
                            },
                            onRecordMultiCustomerProductChange = { mode, retItems, givItems, vId, custName, notes ->
                                viewModel.recordMultiCustomerProductChange(
                                    mode = mode,
                                    returnedItems = retItems,
                                    givenItems = givItems,
                                    vehicleId = vId,
                                    customerName = custName,
                                    notes = notes
                                )
                            },
                            onSubmitStoreTransferRequest = viewModel::submitStaffStoreTransferRequest,
                            onSubmitBatchStoreTransferRequests = viewModel::submitStaffStoreTransferRequests,
                            onTransferBetweenVehicles = { srcId, dstId, prodId, fullQty, emptyQty, extraFullQty, extraEmptyQty, notes ->
                                viewModel.transferBetweenVehicles(
                                    sourceVehicleId = srcId,
                                    targetVehicleId = dstId,
                                    productId = prodId,
                                    fullQuantity = fullQty,
                                    emptyQuantity = emptyQty,
                                    notes = notes,
                                    extraFullQuantity = extraFullQty,
                                    extraEmptyQuantity = extraEmptyQty
                                )
                            },
                            todayAttendance = myTodayAttendance,
                            onPunchDutyStage = viewModel::punchStaffDuty,
                            myStoreTransferRequests = myStoreTransferRequests,
                            unreadNotificationCount = unreadNotificationCount,
                            unreadChatCount = unreadChatCount,
                            onOpenNotificationsBell = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                toggleHeaderPanel("notifications")
                            },
                            onOpenTeamChat = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                viewModel.markChatRead()
                                toggleHeaderPanel("chat")
                            },
                            appUpdateState = appUpdateState,
                            onOpenAppUpdate = {
                                toggleHeaderPanel("update")
                                if (showAppUpdateDialog) {
                                    viewModel.checkForAppUpdateIfDue()
                                }
                            },
                            onDismissAppUpdateBanner = viewModel::dismissAppUpdateBanner,
                            allowedFeatures = currentStaffPermissions,
                            qrRegisteredCount = qrCylinders.size,
                            onOpenQrScanFolder = {},
                            staffPersonalCoins = masterStaffPersonalCoins,
                            staffOwnCoinTransactions = staffOwnCoinTxs,
                            staffOwnCoinLedger = staffOwnCoinLedger,
                            onOpenEmergencyOrders = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showEmergencyOrdersAndDuty = true
                            },
                            onOpenPendingHoldAndAlerts = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showPendingHoldAndAlerts = true
                            },
                            jinuPendingCount = smartPendingJinuRefills.size,
                            customerEmptyPendingCount = smartCustomerEmptyPending.sumOf { it.emptyPendingQty },
                            onOpenSmartExchange = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                smartExchangeInitialOperationName = com.example.data.model.SmartExchangeOperation.FULL_CYLINDER_DELIVERY.name
                                showSmartExchange = true
                            },
                            onOpenSmartExchangeOperation = { op ->
                                SoundEffectsManager.playTapTick(soundEnabled)
                                smartExchangeInitialOperationName = op.name
                                showSmartExchange = true
                            },
                            pendingStoreReceiveCount = masterActivePendingEmptyHolds.size + smartOldEmptyCollections.count { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" },
                            onOpenSmartBatchQr = {},
                            onOpenJinuRefilling = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showJinuRefilling = true
                            },
                            onOpenOldEmptyCollector = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showOldEmptyCollector = true
                            },
                            onOpenQrReplacementAndPending = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showQrReplacementAndPending = true
                            },
                            onOpenDifferentGasReturn = {
                                editingDifferentGasReturn = null
                                differentGasReturnLockStore = false
                                differentGasReturnVehicleId = session.assignedVehicle?.id
                                showDifferentGasReturnDialog = true
                            },
                            onOpenReturnHistory = {
                                showDifferentGasReturnHistory = true
                            },
                            externalSearchQuery = pendingStaffSearchQuery,
                            onConsumeExternalSearch = { pendingStaffSearchQuery = null },
                            onOpenGlobalQuickSearch = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showGlobalQuickSearch = true
                            },
                            myActiveEmptyPending = masterActivePendingEmptyHolds.filter { it.staffId == session.user.id },
                            isManualStockUnlocked = isCurrentUserManualStockUnlocked,
                            verifiedVehicleOpsAdminName = verifiedVehicleOpsAdminName,
                            onAuthorizeVehicleOpsWithAdminPin = viewModel::authorizeVehicleOpsWithAdminPin,
                            onLockVehicleOpsAdminSession = viewModel::lockVehicleOpsAdminSession,
                            activeLanguage = activeAppLanguage,
                            onSelectLanguage = viewModel.nextUpdate::selectLanguage,
                            dashboardConfig = dashboardConfig,
                            nextAttendanceStep = nextValidAttendanceStep,
                            brandEmptyPending = brandEmptyPending,
                            activeSadReminders = activeSadReminders,
                            myTrackingSession = myTrackingSession,
                            hasGpsPermission = hasGpsPermission,
                            onExecuteAttendanceStep = { step ->
                                viewModel.nextUpdate.executeAttendanceStep(step, context)
                            },
                            onOpenStaffOperations = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showSmartStaffOperations = true
                            },
                            onOpenLiveGpsStatus = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showLiveStaffTracking = true
                            },
                            onRequestGpsPermission = {
                                gpsPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onOpenCustomizeDashboard = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showDashboardCustomizer = true
                            },
                            onOpenAiAssistant = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showAiAssistant = true
                            },
                            onOpenEnterpriseHub = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showEnterpriseHub = true
                            },
                            onOpenSimpleQrScanner = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showSmartQrScanMaster = true
                            },
                            onOpenVehicleQrTransfer = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showVehicleQrTransfer = true
                            },
                            onOpenVehicleEmptyReturn = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                vehicleEmptyReturnFocusKey = null
                                showVehicleEmptyReturn = true
                            },
                            onOpenStoreToVehicleQrLoading = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showStoreToVehicleQrLoading = true
                            },
                            onOpenAntiTheftSecurityCenter = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                showAntiTheftSecurityCenter = true
                            },
                            pendingEmptyReturnCount = vehicleEmptyReturnBatches
                                .filter { it.staffId == session.user.id }
                                .sumOf { it.pendingQty },
                            staffQrBatches = staffQrBatches.filter {
                                it.staffId == session.user.id ||
                                    (session.assignedVehicle != null && it.vehicleId == session.assignedVehicle.id)
                            },
                            onOpenCustomerMaster = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                customerMasterCreateMode = false
                                showCustomerMaster = true
                            },
                            onCreateNewCustomer = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                customerMasterCreateMode = true
                                showCustomerMaster = true
                            },
                            onOpenSmartQrOperation = { op ->
                                SoundEffectsManager.playTapTick(soundEnabled)
                                smartQrInitialOperationName = op.name
                                showSmartQrScanMaster = true
                            },
                            onOpenSivanPurchase = {
                                if (com.example.data.repository.SivanPurchaseCoordinator.isSivanAccount(session.user)) {
                                    SoundEffectsManager.playTapTick(soundEnabled)
                                    sivanPurchaseInitialTab = 0
                                    showSivanPurchase = true
                                }
                            },
                            onOpenStaffManualOperations = {
                                SoundEffectsManager.playTapTick(soundEnabled)
                                viewModel.openStaffManualOperations()
                            },
                            sivanPendingReceivingCount = sivanPendingBatches.size,
                            operatingMode = operatingMode,
                            onLogout = viewModel::logout
                        )
                    }
                }
            }
        } else if (session.user.role == UserRole.ADMIN && requiresFirstTimeAdminPinSetup) {
            com.example.ui.screens.AdminPinSetupScreen(
                adminDisplayName = session.user.displayName,
                onSubmitAdminPin = viewModel::setupAdminPin,
                onSetupCompleted = {},
                onLogout = viewModel::logout
            )
        } else {
            // Subscribe to Admin/Owner/Supervisor report flows when signed into Admin, Owner View, or Supervisor
            viewModel.monthlySalesReport.collectAsStateWithLifecycle()
            viewModel.productWiseSales.collectAsStateWithLifecycle()
            viewModel.staffWiseSales.collectAsStateWithLifecycle()

            val isReadOnly = session.user.role.isReadOnlyRole
            val isSupervisor = session.user.role == UserRole.SUPERVISOR
            val navTabs = remember(session.user.role, currentSupervisorPermissions) {
                when (session.user.role) {
                    UserRole.ADMIN -> AdminNavTab.entries
                    // Strictly View-Only Owner & Supervisor: identical monitoring tabs, zero Settings access
                    UserRole.OWNER_VIEW, UserRole.SUPERVISOR -> listOf(
                        AdminNavTab.DASHBOARD,
                        AdminNavTab.STORE,
                        AdminNavTab.VEHICLES,
                        AdminNavTab.REPORTS
                    )
                    else -> listOf(AdminNavTab.DASHBOARD)
                }
            }
            var currentTab by rememberSaveable { mutableStateOf(AdminNavTab.DASHBOARD) }

            LaunchedEffect(navTabs) {
                if (currentTab !in navTabs) {
                    currentTab = AdminNavTab.DASHBOARD
                }
            }

            LaunchedEffect(pendingAdminTabSwitch, navTabs) {
                val targetName = pendingAdminTabSwitch ?: return@LaunchedEffect
                val targetTab = AdminNavTab.entries.firstOrNull { it.name == targetName }
                if (targetTab != null && targetTab in navTabs) {
                    currentTab = targetTab
                    viewingVehicleDetail = false
                    viewingCompanyInventory = false
                    viewingLpgAnalytics = false
                    viewingReportsScreen = false
                    viewingAdminSettings = false
                }
                pendingAdminTabSwitch = null
            }

            val showBottomBar = showAdminBottomBar

            val isDarkChrome = LocalIsDarkTheme.current || effectiveDarkMode
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showBottomBar) {
                        Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = if (isDarkChrome) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f) else IceBlueBorder
                            )
                            NavigationBar(
                                containerColor = if (isDarkChrome) ObsidianDeep else PureWhite,
                                tonalElevation = 0.dp,
                                windowInsets = androidx.compose.material3.NavigationBarDefaults.windowInsets
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    val tabLabel = when (tab) {
                                        AdminNavTab.DASHBOARD -> com.example.i18n.tr(com.example.i18n.StrKey.NAV_DASHBOARD)
                                        AdminNavTab.STORE -> "Store"
                                        AdminNavTab.VEHICLES -> com.example.i18n.tr(com.example.i18n.StrKey.NAV_VEHICLES)
                                        AdminNavTab.REPORTS -> "Reports"
                                        AdminNavTab.SETTINGS -> if (session.user.role == UserRole.ADMIN) "Settings" else "More"
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            viewingVehicleDetail = false
                                            viewingCompanyInventory = false
                                            viewingLpgAnalytics = false
                                            viewingReportsScreen = false
                                            viewingAdminSettings = false
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel
                                            )
                                        },
                                        label = { Text(tabLabel, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = if (isDarkChrome) ElectricBlueGlow else RoyalBluePrimary,
                                            selectedTextColor = if (isDarkChrome) ArcticWhite else RoyalBluePrimary,
                                            indicatorColor = if (isDarkChrome) ElectricBlueBright.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = if (isDarkChrome) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = if (isDarkChrome) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail && !viewingVehicleDetail && !viewingCompanyInventory && !viewingLpgAnalytics && !inMasterOverlay) {
                            NavigationRail(
                                containerColor = if (isDarkChrome) ObsidianDeep else PureWhite,
                                modifier = Modifier.statusBarsPadding(),
                                header = {
                                    val railLogo = com.example.ui.components.rememberBrandEmblemBitmap()
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                                    ) {
                                        if (railLogo != null) {
                                            androidx.compose.foundation.Image(
                                                bitmap = railLogo,
                                                contentDescription = "C&A GAS Official Logo",
                                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .testTag("navigation_rail_ca_gas_logo")
                                            )
                                        }
                                        Text(
                                            text = "C&A GAS",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                                            color = if (isDarkChrome) ArcticWhite else com.example.ui.theme.CaGasLogoBlue
                                        )
                                    }
                                }
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    val tabLabel = when (tab) {
                                        AdminNavTab.DASHBOARD -> com.example.i18n.tr(com.example.i18n.StrKey.NAV_DASHBOARD)
                                        AdminNavTab.STORE -> "Store"
                                        AdminNavTab.VEHICLES -> com.example.i18n.tr(com.example.i18n.StrKey.NAV_VEHICLES)
                                        AdminNavTab.REPORTS -> "Reports"
                                        AdminNavTab.SETTINGS -> if (session.user.role == UserRole.ADMIN) "Settings" else "More"
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            viewingVehicleDetail = false
                                            viewingCompanyInventory = false
                                            viewingLpgAnalytics = false
                                            viewingReportsScreen = false
                                            viewingAdminSettings = false
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel
                                            )
                                        },
                                        label = { Text(tabLabel) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = if (isDarkChrome) ElectricBlueGlow else RoyalBluePrimary,
                                            selectedTextColor = if (isDarkChrome) ArcticWhite else RoyalBluePrimary,
                                            indicatorColor = if (isDarkChrome) ElectricBlueBright.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = if (isDarkChrome) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = if (isDarkChrome) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        val effectiveTab = if (currentTab !in navTabs) {
                            AdminNavTab.DASHBOARD
                        } else {
                            currentTab
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            AnimatedContent(
                                targetState = Triple(
                                    when {
                                        !isReadOnly && showQrStickerSettings -> "QR_STICKER_SETTINGS"
                                        showCentralQrDashboard -> "CENTRAL_QR_DASHBOARD"
                                        showStaffQrBatchHistory -> "STAFF_QR_BATCH_HISTORY"
                                        showVehicleQrTransfer -> "VEHICLE_QR_TRANSFER"
                                        showAdminStoreOperations -> "ADMIN_STORE_OPERATIONS"
                                        showVehicleEmptyReturn -> "VEHICLE_EMPTY_RETURN"
                                        showAdminPurchaseQr -> "ADMIN_PURCHASE_QR"
                                        showSupplierEmptyReturn -> "SUPPLIER_EMPTY_RETURN"
                                        showAdminQrOperationsDashboard -> "ADMIN_QR_OPS_DASHBOARD"
                                        showStoreToVehicleQrLoading -> "STORE_TO_VEHICLE_QR_LOADING"
                                        showAntiTheftSecurityCenter -> "ANTI_THEFT_SECURITY_CENTER"
                                        showSivanPurchase -> "SIVAN_PURCHASE"
                                        showCustomerMaster -> "CUSTOMER_MASTER"
                                        showSmartQrScanMaster -> "SMART_QR_SCAN_MASTER"
                                        showSmartExchange -> "SMART_EXCHANGE"
                                        !isReadOnly && showUniversalSmartBatchQr -> "UNIVERSAL_SMART_BATCH_QR"
                                        showJinuRefilling -> "JINU_REFILLING"
                                        showOldEmptyCollector -> "OLD_EMPTY_COLLECTOR"
                                        showQrReplacementAndPending -> "QR_REPLACE_PENDING"
                                        showStaffCoinsRewards -> "STAFF_COINS_REWARDS"
                                        showEmergencyOrdersAndDuty -> "EMERGENCY_DUTY"
                                        showPendingHoldAndAlerts -> "PENDING_HOLD_ALERTS"
                                        showBusinessIntelligenceHub -> "BI_SECURITY_HUB"
                                        viewingReportsScreen -> "REPORTS_SCREEN"
                                        session.user.role == UserRole.ADMIN && viewingAdminSettings -> "ADMIN_SETTINGS"
                                        viewingLpgAnalytics -> "ANALYTICS"
                                        viewingCompanyInventory -> "INVENTORY"
                                        else -> ""
                                    },
                                    viewingVehicleDetail,
                                    effectiveTab
                                ),
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(220)) +
                                        slideInVertically(animationSpec = tween(220)) { it / 28 })
                                        .togetherWith(fadeOut(animationSpec = tween(150)))
                                },
                                label = "admin_nav_transition"
                            ) { (overlayScreen, showVehicleDetail, activeNavTab) ->
                            if (!isReadOnly && overlayScreen == "QR_STICKER_SETTINGS") {
                                QrStickerSettingsScreen(
                                    stats = masterQrSerialStats,
                                    batches = masterQrSerialBatches,
                                    latestPdfLabel = masterLatestPdfLabel,
                                    latestPdfPreviewPages = masterLatestPdfPreviewPages,
                                    isGeneratingPdf = masterIsGeneratingPdf,
                                    isReadOnly = isReadOnly,
                                    staffUsers = users.filter { it.role == UserRole.STAFF && it.isActive },
                                    staffAllocations = smartStaffAllocations,
                                    latestStaffPdfLabel = smartLatestStaffPdfLabel,
                                    isGeneratingStaffPdf = smartIsGeneratingStaffPdf,
                                    onAllocateStaffQrSheet = { staffId, stdQty, extraSpares, layout ->
                                        viewModel.qrSmart.allocateStaffQrSheetAndGeneratePdf(context, staffId, stdQty, extraSpares, layout)
                                    },
                                    onDownloadStaffPdf = { viewModel.qrSmart.downloadLatestStaffPdf(context) },
                                    onPrintStaffPdf = { viewModel.qrSmart.printLatestStaffPdf(context) },
                                    onGenerateBatch = { qty, layout ->
                                        viewModel.master.generateQrBatchAndPdf(context, qty, layout)
                                    },
                                    onReprintDamaged = { qrId, layout, reason ->
                                        viewModel.master.reprintDamagedStickerAndPdf(context, qrId, layout, reason)
                                    },
                                    onDownloadPdf = { viewModel.master.downloadLatestPdfToDevice(context) },
                                    onPrintPdf = { viewModel.master.printLatestPdf(context) },
                                    onDownloadHistoricalBatch = { batch ->
                                        viewModel.master.downloadHistoricalBatchPdf(context, batch)
                                    },
                                    onReprintHistoricalBatch = { batch ->
                                        viewModel.master.reprintHistoricalBatchPdf(context, batch)
                                    },
                                    onBack = { showQrStickerSettings = false }
                                )
                            } else if (overlayScreen == "CENTRAL_QR_DASHBOARD") {
                                CentralQrManagementDashboardScreen(
                                    viewerRole = session.user.role,
                                    metrics = smartCentralMetrics,
                                    allCylinders = smartAllCylindersIncludingRetired,
                                    staffAllocations = smartStaffAllocations,
                                    auditEvents = smartAuditEvents,
                                    onRefreshMetrics = viewModel.qrSmart::refreshDashboardAndAllocations,
                                    onLoadCylinderDrilldown = viewModel.qrSmart::loadCylinderDrilldown,
                                    onExportSmartQrReport = { kind, asPdf ->
                                        viewModel.qrSmart.exportSmartQrReport(context, kind, asPdf) { file, mime ->
                                            shareExportedFile(file, mime, kind.title)
                                        }
                                    },
                                    onBack = { showCentralQrDashboard = false }
                                )
                            } else if (overlayScreen == "STAFF_QR_BATCH_HISTORY") {
                                StaffQrBatchHistoryScreen(
                                    viewerRole = session.user.role,
                                    batches = staffQrBatches,
                                    onSyncPendingBatches = viewModel::syncPendingStaffQrBatches,
                                    onBack = { showStaffQrBatchHistory = false }
                                )
                            } else if (overlayScreen == "VEHICLE_QR_TRANSFER") {
                                com.example.ui.screens.VehicleStockTransferScreen(
                                    role = session.user.role,
                                    canStaffScanQr = session.user.role == UserRole.ADMIN,
                                    defaultFromVehicleId = vehicles.firstOrNull { it.isActive }?.id,
                                    vehicles = vehicles,
                                    products = activeProducts,
                                    vehicleOverviews = dashboardSummary?.vehicleOverviews.orEmpty(),
                                    transfers = vehicleQrTransfers,
                                    onResolveQr = viewModel::resolveVehicleTransferQr,
                                    onCommitTransfer = viewModel::commitVehicleQrTransfer,
                                    onRecordAdminCorrection = viewModel::recordAdminVehicleTransferCorrection,
                                    onSyncPendingTransfers = viewModel::syncPendingVehicleQrTransfersNow,
                                    onBack = { showVehicleQrTransfer = false }
                                )
                            } else if (overlayScreen == "ADMIN_STORE_OPERATIONS") {
                                com.example.ui.screens.AdminStoreOperationsScreen(
                                    viewerRole = session.user.role,
                                    selectedDate = selectedDate,
                                    products = activeProducts,
                                    storeRows = storeRows,
                                    vehicles = vehicles,
                                    batches = adminStoreOpBatches,
                                    onResolveQrCode = viewModel::resolveQrForAdminStoreOp,
                                    onCommitBatch = viewModel::commitAdminStoreOpBatch,
                                    onSyncPendingNow = viewModel::syncPendingAdminStoreOpsNow,
                                    onBack = { showAdminStoreOperations = false }
                                )
                            } else if (overlayScreen == "VEHICLE_EMPTY_RETURN") {
                                val vehEmptyTotal = dashboardSummary?.allVehiclesEmptyBalance ?: 0
                                val storeEmptyTotal = dashboardSummary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance }
                                com.example.ui.screens.VehicleEmptyReturnScreen(
                                    viewerRole = session.user.role,
                                    currentUserId = session.user.id,
                                    selectedDate = selectedDate,
                                    assignedVehicle = session.assignedVehicle,
                                    vehicles = vehicles,
                                    products = activeProducts,
                                    batches = vehicleEmptyReturnBatches,
                                    allItems = vehicleEmptyReturnItems,
                                    vehicleEmptyStockTotal = vehEmptyTotal,
                                    storeEmptyStockTotal = storeEmptyTotal,
                                    initialFocusBatchKey = vehicleEmptyReturnFocusKey,
                                    onResolveQrForReturn = viewModel::resolveQrForVehicleEmptyReturn,
                                    onResolveQrForReturnWithKind = viewModel::resolveQrForVehicleEmptyReturn,
                                    onSubmitReturn = viewModel::submitVehicleEmptyReturn,
                                    onSubmitReturnWithKind = viewModel::submitVehicleEmptyReturn,
                                    onSubmitAdminManualReturn = viewModel::submitAdminManualVehicleEmptyReturn,
                                    onVerifyItemByAdminQr = viewModel::verifyVehicleEmptyReturnCylinderQr,
                                    onConfirmStoreReceive = viewModel::confirmVehicleEmptyReturnStoreReceive,
                                    onBack = {
                                        showVehicleEmptyReturn = false
                                        vehicleEmptyReturnFocusKey = null
                                    }
                                )
                            } else if (overlayScreen == "ADMIN_PURCHASE_QR") {
                                com.example.ui.screens.AdminPurchaseQrScreen(
                                    viewerRole = session.user.role,
                                    selectedDate = selectedDate,
                                    suppliers = suppliers,
                                    products = activeProducts,
                                    purchaseBatches = purchaseQrBatches,
                                    onValidatePurchaseQr = viewModel::validateAdminPurchaseQrScan,
                                    onConfirmPurchaseQr = viewModel::confirmAdminPurchaseQrBatch,
                                    onOpenSupplierEmptyReturn = {
                                        showAdminPurchaseQr = false
                                        showSupplierEmptyReturn = true
                                    },
                                    onBack = { showAdminPurchaseQr = false }
                                )
                            } else if (overlayScreen == "SUPPLIER_EMPTY_RETURN") {
                                SupplierEmptyReturnHost(
                                    viewModel = viewModel,
                                    viewerRole = session.user.role,
                                    selectedDate = selectedDate,
                                    suppliers = suppliers,
                                    activeProducts = activeProducts,
                                    qrCylinders = qrCylinders,
                                    purchaseQrBatches = purchaseQrBatches,
                                    supplierEmptyReturnBatches = supplierEmptyReturnBatches,
                                    onBack = { showSupplierEmptyReturn = false }
                                )
                            } else if (overlayScreen == "STORE_TO_VEHICLE_QR_LOADING") {
                                StoreToVehicleQrLoadingHost(
                                    viewModel = viewModel,
                                    actor = session.user,
                                    assignedVehicle = session.assignedVehicle,
                                    allVehicles = vehicles,
                                    vehicleOverviews = dashboardSummary?.vehicleOverviews.orEmpty(),
                                    storeRows = storeRows,
                                    activeProducts = activeProducts,
                                    allLoadingBatches = staffQrBatches,
                                    businessDate = selectedDate,
                                    onBack = { showStoreToVehicleQrLoading = false }
                                )
                            } else if (overlayScreen == "ANTI_THEFT_SECURITY_CENTER") {
                                AntiTheftSecurityCenterHost(
                                    viewModel = viewModel,
                                    actor = session.user,
                                    assignedVehicle = session.assignedVehicle,
                                    allVehicles = vehicles,
                                    allUsers = users,
                                    activeProducts = activeProducts,
                                    selectedDate = selectedDate,
                                    filterForStaff = false,
                                    onBack = { showAntiTheftSecurityCenter = false }
                                )
                            } else if (overlayScreen == "ADMIN_QR_OPS_DASHBOARD") {
                                AdminQrOpsDashboardHost(
                                    viewModel = viewModel,
                                    viewerRole = session.user.role,
                                    selectedDate = selectedDate,
                                    snapshot = adminQrOperationsSnapshot,
                                    purchaseBatchCount = purchaseQrBatches.size,
                                    supplierReturnBatchCount = supplierEmptyReturnBatches.size,
                                    vehicleReturnBatchCount = vehicleEmptyReturnBatches.size,
                                    qrScanLogCount = qrScanLogs.size,
                                    onOpenPurchaseQrScanner = {
                                        showAdminQrOperationsDashboard = false
                                        showAdminPurchaseQr = true
                                    },
                                    onOpenStoreReceiving = {
                                        showAdminQrOperationsDashboard = false
                                        vehicleEmptyReturnFocusKey = null
                                        showVehicleEmptyReturn = true
                                    },
                                    onOpenSupplierEmptyReturn = {
                                        showAdminQrOperationsDashboard = false
                                        showSupplierEmptyReturn = true
                                    },
                                    onBack = { showAdminQrOperationsDashboard = false }
                                )
                            } else if (overlayScreen == "SIVAN_PURCHASE") {
                                SivanPurchaseHost(
                                    viewModel = viewModel,
                                    currentUser = session.user,
                                    assignedVehicle = null,
                                    allUsers = users,
                                    allVehicles = vehicles,
                                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                                    initialTab = sivanPurchaseInitialTab,
                                    onBack = { showSivanPurchase = false }
                                )
                            } else if (overlayScreen == "CUSTOMER_MASTER") {
                                CustomerMasterHost(
                                    viewModel = viewModel,
                                    currentUser = session.user,
                                    startInCreateMode = customerMasterCreateMode,
                                    onStartSmartQrForCustomer = { customer, op ->
                                        showCustomerMaster = false
                                        customerMasterCreateMode = false
                                        smartQrPreselectedCustomerId = customer.id
                                        smartQrInitialOperationName = op.name
                                        showSmartQrScanMaster = true
                                    },
                                    onBack = {
                                        showCustomerMaster = false
                                        customerMasterCreateMode = false
                                    }
                                )
                            } else if (overlayScreen == "SMART_QR_SCAN_MASTER") {
                                SmartQrScanMasterHost(
                                    viewModel = viewModel,
                                    currentUser = session.user,
                                    assignedVehicle = null,
                                    vehicles = vehicles,
                                    products = activeProducts,
                                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                                    initialOperationName = smartQrInitialOperationName,
                                    preselectedCustomerId = smartQrPreselectedCustomerId,
                                    onBack = {
                                        showSmartQrScanMaster = false
                                        smartQrPreselectedCustomerId = null
                                    }
                                )
                            } else if (overlayScreen == "SMART_EXCHANGE") {
                                val adminOp = com.example.data.model.SmartExchangeOperation.entries
                                    .firstOrNull { it.name == smartExchangeInitialOperationName }
                                    ?: com.example.data.model.SmartExchangeOperation.FULL_CYLINDER_DELIVERY
                                SmartExchangeHost(
                                    viewModel = viewModel,
                                    viewerRole = session.user.role,
                                    actorDisplayName = session.user.displayName,
                                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                                    products = activeProducts,
                                    vehicles = vehicles,
                                    assignedVehicleId = null,
                                    knownCustomerNames = recentCustomerNames,
                                    pendingRecords = smartCustomerEmptyPending,
                                    auditEvents = smartAuditEvents,
                                    isReadOnly = isReadOnly,
                                    initialOperation = adminOp,
                                    onBack = { showSmartExchange = false }
                                )
                            } else if (!isReadOnly && overlayScreen == "UNIVERSAL_SMART_BATCH_QR") {
                                AdminUniversalBatchQrHost(
                                    viewModel = viewModel,
                                    viewerRole = session.user.role,
                                    actorDisplayName = session.user.displayName,
                                    initialWorkflowName = initialSmartBatchWorkflowName,
                                    vehicles = vehicles,
                                    users = users,
                                    products = activeProducts,
                                    isManualStockUnlocked = isCurrentUserManualStockUnlocked,
                                    onBack = { showUniversalSmartBatchQr = false }
                                )
                            } else if (
                                overlayScreen == "JINU_REFILLING" ||
                                overlayScreen == "OLD_EMPTY_COLLECTOR" ||
                                overlayScreen == "QR_REPLACE_PENDING" ||
                                overlayScreen == "STAFF_COINS_REWARDS" ||
                                overlayScreen == "EMERGENCY_DUTY" ||
                                overlayScreen == "PENDING_HOLD_ALERTS" ||
                                overlayScreen == "BI_SECURITY_HUB"
                            ) {
                                SecondaryMasterOverlaysHost(
                                    overlayScreen = overlayScreen,
                                    session = session,
                                    viewModel = viewModel,
                                    context = context,
                                    users = users,
                                    activeProducts = activeProducts,
                                    qrCylinders = qrCylinders,
                                    shareExportedFile = shareExportedFile,
                                    biHubInitialTab = biHubInitialTab,
                                    onOpenLiveTracking = {
                                        showBusinessIntelligenceHub = false
                                        showLiveStaffTracking = true
                                    },
                                    onOpenSmartBatchScanner = { wf ->
                                        initialSmartBatchWorkflowName = wf.name
                                        showJinuRefilling = false
                                        showOldEmptyCollector = false
                                        showQrReplacementAndPending = false
                                        showUniversalSmartBatchQr = true
                                    },
                                    onCloseOverlay = {
                                        showJinuRefilling = false
                                        showOldEmptyCollector = false
                                        showQrReplacementAndPending = false
                                        showStaffCoinsRewards = false
                                        showEmergencyOrdersAndDuty = false
                                        showPendingHoldAndAlerts = false
                                        showBusinessIntelligenceHub = false
                                    }
                                )
                            } else if (overlayScreen == "ANALYTICS") {
                                LpgAnalyticsDashboardScreen(
                                    selectedDate = selectedDate,
                                    companyStockRows = companyStockReport,
                                    transactions = allTransactions.map { it.transaction },
                                    lpgExchanges = allLpgExchanges,
                                    workspaceState = workspaceState,
                                    isReadOnly = isReadOnly,
                                    onDateSelected = viewModel::setSelectedDate,
                                    onBack = { viewingLpgAnalytics = false }
                                )
                            } else if (overlayScreen == "REPORTS_SCREEN") {
                                BoundReportsScreen(
                                    viewModel = viewModel,
                                    isReadOnly = isReadOnly,
                                    userRole = session.user.role,
                                    initialReportType = requestedReportType,
                                    initialOpenedReport = requestedOpenedReport,
                                    onBack = { viewingReportsScreen = false }
                                )
                            } else if (session.user.role == UserRole.ADMIN && overlayScreen == "ADMIN_SETTINGS") {
                                BoundAdminSettingsScreen(
                                    viewModel = viewModel,
                                    googleEmail = googleEmail,
                                    notificationPreferences = notificationPreferences,
                                    onUpdateNotificationPreferences = { updated ->
                                        scope.launch { sessionPrefs.updateNotificationPreferences(updated) }
                                    },
                                    externalProductSearch = pendingProductMasterSearch,
                                    onConsumeExternalProductSearch = { pendingProductMasterSearch = null },
                                    initialTab = adminSettingsInitialTab,
                                    onBack = { viewingAdminSettings = false },
                                    onOpenAppUpdate = { showAppUpdateDialog = true },
                                    onGoogleSignOut = handleGoogleSignOut,
                                    onPreviewStartupSplash = onPreviewStartupSplash,
                                    onOpenLiveGpsTracking = {
                                        SoundEffectsManager.playTapTick(soundEnabled)
                                        showLiveStaffTracking = true
                                    },
                                    onOpenStaffOperations = {
                                        SoundEffectsManager.playTapTick(soundEnabled)
                                        showSmartStaffOperations = true
                                    },
                                    onOpenSecurityCenter = {
                                        SoundEffectsManager.playTapTick(soundEnabled)
                                        showSecurityCenter = true
                                    },
                                    onOpenQrStickerSettings = {
                                        SoundEffectsManager.playTapTick(soundEnabled)
                                        showQrStickerSettings = true
                                    },
                                    onOpenStaffQrBatchHistory = {
                                        SoundEffectsManager.playTapTick(soundEnabled)
                                        viewingAdminSettings = false
                                        showStaffQrBatchHistory = true
                                    },
                                    onOpenVehicleQrTransfer = {
                                        SoundEffectsManager.playTapTick(soundEnabled)
                                        viewingAdminSettings = false
                                        showVehicleQrTransfer = true
                                    }
                                )
                            } else if (overlayScreen == "INVENTORY") {
                                CompanyInventoryScreen(
                                    selectedDate = selectedDate,
                                    stockRows = companyStockReport,
                                    categories = categories,
                                    isReadOnly = isReadOnly,
                                    onDateSelected = viewModel::setSelectedDate,
                                    onOpenProductMaster = {
                                        if (session.user.role == UserRole.ADMIN) {
                                            viewingCompanyInventory = false
                                            adminSettingsInitialTab = 1
                                            viewingAdminSettings = true
                                        }
                                    },
                                    onOpenStockReport = {
                                        viewingCompanyInventory = false
                                        requestedOpenedReport = ReportType.FULL_EMPTY_STOCK
                                        viewingReportsScreen = true
                                    },
                                    onBack = { viewingCompanyInventory = false }
                                )
                            } else if (showVehicleDetail) {
                                VehicleDetailHost(
                                    viewModel = viewModel,
                                    activeVehicle = vehicles.firstOrNull { it.id == selectedVehicleId },
                                    allVehicles = vehicles,
                                    selectedDate = selectedDate,
                                    rows = selectedVehicleRows,
                                    storeRows = storeRows,
                                    products = activeProducts,
                                    categories = categories,
                                    transactions = allTransactions,
                                    pendingCustomers = selectedVehiclePendingRows,
                                    recentCustomerNames = recentCustomerNames,
                                    isReadOnly = isReadOnly,
                                    onBack = { viewingVehicleDetail = false },
                                    onOpenDifferentGasReturn = { vId ->
                                        if (!isReadOnly) {
                                            editingDifferentGasReturn = null
                                            differentGasReturnLockStore = false
                                            differentGasReturnVehicleId = vId
                                            showDifferentGasReturnDialog = true
                                        }
                                    },
                                    onOpenReturnHistory = { showDifferentGasReturnHistory = true }
                                )
                            } else {
                                when (activeNavTab) {
                                    AdminNavTab.DASHBOARD -> AdminDashboardScreen(
                                        adminName = session.user.displayName,
                                        selectedDate = selectedDate,
                                        summary = dashboardSummary,
                                        storeRows = storeRows,
                                        companyStockRows = companyStockReport,
                                        products = allProducts,
                                        pendingCustomerCount = allCustomerPendingRows.count { it.pendingEmptyBalance > 0 },
                                        totalPendingEmptyCount = allCustomerPendingRows.sumOf { it.pendingEmptyBalance.coerceAtLeast(0) },
                                         lowStockAlert = lowStockAlert,
                                        isReadOnly = isReadOnly,
                                        viewerRole = session.user.role,
                                        supervisorPermissions = currentSupervisorPermissions,
                                        onAuditSupervisorAction = viewModel::auditSupervisorAction,
                                        staffLoginNotifications = staffLoginNotifications,
                                        latestStaffLoginBanner = latestStaffLoginBanner,
                                        onDismissStaffLoginBanner = viewModel::dismissStaffLoginBanner,
                                        darkModeEnabled = effectiveDarkMode,
                                        onToggleDarkMode = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.TOOLBAR_THEME_TOGGLE !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction(
                                                    "SUPERVISOR_UNAUTHORIZED_TOOLBAR",
                                                    "THEME_TOGGLE",
                                                    "Blocked unauthorized theme toggle by Supervisor.",
                                                    false
                                                )
                                                viewModel.showMessage("Access denied: Theme Toggle is not authorized.")
                                            } else {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                viewModel.toggleDarkMode()
                                            }
                                        },
                                        appUpdateState = appUpdateState,
                                        onOpenAppUpdate = {
                                            toggleHeaderPanel("update")
                                            if (showAppUpdateDialog) {
                                                viewModel.checkForAppUpdateIfDue()
                                            }
                                        },
                                        onOpenAppUpdateBanner = {
                                            showAppUpdateDialog = true
                                            viewModel.checkForAppUpdateIfDue()
                                        },
                                        onDismissAppUpdateBanner = viewModel::dismissAppUpdateBanner,
                                        onDateSelected = viewModel::setSelectedDate,
                                         onOpenInventory = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_INVENTORY_AND_STORE !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "INVENTORY", "Blocked unauthorized Inventory access.", false)
                                                viewModel.showMessage("Access denied: Inventory & Store access is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_INVENTORY", "INVENTORY", "Supervisor opened Company Inventory.", true)
                                                }
                                                viewingCompanyInventory = true
                                            }
                                        },
                                        onOpenLpgAnalytics = { viewingLpgAnalytics = true },
                                        onOpenStore = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_INVENTORY_AND_STORE !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "STORE", "Blocked unauthorized Store access.", false)
                                                viewModel.showMessage("Access denied: Inventory & Store access is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_STORE", "STORE", "Supervisor opened Store tab.", true)
                                                }
                                                currentTab = AdminNavTab.STORE
                                            }
                                        },
                                        onOpenVehicles = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "VEHICLES", "Blocked unauthorized Vehicles access.", false)
                                                viewModel.showMessage("Access denied: Vehicles & Fleet access is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_VEHICLES", "VEHICLES", "Supervisor opened Vehicles tab.", true)
                                                }
                                                currentTab = AdminNavTab.VEHICLES
                                            }
                                        },
                                        onOpenVehicleDetail = { vehicleId ->
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "VEHICLE_DETAIL", "Blocked unauthorized Vehicle Detail access.", false)
                                                viewModel.showMessage("Access denied: Vehicles & Fleet access is not authorized.")
                                            } else {
                                                viewModel.selectVehicle(vehicleId)
                                                currentTab = AdminNavTab.VEHICLES
                                                viewingVehicleDetail = true
                                            }
                                        },
                                        onOpenReports = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_REPORTS !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "REPORTS", "Blocked unauthorized Reports access.", false)
                                                viewModel.showMessage("Access denied: Reports access is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_REPORTS", "REPORTS", "Supervisor opened Reports.", true)
                                                }
                                                requestedReportType = ReportType.DAILY_STORE
                                                requestedOpenedReport = null
                                                currentTab = AdminNavTab.REPORTS
                                            }
                                        },
                                        onOpenWorkHoursReport = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_REPORTS !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "WORK_HOURS_REPORT", "Blocked unauthorized Work Hours Report access.", false)
                                                viewModel.showMessage("Access denied: Reports access is not authorized.")
                                            } else {
                                                requestedReportType = ReportType.STAFF_WORK_HOURS
                                                requestedOpenedReport = ReportType.STAFF_WORK_HOURS
                                                currentTab = AdminNavTab.REPORTS
                                            }
                                        },
                                        users = users,
                                        vehicles = vehicles,
                                        todayAttendance = selectedDateAttendance,
                                        pendingStoreTransfers = pendingStoreTransferRequests,
                                        unreadNotificationCount = unreadNotificationCount,
                                        unreadChatCount = unreadChatCount,
                                        onOpenNotificationsBell = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            toggleHeaderPanel("notifications")
                                        },
                                        onOpenTeamChat = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            viewModel.markChatRead()
                                            toggleHeaderPanel("chat")
                                        },
                                        onApproveStoreTransfer = viewModel::approvePendingStoreTransfer,
                                        onRejectStoreTransfer = viewModel::rejectPendingStoreTransfer,
                                        onUpdateLowStockThreshold = viewModel::updateLowStockThreshold,
                                        onDismissLowStockAlert = viewModel::dismissLowStockAlert,
                                        onUpdateTransaction = viewModel::updateTransaction,
                                        onOpenDifferentGasReturn = {
                                            if (!isReadOnly) {
                                                editingDifferentGasReturn = null
                                                differentGasReturnLockStore = false
                                                differentGasReturnVehicleId = null
                                                showDifferentGasReturnDialog = true
                                            }
                                        },
                                        onOpenReturnHistory = {
                                            showDifferentGasReturnHistory = true
                                        },
                                        lpgExchanges = allLpgExchanges,
                                        registeredDevices = registeredDevices,
                                        securityLogs = securityAuditLogs,
                                        allTransactions = rawTransactions,
                                        openings = openings,
                                        workspaceState = workspaceState,
                                        onOpenSecurityCenter = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            toggleHeaderPanel("security")
                                        },
                                        onOpenGlobalQuickSearch = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            toggleHeaderPanel("search")
                                        },
                                        qrRegisteredCount = qrCylinders.size,
                                        onOpenQrScanFolder = {},
                                        onOpenStaffCoinsRewards = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showStaffCoinsRewards = true
                                        },
                                        onOpenEmergencyOrders = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showEmergencyOrdersAndDuty = true
                                        },
                                        onOpenPendingHoldAndAlerts = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showPendingHoldAndAlerts = true
                                        },
                                        pendingHoldCount = masterActivePendingEmptyHolds.size,
                                        pendingQrRegCount = masterPendingQrRegCount,
                                        openInvalidScanCount = masterOpenInvalidScanCount,
                                        jinuPendingCount = smartPendingJinuRefills.size,
                                        customerEmptyPendingCount = smartCustomerEmptyPending.sumOf { it.emptyPendingQty },
                                        oldEmptyHoldCount = smartOldEmptyCollections.count { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" },
                                        pendingQrReplaceCount = smartPendingReplacements.size,
                                        onOpenCentralQrDashboard = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            viewModel.qrSmart.refreshDashboardAndAllocations()
                                            showCentralQrDashboard = true
                                        },
                                        onOpenSmartExchange = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_SMART_EXCHANGE !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "SMART_EXCHANGE", "Blocked unauthorized Smart Exchange access.", false)
                                                viewModel.showMessage("Access denied: Smart Exchange is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_SMART_EXCHANGE", "SMART_EXCHANGE", "Supervisor opened Smart Exchange.", true)
                                                }
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                smartExchangeInitialOperationName = com.example.data.model.SmartExchangeOperation.FULL_CYLINDER_DELIVERY.name
                                                showSmartExchange = true
                                            }
                                        },
                                        onOpenSmartExchangeOperation = { op ->
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_SMART_EXCHANGE !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "SMART_EXCHANGE", "Blocked unauthorized Smart Exchange access.", false)
                                                viewModel.showMessage("Access denied: Smart Exchange is not authorized.")
                                            } else {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                smartExchangeInitialOperationName = op.name
                                                showSmartExchange = true
                                            }
                                        },
                                        pendingStoreReceiveCount = masterActivePendingEmptyHolds.size + smartOldEmptyCollections.count { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" },
                                        onOpenSmartBatchQr = {
                                            if (!isReadOnly) {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                initialSmartBatchWorkflowName = SmartQrBatchWorkflow.STORE_PURCHASE_FULL.name
                                                showUniversalSmartBatchQr = true
                                            }
                                        },
                                        onOpenJinuRefilling = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showJinuRefilling = true
                                        },
                                        onOpenOldEmptyCollector = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showOldEmptyCollector = true
                                        },
                                        onOpenQrReplacementAndPending = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showQrReplacementAndPending = true
                                        },
                                        automatedStockSummary = automatedStockSummary,
                                        activeStaffEmptyPending = masterActivePendingEmptyHolds,
                                        manualStockPermissions = manualStockPermissions,
                                        manualStockAuditLogs = manualStockAuditLogs,
                                        onConfirmStoreReceiveQr = { qrId ->
                                            viewModel.master.confirmStorePhysicalEmptyReceiving(qrId)
                                        },
                                        onConfirmStoreReceiveBatch = { qrIds ->
                                            viewModel.master.confirmStorePhysicalEmptyReceivingBatch(qrIds)
                                        },
                                        onGrantManualStockUnlock = { userId, reason, duration ->
                                            viewModel.grantManualStockPermission(userId, reason, duration)
                                        },
                                        onRevokeManualStockUnlock = { userId, reason ->
                                            viewModel.revokeManualStockPermission(userId, reason)
                                        },
                                        dashboardConfig = dashboardConfig,
                                        brandEmptyPending = brandEmptyPending,
                                        activeSadReminders = activeSadReminders,
                                        onlineGpsStaffCount = liveFleetSnapshot.onlineCount,
                                        onOpenLiveGpsTracking = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "LIVE_GPS_FLEET", "Blocked unauthorized Live Fleet GPS access.", false)
                                                viewModel.showMessage("Access denied: Live Fleet & GPS is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_FLEET_GPS", "LIVE_GPS_FLEET", "Supervisor opened Live Fleet GPS.", true)
                                                }
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showLiveStaffTracking = true
                                            }
                                        },
                                        onOpenStaffOperations = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showSmartStaffOperations = true
                                        },
                                        onOpenCustomizeDashboard = {
                                            if (!isReadOnly) {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showDashboardCustomizer = true
                                            }
                                        },
                                        onOpenAiAssistant = {
                                            if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_AI_ASSISTANT !in currentSupervisorPermissions) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "AI_ASSISTANT", "Blocked unauthorized AI Assistant access.", false)
                                                viewModel.showMessage("Access denied: AI Assistant is not authorized.")
                                            } else {
                                                if (isSupervisor) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_VIEW_AI_ASSISTANT", "AI_ASSISTANT", "Supervisor opened AI Assistant.", true)
                                                }
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showAiAssistant = true
                                            }
                                        },
                                        onOpenEnterpriseHub = {
                                            if (isSupervisor) {
                                                viewModel.auditSupervisorAction("SUPERVISOR_OPEN_ENTERPRISE_HUB", "ENTERPRISE_HUB", "Supervisor opened Enterprise Command Hub.", true)
                                            }
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showEnterpriseHub = true
                                        },
                                        onOpenProductMaster = {
                                            if (session.user.role == UserRole.ADMIN) {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                adminSettingsInitialTab = 1
                                                viewingAdminSettings = true
                                            } else {
                                                viewModel.showMessage("Access denied: Product Master is restricted to Admin.")
                                            }
                                        },
                                        onOpenCalculator = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showQuickCalculator = true
                                        },
                                        onQuickActionPurchase = {
                                            if (!isReadOnly) {
                                                pendingStoreQuickModal = "PURCHASE"
                                                currentTab = AdminNavTab.STORE
                                            }
                                        },
                                        onQuickActionStockIn = {
                                            if (!isReadOnly) {
                                                pendingStoreQuickModal = "STOCK_IN"
                                                currentTab = AdminNavTab.STORE
                                            }
                                        },
                                        onQuickActionStockOut = {
                                            if (!isReadOnly) {
                                                currentTab = AdminNavTab.VEHICLES
                                            }
                                        },
                                        onQuickActionSales = {
                                            if (!isReadOnly) {
                                                currentTab = AdminNavTab.VEHICLES
                                            }
                                        },
                                        onQuickActionStaffEntry = {
                                            if (!isReadOnly) {
                                                currentTab = AdminNavTab.VEHICLES
                                            }
                                        },
                                        onQuickActionEmptyReturn = {
                                            if (!isReadOnly) {
                                                editingDifferentGasReturn = null
                                                differentGasReturnLockStore = true
                                                differentGasReturnVehicleId = null
                                                showDifferentGasReturnDialog = true
                                            }
                                        },
                                        onQuickActionStockTransfer = {
                                            if (!isReadOnly) {
                                                pendingStoreQuickModal = "TRANSFER"
                                                currentTab = AdminNavTab.STORE
                                            }
                                        },
                                        onQuickActionStockAdjustment = {
                                            if (!isReadOnly) {
                                                pendingStoreQuickModal = "ADJUSTMENT"
                                                currentTab = AdminNavTab.STORE
                                            }
                                        },
                                        onOpenVehicleQrTransfer = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showVehicleQrTransfer = true
                                        },
                                        onOpenQrSmartScan = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showSmartQrScanMaster = true
                                        },
                                        onOpenAdminStoreOperations = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showAdminStoreOperations = true
                                        },
                                        onOpenTransactionHistory = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            requestedReportType = ReportType.QR_SCAN_HISTORY
                                            requestedOpenedReport = null
                                            currentTab = AdminNavTab.REPORTS
                                        },
                                        vehicleEmptyReturnBatches = vehicleEmptyReturnBatches,
                                        onOpenVehicleEmptyReturns = { focusKey ->
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            vehicleEmptyReturnFocusKey = focusKey
                                            showVehicleEmptyReturn = true
                                        },
                                        pendingCloudSyncCount = rawTransactions.count { it.remoteId.isNullOrBlank() },
                                        isCloudSynced = workspaceState is WorkspaceConnectionState.Connected,
                                        lastExpandedSectionKey = lastExpandedSectionKey,
                                        onSaveExpandedSectionKey = { sectionKey ->
                                            scope.launch { sessionPrefs.setLastExpandedSectionKey(sectionKey) }
                                        },
                                        onOpenPurchaseQrScanner = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showAdminPurchaseQr = true
                                        },
                                        onOpenSupplierEmptyReturn = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showSupplierEmptyReturn = true
                                        },
                                        onOpenQrOperationsDashboard = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            viewModel.refreshAdminQrOperationsSnapshot()
                                            showAdminQrOperationsDashboard = true
                                        },
                                        onOpenStoreToVehicleQrLoading = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showStoreToVehicleQrLoading = true
                                        },
                                        antiTheftCylinders = qrCylinders,
                                        antiTheftPendingEmpty = smartCustomerEmptyPending,
                                        antiTheftAlerts = antiTheftAlerts,
                                        antiTheftClosingChecks = antiTheftClosingChecks,
                                        antiTheftStaffUsers = users.filter { it.role == UserRole.STAFF },
                                        onOpenAntiTheftSecurityCenter = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showAntiTheftSecurityCenter = true
                                        },
                                        onOpenCustomerMaster = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            customerMasterCreateMode = false
                                            showCustomerMaster = true
                                        },
                                        onOpenSivanPurchase = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            sivanPurchaseInitialTab = if (sivanPendingBatches.isNotEmpty()) 1 else 0
                                            showSivanPurchase = true
                                        },
                                        sivanPendingReceivingCount = sivanPendingBatches.size,
                                        smartPendingAnomalyCount = biAnomalyAlerts.count {
                                            it.verificationStatus == com.example.data.local.AnomalyVerificationStatus.PENDING_INVESTIGATION
                                        },
                                        smartLowStockAlertCount = biLowStockAlerts.size,
                                        reconciliationDiscrepancyCount = biReconciliations.count { it.hasDiscrepancy },
                                        onOpenBusinessIntelligenceHub = { tab ->
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            biHubInitialTab = tab
                                            showBusinessIntelligenceHub = true
                                        },
                                        dailyManualFullTotal = dailyManualReportSnapshot.dailyFullSalesTotal,
                                        dailyManualEmptyTotal = dailyManualReportSnapshot.dailyEmptyReturnTotal,
                                        dailyManualPendingTotal = dailyManualReportSnapshot.totalPendingEmpty,
                                        operatingMode = operatingMode,
                                        onLogout = viewModel::logout
                                    )

                                    AdminNavTab.STORE -> StoreTabHost(
                                        viewModel = viewModel,
                                        selectedDate = selectedDate,
                                        storeRows = storeRows,
                                        activeProducts = activeProducts,
                                        allProducts = allProducts,
                                        categories = categories,
                                        vehicles = vehicles,
                                        allTransactions = allTransactions,
                                        suppliers = suppliers,
                                        recentPurchaseCompanies = recentPurchaseCompanies,
                                        recentCustomerNames = recentCustomerNames,
                                        isReadOnly = isReadOnly,
                                        operatingMode = operatingMode,
                                        pendingStoreSearchQuery = pendingStoreSearchQuery,
                                        onConsumeExternalSearch = { pendingStoreSearchQuery = null },
                                        onOpenGlobalQuickSearch = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showGlobalQuickSearch = true
                                        },
                                        onOpenDifferentGasReturn = {
                                            if (!isReadOnly) {
                                                editingDifferentGasReturn = null
                                                differentGasReturnLockStore = true
                                                differentGasReturnVehicleId = null
                                                showDifferentGasReturnDialog = true
                                            }
                                        },
                                        onOpenReturnHistory = { showDifferentGasReturnHistory = true },
                                        pendingStoreQuickModal = pendingStoreQuickModal,
                                        onConsumeInitialQuickModal = { pendingStoreQuickModal = null },
                                        onOpenInventory = { viewingCompanyInventory = true },
                                        qrCylinders = qrCylinders,
                                        purchaseQrBatches = purchaseQrBatches,
                                        supplierEmptyReturnBatches = supplierEmptyReturnBatches,
                                        vehicleEmptyReturnBatches = vehicleEmptyReturnBatches,
                                        qrScanLogs = qrScanLogs,
                                        onOpenPurchaseQrScanner = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showAdminPurchaseQr = true
                                        },
                                        onOpenSupplierEmptyReturn = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showSupplierEmptyReturn = true
                                        }
                                    )

                                    AdminNavTab.VEHICLES -> VehicleManagementScreen(
                                        selectedDate = selectedDate,
                                        vehicleOverviews = dashboardSummary?.vehicleOverviews.orEmpty(),
                                        isReadOnly = isReadOnly,
                                        onlineGpsStaffCount = liveFleetSnapshot.onlineCount,
                                        onOpenLiveGpsTracking = if (!isSupervisor || com.example.data.model.SupervisorPermission.VIEW_VEHICLES_AND_FLEET in currentSupervisorPermissions) {
                                            {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showLiveStaffTracking = true
                                            }
                                        } else null,
                                        onDateSelected = viewModel::setSelectedDate,
                                        onSelectVehicle = { vehicleId ->
                                            viewModel.selectVehicle(vehicleId)
                                            viewingVehicleDetail = true
                                        },
                                        onOpenGlobalQuickSearch = {
                                            SoundEffectsManager.playTapTick(soundEnabled)
                                            showGlobalQuickSearch = true
                                        },
                                        onAddStaffAndVehicle = viewModel::addStaffAndVehicle
                                    )

                                    AdminNavTab.REPORTS -> BoundReportsScreen(
                                        viewModel = viewModel,
                                        isReadOnly = isReadOnly,
                                        userRole = session.user.role,
                                        initialReportType = requestedReportType,
                                        initialOpenedReport = requestedOpenedReport,
                                        onBack = null
                                    )

                                    AdminNavTab.SETTINGS -> if (session.user.role == UserRole.ADMIN) {
                                        BoundAdminSettingsScreen(
                                            viewModel = viewModel,
                                            googleEmail = googleEmail,
                                            notificationPreferences = notificationPreferences,
                                            onUpdateNotificationPreferences = { updated ->
                                                scope.launch { sessionPrefs.updateNotificationPreferences(updated) }
                                            },
                                            externalProductSearch = pendingProductMasterSearch,
                                            onConsumeExternalProductSearch = { pendingProductMasterSearch = null },
                                            initialTab = adminSettingsInitialTab,
                                            onBack = null,
                                            onOpenAppUpdate = { showAppUpdateDialog = true },
                                            onGoogleSignOut = handleGoogleSignOut,
                                            onPreviewStartupSplash = onPreviewStartupSplash,
                                            onOpenLiveGpsTracking = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showLiveStaffTracking = true
                                            },
                                            onOpenStaffOperations = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showSmartStaffOperations = true
                                            },
                                            onOpenSecurityCenter = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showSecurityCenter = true
                                            },
                                            onOpenQrStickerSettings = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showQrStickerSettings = true
                                            },
                                            onOpenStaffQrBatchHistory = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showStaffQrBatchHistory = true
                                            },
                                            onOpenVehicleQrTransfer = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showVehicleQrTransfer = true
                                            }
                                        )
                                    } else {
                                        MoreHubScreen(
                                            displayName = session.user.displayName,
                                            userRole = session.user.role,
                                            supervisorPermissions = currentSupervisorPermissions,
                                            darkModeEnabled = effectiveDarkMode,
                                            onlineGpsStaffCount = liveFleetSnapshot.onlineCount,
                                            onToggleDarkMode = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                viewModel.toggleDarkMode()
                                            },
                                            onOpenReports = {
                                                if (isSupervisor && com.example.data.model.SupervisorPermission.VIEW_REPORTS !in currentSupervisorPermissions) {
                                                    viewModel.auditSupervisorAction("SUPERVISOR_UNAUTHORIZED_MODULE", "REPORTS", "Blocked unauthorized Reports access.", false)
                                                    viewModel.showMessage("Access denied: Reports access is not authorized.")
                                                } else {
                                                    requestedReportType = ReportType.DAILY_STORE
                                                    requestedOpenedReport = null
                                                    currentTab = AdminNavTab.REPORTS
                                                }
                                            },
                                            onOpenLpgAnalytics = { viewingLpgAnalytics = true },
                                            onOpenProductMaster = {
                                                viewModel.showMessage("Access denied: Product Master is restricted to Admin.")
                                            },
                                            onOpenEnterpriseHub = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showEnterpriseHub = true
                                            },
                                            onOpenLiveGpsTracking = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showLiveStaffTracking = true
                                            },
                                            onOpenStaffOperations = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showSmartStaffOperations = true
                                            },
                                            onOpenSmartExchange = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showSmartExchange = true
                                            },
                                            onOpenCentralQrDashboard = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showCentralQrDashboard = true
                                            },
                                            onOpenStaffCoinsRewards = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showStaffCoinsRewards = true
                                            },
                                            onOpenAiAssistant = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showAiAssistant = true
                                            },
                                            onOpenCalculator = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showQuickCalculator = true
                                            },
                                            onOpenSecurityCenter = {
                                                if (session.user.role == UserRole.OWNER_VIEW) {
                                                    SoundEffectsManager.playTapTick(soundEnabled)
                                                    showSecurityCenter = true
                                                } else {
                                                    viewModel.showMessage("Access denied: Security Center is restricted.")
                                                }
                                            },
                                            onOpenAdminSettings = {
                                                viewModel.showMessage("Access denied: Admin Settings are restricted to Admin.")
                                            },
                                            onOpenStaffQrBatchHistory = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showStaffQrBatchHistory = true
                                            },
                                            onOpenVehicleQrTransfer = {
                                                SoundEffectsManager.playTapTick(soundEnabled)
                                                showVehicleQrTransfer = true
                                            },
                                            onLogout = viewModel::logout
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Global Quick Item Search for Admin / Owner (inside Admin/Owner scope so currentTab is in scope)
                    if (showGlobalQuickSearch) {
                        com.example.ui.components.GlobalQuickItemSearchDialog(
                            title = "C&A GAS • Quick Item Search",
                            subtitle = "Search products by name, category, code, ID, size, or unit type",
                            products = activeProducts,
                            categories = categories,
                            stockSummaryLookup = { prod ->
                                val storeRow = storeRows.firstOrNull { it.product.id == prod.id }
                                val compRow = companyStockReport.firstOrNull { it.product.id == prod.id }
                                if (prod.isCylinderType) {
                                    "Store: ${storeRow?.storeFullBalance ?: 0}F / ${storeRow?.storeEmptyBalance ?: 0}E  •  Fleet: ${compRow?.vehiclesFull ?: 0}F / ${compRow?.vehiclesEmpty ?: 0}E"
                                } else {
                                    "Store: ${prod.formatQuantityWithUnit(storeRow?.storeFullBalance ?: 0)}  •  Fleet: ${prod.formatQuantityWithUnit(compRow?.vehiclesFull ?: 0)}"
                                }
                            },
                            actionHintLabel = "Store",
                            onSelectProduct = { prod ->
                                showGlobalQuickSearch = false
                                viewingVehicleDetail = false
                                viewingCompanyInventory = false
                                viewingLpgAnalytics = false
                                viewingReportsScreen = false
                                viewingAdminSettings = false
                                pendingStoreSearchQuery = prod.name
                                currentTab = AdminNavTab.STORE
                            },
                            onDismiss = { showGlobalQuickSearch = false }
                        )
                    }
                }
            }
        }

        com.example.ui.screens.AdminDailyManualSalesOverlayHost(
            viewModel = viewModel,
            session = session,
            selectedDate = selectedDate
        )

        com.example.ui.screens.StaffManualOperationsOverlayHost(
            viewModel = viewModel,
            session = session,
            selectedDate = selectedDate
        )

        // Freely movable floating calculator icon button (drag anywhere across full screen)
        DraggableFloatingCalculatorOverlay(
            initialBottomClearance = calcBottomClearanceDp,
            onClick = {
                SoundEffectsManager.playTapTick(soundEnabled)
                showQuickCalculator = true
            }
        )

        // Luxury animated Success Checkmark Overlay after saving entries
        LuxurySuccessCheckOverlay(
            message = successFeedbackMessage,
            onDismiss = viewModel::clearSuccessFeedback,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )

        // Role-specific Cinematic Welcome Animation (Owner / Admin / Staff) with Skip button
        if (showRoleWelcomeOverlay && session != null && !isSplashVisible) {
            RoleWelcomeOverlay(
                role = session.user.role,
                displayName = session.user.displayName,
                vehicleName = session.assignedVehicle?.name,
                onFinished = { showRoleWelcomeOverlay = false }
            )
        }
    }

    if (showDifferentGasReturnDialog && session != null && !session.user.role.isReadOnlyRole && session.user.role != UserRole.GUEST) {
        val isStaffRole = session.user.role == UserRole.STAFF
        val activeEditing = editingDifferentGasReturn
        val fixedVeh = when {
            isStaffRole -> session.assignedVehicle
            activeEditing != null -> activeEditing.vehicleId?.let { vid -> vehicles.firstOrNull { it.id == vid } }
            differentGasReturnLockStore -> null
            differentGasReturnVehicleId != null -> vehicles.firstOrNull { it.id == differentGasReturnVehicleId }
            else -> null
        }
        val allowVehSwitch = activeEditing == null && !isStaffRole && !differentGasReturnLockStore && differentGasReturnVehicleId == null
        DifferentGasReturnDialog(
            products = activeProducts,
            categories = categories,
            vehicles = vehicles,
            fixedVehicle = fixedVeh,
            lockToStore = (activeEditing != null && activeEditing.vehicleId == null) || (differentGasReturnLockStore && !isStaffRole),
            allowVehicleSwitch = allowVehSwitch,
            recentCustomerNames = recentCustomerNames,
            editingRecord = activeEditing,
            availableFullLookup = { prodId, vehId ->
                when {
                    vehId == null -> storeRows.firstOrNull { it.product.id == prodId }?.storeFullBalance ?: 0
                    isStaffRole -> staffVehicleRows.firstOrNull { it.product.id == prodId }?.fullBalance ?: 0
                    vehId == selectedVehicleId -> selectedVehicleRows.firstOrNull { it.product.id == prodId }?.fullBalance ?: 0
                    else -> companyStockReport.firstOrNull { it.product.id == prodId }?.vehiclesFull ?: 0
                }
            },
            onVehicleSelected = { vehId ->
                if (vehId != null) viewModel.selectVehicle(vehId)
            },
            onDismiss = {
                showDifferentGasReturnDialog = false
                editingDifferentGasReturn = null
            },
            onConfirm = { deliveredItems, returnedItems, vehicleId, custName, custPhone, notes, submissionKey, returnedEmptyCompany ->
                if (activeEditing != null) {
                    viewModel.updateDifferentGasReturn(
                        recordId = activeEditing.id,
                        deliveredItems = deliveredItems,
                        returnedItems = returnedItems,
                        vehicleId = vehicleId,
                        customerName = custName,
                        customerPhone = custPhone,
                        notes = notes,
                        returnedEmptyCompany = returnedEmptyCompany
                    )
                } else {
                    viewModel.recordDifferentGasReturn(
                        deliveredItems = deliveredItems,
                        returnedItems = returnedItems,
                        vehicleId = vehicleId,
                        customerName = custName,
                        customerPhone = custPhone,
                        notes = notes,
                        submissionKey = submissionKey,
                        returnedEmptyCompany = returnedEmptyCompany
                    )
                }
                showDifferentGasReturnDialog = false
                editingDifferentGasReturn = null
            }
        )
    }

    if (showDifferentGasReturnHistory && session != null && session.user.role != UserRole.GUEST) {
        val isOwnerReadOnly = session.user.role.isReadOnlyRole
        DifferentGasReturnHistoryDialog(
            customerGroups = customerReturnHistory,
            staffGroups = staffReturnHistory,
            isReadOnly = isOwnerReadOnly,
            onEditRecord = if (isOwnerReadOnly) null else { rec ->
                showDifferentGasReturnHistory = false
                editingDifferentGasReturn = rec
                differentGasReturnLockStore = rec.vehicleId == null
                differentGasReturnVehicleId = rec.vehicleId
                showDifferentGasReturnDialog = true
            },
            onDeleteRecord = if (isOwnerReadOnly) null else { rec ->
                viewModel.deleteDifferentGasReturn(rec.id)
            },
            onExportPdf = { filtered -> shareLpgExchanges(filtered, true) },
            onExportExcel = { filtered -> shareLpgExchanges(filtered, false) },
            onDismiss = { showDifferentGasReturnHistory = false }
        )
    }

    if (showSecurityCenter && session != null && (session.user.role == UserRole.ADMIN || session.user.role == UserRole.OWNER_VIEW)) {
        SecurityCenterDialog(
            authorizedMobiles = authorizedMobiles,
            registeredDevices = registeredDevices,
            securityLogs = securityAuditLogs,
            staffUsers = users.filter { it.role == UserRole.STAFF },
            isReadOnly = session.user.role.isReadOnlyRole,
            onUpsertAuthorizedMobile = { phone, name, role, staffId, perms, isProtected ->
                viewModel.upsertAuthorizedMobile(
                    phoneRaw = phone,
                    displayName = name,
                    role = role,
                    staffUserId = staffId,
                    allowedFeatures = perms,
                    isActive = true,
                    isProtectedOwner = isProtected
                )
            },
            onUpsertAuthorizedMobileExtended = { mobileId, phone, name, role, staffId, perms, active, isProtected, firstTimeReg ->
                viewModel.upsertAuthorizedMobile(
                    phoneRaw = phone,
                    displayName = name,
                    role = role,
                    staffUserId = staffId,
                    allowedFeatures = perms,
                    isActive = active,
                    isProtectedOwner = isProtected,
                    mobileId = mobileId,
                    firstTimeRegEnabled = firstTimeReg
                )
            },
            onSetStaffActiveStatus = viewModel::setStaffAccountActiveStatus,
            onUpdateStaffPin = viewModel::updateUserPin,
            onDeleteAuthorizedMobile = { mobile -> viewModel.deleteAuthorizedMobile(mobile.id) },
            onRevokeDevice = { device -> viewModel.revokeRegisteredDevice(device.deviceId) },
            onLogoutAllDevices = viewModel::logoutAllRegisteredDevices,
            onDismiss = { showSecurityCenter = false }
        )
    }

    // Role-scoped Global Quick Item Search for Staff (strictly NOT mounted for Guest)
    if (showGlobalQuickSearch && session != null && session.user.role == UserRole.STAFF) {
        val canInd = com.example.data.model.StaffFeaturePermission.INDUSTRIAL_DELIVERY in currentStaffPermissions
        val staffAllowedProducts = remember(activeProducts, canInd) {
            activeProducts.filter { canInd || it.category != com.example.data.model.ProductCategory.INDUSTRIAL_GAS }
        }
        com.example.ui.components.GlobalQuickItemSearchDialog(
            title = "C&A GAS • Quick Item Search",
            subtitle = "My Vehicle (${session.assignedVehicle?.name ?: "Assigned"}) • Name, code, ID, size, or unit",
            products = staffAllowedProducts,
            categories = categories,
            stockSummaryLookup = { prod ->
                val vRow = staffVehicleRows.firstOrNull { it.product.id == prod.id }
                if (prod.isCylinderType) {
                    "My Vehicle: ${vRow?.fullBalance ?: 0} Full  •  ${vRow?.emptyBalance ?: 0} Empty"
                } else {
                    "My Vehicle: ${prod.formatQuantityWithUnit(vRow?.fullBalance ?: 0)}"
                }
            },
            actionHintLabel = "View",
            onSelectProduct = { prod ->
                showGlobalQuickSearch = false
                pendingStaffSearchQuery = prod.name
            },
            onDismiss = { showGlobalQuickSearch = false }
        )
    }

    if (showQuickCalculator) {
        QuickCalculatorPopupDialog(
            onDismiss = { showQuickCalculator = false },
            onResultCopied = { msg -> viewModel.showMessage(msg) }
        )
    }

    if (showAppUpdateDialog && session?.user?.role != UserRole.GUEST) {
        val roleLabel = when (authSession?.user?.role) {
            UserRole.ADMIN -> "Admin Build"
            UserRole.OWNER_VIEW -> "Owner View Build"
            UserRole.SUPERVISOR -> "Supervisor Build"
            UserRole.STAFF -> "Staff Build"
            UserRole.GUEST -> "Guest Demo"
            null -> "C&A Gas Build"
        }
        AppUpdateDialog(
            state = appUpdateState,
            roleLabel = roleLabel,
            userRole = authSession?.user?.role,
            onCheckForUpdate = { viewModel.checkForAppUpdate(silent = false) },
            onDownloadUpdate = viewModel::downloadAndVerifyAppUpdate,
            onInstallVerifiedUpdate = viewModel::installVerifiedAppUpdate,
            onOpenInstallPermissionSettings = viewModel::openUnknownSourcesPermissionSettings,
            onSaveAdminPolicy = { policy -> viewModel.updateAdminUpdatePolicy(policy) },
            onDismiss = { showAppUpdateDialog = false },
            onMessage = viewModel::showMessage
        )
    }

    if (showNotificationsBell && session != null && session.user.role != UserRole.GUEST) {
        NotificationsBellDialog(
            role = session.user.role,
            notifications = visibleNotifications,
            pendingTransfers = pendingStoreTransferRequests,
            onMarkRead = viewModel::markNotificationRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onApproveTransfer = viewModel::approvePendingStoreTransfer,
            onRejectTransfer = viewModel::rejectPendingStoreTransfer,
            onOpenChat = {
                viewModel.markChatRead()
                showTeamChat = true
            },
            onDismiss = { showNotificationsBell = false }
        )
    }

    if (showTeamChat && session != null && session.user.role != UserRole.GUEST) {
        TeamChatDialog(
            currentUserRole = session.user.role,
            currentUserName = session.user.displayName,
            teamMessages = teamChatMessages,
            adminOwnerMessages = adminOwnerChatMessages,
            activeTypingStatuses = activeTypingStatuses,
            onSendMessage = { channel, text, important ->
                viewModel.sendChatMessage(channel, text, important)
            },
            onTypingChanged = viewModel::updateTypingStatus,
            onMarkChatRead = viewModel::markChatRead,
            onDismiss = { showTeamChat = false }
        )
    }

    warningAlert?.let { alert ->
        InsufficientStockWarningDialog(
            alert = alert,
            onDismiss = viewModel::dismissWarningAlert
        )
    }

    if (showSmartStaffOperations && session != null && session.user.role != UserRole.GUEST) {
        com.example.ui.screens.SmartStaffOperationsScreen(
            viewerRole = session.user.role,
            currentUserId = session.user.id,
            selectedDate = selectedDate,
            myTodayAttendance = myTodayAttendance,
            nextValidAttendanceStep = nextValidAttendanceStep,
            allAttendanceRows = selectedDateAttendance,
            storeTransfers = allStoreTransferRequests,
            brandEmptyPending = brandEmptyPending,
            sadReminders = activeSadReminders,
            sadReminderConfig = sadReminderConfig,
            leaderboard = staffBonusLeaderboard,
            onExecuteAttendanceStep = { step ->
                viewModel.nextUpdate.executeAttendanceStep(step, context)
            },
            onApproveTransfer = { tr -> viewModel.approvePendingStoreTransfer(tr.id) },
            onRejectTransfer = { tr -> viewModel.rejectPendingStoreTransfer(tr.id) },
            onUpdateSadReminderConfig = viewModel.nextUpdate::updateSadReminderConfig,
            onOpenSmartExchange = {
                showSmartStaffOperations = false
                showSmartExchange = true
            },
            onBack = { showSmartStaffOperations = false }
        )
    }

    if (showLiveStaffTracking && session != null && session.user.role != UserRole.GUEST) {
        val fleetVehicleOverviews by viewModel.smartFleet.vehicleOverviews.collectAsStateWithLifecycle()
        val fleetCommandMetrics by viewModel.smartFleet.commandMetrics.collectAsStateWithLifecycle()
        val fleetGeofences by viewModel.smartFleet.geofences.collectAsStateWithLifecycle()
        val fleetGeofenceEvents by viewModel.smartFleet.geofenceEvents.collectAsStateWithLifecycle()
        val fleetDispatches by viewModel.smartFleet.dispatchesForDate.collectAsStateWithLifecycle()
        val fleetFuelEntries by viewModel.smartFleet.fuelEntries.collectAsStateWithLifecycle()
        val fleetFuelSummaries by viewModel.smartFleet.fuelEfficiencySummaries.collectAsStateWithLifecycle()
        val fleetMaintenance by viewModel.smartFleet.maintenanceRecords.collectAsStateWithLifecycle()
        val fleetExpenses by viewModel.smartFleet.fleetExpenses.collectAsStateWithLifecycle()
        val fleetIncidents by viewModel.smartFleet.incidents.collectAsStateWithLifecycle()
        val fleetShiftHandovers by viewModel.smartFleet.shiftHandoversForDate.collectAsStateWithLifecycle()
        val fleetSmartNotifications by viewModel.smartFleet.smartNotifications.collectAsStateWithLifecycle()
        val fleetSettings by viewModel.smartFleet.fleetSettings.collectAsStateWithLifecycle()
        val fleetFairPerformance by viewModel.smartFleet.fairStaffPerformance.collectAsStateWithLifecycle()
        val fleetTelemetry by viewModel.smartFleet.telemetryForDate.collectAsStateWithLifecycle()

        com.example.ui.screens.SmartFleetCommandCenterScreen(
            currentUser = session.user,
            selectedDate = selectedDate,
            users = users,
            vehicles = vehicles,
            liveSnapshot = liveFleetSnapshot,
            myTrackingSession = myTrackingSession,
            nextValidAttendanceStep = nextValidAttendanceStep,
            attendanceRows = selectedDateAttendance,
            vehicleOverviews = fleetVehicleOverviews,
            commandMetrics = fleetCommandMetrics,
            geofences = fleetGeofences,
            geofenceEvents = fleetGeofenceEvents,
            dispatches = fleetDispatches,
            fuelEntries = fleetFuelEntries,
            fuelSummaries = fleetFuelSummaries,
            maintenanceRecords = fleetMaintenance,
            expenses = fleetExpenses,
            incidents = fleetIncidents,
            shiftHandovers = fleetShiftHandovers,
            smartNotifications = fleetSmartNotifications,
            fleetSettings = fleetSettings,
            fairPerformance = fleetFairPerformance,
            telemetryForDate = fleetTelemetry,
            onRequestLocationPermissionAndStartShift = {
                if (!com.example.location.StaffDutyLocationService.hasLocationPermission(context)) {
                    gpsPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else {
                    val step = nextValidAttendanceStep
                    if (step == com.example.data.repository.AttendanceStep.MORNING_PUNCH_IN ||
                        step == com.example.data.repository.AttendanceStep.AFTER_LUNCH_PUNCH_IN
                    ) {
                        viewModel.nextUpdate.executeAttendanceStep(step, context)
                    } else {
                        com.example.location.StaffDutyLocationService.startDutyTracking(
                            context = context,
                            staffId = session.user.id,
                            staffName = session.user.displayName,
                            vehicleId = session.assignedVehicle?.id ?: 0L,
                            vehicleName = session.assignedVehicle?.name.orEmpty(),
                            businessDate = selectedDate,
                            intervalSeconds = fleetSettings.movingIntervalSeconds
                        )
                    }
                }
            },
            onStopShiftTracking = {
                com.example.location.StaffDutyLocationService.stopDutyTracking(context)
                if (nextValidAttendanceStep == com.example.data.repository.AttendanceStep.FINAL_DUTY_CLOSE_OUT) {
                    viewModel.nextUpdate.executeAttendanceStep(
                        com.example.data.repository.AttendanceStep.FINAL_DUTY_CLOSE_OUT,
                        context
                    )
                }
            },
            onExecuteAttendanceStep = { step ->
                viewModel.nextUpdate.executeAttendanceStep(step, context)
            },
            onFindNearestVehicle = viewModel.smartFleet::findNearestVehicle,
            onCreateDispatch = { name, phone, addr, lat, lng, summary, prio, seq, staffId, staffName, vehId, vehName, notes ->
                viewModel.smartFleet.createOrReassignDispatch(
                    name, phone, addr, lat, lng, summary, prio, seq, staffId, staffName, vehId, vehName, notes
                )
            },
            onSubmitDeliveryProof = { dispatchId, newStatus, photoUri, sigJson, otp, failReason, feedback, rating ->
                viewModel.smartFleet.submitDeliveryProof(
                    context = context,
                    dispatchId = dispatchId,
                    newStatus = newStatus,
                    proofPhotoUri = photoUri,
                    signaturePointsJson = sigJson,
                    enteredOtp = otp,
                    failedReason = failReason,
                    customerFeedback = feedback,
                    customerRating = rating
                )
            },
            onUpdateVehicleProfile = viewModel.smartFleet::updateVehicleProfile,
            onSaveGeofence = { name, zoneType, lat, lng, radius, cooldown ->
                viewModel.smartFleet.saveGeofence(name, zoneType, lat, lng, radius, cooldown)
            },
            onDeleteGeofence = viewModel.smartFleet::deleteGeofence,
            onRecordFuel = viewModel.smartFleet::recordFuelEntry,
            onRecordMaintenance = { vehId, vehName, recType, title, notes, costAed, odoKm, nextDue, passed ->
                viewModel.smartFleet.recordMaintenanceOrInspection(
                    vehId, vehName, recType, title, notes, costAed, odoKm, nextDue, passed
                )
            },
            onRecordExpense = { vehId, vehName, cat, amt, desc ->
                viewModel.smartFleet.recordFleetExpense(vehId, vehName, cat, amt, desc)
            },
            onReportIncident = { incType, vehId, vehName, lat, lng, notes, photoUri ->
                viewModel.smartFleet.reportEmergencyOrIncident(incType, vehId, vehName, lat, lng, 15f, notes, photoUri)
            },
            onAcknowledgeOrResolveIncident = viewModel.smartFleet::acknowledgeOrResolveIncident,
            onSaveShiftHandover = { vehId, vehName, hoOk, drvOk, cylOk, odoStart, odoEnd, notes ->
                viewModel.smartFleet.saveShiftHandoverAndSafetyChecklist(
                    vehId, vehName, null, null, null, null, hoOk, drvOk, cylOk, odoStart, odoEnd, notes
                )
            },
            onUpdateFleetSettings = viewModel.smartFleet::updateFleetSettings,
            onMarkNotificationRead = viewModel.smartFleet::markNotificationRead,
            onMarkAllNotificationsRead = viewModel.smartFleet::markAllNotificationsRead,
            onSyncOfflineQueueNow = viewModel.smartFleet::syncOfflineQueueNow,
            onExportFleetReport = { kind, format ->
                viewModel.smartFleet.exportFleetReport(context, kind, format)
            },
            onBack = { showLiveStaffTracking = false }
        )
    }

    if (showEnterpriseHub && session != null && session.user.role != UserRole.GUEST) {
        com.example.ui.screens.EnterpriseCommandHubScreen(
            session = session,
            controller = viewModel.enterprise4,
            products = activeProducts,
            staffUsers = users,
            vehicles = vehicles,
            onBack = { showEnterpriseHub = false }
        )
    }

    if (showDashboardCustomizer && session != null && !session.user.role.isReadOnlyRole) {
        com.example.ui.components.DashboardCustomizerSheet(
            role = session.user.role,
            currentConfig = dashboardConfig,
            onSave = viewModel.nextUpdate::saveDashboardLayout,
            onReset = viewModel.nextUpdate::resetDashboardLayout,
            onDismiss = { showDashboardCustomizer = false }
        )
    }

    if (showAiAssistant && session != null && session.user.role != UserRole.GUEST) {
        val aiViewModel: com.example.ai.CaGasAiViewModel = viewModel()
        val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
        val aiChatState by aiViewModel.chatState.collectAsStateWithLifecycle()
        val aiBriefState by aiViewModel.briefState.collectAsStateWithLifecycle()
        val operationalSnapshot = remember(
            selectedDate,
            session.user.displayName,
            session.user.role,
            dashboardSummary,
            storeRows,
            vehicles.size,
            pendingStoreTransferRequests.size,
            brandEmptyPending,
            liveFleetSnapshot.onlineCount,
            lowStockAlert.lowStockItems
        ) {
            val arabPending = brandEmptyPending
                .filter { it.brandTag.equals("Arab Gas", ignoreCase = true) }
                .sumOf { it.emptyPending }
            val emiratesPending = brandEmptyPending
                .filter { it.brandTag.equals("Emirates Gas", ignoreCase = true) }
                .sumOf { it.emptyPending }
            val otherPending = brandEmptyPending
                .filterNot {
                    it.brandTag.equals("Arab Gas", ignoreCase = true) ||
                        it.brandTag.equals("Emirates Gas", ignoreCase = true)
                }
                .sumOf { it.emptyPending }
            com.example.ai.CaGasOperationalSnapshot(
                selectedDate = selectedDate,
                roleLabel = session.user.role.name,
                userName = session.user.displayName,
                storeFullCount = dashboardSummary?.storeFullBalance ?: storeRows.sumOf { it.storeFullBalance },
                storeEmptyCount = dashboardSummary?.storeEmptyBalance ?: storeRows.sumOf { it.storeEmptyBalance },
                fleetFullCount = dashboardSummary?.allVehiclesFullBalance ?: 0,
                fleetEmptyCount = dashboardSummary?.allVehiclesEmptyBalance ?: 0,
                activeVehicleCount = dashboardSummary?.vehicleOverviews?.size ?: vehicles.size,
                todaySalesCount = dashboardSummary?.todaySales ?: 0,
                pendingTransfersCount = pendingStoreTransferRequests.size,
                arabGasEmptyPending = arabPending,
                emiratesGasEmptyPending = emiratesPending,
                otherEmptyPending = otherPending,
                onlineGpsDrivers = liveFleetSnapshot.onlineCount,
                lowStockItemNames = lowStockAlert.lowStockItems.map { it.productName }.take(8)
            )
        }
        com.example.ui.screens.CaGasAiAssistantScreen(
            snapshot = operationalSnapshot,
            activeLanguage = activeAppLanguage,
            messages = aiMessages,
            chatState = aiChatState,
            briefState = aiBriefState,
            onSendMessage = { prompt ->
                aiViewModel.sendChatMessage(prompt, operationalSnapshot, activeAppLanguage)
            },
            onGenerateBrief = {
                aiViewModel.generateExecutiveBrief(operationalSnapshot, activeAppLanguage)
            },
            onClearChat = aiViewModel::clearChat,
            onBack = { showAiAssistant = false }
        )
    }
    }
}

@Composable
private fun BoundReportsScreen(
    viewModel: AppViewModel,
    isReadOnly: Boolean,
    userRole: UserRole,
    initialReportType: ReportType,
    initialOpenedReport: ReportType?,
    onBack: (() -> Unit)?
) {
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val selectedYearMonth by viewModel.selectedYearMonth.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedVehicleId by viewModel.selectedVehicleId.collectAsStateWithLifecycle()
    val recentPurchaseCompanies by viewModel.recentPurchaseCompanies.collectAsStateWithLifecycle()
    val reportFolders by viewModel.reportFolders.collectAsStateWithLifecycle()
    val operatingMode by viewModel.adminManualSales.operatingMode.collectAsStateWithLifecycle()

    ReportsScreen(
        selectedDate = selectedDate,
        selectedYearMonth = selectedYearMonth,
        vehicles = vehicles,
        categories = categories,
        selectedVehicleId = selectedVehicleId,
        recentPurchaseCompanies = recentPurchaseCompanies,
        isReadOnly = isReadOnly,
        userRole = userRole,
        reportFolders = reportFolders,
        initialReportType = initialReportType,
        initialOpenedReport = initialOpenedReport,
        operatingMode = operatingMode,
        buildReportTable = { rType, vehId, dailyMode, company ->
            viewModel.buildReportTable(
                reportType = rType,
                vehicleFilterId = vehId,
                purchaseDailyMode = dailyMode,
                purchaseCompanyFilter = company
            )
        },
        buildExchangeReportTable = { vehId, period, section ->
            viewModel.buildReportTable(
                reportType = ReportType.LPG_EXCHANGE_REPORT,
                vehicleFilterId = vehId,
                exchangePeriod = period,
                exchangeSection = section
            )
        },
        onDateSelected = viewModel::setSelectedDate,
        onYearMonthSelected = viewModel::setSelectedYearMonth,
        onSelectVehicle = { id -> if (id != null) viewModel.selectVehicle(id) },
        onSaveReportFolderOrder = viewModel::saveReportFolderOrder,
        onAddCustomReportFolder = viewModel::addCustomReportFolder,
        onUpdateReportFolder = viewModel::updateReportFolder,
        onSaveReportCloudAndDrive = viewModel::saveReportToCloudAndDrive,
        onBack = onBack,
        onMessage = viewModel::showMessage
    )
}

@Composable
private fun BoundAdminSettingsScreen(
    viewModel: AppViewModel,
    googleEmail: String,
    notificationPreferences: com.example.data.local.NotificationPreferences,
    onUpdateNotificationPreferences: (com.example.data.local.NotificationPreferences) -> Unit,
    externalProductSearch: String?,
    onConsumeExternalProductSearch: () -> Unit,
    initialTab: Int,
    onBack: (() -> Unit)?,
    onOpenAppUpdate: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onPreviewStartupSplash: () -> Unit,
    onOpenLiveGpsTracking: () -> Unit,
    onOpenStaffOperations: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenQrStickerSettings: () -> Unit,
    onOpenStaffQrBatchHistory: () -> Unit = {},
    onOpenVehicleQrTransfer: () -> Unit = {}
) {
    val authSession by viewModel.authSession.collectAsStateWithLifecycle()
    val currentRole = authSession?.user?.role
    if (currentRole != UserRole.ADMIN) {
        LaunchedEffect(currentRole) {
            viewModel.enforceDirectRouteGuard("ADMIN_SETTINGS")
            onBack?.invoke()
        }
        return
    }
    val users by viewModel.users.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val companyStockReport by viewModel.companyStockReport.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspaceConnectionState.collectAsStateWithLifecycle()
    val driveBackupState by viewModel.driveBackupState.collectAsStateWithLifecycle()
    val permissionsStatus by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val pendingDriveRestoreJson by viewModel.pendingDriveRestoreJson.collectAsStateWithLifecycle()
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()
    val darkModeEnabled by viewModel.darkModeEnabled.collectAsStateWithLifecycle()
    val effectiveDarkMode = darkModeEnabled || themePreset == ThemePreset.MIDNIGHT_DARK
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val startupSoundStyle by viewModel.startupSoundStyle.collectAsStateWithLifecycle()
    val autoLoginEnabled by viewModel.autoLoginEnabled.collectAsStateWithLifecycle()
    val autoLogoutMode by viewModel.autoLogoutMode.collectAsStateWithLifecycle()
    val adminCredentials by viewModel.adminCredentialsState.collectAsStateWithLifecycle()
    val adminPinState by viewModel.adminPinState.collectAsStateWithLifecycle()
    val ownerViewConfigured by viewModel.ownerViewConfigured.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val allSupervisorPermissions by viewModel.allSupervisorPermissions.collectAsStateWithLifecycle()
    val activeAppLanguage by viewModel.nextUpdate.activeLanguage.collectAsStateWithLifecycle()
    val authorizedMobiles by viewModel.authorizedMobiles.collectAsStateWithLifecycle()
    val registeredDevices by viewModel.registeredDevices.collectAsStateWithLifecycle()
    val securityAuditLogs by viewModel.securityAuditLogs.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactionDisplayItems.collectAsStateWithLifecycle()
    val manualStockPermissions by viewModel.manualStockPermissions.collectAsStateWithLifecycle()
    val manualStockAuditLogs by viewModel.manualStockAuditLogs.collectAsStateWithLifecycle()
    val operatingMode by viewModel.adminManualSales.operatingMode.collectAsStateWithLifecycle()
    val resetBackups by viewModel.resetSnapshotBackups.collectAsStateWithLifecycle()

    AdminSettingsScreen(
        users = users,
        vehicles = vehicles,
        products = allProducts,
        categories = categories,
        companyStockRows = companyStockReport,
        googleEmail = googleEmail,
        workspaceState = workspaceState,
        driveBackupState = driveBackupState,
        permissionsStatus = permissionsStatus,
        pendingDriveRestoreJson = pendingDriveRestoreJson,
        themePreset = themePreset,
        darkModeEnabled = effectiveDarkMode,
        soundEnabled = soundEnabled,
        startupSoundStyle = startupSoundStyle,
        autoLoginEnabled = autoLoginEnabled,
        autoLogoutMode = autoLogoutMode,
        adminCredentials = adminCredentials,
        adminPinState = adminPinState,
        onSetupAdminPin = viewModel::setupAdminPin,
        onChangeAdminPin = viewModel::changeAdminPin,
        onRecoverAdminPin = viewModel::recoverAdminPinWithAccountVerification,
        authorizedMobiles = authorizedMobiles,
        onUpdateStaffPermissions = { staffUserId, perms ->
            viewModel.updateStaffFeaturePermissions(staffUserId, perms)
        },
        ownerViewConfigured = ownerViewConfigured,
        appUpdateState = appUpdateState,
        onCheckForAppUpdate = { viewModel.checkForAppUpdate(silent = false) },
        onOpenAppUpdate = onOpenAppUpdate,
        onThemePresetChanged = { preset ->
            SoundEffectsManager.playTapTick(soundEnabled)
            viewModel.setThemePreset(preset)
        },
        onDarkModeChanged = { enabled ->
            SoundEffectsManager.playTapTick(soundEnabled)
            viewModel.setDarkModeEnabled(enabled)
        },
        onSoundEnabledChanged = { enabled ->
            viewModel.setSoundEnabled(enabled)
            if (enabled) SoundEffectsManager.playSuccessChime(true)
        },
        onStartupSoundStyleChanged = { style ->
            viewModel.setStartupSoundStyle(style)
            if (soundEnabled) {
                SoundEffectsManager.playStartupChime(true, style)
            }
        },
        onAutoLoginChanged = viewModel::setAutoLoginEnabled,
        onAutoLogoutModeChanged = viewModel::setAutoLogoutMode,
        onUpdateAdminCredentials = viewModel::updateAdminCredentialsFromSettings,
        onUpdateOwnerViewPassword = viewModel::updateOwnerViewPasswordFromSettings,
        onPreviewStartupSplash = onPreviewStartupSplash,
        onSyncNow = viewModel::syncNow,
        onRegenerateInviteCode = viewModel::regenerateStaffInviteCode,
        onGoogleSignOut = onGoogleSignOut,
        onGrantAllPermissionsAndDrive = viewModel::requestGoogleDriveAuthorizationAndEnable,
        onToggleAutoDriveBackup = viewModel::setAutoDriveBackupEnabled,
        onBackUpToDriveNow = { viewModel.backUpToGoogleDriveNow() },
        onRestoreFromDriveNow = { viewModel.restoreFromGoogleDriveNow() },
        onConfirmDriveRestore = viewModel::confirmPendingDriveRestore,
        onDismissDriveRestore = viewModel::dismissPendingDriveRestore,
        onRefreshPermissions = { viewModel.refreshPermissionsStatus() },
        onAddStaffAndVehicle = viewModel::addStaffAndVehicle,
        onAddSupervisor = viewModel::addSupervisorAccount,
        allSupervisorPermissions = allSupervisorPermissions,
        onUpdateSupervisorPermissions = viewModel::updateSupervisorPermissions,
        onUpdateStaffName = viewModel::updateStaffName,
        onUpdatePin = viewModel::updateUserPin,
        onCreateCategory = viewModel::createCategory,
        onUpdateCategory = viewModel::updateCategory,
        onDeleteOrArchiveCategory = viewModel::deleteOrArchiveCategory,
        onMoveCategoryOrder = viewModel::moveCategoryOrder,
        onAddProduct = { cat, name, sizeKg ->
            viewModel.addProduct(category = cat, name = name, cylinderSizeKg = sizeKg)
        },
        onAddProductExtended = { cat, catId, name, sizeKg, unit, desc, iconKey, active, unitType ->
            viewModel.addProduct(
                category = cat,
                name = name,
                cylinderSizeKg = sizeKg,
                categoryId = catId,
                unit = unit,
                description = desc,
                iconKey = iconKey,
                isActive = active,
                unitType = unitType
            )
        },
        onUpdateProduct = { id, cat, name, sizeKg, active ->
            viewModel.updateProduct(
                productId = id,
                category = cat,
                name = name,
                cylinderSizeKg = sizeKg,
                isActive = active
            )
        },
        onUpdateProductExtended = { id, cat, catId, name, sizeKg, unit, desc, iconKey, active, unitType ->
            viewModel.updateProduct(
                productId = id,
                category = cat,
                name = name,
                cylinderSizeKg = sizeKg,
                isActive = active,
                categoryId = catId,
                unit = unit,
                description = desc,
                iconKey = iconKey,
                unitType = unitType
            )
        },
        onDeleteOrDeactivateProduct = viewModel::deleteOrDeactivateProduct,
        onReorderProducts = viewModel::reorderProducts,
        onToggleProductActive = viewModel::toggleProductActive,
        onToggleProductManualTrips = { productId, enabled ->
            viewModel.setProductEnabledInManualTrips(productId, enabled)
        },
        onExportBackupJson = viewModel::exportBackupJson,
        onRestoreBackupJson = viewModel::restoreBackupJson,
        activeLanguage = activeAppLanguage,
        onSelectLanguage = viewModel.nextUpdate::selectLanguage,
        onOpenLiveGpsTracking = onOpenLiveGpsTracking,
        onOpenStaffOperations = onOpenStaffOperations,
        authorizedMobileCount = authorizedMobiles.size,
        activeDeviceCount = registeredDevices.count { !it.isRevoked },
        securityAlertCount = securityAuditLogs.count { it.isAlert },
        suppliers = suppliers,
        allTransactions = allTransactions,
        onAddSupplier = { form ->
            viewModel.addSupplier(
                companyName = form.companyName,
                contactPerson = form.contactPerson,
                mobileNumber = form.mobileNumber,
                whatsAppNumber = form.whatsAppNumber,
                email = form.email,
                address = form.address,
                trnVatNumber = form.trnVatNumber,
                notes = form.notes
            )
        },
        onUpdateSupplier = { id, form ->
            viewModel.updateSupplier(
                supplierId = id,
                companyName = form.companyName,
                contactPerson = form.contactPerson,
                mobileNumber = form.mobileNumber,
                whatsAppNumber = form.whatsAppNumber,
                email = form.email,
                address = form.address,
                trnVatNumber = form.trnVatNumber,
                notes = form.notes,
                isActive = form.isActive
            )
        },
        onToggleSupplierActive = viewModel::toggleSupplierActive,
        onDeleteOrArchiveSupplier = viewModel::deleteOrArchiveSupplier,
        externalProductSearch = externalProductSearch,
        onConsumeExternalProductSearch = onConsumeExternalProductSearch,
        onOpenSecurityCenter = onOpenSecurityCenter,
        onOpenQrStickerSettings = onOpenQrStickerSettings,
        onOpenStaffQrBatchHistory = onOpenStaffQrBatchHistory,
        onOpenVehicleQrTransfer = onOpenVehicleQrTransfer,
        manualStockPermissions = manualStockPermissions,
        manualStockAuditLogs = manualStockAuditLogs,
        onUnlockStaffManualWithPassword = { rawPassword, targetStaffId, scopesCsv, reason, durationMin ->
            viewModel.verifyAdminPasswordAndSetStaffManualAccess(
                rawAdminPassword = rawPassword,
                targetStaffId = targetStaffId,
                enableManualEntry = true,
                allowedOperationsCsv = scopesCsv,
                reason = reason,
                durationMinutes = durationMin
            )
        },
        onLockStaffManualImmediately = { targetStaffId, reason ->
            viewModel.lockStaffManualEntryImmediately(
                targetStaffId = targetStaffId,
                reason = reason
            )
        },
        notificationPreferences = notificationPreferences,
        onUpdateNotificationPreferences = onUpdateNotificationPreferences,
        operatingMode = operatingMode,
        onOperatingModeChanged = { newMode ->
            SoundEffectsManager.playTapTick(soundEnabled)
            viewModel.adminManualSales.setOperatingMode(newMode)
        },
        resetBackups = resetBackups,
        onVerifyAdminPinForReset = viewModel::verifyAdminPinForTestingReset,
        onExecuteTestingDataReset = viewModel::executeTestingDataReset,
        initialTab = initialTab,
        onBack = onBack,
        onMessage = viewModel::showMessage,
        onLogout = viewModel::logout
    )
}

@Composable
private fun AntiTheftSecurityCenterHost(
    viewModel: AppViewModel,
    actor: com.example.data.local.UserAccountEntity,
    assignedVehicle: com.example.data.local.VehicleEntity?,
    allVehicles: List<com.example.data.local.VehicleEntity>,
    allUsers: List<com.example.data.local.UserAccountEntity>,
    activeProducts: List<com.example.data.local.ProductEntity>,
    selectedDate: String,
    filterForStaff: Boolean,
    onBack: () -> Unit
) {
    val allAlerts by viewModel.antiTheftAlerts.collectAsStateWithLifecycle()
    val allClosings by viewModel.vehicleClosingVerifications.collectAsStateWithLifecycle()
    val allAudits by viewModel.permanentCylinderAuditLogs.collectAsStateWithLifecycle()
    val allQueue by viewModel.offlineQrScanQueue.collectAsStateWithLifecycle()

    val alerts = remember(allAlerts, filterForStaff, actor.id, assignedVehicle?.id) {
        if (filterForStaff) {
            allAlerts.filter {
                it.staffId == actor.id || (assignedVehicle != null && it.vehicleId == assignedVehicle.id)
            }
        } else allAlerts
    }
    val closings = remember(allClosings, filterForStaff, assignedVehicle?.id) {
        if (filterForStaff) {
            allClosings.filter { assignedVehicle != null && it.vehicleId == assignedVehicle.id }
        } else allClosings
    }
    val audits = remember(allAudits, filterForStaff, actor.id, assignedVehicle?.id) {
        if (filterForStaff) {
            allAudits.filter {
                it.staffId == actor.id || (assignedVehicle != null && it.vehicleId == assignedVehicle.id)
            }
        } else allAudits
    }
    val queue = remember(allQueue, filterForStaff, actor.id) {
        if (filterForStaff) allQueue.filter { it.staffId == actor.id } else allQueue
    }

    com.example.ui.screens.AntiTheftSecurityCenterScreen(
        actor = actor,
        assignedVehicle = assignedVehicle,
        allVehicles = allVehicles,
        allUsers = allUsers,
        products = activeProducts,
        alerts = alerts,
        closingChecks = closings,
        auditLogs = audits,
        offlineQueue = queue,
        businessDate = selectedDate,
        onLookupQr = viewModel::lookupAntiTheftQr,
        onResolveAlert = viewModel::resolveAntiTheftAlert,
        onRunVehicleClosingCheck = viewModel::runDailyVehicleClosingCheck,
        onResolveClosingByAdmin = viewModel::resolveVehicleClosingByAdmin,
        onExecuteVerifiedDelivery = viewModel::executeVerifiedAntiTheftDelivery,
        onExecuteVerifiedEmptyReturn = viewModel::executeVerifiedAntiTheftEmptyReturn,
        onCommitFiveStepTransfer = viewModel::commitFiveStepVehicleTransfer,
        onLinkPhysicalSerial = viewModel::linkAntiTheftPhysicalSerial,
        onRequestOrApproveQrReplacement = viewModel::requestOrApproveAntiTheftQrReplacement,
        onEnqueueOfflineScan = viewModel::enqueueOfflineAntiTheftScan,
        onReconcileOfflineQueue = viewModel::reconcileOfflineAntiTheftQueue,
        onRecordAdminCorrection = viewModel::recordAdminAntiTheftCorrection,
        onBack = onBack
    )
}

@Composable
private fun StoreToVehicleQrLoadingHost(
    viewModel: AppViewModel,
    actor: com.example.data.local.UserAccountEntity,
    assignedVehicle: com.example.data.local.VehicleEntity?,
    allVehicles: List<com.example.data.local.VehicleEntity>,
    vehicleOverviews: List<com.example.data.model.VehicleOverview>,
    storeRows: List<com.example.data.model.StoreStockRow>,
    activeProducts: List<com.example.data.local.ProductEntity>,
    allLoadingBatches: List<com.example.data.local.StaffQrBatchEntryEntity>,
    businessDate: String,
    onBack: () -> Unit
) {
    com.example.ui.screens.StoreToVehicleQrLoadingScreen(
        actor = actor,
        assignedVehicle = assignedVehicle,
        allVehicles = allVehicles,
        vehicleOverviews = vehicleOverviews,
        storeRows = storeRows,
        products = activeProducts,
        allLoadingBatches = allLoadingBatches,
        businessDate = businessDate,
        onValidateQr = viewModel::validateStoreToVehicleQrLoading,
        onCommitQrLoading = viewModel::commitStoreToVehicleQrLoading,
        onCommitAdminManualLoading = viewModel::commitAdminManualStoreToVehicleLoading,
        onBack = onBack
    )
}

@Composable
private fun SupplierEmptyReturnHost(
    viewModel: AppViewModel,
    viewerRole: com.example.data.model.UserRole,
    selectedDate: String,
    suppliers: List<com.example.data.local.SupplierEntity>,
    activeProducts: List<com.example.data.local.ProductEntity>,
    qrCylinders: List<com.example.data.local.CylinderQrEntity>,
    purchaseQrBatches: List<com.example.data.local.PurchaseQrBatchEntity>,
    supplierEmptyReturnBatches: List<com.example.data.local.SupplierEmptyReturnBatchEntity>,
    onBack: () -> Unit
) {
    com.example.ui.screens.SupplierEmptyReturnScreen(
        viewerRole = viewerRole,
        selectedDate = selectedDate,
        suppliers = suppliers,
        products = activeProducts,
        activeCylinders = qrCylinders,
        purchaseBatches = purchaseQrBatches,
        supplierReturns = supplierEmptyReturnBatches,
        onPrepareSupplierReturn = viewModel::prepareSupplierEmptyReturn,
        onValidateHandoverQr = viewModel::validateSupplierReturnHandoverQr,
        onConfirmHandover = viewModel::confirmSupplierReturnHandover,
        onBack = onBack
    )
}

@Composable
private fun SmartExchangeHost(
    viewModel: AppViewModel,
    viewerRole: UserRole,
    actorDisplayName: String,
    staffPermissions: Set<StaffFeaturePermission>,
    products: List<com.example.data.local.ProductEntity>,
    vehicles: List<com.example.data.local.VehicleEntity>,
    assignedVehicleId: Long?,
    knownCustomerNames: List<String>,
    pendingRecords: List<com.example.data.local.CustomerEmptyPendingRecordEntity>,
    auditEvents: List<com.example.data.local.QrSmartAuditEventEntity>,
    isReadOnly: Boolean,
    initialOperation: com.example.data.model.SmartExchangeOperation = com.example.data.model.SmartExchangeOperation.FULL_CYLINDER_DELIVERY,
    onBack: () -> Unit
) {
    val pendingStoreReceives by viewModel.qrSmart.pendingStoreReceives.collectAsStateWithLifecycle()
    val oldEmptyCollections by viewModel.qrSmart.oldEmptyCollections.collectAsStateWithLifecycle()
    val directSales by viewModel.qrSmart.directSales.collectAsStateWithLifecycle()

    SmartExchangeScreen(
        viewerRole = viewerRole,
        actorDisplayName = actorDisplayName,
        staffPermissions = staffPermissions,
        products = products,
        vehicles = vehicles,
        assignedVehicleId = assignedVehicleId,
        knownCustomerNames = knownCustomerNames,
        pendingRecords = pendingRecords,
        auditEvents = auditEvents,
        onValidateFullQr = { rawQr, selectedProds, scannedFull, scannedEmpty, srcVeh ->
            viewModel.qrSmart.validateSmartExchangeFullQr(
                rawQrCodeId = rawQr,
                selectedProductIds = selectedProds,
                alreadyScannedFullQrIds = scannedFull,
                alreadyScannedEmptyQrIds = scannedEmpty,
                sourceVehicleId = srcVeh,
                staffPermissions = staffPermissions
            )
        },
        onValidateEmptyQr = { rawQr, selectedProds, scannedEmpty, scannedFull ->
            viewModel.qrSmart.validateSmartExchangeEmptyQr(
                rawQrCodeId = rawQr,
                selectedProductIds = selectedProds,
                alreadyScannedEmptyQrIds = scannedEmpty,
                alreadyScannedFullQrIds = scannedFull,
                staffPermissions = staffPermissions
            )
        },
        onCommitSmartExchange = { custName, custPhone, fullProds, emptyProds, fullQrs, emptyQrs, addPend, srcVeh, note, onOk ->
            viewModel.qrSmart.commitSmartExchange(
                customerName = custName,
                customerPhone = custPhone,
                selectedFullProductIds = fullProds,
                selectedEmptyProductIds = emptyProds,
                fullQrCodeIds = fullQrs,
                emptyQrCodeIds = emptyQrs,
                addPendingConfirmed = addPend,
                sourceVehicleId = srcVeh,
                notes = note,
                staffPermissions = staffPermissions,
                onSuccess = onOk
            )
        },
        onValidatePendingReturnQr = { rawQr, selectedProds, alreadyScanned, selectedPendingId ->
            viewModel.qrSmart.validatePendingEmptyReturnQr(
                rawQrCodeId = rawQr,
                selectedProductIds = selectedProds,
                alreadyScannedItems = alreadyScanned,
                selectedPendingRecordId = selectedPendingId,
                staffPermissions = staffPermissions
            )
        },
        onCommitPendingReturnBatch = { selectedProds, acceptedItems, srcVeh, note, onOk ->
            viewModel.qrSmart.commitPendingEmptyReturnBatch(
                selectedProductIds = selectedProds,
                acceptedItems = acceptedItems,
                sourceVehicleId = srcVeh,
                notes = note,
                staffPermissions = staffPermissions,
                onSuccess = onOk
            )
        },
        onGenerateReplacementQrsInline = if (isReadOnly) null else { prodId, count, oldQr, custName, vehId, reason, onGenerated ->
            viewModel.qrSmart.generateReplacementQrsInline(
                productId = prodId,
                count = count,
                oldQrCodeId = oldQr,
                customerName = custName,
                vehicleId = vehId,
                reason = reason
            ) { res ->
                if (res.generatedQrIds.isNotEmpty()) onGenerated(res.generatedQrIds)
            }
        },
        onOpenQrOperationCategory = null,
        onCommitSmartExchangeDetailed = { custName, custPhone, fullProds, emptyProds, fullQrs, emptyQrs, addPend, srcVeh, note ->
            viewModel.qrSmart.commitSmartExchangeDetailed(
                customerName = custName,
                customerPhone = custPhone,
                selectedFullProductIds = fullProds,
                selectedEmptyProductIds = emptyProds,
                fullQrCodeIds = fullQrs,
                emptyQrCodeIds = emptyQrs,
                addPendingConfirmed = addPend,
                sourceVehicleId = srcVeh,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onLogDraftQrRemoval = if (isReadOnly) null else { qrId, direction, custName, reason ->
            viewModel.qrSmart.logSmartExchangeDraftQrRemoval(
                qrCodeId = qrId,
                scanDirection = direction,
                customerName = custName,
                reason = reason,
                staffPermissions = staffPermissions
            )
        },
        onAdminCorrectTransaction = if (viewerRole == UserRole.ADMIN) { txId, summary, reason ->
            viewModel.qrSmart.recordAdminSmartExchangeCorrection(
                originalTransactionId = txId,
                correctionSummary = summary,
                reason = reason
            )
        } else null,
        initialOperation = initialOperation,
        pendingStoreReceives = pendingStoreReceives,
        oldEmptyCollections = oldEmptyCollections,
        directSales = directSales,
        onValidateSystemFullQr = { rawQr, selectedProds, scanned, srcVeh ->
            viewModel.qrSmart.validateSystemFullQr(
                rawQrCodeId = rawQr,
                selectedProductIds = selectedProds,
                alreadyScannedQrIds = scanned,
                sourceVehicleId = srcVeh,
                staffPermissions = staffPermissions
            )
        },
        onValidateSystemEmptyQr = { rawQr, selectedProds, scanned, isOldEmpty ->
            viewModel.qrSmart.validateSystemEmptyQr(
                rawQrCodeId = rawQr,
                selectedProductIds = selectedProds,
                alreadyScannedQrIds = scanned,
                isOldEmptyCollection = isOldEmpty,
                staffPermissions = staffPermissions
            )
        },
        onCommitFullDelivery = { custName, custPhone, fullProds, emptyProds, fullQrs, emptyQrs, srcVeh, note ->
            viewModel.qrSmart.commitFullCylinderDelivery(
                customerName = custName,
                customerPhone = custPhone,
                selectedFullProductIds = fullProds,
                selectedEmptyProductIds = emptyProds,
                fullQrCodeIds = fullQrs,
                emptyQrCodeIds = emptyQrs,
                sourceVehicleId = srcVeh,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitStandaloneEmptyCollection = { custName, custPhone, selectedProds, emptyQrs, srcVeh, note ->
            viewModel.qrSmart.commitStandaloneEmptyCollection(
                customerName = custName,
                customerPhone = custPhone,
                selectedProductIds = selectedProds,
                emptyQrCodeIds = emptyQrs,
                sourceVehicleId = srcVeh,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitDirectFullSale = { custName, custPhone, selectedProds, fullQrs, unitPrice, payMethod, payStatus, srcVeh, note ->
            viewModel.qrSmart.commitDirectFullSale(
                customerName = custName,
                customerPhone = custPhone,
                selectedProductIds = selectedProds,
                fullQrCodeIds = fullQrs,
                unitSalePrice = unitPrice,
                paymentMethod = payMethod,
                paymentStatus = payStatus,
                sourceVehicleId = srcVeh,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitOldEmptyCustomerCollection = { custName, custPhone, selectedProds, oldEmptyQrs, note ->
            viewModel.qrSmart.commitOldEmptyCustomerCollection(
                customerName = custName,
                customerPhone = custPhone,
                selectedProductIds = selectedProds,
                oldEmptyQrCodeIds = oldEmptyQrs,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onConfirmStorePhysicalReceiveQr = { rawQr, note ->
            viewModel.qrSmart.confirmStorePhysicalReceiveQr(
                rawQrCodeId = rawQr,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onBack = onBack
    )
}

@Composable
private fun CustomerMasterHost(
    viewModel: AppViewModel,
    currentUser: com.example.data.local.UserAccountEntity,
    startInCreateMode: Boolean,
    onStartSmartQrForCustomer: (com.example.data.local.CustomerProfileEntity, com.example.data.local.SmartQrMasterOperation) -> Unit,
    onBack: () -> Unit
) {
    val customers by viewModel.qrSmart.activeCustomers.collectAsStateWithLifecycle()
    val mergeAudits by viewModel.qrSmart.customerMergeAudits.collectAsStateWithLifecycle()
    com.example.ui.screens.CustomerMasterScreen(
        currentUser = currentUser,
        customers = customers,
        mergeAudits = mergeAudits,
        startInCreateMode = startInCreateMode,
        onCreateCustomer = { name, mobile, address, type, notes, adminOverride ->
            viewModel.qrSmart.createCustomerProfile(
                name = name,
                mobileNumber = mobile,
                address = address,
                customerType = type,
                notes = notes,
                allowDuplicateOverrideByAdmin = adminOverride
            )
        },
        onLoadProfileSnapshot = { cid -> viewModel.qrSmart.loadCustomerProfileSnapshot(cid) },
        onMergeDuplicateCustomers = { primaryId, dupId, reason ->
            viewModel.qrSmart.mergeDuplicateCustomers(primaryId, dupId, reason)
        },
        onStartSmartQrForCustomer = onStartSmartQrForCustomer,
        onBack = onBack
    )
}

@Composable
private fun SmartQrScanMasterHost(
    viewModel: AppViewModel,
    currentUser: com.example.data.local.UserAccountEntity,
    assignedVehicle: com.example.data.local.VehicleEntity?,
    vehicles: List<com.example.data.local.VehicleEntity>,
    products: List<com.example.data.local.ProductEntity>,
    staffPermissions: Set<StaffFeaturePermission>,
    initialOperationName: String = com.example.data.local.SmartQrMasterOperation.FULL_CYLINDER_DELIVERY.name,
    preselectedCustomerId: Long? = null,
    onBack: () -> Unit
) {
    val cylinders by viewModel.qrSmart.allCylindersIncludingRetired.collectAsStateWithLifecycle()
    val ledger by viewModel.qrSmart.smartQrMasterLedger.collectAsStateWithLifecycle()
    val pendingFullReturns by viewModel.qrSmart.smartQrPendingFullReturns.collectAsStateWithLifecycle()
    val pendingEmptyStoreReturns by viewModel.qrSmart.smartQrPendingEmptyStoreReturns.collectAsStateWithLifecycle()
    val pendingEmptyRecords by viewModel.qrSmart.customerEmptyPendingRecords.collectAsStateWithLifecycle()
    val offlineQueue by viewModel.qrSmart.smartQrOfflineQueue.collectAsStateWithLifecycle()
    val customers by viewModel.qrSmart.activeCustomers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val supplierEmptyReturnBatches by viewModel.supplierEmptyReturnBatches.collectAsStateWithLifecycle()
    val qrReplacements by viewModel.qrSmart.replacements.collectAsStateWithLifecycle()

    val candidateInitialOp = com.example.data.local.SmartQrMasterOperation.entries
        .firstOrNull { it.name == initialOperationName }
        ?: com.example.data.local.SmartQrMasterOperation.FULL_CYLINDER_DELIVERY
    val resolvedInitialOp = if (
        com.example.data.repository.SmartQrScanMasterCoordinator.isOperationVisibleForRole(
            candidateInitialOp,
            currentUser.role
        )
    ) {
        candidateInitialOp
    } else {
        com.example.data.local.SmartQrMasterOperation.FULL_CYLINDER_DELIVERY
    }

    com.example.ui.screens.SmartQrScanMasterScreen(
        currentUser = currentUser,
        assignedVehicle = assignedVehicle,
        vehicles = vehicles,
        products = products,
        cylinders = cylinders,
        ledger = ledger,
        pendingFullReturns = pendingFullReturns,
        pendingEmptyRecords = pendingEmptyRecords,
        offlineQueue = offlineQueue,
        staffPermissions = staffPermissions,
        initialOperation = resolvedInitialOp,
        customers = customers,
        pendingEmptyStoreReturns = pendingEmptyStoreReturns,
        preselectedCustomerId = preselectedCustomerId,
        onLoadCustomerProfile = { cid -> viewModel.qrSmart.loadCustomerProfileSnapshot(cid) },
        onCreateCustomerInline = { name, mobile, address ->
            viewModel.qrSmart.createCustomerProfile(name = name, mobileNumber = mobile, address = address)
        },
        onValidateQr = { op, rawQr, alreadyScanned, srcVeh, expProd, expBrand ->
            viewModel.qrSmart.validateSmartQrMasterScan(
                operation = op,
                rawQrCodeId = rawQr,
                alreadyScannedQrIds = alreadyScanned,
                sourceVehicleId = srcVeh,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                staffPermissions = staffPermissions
            )
        },
        onPreviewVehicleTransfer = { fromVeh, toVeh, verified, expFull, expEmpty ->
            viewModel.qrSmart.previewSmartQrVehicleTransfer(
                fromVehicleId = fromVeh,
                toVehicleId = toVeh,
                verifiedItems = verified,
                expectedFullQty = expFull,
                expectedEmptyQty = expEmpty
            )
        },
        onCommitFullDelivery = { cid, cCode, cName, srcVeh, qrIds, createPending, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrFullDelivery(
                customerId = cid,
                customerCode = cCode,
                customerName = cName,
                sourceVehicleId = srcVeh,
                qrCodeIds = qrIds,
                createPendingEmpty = createPending,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitCustomerFullExchange = { cid, cCode, cName, srcVeh, fullQrs, emptyQrs, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrCustomerFullExchange(
                customerId = cid,
                customerCode = cCode,
                customerName = cName,
                sourceVehicleId = srcVeh,
                fullQrCodeIds = fullQrs,
                emptyQrCodeIds = emptyQrs,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onSubmitEmptyReturnStorePending = { srcVeh, qrIds, expProd, expBrand, note ->
            viewModel.qrSmart.submitSmartQrEmptyReturnStorePending(
                sourceVehicleId = srcVeh,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onConfirmEmptyReturnStoreReceipt = { rawQr, note ->
            viewModel.qrSmart.confirmSmartQrEmptyReturnStoreReceipt(
                rawQrCodeId = rawQr,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitAuthorizedEmptyCollection = { cid, cCode, cName, recvVeh, qrIds, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrAuthorizedEmptyCollection(
                customerId = cid,
                customerCode = cCode,
                customerName = cName,
                receivingVehicleId = recvVeh,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitLoadingEmpty = { destVeh, qrIds, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrLoadingEmpty(
                destinationVehicleId = destVeh,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitEmptyReturn = { custName, recvVeh, qrIds, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrEmptyReturn(
                customerName = custName,
                receivingVehicleId = recvVeh,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onRecordPendingEmpty = { custName, prodId, brand, qty, vehId, note ->
            viewModel.qrSmart.recordSmartQrPendingEmpty(
                customerName = custName,
                productId = prodId,
                brandCompany = brand,
                pendingQty = qty,
                vehicleId = vehId,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onVerifyPendingEmptyQrReturn = { recId, qrIds, recvVeh, note ->
            viewModel.qrSmart.verifySmartQrPendingEmptyReturn(
                pendingRecordId = recId,
                qrCodeIds = qrIds,
                receivingVehicleId = recvVeh,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitFullStoreExchange = { destVeh, qrIds, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrFullStoreExchange(
                destinationVehicleId = destVeh,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onSubmitFullReturnPending = { srcVeh, qrIds, expProd, expBrand, note ->
            viewModel.qrSmart.submitSmartQrFullReturnPending(
                sourceVehicleId = srcVeh,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onConfirmFullReturnStoreReceipt = { rawQr, note ->
            viewModel.qrSmart.confirmSmartQrFullReturnStoreReceipt(
                rawQrCodeId = rawQr,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitVehicleTransfer = { fromVeh, toVeh, qrIds, expFull, expEmpty, expProd, expBrand, note ->
            viewModel.qrSmart.commitSmartQrVehicleTransfer(
                fromVehicleId = fromVeh,
                toVehicleId = toVeh,
                qrCodeIds = qrIds,
                expectedFullQty = expFull,
                expectedEmptyQty = expEmpty,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onEnqueueOffline = { op, qrIds, srcVeh, dstVeh, custName, expFull, expEmpty, note ->
            viewModel.qrSmart.enqueueSmartQrOfflineOperation(
                operation = op,
                qrCodeIds = qrIds,
                sourceVehicleId = srcVeh,
                targetVehicleId = dstVeh,
                customerName = custName,
                expectedFullQty = expFull,
                expectedEmptyQty = expEmpty,
                notes = note,
                customerId = preselectedCustomerId,
                staffPermissions = staffPermissions
            )
        },
        onSyncOfflineQueue = {
            viewModel.qrSmart.syncSmartQrOfflineQueue()
        },
        suppliers = suppliers,
        supplierEmptyReturnBatches = supplierEmptyReturnBatches,
        qrReplacements = qrReplacements,
        onValidateSupplierReplacementNewQr = { rawNewQr, rawOldQr ->
            viewModel.qrSmart.validateSmartQrSupplierReplacementNewQr(
                rawNewQrCodeId = rawNewQr,
                rawOldQrCodeId = rawOldQr,
                staffPermissions = staffPermissions
            )
        },
        onCommitSupplierEmptyReturn = { supId, supName, qrIds, expProd, expBrand, catName, note ->
            viewModel.qrSmart.commitSmartQrSupplierEmptyReturn(
                supplierId = supId,
                supplierName = supName,
                qrCodeIds = qrIds,
                expectedProductId = expProd,
                expectedBrand = expBrand,
                categoryName = catName,
                returnReason = "Supplier Empty Cylinder Return",
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onCommitSupplierReplacement = { supName, oldQr, newQr, note ->
            viewModel.qrSmart.commitSmartQrSupplierReplacement(
                supplierName = supName,
                rawOldQrCodeId = oldQr,
                rawNewQrCodeId = newQr,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onValidateCustomerReplacementOldQr = { rawOldQr, custName ->
            viewModel.qrSmart.validateSmartQrCustomerReplacementOldQr(
                rawOldQrCodeId = rawOldQr,
                customerName = custName,
                staffPermissions = staffPermissions
            )
        },
        onValidateCustomerReplacementNewQr = { rawNewQr, rawOldQr, srcVeh ->
            viewModel.qrSmart.validateSmartQrCustomerReplacementNewQr(
                rawNewQrCodeId = rawNewQr,
                rawOldQrCodeId = rawOldQr,
                sourceVehicleId = srcVeh,
                staffPermissions = staffPermissions
            )
        },
        onCommitCustomerReplacement = { cid, cCode, cName, srcVeh, oldQr, newQr, note ->
            viewModel.qrSmart.commitSmartQrCustomerReplacement(
                customerId = cid,
                customerCode = cCode,
                customerName = cName,
                sourceVehicleId = srcVeh,
                rawOldQrCodeId = oldQr,
                rawNewQrCodeId = newQr,
                notes = note,
                staffPermissions = staffPermissions
            )
        },
        onBack = onBack
    )
}

@Composable
private fun AdminQrOpsDashboardHost(
    viewModel: AppViewModel,
    viewerRole: UserRole,
    selectedDate: String,
    snapshot: com.example.data.repository.AdminQrOperationsDashboardSnapshot,
    purchaseBatchCount: Int,
    supplierReturnBatchCount: Int,
    vehicleReturnBatchCount: Int,
    qrScanLogCount: Int,
    onOpenPurchaseQrScanner: () -> Unit,
    onOpenStoreReceiving: () -> Unit,
    onOpenSupplierEmptyReturn: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(
        purchaseBatchCount,
        supplierReturnBatchCount,
        vehicleReturnBatchCount,
        qrScanLogCount
    ) {
        viewModel.refreshAdminQrOperationsSnapshot()
    }
    com.example.ui.screens.AdminQrOperationsDashboardScreen(
        viewerRole = viewerRole,
        selectedDate = selectedDate,
        snapshot = snapshot,
        onRefreshSnapshot = viewModel::refreshAdminQrOperationsSnapshot,
        onSyncNow = {
            scope.launch {
                try {
                    viewModel.syncPendingAdminStoreOpsNow()
                    viewModel.refreshAdminQrOperationsSnapshot()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    viewModel.showMessage(t.localizedMessage ?: "Unable to sync store operations right now.")
                }
            }
        },
        onOpenPurchaseQrScanner = onOpenPurchaseQrScanner,
        onOpenStoreReceiving = onOpenStoreReceiving,
        onOpenSupplierEmptyReturn = onOpenSupplierEmptyReturn,
        onBack = onBack
    )
}

@Composable
private fun AdminUniversalBatchQrHost(
    viewModel: AppViewModel,
    viewerRole: UserRole,
    actorDisplayName: String,
    initialWorkflowName: String,
    vehicles: List<com.example.data.local.VehicleEntity>,
    users: List<com.example.data.local.UserAccountEntity>,
    products: List<com.example.data.local.ProductEntity>,
    isManualStockUnlocked: Boolean,
    onBack: () -> Unit
) {
    val wf = SmartQrBatchWorkflow.entries.firstOrNull { it.name == initialWorkflowName }
        ?: SmartQrBatchWorkflow.STORE_PURCHASE_FULL
    UniversalSmartBatchQrScreen(
        viewerRole = viewerRole,
        actorDisplayName = actorDisplayName,
        initialWorkflow = wf,
        vehicles = vehicles,
        users = users,
        products = products,
        assignedVehicleId = null,
        isManualStockUnlocked = isManualStockUnlocked,
        onValidateQr = viewModel.qrSmart::validateBatchScan,
        onCommitBatch = { workflow, qrIds, srcVeh, dstVeh, custName, custPhone, supName, note, allowedProdIds, onOk ->
            viewModel.qrSmart.commitBatchScan(
                workflow = workflow,
                qrCodeIds = qrIds,
                sourceVehicleId = srcVeh,
                targetVehicleId = dstVeh,
                customerName = custName,
                customerPhone = custPhone,
                supplierName = supName,
                notes = note,
                allowedProductIds = allowedProdIds,
                onSuccess = onOk
            )
        },
        onGenerateReplacementQrsInline = { prodId, count, oldQr, custName, vehId, reason, onGenerated ->
            viewModel.qrSmart.generateReplacementQrsInline(
                productId = prodId,
                count = count,
                oldQrCodeId = oldQr,
                customerName = custName,
                vehicleId = vehId,
                reason = reason
            ) { res ->
                if (res.generatedQrIds.isNotEmpty()) onGenerated(res.generatedQrIds)
            }
        },
        onSwitchToManualEntry = onBack,
        onBack = onBack
    )
}

@Composable
private fun VehicleDetailHost(
    viewModel: AppViewModel,
    activeVehicle: com.example.data.local.VehicleEntity?,
    allVehicles: List<com.example.data.local.VehicleEntity>,
    selectedDate: String,
    rows: List<com.example.data.model.VehicleStockRow>,
    storeRows: List<com.example.data.model.StoreStockRow>,
    products: List<com.example.data.local.ProductEntity>,
    categories: List<com.example.data.local.ProductCategoryEntity>,
    transactions: List<com.example.data.model.TransactionDisplayItem>,
    pendingCustomers: List<com.example.data.model.CustomerPendingRow>,
    recentCustomerNames: List<String>,
    isReadOnly: Boolean,
    onBack: () -> Unit,
    onOpenDifferentGasReturn: (Long?) -> Unit,
    onOpenReturnHistory: () -> Unit
) {
    VehicleDetailScreen(
        vehicle = activeVehicle,
        allVehicles = allVehicles,
        selectedDate = selectedDate,
        rows = rows,
        storeRows = storeRows,
        products = products,
        categories = categories,
        transactions = transactions,
        pendingCustomers = pendingCustomers,
        recentCustomerNames = recentCustomerNames,
        isReadOnly = isReadOnly,
        onDateSelected = viewModel::setSelectedDate,
        onBack = onBack,
        onRecordTransaction = { type, pId, vId, qty, notes, custName, empNow ->
            viewModel.recordTransaction(
                type = type,
                productId = pId,
                vehicleId = vId,
                quantity = qty,
                notes = notes,
                customerName = custName,
                emptyCollectedNow = empNow,
                enforceManualLock = false
            )
        },
        onRecordBatchTransactions = { type, items, vId, notes, company, custName ->
            viewModel.recordBatchTransactions(
                type = type,
                items = items,
                vehicleId = vId,
                notes = notes,
                purchaseCompanyName = company,
                customerName = custName,
                enforceManualLock = false
            )
        },
        onRecordCustomerProductChange = { mode, retId, givId, vId, qty, custName, notes ->
            viewModel.recordCustomerProductChange(
                mode = mode,
                returnedProductId = retId,
                givenProductId = givId,
                vehicleId = vId,
                quantity = qty,
                customerName = custName,
                notes = notes
            )
        },
        onRecordMultiCustomerProductChange = { mode, retItems, givItems, vId, custName, notes ->
            viewModel.recordMultiCustomerProductChange(
                mode = mode,
                returnedItems = retItems,
                givenItems = givItems,
                vehicleId = vId,
                customerName = custName,
                notes = notes
            )
        },
        onTransferBetweenVehicles = { srcId, dstId, prodId, fullQty, emptyQty, extraFullQty, extraEmptyQty, notes ->
            viewModel.transferBetweenVehicles(
                sourceVehicleId = srcId,
                targetVehicleId = dstId,
                productId = prodId,
                fullQuantity = fullQty,
                emptyQuantity = emptyQty,
                notes = notes,
                extraFullQuantity = extraFullQty,
                extraEmptyQuantity = extraEmptyQty
            )
        },
        onUpdateTransaction = viewModel::updateTransaction,
        onDeleteTransaction = viewModel::deleteTransaction,
        onUpdateVehicleOpening = { vId, pId, oldFull, oldEmpty ->
            viewModel.updateOpeningStock(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = vId,
                productId = pId,
                openingFull = oldFull,
                openingEmpty = oldEmpty
            )
        },
        onOpenDifferentGasReturn = { onOpenDifferentGasReturn(activeVehicle?.id) },
        onOpenReturnHistory = onOpenReturnHistory
    )
}

@Composable
private fun StoreTabHost(
    viewModel: AppViewModel,
    selectedDate: String,
    storeRows: List<com.example.data.model.StoreStockRow>,
    activeProducts: List<com.example.data.local.ProductEntity>,
    allProducts: List<com.example.data.local.ProductEntity>,
    categories: List<com.example.data.local.ProductCategoryEntity>,
    vehicles: List<com.example.data.local.VehicleEntity>,
    allTransactions: List<com.example.data.model.TransactionDisplayItem>,
    suppliers: List<com.example.data.local.SupplierEntity>,
    recentPurchaseCompanies: List<String>,
    recentCustomerNames: List<String>,
    isReadOnly: Boolean,
    operatingMode: com.example.data.local.AppOperatingMode,
    pendingStoreSearchQuery: String?,
    onConsumeExternalSearch: () -> Unit,
    onOpenGlobalQuickSearch: () -> Unit,
    onOpenDifferentGasReturn: () -> Unit,
    onOpenReturnHistory: () -> Unit,
    pendingStoreQuickModal: String?,
    onConsumeInitialQuickModal: () -> Unit,
    onOpenInventory: () -> Unit,
    qrCylinders: List<com.example.data.local.CylinderQrEntity>,
    purchaseQrBatches: List<com.example.data.local.PurchaseQrBatchEntity>,
    supplierEmptyReturnBatches: List<com.example.data.local.SupplierEmptyReturnBatchEntity>,
    vehicleEmptyReturnBatches: List<com.example.data.local.VehicleEmptyReturnBatchEntity>,
    qrScanLogs: List<com.example.data.local.CylinderQrScanLogEntity>,
    onOpenPurchaseQrScanner: () -> Unit,
    onOpenSupplierEmptyReturn: () -> Unit
) {
    StoreManagementScreen(
        selectedDate = selectedDate,
        storeRows = storeRows,
        products = activeProducts,
        allProducts = allProducts,
        categories = categories,
        vehicles = vehicles,
        transactions = allTransactions,
        suppliers = suppliers,
        recentPurchaseCompanies = recentPurchaseCompanies,
        recentCustomerNames = recentCustomerNames,
        isReadOnly = isReadOnly,
        operatingMode = operatingMode,
        externalSearchQuery = pendingStoreSearchQuery,
        onConsumeExternalSearch = onConsumeExternalSearch,
        onOpenGlobalQuickSearch = onOpenGlobalQuickSearch,
        onCreateSupplier = if (isReadOnly) null else { form, onSaved ->
            viewModel.addSupplier(
                companyName = form.companyName,
                contactPerson = form.contactPerson,
                mobileNumber = form.mobileNumber,
                whatsAppNumber = form.whatsAppNumber,
                email = form.email,
                address = form.address,
                trnVatNumber = form.trnVatNumber,
                notes = form.notes,
                onCreated = onSaved
            )
        },
        onDateSelected = viewModel::setSelectedDate,
        onRecordTransaction = { type, pId, vId, qty, notes, company, custName ->
            viewModel.recordTransaction(
                type = type,
                productId = pId,
                vehicleId = vId,
                quantity = qty,
                notes = notes,
                purchaseCompanyName = company,
                customerName = custName,
                enforceManualLock = false
            )
        },
        onRecordBatchTransactions = { type, items, vId, notes, company, custName ->
            viewModel.recordBatchTransactions(
                type = type,
                items = items,
                vehicleId = vId,
                notes = notes,
                purchaseCompanyName = company,
                customerName = custName,
                enforceManualLock = false
            )
        },
        onRecordCustomerProductChange = viewModel::recordCustomerProductChange,
        onRecordMultiCustomerProductChange = viewModel::recordMultiCustomerProductChange,
        onUpdateOpeningStock = { productId, full, empty ->
            viewModel.updateOpeningStock(
                scope = StockCalculator.SCOPE_STORE,
                vehicleId = 0L,
                productId = productId,
                openingFull = full,
                openingEmpty = empty
            )
        },
        onUpdateTransaction = viewModel::updateTransaction,
        onDeleteTransaction = viewModel::deleteTransaction,
        onOpenDifferentGasReturn = onOpenDifferentGasReturn,
        onOpenReturnHistory = onOpenReturnHistory,
        onOpenSmartBatchQr = {},
        isManualStockUnlocked = true,
        initialQuickModal = pendingStoreQuickModal,
        onConsumeInitialQuickModal = onConsumeInitialQuickModal,
        onOpenInventory = onOpenInventory,
        activeCylinders = qrCylinders,
        purchaseQrBatches = purchaseQrBatches,
        supplierReturnBatches = supplierEmptyReturnBatches,
        vehicleEmptyReturnBatches = vehicleEmptyReturnBatches,
        qrScanLogs = qrScanLogs,
        onOpenPurchaseQrScanner = onOpenPurchaseQrScanner,
        onOpenSupplierEmptyReturn = onOpenSupplierEmptyReturn
    )
}

@Composable
private fun SivanPurchaseHost(
    viewModel: AppViewModel,
    currentUser: com.example.data.local.UserAccountEntity,
    assignedVehicle: com.example.data.local.VehicleEntity?,
    allUsers: List<com.example.data.local.UserAccountEntity>,
    allVehicles: List<com.example.data.local.VehicleEntity>,
    staffPermissions: Set<StaffFeaturePermission>,
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    val batches by viewModel.qrSmart.sivanPurchaseBatches.collectAsStateWithLifecycle()
    val items by viewModel.qrSmart.sivanPurchaseItems.collectAsStateWithLifecycle()
    val distributions by viewModel.qrSmart.sivanDistributions.collectAsStateWithLifecycle()

    com.example.ui.screens.SivanPurchaseQrScreen(
        currentUser = currentUser,
        assignedVehicle = assignedVehicle,
        allUsers = allUsers,
        allVehicles = allVehicles,
        batches = batches,
        items = items,
        distributions = distributions,
        staffPermissions = staffPermissions,
        initialTab = initialTab,
        onValidateQr = { rawQr, brand, size, scanned ->
            viewModel.qrSmart.validateSivanPurchaseQr(rawQr, brand, size, scanned, staffPermissions)
        },
        onSubmitPurchaseBatch = { brand, size, qrIds, vehId, vehName, dupCount, notes ->
            viewModel.qrSmart.submitSivanPurchaseBatch(
                brand = brand,
                size = size,
                qrIds = qrIds,
                vehicleId = vehId,
                vehicleName = vehName,
                duplicateAttempts = dupCount,
                notes = notes,
                staffPermissions = staffPermissions
            )
        },
        onConfirmStoreReceiving = { batchKey, confirmed, missing, rejected, notes ->
            viewModel.qrSmart.confirmSivanStoreReceiving(
                batchKey = batchKey,
                confirmedQrIds = confirmed,
                missingQrIds = missing,
                rejectedQrIds = rejected,
                notes = notes,
                staffPermissions = staffPermissions
            )
        },
        onAdminVerifyBatch = viewModel.qrSmart::verifySivanPurchaseByAdmin,
        onDistributeToStaff = viewModel.qrSmart::distributeSivanStockToStaff,
        onBack = onBack
    )
}

@Composable
private fun SecondaryMasterOverlaysHost(
    overlayScreen: String,
    session: com.example.data.model.AuthSession,
    viewModel: AppViewModel,
    context: android.content.Context,
    users: List<com.example.data.local.UserAccountEntity>,
    activeProducts: List<com.example.data.local.ProductEntity>,
    qrCylinders: List<com.example.data.local.CylinderQrEntity>,
    shareExportedFile: (java.io.File, String, String) -> Unit,
    biHubInitialTab: Int = 0,
    onOpenLiveTracking: () -> Unit = {},
    onOpenSmartBatchScanner: (SmartQrBatchWorkflow) -> Unit,
    onCloseOverlay: () -> Unit
) {
    when (overlayScreen) {
        "JINU_REFILLING" -> {
            val smartJinuOrders by viewModel.qrSmart.jinuRefillOrders.collectAsStateWithLifecycle()
            val smartPendingJinuRefills by viewModel.qrSmart.pendingJinuRefills.collectAsStateWithLifecycle()
            JinuRefillingScreen(
                viewerRole = session.user.role,
                actorDisplayName = session.user.displayName,
                allRefillOrders = smartJinuOrders,
                pendingRefillOrders = smartPendingJinuRefills,
                onOpenBatchScanner = onOpenSmartBatchScanner,
                onBack = onCloseOverlay
            )
        }
        "OLD_EMPTY_COLLECTOR" -> {
            val smartOldEmptyCollections by viewModel.qrSmart.oldEmptyCollections.collectAsStateWithLifecycle()
            val smartStaffAllocations by viewModel.qrSmart.staffAllocations.collectAsStateWithLifecycle()
            OldEmptyCollectorScreen(
                viewerRole = session.user.role,
                viewerUserId = session.user.id,
                products = activeProducts,
                oldEmptyCollections = smartOldEmptyCollections,
                staffAllocations = smartStaffAllocations,
                onOpenBatchCollectorScanner = { onOpenSmartBatchScanner(SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR) },
                onRegisterNewOldEmptyWithSpareQr = viewModel.qrSmart::registerNewOldEmptyWithSpareQr,
                onProcessOldEmptyCollection = viewModel.qrSmart::processOldEmptyCollection,
                onBack = onCloseOverlay
            )
        }
        "QR_REPLACE_PENDING" -> {
            val smartReplacements by viewModel.qrSmart.replacements.collectAsStateWithLifecycle()
            val smartPendingReplacements by viewModel.qrSmart.pendingReplacements.collectAsStateWithLifecycle()
            val smartCustomerEmptyPending by viewModel.qrSmart.customerEmptyPendingRecords.collectAsStateWithLifecycle()
            val smartStaffAllocations by viewModel.qrSmart.staffAllocations.collectAsStateWithLifecycle()
            QrReplacementAndPendingScreen(
                viewerRole = session.user.role,
                viewerUserId = session.user.id,
                activeCylinders = qrCylinders,
                replacements = smartReplacements,
                pendingReplacements = smartPendingReplacements,
                customerEmptyPendingRecords = smartCustomerEmptyPending,
                staffAllocations = smartStaffAllocations,
                onSubmitDamagedReplacement = viewModel.qrSmart::submitDamagedQrReplacement,
                onApprovePendingReplacement = viewModel.qrSmart::approvePendingQrReplacement,
                onRejectPendingReplacement = viewModel.qrSmart::rejectPendingQrReplacement,
                onOpenEmptyPendingReturnScanner = { onOpenSmartBatchScanner(SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN) },
                onBack = onCloseOverlay
            )
        }
        "STAFF_COINS_REWARDS" -> {
            val masterSelectedYearMonth by viewModel.master.selectedYearMonth.collectAsStateWithLifecycle()
            val masterBonusConfig by viewModel.master.bonusConfig.collectAsStateWithLifecycle()
            val masterProductBonusRates by viewModel.master.productBonusRates.collectAsStateWithLifecycle()
            val masterVehicleCoinAccounts by viewModel.master.vehicleCoinAccounts.collectAsStateWithLifecycle()
            val masterCylinderCoinLedger by viewModel.master.cylinderCoinLedger.collectAsStateWithLifecycle()
            val masterVehicleCoinTransactions by viewModel.master.vehicleCoinTransactions.collectAsStateWithLifecycle()
            val masterStaffSalesPerformance by viewModel.master.staffSalesPerformance.collectAsStateWithLifecycle()
            val masterActivePendingEmptyHolds by viewModel.master.activePendingEmptyHolds.collectAsStateWithLifecycle()
            val masterMonthlyApprovals by viewModel.master.monthlyApprovals.collectAsStateWithLifecycle()
            val masterBonusAuditLogs by viewModel.master.bonusAuditLogs.collectAsStateWithLifecycle()
            StaffCoinsRewardsDashboardScreen(
                viewerRole = session.user.role,
                selectedYearMonth = masterSelectedYearMonth,
                bonusConfig = masterBonusConfig,
                productBonusRates = masterProductBonusRates,
                vehicleCoinAccounts = masterVehicleCoinAccounts,
                cylinderCoinLedger = masterCylinderCoinLedger,
                vehicleCoinTransactions = masterVehicleCoinTransactions,
                staffSalesPerformance = masterStaffSalesPerformance,
                activePendingEmptyHolds = masterActivePendingEmptyHolds,
                monthlyApprovals = masterMonthlyApprovals,
                bonusAuditLogs = masterBonusAuditLogs,
                onSelectYearMonth = viewModel.master::selectYearMonth,
                onUpdateBonusConfig = viewModel.master::updateBonusConfig,
                onUpdateProductRate = viewModel.master::updateProductBonusRate,
                onAddManualAdjustment = viewModel.master::addManualCoinAdjustment,
                onApproveMonthlyReward = viewModel.master::approveMonthlySalaryReward,
                onReverseLedgerEntry = viewModel.master::reverseCylinderCoinLedger,
                onExportReport = { kind, asPdf ->
                    viewModel.master.exportMasterReport(context, kind, asPdf) { file, mime ->
                        shareExportedFile(file, mime, kind.title)
                    }
                },
                onBack = onCloseOverlay
            )
        }
        "EMERGENCY_DUTY" -> {
            val masterDutySchedules by viewModel.master.dutySchedules.collectAsStateWithLifecycle()
            val masterEmergencyOrders by viewModel.master.emergencyOrders.collectAsStateWithLifecycle()
            val masterEmergencyResponses by viewModel.master.emergencyResponses.collectAsStateWithLifecycle()
            val masterEmergencyClaims by viewModel.master.emergencyClaims.collectAsStateWithLifecycle()
            EmergencyOrdersAndDutyScreen(
                viewerRole = session.user.role,
                viewerUserId = session.user.id,
                staffUsers = users.filter { it.role == UserRole.STAFF },
                dutySchedules = masterDutySchedules,
                emergencyOrders = masterEmergencyOrders,
                emergencyResponses = masterEmergencyResponses,
                emergencyClaims = masterEmergencyClaims,
                onCreateEmergencyOrder = viewModel.master::createEmergencyOrder,
                onRespondToEmergencyOrder = { orderId, status, msg, avail, eta, isNextShift ->
                    viewModel.master.respondToEmergencyOrder(orderId, status, msg, avail, eta, isNextShift)
                },
                onSubmitDeliveryClaim = { orderId, bill, photoUri, customer ->
                    viewModel.master.submitEmergencyDeliveryClaim(orderId, bill, photoUri, customer)
                },
                onReviewDeliveryClaim = viewModel.master::reviewEmergencyDeliveryClaim,
                onSaveDutySchedule = viewModel.master::saveStaffDutySchedule,
                onBack = onCloseOverlay
            )
        }
        "PENDING_HOLD_ALERTS" -> {
            val masterAllPendingEmptyReturns by viewModel.master.allPendingEmptyReturns.collectAsStateWithLifecycle()
            val masterQrRegRequests by viewModel.master.qrRegistrationRequests.collectAsStateWithLifecycle()
            val masterInvalidScanAlerts by viewModel.master.invalidScanAlerts.collectAsStateWithLifecycle()
            PendingHoldAndAlertsScreen(
                viewerRole = session.user.role,
                viewerUserId = session.user.id,
                pendingEmptyReturns = masterAllPendingEmptyReturns,
                registrationRequests = masterQrRegRequests,
                invalidScanAlerts = masterInvalidScanAlerts,
                onConfirmStorePhysicalReceiving = { qrId ->
                    viewModel.master.confirmStorePhysicalEmptyReceiving(qrId)
                },
                onConfirmStorePhysicalReceivingBatch = { qrIds ->
                    viewModel.master.confirmStorePhysicalEmptyReceivingBatch(qrIds)
                },
                onApproveQrRegistration = viewModel.master::approveQrRegistration,
                onRejectQrRegistration = viewModel.master::rejectQrRegistration,
                onUpdateInvalidScanReview = viewModel.master::updateInvalidScanReviewStatus,
                onBack = onCloseOverlay
            )
        }
        "BI_SECURITY_HUB" -> {
            val biSnapshot by viewModel.qrSmart.biSnapshot.collectAsStateWithLifecycle()
            val biAlerts by viewModel.qrSmart.smartAnomalyAlerts.collectAsStateWithLifecycle()
            val biReconciliations by viewModel.qrSmart.dailyReconciliations.collectAsStateWithLifecycle()
            val biLowAlerts by viewModel.qrSmart.smartLowStockAlerts.collectAsStateWithLifecycle()
            val biThresholds by viewModel.qrSmart.smartLowStockThresholds.collectAsStateWithLifecycle()
            val biAuditLogs by viewModel.qrSmart.centralAuditLogs.collectAsStateWithLifecycle()
            com.example.ui.screens.BusinessIntelligenceHubScreen(
                currentUser = session.user,
                initialTab = biHubInitialTab,
                snapshot = biSnapshot,
                anomalyAlerts = biAlerts,
                reconciliationRows = biReconciliations,
                lowStockAlerts = biLowAlerts,
                lowStockThresholds = biThresholds,
                centralAuditLogs = biAuditLogs,
                onRefresh = viewModel.qrSmart::refreshBusinessIntelligence,
                onRunAnomalyScan = viewModel.qrSmart::runSmartAnomalyScan,
                onVerifyAnomalyAlert = viewModel.qrSmart::verifySmartAnomalyAlert,
                onComputeReconciliation = viewModel.qrSmart::computeAndSaveDailyReconciliation,
                onVerifyReconciliation = viewModel.qrSmart::verifyDailyReconciliation,
                onSaveLowStockThreshold = viewModel.qrSmart::saveLowStockThreshold,
                onExportAuditCsv = {
                    val res = viewModel.qrSmart.exportCentralAuditCsv(context)
                    res.onSuccess { file ->
                        shareExportedFile(file, "text/csv", "C&A GAS Smart Audit Log")
                    }
                    res
                },
                onOpenLiveTracking = onOpenLiveTracking,
                onBack = onCloseOverlay
            )
        }
    }
}





