package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NotificationPreferences
import com.example.data.model.UserRole
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MidnightNavyBrand
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SkyBlueSecondary
import com.example.ui.theme.TextSecondaryDark
import java.util.Calendar

/**
 * Returns a clean, corporate greeting based on the current hour ("Good Morning", "Good Afternoon", "Good Evening").
 */
fun corporateTimeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 4..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        else -> "Good Evening"
    }
}

/**
 * High-priority C&A GAS Premium QR Scanner Hero Card.
 *
 * Displayed prominently on Admin, Staff, and Supervisor home screens immediately after login.
 * Features:
 * - Official Royal Blue (#2374D8) -> Midnight Navy (#12345B) corporate gradient
 * - Large white QR Scanner icon with subtle lightweight animated scan beam
 * - Bold "SCAN QR CODE" title & prominent Metallic Orange (#E97826) "SCAN NOW" CTA button
 * - Role-aware quick scanner mode chips reusing the existing QR engine
 */
@Composable
fun PremiumQrScannerHeroCard(
    role: UserRole,
    onScanNow: () -> Unit,
    onQuickActionChip: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "premium_qr_hero"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "qr_hero_scan_beam")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_scan_line"
    )

    val subtitle = when (role) {
        UserRole.ADMIN -> "Product QR • Cylinder QR • Barcode • Stock In/Out • Verification • History"
        UserRole.STAFF -> "Receive Full • Customer Sale • Cylinder Exchange • Empty Return"
        UserRole.SUPERVISOR -> "Authorized Stock Operations • Vehicle Verification • Scan History"
        else -> "Verify cylinder & product QR records"
    }

    val quickChips = when (role) {
        UserRole.ADMIN -> listOf(
            "Product QR",
            "Cylinder QR",
            "Barcode",
            "Stock In",
            "Stock Out",
            "Stock Verification",
            "Scan History"
        )
        UserRole.STAFF -> listOf(
            "Receive Full",
            "Customer Sale",
            "Cylinder Exchange",
            "Empty Return"
        )
        UserRole.SUPERVISOR -> listOf(
            "Stock Verification",
            "Cylinder QR",
            "Scan History"
        )
        else -> emptyList()
    }

    Surface(
        onClick = onScanNow,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 6.dp,
        border = BorderStroke(1.2.dp, SkyBlueSecondary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(MidnightNavyBrand, RoyalBluePrimary, SkyBlueSecondary)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Large QR viewfinder icon with lightweight laser sweep
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PureWhite.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "Scan QR Code",
                        tint = PureWhite,
                        modifier = Modifier.size(38.dp)
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = size.height * beamProgress
                        drawLine(
                            color = MetallicOrange.copy(alpha = 0.92f),
                            start = Offset(size.width * 0.16f, y),
                            end = Offset(size.width * 0.84f, y),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PureWhite.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "C&A GAS • INSTANT SCANNER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "SCAN QR CODE",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = PureWhite,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.testTag("${testTagPrefix}_title")
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Large high-visibility Metallic Orange SCAN NOW CTA
            Button(
                onClick = onScanNow,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MetallicOrange,
                    contentColor = PureWhite
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_scan_now_button")
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "SCAN NOW",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
            }

            if (quickChips.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickChips.forEach { label ->
                        Surface(
                            onClick = { onQuickActionChip?.invoke(label) ?: onScanNow() },
                            shape = RoundedCornerShape(999.dp),
                            color = PureWhite.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.30f)),
                            modifier = Modifier.testTag(
                                "${testTagPrefix}_chip_${label.lowercase().replace(" ", "_")}"
                            )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean Notification Preferences & Optional Android Quick Notification Actions card.
 * Keeps important alerts (Low Stock, Security, Pending Cloud Sync, Stock Mismatch, Operational)
 * and lets users control sound and the optional persistent "C&A GAS Operations" notification bar.
 */
@Composable
fun NotificationPreferencesPanel(
    preferences: NotificationPreferences,
    onPreferencesChange: (NotificationPreferences) -> Unit,
    onRequestNotificationPermission: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val titleColor = if (isDark) ArcticWhite else DeepNavyText
    val subColor = if (isDark) TextSecondaryDark else DarkSlateSecondary

    Premium3DBlueCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_preferences_panel"),
        accentColor = RoyalBluePrimary,
        showTopAccentStripe = true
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
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(RoyalBluePrimary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = RoyalBluePrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notification Preferences & Quick Actions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor
                    )
                    Text(
                        text = "Keep critical alerts • Prevent duplicate & noisy notifications",
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor
                    )
                }
            }

            NotificationToggleRow(
                title = "Low Stock Alerts",
                subtitle = "Notify only when cylinder balances fall below threshold",
                checked = preferences.lowStockAlertsEnabled,
                onCheckedChange = { onPreferencesChange(preferences.copy(lowStockAlertsEnabled = it)) },
                testTag = "notif_pref_low_stock"
            )
            NotificationToggleRow(
                title = "Security & Role Audit Alerts",
                subtitle = "PIN lockouts, unauthorized attempts & security notices",
                checked = preferences.securityAlertsEnabled,
                onCheckedChange = { onPreferencesChange(preferences.copy(securityAlertsEnabled = it)) },
                testTag = "notif_pref_security"
            )
            NotificationToggleRow(
                title = "Pending Cloud Sync Alerts",
                subtitle = "Notify only when offline entries need cloud sync",
                checked = preferences.pendingSyncAlertsEnabled,
                onCheckedChange = { onPreferencesChange(preferences.copy(pendingSyncAlertsEnabled = it)) },
                testTag = "notif_pref_pending_sync"
            )
            NotificationToggleRow(
                title = "Stock Mismatch Alerts",
                subtitle = "Highlight Full/Empty discrepancy or variance issues",
                checked = preferences.stockMismatchAlertsEnabled,
                onCheckedChange = { onPreferencesChange(preferences.copy(stockMismatchAlertsEnabled = it)) },
                testTag = "notif_pref_stock_mismatch"
            )
            NotificationToggleRow(
                title = "Mute Routine Sound Alerts",
                subtitle = "Keep notifications silent without disruptive chimes",
                checked = preferences.muteAlertSounds,
                onCheckedChange = { onPreferencesChange(preferences.copy(muteAlertSounds = it)) },
                testTag = "notif_pref_mute_sound"
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) MidnightNavyBrand.copy(alpha = 0.55f) else Color(0xFFF1F4F8),
                border = BorderStroke(1.dp, if (isDark) SkyBlueSecondary.copy(alpha = 0.35f) else IceBlueBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                NotificationToggleRow(
                    title = "C&A GAS Quick Notification Actions",
                    subtitle = "Optional silent notification bar (Store Stock, Vehicle Ops, Duty, Reports) • Hidden on lock screen",
                    checked = preferences.quickActionsNotificationEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) onRequestNotificationPermission?.invoke()
                        onPreferencesChange(preferences.copy(quickActionsNotificationEnabled = enabled))
                    },
                    testTag = "notif_pref_quick_actions",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = RoyalBluePrimary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
