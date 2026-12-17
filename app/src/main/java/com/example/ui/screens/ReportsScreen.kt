package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToDrive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ReportFolderEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.ExchangePeriodFilter
import com.example.data.model.ExchangeSectionFilter
import com.example.data.model.ProductCategory
import com.example.data.model.ReportType
import com.example.data.model.UserRole
import com.example.export.ReportExporter
import com.example.export.ReportTable
import kotlinx.coroutines.delay
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.CategoryFolderGrid
import com.example.ui.components.CategoryFolderStat
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.DynamicCategoryFolderGrid
import com.example.ui.components.DynamicCategoryFolderStat
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.OpenedCategoryFolderHeader
import com.example.ui.components.OpenedDynamicCategoryFolderHeader
import com.example.ui.components.PremiumBlueBackdrop
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.SignatureAccentHairline
import com.example.ui.components.luxuryTapScale
import com.example.ui.components.obsidianRoyalAtmosphere
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandGreenOnContainer
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.BrandRedOnContainer
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.DarkGreenContainer
import com.example.ui.theme.DarkGreenOnContainer
import com.example.ui.theme.DarkRedContainer
import com.example.ui.theme.DarkRedOnContainer
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueOnSoft
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.MetallicOrangeOnSoft
import com.example.ui.theme.MetallicOrangeSoft
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ReportsScreen(
    selectedDate: String,
    selectedYearMonth: String,
    vehicles: List<VehicleEntity>,
    categories: List<ProductCategoryEntity> = emptyList(),
    selectedVehicleId: Long?,
    recentPurchaseCompanies: List<String> = emptyList(),
    isReadOnly: Boolean = false,
    userRole: UserRole = if (isReadOnly) UserRole.OWNER_VIEW else UserRole.ADMIN,
    reportFolders: List<ReportFolderEntity> = emptyList(),
    allowedReportTypesForStaff: Set<ReportType>? = null,
    initialReportType: ReportType = ReportType.DAILY_STORE,
    initialOpenedReport: ReportType? = null,
    operatingMode: com.example.data.local.AppOperatingMode = com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
    buildReportTable: (ReportType, Long?, Boolean, String?) -> ReportTable,
    buildExchangeReportTable: ((Long?, ExchangePeriodFilter, ExchangeSectionFilter) -> ReportTable)? = null,
    onDateSelected: (String) -> Unit,
    onYearMonthSelected: (String) -> Unit,
    onSelectVehicle: (Long?) -> Unit,
    onSaveReportFolderOrder: (List<String>) -> Unit = {},
    onAddCustomReportFolder: (String, String, ReportType) -> Unit = { _, _, _ -> },
    onUpdateReportFolder: (String, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onSaveReportCloudAndDrive: (ReportType, ReportTable, Boolean) -> Unit = { _, _, _ -> },
    onBack: (() -> Unit)? = null,
    onMessage: (String) -> Unit
) {
    if (onBack != null && initialOpenedReport == null) {
        BackHandler(onBack = onBack)
    }
    val context = LocalContext.current
    val canCustomizeFolders = !isReadOnly && userRole == UserRole.ADMIN
    var openedReport by remember(initialOpenedReport) { mutableStateOf(initialOpenedReport) }
    var openedFolderTitle by remember(initialOpenedReport) { mutableStateOf<String?>(null) }
    var openedFolderSubtitle by remember(initialOpenedReport) { mutableStateOf<String?>(null) }
    var selectedReport by remember(initialOpenedReport, initialReportType) {
        mutableStateOf(initialOpenedReport ?: initialReportType)
    }
    var isCustomizingOrder by remember { mutableStateOf(false) }
    var draftFolders by remember { mutableStateOf<List<ReportFolderEntity>>(emptyList()) }
    var draggingFolderKey by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
    var autoScrollVelocity by remember { mutableFloatStateOf(0f) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<ReportFolderEntity?>(null) }

    val resolvedFolders = remember(reportFolders) {
        val base = if (reportFolders.isNotEmpty()) {
            reportFolders
        } else {
            ReportType.entries.mapIndexed { idx, rt ->
                ReportFolderEntity(
                    folderKey = rt.name,
                    title = rt.title,
                    subtitle = rt.subtitle,
                    reportTypeName = rt.name,
                    iconKey = rt.name,
                    sortOrder = idx,
                    isVisible = true,
                    isSystemDefault = true
                )
            }
        }
        base.sortedWith(compareBy<ReportFolderEntity> { it.sortOrder }.thenBy { it.title.lowercase(Locale.US) })
    }

    // Keep draft metadata/new folders synchronized if Admin adds/edits/hides while customizing,
    // without losing any unsaved drag/Up/Down reorder positions.
    LaunchedEffect(resolvedFolders, isCustomizingOrder) {
        if (isCustomizingOrder) {
            if (draftFolders.isEmpty()) {
                draftFolders = resolvedFolders
            } else {
                val byKey = resolvedFolders.associateBy { it.folderKey }
                val kept = draftFolders.mapNotNull { byKey[it.folderKey] }
                val keptKeys = kept.map { it.folderKey }.toSet()
                val newlyAdded = resolvedFolders.filter { it.folderKey !in keptKeys }
                draftFolders = kept + newlyAdded
            }
        }
    }
    var vehicleFilterId by remember { mutableStateOf<Long?>(null) }
    var purchaseDailyMode by remember { mutableStateOf(false) }
    var exchangePeriod by remember { mutableStateOf(ExchangePeriodFilter.MONTHLY) }
    var exchangeSection by remember { mutableStateOf(ExchangeSectionFilter.ALL) }
    var purchaseCompanyFilter by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember(selectedReport, vehicleFilterId) { mutableStateOf<ProductCategory?>(null) }
    var selectedDynamicCategoryId by remember(selectedReport, vehicleFilterId) { mutableStateOf<Long?>(null) }
    var showAllReportRows by remember(selectedReport, vehicleFilterId) { mutableStateOf(false) }

    val sortedCategories = remember(categories) {
        categories.filter { it.isActive }.sortedWith(compareBy<ProductCategoryEntity> { it.sortOrder }.thenBy { it.id })
    }
    val useDynamicFolders = sortedCategories.isNotEmpty()
    val openedDynamicCategory = remember(sortedCategories, selectedDynamicCategoryId) {
        sortedCategories.firstOrNull { it.id == selectedDynamicCategoryId }
    }

    val baseTable = if (selectedReport == ReportType.LPG_EXCHANGE_REPORT && buildExchangeReportTable != null) {
        buildExchangeReportTable(vehicleFilterId, exchangePeriod, exchangeSection)
    } else {
        buildReportTable(selectedReport, vehicleFilterId, purchaseDailyMode, purchaseCompanyFilter)
    }

    val supportsCategoryFolders = remember(baseTable, sortedCategories) {
        baseTable.rows.any { row ->
            detectRowDynamicCategory(row, sortedCategories) != null || detectRowCategory(row) != null
        }
    }

    val dynamicFolderStats = remember(baseTable, supportsCategoryFolders, selectedReport, sortedCategories) {
        if (!supportsCategoryFolders || !useDynamicFolders) emptyList()
        else sortedCategories.map { cat ->
            val matching = baseTable.rows.filter { detectRowDynamicCategory(it, sortedCategories)?.id == cat.id }
            val (fullTotal, emptyTotal) = computeFolderPreviewTotals(selectedReport, matching)
            DynamicCategoryFolderStat(
                category = cat,
                itemCount = matching.size,
                fullTotal = fullTotal,
                emptyTotal = emptyTotal
            )
        }
    }

    val folderStats = remember(baseTable, supportsCategoryFolders, selectedReport) {
        if (!supportsCategoryFolders) emptyList()
        else ProductCategory.activeEntries.map { cat ->
            val matching = baseTable.rows.filter { detectRowCategory(it) == cat }
            val (fullTotal, emptyTotal) = computeFolderPreviewTotals(selectedReport, matching)
            CategoryFolderStat(
                category = cat,
                itemCount = matching.size,
                fullTotal = fullTotal,
                emptyTotal = emptyTotal
            )
        }
    }

    val table = remember(baseTable, selectedCategory, openedDynamicCategory, useDynamicFolders, sortedCategories) {
        when {
            useDynamicFolders && openedDynamicCategory != null ->
                filterReportTableByDynamicCategory(baseTable, openedDynamicCategory, sortedCategories)
            !useDynamicFolders && selectedCategory != null ->
                filterReportTableByCategory(baseTable, selectedCategory!!)
            else -> baseTable
        }
    }

    // SAF launchers to save PDF / Excel directly to user's chosen location (Play-policy compliant)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ReportExporter.writePdf(table, out)
                }
                onMessage("PDF saved successfully.")
            } catch (e: Exception) {
                onMessage("Failed to save PDF: ${e.message}")
            }
        }
    }

    val saveExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ReportExporter.writeXlsx(table, out)
                }
                onMessage("Excel (.xlsx) saved successfully.")
            } catch (e: Exception) {
                onMessage("Failed to save Excel: ${e.message}")
            }
        }
    }

    fun shareFile(isPdf: Boolean) {
        try {
            val ext = if (isPdf) "pdf" else "xlsx"
            val mime = if (isPdf) "application/pdf"
            else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            val file = ReportExporter.createExportFile(context, selectedReport.name, ext)
            if (isPdf) ReportExporter.writePdfToFile(table, file) else ReportExporter.writeXlsxToFile(table, file)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "C&A GAS - ${table.reportTitle}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share ${selectedReport.title}"))
        } catch (e: Exception) {
            onMessage("Export error: ${e.message}")
        }
    }

    val horizontalScrollState = rememberScrollState()
    val hasWideSecondCol = selectedReport == ReportType.STAFF_PRODUCT_SALES ||
        selectedReport == ReportType.PURCHASE_COMPANY_PRODUCT ||
        selectedReport == ReportType.PRODUCT_WISE_SALES ||
        selectedReport == ReportType.FULL_EMPTY_STOCK

    fun colWidth(idx: Int) = when {
        idx == 0 -> 150.dp
        idx == 1 && hasWideSecondCol -> 148.dp
        else -> 86.dp
    }

    val activeOpenedReport = openedReport
    if (activeOpenedReport == null) {
        val listState = rememberLazyListState()

        // Automatic vertical scrolling when Admin drags a folder near the top or bottom edge
        LaunchedEffect(draggingFolderKey, autoScrollVelocity) {
            while (draggingFolderKey != null && autoScrollVelocity != 0f) {
                listState.scrollBy(autoScrollVelocity)
                delay(16L)
            }
        }

        var reportSearchQuery by remember { mutableStateOf("") }
        var reportCategoryFilter by remember { mutableStateOf("ALL") }

        val displayedFolders = remember(
            resolvedFolders,
            draftFolders,
            isCustomizingOrder,
            canCustomizeFolders,
            userRole,
            allowedReportTypesForStaff,
            operatingMode,
            reportSearchQuery,
            reportCategoryFilter
        ) {
            if (isCustomizingOrder && canCustomizeFolders) {
                draftFolders.ifEmpty { resolvedFolders }
            } else {
                val q = reportSearchQuery.trim()
                resolvedFolders
                    .filter { it.isVisible }
                    .filter { folder ->
                        val rType = runCatching { ReportType.valueOf(folder.reportTypeName) }.getOrNull()
                        val modeAllowed = rType?.isVisibleInMode(operatingMode) ?: true
                        val staffAllowed = if (userRole == UserRole.STAFF && allowedReportTypesForStaff != null) {
                            rType != null && rType in allowedReportTypesForStaff
                        } else {
                            true
                        }
                        modeAllowed && staffAllowed
                    }
                    .filter { folder ->
                        val matchesQuery = q.isBlank() ||
                            folder.title.contains(q, ignoreCase = true) ||
                            folder.subtitle.contains(q, ignoreCase = true)
                        val hay = "${folder.title} ${folder.reportTypeName}".uppercase(Locale.US)
                        val matchesCat = when (reportCategoryFilter) {
                            "STORE" -> hay.contains("STORE") || hay.contains("PURCHASE") || hay.contains("STOCK")
                            "VEHICLES" -> hay.contains("VEHICLE") || hay.contains("STAFF")
                            "SALES" -> hay.contains("SALE") || hay.contains("CUSTOMER") || hay.contains("PENDING")
                            "EXCHANGE" -> hay.contains("EXCHANGE") || hay.contains("RETURN") || hay.contains("LPG")
                            else -> true
                        }
                        matchesQuery && matchesCat
                    }
            }
        }

        val currentDraftState by rememberUpdatedState(draftFolders)

        fun moveDraftFolder(fromIndex: Int, toIndex: Int) {
            val current = draftFolders
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
            val mutable = current.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            draftFolders = mutable
        }

        // FULL-SCREEN REPORTS DIRECTORY (tapping any folder opens its own separate full-screen report page)
        PremiumBlueBackdrop(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeaderBanner(
                title = when {
                    isCustomizingOrder -> "Customize Report Folders"
                    userRole.isReadOnlyRole || isReadOnly -> "Reports (View Only)"
                    userRole == UserRole.STAFF -> "Permitted Reports"
                    else -> "Reports & Export"
                },
                subtitle = if (isCustomizingOrder) {
                    "Drag handle or use Up/Down arrows, then tap Save Order"
                } else {
                    val modeTag = if (operatingMode == com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS) {
                        "Manual Mode Ledger"
                    } else {
                        "QR Mode Ledger"
                    }
                    "$modeTag • Sales, Purchases, Stock & PDF/Excel Export"
                },
                headerGradient = if (isReadOnly || userRole.isReadOnlyRole) RoleHeaderPalettes.OwnerGradient else RoleHeaderPalettes.AdminGradient,
                accentBarColor = if (isReadOnly || userRole.isReadOnlyRole) RoleHeaderPalettes.OwnerAccent else RoleHeaderPalettes.AdminAccent,
                trailingContent = {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reports_directory_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    }
                }
            )

            // Admin Save / Cancel / Add bar when in Customize Order mode
            if (canCustomizeFolders && isCustomizingOrder) {
                val isDarkBar = LocalIsDarkTheme.current
                Surface(
                    color = if (isDarkBar) ObsidianElevated else Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_customize_action_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showAddFolderDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reports_add_folder_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Folder", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                isCustomizingOrder = false
                                draftFolders = emptyList()
                                draggingFolderKey = null
                                draggingOffsetY = 0f
                                autoScrollVelocity = 0f
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reports_cancel_order_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel Order Changes", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                val keys = draftFolders.map { it.folderKey }
                                if (keys.isNotEmpty()) {
                                    onSaveReportFolderOrder(keys)
                                }
                                isCustomizingOrder = false
                                draggingFolderKey = null
                                draggingOffsetY = 0f
                                autoScrollVelocity = 0f
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reports_save_order_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Save Folder Order", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Order", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("reports_smooth_scroll_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isCustomizingOrder) {
                    item(key = "reports_search_and_filter_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = reportSearchQuery,
                                onValueChange = { reportSearchQuery = it },
                                placeholder = { Text("Search reports (Store, Vehicles, Sales, Exchange)...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search reports") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reports_search_field")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "ALL" to "All Reports",
                                    "STORE" to "Store & Stock",
                                    "VEHICLES" to "Vehicle Reports",
                                    "SALES" to "Sales Reports",
                                    "EXCHANGE" to "Exchange Reports"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = reportCategoryFilter == key,
                                        onClick = { reportCategoryFilter = key },
                                        label = { Text(label, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("reports_filter_${key.lowercase(Locale.US)}")
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "report_vertical_list_header") {
                    val isDarkHdr = LocalIsDarkTheme.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Select Report (${displayedFolders.size} Folders)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkHdr) Color.White else com.example.ui.theme.DeepNavyText,
                                modifier = Modifier.testTag("reports_vertical_list_section")
                            )
                            Text(
                                text = if (isCustomizingOrder) {
                                    "Drag handles or tap Up/Down to arrange. Hidden folders can be restored below."
                                } else {
                                    "Tap any report folder to open its full-screen report, filters & PDF/Excel export."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkHdr) com.example.ui.theme.TextSecondaryDark else com.example.ui.theme.DarkSlateSecondary
                            )
                        }
                        if (canCustomizeFolders && !isCustomizingOrder) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = {
                                    draftFolders = resolvedFolders
                                    isCustomizingOrder = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = RoyalElectricBlue,
                                modifier = Modifier.testTag("reports_customize_order_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Reorder,
                                        contentDescription = "Customize Report Folder Order",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Customize Order",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else if (!canCustomizeFolders) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MetallicOrange.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.4f)),
                                modifier = Modifier.testTag("reports_view_only_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "View Only",
                                        tint = MetallicOrange,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (userRole == UserRole.STAFF) "Staff View" else "View Only",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MetallicOrange
                                    )
                                }
                            }
                        }
                    }
                }

                if (displayedFolders.isEmpty()) {
                    item(key = "report_folders_empty_state") {
                        LuxuryGlassCard(
                            shape = RoundedCornerShape(14.dp),
                            accentGlow = RoyalElectricBlue,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (userRole == UserRole.STAFF) {
                                    "No reports are currently assigned to your Staff account. Contact Admin."
                                } else {
                                    "No visible report folders. Tap Customize Order to restore hidden folders."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = displayedFolders,
                    key = { _, folder -> "report_folder_row_${folder.folderKey}" }
                ) { index, folder ->
                    val isDarkRow = LocalIsDarkTheme.current
                    val reportType = runCatching { ReportType.valueOf(folder.reportTypeName) }
                        .getOrDefault(ReportType.DAILY_STORE)
                    val isBeingDragged = draggingFolderKey == folder.folderKey
                    val accent = when {
                        isBeingDragged -> MetallicOrange
                        !folder.isVisible -> MetallicOrange
                        else -> RoyalElectricBlue
                    }
                    val reportIcon = resolveReportFolderIcon(reportType)
                    val cardTag = if (folder.isSystemDefault) {
                        "report_chip_${folder.reportTypeName}"
                    } else {
                        "report_folder_card_${folder.folderKey}"
                    }

                    LuxuryGlassCard(
                        onClick = if (isCustomizingOrder) null else {
                            {
                                selectedReport = reportType
                                openedFolderTitle = folder.title
                                openedFolderSubtitle = folder.subtitle
                                openedReport = reportType
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        accentGlow = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isBeingDragged) 2f else 0f)
                            .graphicsLayer {
                                if (isBeingDragged) {
                                    translationY = draggingOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    shadowElevation = 18f
                                }
                                alpha = if (!folder.isVisible && isCustomizingOrder) 0.65f else 1f
                            }
                            .testTag(cardTag)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isBeingDragged) {
                                        MetallicOrange.copy(alpha = if (isDarkRow) 0.22f else 0.12f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (canCustomizeFolders && isCustomizingOrder) {
                                // Dedicated Drag Handle with vertical drag-and-drop & automatic edge scrolling
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isBeingDragged) MetallicOrange else RoyalElectricBlue.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .pointerInput(folder.folderKey) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    draggingFolderKey = folder.folderKey
                                                    draggingOffsetY = 0f
                                                    autoScrollVelocity = 0f
                                                },
                                                onDragEnd = {
                                                    draggingFolderKey = null
                                                    draggingOffsetY = 0f
                                                    autoScrollVelocity = 0f
                                                },
                                                onDragCancel = {
                                                    draggingFolderKey = null
                                                    draggingOffsetY = 0f
                                                    autoScrollVelocity = 0f
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    draggingOffsetY += dragAmount
                                                    val currentList = currentDraftState
                                                    val currentIdx = currentList.indexOfFirst { it.folderKey == folder.folderKey }
                                                    val layoutInfo = listState.layoutInfo
                                                    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull {
                                                        it.key == "report_folder_row_${folder.folderKey}"
                                                    }
                                                    if (currentIdx >= 0 && itemInfo != null) {
                                                        val itemHeight = itemInfo.size.coerceAtLeast(1).toFloat()
                                                        if (draggingOffsetY > itemHeight * 0.55f && currentIdx < currentList.lastIndex) {
                                                            moveDraftFolder(currentIdx, currentIdx + 1)
                                                            draggingOffsetY -= itemHeight
                                                        } else if (draggingOffsetY < -itemHeight * 0.55f && currentIdx > 0) {
                                                            moveDraftFolder(currentIdx, currentIdx - 1)
                                                            draggingOffsetY += itemHeight
                                                        }
                                                        val currentTop = itemInfo.offset + draggingOffsetY
                                                        val currentBottom = currentTop + itemHeight
                                                        val edgeZone = 140f
                                                        autoScrollVelocity = when {
                                                            currentTop < layoutInfo.viewportStartOffset + edgeZone -> -22f
                                                            currentBottom > layoutInfo.viewportEndOffset - edgeZone -> 22f
                                                            else -> 0f
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("report_folder_drag_handle_${folder.folderKey}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.DragHandle,
                                            contentDescription = "Drag to reorder ${folder.title}",
                                            tint = if (isBeingDragged) Color.White else if (isDarkRow) ElectricBlueGlow else RoyalElectricBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accent.copy(alpha = 0.14f),
                                    border = BorderStroke(0.9.dp, accent.copy(alpha = 0.48f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = reportIcon,
                                            contentDescription = folder.title,
                                            tint = if (isDarkRow) Color.White else accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isCustomizingOrder) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isBeingDragged) MetallicOrange else RoyalElectricBlue.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "#${index + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isBeingDragged) Color.White else if (isDarkRow) ElectricBlueGlow else RoyalElectricBlue,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = folder.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkRow) Color.White else com.example.ui.theme.DeepNavyText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!folder.isVisible && isCustomizingOrder) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MetallicOrange.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "HIDDEN",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MetallicOrange,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = folder.subtitle.ifBlank { reportType.subtitle },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDarkRow) com.example.ui.theme.TextSecondaryDark else com.example.ui.theme.DarkSlateSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (canCustomizeFolders && isCustomizingOrder) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    IconButton(
                                        onClick = { moveDraftFolder(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("report_folder_move_up_${folder.folderKey}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward,
                                            contentDescription = "Move ${folder.title} up",
                                            tint = if (index > 0) RoyalElectricBlue else MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { moveDraftFolder(index, index + 1) },
                                        enabled = index < displayedFolders.lastIndex,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("report_folder_move_down_${folder.folderKey}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = "Move ${folder.title} down",
                                            tint = if (index < displayedFolders.lastIndex) RoyalElectricBlue else MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { editingFolder = folder },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("report_folder_edit_${folder.folderKey}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit ${folder.title}",
                                            tint = if (isDarkRow) ElectricBlueGlow else RoyalElectricBlue,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onUpdateReportFolder(
                                                folder.folderKey,
                                                folder.title,
                                                folder.subtitle,
                                                !folder.isVisible
                                            )
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("report_folder_toggle_visibility_${folder.folderKey}")
                                    ) {
                                        Icon(
                                            imageVector = if (folder.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (folder.isVisible) "Hide ${folder.title}" else "Restore ${folder.title}",
                                            tint = if (folder.isVisible) BrandGreenPrimary else MetallicOrange,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open ${folder.title}",
                                    tint = if (isDarkRow) ElectricBlueGlow else RoyalElectricBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (canCustomizeFolders && showAddFolderDialog) {
            ReportFolderEditorDialog(
                initialFolder = null,
                onDismiss = { showAddFolderDialog = false },
                onSave = { title, subtitle, reportType, _ ->
                    onAddCustomReportFolder(title, subtitle, reportType)
                    showAddFolderDialog = false
                }
            )
        }

        if (canCustomizeFolders) {
            editingFolder?.let { folder ->
                ReportFolderEditorDialog(
                    initialFolder = folder,
                    onDismiss = { editingFolder = null },
                    onSave = { title, subtitle, _, visible ->
                        onUpdateReportFolder(folder.folderKey, title, subtitle, visible)
                        editingFolder = null
                    }
                )
            }
        }
        return
    }

    // SEPARATE FULL-SCREEN REPORT PAGE WITH BACK NAVIGATION
    BackHandler {
        openedReport = null
        openedFolderTitle = null
        openedFolderSubtitle = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_detail_fullscreen_${activeOpenedReport.name}")
    ) {
        BrandHeaderBanner(
            title = openedFolderTitle?.takeIf { it.isNotBlank() } ?: activeOpenedReport.title,
            subtitle = "C&A GAS • ${openedFolderSubtitle?.takeIf { it.isNotBlank() } ?: activeOpenedReport.subtitle}" +
                if (isReadOnly || userRole.isReadOnlyRole) " • Read-Only" else "",
            headerGradient = if (isReadOnly || userRole.isReadOnlyRole) RoleHeaderPalettes.OwnerGradient else RoleHeaderPalettes.AdminGradient,
            accentBarColor = if (isReadOnly || userRole.isReadOnlyRole) RoleHeaderPalettes.OwnerAccent else RoleHeaderPalettes.AdminAccent,
            trailingContent = {
                IconButton(
                    onClick = {
                        openedReport = null
                        openedFolderTitle = null
                        openedFolderSubtitle = null
                    },
                    modifier = Modifier.testTag("reports_detail_header_back_icon")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Reports",
                        tint = Color.White
                    )
                }
            }
        )

        val isDarkTopBar = LocalIsDarkTheme.current
        Surface(
            color = if (isDarkTopBar) ObsidianElevated else Color(0xFFF1F5F9),
            border = BorderStroke(
                width = 0.8.dp,
                color = if (isDarkTopBar) ElectricBlueGlow.copy(alpha = 0.28f) else com.example.ui.theme.ChromeBorderLight
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { openedReport = null },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDarkTopBar) RoyalElectricBlue.copy(alpha = 0.25f) else Color.White,
                    border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("reports_detail_back_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Reports",
                            tint = if (isDarkTopBar) ArcticWhite else RoyalElectricBlue,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Back to Reports",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTopBar) ArcticWhite else RoyalElectricBlue
                        )
                    }
                }
                Text(
                    text = "${table.rows.size} row(s)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTopBar) ElectricBlueGlow else com.example.ui.theme.DeepNavyText
                )
            }
        }

        // Dedicated Full-Screen Report Detail content (filters, Category Folder Grid, export bar, and table)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("reports_detail_content_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // Period Toggle (Daily / Weekly / Monthly for LPG Exchange; Daily / Monthly for Sales/Purchase)
            val supportsDailyMonthlyToggle = selectedReport == ReportType.STAFF_PRODUCT_SALES ||
                selectedReport == ReportType.PURCHASE_COMPANY_PRODUCT ||
                selectedReport == ReportType.PURCHASE_REGISTER ||
                selectedReport == ReportType.STAFF_WISE_SALES ||
                selectedReport == ReportType.MANUAL_ENTRY_REPORT ||
                selectedReport == ReportType.MANUAL_PURCHASE_REPORT ||
                selectedReport == ReportType.MANUAL_CLOSING_REPORT ||
                selectedReport == ReportType.MANUAL_QUARANTINE_REPORT ||
                selectedReport == ReportType.STAFF_TRIP_REPORT ||
                selectedReport == ReportType.DAILY_EMPTY_COLLECTION_REPORT ||
                selectedReport == ReportType.CROSS_CATEGORY_EXCHANGE_REPORT

            if (selectedReport == ReportType.LPG_EXCHANGE_REPORT) {
                item(key = "exchange_report_period_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExchangePeriodFilter.entries.forEach { period ->
                            FilterChip(
                                selected = exchangePeriod == period,
                                onClick = {
                                    exchangePeriod = period
                                    purchaseDailyMode = (period == ExchangePeriodFilter.DAILY)
                                },
                                label = { Text("${period.label} Report") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (period == ExchangePeriodFilter.WEEKLY) RoyalElectricBlue else BrandGreenPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("exchange_period_${period.name.lowercase()}")
                            )
                        }
                    }
                }
                item(key = "exchange_report_section_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExchangeSectionFilter.entries.forEach { sec ->
                            FilterChip(
                                selected = exchangeSection == sec,
                                onClick = { exchangeSection = sec },
                                label = { Text(sec.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MetallicOrange,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("exchange_section_${sec.name.lowercase()}")
                            )
                        }
                    }
                }
            } else if (supportsDailyMonthlyToggle) {
                item(key = "report_period_toggle") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = purchaseDailyMode,
                            onClick = { purchaseDailyMode = true },
                            label = { Text("Daily Report") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandRedSecondary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("purchase_report_daily_chip")
                        )
                        FilterChip(
                            selected = !purchaseDailyMode,
                            onClick = { purchaseDailyMode = false },
                            label = { Text("Monthly Report") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandGreenPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("purchase_report_monthly_chip")
                        )
                    }
                }
            }

            // Supplier / Purchase Company filter chips for Purchase reports
            if ((selectedReport == ReportType.PURCHASE_REGISTER ||
                    selectedReport == ReportType.PURCHASE_COMPANY_PRODUCT ||
                    selectedReport == ReportType.MANUAL_PURCHASE_REPORT) &&
                recentPurchaseCompanies.isNotEmpty()
            ) {
                item(key = "report_supplier_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = purchaseCompanyFilter == null,
                            onClick = { purchaseCompanyFilter = null },
                            label = { Text("All Suppliers") },
                            modifier = Modifier.testTag("report_supplier_all")
                        )
                        recentPurchaseCompanies.forEach { company ->
                            FilterChip(
                                selected = purchaseCompanyFilter.equals(company, ignoreCase = true),
                                onClick = { purchaseCompanyFilter = company },
                                label = { Text(company) }
                            )
                        }
                    }
                }
            }

            item(key = "report_date_or_month") {
                when {
                    selectedReport == ReportType.LPG_EXCHANGE_REPORT -> {
                        if (exchangePeriod == ExchangePeriodFilter.MONTHLY) {
                            MonthSelectorBar(
                                yearMonth = selectedYearMonth,
                                onYearMonthChanged = onYearMonthSelected
                            )
                        } else {
                            DateSelectorBar(selectedDate = selectedDate, onDateSelected = onDateSelected)
                        }
                    }
                    supportsDailyMonthlyToggle -> {
                        if (purchaseDailyMode) {
                            DateSelectorBar(selectedDate = selectedDate, onDateSelected = onDateSelected)
                        } else {
                            MonthSelectorBar(
                                yearMonth = selectedYearMonth,
                                onYearMonthChanged = onYearMonthSelected
                            )
                        }
                    }
                    selectedReport == ReportType.MONTHLY_SALES ||
                        selectedReport == ReportType.PRODUCT_WISE_SALES -> {
                        MonthSelectorBar(
                            yearMonth = selectedYearMonth,
                            onYearMonthChanged = onYearMonthSelected
                        )
                    }
                    else -> {
                        DateSelectorBar(selectedDate = selectedDate, onDateSelected = onDateSelected)
                    }
                }
            }

            // Staff / Vehicle filter for Daily Vehicle, LPG Exchange, Staff Product Sales & Customer Pending Reports
            if (selectedReport == ReportType.DAILY_VEHICLE ||
                selectedReport == ReportType.LPG_EXCHANGE_REPORT ||
                selectedReport == ReportType.STAFF_PRODUCT_SALES ||
                selectedReport == ReportType.CUSTOMER_PENDING ||
                selectedReport == ReportType.MANUAL_PENDING_FIFO_REPORT ||
                selectedReport == ReportType.MANUAL_CLOSING_REPORT
            ) {
                item(key = "report_vehicle_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = vehicleFilterId == null,
                            onClick = {
                                vehicleFilterId = null
                                onSelectVehicle(null)
                            },
                            label = {
                                Text(
                                    if (selectedReport == ReportType.STAFF_PRODUCT_SALES) {
                                        "All Staff (${vehicles.size})"
                                    } else {
                                        "All ${vehicles.size} Vehicles"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("report_vehicle_all")
                        )
                        vehicles.forEach { v ->
                            FilterChip(
                                selected = vehicleFilterId == v.id,
                                onClick = {
                                    vehicleFilterId = v.id
                                    onSelectVehicle(v.id)
                                },
                                label = { Text(v.name) }
                            )
                        }
                    }
                }
            }

            // Compact Small-List Style Category Folders for instant category-wise report view & export
            if (supportsCategoryFolders) {
                item(key = "report_category_folders") {
                    val trailingAllAction: (@Composable () -> Unit)? = if (!showAllReportRows && baseTable.rows.isNotEmpty()) {
                        {
                            TextButton(
                                onClick = { showAllReportRows = true },
                                modifier = Modifier.testTag("report_view_all_rows_button")
                            ) {
                                Text(
                                    text = "All (${baseTable.rows.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else null
                    if (useDynamicFolders) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DynamicCategoryFolderGrid(
                                stats = dynamicFolderStats,
                                selectedCategoryId = selectedDynamicCategoryId,
                                onSelectCategoryId = { id ->
                                    selectedDynamicCategoryId = id
                                    selectedCategory = sortedCategories.firstOrNull { it.id == id }?.legacyEnum
                                    if (id != null) showAllReportRows = false
                                },
                                sectionTitle = "Report Category Folders"
                            )
                            if (trailingAllAction != null && selectedDynamicCategoryId == null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    trailingAllAction()
                                }
                            }
                        }
                    } else {
                        CategoryFolderGrid(
                            stats = folderStats,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { cat ->
                                selectedCategory = cat
                                if (cat != null) showAllReportRows = false
                            },
                            sectionTitle = "Report Category Folders",
                            headerTrailingAction = trailingAllAction
                        )
                    }
                }
            }

            // Compact Small-Icon Export Toolbar (PDF Save/Share, Excel Save/Share, Cloud & Drive)
            item(key = "report_export_actions") {
                LuxuryGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    accentGlow = RoyalElectricBlue,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactReportIconAction(
                            icon = Icons.Default.PictureAsPdf,
                            label = "PDF",
                            contentDescription = "Save PDF",
                            accentColor = MetallicOrange,
                            filled = true,
                            onClick = { savePdfLauncher.launch("${selectedReport.name.lowercase()}_$selectedDate.pdf") },
                            modifier = Modifier.testTag("export_pdf_save")
                        )
                        CompactReportIconAction(
                            icon = Icons.Default.Share,
                            label = "Share",
                            contentDescription = "Share PDF",
                            accentColor = MetallicOrange,
                            filled = false,
                            onClick = { shareFile(isPdf = true) },
                            modifier = Modifier.testTag("export_pdf_share")
                        )
                        CompactReportIconAction(
                            icon = Icons.Default.TableView,
                            label = "Excel",
                            contentDescription = "Save Excel",
                            accentColor = RoyalElectricBlue,
                            filled = true,
                            onClick = { saveExcelLauncher.launch("${selectedReport.name.lowercase()}_$selectedDate.xlsx") },
                            modifier = Modifier.testTag("export_excel_save")
                        )
                        CompactReportIconAction(
                            icon = Icons.Default.Download,
                            label = "Share",
                            contentDescription = "Share Excel",
                            accentColor = RoyalElectricBlue,
                            filled = false,
                            onClick = { shareFile(isPdf = false) },
                            modifier = Modifier.testTag("export_excel_share")
                        )
                        if (!isReadOnly) {
                            CompactReportIconAction(
                                icon = Icons.Default.CloudUpload,
                                label = "Cloud",
                                contentDescription = "Save Cloud Snapshot",
                                accentColor = MaterialTheme.colorScheme.primary,
                                filled = false,
                                onClick = { onSaveReportCloudAndDrive(selectedReport, table, false) },
                                modifier = Modifier.testTag("report_save_cloud_button")
                            )
                            CompactReportIconAction(
                                icon = Icons.Default.AddToDrive,
                                label = "Drive",
                                contentDescription = "Upload PDF to Drive",
                                accentColor = MaterialTheme.colorScheme.primary,
                                filled = false,
                                onClick = { onSaveReportCloudAndDrive(selectedReport, table, true) },
                                modifier = Modifier.testTag("report_save_drive_button")
                            )
                        }
                    }
                }
            }

            // Report Preview: Keep product rows neatly inside Category Folders until opened
            val hasOpenFolder = if (useDynamicFolders) openedDynamicCategory != null else selectedCategory != null
            val showTable = !supportsCategoryFolders || hasOpenFolder || showAllReportRows
            if (showTable) {
                if (useDynamicFolders && openedDynamicCategory != null) {
                    item(key = "report_opened_dynamic_${openedDynamicCategory.id}") {
                        OpenedDynamicCategoryFolderHeader(
                            category = openedDynamicCategory,
                            itemCount = table.rows.size,
                            subtitle = "${selectedReport.title} • ${table.rows.size} items inside folder",
                            onClose = {
                                selectedDynamicCategoryId = null
                                selectedCategory = null
                            }
                        )
                    }
                } else selectedCategory?.let { openCat ->
                    item(key = "report_opened_folder_header_${openCat.name}") {
                        OpenedCategoryFolderHeader(
                            category = openCat,
                            itemCount = table.rows.size,
                            subtitle = "${selectedReport.title} • ${table.rows.size} items inside folder",
                            onClose = { selectedCategory = null }
                        )
                    }
                }
                if (supportsCategoryFolders && !hasOpenFolder && showAllReportRows) {
                    item(key = "report_collapse_all_bar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Showing all ${baseTable.rows.size} items across folders",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { showAllReportRows = false }) {
                                Text("Back to Folders", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Report Preview Header + Horizontally Scrollable Table Card
                item(key = "report_preview_table") {
                    LuxuryGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        accentGlow = RoyalElectricBlue,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .obsidianRoyalAtmosphere()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = table.reportTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = table.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = com.example.ui.theme.TextSecondaryDark
                                )
                            }
                            SignatureAccentHairline(height = 2.dp)
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(horizontalScrollState)
                        ) {
                            Column {
                                val isDarkTable = LocalIsDarkTheme.current
                                Row(
                                    modifier = Modifier
                                        .background(if (isDarkTable) ObsidianElevated else ElectricBlueSoft)
                                        .padding(vertical = 9.dp, horizontal = 8.dp)
                                ) {
                                    table.headers.forEachIndexed { idx, header ->
                                        Text(
                                            text = header,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTable) ElectricBlueGlow else ElectricBlueOnSoft,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .width(colWidth(idx))
                                                .padding(horizontal = 4.dp)
                                        )
                                    }
                                }

                                if (table.rows.isEmpty()) {
                                    Text(
                                        text = "No entries in this category folder for the selected period.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                } else {
                                    table.rows.forEachIndexed { rowIdx, row ->
                                        val bg = if (rowIdx % 2 == 0) MaterialTheme.colorScheme.surface
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                        Row(
                                            modifier = Modifier
                                                .background(bg)
                                                .padding(vertical = 8.dp, horizontal = 8.dp)
                                        ) {
                                            row.forEachIndexed { idx, value ->
                                                val isNumericCol = idx > if (hasWideSecondCol) 1 else 0
                                                Text(
                                                    text = value,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = if (isNumericCol) JetBrainsMono else MaterialTheme.typography.bodySmall.fontFamily,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .width(colWidth(idx))
                                                        .padding(horizontal = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                table.footerTotals?.let { totals ->
                                    val isDarkFooter = LocalIsDarkTheme.current
                                    Row(
                                        modifier = Modifier
                                            .background(if (isDarkFooter) ObsidianMidnight else MetallicOrangeSoft)
                                            .padding(vertical = 10.dp, horizontal = 8.dp)
                                    ) {
                                        totals.forEachIndexed { idx, value ->
                                            val isNumericCol = idx > if (hasWideSecondCol) 1 else 0
                                            Text(
                                                text = value,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = if (isNumericCol) JetBrainsMono else MaterialTheme.typography.labelMedium.fontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkFooter) MetallicOrangeBright else MetallicOrangeOnSoft,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .width(colWidth(idx))
                                                    .padding(horizontal = 4.dp)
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

            item(key = "report_bottom_spacer") {
                Spacer(Modifier.height(72.dp))
            }
        }
    }
}

private fun detectRowCategory(row: List<String>): ProductCategory? {
    for (cell in row.take(4)) {
        val trimmed = cell.trim()
        ProductCategory.entries.firstOrNull { cat ->
            trimmed.equals(cat.displayName, ignoreCase = true) ||
                trimmed.startsWith("${cat.shortCode} -", ignoreCase = true)
        }?.let { return it }
    }
    return null
}

private fun computeFolderPreviewTotals(
    reportType: ReportType,
    rows: List<List<String>>
): Pair<Int, Int> {
    if (rows.isEmpty()) return 0 to 0
    return when (reportType) {
        ReportType.DAILY_STORE -> {
            val fullBal = rows.sumOf { it.getOrNull(5)?.toIntOrNull() ?: 0 }
            val empBal = rows.sumOf { it.getOrNull(10)?.toIntOrNull() ?: 0 }
            fullBal to empBal
        }
        ReportType.DAILY_VEHICLE -> {
            val fullBal = rows.sumOf { it.getOrNull(5)?.toIntOrNull() ?: 0 }
            val empBal = rows.sumOf { it.getOrNull(9)?.toIntOrNull() ?: 0 }
            fullBal to empBal
        }
        ReportType.FULL_EMPTY_STOCK -> {
            val fullBal = rows.sumOf { it.getOrNull(4)?.toIntOrNull() ?: 0 }
            val empBal = rows.sumOf { it.getOrNull(7)?.toIntOrNull() ?: 0 }
            fullBal to empBal
        }
        ReportType.PRODUCT_WISE_SALES -> {
            val sold = rows.sumOf { it.getOrNull(2)?.toIntOrNull() ?: 0 }
            val emp = rows.sumOf { it.getOrNull(3)?.toIntOrNull() ?: 0 }
            sold to emp
        }
        ReportType.STAFF_PRODUCT_SALES -> {
            val sold = rows.sumOf { it.getOrNull(5)?.toIntOrNull() ?: 0 }
            val emp = rows.sumOf { it.getOrNull(6)?.toIntOrNull() ?: 0 }
            sold to emp
        }
        ReportType.PURCHASE_COMPANY_PRODUCT -> {
            val fullPur = rows.sumOf { it.getOrNull(2)?.toIntOrNull() ?: 0 }
            val empPur = rows.sumOf { it.getOrNull(3)?.toIntOrNull() ?: 0 }
            fullPur to empPur
        }
        else -> {
            val qty = rows.sumOf { it.getOrNull(4)?.toIntOrNull() ?: 0 }
            qty to 0
        }
    }
}

private fun detectRowDynamicCategory(
    row: List<String>,
    categories: List<ProductCategoryEntity>
): ProductCategoryEntity? {
    if (categories.isEmpty()) return null
    for (cell in row.take(4)) {
        val trimmed = cell.trim()
        categories.firstOrNull { cat ->
            trimmed.equals(cat.name, ignoreCase = true) ||
                trimmed.startsWith("${cat.name} -", ignoreCase = true) ||
                trimmed.equals(cat.legacyEnum.displayName, ignoreCase = true) ||
                trimmed.startsWith("${cat.legacyEnum.shortCode} -", ignoreCase = true)
        }?.let { return it }
    }
    return null
}

private fun filterReportTableByDynamicCategory(
    base: ReportTable,
    category: ProductCategoryEntity,
    allCategories: List<ProductCategoryEntity>
): ReportTable {
    val filteredRows = base.rows.filter { detectRowDynamicCategory(it, allCategories)?.id == category.id }
    val recalculatedFooter = base.footerTotals?.mapIndexed { colIdx, origVal ->
        when {
            colIdx == 0 -> "${category.name.take(12).uppercase()} TOTAL"
            origVal.toIntOrNull() != null -> {
                filteredRows.sumOf { row -> row.getOrNull(colIdx)?.toIntOrNull() ?: 0 }.toString()
            }
            origVal.contains("Items", ignoreCase = true) ||
                origVal.contains("Products", ignoreCase = true) ||
                origVal.contains("Cylinders", ignoreCase = true) ||
                origVal.contains("Entries", ignoreCase = true) -> {
                "${filteredRows.size} Items"
            }
            else -> origVal
        }
    }
    return base.copy(
        reportTitle = "${base.reportTitle} • ${category.name}",
        subtitle = "${base.subtitle}  •  Folder: ${category.name} (${filteredRows.size} rows)",
        rows = filteredRows,
        footerTotals = recalculatedFooter
    )
}

private fun filterReportTableByCategory(
    base: ReportTable,
    category: ProductCategory
): ReportTable {
    val filteredRows = base.rows.filter { detectRowCategory(it) == category }
    val recalculatedFooter = base.footerTotals?.mapIndexed { colIdx, origVal ->
        when {
            colIdx == 0 -> "${category.shortCode} TOTAL"
            origVal.toIntOrNull() != null -> {
                filteredRows.sumOf { row -> row.getOrNull(colIdx)?.toIntOrNull() ?: 0 }.toString()
            }
            origVal.contains("Items", ignoreCase = true) ||
                origVal.contains("Products", ignoreCase = true) ||
                origVal.contains("Cylinders", ignoreCase = true) ||
                origVal.contains("Entries", ignoreCase = true) -> {
                "${filteredRows.size} Items"
            }
            else -> origVal
        }
    }
    return base.copy(
        reportTitle = "${base.reportTitle} • ${category.displayName}",
        subtitle = "${base.subtitle}  •  Folder: ${category.displayName} (${filteredRows.size} rows)",
        rows = filteredRows,
        footerTotals = recalculatedFooter
    )
}

@Composable
private fun MonthSelectorBar(
    yearMonth: String,
    onYearMonthChanged: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onYearMonthChanged(shiftMonth(yearMonth, -1)) }) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
            }
            Text(
                text = formatYearMonth(yearMonth),
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMono
            )
            IconButton(onClick = { onYearMonthChanged(shiftMonth(yearMonth, 1)) }) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
            }
        }
    }
}

private fun shiftMonth(ym: String, delta: Int): String {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = fmt.parse(ym)!!
        cal.add(Calendar.MONTH, delta)
        fmt.format(cal.time)
    } catch (_: Exception) {
        ym
    }
}

private fun formatYearMonth(ym: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val outFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
        outFmt.format(inFmt.parse(ym)!!)
    } catch (_: Exception) {
        ym
    }
}

@Composable
private fun CompactReportIconAction(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    accentColor: Color,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .luxuryTapScale()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (filled) accentColor else accentColor.copy(alpha = 0.12f),
        border = if (filled) null else BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (filled) Color.White else accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled) Color.White else accentColor,
                maxLines = 1
            )
        }
    }
}

private fun resolveReportFolderIcon(reportType: ReportType): ImageVector = when (reportType) {
    ReportType.DAILY_STORE -> Icons.Default.Store
    ReportType.DAILY_VEHICLE -> Icons.Default.LocalShipping
    ReportType.LPG_EXCHANGE_REPORT -> Icons.Default.CompareArrows
    ReportType.STAFF_PRODUCT_SALES,
    ReportType.STAFF_WISE_SALES -> Icons.Default.Groups
    ReportType.PURCHASE_COMPANY_PRODUCT,
    ReportType.PURCHASE_REGISTER -> Icons.Default.ReceiptLong
    ReportType.MONTHLY_SALES,
    ReportType.PRODUCT_WISE_SALES -> Icons.Default.Assessment
    ReportType.FULL_EMPTY_STOCK -> Icons.Default.Inventory2
    ReportType.CUSTOMER_PENDING -> Icons.Default.PendingActions
    ReportType.STAFF_WORK_HOURS -> Icons.Default.Schedule
    ReportType.QR_SCAN_HISTORY -> Icons.Default.Assessment
    ReportType.VEHICLE_TRANSFER_REPORT -> Icons.Default.LocalShipping
    ReportType.MANUAL_ENTRY_REPORT -> Icons.Default.ReceiptLong
    ReportType.VEHICLE_EMPTY_RETURNS -> Icons.Default.LocalShipping
    ReportType.MANUAL_PURCHASE_REPORT -> Icons.Default.ReceiptLong
    ReportType.MANUAL_PENDING_FIFO_REPORT -> Icons.Default.PendingActions
    ReportType.MANUAL_CLOSING_REPORT -> Icons.Default.Assessment
    ReportType.MANUAL_QUARANTINE_REPORT -> Icons.Default.Inventory2
    ReportType.STAFF_TRIP_REPORT -> Icons.Default.LocalShipping
    ReportType.DAILY_EMPTY_COLLECTION_REPORT -> Icons.Default.Inventory2
    ReportType.CROSS_CATEGORY_EXCHANGE_REPORT -> Icons.Default.CompareArrows
    ReportType.COMPLAINT_PENDING_REPORT -> Icons.Default.PendingActions
}

@Composable
private fun ReportFolderEditorDialog(
    initialFolder: ReportFolderEntity?,
    onDismiss: () -> Unit,
    onSave: (title: String, subtitle: String, reportType: ReportType, isVisible: Boolean) -> Unit
) {
    val isEdit = initialFolder != null
    var title by remember(initialFolder?.folderKey) { mutableStateOf(initialFolder?.title ?: "") }
    var subtitle by remember(initialFolder?.folderKey) { mutableStateOf(initialFolder?.subtitle ?: "") }
    var selectedType by remember(initialFolder?.folderKey) {
        mutableStateOf(
            initialFolder?.let { runCatching { ReportType.valueOf(it.reportTypeName) }.getOrNull() }
                ?: ReportType.MONTHLY_SALES
        )
    }
    var isVisible by remember(initialFolder?.folderKey) { mutableStateOf(initialFolder?.isVisible ?: true) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Report Folder" else "Add Report Folder",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        if (it.length <= 80) {
                            title = it
                            errorText = null
                        }
                    },
                    label = { Text("Folder Name *") },
                    placeholder = { Text("e.g., Sales Summary") },
                    singleLine = true,
                    isError = errorText != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_folder_title_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { if (it.length <= 160) subtitle = it },
                    label = { Text("Subtitle / Description") },
                    placeholder = { Text("Short description shown under folder name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_folder_subtitle_input")
                )
                if (!isEdit) {
                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_folder_type_selector")
                        ) {
                            Text(
                                text = "Report Source: ${selectedType.title}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            ReportType.entries.forEach { rt ->
                                DropdownMenuItem(
                                    text = { Text(rt.title) },
                                    onClick = {
                                        selectedType = rt
                                        if (title.isBlank()) title = rt.title
                                        if (subtitle.isBlank()) subtitle = rt.subtitle
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                errorText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isBlank()) {
                        errorText = "Folder name is required."
                        return@Button
                    }
                    onSave(clean, subtitle.trim(), selectedType, isVisible)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                modifier = Modifier.testTag("report_folder_dialog_save_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}


