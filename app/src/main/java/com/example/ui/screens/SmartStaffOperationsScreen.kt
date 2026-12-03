package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PendingStoreTransferEntity
import com.example.data.local.SadEmptyReminderConfigEntity
import com.example.data.local.SadEmptyReminderLogEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.model.UserRole
import com.example.data.repository.AttendanceStep
import com.example.data.repository.BrandSeparatedEmptyPendingSummary
import com.example.data.repository.StaffBonusLeaderboardEntry
import com.example.i18n.StrKey
import com.example.i18n.tr
import com.example.ui.components.EnterpriseExpandableSection
import com.example.ui.components.SadEmptyCylinderReminderCard
import com.example.ui.components.rememberSingleAccordionState
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Module 3, 6, 7 & 8: Unified Smart Staff Operations Screen.
 * Combines:
 *  - A. Daily Duty Attendance (4 sequential steps with auto-highlighted next action & anti-duplicate protection)
 *  - B. Store Transfer Approval (Product, Category, Full/Empty, Qty, Source->Dest, Status badges, Admin Approve/Reject)
 *  - C. Sad Empty Cylinder Reminders (😔 🥺 💔) with Arab Gas / Emirates Gas separation & Admin controls
 *  - D. Staff Bonus Coin Leaderboard & verified-return policy
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartStaffOperationsScreen(
    viewerRole: UserRole,
    currentUserId: Long,
    selectedDate: String,
    myTodayAttendance: StaffAttendanceEntity?,
    nextValidAttendanceStep: AttendanceStep?,
    allAttendanceRows: List<StaffAttendanceEntity>,
    storeTransfers: List<PendingStoreTransferEntity>,
    brandEmptyPending: List<BrandSeparatedEmptyPendingSummary>,
    sadReminders: List<SadEmptyReminderLogEntity>,
    sadReminderConfig: SadEmptyReminderConfigEntity,
    leaderboard: List<StaffBonusLeaderboardEntry>,
    onExecuteAttendanceStep: (AttendanceStep) -> Unit,
    onApproveTransfer: (PendingStoreTransferEntity) -> Unit,
    onRejectTransfer: (PendingStoreTransferEntity) -> Unit,
    onUpdateSadReminderConfig: (SadEmptyReminderConfigEntity) -> Unit,
    onOpenSmartExchange: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val isAdmin = viewerRole == UserRole.ADMIN
    val isReadOnly = viewerRole.isReadOnlyRole
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Attendance, 1=Transfers, 2=Reminders & Coins
    val accordion = rememberSingleAccordionState()
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = tr(StrKey.DASH_STAFF_OPS),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isReadOnly) "${tr(StrKey.OWNER_READ_ONLY_BADGE)} • $selectedDate" else "$selectedDate • ${viewerRole.displayLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("staff_ops_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(StrKey.BACK_LABEL))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text(tr(StrKey.ATTENDANCE_TITLE), fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("staff_ops_tab_attendance")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("${tr(StrKey.TRANSFER_TITLE)} (${storeTransfers.count { it.status == "PENDING" }})", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("staff_ops_tab_transfers")
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("😔 & Coins", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("staff_ops_tab_reminders")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("staff_ops_lazy_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    // A. DAILY DUTY ATTENDANCE (4 SEQUENTIAL STEPS)
                    0 -> {
                        if (!isReadOnly) {
                            item(key = "attendance_next_step_card") {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.3.dp, RoyalElectricBlue.copy(alpha = 0.4f)),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.AccessTime, contentDescription = null, tint = RoyalElectricBlue)
                                            Column {
                                                Text(
                                                    text = tr(StrKey.ATTENDANCE_NEXT_ACTION),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    text = nextValidAttendanceStep?.let { tr(it.strKey) }
                                                        ?: tr(StrKey.ATTENDANCE_COMPLETED_TODAY),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (nextValidAttendanceStep != null) BrandGreenPrimary else RoyalElectricBlue,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        AttendanceStep.entries.forEach { step ->
                                            val recordedMs = when (step) {
                                                AttendanceStep.MORNING_PUNCH_IN -> myTodayAttendance?.dutyStartMs ?: 0L
                                                AttendanceStep.LUNCH_BREAK_PUNCH_OUT -> myTodayAttendance?.lunchOutMs ?: 0L
                                                AttendanceStep.AFTER_LUNCH_PUNCH_IN -> myTodayAttendance?.lunchInMs ?: 0L
                                                AttendanceStep.FINAL_DUTY_CLOSE_OUT -> myTodayAttendance?.dutyCloseMs ?: 0L
                                            }
                                            val isDone = recordedMs > 0L
                                            val isNext = nextValidAttendanceStep == step
                                            Button(
                                                onClick = { onExecuteAttendanceStep(step) },
                                                enabled = isNext,
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isNext) BrandGreenPrimary else RoyalElectricBlue,
                                                    disabledContainerColor = if (isDone) BrandGreenPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 52.dp)
                                                    .testTag("attendance_step_btn_${step.stepNumber}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${step.stepNumber}. ${tr(step.strKey)}",
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isNext) Color.White else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (isDone) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(
                                                                Icons.Default.CheckCircle,
                                                                contentDescription = null,
                                                                tint = BrandGreenPrimary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(
                                                                text = timeFormatter.format(Date(recordedMs)),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = BrandGreenPrimary
                                                            )
                                                        }
                                                    } else if (isNext) {
                                                        Text("TAP NOW", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val visibleAttendance = if (viewerRole == UserRole.STAFF) {
                            allAttendanceRows.filter { it.staffId == currentUserId }
                        } else {
                            allAttendanceRows
                        }
                        item(key = "attendance_history_header") {
                            Text(
                                text = "${tr(StrKey.ATTENDANCE_HISTORY)} (${visibleAttendance.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        items(visibleAttendance, key = { "att_${it.id}_${it.businessDate}" }) { row ->
                            EnterpriseExpandableSection(
                                title = "${row.staffName} • ${row.businessDate}",
                                subtitle = "${row.statusLabel()} • Net ${row.netWorkMinutes()} min",
                                icon = Icons.Default.AccessTime,
                                accentColor = if (row.dutyCloseMs > 0L) BrandGreenPrimary else RoyalElectricBlue,
                                expanded = accordion.isExpanded("att_${row.id}"),
                                onToggle = { accordion.toggle("att_${row.id}") },
                                headerTestTag = "attendance_history_row_${row.id}"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("1. Morning In: ${formatOptTime(row.dutyStartMs, timeFormatter)}", style = MaterialTheme.typography.bodySmall)
                                    Text("2. Lunch Out: ${formatOptTime(row.lunchOutMs, timeFormatter)}", style = MaterialTheme.typography.bodySmall)
                                    Text("3. After Lunch In: ${formatOptTime(row.lunchInMs, timeFormatter)}", style = MaterialTheme.typography.bodySmall)
                                    Text("4. Duty Close Out: ${formatOptTime(row.dutyCloseMs, timeFormatter)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    // B. STORE TRANSFER APPROVAL
                    1 -> {
                        val visibleTransfers = if (viewerRole == UserRole.STAFF) {
                            storeTransfers.filter { it.staffId == currentUserId }
                        } else {
                            storeTransfers
                        }
                        if (visibleTransfers.isEmpty()) {
                            item {
                                Text(
                                    text = "No store transfer requests recorded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(visibleTransfers, key = { "tr_${it.id}" }) { trItem ->
                                val isFull = trItem.direction.contains("FULL", ignoreCase = true)
                                val isFromStore = trItem.direction.contains("STORE_TO_VEHICLE", ignoreCase = true) ||
                                    trItem.direction.contains("RECEIVE", ignoreCase = true)
                                val sourceLoc = if (isFromStore) "Main Store" else trItem.vehicleName
                                val destLoc = if (isFromStore) trItem.vehicleName else "Main Store"
                                val statusColor = when (trItem.status.uppercase()) {
                                    "APPROVED", "COMPLETED" -> BrandGreenPrimary
                                    "REJECTED" -> ErrorDarkRed
                                    else -> MetallicOrange
                                }
                                val statusLabel = when (trItem.status.uppercase()) {
                                    "APPROVED" -> tr(StrKey.TRANSFER_STATUS_APPROVED)
                                    "REJECTED" -> tr(StrKey.TRANSFER_STATUS_REJECTED)
                                    "COMPLETED" -> tr(StrKey.TRANSFER_STATUS_COMPLETED)
                                    else -> tr(StrKey.TRANSFER_STATUS_PENDING)
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("store_transfer_card_${trItem.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = statusColor)
                                                Text(
                                                    text = "${trItem.productName} × ${trItem.quantity}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = statusColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = statusLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Category: ${trItem.productCategory} • Status: ${if (isFull) "FULL" else "EMPTY"}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Text(
                                            text = "Route: $sourceLoc → $destLoc",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Staff: ${trItem.staffName} • ${trItem.businessDate} ${timeFormatter.format(Date(trItem.requestedAtMs))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isAdmin && trItem.status.equals("PENDING", ignoreCase = true)) {
                                            Spacer(Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { onApproveTransfer(trItem) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("approve_transfer_btn_${trItem.id}")
                                                ) {
                                                    Text(tr(StrKey.TRANSFER_APPROVE), fontWeight = FontWeight.ExtraBold)
                                                }
                                                OutlinedButton(
                                                    onClick = { onRejectTransfer(trItem) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("reject_transfer_btn_${trItem.id}")
                                                ) {
                                                    Text(tr(StrKey.TRANSFER_REJECT), color = ErrorDarkRed, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // C & D. SAD EMPTY CYLINDER REMINDERS & BONUS COIN LEADERBOARD
                    else -> {
                        item(key = "sad_reminders_live_card") {
                            SadEmptyCylinderReminderCard(
                                pendingSummaries = brandEmptyPending,
                                activeReminders = sadReminders,
                                onOpenPendingRecord = onOpenSmartExchange
                            )
                        }
                        if (isAdmin) {
                            item(key = "admin_sad_reminder_controls") {
                                EnterpriseExpandableSection(
                                    title = "Sad Empty Reminder Controls (Admin)",
                                    subtitle = if (sadReminderConfig.enabled) "Active • Every ${sadReminderConfig.frequencyHours}h" else "Paused",
                                    icon = Icons.Default.NotificationsActive,
                                    accentColor = MetallicOrange,
                                    expanded = accordion.isExpanded("sad_cfg"),
                                    onToggle = { accordion.toggle("sad_cfg") },
                                    headerTestTag = "sad_reminder_admin_config_header"
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Enable Daily Sad Reminders", fontWeight = FontWeight.Bold)
                                            Switch(
                                                checked = sadReminderConfig.enabled,
                                                onCheckedChange = { onUpdateSadReminderConfig(sadReminderConfig.copy(enabled = it)) },
                                                modifier = Modifier.testTag("sad_reminder_master_switch")
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(12, 24, 48).forEach { hrs ->
                                                FilterChip(
                                                    selected = sadReminderConfig.frequencyHours == hrs,
                                                    onClick = { onUpdateSadReminderConfig(sadReminderConfig.copy(frequencyHours = hrs)) },
                                                    label = { Text("${hrs}h") }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "bonus_leaderboard_card") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.2.dp, BrandGreenPrimary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_bonus_leaderboard_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MetallicOrange)
                                        Text(
                                            text = tr(StrKey.COINS_LEADERBOARD_TITLE),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Text(
                                        text = tr(StrKey.COINS_REWARD_POLICY_NOTE),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    leaderboard.forEach { entry ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "#${entry.rank} ${entry.staffName} (${entry.vehicleName})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.2f", entry.totalCoins)} Coins • ${entry.verifiedEmptyCount} ret",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BrandGreenPrimary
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
}

private fun formatOptTime(ms: Long, fmt: SimpleDateFormat): String {
    return if (ms > 0L) fmt.format(Date(ms)) else "Pending"
}
