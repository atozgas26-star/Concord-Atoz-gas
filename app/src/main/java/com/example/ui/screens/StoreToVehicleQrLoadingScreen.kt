package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StaffQrBatchEntryEntity
import com.example.data.local.StaffQrOperationType
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.OperationResult
import com.example.data.model.StoreStockRow
import com.example.data.model.UserRole
import com.example.data.model.VehicleOverview
import com.example.data.repository.QrMovementValidation
import com.example.data.repository.QrSupplyChainCoordinator
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.theme.CaGasBorderSubtle
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasElectricCyanSoft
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
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ScannedStoreLoadItem(
    val qrCodeId: String,
    val productName: String,
    val brandName: String,
    val fillStatus: CylinderFillStatus
)

/**
 * C&A GAS Premium Brand Update V1 — **Store to Vehicle QR Loading** Screen.
 *
 * Strict Role-Based Access Control:
 * - **Admin**: QR Loading Scan + Manual Stock Entry + ALL Vehicles access + ALL Vehicles Loading History.
 * - **Staff**: QR Loading Scan ONLY (zero Manual Entry) + ASSIGNED VEHICLE ONLY + OWN ASSIGNED VEHICLE History ONLY.
 * - **Owner / Supervisor**: Strictly View-Only (All Vehicles stock & loading history monitoring).
 */
