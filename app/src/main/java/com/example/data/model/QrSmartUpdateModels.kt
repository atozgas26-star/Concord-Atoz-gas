package com.example.data.model

import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.QrSmartAuditEventEntity

/**
 * Supported multi-cylinder batch QR scanning workflows across Store, Vehicle, Customer,
 * JINU Refilling, Customer Empty Pending Return, and Old Empty Collector.
 */
enum class SmartQrBatchWorkflow(
    val title: String,
    val subtitle: String,
    val expectedFillStatus: CylinderFillStatus?, // null = allows mixed Full & Empty (e.g. Exchange / Vehicle Transfer)
    val requiresCustomerName: Boolean = false,
    val requiresSupplierName: Boolean = false,
    val requiresVehicle: Boolean = false,
    val requiresTargetVehicle: Boolean = false,
    val supportsMixedFullAndEmpty: Boolean = false,
    val isAdminOnly: Boolean = false
) {
    STORE_PURCHASE_FULL(
        title = "Purchase Full (QR Batch)",
        subtitle = "Scan multiple supplier Full cylinders into Main Store",
        expectedFillStatus = CylinderFillStatus.FULL,
        requiresSupplierName = true,
        isAdminOnly = true
    ),
    STORE_PURCHASE_EMPTY(
        title = "Purchase Empty (QR Batch)",
        subtitle = "Scan multiple supplier Empty cylinders into Main Store",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresSupplierName = true,
        isAdminOnly = true
    ),
    STORE_SUPPLIER_EMPTY_RETURN(
        title = "Supplier Empty Return (Store → Supplier)",
        subtitle = "Scan Main Store Empty cylinders returned to Supplier",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresSupplierName = true,
        isAdminOnly = true
    ),
    STORE_FULL_INWARD(
        title = "Store Full Stock Entry (QR Batch)",
        subtitle = "Scan multiple Full cylinders directly into Main Store",
        expectedFillStatus = CylinderFillStatus.FULL,
        isAdminOnly = true
    ),
    STORE_EMPTY_INWARD(
        title = "Store Empty Stock Entry (QR Batch)",
        subtitle = "Scan multiple Empty cylinders directly into Main Store",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        isAdminOnly = true
    ),
    STORE_DISPATCH_TO_VEHICLE(
        title = "Dispatch Full to Vehicle (QR Batch)",
        subtitle = "Scan multiple Main Store Full cylinders loaded onto a Vehicle",
        expectedFillStatus = CylinderFillStatus.FULL,
        requiresVehicle = true
    ),
    VEHICLE_CUSTOMER_FULL_DELIVERY(
        title = "Vehicle → Customer Full Delivery",
        subtitle = "Scan multiple Vehicle Full cylinders delivered to Customer (auto-tracks Empty Pending)",
        expectedFillStatus = CylinderFillStatus.FULL,
        requiresCustomerName = true,
        requiresVehicle = true
    ),
    VEHICLE_FULL_RETURN_TO_STORE(
        title = "Vehicle Full Return to Store (QR Batch)",
        subtitle = "Scan multiple Vehicle Full cylinders returned to Main Store",
        expectedFillStatus = CylinderFillStatus.FULL,
        requiresVehicle = true
    ),
    VEHICLE_EMPTY_RETURN_TO_STORE(
        title = "Store Empty Receive (Vehicle → Store)",
        subtitle = "Scan returning Vehicle Empty cylinders & Confirm Store Receive",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresVehicle = true
    ),
    VEHICLE_TO_VEHICLE_TRANSFER(
        title = "Vehicle → Vehicle Transfer (QR Batch)",
        subtitle = "Scan multiple Full and/or Empty cylinders transferred between vehicles",
        expectedFillStatus = null,
        requiresVehicle = true,
        requiresTargetVehicle = true,
        supportsMixedFullAndEmpty = true
    ),
    CUSTOMER_CYLINDER_EXCHANGE(
        title = "Customer Cylinder Exchange (QR Batch)",
        subtitle = "Scan Full delivered + Empty returned; auto-tracks Customer Empty Pending",
        expectedFillStatus = null,
        requiresCustomerName = true,
        requiresVehicle = false,
        supportsMixedFullAndEmpty = true
    ),
    CUSTOMER_EMPTY_COLLECTION(
        title = "Customer Empty Return (QR Batch)",
        subtitle = "Scan Empty cylinders returned by Customer into Vehicle (creates Store Receive Pending)",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresCustomerName = true
    ),
    CUSTOMER_EMPTY_PENDING_RETURN(
        title = "Customer Empty Pending Return (QR Batch)",
        subtitle = "Scan returned Empty cylinders to settle open Customer Empty Pending balance",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresCustomerName = true
    ),
    JINU_REFILL_EMPTY_OUT(
        title = "JINU – Take Empty for Refill (QR Batch)",
        subtitle = "Scan Store Empty cylinders taken out for external refilling",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresSupplierName = true
    ),
    JINU_REFILL_FULL_RETURN(
        title = "JINU – Return Refilled Full to Store (QR Batch)",
        subtitle = "Scan refilled cylinders returning Full to Main Store",
        expectedFillStatus = null, // Cylinders at REFILL_PLANT transition from EMPTY -> FULL on return
        requiresSupplierName = false
    ),
    OLD_EMPTY_COLLECTOR(
        title = "Old Empty Collector (QR Batch)",
        subtitle = "Scan collected Old Empty cylinders (kept separate from usable Store Stock)",
        expectedFillStatus = CylinderFillStatus.EMPTY,
        requiresCustomerName = false
    )
}

