package com.example.data.repository

import com.example.data.local.BonusRuleConfigEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.EnterpriseInvoiceEntity
import com.example.data.local.EnterprisePaymentEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SivanDistributionRecordEntity
import com.example.data.local.SivanPurchaseBatchEntity
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffGpsLocationEntity
import com.example.data.local.StaffTrackingSessionEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// =========================================================================
// FEATURE 4: CUSTOMER OUTSTANDING MANAGEMENT
// =========================================================================

data class CustomerOutstandingRow(
    val customerId: Long,
    val customerCode: String,
    val customerName: String,
    val mobileNumber: String,
    val fullCylindersHeld: Int,
    val emptyCylindersCollected: Int,
    val pendingEmptyReturns: Int,
    val hasPaymentRecords: Boolean,
    val outstandingPaymentAed: Double,
    val exchangeHistoryCount: Int,
    val transactionHistoryCount: Int,
    val lastActivityDate: String,
    val recentExchanges: List<String>,
    val recentTransactions: List<String>
)

// =========================================================================
// FEATURE 6: STAFF PERFORMANCE & ATTENDANCE
// =========================================================================

data class StaffPerformanceAttendanceRow(
    val staffId: Long,
    val staffName: String,
    val username: String,
    val vehicleId: Long?,
    val vehicleName: String,
    val attendanceStatus: String,
    val punchInMs: Long,
    val punchOutMs: Long,
    val isOnDutyNow: Boolean,
    val dailyDeliveryCount: Int,
    val dailyFullDelivered: Int,
    val dailyEmptyCollected: Int,
    val monthlyDeliveryCount: Int,
    val monthlyFullDelivered: Int,
    val monthlyEmptyCollected: Int,
    val vehicleFullStock: Int,
    val vehicleEmptyStock: Int,
    val returnPerformancePercent: Int,
    val bonusCoinBalance: Double,
    /** Monetary value in AED (only populated/visible for Admin, Owner & Supervisor; null for Staff). */
    val bonusValueAedVisible: Double?,
    val coinToAedRate: Double
)

// =========================================================================
// FEATURE 2: STAFF VEHICLE TRACKING (ON-DUTY ONLY)
// =========================================================================

data class StaffVehicleTrackingRow(
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long?,
    val vehicleName: String,
    val isOnDuty: Boolean,
    val dutyStatusLabel: String,
    val dutyStartMs: Long,
    val dutyCloseMs: Long,
    val hasLiveLocation: Boolean,
    val lastLatitude: Double,
    val lastLongitude: Double,
    val lastUpdateMs: Long,
    val lastSpeedKmh: Double,
    val routePointsToday: Int,
    val routeHistorySummary: List<String>
)

// =========================================================================
// FEATURE 8: BUSINESS INTELLIGENCE DASHBOARD SNAPSHOT
// =========================================================================

data class BiTrendPoint(
    val label: String,
    val deliveriesQty: Int,
    val emptyCollectedQty: Int,
    val purchaseQty: Int
)

data class BrandStockSummaryRow(
    val brandName: String,
    val fullCount: Int,
    val emptyCount: Int
)

data class CategoryMovementRow(
    val categoryName: String,
    val deliveredQty: Int,
    val emptyReturnedQty: Int,
    val currentFullStock: Int,
    val currentEmptyStock: Int
)

data class VehicleStockSummaryRow(
    val vehicleId: Long,
    val vehicleName: String,
    val staffName: String,
    val fullStock: Int,
    val emptyStock: Int,
    val deliveredToday: Int
)

data class PurchaseDistributionSummaryRow(
    val reference: String,
    val businessDate: String,
    val brandName: String,
    val detail: String,
    val quantity: Int,
    val status: String
)

