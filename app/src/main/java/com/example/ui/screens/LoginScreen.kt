package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.AdminRecoveryUiState
import com.example.auth.BiometricAvailability
import com.example.auth.PhoneOtpStage
import com.example.auth.PhoneOtpUiState
import com.example.auth.RecoveryPurpose
import com.example.auth.UaePhoneValidator
import com.example.data.local.AdminCredentialsState
import com.example.data.local.BiometricUnlockState
import com.example.data.local.UserAccountEntity
import com.example.data.model.ThemePreset
import com.example.data.model.UserRole
import com.example.data.remote.WorkspaceConnectionState
import com.example.ui.viewmodel.FirstTimeRegStep
import com.example.ui.viewmodel.FirstTimeRegUiState
import com.example.ui.components.AdminRecoveryDialog
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.Signature3DEmblem
import com.example.ui.components.SignatureAccentHairline
import com.example.ui.components.StaffListPickerSheet
import com.example.ui.components.StaffOneClickSelectorCard
import com.example.ui.components.luxuryTapScale
import com.example.ui.components.obsidianRoyalAtmosphere
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandGreenOnContainer
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DarkGreenContainer
import com.example.ui.theme.DarkGreenOnContainer
import com.example.ui.theme.DarkRedContainer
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
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    users: List<UserAccountEntity>,
    loginError: String?,
    googleEmail: String = "",
    workspaceState: WorkspaceConnectionState = WorkspaceConnectionState.Checking,
    cloudBusy: Boolean = false,
    isAuthenticating: Boolean = false,
    linkedStaffUsername: String = "",
    linkedStaffRole: UserRole? = null,
    themePreset: ThemePreset = ThemePreset.EMERALD_CORPORATE,
    darkModeEnabled: Boolean = false,
    soundEnabled: Boolean = true,
    autoLoginEnabled: Boolean = true,
    adminCredentials: AdminCredentialsState = AdminCredentialsState(),
    adminRecoveryState: AdminRecoveryUiState = AdminRecoveryUiState(),
    ownerViewConfigured: Boolean = false,
    biometricUnlockState: BiometricUnlockState = BiometricUnlockState(),
    biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    onRequestBiometricUnlock: () -> Unit = {},
    onThemeCycle: () -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onToggleSound: () -> Unit = {},
    onToggleAutoLogin: (Boolean) -> Unit = {},
    onJoinWorkspace: (String) -> Unit = {},
    onCreateWorkspace: () -> Unit = {},
    onRetryCloud: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    onLogin: (userId: Long, pin: String, role: UserRole) -> Unit,
    onSetupAdminCredentials: (username: String, password: String, confirmPassword: String, recoveryEmail: String) -> Unit = { _, _, _, _ -> },
    onLoginAdminWithPassword: (username: String, password: String) -> Unit = { _, _ -> },
    onSetupOwnerViewPassword: (password: String, confirmPassword: String) -> Unit = { _, _ -> },
    onLoginOwnerViewWithPassword: (password: String) -> Unit = {},
    onOpenAdminRecovery: (RecoveryPurpose) -> Unit = {},
    onSendRecoveryCode: (String) -> Unit = {},
    onVerifyPasswordReset: (code: String, newPassword: String, confirmPassword: String) -> Unit = { _, _, _ -> },
    onVerifyUsernameRecovery: (code: String) -> Unit = {},
    onUpdateRecoveredUsername: (String) -> Unit = {},
    onClearRecoveryError: () -> Unit = {},
    onDismissRecovery: () -> Unit = {},
    phoneOtpState: PhoneOtpUiState = PhoneOtpUiState(),
    firstTimeRegState: FirstTimeRegUiState = FirstTimeRegUiState(),
    onSendUaeOtp: (phoneInput: String) -> Unit = {},
    onResendUaeOtp: (phoneInput: String) -> Unit = {},
    onVerifyUaeOtp: (code: String) -> Unit = {},
    onCompleteFirstTimeRegWithPin: (pinInput: String) -> Unit = {},
    onResetPhoneOtp: () -> Unit = {},
    onLoginGuestDemo: (pin: String) -> Unit = {},
    activeLanguage: com.example.i18n.AppLanguage = com.example.i18n.AppLanguage.ENGLISH,
    onSelectLanguage: (com.example.i18n.AppLanguage) -> Unit = {},
    onClearError: () -> Unit
) {
    val isStaffRestrictedCloud = workspaceState is WorkspaceConnectionState.Connected &&
        !workspaceState.isOwnerOrAdmin &&
        linkedStaffRole != UserRole.ADMIN
    var userTouchedRole by remember { mutableStateOf(false) }
    var selectedRole by remember {
        mutableStateOf(
            if (isStaffRestrictedCloud) UserRole.STAFF else (linkedStaffRole ?: UserRole.STAFF)
        )
    }
    val adminUser = remember(users) { users.firstOrNull { it.role == UserRole.ADMIN } }
    val staffUsers = remember(users) { users.filter { it.role == UserRole.STAFF } }
    val supervisorUsers = remember(users) { users.filter { it.role == UserRole.SUPERVISOR && it.isActive } }
    var selectedStaffId by remember(staffUsers) { mutableStateOf(staffUsers.firstOrNull()?.id) }
    var selectedSupervisorId by remember(supervisorUsers) { mutableStateOf(supervisorUsers.firstOrNull()?.id) }
    var showStaffListSheet by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var showStaffPin by remember { mutableStateOf(false) }

    // Admin Username & Password inputs (Username + Password only)
    var adminUsernameInput by remember(adminCredentials.username) {
        mutableStateOf(adminCredentials.username)
    }
    var adminPasswordInput by remember { mutableStateOf("") }
    var showAdminPassword by remember { mutableStateOf(false) }

    // First-run Admin Setup inputs
    var setupUsernameInput by remember { mutableStateOf("admin_ragavan") }
    var setupPasswordInput by remember { mutableStateOf("") }
    var setupConfirmPasswordInput by remember { mutableStateOf("") }
    var setupRecoveryEmailInput by remember(googleEmail) {
        mutableStateOf(googleEmail.ifBlank { "atozgas26@gmail.com" })
    }
    var showSetupPassword by remember { mutableStateOf(false) }

    // Owner View (Read-Only) Password-only inputs
    var ownerPasswordInput by remember { mutableStateOf("") }
    var ownerConfirmPasswordInput by remember { mutableStateOf("") }
    var showOwnerPassword by remember { mutableStateOf(false) }

    LaunchedEffect(isStaffRestrictedCloud, linkedStaffRole, linkedStaffUsername, users) {
        if (isStaffRestrictedCloud && selectedRole == UserRole.ADMIN) {
            selectedRole = UserRole.STAFF
        } else if (!userTouchedRole) {
            linkedStaffRole?.let { selectedRole = it }
            if (linkedStaffUsername.isNotBlank()) {
                staffUsers.firstOrNull { it.username == linkedStaffUsername }?.let { match ->
                    selectedStaffId = match.id
                }
            }
        }
    }

    val targetUser = when (selectedRole) {
        UserRole.ADMIN -> adminUser
        UserRole.OWNER_VIEW -> null
        UserRole.SUPERVISOR -> supervisorUsers.firstOrNull { it.id == selectedSupervisorId } ?: supervisorUsers.firstOrNull()
        UserRole.STAFF -> staffUsers.firstOrNull { it.id == selectedStaffId } ?: staffUsers.firstOrNull()
        UserRole.GUEST -> null
    }

    LaunchedEffect(selectedRole, selectedStaffId, selectedSupervisorId) {
        pinInput = ""
        adminPasswordInput = ""
        ownerPasswordInput = ""
        ownerConfirmPasswordInput = ""
        onClearError()
    }

    FuturisticSpaceBackdrop(
        modifier = Modifier.fillMaxSize(),
        showEnergyParticles = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val context = LocalContext.current
            val bannerBitmap by produceState<ImageBitmap?>(initialValue = null, context) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply {
                            inScaled = false
                            inSampleSize = 1
                        }
                        BitmapFactory.decodeResource(
                            context.resources,
                            R.drawable.img_company_banner,
                            opts
                        )?.asImageBitmap()
                    }.getOrNull()
                }
            }

            // Futuristic 3D Hero Company Banner with Floating 3D Emblem
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
            ) {
                bannerBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "C&A Gas Industrial Cylinders",
                        contentScale = ContentScale.Crop,
                        alpha = 0.16f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                val isDarkHero = LocalIsDarkTheme.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (isDarkHero) {
                                Brush.verticalGradient(
                                    listOf(
                                        ObsidianMidnight.copy(alpha = 0.55f),
                                        ObsidianDeep.copy(alpha = 0.85f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        RoyalElectricBlue.copy(alpha = 0.94f),
                                        ElectricBlueBright.copy(alpha = 0.92f),
                                        RoyalElectricBlue.copy(alpha = 0.96f)
                                    )
                                )
                            }
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MetallicOrange,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "C&A GAS • 3D EDITION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            com.example.ui.components.LanguageSelectorPill(
                                currentLanguage = activeLanguage,
                                onSelectLanguage = onSelectLanguage,
                                testTag = "login_language_selector"
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ElectricBlueGlow.copy(alpha = 0.35f))
                            ) {
                                IconButton(
                                    onClick = onToggleDarkMode,
                                    modifier = Modifier.testTag("login_dark_mode_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = if (darkModeEnabled) "Switch to Light Mode" else "Switch to Warehouse Dark Mode",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Signature3DEmblem(
                            size = 82.dp,
                            enableOrbitAnimation = true,
                            showOuterHalo = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            com.example.ui.components.AnimatedCaGasBrandTitle(
                                fontSize = 23.sp,
                                compact = true,
                                onDarkSurface = true,
                                showSubtitleTrail = false,
                                testTagName = "login_animated_ca_gas_title"
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "SMART GAS MANAGEMENT",
                                style = MaterialTheme.typography.titleSmall,
                                color = com.example.ui.theme.CaGasLogoGold,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("login_company_headline")
                            )
                            Text(
                                text = if (activeLanguage == com.example.i18n.AppLanguage.ENGLISH) {
                                    "Industrial, Cutting & LPG Cylinders • Secure PIN Login"
                                } else {
                                    "${com.example.i18n.tr(com.example.i18n.StrKey.LOGIN_SIGN_IN)} • ${com.example.i18n.tr(com.example.i18n.StrKey.LOGIN_ENTER_PIN)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = com.example.ui.theme.TextSecondaryDark
                            )
                        }
                    }
                }
            }
            SignatureAccentHairline(height = 2.5.dp)

            // Main Login Card
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CloudSyncStatusBanner(
                    googleEmail = googleEmail,
                    workspaceState = workspaceState,
                    busy = cloudBusy,
                    onJoinWorkspace = onJoinWorkspace,
                    onCreateWorkspace = onCreateWorkspace,
                    onRetryCloud = onRetryCloud,
                    onGoogleSignOut = onGoogleSignOut
                )

                // Biometric Quick Unlock (Fingerprint / Face Lock) OR Logout Password-Once Notice
                if (biometricUnlockState.isReadyForBiometric &&
                    biometricAvailability == BiometricAvailability.AVAILABLE &&
                    !(biometricUnlockState.role == UserRole.ADMIN && isStaffRestrictedCloud)
                ) {
                    val savedRoleLabel = when (biometricUnlockState.role) {
                        UserRole.ADMIN -> "Admin"
                        UserRole.OWNER_VIEW -> "Owner View (Read-Only)"
                        UserRole.SUPERVISOR -> "Supervisor (View-Only)"
                        UserRole.STAFF -> "Staff"
                        UserRole.GUEST -> "Guest Demo"
                        null -> ""
                    }
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = BrandGreenPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("biometric_quick_unlock_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(BrandGreenPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Fingerprint or Face Unlock",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Fingerprint / Face Unlock Ready",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandGreenOnContainer
                                    )
                                    Text(
                                        text = "${biometricUnlockState.displayName.ifBlank { savedRoleLabel }} • $savedRoleLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BrandGreenOnContainer.copy(alpha = 0.85f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Face,
                                    contentDescription = "Face Unlock",
                                    tint = BrandGreenPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Button(
                                onClick = onRequestBiometricUnlock,
                                enabled = !isAuthenticating,
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("biometric_unlock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Unlock with Fingerprint / Face",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else if (biometricUnlockState.passwordRequiredAfterLogout) {
                    val isDarkNotice = LocalIsDarkTheme.current
                    Surface(
                        color = if (isDarkNotice) DarkRedContainer.copy(alpha = 0.72f) else BrandRedContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandRedSecondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("biometric_logout_reset_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Password Required After Logout",
                                tint = BrandRedSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Logged out — Sign in 1 time with Password / PIN to re-enable Fingerprint & Face Lock.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else if (biometricAvailability == BiometricAvailability.AVAILABLE) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = BrandGreenPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "First-time login uses Password / PIN • Next open unlocks with Fingerprint or Face Lock.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Separate Login Portals with Unique Icons (Admin, Owner View, Staff)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CHOOSE LOGIN PORTAL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    val isDarkPortals = LocalIsDarkTheme.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RolePortalCard(
                            title = "Admin",
                            subtitle = if (isStaffRestrictedCloud) "Locked" else "User + Pass",
                            icon = Icons.Default.AdminPanelSettings,
                            accentColor = RoyalElectricBlue,
                            badgeContainer = if (isDarkPortals) ObsidianElevated else ElectricBlueSoft,
                            badgeTint = if (isDarkPortals) ElectricBlueGlow else ElectricBlueOnSoft,
                            selected = selectedRole == UserRole.ADMIN,
                            enabled = !isStaffRestrictedCloud,
                            onClick = {
                                if (!isStaffRestrictedCloud) {
                                    userTouchedRole = true
                                    selectedRole = UserRole.ADMIN
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_admin_tab")
                        )
                        RolePortalCard(
                            title = "Owner View",
                            subtitle = "4-Digit PIN",
                            icon = Icons.Default.VerifiedUser,
                            accentColor = MetallicOrange,
                            badgeContainer = if (isDarkPortals) Color(0xFF3A1A0B) else MetallicOrangeSoft,
                            badgeTint = if (isDarkPortals) MetallicOrangeBright else MetallicOrangeOnSoft,
                            selected = selectedRole == UserRole.OWNER_VIEW,
                            enabled = !isStaffRestrictedCloud || ownerViewConfigured,
                            onClick = {
                                userTouchedRole = true
                                selectedRole = UserRole.OWNER_VIEW
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_owner_view_tab")
                        )
                        RolePortalCard(
                            title = "Staff",
                            subtitle = "${staffUsers.size} Staff • PIN",
                            icon = Icons.Default.LocalShipping,
                            accentColor = BrandGreenPrimary,
                            badgeContainer = if (isDarkPortals) DarkGreenContainer else BrandGreenContainer,
                            badgeTint = if (isDarkPortals) DarkGreenOnContainer else BrandGreenOnContainer,
                            selected = selectedRole == UserRole.STAFF,
                            enabled = true,
                            onClick = {
                                userTouchedRole = true
                                selectedRole = UserRole.STAFF
                                if (staffUsers.isNotEmpty()) {
                                    showStaffListSheet = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("role_staff_tab")
                        )
                    }
                    // Issue 9: Guest Demo Role Selector Card (PIN 1234 • No Mobile / No OTP • Isolated Demo Data)
                    Surface(
                        onClick = {
                            userTouchedRole = true
                            selectedRole = UserRole.GUEST
                            pinInput = ""
                            onClearError()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedRole == UserRole.GUEST) {
                            MetallicOrange.copy(alpha = 0.16f)
                        } else if (isDarkPortals) {
                            ObsidianElevated
                        } else {
                            Color.White.copy(alpha = 0.92f)
                        },
                        border = BorderStroke(
                            width = if (selectedRole == UserRole.GUEST) 1.6.dp else 1.dp,
                            color = if (selectedRole == UserRole.GUEST) MetallicOrange else RoyalElectricBlue.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_guest_demo_tab")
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = "Guest Demo Mode",
                                    tint = MetallicOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Guest Demo Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Explore full app with sample data • Demo PIN: 1234 (No phone / OTP)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectedRole == UserRole.GUEST) MetallicOrange else MetallicOrange.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (selectedRole == UserRole.GUEST) "ACTIVE" else "DEMO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selectedRole == UserRole.GUEST) Color.White else MetallicOrange,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Supervisor (View-Only) Role Selector Card — PIN-Only Login, Strictly Read-Only (No Mobile/OTP)
                    Surface(
                        onClick = {
                            userTouchedRole = true
                            selectedRole = UserRole.SUPERVISOR
                            pinInput = ""
                            onClearError()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedRole == UserRole.SUPERVISOR) {
                            BrandGreenPrimary.copy(alpha = 0.16f)
                        } else if (isDarkPortals) {
                            ObsidianElevated
                        } else {
                            Color.White.copy(alpha = 0.92f)
                        },
                        border = BorderStroke(
                            width = if (selectedRole == UserRole.SUPERVISOR) 1.6.dp else 1.dp,
                            color = if (selectedRole == UserRole.SUPERVISOR) BrandGreenPrimary else RoyalElectricBlue.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_supervisor_tab")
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
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "Supervisor View-Only",
                                    tint = BrandGreenPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Supervisor (View-Only)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Read-only stock, QR dashboard & reports • Admin-created PIN login",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectedRole == UserRole.SUPERVISOR) BrandGreenPrimary else BrandGreenPrimary.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (selectedRole == UserRole.SUPERVISOR) "ACTIVE" else "VIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selectedRole == UserRole.SUPERVISOR) Color.White else BrandGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Account Selection
                if (selectedRole == UserRole.STAFF) {
                    StaffOneClickSelectorCard(
                        selectedStaff = targetUser,
                        totalStaffCount = staffUsers.size,
                        onOpenStaffList = { showStaffListSheet = true }
                    )
                } else {
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = when (selectedRole) {
                            UserRole.ADMIN -> RoyalElectricBlue
                            UserRole.GUEST -> ElectricBlueBright
                            UserRole.SUPERVISOR -> BrandGreenPrimary
                            else -> MetallicOrange
                        }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (selectedRole == UserRole.ADMIN) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFDBEAFE)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.AdminPanelSettings,
                                            contentDescription = "Admin Portal",
                                            tint = Color(0xFF1E3A8A),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Admin Portal • ${adminUser?.displayName ?: "Ragavan"}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Full Store, Vehicle, Reports & Staff Management",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else if (selectedRole == UserRole.GUEST) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE0F2FE)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Visibility,
                                            contentDescription = "Guest Demo Portal",
                                            tint = Color(0xFF0369A1),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Guest Demo Portal (Sample Data Only)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Explore C&A GAS safely with synthetic demo data • Zero access to live company records",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else if (selectedRole == UserRole.SUPERVISOR) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFD1FAE5)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.VerifiedUser,
                                                contentDescription = "Supervisor View-Only Portal",
                                                tint = Color(0xFF065F46),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Supervisor Portal (View-Only)",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Same read-only visibility as Owner View — zero stock edits, approvals, or settings changes",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (supervisorUsers.isEmpty()) {
                                        Text(
                                            text = "No Supervisor account created yet. Ask Admin to add a Supervisor account & 4-digit PIN in Settings → Security & PINs.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MetallicOrange
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            supervisorUsers.forEach { sup ->
                                                val isChosen = sup.id == (targetUser?.id)
                                                Surface(
                                                    onClick = { selectedSupervisorId = sup.id },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isChosen) BrandGreenPrimary else BrandGreenPrimary.copy(alpha = 0.12f),
                                                    modifier = Modifier.testTag("supervisor_chip_${sup.username}")
                                                ) {
                                                    Text(
                                                        text = sup.displayName,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isChosen) Color.White else BrandGreenPrimary,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFEF3C7)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.VerifiedUser,
                                            contentDescription = "Owner View Portal",
                                            tint = Color(0xFF78350F),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Owner View Portal (Read-Only)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "View live stock, vehicles, staff logins & reports — no entry or modification allowed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedRole == UserRole.ADMIN) {
                    // Admin Username & Password Card (First-run Setup or Returning Login)
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        accentGlow = RoyalElectricBlue
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!adminCredentials.isConfigured) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.AdminPanelSettings,
                                        contentDescription = "Admin Setup",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Set Up Admin Username & Password",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Create your Admin username, password (min 6 characters), and recovery Gmail for 6-digit verification codes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = setupUsernameInput,
                                    onValueChange = {
                                        setupUsernameInput = it
                                        onClearError()
                                    },
                                    label = { Text("Admin Username") },
                                    placeholder = { Text("e.g. admin_ragavan") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null)
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_setup_username_input")
                                )

                                OutlinedTextField(
                                    value = setupPasswordInput,
                                    onValueChange = {
                                        setupPasswordInput = it
                                        onClearError()
                                    },
                                    label = { Text("Create Password") },
                                    placeholder = { Text("At least 6 characters") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showSetupPassword = !showSetupPassword }) {
                                            Icon(
                                                imageVector = if (showSetupPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showSetupPassword) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showSetupPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_setup_password_input")
                                )

                                OutlinedTextField(
                                    value = setupConfirmPasswordInput,
                                    onValueChange = {
                                        setupConfirmPasswordInput = it
                                        onClearError()
                                    },
                                    label = { Text("Confirm Password") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null)
                                    },
                                    visualTransformation = if (showSetupPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_setup_confirm_password_input")
                                )

                                OutlinedTextField(
                                    value = setupRecoveryEmailInput,
                                    onValueChange = {
                                        setupRecoveryEmailInput = it
                                        onClearError()
                                    },
                                    label = { Text("Recovery Gmail Address") },
                                    placeholder = { Text("atozgas26@gmail.com") },
                                    leadingIcon = {
                                        Icon(Icons.Default.AlternateEmail, contentDescription = null)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_setup_email_input")
                                )

                                if (loginError != null) {
                                    val isDarkErr = LocalIsDarkTheme.current
                                    Surface(
                                        color = if (isDarkErr) DarkRedContainer else BrandRedContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = loginError,
                                            color = if (isDarkErr) Color(0xFFFECACA) else BrandRedBright,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        onSetupAdminCredentials(
                                            setupUsernameInput.trim(),
                                            setupPasswordInput,
                                            setupConfirmPasswordInput,
                                            setupRecoveryEmailInput.trim()
                                        )
                                    },
                                    enabled = !isAuthenticating &&
                                        setupUsernameInput.isNotBlank() &&
                                        setupPasswordInput.length >= 6 &&
                                        setupConfirmPasswordInput.isNotEmpty() &&
                                        setupRecoveryEmailInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("admin_setup_submit_button")
                                ) {
                                    if (isAuthenticating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Saving Admin Credentials...")
                                    } else {
                                        Text(
                                            text = "Save Credentials & Sign In (ADMIN)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Admin Login",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Admin Username & Password Sign In",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (workspaceState is WorkspaceConnectionState.Connected) {
                                        "Secured Admin Login • Gmail verification code recovery ready"
                                    } else {
                                        "Local Admin Login • Gmail verification code recovery ready"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = adminUsernameInput,
                                    onValueChange = {
                                        adminUsernameInput = it
                                        onClearError()
                                    },
                                    label = { Text("Admin Username") },
                                    placeholder = { Text("Enter admin username") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null)
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_username_input")
                                )

                                OutlinedTextField(
                                    value = adminPasswordInput,
                                    onValueChange = {
                                        adminPasswordInput = it
                                        onClearError()
                                    },
                                    label = { Text("Password") },
                                    placeholder = { Text("Enter admin password") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showAdminPassword = !showAdminPassword }) {
                                            Icon(
                                                imageVector = if (showAdminPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showAdminPassword) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showAdminPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_password_input")
                                )

                                if (loginError != null) {
                                    val isDarkErr = LocalIsDarkTheme.current
                                    Surface(
                                        color = if (isDarkErr) DarkRedContainer else BrandRedContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = loginError,
                                            color = if (isDarkErr) Color(0xFFFECACA) else BrandRedBright,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        onLoginAdminWithPassword(
                                            adminUsernameInput.trim(),
                                            adminPasswordInput
                                        )
                                    },
                                    enabled = !isAuthenticating &&
                                        adminUsernameInput.isNotBlank() &&
                                        adminPasswordInput.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("admin_password_login_button")
                                ) {
                                    if (isAuthenticating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Verifying Admin Credentials...",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    } else {
                                        Text(
                                            text = "Sign In as Admin",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.MarkEmailRead,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Gmail Verification Code Recovery",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onClearError()
                                            onOpenAdminRecovery(RecoveryPurpose.FORGOT_PASSWORD)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("forgot_password_button")
                                    ) {
                                        Icon(
                                            Icons.Default.LockReset,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Forgot Password", fontSize = 12.sp, maxLines = 1)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            onClearError()
                                            onOpenAdminRecovery(RecoveryPurpose.FORGOT_USERNAME)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("forgot_username_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Badge,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Forgot Username", fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedRole == UserRole.OWNER_VIEW) {
                    // Owner View One-Password Card (Strictly Read-Only — No Entry or Modification)
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        accentGlow = MetallicOrange
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val isDarkOwnerBanner = LocalIsDarkTheme.current
                            Surface(
                                color = if (isDarkOwnerBanner) DarkGreenContainer else BrandGreenContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = if (isDarkOwnerBanner) DarkGreenOnContainer else BrandGreenOnContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "VIEW ONLY • No Entry or Modification",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkOwnerBanner) DarkGreenOnContainer else BrandGreenOnContainer
                                    )
                                }
                            }

                            if (!ownerViewConfigured) {
                                Text(
                                    text = "Create 4-Digit Owner View PIN",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Set one 4-digit numeric PIN using your mobile keyboard. Owner View shows live stock and reports in strictly read-only mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = ownerPasswordInput,
                                    onValueChange = { raw ->
                                        ownerPasswordInput = raw.filter { it.isDigit() }.take(4)
                                        onClearError()
                                    },
                                    label = { Text("Create 4-Digit Owner PIN") },
                                    placeholder = { Text("4 digits (e.g. 2468)") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showOwnerPassword = !showOwnerPassword }) {
                                            Icon(
                                                imageVector = if (showOwnerPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showOwnerPassword) "Hide PIN" else "Show PIN"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showOwnerPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Next
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_setup_password_input")
                                )

                                OutlinedTextField(
                                    value = ownerConfirmPasswordInput,
                                    onValueChange = { raw ->
                                        ownerConfirmPasswordInput = raw.filter { it.isDigit() }.take(4)
                                        onClearError()
                                    },
                                    label = { Text("Confirm 4-Digit Owner PIN") },
                                    placeholder = { Text("Re-enter 4-digit PIN") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    visualTransformation = if (showOwnerPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!isAuthenticating && ownerPasswordInput.length == 4 && ownerConfirmPasswordInput.length == 4) {
                                                onSetupOwnerViewPassword(ownerPasswordInput, ownerConfirmPasswordInput)
                                            }
                                        }
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_setup_confirm_password_input")
                                )

                                if (loginError != null) {
                                    val isDarkErr = LocalIsDarkTheme.current
                                    Surface(
                                        color = if (isDarkErr) DarkRedContainer else BrandRedContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = loginError,
                                            color = if (isDarkErr) Color(0xFFFECACA) else BrandRedBright,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        onSetupOwnerViewPassword(ownerPasswordInput, ownerConfirmPasswordInput)
                                    },
                                    enabled = !isAuthenticating &&
                                        ownerPasswordInput.length == 4 &&
                                        ownerConfirmPasswordInput.length == 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4338CA)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("owner_setup_submit_button")
                                ) {
                                    if (isAuthenticating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Creating Owner View PIN...")
                                    } else {
                                        Text(
                                            text = "Create 4-Digit PIN & Open Owner View",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Owner View 4-Digit PIN Sign In",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Enter the 4-digit Owner View PIN with your mobile keyboard to open read-only dashboards and reports.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = ownerPasswordInput,
                                    onValueChange = { raw ->
                                        ownerPasswordInput = raw.filter { it.isDigit() }.take(4)
                                        onClearError()
                                    },
                                    label = { Text("4-Digit Owner View PIN") },
                                    placeholder = { Text("Enter 4-digit PIN") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showOwnerPassword = !showOwnerPassword }) {
                                            Icon(
                                                imageVector = if (showOwnerPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showOwnerPassword) "Hide PIN" else "Show PIN"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showOwnerPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!isAuthenticating && ownerPasswordInput.length == 4) {
                                                onLoginOwnerViewWithPassword(ownerPasswordInput)
                                            }
                                        }
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_login_password_input")
                                )

                                if (loginError != null) {
                                    val isDarkErr = LocalIsDarkTheme.current
                                    Surface(
                                        color = if (isDarkErr) DarkRedContainer else BrandRedContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = loginError,
                                            color = if (isDarkErr) Color(0xFFFECACA) else BrandRedBright,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onLoginOwnerViewWithPassword(ownerPasswordInput) },
                                    enabled = !isAuthenticating && ownerPasswordInput.length == 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4338CA)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("owner_login_submit_button")
                                ) {
                                    if (isAuthenticating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Opening Owner View...")
                                    } else {
                                        Text(
                                            text = "Sign In to Owner View (Read-Only)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedRole == UserRole.GUEST) {
                    // Guest Demo PIN 1234 Login Card (Issue 9 — No Mobile Number, No OTP)
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        accentGlow = MetallicOrange
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Enter Guest Demo PIN (1234)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "No phone number or OTP required. Uses isolated synthetic sample data only.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { raw ->
                                    pinInput = raw.filter { it.isDigit() }.take(4)
                                    onClearError()
                                },
                                label = { Text("Demo PIN (Enter 1234)") },
                                placeholder = { Text("1234") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (pinInput.length == 4) {
                                            onLoginGuestDemo(pinInput)
                                        }
                                    }
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guest_demo_pin_input")
                            )
                            if (loginError != null) {
                                val isDarkErr = LocalIsDarkTheme.current
                                Surface(
                                    color = if (isDarkErr) DarkRedContainer else BrandRedContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = loginError,
                                        color = if (isDarkErr) Color(0xFFFECACA) else BrandRedBright,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            Button(
                                onClick = { onLoginGuestDemo(pinInput) },
                                enabled = pinInput.length == 4,
                                colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("guest_demo_login_button")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Enter Guest Demo Mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    // Staff Native Mobile Keyboard 4-Digit PIN Card
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        accentGlow = BrandGreenPrimary
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (targetUser != null) {
                                    "${targetUser.displayName} • 4-Digit PIN Sign In"
                                } else if (selectedRole == UserRole.SUPERVISOR) {
                                    "No Supervisor Account Configured Yet"
                                } else {
                                    "Choose Staff Name First"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (LocalIsDarkTheme.current) ElectricBlueGlow else Color(0xFF0F766E)
                            )
                            Text(
                                text = if (selectedRole == UserRole.SUPERVISOR) {
                                    "Enter your Admin-assigned 4-digit Supervisor PIN • Read-Only Access (No mobile/OTP required)"
                                } else if (workspaceState is WorkspaceConnectionState.Connected) {
                                    "Enter your 4-digit Staff PIN using your phone keyboard • Cloud Sync Verified"
                                } else {
                                    "Enter your 4-digit Staff PIN using your phone keyboard • Local Cache Ready"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { raw ->
                                    onClearError()
                                    pinInput = raw.filter { it.isDigit() }.take(4)
                                },
                                label = { Text(if (selectedRole == UserRole.SUPERVISOR) "Supervisor 4-Digit PIN" else "Staff 4-Digit PIN") },
                                placeholder = { Text("Enter 4-digit PIN") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showStaffPin = !showStaffPin }) {
                                        Icon(
                                            imageVector = if (showStaffPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showStaffPin) "Hide PIN" else "Show PIN"
                                        )
                                    }
                                },
                                visualTransformation = if (showStaffPin) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val user = targetUser
                                        if (user != null && !isAuthenticating && pinInput.length == 4) {
                                            onLogin(user.id, pinInput, selectedRole)
                                        }
                                    }
                                ),
                                enabled = targetUser != null && !isAuthenticating,
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_pin_input")
                            )

                            if (loginError != null) {
                                Surface(
                                    color = BrandRedContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = loginError,
                                        color = BrandRedBright,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val user = targetUser ?: return@Button
                                    onLogin(user.id, pinInput, selectedRole)
                                },
                                enabled = targetUser != null && !isAuthenticating && pinInput.length == 4,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("staff_login_submit_button")
                            ) {
                                if (isAuthenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Signing In...")
                                } else {
                                    Text(
                                        text = if (targetUser != null) {
                                            "Sign In • ${targetUser.displayName}"
                                        } else {
                                            "Choose Staff Name to Sign In"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val showStaffBiometric = biometricUnlockState.isReadyForBiometric &&
                                biometricAvailability == BiometricAvailability.AVAILABLE &&
                                !(biometricUnlockState.role == UserRole.ADMIN && isStaffRestrictedCloud)
                            if (showStaffBiometric) {
                                OutlinedButton(
                                    onClick = onRequestBiometricUnlock,
                                    enabled = !isAuthenticating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("staff_biometric_shortcut_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Unlock with Fingerprint or Face",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Quick Unlock with Fingerprint / Face")
                                }
                            }
                        }
                    }
                }

                // PIN-Only Security Indicator (No Mobile Number or SMS OTP Required)
                LuxuryGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    accentGlow = RoyalElectricBlue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_only_security_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(RoyalElectricBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "PIN-Only Secure Access",
                                tint = RoyalElectricBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PIN-Only Secure Access",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Owner & Staff sign in with existing individual PINs. Salted PIN hashing, attempt lockout & audit logs active.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Quick Controls: Auto-Login, Dark Mode, Theme & Sound + Credit
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = darkModeEnabled,
                        onClick = onToggleDarkMode,
                        leadingIcon = {
                            Icon(
                                if (darkModeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = "Toggle Warehouse Dark Mode",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (darkModeEnabled) "Dark Mode" else "Light Mode", fontSize = 11.sp) },
                        modifier = Modifier.testTag("login_dark_mode_chip")
                    )
                    FilterChip(
                        selected = autoLoginEnabled,
                        onClick = { onToggleAutoLogin(!autoLoginEnabled) },
                        label = { Text(if (autoLoginEnabled) "Auto-Login: ON" else "Auto-Login: OFF", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onThemeCycle,
                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = "Switch Theme", modifier = Modifier.size(16.dp)) },
                        label = { Text(themePreset.title, fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = soundEnabled,
                        onClick = onToggleSound,
                        leadingIcon = {
                            Icon(
                                if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "Toggle Sound",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (soundEnabled) "Sound" else "Mute", fontSize = 11.sp) }
                    )
                }

                Text(
                    text = "C&A GAS • Industrial & LPG Cylinder Management • Built by Ragavan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                )
            }
        }
    }

    if (showStaffListSheet) {
        StaffListPickerSheet(
            staffUsers = staffUsers,
            selectedStaffId = targetUser?.id,
            onSelectStaff = { chosen ->
                selectedStaffId = chosen.id
                pinInput = ""
                onClearError()
                showStaffListSheet = false
            },
            onDismiss = { showStaffListSheet = false }
        )
    }

    if (adminRecoveryState.activePurpose != null) {
        AdminRecoveryDialog(
            state = adminRecoveryState,
            onSendCode = onSendRecoveryCode,
            onVerifyPasswordReset = onVerifyPasswordReset,
            onVerifyUsernameRecovery = onVerifyUsernameRecovery,
            onUpdateRecoveredUsername = onUpdateRecoveredUsername,
            onUseRecoveredUsername = { recovered ->
                adminUsernameInput = recovered
                onDismissRecovery()
            },
            onClearError = onClearRecoveryError,
            onDismiss = onDismissRecovery
        )
    }
}

@Composable
private fun RolePortalCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    badgeContainer: Color,
    badgeTint: Color,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .luxuryTapScale()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            selected -> accentColor
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (selected) 4.dp else 1.dp,
        shadowElevation = if (selected) 6.dp else 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !enabled -> MaterialTheme.colorScheme.surfaceVariant
                            selected -> Color.White.copy(alpha = 0.22f)
                            else -> badgeContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "$title Portal",
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.outline
                        selected -> Color.White
                        else -> badgeTint
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    selected -> Color.White
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    selected -> com.example.ui.theme.TextSecondaryDark
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun CloudSyncStatusBanner(
    googleEmail: String,
    workspaceState: WorkspaceConnectionState,
    busy: Boolean,
    onJoinWorkspace: (String) -> Unit,
    onCreateWorkspace: () -> Unit,
    onRetryCloud: () -> Unit,
    onGoogleSignOut: () -> Unit
) {
    // Issue 10: Privacy-hardened Login Screen.
    // NEVER expose connected device counts, Google email addresses, "Switch Google" buttons,
    // or public Staff Invite Codes on the Login screen. Background Firebase sync stays active;
    // Admin-only invite code & Google account controls live strictly inside Admin Settings.
    if (workspaceState is WorkspaceConnectionState.Connected || workspaceState is WorkspaceConnectionState.Checking) {
        return
    }

    var inviteCodeInput by remember { mutableStateOf("") }

    LuxuryGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentGlow = RoyalElectricBlue,
        modifier = Modifier.testTag("login_workspace_setup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (workspaceState) {
                is WorkspaceConnectionState.NeedsSetup -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CloudSync,
                            contentDescription = "Connect Workspace",
                            tint = RoyalElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Connect Company Workspace",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = it.uppercase() },
                        label = { Text("Enter Staff Invite Code from Admin") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_invite_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onJoinWorkspace(inviteCodeInput) },
                            enabled = !busy && inviteCodeInput.trim().length >= 4,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_workspace_button")
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Join Company")
                            }
                        }
                        OutlinedButton(
                            onClick = onCreateWorkspace,
                            enabled = !busy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_workspace_button")
                        ) {
                            Text("New Workspace")
                        }
                    }
                }

                is WorkspaceConnectionState.Error -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sync paused — tap retry to reconnect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandRedBright,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRetryCloud) {
                            Text("Retry")
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}
