package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleClosingVerificationEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderLocationType
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.VehicleClosingStatus
import com.example.data.repository.SecurityDashboardFilter
import com.example.data.repository.SecurityDashboardMetrics
import com.example.ui.theme.CaGasBorderSubtle
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasErrorSoft
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPrimarySoft
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasSuccessSoft
import com.example.ui.theme.CaGasTextPrimary
import com.example.ui.theme.CaGasTextSecondary
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.CaGasWarningSoft
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface

/**
 * C&A GAS – SMART QR ANTI-THEFT & CYLINDER ACCOUNTABILITY SYSTEM V1 (Section 13)
 *
 * Renders the 10 mandatory Admin Security Dashboard KPI cards directly inside the existing
 * Admin Dashboard with interactive filters by Date, Staff, Vehicle, Product, and Brand.
 */
@Composable
fun AntiTheftSecurityDashboardCard(
    selectedDate: String,
    cylinders: List<CylinderQrEntity>,
    pendingEmptyRecords: List<CustomerEmptyPendingRecordEntity>,
    alerts: List<AntiTheftSecurityAlertEntity>,
    closingChecks: List<VehicleClosingVerificationEntity>,
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    onOpenSecurityCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var filterBySelectedDate by remember { mutableStateOf(false) }
    var selectedStaffId by remember { mutableStateOf<Long?>(null) }
    var selectedVehicleId by remember { mutableStateOf<Long?>(null) }
    var selectedProductId by remember { mutableStateOf<Long?>(null) }
    var selectedBrand by remember { mutableStateOf<String?>(null) }

    val availableBrands = remember(cylinders) {
        (listOf("Arab Gas", "Emirates Gas", "C&A GAS") + cylinders.map { it.companyName })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    val metrics = remember(
        cylinders, pendingEmptyRecords, alerts, closingChecks,
        filterBySelectedDate, selectedDate, selectedStaffId, selectedVehicleId, selectedProductId, selectedBrand
    ) {
        val filter = SecurityDashboardFilter(
            businessDate = if (filterBySelectedDate) selectedDate else null,
            staffId = selectedStaffId,
            vehicleId = selectedVehicleId,
            productId = selectedProductId,
            brandName = selectedBrand
        )
        computeMetricsLocally(cylinders, pendingEmptyRecords, alerts, closingChecks, filter)
    }

    val cardBg = if (isDark) ObsidianSurface else CaGasPureWhite
    val borderCol = if (isDark) ObsidianBorder else CaGasBorderSubtle
    val primaryText = if (isDark) Color.White else CaGasTextPrimary
    val secondaryText = if (isDark) Color(0xFFA7C1DB) else CaGasTextSecondary

    val unresolvedCriticalCount = metrics.missingUnreconciledCylinders +
        metrics.wrongQrScanAttempts +
        metrics.duplicateQrAttempts +
        metrics.unauthorizedMovementAttempts +
        metrics.vehicleStockDifferences

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_anti_theft_security_dashboard"),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderCol),
        shadowElevation = if (isDark) 2.dp else 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Banner
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(listOf(CaGasDeepBlue, CaGasPrimaryBlue, CaGasElectricCyan))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Anti-Theft Security",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "ANTI-THEFT SECURITY V1",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                        Text(
                            text = "Cylinder Accountability & Live Block Monitor",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (unresolvedCriticalCount > 0) CaGasErrorSoft else CaGasSuccessSoft
                ) {
                    Text(
                        text = if (unresolvedCriticalCount > 0) "$unresolvedCriticalCount Flags" else "Protected",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (unresolvedCriticalCount > 0) CaGasError else CaGasSuccess,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Filter Bar: Date, Staff, Vehicle, Product, Brand
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("anti_theft_filter_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterBySelectedDate,
                    onClick = { filterBySelectedDate = !filterBySelectedDate },
                    label = { Text(if (filterBySelectedDate) "Date: $selectedDate" else "All Dates", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anti_theft_filter_date"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CaGasPrimaryBlue,
                        selectedLabelColor = Color.White
                    )
                )

                // Cycle Staff filter
                val currentStaffLabel = staffUsers.firstOrNull { it.id == selectedStaffId }?.displayName ?: "All Staff"
                FilterChip(
                    selected = selectedStaffId != null,
                    onClick = {
                        selectedStaffId = cycleIdFilter(selectedStaffId, staffUsers.map { it.id })
                    },
                    label = { Text("Staff: $currentStaffLabel", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anti_theft_filter_staff")
                )

                // Cycle Vehicle filter
                val currentVehicleLabel = vehicles.firstOrNull { it.id == selectedVehicleId }?.name ?: "All Vehicles"
                FilterChip(
                    selected = selectedVehicleId != null,
                    onClick = {
                        selectedVehicleId = cycleIdFilter(selectedVehicleId, vehicles.map { it.id })
                    },
                    label = { Text("Vehicle: $currentVehicleLabel", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anti_theft_filter_vehicle")
                )

                // Cycle Product filter
                val currentProdLabel = products.firstOrNull { it.id == selectedProductId }?.name ?: "All Products"
                FilterChip(
                    selected = selectedProductId != null,
                    onClick = {
                        selectedProductId = cycleIdFilter(selectedProductId, products.map { it.id })
                    },
                    label = { Text("Product: $currentProdLabel", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anti_theft_filter_product")
                )

                // Cycle Brand filter
                FilterChip(
                    selected = selectedBrand != null,
                    onClick = {
                        val idx = availableBrands.indexOf(selectedBrand)
                        selectedBrand = if (idx < 0) availableBrands.firstOrNull()
                        else if (idx + 1 < availableBrands.size) availableBrands[idx + 1]
                        else null
                    },
                    label = { Text("Brand: ${selectedBrand ?: "All"}", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anti_theft_filter_brand")
                )
            }

            // 10 Mandatory Security Cards in 5 clean 2-column rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecurityMetricTile(
                        title = "Total Cylinders",
                        value = metrics.totalCylinders.toString(),
                        icon = Icons.Filled.QrCode2,
                        accent = CaGasPrimaryBlue,
                        modifier = Modifier.weight(1f).testTag("sec_card_total_cylinders")
                    )
                    SecurityMetricTile(
                        title = "Cylinders in Store",
                        value = metrics.cylindersInStore.toString(),
                        icon = Icons.Filled.Warehouse,
                        accent = CaGasSuccess,
                        modifier = Modifier.weight(1f).testTag("sec_card_store_cylinders")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecurityMetricTile(
                        title = "Cylinders in Vehicles",
                        value = metrics.cylindersInVehicles.toString(),
                        icon = Icons.Filled.LocalShipping,
                        accent = CaGasElectricCyan,
                        modifier = Modifier.weight(1f).testTag("sec_card_vehicle_cylinders")
                    )
                    SecurityMetricTile(
                        title = "Cylinders with Customers",
                        value = metrics.cylindersWithCustomers.toString(),
                        icon = Icons.Filled.People,
                        accent = CaGasDeepBlue,
                        modifier = Modifier.weight(1f).testTag("sec_card_customer_cylinders")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecurityMetricTile(
                        title = "Pending Empty Returns",
                        value = metrics.pendingEmptyReturns.toString(),
                        icon = Icons.Filled.PendingActions,
                        accent = CaGasWarning,
                        modifier = Modifier.weight(1f).testTag("sec_card_pending_empty")
                    )
                    SecurityMetricTile(
                        title = "Missing / Unreconciled",
                        value = metrics.missingUnreconciledCylinders.toString(),
                        icon = Icons.Filled.ReportProblem,
                        accent = if (metrics.missingUnreconciledCylinders > 0) CaGasError else CaGasSuccess,
                        modifier = Modifier.weight(1f).testTag("sec_card_missing_cylinders")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecurityMetricTile(
                        title = "Wrong QR Scan Attempts",
                        value = metrics.wrongQrScanAttempts.toString(),
                        icon = Icons.Filled.GppBad,
                        accent = if (metrics.wrongQrScanAttempts > 0) CaGasError else CaGasPrimaryBlue,
                        modifier = Modifier.weight(1f).testTag("sec_card_wrong_qr")
                    )
                    SecurityMetricTile(
                        title = "Duplicate QR Attempts",
                        value = metrics.duplicateQrAttempts.toString(),
                        icon = Icons.Filled.ContentCopy,
                        accent = if (metrics.duplicateQrAttempts > 0) CaGasWarning else CaGasPrimaryBlue,
                        modifier = Modifier.weight(1f).testTag("sec_card_duplicate_qr")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecurityMetricTile(
                        title = "Unauthorized Movements",
                        value = metrics.unauthorizedMovementAttempts.toString(),
                        icon = Icons.Filled.Block,
                        accent = if (metrics.unauthorizedMovementAttempts > 0) CaGasError else CaGasPrimaryBlue,
                        modifier = Modifier.weight(1f).testTag("sec_card_unauthorized")
                    )
                    SecurityMetricTile(
                        title = "Vehicle Stock Differences",
                        value = metrics.vehicleStockDifferences.toString(),
                        icon = Icons.Filled.Difference,
                        accent = if (metrics.vehicleStockDifferences > 0) CaGasError else CaGasSuccess,
                        modifier = Modifier.weight(1f).testTag("sec_card_vehicle_diff")
                    )
                }
            }

            Button(
                onClick = onOpenSecurityCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_anti_theft_security_center_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue)
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Open Anti-Theft Security & Reconciliation Center",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun SecurityMetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianElevated else CaGasLightBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(17.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color.White else CaGasTextPrimary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) Color(0xFFA7C1DB) else CaGasTextSecondary,
                    maxLines = 2,
                    lineHeight = 13.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun cycleIdFilter(current: Long?, allIds: List<Long>): Long? {
    if (allIds.isEmpty()) return null
    val idx = allIds.indexOf(current)
    return when {
        idx < 0 -> allIds.first()
        idx + 1 < allIds.size -> allIds[idx + 1]
        else -> null
    }
}

private fun computeMetricsLocally(
    cylinders: List<CylinderQrEntity>,
    pendingEmptyRecords: List<CustomerEmptyPendingRecordEntity>,
    alerts: List<AntiTheftSecurityAlertEntity>,
    closings: List<VehicleClosingVerificationEntity>,
    filter: SecurityDashboardFilter
): SecurityDashboardMetrics {
    val activeCylinders = cylinders.filter { c ->
        c.isActive &&
            (filter.vehicleId == null || c.vehicleId == filter.vehicleId) &&
            (filter.staffId == null || c.responsibleStaffId == filter.staffId) &&
            (filter.productId == null || c.productId == filter.productId) &&
            (filter.brandName.isNullOrBlank() || c.companyName.equals(filter.brandName, ignoreCase = true))
    }
    val filteredPending = pendingEmptyRecords.filter { p ->
        p.status != "CLEARED" &&
            p.emptyPendingQty > 0 &&
            (filter.businessDate.isNullOrBlank() || p.businessDate == filter.businessDate) &&
            (filter.staffId == null || p.staffId == filter.staffId) &&
            (filter.vehicleId == null || p.vehicleId == filter.vehicleId) &&
            (filter.productId == null || p.productId == filter.productId) &&
            (filter.brandName.isNullOrBlank() || p.brandCompany.equals(filter.brandName, ignoreCase = true))
    }
    val filteredAlerts = alerts.filter { a ->
        (filter.businessDate.isNullOrBlank() || a.businessDate == filter.businessDate) &&
            (filter.staffId == null || a.staffId == filter.staffId) &&
            (filter.vehicleId == null || a.vehicleId == filter.vehicleId) &&
            (filter.productId == null || a.productId == filter.productId) &&
            (filter.brandName.isNullOrBlank() || a.brandName.equals(filter.brandName, ignoreCase = true))
    }
    val filteredClosings = closings.filter { cl ->
        (filter.businessDate.isNullOrBlank() || cl.businessDate == filter.businessDate) &&
            (filter.staffId == null || cl.staffId == filter.staffId) &&
            (filter.vehicleId == null || cl.vehicleId == filter.vehicleId)
    }
    val unreconciledClosings = filteredClosings.filter {
        it.status == VehicleClosingStatus.PENDING_ADMIN_VERIFICATION
    }
    val missingCount = unreconciledClosings.sumOf { cl ->
        val explicitMissing = cl.missingQrIdsCsv.split(",").count { it.isNotBlank() }
        val qtyGap = kotlin.math.abs(cl.fullDifference) + kotlin.math.abs(cl.emptyDifference)
        maxOf(explicitMissing, qtyGap)
    }
    return SecurityDashboardMetrics(
        totalCylinders = activeCylinders.size,
        cylindersInStore = activeCylinders.count { it.locationType == CylinderLocationType.MAIN_STORE },
        cylindersInVehicles = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE },
        cylindersWithCustomers = activeCylinders.count {
            it.locationType == CylinderLocationType.CUSTOMER ||
                it.locationType == CylinderLocationType.PENDING_EMPTY_RETURN
        },
        pendingEmptyReturns = filteredPending.sumOf { it.emptyPendingQty },
        missingUnreconciledCylinders = missingCount,
        wrongQrScanAttempts = filteredAlerts.count { it.alertType == AntiTheftAlertType.WRONG_CYLINDER_QR },
        duplicateQrAttempts = filteredAlerts.count { it.alertType == AntiTheftAlertType.DUPLICATE_QR },
        unauthorizedMovementAttempts = filteredAlerts.count {
            it.alertType == AntiTheftAlertType.UNAUTHORIZED_VEHICLE ||
                it.alertType == AntiTheftAlertType.UNVERIFIED_DELIVERY ||
                it.alertType == AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT ||
                it.alertType == AntiTheftAlertType.UNAUTHORIZED_QR_REPLACEMENT
        },
        vehicleStockDifferences = unreconciledClosings.size
    )
}
