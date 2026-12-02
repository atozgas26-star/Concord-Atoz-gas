package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.TextSecondaryDark

/**
 * Reusable single-open accordion state for keeping dashboards and multi-section screens compact.
 * First tap opens a section; second tap closes it; tapping another section automatically closes
 * the previous large section to preserve vertical clarity and scroll position.
 */
@Stable
class SingleAccordionState(initialOpenKey: String? = null) {
    var expandedKey by mutableStateOf(initialOpenKey)
        private set

    fun isExpanded(key: String): Boolean = expandedKey == key

    fun toggle(key: String, lockOpen: Boolean = false) {
        if (expandedKey == key) {
            if (!lockOpen) expandedKey = null
        } else {
            expandedKey = key
        }
    }

    fun open(key: String) {
        expandedKey = key
    }

    fun closeAll() {
        expandedKey = null
    }
}

@Composable
fun rememberSingleAccordionState(initialOpenKey: String? = null): SingleAccordionState {
    var savedKey by rememberSaveable { mutableStateOf(initialOpenKey) }
    val state = remember { SingleAccordionState(savedKey) }
    // Sync state changes back into saveable key
    savedKey = state.expandedKey
    return state
}

/**
 * Global C&A GAS Enterprise One-Tap Expand/Collapse Section.
 * - First tap opens, second tap closes.
 * - Lightweight animation (<220ms) with rotating arrow icon and clear open/closed indicator.
 * - Respects [lockOpenWhileEditing] so active transactions are never accidentally collapsed.
 * - Accessible >= 56dp header touch target.
 */
@Composable
fun EnterpriseExpandableSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    headerTestTag: String? = null,
    contentTestTag: String? = null,
    accentColor: Color = RoyalElectricBlue,
    badgeText: String? = null,
    badgeColor: Color = accentColor,
    lockOpenWhileEditing: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val effectiveExpanded = expanded || lockOpenWhileEditing
    val arrowRotation by animateFloatAsState(
        targetValue = if (effectiveExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "expand_arrow_rotation"
    )

    val containerBg = if (isDark) ObsidianSurface else PureWhite
    val borderColor = if (effectiveExpanded) {
        accentColor.copy(alpha = if (isDark) 0.72f else 0.50f)
    } else {
        if (isDark) ObsidianBorder else ChromeBorderLight
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerBg,
        border = BorderStroke(if (effectiveExpanded) 1.4.dp else 1.dp, borderColor),
        shadowElevation = if (isDark) 2.dp else if (effectiveExpanded) 4.dp else 2.dp,
        tonalElevation = if (effectiveExpanded) 1.dp else 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top thin brand highlight strip when expanded
            if (effectiveExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accentColor, accentColor.copy(alpha = 0.35f))
                            )
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .then(if (headerTestTag != null) Modifier.testTag(headerTestTag) else Modifier)
                    .clickable(
                        enabled = !lockOpenWhileEditing,
                        role = Role.Button,
                        onClickLabel = if (effectiveExpanded) "Collapse $title" else "Expand $title",
                        onClick = onToggle
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = if (isDark) 0.22f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isDark) accentColor.copy(alpha = 0.95f) else accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeColor.copy(alpha = if (isDark) 0.26f else 0.13f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMono,
                            color = if (isDark) ArcticWhite else badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (effectiveExpanded) {
                        accentColor.copy(alpha = if (isDark) 0.28f else 0.14f)
                    } else {
                        if (isDark) ObsidianElevated else Color(0xFFF1F5F9)
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (lockOpenWhileEditing) Icons.Default.Lock else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (effectiveExpanded) "Expanded" else "Collapsed",
                            tint = if (effectiveExpanded) {
                                if (isDark) ElectricBlueGlow else accentColor
                            } else {
                                if (isDark) TextSecondaryDark else DarkSlateSecondary
                            },
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(if (lockOpenWhileEditing) 0f else arrowRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = effectiveExpanded,
                enter = expandVertically(animationSpec = tween(210)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(150))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (contentTestTag != null) Modifier.testTag(contentTestTag) else Modifier)
                ) {
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = if (isDark) ObsidianBorder else ChromeBorderLight.copy(alpha = 0.7f)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )
                }
            }
        }
    }
}

/**
 * Compact Executive Overview Metric Card for the 6-card above-the-fold summary grid.
 */
@Composable
fun ExecutiveOverviewKpiTile(
    title: String,
    primaryValue: String,
    secondaryValue: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = modifier
            .heightIn(min = 84.dp)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            ),
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (isDark) 0.40f else 0.25f)),
        shadowElevation = if (isDark) 2.dp else 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(accentColor.copy(alpha = if (isDark) 0.25f else 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isDark) accentColor.copy(alpha = 0.95f) else accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMono,
                color = if (isDark) ArcticWhite else DeepNavyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) accentColor.copy(alpha = 0.95f) else accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact 4-column quick navigation tile for the 2-row Enterprise Quick Navigation grid.
 */
@Composable
fun EnterpriseCompactNavTile(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (isDark) 0.42f else 0.24f)),
        shadowElevation = if (isDark) 1.dp else 2.dp,
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = if (isDark) 0.24f else 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (isDark) accentColor.copy(alpha = 0.95f) else accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) ArcticWhite else DeepNavyText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}
