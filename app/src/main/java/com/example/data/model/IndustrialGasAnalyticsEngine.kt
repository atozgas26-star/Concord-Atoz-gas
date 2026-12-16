package com.example.data.model

import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.VehicleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class IndustrialSalesPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class IndustrialProductGroup(val label: String) {
    ALL("All Industrial"),
    REGULAR("Industrial Regular"),
    SMALL_48_CFT("48 CFT Small"),
    MCG_CUTTING("MCG Cutting")
}

data class VehicleProductStockItem(
    val vehicleId: Long,
    val vehicleName: String,
    val openingFull: Int,
    val openingEmpty: Int,
    val fullAvailable: Int,
    val emptyAvailable: Int,
    val soldDeliveredQty: Int,
    val returnedQty: Int
) {
    val openingTotal: Int get() = openingFull + openingEmpty
    val closingStock: Int get() = fullAvailable + emptyAvailable
}

data class IndustrialProductInventoryItem(
    val product: ProductEntity,
    val group: IndustrialProductGroup,
    // Store Location Metrics
    val storeOpeningFull: Int,
    val storeOpeningEmpty: Int,
    val storePurchasedFull: Int,
    val storePurchasedEmpty: Int,
    val storeFullAvailable: Int,
    val storeEmptyAvailable: Int,
    val storeSoldDeliveredQty: Int,
    val storeReturnedQty: Int,
    // Individual Vehicle Breakdown
    val vehicleBreakdown: List<VehicleProductStockItem>,
    // Total Company Metrics (deduplicated single source of truth)
    val companyOpeningFull: Int,
    val companyOpeningEmpty: Int,
    val companyPurchasedQty: Int,
    val companyFullAvailable: Int,
    val companyEmptyAvailable: Int,
    val companySoldDeliveredQty: Int,
    val companyReturnedQty: Int
) {
    val storeOpeningStock: Int get() = storeOpeningFull + storeOpeningEmpty
    val storePurchasedQty: Int get() = storePurchasedFull + storePurchasedEmpty
    val storeClosingStock: Int get() = storeFullAvailable + storeEmptyAvailable

    val companyOpeningStock: Int get() = companyOpeningFull + companyOpeningEmpty
    val companyClosingStock: Int get() = companyFullAvailable + companyEmptyAvailable
}

data class IndustrialProductSalesPerformance(
    val productId: Long,
    val productName: String,
    val category: ProductCategory,
    val quantitySold: Int,
    val sharePercent: Double
)

data class IndustrialSalesChartPoint(
    val key: String,
    val label: String,
    val quantitySold: Int
)

data class IndustrialSalesTrendsSnapshot(
    val period: IndustrialSalesPeriod,
    val todaySales: Int,
    val yesterdaySales: Int,
    val thisWeekSales: Int,
    val previousWeekSales: Int,
    val thisMonthSales: Int,
    val previousMonthSales: Int,
    val periodTotalSales: Int,
    val allTimeTotalQuantitySold: Int,
    val salesGrowthPercent: Double,
    val chartPoints: List<IndustrialSalesChartPoint>,
    val productPerformance: List<IndustrialProductSalesPerformance>,
    val bestSellingProduct: IndustrialProductSalesPerformance?,
    val lowestSellingProduct: IndustrialProductSalesPerformance?
)

data class IndustrialGasDashboardSnapshot(
    val anchorDateIso: String,
    val lastUpdatedTimestampMs: Long,
    val canViewCompanyInventory: Boolean,
    val canViewSalesTrends: Boolean,
    val isReadOnly: Boolean,
    val inventoryItems: List<IndustrialProductInventoryItem>,
    val salesTrends: IndustrialSalesTrendsSnapshot?
)

/**
 * Real-time deterministic analytics engine for:
 * - LIVE INDUSTRIAL GAS INVENTORY (Oxygen, Acetylene, Argon, Argon Mix, CO2 20 KG, CO2 30 KG,
 *   Nitrogen, Industrial Gas 48 CFT Small, MCG 22 KG, MCG 44 KG — never merged into one balance)
 * - INDUSTRIAL GAS SALES TRENDS (Daily, Weekly, Monthly, Yearly charts + growth % + best/lowest)
 *
 * Uses StockCalculator & Room database records as the single source of truth.
 * Deduplicates transactions by ID to prevent double counting and enforces strict RBAC.
 */
object IndustrialGasAnalyticsEngine {

