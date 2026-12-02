package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrScanPreviewResult
import com.example.data.model.QrStockAdjustmentMode
import com.example.data.model.UserRole
import com.example.data.repository.QrInventoryCoordinator
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.QrProductSelectorSection
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.generatePermanentQrBitmap
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SuccessDarkGreen
import com.example.ui.theme.TextSecondaryDark
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Dedicated per-category QR Scanner screen.
 * Workflow:
 *   Select Category -> Open Dedicated Scanner -> Scan Cylinder -> Verify Details & Plus/Minus/Exchange Preview -> Confirm Transaction.
 */
@Composable
fun QrDedicatedScannerScreen(
    category: QrOperationCategory,
    userRole: UserRole,
    assignedVehicle: VehicleEntity?,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    suppliers: List<SupplierEntity>,
    registeredCylinders: List<CylinderQrEntity>,
    onLookupCylinder: suspend (String) -> CylinderQrEntity?,
    onLoadCylinderHistory: suspend (String) -> List<CylinderQrScanLogEntity>,
    onGenerateNextQrId: suspend (ProductEntity) -> String,
    onPreviewScan: suspend (
        rawQrCodeId: String,
        operation: QrOperationCategory,
        selectedVehicleId: Long?,
        targetVehicleId: Long?,
        exchangeProductId: Long?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String
    ) -> Pair<QrScanPreviewResult?, String?>,
    onRegisterPermanentCylinder: (
        rawQrCodeId: String,
        companyName: String,
        productId: Long,
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String,
        onRegistered: (String) -> Unit
    ) -> Unit,
    onConfirmOperation: (
        scanSessionKey: String,
        rawQrCodeId: String,
        operation: QrOperationCategory,
        selectedVehicleId: Long?,
        targetVehicleId: Long?,
        exchangeProductId: Long?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String,
        returnedEmptyCompany: String,
        notes: String,
        onConfirmed: () -> Unit
    ) -> Unit,
    onOpenExchangeHistoryDialog: () -> Unit = {},
    onSubmitFirstTimeQrRegistration: (
        qrCodeId: String,
        productId: Long,
        brandCompany: String,
        cylinderSize: String,
        physicalLocation: CylinderLocationType,
        vehicleId: Long?,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendEmptyReturnToHold: (
        qrCodeId: String,
        vehicleId: Long?,
        customerName: String,
        fromVehicleEmptyStock: Boolean,
        notes: String,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onLinkUnlinkedCylinderQr: (
        rawQrCodeId: String,
        productId: Long,
        companyName: String,
        cylinderSize: String,
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String,
        onResult: (OperationResult) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, onRes ->
        onRes(OperationResult.ValidationError("Direct QR linking handler not connected."))
    },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isDark = LocalIsDarkTheme.current
    val accentColor = Color(category.accentHex)
    val scope = rememberCoroutineScope()

    // Dedicated Registration / Sticker Printing mode (Admin only)
    if (category == QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR) {
        AdminPermanentQrRegistryContent(
            products = products,
            vehicles = vehicles,
            registeredCylinders = registeredCylinders,
            onGenerateNextQrId = onGenerateNextQrId,
            onRegisterPermanentCylinder = onRegisterPermanentCylinder,
            onBack = onBack
        )
        return
    }

    var scannedQrId by remember(category) { mutableStateOf("") }
    var manualQrInput by remember(category) { mutableStateOf("") }
    var selectedProductIds by remember(category) { mutableStateOf<Set<Long>>(emptySet()) }
    var scanSessionKey by remember(category) { mutableStateOf(UUID.randomUUID().toString()) }
    var selectedVehicleId by remember(category, assignedVehicle) {
        mutableStateOf(if (userRole == UserRole.STAFF) assignedVehicle?.id else vehicles.firstOrNull()?.id)
    }
    var targetVehicleId by remember(category, vehicles, selectedVehicleId) {
        mutableStateOf(vehicles.firstOrNull { it.id != selectedVehicleId }?.id)
    }
    var exchangeProductId by remember(category, products) { mutableStateOf(products.firstOrNull()?.id) }
    var exchangeMode by remember(category) { mutableStateOf(CustomerChangeMode.FULL_TO_FULL) }
    var adjustmentMode by remember(category) { mutableStateOf(QrStockAdjustmentMode.FULL_IN) }
    var customerName by remember(category) { mutableStateOf("") }
    var supplierName by remember(category, suppliers) { mutableStateOf(suppliers.firstOrNull { it.isActive }?.companyName.orEmpty()) }
    var returnedEmptyCompany by remember(category) { mutableStateOf("") }
    var notes by remember(category) { mutableStateOf("") }

    var previewResult by remember(category) { mutableStateOf<QrScanPreviewResult?>(null) }
    var previewError by remember(category) { mutableStateOf<String?>(null) }
    var cylinderHistory by remember(category) { mutableStateOf<List<CylinderQrScanLogEntity>>(emptyList()) }
    var scannedCylinderDirect by remember(category) { mutableStateOf<CylinderQrEntity?>(null) }
    var isConfirmedBanner by remember(category) { mutableStateOf<String?>(null) }
    var linkRefreshNonce by remember(category) { mutableStateOf(0) }

    val requiresProductSelection = !category.isHistoryOrLookupOnly
    val canScanQr = !requiresProductSelection || selectedProductIds.isNotEmpty()

    // Recompute live Plus / Minus / Exchange preview whenever scanned QR or form context changes
    LaunchedEffect(
        scannedQrId,
        selectedProductIds,
        selectedVehicleId,
        targetVehicleId,
        exchangeProductId,
        exchangeMode,
        adjustmentMode,
        customerName,
        supplierName,
        linkRefreshNonce
    ) {
        if (scannedQrId.isBlank()) {
            previewResult = null
            previewError = null
            scannedCylinderDirect = null
            cylinderHistory = emptyList()
            return@LaunchedEffect
        }
        if (requiresProductSelection && selectedProductIds.isEmpty()) {
            previewResult = null
            previewError = "Select at least one gas product (LPG or Industrial) before scanning."
            scannedCylinderDirect = null
            cylinderHistory = emptyList()
            return@LaunchedEffect
        }
        val cyl = onLookupCylinder(scannedQrId)
        scannedCylinderDirect = cyl
        if (cyl != null) {
            cylinderHistory = onLoadCylinderHistory(cyl.qrCodeId)
        } else {
            cylinderHistory = emptyList()
        }
        if (requiresProductSelection && cyl != null && cyl.productId !in selectedProductIds) {
            previewResult = null
            previewError = "Wrong Product Selected: '${cyl.qrCodeId}' is ${cyl.productName} (${cyl.cylinderSize}), which is not in your selected products. Select ${cyl.productName} above or scan a matching cylinder."
            return@LaunchedEffect
        }
        val (preview, err) = onPreviewScan(
            scannedQrId,
            category,
            selectedVehicleId,
            targetVehicleId,
            exchangeProductId,
            exchangeMode,
            adjustmentMode,
            customerName,
            supplierName
        )
        previewResult = preview
        previewError = err
    }

    fun acceptScannedCode(raw: String) {
        if (!canScanQr) {
            previewError = "Select at least one gas product (LPG or Industrial) before scanning."
            return
        }
        val clean = raw.trim()
        if (clean.isNotBlank()) {
            scannedQrId = clean
            manualQrInput = clean
            scanSessionKey = UUID.randomUUID().toString()
            isConfirmedBanner = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}

        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeaderBanner(
                title = category.title,
                subtitle = if (category.isHistoryOrLookupOnly) {
                    "Dedicated QR Lookup & History Scanner"
                } else {
                    "Dedicated QR Scanner • Scan → Verify → Confirm"
                },
                headerGradient = if (userRole == UserRole.ADMIN) RoleHeaderPalettes.AdminGradient else RoleHeaderPalettes.StaffGradient,
                accentBarColor = if (userRole == UserRole.ADMIN) RoleHeaderPalettes.AdminAccent else RoleHeaderPalettes.StaffAccent,
                trailingContent = {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("qr_scanner_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to QR SCAN Folder",
                                tint = Color.White
                            )
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("qr_dedicated_scanner_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mandatory Product Selection BEFORE QR Scanning (for all operational workflows)
                if (requiresProductSelection) {
                    item(key = "qr_mandatory_product_selector") {
                        QrProductSelectorSection(
                            title = "Select Gas Products Before Scanning",
                            subtitle = "Choose one or multiple LPG / Industrial products to enable scanning",
                            products = products,
                            selectedProductIds = selectedProductIds,
                            onToggleProduct = { productId ->
                                selectedProductIds = if (productId in selectedProductIds) {
                                    selectedProductIds - productId
                                } else {
                                    selectedProductIds + productId
                                }
                            },
                            onClearSelection = { selectedProductIds = emptySet() },
                            accentColor = accentColor,
                            tagPrefix = "dedicated_qr_product_select"
                        )
                    }
                }

                // Step 1: Real CameraX + ML Kit QR Scanner Viewport
                item(key = "qr_camera_box") {
                    LiveQrCameraScannerBox(
                        accentColor = accentColor,
                        isScanningActive = scannedQrId.isBlank() && canScanQr,
                        onQrCodeDetected = { raw -> acceptScannedCode(raw) }
                    )
                }

                // Direct QR ID / Bluetooth Barcode Gun input + Scan Again
                item(key = "qr_manual_id_lookup") {
                    LuxuryGlassCard(shape = RoundedCornerShape(16.dp), accentGlow = accentColor) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = manualQrInput,
                                    onValueChange = { manualQrInput = it },
                                    enabled = canScanQr,
                                    label = {
                                        Text(
                                            if (canScanQr) "Permanent QR ID (Camera / Scanner Gun)"
                                            else "Select Product Above to Unlock QR Scan"
                                        )
                                    },
                                    placeholder = { Text("e.g. CAG-OXY-0001") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("qr_code_input_field")
                                )
                                Button(
                                    onClick = { acceptScannedCode(manualQrInput) },
                                    enabled = canScanQr && manualQrInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("qr_lookup_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Verify QR ID")
                                }
                            }

                            if (scannedQrId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        scannedQrId = ""
                                        manualQrInput = ""
                                        previewResult = null
                                        previewError = null
                                        isConfirmedBanner = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("qr_rescan_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scan Next Cylinder")
                                }
                            }

                            // Quick-select registered cylinders strip for fast verification
                            if (registeredCylinders.isNotEmpty() && scannedQrId.isBlank()) {
                                Text(
                                    text = "Registered Permanent Cylinders (${registeredCylinders.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    registeredCylinders.take(10).forEach { cyl ->
                                        FilterChip(
                                            selected = false,
                                            enabled = canScanQr,
                                            onClick = { acceptScannedCode(cyl.qrCodeId) },
                                            label = {
                                                Text(
                                                    "${cyl.qrCodeId} (${cyl.productName} • ${cyl.fillStatus.label})",
                                                    fontSize = 11.sp
                                                )
                                            },
                                            modifier = Modifier.testTag("qr_quick_pick_${cyl.qrCodeId}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Success banner after confirming a scan
                if (isConfirmedBanner != null) {
                    item(key = "qr_confirmed_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SuccessDarkGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, SuccessDarkGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_confirmed_success_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Confirmed", tint = SuccessDarkGreen)
                                Text(
                                    text = isConfirmedBanner.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ArcticWhite else SuccessDarkGreen
                                )
                            }
                        }
                    }
                }

                // Category-specific parameters (Vehicle, Target Vehicle, Customer, Supplier, Exchange Product, Adjustment Mode)
                if (!category.isHistoryOrLookupOnly) {
                    item(key = "qr_operation_inputs") {
                        QrOperationContextInputsCard(
                            category = category,
                            userRole = userRole,
                            vehicles = vehicles,
                            products = products,
                            suppliers = suppliers,
                            selectedVehicleId = selectedVehicleId,
                            onSelectedVehicleChange = { selectedVehicleId = it },
                            targetVehicleId = targetVehicleId,
                            onTargetVehicleChange = { targetVehicleId = it },
                            exchangeProductId = exchangeProductId,
                            onExchangeProductChange = { exchangeProductId = it },
                            exchangeMode = exchangeMode,
                            onExchangeModeChange = { exchangeMode = it },
                            adjustmentMode = adjustmentMode,
                            onAdjustmentModeChange = { adjustmentMode = it },
                            customerName = customerName,
                            onCustomerNameChange = { customerName = it },
                            supplierName = supplierName,
                            onSupplierNameChange = { supplierName = it },
                            returnedEmptyCompany = returnedEmptyCompany,
                            onReturnedEmptyCompanyChange = { returnedEmptyCompany = it },
                            notes = notes,
                            onNotesChange = { notes = it }
                        )
                    }
                }

                // Step 2: Verified Permanent Cylinder Details Card
                scannedCylinderDirect?.let { cyl ->
                    item(key = "qr_verified_cylinder_card") {
                        VerifiedCylinderIdentityCard(cylinder = cyl, isDark = isDark)
                    }
                }

                // Direct Admin QR Cylinder Linking Card (when Admin scans an unlinked QR code like CAG-0001)
                val normalizedScannedQr = QrInventoryCoordinator.normalizeQrCodeId(scannedQrId)
                val isUnlinkedQrForAdmin = userRole == UserRole.ADMIN &&
                    normalizedScannedQr.length >= 4 &&
                    scannedCylinderDirect == null &&
                    canScanQr &&
                    products.any { it.isActive }

                if (isUnlinkedQrForAdmin) {
                    item(key = "admin_direct_qr_link_item") {
                        AdminDirectQrLinkCard(
                            qrCodeId = normalizedScannedQr,
                            category = category,
                            products = products.filter { it.isActive },
                            vehicles = vehicles.filter { it.isActive },
                            preselectedProductId = selectedProductIds.firstOrNull(),
                            defaultVehicleId = selectedVehicleId,
                            defaultCounterparty = supplierName.ifBlank { customerName },
                            isDark = isDark,
                            onConfirmLink = { prodId, company, size, fillStatus, locType, vehId, counterparty, onDone ->
                                onLinkUnlinkedCylinderQr(
                                    normalizedScannedQr,
                                    prodId,
                                    company,
                                    size,
                                    fillStatus,
                                    locType,
                                    vehId,
                                    counterparty
                                ) { result ->
                                    when (result) {
                                        is OperationResult.Success -> {
                                            isConfirmedBanner = result.message
                                            previewError = null
                                            if (requiresProductSelection && prodId !in selectedProductIds) {
                                                selectedProductIds = selectedProductIds + prodId
                                            }
                                            scanSessionKey = UUID.randomUUID().toString()
                                            linkRefreshNonce++
                                            onDone(true, result.message)
                                        }
                                        is OperationResult.ValidationError -> {
                                            previewError = result.message
                                            onDone(false, result.message)
                                        }
                                        is OperationResult.InsufficientStock -> {
                                            previewError = result.message
                                            onDone(false, result.message)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                // Validation error / Negative stock / Unregistered QR block card
                if (previewError != null && !isUnlinkedQrForAdmin) {
                    item(key = "qr_validation_error_card") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ErrorDarkRed.copy(alpha = 0.13f),
                            border = BorderStroke(1.2.dp, ErrorDarkRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_validation_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = "Validation Warning", tint = ErrorDarkRed)
                                Text(
                                    text = previewError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) ArcticWhite else ErrorDarkRed
                                )
                            }
                        }
                    }
                }

                // Step 3: Live Plus / Minus / Exchange Inventory Preview & Confirm Button
                val validPreview = previewResult?.takeIf { it.isValid && !category.isHistoryOrLookupOnly }
                if (validPreview != null) {
                    item(key = "qr_preview_confirm_card") {
                        LuxuryGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            accentGlow = BrandGreenPrimary,
                            modifier = Modifier.testTag("qr_movement_preview_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "LIVE INVENTORY MOVEMENT PREVIEW",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BrandGreenPrimary
                                )
                                Text(
                                    text = "${validPreview.beforeStateSummary}  →  ${validPreview.afterStateSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                validPreview.exchangePreviewNote?.let { note ->
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MetallicOrange,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                validPreview.movementLines.forEach { line ->
                                    val deltaColor = if (line.delta >= 0) SuccessDarkGreen else ErrorDarkRed
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = line.locationLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) ArcticWhite else DeepNavyText
                                            )
                                            Text(
                                                text = line.metricLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                            )
                                        }
                                        Text(
                                            text = "${line.beforeValue} → ${line.afterValue}  (${line.formattedDelta})",
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = deltaColor
                                        )
                                    }
                                }

                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        val sessionKeyToUse = scanSessionKey
                                        onConfirmOperation(
                                            sessionKeyToUse,
                                            validPreview.cylinder.qrCodeId,
                                            category,
                                            selectedVehicleId,
                                            targetVehicleId,
                                            exchangeProductId,
                                            exchangeMode,
                                            adjustmentMode,
                                            customerName,
                                            supplierName,
                                            returnedEmptyCompany,
                                            notes
                                        ) {
                                            isConfirmedBanner = "Confirmed: ${validPreview.cylinder.qrCodeId} • ${category.title}"
                                            scannedQrId = ""
                                            manualQrInput = ""
                                            scanSessionKey = UUID.randomUUID().toString()
                                            previewResult = null
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("qr_confirm_transaction_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "CONFIRM ${category.title.uppercase(Locale.US)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (category == QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER ||
                                    category == QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onSendEmptyReturnToHold(
                                                validPreview.cylinder.qrCodeId,
                                                selectedVehicleId,
                                                customerName,
                                                category == QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
                                                notes
                                            ) {
                                                isConfirmedBanner = "Sent to PENDING / HOLD EMPTY RETURNS: ${validPreview.cylinder.qrCodeId}"
                                                scannedQrId = ""
                                                manualQrInput = ""
                                                scanSessionKey = UUID.randomUUID().toString()
                                                previewResult = null
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("qr_send_empty_to_hold_button")
                                    ) {
                                        Text("SEND TO PENDING / HOLD (AWAIT STORE SCAN)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Individual Cylinder History Timeline (always shown for history categories & whenever a cylinder is scanned)
                if (category.isHistoryOrLookupOnly) {
                    if (category == QrOperationCategory.STAFF_EXCHANGE_HISTORY || category == QrOperationCategory.ADMIN_STORE_RETURN_HISTORY) {
                        item(key = "qr_open_full_exchange_history") {
                            OutlinedButton(
                                onClick = onOpenExchangeHistoryDialog,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("qr_open_full_exchange_history_button")
                            ) {
                                Icon(Icons.Default.History, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Full Exchange & Return History Ledger", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item(key = "qr_history_header") {
                        Text(
                            text = if (scannedCylinderDirect != null) {
                                "Cylinder Timeline (${cylinderHistory.size} events)"
                            } else {
                                "Scan a cylinder QR sticker above to view its full lifecycle timeline"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                    }
                    items(cylinderHistory, key = { "hist_${it.id}" }) { log ->
                        CylinderHistoryLogRow(log = log, isDark = isDark)
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun AdminDirectQrLinkCard(
    qrCodeId: String,
    category: QrOperationCategory,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    preselectedProductId: Long?,
    defaultVehicleId: Long?,
    defaultCounterparty: String,
    isDark: Boolean,
    onConfirmLink: (
        productId: Long,
        companyName: String,
        cylinderSize: String,
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String,
        onDone: (Boolean, String) -> Unit
    ) -> Unit
) {
    val defaultProduct = remember(products, preselectedProductId) {
        products.firstOrNull { it.id == preselectedProductId } ?: products.first()
    }
    var selectedProductId by remember(qrCodeId, preselectedProductId) { mutableStateOf(defaultProduct.id) }
    val selectedProduct = remember(products, selectedProductId) {
        products.firstOrNull { it.id == selectedProductId } ?: defaultProduct
    }
    var cylinderSize by remember(qrCodeId, selectedProduct.id) {
        mutableStateOf(selectedProduct.cylinderSizeKg.ifBlank { selectedProduct.effectiveUnitLabel })
    }
    var companyName by remember(qrCodeId) { mutableStateOf("C&A GAS") }
    var fillStatus by remember(qrCodeId, category) {
        val prefersEmpty = category == QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY ||
            category == QrOperationCategory.ADMIN_STORE_EMPTY_INWARD ||
            category == QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH ||
            category == QrOperationCategory.ADMIN_STORE_EMPTY_DISPATCH
        mutableStateOf(if (prefersEmpty) CylinderFillStatus.EMPTY else CylinderFillStatus.FULL)
    }
    var locationType by remember(qrCodeId) { mutableStateOf(CylinderLocationType.MAIN_STORE) }
    var vehicleId by remember(qrCodeId, defaultVehicleId, vehicles) {
        mutableStateOf(defaultVehicleId ?: vehicles.firstOrNull()?.id)
    }
    var counterparty by remember(qrCodeId, defaultCounterparty) { mutableStateOf(defaultCounterparty) }
    var inlineError by remember(qrCodeId) { mutableStateOf<String?>(null) }

    val selectedVehicleName = vehicles.firstOrNull { it.id == vehicleId }?.name.orEmpty()
    val locationPreview = if (locationType == CylinderLocationType.VEHICLE && selectedVehicleName.isNotBlank()) {
        "Vehicle ($selectedVehicleName)"
    } else {
        locationType.label
    }

    LuxuryGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentGlow = RoyalElectricBlue,
        modifier = Modifier.testTag("admin_direct_qr_link_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = "Link Cylinder QR", tint = RoyalElectricBlue)
                    Column {
                        Text(
                            text = "LINK UNLINKED CYLINDER QR (ADMIN)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoyalElectricBlue
                        )
                        Text(
                            text = "QR '$qrCodeId' is not yet linked. Verify details below to link directly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Text(
                text = "1. Select Gas Product (LPG / Industrial) *",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                products.forEach { prod ->
                    FilterChip(
                        selected = selectedProductId == prod.id,
                        onClick = {
                            selectedProductId = prod.id
                            cylinderSize = prod.cylinderSizeKg.ifBlank { prod.effectiveUnitLabel }
                            inlineError = null
                        },
                        label = { Text(prod.name, fontSize = 11.sp) },
                        modifier = Modifier.testTag("direct_link_product_${prod.id}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cylinderSize,
                    onValueChange = { cylinderSize = it },
                    label = { Text("Cylinder Size") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.45f)
                        .testTag("direct_link_size_input")
                )
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Brand / Company") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.55f)
                        .testTag("direct_link_company_input")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("C&A GAS", "Arab Gas", "Emirates Gas").forEach { brand ->
                    FilterChip(
                        selected = companyName.equals(brand, ignoreCase = true),
                        onClick = { companyName = brand },
                        label = { Text(brand, fontSize = 11.sp) },
                        modifier = Modifier.testTag("direct_link_brand_${brand.replace(" ", "_")}")
                    )
                }
            }

            Text(
                text = "2. Initial Fill Status & Current Location *",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(CylinderFillStatus.FULL, CylinderFillStatus.EMPTY).forEach { st ->
                    FilterChip(
                        selected = fillStatus == st,
                        onClick = { fillStatus = st },
                        label = { Text(st.label, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("direct_link_status_${st.name}")
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    CylinderLocationType.MAIN_STORE,
                    CylinderLocationType.VEHICLE,
                    CylinderLocationType.CUSTOMER,
                    CylinderLocationType.REFILL_PLANT
                ).forEach { loc ->
                    FilterChip(
                        selected = locationType == loc,
                        onClick = { locationType = loc },
                        label = { Text(loc.label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("direct_link_location_${loc.name}")
                    )
                }
            }

            if (locationType == CylinderLocationType.VEHICLE && vehicles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vehicles.forEach { veh ->
                        FilterChip(
                            selected = vehicleId == veh.id,
                            onClick = { vehicleId = veh.id },
                            label = { Text(veh.name, fontSize = 11.sp) },
                            modifier = Modifier.testTag("direct_link_vehicle_${veh.id}")
                        )
                    }
                }
            }

            if (locationType == CylinderLocationType.CUSTOMER || locationType == CylinderLocationType.REFILL_PLANT) {
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = {
                        Text(if (locationType == CylinderLocationType.CUSTOMER) "Customer Name" else "Supplier / Plant Name")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDark) ObsidianElevated else Color(0xFFEFF6FF),
                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "VERIFY LINKING DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalElectricBlue
                    )
                    Text(
                        text = "$qrCodeId → ${selectedProduct.name} (${cylinderSize.ifBlank { "Standard" }}) • ${companyName.ifBlank { "C&A GAS" }} • ${fillStatus.label} @ $locationPreview",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                }
            }

            if (inlineError != null) {
                Text(
                    text = inlineError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = ErrorDarkRed,
                    modifier = Modifier.testTag("admin_direct_qr_link_error")
                )
            }

            Button(
                onClick = {
                    inlineError = null
                    onConfirmLink(
                        selectedProduct.id,
                        companyName.ifBlank { "C&A GAS" },
                        cylinderSize,
                        fillStatus,
                        locationType,
                        if (locationType == CylinderLocationType.VEHICLE) vehicleId else null,
                        counterparty
                    ) { ok, msg ->
                        if (!ok) inlineError = msg
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_confirm_direct_qr_link_button")
            ) {
                Icon(Icons.Default.Verified, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("VERIFY & LINK CYLINDER QR", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun VerifiedCylinderIdentityCard(
    cylinder: CylinderQrEntity,
    isDark: Boolean
) {
    val statusColor = when (cylinder.fillStatus) {
        CylinderFillStatus.FULL -> BrandGreenPrimary
        CylinderFillStatus.EMPTY -> MetallicOrange
        CylinderFillStatus.DAMAGED -> ErrorDarkRed
    }
    LuxuryGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentGlow = RoyalElectricBlue,
        modifier = Modifier.testTag("qr_verified_cylinder_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Verified, contentDescription = "Verified Cylinder", tint = RoyalElectricBlue)
                    Column {
                        Text(
                            text = cylinder.qrCodeId,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                        Text(
                            text = "${cylinder.companyName} • Permanent QR Sticker",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = cylinder.fillStatus.label,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CylinderSpecPill("Gas Product", cylinder.productName, isDark, Modifier.weight(1f))
                CylinderSpecPill("Size", cylinder.cylinderSize.ifBlank { "Standard" }, isDark, Modifier.weight(0.75f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CylinderSpecPill("Current Location", cylinder.locationDisplayLabel, isDark, Modifier.weight(1f))
                CylinderSpecPill(
                    "Pending Empty",
                    if (cylinder.isPendingEmptyReturn) "YES (Pending)" else "No",
                    isDark,
                    Modifier.weight(0.75f)
                )
            }
        }
    }
}

@Composable
private fun CylinderSpecPill(
    label: String,
    value: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isDark) ObsidianElevated else Color(0xFFF3F7FF),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else DeepNavyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QrOperationContextInputsCard(
    category: QrOperationCategory,
    userRole: UserRole,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    suppliers: List<SupplierEntity>,
    selectedVehicleId: Long?,
    onSelectedVehicleChange: (Long?) -> Unit,
    targetVehicleId: Long?,
    onTargetVehicleChange: (Long?) -> Unit,
    exchangeProductId: Long?,
    onExchangeProductChange: (Long?) -> Unit,
    exchangeMode: CustomerChangeMode,
    onExchangeModeChange: (CustomerChangeMode) -> Unit,
    adjustmentMode: QrStockAdjustmentMode,
    onAdjustmentModeChange: (QrStockAdjustmentMode) -> Unit,
    customerName: String,
    onCustomerNameChange: (String) -> Unit,
    supplierName: String,
    onSupplierNameChange: (String) -> Unit,
    returnedEmptyCompany: String,
    onReturnedEmptyCompanyChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val needsVehicleSelector = userRole == UserRole.ADMIN &&
        (category.requiresVehiclePickerForAdmin || category == QrOperationCategory.ADMIN_CUSTOMER_SALE)

    LuxuryGlassCard(shape = RoundedCornerShape(16.dp), accentGlow = Color(category.accentHex)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "OPERATION DETAILS • ${category.title.uppercase(Locale.US)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )

            if (needsVehicleSelector && vehicles.isNotEmpty()) {
                Text(
                    text = if (category == QrOperationCategory.ADMIN_CUSTOMER_SALE) {
                        "Dispatch Source (Main Store or Vehicle)"
                    } else if (category.requiresTargetVehicle) {
                        "Source Vehicle"
                    } else {
                        "Select Vehicle"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (category == QrOperationCategory.ADMIN_CUSTOMER_SALE) {
                        FilterChip(
                            selected = selectedVehicleId == null,
                            onClick = { onSelectedVehicleChange(null) },
                            label = { Text("Main Store Direct") }
                        )
                    }
                    vehicles.filter { it.isActive }.forEach { veh ->
                        FilterChip(
                            selected = selectedVehicleId == veh.id,
                            onClick = { onSelectedVehicleChange(veh.id) },
                            label = { Text(veh.name) },
                            modifier = Modifier.testTag("qr_source_vehicle_${veh.id}")
                        )
                    }
                }
            }

            if (category.requiresTargetVehicle && vehicles.size > 1) {
                Text(
                    text = "Target Vehicle",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vehicles.filter { it.isActive && it.id != selectedVehicleId }.forEach { veh ->
                        FilterChip(
                            selected = targetVehicleId == veh.id,
                            onClick = { onTargetVehicleChange(veh.id) },
                            label = { Text(veh.name) },
                            modifier = Modifier.testTag("qr_target_vehicle_${veh.id}")
                        )
                    }
                }
            }

            if (category == QrOperationCategory.STAFF_CUSTOMER_CHANGE || category == QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE) {
                Text(
                    text = "Customer Change Mode",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomerChangeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = exchangeMode == mode,
                            onClick = { onExchangeModeChange(mode) },
                            label = { Text(mode.shortLabel) }
                        )
                    }
                }
            }

            if (category.requiresExchangeProduct && (category != QrOperationCategory.STAFF_CUSTOMER_CHANGE && category != QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE || exchangeMode != CustomerChangeMode.RETURN_EMPTY)) {
                Text(
                    text = if (category == QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE || category == QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN) {
                        "Returned Empty Gas Product"
                    } else {
                        "Given Replacement Gas Product"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    products.filter { it.isActive }.forEach { prod ->
                        FilterChip(
                            selected = exchangeProductId == prod.id,
                            onClick = { onExchangeProductChange(prod.id) },
                            label = { Text(prod.name, fontSize = 11.sp) }
                        )
                    }
                }
            }

            if (category == QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE || category == QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("", "Arab Gas", "Emirates Gas").forEach { comp ->
                        FilterChip(
                            selected = returnedEmptyCompany == comp,
                            onClick = { onReturnedEmptyCompanyChange(comp) },
                            label = { Text(comp.ifBlank { "Standard" }, fontSize = 11.sp) }
                        )
                    }
                }
            }

            if (category.requiresAdjustmentMode) {
                Text(
                    text = "Store Adjustment Type",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QrStockAdjustmentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = adjustmentMode == mode,
                            onClick = { onAdjustmentModeChange(mode) },
                            label = { Text(mode.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalElectricBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (category.requiresCustomerName) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = onCustomerNameChange,
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_customer_name_input")
                )
            }

            if (category.requiresSupplierName) {
                if (suppliers.any { it.isActive }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suppliers.filter { it.isActive }.take(8).forEach { sup ->
                            FilterChip(
                                selected = supplierName.equals(sup.companyName, ignoreCase = true),
                                onClick = { onSupplierNameChange(sup.companyName) },
                                label = { Text(sup.companyName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = supplierName,
                    onValueChange = onSupplierNameChange,
                    label = { Text("Supplier / Plant Company *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_supplier_name_input")
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChange,
                label = { Text("Optional Notes") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CylinderHistoryLogRow(
    log: CylinderQrScanLogEntity,
    isDark: Boolean
) {
    val timeStr = remember(log.timestampMs) {
        SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US).format(Date(log.timestampMs))
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.operationTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ArcticWhite else DeepNavyText
                )
                Text(
                    text = timeStr,
                    fontSize = 10.sp,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
            }
            Text(
                text = "${log.beforeStatus} → ${log.afterStatus}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = RoyalElectricBlue
            )
            Text(
                text = log.stockMovementSummary,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
            )
            Text(
                text = "By ${log.actorName} (${log.role.name})" +
                    if (log.counterpartyName.isNotBlank()) " • ${log.counterpartyName}" else "",
                fontSize = 11.sp,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
            )
        }
    }
}

/**
 * Admin-only Permanent QR Sticker Registration & Printable QR Bitmap Preview.
 * Enforces ONE permanent QR identity per physical cylinder across the entire company.
 */
@Composable
private fun AdminPermanentQrRegistryContent(
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    registeredCylinders: List<CylinderQrEntity>,
    onGenerateNextQrId: suspend (ProductEntity) -> String,
    onRegisterPermanentCylinder: (
        rawQrCodeId: String,
        companyName: String,
        productId: Long,
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String,
        onRegistered: (String) -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val activeProducts = remember(products) { products.filter { it.isActive } }
    var selectedProduct by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()) }
    var qrCodeId by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("C&A GAS") }
    var fillStatus by remember { mutableStateOf(CylinderFillStatus.FULL) }
    var locationType by remember { mutableStateOf(CylinderLocationType.MAIN_STORE) }
    var selectedVehicleId by remember(vehicles) { mutableStateOf(vehicles.firstOrNull()?.id) }
    var counterparty by remember { mutableStateOf("") }
    var lastRegisteredQrId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedProduct) {
        val prod = selectedProduct ?: return@LaunchedEffect
        if (qrCodeId.isBlank()) {
            qrCodeId = onGenerateNextQrId(prod)
        }
    }

    val qrBitmap = remember(qrCodeId) {
        if (qrCodeId.trim().length >= 4) generatePermanentQrBitmap(qrCodeId.trim(), 420) else null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}
        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeaderBanner(
                title = "Register Permanent QR",
                subtitle = "1 Physical Cylinder = 1 Permanent QR Sticker",
                headerGradient = RoleHeaderPalettes.AdminGradient,
                accentBarColor = RoleHeaderPalettes.AdminAccent,
                trailingContent = {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("qr_register_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("admin_register_permanent_qr_screen"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LuxuryGlassCard(shape = RoundedCornerShape(18.dp), accentGlow = RoyalElectricBlue) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "PERMANENT STICKER PREVIEW",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = RoyalElectricBlue
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = qrCodeId,
                                    onValueChange = { qrCodeId = it.uppercase(Locale.US) },
                                    label = { Text("Unique Permanent QR ID *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("qr_register_id_field")
                                )
                                OutlinedButton(
                                    onClick = {
                                        selectedProduct?.let { prod ->
                                            scope.launch { qrCodeId = onGenerateNextQrId(prod) }
                                        }
                                    },
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Text("Auto ID")
                                }
                            }

                            if (qrBitmap != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f)),
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "Permanent QR Sticker for $qrCodeId",
                                            modifier = Modifier.size(164.dp)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "C&A GAS • $qrCodeId",
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            color = DeepNavyText
                                        )
                                        Text(
                                            text = "${selectedProduct?.name.orEmpty()} • ${companyName.ifBlank { "C&A GAS" }}",
                                            fontSize = 11.sp,
                                            color = DarkSlateSecondary
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = companyName,
                                onValueChange = { companyName = it },
                                label = { Text("Cylinder Owner / Brand Company") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "Select Gas Product",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeProducts.forEach { prod ->
                                    FilterChip(
                                        selected = selectedProduct?.id == prod.id,
                                        onClick = {
                                            selectedProduct = prod
                                            scope.launch { qrCodeId = onGenerateNextQrId(prod) }
                                        },
                                        label = { Text(prod.name, fontSize = 11.sp) }
                                    )
                                }
                            }

                            Text(
                                text = "Initial Status & Location",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(CylinderFillStatus.FULL, CylinderFillStatus.EMPTY).forEach { st ->
                                    FilterChip(
                                        selected = fillStatus == st,
                                        onClick = { fillStatus = st },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(CylinderLocationType.MAIN_STORE, CylinderLocationType.VEHICLE).forEach { loc ->
                                    FilterChip(
                                        selected = locationType == loc,
                                        onClick = { locationType = loc },
                                        label = { Text(loc.label) }
                                    )
                                }
                            }
                            if (locationType == CylinderLocationType.VEHICLE && vehicles.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    vehicles.filter { it.isActive }.forEach { veh ->
                                        FilterChip(
                                            selected = selectedVehicleId == veh.id,
                                            onClick = { selectedVehicleId = veh.id },
                                            label = { Text(veh.name) }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val prod = selectedProduct ?: return@Button
                                    onRegisterPermanentCylinder(
                                        qrCodeId,
                                        companyName,
                                        prod.id,
                                        fillStatus,
                                        locationType,
                                        if (locationType == CylinderLocationType.VEHICLE) selectedVehicleId else null,
                                        counterparty
                                    ) { savedId ->
                                        lastRegisteredQrId = savedId
                                        scope.launch { qrCodeId = onGenerateNextQrId(prod) }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("qr_register_save_button")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("REGISTER PERMANENT QR STICKER", fontWeight = FontWeight.ExtraBold)
                            }

                            if (lastRegisteredQrId != null) {
                                Text(
                                    text = "Registered permanent QR sticker: $lastRegisteredQrId",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessDarkGreen
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Registered Permanent Cylinders (${registeredCylinders.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                }

                items(registeredCylinders, key = { "reg_${it.qrCodeId}" }) { cyl ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) ObsidianSurface else PureWhite,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${cyl.qrCodeId} • ${cyl.productName}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "${cyl.companyName} • ${cyl.fillStatus.label} @ ${cyl.locationDisplayLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                )
                            }
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = RoyalElectricBlue)
                        }
                    }
                }
            }
        }
    }
}
