package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.SmartQrOfflineQueueEntity
import com.example.data.local.SmartQrPendingFullReturnEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.UserRole
import com.example.data.repository.SmartQrScanMasterCoordinator
import com.example.data.repository.VehicleTransferQrBreakdown
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface

internal fun operationIcon(op: SmartQrMasterOperation): ImageVector = when (op) {
    SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> Icons.Default.LocalShipping
    SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> Icons.Default.SwapHoriz
    SmartQrMasterOperation.EMPTY_RETURN_STORE -> Icons.Default.Store
    SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION -> Icons.Default.Inventory2
    SmartQrMasterOperation.PENDING_EMPTY -> Icons.Default.PendingActions
    SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> Icons.Default.SwapHoriz
    SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> Icons.Default.Store
    SmartQrMasterOperation.LOADING_EMPTY -> Icons.Default.LocalShipping
    SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> Icons.Default.CompareArrows
    SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> Icons.Default.Store
    SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> Icons.Default.SwapHoriz
    SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> Icons.Default.SwapHoriz
}

internal fun operationAccent(op: SmartQrMasterOperation): Color = when (op) {
    SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> CaGasPrimaryBlue
    SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> CaGasSuccess
    SmartQrMasterOperation.EMPTY_RETURN_STORE -> CaGasDeepBlue
    SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION -> CaGasWarning
    SmartQrMasterOperation.PENDING_EMPTY -> CaGasWarning
    SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> CaGasElectricCyan
    SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> CaGasDeepBlue
    SmartQrMasterOperation.LOADING_EMPTY -> CaGasPrimaryBlue
    SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> CaGasPrimaryBlue
    SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> CaGasDeepBlue
    SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> CaGasPrimaryBlue
    SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> CaGasSuccess
}

/**
 * Clean 2x3 grid presenting the exact SIX Smart QR Scan operations with bold titles,
 * high-contrast active highlight, and large touch targets.
 */