enum class BatchScanStatus(val label: String) {
    ACCEPTED("Accepted"),
    DUPLICATE("Duplicate"),
    PRODUCT_MISMATCH("Wrong Product"),
    INVALID("Invalid"),
    PENDING_REGISTRATION("Pending Registration")
}

/**
 * Result of validating a single QR code inside a multi-cylinder batch scanning session.
 */
data class BatchScanItemResult(
    val qrCodeId: String,
    val status: BatchScanStatus,
    val reason: String = "",
    val cylinder: CylinderQrEntity? = null,
    val cylinderIdentityId: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val categoryName: String = "",
    val brandCompany: String = "",
    val cylinderSize: String = "",
    val detectedFillStatus: CylinderFillStatus? = null,
    val detectedLocation: CylinderLocationType? = null,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val isAutoOnboardNewQr: Boolean = false
)

data class ProductBatchBreakdownRow(
    val productName: String,
    val brandCompany: String,
    val cylinderSize: String,
    val fullCount: Int,
    val emptyCount: Int
) {
    val totalCount: Int get() = fullCount + emptyCount
}

/**
 * Live summary displayed in the Universal Multi-Cylinder Batch Scanner before SAVE ENTRY.
 */
data class BatchScanSummary(
    val totalScanned: Int = 0,
    val acceptedCount: Int = 0,
    val duplicateCount: Int = 0,
    val invalidCount: Int = 0,
    val pendingCount: Int = 0,
    val acceptedFullCount: Int = 0,
    val acceptedEmptyCount: Int = 0,
    val estimatedEmptyPendingQty: Int = 0,
    val productBreakdown: List<ProductBatchBreakdownRow> = emptyList()
)

/**
 * Staff-wise QR Sticker & Spare QR Allocation summary row.
 */
data class StaffQrAllocationSummary(
    val staffId: Long,
    val staffName: String,
    val totalAllocated: Int,
    val standardAllocated: Int,
    val spareAllocated: Int,
    val usedCount: Int,
    val unusedStandardCount: Int,
    val unusedSpareCount: Int,
    val replacedCount: Int,
    val retiredCount: Int,
    val unusedSpareQrIds: List<String>
)

/**
 * Complete 18-KPI live metrics for the Central QR Management Dashboard (Section 17).
 */
data class CentralQrDashboardMetrics(
    val totalQrGenerated: Int = 0,
    val totalQrPrinted: Int = 0,
    val totalQrAllocatedToStaff: Int = 0,
    val totalUnusedQr: Int = 0,
    val totalSpareQrAvailable: Int = 0,
    val totalAssignedQr: Int = 0,
    val totalReplacedQr: Int = 0,
    val totalRetiredQr: Int = 0,
    val totalActiveCylinders: Int = 0,
    val totalFullCylinders: Int = 0,
    val totalEmptyCylinders: Int = 0,
    val cylindersInStore: Int = 0,
    val cylindersInVehicles: Int = 0,
    val cylindersWithCustomers: Int = 0,
    val cylindersInExternalRefill: Int = 0,
    val jinuPendingRefillCount: Int = 0,
    val customerEmptyPendingTotal: Int = 0,
    val oldEmptyCollectionCount: Int = 0
)

