package com.example.data.model

import com.example.data.local.AdminManualSaleAuditLogEntity
import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.AdminManualSaleItemEntity
import com.example.data.local.AdminManualStockAdjustmentEntity
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualPaymentMethod
import com.example.data.local.ManualSaleStatus
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.VehicleEntity
import java.util.Locale
import kotlin.math.roundToLong

data class ManualSaleLineInput(
    val gasCategory: ManualGasCategory,
    val productId: Long,
    val fullDeliveredQty: Int,
    val emptyCollectedQty: Int,
    val unitSellingPriceAed: Double
) {
    val lineTotalAed: Double
        get() = roundMoney(fullDeliveredQty.coerceAtLeast(0) * unitSellingPriceAed.coerceAtLeast(0.0))
}

data class ManualSaleDraftInput(
    val saleKey: String,
    val businessDate: String, // ISO yyyy-MM-dd
    val saleTimestampMs: Long,
    val staffId: Long,
    val vehicleId: Long,
    val customerId: Long? = null,
    val customerName: String,
    val customerPhone: String = "",
    val lines: List<ManualSaleLineInput>,
    val amountReceivedAed: Double,
    val paymentMethod: ManualPaymentMethod,
    val notes: String = "",
    val allowNegativeStockOverride: Boolean = false,
    val overrideReason: String = ""
)

sealed class ManualSalesActionResult {
    data class Success(
        val message: String,
        val recordId: Long = 0L,
        val reference: String = "",
        val sale: AdminManualSaleEntity? = null,
        val items: List<AdminManualSaleItemEntity> = emptyList(),
        val adjustment: AdminManualStockAdjustmentEntity? = null,
        val auditLog: AdminManualSaleAuditLogEntity? = null
    ) : ManualSalesActionResult()

    data class PermissionDenied(val message: String) : ManualSalesActionResult()

    data class InsufficientStock(
        val title: String,
        val message: String,
        val productName: String,
        val availableQty: Int,
        val requestedQty: Int
    ) : ManualSalesActionResult()

    data class DuplicateBlocked(
        val message: String,
        val existingRecordId: Long? = null
    ) : ManualSalesActionResult()

    data class ValidationError(val message: String) : ManualSalesActionResult()
}

data class ManualSalesDailySummary(
    val selectedDate: String,
    val activeSalesCount: Int = 0,
    val cancelledCount: Int = 0,
    val correctedCount: Int = 0,
    val totalSalesAed: Double = 0.0,
    val cashReceivedAed: Double = 0.0,
    val nonCashReceivedAed: Double = 0.0,
    val totalReceivedAed: Double = 0.0,
    val creditPendingAed: Double = 0.0,
    val totalFullDelivered: Int = 0,
    val totalEmptyCollected: Int = 0
)

data class ManualStaffSalesSummary(
    val staffId: Long,
    val staffName: String,
    val salesCount: Int,
    val totalFullDelivered: Int,
    val totalEmptyCollected: Int,
    val totalSalesAed: Double,
    val cashReceivedAed: Double,
    val totalReceivedAed: Double,
    val pendingBalanceAed: Double
)

data class ManualVehicleSalesSummary(
    val vehicleId: Long,
    val vehicleName: String,
    val salesCount: Int,
    val totalFullDelivered: Int,
    val totalEmptyCollected: Int,
    val totalSalesAed: Double,
    val totalReceivedAed: Double,
    val pendingBalanceAed: Double
)

data class ManualProductSalesSummary(
    val gasCategory: ManualGasCategory,
    val brandName: String,
    val productId: Long,
    val productName: String,
    val totalFullDelivered: Int,
    val totalEmptyCollected: Int,
    val totalSalesAed: Double
)

data class ManualGasCategorySummary(
    val gasCategory: ManualGasCategory,
    val brandName: String,
    val salesCount: Int,
    val totalFullDelivered: Int,
    val totalEmptyCollected: Int,
    val totalSalesAed: Double,
    val manualFullAdjustmentsNet: Int,
    val manualEmptyAdjustmentsNet: Int,
    val currentStoreFullBalance: Int,
    val currentStoreEmptyBalance: Int,
    val currentVehiclesFullBalance: Int,
    val currentVehiclesEmptyBalance: Int
)

