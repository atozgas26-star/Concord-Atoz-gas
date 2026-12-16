package com.example.data.model

import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.ManualSaleStatus
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.repository.AdminDailyManualSalesCoordinator
import java.util.Calendar
import java.util.Locale

data class DailyManualStaffTotals(
    val staffId: Long,
    val staffName: String,
    val fullSalesTotal: Int,
    val emptyReturnTotal: Int,
    val hasReturnSubmission: Boolean,
    val fullEntriesCount: Int,
    val emptyEntriesCount: Int,
    val pendingEmptyTotal: Int = (fullSalesTotal - emptyReturnTotal).coerceAtLeast(0)
)

data class DailyManualCategoryTotals(
    val category: DailyManualGasCategory,
    val fullSalesTotal: Int,
    val emptyReturnTotal: Int,
    val pendingEmptyTotal: Int = (fullSalesTotal - emptyReturnTotal).coerceAtLeast(0)
)

data class DailyManualGasBrandTotals(
    val category: DailyManualGasCategory,
    val brand: String,
    val gasType: String,
    val displayLabel: String,
    val fullSalesTotal: Int,
    val emptyReturnTotal: Int
)

data class DailyManualBrandSummary(
    val brandName: String,
    val fullSalesTotal: Int,
    val emptyReturnTotal: Int
)

data class DailyManualDateTotals(
    val businessDate: String,
    val fullSalesTotal: Int,
    val emptyReturnTotal: Int,
    val staffCount: Int,
    val entriesCount: Int
)

/**
 * Product-wise and Staff-wise pending empty cylinder balance.
 * Automatically calculated as Pending Empty = (Full Delivered - Empty Returned).coerceAtLeast(0),
 * where Empty Returned includes both delivery-time returns and subsequent pending settlements.
 */
data class DailyManualPendingBalance(
    val staffId: Long,
    val staffName: String,
    val category: DailyManualGasCategory,
    val gasType: String,
    val productId: Long?,
    val productName: String,
    val totalFullDelivered: Int,
    val directEmptyReturned: Int,
    val settledEmptyReturned: Int,
    val totalEmptyReturned: Int,
    val pendingEmpty: Int,
    val lastUpdatedMs: Long
)

/**
 * Preserved settlement record whenever Admin records returned empties against a pending balance.
 */
data class DailyManualSettlementRecord(
    val entryId: Long,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val category: DailyManualGasCategory,
    val gasType: String,
    val productName: String,
    val settledQuantity: Int,
    val remarks: String,
    val recordedByAdminName: String,
    val timestampMs: Long
)

data class DailyManualUnifiedEntry(
    val entryId: Long?,
    val transactionId: Long?,
    val submissionGroupKey: String = "",
    val entryKind: DailyManualEntryKind,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val category: DailyManualGasCategory,
    val brand: String,
    val gasType: String,
    val productId: Long?,
    val productName: String,
    val quantity: Int,
    val remarks: String,
    val timestampMs: Long,
    val recordedByAdminName: String = "",
    val isLegacyTransactionOnly: Boolean
)

data class LegacyManualSalesArchiveSummary(
    val totalActiveSalesCount: Int = 0,
    val totalFullDelivered: Int = 0,
    val totalEmptyCollected: Int = 0,
    val totalSalesAed: Double = 0.0,
    val totalOutstandingAed: Double = 0.0,
    val recentSales: List<AdminManualSaleEntity> = emptyList()
)

