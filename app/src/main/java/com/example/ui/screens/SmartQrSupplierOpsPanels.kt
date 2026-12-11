package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.CylinderLocationType
import com.example.data.model.ProductCategory
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatAuditDateTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestampMs))
}

/**
 * Shared Supplier selector chip row (reusing Supplier Master records) with fallback name input.
 */
@Composable
internal fun SupplierSelectorBlock(
    suppliers: List<SupplierEntity>,
    selectedSupplierId: Long?,
    supplierName: String,
    tagPrefix: String,
    readOnly: Boolean,
    onSelectSupplier: (SupplierEntity) -> Unit,
    onSupplierNameChange: (String) -> Unit
) {
    val activeSuppliers = remember(suppliers) { suppliers.filter { it.isActive } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Select Supplier",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        if (activeSuppliers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeSuppliers.forEach { sup ->
                    val chosen = selectedSupplierId == sup.id ||
                        (selectedSupplierId == null && supplierName.equals(sup.companyName, ignoreCase = true))
                    FilterChip(
                        selected = chosen,
                        onClick = { if (!readOnly) onSelectSupplier(sup) },
                        label = { Text(sup.companyName, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_chip_${sup.id}")
                    )
                }
            }
        }
        OutlinedTextField(
            value = supplierName,
            onValueChange = { if (!readOnly) onSupplierNameChange(it) },
            label = { Text(if (activeSuppliers.isEmpty()) "Supplier Name" else "Selected / Custom Supplier") },
            singleLine = true,
            enabled = !readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_input")
        )
    }
}

/**
 * Parameters panel for **Supplier Empty Return** inside Smart QR Scan.
 * Strictly QR-driven (zero manual quantity inputs):
 * - Select Supplier
 * - Select Cylinder Category & Gas Type / Product (+ optional Brand lock)
 * - Live scanned quantity counter showing exact Store Empty deduction
 */