@Composable
internal fun SmartQrMasterOperationSelector(
    selectedOperation: SmartQrMasterOperation,
    canVehicleTransfer: Boolean,
    pendingFullReturnCount: Int,
    openPendingEmptyCount: Int,
    pendingEmptyStoreReturnCount: Int = 0,
    viewerRole: UserRole = UserRole.ADMIN,
    onSelectOperation: (SmartQrMasterOperation) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val ops = SmartQrMasterOperation.entries.filter {
        SmartQrScanMasterCoordinator.isOperationVisibleForRole(it, viewerRole)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_six_operations_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "UNIFIED SMART QR OPERATIONS (QR-FIRST)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) CaGasElectricCyan else CaGasDeepBlue,
            letterSpacing = 0.6.sp
        )
        ops.chunked(2).forEach { rowOps ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowOps.forEach { op ->
                    val isSelected = selectedOperation == op
                    val isEnabled = op != SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER || canVehicleTransfer
                    val accent = operationAccent(op)
                    val badgeCount = when (op) {
                        SmartQrMasterOperation.PENDING_EMPTY -> openPendingEmptyCount
                        SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> pendingFullReturnCount
                        SmartQrMasterOperation.EMPTY_RETURN_STORE -> pendingEmptyStoreReturnCount
                        else -> 0
                    }
                    Surface(
                        onClick = { if (isEnabled) onSelectOperation(op) },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isSelected -> accent
                            isDark -> ObsidianElevated
                            else -> Color.White
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = when {
                                !isEnabled -> MaterialTheme.colorScheme.outlineVariant
                                isSelected -> accent
                                else -> accent.copy(alpha = 0.35f)
                            }
                        ),
                        shadowElevation = if (isSelected) 4.dp else 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 74.dp)
                            .testTag(op.testTagKey)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = operationIcon(op),
                                    contentDescription = op.title,
                                    tint = when {
                                        isSelected -> Color.White
                                        !isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> accent
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                if (badgeCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isSelected) Color.White.copy(alpha = 0.25f) else CaGasWarning.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "$badgeCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = if (isSelected) Color.White else CaGasWarning,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = op.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.sp
                            )
                            Text(
                                text = if (!isEnabled) "Permission required" else op.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowOps.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * QR-first live camera + serial barcode input scanner card with instant scan count badge,
 * optional product/brand filter indicator, and validation feedback banner.
 */
@Composable
internal fun SmartQrLiveScannerCard(
    operationTitle: String,
    accentColor: Color,
    scannedCount: Int,
    cameraActive: Boolean,
    onToggleCamera: () -> Unit,
    serialInput: String,
    onSerialInputChange: (String) -> Unit,
    onScanSerialSubmit: () -> Unit,
    onCameraQrDetected: (String) -> Unit,
    lastStatusMessage: String?,
    lastStatusIsError: Boolean,
    readOnly: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianElevated else Color.White,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.4f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_scanner_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "QR Scanner",
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "QR Scanner • $operationTitle",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Global QR Registry • Anti-Duplicate • Zero Manual Qty",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.16f),
                    modifier = Modifier.testTag("smart_qr_scanned_count_badge")
                ) {
                    Text(
                        text = "$scannedCount Scanned",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!readOnly) {
                if (cameraActive) {
                    LiveQrCameraScannerBox(
                        accentColor = accentColor,
                        isScanningActive = true,
                        onQrCodeDetected = onCameraQrDetected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = serialInput,
                        onValueChange = onSerialInputChange,
                        label = { Text("Scan / Enter Cylinder QR") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_qr_serial_input")
                    )
                    Button(
                        onClick = onScanSerialSubmit,
                        enabled = serialInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("smart_qr_scan_submit")
                    ) {
                        Text("Scan QR", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onToggleCamera,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("smart_qr_camera_toggle")
                ) {
                    Icon(
                        imageVector = if (cameraActive) Icons.Default.Close else Icons.Default.CameraAlt,
                        contentDescription = if (cameraActive) "Stop Camera" else "Open Camera Scanner",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = if (cameraActive) "Close Live Camera Scanner" else "Open Live Camera QR Scanner",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    text = "View-Only Mode: Scanning and stock modifications are disabled for this role.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CaGasWarning,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!lastStatusMessage.isNullOrBlank()) {
                val bannerColor = if (lastStatusIsError) CaGasError else CaGasSuccess
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bannerColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_qr_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (lastStatusIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            contentDescription = if (lastStatusIsError) "Scan Error" else "Scan Accepted",
                            tint = bannerColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = lastStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) ArcticWhite else bannerColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * Displays verified scanned cylinders in the active batch with automatic Product, Brand,
 * Full/Empty status, and remove affordance.
 */
@Composable
internal fun SmartQrScannedBatchListCard(
    scannedItems: List<BatchScanItemResult>,
    onRemoveQr: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    if (scannedItems.isEmpty()) return

    val fullCount = scannedItems.count { it.detectedFillStatus == CylinderFillStatus.FULL }
    val emptyCount = scannedItems.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianElevated else Color.White,
        border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_scanned_list")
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
                Text(
                    text = "Verified Scanned Cylinders (${scannedItems.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Full: $fullCount • Empty: $emptyCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaGasPrimaryBlue
                )
            }
            HorizontalDivider()
            scannedItems.forEach { item ->
                val isFull = item.detectedFillStatus == CylinderFillStatus.FULL
                val statusColor = if (isFull) CaGasSuccess else CaGasWarning
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.qrCodeId,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${item.productName} • ${item.brandCompany.ifBlank { "C&A GAS" }} • ${item.detectedLocation?.label ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isFull) "FULL" else "EMPTY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = { onRemoveQr(item.qrCodeId) },
                        modifier = Modifier.testTag("smart_qr_remove_${item.qrCodeId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove ${item.qrCodeId}",
                            tint = CaGasError,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Displays live Vehicle-to-Vehicle Transfer breakdown (Sections 8 & 9):
 * Total Full Transferred, Total Empty Transferred, Extra Full, Extra Empty, Shortage/Discrepancy,
 * Source Vehicle Remaining Stock, and Destination Vehicle Updated Stock.
 */
@Composable
internal fun VehicleTransferBreakdownCard(
    fromVehicleName: String,
    toVehicleName: String,
    breakdown: VehicleTransferQrBreakdown,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianElevated else Color.White,
        border = BorderStroke(1.25.dp, CaGasElectricCyan.copy(alpha = 0.55f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_v2v_breakdown_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Live Verified QR Transfer Summary",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) CaGasElectricCyan else CaGasDeepBlue
            )
            Text(
                text = "$fromVehicleName → $toVehicleName (Calculated strictly from verified QR scans)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BreakdownMetricPill("Full Transferred", "${breakdown.totalFullTransferred}", CaGasSuccess, Modifier.weight(1f))
                BreakdownMetricPill("Empty Transferred", "${breakdown.totalEmptyTransferred}", CaGasPrimaryBlue, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BreakdownMetricPill("Extra Full", "${breakdown.extraFull}", CaGasElectricCyan, Modifier.weight(1f))
                BreakdownMetricPill("Extra Empty", "${breakdown.extraEmpty}", CaGasWarning, Modifier.weight(1f))
            }
            if (breakdown.shortageFull > 0 || breakdown.shortageEmpty > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CaGasError.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = "Shortage", tint = CaGasError, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Shortage vs Expected: Full -${breakdown.shortageFull}, Empty -${breakdown.shortageEmpty}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CaGasError
                        )
                    }
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FROM: $fromVehicleName",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Full: ${breakdown.sourceFullBefore} → ${breakdown.sourceFullAfter}  |  Empty: ${breakdown.sourceEmptyBefore} → ${breakdown.sourceEmptyAfter}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TO: $toVehicleName",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Full: ${breakdown.destFullBefore} → ${breakdown.destFullAfter}  |  Empty: ${breakdown.destEmptyBefore} → ${breakdown.destEmptyAfter}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = accent
            )
        }
    }
}

/**
 * Live Reports & History Panel (Section 14):
 * Displays Store Full/Empty, Vehicle-wise Full/Empty, Full Store Exchange, Full Return to Store,
 * Empty Return, Pending Empty, Vehicle-to-Vehicle Transfers, Extra Full/Empty, Pending Offline
 * Queue, Product-wise & Brand-wise Stock Balances, and QR Transaction History.
 */
@Composable
internal fun SmartQrLiveReportsSection(
    cylinders: List<CylinderQrEntity>,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    ledger: List<SmartQrMovementLedgerEntity>,
    pendingFullReturns: List<SmartQrPendingFullReturnEntity>,
    pendingEmptyRecords: List<CustomerEmptyPendingRecordEntity>,
    offlineQueue: List<SmartQrOfflineQueueEntity>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val activeCylinders = cylinders.filter { it.isActive && it.replacedByQrCodeId.isBlank() }

    val storeFull = activeCylinders.count { it.locationType == CylinderLocationType.MAIN_STORE && it.fillStatus == CylinderFillStatus.FULL }
    val storeEmpty = activeCylinders.count { it.locationType == CylinderLocationType.MAIN_STORE && it.fillStatus == CylinderFillStatus.EMPTY }
    val vehicleFull = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE && it.fillStatus == CylinderFillStatus.FULL }
    val vehicleEmpty = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE && it.fillStatus == CylinderFillStatus.EMPTY }

    val fullDeliveryCount = ledger.filter { it.operationType == SmartQrMasterOperation.FULL_CYLINDER_DELIVERY.name }.sumOf { it.fullTransferredQty }
    val customerExchangeCount = ledger.filter { it.operationType == SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE.name }.sumOf { it.fullTransferredQty }
    val emptyReturnStoreConfirmedCount = ledger.filter { it.operationType == SmartQrMasterOperation.EMPTY_RETURN_STORE.name && it.status == "CONFIRMED_STORE_RECEIPT" }.sumOf { it.emptyTransferredQty }
    val fullExchangeCount = ledger.filter { it.operationType == SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE.name }.sumOf { it.fullTransferredQty }
    val fullReturnConfirmedCount = ledger.filter { it.operationType == SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE.name && it.status == "CONFIRMED" }.sumOf { it.fullTransferredQty }
    val emptyReturnCount = ledger.filter {
        it.operationType == SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION.name || it.operationType == "EMPTY_RETURN"
    }.sumOf { it.emptyTransferredQty }
    val openPendingEmptyTotal = pendingEmptyRecords.filter { it.status != "CLEARED" && it.emptyPendingQty > 0 }.sumOf { it.emptyPendingQty }
    val v2vEntries = ledger.filter { it.operationType == SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER.name }
    val totalExtraFull = v2vEntries.sumOf { it.extraFullQty }
    val totalExtraEmpty = v2vEntries.sumOf { it.extraEmptyQty }
    val supplierEmptyReturnCount = ledger.filter { it.operationType == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.name }.sumOf { it.emptyTransferredQty }
    val supplierReplacementCount = ledger.count { it.operationType == SmartQrMasterOperation.SUPPLIER_REPLACEMENT.name }
    val customerReplacementCount = ledger.count { it.operationType == SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.name }
    val pendingOfflineCount = offlineQueue.count { it.syncStatus == "QUEUED" }
    val conflictOfflineCount = offlineQueue.count { it.syncStatus == "CONFLICT" }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_live_reports_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Stock & Operations KPI Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isDark) ObsidianElevated else Color.White,
            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.25f)),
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
                    Icon(Icons.Default.Assessment, contentDescription = "Live Reports", tint = CaGasPrimaryBlue)
                    Text(
                        text = "Live Smart QR Stock & Transfer Report",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Store Full", "$storeFull", CaGasSuccess, Modifier.weight(1f))
                    BreakdownMetricPill("Store Empty", "$storeEmpty", CaGasPrimaryBlue, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Vehicle Full", "$vehicleFull", CaGasElectricCyan, Modifier.weight(1f))
                    BreakdownMetricPill("Vehicle Empty", "$vehicleEmpty", CaGasWarning, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Full Deliveries", "$fullDeliveryCount", CaGasPrimaryBlue, Modifier.weight(1f))
                    BreakdownMetricPill("Cust. Exchanges", "$customerExchangeCount", CaGasSuccess, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Empty → Store", "$emptyReturnStoreConfirmedCount", CaGasDeepBlue, Modifier.weight(1f))
                    BreakdownMetricPill("Empty Pickups", "$emptyReturnCount", CaGasWarning, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Full Store Exchange", "$fullExchangeCount", CaGasPrimaryBlue, Modifier.weight(1f))
                    BreakdownMetricPill("Full Return (Pend)", "$fullReturnConfirmedCount (${pendingFullReturns.size})", CaGasDeepBlue, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Pending Empty", "$openPendingEmptyTotal", CaGasWarning, Modifier.weight(1f))
                    BreakdownMetricPill("V2V Transfers", "${v2vEntries.size}", CaGasPrimaryBlue, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Supplier Returns", "$supplierEmptyReturnCount", CaGasDeepBlue, Modifier.weight(1f))
                    BreakdownMetricPill("Supplier Replaces", "$supplierReplacementCount", CaGasPrimaryBlue, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Customer Replaces", "$customerReplacementCount", CaGasSuccess, Modifier.weight(1f))
                    BreakdownMetricPill("Offline / Conflict", "$pendingOfflineCount / $conflictOfflineCount", if (conflictOfflineCount > 0) CaGasError else CaGasWarning, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreakdownMetricPill("Extra Full / Empty", "$totalExtraFull / $totalExtraEmpty", CaGasElectricCyan, Modifier.weight(1f))
                }
            }
        }

        // 2. Vehicle-wise Full & Empty Stock
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isDark) ObsidianElevated else Color.White,
            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Vehicle-Wise Live Stock",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                vehicles.filter { it.isActive }.forEach { v ->
                    val vFull = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE && it.vehicleId == v.id && it.fillStatus == CylinderFillStatus.FULL }
                    val vEmpty = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE && it.vehicleId == v.id && it.fillStatus == CylinderFillStatus.EMPTY }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(v.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text("Full: $vFull  •  Empty: $vEmpty", style = MaterialTheme.typography.bodySmall, color = CaGasPrimaryBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 3. Product-wise & Brand-wise Stock Balances (LPG Arab Gas vs Emirates Gas, Industrial, MCG, NCC)
        val groupedByProductBrand = activeCylinders.groupBy {
            "${it.productName} (${it.companyName.ifBlank { "C&A GAS" }})"
        }.toList().sortedBy { it.first }
        if (groupedByProductBrand.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) ObsidianElevated else Color.White,
                border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Product-Wise & Brand-Wise Balances (${products.size} Catalog Products)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    groupedByProductBrand.take(20).forEach { (label, list) ->
                        val f = list.count { it.fillStatus == CylinderFillStatus.FULL }
                        val e = list.count { it.fillStatus == CylinderFillStatus.EMPTY }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "F:$f  E:$e",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CaGasSuccess
                            )
                        }
                    }
                }
            }
        }

        // 4. Recent QR Transaction & Vehicle Transfer Audit History
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isDark) ObsidianElevated else Color.White,
            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.2f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_transaction_history_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = "History", tint = CaGasPrimaryBlue, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Smart QR Transaction History (${ledger.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (ledger.isEmpty()) {
                    Text(
                        text = "No Smart QR transactions recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ledger.take(15).forEach { row ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = if (isDark) ObsidianSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = row.transactionId,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = CaGasPrimaryBlue
                                )
                                Text(
                                    text = row.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (row.status == "PENDING_STORE_CONFIRM") CaGasWarning else CaGasSuccess
                                )
                            }
                            Text(
                                text = "${row.operationType.replace("_", " ")} • ${row.productSummary} (${row.brandSummary})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Full: ${row.fullTransferredQty} (Extra ${row.extraFullQty}) • Empty: ${row.emptyTransferredQty} (Extra ${row.extraEmptyQty}) • By ${row.staffName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (row.fromVehicleName.isNotBlank() || row.toVehicleName.isNotBlank()) {
                                Text(
                                    text = "${row.fromVehicleName.ifBlank { row.fromLocationType }} → ${row.toVehicleName.ifBlank { row.toLocationType }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CaGasElectricCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
