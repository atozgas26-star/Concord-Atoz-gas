package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SadEmptyReminderLogEntity
import com.example.data.repository.BrandSeparatedEmptyPendingSummary
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.StrKey
import com.example.i18n.tr
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue

/**
 * Module 2: One-Click Open / Close Panel Controller.
 * - First tap opens a panel.
 * - Second tap on the same icon closes it.
 * - Opening a new panel automatically closes any previous panel (no duplicate panels).
 * - Supports Android Back button closing cleanly without navigation conflicts.
 */
@Stable
class OneTapPanelController(initialPanel: String? = null) {
    var activePanelKey by mutableStateOf(initialPanel)
        private set

    fun isOpen(panelKey: String): Boolean = activePanelKey == panelKey

    fun toggle(panelKey: String) {
        activePanelKey = if (activePanelKey == panelKey) null else panelKey
    }

    fun open(panelKey: String) {
        activePanelKey = panelKey
    }

    fun close() {
        activePanelKey = null
    }
}

@Composable
fun rememberOneTapPanelController(initialPanel: String? = null): OneTapPanelController {
    val controller = remember { OneTapPanelController(initialPanel) }
    BackHandler(enabled = controller.activePanelKey != null) {
        controller.close()
    }
    return controller
}

/**
 * Compact 6-language pill button (EN, ML, AR, TA, PS, HI) for Login screen, Settings, and Dashboards.
 */
@Composable
fun LanguageSelectorPill(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "app_language_selector_pill"
) {
    var showPicker by remember { mutableStateOf(false) }
    val isDark = LocalIsDarkTheme.current

    Surface(
        onClick = { showPicker = !showPicker },
        shape = RoundedCornerShape(999.dp),
        color = if (isDark) Color(0xFF132544) else Color(0xFFEFF6FF),
        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = tr(StrKey.SELECT_LANGUAGE),
                tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "${currentLanguage.shortBadge} • ${currentLanguage.nativeLabel}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) PureWhite else DeepNavyText
            )
        }
    }

    if (showPicker) {
        LanguagePickerDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { lang ->
                showPicker = false
                onSelectLanguage(lang)
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(StrKey.SELECT_LANGUAGE),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = tr(StrKey.CLOSE_LABEL))
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == currentLanguage
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) RoyalElectricBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) RoyalElectricBlue else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable { onSelectLanguage(lang) }
                            .testTag("language_option_${lang.code}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = lang.nativeLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (lang.isRtl) "${lang.englishName} • RTL" else "${lang.englishName} • LTR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = RoyalElectricBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr(StrKey.CLOSE_LABEL), fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Module 7: Sad Empty Cylinder Reminder Card (😔 🥺 💔).
 * Shows live customer-wise pending count with strict Arab Gas vs Emirates Gas separation
 * and one-tap opening of the pending empty record.
 */
@Composable
fun SadEmptyCylinderReminderCard(
    pendingSummaries: List<BrandSeparatedEmptyPendingSummary>,
    activeReminders: List<SadEmptyReminderLogEntity>,
    onOpenPendingRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalPending = remember(pendingSummaries) { pendingSummaries.sumOf { it.emptyPending } }
    if (totalPending <= 0 && activeReminders.isEmpty()) return

    val lang = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current
    var expanded by remember { mutableStateOf(false) }

    val arabPending = remember(pendingSummaries) {
        pendingSummaries.filter { it.brandTag.equals("Arab Gas", ignoreCase = true) }.sumOf { it.emptyPending }
    }
    val emiratesPending = remember(pendingSummaries) {
        pendingSummaries.filter { it.brandTag.equals("Emirates Gas", ignoreCase = true) }.sumOf { it.emptyPending }
    }
    val headline = when {
        totalPending >= 5 -> tr(StrKey.SAD_REMINDER_TITLE_3)
        totalPending >= 2 -> tr(StrKey.SAD_REMINDER_TITLE_1)
        else -> tr(StrKey.SAD_REMINDER_TITLE_2)
    }
    val subCopy = when {
        totalPending >= 5 -> tr(StrKey.SAD_REMINDER_BODY_3)
        totalPending >= 2 -> tr(StrKey.SAD_REMINDER_BODY_1)
        else -> tr(StrKey.SAD_REMINDER_BODY_2)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xFF2B1810) else Color(0xFFFFF7ED),
        border = BorderStroke(1.4.dp, MetallicOrange.copy(alpha = 0.65f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sad_empty_reminder_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .testTag("sad_empty_reminder_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFFFED7AA) else Color(0xFF9A3412)
                    )
                    Text(
                        text = subCopy,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF7C2D12)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ErrorDarkRed.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$totalPending 😔",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ErrorDarkRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Brand-separated quick pills (Arab Gas & Emirates Gas NEVER combined)
            if (arabPending > 0 || emiratesPending > 0) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (arabPending > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = RoyalElectricBlue.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${tr(StrKey.BRAND_ARAB_GAS)}: $arabPending",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalElectricBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (emiratesPending > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BrandGreenPrimary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${tr(StrKey.BRAND_EMIRATES_GAS)}: $emiratesPending",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BrandGreenPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pendingSummaries.take(5).forEach { row ->
                        Surface(
                            onClick = onOpenPendingRecord,
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) Color(0xFF1F2937) else PureWhite,
                            border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${row.customerName} • ${row.brandTag}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Full ${row.fullDelivered} • Returned ${row.emptyReturned} • Pending ${row.emptyPending}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = tr(StrKey.SAD_REMINDER_OPEN_PENDING),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RoyalElectricBlue,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
