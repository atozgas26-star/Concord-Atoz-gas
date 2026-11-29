package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.demo.GuestDemoDataProvider
import com.example.data.model.ProductUnitType
import com.example.data.model.ReportType
import com.example.ui.components.AnimatedCaGasBrandTitle
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.CompactHeaderActionIconButton
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.components.StockPill
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedSecondary
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.RoyalElectricBlue
import kotlinx.coroutines.launch

private enum class GuestDemoTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Default.Dashboard),
    STORE("Store", Icons.Default.Store),
    FLEET("Fleet", Icons.Default.LocalShipping),
    PRODUCTS("Products", Icons.Default.Category),
    REPORTS("Reports", Icons.Default.Assessment)
}

/**
 * Completely Isolated Guest Demo Showcase Root Screen (Issue 9).
 *
 * SECURITY ISOLATION:
 * - Accepts ZERO production data, ZERO ViewModel database flows, ZERO real accounts, ZERO Settings,
 *   ZERO Security Logs, and ZERO role-switching controls.
 * - Reads exclusively from [GuestDemoDataProvider].
 * - Every write/save/export action displays a clear read-only Demo Mode notification.
 */
@Composable
fun GuestDemoRootScreen(
    darkModeEnabled: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    var activeTab by remember { mutableStateOf(GuestDemoTab.DASHBOARD) }
    var demoDate by remember { mutableStateOf(GuestDemoDataProvider.DEMO_DATE) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedReport by remember { mutableStateOf(ReportType.DAILY_STORE) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun notifyReadOnlyDemo(actionLabel: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Guest Demo Mode: \"$actionLabel\" is preview-only. Production data is fully isolated.")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(modifier = Modifier.testTag("guest_demo_bottom_nav")) {
                GuestDemoTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1, fontSize = 11.sp) },
                        modifier = Modifier.testTag("guest_nav_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        FuturisticSpaceBackdrop(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("guest_demo_root")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                BrandHeaderBanner(
                    title = "Guest Demo Showcase",
                    subtitle = "Sample Data Only • Read-Only Isolated Preview",
                    headerGradient = RoleHeaderPalettes.OwnerGradient,
                    accentBarColor = MetallicOrangeBright,
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            CompactHeaderActionIconButton(
                                icon = if (darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle Dark Mode",
                                onClick = { onToggleDarkMode(!darkModeEnabled) },
                                testTag = "guest_theme_toggle"
                            )
                            CompactHeaderActionIconButton(
                                icon = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Exit Guest Demo",
                                onClick = onLogout,
                                accentColor = MetallicOrangeBright,
                                testTag = "guest_logout_button"
                            )
                        }
                    }
                )

                // Prominent Guest Demo Security Banner
                Surface(
                    color = MetallicOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_demo_isolation_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = MetallicOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "GUEST DEMO MODE • Sample Data Only • No access to real stock, sales, or accounts",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                when (activeTab) {
                    GuestDemoTab.DASHBOARD -> GuestDemoDashboardTab(
                        demoDate = demoDate,
                        onDemoAction = ::notifyReadOnlyDemo,
                        onOpenTab = { activeTab = it }
                    )
                    GuestDemoTab.STORE -> GuestDemoStoreTab(
                        demoDate = demoDate,
                        onDateSelected = { demoDate = it },
                        searchQuery = searchQuery,
                        onSearchChanged = { searchQuery = it },
                        onDemoAction = ::notifyReadOnlyDemo
                    )
                    GuestDemoTab.FLEET -> GuestDemoFleetAndExchangeTab(
                        onDemoAction = ::notifyReadOnlyDemo
                    )
                    GuestDemoTab.PRODUCTS -> GuestDemoProductMasterTab(
                        searchQuery = searchQuery,
                        onSearchChanged = { searchQuery = it },
                        onDemoAction = ::notifyReadOnlyDemo
                    )
                    GuestDemoTab.REPORTS -> GuestDemoReportsTab(
                        selectedReport = selectedReport,
                        onSelectReport = { selectedReport = it },
                        onDemoAction = ::notifyReadOnlyDemo
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestDemoDashboardTab(
    demoDate: String,
    onDemoAction: (String) -> Unit,
    onOpenTab: (GuestDemoTab) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val storeCylFull = GuestDemoDataProvider.demoStoreRows.filter { it.product.isCylinderType }.sumOf { it.storeFullBalance }
    val storeCylEmpty = GuestDemoDataProvider.demoStoreRows.filter { it.product.isCylinderType }.sumOf { it.storeEmptyBalance }
    val fleetFull = GuestDemoDataProvider.demoVehicleOverviews.sumOf { it.totalFullBalance }
    val fleetSales = GuestDemoDataProvider.demoVehicleOverviews.sumOf { it.totalCustomerSales }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LuxuryGlassCard(
                shape = RoundedCornerShape(20.dp),
                accentGlow = ElectricBlueBright,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedCaGasBrandTitle(
                        fontSize = 24.sp,
                        compact = false,
                        onDarkSurface = isDark,
                        showSubtitleTrail = true,
                        testTagName = "guest_animated_brand_title"
                    )
                    Text(
                        text = "Interactive App Preview • Sample Date: $demoDate",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "DEMO STORE FULL",
                    value = storeCylFull.toString(),
                    subtitle = "Sample Cylinders",
                    icon = Icons.Default.PropaneTank,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    onContainerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    accentColor = RoyalElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "DEMO STORE EMPTY",
                    value = storeCylEmpty.toString(),
                    subtitle = "Sample Shells",
                    icon = Icons.Default.Recycling,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    onContainerColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    accentColor = MetallicOrange,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "DEMO FLEET FULL",
                    value = fleetFull.toString(),
                    subtitle = "${GuestDemoDataProvider.demoVehicles.size} Demo Trucks",
                    icon = Icons.Default.LocalShipping,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    onContainerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    accentColor = ElectricBlueBright,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "DEMO SALES",
                    value = fleetSales.toString(),
                    subtitle = "Sample Deliveries",
                    icon = Icons.Default.Sell,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    onContainerColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    accentColor = BrandGreenPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            LuxurySectionHeader(
                eyebrow = "PREVIEW ONLY • MULTI-LINE LABELS",
                title = "Quick Cylinder Entries (Demo Preview)"
            )
        }

        item {
            val quickItems = listOf(
                Triple("Receive Full from Store", Icons.Default.LocalShipping, RoyalElectricBlue),
                Triple("Customer Sale + Empty Received", Icons.Default.Sell, BrandGreenPrimary),
                Triple("LPG & Industrial Gas Exchange Empty", Icons.Default.CompareArrows, MetallicOrange),
                Triple("Customer Change (Full / Empty)", Icons.Default.SwapHoriz, ElectricBlueBright)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickItems.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (label, icon, color) ->
                            Surface(
                                onClick = { onDemoAction(label) },
                                shape = RoundedCornerShape(16.dp),
                                color = color,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 72.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 3,
                                        softWrap = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            LuxurySectionHeader(
                eyebrow = "INTERACTIVE UI TOUR",
                title = "Explore Demo Modules"
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("Store Stock & Vertical Actions", Icons.Default.Store, GuestDemoTab.STORE),
                    Triple("Fleet Vehicles & Exchange Preview", Icons.Default.LocalShipping, GuestDemoTab.FLEET),
                    Triple("Product Master (Cylinder / PCS / M)", Icons.Default.Category, GuestDemoTab.PRODUCTS),
                    Triple("Reports Vertical List & Preview", Icons.Default.Assessment, GuestDemoTab.REPORTS)
                ).forEach { (title, icon, tab) ->
                    LuxuryGlassCard(
                        onClick = { onOpenTab(tab) },
                        shape = RoundedCornerShape(14.dp),
                        accentGlow = RoyalElectricBlue,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(icon, contentDescription = null, tint = RoyalElectricBlue, modifier = Modifier.size(20.dp))
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestDemoStoreTab(
    demoDate: String,
    onDateSelected: (String) -> Unit,
    searchQuery: String,
    onSearchChanged: (String) -> Unit,
    onDemoAction: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val filteredRows = remember(searchQuery) {
        GuestDemoDataProvider.demoStoreRows.filter {
            searchQuery.isBlank() ||
                it.product.name.contains(searchQuery, ignoreCase = true) ||
                it.product.effectiveUnitLabel.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Issue 6: Search Bar positioned visually ABOVE Date Selector
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChanged,
                label = { Text("Search demo products, PCS, or Meter pipes") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guest_store_search")
            )
        }

        item {
            DateSelectorBar(
                selectedDate = demoDate,
                onDateSelected = onDateSelected,
                midnightSurface = isDark
            )
        }

        item {
            LuxurySectionHeader(
                eyebrow = "READ-ONLY DEMO PREVIEW",
                title = "Store Actions (Vertical List)"
            )
        }

        val demoStoreActions = listOf(
            "Purchase Full (Supplier)" to Icons.Default.AddShoppingCart,
            "Purchase Empty (Supplier)" to Icons.Default.Recycling,
            "Dispatch to Vehicle" to Icons.Default.LocalShipping,
            "Customer Change" to Icons.Default.SwapHoriz,
            "Different Gas Return" to Icons.Default.CompareArrows
        )
        items(demoStoreActions) { (label, icon) ->
            LuxuryGlassCard(
                onClick = { onDemoAction(label) },
                shape = RoundedCornerShape(14.dp),
                accentGlow = RoyalElectricBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(icon, contentDescription = null, tint = RoyalElectricBlue, modifier = Modifier.size(20.dp))
                        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Default.Lock, contentDescription = "Demo Read-Only", tint = MetallicOrange, modifier = Modifier.size(16.dp))
                }
            }
        }

        item {
            LuxurySectionHeader(
                eyebrow = "CYLINDER • PIECE (PCS) • METER (M)",
                title = "Sample Store Stock"
            )
        }

        items(filteredRows, key = { it.product.id }) { row ->
            val p = row.product
            LuxuryGlassCard(
                shape = RoundedCornerShape(16.dp),
                accentGlow = if (p.isCylinderType) RoyalElectricBlue else MetallicOrange,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Unit Type: ${p.unitType.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (p.isCylinderType) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StockPill(label = "Full", value = row.storeFullBalance, isFull = true)
                                StockPill(label = "Empty", value = row.storeEmptyBalance, isFull = false)
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MetallicOrange.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${p.unitType.currentLabel}: ${p.formatQuantityWithUnit(row.storeFullBalance)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = MetallicOrange,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (p.isCylinderType) {
                            "Op Full: ${row.openingFull}  •  Pur: ${row.fullPurchases}  •  Disp: ${row.fullDispatch}  •  Damaged: ${row.damagedBalance}"
                        } else {
                            "${p.unitType.openingLabel}: ${p.formatQuantityWithUnit(row.openingFull)}  •  IN: ${p.formatQuantityWithUnit(row.fullPurchases)}  •  OUT: ${p.formatQuantityWithUnit(row.fullDispatch)}  •  ${p.unitType.damagedLabel}: ${p.formatQuantityWithUnit(row.damagedBalance)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestDemoFleetAndExchangeTab(
    onDemoAction: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LuxurySectionHeader(
                eyebrow = "SYNTHETIC FLEET DATA",
                title = "Sample Fleet Vehicles"
            )
        }
        items(GuestDemoDataProvider.demoVehicleOverviews, key = { it.vehicle.id }) { overview ->
            LuxuryGlassCard(
                onClick = { onDemoAction("Inspect ${overview.vehicle.name}") },
                shape = RoundedCornerShape(16.dp),
                accentGlow = RoyalElectricBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(overview.vehicle.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StockPill(label = "Full", value = overview.totalFullBalance, isFull = true)
                            StockPill(label = "Empty", value = overview.totalEmptyBalance, isFull = false)
                        }
                    }
                    Text(
                        text = "Old: ${overview.totalOldFull} • Recd: ${overview.totalFullReceived} • Sales: ${overview.totalCustomerSales} • Ret.Store: ${overview.totalEmptyReturnedToStore}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            LuxurySectionHeader(
                eyebrow = "EXCHANGE TRACKING PREVIEW",
                title = "Sample Cylinder Exchanges"
            )
        }

        items(GuestDemoDataProvider.demoExchanges, key = { it.id }) { ex ->
            LuxuryGlassCard(
                shape = RoundedCornerShape(14.dp),
                accentGlow = MetallicOrange,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(ex.customerLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(ex.timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Delivered: ${ex.deliveredSummary}", style = MaterialTheme.typography.bodySmall)
                    Text("Returned: ${ex.returnedSummary} (${ex.emptyCompany})", style = MaterialTheme.typography.bodySmall, color = RoyalElectricBlue)
                    Text(ex.vehicleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GuestDemoProductMasterTab(
    searchQuery: String,
    onSearchChanged: (String) -> Unit,
    onDemoAction: (String) -> Unit
) {
    val products = remember(searchQuery) {
        GuestDemoDataProvider.demoProducts.filter {
            searchQuery.isBlank() ||
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.unitType.displayName.contains(searchQuery, ignoreCase = true)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChanged,
                label = { Text("Search demo products") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LuxurySectionHeader(
                eyebrow = "CYLINDER • PCS • METER",
                title = "Demo Product Master (Read-Only)"
            )
        }
        items(products, key = { it.id }) { prod ->
            val unitColor = when (prod.unitType) {
                ProductUnitType.CYLINDER -> RoyalElectricBlue
                ProductUnitType.PIECE -> BrandGreenPrimary
                ProductUnitType.METER -> MetallicOrange
            }
            LuxuryGlassCard(
                onClick = { onDemoAction("Edit ${prod.name}") },
                shape = RoundedCornerShape(14.dp),
                accentGlow = unitColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${prod.category.displayName} • Size: ${prod.cylinderSizeKg}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = unitColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = prod.effectiveUnitLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = unitColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestDemoReportsTab(
    selectedReport: ReportType,
    onSelectReport: (ReportType) -> Unit,
    onDemoAction: (String) -> Unit
) {
    val demoTable = remember(selectedReport) {
        GuestDemoDataProvider.buildDemoReportTable(selectedReport.title)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LuxurySectionHeader(
                eyebrow = "VERTICAL REPORT LIST",
                title = "Reports (Demo Preview)"
            )
        }

        items(ReportType.entries.take(6)) { type ->
            val isSelected = selectedReport == type
            LuxuryGlassCard(
                onClick = { onSelectReport(type) },
                shape = RoundedCornerShape(14.dp),
                accentGlow = if (isSelected) MetallicOrange else RoyalElectricBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = null,
                            tint = if (isSelected) MetallicOrange else RoyalElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = type.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MetallicOrange else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = type.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isSelected) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MetallicOrange) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            LuxuryGlassCard(
                shape = RoundedCornerShape(16.dp),
                accentGlow = RoyalElectricBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(demoTable.reportTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(demoTable.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    demoTable.rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(row[0], style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.4f))
                            Text("Bal: ${row[5]}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = RoyalElectricBlue)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onDemoAction("PDF Export") },
                            shape = RoundedCornerShape(10.dp),
                            color = BrandRedSecondary.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "PDF Preview (Demo)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BrandRedSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Surface(
                            onClick = { onDemoAction("Excel Export") },
                            shape = RoundedCornerShape(10.dp),
                            color = BrandGreenPrimary.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Excel Preview (Demo)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BrandGreenPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
