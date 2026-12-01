package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.ManualStockPermissionEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.AutomatedStockSummary
import com.example.data.model.QrInventoryAutomationConstants
import com.example.data.model.UserRole
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Live 8-Bucket Automated QR Stock Reconciliation Card (Section 16 & 17).
 * Corporate Navy / Royal Blue / Electric Blue / Metallic Orange / Platinum palette.
 */
@Composable
fun AutomatedLiveStockCard(
    summary: AutomatedStockSummary,
    onOpenSmartBatchQr: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    LuxuryGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentGlow = RoyalElectricBlue,
        modifier = modifier
            .fillMaxWidth()
            .testTag("automated_live_stock_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE QR STOCK RECONCILIATION",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                    )
                    Text(
                        text = "Automated 8-Bucket Inventory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                }
                if (onOpenSmartBatchQr != null) {
                    Button(
                        onClick = onOpenSmartBatchQr,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("automated_stock_open_batch_qr")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Open Smart Batch QR",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Batch QR", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockBucketTile(
                    label = "Main Store Full",
                    value = summary.mainStoreFull,
                    accent = BrandGreenPrimary,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                StockBucketTile(
                    label = "Main Store Empty",
                    value = summary.mainStoreEmpty,
                    accent = RoyalElectricBlue,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockBucketTile(
                    label = "Vehicle Full",
                    value = summary.vehicleFull,
                    accent = Color(0xFF0F766E),
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                StockBucketTile(
                    label = "Vehicle Empty",
                    value = summary.vehicleEmpty,
                    accent = Color(0xFF1D4ED8),
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockBucketTile(
                    label = "Cust. Delivered Full",
                    value = summary.customerDeliveredFull,
                    accent = Color(0xFF4338CA),
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                StockBucketTile(
                    label = "Cust. Empty Pending",
                    value = summary.customerEmptyPending,
                    accent = MetallicOrange,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockBucketTile(
                    label = "Staff Empty Pending",
                    value = summary.staffEmptyReceivePending,
                    accent = CategoryMetallicOrange,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                StockBucketTile(
                    label = "Supplier Ret. Empty",
                    value = summary.supplierReturnedEmpty,
                    accent = Color(0xFF64748B),
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StockBucketTile(
    label: String,
    value: Int,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianElevated else accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.45f else 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) PlatinumSilver else DeepNavyText.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else accent
            )
        }
    }
}

/**
 * Live Staff Empty Cylinder Pending Card (Sections 10, 11 & 12).
 * Shows exact status "SCANNED – EMPTY IN VEHICLE – STORE RECEIVE PENDING"
 * with Staff name, Vehicle name, QR code, Product, Brand, scan date/time.
 * Admin can confirm single or batch Store Receive; Staff see their own pending cylinders read-only.
 */
@Composable
fun StaffEmptyPendingLiveCard(
    pendingList: List<PendingEmptyReturnEntity>,
    isAdmin: Boolean,
    isReadOnly: Boolean = false,
    onConfirmStoreReceive: (String) -> Unit = {},
    onConfirmBatchStoreReceive: (List<String>) -> Unit = {},
    onOpenAll: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val timeFmt = remember { SimpleDateFormat("dd MMM • hh:mm a", Locale.US) }
    val activeItems = remember(pendingList) {
        pendingList.filter { it.status == "PENDING_STORE_RECEIVING" }
    }
    val byStaffAndVehicle = remember(activeItems) {
        activeItems.groupBy { "${it.staffName} (${it.vehicleName.ifBlank { "Vehicle" }})" }
    }

    LuxuryGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentGlow = MetallicOrange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("staff_empty_pending_live_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PendingActions,
                        contentDescription = "Staff Empty Pending",
                        tint = if (isDark) MetallicOrangeBright else MetallicOrange,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (isAdmin) "STAFF EMPTY CYLINDER PENDING (${activeItems.size})" else "MY VEHICLE EMPTY PENDING (${activeItems.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                        Text(
                            text = QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) MetallicOrangeBright else MetallicOrange
                        )
                    }
                }
                TextButton(
                    onClick = onOpenAll,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("staff_empty_pending_view_all")
                ) {
                    Text("View All", fontWeight = FontWeight.Bold)
                }
            }

            if (activeItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BrandGreenPrimary.copy(alpha = if (isDark) 0.16f else 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "All clear",
                            tint = BrandGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "All returning vehicle empty cylinders have been confirmed by Main Store.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                    }
                }
            } else {
                // Staff-wise & Vehicle-wise summary strip
                if (byStaffAndVehicle.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        byStaffAndVehicle.forEach { (label, items) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                                )
                                Text(
                                    text = "${items.size} Empty Pending",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) MetallicOrangeBright else MetallicOrange
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }

                // Show top 4 items directly on dashboard
                activeItems.take(4).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) ObsidianElevated else Color(0xFFFFF7ED),
                        border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.qrCodeId} • ${item.productName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ArcticWhite else DeepNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.staffName} • ${item.vehicleName.ifBlank { "Vehicle" }} • ${item.brandCompany} • ${timeFmt.format(Date(item.returnedAtMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDark) PlatinumSilver else DeepNavyText.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isAdmin && !isReadOnly) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onConfirmStoreReceive(item.qrCodeId) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("confirm_store_receive_${item.qrCodeId}")
                                ) {
                                    Text("Confirm", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (isAdmin && !isReadOnly && activeItems.size > 1) {
                    Button(
                        onClick = { onConfirmBatchStoreReceive(activeItems.map { it.qrCodeId }) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_all_store_receive_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Confirm Store Receive All",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Confirm Store Receive All (${activeItems.size})",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Admin Manual Stock Permission Control & Immutable Audit Log Card (Section 14).
 * DEFAULT STATE: LOCKED for all users. Admin can explicitly unlock/lock per user with reason.
 */
@Composable
fun ManualStockLockControlCard(
    users: List<UserAccountEntity>,
    permissions: List<ManualStockPermissionEntity>,
    auditLogs: List<ManualStockAuditLogEntity>,
    isReadOnly: Boolean,
    onGrantUnlock: (targetUserId: Long, reason: String, durationMinutes: Int?) -> Unit,
    onRevokeUnlock: (targetUserId: Long, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
    val permByUserId = remember(permissions) { permissions.associateBy { it.targetUserId } }
    val controllableUsers = remember(users) {
        users.filter { it.isActive && (it.role == UserRole.ADMIN || it.role == UserRole.STAFF) }
    }
    val unlockedCount = remember(controllableUsers, permByUserId) {
        val now = System.currentTimeMillis()
        controllableUsers.count { u ->
            val p = permByUserId[u.id]
            p != null && p.isUnlocked && (p.expiresAtMs == 0L || p.expiresAtMs > now)
        }
    }

    var expanded by remember { mutableStateOf(false) }
    var showAuditLogs by remember { mutableStateOf(false) }
    var unlockDialogUser by remember { mutableStateOf<UserAccountEntity?>(null) }
    var unlockReason by remember { mutableStateOf("") }

    LuxuryGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentGlow = if (unlockedCount > 0) MetallicOrange else RoyalElectricBlue,
        modifier = modifier
            .fillMaxWidth()
            .testTag("manual_stock_lock_control_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (unlockedCount > 0) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = "Manual Stock Lock Status",
                        tint = if (unlockedCount > 0) MetallicOrange else BrandGreenPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Manual Stock Entry Control",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                        Text(
                            text = if (unlockedCount == 0) {
                                "DEFAULT LOCKED • QR-Only Stock Enforcement Active"
                            } else {
                                "$unlockedCount account(s) temporarily UNLOCKED • Full Audit Logged"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (unlockedCount > 0) {
                                if (isDark) MetallicOrangeBright else MetallicOrange
                            } else {
                                BrandGreenPrimary
                            }
                        )
                    }
                }
                OutlinedButton(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("manual_stock_control_toggle")
                ) {
                    Text(if (expanded) "Hide" else "Manage", fontWeight = FontWeight.Bold)
                }
            }

            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                controllableUsers.forEach { user ->
                    val perm = permByUserId[user.id]
                    val isUnlocked = perm != null && perm.isUnlocked && (perm.expiresAtMs == 0L || perm.expiresAtMs > System.currentTimeMillis())
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${user.displayName} (${user.role.name})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ArcticWhite else DeepNavyText
                            )
                            Text(
                                text = if (isUnlocked) {
                                    "UNLOCKED by ${perm?.grantedByAdminName.orEmpty()} • ${perm?.grantReason.orEmpty()}"
                                } else {
                                    "LOCKED (QR Scan Required)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUnlocked) MetallicOrange else BrandGreenPrimary
                            )
                        }
                        if (!isReadOnly) {
                            if (isUnlocked) {
                                Button(
                                    onClick = { onRevokeUnlock(user.id, "Locked by Admin") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("lock_manual_user_${user.id}")
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = "Lock Manual Entry", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lock", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        unlockReason = ""
                                        unlockDialogUser = user
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("unlock_manual_user_${user.id}")
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = "Unlock Manual Entry", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Unlock", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showAuditLogs = !showAuditLogs },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("manual_stock_audit_toggle")
                ) {
                    Icon(Icons.Default.History, contentDescription = "Manual Stock Audit Logs", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showAuditLogs) "Hide Manual Audit Log (${auditLogs.size})" else "View Manual Audit Log (${auditLogs.size})",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (showAuditLogs) {
                    if (auditLogs.isEmpty()) {
                        Text(
                            text = "No manual stock adjustments or unlock events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        auditLogs.take(10).forEach { log ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDark) ObsidianElevated else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${log.eventKind} • ${log.operationType} • ${timeFmt.format(Date(log.timestampMs))}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                                    )
                                    Text(
                                        text = "Granted by: ${log.grantedByAdminName.ifBlank { "System" }} • Used by: ${log.usedByName} (${log.usedByRole})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) ArcticWhite else DeepNavyText
                                    )
                                    if (log.productName.isNotBlank() || log.oldQuantity != log.newQuantity) {
                                        Text(
                                            text = "${log.productName} • Qty: ${log.oldQuantity} → ${log.newQuantity} (Δ ${log.deltaQuantity})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono,
                                            color = if (isDark) MetallicOrangeBright else MetallicOrange
                                        )
                                    }
                                    if (log.reason.isNotBlank()) {
                                        Text(
                                            text = "Reason: ${log.reason}",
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
        }
    }

    val pendingUser = unlockDialogUser
    if (pendingUser != null) {
        AlertDialog(
            onDismissRequest = { unlockDialogUser = null },
            title = {
                Text(
                    text = "Unlock Manual Stock Entry",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Grant manual stock entry permission to ${pendingUser.displayName} (${pendingUser.role.name}). Every manual stock change will be permanently recorded in the audit log.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = unlockReason,
                        onValueChange = { unlockReason = it },
                        label = { Text("Mandatory Approval Reason") },
                        placeholder = { Text("e.g., Physical audit reconciliation") },
                        singleLine = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_unlock_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = unlockReason.trim()
                        if (trimmed.isNotBlank()) {
                            onGrantUnlock(pendingUser.id, trimmed, null)
                            unlockDialogUser = null
                        }
                    },
                    enabled = unlockReason.trim().isNotBlank(),
                    modifier = Modifier.testTag("confirm_manual_unlock_button")
                ) {
                    Text("Approve Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { unlockDialogUser = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Corporate QR-First Manual Stock Locked Banner shown whenever manual stock entry is locked by default.
 */
@Composable
fun ManualStockLockedBannerCard(
    onOpenSmartBatchQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianElevated else Color(0xFFEFF6FF),
        border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("manual_stock_locked_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Manual Stock Entry Locked",
                    tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Manual Stock Entry Locked (QR-First Mode)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ArcticWhite else DeepNavyText
                )
            }
            Text(
                text = "All cylinder inventory updates run automatically through Smart Batch QR & Smart Exchange. Admin can explicitly unlock manual entry when needed.",
                style = MaterialTheme.typography.bodySmall,
                color = if (isDark) PlatinumSilver else DeepNavyText.copy(alpha = 0.8f)
            )
            Button(
                onClick = onOpenSmartBatchQr,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("locked_banner_open_smart_batch_qr")
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "Open Smart Batch QR",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Open Smart Batch QR Scanner", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
