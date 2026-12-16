package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Outbox
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseQrBatchEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.VehicleEmptyReturnBatchEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchProductEntry
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.StoreStockRow
import com.example.data.model.TransactionDisplayItem
import com.example.data.model.TransactionType
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.CategoryFolderGrid
import com.example.ui.components.CategoryFolderStat
import com.example.ui.components.CustomerProductChangeDialog
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.DynamicCategoryFolderGrid
import com.example.ui.components.DynamicCategoryFolderStat
import com.example.ui.components.EditTransactionDialog
import com.example.ui.components.Futuristic3DCylinderVisual
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.OpenedCategoryFolderHeader
import com.example.ui.components.OpenedDynamicCategoryFolderHeader
import com.example.ui.components.CompactHeaderActionIconButton
import com.example.ui.components.OpeningStockEditDialog
import com.example.ui.components.ProductSearchEngine
import com.example.ui.components.QuickItemSearchBar
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.StockPill
import com.example.ui.components.SupplierFormInput
import com.example.ui.components.TransactionEntryDialog
import com.example.ui.components.PremiumBlueBackdrop
import com.example.ui.components.categoryVisualStyle
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenLight
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueTextLight
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.GlossyCardWhite
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SignatureRoyalBackground
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.theme.WarningDarkOrange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StoreModalAction {
    PURCHASE_FULL,
    PURCHASE_EMPTY,
    PURCHASE_COMPLAINT_REPLACE,
    FULL_INWARD,
    EMPTY_INWARD,
    FULL_DISPATCH_VEHICLE,
    FULL_RETURN_VEHICLE,
    EMPTY_RECEIVED_VEHICLE,
    EMPTY_DISPATCH_PLANT,
    ADJUST_FULL_IN,
    ADJUST_FULL_OUT,
    ADJUST_EMPTY_IN,
    ADJUST_EMPTY_OUT,
    DAMAGED_ADD,
    DAMAGED_REMOVE
}

