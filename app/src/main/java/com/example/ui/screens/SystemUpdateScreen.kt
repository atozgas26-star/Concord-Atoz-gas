package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AdminUpdatePolicy
import com.example.data.local.SystemUpdateMode
import com.example.data.model.UserRole
import com.example.ui.components.rememberBrandEmblemBitmap
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandGreenOnContainer
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.BrandRedOnContainer
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue
import com.example.update.AppDownloadStage
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateStatus
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemUpdateScreen(
    state: AppUpdateUiState,
    userRole: UserRole?,
    roleLabel: String,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallVerifiedUpdate: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onSaveAdminPolicy: (AdminUpdatePolicy) -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val isAdmin = userRole == UserRole.ADMIN
    val logoBitmap = rememberBrandEmblemBitmap()

    BackHandler(onBack = onBack)

    var selectedMode by remember(state.adminPolicy.mode) { mutableStateOf(state.adminPolicy.mode) }
    var notificationsEnabled by remember(state.adminPolicy.notificationsEnabled) {
        mutableStateOf(state.adminPolicy.notificationsEnabled)
    }
    var minVersionInput by remember(state.adminPolicy.minSupportedVersionCode) {
        mutableStateOf(
            if (state.adminPolicy.minSupportedVersionCode > 0) {
                state.adminPolicy.minSupportedVersionCode.toString()
            } else {
                ""
            }
        )
    }

    val isDownloadingOrVerifying = state.downloadStage == AppDownloadStage.DOWNLOADING ||
        state.downloadStage == AppDownloadStage.VERIFYING

    val statusTitle = when {
        state.isChecking -> "Checking GitHub Releases..."
        state.downloadStage == AppDownloadStage.DOWNLOADING -> "Downloading Update (${state.downloadProgressPct}%)"
        state.downloadStage == AppDownloadStage.VERIFYING -> "Verifying SHA-256 & Certificate..."
        state.downloadStage == AppDownloadStage.READY_TO_INSTALL -> "Verified & Ready to Install"
        state.downloadStage == AppDownloadStage.NEEDS_INSTALL_PERMISSION -> "Install Permission Required"
        state.downloadStage == AppDownloadStage.VERIFICATION_FAILED -> "Security Verification Failed"
        state.downloadStage == AppDownloadStage.DOWNLOAD_ERROR -> "Download Failed"
        state.isMandatoryEffective -> "Mandatory Update Required"
        state.status == AppUpdateStatus.UPDATE_AVAILABLE -> "Update Available"
        state.status == AppUpdateStatus.UP_TO_DATE -> "Up to Date"
        state.status == AppUpdateStatus.ERROR -> "Update Check Failed"
        else -> "Ready to Check"
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("app_update_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from System Update"
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "C&A GAS Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("update_dialog_ca_gas_logo")
                            )
                        }
                        Column {
                            Text(
                                text = "System Update",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "C&A GAS • $roleLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("system_update_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.isMandatoryEffective) BrandRedContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(
                        1.dp,
                        when {
                            state.isMandatoryEffective -> BrandRedSecondary
                            state.status == AppUpdateStatus.UPDATE_AVAILABLE -> RoyalElectricBlue.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("system_update_version_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when {
                                        state.downloadStage == AppDownloadStage.VERIFICATION_FAILED ||
                                            state.status == AppUpdateStatus.ERROR -> Icons.Default.ErrorOutline
                                        state.downloadStage == AppDownloadStage.READY_TO_INSTALL ||
                                            state.status == AppUpdateStatus.UP_TO_DATE -> Icons.Default.CheckCircle
                                        state.isMandatoryEffective -> Icons.Default.WarningAmber
                                        state.status == AppUpdateStatus.UPDATE_AVAILABLE -> Icons.Default.NewReleases
                                        else -> Icons.Default.SystemUpdate
                                    },
                                    contentDescription = statusTitle,
                                    tint = when {
                                        state.downloadStage == AppDownloadStage.VERIFICATION_FAILED ||
                                            state.status == AppUpdateStatus.ERROR ||
                                            state.isMandatoryEffective -> BrandRedSecondary
                                        state.downloadStage == AppDownloadStage.READY_TO_INSTALL ||
                                            state.status == AppUpdateStatus.UP_TO_DATE -> BrandGreenPrimary
                                        else -> RoyalElectricBlue
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = statusTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("system_update_status_text")
                                )
                            }
                            if (state.isChecking || isDownloadingOrVerifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = BrandGreenContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Current Installed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandGreenOnContainer
                                    )
                                    Text(
                                        text = "v${state.currentVersion}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandGreenOnContainer,
                                        modifier = Modifier.testTag("system_update_current_version")
                                    )
                                    Text(
                                        text = "Code: ${state.currentVersionCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMono,
                                        color = BrandGreenOnContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            Surface(
                                color = if (state.status == AppUpdateStatus.UPDATE_AVAILABLE) {
                                    BrandRedContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Latest Available",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.status == AppUpdateStatus.UPDATE_AVAILABLE) {
                                            BrandRedOnContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = if (state.latestVersion.isNotBlank()) "v${state.latestVersion}" else "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        color = if (state.status == AppUpdateStatus.UPDATE_AVAILABLE) {
                                            BrandRedSecondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.testTag("system_update_latest_version")
                                    )
                                    Text(
                                        text = if (state.latestVersionCode > 0) {
                                            "Code: ${state.latestVersionCode}"
                                        } else if (state.publishedAt.isNotBlank()) {
                                            state.publishedAt
                                        } else {
                                            "Official GitHub"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (state.lastCheckedAtMs > 0L) {
                            val checkedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                                .format(Date(state.lastCheckedAtMs))
                            Text(
                                text = "Last checked: $checkedAt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (state.status == AppUpdateStatus.ERROR && !state.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Error",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (state.downloadStage != AppDownloadStage.IDLE) {
                item {
                    DownloadVerificationStatusCard(
                        state = state,
                        onInstallVerifiedUpdate = onInstallVerifiedUpdate,
                        onOpenInstallPermissionSettings = onOpenInstallPermissionSettings
                    )
                }
            }

            if (state.latestVersion.isNotBlank() || state.releaseNotes.isNotBlank()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("system_update_release_notes_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Release Notes",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val metaParts = buildList {
                                if (state.releaseTitle.isNotBlank()) add(state.releaseTitle)
                                if (state.publishedAt.isNotBlank()) add("Released ${state.publishedAt}")
                                state.apkSizeMb?.let { add(String.format(Locale.US, "%.1f MB", it)) }
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RoyalElectricBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            HorizontalDivider()
                            Text(
                                text = state.releaseNotes.ifBlank { "Official signed C&A GAS APK release." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("system_update_release_notes_text")
                            )
                            if (state.apkSha256.isNotBlank() || state.sha256AssetUrl.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = null,
                                        tint = BrandGreenPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (state.apkSha256.isNotBlank()) {
                                            "SHA-256: ${state.apkSha256.take(16)}..."
                                        } else {
                                            "SHA-256 & signing verification enforced before install"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMono,
                                        color = BrandGreenPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val showDownloadAction = state.status == AppUpdateStatus.UPDATE_AVAILABLE ||
                        state.isBelowMinSupportedVersion

                    if (showDownloadAction && state.downloadStage != AppDownloadStage.READY_TO_INSTALL) {
                        Button(
                            onClick = {
                                if (state.hasDownloadableApkAsset) {
                                    onDownloadUpdate()
                                } else {
                                    val opened = AppUpdateManager.openTrustedUpdateUrl(context, state.releasePageUrl)
                                    if (!opened) {
                                        onMessage("No browser found to open the official GitHub Releases page.")
                                    }
                                }
                            },
                            enabled = !state.isChecking && !isDownloadingOrVerifying,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("app_update_download_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isDownloadingOrVerifying -> "Downloading & Verifying..."
                                    state.latestVersion.isNotBlank() -> "Download Update (v${state.latestVersion})"
                                    else -> "Download Update"
                                },
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = onCheckForUpdates,
                        enabled = !state.isChecking && !isDownloadingOrVerifying,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("app_update_check_now_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.isChecking) "Checking for Updates..." else "Check for Updates",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val opened = AppUpdateManager.openTrustedUpdateUrl(context, state.releasePageUrl)
                            if (!opened) {
                                onMessage("No browser found to open GitHub Releases.")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("app_update_view_releases_button")
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("View Official GitHub Releases")
                    }
                }
            }

            if (isAdmin) {
                item {
                    AdminUpdateControlsCard(
                        selectedMode = selectedMode,
                        onSelectMode = { selectedMode = it },
                        notificationsEnabled = notificationsEnabled,
                        onToggleNotifications = { notificationsEnabled = it },
                        minVersionInput = minVersionInput,
                        onMinVersionChange = { input ->
                            minVersionInput = input.filter { it.isDigit() }.take(6)
                        },
                        currentVersionCode = state.currentVersionCode,
                        onSave = {
                            val parsedMin = minVersionInput.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            onSaveAdminPolicy(
                                AdminUpdatePolicy(
                                    mode = selectedMode,
                                    notificationsEnabled = notificationsEnabled,
                                    minSupportedVersionCode = parsedMin
                                )
                            )
                        }
                    )
                }
            } else {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("system_update_non_admin_policy_info")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Admin-managed policy",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Update policy (${if (state.adminPolicy.mode == SystemUpdateMode.MANDATORY) "Mandatory" else "Optional"}) is managed by Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadVerificationStatusCard(
    state: AppUpdateUiState,
    onInstallVerifiedUpdate: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (state.downloadStage) {
                AppDownloadStage.READY_TO_INSTALL -> BrandGreenContainer
                AppDownloadStage.VERIFICATION_FAILED,
                AppDownloadStage.DOWNLOAD_ERROR -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .testTag("system_update_download_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state.downloadStage) {
                AppDownloadStage.DOWNLOADING -> {
                    Text(
                        text = "Downloading signed APK... ${state.downloadProgressPct}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { (state.downloadProgressPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val dlMb = state.downloadedBytes / (1024.0 * 1024.0)
                        val totMb = state.totalBytes / (1024.0 * 1024.0)
                        Text(
                            text = String.format(Locale.US, "%.1f MB / %.1f MB", dlMb, totMb),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                AppDownloadStage.VERIFYING -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Verifying APK SHA-256 checksum & trusted C&A GAS signing certificate...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppDownloadStage.READY_TO_INSTALL -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Verified APK",
                            tint = BrandGreenPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "APK Verified (SHA-256 & Signing Certificate Matched)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BrandGreenOnContainer
                        )
                    }
                    Text(
                        text = "SHA-256: ${state.verifiedSha256.take(24)}...\nCert: ${state.verifiedSignerSha256.take(24)}...",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = BrandGreenOnContainer.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = onInstallVerifiedUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("system_update_install_button")
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Install Verified Update", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                AppDownloadStage.NEEDS_INSTALL_PERMISSION -> {
                    Text(
                        text = "Allow Unknown App Installs to Continue",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "The APK passed SHA-256 and certificate checks. Enable 'Allow from this source' in Android Settings, then tap Install.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenInstallPermissionSettings,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("system_update_permission_button")
                        ) {
                            Text("Open Settings")
                        }
                        Button(
                            onClick = onInstallVerifiedUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("system_update_install_button")
                        ) {
                            Text("Install Now", color = Color.White)
                        }
                    }
                }

                AppDownloadStage.INSTALLING -> {
                    Text(
                        text = "Android package installer opened. Follow the on-screen prompt to finish updating.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandGreenPrimary
                    )
                }

                AppDownloadStage.VERIFICATION_FAILED,
                AppDownloadStage.DOWNLOAD_ERROR -> {
                    Text(
                        text = state.downloadErrorMessage ?: "Update verification failed.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.testTag("system_update_error_message")
                    )
                }

                AppDownloadStage.IDLE -> Unit
            }
        }
    }
}

@Composable
private fun AdminUpdateControlsCard(
    selectedMode: SystemUpdateMode,
    onSelectMode: (SystemUpdateMode) -> Unit,
    notificationsEnabled: Boolean,
    onToggleNotifications: (Boolean) -> Unit,
    minVersionInput: String,
    onMinVersionChange: (String) -> Unit,
    currentVersionCode: Int,
    onSave: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .testTag("admin_update_controls_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = "Admin Update Controls",
                    tint = RoyalElectricBlue
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Admin Update Controls",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Update Enforcement Mode",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedMode == SystemUpdateMode.OPTIONAL,
                    onClick = { onSelectMode(SystemUpdateMode.OPTIONAL) },
                    label = { Text("Optional Update") },
                    modifier = Modifier.testTag("system_update_mode_optional")
                )
                FilterChip(
                    selected = selectedMode == SystemUpdateMode.MANDATORY,
                    onClick = { onSelectMode(SystemUpdateMode.MANDATORY) },
                    label = { Text("Mandatory Update") },
                    modifier = Modifier.testTag("system_update_mode_mandatory")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = BrandGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Update Notifications",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Notify Admin, Owner, Supervisor & Staff",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    modifier = Modifier.testTag("system_update_notifications_switch")
                )
            }

            OutlinedTextField(
                value = minVersionInput,
                onValueChange = onMinVersionChange,
                label = { Text("Minimum Supported Version Code") },
                placeholder = { Text("e.g. $currentVersionCode (0 = no minimum)") },
                supportingText = { Text("Current installed versionCode: $currentVersionCode") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("system_update_min_version_input")
            )

            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("system_update_save_policy_button")
            ) {
                Text("Save Admin Update Settings", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
