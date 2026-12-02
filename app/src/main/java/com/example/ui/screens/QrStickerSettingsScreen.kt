package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.QrSerialBatchEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.QrPdfPageSize
import com.example.data.model.QrSerialDashboardStats
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.QrStickerSizePreset
import com.example.data.model.StaffQrAllocationSummary
import com.example.ui.components.EnterpriseExpandableSection
import com.example.ui.components.rememberSingleAccordionState
import com.example.ui.theme.CategoryElectricBlue
import com.example.ui.theme.CategoryEmeraldGreen
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Admin -> Settings -> QR Sticker Settings (Parts 5 & 6).
 * Continuous QR serial generation (CAG-0001..), configurable exact-mm PDF sticker layout
 * (default 40×40 mm), A4/A5/Custom page size, live PDF preview, Download, Android PrintManager,
 * batch history, and damaged sticker reprint using the exact same QR ID (zero stock change).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QrStickerSettingsScreen(
    stats: QrSerialDashboardStats,
    batches: List<QrSerialBatchEntity>,
    latestPdfLabel: String,
    latestPdfPreviewPages: List<Bitmap>,
    isGeneratingPdf: Boolean,
    isReadOnly: Boolean,
    staffUsers: List<UserAccountEntity> = emptyList(),
    staffAllocations: List<StaffQrAllocationSummary> = emptyList(),
    latestStaffPdfLabel: String = "",
    isGeneratingStaffPdf: Boolean = false,
    onAllocateStaffQrSheet: (staffId: Long, standardQty: Int, extraSpares: Int, layout: QrStickerPdfLayoutConfig) -> Unit = { _, _, _, _ -> },
    onDownloadStaffPdf: () -> Unit = {},
    onPrintStaffPdf: () -> Unit = {},
    onGenerateBatch: (quantity: Int, layout: QrStickerPdfLayoutConfig) -> Unit,
    onReprintDamaged: (qrCodeId: String, layout: QrStickerPdfLayoutConfig, reason: String) -> Unit,
    onDownloadPdf: () -> Unit,
    onPrintPdf: () -> Unit,
    onDownloadHistoricalBatch: ((QrSerialBatchEntity) -> Unit)? = null,
    onReprintHistoricalBatch: ((QrSerialBatchEntity) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val batchAccordion = rememberSingleAccordionState()

    var batchQtyText by remember { mutableStateOf("100") }
    var selectedAllocStaffId by remember(staffUsers) { mutableStateOf(staffUsers.firstOrNull()?.id ?: 0L) }
    var staffSheetStdQty by remember { mutableStateOf("24") }
    var staffExtraSpares by remember { mutableStateOf("2") }
    var selectedSizePreset by remember { mutableStateOf(QrStickerSizePreset.MM_40) }
    var customWidthMm by remember { mutableStateOf("40") }
    var customHeightMm by remember { mutableStateOf("40") }
    var selectedPageSize by remember { mutableStateOf(QrPdfPageSize.A4) }
    var customPageW by remember { mutableStateOf("210") }
    var customPageH by remember { mutableStateOf("297") }
    var rowsText by remember { mutableStateOf("6") }
    var colsText by remember { mutableStateOf("4") }
    var marginText by remember { mutableStateOf("10") }
    var hSpaceText by remember { mutableStateOf("5") }
    var vSpaceText by remember { mutableStateOf("5") }
    var reprintQrInput by remember { mutableStateOf("") }
    var reprintReason by remember { mutableStateOf("Damaged sticker replacement") }

    val currentLayout = remember(
        selectedSizePreset, customWidthMm, customHeightMm,
        selectedPageSize, customPageW, customPageH,
        rowsText, colsText, marginText, hSpaceText, vSpaceText
    ) {
        val sw = if (selectedSizePreset == QrStickerSizePreset.CUSTOM) {
            customWidthMm.toFloatOrNull()?.coerceIn(15f, 120f) ?: 40f
        } else selectedSizePreset.widthMm
        val sh = if (selectedSizePreset == QrStickerSizePreset.CUSTOM) {
            customHeightMm.toFloatOrNull()?.coerceIn(15f, 120f) ?: 40f
        } else selectedSizePreset.heightMm
        val margin = marginText.toFloatOrNull()?.coerceIn(2f, 40f) ?: 10f
        QrStickerPdfLayoutConfig(
            stickerWidthMm = sw,
            stickerHeightMm = sh,
            pageSize = selectedPageSize,
            customPageWidthMm = customPageW.toFloatOrNull()?.coerceIn(80f, 420f) ?: 210f,
            customPageHeightMm = customPageH.toFloatOrNull()?.coerceIn(80f, 594f) ?: 297f,
            rowsPerPage = rowsText.toIntOrNull()?.coerceIn(1, 20) ?: 6,
            colsPerPage = colsText.toIntOrNull()?.coerceIn(1, 12) ?: 4,
            marginLeftMm = margin,
            marginTopMm = margin,
            marginRightMm = margin,
            marginBottomMm = margin,
            horizontalSpacingMm = hSpaceText.toFloatOrNull()?.coerceIn(0f, 30f) ?: 5f,
            verticalSpacingMm = vSpaceText.toFloatOrNull()?.coerceIn(0f, 30f) ?: 5f
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("QR Sticker Settings", fontWeight = FontWeight.Bold)
                        Text(
                            "Continuous Serial Generation & Exact-mm PDF Printing",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("qr_sticker_settings_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("qr_sticker_settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Continuous Serial KPI Dashboard
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Continuous QR Serial Registry (Zero Stock Impact)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SerialKpiChip("Last Serial", stats.lastGeneratedSerial, RoyalElectricBlue, Modifier.weight(1f))
                            SerialKpiChip("Next Serial", stats.nextAvailableSerial, CategoryEmeraldGreen, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SerialKpiChip("Generated", "${stats.totalGenerated}", CategoryElectricBlue, Modifier.weight(1f))
                            SerialKpiChip("Assigned", "${stats.totalAssigned}", CategoryEmeraldGreen, Modifier.weight(1f))
                            SerialKpiChip("Unused", "${stats.totalUnused}", CategoryMetallicOrange, Modifier.weight(1f))
                            SerialKpiChip("Pending", "${stats.totalPendingRegistration}", ErrorDarkRed, Modifier.weight(1f))
                        }
                        Text(
                            "Printed: ${stats.totalPrinted} • Damaged: ${stats.totalDamaged} • Reprinted: ${stats.totalReprinted}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Sticker Dimension & PDF Layout Configurator (Default 40x40 mm, A4/A5/Custom)
            if (!isReadOnly) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Generate New Continuous QR Batch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = batchQtyText,
                                onValueChange = { batchQtyText = it.filter { c -> c.isDigit() }.take(4) },
                                label = { Text("Sticker Quantity (e.g., 100)") },
                                supportingText = {
                                    Text("Next batch starts strictly at ${stats.nextAvailableSerial} — never restarts or duplicates.")
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_batch_quantity_input")
                            )

                            Text("Sticker Size (Default 40 × 40 mm)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                QrStickerSizePreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = selectedSizePreset == preset,
                                        onClick = { selectedSizePreset = preset },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                            if (selectedSizePreset == QrStickerSizePreset.CUSTOM) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customWidthMm,
                                        onValueChange = { customWidthMm = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                                        label = { Text("Width (mm)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = customHeightMm,
                                        onValueChange = { customHeightMm = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                                        label = { Text("Height (mm)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Text("PDF Page Size", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrPdfPageSize.entries.forEach { ps ->
                                    FilterChip(
                                        selected = selectedPageSize == ps,
                                        onClick = { selectedPageSize = ps },
                                        label = { Text(ps.label) }
                                    )
                                }
                            }
                            if (selectedPageSize == QrPdfPageSize.CUSTOM) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customPageW,
                                        onValueChange = { customPageW = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                                        label = { Text("Page W (mm)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = customPageH,
                                        onValueChange = { customPageH = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                                        label = { Text("Page H (mm)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = colsText,
                                    onValueChange = { colsText = it.filter { c -> c.isDigit() }.take(2) },
                                    label = { Text("Cols") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = rowsText,
                                    onValueChange = { rowsText = it.filter { c -> c.isDigit() }.take(2) },
                                    label = { Text("Rows") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = marginText,
                                    onValueChange = { marginText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                                    label = { Text("Margin mm") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = hSpaceText,
                                    onValueChange = { hSpaceText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                                    label = { Text("H-Gap (mm)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = vSpaceText,
                                    onValueChange = { vSpaceText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                                    label = { Text("V-Gap (mm)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                "Effective grid: ${currentLayout.effectiveCols()} cols × ${currentLayout.effectiveRows()} rows/page • ${currentLayout.stickerWidthMm}×${currentLayout.stickerHeightMm} mm (100% physical print scale)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Button(
                                onClick = {
                                    val qty = batchQtyText.toIntOrNull()?.coerceIn(1, 2000) ?: 100
                                    onGenerateBatch(qty, currentLayout)
                                },
                                enabled = !isGeneratingPdf,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("qr_generate_batch_button")
                            ) {
                                if (isGeneratingPdf) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.QrCode2, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generate Continuous QR Batch & PDF", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Live PDF Preview + Download + Android PrintManager
            if (latestPdfPreviewPages.isNotEmpty() || latestPdfLabel.isNotBlank()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("PDF Preview Ready", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(latestPdfLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onDownloadPdf,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qr_pdf_download_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download PDF", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onPrintPdf,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qr_pdf_print_button")
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Print", fontWeight = FontWeight.Bold)
                                }
                            }

                            latestPdfPreviewPages.forEachIndexed { idx, bmp ->
                                Text("Page ${idx + 1} Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "QR Sticker PDF Page ${idx + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Damaged Sticker Reprint (Same QR ID — Zero New Serial, Zero Stock Change)
            if (!isReadOnly) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CategoryMetallicOrange.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Reprint Damaged Sticker (Same QR ID)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Reprints an existing permanent QR ID without generating a new serial or altering stock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = reprintQrInput,
                                onValueChange = { reprintQrInput = it.uppercase(Locale.US) },
                                label = { Text("Existing QR ID (e.g., CAG-0001)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_reprint_id_input")
                            )
                            OutlinedTextField(
                                value = reprintReason,
                                onValueChange = { reprintReason = it },
                                label = { Text("Reprint Reason") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (reprintQrInput.isNotBlank()) {
                                        onReprintDamaged(reprintQrInput, currentLayout, reprintReason)
                                    }
                                },
                                enabled = !isGeneratingPdf && reprintQrInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("qr_reprint_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Reprint Same QR ID PDF", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4B. Staff-Wise A4 QR Allocation (+2 Automatic Extra Spare QRs)
            if (!isReadOnly && staffUsers.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CategoryEmeraldGreen.copy(alpha = 0.55f))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Allocate A4 QR Sheet to Staff (+2 Extra Spare QRs)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "Uses the single global continuous serial sequence. Automatically appends +2 Extra Spare QRs linked to the selected Staff member for damaged QR replacements or new Old Empty cylinder registration.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Select Staff Member:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                staffUsers.forEach { st ->
                                    FilterChip(
                                        selected = selectedAllocStaffId == st.id,
                                        onClick = { selectedAllocStaffId = st.id },
                                        label = { Text(st.displayName, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("alloc_staff_chip_${st.username}")
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = staffSheetStdQty,
                                    onValueChange = { staffSheetStdQty = it.filter { c -> c.isDigit() }.take(4) },
                                    label = { Text("Standard QRs") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = staffExtraSpares,
                                    onValueChange = { staffExtraSpares = it.filter { c -> c.isDigit() }.take(2) },
                                    label = { Text("Extra Spares (+2)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    val std = staffSheetStdQty.toIntOrNull()?.coerceIn(1, 500) ?: 24
                                    val spares = staffExtraSpares.toIntOrNull()?.coerceIn(2, 20) ?: 2
                                    if (selectedAllocStaffId > 0L) {
                                        onAllocateStaffQrSheet(selectedAllocStaffId, std, spares, currentLayout)
                                    }
                                },
                                enabled = !isGeneratingStaffPdf && selectedAllocStaffId > 0L,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("allocate_staff_qr_sheet_button")
                            ) {
                                if (isGeneratingStaffPdf) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.QrCode2, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Allocate Staff QR Sheet & Generate A4 PDF", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (latestStaffPdfLabel.isNotBlank()) {
                                Text("Latest Staff PDF: $latestStaffPdfLabel", style = MaterialTheme.typography.labelMedium, color = CategoryEmeraldGreen, fontWeight = FontWeight.SemiBold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onDownloadStaffPdf, modifier = Modifier.weight(1f).height(44.dp)) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Download Staff PDF", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(onClick = onPrintStaffPdf, modifier = Modifier.weight(1f).height(44.dp)) {
                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Print Staff PDF", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (staffAllocations.isNotEmpty()) {
                item {
                    Text(
                        "Staff-Wise QR Allocation & Spare Tracker (${staffAllocations.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(staffAllocations, key = { "staff_alloc_${it.staffId}" }) { row ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.staffName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Total: ${row.totalAllocated} (Spare Avail: ${row.unusedSpareCount})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CategoryEmeraldGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "Standard: ${row.standardAllocated} (Unused ${row.unusedStandardCount}) • Spare: ${row.spareAllocated} (Unused ${row.unusedSpareCount}) • Used: ${row.usedCount} • Replaced: ${row.replacedCount} • Retired: ${row.retiredCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 5. Historical QR Sticker Batch Download & Reprint System (Exact Original IDs — Zero Duplicates)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Generated Batch & Reprint History (${batches.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Tap any batch to expand details, re-download its original PDF, or reprint stickers without creating duplicate QR codes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (batches.isEmpty()) {
                item {
                    Text(
                        "No QR sticker batches generated yet. Next serial starts at ${stats.nextAvailableSerial}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(batches, key = { it.id }) { batch ->
                    val timeLabel = remember(batch.createdAtMs) {
                        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(batch.createdAtMs))
                    }
                    val batchKey = "qr_batch_${batch.id}"
                    val rangeTitle = if (batch.isReprint) {
                        "REPRINT • ${batch.reprintQrId}"
                    } else {
                        "${batch.startQrId} → ${batch.endQrId}"
                    }
                    EnterpriseExpandableSection(
                        title = rangeTitle,
                        subtitle = "${batch.quantity} pcs • $timeLabel • By ${batch.createdByAdminName}",
                        icon = Icons.Default.QrCode2,
                        accentColor = if (batch.isReprint) CategoryMetallicOrange else RoyalElectricBlue,
                        badgeText = "${batch.quantity} PCS",
                        expanded = batchAccordion.isExpanded(batchKey),
                        onToggle = { batchAccordion.toggle(batchKey) },
                        headerTestTag = "qr_batch_card_${batch.id}"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Batch Code: ${batch.batchCode}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sticker Size & Layout: ${batch.stickerWidthMm.toInt()}×${batch.stickerHeightMm.toInt()} mm • ${batch.pageSize} (${batch.colsPerPage}×${batch.rowsPerPage})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Generated By: ${batch.createdByAdminName} • $timeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (batch.allocatedToStaffName.isNotBlank()) {
                                Text(
                                    text = "Allocated Staff: ${batch.allocatedToStaffName} (Includes ${batch.spareCountIncluded} spare(s))",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CategoryEmeraldGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Original QR identities preserved — zero duplicate serials created.",
                                style = MaterialTheme.typography.labelSmall,
                                color = CategoryEmeraldGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onDownloadHistoricalBatch?.invoke(batch) },
                                    enabled = !isGeneratingPdf && onDownloadHistoricalBatch != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qr_batch_download_${batch.id}")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = "Download PDF Again", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                if (!isReadOnly) {
                                    OutlinedButton(
                                        onClick = { onReprintHistoricalBatch?.invoke(batch) },
                                        enabled = !isGeneratingPdf && onReprintHistoricalBatch != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("qr_batch_reprint_${batch.id}")
                                    ) {
                                        Icon(Icons.Default.Print, contentDescription = "Reprint Stickers", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Reprint", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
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
private fun SerialKpiChip(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
