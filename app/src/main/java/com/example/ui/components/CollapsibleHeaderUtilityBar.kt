package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RoleUtilityToolbarPolicy
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole
import com.example.data.model.UtilityToolbarAction
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.MetallicOrangeBright

/**
 * Compact top-right toggle button for the four-role collapsible utility action bar.
 *
 * Default state: renders only this single compact pill in the top-right header slot, keeping
 * the C&A GAS dashboard title and role subtitle 100% visible with zero overlap or clipping.
 * First click expands the role-authorized utility tray; second click collapses it.
 */
@Composable
fun CollapsibleUtilityToggleButton(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    unreadBadgeCount: Int = 0,
    hasUpdateAvailable: Boolean = false,
    modifier: Modifier = Modifier
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "utility_chevron_rotation"
    )
    val totalAlertCount = unreadBadgeCount.coerceAtLeast(0)
    val showIndicatorDot = !expanded && (totalAlertCount > 0 || hasUpdateAvailable)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onToggle,
            shape = RoundedCornerShape(12.dp),
            color = if (expanded) accentColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
            border = BorderStroke(
                width = 1.dp,
                color = if (expanded) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.30f)
            ),
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                .testTag("collapsible_utility_toggle_button")
                .semantics {
                    contentDescription = if (expanded) {
                        "Collapse Utility Actions"
                    } else {
                        "Expand Utility Actions"
                    }
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = ArcticWhite,
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = ArcticWhite,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        if (showIndicatorDot) {
            Surface(
                shape = CircleShape,
                color = if (totalAlertCount > 0) BrandRedSecondary else BrandGreenPrimary,
                border = BorderStroke(1.dp, ArcticWhite),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (totalAlertCount > 0) {
                            if (totalAlertCount > 9) "9+" else totalAlertCount.toString()
                        } else {
                            "!"
                        },
                        color = ArcticWhite,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 10.sp
                    )
                }
            }
        }
    }
}

/**
 * Smoothly animated collapsible utility bar rendered directly inside [BrandHeaderBanner]
 * beneath the title row when expanded. Strictly enforces [RoleUtilityToolbarPolicy] so
 * unauthorized actions are never exposed for Admin, Supervisor, Staff, or Owner.
 */
