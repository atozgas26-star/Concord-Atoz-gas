package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.AdminUpdatePolicy
import com.example.data.model.UserRole
import com.example.ui.screens.SystemUpdateScreen
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.BrandRedOnContainer
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.RoyalElectricBlue
import com.example.update.AppUpdateStatus
import com.example.update.AppUpdateUiState
import java.util.Locale

@Composable
fun AppUpdateBanner(
    state: AppUpdateUiState,
    onOpenUpdateDialog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.shouldShowBanner) return
    val isMandatory = state.isMandatoryEffective
    val notesSummary = state.releaseNotes
        .lineSequence()
        .map { it.trim().removePrefix("-").removePrefix("*").trim() }
        .firstOrNull { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("**Download") }
        .orEmpty()

    Surface(
        color = BrandRedContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            if (isMandatory) 1.5.dp else 1.dp,
            if (isMandatory) BrandRedSecondary else MetallicOrangeBright.copy(alpha = 0.55f)
        ),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_available_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isMandatory) Icons.Default.WarningAmber else Icons.Default.NewReleases,
                contentDescription = if (isMandatory) "Mandatory Update Required" else "New Version Available",
                tint = BrandRedSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                val versionLabel = if (state.latestVersion.isNotBlank()) {
                    "v${state.latestVersion}"
                } else {
                    "Min Code ${state.adminPolicy.minSupportedVersionCode}"
                }
                Text(
                    text = if (isMandatory) {
                        "Mandatory Update Required: $versionLabel"
                    } else {
                        "New Version Available: $versionLabel"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BrandRedOnContainer
                )
                val datePart = state.publishedAt.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                Text(
                    text = "Installed: v${state.currentVersion} (${state.currentVersionCode})$datePart",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandRedOnContainer.copy(alpha = 0.85f)
                )
                if (notesSummary.isNotBlank()) {
                    Text(
                        text = "What's new: $notesSummary",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = BrandRedOnContainer.copy(alpha = 0.9f)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = onOpenUpdateDialog,
                colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("app_update_banner_button")
            ) {
                Text("Update Now", color = Color.White)
            }
            if (!isMandatory) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("app_update_banner_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss Update Banner",
                        tint = BrandRedOnContainer
                    )
                }
            }
        }
    }
}

@Composable
fun AppUpdateSettingsCard(
    state: AppUpdateUiState,
    onCheckForUpdate: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUpdateAvailable = state.status == AppUpdateStatus.UPDATE_AVAILABLE

    LuxuryGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentGlow = if (isUpdateAvailable || state.isMandatoryEffective) MetallicOrangeBright else RoyalElectricBlue,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_update_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isUpdateAvailable) Icons.Default.NewReleases else Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = if (isUpdateAvailable) BrandRedSecondary else BrandGreenPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "App System Update",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Installed: v${state.currentVersion} (Code ${state.currentVersionCode})",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (state.isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            when {
                state.isMandatoryEffective -> {
                    Text(
                        text = "Mandatory update policy active (v${state.latestVersion.ifBlank { state.currentVersion }}).",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandRedSecondary
                    )
                }
                state.status == AppUpdateStatus.UPDATE_AVAILABLE -> {
                    val sizeSuffix = state.apkSizeMb?.let { " (${String.format(Locale.US, "%.1f", it)} MB)" }.orEmpty()
                    Text(
                        text = "New build v${state.latestVersion} is ready$sizeSuffix.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandRedOnContainer
                    )
                }
                state.status == AppUpdateStatus.UP_TO_DATE -> {
                    Text(
                        text = "You are running the latest version (v${state.currentVersion}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandGreenPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                state.status == AppUpdateStatus.ERROR -> {
                    Text(
                        text = state.errorMessage ?: "Could not check for updates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> {
                    Text(
                        text = "Check official C&A GAS GitHub Releases and manage Admin update controls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckForUpdate,
                    enabled = !state.isChecking,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_update_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isChecking) "Checking..." else "Check Update")
                }
                if (isUpdateAvailable || state.isMandatoryEffective) {
                    Button(
                        onClick = onOpenUpdateDialog,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_update_dialog_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update Now", color = Color.White)
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenUpdateDialog,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_update_dialog_button")
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("System Update")
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    state: AppUpdateUiState,
    roleLabel: String,
    userRole: UserRole? = null,
    onCheckForUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit = {},
    onInstallVerifiedUpdate: () -> Unit = {},
    onOpenInstallPermissionSettings: () -> Unit = {},
    onSaveAdminPolicy: (AdminUpdatePolicy) -> Unit = {},
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SystemUpdateScreen(
            state = state,
            userRole = userRole,
            roleLabel = roleLabel,
            onCheckForUpdates = onCheckForUpdate,
            onDownloadUpdate = onDownloadUpdate,
            onInstallVerifiedUpdate = onInstallVerifiedUpdate,
            onOpenInstallPermissionSettings = onOpenInstallPermissionSettings,
            onSaveAdminPolicy = onSaveAdminPolicy,
            onBack = onDismiss,
            onMessage = onMessage
        )
    }
}
