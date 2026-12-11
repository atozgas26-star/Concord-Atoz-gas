package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.SmartQrOfflineQueueEntity
import com.example.data.local.SmartQrPendingEmptyStoreReturnEntity
import com.example.data.local.SmartQrPendingFullReturnEntity
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.UserRole
import com.example.data.repository.CustomerCreateResult
import com.example.data.repository.CustomerMasterCoordinator
import com.example.data.repository.CustomerMasterProfileSnapshot
import com.example.data.repository.OfflineSyncReport
import com.example.data.repository.SmartQrScanMasterCoordinator
import com.example.data.repository.VehicleTransferQrBreakdown
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import kotlinx.coroutines.launch

/**
 * **C&A GAS – SMART QR SCAN MASTER SCREEN (6 Final Operations + Live Reports)**
 *
 * Unified QR-first operational hub for:
 *  1. Loading Empty
 *  2. Empty Return
 *  3. Pending Empty
 *  4. Full Cylinder Store Exchange
 *  5. Full Cylinder Return to Store
 *  6. Vehicle-to-Vehicle Transfer (ONLY inside Smart QR Scan)
 */
@Composable
fun SmartQrScanMasterScreen(
    currentUser: UserAccountEntity,
    assignedVehicle: VehicleEntity?,
    vehicles: List<VehicleEntity>,
    products: List<ProductEntity>,
    cylinders: List<CylinderQrEntity>,
    ledger: List<SmartQrMovementLedgerEntity>,
    pendingFullReturns: List<SmartQrPendingFullReturnEntity>,
    pendingEmptyRecords: List<CustomerEmptyPendingRecordEntity>,
    offlineQueue: List<SmartQrOfflineQueueEntity>,
    staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
    initialOperation: SmartQrMasterOperation = SmartQrMasterOperation.LOADING_EMPTY,
    onValidateQr: suspend (
        operation: SmartQrMasterOperation,
        rawQr: String,
        alreadyScanned: Set<String>,
        sourceVehicleId: Long?,
        expectedProductId: Long?,
        expectedBrand: String
    ) -> BatchScanItemResult,
    onPreviewVehicleTransfer: suspend (
        fromVehicleId: Long,
        toVehicleId: Long,
        verifiedItems: List<BatchScanItemResult>,
        expectedFull: Int,
        expectedEmpty: Int
    ) -> VehicleTransferQrBreakdown,
    onCommitLoadingEmpty: suspend (
        destinationVehicleId: Long,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult,
    onCommitEmptyReturn: suspend (
        customerName: String,
        receivingVehicleId: Long?,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult,
    onRecordPendingEmpty: suspend (
        customerName: String,
        productId: Long,
        brandCompany: String,
        pendingQty: Int,
        vehicleId: Long?,
        notes: String
    ) -> OperationResult,
    onVerifyPendingEmptyQrReturn: suspend (
        pendingRecordId: Long,
        qrIds: List<String>,
        receivingVehicleId: Long?,
        notes: String
    ) -> OperationResult,
    onCommitFullStoreExchange: suspend (
        destinationVehicleId: Long,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult,
    onSubmitFullReturnPending: suspend (
        sourceVehicleId: Long,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult,
    onConfirmFullReturnStoreReceipt: suspend (
        qrCodeId: String,
        notes: String
    ) -> OperationResult,
    onCommitVehicleTransfer: suspend (
        fromVehicleId: Long,
        toVehicleId: Long,
        qrIds: List<String>,
        expectedFull: Int,
        expectedEmpty: Int,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult,
    onEnqueueOffline: suspend (
        operation: SmartQrMasterOperation,
        qrIds: List<String>,
        sourceVehicleId: Long?,
        targetVehicleId: Long?,
        customerName: String,
        expectedFull: Int,
        expectedEmpty: Int,
        notes: String
    ) -> OperationResult,
    onSyncOfflineQueue: suspend () -> OfflineSyncReport,
    customers: List<CustomerProfileEntity> = emptyList(),
    pendingEmptyStoreReturns: List<SmartQrPendingEmptyStoreReturnEntity> = emptyList(),
    preselectedCustomerId: Long? = null,
    onLoadCustomerProfile: suspend (Long) -> CustomerMasterProfileSnapshot? = { null },
    onCreateCustomerInline: suspend (name: String, mobile: String, address: String) -> CustomerCreateResult = { _, _, _ ->
        CustomerCreateResult.ValidationError("Customer creation unavailable.")
    },
    onCommitFullDelivery: suspend (
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        qrIds: List<String>,
        createPendingEmpty: Boolean,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult = { _, _, _, _, _, _, _, _, _ -> OperationResult.ValidationError("Not configured.") },
    onCommitCustomerFullExchange: suspend (
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        fullQrIds: List<String>,
        emptyQrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult = { _, _, _, _, _, _, _, _, _ -> OperationResult.ValidationError("Not configured.") },
    onSubmitEmptyReturnStorePending: suspend (
        sourceVehicleId: Long,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult = { _, _, _, _, _ -> OperationResult.ValidationError("Not configured.") },
    onConfirmEmptyReturnStoreReceipt: suspend (
        qrCodeId: String,
        notes: String
    ) -> OperationResult = { _, _ -> OperationResult.ValidationError("Not configured.") },
    onCommitAuthorizedEmptyCollection: suspend (
        customerId: Long?,
        customerCode: String,
        customerName: String,
        receivingVehicleId: Long?,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String
    ) -> OperationResult = { _, _, cName, recvVeh, qrs, expProd, expBrand, n ->
        onCommitEmptyReturn(cName, recvVeh, qrs, expProd, expBrand, n)
    },
    suppliers: List<SupplierEntity> = emptyList(),
    supplierEmptyReturnBatches: List<SupplierEmptyReturnBatchEntity> = emptyList(),
    qrReplacements: List<QrReplacementHistoryEntity> = emptyList(),
    onValidateSupplierReplacementNewQr: suspend (
        rawNewQrCodeId: String,
        rawOldQrCodeId: String
    ) -> BatchScanItemResult = { rawNew, _ ->
        BatchScanItemResult(rawNew, BatchScanStatus.INVALID, "Replacement QR validation unavailable.")
    },
    onCommitSupplierEmptyReturn: suspend (
        supplierId: Long?,
        supplierName: String,
        qrIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        categoryName: String,
        notes: String
    ) -> OperationResult = { _, _, _, _, _, _, _ -> OperationResult.ValidationError("Not configured.") },
    onCommitSupplierReplacement: suspend (
        supplierName: String,
        oldQrCodeId: String,
        newQrCodeId: String,
        notes: String
    ) -> OperationResult = { _, _, _, _ -> OperationResult.ValidationError("Not configured.") },
    onValidateCustomerReplacementOldQr: suspend (
        rawOldQrCodeId: String,
        customerName: String
    ) -> BatchScanItemResult = { rawOld, _ ->
        BatchScanItemResult(rawOld, BatchScanStatus.INVALID, "Customer Old QR validation unavailable.")
    },
    onValidateCustomerReplacementNewQr: suspend (
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        sourceVehicleId: Long?
    ) -> BatchScanItemResult = { rawNew, _, _ ->
        BatchScanItemResult(rawNew, BatchScanStatus.INVALID, "Customer Replacement QR validation unavailable.")
    },
    onCommitCustomerReplacement: suspend (
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        oldQrCodeId: String,
        newQrCodeId: String,
        notes: String
    ) -> OperationResult = { _, _, _, _, _, _, _ -> OperationResult.ValidationError("Not configured.") },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()

    val isReadOnly = !SmartQrScanMasterCoordinator.hasWriteAccess(currentUser.role, staffPermissions)
    val isAdmin = SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(currentUser)
    val canVehicleTransfer = SmartQrScanMasterCoordinator.hasVehicleTransferAccess(currentUser.role, staffPermissions)
    val isStaff = currentUser.role == UserRole.STAFF
    val activeVehicles = remember(vehicles) { vehicles.filter { it.isActive } }
    val activeProducts = remember(products) { products.filter { it.isActive } }
    val openPendingEmpties = remember(pendingEmptyRecords) {
        pendingEmptyRecords.filter { it.status != "CLEARED" && it.emptyPendingQty > 0 }
    }

    val safeInitialOp = if (SmartQrScanMasterCoordinator.isOperationVisibleForRole(initialOperation, currentUser.role)) {
        initialOperation
    } else {
        SmartQrMasterOperation.FULL_CYLINDER_DELIVERY
    }

    var activeTab by rememberSaveable { mutableStateOf(if (isReadOnly) "REPORTS" else "OPERATIONS") }
    var selectedOperation by rememberSaveable { mutableStateOf(safeInitialOp) }

    // Operation state
    var selectedFromVehicleId by rememberSaveable {
        mutableStateOf(assignedVehicle?.id ?: activeVehicles.firstOrNull()?.id)
    }
    var selectedToVehicleId by rememberSaveable {
        mutableStateOf(
            if (isStaff && assignedVehicle != null) assignedVehicle.id
            else activeVehicles.firstOrNull()?.id
        )
    }
    var transferToVehicleId by rememberSaveable {
        mutableStateOf(activeVehicles.firstOrNull { it.id != selectedFromVehicleId }?.id ?: activeVehicles.firstOrNull()?.id)
    }
    var emptyReturnToStore by rememberSaveable { mutableStateOf(!isStaff) }
    var customerName by rememberSaveable { mutableStateOf("") }
    var selectedCustomerId by rememberSaveable { mutableStateOf(preselectedCustomerId) }
    var selectedCustomerProfile by remember { mutableStateOf<CustomerMasterProfileSnapshot?>(null) }
    var deliverFromStore by rememberSaveable { mutableStateOf(false) }
    var deliveryCreatePendingEmpty by rememberSaveable { mutableStateOf(false) }
    var exchangeScanMode by rememberSaveable { mutableStateOf("FULL") } // "FULL" or "EMPTY"
    var emptyReturnStoreSubMode by rememberSaveable { mutableStateOf("SUBMIT_VEHICLE") } // "SUBMIT_VEHICLE" or "STORE_CONFIRM"
    var notes by rememberSaveable { mutableStateOf("") }

    val selectedCustomer = remember(customers, selectedCustomerId) {
        customers.firstOrNull { it.id == selectedCustomerId }
    }
    LaunchedEffect(selectedCustomerId, customers, ledger.size) {
        val c = customers.firstOrNull { it.id == selectedCustomerId }
        if (c != null) {
            customerName = c.name
            selectedCustomerProfile = onLoadCustomerProfile(c.id)
        } else {
            selectedCustomerProfile = null
        }
    }

    // Pending Empty sub-mode ("VERIFY_QR" vs "RECORD_NEW")
    var pendingEmptySubMode by rememberSaveable { mutableStateOf("VERIFY_QR") }
    var selectedPendingRecordId by rememberSaveable { mutableStateOf(openPendingEmpties.firstOrNull()?.id) }
    var newPendingProductId by rememberSaveable { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var newPendingBrand by rememberSaveable { mutableStateOf("Arab Gas") }
    var newPendingQtyInput by rememberSaveable { mutableStateOf("1") }

    // Full Return to Store sub-mode ("SUBMIT_VEHICLE" vs "STORE_CONFIRM")
    var fullReturnSubMode by rememberSaveable { mutableStateOf("SUBMIT_VEHICLE") }

    // Vehicle-to-Vehicle expected reference (never creates inventory — purely for Extra/Shortage calc)
    var expectedFullInput by rememberSaveable { mutableStateOf("") }
    var expectedEmptyInput by rememberSaveable { mutableStateOf("") }

    // Supplier Empty Return & Supplier Replacement state
    val activeSuppliers = remember(suppliers) { suppliers.filter { it.isActive } }
    var selectedSupplierId by rememberSaveable { mutableStateOf(activeSuppliers.firstOrNull()?.id) }
    var selectedSupplierName by rememberSaveable { mutableStateOf(activeSuppliers.firstOrNull()?.companyName.orEmpty()) }
    var supplierReturnCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var supplierReturnProductId by rememberSaveable { mutableStateOf<Long?>(null) }
    var supplierReturnBrand by rememberSaveable { mutableStateOf("") }
    var supplierReplacementStep by rememberSaveable { mutableStateOf("OLD") } // "OLD" or "NEW"
    var supplierReplacementOldQr by remember { mutableStateOf<BatchScanItemResult?>(null) }
    var supplierReplacementNewQr by remember { mutableStateOf<BatchScanItemResult?>(null) }

    // Customer Cylinder Replacement dual-QR state
    var customerReplacementStep by rememberSaveable { mutableStateOf("OLD") } // "OLD" or "NEW"
    var customerReplacementOldQr by remember { mutableStateOf<BatchScanItemResult?>(null) }
    var customerReplacementNewQr by remember { mutableStateOf<BatchScanItemResult?>(null) }

    val selectedSupplierReturnCategory = remember(supplierReturnCategoryName) {
        supplierReturnCategoryName?.let { raw -> ProductCategory.entries.firstOrNull { it.name == raw } }
    }

    // Scanner state
    var cameraActive by rememberSaveable { mutableStateOf(false) }
    var serialInput by rememberSaveable { mutableStateOf("") }
    var scannedItems by remember { mutableStateOf<List<BatchScanItemResult>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var v2vBreakdown by remember { mutableStateOf<VehicleTransferQrBreakdown?>(null) }

    // Security guard: ensure non-Admin users can never hold a Supplier operation in state
    LaunchedEffect(currentUser.role, selectedOperation) {
        if (!SmartQrScanMasterCoordinator.isOperationVisibleForRole(selectedOperation, currentUser.role)) {
            selectedOperation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY
            scannedItems = emptyList()
            supplierReplacementOldQr = null
            supplierReplacementNewQr = null
            supplierReplacementStep = "OLD"
        }
    }

    // Recompute live Vehicle-to-Vehicle breakdown whenever scans or expected counts change
    LaunchedEffect(
        selectedOperation,
        selectedFromVehicleId,
        transferToVehicleId,
        scannedItems,
        expectedFullInput,
        expectedEmptyInput
    ) {
        if (selectedOperation == SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER &&
            selectedFromVehicleId != null &&
            transferToVehicleId != null &&
            selectedFromVehicleId != transferToVehicleId
        ) {
            v2vBreakdown = onPreviewVehicleTransfer(
                selectedFromVehicleId!!,
                transferToVehicleId!!,
                scannedItems,
                expectedFullInput.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                expectedEmptyInput.toIntOrNull()?.coerceAtLeast(0) ?: 0
            )
        } else {
            v2vBreakdown = null
        }
    }

    fun switchOperation(op: SmartQrMasterOperation) {
        if (!SmartQrScanMasterCoordinator.isOperationVisibleForRole(op, currentUser.role)) return
        selectedOperation = op
        scannedItems = emptyList()
        supplierReplacementOldQr = null
        supplierReplacementNewQr = null
        supplierReplacementStep = "OLD"
        customerReplacementOldQr = null
        customerReplacementNewQr = null
        customerReplacementStep = "OLD"
        serialInput = ""
        statusMessage = null
        statusIsError = false
    }

    fun handleQrScan(rawQr: String) {
        val trimmed = rawQr.trim()
        if (trimmed.isBlank() || isReadOnly) return
        scope.launch {
            if ((selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ||
                    selectedOperation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT) && !isAdmin
            ) {
                statusMessage = "Access denied: ${selectedOperation.title} is restricted to Admin only."
                statusIsError = true
                return@launch
            }
            if (selectedOperation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT) {
                if (supplierReplacementStep == "OLD" || supplierReplacementOldQr == null) {
                    val res = onValidateQr(
                        SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
                        trimmed,
                        emptySet(),
                        null,
                        null,
                        ""
                    )
                    serialInput = ""
                    if (res.status == BatchScanStatus.ACCEPTED) {
                        supplierReplacementOldQr = res
                        if (supplierReplacementNewQr?.qrCodeId.equals(res.qrCodeId, ignoreCase = true)) {
                            supplierReplacementNewQr = null
                        }
                        supplierReplacementStep = "NEW"
                        statusMessage = "Old Cylinder Verified: ${res.qrCodeId} • ${res.productName} (${res.brandCompany.ifBlank { "C&A GAS" }}). Now scan Replacement QR."
                        statusIsError = false
                    } else {
                        statusMessage = res.reason.ifBlank { "Old cylinder QR rejected: $trimmed" }
                        statusIsError = true
                    }
                } else {
                    val res = onValidateSupplierReplacementNewQr(
                        trimmed,
                        supplierReplacementOldQr?.qrCodeId.orEmpty()
                    )
                    serialInput = ""
                    if (res.status == BatchScanStatus.ACCEPTED) {
                        supplierReplacementNewQr = res
                        statusMessage = "Replacement QR Verified: ${res.qrCodeId}. Ready to confirm Supplier Replacement."
                        statusIsError = false
                    } else {
                        statusMessage = res.reason.ifBlank { "Replacement QR rejected: $trimmed" }
                        statusIsError = true
                    }
                }
                return@launch
            }

            if (selectedOperation == SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT) {
                val effCustName = selectedCustomer?.name ?: customerName
                val srcVeh = if (deliverFromStore && !isStaff) null else selectedFromVehicleId
                if (customerReplacementStep == "OLD" || customerReplacementOldQr == null) {
                    val res = onValidateCustomerReplacementOldQr(trimmed, effCustName)
                    serialInput = ""
                    if (res.status == BatchScanStatus.ACCEPTED) {
                        customerReplacementOldQr = res
                        if (customerReplacementNewQr?.qrCodeId.equals(res.qrCodeId, ignoreCase = true)) {
                            customerReplacementNewQr = null
                        }
                        customerReplacementStep = "NEW"
                        statusMessage = "Old Customer Cylinder Verified: ${res.qrCodeId} • ${res.productName}. Now scan Replacement QR."
                        statusIsError = false
                    } else {
                        statusMessage = res.reason.ifBlank { "Old cylinder QR rejected: $trimmed" }
                        statusIsError = true
                    }
                } else {
                    val res = onValidateCustomerReplacementNewQr(
                        trimmed,
                        customerReplacementOldQr?.qrCodeId.orEmpty(),
                        srcVeh
                    )
                    serialInput = ""
                    if (res.status == BatchScanStatus.ACCEPTED) {
                        customerReplacementNewQr = res
                        statusMessage = "Replacement QR Verified: ${res.qrCodeId}. Ready to confirm Customer Replacement."
                        statusIsError = false
                    } else {
                        statusMessage = res.reason.ifBlank { "Replacement QR rejected: $trimmed" }
                        statusIsError = true
                    }
                }
                return@launch
            }

            val sourceVeh = when (selectedOperation) {
                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> if (deliverFromStore && !isStaff) null else selectedFromVehicleId
                SmartQrMasterOperation.EMPTY_RETURN_STORE,
                SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE,
                SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> selectedFromVehicleId
                else -> null
            }
            val expProd = if (selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN) supplierReturnProductId else null
            val expBrand = if (selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN) supplierReturnBrand else ""
            val res = onValidateQr(
                selectedOperation,
                trimmed,
                scannedItems.map { it.qrCodeId }.toSet(),
                sourceVeh,
                expProd,
                expBrand
            )
            serialInput = ""
            if (res.status == BatchScanStatus.ACCEPTED &&
                selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN &&
                selectedSupplierReturnCategory != null &&
                res.cylinder != null &&
                res.cylinder.gasCategory != selectedSupplierReturnCategory
            ) {
                statusMessage = "Wrong category: '${res.qrCodeId}' is ${res.cylinder.gasCategory.displayName}, expected ${selectedSupplierReturnCategory.displayName}."
                statusIsError = true
                return@launch
            }
            if (res.status == BatchScanStatus.ACCEPTED) {
                scannedItems = scannedItems + res
                statusMessage = "Verified: ${res.qrCodeId} • ${res.productName} (${res.brandCompany.ifBlank { "C&A GAS" }}) [${res.detectedFillStatus?.label ?: ""}]"
                statusIsError = false
            } else {
                statusMessage = res.reason.ifBlank { "QR rejected: $trimmed" }
                statusIsError = true
            }
        }
    }

    fun applyOperationResult(res: OperationResult, clearOnSuccess: Boolean = true) {
        when (res) {
            is OperationResult.Success -> {
                statusMessage = res.message
                statusIsError = false
                if (clearOnSuccess) {
                    scannedItems = emptyList()
                    supplierReplacementOldQr = null
                    supplierReplacementNewQr = null
                    supplierReplacementStep = "OLD"
                    customerReplacementOldQr = null
                    customerReplacementNewQr = null
                    customerReplacementStep = "OLD"
                    serialInput = ""
                }
            }
            is OperationResult.ValidationError -> {
                statusMessage = res.message
                statusIsError = true
            }
            is OperationResult.InsufficientStock -> {
                statusMessage = "${res.title}: ${res.message}"
                statusIsError = true
            }
        }
    }

    val accent = operationAccent(selectedOperation)
    val queuedOfflineCount = offlineQueue.count { it.syncStatus == "QUEUED" }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = if (isDark) ObsidianMidnight else CaGasLightBg,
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("smart_qr_master_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Dashboard",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = "SMART QR SCAN",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = "${currentUser.displayName} • ${currentUser.role.displayLabel}" +
                                    if (assignedVehicle != null) " • ${assignedVehicle.name}" else "",
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    if (queuedOfflineCount > 0 && !isReadOnly) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    val report = onSyncOfflineQueue()
                                    statusMessage = "Offline Sync: ${report.syncedCount} synced, ${report.skippedAlreadyAppliedCount} already applied, ${report.conflictCount} conflicts."
                                    statusIsError = report.conflictCount > 0
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.testTag("smart_qr_sync_offline_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CloudSync, contentDescription = "Sync Offline", tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Sync ($queuedOfflineCount)", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("smart_qr_master_lazy_list"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Mode Toggle: 6 QR Operations vs Live Reports & History
            item(key = "smart_qr_mode_tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == "OPERATIONS",
                        onClick = { activeTab = "OPERATIONS" },
                        label = { Text("QR Operations", fontWeight = FontWeight.Bold) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_qr_tab_operations")
                    )
                    FilterChip(
                        selected = activeTab == "REPORTS",
                        onClick = { activeTab = "REPORTS" },
                        label = { Text("Live Reports & History", fontWeight = FontWeight.Bold) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_qr_tab_reports")
                    )
                }
            }

            if (activeTab == "REPORTS") {
                item(key = "smart_qr_reports_body") {
                    SmartQrLiveReportsSection(
                        cylinders = cylinders,
                        vehicles = activeVehicles,
                        products = activeProducts,
                        ledger = ledger,
                        pendingFullReturns = pendingFullReturns,
                        pendingEmptyRecords = pendingEmptyRecords,
                        offlineQueue = offlineQueue
                    )
                }
            } else {
                // 1. UNIFIED QR OPERATIONS SELECTOR
                item(key = "smart_qr_six_ops_selector") {
                    SmartQrMasterOperationSelector(
                        selectedOperation = selectedOperation,
                        canVehicleTransfer = canVehicleTransfer,
                        pendingFullReturnCount = pendingFullReturns.size,
                        openPendingEmptyCount = openPendingEmpties.size,
                        pendingEmptyStoreReturnCount = pendingEmptyStoreReturns.size,
                        viewerRole = currentUser.role,
                        onSelectOperation = ::switchOperation
                    )
                }

                // 2. OPERATION-SPECIFIC PARAMETERS CARD
                item(key = "smart_qr_op_parameters") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = selectedOperation.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = accent
                            )

                            if (selectedOperation.requiresCustomer) {
                                SmartQrCustomerQuickSelectCard(
                                    customers = customers,
                                    selectedCustomer = selectedCustomer,
                                    selectedProfileSnapshot = selectedCustomerProfile,
                                    canCreate = CustomerMasterCoordinator.canCreateCustomer(currentUser.role),
                                    onSelectCustomer = { picked ->
                                        selectedCustomerId = picked?.id
                                        customerName = picked?.name.orEmpty()
                                    },
                                    onCreateCustomerInline = onCreateCustomerInline
                                )
                            }

                            when (selectedOperation) {
                                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> {
                                    if (selectedCustomer == null) {
                                        OutlinedTextField(
                                            value = customerName,
                                            onValueChange = { customerName = it },
                                            label = { Text("Or Type Customer Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("smart_qr_customer_input")
                                        )
                                    }
                                    Text("Delivery Source Location", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = !deliverFromStore,
                                            onClick = { deliverFromStore = false },
                                            label = { Text("Vehicle") },
                                            modifier = Modifier.testTag("smart_qr_deliver_from_vehicle")
                                        )
                                        if (!isStaff) {
                                            FilterChip(
                                                selected = deliverFromStore,
                                                onClick = { deliverFromStore = true },
                                                label = { Text("Main Store") },
                                                modifier = Modifier.testTag("smart_qr_deliver_from_store")
                                            )
                                        }
                                    }
                                    if (!deliverFromStore) {
                                        VehicleChipRow(
                                            vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                            selectedVehicleId = selectedFromVehicleId,
                                            tagPrefix = "smart_qr_src_vehicle",
                                            onSelect = { selectedFromVehicleId = it }
                                        )
                                    }
                                    FilterChip(
                                        selected = deliveryCreatePendingEmpty,
                                        onClick = { deliveryCreatePendingEmpty = !deliveryCreatePendingEmpty },
                                        label = { Text("Record Pending Empty if No Empty Returned") },
                                        modifier = Modifier.testTag("smart_qr_delivery_pending_toggle")
                                    )
                                }

                                SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> {
                                    if (selectedCustomer == null) {
                                        OutlinedTextField(
                                            value = customerName,
                                            onValueChange = { customerName = it },
                                            label = { Text("Or Type Customer Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("smart_qr_customer_input")
                                        )
                                    }
                                    Text("Exchange Source Vehicle / Store", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = !deliverFromStore,
                                            onClick = { deliverFromStore = false },
                                            label = { Text("Vehicle") }
                                        )
                                        if (!isStaff) {
                                            FilterChip(
                                                selected = deliverFromStore,
                                                onClick = { deliverFromStore = true },
                                                label = { Text("Main Store") }
                                            )
                                        }
                                    }
                                    if (!deliverFromStore) {
                                        VehicleChipRow(
                                            vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                            selectedVehicleId = selectedFromVehicleId,
                                            tagPrefix = "smart_qr_src_vehicle",
                                            onSelect = { selectedFromVehicleId = it }
                                        )
                                    }
                                    val fullScanned = scannedItems.count { it.detectedFillStatus == CylinderFillStatus.FULL }
                                    val emptyScanned = scannedItems.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
                                    val pendingDiff = (fullScanned - emptyScanned).coerceAtLeast(0)
                                    Text(
                                        text = "Scan Full QRs to deliver & Returned Empty QRs in ONE atomic exchange — Full: $fullScanned • Empty: $emptyScanned • Pending: $pendingDiff",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CaGasSuccess,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                SmartQrMasterOperation.EMPTY_RETURN_STORE -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = emptyReturnStoreSubMode == "SUBMIT_VEHICLE",
                                            onClick = { emptyReturnStoreSubMode = "SUBMIT_VEHICLE" },
                                            label = { Text("1. Scan Vehicle Empties") },
                                            modifier = Modifier.testTag("smart_qr_empty_store_submit_tab")
                                        )
                                        FilterChip(
                                            selected = emptyReturnStoreSubMode == "STORE_CONFIRM",
                                            onClick = { emptyReturnStoreSubMode = "STORE_CONFIRM" },
                                            label = { Text("2. Store Confirm (${pendingEmptyStoreReturns.size})") },
                                            modifier = Modifier.testTag("smart_qr_empty_store_confirm_tab")
                                        )
                                    }
                                    if (emptyReturnStoreSubMode == "SUBMIT_VEHICLE") {
                                        Text(
                                            text = "Source Vehicle (Marks Empty QR Pending Store Receipt — Store Empty +1 only after Store scans)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasPrimaryBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        VehicleChipRow(
                                            vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                            selectedVehicleId = selectedFromVehicleId,
                                            tagPrefix = "smart_qr_src_vehicle",
                                            onSelect = { selectedFromVehicleId = it }
                                        )
                                    } else {
                                        Text(
                                            text = "Store Staff: Physically scan & confirm arriving Empty cylinders (Vehicle Empty -1 → Store Empty +1).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasSuccess
                                        )
                                        if (pendingEmptyStoreReturns.isEmpty()) {
                                            Text("No Empty cylinders waiting for Store receipt confirmation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        } else {
                                            pendingEmptyStoreReturns.forEach { p ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = CaGasDeepBlue.copy(alpha = 0.08f),
                                                    border = BorderStroke(1.dp, CaGasDeepBlue.copy(alpha = 0.3f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(Modifier.weight(1f)) {
                                                            Text("${p.qrCodeId} • ${p.productName} (${p.brandCompany})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                            Text("From ${p.sourceVehicleName} • By ${p.submittedByUserName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        if (!isReadOnly) {
                                                            Button(
                                                                onClick = {
                                                                    scope.launch {
                                                                        val res = onConfirmEmptyReturnStoreReceipt(p.qrCodeId, notes)
                                                                        applyOperationResult(res, clearOnSuccess = false)
                                                                    }
                                                                },
                                                                colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                                                                modifier = Modifier.testTag("smart_qr_confirm_empty_store_${p.qrCodeId}")
                                                            ) {
                                                                Text("Confirm", fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                SmartQrMasterOperation.LOADING_EMPTY,
                                SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> {
                                    Text(
                                        text = if (selectedOperation == SmartQrMasterOperation.LOADING_EMPTY) {
                                            "Destination Vehicle (Store Empty -1 → Vehicle Empty +1)"
                                        } else {
                                            "Destination Vehicle (Store Full -1 → Vehicle Full +1)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    VehicleChipRow(
                                        vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                        selectedVehicleId = selectedToVehicleId,
                                        tagPrefix = "smart_qr_dest_vehicle",
                                        onSelect = { selectedToVehicleId = it }
                                    )
                                }

                                SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION -> {
                                    if (selectedCustomer == null) {
                                        OutlinedTextField(
                                            value = customerName,
                                            onValueChange = { customerName = it },
                                            label = { Text("Customer Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("smart_qr_customer_input")
                                        )
                                    }
                                    Text("Receiving Stock Location", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!isStaff) {
                                            FilterChip(
                                                selected = emptyReturnToStore,
                                                onClick = { emptyReturnToStore = true },
                                                label = { Text("Main Store") },
                                                modifier = Modifier.testTag("smart_qr_receive_store")
                                            )
                                        }
                                        FilterChip(
                                            selected = !emptyReturnToStore,
                                            onClick = { emptyReturnToStore = false },
                                            label = { Text("Vehicle") },
                                            modifier = Modifier.testTag("smart_qr_receive_vehicle")
                                        )
                                    }
                                    if (!emptyReturnToStore) {
                                        VehicleChipRow(
                                            vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                            selectedVehicleId = selectedToVehicleId,
                                            tagPrefix = "smart_qr_dest_vehicle",
                                            onSelect = { selectedToVehicleId = it }
                                        )
                                    }
                                }

                                SmartQrMasterOperation.PENDING_EMPTY -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = pendingEmptySubMode == "VERIFY_QR",
                                            onClick = { pendingEmptySubMode = "VERIFY_QR" },
                                            label = { Text("Verify QR Return (${openPendingEmpties.size})") },
                                            modifier = Modifier.testTag("smart_qr_pending_verify_tab")
                                        )
                                        FilterChip(
                                            selected = pendingEmptySubMode == "RECORD_NEW",
                                            onClick = { pendingEmptySubMode = "RECORD_NEW" },
                                            label = { Text("Record Pending Empty") },
                                            modifier = Modifier.testTag("smart_qr_pending_record_tab")
                                        )
                                    }

                                    if (pendingEmptySubMode == "VERIFY_QR") {
                                        Text(
                                            text = "Pending Empty can ONLY be cleared by scanning the physical returned Empty QR.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasWarning,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (openPendingEmpties.isEmpty()) {
                                            Text(
                                                text = "No open Pending Empty records.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            openPendingEmpties.take(8).forEach { rec ->
                                                val chosen = selectedPendingRecordId == rec.id
                                                Surface(
                                                    onClick = { selectedPendingRecordId = rec.id },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (chosen) CaGasWarning.copy(alpha = 0.16f) else Color.Transparent,
                                                    border = BorderStroke(1.dp, if (chosen) CaGasWarning else MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("smart_qr_pending_record_${rec.id}")
                                                ) {
                                                    Column(Modifier.padding(10.dp)) {
                                                        Text(
                                                            text = "${rec.customerName} • ${rec.productName} (${rec.brandCompany})",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = "Pending: ${rec.emptyPendingQty} • Status: ${rec.status}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = CaGasWarning,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = customerName,
                                            onValueChange = { customerName = it },
                                            label = { Text("Customer Name") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("smart_qr_pending_customer_input")
                                        )
                                        Text("Select Product", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            activeProducts.take(14).forEach { p ->
                                                FilterChip(
                                                    selected = newPendingProductId == p.id,
                                                    onClick = { newPendingProductId = p.id },
                                                    label = { Text(p.name) }
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = newPendingBrand,
                                                onValueChange = { newPendingBrand = it },
                                                label = { Text("Brand") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = newPendingQtyInput,
                                                onValueChange = { newPendingQtyInput = it.filter { c -> c.isDigit() } },
                                                label = { Text("Pending Qty") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(0.6f)
                                            )
                                        }
                                    }
                                }

                                SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = fullReturnSubMode == "SUBMIT_VEHICLE",
                                            onClick = { fullReturnSubMode = "SUBMIT_VEHICLE" },
                                            label = { Text("1. Return from Vehicle") },
                                            modifier = Modifier.testTag("smart_qr_full_return_submit_tab")
                                        )
                                        FilterChip(
                                            selected = fullReturnSubMode == "STORE_CONFIRM",
                                            onClick = { fullReturnSubMode = "STORE_CONFIRM" },
                                            label = { Text("2. Store Verify (${pendingFullReturns.size})") },
                                            modifier = Modifier.testTag("smart_qr_full_return_confirm_tab")
                                        )
                                    }
                                    if (fullReturnSubMode == "SUBMIT_VEHICLE") {
                                        Text("Source Vehicle (Creates PENDING_STORE_CONFIRM)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        VehicleChipRow(
                                            vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                            selectedVehicleId = selectedFromVehicleId,
                                            tagPrefix = "smart_qr_src_vehicle",
                                            onSelect = { selectedFromVehicleId = it }
                                        )
                                    } else {
                                        Text(
                                            text = "Store Staff: Physically scan or confirm pending Full Cylinders below to move Source Vehicle Full -1 → Store Full +1.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasPrimaryBlue
                                        )
                                        if (pendingFullReturns.isEmpty()) {
                                            Text("No Full cylinders waiting for Store receipt confirmation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        } else {
                                            pendingFullReturns.forEach { p ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = CaGasDeepBlue.copy(alpha = 0.08f),
                                                    border = BorderStroke(1.dp, CaGasDeepBlue.copy(alpha = 0.3f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(Modifier.weight(1f)) {
                                                            Text("${p.qrCodeId} • ${p.productName} (${p.brandCompany})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                            Text("From ${p.sourceVehicleName} • By ${p.submittedByUserName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        if (!isReadOnly) {
                                                            Button(
                                                                onClick = {
                                                                    scope.launch {
                                                                        val res = onConfirmFullReturnStoreReceipt(p.qrCodeId, notes)
                                                                        applyOperationResult(res, clearOnSuccess = false)
                                                                    }
                                                                },
                                                                colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                                                                modifier = Modifier.testTag("smart_qr_confirm_store_receipt_${p.qrCodeId}")
                                                            ) {
                                                                Text("Confirm", fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> {
                                    Text("FROM Vehicle (Source — Must Own Scanned QRs)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    VehicleChipRow(
                                        vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                        selectedVehicleId = selectedFromVehicleId,
                                        tagPrefix = "smart_qr_v2v_from",
                                        onSelect = {
                                            selectedFromVehicleId = it
                                            if (transferToVehicleId == it) {
                                                transferToVehicleId = activeVehicles.firstOrNull { v -> v.id != it }?.id
                                            }
                                        }
                                    )
                                    Text("TO Vehicle (Destination)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    VehicleChipRow(
                                        vehicles = activeVehicles.filter { it.id != selectedFromVehicleId },
                                        selectedVehicleId = transferToVehicleId,
                                        tagPrefix = "smart_qr_v2v_to",
                                        onSelect = { transferToVehicleId = it }
                                    )
                                    Text(
                                        text = "Optional Expected Plan (Reference only — stock moves strictly by verified QR scans)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = expectedFullInput,
                                            onValueChange = { expectedFullInput = it.filter { c -> c.isDigit() } },
                                            label = { Text("Expected Full") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("smart_qr_expected_full_input")
                                        )
                                        OutlinedTextField(
                                            value = expectedEmptyInput,
                                            onValueChange = { expectedEmptyInput = it.filter { c -> c.isDigit() } },
                                            label = { Text("Expected Empty") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("smart_qr_expected_empty_input")
                                        )
                                    }
                                }

                                SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> {
                                    if (isAdmin) {
                                        SmartQrSupplierEmptyReturnParamsPanel(
                                            suppliers = suppliers,
                                            products = activeProducts,
                                            selectedSupplierId = selectedSupplierId,
                                            supplierName = selectedSupplierName,
                                            selectedCategory = selectedSupplierReturnCategory,
                                            selectedProductId = supplierReturnProductId,
                                            selectedBrand = supplierReturnBrand,
                                            scannedCount = scannedItems.size,
                                            notes = notes,
                                            readOnly = isReadOnly,
                                            onSelectSupplier = { sup ->
                                                selectedSupplierId = sup.id
                                                selectedSupplierName = sup.companyName
                                            },
                                            onSupplierNameChange = { typed ->
                                                selectedSupplierName = typed
                                                selectedSupplierId = activeSuppliers.firstOrNull {
                                                    it.companyName.equals(typed.trim(), ignoreCase = true)
                                                }?.id
                                            },
                                            onSelectCategory = { cat ->
                                                supplierReturnCategoryName = cat?.name
                                                if (cat != null && supplierReturnProductId != null) {
                                                    val p = activeProducts.firstOrNull { it.id == supplierReturnProductId }
                                                    if (p != null && p.category != cat) {
                                                        supplierReturnProductId = null
                                                    }
                                                }
                                            },
                                            onSelectProduct = { prodId -> supplierReturnProductId = prodId },
                                            onSelectBrand = { brand -> supplierReturnBrand = brand },
                                            onNotesChange = { notes = it }
                                        )
                                    } else {
                                        Text(
                                            text = "Access denied: Supplier Empty Return is restricted to Admin only.",
                                            color = CaGasError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> {
                                    if (isAdmin) {
                                        SmartQrSupplierReplacementParamsPanel(
                                            suppliers = suppliers,
                                            selectedSupplierId = selectedSupplierId,
                                            supplierName = selectedSupplierName,
                                            activeStep = supplierReplacementStep,
                                            oldQrItem = supplierReplacementOldQr,
                                            newQrItem = supplierReplacementNewQr,
                                            notes = notes,
                                            readOnly = isReadOnly,
                                            onSelectSupplier = { sup ->
                                                selectedSupplierId = sup.id
                                                selectedSupplierName = sup.companyName
                                            },
                                            onSupplierNameChange = { typed ->
                                                selectedSupplierName = typed
                                                selectedSupplierId = activeSuppliers.firstOrNull {
                                                    it.companyName.equals(typed.trim(), ignoreCase = true)
                                                }?.id
                                            },
                                            onSelectStep = { step -> supplierReplacementStep = step },
                                            onClearOldQr = {
                                                supplierReplacementOldQr = null
                                                supplierReplacementStep = "OLD"
                                            },
                                            onClearNewQr = {
                                                supplierReplacementNewQr = null
                                                supplierReplacementStep = "NEW"
                                            },
                                            onNotesChange = { notes = it }
                                        )
                                    } else {
                                        Text(
                                            text = "Access denied: Supplier Replacement is restricted to Admin only.",
                                            color = CaGasError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> {
                                    SmartQrCustomerReplacementParamsPanel(
                                        customerName = customerName,
                                        hasSelectedCustomerProfile = selectedCustomer != null,
                                        isStaff = isStaff,
                                        deliverFromStore = deliverFromStore && !isStaff,
                                        vehicles = if (isStaff && assignedVehicle != null) listOf(assignedVehicle) else activeVehicles,
                                        selectedVehicleId = selectedFromVehicleId,
                                        activeStep = customerReplacementStep,
                                        oldQrItem = customerReplacementOldQr,
                                        newQrItem = customerReplacementNewQr,
                                        notes = notes,
                                        readOnly = isReadOnly,
                                        onCustomerNameChange = { customerName = it },
                                        onToggleDeliverFromStore = { fromStore -> deliverFromStore = fromStore && !isStaff },
                                        onSelectVehicle = { selectedFromVehicleId = it },
                                        onSelectStep = { step -> customerReplacementStep = step },
                                        onClearOldQr = {
                                            customerReplacementOldQr = null
                                            customerReplacementStep = "OLD"
                                        },
                                        onClearNewQr = {
                                            customerReplacementNewQr = null
                                            customerReplacementStep = "NEW"
                                        },
                                        onNotesChange = { notes = it }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. LIVE QR SCANNER CARD (shown whenever scanning applies)
                val showScanner = !(selectedOperation == SmartQrMasterOperation.PENDING_EMPTY && pendingEmptySubMode == "RECORD_NEW") &&
                    !(selectedOperation == SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE && fullReturnSubMode == "STORE_CONFIRM") &&
                    !(selectedOperation == SmartQrMasterOperation.EMPTY_RETURN_STORE && emptyReturnStoreSubMode == "STORE_CONFIRM")
                if (showScanner) {
                    val scannerDisplayTitle = when (selectedOperation) {
                        SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> if (supplierReplacementStep == "OLD" || supplierReplacementOldQr == null) {
                            "Step 1: Scan Old / Damaged QR"
                        } else {
                            "Step 2: Scan Replacement QR"
                        }
                        SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> if (customerReplacementStep == "OLD" || customerReplacementOldQr == null) {
                            "Step 1: Scan Old Customer QR"
                        } else {
                            "Step 2: Scan Replacement QR"
                        }
                        else -> selectedOperation.shortTitle
                    }
                    val scannerBadgeCount = when (selectedOperation) {
                        SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> listOfNotNull(supplierReplacementOldQr, supplierReplacementNewQr).size
                        SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> listOfNotNull(customerReplacementOldQr, customerReplacementNewQr).size
                        else -> scannedItems.size
                    }
                    item(key = "smart_qr_live_scanner") {
                        SmartQrLiveScannerCard(
                            operationTitle = scannerDisplayTitle,
                            accentColor = accent,
                            scannedCount = scannerBadgeCount,
                            cameraActive = cameraActive,
                            onToggleCamera = { cameraActive = !cameraActive },
                            serialInput = serialInput,
                            onSerialInputChange = { serialInput = it },
                            onScanSerialSubmit = { handleQrScan(serialInput) },
                            onCameraQrDetected = { handleQrScan(it) },
                            lastStatusMessage = statusMessage,
                            lastStatusIsError = statusIsError,
                            readOnly = isReadOnly
                        )
                    }

                    // 4. VERIFIED SCANNED CYLINDERS LIST
                    if (selectedOperation != SmartQrMasterOperation.SUPPLIER_REPLACEMENT &&
                        selectedOperation != SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT
                    ) {
                        item(key = "smart_qr_scanned_items") {
                            SmartQrScannedBatchListCard(
                                scannedItems = scannedItems,
                                onRemoveQr = { qrId -> scannedItems = scannedItems.filterNot { it.qrCodeId == qrId } }
                            )
                        }
                    }
                } else if (!statusMessage.isNullOrBlank()) {
                    item(key = "smart_qr_inline_feedback") {
                        val color = if (statusIsError) CaGasError else CaGasSuccess
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = color.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smart_qr_status_banner")
                        ) {
                            Text(
                                text = statusMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = color,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // 5. LIVE VEHICLE-TO-VEHICLE BREAKDOWN CARD (Extra Full / Extra Empty / Stock Balances)
                if (selectedOperation == SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER && v2vBreakdown != null) {
                    item(key = "smart_qr_v2v_breakdown") {
                        val fromName = activeVehicles.firstOrNull { it.id == selectedFromVehicleId }?.name ?: "Source Vehicle"
                        val toName = activeVehicles.firstOrNull { it.id == transferToVehicleId }?.name ?: "Destination Vehicle"
                        VehicleTransferBreakdownCard(
                            fromVehicleName = fromName,
                            toVehicleName = toName,
                            breakdown = v2vBreakdown!!
                        )
                    }
                }

                // 6. CONFIRM & COMMIT ATOMIC ACTION (Own LazyColumn item for reliable scrolling)
                val isStoreConfirmSubMode =
                    (selectedOperation == SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE && fullReturnSubMode == "STORE_CONFIRM") ||
                        (selectedOperation == SmartQrMasterOperation.EMPTY_RETURN_STORE && emptyReturnStoreSubMode == "STORE_CONFIRM")
                if (!isReadOnly && !isStoreConfirmSubMode) {
                    item(key = "smart_qr_confirm_actions") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val confirmLabel = when (selectedOperation) {
                                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> "Confirm Full Cylinder Delivery (${scannedItems.size} QR)"
                                SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> {
                                    val fCount = scannedItems.count { it.detectedFillStatus == CylinderFillStatus.FULL }
                                    val eCount = scannedItems.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
                                    "Confirm Customer Full Exchange (F:$fCount / E:$eCount)"
                                }
                                SmartQrMasterOperation.EMPTY_RETURN_STORE -> "Submit Empty Return to Store (${scannedItems.size} QR)"
                                SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION -> "Confirm Authorized Empty Collection (${scannedItems.size} QR)"
                                SmartQrMasterOperation.LOADING_EMPTY -> "Confirm Loading Empty (${scannedItems.size} QR)"
                                SmartQrMasterOperation.PENDING_EMPTY -> if (pendingEmptySubMode == "RECORD_NEW") {
                                    "Record Pending Empty"
                                } else {
                                    "Verify & Clear Pending Empty (${scannedItems.size} QR)"
                                }
                                SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> "Confirm Full Store Exchange (${scannedItems.size} QR)"
                                SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> "Submit Full Return to Store (${scannedItems.size} QR)"
                                SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> "Confirm Vehicle-to-Vehicle Transfer (${scannedItems.size} QR)"
                                SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> "Confirm Supplier Empty Return (${scannedItems.size} QR)"
                                SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> "Confirm Supplier Replacement"
                                SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> "Confirm Customer Cylinder Replacement"
                            }
                            val canConfirm = !isSubmitting && when {
                                selectedOperation == SmartQrMasterOperation.PENDING_EMPTY && pendingEmptySubMode == "RECORD_NEW" ->
                                    customerName.isNotBlank() && newPendingProductId > 0L
                                selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ->
                                    isAdmin && selectedSupplierName.isNotBlank() && scannedItems.isNotEmpty()
                                selectedOperation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT ->
                                    isAdmin && selectedSupplierName.isNotBlank() && supplierReplacementOldQr != null && supplierReplacementNewQr != null
                                selectedOperation == SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT ->
                                    (selectedCustomer?.name ?: customerName).isNotBlank() && customerReplacementOldQr != null && customerReplacementNewQr != null
                                else -> scannedItems.isNotEmpty()
                            }
                            Button(
                                onClick = {
                                    if (isSubmitting) return@Button
                                    scope.launch {
                                        isSubmitting = true
                                        try {
                                            val qrIds = scannedItems.map { it.qrCodeId }
                                            val effCustomerName = selectedCustomer?.name ?: customerName
                                            val effCustomerId = selectedCustomer?.id
                                            val effCustomerCode = selectedCustomer?.customerCode.orEmpty()
                                            val res = when (selectedOperation) {
                                                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY -> {
                                                    val srcVeh = if (deliverFromStore && !isStaff) null else selectedFromVehicleId
                                                    onCommitFullDelivery(
                                                        effCustomerId,
                                                        effCustomerCode,
                                                        effCustomerName,
                                                        srcVeh,
                                                        qrIds,
                                                        deliveryCreatePendingEmpty,
                                                        null,
                                                        "",
                                                        notes
                                                    )
                                                }
                                                SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE -> {
                                                    val srcVeh = if (deliverFromStore && !isStaff) null else selectedFromVehicleId
                                                    val fullQrs = scannedItems.filter { it.detectedFillStatus == CylinderFillStatus.FULL }.map { it.qrCodeId }
                                                    val emptyQrs = scannedItems.filter { it.detectedFillStatus == CylinderFillStatus.EMPTY }.map { it.qrCodeId }
                                                    onCommitCustomerFullExchange(
                                                        effCustomerId,
                                                        effCustomerCode,
                                                        effCustomerName,
                                                        srcVeh,
                                                        fullQrs,
                                                        emptyQrs,
                                                        null,
                                                        "",
                                                        notes
                                                    )
                                                }
                                                SmartQrMasterOperation.EMPTY_RETURN_STORE -> {
                                                    val src = selectedFromVehicleId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Select source vehicle."))
                                                    onSubmitEmptyReturnStorePending(src, qrIds, null, "", notes)
                                                }
                                                SmartQrMasterOperation.LOADING_EMPTY -> {
                                                    val dest = selectedToVehicleId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Select destination vehicle."))
                                                    onCommitLoadingEmpty(dest, qrIds, null, "", notes)
                                                }
                                                SmartQrMasterOperation.AUTHORIZED_EMPTY_COLLECTION -> {
                                                    val recvVeh = if (emptyReturnToStore) null else selectedToVehicleId
                                                    onCommitAuthorizedEmptyCollection(
                                                        effCustomerId,
                                                        effCustomerCode,
                                                        effCustomerName,
                                                        recvVeh,
                                                        qrIds,
                                                        null,
                                                        "",
                                                        notes
                                                    )
                                                }
                                                SmartQrMasterOperation.PENDING_EMPTY -> {
                                                    if (pendingEmptySubMode == "RECORD_NEW") {
                                                        onRecordPendingEmpty(
                                                            effCustomerName,
                                                            newPendingProductId,
                                                            newPendingBrand,
                                                            newPendingQtyInput.toIntOrNull() ?: 1,
                                                            if (isStaff) assignedVehicle?.id else selectedToVehicleId,
                                                            notes
                                                        )
                                                    } else {
                                                        val recId = selectedPendingRecordId
                                                            ?: return@launch applyOperationResult(OperationResult.ValidationError("Select a Pending Empty record."))
                                                        val recvVeh = if (isStaff) assignedVehicle?.id else null
                                                        onVerifyPendingEmptyQrReturn(recId, qrIds, recvVeh, notes)
                                                    }
                                                }
                                                SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE -> {
                                                    val dest = selectedToVehicleId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Select destination vehicle."))
                                                    onCommitFullStoreExchange(dest, qrIds, null, "", notes)
                                                }
                                                SmartQrMasterOperation.FULL_CYLINDER_RETURN_TO_STORE -> {
                                                    val src = selectedFromVehicleId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Select source vehicle."))
                                                    onSubmitFullReturnPending(src, qrIds, null, "", notes)
                                                }
                                                SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER -> {
                                                    val from = selectedFromVehicleId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Select FROM vehicle."))
                                                    val to = transferToVehicleId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Select TO vehicle."))
                                                    onCommitVehicleTransfer(
                                                        from,
                                                        to,
                                                        qrIds,
                                                        expectedFullInput.toIntOrNull() ?: 0,
                                                        expectedEmptyInput.toIntOrNull() ?: 0,
                                                        null,
                                                        "",
                                                        notes
                                                    )
                                                }
                                                SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN -> {
                                                    if (!isAdmin) {
                                                        OperationResult.ValidationError("Access denied: Supplier Empty Return is Admin only.")
                                                    } else {
                                                        onCommitSupplierEmptyReturn(
                                                            selectedSupplierId,
                                                            selectedSupplierName,
                                                            qrIds,
                                                            supplierReturnProductId,
                                                            supplierReturnBrand,
                                                            selectedSupplierReturnCategory?.displayName.orEmpty(),
                                                            notes
                                                        )
                                                    }
                                                }
                                                SmartQrMasterOperation.SUPPLIER_REPLACEMENT -> {
                                                    if (!isAdmin) {
                                                        OperationResult.ValidationError("Access denied: Supplier Replacement is Admin only.")
                                                    } else {
                                                        val oldQr = supplierReplacementOldQr?.qrCodeId
                                                            ?: return@launch applyOperationResult(OperationResult.ValidationError("Scan Old/Damaged cylinder QR first."))
                                                        val newQr = supplierReplacementNewQr?.qrCodeId
                                                            ?: return@launch applyOperationResult(OperationResult.ValidationError("Scan Replacement cylinder QR first."))
                                                        onCommitSupplierReplacement(
                                                            selectedSupplierName,
                                                            oldQr,
                                                            newQr,
                                                            notes
                                                        )
                                                    }
                                                }
                                                SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT -> {
                                                    val oldQr = customerReplacementOldQr?.qrCodeId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Scan Old/Damaged customer QR first."))
                                                    val newQr = customerReplacementNewQr?.qrCodeId
                                                        ?: return@launch applyOperationResult(OperationResult.ValidationError("Scan Replacement QR first."))
                                                    val srcVeh = if (deliverFromStore && !isStaff) null else selectedFromVehicleId
                                                    onCommitCustomerReplacement(
                                                        effCustomerId,
                                                        effCustomerCode,
                                                        effCustomerName,
                                                        srcVeh,
                                                        oldQr,
                                                        newQr,
                                                        notes
                                                    )
                                                }
                                            }
                                            applyOperationResult(res)
                                        } finally {
                                            isSubmitting = false
                                        }
                                    }
                                },
                                enabled = canConfirm,
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .testTag("smart_qr_confirm_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.size(8.dp))
                                Text(confirmLabel, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }

                            val offlineReadyQrs = when (selectedOperation) {
                                SmartQrMasterOperation.SUPPLIER_REPLACEMENT ->
                                    listOfNotNull(supplierReplacementOldQr?.qrCodeId, supplierReplacementNewQr?.qrCodeId)
                                SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT ->
                                    listOfNotNull(customerReplacementOldQr?.qrCodeId, customerReplacementNewQr?.qrCodeId)
                                else -> scannedItems.map { it.qrCodeId }
                            }
                            val canQueueOffline = when (selectedOperation) {
                                SmartQrMasterOperation.PENDING_EMPTY -> false
                                SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ->
                                    isAdmin && selectedSupplierName.isNotBlank() && offlineReadyQrs.isNotEmpty()
                                SmartQrMasterOperation.SUPPLIER_REPLACEMENT ->
                                    isAdmin && selectedSupplierName.isNotBlank() && offlineReadyQrs.size == 2
                                SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT ->
                                    (selectedCustomer?.name ?: customerName).isNotBlank() && offlineReadyQrs.size == 2
                                else -> offlineReadyQrs.isNotEmpty()
                            }
                            if (canQueueOffline) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val partyName = if (selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ||
                                                selectedOperation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT
                                            ) {
                                                selectedSupplierName
                                            } else {
                                                selectedCustomer?.name ?: customerName
                                            }
                                            val res = onEnqueueOffline(
                                                selectedOperation,
                                                offlineReadyQrs,
                                                selectedFromVehicleId,
                                                if (selectedOperation == SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER) transferToVehicleId else selectedToVehicleId,
                                                partyName,
                                                expectedFullInput.toIntOrNull() ?: 0,
                                                expectedEmptyInput.toIntOrNull() ?: 0,
                                                notes
                                            )
                                            applyOperationResult(res)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("smart_qr_queue_offline_button")
                                ) {
                                    Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text("Queue Offline for Safe Sync", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 7. SUPPLIER-WISE & CUSTOMER-WISE HISTORY CARDS
                if (isAdmin && selectedOperation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN) {
                    item(key = "smart_qr_supplier_return_history") {
                        SmartQrSupplierReturnHistoryCard(
                            batches = supplierEmptyReturnBatches,
                            filterSupplierName = ""
                        )
                    }
                } else if (isAdmin && selectedOperation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT) {
                    item(key = "smart_qr_supplier_replacement_history") {
                        SmartQrSupplierReplacementHistoryCard(
                            replacements = qrReplacements,
                            filterSupplierName = ""
                        )
                    }
                } else if (selectedOperation == SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT) {
                    item(key = "smart_qr_customer_replacement_history") {
                        SmartQrCustomerReplacementHistoryCard(
                            replacements = qrReplacements,
                            filterCustomerName = selectedCustomer?.name ?: ""
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleChipRow(
    vehicles: List<VehicleEntity>,
    selectedVehicleId: Long?,
    tagPrefix: String,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        vehicles.forEach { v ->
            FilterChip(
                selected = selectedVehicleId == v.id,
                onClick = { onSelect(v.id) },
                label = { Text(v.name, fontWeight = FontWeight.SemiBold) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}_${v.id}")
            )
        }
    }
}
