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
    val emptyEntriesCount: Int
)

data class DailyManualCategoryTotals(
    val category: DailyManualGasCategory,
    val fullSalesTotal: Int,
    val emptyReturnTotal: Int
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

data class DailyManualUnifiedEntry(
    val entryId: Long?,
    val transactionId: Long?,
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
    val allDatesFullSalesTotal: Int = 0,
    val allDatesEmptyReturnTotal: Int = 0,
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
 * Pure deterministic calculation engine for the consolidated Daily Manual Sales Entry module.
 *
 * Zero double-counting guarantees:
 * 1. Primary entries come from [daily_manual_staff_entries] (strictly partitioned by [entryKind]).
 * 2. Legacy `DMS_` [StockTransactionEntity] rows created before schema v34 are included ONLY when
 *    their `id` is not already linked via `DailyManualStaffEntryEntity.linkedTransactionId`.
 * 3. Full Cylinder Sales and Empty Cylinder Returns are NEVER merged or added together.
 */
object DailyManualSalesReportEngine {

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
                val entryKind = if (tx.type == TransactionType.STORE_EMPTY_INWARD) {
                    DailyManualEntryKind.EMPTY_RETURN
                } else {
                    DailyManualEntryKind.FULL_SALE
                }
                val rawLegacyName = prod?.name ?: "Product #${tx.productId}"
                DailyManualUnifiedEntry(
                    entryId = null,
                    transactionId = tx.id,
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
            .filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }
            .sumOf { it.quantity }
        val allFullTotal = unified
            .filter { it.entryKind == DailyManualEntryKind.FULL_SALE }
            .sumOf { it.quantity }
        val allEmptyTotal = unified
            .filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }
            .sumOf { it.quantity }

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
                emptyReturnTotal = rows.filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }.sumOf { it.quantity }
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
                    emptyReturnTotal = list.filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }.sumOf { it.quantity },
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
            allDatesFullSalesTotal = allFullTotal,
            allDatesEmptyReturnTotal = allEmptyTotal,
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

    private fun aggregateStaffTotals(
        entries: List<DailyManualUnifiedEntry>,
        submittedStaffIds: Set<Long>
    ): List<DailyManualStaffTotals> {
        return entries
            .groupBy { it.staffId }
            .map { (staffId, rows) ->
                val fullRows = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }
                val emptyRows = rows.filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }
                DailyManualStaffTotals(
                    staffId = staffId,
                    staffName = rows.first().staffName,
                    fullSalesTotal = fullRows.sumOf { it.quantity },
                    emptyReturnTotal = emptyRows.sumOf { it.quantity },
                    hasReturnSubmission = staffId in submittedStaffIds || emptyRows.isNotEmpty(),
                    fullEntriesCount = fullRows.size,
                    emptyEntriesCount = emptyRows.size
                )
            }
            .sortedWith(
                compareByDescending<DailyManualStaffTotals> { it.fullSalesTotal + it.emptyReturnTotal }
                    .thenBy { it.staffName.lowercase() }
            )
    }

    private fun aggregateCategoryTotals(entries: List<DailyManualUnifiedEntry>): List<DailyManualCategoryTotals> {
        return DailyManualGasCategory.entries.map { cat ->
            val rows = entries.filter { it.category == cat }
            DailyManualCategoryTotals(
                category = cat,
                fullSalesTotal = rows.filter { it.entryKind == DailyManualEntryKind.FULL_SALE }.sumOf { it.quantity },
                emptyReturnTotal = rows.filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }.sumOf { it.quantity }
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
                    emptyReturnTotal = rows.filter { it.entryKind == DailyManualEntryKind.EMPTY_RETURN }.sumOf { it.quantity }
                )
            }
            .sortedWith(
                compareBy<DailyManualGasBrandTotals> { it.category.ordinal }
                    .thenBy { it.brand.lowercase() }
                    .thenBy { it.gasType.lowercase() }
            )
    }
}
