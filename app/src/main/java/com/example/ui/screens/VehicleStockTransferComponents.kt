package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TransferStockType
import com.example.data.local.VehicleEntity
import com.example.data.local.VehicleQrScannedCylinder
import com.example.data.local.VehicleQrTransferEntity
import com.example.data.local.VehicleTransferEntryMode
import com.example.data.local.VehicleTransferProductLine
import com.example.data.local.VehicleTransferScanLeg
import com.example.data.local.VehicleTransferSyncStatus
import com.example.data.model.UserRole
import com.example.data.model.VehicleOverview
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeSoft
import com.example.ui.theme.MidnightNavyBrand
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SkyBlueSecondary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.StatusAvailableGreen
import com.example.ui.theme.StatusAvailableGreenSoft
import com.example.ui.theme.StatusLowOrange
import com.example.ui.theme.StatusLowOrangeSoft
import com.example.ui.theme.StatusOutRed
import com.example.ui.theme.StatusOutRedSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VehicleTransferTopHeader(
    role: UserRole,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onSyncNow: (() -> Unit)?
) {
    val roleBadge = when (role) {
        UserRole.ADMIN -> "ADMIN FULL ACCESS"
        UserRole.OWNER_VIEW -> "OWNER VIEW-ONLY"
        UserRole.STAFF -> "STAFF QR ONLY"
        UserRole.SUPERVISOR -> "SUPERVISOR QR"
        UserRole.GUEST -> "READ-ONLY"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(MidnightNavyBrand, RoyalBluePrimary)
                )
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("vtf_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PureWhite
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VEHICLE STOCK TRANSFER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "C&A GAS Smart QR",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.85f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (role.isReadOnlyRole) MetallicOrange else PureWhite.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = roleBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (onSyncNow != null && !role.isReadOnlyRole) {
                Surface(
                    onClick = onSyncNow,
                    shape = RoundedCornerShape(12.dp),
                    color = if (pendingSyncCount > 0) MetallicOrange else PureWhite.copy(alpha = 0.16f),
                    modifier = Modifier.testTag("vtf_sync_now_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (pendingSyncCount > 0) Icons.Default.CloudSync else Icons.Default.CloudDone,
                            contentDescription = "Sync transfers",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isSyncing) "Syncing" else if (pendingSyncCount > 0) "Sync ($pendingSyncCount)" else "Synced",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VehiclePairSelectorCard(
    vehicles: List<VehicleEntity>,
    fromVehicleId: Long?,
    toVehicleId: Long?,
    onSelectFrom: (Long) -> Unit,
    onSelectTo: (Long) -> Unit,
    onSwapVehicles: () -> Unit
) {
    val fromName = vehicles.firstOrNull { it.id == fromVehicleId }?.name ?: "Select Vehicle"
    val toName = vehicles.firstOrNull { it.id == toVehicleId }?.name ?: "Select Vehicle"
    var showFromMenu by remember { mutableStateOf(false) }
    var showToMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, IceBlueBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // FROM VEHICLE
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { showFromMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = SkyBlueSoft,
                        border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vtf_from_vehicle_picker")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "FROM VEHICLE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalBluePrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = fromName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = DeepNavyText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "-Full  /  +Empty",
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkSlateSecondary
                            )
                        }
                    }
                    DropdownMenu(expanded = showFromMenu, onDismissRequest = { showFromMenu = false }) {
                        vehicles.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(v.name, fontWeight = if (v.id == fromVehicleId) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    onSelectFrom(v.id)
                                    showFromMenu = false
                                }
                            )
                        }
                    }
                }

                // SWAP BUTTON
                Surface(
                    onClick = onSwapVehicles,
                    shape = CircleShape,
                    color = RoyalBluePrimary,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("vtf_swap_vehicles_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Swap From and To vehicles",
                            tint = PureWhite
                        )
                    }
                }

                // TO VEHICLE
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { showToMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = IceBlueTint,
                        border = BorderStroke(1.dp, IceBlueBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vtf_to_vehicle_picker")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "TO VEHICLE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MidnightNavyBrand
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = toName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = DeepNavyText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "+Full  /  -Empty",
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkSlateSecondary
                            )
                        }
                    }
                    DropdownMenu(expanded = showToMenu, onDismissRequest = { showToMenu = false }) {
                        vehicles.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(v.name, fontWeight = if (v.id == toVehicleId) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    onSelectTo(v.id)
                                    showToMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScanLegSelectorCard(
    activeLeg: VehicleTransferScanLeg,
    independentMode: Boolean,
    fromVehicleName: String,
    toVehicleName: String,
    onToggleIndependentMode: (Boolean) -> Unit,
    onSelectLeg: (VehicleTransferScanLeg) -> Unit
) {
    val legsToDisplay = if (independentMode) {
        listOf(
            VehicleTransferScanLeg.FROM_FULL_SENT_ONLY,
            VehicleTransferScanLeg.FROM_EMPTY_RECEIVED_ONLY,
            VehicleTransferScanLeg.TO_FULL_RECEIVED_ONLY,
            VehicleTransferScanLeg.TO_EMPTY_SENT_ONLY
        )
    } else {
        listOf(
            VehicleTransferScanLeg.LINKED_FULL_SEND,
            VehicleTransferScanLeg.LINKED_EMPTY_RETURN
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, IceBlueBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Scan Count Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MidnightNavyBrand
                )
                TextButton(
                    onClick = { onToggleIndependentMode(!independentMode) },
                    modifier = Modifier.testTag("vtf_toggle_independent_mode")
                ) {
                    Text(
                        text = if (independentMode) "Switch to Standard Linked" else "Asymmetric / Independent Counts",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = RoyalBluePrimary
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                legsToDisplay.forEach { leg ->
                    val label = when (leg) {
                        VehicleTransferScanLeg.LINKED_FULL_SEND -> "FULL Sent ($fromVehicleName → $toVehicleName)"
                        VehicleTransferScanLeg.LINKED_EMPTY_RETURN -> "EMPTY Return ($toVehicleName → $fromVehicleName)"
                        VehicleTransferScanLeg.FROM_FULL_SENT_ONLY -> "$fromVehicleName: Full Sent (-F)"
                        VehicleTransferScanLeg.FROM_EMPTY_RECEIVED_ONLY -> "$fromVehicleName: Empty Recv (+E)"
                        VehicleTransferScanLeg.TO_FULL_RECEIVED_ONLY -> "$toVehicleName: Full Recv (+F)"
                        VehicleTransferScanLeg.TO_EMPTY_SENT_ONLY -> "$toVehicleName: Empty Sent (-E)"
                    }
                    FilterChip(
                        selected = activeLeg == leg,
                        onClick = { onSelectLeg(leg) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (activeLeg == leg) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (leg.stockType == TransferStockType.FULL) RoyalBluePrimary else MetallicOrange,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier.testTag("vtf_leg_${leg.name.lowercase()}")
                    )
                }
            }
            Text(
                text = activeLeg.description,
                style = MaterialTheme.typography.bodySmall,
                color = DarkSlateSecondary
            )
        }
    }
}

@Composable
fun LastScannedCylinderCard(
    lastScan: VehicleQrScannedCylinder?,
    feedbackMessage: String?,
    isErrorFeedback: Boolean,
    fromVehicleName: String,
    toVehicleName: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(visible = !feedbackMessage.isNullOrBlank()) {
            val bg = if (isErrorFeedback) StatusOutRedSoft else StatusAvailableGreenSoft
            val fg = if (isErrorFeedback) StatusOutRed else StatusAvailableGreen
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vtf_scan_feedback")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isErrorFeedback) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = feedbackMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                }
            }
        }

        if (lastScan != null) {
            val isFull = lastScan.stockType == TransferStockType.FULL
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vtf_last_scanned_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.5.dp, if (isFull) RoyalBluePrimary else MetallicOrange)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lastScan.productName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MidnightNavyBrand
                            )
                            Text(
                                text = listOf(
                                    lastScan.categoryName,
                                    lastScan.cylinderSize.ifBlank { null },
                                    lastScan.companyBrand.ifBlank { null }
                                ).filterNotNull().joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkSlateSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isFull) RoyalBluePrimary else MetallicOrange
                        ) {
                            Text(
                                text = if (isFull) "FULL" else "EMPTY",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "QR: ${lastScan.normalizedQrId}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RoyalBluePrimary
                        )
                        Text(
                            text = if (lastScan.isLegacyFormat) "Existing C&A QR" else "Smart QR v2",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                    }

                    HorizontalDivider(color = IceBlueBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$fromVehicleName: ${lastScan.fromVehicleFullStock}F / ${lastScan.fromVehicleEmptyStock}E",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepNavyText
                        )
                        Text(
                            text = "$toVehicleName: ${lastScan.toVehicleFullStock}F / ${lastScan.toVehicleEmptyStock}E",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepNavyText
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransferBatchSummaryCard(
    fromVehicleName: String,
    toVehicleName: String,
    lines: List<VehicleTransferProductLine>,
    scans: List<VehicleQrScannedCylinder>,
    onRemoveScan: ((String) -> Unit)?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vtf_summary_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, IceBlueBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transfer Summary (${lines.size} Product${if (lines.size == 1) "" else "s"})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MidnightNavyBrand
                )
                if (scans.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(999.dp), color = SkyBlueSoft) {
                        Text(
                            text = "${scans.size} QR Scanned",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalBluePrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (lines.isEmpty()) {
                Text(
                    text = "Scan cylinder QR codes to build your Vehicle Stock Transfer batch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkSlateSecondary
                )
            } else {
                lines.forEach { line ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IceBlueTint,
                        border = BorderStroke(1.dp, IceBlueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildString {
                                        append(line.productName)
                                        if (line.companyBrand.isNotBlank() && !line.productName.contains(line.companyBrand, ignoreCase = true)) {
                                            append(" • ${line.companyBrand}")
                                        }
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavyText,
                                    modifier = Modifier.weight(1f)
                                )
                                if (line.hasVariance) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = StatusLowOrangeSoft) {
                                        Text(
                                            text = "Asymmetric",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusLowOrange,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StockDeltaPill(
                                    vehicleLabel = fromVehicleName,
                                    fullDeltaText = "Full -${line.fromFullSent}",
                                    emptyDeltaText = "Empty +${line.fromEmptyReceived}",
                                    projectedText = "After: ${line.fromProjectedFull}F / ${line.fromProjectedEmpty}E",
                                    isNegativeWarning = line.fromProjectedFull < 0,
                                    modifier = Modifier.weight(1f)
                                )
                                StockDeltaPill(
                                    vehicleLabel = toVehicleName,
                                    fullDeltaText = "Full +${line.toFullReceived}",
                                    emptyDeltaText = "Empty -${line.toEmptySent}",
                                    projectedText = "After: ${line.toProjectedFull}F / ${line.toProjectedEmpty}E",
                                    isNegativeWarning = line.toProjectedEmpty < 0,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (scans.isNotEmpty() && onRemoveScan != null) {
                HorizontalDivider(color = IceBlueBorder)
                Text(
                    text = "Scanned QR Codes (Tap X to remove accidental scan)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = DarkSlateSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scans.forEach { scan ->
                        AssistChip(
                            onClick = { onRemoveScan(scan.scanKey) },
                            label = {
                                Text(
                                    text = "${scan.normalizedQrId} (${scan.stockType.label})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove accidental scan ${scan.normalizedQrId}",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = PureWhite,
                                labelColor = DeepNavyText
                            ),
                            modifier = Modifier.testTag("vtf_remove_scan_${scan.normalizedQrId}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockDeltaPill(
    vehicleLabel: String,
    fullDeltaText: String,
    emptyDeltaText: String,
    projectedText: String,
    isNegativeWarning: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (isNegativeWarning) StatusOutRedSoft else PureWhite,
        border = BorderStroke(1.dp, if (isNegativeWarning) StatusOutRed else IceBlueBorder)
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = vehicleLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MidnightNavyBrand,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$fullDeltaText  |  $emptyDeltaText",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isNegativeWarning) StatusOutRed else RoyalBluePrimary
            )
            Text(
                text = projectedText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isNegativeWarning) StatusOutRed else DarkSlateSecondary
            )
        }
    }
}

@Composable
fun VehicleTransferHistoryItemCard(
    record: VehicleQrTransferEntity,
    canAdminCorrect: Boolean,
    onRequestCorrection: (() -> Unit)? = null
) {
    val timeFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    val syncStatus = record.parsedSyncStatus
    val (syncBg, syncFg, syncIcon) = when (syncStatus) {
        VehicleTransferSyncStatus.SYNCED -> Triple(StatusAvailableGreenSoft, StatusAvailableGreen, Icons.Default.CloudDone)
        VehicleTransferSyncStatus.PENDING -> Triple(StatusLowOrangeSoft, StatusLowOrange, Icons.Default.CloudSync)
        VehicleTransferSyncStatus.FAILED -> Triple(StatusOutRedSoft, StatusOutRed, Icons.Default.CloudOff)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vtf_history_card_${record.referenceNumber}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, IceBlueBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.referenceNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightNavyBrand
                    )
                    Text(
                        text = "${timeFormatter.format(Date(record.timestampMs))} • ${record.staffName} (${record.staffRole})",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkSlateSecondary
                    )
                }
                Surface(shape = RoundedCornerShape(999.dp), color = syncBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(syncIcon, contentDescription = null, tint = syncFg, modifier = Modifier.size(14.dp))
                        Text(
                            text = syncStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = syncFg
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = RoyalBluePrimary, modifier = Modifier.size(18.dp))
                Text(
                    text = "${record.fromVehicleName}  ↔  ${record.toVehicleName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavyText,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (record.parsedEntryMode == VehicleTransferEntryMode.QR_SCAN) SkyBlueSoft else MetallicOrangeSoft
                ) {
                    Text(
                        text = record.parsedEntryMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (record.parsedEntryMode == VehicleTransferEntryMode.QR_SCAN) RoyalBluePrimary else MetallicOrange,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = IceBlueTint
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(record.fromVehicleName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MidnightNavyBrand)
                        Text(
                            "Full -${record.totalFromFullSent}  |  Empty +${record.totalFromEmptyReceived}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoyalBluePrimary
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = IceBlueTint
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(record.toVehicleName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MidnightNavyBrand)
                        Text(
                            "Full +${record.totalToFullReceived}  |  Empty -${record.totalToEmptySent}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = StatusAvailableGreen
                        )
                    }
                }
            }

            Text(
                text = record.summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = DeepNavyText
            )

            if (record.hasVariance && record.varianceSummary.isNotBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = StatusLowOrangeSoft, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusLowOrange, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Asymmetric Count: ${record.varianceSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusLowOrange
                        )
                    }
                }
            }

            if (record.usedAdminOverride) {
                Text(
                    text = "Admin Override Audited: ${record.overrideReason}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = StatusOutRed
                )
            }
            if (record.correctedFromRef.isNotBlank()) {
                Text(
                    text = "Audited Correction for: ${record.correctedFromRef}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = RoyalBluePrimary
                )
            }
            if (record.syncError.isNotBlank() && syncStatus == VehicleTransferSyncStatus.FAILED) {
                Text(
                    text = "Sync Retry Needed: ${record.syncError}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusOutRed
                )
            }

            if (canAdminCorrect && onRequestCorrection != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(
                        onClick = onRequestCorrection,
                        modifier = Modifier.testTag("vtf_correct_${record.referenceNumber}")
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Record Correction")
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerReadOnlyMonitorSection(
    vehicleOverviews: List<VehicleOverview>,
    transfers: List<VehicleQrTransferEntity>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SkyBlueSoft,
            border = BorderStroke(1.dp, RoyalBluePrimary.copy(alpha = 0.3f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vtf_owner_readonly_banner")
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Visibility, contentDescription = null, tint = RoyalBluePrimary)
                Column {
                    Text(
                        text = "Owner View-Only Monitoring",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightNavyBrand
                    )
                    Text(
                        text = "Live Vehicle Stock balances and Vehicle-to-Vehicle Transfer History. Editing and scanning are disabled for Owner View.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlateSecondary
                    )
                }
            }
        }

        Text(
            text = "Live Vehicle Stock",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MidnightNavyBrand
        )
        vehicleOverviews.forEach { overview ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, IceBlueBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = overview.vehicle.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = DeepNavyText
                        )
                        Text(
                            text = "Full Out: ${overview.totalFullTransferredOut} • Empty Out: ${overview.totalEmptyTransferredOut}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkSlateSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(8.dp), color = SkyBlueSoft) {
                            Text(
                                text = "Full: ${overview.totalFullBalance}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = RoyalBluePrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = MetallicOrangeSoft) {
                            Text(
                                text = "Empty: ${overview.totalEmptyBalance}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MetallicOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Vehicle Transfer History (${transfers.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MidnightNavyBrand
        )
        if (transfers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, IceBlueBorder)
            ) {
                Text(
                    text = "No Vehicle-to-Vehicle transfers recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkSlateSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            transfers.forEach { rec ->
                VehicleTransferHistoryItemCard(record = rec, canAdminCorrect = false)
            }
        }
    }
}