data class ManualCustomerSalesSummary(
    val customerKey: String,
    val customerId: Long?,
    val customerName: String,
    val customerPhone: String,
    val activeSalesCount: Int,
    val totalFullDelivered: Int,
    val totalEmptyCollected: Int,
    val totalSalesAed: Double,
    val totalReceivedAed: Double,
    val totalOutstandingAed: Double,
    val lastSaleTimestampMs: Long,
    val sales: List<AdminManualSaleEntity>
)

data class ManualSalesReportSnapshot(
    val selectedDate: String,
    val dailySummary: ManualSalesDailySummary = ManualSalesDailySummary(selectedDate),
    val allTimeActiveSalesCount: Int = 0,
    val allTimeSalesAed: Double = 0.0,
    val allTimeReceivedAed: Double = 0.0,
    val allTimeOutstandingAed: Double = 0.0,
    val staffWiseToday: List<ManualStaffSalesSummary> = emptyList(),
    val staffWiseAllTime: List<ManualStaffSalesSummary> = emptyList(),
    val vehicleWiseToday: List<ManualVehicleSalesSummary> = emptyList(),
    val vehicleWiseAllTime: List<ManualVehicleSalesSummary> = emptyList(),
    val productWiseToday: List<ManualProductSalesSummary> = emptyList(),
    val productWiseAllTime: List<ManualProductSalesSummary> = emptyList(),
    val categorySummariesToday: List<ManualGasCategorySummary> = emptyList(),
    val categorySummariesAllTime: List<ManualGasCategorySummary> = emptyList(),
    val customerHistories: List<ManualCustomerSalesSummary> = emptyList(),
    val pendingPaymentSales: List<AdminManualSaleEntity> = emptyList()
)

fun roundMoney(value: Double): Double = (value * 100.0).roundToLong() / 100.0

object AdminManualSalesReportEngine {