data class BusinessIntelligenceSnapshot(
    val businessDate: String,
    val dailySalesAndDeliveries: Int,
    val dailyEmptyCollected: Int,
    val dailyPurchases: Int,
    val weeklyDeliveriesTotal: Int,
    val monthlyDeliveriesTotal: Int,
    val totalFullBalance: Int,
    val totalEmptyBalance: Int,
    val storeFullBalance: Int,
    val storeEmptyBalance: Int,
    val vehicleFullBalance: Int,
    val vehicleEmptyBalance: Int,
    val weeklySeries: List<BiTrendPoint>,
    val monthlySeries: List<BiTrendPoint>,
    val brandWiseStock: List<BrandStockSummaryRow>,
    val categoryMovements: List<CategoryMovementRow>,
    val vehicleWiseStock: List<VehicleStockSummaryRow>,
    val staffPerformance: List<StaffPerformanceAttendanceRow>,
    val customerOutstanding: List<CustomerOutstandingRow>,
    val purchaseAndDistributionHistory: List<PurchaseDistributionSummaryRow>,
    val staffTracking: List<StaffVehicleTrackingRow>,
    val hasValidProfitData: Boolean,
    val profitSummaryLabel: String
)

/**
 * Pure deterministic analytics & integration engine for Features 2, 4, 6, and 8.
 * Reuses existing Room records exclusively — NEVER creates duplicate customer accounts,
 * independent cylinder balances, altered bonus calculations, or fabricated profit numbers.
 */