/**
 * Multi-criteria filter for the Central QR Management Dashboard (Section 17).
 */
data class CentralQrDashboardFilter(
    val searchQuery: String = "",
    val staffNameFilter: String = "",
    val categoryFilter: ProductCategory? = null,
    val productIdFilter: Long? = null,
    val brandFilter: String = "",
    val sizeFilter: String = "",
    val fillStatusFilter: CylinderFillStatus? = null,
    val locationFilter: CylinderLocationType? = null,
    val qrStatusFilter: String = "", // ALL, ACTIVE, RETIRED, UNUSED, SPARE
    val fromDate: String = "",
    val toDate: String = ""
)

/**
 * Individual cylinder full drill-down combining identity, all historical QR serials,
 * movement scan logs, QR replacements, and audit events.
 */
data class CylinderFullDrilldown(
    val activeCylinder: CylinderQrEntity,
    val previousQrIds: List<String>,
    val scanLogs: List<CylinderQrScanLogEntity>,
    val replacements: List<QrReplacementHistoryEntity>,
    val auditEvents: List<QrSmartAuditEventEntity>
)

/**
 * All 14 required QR Tracking & Stock Management Reports (Section 20)
 * exportable to PDF and Excel via existing ReportExporter.
 */
enum class SmartQrReportKind(
    val title: String,
    val subtitle: String,
    val filePrefix: String
) {
    QR_GENERATION_AND_PRINTING(
        "QR Generation & Printing Report",
        "Continuous serial ranges, sheet layouts, staff allocations & +2 spares",
        "cagas_qr_generation_printing"
    ),
    STAFF_WISE_QR_ALLOCATION(
        "Staff-Wise QR Allocation Report",
        "Allocated, used, unused, spare, replaced & retired serials per Staff",
        "cagas_staff_qr_allocation"
    ),
    SPARE_QR_USAGE(
        "Spare QR Usage Report",
        "All issued Spare QR stickers, allocation status & usage purpose",
        "cagas_spare_qr_usage"
    ),
    DAMAGED_QR_REPLACEMENT(
        "Damaged QR Replacement Report",
        "Full & Empty cylinder damaged QR replacements with Admin verification audit",
        "cagas_qr_replacement_history"
    ),
    RETIRED_QR_HISTORY(
        "Retired QR History Report",
        "Permanently retired & replaced QR serials blocked from reuse",
        "cagas_retired_qr_history"
    ),
    CYLINDER_MOVEMENT_HISTORY(
        "Cylinder Movement History Report",
        "Complete QR cylinder movement timeline across Store, Vehicle, Customer & Refill",
        "cagas_cylinder_movement_history"
    ),
    STORE_STOCK_QR_AND_MANUAL(
        "Store Stock Report (QR & Manual)",
        "Unified Main Store stock balances plus QR-tracked cylinder counts",
        "cagas_store_stock_qr_manual"
    ),
    VEHICLE_STOCK_REPORT(
        "Vehicle Stock Report",
        "Vehicle-wise Full/Empty stock & QR-tracked cylinders",
        "cagas_vehicle_stock_qr"
    ),
    CUSTOMER_EXCHANGE_REPORT(
        "Customer Exchange Report",
        "Customer Full delivered, Empty returned & pending balance summary",
        "cagas_customer_exchange_qr"
    ),
    CUSTOMER_EMPTY_PENDING_REPORT(
        "Customer Empty Pending Report",
        "Open, partial & cleared Customer Empty Cylinder Pending balances",
        "cagas_customer_empty_pending"
    ),
    JINU_REFILL_REPORT(
        "JINU Refill Report",
        "Empty cylinders issued for Refill, Full returns & pending refill balances",
        "cagas_jinu_refill_report"
    ),
    OLD_EMPTY_COLLECTOR_REPORT(
        "Old Empty Collector Report",
        "Collected Old Empty cylinders, Spare QR registrations & Admin verification status",
        "cagas_old_empty_collector"
    ),
    NEW_OLD_EMPTY_REGISTRATION_REPORT(
        "New Old Empty Cylinder Registration Report",
        "Newly registered Old Empty cylinders created using Staff Spare QRs",
        "cagas_new_old_empty_registrations"
    ),
    ERROR_DUPLICATE_INVALID_SCAN_LOG(
        "Error, Duplicate & Invalid Scan Log Report",
        "Rejected scans, Full/Empty mismatches, retired QR attempts & security audit",
        "cagas_invalid_duplicate_scan_log"
    )
}