@Composable
internal fun SmartQrSupplierEmptyReturnParamsPanel(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    selectedSupplierId: Long?,
    supplierName: String,
    selectedCategory: ProductCategory?,
    selectedProductId: Long?,
    selectedBrand: String,
    scannedCount: Int,
    notes: String,
    readOnly: Boolean,
    onSelectSupplier: (SupplierEntity) -> Unit,
    onSupplierNameChange: (String) -> Unit,
    onSelectCategory: (ProductCategory?) -> Unit,
    onSelectProduct: (Long?) -> Unit,
    onSelectBrand: (String) -> Unit,
    onNotesChange: (String) -> Unit
) {
    val activeProducts = remember(products) { products.filter { it.isActive } }
    val availableCategories = remember(activeProducts) {
        activeProducts.map { it.category }.distinct()
    }
    val filteredProducts = remember(activeProducts, selectedCategory) {
        if (selectedCategory == null) activeProducts
        else activeProducts.filter { it.category == selectedCategory }
    }
    val brandChoices = remember(selectedCategory) {
        if (selectedCategory == ProductCategory.COOKING_GAS) {
            listOf("", "Arab Gas", "Emirates Gas")
        } else {
            listOf("", "Arab Gas", "Emirates Gas", "C&A GAS")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Scan Empty cylinders from Main Store to return to Supplier. Store Empty stock decreases atomically on confirmation.",
            style = MaterialTheme.typography.labelSmall,
            color = CaGasDeepBlue,
            fontWeight = FontWeight.SemiBold
        )

        SupplierSelectorBlock(
            suppliers = suppliers,
            selectedSupplierId = selectedSupplierId,
            supplierName = supplierName,
            tagPrefix = "smart_qr_sup_ret_supplier",
            readOnly = readOnly,
            onSelectSupplier = onSelectSupplier,
            onSupplierNameChange = onSupplierNameChange
        )

        Text(
            text = "Cylinder Category",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { if (!readOnly) onSelectCategory(null) },
                label = { Text("All Categories") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("smart_qr_sup_ret_cat_ALL")
            )
            availableCategories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { if (!readOnly) onSelectCategory(cat) },
                    label = { Text(cat.displayName) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_qr_sup_ret_cat_${cat.name}")
                )
            }
        }

        Text(
            text = "Gas Type / Product",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedProductId == null,
                onClick = { if (!readOnly) onSelectProduct(null) },
                label = { Text("Auto-Detect QR") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("smart_qr_sup_ret_prod_ALL")
            )
            filteredProducts.forEach { prod ->
                FilterChip(
                    selected = selectedProductId == prod.id,
                    onClick = { if (!readOnly) onSelectProduct(prod.id) },
                    label = { Text(prod.name) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_qr_sup_ret_prod_${prod.id}")
                )
            }
        }

        Text(
            text = "Brand Filter (Optional)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            brandChoices.forEach { brand ->
                val label = brand.ifBlank { "Any Brand" }
                FilterChip(
                    selected = selectedBrand.equals(brand, ignoreCase = true),
                    onClick = { if (!readOnly) onSelectBrand(brand) },
                    label = { Text(label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_qr_sup_ret_brand_${brand.ifBlank { "ANY" }}")
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { if (!readOnly) onNotesChange(it) },
            label = { Text("Return Remarks / Gate Pass (Optional)") },
            singleLine = true,
            enabled = !readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_sup_ret_notes_input")
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = CaGasPrimaryBlue.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_sup_ret_summary_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Supplier: ${supplierName.ifBlank { "Not Selected" }}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CaGasDeepBlue,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Total Scanned: $scannedCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = CaGasPrimaryBlue
                )
            }
        }
    }
}

/**
 * Parameters & Dual-QR Status Panel for **Supplier Replacement** inside Smart QR Scan.
 * Guides Admin & Staff cleanly through:
 *  1. Select Supplier
 *  2. Scan Old / Damaged Cylinder QR (must be active registered QR)
 *  3. Scan Replacement Cylinder QR (must NOT be same QR or already-active QR)
 */
@Composable
internal fun SmartQrSupplierReplacementParamsPanel(
    suppliers: List<SupplierEntity>,
    selectedSupplierId: Long?,
    supplierName: String,
    activeStep: String, // "OLD" or "NEW"
    oldQrItem: BatchScanItemResult?,
    newQrItem: BatchScanItemResult?,
    notes: String,
    readOnly: Boolean,
    onSelectSupplier: (SupplierEntity) -> Unit,
    onSupplierNameChange: (String) -> Unit,
    onSelectStep: (String) -> Unit,
    onClearOldQr: () -> Unit,
    onClearNewQr: () -> Unit,
    onNotesChange: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Scan Old/Damaged cylinder QR then scan Replacement cylinder QR. Links both serials and preserves stock balance with zero double-counting.",
            style = MaterialTheme.typography.labelSmall,
            color = CaGasPrimaryBlue,
            fontWeight = FontWeight.SemiBold
        )

        SupplierSelectorBlock(
            suppliers = suppliers,
            selectedSupplierId = selectedSupplierId,
            supplierName = supplierName,
            tagPrefix = "smart_qr_sup_rep_supplier",
            readOnly = readOnly,
            onSelectSupplier = onSelectSupplier,
            onSupplierNameChange = onSupplierNameChange
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeStep == "OLD",
                onClick = { onSelectStep("OLD") },
                label = {
                    Text(
                        text = if (oldQrItem != null) "1. Old QR ✓" else "1. Scan Old QR",
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("smart_qr_sup_rep_step_old")
            )
            FilterChip(
                selected = activeStep == "NEW",
                onClick = { onSelectStep("NEW") },
                label = {
                    Text(
                        text = if (newQrItem != null) "2. New QR ✓" else "2. Scan New QR",
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("smart_qr_sup_rep_step_new")
            )
        }

        // Step 1 Verified Card (Old / Damaged Cylinder)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (oldQrItem != null) CaGasWarning.copy(alpha = 0.12f)
            else if (isDark) ObsidianSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(
                width = if (activeStep == "OLD") 1.5.dp else 1.dp,
                color = if (oldQrItem != null) CaGasWarning else if (activeStep == "OLD") CaGasPrimaryBlue else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_sup_rep_old_card")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (oldQrItem != null) Icons.Default.CheckCircle else Icons.Default.QrCodeScanner,
                        contentDescription = "Old Cylinder QR",
                        tint = if (oldQrItem != null) CaGasWarning else CaGasPrimaryBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (oldQrItem != null) "OLD / DAMAGED: ${oldQrItem.qrCodeId}" else "Step 1: Scan Old / Damaged Cylinder QR",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (oldQrItem != null) {
                                "${oldQrItem.productName} • ${oldQrItem.brandCompany.ifBlank { "C&A GAS" }} • ${oldQrItem.detectedFillStatus?.label ?: ""} @ ${oldQrItem.detectedLocation?.label ?: ""}"
                            } else {
                                "Will be marked returned to supplier & retired"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (oldQrItem != null && !readOnly) {
                    IconButton(
                        onClick = onClearOldQr,
                        modifier = Modifier.testTag("smart_qr_sup_rep_clear_old")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Old QR", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Step 2 Verified Card (Replacement Cylinder)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (newQrItem != null) CaGasSuccess.copy(alpha = 0.12f)
            else if (isDark) ObsidianSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(
                width = if (activeStep == "NEW") 1.5.dp else 1.dp,
                color = if (newQrItem != null) CaGasSuccess else if (activeStep == "NEW") CaGasPrimaryBlue else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_sup_rep_new_card")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (newQrItem != null) Icons.Default.Verified else Icons.Default.QrCodeScanner,
                        contentDescription = "Replacement Cylinder QR",
                        tint = if (newQrItem != null) CaGasSuccess else CaGasElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (newQrItem != null) "REPLACEMENT QR: ${newQrItem.qrCodeId}" else "Step 2: Scan Replacement Cylinder QR",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (newQrItem != null && oldQrItem != null) {
                                "Will register as ${oldQrItem.productName} (${oldQrItem.brandCompany.ifBlank { "C&A GAS" }}) • Zero double-counting"
                            } else {
                                "Must be a new / unused QR (already-active QRs blocked)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (newQrItem != null && !readOnly) {
                    IconButton(
                        onClick = onClearNewQr,
                        modifier = Modifier.testTag("smart_qr_sup_rep_clear_new")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Replacement QR", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (oldQrItem != null && newQrItem != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CaGasSuccess.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, CaGasSuccess.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_qr_sup_rep_link_preview")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = CaGasSuccess, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${oldQrItem.qrCodeId} → ${newQrItem.qrCodeId} • Stock Balance Unchanged (No Double-Count)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = CaGasSuccess
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { if (!readOnly) onNotesChange(it) },
            label = { Text("Replacement Reason / Damage Notes (Optional)") },
            singleLine = true,
            enabled = !readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_sup_rep_notes_input")
        )
    }
}

/**
 * Supplier-wise Empty Return History Card showing date, time, user, supplier,
 * cylinder QR serials, and returned quantity.
 */
@Composable
internal fun SmartQrSupplierReturnHistoryCard(
    batches: List<SupplierEmptyReturnBatchEntity>,
    filterSupplierName: String = "",
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val filtered = remember(batches, filterSupplierName) {
        val confirmed = batches.filter { it.handoverScannedQty > 0 || it.qrSerialsCsv.isNotBlank() }
        if (filterSupplierName.isBlank()) confirmed
        else confirmed.filter { it.supplierName.equals(filterSupplierName.trim(), ignoreCase = true) }
    }
    val supplierTotals = remember(batches) {
        batches.filter { it.handoverScannedQty > 0 }
            .groupBy { it.supplierName.ifBlank { "Supplier" } }
            .mapValues { (_, list) -> list.sumOf { it.handoverScannedQty } }
            .toList()
            .sortedByDescending { it.second }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianElevated else Color.White,
        border = BorderStroke(1.dp, CaGasDeepBlue.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_supplier_return_history_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = "Supplier Return History", tint = CaGasDeepBlue, modifier = Modifier.size(18.dp))
                Text(
                    text = "Supplier-Wise Empty Return History (${filtered.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (supplierTotals.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    supplierTotals.forEach { (sup, total) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CaGasPrimaryBlue.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "$sup: $total Empty",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CaGasPrimaryBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Text(
                    text = if (filterSupplierName.isBlank()) "No Supplier Empty Returns recorded yet."
                    else "No Empty Returns recorded for $filterSupplierName yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider()
                filtered.take(12).forEach { batch ->
                    val ts = if (batch.handoverConfirmedAtMs > 0L) batch.handoverConfirmedAtMs else batch.preparedAtMs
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Store, contentDescription = null, tint = CaGasDeepBlue, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${batch.supplierName} • ${batch.returnReference}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = CaGasPrimaryBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CaGasSuccess.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Qty: ${batch.handoverScannedQty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CaGasSuccess,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${batch.productName} (${batch.brandName}) • ${batch.categoryName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Date/Time: ${formatAuditDateTime(ts).ifBlank { batch.businessDate }} • By: ${batch.verifiedByName.ifBlank { batch.preparedByName }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (batch.qrSerialsCsv.isNotBlank()) {
                            Text(
                                text = "QR Serials: ${batch.qrSerialsCsv}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CaGasDeepBlue,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Supplier Cylinder Replacement History Card showing Old QR → New QR,
 * supplier, product/brand, date/time, and user.
 */
@Composable
internal fun SmartQrSupplierReplacementHistoryCard(
    replacements: List<QrReplacementHistoryEntity>,
    filterSupplierName: String = "",
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val filtered = remember(replacements, filterSupplierName) {
        val supplierOnly = replacements.filter {
            !it.locationType.equals(CylinderLocationType.CUSTOMER.name, ignoreCase = true) &&
                !it.reason.startsWith("Customer", ignoreCase = true)
        }
        if (filterSupplierName.isBlank()) supplierOnly
        else supplierOnly.filter {
            it.verifiedByAdminName.equals(filterSupplierName.trim(), ignoreCase = true) ||
                it.reason.contains(filterSupplierName.trim(), ignoreCase = true)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianElevated else Color.White,
        border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_supplier_replacement_history_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = "Replacement History", tint = CaGasPrimaryBlue, modifier = Modifier.size(18.dp))
                Text(
                    text = "Supplier Replacement History (${filtered.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (filtered.isEmpty()) {
                Text(
                    text = "No Cylinder Replacements recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider()
                filtered.take(12).forEach { rec ->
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.replacementCode,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = CaGasPrimaryBlue
                            )
                            Text(
                                text = rec.verifiedByAdminName.ifBlank { rec.status },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CaGasSuccess
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = rec.oldQrCodeId,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = CaGasWarning
                            )
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "replaced by", modifier = Modifier.size(14.dp), tint = CaGasPrimaryBlue)
                            Text(
                                text = rec.newQrCodeId,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CaGasSuccess
                            )
                        }
                        Text(
                            text = "${rec.productName} (${rec.brandCompany.ifBlank { "C&A GAS" }}) • ${rec.categoryName} • ${rec.fillStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Date/Time: ${formatAuditDateTime(rec.timestampMs)} • By: ${rec.staffName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.reason.isNotBlank()) {
                            Text(
                                text = rec.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = CaGasDeepBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dual-QR Parameters Panel for **Customer Cylinder Replacement** (Admin + Staff).
 * - Select Customer (Quick Select above or typed customer name)
 * - Select Replacement Source Vehicle (or Main Store for Admin)
 * - Scan Step 1: Old/Damaged Cylinder QR
 * - Scan Step 2: New Replacement Cylinder QR
 */
@Composable
internal fun SmartQrCustomerReplacementParamsPanel(
    customerName: String,
    hasSelectedCustomerProfile: Boolean,
    isStaff: Boolean,
    deliverFromStore: Boolean,
    vehicles: List<VehicleEntity>,
    selectedVehicleId: Long?,
    activeStep: String, // "OLD" or "NEW"
    oldQrItem: BatchScanItemResult?,
    newQrItem: BatchScanItemResult?,
    notes: String,
    readOnly: Boolean,
    onCustomerNameChange: (String) -> Unit,
    onToggleDeliverFromStore: (Boolean) -> Unit,
    onSelectVehicle: (Long) -> Unit,
    onSelectStep: (String) -> Unit,
    onClearOldQr: () -> Unit,
    onClearNewQr: () -> Unit,
    onNotesChange: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Scan customer's Old/Damaged cylinder QR, then scan the New replacement QR. Links both records, updates customer cylinder & stock atomically, and saves customer-wise history.",
            style = MaterialTheme.typography.labelSmall,
            color = CaGasSuccess,
            fontWeight = FontWeight.SemiBold
        )

        if (!hasSelectedCustomerProfile) {
            OutlinedTextField(
                value = customerName,
                onValueChange = { if (!readOnly) onCustomerNameChange(it) },
                label = { Text("Or Type Customer Name") },
                singleLine = true,
                enabled = !readOnly,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_qr_cus_rep_customer_input")
            )
        }

        Text("Replacement Source Location", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !deliverFromStore,
                onClick = { if (!readOnly) onToggleDeliverFromStore(false) },
                label = { Text("Vehicle") },
                modifier = Modifier.testTag("smart_qr_cus_rep_from_vehicle")
            )
            if (!isStaff) {
                FilterChip(
                    selected = deliverFromStore,
                    onClick = { if (!readOnly) onToggleDeliverFromStore(true) },
                    label = { Text("Main Store") },
                    modifier = Modifier.testTag("smart_qr_cus_rep_from_store")
                )
            }
        }
        if (!deliverFromStore) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                vehicles.forEach { v ->
                    FilterChip(
                        selected = selectedVehicleId == v.id,
                        onClick = { if (!readOnly) onSelectVehicle(v.id) },
                        label = { Text(v.name, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_qr_cus_rep_vehicle_${v.id}")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeStep == "OLD",
                onClick = { onSelectStep("OLD") },
                label = {
                    Text(
                        text = if (oldQrItem != null) "1. Old QR ✓" else "1. Scan Old QR",
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("smart_qr_cus_rep_step_old")
            )
            FilterChip(
                selected = activeStep == "NEW",
                onClick = { onSelectStep("NEW") },
                label = {
                    Text(
                        text = if (newQrItem != null) "2. New QR ✓" else "2. Scan New QR",
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("smart_qr_cus_rep_step_new")
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (oldQrItem != null) CaGasWarning.copy(alpha = 0.12f)
            else if (isDark) ObsidianSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(
                width = if (activeStep == "OLD") 1.5.dp else 1.dp,
                color = if (oldQrItem != null) CaGasWarning else if (activeStep == "OLD") CaGasPrimaryBlue else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_cus_rep_old_card")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (oldQrItem != null) Icons.Default.CheckCircle else Icons.Default.QrCodeScanner,
                        contentDescription = "Old Customer Cylinder QR",
                        tint = if (oldQrItem != null) CaGasWarning else CaGasPrimaryBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (oldQrItem != null) "OLD / DAMAGED: ${oldQrItem.qrCodeId}" else "Step 1: Scan Old / Damaged Customer QR",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (oldQrItem != null) {
                                "${oldQrItem.productName} • ${oldQrItem.brandCompany.ifBlank { "C&A GAS" }} • ${oldQrItem.detectedFillStatus?.label ?: ""}"
                            } else {
                                "Select customer first, then scan damaged customer cylinder"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (oldQrItem != null && !readOnly) {
                    IconButton(
                        onClick = onClearOldQr,
                        modifier = Modifier.testTag("smart_qr_cus_rep_clear_old")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Old Customer QR", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (newQrItem != null) CaGasSuccess.copy(alpha = 0.12f)
            else if (isDark) ObsidianSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(
                width = if (activeStep == "NEW") 1.5.dp else 1.dp,
                color = if (newQrItem != null) CaGasSuccess else if (activeStep == "NEW") CaGasSuccess else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_cus_rep_new_card")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (newQrItem != null) Icons.Default.Verified else Icons.Default.QrCodeScanner,
                        contentDescription = "New Replacement Customer QR",
                        tint = if (newQrItem != null) CaGasSuccess else CaGasElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (newQrItem != null) "REPLACEMENT QR: ${newQrItem.qrCodeId}" else "Step 2: Scan New Replacement Cylinder QR",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (newQrItem != null && oldQrItem != null) {
                                if (newQrItem.cylinder != null) {
                                    "Stock Replacement (${newQrItem.productName}) • Updates Stock (Full -1 / Empty +1)"
                                } else {
                                    "1:1 QR Replacement for ${oldQrItem.productName} (${oldQrItem.brandCompany.ifBlank { "C&A GAS" }})"
                                }
                            } else {
                                "Scan Full stock QR from Vehicle/Store OR unused sticker QR"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (newQrItem != null && !readOnly) {
                    IconButton(
                        onClick = onClearNewQr,
                        modifier = Modifier.testTag("smart_qr_cus_rep_clear_new")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Replacement QR", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (oldQrItem != null && newQrItem != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CaGasSuccess.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, CaGasSuccess.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_qr_cus_rep_link_preview")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = CaGasSuccess, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Link: ${oldQrItem.qrCodeId} → ${newQrItem.qrCodeId} • Customer: ${customerName.ifBlank { "Required" }}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = CaGasSuccess
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { if (!readOnly) onNotesChange(it) },
            label = { Text("Replacement Reason / Defect Notes (Optional)") },
            singleLine = true,
            enabled = !readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_qr_cus_rep_notes_input")
        )
    }
}

/**
 * Customer-Wise Cylinder Replacement History Card showing customer totals, Old QR -> New QR link,
 * customer name/code, product/brand, date/time, and user.
 */
@Composable
internal fun SmartQrCustomerReplacementHistoryCard(
    replacements: List<QrReplacementHistoryEntity>,
    filterCustomerName: String = "",
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val customerOnly = remember(replacements) {
        replacements.filter {
            it.locationType.equals(CylinderLocationType.CUSTOMER.name, ignoreCase = true) ||
                it.reason.startsWith("Customer", ignoreCase = true)
        }
    }
    val filtered = remember(customerOnly, filterCustomerName) {
        if (filterCustomerName.isBlank()) customerOnly
        else customerOnly.filter {
            it.locationLabel.contains(filterCustomerName.trim(), ignoreCase = true) ||
                it.verifiedByAdminName.contains(filterCustomerName.trim(), ignoreCase = true) ||
                it.reason.contains(filterCustomerName.trim(), ignoreCase = true)
        }
    }
    val customerTotals = remember(customerOnly) {
        customerOnly
            .groupBy { it.locationLabel.ifBlank { it.verifiedByAdminName.ifBlank { "Customer" } } }
            .mapValues { (_, list) -> list.size }
            .toList()
            .sortedByDescending { it.second }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) ObsidianElevated else Color.White,
        border = BorderStroke(1.dp, CaGasSuccess.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_customer_replacement_history_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = "Customer Replacement History", tint = CaGasSuccess, modifier = Modifier.size(18.dp))
                Text(
                    text = "Customer-Wise Replacement History (${filtered.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (customerTotals.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    customerTotals.forEach { (cust, count) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CaGasSuccess.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "$cust: $count Replaced",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CaGasSuccess,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Text(
                    text = if (filterCustomerName.isBlank()) "No Customer Cylinder Replacements recorded yet."
                    else "No Customer Cylinder Replacements recorded for $filterCustomerName yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider()
                filtered.take(15).forEach { rec ->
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${rec.locationLabel.ifBlank { rec.verifiedByAdminName }} • ${rec.replacementCode}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = CaGasPrimaryBlue,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = rec.status,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CaGasSuccess
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = rec.oldQrCodeId,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = CaGasWarning
                            )
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "replaced by", modifier = Modifier.size(14.dp), tint = CaGasSuccess)
                            Text(
                                text = rec.newQrCodeId,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CaGasSuccess
                            )
                        }
                        Text(
                            text = "${rec.productName} (${rec.brandCompany.ifBlank { "C&A GAS" }}) • ${rec.categoryName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Date/Time: ${formatAuditDateTime(rec.timestampMs)} • By: ${rec.staffName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
