package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.auth.AdminCredentialCrypto
import com.example.data.local.AdminPinState
import com.example.data.local.UserAccountEntity
import com.example.data.model.StaffFeaturePermission
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MidnightNavyBrand
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary

/**
 * First-time Admin PIN Setup screen.
 * Shown ONLY to Admin when no Admin Security PIN is configured yet.
 * Never shown to Staff or Owner, and never shown again once configured.
 */
@Composable
fun AdminPinSetupScreen(
    adminDisplayName: String,
    onSubmitAdminPin: (newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onSetupCompleted: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlatinumWhiteBg)
            .statusBarsPadding()
            .testTag("admin_pin_setup_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Corporate Royal Blue Header Banner
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(MidnightNavyBrand, RoyalBluePrimary, ElectricBlueBright)
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Admin PIN Setup",
                                    tint = PureWhite,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "C&A GAS • ADMIN SECURITY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFBAE6FD)
                                )
                                Text(
                                    text = "Set Up Admin PIN",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PureWhite,
                                    modifier = Modifier.testTag("admin_pin_setup_heading")
                                )
                            }
                        }
                        Text(
                            text = "Welcome, $adminDisplayName. Create a secure 4–8 digit Admin PIN to protect restricted Admin operations. Your PIN is stored only as a salted cryptographic hash — never in plain text.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = PureWhite,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (successMessage != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(BrandGreenPrimary.copy(alpha = 0.12f))
                                .padding(14.dp)
                                .testTag("admin_pin_setup_success_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Admin PIN configured",
                                tint = BrandGreenPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Admin PIN Configured",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BrandGreenPrimary
                                )
                                Text(
                                    text = successMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DeepNavyText
                                )
                            }
                        }
                        Button(
                            onClick = onSetupCompleted,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("admin_pin_setup_continue_button")
                        ) {
                            Text("Continue to Admin Dashboard", fontWeight = FontWeight.Bold, color = PureWhite)
                        }
                    } else {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { raw ->
                                newPin = raw.filter { it.isDigit() }.take(8)
                                errorMessage = null
                            },
                            label = { Text("New Admin PIN (4–8 digits)") },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            trailingIcon = {
                                IconButton(onClick = { showPin = !showPin }) {
                                    Icon(
                                        imageVector = if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showPin) "Hide PIN" else "Show PIN"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_pin_setup_new_input")
                        )

                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { raw ->
                                confirmPin = raw.filter { it.isDigit() }.take(8)
                                errorMessage = null
                            },
                            label = { Text("Confirm Admin PIN") },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_pin_setup_confirm_input")
                        )

                        errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandRedSecondary,
                                modifier = Modifier.testTag("admin_pin_setup_error")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoyalBluePrimary.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = RoyalBluePrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Protected with salted PBKDF2 hashing, failed-attempt lockout, and full Audit Log tracking. Authorized Staff operations never require this PIN.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepNavyText
                                )
                            }
                        }

                        Button(
                            onClick = {
                                when {
                                    !AdminCredentialCrypto.isValidAdminPin(newPin) -> {
                                        errorMessage = "Enter a valid 4 to 8 digit Admin PIN."
                                    }
                                    newPin != confirmPin -> {
                                        errorMessage = "PIN and Confirm PIN do not match."
                                    }
                                    else -> {
                                        isSaving = true
                                        errorMessage = null
                                        onSubmitAdminPin(newPin, confirmPin) { ok, msg ->
                                            isSaving = false
                                            if (ok) {
                                                successMessage = msg
                                            } else {
                                                errorMessage = msg
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("admin_pin_setup_save_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isSaving) "Saving Secure PIN..." else "Save & Complete Admin PIN Setup",
                                fontWeight = FontWeight.ExtraBold,
                                color = PureWhite
                            )
                        }

                        TextButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("admin_pin_setup_logout_button")
                        ) {
                            Text("Sign Out", color = DeepNavyText.copy(alpha = 0.72f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Admin Settings card displaying Admin PIN configuration status (Configured / Not Configured)
 * with Set Admin PIN, Change Admin PIN, and Authorized Account Recovery actions.
 * Strictly rendered inside Admin Settings (Admin-only).
 */
@Composable
fun AdminPinManagementCard(
    adminPinState: AdminPinState,
    onOpenSetOrChangePin: () -> Unit,
    onOpenRecoverPin: () -> Unit
) {
    val isConfigured = adminPinState.isConfigured
    val statusColor = if (isConfigured) BrandGreenPrimary else MetallicOrange
    LuxuryGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_pin_management_card"),
        shape = RoundedCornerShape(18.dp),
        accentGlow = statusColor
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = "Admin PIN Management",
                        tint = statusColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "Admin Security PIN Management",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isConfigured) {
                                "Stored as salted PBKDF2 hash • Retry lockout & audit log enabled"
                            } else {
                                "Not configured yet — set an Admin PIN for restricted Admin actions"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("admin_pin_status_badge")
                ) {
                    Text(
                        text = if (isConfigured) "Configured" else "Not Configured",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenSetOrChangePin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConfigured) RoyalBluePrimary else MetallicOrange
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(if (isConfigured) "settings_change_admin_pin_button" else "settings_set_admin_pin_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isConfigured) "Change Admin PIN" else "Set Admin PIN",
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
                if (isConfigured) {
                    OutlinedButton(
                        onClick = onOpenRecoverPin,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_recover_admin_pin_button")
                    ) {
                        Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Recover", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPinChangeOrSetupDialog(
    isAlreadyConfigured: Boolean,
    onDismiss: () -> Unit,
    onSetupAdminPin: (newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onChangeAdminPin: (currentPin: String, newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPins by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isAlreadyConfigured) "Change Admin PIN" else "Set Admin PIN",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("admin_pin_manage_dialog")
            ) {
                if (isAlreadyConfigured) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { currentPin = it.filter { ch -> ch.isDigit() }.take(8); error = null },
                        label = { Text("Existing Admin PIN") },
                        singleLine = true,
                        visualTransformation = if (showPins) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_existing_admin_pin_input")
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(8); error = null },
                    label = { Text("New Admin PIN (4–8 digits)") },
                    singleLine = true,
                    visualTransformation = if (showPins) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showPins = !showPins }) {
                            Icon(
                                imageVector = if (showPins) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPins) "Hide PIN" else "Show PIN"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_new_admin_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter { ch -> ch.isDigit() }.take(8); error = null },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = if (showPins) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_confirm_admin_pin_input")
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandRedSecondary,
                        modifier = Modifier.testTag("dialog_admin_pin_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    when {
                        isAlreadyConfigured && currentPin.isBlank() ->
                            error = "Enter your existing Admin PIN first."
                        !AdminCredentialCrypto.isValidAdminPin(newPin) ->
                            error = "New Admin PIN must be 4 to 8 numeric digits."
                        newPin != confirmPin ->
                            error = "New PIN and Confirm PIN must match."
                        else -> {
                            busy = true
                            error = null
                            if (isAlreadyConfigured) {
                                onChangeAdminPin(currentPin, newPin, confirmPin) { ok, msg ->
                                    busy = false
                                    if (ok) onDismiss() else error = msg
                                }
                            } else {
                                onSetupAdminPin(newPin, confirmPin) { ok, msg ->
                                    busy = false
                                    if (ok) onDismiss() else error = msg
                                }
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                modifier = Modifier.testTag("dialog_save_admin_pin_button")
            ) {
                Text(if (busy) "Saving..." else "Save PIN", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminPinRecoveryDialog(
    maskedRecoveryEmail: String,
    onDismiss: () -> Unit,
    onRecoverAdminPin: (verificationInput: String, newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit
) {
    var verificationInput by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Authorized Admin PIN Recovery", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("admin_pin_recovery_dialog")
            ) {
                Text(
                    text = "Verify your Admin account identity using your Admin password or registered Recovery Gmail ($maskedRecoveryEmail) to securely reset your Admin PIN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = verificationInput,
                    onValueChange = { verificationInput = it; error = null },
                    label = { Text("Recovery Gmail or Admin Password") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_recovery_verify_input")
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(8); error = null },
                    label = { Text("New Admin PIN (4–8 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_recovery_new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter { ch -> ch.isDigit() }.take(8); error = null },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_recovery_confirm_pin_input")
                )
                error?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = BrandRedSecondary)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    error = null
                    onRecoverAdminPin(verificationInput, newPin, confirmPin) { ok, msg ->
                        busy = false
                        if (ok) onDismiss() else error = msg
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MetallicOrange),
                modifier = Modifier.testTag("dialog_confirm_recover_admin_pin_button")
            ) {
                Text(if (busy) "Verifying..." else "Recover & Save PIN", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Individual Staff RBAC Permission Configuration Dialog (Admin-only).
 * Allows Admin to configure Dashboard, Inventory/Vehicle Stock, Purchase Entry, Vehicle Operations,
 * Quick Cylinder Entries, Full Return to Store, Customer Exchange, LPG Exchange, Industrial Gas Exchange,
 * Exchange History, and Reports individually per Staff member with instant effect.
 */
@Composable
fun StaffPermissionsConfigDialog(
    staffUser: UserAccountEntity,
    initialPermissions: Set<StaffFeaturePermission>,
    onDismiss: () -> Unit,
    onSave: (Set<StaffFeaturePermission>) -> Unit
) {
    var selected by remember(staffUser.id, initialPermissions) { mutableStateOf(initialPermissions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = RoyalBluePrimary)
                Column {
                    Text("Staff Permissions", fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "${staffUser.displayName} • Changes take effect immediately",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("staff_permissions_config_dialog"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Admin Settings, Admin PIN Management, User/Role Management, and Security Configuration are always hidden and blocked on the backend for Staff.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoyalBluePrimary
                )
                Spacer(Modifier.height(6.dp))
                StaffFeaturePermission.entries.forEach { perm ->
                    val checked = perm in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (checked) RoyalBluePrimary.copy(alpha = 0.08f) else Color.Transparent)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selected = if (isChecked) selected + perm else selected - perm
                            },
                            colors = CheckboxDefaults.colors(checkedColor = RoyalBluePrimary),
                            modifier = Modifier.testTag("staff_perm_checkbox_${perm.name}")
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = perm.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selected) },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                modifier = Modifier.testTag("save_staff_permissions_button")
            ) {
                Text("Save Permissions", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