/**
 * Per-product automatic Empty Pending calculation line inside C&A SMART EXCHANGE:
 *   Empty Pending = Full Delivered - Empty Returned (never negative).
 * If Empty Returned > Full Delivered for any product, [excessEmptyQty] is > 0 and flagged
 * so Staff must use the separate authorized Empty Collection workflow instead of negative pending.
 */
data class SmartExchangeProductPendingLine(
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandCompany: String,
    val cylinderSize: String,
    val fullDeliveredQty: Int,
    val emptyReturnedQty: Int,
    val emptyPendingQty: Int,
    val excessEmptyQty: Int
)

/**
 * Live complete summary for one C&A SMART EXCHANGE transaction before final SAVE ENTRY.
 */
data class SmartExchangeSummary(
    val fullDeliveredTotal: Int = 0,
    val emptyReturnedTotal: Int = 0,
    val emptyPendingTotal: Int = 0,
    val hasExcessEmptyError: Boolean = false,
    val excessEmptyErrorMessage: String = "",
    val productLines: List<SmartExchangeProductPendingLine> = emptyList(),
    val fullBreakdown: List<ProductBatchBreakdownRow> = emptyList(),
    val emptyBreakdown: List<ProductBatchBreakdownRow> = emptyList()
)

/**
 * Result of scanning an Empty Cylinder QR inside Future Pending Empty Return (Section 8B).
 * Automatically links the scanned cylinder to its open Customer Empty Pending Transaction.
 */
data class SmartExchangePendingReturnScanItem(
    val qrCodeId: String,
    val status: BatchScanStatus,
    val reason: String,
    val cylinder: CylinderQrEntity? = null,
    val pendingRecordId: Long? = null,
    val pendingTransactionId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val brandCompany: String = "",
    val cylinderSize: String = "",
    val originalPendingQty: Int = 0,
    val remainingPendingAfterScan: Int = 0,
    val matchedAutomaticallyByQr: Boolean = false,
    val scannedAtMs: Long = System.currentTimeMillis()
)

/**
 * Canonical status label for Staff Empty Cylinder Pending records (Section 10 & 11).
 */
object QrInventoryAutomationConstants {
    const val STAFF_EMPTY_PENDING_STATUS_LABEL = "SCANNED – EMPTY IN VEHICLE – STORE RECEIVE PENDING"
    const val STORE_RECEIVE_CONFIRMED_LABEL = "STORE RECEIVE CONFIRMED"

    /**
     * Strictly separates Arab Gas vs Emirates Gas (and any other explicit brand)
     * so one brand's empty returns NEVER offset another brand's pending balance (Section 13).
     */
    fun normalizeBrandKey(brandCompany: String, productName: String = ""): String {
        val combined = "${brandCompany.trim()} ${productName.trim()}".lowercase()
        return when {
            "arab" in combined -> "ARAB GAS"
            "emirates" in combined -> "EMIRATES GAS"
            brandCompany.isNotBlank() -> brandCompany.trim().uppercase()
            else -> "STANDARD"
        }
    }

    fun isSameBrand(
        brandA: String,
        productNameA: String,
        brandB: String,
        productNameB: String
    ): Boolean = normalizeBrandKey(brandA, productNameA) == normalizeBrandKey(brandB, productNameB)
}

/**
 * Live 8-bucket automatic stock reconciliation summary (Section 16).
 */
data class AutomatedStockSummary(
    val mainStoreFull: Int = 0,
    val mainStoreEmpty: Int = 0,
    val vehicleFull: Int = 0,
    val vehicleEmpty: Int = 0,
    val customerDeliveredFull: Int = 0,
    val customerEmptyPending: Int = 0,
    val staffEmptyReceivePending: Int = 0,
    val supplierReturnedEmpty: Int = 0
)

