package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VehicleEntity
import com.example.data.model.IndustrialGasDashboardSnapshot
import com.example.data.model.IndustrialProductGroup
import com.example.data.model.IndustrialProductInventoryItem
import com.example.data.model.IndustrialSalesChartPoint
import com.example.data.model.IndustrialSalesPeriod
import com.example.data.model.IndustrialSalesTrendsSnapshot
import com.example.data.remote.WorkspaceConnectionState
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.BrightSilverSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SuccessDarkGreen
import com.example.ui.theme.TextSecondaryDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private enum class InventoryLocationFilter {
    TOTAL_COMPANY,
    MAIN_STORE,
    VEHICLE
}

private enum class IndustrialChartMode {
    BAR,
    LINE
}

/**
 * PART 2 – LIVE INDUSTRIAL GAS INVENTORY Dashboard Section.
 * Displays real-time, per-product stock metrics for Oxygen, Acetylene, Argon, Argon Mix,
 * CO2 20 KG, CO2 30 KG, Nitrogen, Industrial Gas 48 CFT Small, MCG 22 KG, and MCG 44 KG
 * across Main Store, Each Individual Vehicle, and Total Company Stock.
 */
@Composable
fun LiveIndustrialGasInventorySection(
    snapshot: IndustrialGasDashboardSnapshot,
    vehicles: List<VehicleEntity>,
    workspaceState: WorkspaceConnectionState = WorkspaceConnectionState.Checking,
    onOpenStore: () -> Unit = {},
    onOpenVehicleDetail: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var locationMode by remember { mutableStateOf(InventoryLocationFilter.TOTAL_COMPANY) }
    var selectedVehicleId by remember { mutableStateOf<Long?>(null) }
    var selectedGroup by remember { mutableStateOf(IndustrialProductGroup.ALL) }
    var expandedProductId by remember { mutableStateOf<Long?>(null) }
    var showAllProducts by remember { mutableStateOf(false) }

    val filteredItems = remember(snapshot.inventoryItems, selectedGroup) {
        if (selectedGroup == IndustrialProductGroup.ALL) snapshot.inventoryItems
        else snapshot.inventoryItems.filter { it.group == selectedGroup }
    }

    val displayedItems = remember(filteredItems, showAllProducts) {
        if (showAllProducts || filteredItems.size <= 6) filteredItems else filteredItems.take(6)
    }

    val activeVehicles = remember(vehicles) { vehicles.filter { it.isActive }.sortedBy { it.id } }

    LuxuryGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentGlow = RoyalElectricBlue,
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_industrial_gas_inventory_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Section Heading + Sync Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RoyalElectricBlue.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Live Industrial Gas Inventory",
                                tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "LIVE INDUSTRIAL GAS INVENTORY",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Real-time per-product stock • ${snapshot.anchorDateIso}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                        )
                    }
                }
                SyncStatusPill(
                    workspaceState = workspaceState,
                    lastUpdatedTimestampMs = snapshot.lastUpdatedTimestampMs,
                    isReadOnly = snapshot.isReadOnly
                )
            }

            // Location Filter Row: Total Company | Main Store | Individual Vehicles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (snapshot.canViewCompanyInventory) {
                    FilterChip(
                        selected = locationMode == InventoryLocationFilter.TOTAL_COMPANY,
                        onClick = {
                            locationMode = InventoryLocationFilter.TOTAL_COMPANY
                            selectedVehicleId = null
                        },
                        label = { Text("Total Company", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoyalElectricBlue,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("industrial_loc_company")
                    )
                    FilterChip(
                        selected = locationMode == InventoryLocationFilter.MAIN_STORE,
                        onClick = {
                            locationMode = InventoryLocationFilter.MAIN_STORE
                            selectedVehicleId = null
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Store, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text("Main Store", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandGreenPrimary,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier.testTag("industrial_loc_store")
                    )
                }
                activeVehicles.forEach { vehicle ->
                    val isSelected = locationMode == InventoryLocationFilter.VEHICLE && selectedVehicleId == vehicle.id
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            locationMode = InventoryLocationFilter.VEHICLE
                            selectedVehicleId = vehicle.id
                        },
                        leadingIcon = {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text(vehicle.name, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MetallicOrange,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier.testTag("industrial_loc_vehicle_${vehicle.id}")
                    )
                }
            }

            // Product Group Filter Row (never combines products — strictly filters which cards are shown)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IndustrialProductGroup.entries.forEach { grp ->
                    val count = if (grp == IndustrialProductGroup.ALL) snapshot.inventoryItems.size
                    else snapshot.inventoryItems.count { it.group == grp }
                    FilterChip(
                        selected = selectedGroup == grp,
                        onClick = { selectedGroup = grp },
                        label = { Text("${grp.label} ($count)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (isDark) ElectricBlueBright else ElectricBlueSoft,
                            selectedLabelColor = if (isDark) Color.White else RoyalElectricBlue
                        ),
                        modifier = Modifier.testTag("industrial_group_${grp.name}")
                    )
                }
            }

            if (filteredItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDark) ObsidianSurface else BrightSilverSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No active Industrial Gas products found in this category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                displayedItems.forEach { item ->
                    IndustrialProductInventoryCard(
                        item = item,
                        locationMode = if (!snapshot.canViewCompanyInventory) InventoryLocationFilter.VEHICLE else locationMode,
                        selectedVehicleId = selectedVehicleId ?: item.vehicleBreakdown.firstOrNull()?.vehicleId,
                        isExpanded = expandedProductId == item.product.id,
                        onToggleExpand = {
                            expandedProductId = if (expandedProductId == item.product.id) null else item.product.id
                        },
                        onOpenStore = onOpenStore,
                        onOpenVehicleDetail = onOpenVehicleDetail,
                        canViewStore = snapshot.canViewCompanyInventory
                    )
                }

                if (filteredItems.size > 6) {
                    Surface(
                        onClick = { showAllProducts = !showAllProducts },
                        shape = RoundedCornerShape(12.dp),
                        color = RoyalElectricBlue.copy(alpha = if (isDark) 0.22f else 0.10f),
                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("industrial_inventory_toggle_show_all")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showAllProducts) "Show Fewer Products" else "Show All ${filteredItems.size} Industrial Gas Products",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showAllProducts) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndustrialProductInventoryCard(
    item: IndustrialProductInventoryItem,
    locationMode: InventoryLocationFilter,
    selectedVehicleId: Long?,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenVehicleDetail: (Long) -> Unit,
    canViewStore: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val selectedVehicle = item.vehicleBreakdown.firstOrNull { it.vehicleId == selectedVehicleId }

    val openingStock: Int
    val purchasedQty: Int
    val fullAvailable: Int
    val emptyAvailable: Int
    val soldDelivered: Int
    val returnedQty: Int
    val closingStock: Int
    val locationLabel: String

    when (locationMode) {
        InventoryLocationFilter.MAIN_STORE -> {
            openingStock = item.storeOpeningStock
            purchasedQty = item.storePurchasedQty
            fullAvailable = item.storeFullAvailable
            emptyAvailable = item.storeEmptyAvailable
            soldDelivered = item.storeSoldDeliveredQty
            returnedQty = item.storeReturnedQty
            closingStock = item.storeClosingStock
            locationLabel = "Main Store"
        }
        InventoryLocationFilter.VEHICLE -> {
            openingStock = selectedVehicle?.openingTotal ?: 0
            purchasedQty = 0
            fullAvailable = selectedVehicle?.fullAvailable ?: 0
            emptyAvailable = selectedVehicle?.emptyAvailable ?: 0
            soldDelivered = selectedVehicle?.soldDeliveredQty ?: 0
            returnedQty = selectedVehicle?.returnedQty ?: 0
            closingStock = selectedVehicle?.closingStock ?: 0
            locationLabel = selectedVehicle?.vehicleName ?: "Vehicle"
        }
        InventoryLocationFilter.TOTAL_COMPANY -> {
            openingStock = item.companyOpeningStock
            purchasedQty = item.companyPurchasedQty
            fullAvailable = item.companyFullAvailable
            emptyAvailable = item.companyEmptyAvailable
            soldDelivered = item.companySoldDeliveredQty
            returnedQty = item.companyReturnedQty
            closingStock = item.companyClosingStock
            locationLabel = "Total Company"
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(
            width = if (isExpanded) 1.4.dp else 1.dp,
            color = if (isExpanded) RoyalElectricBlue else if (isDark) ElectricBlueGlow.copy(alpha = 0.25f) else ChromeBorderLight
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
            .testTag("industrial_product_card_${item.product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.product.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when (item.group) {
                                IndustrialProductGroup.MCG_CUTTING -> MetallicOrange.copy(alpha = 0.16f)
                                IndustrialProductGroup.SMALL_48_CFT -> BrandGreenPrimary.copy(alpha = 0.16f)
                                else -> RoyalElectricBlue.copy(alpha = 0.14f)
                            }
                        ) {
                            Text(
                                text = item.product.cylinderSizeKg.ifBlank { item.group.label },
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (item.group) {
                                    IndustrialProductGroup.MCG_CUTTING -> MetallicOrange
                                    IndustrialProductGroup.SMALL_48_CFT -> BrandGreenPrimary
                                    else -> if (isDark) ElectricBlueGlow else RoyalElectricBlue
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "$locationLabel • Closing: $closingStock cyl",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BrandGreenPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, BrandGreenPrimary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Full: $fullAvailable",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandGreenPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MetallicOrange.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, MetallicOrange.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Emp: $emptyAvailable",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold,
                            color = MetallicOrange,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse details" else "Expand location details",
                        tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 7 Core Required Metrics Row (compact, scannable, non-overlapping)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactStockMetricCell("Opening", openingStock, if (isDark) ArcticWhite else DeepNavyText, Modifier.weight(1f))
                CompactStockMetricCell("Purchased", purchasedQty, RoyalElectricBlue, Modifier.weight(1f))
                CompactStockMetricCell("Sold/Del", soldDelivered, MetallicOrange, Modifier.weight(1f))
                CompactStockMetricCell("Returned", returnedQty, BrandGreenPrimary, Modifier.weight(1f))
                CompactStockMetricCell("Closing", closingStock, if (isDark) ElectricBlueGlow else DeepNavyText, Modifier.weight(1f))
            }

            // Expanded Where-Are-My-Cylinders Breakdown (Main Store + Each Vehicle + Total Company)
            if (isExpanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text(
                    text = "Cylinder Location Breakdown (${item.product.name})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                )
                if (canViewStore) {
                    LocationStockRow(
                        label = "Main Store",
                        fullQty = item.storeFullAvailable,
                        emptyQty = item.storeEmptyAvailable,
                        accent = BrandGreenPrimary,
                        onClick = onOpenStore
                    )
                }
                item.vehicleBreakdown.forEach { v ->
                    LocationStockRow(
                        label = v.vehicleName,
                        fullQty = v.fullAvailable,
                        emptyQty = v.emptyAvailable,
                        accent = MetallicOrange,
                        onClick = { onOpenVehicleDetail(v.vehicleId) }
                    )
                }
                if (canViewStore) {
                    LocationStockRow(
                        label = "Total Company Stock",
                        fullQty = item.companyFullAvailable,
                        emptyQty = item.companyEmptyAvailable,
                        accent = RoyalElectricBlue,
                        onClick = null
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStockMetricCell(
    label: String,
    value: Int,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isDark) ObsidianElevated else BrightSilverSurface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LocationStockRow(
    label: String,
    fullQty: Int,
    emptyQty: Int,
    accent: Color,
    onClick: (() -> Unit)?
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.32f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )
            Text(
                text = "Full: $fullQty  •  Empty: $emptyQty  •  Total: ${fullQty + emptyQty}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = if (isDark) ArcticWhite else accent
            )
        }
    }
}

/**
 * PART 3 – INDUSTRIAL GAS SALES TRENDS Dashboard Section.
 * Displays Today/Yesterday/This Week/This Month/Total Sold/Growth %, Best & Lowest Selling Gas,
 * selectable Daily/Weekly/Monthly/Yearly Bar & Line Charts, and Product-wise Sales Comparison.
 * Restricted strictly to Admin & Owner (view-only) roles.
 */
@Composable
fun IndustrialGasSalesTrendsSection(
    snapshot: IndustrialGasDashboardSnapshot,
    selectedPeriod: IndustrialSalesPeriod,
    onPeriodSelected: (IndustrialSalesPeriod) -> Unit,
    workspaceState: WorkspaceConnectionState = WorkspaceConnectionState.Checking,
    modifier: Modifier = Modifier
) {
    val trends = snapshot.salesTrends ?: return
    val isDark = LocalIsDarkTheme.current
    var chartMode by remember { mutableStateOf(IndustrialChartMode.BAR) }
    var selectedPointIndex by remember(trends.chartPoints) {
        mutableIntStateOf((trends.chartPoints.lastIndex).coerceAtLeast(0))
    }

    LuxuryGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentGlow = MetallicOrange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("industrial_gas_sales_trends_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MetallicOrange.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.45f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "Industrial Gas Sales Trends",
                                tint = MetallicOrange,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "INDUSTRIAL GAS SALES TRENDS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Verified database sales • ${selectedPeriod.label} analytics",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                        )
                    }
                }
                SyncStatusPill(
                    workspaceState = workspaceState,
                    lastUpdatedTimestampMs = snapshot.lastUpdatedTimestampMs,
                    isReadOnly = snapshot.isReadOnly
                )
            }

            // 6 KPI Cards (2 rows x 3 columns)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SalesTrendKpiTile("Today's Sales", "${trends.todaySales}", RoyalElectricBlue, Modifier.weight(1f))
                SalesTrendKpiTile("Yesterday", "${trends.yesterdaySales}", ElectricBlueBright, Modifier.weight(1f))
                SalesTrendKpiTile("This Week", "${trends.thisWeekSales}", BrandGreenPrimary, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SalesTrendKpiTile("This Month", "${trends.thisMonthSales}", RoyalElectricBlue, Modifier.weight(1f))
                SalesTrendKpiTile("Total Qty Sold", "${trends.allTimeTotalQuantitySold}", MetallicOrange, Modifier.weight(1f))
                val growthPositive = trends.salesGrowthPercent >= 0.0
                val growthText = if (trends.salesGrowthPercent > 0.0) "+${trends.salesGrowthPercent}%" else "${trends.salesGrowthPercent}%"
                SalesTrendKpiTile(
                    label = "Sales Growth",
                    value = growthText,
                    accent = if (growthPositive) SuccessDarkGreen else ErrorDarkRed,
                    modifier = Modifier.weight(1f)
                )
            }

            // Best-Selling & Lowest-Selling Industrial Gas Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HighlightGasPill(
                    title = "Best-Selling Gas",
                    productName = trends.bestSellingProduct?.let { "${it.productName} (${it.quantitySold})" } ?: "No sales yet",
                    icon = Icons.Default.EmojiEvents,
                    accent = BrandGreenPrimary,
                    modifier = Modifier.weight(1f)
                )
                HighlightGasPill(
                    title = "Lowest-Selling Gas",
                    productName = trends.lowestSellingProduct?.let { "${it.productName} (${it.quantitySold})" } ?: "No sales yet",
                    icon = if (trends.lowestSellingProduct != null) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp,
                    accent = MetallicOrange,
                    modifier = Modifier.weight(1f)
                )
            }

            // Period Selector (Daily / Weekly / Monthly / Yearly) + Chart Type Toggle (Bar / Line)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IndustrialSalesPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { onPeriodSelected(period) },
                            label = { Text(period.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalElectricBlue,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("industrial_sales_period_${period.name}")
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        onClick = { chartMode = IndustrialChartMode.BAR },
                        shape = RoundedCornerShape(10.dp),
                        color = if (chartMode == IndustrialChartMode.BAR) RoyalElectricBlue else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("industrial_chart_type_bar")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "Bar Chart",
                                tint = if (chartMode == IndustrialChartMode.BAR) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { chartMode = IndustrialChartMode.LINE },
                        shape = RoundedCornerShape(10.dp),
                        color = if (chartMode == IndustrialChartMode.LINE) MetallicOrange else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("industrial_chart_type_line")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "Line Chart",
                                tint = if (chartMode == IndustrialChartMode.LINE) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Interactive Bar / Line Chart Surface
            IndustrialSalesChartCard(
                trends = trends,
                chartMode = chartMode,
                selectedPointIndex = selectedPointIndex,
                onSelectPoint = { selectedPointIndex = it }
            )

            // Product-Wise Sales Performance Comparison Bars
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Text(
                text = "Product-Wise Sales Performance (${selectedPeriod.label})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )

            if (trends.periodTotalSales == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) ObsidianSurface else BrightSilverSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("industrial_sales_empty_state")
                ) {
                    Text(
                        text = "No Industrial Gas sales recorded in this ${selectedPeriod.label.lowercase(Locale.US)} period yet. Charts update automatically as sales are saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                val maxQty = trends.productPerformance.maxOfOrNull { it.quantitySold }?.coerceAtLeast(1) ?: 1
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    trends.productPerformance.take(10).forEach { perf ->
                        val ratio = (perf.quantitySold.toFloat() / maxQty.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = perf.productName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "${perf.quantitySold} cyl (${perf.sharePercent}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isDark) ObsidianElevated else Color(0xFFE2E8F0))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio.coerceAtLeast(if (perf.quantitySold > 0) 0.04f else 0f))
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(RoyalElectricBlue, ElectricBlueBright, MetallicOrange)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndustrialSalesChartCard(
    trends: IndustrialSalesTrendsSnapshot,
    chartMode: IndustrialChartMode,
    selectedPointIndex: Int,
    onSelectPoint: (Int) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val points = trends.chartPoints
    val safeIndex = selectedPointIndex.coerceIn(0, (points.lastIndex).coerceAtLeast(0))
    val activePoint = points.getOrNull(safeIndex)
    val maxVal = max(1, points.maxOfOrNull { it.quantitySold } ?: 1)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(1.dp, if (isDark) ElectricBlueGlow.copy(alpha = 0.3f) else ChromeBorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("industrial_sales_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (chartMode == IndustrialChartMode.BAR) {
                        "${trends.period.label} Sales Bar Chart"
                    } else {
                        "${trends.period.label} Sales Growth Line Chart"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ArcticWhite else DeepNavyText
                )
                activePoint?.let { pt ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RoyalElectricBlue.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${pt.label}: ${pt.quantitySold} cyl",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val padTop = 12f
                    val padBottom = 14f
                    val chartH = (h - padTop - padBottom).coerceAtLeast(10f)
                    val gridColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFE2E8F0)

                    // Horizontal dashed reference lines
                    for (i in 0..3) {
                        val y = padTop + chartH * (i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    }

                    if (points.isEmpty()) return@Canvas
                    val stepX = w / points.size.toFloat()

                    if (chartMode == IndustrialChartMode.BAR) {
                        val barW = (stepX * 0.56f).coerceIn(14f, 44f)
                        points.forEachIndexed { idx, pt ->
                            val ratio = (pt.quantitySold.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                            val barH = (chartH * ratio).coerceAtLeast(if (pt.quantitySold > 0) 6f else 2f)
                            val left = idx * stepX + (stepX - barW) / 2f
                            val top = padTop + (chartH - barH)
                            val isActive = idx == safeIndex
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = if (isActive) {
                                        listOf(MetallicOrangeBright, MetallicOrange)
                                    } else {
                                        listOf(ElectricBlueBright, RoyalElectricBlue)
                                    },
                                    startY = top,
                                    endY = padTop + chartH
                                ),
                                topLeft = Offset(left, top),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        }
                    } else {
                        val coords = points.mapIndexed { idx, pt ->
                            val x = idx * stepX + stepX / 2f
                            val ratio = (pt.quantitySold.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                            val y = padTop + chartH * (1f - ratio)
                            Offset(x, y)
                        }
                        if (coords.size >= 2) {
                            val areaPath = Path().apply {
                                moveTo(coords.first().x, padTop + chartH)
                                coords.forEach { lineTo(it.x, it.y) }
                                lineTo(coords.last().x, padTop + chartH)
                                close()
                            }
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        ElectricBlueBright.copy(alpha = 0.30f),
                                        Color.Transparent
                                    ),
                                    startY = padTop,
                                    endY = padTop + chartH
                                )
                            )
                            val linePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                coords.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(
                                path = linePath,
                                brush = Brush.horizontalGradient(listOf(RoyalElectricBlue, ElectricBlueBright, MetallicOrange)),
                                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        coords.forEachIndexed { idx, pt ->
                            val isActive = idx == safeIndex
                            drawCircle(
                                color = if (isActive) MetallicOrange else RoyalElectricBlue,
                                radius = if (isActive) 8f else 5.5f,
                                center = pt
                            )
                            drawCircle(
                                color = Color.White,
                                radius = if (isActive) 3.5f else 2.5f,
                                center = pt
                            )
                        }
                    }
                }
            }

            // Interactive X-axis labels (tappable to inspect any bar/point)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                points.forEachIndexed { idx, pt ->
                    val selected = idx == safeIndex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelectPoint(idx) }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = pt.quantitySold.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) MetallicOrange else if (isDark) ArcticWhite else DeepNavyText,
                            maxLines = 1
                        )
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = if (selected) RoyalElectricBlue else if (isDark) TextSecondaryDark else DarkSlateSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesTrendKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HighlightGasPill(
    title: String,
    productName: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                )
                Text(
                    text = productName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) ArcticWhite else DeepNavyText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SyncStatusPill(
    workspaceState: WorkspaceConnectionState,
    lastUpdatedTimestampMs: Long,
    isReadOnly: Boolean
) {
    val isConnected = workspaceState is WorkspaceConnectionState.Connected
    val timeLabel = remember(lastUpdatedTimestampMs) {
        if (lastUpdatedTimestampMs > 0L) {
            SimpleDateFormat("HH:mm", Locale.US).format(Date(lastUpdatedTimestampMs))
        } else {
            "No entries"
        }
    }
    val tint = if (isConnected) BrandGreenPrimary else MetallicOrange
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(0.9.dp, tint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isReadOnly) Icons.Default.Lock else if (isConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = if (isConnected) "Live synced" else "Offline local database",
                tint = tint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isReadOnly) {
                    "View Only • $timeLabel"
                } else if (isConnected) {
                    "Live • $timeLabel"
                } else {
                    "Local • $timeLabel"
                },
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
    }
}
