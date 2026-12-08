package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.UserRole
import com.example.data.repository.SmartExchangeCoordinator
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.components.QrProductSelectorSection
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tab 2 of **C&A SMART EXCHANGE**: Customer Empty Pending – Future Return (Section 8).
 * Supports BOTH:
 *  A. Manual Customer Search (Name, Mobile Number, Product, Brand, Pending Transaction ID)
 *  B. QR Scanner Identification (mandatory product selection -> auto-identifies linked customer pending transaction)
 * Includes Partial Return support, Multi-Product batching, and ONE final atomic SAVE ENTRY button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SmartExchangePendingReturnTabContent(
    viewerRole: UserRole,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    assignedVehicleId: Long?,
    pendingRecords: List<CustomerEmptyPendingRecordEntity>,
    onValidatePendingReturnQr: suspend (
        rawQr: String,
        selectedProductIds: Set<Long>,
        alreadyScannedItems: List<SmartExchangePendingReturnScanItem>,
        selectedPendingRecordId: Long?
    ) -> SmartExchangePendingReturnScanItem,
    onCommitPendingReturnBatch: (
        selectedProductIds: Set<Long>,
        acceptedItems: List<SmartExchangePendingReturnScanItem>,
        sourceVehicleId: Long?,
        notes: String,
        onSuccess: () -> Unit
    ) -> Unit
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedPendingRecordId by remember { mutableStateOf<Long?>(null) }
    var selectedProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var manualQrInput by remember { mutableStateOf("") }
    var cameraEnabled by remember { mutableStateOf(true) }
    var sourceVehicleId by remember(viewerRole, assignedVehicleId) {
        mutableStateOf(if (viewerRole == UserRole.STAFF) assignedVehicleId else null)
    }
    var notes by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val scannedItems = remember { mutableStateListOf<SmartExchangePendingReturnScanItem>() }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val matchingPending = remember(pendingRecords, searchQuery) {
        SmartExchangeCoordinator.searchPendingRecords(pendingRecords, searchQuery, onlyOutstanding = true)
    }
    val acceptedItems = scannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
    val canScanQr = selectedProductIds.isNotEmpty()

    fun scanReturnQr(raw: String) {
        if (raw.isBlank()) return
        if (selectedProductIds.isEmpty()) {
            feedbackBanner = true to "Select the relevant Empty Cylinder product(s) before scanning."
            return
        }
        scope.launch {
            val res = onValidatePendingReturnQr(
                raw.trim(),
                selectedProductIds,
                acceptedItems,
                selectedPendingRecordId
            )
            scannedItems.add(0, res)
            feedbackBanner = if (res.status == BatchScanStatus.ACCEPTED) {
                false to "Matched ${res.qrCodeId} → ${res.customerName} (${res.productName}) • Remaining Pending: ${res.remainingPendingAfterScan}"
            } else {
                true to "${res.status.label}: ${res.qrCodeId} — ${res.reason}"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_exchange_pending_return_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // A. MANUAL CUSTOMER SEARCH
        item(key = "pr_manual_search") {
            SmartExchangeStepCard(stepNumber = "A", title = "Manual Customer Pending Search", accentColor = RoyalElectricBlue) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Customer Name, Mobile, Product, Brand, or Tx ID") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_return_search_input")
                )
                if (matchingPending.isEmpty()) {
                    Text(
                        text = "No outstanding Customer Empty Pending records match your search.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Outstanding Pending Records (${matchingPending.size}) — Tap a record to target it (or scan QR directly below for automatic identification)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    matchingPending.take(8).forEach { rec ->
                        val isSelected = selectedPendingRecordId == rec.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) RoyalElectricBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) RoyalElectricBlue else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPendingRecordId = if (isSelected) null else rec.id
                                    if (!isSelected) {
                                        selectedProductIds = selectedProductIds + rec.productId
                                    }
                                }
                                .testTag("pending_record_card_${rec.id}")
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${rec.customerName}${if (rec.customerPhone.isNotBlank()) " • ${rec.customerPhone}" else ""}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Surface(shape = RoundedCornerShape(8.dp), color = CategoryMetallicOrange.copy(alpha = 0.16f)) {
                                        Text(
                                            text = "Pending: ${rec.emptyPendingQty}",
                                            color = CategoryMetallicOrange,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${rec.productName} • ${rec.brandCompany} • ${rec.cylinderSize}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tx: ${rec.exchangeBatchCode} • Delivered ${rec.fullDeliveredQty} • Returned ${rec.emptyReceivedQty} • ${rec.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // B. MANDATORY PRODUCT SELECTION + QR SCANNER IDENTIFICATION
        item(key = "pr_product_select") {
            QrProductSelectorSection(
                title = "B. Select Returned Empty Product(s) (Mandatory)",
                subtitle = "Select product(s) before scanning returned Empty Cylinders for automatic pending identification",
                products = products,
                selectedProductIds = selectedProductIds,
                onToggleProduct = { id ->
                    selectedProductIds = if (id in selectedProductIds) selectedProductIds - id else selectedProductIds + id
                },
                onClearSelection = { selectedProductIds = emptySet() },
                accentColor = CategoryMetallicOrange,
                tagPrefix = "pending_return_product"
            )
        }

        item(key = "pr_qr_scanner") {
            SmartExchangeStepCard(stepNumber = "B2", title = "Pending Empty QR Identification Scanner", accentColor = CategoryMetallicOrange) {
                if (viewerRole == UserRole.ADMIN && vehicles.isNotEmpty()) {
                    Text("Receiving Stock Location", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = sourceVehicleId == null,
                            onClick = { sourceVehicleId = null },
                            label = { Text("Main Store Empty Stock") }
                        )
                        vehicles.forEach { v ->
                            FilterChip(
                                selected = sourceVehicleId == v.id,
                                onClick = { sourceVehicleId = v.id },
                                label = { Text(v.name) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (canScanQr) "Scanner active — supports partial & multi-product returns" else "Locked — select product(s) above",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canScanQr) BrandGreenPrimary else CategoryMetallicOrange,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { cameraEnabled = !cameraEnabled },
                        enabled = canScanQr,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (cameraEnabled) "Pause Camera" else "Use Camera")
                    }
                }
                if (cameraEnabled) {
                    LiveQrCameraScannerBox(
                        accentColor = CategoryMetallicOrange,
                        isScanningActive = canScanQr,
                        onQrCodeDetected = { raw -> scanReturnQr(raw) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualQrInput,
                        onValueChange = { manualQrInput = it.uppercase() },
                        enabled = canScanQr,
                        label = { Text(if (canScanQr) "Returned Empty QR Serial" else "Select Product Above to Unlock") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pending_return_qr_input")
                    )
                    Button(
                        onClick = {
                            val code = manualQrInput.trim()
                            if (code.isNotBlank()) {
                                scanReturnQr(code)
                                manualQrInput = ""
                            }
                        },
                        enabled = canScanQr && manualQrInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("pending_return_qr_scan_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Pending Return QR")
                        Spacer(Modifier.width(4.dp))
                        Text("Scan", fontWeight = FontWeight.Bold)
                    }
                }
                feedbackBanner?.let { (isErr, msg) ->
                    SmartExchangeAlertBanner(isError = isErr, message = msg)
                }
            }
        }

        // Scanned Pending Return Items & Partial Return Preview
        if (scannedItems.isNotEmpty()) {
            items(scannedItems, key = { "pr_${it.qrCodeId}_${it.scannedAtMs}" }) { item ->
                val tint = when (item.status) {
                    BatchScanStatus.ACCEPTED -> BrandGreenPrimary
                    BatchScanStatus.DUPLICATE -> CategoryMetallicOrange
                    else -> BrandRedBright
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = if (item.status == BatchScanStatus.ACCEPTED) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = item.status.label,
                                    tint = tint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(item.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                                Text(item.status.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                            }
                            if (item.status == BatchScanStatus.ACCEPTED) {
                                Text(
                                    text = "${item.customerName}${if (item.customerPhone.isNotBlank()) " • ${item.customerPhone}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.productName} • ${item.brandCompany} • ${item.cylinderSize} • Tx: ${item.pendingTransactionId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Original Pending: ${item.originalPendingQty} → Remaining After Save: ${item.remainingPendingAfterScan}" +
                                        if (item.matchedAutomaticallyByQr) " (Auto-Identified by QR)" else " (Selected Pending)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandGreenPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Text(item.reason, style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                        }
                        IconButton(onClick = { scannedItems.remove(item) }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove scanned pending return")
                        }
                    }
                }
            }
        }

        // ONE FINAL SAVE ENTRY FOR PENDING RETURN BATCH
        item(key = "pr_save_entry") {
            SmartExchangeStepCard(stepNumber = "C", title = "Save Pending Return Batch", accentColor = BrandGreenPrimary) {
                Text(
                    text = "Accepted Returns Ready to Save: ${acceptedItems.size} Empty Cylinder(s). Store/Vehicle Empty Stock will increase ONLY after successful save.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Return Remarks (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        isSaving = true
                        onCommitPendingReturnBatch(
                            selectedProductIds,
                            acceptedItems,
                            sourceVehicleId,
                            notes.trim()
                        ) {
                            isSaving = false
                            scannedItems.clear()
                            feedbackBanner = false to "Pending Empty Return saved! Stock and pending balance updated."
                            notes = ""
                        }
                    },
                    enabled = !isSaving && acceptedItems.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("pending_return_save_entry_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSaving) "Saving Returns..." else "SAVE ENTRY (${acceptedItems.size} Returned)",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

/**
 * Tab 3 of **C&A SMART EXCHANGE**: View-Only History & Customer Empty Pending Register.
 * Accessible to Admin, Permitted Staff, Owner View, and Supervisor (zero write/edit actions).
 */
@Composable
internal fun SmartExchangeHistoryAndPendingTabContent(
    pendingRecords: List<CustomerEmptyPendingRecordEntity>,
    auditEvents: List<QrSmartAuditEventEntity>,
    viewerRole: UserRole = UserRole.OWNER_VIEW,
    onAdminCorrectTransaction: ((txId: String, correctionSummary: String, reason: String) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var showOnlyOutstanding by remember { mutableStateOf(true) }
    var correctingTxId by remember { mutableStateOf<String?>(null) }
    var correctionSummary by remember { mutableStateOf("") }
    var correctionReason by remember { mutableStateOf("") }

    val isAdmin = viewerRole == UserRole.ADMIN

    val filteredPending = remember(pendingRecords, searchQuery, showOnlyOutstanding) {
        SmartExchangeCoordinator.searchPendingRecords(pendingRecords, searchQuery, onlyOutstanding = showOnlyOutstanding)
    }
    val smartExchangeEvents = remember(auditEvents, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        auditEvents.filter { ev ->
            (ev.eventType == "SMART_EXCHANGE_SAVE" ||
                ev.eventType == "SMART_EXCHANGE_PENDING_RETURN" ||
                ev.eventType == "SMART_EXCHANGE_DRAFT_QR_REMOVED" ||
                ev.eventType == "SMART_EXCHANGE_ADMIN_CORRECTION") &&
                (q.isBlank() || ev.details.lowercase(Locale.US).contains(q) || ev.transactionId.lowercase(Locale.US).contains(q))
        }.take(80)
    }
    val timeFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    if (correctingTxId != null && isAdmin && onAdminCorrectTransaction != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { correctingTxId = null },
            title = { Text("Admin Audit Correction", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Original transaction ($correctingTxId) is preserved intact. This appends a permanent Admin correction record.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = correctionSummary,
                        onValueChange = { correctionSummary = it },
                        label = { Text("Correction Details *") },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth().testTag("smart_exchange_admin_corr_summary")
                    )
                    OutlinedTextField(
                        value = correctionReason,
                        onValueChange = { correctionReason = it },
                        label = { Text("Reason for Correction *") },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth().testTag("smart_exchange_admin_corr_reason")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tx = correctingTxId ?: return@Button
                        onAdminCorrectTransaction(tx, correctionSummary.trim(), correctionReason.trim())
                        correctingTxId = null
                        correctionSummary = ""
                        correctionReason = ""
                    },
                    enabled = correctionSummary.isNotBlank() && correctionReason.isNotBlank(),
                    modifier = Modifier.testTag("smart_exchange_admin_corr_confirm")
                ) {
                    Text("Save Audit Correction", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { correctingTxId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_exchange_history_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "hist_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Customer, Mobile, Product, Brand, or Tx ID") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showOnlyOutstanding,
                        onClick = { showOnlyOutstanding = true },
                        label = { Text("Open / Partial Pending") }
                    )
                    FilterChip(
                        selected = !showOnlyOutstanding,
                        onClick = { showOnlyOutstanding = false },
                        label = { Text("All Pending Records (${pendingRecords.size})") }
                    )
                }
            }
        }

        item(key = "hist_pending_header") {
            Text(
                text = "Customer Empty Pending List (${filteredPending.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (filteredPending.isEmpty()) {
            item(key = "hist_pending_empty") {
                Text(
                    text = "No matching Customer Empty Pending records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(filteredPending, key = { "hist_p_${it.id}" }) { rec ->
                val statusColor = when (rec.status) {
                    "CLEARED" -> BrandGreenPrimary
                    "PARTIAL" -> RoyalElectricBlue
                    else -> CategoryMetallicOrange
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${rec.customerName}${if (rec.customerPhone.isNotBlank()) " • ${rec.customerPhone}" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.16f)) {
                                Text(
                                    text = "${rec.status} (${rec.emptyPendingQty})",
                                    color = statusColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${rec.productName} • ${rec.brandCompany} • ${rec.cylinderSize}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tx: ${rec.exchangeBatchCode} • Full: ${rec.fullDeliveredQty} | Returned: ${rec.emptyReceivedQty} | Pending: ${rec.emptyPendingQty}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "By ${rec.staffName} • ${rec.businessDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "hist_tx_header") {
            Spacer(Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Smart Exchange & Audit History (${smartExchangeEvents.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (smartExchangeEvents.isEmpty()) {
            item(key = "hist_tx_empty") {
                Text(
                    text = "No Smart Exchange transactions recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(smartExchangeEvents, key = { "hist_ev_${it.id}" }) { ev ->
                val (label, tint) = when (ev.eventType) {
                    "SMART_EXCHANGE_PENDING_RETURN" -> "PENDING EMPTY RETURN" to CategoryMetallicOrange
                    "SMART_EXCHANGE_DRAFT_QR_REMOVED" -> "DRAFT QR REMOVED (AUDITED)" to BrandRedBright
                    "SMART_EXCHANGE_ADMIN_CORRECTION" -> "ADMIN AUDIT CORRECTION" to BrandGreenPrimary
                    else -> "C&A SMART EXCHANGE" to RoyalElectricBlue
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = tint
                            )
                            Text(
                                text = ev.transactionId.ifBlank { ev.activeQrCodeId },
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(ev.details, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ev.actorName} (${ev.actorRole}) • ${timeFormatter.format(Date(ev.timestampMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (isAdmin && onAdminCorrectTransaction != null && ev.eventType == "SMART_EXCHANGE_SAVE" && ev.transactionId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { correctingTxId = ev.transactionId },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("smart_exchange_admin_correct_${ev.transactionId}")
                                ) {
                                    Text("Correct", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