class BusinessIntelligenceAnalyticsEngine(
    private val db: ConcordDatabase
) {
    suspend fun buildSnapshot(
        viewerRole: UserRole,
        businessDate: String
    ): BusinessIntelligenceSnapshot {
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        val vehicles = db.vehicleDao().getAllVehiclesOnce().filter { it.isActive }
        val users = db.userDao().getAllUsersOnce()
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val allTxs = db.transactionDao().getAllTransactionsOnce()
        val cylinders = db.qrCylinderDao().getAllOnce().filter { it.isActive }
        val customers = db.customerMasterDao().getActiveCustomersOnce()
        val pendingEmpties = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
        val diffReturns = db.differentGasReturnDao().getAllOnce()
        val smartLedger = db.smartQrScanMasterDao().getAllLedgerOnce()
        val invoices = db.enterprise4Dao().getAllInvoicesOnce()
        val payments = db.enterprise4Dao().getAllPaymentsOnce()
        val attendances = db.staffAttendanceDao().getAttendanceForDateOnce(businessDate)
        val coinTxs = db.bonusAndCoinDao().getAllCoinTransactionsOnce()
        val bonusConfig = db.bonusAndCoinDao().getBonusConfigOnce() ?: BonusRuleConfigEntity(id = 1)
        val gpsPoints = db.nextUpdateDao().getAllGpsLocationsOnce()
        val trackingSessions = db.nextUpdateDao().getAllTrackingSessionsOnce()
        val sivanBatches = db.sivanPurchaseDao().getAllBatchesOnce()
        val sivanDists = db.sivanPurchaseDao().getAllDistributionsOnce()
        val purchaseQrBatches = db.purchaseAndSupplierReturnDao().getAllPurchaseQrBatchesOnce()

        return buildSnapshotPure(
            viewerRole = viewerRole,
            businessDate = businessDate,
            products = products,
            vehicles = vehicles,
            users = users,
            openings = openings,
            allTxs = allTxs,
            cylinders = cylinders,
            customers = customers,
            pendingEmpties = pendingEmpties,
            diffReturns = diffReturns,
            smartLedger = smartLedger,
            invoices = invoices,
            payments = payments,
            attendances = attendances,
            coinTxs = coinTxs,
            bonusConfig = bonusConfig,
            gpsPoints = gpsPoints,
            trackingSessions = trackingSessions,
            sivanBatches = sivanBatches,
            sivanDists = sivanDists,
            purchaseQrBatches = purchaseQrBatches
        )
    }

    fun buildSnapshotPure(
        viewerRole: UserRole,
        businessDate: String,
        products: List<ProductEntity>,
        vehicles: List<VehicleEntity>,
        users: List<UserAccountEntity>,
        openings: List<OpeningStockEntity>,
        allTxs: List<StockTransactionEntity>,
        cylinders: List<CylinderQrEntity>,
        customers: List<CustomerProfileEntity>,
        pendingEmpties: List<CustomerEmptyPendingRecordEntity>,
        diffReturns: List<DifferentGasReturnEntity>,
        smartLedger: List<SmartQrMovementLedgerEntity>,
        invoices: List<EnterpriseInvoiceEntity>,
        payments: List<EnterprisePaymentEntity>,
        attendances: List<StaffAttendanceEntity>,
        coinTxs: List<VehicleCoinTransactionEntity>,
        bonusConfig: BonusRuleConfigEntity,
        gpsPoints: List<StaffGpsLocationEntity>,
        trackingSessions: List<StaffTrackingSessionEntity>,
        sivanBatches: List<SivanPurchaseBatchEntity>,
        sivanDists: List<SivanDistributionRecordEntity>,
        purchaseQrBatches: List<com.example.data.local.PurchaseQrBatchEntity>
    ): BusinessIntelligenceSnapshot {
        val productById = products.associateBy { it.id }
        val userById = users.associateBy { it.id }
        val storeRows = StockCalculator.calculateStoreRowsForDate(businessDate, products, openings, allTxs)
        val storeFull = storeRows.sumOf { it.storeFullBalance }.coerceAtLeast(0)
        val storeEmpty = storeRows.sumOf { it.storeEmptyBalance }.coerceAtLeast(0)

        val vehicleStockList = vehicles.map { v ->
            val vRows = StockCalculator.calculateVehicleRowsForDate(businessDate, v, products, openings, allTxs)
            val f = vRows.sumOf { it.fullBalance }.coerceAtLeast(0)
            val e = vRows.sumOf { it.emptyBalance }.coerceAtLeast(0)
            val deliveredToday = allTxs.filter {
                it.businessDate == businessDate && it.vehicleId == v.id && isDeliveryTx(it.type)
            }.sumOf { it.quantity }
            VehicleStockSummaryRow(
                vehicleId = v.id,
                vehicleName = v.name,
                staffName = userById[v.staffUserId]?.displayName ?: v.name,
                fullStock = f,
                emptyStock = e,
                deliveredToday = deliveredToday
            )
        }
        val vehFull = vehicleStockList.sumOf { it.fullStock }
        val vehEmpty = vehicleStockList.sumOf { it.emptyStock }

        val dayTxs = allTxs.filter { it.businessDate == businessDate }
        val dailyDeliveries = dayTxs.filter { isDeliveryTx(it.type) }.sumOf { it.quantity }
        val dailyEmptyCollected = dayTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity }
        val dailyPurchases = dayTxs.filter {
            it.type == TransactionType.STORE_PURCHASE_FULL || it.type == TransactionType.STORE_PURCHASE_EMPTY
        }.sumOf { it.quantity }

        // Weekly (7 days) & Monthly (30 days) series anchored on businessDate
        val weekDates = buildPastDates(businessDate, 7)
        val monthDates = buildPastDates(businessDate, 30)
        val weekSet = weekDates.toSet()
        val monthSet = monthDates.toSet()

        val weeklySeries = weekDates.map { d ->
            val dTxs = allTxs.filter { it.businessDate == d }
            BiTrendPoint(
                label = d.takeLast(5),
                deliveriesQty = dTxs.filter { isDeliveryTx(it.type) }.sumOf { it.quantity },
                emptyCollectedQty = dTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity },
                purchaseQty = dTxs.filter { it.type == TransactionType.STORE_PURCHASE_FULL }.sumOf { it.quantity }
            )
        }
        val monthlySeries = monthDates.chunked(5).mapIndexed { idx, bucket ->
            val bSet = bucket.toSet()
            val bTxs = allTxs.filter { it.businessDate in bSet }
            BiTrendPoint(
                label = "P${idx + 1}",
                deliveriesQty = bTxs.filter { isDeliveryTx(it.type) }.sumOf { it.quantity },
                emptyCollectedQty = bTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity },
                purchaseQty = bTxs.filter { it.type == TransactionType.STORE_PURCHASE_FULL }.sumOf { it.quantity }
            )
        }
        val weeklyTotal = allTxs.filter { it.businessDate in weekSet && isDeliveryTx(it.type) }.sumOf { it.quantity }
        val monthlyTotal = allTxs.filter { it.businessDate in monthSet && isDeliveryTx(it.type) }.sumOf { it.quantity }

        // Brand-wise stock (Arab Gas, Emirates Gas, C&A GAS / Industrial)
        val brandRows = buildBrandStockRows(cylinders, allTxs, storeRows, vehicleStockList)

        // Gas-category movement (LPG, Industrial Gas, Small 48 CFT, MCG)
        val categoryRows = ProductCategory.entries.map { cat ->
            val catProdIds = products.filter { it.category == cat }.map { it.id }.toSet()
            val catTxs = allTxs.filter { it.productId in catProdIds && it.businessDate in monthSet }
            val catStoreFull = storeRows.filter { it.product.category == cat }.sumOf { it.storeFullBalance }.coerceAtLeast(0)
            val catStoreEmpty = storeRows.filter { it.product.category == cat }.sumOf { it.storeEmptyBalance }.coerceAtLeast(0)
            val catVehFull = vehicles.sumOf { v ->
                StockCalculator.calculateVehicleRowsForDate(businessDate, v, products.filter { it.category == cat }, openings, allTxs)
                    .sumOf { it.fullBalance }.coerceAtLeast(0)
            }
            val catVehEmpty = vehicles.sumOf { v ->
                StockCalculator.calculateVehicleRowsForDate(businessDate, v, products.filter { it.category == cat }, openings, allTxs)
                    .sumOf { it.emptyBalance }.coerceAtLeast(0)
            }
            CategoryMovementRow(
                categoryName = cat.displayName,
                deliveredQty = catTxs.filter { isDeliveryTx(it.type) }.sumOf { it.quantity },
                emptyReturnedQty = catTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity },
                currentFullStock = catStoreFull + catVehFull,
                currentEmptyStock = catStoreEmpty + catVehEmpty
            )
        }

        // Feature 4: Customer Outstanding (reuses existing Customer Master + transactions + pending empties + invoices)
        val customerRows = buildCustomerOutstanding(
            customers = customers,
            cylinders = cylinders,
            pendingEmpties = pendingEmpties,
            allTxs = allTxs,
            diffReturns = diffReturns,
            smartLedger = smartLedger,
            invoices = invoices,
            payments = payments,
            productById = productById
        )

        // Feature 6: Staff Performance & Attendance (preserves existing bonus rules & role-based AED visibility)
        val staffPerfRows = buildStaffPerformance(
            viewerRole = viewerRole,
            businessDate = businessDate,
            monthPrefix = businessDate.take(7),
            users = users,
            vehicles = vehicles,
            vehicleStockList = vehicleStockList,
            attendances = attendances,
            allTxs = allTxs,
            coinTxs = coinTxs,
            bonusConfig = bonusConfig
        )

        // Feature 2: Staff Vehicle Tracking (On-Duty Only)
        val trackingRows = buildStaffTracking(
            businessDate = businessDate,
            users = users,
            vehicles = vehicles,
            attendances = attendances,
            gpsPoints = gpsPoints,
            trackingSessions = trackingSessions
        )

        // Purchase & Distribution History (SIVAN + Admin QR Purchases)
        val purchaseHistory = buildList {
            sivanBatches.take(25).forEach { b ->
                add(
                    PurchaseDistributionSummaryRow(
                        reference = b.purchaseReference,
                        businessDate = b.businessDate,
                        brandName = b.brandName,
                        detail = "SIVAN Refill ${b.cylinderSize} (${b.sivanStaffName}) • Accepted ${b.acceptedCount}/${b.scannedCount}",
                        quantity = if (b.acceptedCount > 0) b.acceptedCount else b.scannedCount,
                        status = b.parsedStatus.label
                    )
                )
            }
            sivanDists.take(25).forEach { d ->
                add(
                    PurchaseDistributionSummaryRow(
                        reference = d.distributionKey,
                        businessDate = d.businessDate,
                        brandName = d.brandName,
                        detail = "Store -> ${d.targetStaffName} (${d.targetVehicleName}) • ${d.cylinderSize}",
                        quantity = d.quantity,
                        status = "DISTRIBUTED"
                    )
                )
            }
            purchaseQrBatches.take(20).forEach { p ->
                add(
                    PurchaseDistributionSummaryRow(
                        reference = p.referenceNumber,
                        businessDate = p.businessDate,
                        brandName = p.brandName,
                        detail = "Supplier Purchase (${p.supplierName}) • ${p.productName} (${p.conditionStatus})",
                        quantity = p.acceptedCount,
                        status = "CONFIRMED"
                    )
                )
            }
        }.sortedByDescending { it.businessDate }

        // Profit Rule: NEVER compute profit unless BOTH valid purchase cost AND sales revenue exist
        val hasSalesRevenue = invoices.any { it.grandTotalAed > 0.0 }
        val hasPurchaseCost = false // Purchase batches track cylinder quantities, not supplier invoice unit cost
        val hasValidProfit = hasSalesRevenue && hasPurchaseCost
        val profitLabel = if (hasValidProfit) {
            "Verified Profit Data Available"
        } else {
            "Profit not calculated — valid purchase cost & sales revenue records are both required."
        }

        return BusinessIntelligenceSnapshot(
            businessDate = businessDate,
            dailySalesAndDeliveries = dailyDeliveries,
            dailyEmptyCollected = dailyEmptyCollected,
            dailyPurchases = dailyPurchases,
            weeklyDeliveriesTotal = weeklyTotal,
            monthlyDeliveriesTotal = monthlyTotal,
            totalFullBalance = storeFull + vehFull,
            totalEmptyBalance = storeEmpty + vehEmpty,
            storeFullBalance = storeFull,
            storeEmptyBalance = storeEmpty,
            vehicleFullBalance = vehFull,
            vehicleEmptyBalance = vehEmpty,
            weeklySeries = weeklySeries,
            monthlySeries = monthlySeries,
            brandWiseStock = brandRows,
            categoryMovements = categoryRows,
            vehicleWiseStock = vehicleStockList,
            staffPerformance = staffPerfRows,
            customerOutstanding = customerRows,
            purchaseAndDistributionHistory = purchaseHistory,
            staffTracking = trackingRows,
            hasValidProfitData = hasValidProfit,
            profitSummaryLabel = profitLabel
        )
    }

    private fun buildBrandStockRows(
        cylinders: List<CylinderQrEntity>,
        allTxs: List<StockTransactionEntity>,
        storeRows: List<com.example.data.model.StoreStockRow>,
        vehicleStockList: List<VehicleStockSummaryRow>
    ): List<BrandStockSummaryRow> {
        val arabCyls = cylinders.filter { it.companyName.equals("Arab Gas", ignoreCase = true) }
        val emiratesCyls = cylinders.filter { it.companyName.equals("Emirates Gas", ignoreCase = true) }
        val arabFull = if (arabCyls.isNotEmpty()) arabCyls.count { it.fillStatus == CylinderFillStatus.FULL && it.locationType != CylinderLocationType.CUSTOMER }
        else allTxs.filter { it.purchaseCompanyName.equals("Arab Gas", ignoreCase = true) }.sumOf { StockCalculator.storeFullDelta(it) }.coerceAtLeast(0)
        val arabEmpty = if (arabCyls.isNotEmpty()) arabCyls.count { it.fillStatus == CylinderFillStatus.EMPTY && it.locationType != CylinderLocationType.CUSTOMER }
        else allTxs.filter { it.purchaseCompanyName.equals("Arab Gas", ignoreCase = true) }.sumOf { StockCalculator.storeEmptyDelta(it) }.coerceAtLeast(0)

        val emirFull = if (emiratesCyls.isNotEmpty()) emiratesCyls.count { it.fillStatus == CylinderFillStatus.FULL && it.locationType != CylinderLocationType.CUSTOMER }
        else allTxs.filter { it.purchaseCompanyName.equals("Emirates Gas", ignoreCase = true) }.sumOf { StockCalculator.storeFullDelta(it) }.coerceAtLeast(0)
        val emirEmpty = if (emiratesCyls.isNotEmpty()) emiratesCyls.count { it.fillStatus == CylinderFillStatus.EMPTY && it.locationType != CylinderLocationType.CUSTOMER }
        else allTxs.filter { it.purchaseCompanyName.equals("Emirates Gas", ignoreCase = true) }.sumOf { StockCalculator.storeEmptyDelta(it) }.coerceAtLeast(0)

        val totalFull = storeRows.sumOf { it.storeFullBalance }.coerceAtLeast(0) + vehicleStockList.sumOf { it.fullStock }
        val totalEmpty = storeRows.sumOf { it.storeEmptyBalance }.coerceAtLeast(0) + vehicleStockList.sumOf { it.emptyStock }
        val otherFull = (totalFull - arabFull - emirFull).coerceAtLeast(0)
        val otherEmpty = (totalEmpty - arabEmpty - emirEmpty).coerceAtLeast(0)

        return listOf(
            BrandStockSummaryRow("Arab Gas", arabFull, arabEmpty),
            BrandStockSummaryRow("Emirates Gas", emirFull, emirEmpty),
            BrandStockSummaryRow("C&A GAS (Industrial & MCG)", otherFull, otherEmpty)
        )
    }

    private fun buildCustomerOutstanding(
        customers: List<CustomerProfileEntity>,
        cylinders: List<CylinderQrEntity>,
        pendingEmpties: List<CustomerEmptyPendingRecordEntity>,
        allTxs: List<StockTransactionEntity>,
        diffReturns: List<DifferentGasReturnEntity>,
        smartLedger: List<SmartQrMovementLedgerEntity>,
        invoices: List<EnterpriseInvoiceEntity>,
        payments: List<EnterprisePaymentEntity>,
        productById: Map<Long, ProductEntity>
    ): List<CustomerOutstandingRow> {
        val existingNames = customers.map { it.name.trim().lowercase(Locale.US) }.toSet()
        val txOnlyNames = allTxs.map { it.customerName.trim() }
            .filter { it.isNotBlank() && it.lowercase(Locale.US) !in existingNames }
            .distinctBy { it.lowercase(Locale.US) }

        val combinedEntries = customers.map { Triple(it.id, it.customerCode, it.name to it.mobileNumber) } +
            txOnlyNames.map { n -> Triple(0L, "TX-CUST", n to "") }

        return combinedEntries.map { (custId, code, nameAndMob) ->
            val (name, mobile) = nameAndMob
            val custTxs = allTxs.filter { it.customerName.equals(name, ignoreCase = true) }
            val custCyls = cylinders.filter { it.locationType == CylinderLocationType.CUSTOMER && it.customerName.equals(name, ignoreCase = true) }
            val deliveredFull = custTxs.filter { isDeliveryTx(it.type) }.sumOf { it.quantity }
            val collectedEmpty = custTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity }
            val fullHeld = if (custCyls.isNotEmpty()) custCyls.size else (deliveredFull - collectedEmpty).coerceAtLeast(0)
            val pendingRecs = pendingEmpties.filter {
                it.customerName.equals(name, ignoreCase = true) && !it.status.equals("CLEARED", ignoreCase = true)
            }
            val pendingQty = pendingRecs.sumOf { it.emptyPendingQty }.coerceAtLeast(
                custTxs.filter { it.type == TransactionType.CUSTOMER_EMPTY_PENDING_ADD }.sumOf { it.quantity }
            )
            val custInvoices = invoices.filter { it.customerName.equals(name, ignoreCase = true) }
            val custPayments = payments.filter { it.customerName.equals(name, ignoreCase = true) }
            val profile = customers.firstOrNull { it.id == custId && custId > 0L }
            val hasPaymentRecords = custInvoices.isNotEmpty() || custPayments.isNotEmpty() || ((profile?.outstandingBalanceAed ?: 0.0) > 0.0)
            val outstandingAed = if (custInvoices.isNotEmpty()) {
                custInvoices.sumOf { it.balanceDueAed }
            } else {
                profile?.outstandingBalanceAed ?: 0.0
            }
            val custDiffReturns = diffReturns.filter { it.customerName.equals(name, ignoreCase = true) }
            val custLedger = smartLedger.filter { it.customerName.equals(name, ignoreCase = true) }
            val exchanges = (custDiffReturns.map { "${it.businessDate}: Del ${it.totalDeliveredQty} / Ret ${it.totalReturnedQty}" } +
                custLedger.map { "${it.businessDate}: ${it.operationType} (${it.productSummary} x${(it.fullTransferredQty + it.emptyTransferredQty).coerceAtLeast(1)})" }).take(8)
            val recentTxs = custTxs.sortedByDescending { it.timestamp }.take(8).map { tx ->
                val pName = productById[tx.productId]?.name ?: "Product #${tx.productId}"
                "${tx.businessDate} • ${tx.type.name}: $pName x${tx.quantity}"
            }
            val lastDate = custTxs.maxOfOrNull { it.businessDate } ?: custLedger.maxOfOrNull { it.businessDate } ?: "—"

            CustomerOutstandingRow(
                customerId = custId,
                customerCode = code,
                customerName = name,
                mobileNumber = mobile,
                fullCylindersHeld = fullHeld,
                emptyCylindersCollected = collectedEmpty,
                pendingEmptyReturns = pendingQty,
                hasPaymentRecords = hasPaymentRecords,
                outstandingPaymentAed = outstandingAed,
                exchangeHistoryCount = custDiffReturns.size + custLedger.size,
                transactionHistoryCount = custTxs.size,
                lastActivityDate = lastDate,
                recentExchanges = exchanges,
                recentTransactions = recentTxs
            )
        }.sortedWith(
            compareByDescending<CustomerOutstandingRow> { it.pendingEmptyReturns }
                .thenByDescending { it.fullCylindersHeld }
                .thenByDescending { it.transactionHistoryCount }
        )
    }

    private fun buildStaffPerformance(
        viewerRole: UserRole,
        businessDate: String,
        monthPrefix: String,
        users: List<UserAccountEntity>,
        vehicles: List<VehicleEntity>,
        vehicleStockList: List<VehicleStockSummaryRow>,
        attendances: List<StaffAttendanceEntity>,
        allTxs: List<StockTransactionEntity>,
        coinTxs: List<VehicleCoinTransactionEntity>,
        bonusConfig: BonusRuleConfigEntity
    ): List<StaffPerformanceAttendanceRow> {
        val showAedValue = BusinessIntelligenceSecurityCoordinator.canViewBonusMonetaryValue(viewerRole)
        val attByStaff = attendances.associateBy { it.staffId }
        val vehByStaff = vehicles.associateBy { it.staffUserId }
        val vehStockById = vehicleStockList.associateBy { it.vehicleId }

        return users.filter { it.role == UserRole.STAFF && it.isActive }.map { staff ->
            val att = attByStaff[staff.id]
            val veh = vehByStaff[staff.id]
            val vehStock = veh?.let { vehStockById[it.id] }
            val staffDayTxs = allTxs.filter { it.businessDate == businessDate && (it.staffId == staff.id || (veh != null && it.vehicleId == veh.id)) }
            val staffMonthTxs = allTxs.filter { it.businessDate.startsWith(monthPrefix) && (it.staffId == staff.id || (veh != null && it.vehicleId == veh.id)) }

            val dayDeliveries = staffDayTxs.filter { isDeliveryTx(it.type) }
            val dayFull = dayDeliveries.sumOf { it.quantity }
            val dayEmpty = staffDayTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity }

            val monthDeliveries = staffMonthTxs.filter { isDeliveryTx(it.type) }
            val monthFull = monthDeliveries.sumOf { it.quantity }
            val monthEmpty = staffMonthTxs.filter { isEmptyCollectionTx(it.type) }.sumOf { it.quantity }

            val returnPerf = when {
                monthFull > 0 -> ((monthEmpty * 100.0) / monthFull).toInt().coerceIn(0, 100)
                dayFull > 0 -> ((dayEmpty * 100.0) / dayFull).toInt().coerceIn(0, 100)
                else -> 100
            }

            // Preserve existing bonus coin balance exactly as recorded in VehicleCoinTransactionEntity
            val staffCoins = coinTxs.filter {
                it.staffId == staff.id || (veh != null && it.vehicleId == veh.id)
            }.sumOf { it.coinsDelta }

            val isOnDuty = att != null && att.dutyStartMs > 0L && att.dutyCloseMs <= 0L
            val statusLabel = when {
                att == null || att.dutyStartMs <= 0L -> "Not Punched In"
                att.dutyCloseMs > 0L -> "Duty Ended"
                att.lunchOutMs > 0L && att.lunchInMs <= 0L -> "On Break"
                else -> "On Duty"
            }

            StaffPerformanceAttendanceRow(
                staffId = staff.id,
                staffName = staff.displayName,
                username = staff.username,
                vehicleId = veh?.id,
                vehicleName = veh?.name ?: "Unassigned",
                attendanceStatus = statusLabel,
                punchInMs = att?.dutyStartMs ?: 0L,
                punchOutMs = att?.dutyCloseMs ?: 0L,
                isOnDutyNow = isOnDuty,
                dailyDeliveryCount = dayDeliveries.size,
                dailyFullDelivered = dayFull,
                dailyEmptyCollected = dayEmpty,
                monthlyDeliveryCount = monthDeliveries.size,
                monthlyFullDelivered = monthFull,
                monthlyEmptyCollected = monthEmpty,
                vehicleFullStock = vehStock?.fullStock ?: 0,
                vehicleEmptyStock = vehStock?.emptyStock ?: 0,
                returnPerformancePercent = returnPerf,
                bonusCoinBalance = staffCoins,
                bonusValueAedVisible = if (showAedValue) staffCoins * bonusConfig.coinToAedRate else null,
                coinToAedRate = bonusConfig.coinToAedRate
            )
        }.sortedByDescending { it.monthlyFullDelivered }
    }

    private fun buildStaffTracking(
        businessDate: String,
        users: List<UserAccountEntity>,
        vehicles: List<VehicleEntity>,
        attendances: List<StaffAttendanceEntity>,
        gpsPoints: List<StaffGpsLocationEntity>,
        trackingSessions: List<StaffTrackingSessionEntity>
    ): List<StaffVehicleTrackingRow> {
        val attByStaff = attendances.associateBy { it.staffId }
        val vehByStaff = vehicles.associateBy { it.staffUserId }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

        return users.filter { it.role == UserRole.STAFF && it.isActive }.map { staff ->
            val att = attByStaff[staff.id]
            val veh = vehByStaff[staff.id]
            val isOnDuty = (att != null && att.dutyStartMs > 0L && att.dutyCloseMs <= 0L) ||
                trackingSessions.any { it.staffId == staff.id && it.businessDate == businessDate && it.isActive && (att == null || att.dutyCloseMs <= 0L) }
            val dutyLabel = when {
                att != null && att.dutyCloseMs > 0L -> "Duty Ended (Tracking Stopped)"
                isOnDuty -> "On Duty (Live Tracking Authorized)"
                else -> "Off Duty (Tracking Inactive)"
            }
            val staffDayPoints = gpsPoints
                .filter { it.staffId == staff.id && it.businessDate == businessDate }
                .sortedByDescending { it.recordedAtMs }
            val latest = staffDayPoints.firstOrNull()
            val routeHistory = staffDayPoints.take(8).map { pt ->
                "${timeFmt.format(Date(pt.recordedAtMs))} • (${String.format(Locale.US, "%.4f, %.4f", pt.latitude, pt.longitude)}) • ${pt.trackingState}"
            }

            StaffVehicleTrackingRow(
                staffId = staff.id,
                staffName = staff.displayName,
                vehicleId = veh?.id,
                vehicleName = veh?.name ?: "Unassigned",
                isOnDuty = isOnDuty,
                dutyStatusLabel = dutyLabel,
                dutyStartMs = att?.dutyStartMs ?: 0L,
                dutyCloseMs = att?.dutyCloseMs ?: 0L,
                hasLiveLocation = latest != null,
                lastLatitude = latest?.latitude ?: 0.0,
                lastLongitude = latest?.longitude ?: 0.0,
                lastUpdateMs = latest?.recordedAtMs ?: 0L,
                lastSpeedKmh = (latest?.speedMps ?: 0f) * 3.6,
                routePointsToday = staffDayPoints.size,
                routeHistorySummary = routeHistory
            )
        }
    }

    private fun isDeliveryTx(type: TransactionType): Boolean =
        type == TransactionType.VEHICLE_CUSTOMER_SALE ||
            type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE ||
            type == TransactionType.STORE_FULL_DISPATCH_DIRECT

    private fun isEmptyCollectionTx(type: TransactionType): Boolean =
        type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER ||
            type == TransactionType.STORE_EMPTY_FROM_CUSTOMER

    private fun buildPastDates(anchorIso: String, days: Int): List<String> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val anchorDate = runCatching { fmt.parse(anchorIso) }.getOrNull() ?: Date()
        val cal = Calendar.getInstance()
        return (days - 1 downTo 0).map { offset ->
            cal.time = anchorDate
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            fmt.format(cal.time)
        }
    }
}