    private fun parseIsoOrToday(iso: String): Calendar {
        val cal = Calendar.getInstance(Locale.US)
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(iso)
        }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
        }
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    private fun formatIso(cal: Calendar): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

    private fun formatDayLabel(cal: Calendar): String =
        SimpleDateFormat("dd MMM", Locale.US).format(cal.time)

    private fun formatMonthPrefix(cal: Calendar): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)

    private fun formatMonthLabel(cal: Calendar): String =
        SimpleDateFormat("MMM yy", Locale.US).format(cal.time)

    private fun minusDays(base: Calendar, days: Int): Calendar =
        (base.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -days) }

    private fun monthStartMinusMonths(base: Calendar, months: Int): Calendar =
        (base.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
            add(Calendar.MONTH, -months)
        }

    private val industrialCategories = setOf(
        ProductCategory.INDUSTRIAL_GAS,
        ProductCategory.SMALL_48_CFT,
        ProductCategory.MCG_CUTTING_GAS
    )

    private val salesTypes = setOf(
        TransactionType.VEHICLE_CUSTOMER_SALE,
        TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
        TransactionType.STORE_FULL_DISPATCH_DIRECT
    )

    private val customerReturnTypes = setOf(
        TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
        TransactionType.STORE_EMPTY_FROM_CUSTOMER,
        TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN,
        TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN
    )

    fun isIndustrialGasProduct(product: ProductEntity): Boolean =
        product.isActive && product.category in industrialCategories

    fun groupOf(category: ProductCategory): IndustrialProductGroup = when (category) {
        ProductCategory.INDUSTRIAL_GAS -> IndustrialProductGroup.REGULAR
        ProductCategory.SMALL_48_CFT -> IndustrialProductGroup.SMALL_48_CFT
        ProductCategory.MCG_CUTTING_GAS -> IndustrialProductGroup.MCG_CUTTING
        else -> IndustrialProductGroup.REGULAR
    }

    fun computeSnapshot(
        anchorDateIso: String,
        selectedPeriod: IndustrialSalesPeriod,
        products: List<ProductEntity>,
        vehicles: List<VehicleEntity>,
        openings: List<OpeningStockEntity>,
        transactions: List<StockTransactionEntity>,
        userRole: UserRole = UserRole.ADMIN,
        assignedVehicleId: Long? = null,
        staffPermissions: Set<StaffFeaturePermission> = emptySet()
    ): IndustrialGasDashboardSnapshot {
        // Deduplicate transactions by primary key (id > 0) to guarantee zero duplicate counting
        val uniqueTxs = buildList {
            val seenIds = HashSet<Long>(transactions.size)
            transactions.forEach { tx ->
                if (tx.id <= 0L || seenIds.add(tx.id)) {
                    add(tx)
                }
            }
        }

        val lastUpdatedMs = uniqueTxs.maxOfOrNull { it.timestamp } ?: 0L
        val industrialProducts = products
            .filter { isIndustrialGasProduct(it) }
            .sortedWith(
                compareBy<ProductEntity> {
                    when (it.category) {
                        ProductCategory.INDUSTRIAL_GAS -> 0
                        ProductCategory.SMALL_48_CFT -> 1
                        ProductCategory.MCG_CUTTING_GAS -> 2
                        else -> 3
                    }
                }.thenBy { it.sortOrder }.thenBy { it.name }
            )

        val isAdminOrOwner = userRole == UserRole.ADMIN || userRole == UserRole.OWNER_VIEW
        val isReadOnly = userRole != UserRole.ADMIN
        val staffAllowedInventory = userRole == UserRole.STAFF && (
            StaffFeaturePermission.MY_VEHICLE_STOCK in staffPermissions ||
                StaffFeaturePermission.INDUSTRIAL_DELIVERY in staffPermissions
            )

        if (!isAdminOrOwner && !staffAllowedInventory) {
            return IndustrialGasDashboardSnapshot(
                anchorDateIso = anchorDateIso,
                lastUpdatedTimestampMs = lastUpdatedMs,
                canViewCompanyInventory = false,
                canViewSalesTrends = false,
                isReadOnly = true,
                inventoryItems = emptyList(),
                salesTrends = null
            )
        }

        val activeVehicles = vehicles
            .filter { it.isActive }
            .filter { v -> if (isAdminOrOwner) true else v.id == assignedVehicleId }
            .sortedBy { it.id }

        val storeRowsByProductId = if (isAdminOrOwner) {
            StockCalculator.calculateStoreRowsForDate(
                date = anchorDateIso,
                products = industrialProducts,
                openings = openings,
                transactions = uniqueTxs
            ).associateBy { it.product.id }
        } else {
            emptyMap()
        }

        val vehicleRowsByVehicleId: Map<Long, Map<Long, VehicleStockRow>> = activeVehicles.associate { vehicle ->
            vehicle.id to StockCalculator.calculateVehicleRowsForDate(
                date = anchorDateIso,
                vehicle = vehicle,
                products = industrialProducts,
                openings = openings,
                transactions = uniqueTxs
            ).associateBy { it.product.id }
        }

        val dayTxByProductId = uniqueTxs
            .filter { it.businessDate == anchorDateIso }
            .groupBy { it.productId }

        val inventoryItems = industrialProducts.map { product ->
            val storeRow = storeRowsByProductId[product.id]
            val dayTxs = dayTxByProductId[product.id].orEmpty()

            val storeSoldDirect = if (isAdminOrOwner) {
                dayTxs.filter { it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT }.sumOf { it.quantity }
            } else 0

            val vehicleBreakdown = activeVehicles.map { vehicle ->
                val vRow = vehicleRowsByVehicleId[vehicle.id]?.get(product.id)
                val vDayTxs = dayTxs.filter { it.vehicleId == vehicle.id }
                val vSold = vDayTxs.filter {
                    it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                        it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE
                }.sumOf { it.quantity }
                val vReturned = vDayTxs.filter {
                    it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER ||
                        it.type == TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN ||
                        it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                }.sumOf { it.quantity }

                VehicleProductStockItem(
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    openingFull = vRow?.oldFull ?: 0,
                    openingEmpty = vRow?.oldEmpty ?: 0,
                    fullAvailable = vRow?.fullBalance ?: 0,
                    emptyAvailable = vRow?.emptyBalance ?: 0,
                    soldDeliveredQty = vSold,
                    returnedQty = vReturned
                )
            }

            val storeOpenFull = storeRow?.openingFull ?: 0
            val storeOpenEmpty = storeRow?.openingEmpty ?: 0
            val storePurFull = storeRow?.fullPurchases ?: 0
            val storePurEmpty = storeRow?.emptyPurchases ?: 0
            val storeFullBal = storeRow?.storeFullBalance ?: 0
            val storeEmptyBal = storeRow?.storeEmptyBalance ?: 0
            val storeReturned = (storeRow?.fullReturns ?: 0) + (storeRow?.emptyReturnsToStore ?: 0)

            val companySold = if (isAdminOrOwner) {
                dayTxs.filter { it.type in salesTypes }.sumOf { it.quantity }
            } else {
                vehicleBreakdown.sumOf { it.soldDeliveredQty }
            }
            val companyCustomerReturned = if (isAdminOrOwner) {
                dayTxs.filter { it.type in customerReturnTypes }.sumOf { it.quantity }
            } else {
                vehicleBreakdown.sumOf { it.returnedQty }
            }

            IndustrialProductInventoryItem(
                product = product,
                group = groupOf(product.category),
                storeOpeningFull = storeOpenFull,
                storeOpeningEmpty = storeOpenEmpty,
                storePurchasedFull = storePurFull,
                storePurchasedEmpty = storePurEmpty,
                storeFullAvailable = storeFullBal,
                storeEmptyAvailable = storeEmptyBal,
                storeSoldDeliveredQty = storeSoldDirect,
                storeReturnedQty = storeReturned,
                vehicleBreakdown = vehicleBreakdown,
                companyOpeningFull = storeOpenFull + vehicleBreakdown.sumOf { it.openingFull },
                companyOpeningEmpty = storeOpenEmpty + vehicleBreakdown.sumOf { it.openingEmpty },
                companyPurchasedQty = storePurFull + storePurEmpty,
                companyFullAvailable = storeFullBal + vehicleBreakdown.sumOf { it.fullAvailable },
                companyEmptyAvailable = storeEmptyBal + vehicleBreakdown.sumOf { it.emptyAvailable },
                companySoldDeliveredQty = companySold,
                companyReturnedQty = companyCustomerReturned
            )
        }

        // Strict RBAC: Only Admin and Owner can view company-wide Industrial Gas Sales Trends
        val salesTrends = if (isAdminOrOwner) {
            computeSalesTrends(
                anchorDateIso = anchorDateIso,
                selectedPeriod = selectedPeriod,
                industrialProducts = industrialProducts,
                uniqueTransactions = uniqueTxs
            )
        } else {
            null
        }

        return IndustrialGasDashboardSnapshot(
            anchorDateIso = anchorDateIso,
            lastUpdatedTimestampMs = lastUpdatedMs,
            canViewCompanyInventory = isAdminOrOwner,
            canViewSalesTrends = isAdminOrOwner,
            isReadOnly = isReadOnly,
            inventoryItems = inventoryItems,
            salesTrends = salesTrends
        )
    }

    private fun computeSalesTrends(
        anchorDateIso: String,
        selectedPeriod: IndustrialSalesPeriod,
        industrialProducts: List<ProductEntity>,
        uniqueTransactions: List<StockTransactionEntity>
    ): IndustrialSalesTrendsSnapshot {
        val anchorDate = parseIsoOrToday(anchorDateIso)
        val industrialProductIds = industrialProducts.map { it.id }.toSet()

        val industrialSalesTxs = uniqueTransactions.filter {
            it.type in salesTypes && it.productId in industrialProductIds
        }

        val todayIso = formatIso(anchorDate)
        val yesterdayIso = formatIso(minusDays(anchorDate, 1))
        val weekStartIso = formatIso(minusDays(anchorDate, 6))
        val prevWeekStartIso = formatIso(minusDays(anchorDate, 13))
        val prevWeekEndIso = formatIso(minusDays(anchorDate, 7))
        val thisMonthCal = monthStartMinusMonths(anchorDate, 0)
        val prevMonthCal = monthStartMinusMonths(anchorDate, 1)
        val thisMonthPrefix = formatMonthPrefix(thisMonthCal) // yyyy-MM
        val prevMonthPrefix = formatMonthPrefix(prevMonthCal)

        val todaySales = industrialSalesTxs.filter { it.businessDate == todayIso }.sumOf { it.quantity }
        val yesterdaySales = industrialSalesTxs.filter { it.businessDate == yesterdayIso }.sumOf { it.quantity }
        val thisWeekSales = industrialSalesTxs
            .filter { it.businessDate in weekStartIso..todayIso }
            .sumOf { it.quantity }
        val previousWeekSales = industrialSalesTxs
            .filter { it.businessDate in prevWeekStartIso..prevWeekEndIso }
            .sumOf { it.quantity }
        val thisMonthSales = industrialSalesTxs
            .filter { it.businessDate.startsWith(thisMonthPrefix) && it.businessDate <= todayIso }
            .sumOf { it.quantity }
        val previousMonthSales = industrialSalesTxs
            .filter { it.businessDate.startsWith(prevMonthPrefix) }
            .sumOf { it.quantity }
        val allTimeTotalQty = industrialSalesTxs.sumOf { it.quantity }

        val chartPoints: List<IndustrialSalesChartPoint>
        val periodTxs: List<StockTransactionEntity>
        val currentForGrowth: Int
        val previousForGrowth: Int

        when (selectedPeriod) {
            IndustrialSalesPeriod.DAILY -> {
                val dates = (6 downTo 0).map { minusDays(anchorDate, it) }
                val startIso = formatIso(dates.first())
                periodTxs = industrialSalesTxs.filter { it.businessDate in startIso..todayIso }
                chartPoints = dates.map { d ->
                    val iso = formatIso(d)
                    IndustrialSalesChartPoint(
                        key = iso,
                        label = formatDayLabel(d),
                        quantitySold = periodTxs.filter { it.businessDate == iso }.sumOf { it.quantity }
                    )
                }
                currentForGrowth = todaySales
                previousForGrowth = yesterdaySales
            }

            IndustrialSalesPeriod.WEEKLY -> {
                val buckets = (7 downTo 0).map { offset ->
                    val end = minusDays(anchorDate, offset * 7)
                    val start = minusDays(end, 6)
                    start to end
                }
                val rangeStart = formatIso(buckets.first().first)
                periodTxs = industrialSalesTxs.filter { it.businessDate in rangeStart..todayIso }
                chartPoints = buckets.mapIndexed { idx, (start, end) ->
                    val sIso = formatIso(start)
                    val eIso = formatIso(end)
                    IndustrialSalesChartPoint(
                        key = "${sIso}_${eIso}",
                        label = if (idx == buckets.lastIndex) "This Wk" else formatDayLabel(start),
                        quantitySold = periodTxs.filter { it.businessDate in sIso..eIso }.sumOf { it.quantity }
                    )
                }
                currentForGrowth = thisWeekSales
                previousForGrowth = previousWeekSales
            }

            IndustrialSalesPeriod.MONTHLY -> {
                val months = (5 downTo 0).map { monthStartMinusMonths(anchorDate, it) }
                val firstPrefix = formatMonthPrefix(months.first())
                periodTxs = industrialSalesTxs.filter {
                    it.businessDate >= "$firstPrefix-01" && it.businessDate <= todayIso
                }
                chartPoints = months.map { ym ->
                    val prefix = formatMonthPrefix(ym)
                    IndustrialSalesChartPoint(
                        key = prefix,
                        label = formatMonthLabel(ym),
                        quantitySold = periodTxs.filter { it.businessDate.startsWith(prefix) }.sumOf { it.quantity }
                    )
                }
                currentForGrowth = thisMonthSales
                previousForGrowth = previousMonthSales
            }

            IndustrialSalesPeriod.YEARLY -> {
                val anchorYear = anchorDate.get(Calendar.YEAR)
                val years = (3 downTo 0).map { anchorYear - it }
                val firstYearStart = "${years.first()}-01-01"
                periodTxs = industrialSalesTxs.filter {
                    it.businessDate >= firstYearStart && it.businessDate <= todayIso
                }
                chartPoints = years.map { yr ->
                    val prefix = "$yr-"
                    IndustrialSalesChartPoint(
                        key = yr.toString(),
                        label = yr.toString(),
                        quantitySold = periodTxs.filter { it.businessDate.startsWith(prefix) }.sumOf { it.quantity }
                    )
                }
                currentForGrowth = industrialSalesTxs
                    .filter { it.businessDate.startsWith("$anchorYear-") && it.businessDate <= todayIso }
                    .sumOf { it.quantity }
                previousForGrowth = industrialSalesTxs
                    .filter { it.businessDate.startsWith("${anchorYear - 1}-") }
                    .sumOf { it.quantity }
            }
        }

        val periodTotalSales = periodTxs.sumOf { it.quantity }
        val growthPercent = computeGrowthPercent(currentForGrowth, previousForGrowth)

        val soldByProductId = periodTxs
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.quantity } }

        val productPerformance = industrialProducts
            .map { product ->
                val qty = soldByProductId[product.id] ?: 0
                val share = if (periodTotalSales > 0) {
                    ((qty.toDouble() / periodTotalSales.toDouble()) * 1000.0).roundToInt() / 10.0
                } else {
                    0.0
                }
                IndustrialProductSalesPerformance(
                    productId = product.id,
                    productName = product.name,
                    category = product.category,
                    quantitySold = qty,
                    sharePercent = share
                )
            }
            .sortedWith(compareByDescending<IndustrialProductSalesPerformance> { it.quantitySold }.thenBy { it.productName })

        val bestSelling = productPerformance.firstOrNull { it.quantitySold > 0 }
        val lowestSelling = if (productPerformance.isNotEmpty() && periodTotalSales > 0) {
            productPerformance.minWithOrNull(
                compareBy<IndustrialProductSalesPerformance> { it.quantitySold }.thenBy { it.productName }
            )
        } else {
            null
        }

        return IndustrialSalesTrendsSnapshot(
            period = selectedPeriod,
            todaySales = todaySales,
            yesterdaySales = yesterdaySales,
            thisWeekSales = thisWeekSales,
            previousWeekSales = previousWeekSales,
            thisMonthSales = thisMonthSales,
            previousMonthSales = previousMonthSales,
            periodTotalSales = periodTotalSales,
            allTimeTotalQuantitySold = allTimeTotalQty,
            salesGrowthPercent = growthPercent,
            chartPoints = chartPoints,
            productPerformance = productPerformance,
            bestSellingProduct = bestSelling,
            lowestSellingProduct = lowestSelling
        )
    }

    fun computeGrowthPercent(current: Int, previous: Int): Double {
        if (previous == 0 && current == 0) return 0.0
        if (previous == 0 && current > 0) return 100.0
        val raw = ((current - previous).toDouble() / previous.toDouble()) * 100.0
        return (raw * 10.0).roundToInt() / 10.0
    }
}