    fun computeSnapshot(
        selectedDate: String,
        sales: List<AdminManualSaleEntity>,
        items: List<AdminManualSaleItemEntity>,
        adjustments: List<AdminManualStockAdjustmentEntity>,
        products: List<ProductEntity>,
        vehicles: List<VehicleEntity>,
        openings: List<OpeningStockEntity>,
        transactions: List<StockTransactionEntity>
    ): ManualSalesReportSnapshot {
        val allActiveSales = sales.filter { it.parsedStatus == ManualSaleStatus.ACTIVE }
        val daySalesAll = sales.filter { it.businessDate == selectedDate }
        val dayActiveSales = daySalesAll.filter { it.parsedStatus == ManualSaleStatus.ACTIVE }
        val activeSaleIds = allActiveSales.map { it.id }.toSet()
        val dayActiveSaleIds = dayActiveSales.map { it.id }.toSet()

        val activeItemsAll = items.filter { it.isActive && it.saleId in activeSaleIds }
        val activeItemsDay = activeItemsAll.filter { it.saleId in dayActiveSaleIds }
        val dayAdjustments = adjustments.filter { it.businessDate == selectedDate }

        val dailySummary = ManualSalesDailySummary(
            selectedDate = selectedDate,
            activeSalesCount = dayActiveSales.size,
            cancelledCount = daySalesAll.count { it.parsedStatus == ManualSaleStatus.CANCELLED },
            correctedCount = daySalesAll.count { it.parsedStatus == ManualSaleStatus.CORRECTED },
            totalSalesAed = roundMoney(dayActiveSales.sumOf { it.totalAmountAed }),
            cashReceivedAed = roundMoney(
                dayActiveSales
                    .filter { it.parsedPaymentMethod == ManualPaymentMethod.CASH }
                    .sumOf { it.amountReceivedAed }
            ),
            nonCashReceivedAed = roundMoney(
                dayActiveSales
                    .filter { it.parsedPaymentMethod != ManualPaymentMethod.CASH }
                    .sumOf { it.amountReceivedAed }
            ),
            totalReceivedAed = roundMoney(dayActiveSales.sumOf { it.amountReceivedAed }),
            creditPendingAed = roundMoney(dayActiveSales.sumOf { it.outstandingBalanceAed }),
            totalFullDelivered = dayActiveSales.sumOf { it.totalFullDelivered },
            totalEmptyCollected = dayActiveSales.sumOf { it.totalEmptyCollected }
        )

        val staffWiseToday = aggregateStaff(dayActiveSales)
        val staffWiseAllTime = aggregateStaff(allActiveSales)
        val vehicleWiseToday = aggregateVehicles(dayActiveSales)
        val vehicleWiseAllTime = aggregateVehicles(allActiveSales)
        val productWiseToday = aggregateProducts(activeItemsDay)
        val productWiseAllTime = aggregateProducts(activeItemsAll)

        // Current live stock per gas category (keeping LPG Arab Gas & Emirates Gas brand movements separate)
        val storeBalancesByProduct = products.associate { p ->
            p.id to StockCalculator.currentStoreBalance(p.id, openings, transactions)
        }
        val vehicleBalancesByProduct = products.associate { p ->
            var vFull = 0
            var vEmpty = 0
            for (v in vehicles) {
                val (f, e) = StockCalculator.currentVehicleBalance(v.id, p.id, openings, transactions)
                vFull += f
                vEmpty += e
            }
            p.id to (vFull to vEmpty)
        }

        val categorySummariesToday = aggregateCategories(
            sales = dayActiveSales,
            items = activeItemsDay,
            adjustments = dayAdjustments,
            products = products,
            storeBalancesByProduct = storeBalancesByProduct,
            vehicleBalancesByProduct = vehicleBalancesByProduct
        )
        val categorySummariesAllTime = aggregateCategories(
            sales = allActiveSales,
            items = activeItemsAll,
            adjustments = adjustments,
            products = products,
            storeBalancesByProduct = storeBalancesByProduct,
            vehicleBalancesByProduct = vehicleBalancesByProduct
        )

        val customerHistories = allActiveSales
            .groupBy { sale ->
                sale.customerId?.let { "id:$it" }
                    ?: "name:${sale.customerName.trim().lowercase(Locale.ROOT)}"
            }
            .map { (key, list) ->
                val sorted = list.sortedByDescending { it.saleTimestampMs }
                val latest = sorted.first()
                ManualCustomerSalesSummary(
                    customerKey = key,
                    customerId = latest.customerId,
                    customerName = latest.customerName,
                    customerPhone = sorted.firstOrNull { it.customerPhone.isNotBlank() }?.customerPhone.orEmpty(),
                    activeSalesCount = sorted.size,
                    totalFullDelivered = sorted.sumOf { it.totalFullDelivered },
                    totalEmptyCollected = sorted.sumOf { it.totalEmptyCollected },
                    totalSalesAed = roundMoney(sorted.sumOf { it.totalAmountAed }),
                    totalReceivedAed = roundMoney(sorted.sumOf { it.amountReceivedAed }),
                    totalOutstandingAed = roundMoney(sorted.sumOf { it.outstandingBalanceAed }),
                    lastSaleTimestampMs = latest.saleTimestampMs,
                    sales = sorted
                )
            }
            .sortedWith(
                compareByDescending<ManualCustomerSalesSummary> { it.totalOutstandingAed }
                    .thenByDescending { it.lastSaleTimestampMs }
            )

        val pendingPayments = allActiveSales
            .filter { it.outstandingBalanceAed > 0.009 }
            .sortedWith(
                compareByDescending<AdminManualSaleEntity> { it.outstandingBalanceAed }
                    .thenByDescending { it.saleTimestampMs }
            )

        return ManualSalesReportSnapshot(
            selectedDate = selectedDate,
            dailySummary = dailySummary,
            allTimeActiveSalesCount = allActiveSales.size,
            allTimeSalesAed = roundMoney(allActiveSales.sumOf { it.totalAmountAed }),
            allTimeReceivedAed = roundMoney(allActiveSales.sumOf { it.amountReceivedAed }),
            allTimeOutstandingAed = roundMoney(allActiveSales.sumOf { it.outstandingBalanceAed }),
            staffWiseToday = staffWiseToday,
            staffWiseAllTime = staffWiseAllTime,
            vehicleWiseToday = vehicleWiseToday,
            vehicleWiseAllTime = vehicleWiseAllTime,
            productWiseToday = productWiseToday,
            productWiseAllTime = productWiseAllTime,
            categorySummariesToday = categorySummariesToday,
            categorySummariesAllTime = categorySummariesAllTime,
            customerHistories = customerHistories,
            pendingPaymentSales = pendingPayments
        )
    }