@Composable
fun StoreManagementScreen(
    selectedDate: String,
    storeRows: List<StoreStockRow>,
    products: List<ProductEntity>,
    allProducts: List<ProductEntity> = products,
    categories: List<ProductCategoryEntity> = emptyList(),
    vehicles: List<VehicleEntity>,
    transactions: List<TransactionDisplayItem>,
    suppliers: List<SupplierEntity> = emptyList(),
    recentPurchaseCompanies: List<String> = emptyList(),
    recentCustomerNames: List<String> = emptyList(),
    isReadOnly: Boolean = false,
    externalSearchQuery: String? = null,
    onConsumeExternalSearch: () -> Unit = {},
    onOpenGlobalQuickSearch: () -> Unit = {},
    onCreateSupplier: ((SupplierFormInput, onSaved: (SupplierEntity) -> Unit) -> Unit)? = null,
    onDateSelected: (String) -> Unit,
    onRecordTransaction: (TransactionType, Long, Long?, Int, String, String, String) -> Unit,
    onRecordBatchTransactions: (
        type: TransactionType,
        items: List<BatchProductEntry>,
        vehicleId: Long?,
        notes: String,
        purchaseCompanyName: String,
        customerName: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onRecordCustomerProductChange: (
        mode: CustomerChangeMode,
        returnedProductId: Long,
        givenProductId: Long?,
        vehicleId: Long?,
        quantity: Int,
        customerName: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onRecordMultiCustomerProductChange: (
        mode: CustomerChangeMode,
        returnedItems: List<CustomerExchangeItem>,
        givenItems: List<CustomerExchangeItem>,
        vehicleId: Long?,
        customerName: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateOpeningStock: (productId: Long, full: Int, empty: Int) -> Unit,
    onUpdateTransaction: (txId: Long, productId: Long, qty: Int, purchaseCompany: String, customerName: String, notes: String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteTransaction: (Long) -> Unit,
    onOpenDifferentGasReturn: () -> Unit = {},
    onOpenReturnHistory: () -> Unit = {},
    onOpenSmartBatchQr: () -> Unit = {},
    isManualStockUnlocked: Boolean = false,
    initialQuickModal: String? = null,
    onConsumeInitialQuickModal: () -> Unit = {},
    onOpenInventory: (() -> Unit)? = null,
    activeCylinders: List<CylinderQrEntity> = emptyList(),
    purchaseQrBatches: List<PurchaseQrBatchEntity> = emptyList(),
    supplierReturnBatches: List<SupplierEmptyReturnBatchEntity> = emptyList(),
    vehicleEmptyReturnBatches: List<VehicleEmptyReturnBatchEntity> = emptyList(),
    qrScanLogs: List<CylinderQrScanLogEntity> = emptyList(),
    onOpenPurchaseQrScanner: () -> Unit = {},
    onOpenSupplierEmptyReturn: () -> Unit = {},
    operatingMode: com.example.data.local.AppOperatingMode = com.example.data.local.AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS
) {
    val isDark = LocalIsDarkTheme.current
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var selectedDynamicCategoryId by remember { mutableStateOf<Long?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeModal by remember { mutableStateOf<StoreModalAction?>(null) }
    var showCustomerChangeDialog by remember { mutableStateOf(false) }
    var showAdjustmentPicker by remember { mutableStateOf(false) }
    var editingOpeningRow by remember { mutableStateOf<StoreStockRow?>(null) }
    var editingTransaction by remember { mutableStateOf<StockTransactionEntity?>(null) }
    var deleteCandidateId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(initialQuickModal, isReadOnly) {
        if (!isReadOnly && !initialQuickModal.isNullOrBlank()) {
            when (initialQuickModal) {
                "PURCHASE" -> activeModal = StoreModalAction.PURCHASE_FULL
                "STOCK_IN" -> activeModal = StoreModalAction.FULL_INWARD
                "TRANSFER" -> activeModal = StoreModalAction.FULL_DISPATCH_VEHICLE
                "ADJUSTMENT" -> showAdjustmentPicker = true
                "EMPTY_RETURN" -> activeModal = StoreModalAction.EMPTY_RECEIVED_VEHICLE
            }
            onConsumeInitialQuickModal()
        }
    }

    LaunchedEffect(externalSearchQuery) {
        if (!externalSearchQuery.isNullOrBlank()) {
            searchQuery = externalSearchQuery
            activeTab = 0
            selectedCategory = null
            selectedDynamicCategoryId = null
            onConsumeExternalSearch()
        }
    }

    val sortedCategories = remember(categories) {
        categories.filter { it.isActive }.sortedWith(compareBy<ProductCategoryEntity> { it.sortOrder }.thenBy { it.id })
    }
    val useDynamicFolders = sortedCategories.isNotEmpty()
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    val openedDynamicCategory = remember(sortedCategories, selectedDynamicCategoryId) {
        sortedCategories.firstOrNull { it.id == selectedDynamicCategoryId }
    }

    val filteredRows = remember(storeRows, selectedCategory, openedDynamicCategory, useDynamicFolders, searchQuery, categoryById) {
        storeRows.filter { row ->
            val catMatch = if (useDynamicFolders) {
                openedDynamicCategory == null ||
                    row.product.categoryId == openedDynamicCategory.id ||
                    (row.product.categoryId == 0L && row.product.category == openedDynamicCategory.legacyEnum)
            } else {
                selectedCategory == null || row.product.category == selectedCategory
            }
            val cat = categoryById[row.product.categoryId]
            catMatch && ProductSearchEngine.matches(
                product = row.product,
                rawQuery = searchQuery,
                categoryName = cat?.name,
                categoryCode = cat?.code
            )
        }
    }

    val dayTransactions = remember(transactions, selectedDate) {
        transactions.filter { it.transaction.businessDate == selectedDate }
    }

    val totalFull = storeRows.sumOf { it.storeFullBalance }
    val totalEmpty = storeRows.sumOf { it.storeEmptyBalance }
    val totalDamaged = storeRows.sumOf { it.damagedBalance }

    val dynamicFolderStats = remember(storeRows, sortedCategories) {
        sortedCategories.map { cat ->
            val catRows = storeRows.filter {
                it.product.categoryId == cat.id || (it.product.categoryId == 0L && it.product.category == cat.legacyEnum)
            }
            DynamicCategoryFolderStat(
                category = cat,
                itemCount = catRows.size,
                fullTotal = catRows.sumOf { it.storeFullBalance },
                emptyTotal = catRows.sumOf { it.storeEmptyBalance }
            )
        }
    }

    val folderStats = remember(storeRows) {
        ProductCategory.activeEntries.map { cat ->
            val catRows = storeRows.filter { it.product.category == cat }
            CategoryFolderStat(
                category = cat,
                itemCount = catRows.size,
                fullTotal = catRows.sumOf { it.storeFullBalance },
                emptyTotal = catRows.sumOf { it.storeEmptyBalance }
            )
        }
    }

    PremiumBlueBackdrop(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        val isQrMode = operatingMode == com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY
        BrandHeaderBanner(
            title = if (isReadOnly) "Store • Inventory (View Only)" else "Store • Inventory & Operations",
            subtitle = "Yard Full: $totalFull  •  Empty: $totalEmpty" +
                (if (totalDamaged > 0) "  •  Damaged: $totalDamaged" else "") +
                " • " + (if (isQrMode) "QR Ledger" else "Manual Ledger") +
                (if (isReadOnly) " • Read-Only" else ""),
            headerGradient = if (isReadOnly) RoleHeaderPalettes.OwnerGradient else RoleHeaderPalettes.InsideStoreGradient,
            accentBarColor = if (isReadOnly) RoleHeaderPalettes.OwnerAccent else RoleHeaderPalettes.InsideStoreAccent,
            trailingContent = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactHeaderActionIconButton(
                        icon = Icons.Default.Search,
                        contentDescription = "Quick Item Search",
                        onClick = onOpenGlobalQuickSearch,
                        testTag = "store_global_quick_search_button",
                        pillSize = 34.dp,
                        iconSize = 18.dp
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Quick Item Search Bar positioned prominently ABOVE Date Selector
            QuickItemSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Quick Item Search (name, code, ID, size, PCS, M)...",
                testTag = "store_search_field",
                clearTestTag = "store_search_clear_button"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateSelectorBar(
                    selectedDate = selectedDate,
                    onDateSelected = onDateSelected,
                    midnightSurface = isDark,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("store_date_selector")
                )
                if (onOpenInventory != null) {
                    OutlinedButton(
                        onClick = onOpenInventory,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("store_open_inventory_categories_button")
                    ) {
                        Text(
                            text = "Company Stock",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = activeTab,
            containerColor = if (isDark) ObsidianDeep else GlossyCardWhite.copy(alpha = 0.94f),
            contentColor = if (isDark) ArcticWhite else RoyalElectricBlue,
            indicator = { tabPositions ->
                if (activeTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                        height = 3.dp,
                        color = if (isDark) MetallicOrangeBright else RoyalElectricBlue
                    )
                }
            }
        ) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                selectedContentColor = if (isDark) ArcticWhite else RoyalElectricBlue,
                unselectedContentColor = if (isDark) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text("Folder (${storeRows.size})", fontWeight = FontWeight.Bold, maxLines = 1) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                selectedContentColor = if (isDark) ArcticWhite else RoyalElectricBlue,
                unselectedContentColor = if (isDark) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text("Ledger (${dayTransactions.size})", fontWeight = FontWeight.Bold, maxLines = 1) }
            )
            if (isQrMode) {
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    selectedContentColor = if (isDark) ArcticWhite else RoyalElectricBlue,
                    unselectedContentColor = if (isDark) PlatinumMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("store_tab_qr_inventory"),
                    text = {
                        val storeQrCount = activeCylinders.count { it.isActive && it.locationType == CylinderLocationType.MAIN_STORE }
                        Text("QR Stock ($storeQrCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                )
            }
        }
        LaunchedEffect(isQrMode) {
            if (!isQrMode && activeTab == 2) activeTab = 0
        }

        if (activeTab == 0) {
            val showProducts = (if (useDynamicFolders) openedDynamicCategory != null else selectedCategory != null) || searchQuery.isNotBlank()
            val storeActionItems = remember(isReadOnly, isQrMode) {
                if (!isReadOnly) {
                    buildList {
                        if (isQrMode) {
                            add(StoreVerticalActionItem("Purchase QR Scanner", "Scan physical Full/Empty cylinder QRs into Store", Icons.Default.QrCodeScanner, RoyalElectricBlue) { onOpenPurchaseQrScanner() })
                            add(StoreVerticalActionItem("Empty Cylinder Return to Supplier", "Prepare, Handover QR Scan & print Supplier Return Receipt", Icons.Default.Outbox, MetallicOrange) { onOpenSupplierEmptyReturn() })
                        } else {
                            add(StoreVerticalActionItem("Purchase Full", "Record full stock / cylinder supplier purchase (Manual)", Icons.Default.AddShoppingCart, BrandGreenPrimary) { activeModal = StoreModalAction.PURCHASE_FULL })
                            add(StoreVerticalActionItem("Purchase Empty", "Record empty cylinder purchase from supplier (Manual)", Icons.Default.AddBusiness, BrandGreenPrimary) { activeModal = StoreModalAction.PURCHASE_EMPTY })
                        }
                        add(StoreVerticalActionItem("Complaint Replace", "Swap defective empty shells with supplier", Icons.Default.SwapHoriz, MetallicOrange) { activeModal = StoreModalAction.PURCHASE_COMPLAINT_REPLACE })
                        add(StoreVerticalActionItem("Dispatch to Vehicle", "Load full stock from store onto a vehicle", Icons.Default.LocalShipping, MetallicOrange) { activeModal = StoreModalAction.FULL_DISPATCH_VEHICLE })
                        add(StoreVerticalActionItem("Full Return (Veh)", "Receive full stock returned by delivery vehicle", Icons.AutoMirrored.Filled.Input, RoyalElectricBlue) { activeModal = StoreModalAction.FULL_RETURN_VEHICLE })
                        add(StoreVerticalActionItem("Empty Recd (Veh)", "Receive empty cylinders returned by vehicle", Icons.AutoMirrored.Filled.Input, RoyalElectricBlue) { activeModal = StoreModalAction.EMPTY_RECEIVED_VEHICLE })
                        add(StoreVerticalActionItem("Customer Change", "Exchange full or empty cylinders for a customer", Icons.Default.SwapHoriz, Color(0xFF7C3AED)) { showCustomerChangeDialog = true })
                        add(StoreVerticalActionItem("Diff Gas Return", "Log cross-product or Arab/Emirates gas exchange", Icons.Default.SwapHoriz, MetallicOrange) { onOpenDifferentGasReturn() })
                        add(StoreVerticalActionItem("Return History", "View all customer & staff exchange history", Icons.Default.History, RoyalElectricBlue) { onOpenReturnHistory() })
                        add(StoreVerticalActionItem("Full Inward", "Direct full stock inward entry to store", Icons.AutoMirrored.Filled.Input, BrandGreenPrimary) { activeModal = StoreModalAction.FULL_INWARD })
                        add(StoreVerticalActionItem("Empty Inward", "Direct empty cylinder inward entry to store", Icons.AutoMirrored.Filled.Input, BrandGreenPrimary) { activeModal = StoreModalAction.EMPTY_INWARD })
                        add(StoreVerticalActionItem("Empty Dispatch", "Send empty cylinders to refill plant", Icons.Default.Outbox, MetallicOrange) { activeModal = StoreModalAction.EMPTY_DISPATCH_PLANT })
                        add(StoreVerticalActionItem("Stock Adjustment", "Adjust full, empty, or damaged stock balance", Icons.Default.Tune, RoyalElectricBlue) { showAdjustmentPicker = true })
                    }
                } else {
                    buildList {
                        if (isQrMode) {
                            add(StoreVerticalActionItem("Purchase QR History", "View Supplier Purchase QR records (Read-Only)", Icons.Default.QrCodeScanner, RoyalElectricBlue) { onOpenPurchaseQrScanner() })
                            add(StoreVerticalActionItem("Supplier Empty Return Receipts", "View Empty Cylinder Supplier Return receipts (Read-Only)", Icons.Default.Outbox, MetallicOrange) { onOpenSupplierEmptyReturn() })
                        }
                        add(StoreVerticalActionItem("Return History", "View customer & staff exchange history", Icons.Default.History, RoyalElectricBlue) { onOpenReturnHistory() })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("store_vertical_scroll_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "store_category_folders") {
                    if (useDynamicFolders) {
                        DynamicCategoryFolderGrid(
                            stats = dynamicFolderStats,
                            selectedCategoryId = selectedDynamicCategoryId,
                            onSelectCategoryId = { id ->
                                if (selectedDynamicCategoryId == id) {
                                    selectedDynamicCategoryId = null
                                    selectedCategory = null
                                } else {
                                    selectedDynamicCategoryId = id
                                    selectedCategory = sortedCategories.firstOrNull { it.id == id }?.legacyEnum
                                }
                            },
                            sectionTitle = "Inside Store Category Folders"
                        )
                    } else {
                        CategoryFolderGrid(
                            stats = folderStats,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { cat ->
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            sectionTitle = "Inside Store Category Folders",
                            onMidnightBackground = isDark
                        )
                    }
                }
                if (showProducts) {
                    if (useDynamicFolders && openedDynamicCategory != null) {
                        item(key = "store_opened_dynamic_${openedDynamicCategory.id}") {
                            OpenedDynamicCategoryFolderHeader(
                                category = openedDynamicCategory,
                                itemCount = filteredRows.size,
                                subtitle = "Inside Store • ${filteredRows.size} products inside folder",
                                onClose = {
                                    selectedDynamicCategoryId = null
                                    selectedCategory = null
                                }
                            )
                        }
                    } else selectedCategory?.let { openCat ->
                        item(key = "store_opened_folder_header_${openCat.name}") {
                            OpenedCategoryFolderHeader(
                                category = openCat,
                                itemCount = filteredRows.size,
                                subtitle = "Inside Store • ${filteredRows.size} products inside folder",
                                onClose = { selectedCategory = null }
                            )
                        }
                    }
                    if (filteredRows.isEmpty()) {
                        item(key = "store_empty_search_notice") {
                            Text(
                                text = "No matching products found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isDark) PlatinumSilver else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(filteredRows, key = { it.product.id }) { row ->
                            val liveCategoryName = categoryById[row.product.categoryId]?.name ?: row.product.category.displayName
                            StoreProductCard(
                                row = row,
                                categoryLabel = liveCategoryName,
                                canEditOpening = !isReadOnly,
                                onEditOpening = { if (!isReadOnly) editingOpeningRow = row }
                            )
                        }
                    }
                }

                item(key = "store_actions_vertical_header") {
                    Text(
                        text = if (isReadOnly) {
                            "Store Records"
                        } else {
                            "Store Operations & Entries (${storeActionItems.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText,
                        modifier = Modifier
                            .padding(top = 6.dp, bottom = 2.dp)
                            .testTag("store_actions_vertical_section")
                    )
                }
                items(storeActionItems, key = { "store_action_${it.label}" }) { action ->
                    StoreVerticalActionRow(
                        item = action,
                        isDark = isDark
                    )
                }
            }
        } else if (activeTab == 1) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dayTransactions.isEmpty()) {
                    item {
                        Text(
                            text = "No store or vehicle transactions recorded on $selectedDate.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDark) PlatinumSilver else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(dayTransactions, key = { it.transaction.id }) { item ->
                        val tx = item.transaction
                        val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date(tx.timestamp))
                        LuxuryGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            accentGlow = RoyalElectricBlue
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${tx.type.label} — ${item.productName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isDark) PureWhite else DeepNavyText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${item.productCategory.displayName} • Qty: ${tx.quantity} • By ${tx.staffName}" +
                                            (tx.vehicleName?.let { " • $it" } ?: "") +
                                            " • $timeStr",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                    )
                                    if (tx.purchaseCompanyName.isNotBlank()) {
                                        Text(
                                            text = "Company: ${tx.purchaseCompanyName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isDark) ElectricBlueGlow else ElectricBlueTextLight,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (tx.customerName.isNotBlank()) {
                                        Text(
                                            text = "Customer: ${tx.customerName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isDark) MetallicOrangeBright else WarningDarkOrange,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (tx.notes.isNotBlank()) {
                                        Text(
                                            text = "Note: ${tx.notes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                        )
                                    }
                                }
                                if (!isReadOnly) {
                                    IconButton(
                                        onClick = { editingTransaction = tx },
                                        modifier = Modifier.testTag("edit_tx_${tx.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit transaction",
                                            tint = if (isDark) MetallicOrangeBright else WarningDarkOrange
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteCandidateId = tx.id },
                                        modifier = Modifier.testTag("delete_tx_${tx.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete transaction",
                                            tint = if (isDark) BrandRedBright else ErrorDarkRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            StoreQrInventoryAndHistoryTab(
                storeRows = storeRows,
                activeCylinders = activeCylinders,
                purchaseQrBatches = purchaseQrBatches,
                supplierReturnBatches = supplierReturnBatches,
                vehicleEmptyReturnBatches = vehicleEmptyReturnBatches,
                qrScanLogs = qrScanLogs,
                searchQuery = searchQuery,
                isDark = isDark
            )
        }
    }
    }

    // Adjustment type picker
    if (!isReadOnly && showAdjustmentPicker) {
        AlertDialog(
            onDismissRequest = { showAdjustmentPicker = false },
            title = { Text("Select Stock Adjustment Type") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            showAdjustmentPicker = false
                            activeModal = StoreModalAction.ADJUST_FULL_IN
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Full Cylinders (+)") }
                    OutlinedButton(
                        onClick = {
                            showAdjustmentPicker = false
                            activeModal = StoreModalAction.ADJUST_FULL_OUT
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Deduct Full Cylinders (-)") }
                    OutlinedButton(
                        onClick = {
                            showAdjustmentPicker = false
                            activeModal = StoreModalAction.ADJUST_EMPTY_IN
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Empty Cylinders (+)") }
                    OutlinedButton(
                        onClick = {
                            showAdjustmentPicker = false
                            activeModal = StoreModalAction.ADJUST_EMPTY_OUT
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Deduct Empty Cylinders (-)") }
                    OutlinedButton(
                        onClick = {
                            showAdjustmentPicker = false
                            activeModal = StoreModalAction.DAMAGED_ADD
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Mark Damaged Cylinder (+)") }
                    OutlinedButton(
                        onClick = {
                            showAdjustmentPicker = false
                            activeModal = StoreModalAction.DAMAGED_REMOVE
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Resolve Damaged Cylinder (-)") }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAdjustmentPicker = false }) { Text("Close") }
            }
        )
    }

    // Transaction Modal
    if (!isReadOnly) activeModal?.let { action ->
        val (title, txType, needsVehicle) = when (action) {
            StoreModalAction.PURCHASE_FULL -> Triple("Full Cylinder Purchase", TransactionType.STORE_PURCHASE_FULL, false)
            StoreModalAction.PURCHASE_EMPTY -> Triple("Empty Cylinder Purchase", TransactionType.STORE_PURCHASE_EMPTY, false)
            StoreModalAction.PURCHASE_COMPLAINT_REPLACE -> Triple("Purchase Co. Complaint Replace", TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE, false)
            StoreModalAction.FULL_INWARD -> Triple("Full Cylinder Inward", TransactionType.STORE_FULL_INWARD, false)
            StoreModalAction.EMPTY_INWARD -> Triple("Empty Cylinder Inward", TransactionType.STORE_EMPTY_INWARD, false)
            StoreModalAction.FULL_DISPATCH_VEHICLE -> Triple("Dispatch Full to Vehicle", TransactionType.VEHICLE_FULL_RECEIVED, true)
            StoreModalAction.FULL_RETURN_VEHICLE -> Triple("Full Return from Vehicle to Store", TransactionType.VEHICLE_FULL_RETURN_TO_STORE, true)
            StoreModalAction.EMPTY_RECEIVED_VEHICLE -> Triple("Receive Empty from Vehicle", TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE, true)
            StoreModalAction.EMPTY_DISPATCH_PLANT -> Triple("Empty Dispatch (Refill/Plant)", TransactionType.STORE_EMPTY_DISPATCH, false)
            StoreModalAction.ADJUST_FULL_IN -> Triple("Store Full Adjustment (+)", TransactionType.STORE_ADJUST_FULL_IN, false)
            StoreModalAction.ADJUST_FULL_OUT -> Triple("Store Full Adjustment (-)", TransactionType.STORE_ADJUST_FULL_OUT, false)
            StoreModalAction.ADJUST_EMPTY_IN -> Triple("Store Empty Adjustment (+)", TransactionType.STORE_ADJUST_EMPTY_IN, false)
            StoreModalAction.ADJUST_EMPTY_OUT -> Triple("Store Empty Adjustment (-)", TransactionType.STORE_ADJUST_EMPTY_OUT, false)
            StoreModalAction.DAMAGED_ADD -> Triple("Mark Store Damaged Cylinder (+)", TransactionType.STORE_DAMAGED_ADD, false)
            StoreModalAction.DAMAGED_REMOVE -> Triple("Resolve Store Damaged Cylinder (-)", TransactionType.STORE_DAMAGED_REMOVE, false)
        }

        val isPurchaseAction = txType == TransactionType.STORE_PURCHASE_FULL ||
            txType == TransactionType.STORE_PURCHASE_EMPTY ||
            txType == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE
        val showCustField = false

        TransactionEntryDialog(
            title = title,
            transactionType = txType,
            products = products,
            categories = categories,
            vehicles = vehicles,
            requireVehicleSelection = needsVehicle,
            showPurchaseCompanyField = isPurchaseAction,
            suppliers = suppliers,
            recentPurchaseCompanies = recentPurchaseCompanies,
            onCreateSupplier = onCreateSupplier,
            showCustomerNameField = showCustField,
            recentCustomerNames = recentCustomerNames,
            availableStockHint = { productId, _ ->
                val row = storeRows.firstOrNull { it.product.id == productId }
                row?.let { "Store Available -> Full: ${it.storeFullBalance}  |  Empty: ${it.storeEmptyBalance}" }
            },
            liveCalculationPreview = { productId, _, qty, _ ->
                val row = storeRows.firstOrNull { it.product.id == productId }
                if (row == null || qty <= 0) null
                else {
                    val previewTx = StockTransactionEntity(
                        businessDate = selectedDate,
                        timestamp = 0L,
                        type = txType,
                        productId = productId,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = 0L,
                        staffName = "",
                        quantity = qty,
                        notes = ""
                    )
                    val fDelta = StockCalculator.storeFullDelta(previewTx)
                    val eDelta = StockCalculator.storeEmptyDelta(previewTx)
                    val newFull = row.storeFullBalance + fDelta
                    val newEmpty = row.storeEmptyBalance + eDelta
                    buildString {
                        append("Store Calculate: ")
                        if (fDelta != 0) {
                            append("Full ${row.storeFullBalance} -> $newFull")
                        }
                        if (fDelta != 0 && eDelta != 0) append("  |  ")
                        if (eDelta != 0) {
                            append("Empty ${row.storeEmptyBalance} -> $newEmpty")
                        }
                        if (newFull < 0 || newEmpty < 0) {
                            append(" (Insufficient!)")
                        }
                    }
                }
            },
            onDismiss = { activeModal = null },
            onConfirmBatch = { vehicleId, items, notes, purchaseCompany, custName ->
                onRecordBatchTransactions(txType, items, vehicleId, notes, purchaseCompany, custName)
            },
            onConfirm = { productId, vehicleId, qty, notes, purchaseCompany, custName, _ ->
                onRecordTransaction(txType, productId, vehicleId, qty, notes, purchaseCompany, custName)
            }
        )
    }

    if (!isReadOnly && showCustomerChangeDialog) {
        CustomerProductChangeDialog(
            vehicle = null,
            products = products,
            storeRows = storeRows,
            recentCustomerNames = recentCustomerNames,
            onDismiss = { showCustomerChangeDialog = false },
            onConfirmMulti = { mode, retItems, givItems, custName, notes ->
                onRecordMultiCustomerProductChange(mode, retItems, givItems, null, custName, notes)
            },
            onConfirm = { mode, retProdId, givProdId, qty, custName, notes ->
                onRecordCustomerProductChange(mode, retProdId, givProdId, null, qty, custName, notes)
            }
        )
    }

    // Edit Recorded Transaction Dialog
    if (!isReadOnly) editingTransaction?.let { tx ->
        EditTransactionDialog(
            transaction = tx,
            products = allProducts,
            onDismiss = { editingTransaction = null },
            onConfirm = { prodId, qty, company, custName, notes ->
                onUpdateTransaction(tx.id, prodId, qty, company, custName, notes)
            }
        )
    }

    // Opening Stock Edit Dialog
    if (!isReadOnly) editingOpeningRow?.let { row ->
        OpeningStockEditDialog(
            title = "Set Store Opening Stock ($selectedDate)",
            productName = "${row.product.category.displayName} • ${row.product.name}",
            initialFull = row.openingFull,
            initialEmpty = row.openingEmpty,
            unitType = row.product.unitType,
            onDismiss = { editingOpeningRow = null },
            onConfirm = { full, empty ->
                onUpdateOpeningStock(row.product.id, full, empty)
            }
        )
    }

    // Delete Confirmation
    if (!isReadOnly) deleteCandidateId?.let { txId ->
        AlertDialog(
            onDismissRequest = { deleteCandidateId = null },
            title = { Text("Delete Transaction?") },
            text = { Text("This will remove the transaction and recalculate stock balances (negative balances remain blocked).") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(txId)
                        deleteCandidateId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRedSecondary)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidateId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StoreActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val resolvedTint = if (isDark) tint else when (tint) {
        ElectricBlueGlow -> RoyalElectricBlue
        MetallicOrangeBright -> MetallicOrange
        BrandGreenLight -> Color(0xFF059669)
        else -> tint
    }
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )
        },
        leadingIcon = {
            Icon(icon, contentDescription = label, tint = resolvedTint, modifier = Modifier.size(18.dp))
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (isDark) ObsidianElevated else GlossyCardWhite,
            labelColor = if (isDark) ArcticWhite else DeepNavyText,
            leadingIconContentColor = resolvedTint
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = if (isDark) ElectricBlueBright.copy(alpha = 0.42f) else ChromeBorderLight
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("store_action_${label.lowercase().replace(' ', '_')}")
    )
}

@Composable
private fun StoreProductCard(
    row: StoreStockRow,
    categoryLabel: String = row.product.category.displayName,
    canEditOpening: Boolean = true,
    onEditOpening: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val catStyle = categoryVisualStyle(row.product.category)
    LuxuryGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentGlow = catStyle.primaryColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Futuristic3DCylinderVisual(
                        fullCount = row.storeFullBalance,
                        emptyCount = row.storeEmptyBalance,
                        damagedCount = row.damagedBalance,
                        accentColor = catStyle.primaryColor,
                        modifier = Modifier.size(width = 36.dp, height = 52.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) ElectricBlueGlow else catStyle.primaryColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = row.product.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (row.product.isCylinderType) {
                        StockPill(label = "Full", value = row.storeFullBalance, isFull = true)
                        StockPill(label = "Empty", value = row.storeEmptyBalance, isFull = false)
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDark) ElectricBlueBright.copy(alpha = 0.2f) else RoyalElectricBlue.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${row.product.unitType.currentLabel}: ${row.product.formatQuantityWithUnit(row.storeFullBalance)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ArcticWhite else RoyalElectricBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (canEditOpening) {
                        IconButton(
                            onClick = onEditOpening,
                            modifier = Modifier.testTag("edit_store_opening_${row.product.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit opening stock",
                                tint = if (isDark) MetallicOrangeBright else MetallicOrange,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (row.product.isCylinderType) {
                // Cylinder Full Breakdown
                Surface(
                    color = if (isDark) ObsidianMidnight.copy(alpha = 0.72f) else catStyle.lightContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(0.8.dp, ElectricBlueBright.copy(alpha = if (isDark) 0.36f else 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "FULL: Op ${row.openingFull} + Pur ${row.fullPurchases} + In ${row.fullReturns} - Disp ${row.fullDispatch} = ${row.storeFullBalance}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(5.dp))
                // Cylinder Empty Breakdown
                Surface(
                    color = if (isDark) ObsidianMidnight.copy(alpha = 0.72f) else Color(0xFFFFF3E8),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(0.8.dp, MetallicOrange.copy(alpha = if (isDark) 0.36f else 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "EMPTY: Op ${row.openingEmpty} + Pur ${row.emptyPurchases} + Ret ${row.emptyReturnsToStore} - Disp ${row.emptyDispatch} = ${row.storeEmptyBalance}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) MetallicOrangeBright else Color(0xFFC2410C),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                // Piece (PCS) or Meter (M) Breakdown — no empty cylinder tracking
                val unitLbl = row.product.effectiveUnitLabel
                Surface(
                    color = if (isDark) ObsidianMidnight.copy(alpha = 0.72f) else catStyle.lightContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(0.8.dp, ElectricBlueBright.copy(alpha = if (isDark) 0.36f else 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$unitLbl: ${row.product.unitType.openingLabel} ${row.openingFull} + IN ${row.fullPurchases + row.fullReturns} - OUT ${row.fullDispatch} = ${row.storeFullBalance} $unitLbl",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (row.damagedBalance > 0 || row.storeFullBalance <= 5) {
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (row.damagedBalance > 0) {
                        Surface(
                            color = if (isDark) Color(0xFF45141E) else Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, BrandRedBright.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = "${row.product.unitType.damagedLabel.uppercase()}: ${row.product.formatQuantityWithUnit(row.damagedBalance)} (+${row.damagedAddedToday} / -${row.damagedResolvedToday})",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFFFCA5A5) else BrandRedSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (row.storeFullBalance <= 5) {
                        Surface(
                            color = if (isDark) Color(0xFF3E2208) else Color(0xFFFFEDD5),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, MetallicOrange.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = if (row.storeFullBalance <= 0) "OUT OF STOCK" else "LOW STOCK (${row.product.formatQuantityWithUnit(row.storeFullBalance)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) MetallicOrangeBright else Color(0xFFC2410C),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class StoreVerticalActionItem(
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
    val onClick: () -> Unit
)

@Composable
private fun StoreVerticalActionRow(
    item: StoreVerticalActionItem,
    isDark: Boolean
) {
    LuxuryGlassCard(
        onClick = item.onClick,
        shape = RoundedCornerShape(14.dp),
        accentGlow = item.accentColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_action_${item.label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = item.accentColor.copy(alpha = if (isDark) 0.24f else 0.14f),
                border = BorderStroke(0.9.dp, item.accentColor.copy(alpha = 0.45f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (isDark) ArcticWhite else item.accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) ArcticWhite else DeepNavyText
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Input,
                contentDescription = null,
                tint = item.accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun StoreQrInventoryAndHistoryTab(
    storeRows: List<StoreStockRow>,
    activeCylinders: List<CylinderQrEntity>,
    purchaseQrBatches: List<PurchaseQrBatchEntity>,
    supplierReturnBatches: List<SupplierEmptyReturnBatchEntity>,
    vehicleEmptyReturnBatches: List<VehicleEmptyReturnBatchEntity>,
    qrScanLogs: List<CylinderQrScanLogEntity>,
    searchQuery: String,
    isDark: Boolean
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val storeCylinders = remember(activeCylinders, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        activeCylinders.filter { cyl ->
            cyl.isActive &&
                cyl.locationType == CylinderLocationType.MAIN_STORE &&
                (q.isEmpty() ||
                    cyl.qrCodeId.lowercase(Locale.US).contains(q) ||
                    cyl.productName.lowercase(Locale.US).contains(q) ||
                    cyl.companyName.lowercase(Locale.US).contains(q) ||
                    cyl.fillStatus.label.lowercase(Locale.US).contains(q))
        }
    }
    val lpgFull = remember(storeRows) {
        storeRows.filter { it.product.category == ProductCategory.COOKING_GAS }.sumOf { it.storeFullBalance }
    }
    val lpgEmpty = remember(storeRows) {
        storeRows.filter { it.product.category == ProductCategory.COOKING_GAS }.sumOf { it.storeEmptyBalance }
    }
    val industrialFull = remember(storeRows) {
        storeRows.filter { it.product.category == ProductCategory.INDUSTRIAL_GAS }.sumOf { it.storeFullBalance }
    }
    val industrialEmpty = remember(storeRows) {
        storeRows.filter { it.product.category == ProductCategory.INDUSTRIAL_GAS }.sumOf { it.storeEmptyBalance }
    }
    val brandSummary = remember(storeCylinders) {
        storeCylinders.groupBy { it.companyName.ifBlank { "C&A GAS" } }
            .map { (brand, list) ->
                Triple(
                    brand,
                    list.count { it.fillStatus == CylinderFillStatus.FULL },
                    list.count { it.fillStatus == CylinderFillStatus.EMPTY }
                )
            }
            .sortedByDescending { it.second + it.third }
    }
    val loadingLogs = remember(qrScanLogs) {
        qrScanLogs.filter {
            it.operationCode.contains("LOAD", ignoreCase = true) ||
                it.operationTitle.contains("Load", ignoreCase = true)
        }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("store_qr_inventory_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Summary KPI Card: LPG vs Industrial + Brand-wise QR breakdown
        item(key = "store_qr_summary_card") {
            LuxuryGlassCard(shape = RoundedCornerShape(16.dp), accentGlow = RoyalElectricBlue) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Store Stock Breakdown (LPG & Industrial)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = RoyalElectricBlue.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("LPG Gas (Cooking)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = RoyalElectricBlue)
                                Text("Full: $lpgFull • Empty: $lpgEmpty", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = if (isDark) ArcticWhite else DeepNavyText)
                            }
                        }
                        Surface(
                            color = MetallicOrange.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Industrial Gas", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MetallicOrange)
                                Text("Full: $industrialFull • Empty: $industrialEmpty", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = if (isDark) ArcticWhite else DeepNavyText)
                            }
                        }
                    }
                    if (brandSummary.isNotEmpty()) {
                        Text(
                            text = "Brand-Wise Registered Store Cylinders",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) PlatinumSilver else DarkSlateSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            brandSummary.forEach { (brand, f, e) ->
                                Surface(
                                    color = if (isDark) ObsidianElevated else GlossyCardWhite,
                                    border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.25f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "$brand: $f Full / $e Empty",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) ArcticWhite else DeepNavyText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section Filter Strip
        item(key = "store_qr_filter_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val labels = listOf(
                    "Store QRs (${storeCylinders.size})",
                    "Purchase QR (${purchaseQrBatches.size})",
                    "Store Loading (${loadingLogs.size})",
                    "Empty Returns (${vehicleEmptyReturnBatches.size})",
                    "Supplier Returns (${supplierReturnBatches.size})"
                )
                labels.forEachIndexed { idx, label ->
                    AssistChip(
                        onClick = { selectedSection = idx },
                        label = {
                            Text(
                                text = label,
                                fontWeight = if (selectedSection == idx) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selectedSection == idx) PureWhite else if (isDark) ArcticWhite else DeepNavyText
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (selectedSection == idx) RoyalElectricBlue else if (isDark) ObsidianElevated else GlossyCardWhite
                        )
                    )
                }
            }
        }

        when (selectedSection) {
            0 -> {
                if (storeCylinders.isEmpty()) {
                    item {
                        Text(
                            text = "No registered cylinder QRs currently inside Main Store.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDark) PlatinumSilver else DarkSlateSecondary
                        )
                    }
                } else {
                    items(storeCylinders, key = { it.qrCodeId }) { cyl ->
                        LuxuryGlassCard(
                            shape = RoundedCornerShape(14.dp),
                            accentGlow = if (cyl.fillStatus == CylinderFillStatus.FULL) BrandGreenPrimary else MetallicOrange
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cyl.qrCodeId,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else DeepNavyText
                                    )
                                    Surface(
                                        color = (if (cyl.fillStatus == CylinderFillStatus.FULL) BrandGreenPrimary else MetallicOrange).copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = cyl.fillStatus.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (cyl.fillStatus == CylinderFillStatus.FULL) BrandGreenPrimary else MetallicOrange,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${cyl.productName} • ${cyl.companyName.ifBlank { "C&A GAS" }} • ${cyl.locationDisplayLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                                )
                                if (cyl.lastOperationSummary.isNotBlank()) {
                                    Text(
                                        text = "Status: ${cyl.lastOperationSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (purchaseQrBatches.isEmpty()) {
                    item { Text("No Purchase QR history yet.", color = if (isDark) PlatinumSilver else DarkSlateSecondary) }
                } else {
                    items(purchaseQrBatches, key = { it.batchKey }) { b ->
                        LuxuryGlassCard(shape = RoundedCornerShape(14.dp), accentGlow = BrandGreenPrimary) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${b.referenceNumber} • ${b.supplierName}", fontWeight = FontWeight.ExtraBold, color = if (isDark) ArcticWhite else DeepNavyText)
                                Text("${b.productName} (${b.brandName}) • ${b.conditionStatus} • Accepted: ${b.acceptedCount}", style = MaterialTheme.typography.bodySmall, color = RoyalElectricBlue)
                                Text("By ${b.actorName} • ${dateFmt.format(Date(b.timestampMs))} • ${b.parsedSyncStatus.label}", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                            }
                        }
                    }
                }
            }
            2 -> {
                if (loadingLogs.isEmpty()) {
                    item { Text("No Store Loading QR history yet.", color = if (isDark) PlatinumSilver else DarkSlateSecondary) }
                } else {
                    items(loadingLogs, key = { it.id }) { log ->
                        LuxuryGlassCard(shape = RoundedCornerShape(14.dp), accentGlow = RoyalElectricBlue) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${log.qrCodeId} • ${log.operationTitle}", fontWeight = FontWeight.ExtraBold, color = if (isDark) ArcticWhite else DeepNavyText)
                                Text("${log.productName} • ${log.stockMovementSummary}", style = MaterialTheme.typography.bodySmall, color = RoyalElectricBlue)
                                Text("Staff: ${log.actorName} (ID:${log.actorId}) • ${dateFmt.format(Date(log.timestampMs))}", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                            }
                        }
                    }
                }
            }
            3 -> {
                if (vehicleEmptyReturnBatches.isEmpty()) {
                    item { Text("No Vehicle → Store Empty Return history yet.", color = if (isDark) PlatinumSilver else DarkSlateSecondary) }
                } else {
                    items(vehicleEmptyReturnBatches, key = { it.returnKey }) { ret ->
                        LuxuryGlassCard(shape = RoundedCornerShape(14.dp), accentGlow = MetallicOrange) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${ret.vehicleName} • ${ret.parsedStatus.label}", fontWeight = FontWeight.ExtraBold, color = if (isDark) ArcticWhite else DeepNavyText)
                                Text("Submitted: ${ret.totalScannedQty} • Accepted: ${ret.acceptedQty} • Rejected: ${ret.rejectedQty}", style = MaterialTheme.typography.bodySmall, color = RoyalElectricBlue)
                                Text("By ${ret.staffName} • ${dateFmt.format(Date(ret.submittedAtMs))}", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                            }
                        }
                    }
                }
            }
            else -> {
                if (supplierReturnBatches.isEmpty()) {
                    item { Text("No Empty Cylinder Return to Supplier history yet.", color = if (isDark) PlatinumSilver else DarkSlateSecondary) }
                } else {
                    items(supplierReturnBatches, key = { it.returnKey }) { sr ->
                        LuxuryGlassCard(shape = RoundedCornerShape(14.dp), accentGlow = MetallicOrange) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${sr.returnReference} • ${sr.supplierName}", fontWeight = FontWeight.ExtraBold, color = if (isDark) ArcticWhite else DeepNavyText)
                                Text("${sr.productName} (${sr.brandName}) • ${sr.parsedStatus.label} • Handover Qty: ${sr.handoverScannedQty}", style = MaterialTheme.typography.bodySmall, color = RoyalElectricBlue)
                                Text("Reason: ${sr.returnReason} • ${sr.parsedSyncStatus.label}", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

