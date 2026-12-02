package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Outbox
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.PendingStoreTransferEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.QrOperationCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.UserRole
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.PendingStoreTransferCard
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.TextSecondaryDark

/**
 * Separate top-level QR SCAN folder for Staff and Admin.
 * Completely independent from Manual Entry screens.
 * - Staff sees ONLY their authorized scanning categories (up to 14 dedicated categories).
 * - Admin sees ALL 13 exact existing Store Actions + Admin QR Operations, Permanent QR Registry & Approvals.
 * - Owner View is strictly blocked (read-only).
 */
@Composable
fun QrScanHubScreen(
    userRole: UserRole,
    actorDisplayName: String,
    assignedVehicle: VehicleEntity?,
    staffPermissions: Set<StaffFeaturePermission>,
    registeredCylinders: List<CylinderQrEntity>,
    recentScanLogs: List<CylinderQrScanLogEntity>,
    pendingStoreTransfers: List<PendingStoreTransferEntity> = emptyList(),
    onApproveStoreTransfer: (Long) -> Unit = {},
    onRejectStoreTransfer: (Long) -> Unit = {},
    onOpenSmartExchange: (() -> Unit)? = null,
    onOpenSmartBatchQr: (() -> Unit)? = null,
    onSelectCategory: (QrOperationCategory) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isDark = LocalIsDarkTheme.current

    if (userRole.isReadOnlyRole || userRole == UserRole.GUEST) {
        Box(modifier = Modifier.fillMaxSize()) {
            FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Read-Only Account",
                    tint = MetallicOrange,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "QR SCAN Restricted (Read-Only)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ArcticWhite else DeepNavyText
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${userRole.displayLabel} accounts are strictly read-only and do not have QR scanning or stock modification permissions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack, modifier = Modifier.testTag("qr_readonly_back_button")) {
                    Text("Return to Dashboard")
                }
            }
        }
        return
    }

    val isAdmin = userRole == UserRole.ADMIN
    val staffCategories = remember(userRole, staffPermissions) {
        if (!isAdmin) QrOperationCategory.permittedForRole(userRole, staffPermissions) else emptyList()
    }
    val adminStoreActions = remember(isAdmin) {
        if (isAdmin) QrOperationCategory.all13AdminStoreActions else emptyList()
    }
    val adminFleetHistoryOps = remember(isAdmin) {
        if (isAdmin) {
            QrOperationCategory.allAdminExtraOperations.filter {
                it != QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR
            }
        } else emptyList()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}

        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeaderBanner(
                title = "QR SCAN",
                subtitle = if (isAdmin) {
                    "Admin QR Command • ${adminStoreActions.size} Store Actions + QR Operations"
                } else {
                    "Staff QR Folder • ${assignedVehicle?.name ?: actorDisplayName}"
                },
                headerGradient = if (isAdmin) RoleHeaderPalettes.AdminGradient else RoleHeaderPalettes.StaffGradient,
                accentBarColor = if (isAdmin) RoleHeaderPalettes.AdminAccent else RoleHeaderPalettes.StaffAccent,
                trailingContent = {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("qr_hub_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(if (isAdmin) "admin_qr_scan_folder_list" else "staff_qr_scan_folder_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "qr_permanent_identity_banner") {
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = if (isAdmin) RoyalElectricBlue else MetallicOrange
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RoyalElectricBlue.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, ElectricBlueGlow.copy(alpha = 0.5f)),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Permanent QR Identity",
                                        tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAdmin) "ADMIN QR SCAN FOLDER" else "STAFF QR SCAN FOLDER",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "1 Permanent QR Sticker per cylinder • ${registeredCylinders.size} registered • ${recentScanLogs.size} scan logs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                )
                            }
                        }
                    }
                }

                if (onOpenSmartExchange != null && (isAdmin || StaffFeaturePermission.SMART_EXCHANGE in staffPermissions)) {
                    item(key = "qr_hub_smart_exchange_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) ObsidianSurface else PureWhite,
                            border = BorderStroke(1.5.dp, BrandGreenPrimary.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSmartExchange)
                                .testTag("qr_hub_open_smart_exchange")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BrandGreenPrimary,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = "C&A SMART EXCHANGE",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "C&A SMART EXCHANGE",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else DeepNavyText
                                    )
                                    Text(
                                        text = "Product-based Full Sale + Empty Return + Auto Pending & Future Return",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open C&A SMART EXCHANGE",
                                    tint = BrandGreenPrimary
                                )
                            }
                        }
                    }
                }

                if (onOpenSmartBatchQr != null) {
                    item(key = "qr_hub_smart_batch_qr_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) ObsidianSurface else PureWhite,
                            border = BorderStroke(1.5.dp, RoyalElectricBlue.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSmartBatchQr)
                                .testTag("qr_hub_open_smart_batch_qr")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = RoyalElectricBlue,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.QrCodeScanner,
                                            contentDescription = "SMART BATCH QR",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SMART BATCH QR (Multi-Scan Full & Empty)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else DeepNavyText
                                    )
                                    Text(
                                        text = "Continuous multi-cylinder Full & Empty QR scanning with single batch save",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open SMART BATCH QR",
                                    tint = RoyalElectricBlue
                                )
                            }
                        }
                    }
                }

                if (!isAdmin) {
                    item(key = "staff_qr_section_header") {
                        LuxurySectionHeader(
                            eyebrow = "SEPARATE FROM MANUAL ENTRY",
                            title = "Staff QR Operation Folders (${staffCategories.size})",
                            accentColor = RoyalElectricBlue
                        )
                    }
                    if (staffCategories.isEmpty()) {
                        item(key = "staff_no_qr_permissions") {
                            LuxuryGlassCard(shape = RoundedCornerShape(16.dp), accentGlow = MetallicOrange) {
                                Text(
                                    text = "No QR operational categories are currently enabled for your Staff account. Contact Admin to assign permissions.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isDark) ArcticWhite else DeepNavyText,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        itemsIndexed(staffCategories, key = { _, cat -> "staff_qr_${cat.name}" }) { idx, category ->
                            QrCategoryFolderButton(
                                indexNumber = idx + 1,
                                category = category,
                                isDark = isDark,
                                onClick = { onSelectCategory(category) }
                            )
                        }
                    }
                } else {
                    item(key = "admin_store_actions_qr_header") {
                        LuxurySectionHeader(
                            eyebrow = "ALL 13 EXISTING STORE ACTIONS • DEDICATED SCANNERS",
                            title = "Store Actions QR Folders (${adminStoreActions.size})",
                            accentColor = BrandGreenPrimary
                        )
                    }
                    itemsIndexed(adminStoreActions, key = { _, cat -> "admin_store_qr_${cat.name}" }) { idx, category ->
                        QrCategoryFolderButton(
                            indexNumber = idx + 1,
                            category = category,
                            isDark = isDark,
                            onClick = { onSelectCategory(category) }
                        )
                    }

                    item(key = "admin_extra_qr_header") {
                        Spacer(Modifier.height(4.dp))
                        LuxurySectionHeader(
                            eyebrow = "FLEET & CYLINDER LIFECYCLE",
                            title = "Fleet & Cylinder History (${adminFleetHistoryOps.size})",
                            accentColor = MetallicOrange
                        )
                    }
                    itemsIndexed(adminFleetHistoryOps, key = { _, cat -> "admin_extra_qr_${cat.name}" }) { idx, category ->
                        QrCategoryFolderButton(
                            indexNumber = idx + 1,
                            category = category,
                            isDark = isDark,
                            onClick = { onSelectCategory(category) }
                        )
                    }

                    if (pendingStoreTransfers.isNotEmpty()) {
                        item(key = "admin_qr_approvals_header") {
                            Spacer(Modifier.height(4.dp))
                            LuxurySectionHeader(
                                eyebrow = "ADMIN APPROVALS",
                                title = "Pending Store Cylinder Approvals (${pendingStoreTransfers.size})",
                                accentColor = RoyalElectricBlue
                            )
                        }
                        itemsIndexed(pendingStoreTransfers, key = { _, req -> "qr_pending_${req.id}" }) { _, req ->
                            PendingStoreTransferCard(
                                request = req,
                                canApprove = true,
                                onApprove = { onApproveStoreTransfer(req.id) },
                                onReject = { onRejectStoreTransfer(req.id) }
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun QrCategoryFolderButton(
    indexNumber: Int,
    category: QrOperationCategory,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(category.accentHex)
    val icon = qrCategoryIcon(category)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(1.2.dp, accent.copy(alpha = if (isDark) 0.55f else 0.35f)),
        shadowElevation = if (isDark) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("qr_folder_${category.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = if (isDark) 0.18f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = category.title,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "#$indexNumber",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = category.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDark) ObsidianElevated else accent.copy(alpha = 0.12f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (category.isAdminManagementAction) Icons.Default.QrCode2 else Icons.Default.ChevronRight,
                        contentDescription = "Open Dedicated Scanner",
                        tint = if (isDark) ArcticWhite else accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

fun qrCategoryIcon(category: QrOperationCategory): ImageVector = when (category) {
    QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE,
    QrOperationCategory.ADMIN_STORE_FULL_RETURN_VEH,
    QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH,
    QrOperationCategory.ADMIN_STORE_FULL_INWARD,
    QrOperationCategory.ADMIN_STORE_EMPTY_INWARD -> Icons.AutoMirrored.Filled.Input

    QrOperationCategory.STAFF_CUSTOMER_SALE,
    QrOperationCategory.ADMIN_CUSTOMER_SALE -> Icons.Default.Sell

    QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER -> Icons.Default.Recycling

    QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
    QrOperationCategory.STAFF_FULL_RETURN_TO_STORE -> Icons.Default.Output

    QrOperationCategory.STAFF_NEW_CUSTOMER_FULL_SET -> Icons.Default.PersonAddAlt1

    QrOperationCategory.STAFF_COMPLAINT_REPLACE,
    QrOperationCategory.STAFF_CUSTOMER_CHANGE,
    QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE,
    QrOperationCategory.ADMIN_STORE_COMPLAINT_REPLACE,
    QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE,
    QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN -> Icons.Default.SwapHoriz

    QrOperationCategory.STAFF_EXCHANGE_HISTORY,
    QrOperationCategory.STAFF_CYLINDER_HISTORY,
    QrOperationCategory.ADMIN_STORE_RETURN_HISTORY,
    QrOperationCategory.ADMIN_CYLINDER_HISTORY -> Icons.Default.History

    QrOperationCategory.STAFF_VEHICLE_TRANSFER,
    QrOperationCategory.ADMIN_VEHICLE_TRANSFER -> Icons.Default.CompareArrows

    QrOperationCategory.STAFF_NO_EMPTY_PENDING_RETURN,
    QrOperationCategory.ADMIN_NO_EMPTY_PENDING_RETURN -> Icons.Default.PendingActions

    QrOperationCategory.STAFF_REFILL_MANAGEMENT,
    QrOperationCategory.ADMIN_REFILL_MANAGEMENT -> Icons.Default.LocalGasStation

    QrOperationCategory.ADMIN_STORE_PURCHASE_FULL -> Icons.Default.AddShoppingCart
    QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY -> Icons.Default.AddBusiness
    QrOperationCategory.ADMIN_STORE_DISPATCH_TO_VEHICLE -> Icons.Default.LocalShipping
    QrOperationCategory.ADMIN_STORE_EMPTY_DISPATCH -> Icons.Default.Outbox
    QrOperationCategory.ADMIN_STORE_STOCK_ADJUSTMENT -> Icons.Default.Tune
    QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR -> Icons.Default.QrCode2
}