data class DailyManualSalesReportSnapshot(
    val selectedDate: String,
    val dailyFullSalesTotal: Int = 0,
    val dailyEmptyReturnTotal: Int = 0,
    val dailyPendingEmptyTotal: Int = 0,
    val allDatesFullSalesTotal: Int = 0,
    val allDatesEmptyReturnTotal: Int = 0,
    val totalPendingEmpty: Int = 0,
    val pendingBalances: List<DailyManualPendingBalance> = emptyList(),
    val settlementHistory: List<DailyManualSettlementRecord> = emptyList(),
    val unifiedEntries: List<DailyManualUnifiedEntry> = emptyList(),
    val selectedDateEntries: List<DailyManualUnifiedEntry> = emptyList(),
    val staffTotalsForSelectedDate: List<DailyManualStaffTotals> = emptyList(),
    val staffTotalsAllDates: List<DailyManualStaffTotals> = emptyList(),
    val categoryTotalsForSelectedDate: List<DailyManualCategoryTotals> = emptyList(),
    val categoryTotalsAllDates: List<DailyManualCategoryTotals> = emptyList(),
    val gasAndBrandTotalsForSelectedDate: List<DailyManualGasBrandTotals> = emptyList(),
    val gasAndBrandTotalsAllDates: List<DailyManualGasBrandTotals> = emptyList(),
    val lpgBrandTotalsForSelectedDate: List<DailyManualBrandSummary> = emptyList(),
    val dateWiseTotals: List<DailyManualDateTotals> = emptyList(),
    val legacyArchive: LegacyManualSalesArchiveSummary = LegacyManualSalesArchiveSummary()
)

/**
 * Pure deterministic calculation engine for Daily Manual Sales Entry.
 *
 * Guarantees:
 * 1. Primary rows come from [daily_manual_staff_entries] (FULL_SALE, EMPTY_RETURN, PENDING_SETTLEMENT).
 * 2. Legacy pre-v34 `DMS_` [StockTransactionEntity] rows are included ONLY when unlinked (zero double counting).
 * 3. Staff-wise & product-wise Pending Empty balance is deterministically computed as:
 *    Pending Empty = (Full Delivered - (Empty Returned + Pending Settlements)).coerceAtLeast(0).
 */
object DailyManualSalesReportEngine {

    fun computePendingForStaffProduct(
        staffId: Long,
        category: DailyManualGasCategory,
        gasType: String,
        staffEntries: List<DailyManualStaffEntryEntity>,
        allTransactions: List<StockTransactionEntity>,
        products: List<ProductEntity>
    ): Int {
        val targetGas = DailyManualCatalog.normalizeGasType(category, gasType).lowercase()
        val snapshot = computeSnapshot(
            selectedDate = "",
            staffEntries = staffEntries,
            returnSubmissions = emptyList(),
            allTransactions = allTransactions,
            products = products
        )
        return snapshot.pendingBalances.firstOrNull {
            it.staffId == staffId &&
                it.category == category &&
                it.gasType.lowercase() == targetGas
        }?.pendingEmpty ?: 0
    }

