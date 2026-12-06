package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.ManualStockPermissionEntity
import com.example.data.local.StaffManualOperationScope
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * BIG BOLD `QR SMART SCAN` Primary Dashboard Hero Button (v9.5.0 Section 2).
 *
 * Uses bright Royal Blue -> Electric Blue 3D gradient with Metallic Orange pill highlight,
 * bold uppercase white headline, and large QR icon for instant one-tap camera scanning.
 */
@Composable
fun BigBoldQrSmartScanButton(
    subtitle: String = "Tap to scan Full / Empty cylinder QR & barcodes immediately",
    badgeText: String = "ONE-TAP LIVE CAMERA",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        shadowElevation = 10.dp,
        border = BorderStroke(1.5.dp, ElectricBlueBright.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = RoyalBluePrimary, spotColor = ElectricBlueBright)
            .testTag("dashboard_hero_qr_smart_scan")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(RoyalBlueDeep, RoyalElectricBlue, ElectricBlueBright)
                    )
                )
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ArcticWhite.copy(alpha = 0.18f),
                    border = BorderStroke(1.5.dp, ArcticWhite.copy(alpha = 0.5f)),
                    modifier = Modifier.size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "QR Smart Scan",
                            tint = ArcticWhite,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MetallicOrange
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArcticWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "QR SMART SCAN",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = ArcticWhite
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ArcticWhite.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class QuickAccessShortcutSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String,
    val onClick: () -> Unit
)

/**
 * Clean, bright 8-shortcut **Dashboard Quick Access** grid (v9.5.0 Section 8).
 *
 * Includes all 8 required shortcuts:
 * 1. QR SMART SCAN
 * 2. SMART EXCHANGE
 * 3. STORE STOCK
 * 4. VEHICLE STOCK
 * 5. STORE ENTRIES (Admin Store Operations / Owner Read-Only Store History)
 * 6. VEHICLE TRANSFER
 * 7. TRANSACTION HISTORY
 * 8. REPORTS
 */
