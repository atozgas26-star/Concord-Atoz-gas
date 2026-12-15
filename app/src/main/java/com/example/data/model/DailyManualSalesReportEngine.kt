package com.example.data.model

import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.ManualSaleStatus
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.repository.AdminDailyManualSalesCoordinator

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
}