@Composable
fun StoreToVehicleQrLoadingScreen(
    actor: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    allVehicles: List<VehicleEntity>,
    vehicleOverviews: List<VehicleOverview>,
    storeRows: List<StoreStockRow>,
    products: List<ProductEntity>,
    allLoadingBatches: List<StaffQrBatchEntryEntity>,
    businessDate: String,
    onValidateQr: suspend (
        rawQr: String,
        targetVehicleId: Long,
        expectedCondition: CylinderFillStatus?,
        alreadyScannedQrs: Set<String>
    ) -> QrMovementValidation,
    onCommitQrLoading: suspend (
        targetVehicleId: Long,
        qrCodes: List<String>,
        expectedCondition: CylinderFillStatus?,
        notes: String
    ) -> OperationResult,
    onCommitAdminManualLoading: suspend (
        targetVehicleId: Long,
        productId: Long,
        condition: CylinderFillStatus,
        quantity: Int,
        brandName: String,
        notes: String
    ) -> OperationResult,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    val isAdmin = actor.role == UserRole.ADMIN
    val isStaff = actor.role == UserRole.STAFF
    val isReadOnly = actor.role.isReadOnlyRole || actor.role == UserRole.GUEST

    // Strict RBAC vehicle scope
    val accessibleVehicles = remember(allVehicles, actor.role, assignedVehicle?.id) {
        val active = allVehicles.filter { it.isActive }
        when (actor.role) {
            UserRole.ADMIN, UserRole.OWNER_VIEW, UserRole.SUPERVISOR -> active
            UserRole.STAFF -> assignedVehicle?.let { listOf(it) } ?: emptyList()
            UserRole.GUEST -> emptyList()
        }
    }

    var selectedVehicleId by remember(accessibleVehicles, assignedVehicle?.id) {
        mutableStateOf(
            if (isStaff) assignedVehicle?.id
            else accessibleVehicles.firstOrNull()?.id
        )
    }
    val effectiveVehicle = remember(accessibleVehicles, selectedVehicleId, assignedVehicle, isStaff) {
        if (isStaff) assignedVehicle
        else accessibleVehicles.firstOrNull { it.id == selectedVehicleId } ?: accessibleVehicles.firstOrNull()
    }
    val effectiveOverview = remember(vehicleOverviews, effectiveVehicle?.id) {
        effectiveVehicle?.let { v -> vehicleOverviews.firstOrNull { it.vehicle.id == v.id } }
    }

    // Strict RBAC Loading History scope
    val scopedLoadingHistory = remember(allLoadingBatches, actor.role, assignedVehicle?.id) {
        val loadingOnly = allLoadingBatches
            .filter { it.operationType == StaffQrOperationType.VEHICLE_LOADING.name }
            .sortedByDescending { it.timestampMs }
        when (actor.role) {
            UserRole.ADMIN, UserRole.OWNER_VIEW, UserRole.SUPERVISOR -> loadingOnly
            UserRole.STAFF -> assignedVehicle?.let { v -> loadingOnly.filter { it.vehicleId == v.id } } ?: emptyList()
            UserRole.GUEST -> emptyList()
        }
    }

    // Tabs: 0 = QR Loading Scan, 1 = Manual Entry (ADMIN ONLY), 2 = Loading History
    var activeTab by remember(isReadOnly) { mutableIntStateOf(if (isReadOnly) 2 else 0) }
    var historyVehicleFilterId by remember { mutableStateOf<Long?>(null) }

    // QR Loading state
    var conditionFilter by remember { mutableStateOf<CylinderFillStatus?>(null) }
    var cameraActive by remember { mutableStateOf(true) }
    var manualQrInput by remember { mutableStateOf("") }
    var scannedItems by remember { mutableStateOf<List<ScannedStoreLoadItem>>(emptyList()) }
    var qrNotes by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    // Admin Manual Entry state
    val cylinderProducts = remember(products) { products.filter { it.isActive } }
    var selectedManualProductId by remember(cylinderProducts) {
        mutableStateOf(cylinderProducts.firstOrNull()?.id)
    }
    var manualCondition by remember { mutableStateOf(CylinderFillStatus.FULL) }
    var manualQtyText by remember { mutableStateOf("1") }
    var manualBrand by remember { mutableStateOf("Arab Gas") }
    var manualNotes by remember { mutableStateOf("") }

    val fullScannedCount = scannedItems.count { it.fillStatus == CylinderFillStatus.FULL }
    val emptyScannedCount = scannedItems.count { it.fillStatus == CylinderFillStatus.EMPTY }
    val storeTotalFull = remember(storeRows) { storeRows.sumOf { it.storeFullBalance } }
    val storeTotalEmpty = remember(storeRows) { storeRows.sumOf { it.storeEmptyBalance } }

    fun handleQrScan(rawCode: String) {
        val vehicle = effectiveVehicle
        if (vehicle == null) {
            statusBanner = false to "No assigned vehicle available for loading."
            return
        }
        if (isReadOnly) {
            statusBanner = false to "Read-only accounts cannot scan cylinders for loading."
            return
        }
        scope.launch {
            val existingSet = scannedItems.map { it.qrCodeId }.toSet()
            val check = onValidateQr(rawCode, vehicle.id, conditionFilter, existingSet)
            if (check.accepted && check.cylinder != null) {
                val cyl: CylinderQrEntity = check.cylinder
                scannedItems = scannedItems + ScannedStoreLoadItem(
                    qrCodeId = check.qrCodeId,
                    productName = cyl.productName,
                    brandName = cyl.companyName.ifBlank { "C&A GAS" },
                    fillStatus = cyl.fillStatus
                )
                manualQrInput = ""
                statusBanner = true to check.message
            } else {
                statusBanner = false to check.message
            }
        }
    }

    Scaffold(
        containerColor = if (isDark) ObsidianMidnight else CaGasLightBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(CaGasDeepBlue, CaGasPrimaryBlue, CaGasElectricCyan)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("s2v_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = CaGasPureWhite
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "STORE → VEHICLE LOADING",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = CaGasPureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isAdmin -> "Admin Full Access • QR & Manual • All Vehicles"
                                    isStaff -> "Staff QR Only • ${assignedVehicle?.name ?: "No Assigned Vehicle"}"
                                    else -> "${actor.role.displayLabel} • View-Only Monitoring"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = CaGasPureWhite.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CaGasPureWhite.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, CaGasPureWhite.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (isAdmin) "ADMIN" else if (isStaff) "QR ONLY" else "VIEW",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CaGasPureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .testTag("s2v_loading_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Store vs Vehicle Stock Summary Strip
            item(key = "s2v_stock_overview_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDark) ObsidianSurface else CaGasPureWhite,
                    border = BorderStroke(1.dp, if (isDark) ObsidianBorder else CaGasBorderSubtle),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = "MAIN STORE vs VEHICLE STOCK",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) CaGasElectricCyan else CaGasDeepBlue
                            )
                            Text(
                                text = businessDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = CaGasTextSecondary,
                                fontFamily = JetBrainsMono
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StockSummaryMiniCard(
                                label = "MAIN STORE",
                                fullCount = storeTotalFull,
                                emptyCount = storeTotalEmpty,
                                accentColor = CaGasPrimaryBlue,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                            StockSummaryMiniCard(
                                label = effectiveVehicle?.name ?: "NO VEHICLE",
                                fullCount = effectiveOverview?.totalFullBalance ?: 0,
                                emptyCount = effectiveOverview?.totalEmptyBalance ?: 0,
                                accentColor = CaGasElectricCyan,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Role-Scoped Vehicle Selector (Admin: All Vehicles • Staff: Locked to Assigned Vehicle Only)
            item(key = "s2v_vehicle_access_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDark) ObsidianSurface else CaGasPureWhite,
                    border = BorderStroke(
                        1.dp,
                        if (isStaff) CaGasElectricCyan.copy(alpha = 0.55f) else CaGasPrimaryBlue.copy(alpha = 0.35f)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isStaff) Icons.Default.Lock else Icons.Default.LocalShipping,
                                contentDescription = null,
                                tint = if (isStaff) CaGasElectricCyan else CaGasPrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isStaff) "ASSIGNED VEHICLE ONLY (LOCKED)" else "SELECT DESTINATION VEHICLE (ALL VEHICLES)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) CaGasPureWhite else CaGasTextPrimary
                            )
                        }
                        if (isStaff) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDark) ObsidianElevated else CaGasElectricCyanSoft,
                                border = BorderStroke(1.dp, CaGasElectricCyan.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("s2v_assigned_vehicle_locked_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = assignedVehicle?.name ?: "No Vehicle Assigned",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDark) CaGasPureWhite else CaGasDeepBlue
                                        )
                                        Text(
                                            text = "Staff access restricted strictly to assigned vehicle",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDark) CaGasPureWhite.copy(alpha = 0.78f) else CaGasTextSecondary
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = CaGasPrimaryBlue
                                    ) {
                                        Text(
                                            text = "ASSIGNED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CaGasPureWhite,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                accessibleVehicles.forEach { v ->
                                    val ov = vehicleOverviews.firstOrNull { it.vehicle.id == v.id }
                                    val isSel = effectiveVehicle?.id == v.id
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { selectedVehicleId = v.id },
                                        label = {
                                            Text(
                                                text = if (ov != null) "${v.name} (${ov.totalFullBalance}F/${ov.totalEmptyBalance}E)" else v.name,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CaGasPrimaryBlue,
                                            selectedLabelColor = CaGasPureWhite
                                        ),
                                        modifier = Modifier.testTag("s2v_vehicle_chip_${v.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Mode Switcher (Admin: QR Scan + Manual Entry + History • Staff: QR Scan + History ONLY)
            item(key = "s2v_mode_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isReadOnly) {
                        FilterChip(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            leadingIcon = { Icon(Icons.Default.QrCodeScanner, null, Modifier.size(16.dp)) },
                            label = { Text("QR Loading Scan", fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaGasPrimaryBlue,
                                selectedLabelColor = CaGasPureWhite,
                                selectedLeadingIconColor = CaGasPureWhite
                            ),
                            modifier = Modifier.testTag("s2v_tab_qr_scan")
                        )
                    }
                    if (isAdmin) {
                        FilterChip(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            leadingIcon = { Icon(Icons.Default.EditNote, null, Modifier.size(16.dp)) },
                            label = { Text("Manual Entry (Admin)", fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaGasDeepBlue,
                                selectedLabelColor = CaGasPureWhite,
                                selectedLeadingIconColor = CaGasElectricCyan
                            ),
                            modifier = Modifier.testTag("s2v_tab_manual")
                        )
                    }
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        leadingIcon = { Icon(Icons.Default.History, null, Modifier.size(16.dp)) },
                        label = {
                            Text(
                                text = if (isStaff) "My Loading History (${scopedLoadingHistory.size})"
                                else "All Loading History (${scopedLoadingHistory.size})",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CaGasPrimaryBlue,
                            selectedLabelColor = CaGasPureWhite,
                            selectedLeadingIconColor = CaGasPureWhite
                        ),
                        modifier = Modifier.testTag("s2v_tab_history")
                    )
                }
            }

            // 4. Status Feedback Banner
            if (statusBanner != null) {
                item(key = "s2v_feedback_banner") {
                    val (ok, msg) = statusBanner!!
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (ok) CaGasSuccessSoft else CaGasErrorSoft,
                        border = BorderStroke(1.dp, if (ok) CaGasSuccess else CaGasError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("s2v_status_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (ok) CaGasSuccess else CaGasError,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (ok) CaGasDeepBlue else CaGasError
                            )
                        }
                    }
                }
            }

            // 5. Tab Content
            when (activeTab) {
                0 -> {
                    // QR LOADING SCANNER TAB (Admin & Staff)
                    item(key = "s2v_qr_condition_pills") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDark) ObsidianSurface else CaGasPureWhite,
                            border = BorderStroke(1.dp, if (isDark) ObsidianBorder else CaGasBorderSubtle),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "CYLINDER CONDITION FILTER",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) CaGasElectricCyan else CaGasDeepBlue
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = conditionFilter == null,
                                        onClick = { conditionFilter = null },
                                        label = { Text("Auto (Full & Empty)", fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CaGasPrimaryBlue,
                                            selectedLabelColor = CaGasPureWhite
                                        ),
                                        modifier = Modifier.testTag("s2v_filter_auto")
                                    )
                                    FilterChip(
                                        selected = conditionFilter == CylinderFillStatus.FULL,
                                        onClick = { conditionFilter = CylinderFillStatus.FULL },
                                        label = { Text("FULL", fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CaGasSuccess,
                                            selectedLabelColor = CaGasPureWhite
                                        ),
                                        modifier = Modifier.testTag("s2v_filter_full")
                                    )
                                    FilterChip(
                                        selected = conditionFilter == CylinderFillStatus.EMPTY,
                                        onClick = { conditionFilter = CylinderFillStatus.EMPTY },
                                        label = { Text("EMPTY", fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CaGasWarning,
                                            selectedLabelColor = CaGasDeepBlue
                                        ),
                                        modifier = Modifier.testTag("s2v_filter_empty")
                                    )
                                }

                                LiveQrCameraScannerBox(
                                    accentColor = CaGasPrimaryBlue,
                                    isScanningActive = cameraActive,
                                    onQrCodeDetected = { raw -> handleQrScan(raw) },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualQrInput,
                                        onValueChange = { manualQrInput = it },
                                        label = { Text("Scan / Barcode Reader QR ID") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("s2v_qr_input_field")
                                    )
                                    Button(
                                        onClick = {
                                            if (manualQrInput.isNotBlank()) handleQrScan(manualQrInput)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 52.dp)
                                            .testTag("s2v_qr_add_button")
                                    ) {
                                        Text("ADD", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }

                    // Scanned Batch Preview Card
                    item(key = "s2v_scanned_preview_card") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDark) ObsidianSurface else CaGasPureWhite,
                            border = BorderStroke(1.dp, if (isDark) ObsidianBorder else CaGasBorderSubtle),
                            shadowElevation = 3.dp,
                            modifier = Modifier.fillMaxWidth()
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
                                    Text(
                                        text = "SCANNED BATCH (${scannedItems.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) CaGasPureWhite else CaGasDeepBlue
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ConditionCountPill("FULL: $fullScannedCount", CaGasSuccess, CaGasSuccessSoft)
                                        ConditionCountPill("EMPTY: $emptyScannedCount", CaGasWarning, CaGasWarningSoft)
                                    }
                                }

                                if (scannedItems.isEmpty()) {
                                    Text(
                                        text = "Scan Store cylinder QR codes to load onto ${effectiveVehicle?.name ?: "vehicle"}. Full and Empty stocks are deducted and tracked separately.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CaGasTextSecondary
                                    )
                                } else {
                                    scannedItems.forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isDark) ObsidianElevated else CaGasLightBg)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.qrCodeId,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDark) CaGasPureWhite else CaGasDeepBlue
                                                )
                                                Text(
                                                    text = "${item.productName} • ${item.brandName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CaGasTextSecondary
                                                )
                                            }
                                            ConditionCountPill(
                                                text = item.fillStatus.label,
                                                fg = if (item.fillStatus == CylinderFillStatus.FULL) CaGasSuccess else CaGasWarning,
                                                bg = if (item.fillStatus == CylinderFillStatus.FULL) CaGasSuccessSoft else CaGasWarningSoft
                                            )
                                            IconButton(
                                                onClick = { scannedItems = scannedItems.filterNot { it.qrCodeId == item.qrCodeId } }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove scanned QR",
                                                    tint = CaGasError,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = qrNotes,
                                    onValueChange = { qrNotes = it },
                                    label = { Text("Loading Notes (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        val vehicle = effectiveVehicle ?: return@Button
                                        isSubmitting = true
                                        scope.launch {
                                            val res = onCommitQrLoading(
                                                vehicle.id,
                                                scannedItems.map { it.qrCodeId },
                                                conditionFilter,
                                                qrNotes
                                            )
                                            isSubmitting = false
                                            when (res) {
                                                is OperationResult.Success -> {
                                                    statusBanner = true to res.message
                                                    scannedItems = emptyList()
                                                    qrNotes = ""
                                                }
                                                is OperationResult.ValidationError -> statusBanner = false to res.message
                                                is OperationResult.InsufficientStock -> statusBanner = false to res.message
                                            }
                                        }
                                    },
                                    enabled = !isSubmitting && scannedItems.isNotEmpty() && effectiveVehicle != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("s2v_confirm_qr_load_button")
                                ) {
                                    Icon(Icons.Default.VerifiedUser, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isSubmitting) "SAVING LOAD..." else "CONFIRM STORE → VEHICLE LOAD (${scannedItems.size})",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // ADMIN-ONLY MANUAL STOCK ENTRY TAB (Strictly never reachable by Staff)
                    if (isAdmin) {
                        item(key = "s2v_admin_manual_card") {
                            val selectedProduct = cylinderProducts.firstOrNull { it.id == selectedManualProductId }
                                ?: cylinderProducts.firstOrNull()
                            val storeRow = selectedProduct?.let { p -> storeRows.firstOrNull { it.product.id == p.id } }
                            val availFull = storeRow?.storeFullBalance ?: 0
                            val availEmpty = storeRow?.storeEmptyBalance ?: 0

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isDark) ObsidianSurface else CaGasPureWhite,
                                border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.35f)),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("s2v_admin_manual_panel")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "ADMIN MANUAL STORE → VEHICLE ENTRY",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CaGasPrimaryBlue
                                    )
                                    Text(
                                        text = "Audited Admin-only entry. Deducts Main Store stock and adds to ${effectiveVehicle?.name ?: "selected vehicle"} without allowing negative stock.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CaGasTextSecondary
                                    )

                                    Text("Select Gas Product", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        cylinderProducts.forEach { prod ->
                                            FilterChip(
                                                selected = selectedProduct?.id == prod.id,
                                                onClick = { selectedManualProductId = prod.id },
                                                label = { Text(prod.name, fontWeight = FontWeight.SemiBold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = CaGasPrimaryBlue,
                                                    selectedLabelColor = CaGasPureWhite
                                                )
                                            )
                                        }
                                    }

                                    Text("Stock Type (Separate Full & Empty)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = manualCondition == CylinderFillStatus.FULL,
                                            onClick = { manualCondition = CylinderFillStatus.FULL },
                                            label = { Text("FULL (Store Avail: $availFull)", fontWeight = FontWeight.Bold) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = CaGasSuccess,
                                                selectedLabelColor = CaGasPureWhite
                                            ),
                                            modifier = Modifier.testTag("s2v_manual_full_chip")
                                        )
                                        FilterChip(
                                            selected = manualCondition == CylinderFillStatus.EMPTY,
                                            onClick = { manualCondition = CylinderFillStatus.EMPTY },
                                            label = { Text("EMPTY (Store Avail: $availEmpty)", fontWeight = FontWeight.Bold) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = CaGasWarning,
                                                selectedLabelColor = CaGasDeepBlue
                                            ),
                                            modifier = Modifier.testTag("s2v_manual_empty_chip")
                                        )
                                    }

                                    Text("Brand", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Arab Gas", "Emirates Gas", "C&A GAS").forEach { brand ->
                                            FilterChip(
                                                selected = manualBrand == brand,
                                                onClick = { manualBrand = brand },
                                                label = { Text(brand, fontWeight = FontWeight.SemiBold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = CaGasDeepBlue,
                                                    selectedLabelColor = CaGasPureWhite
                                                )
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = manualQtyText,
                                        onValueChange = { manualQtyText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Quantity") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("s2v_manual_qty_input")
                                    )

                                    OutlinedTextField(
                                        value = manualNotes,
                                        onValueChange = { manualNotes = it },
                                        label = { Text("Audit Reason / Notes") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {
                                            val vehicle = effectiveVehicle ?: return@Button
                                            val prod = selectedProduct ?: return@Button
                                            val qty = manualQtyText.toIntOrNull() ?: 0
                                            isSubmitting = true
                                            scope.launch {
                                                val res = onCommitAdminManualLoading(
                                                    vehicle.id,
                                                    prod.id,
                                                    manualCondition,
                                                    qty,
                                                    manualBrand,
                                                    manualNotes
                                                )
                                                isSubmitting = false
                                                when (res) {
                                                    is OperationResult.Success -> {
                                                        statusBanner = true to res.message
                                                        manualQtyText = "1"
                                                        manualNotes = ""
                                                    }
                                                    is OperationResult.ValidationError -> statusBanner = false to res.message
                                                    is OperationResult.InsufficientStock -> statusBanner = false to res.message
                                                }
                                            }
                                        },
                                        enabled = !isSubmitting && effectiveVehicle != null && selectedProduct != null && (manualQtyText.toIntOrNull() ?: 0) > 0,
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("s2v_confirm_manual_load_button")
                                    ) {
                                        Text(
                                            text = if (isSubmitting) "SAVING..." else "SAVE ADMIN MANUAL LOADING",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // LOADING HISTORY TAB (Admin: All Vehicles + Filter • Staff: Own Assigned Vehicle ONLY)
                    if (!isStaff && accessibleVehicles.size > 1) {
                        item(key = "s2v_history_filter_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = historyVehicleFilterId == null,
                                    onClick = { historyVehicleFilterId = null },
                                    label = { Text("All Vehicles (${scopedLoadingHistory.size})", fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CaGasPrimaryBlue,
                                        selectedLabelColor = CaGasPureWhite
                                    )
                                )
                                accessibleVehicles.forEach { v ->
                                    val count = scopedLoadingHistory.count { it.vehicleId == v.id }
                                    FilterChip(
                                        selected = historyVehicleFilterId == v.id,
                                        onClick = { historyVehicleFilterId = v.id },
                                        label = { Text("${v.name} ($count)", fontWeight = FontWeight.SemiBold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CaGasDeepBlue,
                                            selectedLabelColor = CaGasPureWhite
                                        )
                                    )
                                }
                            }
                        }
                    }

                    val displayedHistory = if (isStaff || historyVehicleFilterId == null) {
                        scopedLoadingHistory
                    } else {
                        scopedLoadingHistory.filter { it.vehicleId == historyVehicleFilterId }
                    }

                    if (displayedHistory.isEmpty()) {
                        item(key = "s2v_history_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) ObsidianSurface else CaGasPureWhite,
                                border = BorderStroke(1.dp, if (isDark) ObsidianBorder else CaGasBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.History, null, tint = CaGasPrimaryBlue, modifier = Modifier.size(32.dp))
                                    Text(
                                        text = if (isStaff) "No loading history yet for ${assignedVehicle?.name ?: "your vehicle"}."
                                        else "No Store → Vehicle loading records found.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CaGasTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedHistory, key = { "s2v_hist_${it.batchKey}" }) { batch ->
                            val isManual = batch.notes.contains("MANUAL", ignoreCase = true)
                            val timeFmt = remember { SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US) }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) ObsidianSurface else CaGasPureWhite,
                                border = BorderStroke(1.dp, if (isDark) ObsidianBorder else CaGasBorderSubtle),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("s2v_history_item_${batch.batchKey}")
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
                                        Text(
                                            text = batch.vehicleName.ifBlank { "Vehicle" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDark) CaGasPureWhite else CaGasDeepBlue
                                        )
                                        ConditionCountPill(
                                            text = if (isManual) "MANUAL • ${batch.totalQuantity}" else "QR LOAD • ${batch.totalQuantity}",
                                            fg = if (isManual) CaGasWarning else CaGasPrimaryBlue,
                                            bg = if (isManual) CaGasWarningSoft else CaGasPrimarySoft
                                        )
                                    }
                                    Text(
                                        text = batch.itemsSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDark) CaGasPureWhite.copy(alpha = 0.9f) else CaGasTextPrimary
                                    )
                                    Text(
                                        text = "By ${batch.staffName} • ${timeFmt.format(Date(batch.timestampMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CaGasTextSecondary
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

@Composable
private fun StockSummaryMiniCard(
    label: String,
    fullCount: Int,
    emptyCount: Int,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianElevated else CaGasLightBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) CaGasElectricCyan else CaGasDeepBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("FULL", style = MaterialTheme.typography.labelSmall, color = CaGasSuccess, fontSize = 10.sp)
                    Text(
                        text = "$fullCount",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) CaGasPureWhite else CaGasDeepBlue
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("EMPTY", style = MaterialTheme.typography.labelSmall, color = CaGasWarning, fontSize = 10.sp)
                    Text(
                        text = "$emptyCount",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) CaGasPureWhite else CaGasDeepBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun ConditionCountPill(
    text: String,
    fg: Color,
    bg: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