    fun computeSnapshot(
        selectedDate: String,
        staffEntries: List<DailyManualStaffEntryEntity>,
        returnSubmissions: List<DailyManualReturnSubmissionEntity>,
        allTransactions: List<StockTransactionEntity>,
        products: List<ProductEntity>,
        legacyManualSales: List<AdminManualSaleEntity> = emptyList()
    ): DailyManualSalesReportSnapshot {
        val productsById = products.associateBy { it.id }
        val linkedTxIds = staffEntries.mapNotNull { it.linkedTransactionId }.toSet()

        val normalizedEntries = staffEntries.map { e ->
            val cat = e.parsedCategory
            val normGas = DailyManualCatalog.normalizeGasType(cat, e.gasType)
            DailyManualUnifiedEntry(
                entryId = e.id,
                transactionId = e.linkedTransactionId,
                submissionGroupKey = e.submissionGroupKey,
                entryKind = e.parsedEntryKind,
                businessDate = e.businessDate,
                staffId = e.staffId,
                staffName = e.staffName,
                category = cat,
                brand = e.brand,
                gasType = normGas,
                productId = e.productId,
                productName = DailyManualCatalog.normalizeProductDisplayName(e.productName),
                quantity = e.quantity,
                remarks = e.remarks,
                timestampMs = e.updatedAtMs,
                recordedByAdminName = e.updatedByAdminName,
                isLegacyTransactionOnly = false
            )
        }

        // Backward compatibility for pre-v34 Daily Manual Sales transactions (never double counted)
        val unlinkedLegacyTxEntries = allTransactions
            .filter { tx ->
                AdminDailyManualSalesCoordinator.isDailyManualSaleTransaction(tx) &&
                    tx.id !in linkedTxIds
            }
            .map { tx ->
                val prod = productsById[tx.productId]
                val (cat, inferredBrand, inferredGasType) = if (prod != null) {
                    DailyManualCatalog.inferCatalogSpec(prod, tx.purchaseCompanyName)
                } else {
                    Triple(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Product #${tx.productId}")
                }
                val entryKind = when {
                    tx.type == TransactionType.STORE_EMPTY_INWARD &&
                        tx.remoteId?.startsWith(AdminDailyManualSalesCoordinator.SETTLEMENT_REMOTE_ID_PREFIX) == true ->
                        DailyManualEntryKind.PENDING_SETTLEMENT
                    tx.type == TransactionType.STORE_EMPTY_INWARD ->
                        DailyManualEntryKind.EMPTY_RETURN
                    else ->
                        DailyManualEntryKind.FULL_SALE
                }
                val rawLegacyName = prod?.name ?: "Product #${tx.productId}"
                DailyManualUnifiedEntry(
                    entryId = null,
                    transactionId = tx.id,
                    submissionGroupKey = "LEGACY_TX_${tx.id}",
                    entryKind = entryKind,
                    businessDate = tx.businessDate,
                    staffId = tx.staffId,
                    staffName = tx.staffName,
                    category = cat,
                    brand = inferredBrand,
                    gasType = DailyManualCatalog.normalizeGasType(cat, inferredGasType),
                    productId = tx.productId,
                    productName = DailyManualCatalog.normalizeProductDisplayName(rawLegacyName),
                    quantity = tx.quantity,
                    remarks = tx.notes,
                    timestampMs = tx.timestamp,
                    recordedByAdminName = "",
                    isLegacyTransactionOnly = true
                )
            }

        val unified = (normalizedEntries + unlinkedLegacyTxEntries).sortedWith(
            compareByDescending<DailyManualUnifiedEntry> { it.businessDate }
                .thenByDescending { it.timestampMs }
                .thenByDescending { it.entryId ?: it.transactionId ?: 0L }
        )

        val dayEntries = unified.filter { it.businessDate == selectedDate }

        val dailyFullTotal = dayEntries
            .filter { it.entryKind == DailyManualEntryKind.FULL_SALE }
            .sumOf { it.quantity }
        val dailyEmptyTotal = dayEntries
            .filter { it.entryKind.isEmptyInward }
            .sumOf { it.quantity }
        val allFullTotal = unified
            .filter { it.entryKind == DailyManualEntryKind.FULL_SALE }
            .sumOf { it.quantity }
        val allEmptyTotal = unified
            .filter { it.entryKind.isEmptyInward }
            .sumOf { it.quantity }

        // Product-wise and Staff-wise pending empty balances across all history
        val pendingBalances = computePendingBalances(unified)
        val totalPendingEmpty = pendingBalances.sumOf { it.pendingEmpty }
        val dailyPendingEmptyTotal = computePendingBalances(dayEntries).sumOf { it.pendingEmpty }

        // Preserved settlement history (newest first)
        val settlementHistory = staffEntries
            .filter { it.parsedEntryKind == DailyManualEntryKind.PENDING_SETTLEMENT }
            .sortedWith(
                compareByDescending<DailyManualStaffEntryEntity> { it.businessDate }
                    .thenByDescending { it.updatedAtMs }
                    .thenByDescending { it.id }
            )
            .map { e ->
                val cat = e.parsedCategory
                val normGas = DailyManualCatalog.normalizeGasType(cat, e.gasType)
                DailyManualSettlementRecord(
                    entryId = e.id,
                    businessDate = e.businessDate,
                    staffId = e.staffId,
                    staffName = e.staffName,
                    category = cat,
                    gasType = normGas,
                    productName = DailyManualCatalog.displayNameFor(cat, "", normGas),
                    settledQuantity = e.quantity,
                    remarks = e.remarks,
                    recordedByAdminName = e.updatedByAdminName,
                    timestampMs = e.updatedAtMs
                )
            }

        val submittedStaffOnSelectedDate = returnSubmissions
            .filter { it.businessDate == selectedDate }
            .map { it.staffId }
            .toSet()

        val staffTotalsDay = aggregateStaffTotals(dayEntries, submittedStaffOnSelectedDate)
        val allSubmittedStaff = returnSubmissions.map { it.staffId }.toSet()
        val staffTotalsAll = aggregateStaffTotals(unified, allSubmittedStaff)

        val categoryTotalsDay = aggregateCategoryTotals(dayEntries)
        val categoryTotalsAll = aggregateCategoryTotals(unified)

        val gasBrandDay = aggregateGasBrandTotals(dayEntries)
        val gasBrandAll = aggregateGasBrandTotals(unified)

        val lpgBrandsDay = DailyManualCatalog.lpgBrands.map { brandName ->
            val rows = dayEntries.filter {
                it.category == DailyManualGasCategory.LPG &&
                    it.brand.equals(brandName, ignoreCase = true)
            }
            DailyManualBrandSummary(
                brandName = brandName,
                fullSalesTotal = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity },
                emptyReturnTotal = rows.filter { it.entryKind.isEmptyInward }.sumOf { it.quantity }
            )
        }

        val dateWise = unified
            .groupBy { it.businessDate }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                DailyManualDateTotals(
                    businessDate = date,
                    fullSalesTotal = list.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity },
                    emptyReturnTotal = list.filter { it.entryKind.isEmptyInward }.sumOf { it.quantity },
                    staffCount = list.map { it.staffId }.distinct().size,
                    entriesCount = list.size
                )
            }

        val activeLegacySales = legacyManualSales.filter { it.parsedStatus == ManualSaleStatus.ACTIVE }
        val legacySummary = LegacyManualSalesArchiveSummary(
            totalActiveSalesCount = activeLegacySales.size,
            totalFullDelivered = activeLegacySales.sumOf { it.totalFullDelivered },
            totalEmptyCollected = activeLegacySales.sumOf { it.totalEmptyCollected },
            totalSalesAed = roundMoney(activeLegacySales.sumOf { it.totalAmountAed }),
            totalOutstandingAed = roundMoney(activeLegacySales.sumOf { it.outstandingBalanceAed }),
            recentSales = activeLegacySales.sortedByDescending { it.saleTimestampMs }.take(20)
        )

        return DailyManualSalesReportSnapshot(
            selectedDate = selectedDate,
            dailyFullSalesTotal = dailyFullTotal,
            dailyEmptyReturnTotal = dailyEmptyTotal,
            dailyPendingEmptyTotal = dailyPendingEmptyTotal,
            allDatesFullSalesTotal = allFullTotal,
            allDatesEmptyReturnTotal = allEmptyTotal,
            totalPendingEmpty = totalPendingEmpty,
            pendingBalances = pendingBalances,
            settlementHistory = settlementHistory,
            unifiedEntries = unified,
            selectedDateEntries = dayEntries,
            staffTotalsForSelectedDate = staffTotalsDay,
            staffTotalsAllDates = staffTotalsAll,
            categoryTotalsForSelectedDate = categoryTotalsDay,
            categoryTotalsAllDates = categoryTotalsAll,
            gasAndBrandTotalsForSelectedDate = gasBrandDay,
            gasAndBrandTotalsAllDates = gasBrandAll,
            lpgBrandTotalsForSelectedDate = lpgBrandsDay,
            dateWiseTotals = dateWise,
            legacyArchive = legacySummary
        )
    }

    private fun computePendingBalances(entries: List<DailyManualUnifiedEntry>): List<DailyManualPendingBalance> {
        return entries
            .groupBy { entry ->
                Triple(
                    entry.staffId,
                    entry.category,
                    DailyManualCatalog.normalizeGasType(entry.category, entry.gasType).lowercase()
                )
            }
            .mapNotNull { (_, rows) ->
                val latest = rows.maxByOrNull { it.timestampMs } ?: rows.first()
                val full = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity }
                val directEmpty = rows.filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }.sumOf { it.quantity }
                val settledEmpty = rows.filter { it.entryKind == DailyManualEntryKind.PENDING_SETTLEMENT }.sumOf { it.quantity }
                val totalReturned = directEmpty + settledEmpty
                val pending = (full - totalReturned).coerceAtLeast(0)
                if (pending <= 0) {
                    null
                } else {
                    val normGas = DailyManualCatalog.normalizeGasType(latest.category, latest.gasType)
                    DailyManualPendingBalance(
                        staffId = latest.staffId,
                        staffName = latest.staffName,
                        category = latest.category,
                        gasType = normGas,
                        productId = rows.firstNotNullOfOrNull { it.productId },
                        productName = DailyManualCatalog.displayNameFor(latest.category, "", normGas),
                        totalFullDelivered = full,
                        directEmptyReturned = directEmpty,
                        settledEmptyReturned = settledEmpty,
                        totalEmptyReturned = totalReturned,
                        pendingEmpty = pending,
                        lastUpdatedMs = latest.timestampMs
                    )
                }
            }
            .sortedWith(
                compareByDescending<DailyManualPendingBalance> { it.pendingEmpty }
                    .thenBy { it.staffName.lowercase() }
                    .thenBy { it.category.ordinal }
                    .thenBy { it.gasType.lowercase() }
            )
    }

    private fun aggregateStaffTotals(
        entries: List<DailyManualUnifiedEntry>,
        submittedStaffIds: Set<Long>
    ): List<DailyManualStaffTotals> {
        val pendingByStaff = computePendingBalances(entries)
            .groupBy { it.staffId }
            .mapValues { (_, list) -> list.sumOf { it.pendingEmpty } }
        return entries
            .groupBy { it.staffId }
            .map { (staffId, rows) ->
                val fullRows = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }
                val emptyRows = rows.filter { it.entryKind.isEmptyInward }
                val fullSum = fullRows.sumOf { it.quantity }
                val emptySum = emptyRows.sumOf { it.quantity }
                DailyManualStaffTotals(
                    staffId = staffId,
                    staffName = rows.first().staffName,
                    fullSalesTotal = fullSum,
                    emptyReturnTotal = emptySum,
                    hasReturnSubmission = staffId in submittedStaffIds || emptyRows.isNotEmpty(),
                    fullEntriesCount = fullRows.size,
                    emptyEntriesCount = emptyRows.size,
                    pendingEmptyTotal = pendingByStaff[staffId] ?: 0
                )
            }
            .sortedWith(
                compareByDescending<DailyManualStaffTotals> { it.fullSalesTotal + it.emptyReturnTotal }
                    .thenBy { it.staffName.lowercase() }
            )
    }

    private fun aggregateCategoryTotals(entries: List<DailyManualUnifiedEntry>): List<DailyManualCategoryTotals> {
        return DailyManualGasCategory.entryCategories.map { cat ->
            val rows = entries.filter { it.category == cat }
            val fullSum = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity }
            val emptySum = rows.filter { it.entryKind.isEmptyInward }.sumOf { it.quantity }
            DailyManualCategoryTotals(
                category = cat,
                fullSalesTotal = fullSum,
                emptyReturnTotal = emptySum,
                pendingEmptyTotal = (fullSum - emptySum).coerceAtLeast(0)
            )
        }
    }

    private fun aggregateGasBrandTotals(entries: List<DailyManualUnifiedEntry>): List<DailyManualGasBrandTotals> {
        return entries
            .groupBy { Triple(it.category, it.brand.trim(), it.gasType.trim()) }
            .map { (key, rows) ->
                val (cat, brand, gasType) = key
                DailyManualGasBrandTotals(
                    category = cat,
                    brand = brand,
                    gasType = gasType,
                    displayLabel = DailyManualCatalog.displayNameFor(cat, brand, gasType),
                    fullSalesTotal = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity },
                    emptyReturnTotal = rows.filter { it.entryKind.isEmptyInward }.sumOf { it.quantity }
                )
            }
            .sortedWith(
                compareBy<DailyManualGasBrandTotals> { it.category.ordinal }
                    .thenBy { it.brand.lowercase() }
                    .thenBy { it.gasType.lowercase() }
            )
    }

    /**
     * Classifies a Store-to-Vehicle loading timestamp into Morning (< 12:00),
     * Afternoon (12:00 - 16:59), or Evening (>= 17:00) using local calendar hour.
     */
    fun classifyLoadingShift(timestampMs: Long): DailyLoadingShift {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> DailyLoadingShift.MORNING
            hour < 17 -> DailyLoadingShift.AFTERNOON
            else -> DailyLoadingShift.EVENING
        }
    }

    /**
     * Computes the exact daily Vehicle Stock & Night Closing ledger for a selected Staff + Vehicle + Date
     * across ALL dynamically configured active categories and products (never combining products or LPG brands).
     *
     * Formulas:
     * - Closing Full = Opening Full + Morning Loading + Afternoon Loading + Evening Loading - Customer Full Sales (+ other vehicle full deltas)
     * - Closing Empty = Opening Empty + Customer Empty Collection - Empty Returned to Main Store (+ other vehicle empty deltas)
     * - Next day's Opening Stock automatically carries forward from all dates strictly before businessDate.
     */
    fun computeVehicleClosingSnapshot(
        businessDate: String,
        staff: UserAccountEntity,
        vehicle: VehicleEntity,
        categories: List<ProductCategoryEntity>,
        products: List<ProductEntity>,
        openings: List<OpeningStockEntity>,
        allTransactions: List<StockTransactionEntity>,
        returnSubmissions: List<DailyManualReturnSubmissionEntity> = emptyList()
    ): VehicleDailyClosingSnapshot {
        val catById = categories.associateBy { it.id }
        val activeCategoryIds = categories.filter { it.isActive }.map { it.id }.toSet()

        val vehicleTxsUpToDate = allTransactions.filter {
            it.vehicleId == vehicle.id && it.businessDate <= businessDate
        }
        val activeOrUsedProducts = products
            .filter { prod ->
                val catActive = activeCategoryIds.isEmpty() || prod.categoryId in activeCategoryIds
                val hasActivityOrOpening = openings.any {
                    it.scope == "VEHICLE" && it.vehicleId == vehicle.id && it.productId == prod.id &&
                        (it.openingFull != 0 || it.openingEmpty != 0)
                } || vehicleTxsUpToDate.any { it.productId == prod.id }
                (prod.isActive && catActive) || hasActivityOrOpening
            }
            .sortedWith(
                compareBy<ProductEntity> { catById[it.categoryId]?.sortOrder ?: it.category.sortOrder }
                    .thenBy { it.sortOrder }
                    .thenBy { it.id }
            )

        val rows = activeOrUsedProducts.map { product ->
            val catEntity = catById[product.categoryId]
            val catName = catEntity?.name ?: product.category.displayName

            val baseOpening = openings.firstOrNull {
                it.scope == "VEHICLE" && it.vehicleId == vehicle.id && it.productId == product.id
            }
            val priorTxs = allTransactions.filter {
                it.vehicleId == vehicle.id && it.productId == product.id && it.businessDate < businessDate
            }
            val todayTxs = allTransactions.filter {
                it.vehicleId == vehicle.id && it.productId == product.id && it.businessDate == businessDate
            }

            val openingFull = (baseOpening?.openingFull ?: 0) +
                priorTxs.sumOf { StockCalculator.vehicleFullDelta(it) }
            val openingEmpty = (baseOpening?.openingEmpty ?: 0) +
                priorTxs.sumOf { StockCalculator.vehicleEmptyDelta(it) }

            var morningLoading = 0
            var afternoonLoading = 0
            var eveningLoading = 0
            var customerFullSales = 0
            var otherFullDelta = 0
            var customerEmptyCollected = 0
            var emptyReturnedToStore = 0
            var otherEmptyDelta = 0

            for (tx in todayTxs) {
                when (tx.type) {
                    TransactionType.VEHICLE_FULL_RECEIVED -> {
                        when (classifyLoadingShift(tx.timestamp)) {
                            DailyLoadingShift.MORNING -> morningLoading += tx.quantity
                            DailyLoadingShift.AFTERNOON -> afternoonLoading += tx.quantity
                            DailyLoadingShift.EVENING -> eveningLoading += tx.quantity
                        }
                    }
                    TransactionType.VEHICLE_CUSTOMER_SALE,
                    TransactionType.VEHICLE_NEW_CUSTOMER_SALE,
                    TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE -> {
                        customerFullSales += tx.quantity
                    }
                    TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER -> {
                        customerEmptyCollected += tx.quantity
                    }
                    TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE -> {
                        emptyReturnedToStore += tx.quantity
                    }
                    else -> {
                        otherFullDelta += StockCalculator.vehicleFullDelta(tx)
                        otherEmptyDelta += StockCalculator.vehicleEmptyDelta(tx)
                    }
                }
            }

            val totalDailyLoading = morningLoading + afternoonLoading + eveningLoading
            val closingFull = openingFull + totalDailyLoading - customerFullSales + otherFullDelta
            val closingEmpty = openingEmpty + customerEmptyCollected - emptyReturnedToStore + otherEmptyDelta

            val (storeFullAvail, storeEmptyAvail) = StockCalculator.currentStoreBalance(
                productId = product.id,
                openings = openings,
                transactions = allTransactions
            )

            // Distinct LPG brand split (Arab Gas vs Emirates Gas) for today's sales & empty returns
            val brandSplits = if (product.category == ProductCategory.COOKING_GAS) {
                todayTxs
                    .filter { it.purchaseCompanyName.isNotBlank() }
                    .groupBy { it.purchaseCompanyName.trim() }
                    .map { (brandName, brandTxs) ->
                        LpgBrandDailySplit(
                            brandName = brandName,
                            fullSold = brandTxs
                                .filter { it.type == TransactionType.VEHICLE_CUSTOMER_SALE || it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE }
                                .sumOf { it.quantity },
                            emptyCollected = brandTxs
                                .filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }
                                .sumOf { it.quantity },
                            emptyReturnedToStore = brandTxs
                                .filter { it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE }
                                .sumOf { it.quantity }
                        )
                    }
                    .sortedBy { it.brandName.lowercase(Locale.ROOT) }
            } else {
                emptyList()
            }

            VehicleProductClosingRow(
                productId = product.id,
                productName = product.name,
                categoryId = product.categoryId,
                categoryName = catName,
                legacyCategory = product.category,
                openingFull = openingFull,
                morningLoading = morningLoading,
                afternoonLoading = afternoonLoading,
                eveningLoading = eveningLoading,
                totalDailyLoading = totalDailyLoading,
                customerFullSales = customerFullSales,
                otherFullDelta = otherFullDelta,
                closingFull = closingFull,
                openingEmpty = openingEmpty,
                customerEmptyCollected = customerEmptyCollected,
                emptyReturnedToStore = emptyReturnedToStore,
                otherEmptyDelta = otherEmptyDelta,
                closingEmpty = closingEmpty,
                pendingEmptyBalance = closingEmpty.coerceAtLeast(0),
                storeFullAvailable = storeFullAvail,
                storeEmptyAvailable = storeEmptyAvail,
                lpgBrandSplits = brandSplits
            )
        }

        val closingLock = returnSubmissions.firstOrNull {
            it.businessDate == businessDate &&
                it.staffId == staff.id &&
                (it.submissionKey == AdminDailyManualSalesCoordinator.vehicleClosingKey(businessDate, staff.id, vehicle.id) ||
                    it.submissionKey.startsWith(AdminDailyManualSalesCoordinator.VEHICLE_CLOSING_KEY_PREFIX))
        }

        return VehicleDailyClosingSnapshot(
            businessDate = businessDate,
            staffId = staff.id,
            staffName = staff.displayName,
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            isDailyClosingConfirmed = closingLock != null,
            closingConfirmedAtMs = closingLock?.updatedAtMs,
            closingConfirmedBy = closingLock?.updatedByAdminName.orEmpty(),
            rows = rows
        )
    }

    /**
     * Computes live Staff-wise and Product-wise Pending Empty balances across ALL staff vehicles
     * (all 7 staff members tracked independently). Pending Empty = live Vehicle Empty balance
     * held by that Staff/Vehicle awaiting physical receipt at Main Store.
     */
    fun computeAllStaffVehiclePendingEmpty(
        staffUsers: List<UserAccountEntity>,
        vehicles: List<VehicleEntity>,
        categories: List<ProductCategoryEntity>,
        products: List<ProductEntity>,
        openings: List<OpeningStockEntity>,
        allTransactions: List<StockTransactionEntity>
    ): List<StaffVehiclePendingEmptyRow> {
        val staffById = staffUsers.associateBy { it.id }
        val catById = categories.associateBy { it.id }
        val activeVehicles = vehicles.filter { it.isActive }
        val result = mutableListOf<StaffVehiclePendingEmptyRow>()

        for (vehicle in activeVehicles) {
            val staff = staffById[vehicle.staffUserId] ?: continue
            for (product in products) {
                val (vFull, vEmpty) = StockCalculator.currentVehicleBalance(
                    vehicleId = vehicle.id,
                    productId = product.id,
                    openings = openings,
                    transactions = allTransactions
                )
                val vProductTxs = allTransactions.filter {
                    it.vehicleId == vehicle.id && it.productId == product.id
                }
                val totalCollected = vProductTxs
                    .filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }
                    .sumOf { it.quantity }
                val totalReturned = vProductTxs
                    .filter { it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE }
                    .sumOf { it.quantity }

                if (vEmpty > 0) {
                    val catName = catById[product.categoryId]?.name ?: product.category.displayName
                    result += StaffVehiclePendingEmptyRow(
                        staffId = staff.id,
                        staffName = staff.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        productId = product.id,
                        productName = product.name,
                        categoryId = product.categoryId,
                        categoryName = catName,
                        legacyCategory = product.category,
                        vehicleFullBalance = vFull,
                        vehicleEmptyBalance = vEmpty,
                        totalEmptyCollected = totalCollected,
                        totalEmptyReturnedToStore = totalReturned,
                        pendingEmptyBalance = vEmpty
                    )
                }
            }
        }

        return result.sortedWith(
            compareByDescending<StaffVehiclePendingEmptyRow> { it.pendingEmptyBalance }
                .thenBy { it.staffName.lowercase(Locale.ROOT) }
                .thenBy { it.categoryName.lowercase(Locale.ROOT) }
                .thenBy { it.productName.lowercase(Locale.ROOT) }
        )
    }
}

