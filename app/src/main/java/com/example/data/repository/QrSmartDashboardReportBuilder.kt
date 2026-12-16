package com.example.data.repository

import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.model.CentralQrDashboardFilter
import com.example.data.model.CentralQrDashboardMetrics
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderFullDrilldown
import com.example.data.model.CylinderLocationType
import com.example.data.model.QrStickerStatus
import com.example.data.model.SmartQrReportKind
import com.example.data.model.StockCalculator
import com.example.export.ReportTable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Computes Central QR Management Dashboard KPIs (all 18 metrics), multi-criteria filters,
 * full individual cylinder drill-down (across QR replacements), and all 14 PDF/Excel reports.
 */
class QrSmartDashboardReportBuilder(
    private val db: ConcordDatabase,
    private val smartCoordinator: QrSmartWorkflowCoordinator
) {
    private val qrSerialDao = db.qrSerialDao()
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()
    private val smartDao = db.qrSmartDao()
    private val invalidAlertDao = db.invalidQrScanAlertDao()
    private val productDao = db.productDao()
    private val vehicleDao = db.vehicleDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()

    suspend fun computeCentralDashboardMetrics(): CentralQrDashboardMetrics {
        val state = qrSerialDao.getSerialStateOnce()
        val stickers = qrSerialDao.getAllStickersOnce()
        val allCylinders = cylinderDao.getAllOnce()
        val activeCylinders = allCylinders.filter { it.isActive }
        val replacements = smartDao.getAllReplacementsOnce()
        val jinuOrders = smartDao.getAllJinuRefillsOnce()
        val pendingEmpty = smartDao.getAllCustomerEmptyPendingOnce()
        val oldEmpty = smartDao.getAllOldEmptyCollectionsOnce()

        return CentralQrDashboardMetrics(
            totalQrGenerated = maxOf(state?.totalGenerated ?: 0, stickers.size),
            totalQrPrinted = state?.totalPrinted ?: 0,
            totalQrAllocatedToStaff = stickers.count { it.allocatedToStaffId != null },
            totalUnusedQr = stickers.count { it.status == QrStickerStatus.UNUSED.name },
            totalSpareQrAvailable = stickers.count { it.isSpareSticker && it.status == QrStickerStatus.UNUSED.name },
            totalAssignedQr = stickers.count { it.status == QrStickerStatus.ASSIGNED.name },
            totalReplacedQr = replacements.count { it.status == "COMPLETED" },
            totalRetiredQr = stickers.count { it.status == QrStickerStatus.RETIRED.name } +
                allCylinders.count { !it.isActive && it.replacedByQrCodeId.isNotBlank() && stickers.none { s -> s.qrCodeId.equals(it.qrCodeId, true) } },
            totalActiveCylinders = activeCylinders.size,
            totalFullCylinders = activeCylinders.count { it.fillStatus == CylinderFillStatus.FULL },
            totalEmptyCylinders = activeCylinders.count { it.fillStatus == CylinderFillStatus.EMPTY },
            cylindersInStore = activeCylinders.count { it.locationType == CylinderLocationType.MAIN_STORE },
            cylindersInVehicles = activeCylinders.count { it.locationType == CylinderLocationType.VEHICLE },
            cylindersWithCustomers = activeCylinders.count { it.locationType == CylinderLocationType.CUSTOMER },
            cylindersInExternalRefill = activeCylinders.count { it.locationType == CylinderLocationType.REFILL_PLANT },
            jinuPendingRefillCount = jinuOrders.count { it.status == "SENT_FOR_REFILL" },
            customerEmptyPendingTotal = pendingEmpty.filter { it.status != "CLEARED" }.sumOf { it.emptyPendingQty },
            oldEmptyCollectionCount = oldEmpty.count { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" }
        )
    }

    fun filterCylinders(
        allCylinders: List<CylinderQrEntity>,
        filter: CentralQrDashboardFilter
    ): List<CylinderQrEntity> = Companion.filterCylinders(allCylinders, filter)

    /**
     * Loads complete individual cylinder drill-down across ALL historical QR IDs linked to the
     * same physical cylinder identity (so damaged QR replacements preserve 100% of past history!).
     */
    suspend fun loadCylinderFullDrilldown(rawQrCodeId: String): CylinderFullDrilldown? {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val initial = cylinderDao.getByQrCodeId(qrId) ?: return null
        val identityId = initial.effectiveCylinderId
        val lineage = cylinderDao.getByIdentityIdOnce(identityId)
        val active = lineage.firstOrNull { it.isActive } ?: initial
        val allLinkedQrs = (lineage.map { it.qrCodeId } + qrId).map { it.uppercase(Locale.US) }.distinct()
        val previousQrs = lineage.filter { !it.isActive }.map { it.qrCodeId }
        val scanLogs = if (allLinkedQrs.isNotEmpty()) scanLogDao.getHistoryForQrSetOnce(allLinkedQrs) else emptyList()
        val replacements = smartDao.getReplacementsForCylinderOnce(identityId, active.qrCodeId)
        val auditEvents = smartDao.getAuditEventsForCylinderOnce(identityId, active.qrCodeId)
        return CylinderFullDrilldown(
            activeCylinder = active,
            previousQrIds = previousQrs,
            scanLogs = scanLogs,
            replacements = replacements,
            auditEvents = auditEvents
        )
    }

    /**
     * Builds any of the 14 required Section 20 Reports ready for PDF or Excel (.xlsx) export.
     */
    suspend fun buildSmartQrReportTable(
        kind: SmartQrReportKind,
        generatedBy: String,
        businessDate: String
    ): ReportTable {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun fmtTs(ms: Long): String = if (ms > 0L) dateFmt.format(Date(ms)) else "-"

        return when (kind) {
            SmartQrReportKind.QR_GENERATION_AND_PRINTING -> {
                val batches = qrSerialDao.getBatchesOnce()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Continuous Global QR Serials & A4 Sheets",
                    generatedBy = generatedBy,
                    headers = listOf("Batch Code", "Range", "Qty", "Spares", "Allocated Staff", "Layout", "Admin", "Date"),
                    rows = batches.map { b ->
                        listOf(
                            b.batchCode,
                            "${b.startQrId} – ${b.endQrId}",
                            b.quantity.toString(),
                            b.spareCountIncluded.toString(),
                            b.allocatedToStaffName.ifBlank { "General Pool" },
                            "${b.pageSize} (${b.stickerWidthMm.toInt()}×${b.stickerHeightMm.toInt()}mm)",
                            b.createdByAdminName,
                            fmtTs(b.createdAtMs)
                        )
                    }
                )
            }

            SmartQrReportKind.STAFF_WISE_QR_ALLOCATION -> {
                val summaries = smartCoordinator.computeStaffQrAllocationSummaries()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Staff-Wise QR & Spare Sticker Inventory",
                    generatedBy = generatedBy,
                    headers = listOf("Staff", "Total Alloc", "Standard", "Spares", "Used", "Unused Std", "Unused Spare", "Replaced", "Retired"),
                    rows = summaries.map { s ->
                        listOf(
                            s.staffName,
                            s.totalAllocated.toString(),
                            s.standardAllocated.toString(),
                            s.spareAllocated.toString(),
                            s.usedCount.toString(),
                            s.unusedStandardCount.toString(),
                            s.unusedSpareCount.toString(),
                            s.replacedCount.toString(),
                            s.retiredCount.toString()
                        )
                    }
                )
            }

            SmartQrReportKind.SPARE_QR_USAGE -> {
                val spares = qrSerialDao.getAllStickersOnce().filter { it.isSpareSticker }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Extra +2 Spare QR Tracking & Usage",
                    generatedBy = generatedBy,
                    headers = listOf("QR Serial", "Batch", "Allocated Staff", "Status", "Assigned Product", "Updated"),
                    rows = spares.map { s ->
                        listOf(
                            s.qrCodeId,
                            s.batchCode,
                            s.allocatedToStaffName.ifBlank { "-" },
                            s.status,
                            s.assignedProductName.ifBlank { "-" },
                            fmtTs(s.updatedAtMs)
                        )
                    }
                )
            }

            SmartQrReportKind.DAMAGED_QR_REPLACEMENT -> {
                val reps = smartDao.getAllReplacementsOnce()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Full & Empty Cylinder QR Replacements (Zero Stock Change)",
                    generatedBy = generatedBy,
                    headers = listOf("Code", "Cylinder ID", "Old QR", "New QR", "Product", "Fill", "Staff", "Verified By", "Status", "Date"),
                    rows = reps.map { r ->
                        listOf(
                            r.replacementCode,
                            r.cylinderIdentityId,
                            r.oldQrCodeId,
                            r.newQrCodeId,
                            "${r.productName} (${r.brandCompany})",
                            r.fillStatus,
                            r.staffName,
                            r.verifiedByAdminName.ifBlank { "-" },
                            r.status,
                            fmtTs(r.timestampMs)
                        )
                    }
                )
            }

            SmartQrReportKind.RETIRED_QR_HISTORY -> {
                val retiredStickers = qrSerialDao.getAllStickersOnce().filter { it.status == QrStickerStatus.RETIRED.name }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Permanently Retired & Replaced QR Serials",
                    generatedBy = generatedBy,
                    headers = listOf("Retired QR", "Replaced By", "Staff Pool", "Product", "Reason", "Retired At"),
                    rows = retiredStickers.map { s ->
                        listOf(
                            s.qrCodeId,
                            s.replacedByQrId.ifBlank { "-" },
                            s.allocatedToStaffName.ifBlank { "-" },
                            s.assignedProductName.ifBlank { "-" },
                            s.retiredReason.ifBlank { "Retired" },
                            fmtTs(s.updatedAtMs)
                        )
                    }
                )
            }

            SmartQrReportKind.CYLINDER_MOVEMENT_HISTORY -> {
                val logs = scanLogDao.getHistoryForQrSetOnce(
                    cylinderDao.getAllOnce().map { it.qrCodeId.uppercase(Locale.US) }.ifEmpty { listOf("NONE") }
                ).take(300)
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Individual Cylinder Movement & Custody Audit",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "QR ID", "Product", "Operation", "Before", "After", "Actor", "Counterparty"),
                    rows = logs.map { l ->
                        listOf(
                            l.businessDate,
                            l.qrCodeId,
                            l.productName,
                            l.operationTitle,
                            l.beforeStatus,
                            l.afterStatus,
                            l.actorName,
                            l.counterpartyName.ifBlank { "-" }
                        )
                    }
                )
            }

            SmartQrReportKind.STORE_STOCK_QR_AND_MANUAL -> {
                val products = productDao.getAllProductsOnce().filter { it.isActive }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val activeStoreQrs = cylinderDao.getAllOnce().filter { it.isActive && it.locationType == CylinderLocationType.MAIN_STORE }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • QR Mode Store Stock as of $businessDate",
                    generatedBy = generatedBy,
                    headers = listOf("Product", "Category", "Size", "Store Full", "Store Empty", "QR Full @ Store", "QR Empty @ Store"),
                    rows = products.map { p ->
                        val (sf, se) = StockCalculator.currentStoreBalance(p.id, openings, txs)
                        val qrF = activeStoreQrs.count { it.productId == p.id && it.fillStatus == CylinderFillStatus.FULL }
                        val qrE = activeStoreQrs.count { it.productId == p.id && it.fillStatus == CylinderFillStatus.EMPTY }
                        listOf(p.name, p.category.displayName, p.cylinderSizeKg.ifBlank { "-" }, sf.toString(), se.toString(), qrF.toString(), qrE.toString())
                    }
                )
            }

            SmartQrReportKind.VEHICLE_STOCK_REPORT -> {
                val vehicles = vehicleDao.getAllVehiclesOnce().filter { it.isActive }
                val products = productDao.getAllProductsOnce().filter { it.isActive }
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val vehQrs = cylinderDao.getAllOnce().filter { it.isActive && it.locationType == CylinderLocationType.VEHICLE }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • QR Mode Vehicle Stock & Active QR Cylinders",
                    generatedBy = generatedBy,
                    headers = listOf("Vehicle", "Total Full", "Total Empty", "QR Full Onboard", "QR Empty Onboard"),
                    rows = vehicles.map { v ->
                        var tf = 0
                        var te = 0
                        products.forEach { p ->
                            val (vf, ve) = StockCalculator.currentVehicleBalance(v.id, p.id, openings, txs)
                            tf += vf
                            te += ve
                        }
                        val qf = vehQrs.count { it.vehicleId == v.id && it.fillStatus == CylinderFillStatus.FULL }
                        val qe = vehQrs.count { it.vehicleId == v.id && it.fillStatus == CylinderFillStatus.EMPTY }
                        listOf(v.name, tf.toString(), te.toString(), qf.toString(), qe.toString())
                    }
                )
            }

            SmartQrReportKind.CUSTOMER_EXCHANGE_REPORT -> {
                val records = smartDao.getAllCustomerEmptyPendingOnce()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • QR Customer Cylinder Exchanges",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "Customer", "Product", "Brand", "Full Deliv", "Empty Recd", "Pending", "Staff", "Status"),
                    rows = records.map { r ->
                        listOf(
                            r.businessDate,
                            r.customerName,
                            r.productName,
                            r.brandCompany,
                            r.fullDeliveredQty.toString(),
                            r.emptyReceivedQty.toString(),
                            r.emptyPendingQty.toString(),
                            r.staffName,
                            r.status
                        )
                    }
                )
            }

            SmartQrReportKind.CUSTOMER_EMPTY_PENDING_REPORT -> {
                val open = smartDao.getAllCustomerEmptyPendingOnce().filter { it.status != "CLEARED" }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Open Customer Empty Pending Balances (Excluded from Store Stock)",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "Customer", "Phone", "Product", "Delivered", "Returned", "Pending Qty", "Staff", "Status"),
                    rows = open.map { r ->
                        listOf(
                            r.businessDate,
                            r.customerName,
                            r.customerPhone.ifBlank { "-" },
                            "${r.productName} (${r.brandCompany})",
                            r.fullDeliveredQty.toString(),
                            r.emptyReceivedQty.toString(),
                            r.emptyPendingQty.toString(),
                            r.staffName,
                            r.status
                        )
                    }
                )
            }

            SmartQrReportKind.JINU_REFILL_REPORT -> {
                val refills = smartDao.getAllJinuRefillsOnce()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • JINU Refilling Issued, Pending & Returned Full",
                    generatedBy = generatedBy,
                    headers = listOf("Batch", "QR ID", "Product", "Plant", "Issued By", "Issued Date", "Returned At", "Status"),
                    rows = refills.map { r ->
                        listOf(
                            r.refillBatchCode,
                            r.qrCodeId,
                            "${r.productName} (${r.brandCompany})",
                            r.supplierPlantName,
                            r.staffName,
                            r.businessDate,
                            fmtTs(r.returnedAtMs),
                            r.status
                        )
                    }
                )
            }

            SmartQrReportKind.OLD_EMPTY_COLLECTOR_REPORT -> {
                val old = smartDao.getAllOldEmptyCollectionsOnce()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Old Empty Collector (Held Separate from Usable Store Stock)",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "QR ID", "Product", "Brand", "Type", "Staff", "Verification", "Processed By"),
                    rows = old.map { o ->
                        listOf(
                            o.businessDate,
                            o.qrCodeId,
                            o.productName,
                            o.brandCompany,
                            o.registrationType,
                            o.staffName,
                            o.verificationStatus,
                            o.processedByAdminName.ifBlank { "-" }
                        )
                    }
                )
            }

            SmartQrReportKind.NEW_OLD_EMPTY_REGISTRATION_REPORT -> {
                val newRegs = smartDao.getAllOldEmptyCollectionsOnce()
                    .filter { it.registrationType == "NEW_SPARE_QR_REGISTRATION" }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Newly Registered Old Empty Cylinders Using Staff Spare QRs",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "Spare QR", "Product", "Category", "Brand", "Size", "Staff", "Status"),
                    rows = newRegs.map { o ->
                        listOf(
                            o.businessDate,
                            o.qrCodeId,
                            o.productName,
                            o.categoryName,
                            o.brandCompany,
                            o.cylinderSize,
                            o.staffName,
                            o.verificationStatus
                        )
                    }
                )
            }

            SmartQrReportKind.ERROR_DUPLICATE_INVALID_SCAN_LOG -> {
                val alerts = invalidAlertDao.getAllOnce()
                val rejectedEvents = smartDao.getAllAuditEventsOnce().filter { it.eventType == "SCAN_REJECTED" }
                val rows = mutableListOf<List<String>>()
                alerts.forEach { a ->
                    rows += listOf(fmtTs(a.timestampMs), a.qrCodeId, a.staffName, a.scanAttemptType, "${a.expectedStatus} vs ${a.actualStatus}", a.resultSummary)
                }
                rejectedEvents.forEach { e ->
                    rows += listOf(fmtTs(e.timestampMs), e.activeQrCodeId, e.actorName, e.eventType, e.details, "Rejected – No Stock Change")
                }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "C&A GAS • Invalid, Duplicate & Retired QR Scan Security Audit",
                    generatedBy = generatedBy,
                    headers = listOf("Timestamp", "QR ID", "Actor", "Event", "Reason / Details", "Result"),
                    rows = rows
                )
            }
        }
    }

    companion object {
        fun filterCylinders(
            allCylinders: List<CylinderQrEntity>,
            filter: CentralQrDashboardFilter
        ): List<CylinderQrEntity> {
            val q = filter.searchQuery.trim().lowercase(Locale.US)
            val brandQ = filter.brandFilter.trim().lowercase(Locale.US)
            val sizeQ = filter.sizeFilter.trim().lowercase(Locale.US)
            val staffQ = filter.staffNameFilter.trim().lowercase(Locale.US)
            return allCylinders.filter { cyl ->
                val matchesStatus = when (filter.qrStatusFilter.uppercase(Locale.US)) {
                    "ACTIVE", "" -> cyl.isActive
                    "RETIRED" -> !cyl.isActive
                    else -> true
                }
                val matchesSearch = q.isBlank() ||
                    cyl.qrCodeId.lowercase(Locale.US).contains(q) ||
                    cyl.effectiveCylinderId.lowercase(Locale.US).contains(q) ||
                    cyl.productName.lowercase(Locale.US).contains(q) ||
                    cyl.companyName.lowercase(Locale.US).contains(q) ||
                    cyl.customerName.lowercase(Locale.US).contains(q) ||
                    cyl.vehicleName.lowercase(Locale.US).contains(q)
                val matchesCategory = filter.categoryFilter == null || cyl.gasCategory == filter.categoryFilter
                val matchesProduct = filter.productIdFilter == null || cyl.productId == filter.productIdFilter
                val matchesBrand = brandQ.isBlank() || cyl.companyName.lowercase(Locale.US).contains(brandQ)
                val matchesSize = sizeQ.isBlank() || cyl.cylinderSize.lowercase(Locale.US).contains(sizeQ)
                val matchesFill = filter.fillStatusFilter == null || cyl.fillStatus == filter.fillStatusFilter
                val matchesLoc = filter.locationFilter == null || cyl.locationType == filter.locationFilter
                val matchesStaff = staffQ.isBlank() ||
                    cyl.vehicleName.lowercase(Locale.US).contains(staffQ) ||
                    cyl.lastOperationSummary.lowercase(Locale.US).contains(staffQ)
                matchesStatus && matchesSearch && matchesCategory && matchesProduct &&
                    matchesBrand && matchesSize && matchesFill && matchesLoc && matchesStaff
            }
        }
    }
}
