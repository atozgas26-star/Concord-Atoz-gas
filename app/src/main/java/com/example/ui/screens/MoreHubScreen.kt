package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.Premium3DBlueCard
import com.example.ui.components.PremiumBlueBackdrop
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueSecondary
import com.example.ui.theme.StatusAvailableGreen
import com.example.ui.theme.StatusFastMovingPurple
import com.example.ui.theme.StatusOutRed
import com.example.ui.theme.TextSecondaryDark

/**
 * C&A GAS Premium Blue "More" Navigation Hub.
 * Provides clean, strictly role-gated access to Reports, Product Master & Category Reordering,
 * Enterprise 4.0 Hub, Smart Fleet GPS, Staff Operations, Smart Exchange, QR Hub, AI Insights,
 * Calculator, Security Center, and Admin Settings.
 */
@Composable
fun MoreHubScreen(
    displayName: String,
    userRole: UserRole,
    supervisorPermissions: Set<SupervisorPermission> = emptySet(),
    darkModeEnabled: Boolean = false,
    onlineGpsStaffCount: Int = 0,
    onToggleDarkMode: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenLpgAnalytics: () -> Unit,
    onOpenProductMaster: () -> Unit,
    onOpenEnterpriseHub: () -> Unit,
    onOpenLiveGpsTracking: () -> Unit,
    onOpenStaffOperations: () -> Unit,
    onOpenSmartExchange: () -> Unit,
    onOpenCentralQrDashboard: () -> Unit,
    onOpenStaffCoinsRewards: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenAdminSettings: () -> Unit,
    onOpenStaffQrBatchHistory: () -> Unit = {},
    onOpenVehicleQrTransfer: () -> Unit = {},
    onLogout: () -> Unit
) {
    val isAdmin = userRole == UserRole.ADMIN
    val isOwner = userRole == UserRole.OWNER_VIEW
    val isSupervisor = userRole == UserRole.SUPERVISOR

    val canOpenReports = isAdmin || isOwner || (isSupervisor && SupervisorPermission.VIEW_REPORTS in supervisorPermissions)
    val canOpenFleetGps = isAdmin || isOwner || (isSupervisor && SupervisorPermission.VIEW_VEHICLES_AND_FLEET in supervisorPermissions)
    val canOpenSmartExchange = isAdmin || isOwner || (isSupervisor && SupervisorPermission.VIEW_SMART_EXCHANGE in supervisorPermissions)
    val canOpenSecurity = isAdmin || isOwner // Strictly hidden for Supervisor and Staff
    val canOpenSettings = isAdmin // Strictly Admin-only

    val headerGradient = when {
        isSupervisor -> RoleHeaderPalettes.SupervisorGradient
        isOwner -> RoleHeaderPalettes.OwnerGradient
        else -> RoleHeaderPalettes.AdminGradient
    }
    val headerAccent = when {
        isSupervisor -> RoleHeaderPalettes.SupervisorAccent
        isOwner -> RoleHeaderPalettes.OwnerAccent
        else -> RoleHeaderPalettes.AdminAccent
    }

    PremiumBlueBackdrop(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeaderBanner(
                title = "More & Command Hub",
                subtitle = "$displayName • ${userRole.displayLabel}",
                headerGradient = headerGradient,
                accentBarColor = headerAccent
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("more_hub_lazy_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (canOpenReports) {
                    item(key = "more_section_reports") {
                        LuxurySectionHeader(
                            eyebrow = "BUSINESS INTELLIGENCE",
                            title = "Reports & Analytics",
                            accentColor = RoyalBluePrimary
                        )
                    }
                    item(key = "more_tile_reports") {
                        MoreDirectoryCard(
                            title = "Reports & Export (PDF / Excel)",
                            subtitle = "Daily/Monthly Sales • Purchases • Store & Vehicle Stock • Exchanges • Staff Activity",
                            icon = Icons.Default.Assessment,
                            accentColor = RoyalBluePrimary,
                            onClick = onOpenReports,
                            modifier = Modifier.testTag("more_open_reports")
                        )
                    }
                    item(key = "more_tile_lpg_analytics") {
                        MoreDirectoryCard(
                            title = "LPG & Industrial Analytics",
                            subtitle = "Arab Gas vs Emirates Gas trends, turnover & stock health",
                            icon = Icons.Default.ShowChart,
                            accentColor = SkyBlueSecondary,
                            onClick = onOpenLpgAnalytics,
                            modifier = Modifier.testTag("more_open_lpg_analytics")
                        )
                    }
                }

                if (canOpenSettings) {
                    item(key = "more_section_products") {
                        LuxurySectionHeader(
                            eyebrow = "ADMIN CATALOG CONTROL",
                            title = "Product & Category Master",
                            accentColor = MetallicOrange
                        )
                    }
                    item(key = "more_tile_product_master") {
                        MoreDirectoryCard(
                            title = "Product Master & Category Folders",
                            subtitle = "Create/edit products, manage folders & Admin-only category reordering",
                            icon = Icons.Default.Inventory2,
                            accentColor = MetallicOrange,
                            onClick = onOpenProductMaster,
                            modifier = Modifier.testTag("more_open_product_master")
                        )
                    }
                }

                item(key = "more_section_enterprise") {
                    LuxurySectionHeader(
                        eyebrow = "OPERATIONS SUITE",
                        title = "Enterprise & Fleet Modules",
                        accentColor = RoyalBluePrimary
                    )
                }

                item(key = "more_tile_enterprise_hub") {
                    MoreDirectoryCard(
                        title = "Enterprise 4.0 Command Hub",
                        subtitle = "Customers 360° • UAE VAT Billing • Orders • Accounting & Audit",
                        icon = Icons.Default.BusinessCenter,
                        accentColor = RoyalBluePrimary,
                        onClick = onOpenEnterpriseHub,
                        modifier = Modifier.testTag("more_open_enterprise_hub")
                    )
                }

                if (canOpenFleetGps) {
                    item(key = "more_tile_live_gps") {
                        MoreDirectoryCard(
                            title = "Smart Fleet & Live Staff GPS",
                            subtitle = "$onlineGpsStaffCount live on map • Routes, Attendance, Geofences, Fuel & Maintenance",
                            icon = Icons.Default.MyLocation,
                            accentColor = StatusAvailableGreen,
                            onClick = onOpenLiveGpsTracking,
                            modifier = Modifier.testTag("more_open_live_gps")
                        )
                    }
                }

                if (canOpenSmartExchange) {
                    item(key = "more_tile_smart_exchange") {
                        MoreDirectoryCard(
                            title = "C&A Smart Exchange",
                            subtitle = "Full/Empty cylinder exchange & customer pending tracker",
                            icon = Icons.Default.SwapHoriz,
                            accentColor = MetallicOrange,
                            onClick = onOpenSmartExchange,
                            modifier = Modifier.testTag("more_open_smart_exchange")
                        )
                    }
                }

                item(key = "more_tile_staff_ops") {
                    MoreDirectoryCard(
                        title = "Smart Staff Operations",
                        subtitle = "Duty roster, daily shift hours & staff delivery activity",
                        icon = Icons.Default.Badge,
                        accentColor = SkyBlueSecondary,
                        onClick = onOpenStaffOperations,
                        modifier = Modifier.testTag("more_open_staff_ops")
                    )
                }

                if (isAdmin || isOwner) {
                    item(key = "more_tile_qr_batch_history") {
                        MoreDirectoryCard(
                            title = if (isOwner) "Staff QR Batch History (View-Only)" else "Staff QR Batch History & Sync",
                            subtitle = if (isOwner) {
                                "Monitor staff QR batch entries, exchanges & stock verification logs"
                            } else {
                                "Inspect staff QR batch entries, stock discrepancies & cloud sync queue"
                            },
                            icon = Icons.Default.QrCode2,
                            accentColor = RoyalBluePrimary,
                            onClick = onOpenStaffQrBatchHistory,
                            modifier = Modifier.testTag("more_open_qr_batch_history")
                        )
                    }
                    item(key = "more_tile_vehicle_qr_transfer") {
                        MoreDirectoryCard(
                            title = if (isOwner) "Vehicle Stock Transfer (View-Only)" else "Vehicle Stock Transfer (Smart QR)",
                            subtitle = if (isOwner) {
                                "Monitor live vehicle-to-vehicle Full & Empty transfer history"
                            } else {
                                "Smart QR & Manual vehicle-to-vehicle transfer with automatic stock calculation"
                            },
                            icon = Icons.Default.SwapHoriz,
                            accentColor = RoyalBluePrimary,
                            onClick = onOpenVehicleQrTransfer,
                            modifier = Modifier.testTag("more_open_vehicle_qr_transfer")
                        )
                    }
                }

                item(key = "more_tile_rewards") {
                    MoreDirectoryCard(
                        title = "Staff Coins & Rewards",
                        subtitle = "Delivery bonuses, monthly approvals & leaderboard",
                        icon = Icons.Default.Stars,
                        accentColor = StatusFastMovingPurple,
                        onClick = onOpenStaffCoinsRewards,
                        modifier = Modifier.testTag("more_open_staff_rewards")
                    )
                }

                item(key = "more_tile_ai") {
                    MoreDirectoryCard(
                        title = "C&A GAS AI Operations Assistant",
                        subtitle = "Live stock insights, smart summaries & operational Q&A",
                        icon = Icons.Default.AutoAwesome,
                        accentColor = SkyBlueSecondary,
                        onClick = onOpenAiAssistant,
                        modifier = Modifier.testTag("more_open_ai_assistant")
                    )
                }

                item(key = "more_section_utilities") {
                    LuxurySectionHeader(
                        eyebrow = "TOOLS & ADMINISTRATION",
                        title = "Utilities & Settings",
                        accentColor = RoyalBluePrimary
                    )
                }

                item(key = "more_tile_calculator") {
                    MoreDirectoryCard(
                        title = "Quick Calculator",
                        subtitle = "Instant UAE AED & cylinder quantity calculator",
                        icon = Icons.Default.Calculate,
                        accentColor = MetallicOrange,
                        onClick = onOpenCalculator,
                        modifier = Modifier.testTag("more_open_calculator")
                    )
                }

                item(key = "more_tile_theme") {
                    MoreDirectoryCard(
                        title = if (darkModeEnabled) "Switch to Bright Premium Blue Mode" else "Switch to Dark Mode",
                        subtitle = if (darkModeEnabled) "Currently Dark • Tap for bright Platinum & Ice Blue" else "Currently Bright Premium Blue • Tap for Dark Mode",
                        icon = if (darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode,
                        accentColor = SkyBlueSecondary,
                        onClick = onToggleDarkMode,
                        modifier = Modifier.testTag("more_toggle_theme")
                    )
                }

                if (canOpenSecurity) {
                    item(key = "more_tile_security") {
                        MoreDirectoryCard(
                            title = "Security & Audit Center",
                            subtitle = "Registered devices, authorized mobiles & live role audit logs",
                            icon = Icons.Default.Security,
                            accentColor = RoyalBluePrimary,
                            onClick = onOpenSecurityCenter,
                            modifier = Modifier.testTag("more_open_security_center")
                        )
                    }
                }

                if (canOpenSettings) {
                    item(key = "more_tile_settings") {
                        MoreDirectoryCard(
                            title = "Admin Settings & Role Permissions",
                            subtitle = "Users, PINs, Supervisor & Staff permissions, cloud backup & sync",
                            icon = Icons.Default.Settings,
                            accentColor = RoyalBluePrimary,
                            onClick = onOpenAdminSettings,
                            modifier = Modifier.testTag("more_open_settings")
                        )
                    }
                }

                item(key = "more_tile_logout") {
                    MoreDirectoryCard(
                        title = "Sign Out",
                        subtitle = "Return safely to C&A GAS PIN login screen",
                        icon = Icons.AutoMirrored.Filled.Logout,
                        accentColor = StatusOutRed,
                        onClick = onLogout,
                        modifier = Modifier.testTag("more_logout_button")
                    )
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun MoreDirectoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Premium3DBlueCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = accentColor,
        shape = RoundedCornerShape(18.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accentColor, accentColor.copy(alpha = 0.78f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ArcticWhite else DeepNavyText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (isDark) SkyBlueBright else accentColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
