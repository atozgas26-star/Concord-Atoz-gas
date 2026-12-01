package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.ProductBatchBreakdownRow
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.UserRole
import com.example.data.repository.QrSmartWorkflowCoordinator
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.components.QrProductSelectorSection
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch

/**
 * Universal Multi-Cylinder Batch QR Scanner (Camera + Photo/Gallery QR + Manual QR ID input).
 * Available to EVERY Staff account and Admin.
 * Supports continuous multi-cylinder scanning, inline Missing/Damaged QR sticker generation,
 * auto-displayed assigned driver per vehicle, Confirm Store Receive, and ONE atomic SAVE ENTRY.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UniversalSmartBatchQrScreen(
    viewerRole: UserRole,
    actorDisplayName: String,
    initialWorkflow: SmartQrBatchWorkflow = SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE,
    allowedWorkflows: List<SmartQrBatchWorkflow>? = null,
    vehicles: List<VehicleEntity>,
    users: List<UserAccountEntity> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    assignedVehicleId: Long?,
    isManualStockUnlocked: Boolean = false,
    onValidateQr: suspend (
        rawQr: String,
        workflow: SmartQrBatchWorkflow,
        alreadyAccepted: Set<String>,
        sourceVehicleId: Long?,
        targetVehicleId: Long?,
        customerName: String,
        allowedProductIds: Set<Long>
    ) -> BatchScanItemResult,
    onCommitBatch: (
        workflow: SmartQrBatchWorkflow,
        qrCodeIds: List<String>,
        sourceVehicleId: Long?,
        targetVehicleId: Long?,
        customerName: String,
        customerPhone: String,
        supplierName: String,
        notes: String,
        allowedProductIds: Set<Long>,
        onSuccess: () -> Unit
    ) -> Unit,
    onGenerateReplacementQrsInline: ((
        productId: Long,
        count: Int,
        oldQr: String,
        customerName: String,
        vehicleId: Long?,
        reason: String,
        onGenerated: (List<String>) -> Unit
    ) -> Unit)? = null,
    onSwitchToManualEntry: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    val isReadOnly = viewerRole.isReadOnlyRole || viewerRole == UserRole.GUEST

    val availableWorkflows = remember(viewerRole, actorDisplayName, allowedWorkflows) {
        allowedWorkflows ?: SmartQrBatchWorkflow.entries.filter { wf ->
            when {
                viewerRole == UserRole.ADMIN -> true
                wf.isAdminOnly -> false
                wf == SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT || wf == SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN ->
                    QrSmartWorkflowCoordinator.canAccessJinuRefilling(viewerRole, actorDisplayName)
                else -> true
            }
        }
    }

    var selectedWorkflow by remember(initialWorkflow, availableWorkflows) {
        mutableStateOf(
            if (initialWorkflow in availableWorkflows) initialWorkflow
            else availableWorkflows.firstOrNull() ?: SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE
        )
    }

    var sourceVehicleId by remember(assignedVehicleId, vehicles) {
        mutableStateOf(assignedVehicleId ?: vehicles.firstOrNull()?.id)
    }
    var targetVehicleId by remember(vehicles, sourceVehicleId) {
        mutableStateOf(vehicles.firstOrNull { it.id != sourceVehicleId }?.id)
    }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var supplierName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var manualQrInput by remember { mutableStateOf("") }
    var selectedProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var isScanningActive by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    val scannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var lastAlertBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showInlineQrDialog by remember { mutableStateOf(false) }
    var inlineQrCountText by remember { mutableStateOf("1") }
    var inlineOldQrText by remember { mutableStateOf("") }
    var inlineReasonText by remember { mutableStateOf("Missing / damaged QR sticker") }

    val driverNameByUserId = remember(users) { users.associate { it.id to it.displayName } }
    fun vehicleLabel(v: VehicleEntity): String {
        val driver = driverNameByUserId[v.staffUserId]
        return if (!driver.isNullOrBlank()) "${v.name} • $driver" else v.name
    }

    val canScanQr = !isReadOnly && selectedProductIds.isNotEmpty()
    val acceptedItems = scannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
    val acceptedQrSet = acceptedItems.map { it.qrCodeId }.toSet()
    val duplicateCount = scannedItems.count { it.status == BatchScanStatus.DUPLICATE }
    val invalidCount = scannedItems.count { it.status == BatchScanStatus.INVALID }
    val mismatchCount = scannedItems.count { it.status == BatchScanStatus.PRODUCT_MISMATCH }
    val pendingCount = scannedItems.count { it.status == BatchScanStatus.PENDING_REGISTRATION }
    val acceptedFullCount = acceptedItems.count { it.detectedFillStatus == CylinderFillStatus.FULL }
    val acceptedEmptyCount = acceptedItems.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
    val estimatedEmptyPending = if (selectedWorkflow == SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE) {
        (acceptedFullCount - acceptedEmptyCount).coerceAtLeast(0)
    } else 0

    val breakdownRows = remember(acceptedItems.toList()) {
        acceptedItems.groupBy {
            Triple(it.productName.ifBlank { "Product" }, it.brandCompany.ifBlank { "Standard" }, it.cylinderSize)
        }.map { (key, list) ->
            ProductBatchBreakdownRow(
                productName = key.first,
                brandCompany = key.second,
                cylinderSize = key.third,
                fullCount = list.count { it.detectedFillStatus == CylinderFillStatus.FULL },
                emptyCount = list.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
            )
        }
    }

    fun handleQrDetected(raw: String) {
        if (isReadOnly || raw.isBlank()) return
        if (selectedProductIds.isEmpty()) {
            lastAlertBanner = true to "Select at least one gas product (LPG or Industrial) before scanning."
            return
        }
        scope.launch {
            val res = onValidateQr(
                raw.trim(),
                selectedWorkflow,
                acceptedQrSet,
                sourceVehicleId,
                targetVehicleId,
                customerName.trim(),
                selectedProductIds
            )
            if (res.status == BatchScanStatus.ACCEPTED) {
                scannedItems.add(0, res)
                lastAlertBanner = false to "Accepted ${res.qrCodeId} • ${res.productName} (${res.detectedFillStatus?.label ?: ""})"
            } else {
                // Record error/duplicate/mismatch/pending result clearly without corrupting accepted list
                scannedItems.add(0, res)
                lastAlertBanner = true to "${res.status.label}: ${res.qrCodeId} — ${res.reason}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Smart Batch QR Scanner", fontWeight = FontWeight.ExtraBold)
                        Text(
                            selectedWorkflow.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("smart_batch_qr_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (onSwitchToManualEntry != null && isManualStockUnlocked) {
                        OutlinedButton(
                            onClick = onSwitchToManualEntry,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("switch_to_manual_entry_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manual", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isReadOnly) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CategoryMetallicOrange.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, CategoryMetallicOrange)
                    ) {
                        Text(
                            text = "${viewerRole.displayLabel} is strictly read-only. Batch QR stock submission is disabled.",
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Workflow selector chips (when multiple workflows available)
            if (availableWorkflows.size > 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Operation Workflow", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableWorkflows.forEach { wf ->
                                FilterChip(
                                    selected = selectedWorkflow == wf,
                                    onClick = {
                                        if (selectedWorkflow != wf) {
                                            selectedWorkflow = wf
                                            scannedItems.clear()
                                            lastAlertBanner = null
                                        }
                                    },
                                    label = { Text(wf.title.removeSuffix(" (QR Batch)"), style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("wf_chip_${wf.name}")
                                )
                            }
                        }
                        Text(
                            text = selectedWorkflow.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Context fields (Vehicle, Target Vehicle, Customer, Supplier)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (selectedWorkflow.requiresVehicle ||
                            selectedWorkflow == SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE ||
                            selectedWorkflow == SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION ||
                            selectedWorkflow == SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN ||
                            selectedWorkflow == SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY
                        ) {
                            Text(
                                if (selectedWorkflow == SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE) {
                                    "Destination Vehicle & Assigned Driver"
                                } else {
                                    "Source / Assigned Vehicle & Driver"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                vehicles.forEach { v ->
                                    FilterChip(
                                        selected = sourceVehicleId == v.id,
                                        onClick = { sourceVehicleId = v.id },
                                        label = { Text(vehicleLabel(v), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        if (selectedWorkflow.requiresTargetVehicle) {
                            Text("Target Receiving Vehicle & Driver", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                vehicles.filter { it.id != sourceVehicleId }.forEach { v ->
                                    FilterChip(
                                        selected = targetVehicleId == v.id,
                                        onClick = { targetVehicleId = v.id },
                                        label = { Text(vehicleLabel(v), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        if (selectedWorkflow.requiresCustomerName || selectedWorkflow == SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR) {
                            OutlinedTextField(
                                value = customerName,
                                onValueChange = { customerName = it },
                                label = {
                                    Text(if (selectedWorkflow.requiresCustomerName) "Customer Name *" else "Source / Customer Name (Optional)")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("batch_customer_name_input")
                            )
                            OutlinedTextField(
                                value = customerPhone,
                                onValueChange = { customerPhone = it },
                                label = { Text("Customer Phone (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (selectedWorkflow.requiresSupplierName) {
                            OutlinedTextField(
                                value = supplierName,
                                onValueChange = { supplierName = it },
                                label = { Text("Supplier / Refill Plant Name *") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("batch_supplier_name_input")
                            )
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Remarks / Reference (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Mandatory Product Selection BEFORE QR Scanning
            if (!isReadOnly) {
                item(key = "batch_mandatory_product_selector") {
                    QrProductSelectorSection(
                        title = "Step 1: Select Gas Products (Mandatory)",
                        subtitle = "Select one or multiple LPG / Industrial products to enable QR scanning",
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
                        accentColor = RoyalElectricBlue,
                        tagPrefix = "batch_product_select"
                    )
                }

                // Live Camera + Photo/Gallery QR Scanner + Manual QR ID Input (Unlocked only after product selection)
                item(key = "batch_qr_scanner_block") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveQrCameraScannerBox(
                            accentColor = RoyalElectricBlue,
                            isScanningActive = isScanningActive && canScanQr,
                            onQrCodeDetected = { raw -> handleQrDetected(raw) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualQrInput,
                                onValueChange = { manualQrInput = it.uppercase() },
                                enabled = canScanQr,
                                label = {
                                    Text(
                                        if (canScanQr) "Scan / Type QR Serial (e.g. CAGAS-000001)"
                                        else "Select Product Above to Unlock QR Scan"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("batch_manual_qr_input")
                            )
                            Button(
                                onClick = {
                                    val code = manualQrInput.trim()
                                    if (code.isNotBlank()) {
                                        handleQrDetected(code)
                                        manualQrInput = ""
                                    }
                                },
                                enabled = canScanQr && manualQrInput.isNotBlank(),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("batch_add_qr_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Add QR")
                                Spacer(Modifier.width(4.dp))
                                Text("Scan", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (onGenerateReplacementQrsInline != null &&
                            selectedWorkflow in setOf(
                                SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION,
                                SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN,
                                SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE,
                                SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR
                            )
                        ) {
                            OutlinedButton(
                                onClick = { showInlineQrDialog = true },
                                enabled = canScanQr,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("batch_inline_generate_qr_button")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = "Generate Replacement QR", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Generate New QR (Missing / Damaged Sticker)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Live Validation Feedback Banner
            lastAlertBanner?.let { (isErr, msg) ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isErr) BrandRedBright.copy(alpha = 0.14f) else BrandGreenPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (isErr) BrandRedBright else BrandGreenPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isErr) Icons.Default.Warning else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (isErr) BrandRedBright else BrandGreenPrimary
                            )
                            Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Live Batch Summary Counters
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Live Batch Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            if (scannedItems.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        scannedItems.clear()
                                        lastAlertBanner = null
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BatchCountChip("Accepted", acceptedItems.size, BrandGreenPrimary, Modifier.weight(1f))
                            BatchCountChip("Full", acceptedFullCount, RoyalElectricBlue, Modifier.weight(1f))
                            BatchCountChip("Empty", acceptedEmptyCount, CategoryMetallicOrange, Modifier.weight(1f))
                            BatchCountChip("Rejected", duplicateCount + invalidCount + mismatchCount + pendingCount, BrandRedBright, Modifier.weight(1f))
                        }
                        if (selectedWorkflow == SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE && acceptedFullCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (estimatedEmptyPending > 0) CategoryMetallicOrange.copy(alpha = 0.16f) else BrandGreenPrimary.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Auto Empty Pending Calculation: $acceptedFullCount Full Delivered − $acceptedEmptyCount Empty Returned = $estimatedEmptyPending Empty Pending",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        if (breakdownRows.isNotEmpty()) {
                            Text("Product / Brand / Size Breakdown", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            breakdownRows.forEach { row ->
                                Text(
                                    text = "• ${row.productName} (${row.brandCompany} ${row.cylinderSize}): Full ${row.fullCount}, Empty ${row.emptyCount}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // ONE Atomic SAVE ENTRY Button
            if (!isReadOnly) {
                item {
                    val canSave = acceptedItems.isNotEmpty() && !isSaving &&
                        (!selectedWorkflow.requiresCustomerName || customerName.isNotBlank()) &&
                        (!selectedWorkflow.requiresSupplierName || supplierName.isNotBlank()) &&
                        (!selectedWorkflow.requiresTargetVehicle || targetVehicleId != null)
                    val isConfirmStoreReceive = selectedWorkflow == SmartQrBatchWorkflow.VEHICLE_EMPTY_RETURN_TO_STORE
                    Button(
                        onClick = {
                            isSaving = true
                            onCommitBatch(
                                selectedWorkflow,
                                acceptedItems.map { it.qrCodeId },
                                sourceVehicleId,
                                targetVehicleId,
                                customerName.trim(),
                                customerPhone.trim(),
                                supplierName.trim(),
                                notes.trim(),
                                selectedProductIds
                            ) {
                                isSaving = false
                                scannedItems.clear()
                                lastAlertBanner = false to if (isConfirmStoreReceive) {
                                    "Store Receive Confirmed! Vehicle Empty deducted & Main Store Empty updated."
                                } else {
                                    "Batch saved atomically! Ready for next scan."
                                }
                            }
                        },
                        enabled = canSave,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("smart_batch_save_entry_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isSaving -> "Saving Batch..."
                                isConfirmStoreReceive -> "CONFIRM STORE RECEIVE (${acceptedItems.size} Empty)"
                                else -> "SAVE ENTRY (${acceptedItems.size} Cylinder${if (acceptedItems.size == 1) "" else "s"})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Scanned List (Accepted + Rejected Audit Items)
            items(scannedItems, key = { "${it.qrCodeId}_${it.scannedAtMs}" }) { item ->
                val badgeColor = when (item.status) {
                    BatchScanStatus.ACCEPTED -> BrandGreenPrimary
                    BatchScanStatus.DUPLICATE -> CategoryMetallicOrange
                    BatchScanStatus.INVALID -> BrandRedBright
                    BatchScanStatus.PRODUCT_MISMATCH -> BrandRedBright
                    BatchScanStatus.PENDING_REGISTRATION -> RoyalElectricBlue
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = if (item.status == BatchScanStatus.ACCEPTED) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = item.status.label,
                                    tint = badgeColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(item.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                                Surface(shape = RoundedCornerShape(6.dp), color = badgeColor.copy(alpha = 0.16f)) {
                                    Text(
                                        text = item.status.label.uppercase(),
                                        color = badgeColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (item.productName.isNotBlank()) {
                                Text(
                                    text = "${item.productName} • ${item.brandCompany} • ${item.cylinderSize} • ${item.detectedFillStatus?.label ?: ""} @ ${item.detectedLocation?.label ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.reason.isNotBlank()) {
                                Text(item.reason, style = MaterialTheme.typography.labelSmall, color = badgeColor)
                            }
                        }
                        IconButton(onClick = { scannedItems.remove(item) }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove scanned item")
                        }
                    }
                }
            }
        }
    }

    if (showInlineQrDialog && onGenerateReplacementQrsInline != null) {
        val targetProdId = selectedProductIds.firstOrNull()
        val targetProdName = products.firstOrNull { it.id == targetProdId }?.name ?: "Selected Product"
        AlertDialog(
            onDismissRequest = { showInlineQrDialog = false },
            title = { Text("Generate New QR (Missing / Damaged)", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Product: $targetProdName • Generates unique official C&A GAS QR(s) inline with zero Admin pre-registration wait, ready to verify in this batch.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = inlineQrCountText,
                        onValueChange = { inlineQrCountText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Quantity of Replacement QRs (1–50)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inlineOldQrText,
                        onValueChange = { inlineOldQrText = it.uppercase() },
                        label = { Text("Old Damaged QR ID (Optional — retires old QR)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inlineReasonText,
                        onValueChange = { inlineReasonText = it },
                        label = { Text("Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pid = targetProdId ?: return@Button
                        val qty = inlineQrCountText.toIntOrNull()?.coerceIn(1, 50) ?: 1
                        showInlineQrDialog = false
                        onGenerateReplacementQrsInline(
                            pid,
                            if (inlineOldQrText.isNotBlank()) 1 else qty,
                            inlineOldQrText.trim(),
                            customerName.trim(),
                            sourceVehicleId,
                            inlineReasonText.trim()
                        ) { newQrs ->
                            newQrs.forEach { qr -> handleQrDetected(qr) }
                            inlineOldQrText = ""
                            inlineQrCountText = "1"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                ) {
                    Text("Generate & Scan Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInlineQrDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BatchCountChip(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}
