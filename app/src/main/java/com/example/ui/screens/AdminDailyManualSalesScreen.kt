package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.model.AuthSession
import com.example.data.model.ProductCategory
import com.example.data.model.StoreStockRow
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.DailyManualSaleLineInput
import com.example.ui.components.DateSelectorBar
import com.example.ui.viewmodel.AppViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalOpenDailyManualSalesEntry = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun AdminDailyManualSalesOverlayHost(
    viewModel: AppViewModel,
    session: AuthSession?,
    selectedDate: String
) {
    val isOpen by viewModel.showAdminDailyManualSalesEntry.collectAsStateWithLifecycle()
    if (!isOpen || session == null || !session.user.isActive || session.user.role != UserRole.ADMIN) {
        return
    }
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val storeRows by viewModel.storeRows.collectAsStateWithLifecycle()
    val displayTransactions by viewModel.allTransactionDisplayItems.collectAsStateWithLifecycle()
    val rawTransactions = remember(displayTransactions) {
        displayTransactions.map { it.transaction }
    }

    AdminDailyManualSalesScreen(
        viewerRole = session.user.role,
        isReadOnly = false,
        initialDate = selectedDate,
        products = allProducts,
        storeRows = storeRows,
        allTransactions = rawTransactions,
        onSaveDailyManualSales = viewModel::saveDailyManualSales,
        onUpdateDailyManualSale = viewModel::updateDailyManualSale,
        onDeleteDailyManualSale = viewModel::deleteDailyManualSale,
        onBack = viewModel::closeAdminDailyManualSalesEntry
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDailyManualSalesScreen(
    viewerRole: UserRole,
    isReadOnly: Boolean,
    initialDate: String,
    products: List<ProductEntity>,
    storeRows: List<StoreStockRow>,
    allTransactions: List<StockTransactionEntity>,
    onSaveDailyManualSales: (
        businessDate: String,
        lines: List<DailyManualSaleLineInput>,
        remarks: String,
        onSaved: () -> Unit
    ) -> Unit,
    onUpdateDailyManualSale: (
        transactionId: Long,
        newBusinessDate: String,
        newProductId: Long,
        newQuantity: Int,
        newRemarks: String,
        onUpdated: () -> Unit
    ) -> Unit,
    onDeleteDailyManualSale: (
        transactionId: Long,
        onDeleted: () -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    // Strict UI-layer Admin-only guard (mirrored in ViewModel + Coordinator).
    if (viewerRole != UserRole.ADMIN || isReadOnly) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Daily Manual Sales Entry", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("daily_manual_sales_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .testTag("daily_manual_sales_access_denied"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Access Denied",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Admin Access Required",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Daily Manual Sales Entry is exclusively restricted to Admin accounts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = onBack) {
                            Text("Go Back")
                        }
                    }
                }
            }
        }
        return
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Entry, 1 = Date-wise History
    var salesDate by remember(initialDate) { mutableStateOf(initialDate) }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var productSearch by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var historySelectedDateOnly by remember { mutableStateOf(false) }

    // Map of productId -> entered quantity string for rapid multi-product daily total entry.
    val quantityInputs = remember { mutableStateMapOf<Long, String>() }

    // Single-product quick picker state (for selecting a product & typing quantity fast).
    var quickPickerExpanded by remember { mutableStateOf(false) }
    var quickSelectedProductId by remember { mutableStateOf<Long?>(null) }
    var quickQtyText by remember { mutableStateOf("") }

    // Edit & Delete dialog states (Admin-only).
    var editingTx by remember { mutableStateOf<StockTransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<StockTransactionEntity?>(null) }

    val activeProducts = remember(products) {
        products
            .filter { it.isActive }
            .sortedWith(compareBy<ProductEntity>({ it.category.ordinal }, { it.name.lowercase(Locale.ROOT) }))
    }
    val productsById = remember(products) { products.associateBy { it.id } }
    val storeFullByProductId = remember(storeRows) {
        storeRows.associate { it.product.id to it.storeFullBalance }
    }

    val dailyManualSalesHistory = remember(allTransactions) {
        allTransactions
            .filter { AdminDailyManualSalesCoordinator.isDailyManualSaleTransaction(it) }
            .sortedWith(
                compareByDescending<StockTransactionEntity> { it.businessDate }
                    .thenByDescending { it.timestamp }
                    .thenByDescending { it.id }
            )
    }

    val selectedDateEntries = remember(dailyManualSalesHistory, salesDate) {
        dailyManualSalesHistory.filter { it.businessDate == salesDate }
    }

    val filteredProducts = remember(activeProducts, selectedCategory, productSearch) {
        val query = productSearch.trim().lowercase(Locale.ROOT)
        activeProducts.filter { p ->
            (selectedCategory == null || p.category == selectedCategory) &&
                (query.isEmpty() || p.name.lowercase(Locale.ROOT).contains(query) ||
                    p.category.displayName.lowercase(Locale.ROOT).contains(query))
        }
    }

    val enteredLines by remember {
        derivedStateOf {
            quantityInputs.entries.mapNotNull { (productId, raw) ->
                val qty = raw.trim().toIntOrNull()
                if (qty != null && qty > 0) DailyManualSaleLineInput(productId, qty) else null
            }
        }
    }
    val totalEnteredCylinders by remember {
        derivedStateOf { enteredLines.sumOf { it.quantity } }
    }

    val groupedHistory = remember(dailyManualSalesHistory, historySelectedDateOnly, salesDate) {
        val source = if (historySelectedDateOnly) {
            dailyManualSalesHistory.filter { it.businessDate == salesDate }
        } else {
            dailyManualSalesHistory
        }
        source.groupBy { it.businessDate }.entries.sortedByDescending { it.key }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Daily Manual Sales Entry",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Admin Only • Daily Total Sales by Gas Product",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("daily_manual_sales_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A4DA2),
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Top segmented tab switch: Entry vs Date-wise History
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val entrySelected = activeTab == 0
                Button(
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("daily_manual_tab_entry"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (entrySelected) Color(0xFF0B63CE) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (entrySelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Daily Entry", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { activeTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("daily_manual_tab_history"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!entrySelected) Color(0xFF0B63CE) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (!entrySelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("History (${dailyManualSalesHistory.size})", fontWeight = FontWeight.Bold)
                }
            }

            if (activeTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .testTag("daily_manual_entry_list"),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Sales Date Selector
                    item(key = "sales_date_card") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = Color(0xFF0B63CE),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Sales Date",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                DateSelectorBar(
                                    selectedDate = salesDate,
                                    onDateSelected = { salesDate = it },
                                    modifier = Modifier.testTag("daily_manual_sales_date_bar")
                                )
                            }
                        }
                    }

                    // 2. Quick Product Selection + Quantity Sold Card
                    item(key = "quick_product_selector_card") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Quick Add by Product",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select a gas product and enter total quantity sold, or fill multiple products directly below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                val quickProduct = quickSelectedProductId?.let { productsById[it] }
                                ExposedDropdownMenuBox(
                                    expanded = quickPickerExpanded,
                                    onExpandedChange = { quickPickerExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = quickProduct?.let { "${it.name} (${it.category.displayName})" } ?: "",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Gas Product") },
                                        placeholder = { Text("Select gas product") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = quickPickerExpanded)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("daily_manual_product_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = quickPickerExpanded,
                                        onDismissRequest = { quickPickerExpanded = false }
                                    ) {
                                        activeProducts.forEach { product ->
                                            val avail = storeFullByProductId[product.id] ?: 0
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(product.name, fontWeight = FontWeight.SemiBold)
                                                            Text(
                                                                text = product.category.displayName,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Text(
                                                            text = "Stock: $avail",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (avail > 0) Color(0xFF047857) else MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    quickSelectedProductId = product.id
                                                    quickQtyText = quantityInputs[product.id].orEmpty()
                                                    quickPickerExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = quickQtyText,
                                        onValueChange = { raw ->
                                            quickQtyText = raw.filter { it.isDigit() }.take(6)
                                        },
                                        label = { Text("Total Qty Sold") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("daily_manual_quick_qty_input")
                                    )
                                    Button(
                                        onClick = {
                                            val pId = quickSelectedProductId
                                            val qty = quickQtyText.toIntOrNull()
                                            if (pId != null && qty != null && qty > 0) {
                                                quantityInputs[pId] = qty.toString()
                                                quickSelectedProductId = null
                                                quickQtyText = ""
                                            }
                                        },
                                        enabled = quickSelectedProductId != null && (quickQtyText.toIntOrNull() ?: 0) > 0,
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("daily_manual_quick_add_btn"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE))
                                    ) {
                                        Text("Apply", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Multi-Product Daily Totals Grid/List
                    item(key = "multi_product_filter_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Enter Daily Totals by Gas Product",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = productSearch,
                                onValueChange = { productSearch = it },
                                placeholder = { Text("Search product (e.g., Oxygen, Acetylene, Argon, CO2...)") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_manual_product_search")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("All (${activeProducts.size})") }
                                    )
                                }
                                items(ProductCategory.entries) { cat ->
                                    val count = activeProducts.count { it.category == cat }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = {
                                                selectedCategory = if (selectedCategory == cat) null else cat
                                            },
                                            label = { Text("${cat.displayName} ($count)") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(filteredProducts, key = { "product_qty_row_${it.id}" }) { product ->
                        val availableFull = storeFullByProductId[product.id] ?: 0
                        val currentValue = quantityInputs[product.id].orEmpty()
                        val enteredQty = currentValue.toIntOrNull() ?: 0
                        val exceedsStock = enteredQty > availableFull

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (enteredQty > 0) {
                                if (exceedsStock) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                else Color(0xFFEFF6FF)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (enteredQty > 0) 1.5.dp else 1.dp,
                                color = when {
                                    exceedsStock -> MaterialTheme.colorScheme.error
                                    enteredQty > 0 -> Color(0xFF0B63CE)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${product.category.displayName} • Store Full: $availableFull",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (exceedsStock) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedTextField(
                                    value = currentValue,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(6)
                                        if (digits.isEmpty()) {
                                            quantityInputs.remove(product.id)
                                        } else {
                                            quantityInputs[product.id] = digits
                                        }
                                    },
                                    placeholder = { Text("0") },
                                    singleLine = true,
                                    isError = exceedsStock,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .width(96.dp)
                                        .testTag("daily_manual_qty_product_${product.id}")
                                )
                            }
                        }
                    }

                    // 4. Optional Remarks + Save Button Card
                    item(key = "remarks_and_save_card") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = remarks,
                                    onValueChange = { remarks = it.take(300) },
                                    label = { Text("Remarks (Optional)") },
                                    placeholder = { Text("e.g., End-of-day consolidated counter & route sales") },
                                    minLines = 2,
                                    maxLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("daily_manual_remarks_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${enteredLines.size} product(s) • $totalEnteredCylinders total cylinders",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0A4DA2)
                                    )
                                    if (enteredLines.isNotEmpty()) {
                                        TextButton(onClick = {
                                            quantityInputs.clear()
                                            remarks = ""
                                        }) {
                                            Text("Clear")
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (enteredLines.isNotEmpty()) {
                                            onSaveDailyManualSales(salesDate, enteredLines, remarks) {
                                                quantityInputs.clear()
                                                remarks = ""
                                            }
                                        }
                                    },
                                    enabled = enteredLines.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("daily_manual_sales_save_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0B63CE),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (totalEnteredCylinders > 0) {
                                            "Save Daily Sales ($totalEnteredCylinders)"
                                        } else {
                                            "Save Daily Sales"
                                        },
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    // 5. Compact preview of entries already recorded for the selected date
                    if (selectedDateEntries.isNotEmpty()) {
                        item(key = "selected_date_recorded_preview") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Saved on $salesDate (${selectedDateEntries.sumOf { it.quantity }} cyl)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextButton(onClick = { activeTab = 1 }) {
                                            Text("View History")
                                        }
                                    }
                                    selectedDateEntries.forEach { tx ->
                                        val productName = productsById[tx.productId]?.name ?: "Product #${tx.productId}"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "$productName – ${tx.quantity}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (tx.notes.isNotBlank()) {
                                                    Text(
                                                        text = tx.notes,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Row {
                                                IconButton(
                                                    onClick = { editingTx = tx },
                                                    modifier = Modifier.testTag("daily_manual_preview_edit_${tx.id}")
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = "Edit entry", tint = Color(0xFF0B63CE))
                                                }
                                                IconButton(
                                                    onClick = { deletingTx = tx },
                                                    modifier = Modifier.testTag("daily_manual_preview_delete_${tx.id}")
                                                ) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // TAB 1: DATE-WISE SALES HISTORY (Admin-only Edit & Delete)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "history_filter_controls") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = !historySelectedDateOnly,
                                        onClick = { historySelectedDateOnly = false },
                                        label = { Text("All Dates (${dailyManualSalesHistory.size})") },
                                        modifier = Modifier.testTag("daily_manual_filter_all_dates")
                                    )
                                    FilterChip(
                                        selected = historySelectedDateOnly,
                                        onClick = { historySelectedDateOnly = true },
                                        label = { Text("Date: $salesDate") },
                                        modifier = Modifier.testTag("daily_manual_filter_selected_date")
                                    )
                                }
                                if (historySelectedDateOnly) {
                                    DateSelectorBar(
                                        selectedDate = salesDate,
                                        onDateSelected = { salesDate = it }
                                    )
                                }
                            }
                        }
                    }

                    if (groupedHistory.isEmpty()) {
                        item(key = "empty_history_placeholder") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_manual_history_empty"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "No Daily Manual Sales Recorded",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Switch to Daily Entry to record total daily sales quantities by gas product.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(onClick = { activeTab = 0 }) {
                                        Text("Go to Daily Entry")
                                    }
                                }
                            }
                        }
                    } else {
                        groupedHistory.forEach { (dateIso, entries) ->
                            val dayTotal = entries.sumOf { it.quantity }
                            item(key = "date_group_$dateIso") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CalendarMonth,
                                                    contentDescription = null,
                                                    tint = Color(0xFF0B63CE),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = dateIso,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFFDBEAFE)
                                            ) {
                                                Text(
                                                    text = "Total: $dayTotal cyl",
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF0A4DA2)
                                                )
                                            }
                                        }

                                        HorizontalDivider()

                                        entries.forEachIndexed { idx, tx ->
                                            val product = productsById[tx.productId]
                                            val productName = product?.name ?: "Product #${tx.productId}"
                                            val categoryName = product?.category?.displayName.orEmpty()
                                            val timeLabel = remember(tx.timestamp) {
                                                SimpleDateFormat("hh:mm a", Locale.US).format(Date(tx.timestamp))
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("daily_manual_history_row_${tx.id}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "$productName – ${tx.quantity}",
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = buildString {
                                                            if (categoryName.isNotBlank()) append("$categoryName • ")
                                                            append("$timeLabel • By ${tx.staffName}")
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (tx.notes.isNotBlank()) {
                                                        Text(
                                                            text = "Remarks: ${tx.notes}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = { editingTx = tx },
                                                        modifier = Modifier.testTag("daily_manual_sale_edit_${tx.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Edit,
                                                            contentDescription = "Edit $productName entry",
                                                            tint = Color(0xFF0B63CE)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { deletingTx = tx },
                                                        modifier = Modifier.testTag("daily_manual_sale_delete_${tx.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Delete,
                                                            contentDescription = "Delete $productName entry",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                            if (idx < entries.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
    }

    // Admin-only Edit Dialog
    val activeEdit = editingTx
    if (activeEdit != null) {
        EditDailyManualSaleDialog(
            transaction = activeEdit,
            products = activeProducts,
            onDismiss = { editingTx = null },
            onConfirm = { newDate, newProductId, newQty, newRemarks ->
                onUpdateDailyManualSale(activeEdit.id, newDate, newProductId, newQty, newRemarks) {
                    editingTx = null
                }
            }
        )
    }

    // Admin-only Delete Confirmation Dialog
    val activeDelete = deletingTx
    if (activeDelete != null) {
        val productName = productsById[activeDelete.productId]?.name ?: "Product #${activeDelete.productId}"
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            modifier = Modifier.testTag("daily_manual_delete_dialog"),
            title = { Text("Delete Daily Manual Sale?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${activeDelete.quantity} × $productName recorded on ${activeDelete.businessDate}? " +
                        "Store Full cylinder stock will be restored automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDailyManualSale(activeDelete.id) {
                            deletingTx = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("daily_manual_confirm_delete_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTx = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditDailyManualSaleDialog(
    transaction: StockTransactionEntity,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (newDate: String, newProductId: Long, newQuantity: Int, newRemarks: String) -> Unit
) {
    var editDate by remember(transaction.id) { mutableStateOf(transaction.businessDate) }
    var editProductId by remember(transaction.id) { mutableStateOf(transaction.productId) }
    var editQtyText by remember(transaction.id) { mutableStateOf(transaction.quantity.toString()) }
    var editRemarks by remember(transaction.id) { mutableStateOf(transaction.notes) }
    var productMenuExpanded by remember { mutableStateOf(false) }

    val selectedProduct = products.firstOrNull { it.id == editProductId }
    val parsedQty = editQtyText.toIntOrNull() ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("daily_manual_edit_dialog"),
        title = { Text("Edit Daily Manual Sale", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DateSelectorBar(
                    selectedDate = editDate,
                    onDateSelected = { editDate = it }
                )

                ExposedDropdownMenuBox(
                    expanded = productMenuExpanded,
                    onExpandedChange = { productMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.name ?: "Product #$editProductId",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Gas Product") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = productMenuExpanded,
                        onDismissRequest = { productMenuExpanded = false }
                    ) {
                        products.forEach { product ->
                            DropdownMenuItem(
                                text = { Text("${product.name} (${product.category.displayName})") },
                                onClick = {
                                    editProductId = product.id
                                    productMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = editQtyText,
                    onValueChange = { editQtyText = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("Total Quantity Sold") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_edit_qty_input")
                )

                OutlinedTextField(
                    value = editRemarks,
                    onValueChange = { editRemarks = it.take(300) },
                    label = { Text("Remarks (Optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_edit_remarks_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(editDate, editProductId, parsedQty, editRemarks) },
                enabled = parsedQty > 0,
                modifier = Modifier.testTag("daily_manual_confirm_edit_btn")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