enum class DailyLoadingShift(val label: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening")
}

data class LpgBrandDailySplit(
    val brandName: String,
    val fullSold: Int,
    val emptyCollected: Int,
    val emptyReturnedToStore: Int
)

data class VehicleProductClosingRow(
    val productId: Long,
    val productName: String,
    val categoryId: Long,
    val categoryName: String,
    val legacyCategory: ProductCategory,
    val openingFull: Int,
    val morningLoading: Int,
    val afternoonLoading: Int,
    val eveningLoading: Int,
    val totalDailyLoading: Int,
    val customerFullSales: Int,
    val otherFullDelta: Int,
    val closingFull: Int,
    val openingEmpty: Int,
    val customerEmptyCollected: Int,
    val emptyReturnedToStore: Int,
    val otherEmptyDelta: Int,
    val closingEmpty: Int,
    val pendingEmptyBalance: Int,
    val storeFullAvailable: Int,
    val storeEmptyAvailable: Int,
    val lpgBrandSplits: List<LpgBrandDailySplit> = emptyList()
)

data class VehicleDailyClosingSnapshot(
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val isDailyClosingConfirmed: Boolean = false,
    val closingConfirmedAtMs: Long? = null,
    val closingConfirmedBy: String = "",
    val rows: List<VehicleProductClosingRow> = emptyList()
) {
    val totalOpeningFull: Int get() = rows.sumOf { it.openingFull }
    val totalMorningLoading: Int get() = rows.sumOf { it.morningLoading }
    val totalAfternoonLoading: Int get() = rows.sumOf { it.afternoonLoading }
    val totalEveningLoading: Int get() = rows.sumOf { it.eveningLoading }
    val totalDailyLoading: Int get() = rows.sumOf { it.totalDailyLoading }
    val totalCustomerFullSales: Int get() = rows.sumOf { it.customerFullSales }
    val totalClosingFull: Int get() = rows.sumOf { it.closingFull }
    val totalOpeningEmpty: Int get() = rows.sumOf { it.openingEmpty }
    val totalCustomerEmptyCollected: Int get() = rows.sumOf { it.customerEmptyCollected }
    val totalEmptyReturnedToStore: Int get() = rows.sumOf { it.emptyReturnedToStore }
    val totalClosingEmpty: Int get() = rows.sumOf { it.closingEmpty }
    val totalPendingEmpty: Int get() = rows.sumOf { it.pendingEmptyBalance }
}

data class StaffVehiclePendingEmptyRow(
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val productId: Long,
    val productName: String,
    val categoryId: Long,
    val categoryName: String,
    val legacyCategory: ProductCategory,
    val vehicleFullBalance: Int,
    val vehicleEmptyBalance: Int,
    val totalEmptyCollected: Int,
    val totalEmptyReturnedToStore: Int,
    val pendingEmptyBalance: Int
)