    private fun aggregateStaff(sales: List<AdminManualSaleEntity>): List<ManualStaffSalesSummary> =
        sales.groupBy { it.staffId }.map { (staffId, list) ->
            ManualStaffSalesSummary(
                staffId = staffId,
                staffName = list.first().staffName,
                salesCount = list.size,
                totalFullDelivered = list.sumOf { it.totalFullDelivered },
                totalEmptyCollected = list.sumOf { it.totalEmptyCollected },
                totalSalesAed = roundMoney(list.sumOf { it.totalAmountAed }),
                cashReceivedAed = roundMoney(
                    list.filter { it.parsedPaymentMethod == ManualPaymentMethod.CASH }
                        .sumOf { it.amountReceivedAed }
                ),
                totalReceivedAed = roundMoney(list.sumOf { it.amountReceivedAed }),
                pendingBalanceAed = roundMoney(list.sumOf { it.outstandingBalanceAed })
            )
        }.sortedByDescending { it.totalSalesAed }

    private fun aggregateVehicles(sales: List<AdminManualSaleEntity>): List<ManualVehicleSalesSummary> =
        sales.groupBy { it.vehicleId }.map { (vehicleId, list) ->
            ManualVehicleSalesSummary(
                vehicleId = vehicleId,
                vehicleName = list.first().vehicleName,
                salesCount = list.size,
                totalFullDelivered = list.sumOf { it.totalFullDelivered },
                totalEmptyCollected = list.sumOf { it.totalEmptyCollected },
                totalSalesAed = roundMoney(list.sumOf { it.totalAmountAed }),
                totalReceivedAed = roundMoney(list.sumOf { it.amountReceivedAed }),
                pendingBalanceAed = roundMoney(list.sumOf { it.outstandingBalanceAed })
            )
        }.sortedByDescending { it.totalSalesAed }

    private fun aggregateProducts(items: List<AdminManualSaleItemEntity>): List<ManualProductSalesSummary> =
        items.groupBy { Triple(it.parsedGasCategory, it.productId, it.productName) }
            .map { (key, list) ->
                ManualProductSalesSummary(
                    gasCategory = key.first,
                    brandName = key.first.brandName,
                    productId = key.second,
                    productName = key.third,
                    totalFullDelivered = list.sumOf { it.fullDeliveredQty },
                    totalEmptyCollected = list.sumOf { it.emptyCollectedQty },
                    totalSalesAed = roundMoney(list.sumOf { it.lineTotalAed })
                )
            }
            .sortedWith(
                compareBy<ManualProductSalesSummary> { it.gasCategory.ordinal }
                    .thenByDescending { it.totalSalesAed }
            )

    private fun aggregateCategories(
        sales: List<AdminManualSaleEntity>,
        items: List<AdminManualSaleItemEntity>,
        adjustments: List<AdminManualStockAdjustmentEntity>,
        products: List<ProductEntity>,
        storeBalancesByProduct: Map<Long, Pair<Int, Int>>,
        vehicleBalancesByProduct: Map<Long, Pair<Int, Int>>
    ): List<ManualGasCategorySummary> {
        return ManualGasCategory.entries.map { category ->
            val catItems = items.filter { it.parsedGasCategory == category }
            val catSaleIds = catItems.map { it.saleId }.toSet()
            val catAdjustments = adjustments.filter { it.parsedGasCategory == category }
            val matchingProducts = products.filter { category.matchesProduct(it) }
            val storeFull = matchingProducts.sumOf { storeBalancesByProduct[it.id]?.first ?: 0 }
            val storeEmpty = matchingProducts.sumOf { storeBalancesByProduct[it.id]?.second ?: 0 }
            val vehFull = matchingProducts.sumOf { vehicleBalancesByProduct[it.id]?.first ?: 0 }
            val vehEmpty = matchingProducts.sumOf { vehicleBalancesByProduct[it.id]?.second ?: 0 }

            ManualGasCategorySummary(
                gasCategory = category,
                brandName = category.brandName,
                salesCount = sales.count { it.id in catSaleIds },
                totalFullDelivered = catItems.sumOf { it.fullDeliveredQty },
                totalEmptyCollected = catItems.sumOf { it.emptyCollectedQty },
                totalSalesAed = roundMoney(catItems.sumOf { it.lineTotalAed }),
                manualFullAdjustmentsNet = catAdjustments.sumOf { it.fullDelta },
                manualEmptyAdjustmentsNet = catAdjustments.sumOf { it.emptyDelta },
                currentStoreFullBalance = storeFull,
                currentStoreEmptyBalance = storeEmpty,
                currentVehiclesFullBalance = vehFull,
                currentVehiclesEmptyBalance = vehEmpty
            )
        }
    }
}