@Composable
fun CollapsibleUtilityActionTray(
    expanded: Boolean,
    onCollapse: () -> Unit,
    role: UserRole,
    supervisorPermissions: Set<SupervisorPermission> = emptySet(),
    tagPrefix: String,
    accentColor: Color,
    darkModeEnabled: Boolean,
    unreadNotificationCount: Int = 0,
    unreadChatCount: Int = 0,
    hasUpdateAvailable: Boolean = false,
    isCheckingUpdate: Boolean = false,
    onSearch: () -> Unit,
    onNotifications: () -> Unit,
    onTeamChat: () -> Unit,
    onAppUpdate: () -> Unit,
    onToggleTheme: () -> Unit,
    onLogout: () -> Unit,
    onAuditSupervisorAction: (actionType: String, target: String, details: String, authorized: Boolean) -> Unit = { _, _, _, _ -> }
) {
    BackHandler(enabled = expanded) {
        onCollapse()
    }

    val authorizedActions = remember(role, supervisorPermissions) {
        RoleUtilityToolbarPolicy.allowedActionsFor(
            role = role,
            supervisorPermissions = supervisorPermissions
        )
    }

    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = spring(
                dampingRatio = 0.86f,
                stiffness = 420f
            )
        ) + fadeIn(animationSpec = tween(durationMillis = 170)),
        exit = shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = spring(
                dampingRatio = 0.92f,
                stiffness = 460f
            )
        ) + fadeOut(animationSpec = tween(durationMillis = 130))
    ) {
        val roleScopeBadge = when (role) {
            UserRole.ADMIN -> "ADMIN"
            UserRole.SUPERVISOR -> "SUPERVISOR"
            UserRole.STAFF -> "STAFF"
            UserRole.OWNER_VIEW -> "OWNER • VIEW ONLY"
            UserRole.GUEST -> "GUEST"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("collapsible_utility_action_tray")
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "QUICK UTILITIES",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = ArcticWhite.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentColor.copy(alpha = 0.24f),
                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "$roleScopeBadge • ${authorizedActions.size} ACTIONS",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcticWhite,
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                    .testTag("collapsible_utility_role_badge")
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val singleRowMinWidth = (authorizedActions.size * 52).dp
                        val rows = remember(authorizedActions, maxWidth) {
                            if (maxWidth >= singleRowMinWidth || authorizedActions.size <= 3) {
                                listOf(authorizedActions)
                            } else {
                                authorizedActions.chunked(3)
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rows.forEach { rowActions ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowActions.forEach { action ->
                                        val isLogout = action == UtilityToolbarAction.LOGOUT
                                        val itemTag = when (action) {
                                            UtilityToolbarAction.SEARCH -> "${tagPrefix}_quick_item_search_button"
                                            UtilityToolbarAction.NOTIFICATIONS -> "${tagPrefix}_bell_notifications_button"
                                            UtilityToolbarAction.TEAM_CHAT -> "${tagPrefix}_team_chat_button"
                                            UtilityToolbarAction.APP_UPDATE -> "${tagPrefix}_app_update_button"
                                            UtilityToolbarAction.THEME_TOGGLE -> "${tagPrefix}_dark_mode_toggle"
                                            UtilityToolbarAction.LOGOUT -> "${tagPrefix}_logout_button"
                                        }
                                        val itemIcon: ImageVector = when (action) {
                                            UtilityToolbarAction.SEARCH -> Icons.Default.Search
                                            UtilityToolbarAction.NOTIFICATIONS -> Icons.Default.Notifications
                                            UtilityToolbarAction.TEAM_CHAT -> Icons.AutoMirrored.Filled.Chat
                                            UtilityToolbarAction.APP_UPDATE -> Icons.Default.SystemUpdate
                                            UtilityToolbarAction.THEME_TOGGLE -> if (darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode
                                            UtilityToolbarAction.LOGOUT -> Icons.AutoMirrored.Filled.Logout
                                        }
                                        val itemLabel = when (action) {
                                            UtilityToolbarAction.SEARCH -> "Search"
                                            UtilityToolbarAction.NOTIFICATIONS -> "Alerts"
                                            UtilityToolbarAction.TEAM_CHAT -> "Chat"
                                            UtilityToolbarAction.APP_UPDATE -> "Update"
                                            UtilityToolbarAction.THEME_TOGGLE -> if (darkModeEnabled) "Light" else "Dark"
                                            UtilityToolbarAction.LOGOUT -> "Logout"
                                        }
                                        val itemContentDescription = when (action) {
                                            UtilityToolbarAction.SEARCH -> "Quick Item Search"
                                            UtilityToolbarAction.NOTIFICATIONS -> "Notifications"
                                            UtilityToolbarAction.TEAM_CHAT -> "Team Chat"
                                            UtilityToolbarAction.APP_UPDATE -> "App Update"
                                            UtilityToolbarAction.THEME_TOGGLE -> if (darkModeEnabled) "Switch to Light Mode" else "Switch to Warehouse Dark Mode"
                                            UtilityToolbarAction.LOGOUT -> "Logout"
                                        }
                                        val badgeCount = when (action) {
                                            UtilityToolbarAction.NOTIFICATIONS -> unreadNotificationCount
                                            UtilityToolbarAction.TEAM_CHAT -> unreadChatCount
                                            else -> 0
                                        }
                                        val showDot = action == UtilityToolbarAction.APP_UPDATE && hasUpdateAvailable
                                        val showSpinner = action == UtilityToolbarAction.APP_UPDATE && isCheckingUpdate

                                        UtilityActionTile(
                                            icon = itemIcon,
                                            label = itemLabel,
                                            contentDescription = itemContentDescription,
                                            accentTint = if (isLogout) MetallicOrangeBright else ArcticWhite,
                                            containerTint = if (isLogout) {
                                                MetallicOrangeBright.copy(alpha = 0.20f)
                                            } else {
                                                Color.White.copy(alpha = 0.11f)
                                            },
                                            borderTint = if (isLogout) {
                                                MetallicOrangeBright.copy(alpha = 0.55f)
                                            } else {
                                                Color.White.copy(alpha = 0.22f)
                                            },
                                            badgeCount = badgeCount,
                                            showGreenDot = showDot,
                                            showSpinner = showSpinner,
                                            testTag = itemTag,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (!RoleUtilityToolbarPolicy.isActionAuthorized(role, action, supervisorPermissions)) {
                                                    if (role == UserRole.SUPERVISOR) {
                                                        onAuditSupervisorAction(
                                                            "SUPERVISOR_UNAUTHORIZED_TOOLBAR",
                                                            action.name,
                                                            "Blocked unauthorized toolbar action ${action.label}",
                                                            false
                                                        )
                                                    }
                                                    return@UtilityActionTile
                                                }
                                                if (role == UserRole.SUPERVISOR) {
                                                    onAuditSupervisorAction(
                                                        "SUPERVISOR_TOOLBAR_${action.name}",
                                                        action.label,
                                                        "Supervisor invoked authorized utility action ${action.label}",
                                                        true
                                                    )
                                                }
                                                when (action) {
                                                    UtilityToolbarAction.SEARCH -> {
                                                        onCollapse()
                                                        onSearch()
                                                    }
                                                    UtilityToolbarAction.NOTIFICATIONS -> {
                                                        onCollapse()
                                                        onNotifications()
                                                    }
                                                    UtilityToolbarAction.TEAM_CHAT -> {
                                                        onCollapse()
                                                        onTeamChat()
                                                    }
                                                    UtilityToolbarAction.APP_UPDATE -> {
                                                        onCollapse()
                                                        onAppUpdate()
                                                    }
                                                    UtilityToolbarAction.THEME_TOGGLE -> {
                                                        onToggleTheme()
                                                    }
                                                    UtilityToolbarAction.LOGOUT -> {
                                                        onCollapse()
                                                        onLogout()
                                                    }
                                                }
                                            }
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

@Composable
private fun UtilityActionTile(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    accentTint: Color,
    containerTint: Color,
    borderTint: Color,
    badgeCount: Int,
    showGreenDot: Boolean,
    showSpinner: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(11.dp),
            color = containerTint,
            border = BorderStroke(0.9.dp, borderTint),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag(testTag)
                .semantics { this.contentDescription = contentDescription }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (showSpinner) {
                    CircularProgressIndicator(
                        color = accentTint,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ArcticWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = BrandRedSecondary,
                border = BorderStroke(1.dp, ArcticWhite),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        color = ArcticWhite,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 10.sp
                    )
                }
            }
        } else if (showGreenDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(BrandGreenPrimary)
            )
        }
    }
}
