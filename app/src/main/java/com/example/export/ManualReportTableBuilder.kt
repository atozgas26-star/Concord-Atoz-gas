package com.example.export

import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.ManualComplaintReplacementEntity
import com.example.data.local.ManualCustomerExchangeEntity
import com.example.data.local.ManualCustomerPendingEntity
import com.example.data.local.ManualFinalClosingEntity
import com.example.data.local.ManualPendingClearanceEntity
import com.example.data.local.ManualOldEmptyCollectionEntity
import com.example.data.local.ManualPurchaseEntity
import com.example.data.local.ManualQuarantineStockEntity
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.ManualTripEntity
import com.example.data.local.ManualVehicleComplaintStockEntity
import com.example.data.local.ManualVehicleTransferEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ManualReportTableBuilder {

    fun buildManualEntryAndTripsTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        actorName: String,
        trips: List<ManualTripEntity>,
        transfers: List<ManualVehicleTransferEntity>,
        exchanges: List<ManualCustomerExchangeEntity>,
        dailyAuditLogs: List<DailyManualEntryAuditLogEntity>,
        legacyManualLogs: List<ManualStockAuditLogEntity>
    ): ReportTable {
        val timeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)
        val matchesPeriod: (String) -> Boolean = { d ->
            if (dailyMode) d == date else d.startsWith(yearMonth)
        }
        val filteredTrips = trips.filter { !it.isDeleted && matchesPeriod(it.businessDate) }
        val filteredTransfers = transfers.filter { !it.isDeleted && matchesPeriod(it.businessDate) }
        val filteredExchanges = exchanges.filter { !it.isDeleted && matchesPeriod(it.businessDate) }
        val filteredAudits = dailyAuditLogs.filter { matchesPeriod(it.businessDate) }

        val rows = buildList {
            filteredTrips.forEach { t ->
                add(
                    listOf(
                        "${t.businessDate} (Trip ${t.tripNumber})",
                        t.tripReference,
                        "MANUAL TRIP (${t.createdByRole})",
                        "${t.staffName} / ${t.vehicleName}",
                        "Load:${t.totalFullLoaded}F Unload:${t.totalEmptyReturned}E",
                        t.createdByAdminName,
                        t.remarks.ifBlank { t.saveStatus }
                    )
                )
            }
            filteredTransfers.forEach { tr ->
                add(
                    listOf(
                        tr.businessDate,
                        tr.transferRef,
                        "V2V TRANSFER",
                        "${tr.sourceVehicleName} -> ${tr.destVehicleName}",
                        "${tr.productName}: ${tr.fullQty}F / ${tr.emptyQty}E",
                        tr.createdByAdminName,
                        tr.remarks.ifBlank { "Manual Transfer" }
                    )
                )
            }
            filteredExchanges.forEach { ex ->
                add(
                    listOf(
                        ex.businessDate,
                        ex.exchangeRef,
                        "GAS EXCHANGE",
                        ex.customerName,
                        "In ${ex.receivedProductName}(${ex.receivedQty}) -> Out ${ex.deliveredProductName}(${ex.deliveredQty})",
                        ex.adminName,
                        if (ex.isMismatchConfirmed) "Mismatch Confirmed" else "Matched Exchange"
                    )
                )
            }
            filteredAudits.take(40).forEach { a ->
                add(
                    listOf(
                        timeFmt.format(Date(a.timestampMs)),
                        a.entryKind,
                        a.actionType,
                        a.staffName.ifBlank { "Store" },
                        a.updatedValuesSummary.take(44),
                        a.actorName,
                        a.reason
                    )
                )
            }
            legacyManualLogs.take(20).forEach { l ->
                add(
                    listOf(
                        timeFmt.format(Date(l.timestampMs)),
                        l.eventKind,
                        l.operationType,
                        l.usedByName,
                        "${l.productName} (${l.deltaQuantity})",
                        l.usedByRole,
                        l.reason
                    )
                )
            }
        }

        val periodLabel = if (dailyMode) "Daily ($date)" else "Monthly ($yearMonth)"
        return ReportTable(
            reportTitle = "Manual Trips, Transfers & Audit Report",
            subtitle = "$periodLabel • Trips:${filteredTrips.size} | V2V:${filteredTransfers.size} | Exchanges:${filteredExchanges.size}",
            generatedBy = actorName,
            headers = listOf("Date / Time", "Ref / Kind", "Operation", "Staff / Target", "Qty / Summary", "Admin", "Notes / Reason"),
            rows = rows.ifEmpty {
                listOf(listOf(date, "—", "No Manual Operations", "—", "0", actorName, "No manual entries in period"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${rows.size} Entries",
                "Trips:${filteredTrips.size}",
                "V2V:${filteredTransfers.size}",
                "Load:${filteredTrips.sumOf { it.totalFullLoaded }}F Ret:${filteredTrips.sumOf { it.totalEmptyReturned }}E",
                "",
                ""
            )
        )
    }

    fun buildManualPurchaseReportTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        companyFilter: String?,
        actorName: String,
        purchases: List<ManualPurchaseEntity>
    ): ReportTable {
        val cleanCompany = companyFilter?.trim().orEmpty()
        val filtered = purchases.filter { p ->
            !p.isDeleted &&
                (if (dailyMode) p.businessDate == date else p.businessDate.startsWith(yearMonth)) &&
                (cleanCompany.isEmpty() || p.supplierName.equals(cleanCompany, ignoreCase = true))
        }
        val periodLabel = if (dailyMode) "Daily ($date)" else "Monthly ($yearMonth)"
        val rows = filtered.map { p ->
            listOf(
                p.businessDate,
                p.purchaseRef,
                p.supplierName,
                p.invoiceNumber.ifBlank { "—" },
                "${p.categoryName} - ${p.productName}",
                p.conditionStatus,
                p.quantity.toString(),
                String.format(Locale.US, "%.2f", p.totalAmountAed),
                p.createdByAdminName
            )
        }
        return ReportTable(
            reportTitle = "Manual Purchases Report ($periodLabel)",
            subtitle = "$periodLabel • Manual Ledger Only • Total Qty: ${filtered.sumOf { it.quantity }} • Total AED ${String.format(Locale.US, "%.2f", filtered.sumOf { it.totalAmountAed })}",
            generatedBy = actorName,
            headers = listOf("Date", "Ref #", "Supplier", "Invoice #", "Gas Product", "Status", "Qty", "Total AED", "Admin"),
            rows = rows.ifEmpty {
                listOf(listOf(date, "—", "No Manual Purchases", "—", "—", "—", "0", "0.00", "—"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${filtered.size} Inv",
                "",
                "",
                "Full:${filtered.filter { it.conditionStatus == "FULL" }.sumOf { it.quantity }} / Emp:${filtered.filter { it.conditionStatus == "EMPTY" }.sumOf { it.quantity }}",
                "",
                filtered.sumOf { it.quantity }.toString(),
                String.format(Locale.US, "%.2f", filtered.sumOf { it.totalAmountAed }),
                ""
            )
        )
    }

    fun buildManualPendingFifoReportTable(
        date: String,
        actorName: String,
        vehicleFilterId: Long?,
        pendings: List<ManualCustomerPendingEntity>,
        clearances: List<ManualPendingClearanceEntity>
    ): ReportTable {
        val scopedPendings = pendings.filter { vehicleFilterId == null || it.vehicleId == vehicleFilterId }
        val scopedClearances = clearances.filter {
            it.clearanceType != "BATCH_RECEIPT" && (vehicleFilterId == null || it.vehicleId == vehicleFilterId)
        }

        val rows = buildList {
            scopedPendings.forEach { p ->
                add(
                    listOf(
                        "PENDING",
                        p.businessDate,
                        p.customerName,
                        "${p.staffName} (${p.vehicleName})",
                        p.productName,
                        p.originalQty.toString(),
                        p.clearedQty.toString(),
                        p.remainingQty.toString(),
                        p.status
                    )
                )
            }
            scopedClearances.take(50).forEach { c ->
                add(
                    listOf(
                        "FIFO LOG",
                        c.businessDate,
                        c.customerName,
                        c.staffName,
                        c.productName,
                        "—",
                        c.clearedQty.toString(),
                        if (c.extraEmptyQty > 0) "Extra +${c.extraEmptyQty}" else "0",
                        c.clearanceType
                    )
                )
            }
        }

        val totalRemaining = scopedPendings.sumOf { it.remainingQty }
        val totalCleared = scopedPendings.sumOf { it.clearedQty }
        return ReportTable(
            reportTitle = "Manual Customer Pending & Strict FIFO Report",
            subtitle = "As of $date • Open Pending: $totalRemaining | FIFO Cleared: $totalCleared",
            generatedBy = actorName,
            headers = listOf("Record", "Date", "Customer", "Staff / Vehicle", "Gas Product", "Orig", "Cleared", "Remaining / Extra", "Status"),
            rows = rows.ifEmpty {
                listOf(listOf("PENDING", date, "No Open Pendings", "—", "—", "0", "0", "0", "CLEAR"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${scopedPendings.size} Pend",
                "",
                "",
                "",
                scopedPendings.sumOf { it.originalQty }.toString(),
                totalCleared.toString(),
                totalRemaining.toString(),
                ""
            )
        )
    }

    fun buildManualClosingReportTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        vehicleFilterId: Long?,
        actorName: String,
        closings: List<ManualFinalClosingEntity>
    ): ReportTable {
        val filtered = closings.filter { c ->
            !c.isDeleted &&
                (if (dailyMode) c.businessDate == date else c.businessDate.startsWith(yearMonth)) &&
                (vehicleFilterId == null || c.vehicleId == vehicleFilterId)
        }
        val periodLabel = if (dailyMode) "Daily ($date)" else "Monthly ($yearMonth)"
        val rows = filtered.map { c ->
            listOf(
                c.businessDate,
                c.closingRef,
                "${c.staffName} (${c.vehicleName})",
                "${c.expectedFull}F / ${c.expectedEmpty}E",
                "${c.physicalFull}F / ${c.physicalEmpty}E",
                "${c.shortageFull}F / ${c.shortageEmpty}E",
                "${c.excessFull}F / ${c.excessEmpty}E",
                c.unresolvedPendingCarriedQty.toString(),
                c.carriedForwardNextDate,
                c.correctionReason.ifBlank { c.approvedByAdminName }
            )
        }
        return ReportTable(
            reportTitle = "Night Final Closing Report ($periodLabel)",
            subtitle = "$periodLabel • Approved Closings: ${filtered.size}",
            generatedBy = actorName,
            headers = listOf("Date", "Ref #", "Staff / Vehicle", "Expected", "Physical", "Shortage", "Excess", "Pend.Carried", "Next Date", "Reason / Admin"),
            rows = rows.ifEmpty {
                listOf(listOf(date, "—", "No Final Closings", "0F / 0E", "0F / 0E", "0F / 0E", "0F / 0E", "0", "—", "—"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${filtered.size} Closings",
                "",
                "${filtered.sumOf { it.expectedFull }}F / ${filtered.sumOf { it.expectedEmpty }}E",
                "${filtered.sumOf { it.physicalFull }}F / ${filtered.sumOf { it.physicalEmpty }}E",
                "${filtered.sumOf { it.shortageFull }}F / ${filtered.sumOf { it.shortageEmpty }}E",
                "${filtered.sumOf { it.excessFull }}F / ${filtered.sumOf { it.excessEmpty }}E",
                filtered.sumOf { it.unresolvedPendingCarriedQty }.toString(),
                "",
                ""
            )
        )
    }

    fun buildManualQuarantineReportTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        actorName: String,
        quarantineRows: List<ManualQuarantineStockEntity>,
        complaints: List<ManualComplaintReplacementEntity>
    ): ReportTable {
        val filteredComplaints = complaints.filter { c ->
            !c.isDeleted && (if (dailyMode) c.businessDate == date else c.businessDate.startsWith(yearMonth))
        }
        val rows = buildList {
            quarantineRows.filter { it.quantity > 0 }.forEach { q ->
                add(
                    listOf(
                        "STOCK BUCKET",
                        date,
                        q.bucket,
                        "${q.categoryName} - ${q.productName}",
                        q.quantity.toString(),
                        "—",
                        "Isolated (Excluded from Store Empty)"
                    )
                )
            }
            filteredComplaints.forEach { c ->
                add(
                    listOf(
                        c.complaintRef,
                        c.businessDate,
                        c.quarantineBucket,
                        "${c.customerName}: ${c.returnedProductName}",
                        c.returnedQty.toString(),
                        if (c.replacementQty > 0) "${c.replacementProductName} × ${c.replacementQty}" else "Pending",
                        c.complaintReason
                    )
                )
            }
        }
        return ReportTable(
            reportTitle = "Complaint, Quarantine & Damaged Cylinder Report",
            subtitle = "As of $date • Total Isolated Quarantine Qty: ${quarantineRows.sumOf { it.quantity }}",
            generatedBy = actorName,
            headers = listOf("Bucket / Ref", "Date", "Quarantine Type", "Product / Customer", "Defective Qty", "Replacement", "Defect Reason"),
            rows = rows.ifEmpty {
                listOf(listOf("STOCK BUCKET", date, "COMPLAINT", "No Defective Cylinders", "0", "—", "Clean Store"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${filteredComplaints.size} Cases",
                "",
                "",
                quarantineRows.sumOf { it.quantity }.toString(),
                filteredComplaints.sumOf { it.replacementQty }.toString(),
                ""
            )
        )
    }

    fun buildStaffTripReportTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        vehicleFilterId: Long?,
        actorName: String,
        trips: List<ManualTripEntity>
    ): ReportTable {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val filtered = trips.filter { t ->
            !t.isDeleted &&
                (if (dailyMode) t.businessDate == date else t.businessDate.startsWith(yearMonth)) &&
                (vehicleFilterId == null || t.vehicleId == vehicleFilterId)
        }.sortedWith(compareBy<ManualTripEntity> { it.staffName }.thenBy { it.businessDate }.thenBy { it.tripNumber })

        val periodLabel = if (dailyMode) "Daily ($date)" else "Monthly ($yearMonth)"
        val rows = filtered.map { t ->
            listOf(
                t.businessDate,
                "Trip ${t.tripNumber}",
                timeFmt.format(Date(t.createdAtMs)),
                t.staffName,
                t.vehicleName,
                t.totalEmptyReturned.toString(),
                t.totalFullLoaded.toString(),
                t.createdByRole,
                t.saveStatus
            )
        }
        return ReportTable(
            reportTitle = "Staff-wise Manual Trip Report ($periodLabel)",
            subtitle = "$periodLabel • Trips: ${filtered.size} • Total Loaded: ${filtered.sumOf { it.totalFullLoaded }} Full • Unloaded: ${filtered.sumOf { it.totalEmptyReturned }} Empty",
            generatedBy = actorName,
            headers = listOf("Date", "Trip #", "Time", "Staff", "Vehicle", "Empty Unloaded", "Full Loaded", "Entered By", "Status"),
            rows = rows.ifEmpty {
                listOf(listOf(date, "—", "—", "No Staff Trips", "—", "0", "0", "—", "—"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${filtered.size} Trips",
                "",
                "${filtered.map { it.staffId }.distinct().size} Staff",
                "${filtered.map { it.vehicleId }.distinct().size} Veh",
                filtered.sumOf { it.totalEmptyReturned }.toString(),
                filtered.sumOf { it.totalFullLoaded }.toString(),
                "",
                ""
            )
        )
    }

    fun buildDailyEmptyCollectionReportTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        vehicleFilterId: Long?,
        actorName: String,
        collections: List<ManualOldEmptyCollectionEntity>
    ): ReportTable {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val filtered = collections.filter { c ->
            !c.isDeleted &&
                (if (dailyMode) c.businessDate == date else c.businessDate.startsWith(yearMonth)) &&
                (vehicleFilterId == null || c.vehicleId == vehicleFilterId)
        }
        val periodLabel = if (dailyMode) "Daily ($date)" else "Monthly ($yearMonth)"
        val rows = filtered.map { c ->
            listOf(
                c.businessDate,
                timeFmt.format(Date(c.createdAtMs)),
                c.collectionRef,
                c.staffName,
                c.vehicleName,
                c.categoryName,
                c.productName,
                c.quantity.toString(),
                c.customerName.ifBlank { "—" }
            )
        }
        return ReportTable(
            reportTitle = "Daily Old Empty Collection Report ($periodLabel)",
            subtitle = "$periodLabel • Posted to Vehicle Empty First • Total Collected: ${filtered.sumOf { it.quantity }}",
            generatedBy = actorName,
            headers = listOf("Date", "Time", "Ref #", "Staff", "Vehicle", "Category", "Product", "Empty Qty", "Customer"),
            rows = rows.ifEmpty {
                listOf(listOf(date, "—", "—", "No Empty Collections", "—", "—", "—", "0", "—"))
            },
            footerTotals = listOf(
                "TOTAL",
                "",
                "${filtered.size} Entries",
                "${filtered.map { it.staffId }.distinct().size} Staff",
                "${filtered.map { it.vehicleId }.distinct().size} Veh",
                "",
                "",
                filtered.sumOf { it.quantity }.toString(),
                ""
            )
        )
    }

    fun buildCrossCategoryExchangeReportTable(
        date: String,
        yearMonth: String,
        dailyMode: Boolean,
        vehicleFilterId: Long?,
        actorName: String,
        exchanges: List<ManualCustomerExchangeEntity>
    ): ReportTable {
        val filtered = exchanges.filter { ex ->
            !ex.isDeleted &&
                (if (dailyMode) ex.businessDate == date else ex.businessDate.startsWith(yearMonth)) &&
                (vehicleFilterId == null || ex.vehicleId == vehicleFilterId)
        }
        val periodLabel = if (dailyMode) "Daily ($date)" else "Monthly ($yearMonth)"
        val rows = filtered.map { ex ->
            listOf(
                ex.businessDate,
                ex.exchangeRef,
                ex.staffName.ifBlank { ex.adminName },
                ex.vehicleName.ifBlank { ex.exchangeScope },
                ex.customerName,
                "${ex.deliveredProductName} (${ex.deliveredStatus}) × ${ex.deliveredQty}",
                "${ex.receivedProductName} (${ex.receivedStatus}) × ${ex.receivedQty}",
                ex.approvalStatus
            )
        }
        return ReportTable(
            reportTitle = "Cross-Category Full-to-Empty Exchange Report ($periodLabel)",
            subtitle = "$periodLabel • Total Exchanges: ${filtered.size} • Full Given: ${filtered.sumOf { it.deliveredQty }} • Empty Received: ${filtered.sumOf { it.receivedQty }}",
            generatedBy = actorName,
            headers = listOf("Date", "Ref #", "Staff", "Vehicle / Scope", "Customer", "Full Given Out", "Empty Received In", "Status"),
            rows = rows.ifEmpty {
                listOf(listOf(date, "—", "—", "—", "No Cross-Category Exchanges", "0", "0", "—"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${filtered.size} Exch",
                "",
                "",
                "",
                filtered.sumOf { it.deliveredQty }.toString(),
                filtered.sumOf { it.receivedQty }.toString(),
                ""
            )
        )
    }

    fun buildComplaintPendingReportTable(
        date: String,
        actorName: String,
        vehicleFilterId: Long?,
        vehicleComplaintStock: List<ManualVehicleComplaintStockEntity>,
        complaints: List<ManualComplaintReplacementEntity>
    ): ReportTable {
        val pendingVehicleBuckets = vehicleComplaintStock.filter { b ->
            b.quantity > 0 && (vehicleFilterId == null || b.vehicleId == vehicleFilterId)
        }
        val pendingCases = complaints.filter { c ->
            !c.isDeleted && !c.receivedAtStore && (vehicleFilterId == null || c.vehicleId == vehicleFilterId)
        }
        val rows = buildList {
            pendingVehicleBuckets.forEach { b ->
                add(
                    listOf(
                        "VEHICLE STOCK",
                        date,
                        b.staffName,
                        b.vehicleName,
                        "${b.categoryName} - ${b.productName}",
                        b.quantity.toString(),
                        "Awaiting Store Replacement",
                        "PENDING_AT_VEHICLE"
                    )
                )
            }
            pendingCases.forEach { c ->
                add(
                    listOf(
                        c.complaintRef,
                        c.businessDate,
                        c.staffName.ifBlank { c.createdByAdminName },
                        c.vehicleName.ifBlank { "Store" },
                        "${c.customerName}: ${c.returnedProductName}",
                        c.returnedQty.toString(),
                        c.complaintReason,
                        c.fulfillmentStatus
                    )
                )
            }
        }
        val totalPendingVehQty = pendingVehicleBuckets.sumOf { it.quantity }
        return ReportTable(
            reportTitle = "Complaint Cylinder Pending Report (Vehicle → Store)",
            subtitle = "As of $date • Pending Vehicle Complaint Cylinders: $totalPendingVehQty • Open Cases: ${pendingCases.size}",
            generatedBy = actorName,
            headers = listOf("Type / Ref", "Date", "Staff", "Vehicle", "Product / Customer", "Pending Qty", "Reason", "Status"),
            rows = rows.ifEmpty {
                listOf(listOf("VEHICLE STOCK", date, "—", "—", "No Pending Complaint Cylinders", "0", "—", "CLEAR"))
            },
            footerTotals = listOf(
                "TOTAL",
                "${pendingCases.size} Pending",
                "",
                "",
                "",
                totalPendingVehQty.toString(),
                "",
                ""
            )
        )
    }
}