/**
 * Result of inline QR generation / replacement for missing or damaged stickers inside Empty Receive (Section 9).
 */
data class InlineQrReplacementBatchResult(
    val isSuccess: Boolean,
    val message: String,
    val generatedQrIds: List<String> = emptyList(),
    val retiredOldQrIds: List<String> = emptyList()
)

/**
 * Pure calculator for C&A SMART EXCHANGE automatic Empty Pending calculation (Section 6 & 13).
 * Strictly groups by (productId, normalizedBrand) so Arab Gas and Emirates Gas NEVER offset each other.
 */
object SmartExchangeCalculator {
    fun computeSummary(
        acceptedFullItems: List<BatchScanItemResult>,
        acceptedEmptyItems: List<BatchScanItemResult>
    ): SmartExchangeSummary {
        fun bucketKey(item: BatchScanItemResult): Pair<Long, String> =
            item.productId to QrInventoryAutomationConstants.normalizeBrandKey(item.brandCompany, item.productName)

        val fullByBucket = acceptedFullItems.groupBy(::bucketKey)
        val emptyByBucket = acceptedEmptyItems.groupBy(::bucketKey)
        val allKeys = (fullByBucket.keys + emptyByBucket.keys).toList()

        val lines = allKeys.map { key ->
            val (prodId, brandKey) = key
            val fList = fullByBucket[key].orEmpty()
            val eList = emptyByBucket[key].orEmpty()
            val sample = fList.firstOrNull() ?: eList.first()
            val fullQty = fList.size
            val emptyQty = eList.size
            val pendingQty = (fullQty - emptyQty).coerceAtLeast(0)
            val excessQty = (emptyQty - fullQty).coerceAtLeast(0)
            SmartExchangeProductPendingLine(
                productId = prodId,
                productName = sample.productName.ifBlank { "Product #$prodId" },
                categoryName = sample.categoryName,
                brandCompany = sample.brandCompany.ifBlank { brandKey },
                cylinderSize = sample.cylinderSize,
                fullDeliveredQty = fullQty,
                emptyReturnedQty = emptyQty,
                emptyPendingQty = pendingQty,
                excessEmptyQty = excessQty
            )
        }.sortedWith(compareBy<SmartExchangeProductPendingLine> { it.productName }.thenBy { it.brandCompany })

        val excessLines = lines.filter { it.excessEmptyQty > 0 }
        val hasExcess = excessLines.isNotEmpty()
        val excessMsg = if (hasExcess) {
            val detail = excessLines.joinToString(", ") {
                "${it.productName} [${it.brandCompany}] (${it.emptyReturnedQty} Empty > ${it.fullDeliveredQty} Full)"
            }
            "Excess or brand-mismatched Empty Cylinders returned: $detail. Arab Gas and Emirates Gas are tracked strictly separately and negative pending is not allowed."
        } else ""

        val fullBreakdown = acceptedFullItems.groupBy {
            Triple(it.productName.ifBlank { "Product" }, it.brandCompany.ifBlank { "Standard" }, it.cylinderSize)
        }.map { (k, list) ->
            ProductBatchBreakdownRow(
                productName = k.first,
                brandCompany = k.second,
                cylinderSize = k.third,
                fullCount = list.size,
                emptyCount = 0
            )
        }.sortedBy { it.productName }

        val emptyBreakdown = acceptedEmptyItems.groupBy {
            Triple(it.productName.ifBlank { "Product" }, it.brandCompany.ifBlank { "Standard" }, it.cylinderSize)
        }.map { (k, list) ->
            ProductBatchBreakdownRow(
                productName = k.first,
                brandCompany = k.second,
                cylinderSize = k.third,
                fullCount = 0,
                emptyCount = list.size
            )
        }.sortedBy { it.productName }

        return SmartExchangeSummary(
            fullDeliveredTotal = acceptedFullItems.size,
            emptyReturnedTotal = acceptedEmptyItems.size,
            emptyPendingTotal = lines.sumOf { it.emptyPendingQty },
            hasExcessEmptyError = hasExcess,
            excessEmptyErrorMessage = excessMsg,
            productLines = lines,
            fullBreakdown = fullBreakdown,
            emptyBreakdown = emptyBreakdown
        )
    }
}