@Composable
fun DashboardQuickAccessGrid(
    viewerRole: UserRole,
    onQrSmartScan: () -> Unit,
    onSmartExchange: () -> Unit,
    onStoreStock: () -> Unit,
    onVehicleStock: () -> Unit,
    onStoreEntries: () -> Unit,
    onVehicleTransfer: () -> Unit,
    onTransactionHistory: () -> Unit,
    onReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isOwnerReadOnly = viewerRole.isOwnerReadOnly

    val shortcuts = listOf(
        QuickAccessShortcutSpec(
            title = "QR SMART SCAN",
            subtitle = if (isOwnerReadOnly) "View QR history" else "Live QR & Barcode",
            icon = Icons.Default.QrCodeScanner,
            accent = RoyalElectricBlue,
            testTag = "qa_qr_smart_scan",
            onClick = onQrSmartScan
        ),
        QuickAccessShortcutSpec(
            title = "SMART EXCHANGE",
            subtitle = if (isOwnerReadOnly) "Exchange ledger" else "Full / Empty auto calc",
            icon = Icons.Default.SwapHoriz,
            accent = MetallicOrange,
            testTag = "qa_smart_exchange",
            onClick = onSmartExchange
        ),
        QuickAccessShortcutSpec(
            title = "STORE STOCK",
            subtitle = "Main Store balances",
            icon = Icons.Default.Store,
            accent = RoyalBluePrimary,
            testTag = "qa_store_stock",
            onClick = onStoreStock
        ),
        QuickAccessShortcutSpec(
            title = "VEHICLE STOCK",
            subtitle = "Live vehicle cylinders",
            icon = Icons.Default.LocalShipping,
            accent = ElectricBlueBright,
            testTag = "qa_vehicle_stock",
            onClick = onVehicleStock
        ),
        QuickAccessShortcutSpec(
            title = "STORE ENTRIES",
            subtitle = if (isOwnerReadOnly) "Read-only store log" else "14 Admin Store Ops",
            icon = Icons.Default.Inventory2,
            accent = BrandGreenPrimary,
            testTag = "qa_store_entries",
            onClick = onStoreEntries
        ),
        QuickAccessShortcutSpec(
            title = "VEHICLE TRANSFER",
            subtitle = "Veh ↔ Veh & Store",
            icon = Icons.Default.CompareArrows,
            accent = MetallicOrangeBright,
            testTag = "qa_vehicle_transfer",
            onClick = onVehicleTransfer
        ),
        QuickAccessShortcutSpec(
            title = "TRANSACTION HISTORY",
            subtitle = "Full audit & ledger",
            icon = Icons.Default.History,
            accent = RoyalBlueDeep,
            testTag = "qa_transaction_history",
            onClick = onTransactionHistory
        ),
        QuickAccessShortcutSpec(
            title = "REPORTS",
            subtitle = "PDF & Excel export",
            icon = Icons.Default.Assessment,
            accent = ElectricBlueBright,
            testTag = "qa_reports",
            onClick = onReports
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_quick_access_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK ACCESS",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                color = if (isDark) ElectricBlueBright else RoyalBlueDeep
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isOwnerReadOnly) MetallicOrange.copy(alpha = 0.16f) else ElectricBlueSoft
            ) {
                Text(
                    text = if (isOwnerReadOnly) "OWNER VIEW-ONLY" else "8 CORE MODULES",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isOwnerReadOnly) MetallicOrange else RoyalElectricBlue,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        shortcuts.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    val cardBg = if (isDark) ObsidianElevated else ArcticWhite
                    val borderColor = if (isDark) item.accent.copy(alpha = 0.35f) else item.accent.copy(alpha = 0.24f)
                    Surface(
                        onClick = item.onClick,
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        shadowElevation = if (isDark) 0.dp else 3.dp,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(item.testTag)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(item.accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = item.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) ArcticWhite else DeepNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Admin-Only **`STAFF MANUAL ENTRY ACCESS`** Security Settings Card (v9.5.0 Section 6).
 *
 * Displays:
 * - Current overall access status: **LOCKED** (default) / **UNLOCKED**
 * - Per-staff Enable Manual Entry (requires Admin Password Verification against salted hash)
 * - Immediate Disable / Lock Manual Entry button
 * - Immutable Staff Access History log (Actor, Target Staff, Reason, Device Info, Timestamp)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffManualEntryAccessAdminCard(
    staffUsers: List<UserAccountEntity>,
    permissions: List<ManualStockPermissionEntity>,
    auditLogs: List<ManualStockAuditLogEntity>,
    onUnlockWithAdminPassword: suspend (
        rawPassword: String,
        targetStaffId: Long,
        allowedScopesCsv: String,
        reason: String,
        durationMinutes: Long
    ) -> OperationResult,
    onLockImmediately: suspend (targetStaffId: Long, reason: String) -> OperationResult,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val nowMs = System.currentTimeMillis()

    val activeUnlockedCount = permissions.count { perm ->
        perm.isUnlocked && (perm.expiresAtMs == 0L || perm.expiresAtMs > nowMs)
    }
    val globalStatusText = if (activeUnlockedCount > 0) "UNLOCKED ($activeUnlockedCount Staff)" else "LOCKED"
    val globalStatusColor = if (activeUnlockedCount > 0) MetallicOrange else BrandGreenPrimary

    var unlockTargetStaff by remember { mutableStateOf<UserAccountEntity?>(null) }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var reasonInput by remember { mutableStateOf("Admin authorized temporary manual entry") }
    var selectedScopes by remember { mutableStateOf(StaffManualOperationScope.entries.toSet()) }
    var selectedDurationMin by remember { mutableStateOf(60L) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val timeFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = if (isDark) ObsidianElevated else ArcticWhite),
        border = BorderStroke(1.2.dp, if (activeUnlockedCount > 0) MetallicOrange.copy(alpha = 0.55f) else RoyalElectricBlue.copy(alpha = 0.3f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("staff_manual_entry_access_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(globalStatusColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activeUnlockedCount > 0) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = "Staff Manual Entry Lock Status",
                            tint = globalStatusColor
                        )
                    }
                    Column {
                        Text(
                            text = "STAFF MANUAL ENTRY ACCESS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                        Text(
                            text = "Locked by default • QR Scan always remains active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = globalStatusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, globalStatusColor.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("staff_manual_access_status")
                ) {
                    Text(
                        text = globalStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = globalStatusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (staffUsers.isEmpty()) {
                Text(
                    text = "No active Staff accounts found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                staffUsers.forEach { staff ->
                    val perm = permissions.firstOrNull { it.targetUserId == staff.id }
                    val isUnlocked = perm != null && perm.isUnlocked && (perm.expiresAtMs == 0L || perm.expiresAtMs > nowMs)
                    val rowColor = if (isUnlocked) MetallicOrange else BrandGreenPrimary
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) Color.White.copy(alpha = 0.04f) else ElectricBlueSoft.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, rowColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = staff.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isUnlocked) {
                                            "UNLOCKED by ${perm!!.grantedByAdminName} • ${perm.grantReason.ifBlank { "Authorized" }}"
                                        } else {
                                            "LOCKED • QR Scan & QR Exchange only"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = rowColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (isUnlocked) "UNLOCKED" else "LOCKED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = rowColor,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        unlockTargetStaff = staff
                                        passwordInput = ""
                                        dialogError = null
                                        selectedScopes = StaffManualOperationScope.entries.toSet()
                                    },
                                    enabled = !isUnlocked,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_enable_staff_manual_entry_${staff.id}")
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enable Manual Entry", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            onLockImmediately(staff.id, "Locked immediately by Admin")
                                        }
                                    },
                                    enabled = isUnlocked,
                                    border = BorderStroke(1.dp, if (isUnlocked) BrandRedSecondary else Color.Gray.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_disable_staff_manual_entry_${staff.id}")
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Disable Manual Entry", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = "STAFF ACCESS HISTORY",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ElectricBlueBright else RoyalBlueDeep
            )

            val historyItems = auditLogs.take(8)
            if (historyItems.isEmpty()) {
                Text(
                    text = "No Staff Manual Entry unlock/lock events recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    historyItems.forEach { entry ->
                        val isBlocked = entry.eventKind == "BLOCKED_ATTEMPT"
                        val isGrant = entry.eventKind == "PERMISSION_GRANTED"
                        val tagColor = when {
                            isBlocked -> BrandRedSecondary
                            isGrant -> MetallicOrange
                            else -> BrandGreenPrimary
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tagColor.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, tagColor.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${entry.operationType} • ${entry.usedByName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tagColor
                                    )
                                    Text(
                                        text = timeFmt.format(Date(entry.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${entry.reason} (Admin: ${entry.grantedByAdminName.ifBlank { "System" }} • ${entry.deviceInfo})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Admin Password Verification Modal before unlocking Staff Manual Entry
    val target = unlockTargetStaff
    if (target != null) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) unlockTargetStaff = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Admin Password Verification",
                    tint = RoyalElectricBlue
                )
            },
            title = {
                Text(
                    text = "Admin Password Verification",
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Verify your Admin Password to unlock Manual Entry for ${target.displayName}. QR scanning stays active independently.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            dialogError = null
                        },
                        label = { Text("Admin Password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_password_verify_input")
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = { Text("Authorization Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Permitted Manual Operations",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StaffManualOperationScope.entries.forEach { opScope ->
                            val selected = opScope in selectedScopes
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedScopes = if (selected && selectedScopes.size > 1) {
                                        selectedScopes - opScope
                                    } else {
                                        selectedScopes + opScope
                                    }
                                },
                                label = { Text(opScope.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30L to "30m", 60L to "1h", 240L to "4h", 0L to "Until Locked").forEach { (mins, label) ->
                            FilterChip(
                                selected = selectedDurationMin == mins,
                                onClick = { selectedDurationMin = mins },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (!dialogError.isNullOrBlank()) {
                        Text(
                            text = dialogError!!,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = BrandRedSecondary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting && passwordInput.isNotBlank(),
                    onClick = {
                        isSubmitting = true
                        scope.launch {
                            val res = onUnlockWithAdminPassword(
                                passwordInput,
                                target.id,
                                StaffManualOperationScope.toCsv(selectedScopes),
                                reasonInput,
                                selectedDurationMin
                            )
                            isSubmitting = false
                            when (res) {
                                is OperationResult.Success -> {
                                    passwordInput = ""
                                    unlockTargetStaff = null
                                }
                                is OperationResult.ValidationError -> dialogError = res.message
                                is OperationResult.InsufficientStock -> dialogError = res.message
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                    modifier = Modifier.testTag("btn_confirm_admin_password_unlock")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Verify & Unlock", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = { unlockTargetStaff = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
