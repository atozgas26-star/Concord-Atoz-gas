package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.JinuRefillOrderEntity
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.QrSerialBatchEntity
import com.example.data.local.QrSerialStateEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.QrStickerItemEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.BatchScanSummary
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.InlineQrReplacementBatchResult
import com.example.data.model.NotificationCategory
import com.example.data.model.OperationResult
import com.example.data.model.PendingEmptyReturnStatus
import com.example.data.model.ProductBatchBreakdownRow
import com.example.data.model.QrInventoryAutomationConstants
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.QrStickerStatus
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.StaffQrAllocationSummary
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Coordinates the C&A GAS Complete QR Smart Scanner, Cylinder Tracking & Stock Management Update:
 * - Global continuous QR serial sequence + Staff-wise A4 allocation with automatic +2 extra Spare QRs
 * - Universal multi-cylinder batch QR validation & atomic all-or-nothing SAVE ENTRY
 * - Damaged QR sticker replacement for BOTH Full & Empty cylinders (readable or unreadable + Admin verification)
 * - Dedicated JINU – REFILLING workflow (Empty out for Refill, Full return, duplicate/unissued guards)
 * - Customer Cylinder Exchange + Customer Empty Cylinder Pending Tracker & partial/complete Pending Return
 * - Dedicated OLD EMPTY COLLECTOR + New Old Empty Cylinder Registration via Staff's unused Spare QR
 * - Complete immutable audit trail
 */
class QrSmartWorkflowCoordinator(
    private val db: ConcordDatabase,
    private val inventoryRepository: InventoryRepository,
    private val qrMasterCoordinator: QrMasterWorkflowCoordinator
) {
    private val qrSerialDao = db.qrSerialDao()
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()
    private val smartDao = db.qrSmartDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val productDao = db.productDao()
    private val vehicleDao = db.vehicleDao()
    private val userDao = db.userDao()
    private val notificationDao = db.appNotificationDao()
    private val pendingEmptyDao = db.pendingEmptyReturnDao()

    val replacementsFlow: Flow<List<QrReplacementHistoryEntity>> = smartDao.observeAllReplacements()
    val pendingReplacementsFlow: Flow<List<QrReplacementHistoryEntity>> = smartDao.observePendingReplacements()
    val jinuRefillOrdersFlow: Flow<List<JinuRefillOrderEntity>> = smartDao.observeAllJinuRefills()
    val pendingJinuRefillsFlow: Flow<List<JinuRefillOrderEntity>> = smartDao.observePendingJinuRefills()
    val customerEmptyPendingFlow: Flow<List<CustomerEmptyPendingRecordEntity>> = smartDao.observeAllCustomerEmptyPending()
    val oldEmptyCollectionsFlow: Flow<List<OldEmptyCollectionEntity>> = smartDao.observeAllOldEmptyCollections()
    val auditEventsFlow: Flow<List<QrSmartAuditEventEntity>> = smartDao.observeRecentAuditEvents()
    val allCylindersIncludingRetiredFlow: Flow<List<CylinderQrEntity>> = cylinderDao.observeAllCylindersIncludingRetired()

    companion object {
        const val EXTRA_SPARE_QR_COUNT_PER_ALLOCATION = 2

        fun canAccessJinuRefilling(user: UserAccountEntity): Boolean =
            canAccessJinuRefilling(user.role, user.displayName.ifBlank { user.username })

        fun canAccessJinuRefilling(role: UserRole, displayName: String): Boolean {
            if (role == UserRole.ADMIN) return true
            if (role.isReadOnlyRole) return true // View-only access for Owner & Supervisor
            return role == UserRole.STAFF && displayName.contains("jinu", ignoreCase = true)
        }

        fun canExecuteJinuRefillingWrite(user: UserAccountEntity): Boolean =
            canExecuteJinuRefillingWrite(user.role, user.displayName.ifBlank { user.username })

        fun canExecuteJinuRefillingWrite(role: UserRole, displayName: String): Boolean {
            if (role == UserRole.ADMIN) return true
            return role == UserRole.STAFF && displayName.contains("jinu", ignoreCase = true)
        }

        fun summarizeBatch(
            items: List<BatchScanItemResult>,
            workflow: SmartQrBatchWorkflow
        ): BatchScanSummary {
            val accepted = items.filter { it.status == BatchScanStatus.ACCEPTED }
            val acceptedFull = accepted.count { it.detectedFillStatus == CylinderFillStatus.FULL }
            val acceptedEmpty = accepted.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
            val estPending = if (workflow == SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE) {
                (acceptedFull - acceptedEmpty).coerceAtLeast(0)
            } else 0
            val breakdown = accepted
                .groupBy { Triple(it.productName, it.brandCompany.ifBlank { "C&A GAS" }, it.cylinderSize) }
                .map { (key, list) ->
                    ProductBatchBreakdownRow(
                        productName = key.first.ifBlank { "Unknown Product" },
                        brandCompany = key.second,
                        cylinderSize = key.third,
                        fullCount = list.count { it.detectedFillStatus == CylinderFillStatus.FULL },
                        emptyCount = list.count { it.detectedFillStatus == CylinderFillStatus.EMPTY }
                    )
                }
                .sortedBy { it.productName }
            return BatchScanSummary(
                totalScanned = items.size,
                acceptedCount = accepted.size,
                duplicateCount = items.count { it.status == BatchScanStatus.DUPLICATE },
                invalidCount = items.count { it.status == BatchScanStatus.INVALID },
                pendingCount = items.count { it.status == BatchScanStatus.PENDING_REGISTRATION },
                acceptedFullCount = acceptedFull,
                acceptedEmptyCount = acceptedEmpty,
                estimatedEmptyPendingQty = estPending,
                productBreakdown = breakdown
            )
        }
    }

    // =========================================================================
    // 1. GLOBAL CONTINUOUS SERIAL + A4 STAFF-WISE QR ALLOCATION (+2 SPARES)
    // =========================================================================

    data class StaffQrAllocationBatchResult(
        val batch: QrSerialBatchEntity,
        val standardQrIds: List<String>,
        val spareQrIds: List<String>,
        val allQrIds: List<String>
    )

    /**
     * Admin generates an A4 sheet of continuous global QR serials allocated to a specific Staff member
     * and AUTOMATICALLY appends +2 extra Spare QR stickers linked to that Staff member.
     * Uses the ONE global company-wide serial counter (`qr_serial_state`), never splits by brand/category,
     * prevents double allocation/reuse, and NEVER alters stock balances.
     */
    suspend fun allocateStaffQrSheetWithSpares(
        admin: UserAccountEntity,
        targetStaffId: Long,
        standardQuantity: Int,
        includeExtraSpares: Int = EXTRA_SPARE_QR_COUNT_PER_ALLOCATION,
        layout: QrStickerPdfLayoutConfig = QrStickerPdfLayoutConfig(),
        businessDate: String = todayDate()
    ): Pair<OperationResult, StaffQrAllocationBatchResult?> {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can generate and allocate Staff QR sheets.") to null
        }
        val staff = userDao.getUserById(targetStaffId)
            ?: return OperationResult.ValidationError("Selected Staff account not found.") to null
        if (staff.role != UserRole.STAFF) {
            return OperationResult.ValidationError("QR sheets can only be allocated to active Staff accounts.") to null
        }
        if (standardQuantity !in 1..500) {
            return OperationResult.ValidationError("Standard sticker quantity must be between 1 and 500.") to null
        }
        val spareQty = includeExtraSpares.coerceIn(0, 20)
        val totalQty = standardQuantity + spareQty
        val now = System.currentTimeMillis()
        var out: StaffQrAllocationBatchResult? = null

        db.withTransaction {
            val state = qrSerialDao.getSerialStateOnce() ?: QrSerialStateEntity(id = 1)
            val maxExisting = maxOf(state.lastAllocatedSerial, qrSerialDao.getMaxAllocatedSerialNumber())
            val startNum = maxExisting + 1
            val endNum = maxExisting + totalQty
            val prefix = state.prefix.ifBlank { "CAG" }
            val batchCode = "STAFF-ALLOC-${staff.id}-${SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(now))}-$startNum"

            val items = (startNum..endNum).mapIndexed { idx, serial ->
                val isSpare = idx >= standardQuantity
                QrStickerItemEntity(
                    qrCodeId = QrMasterWorkflowCoordinator.formatQrSerial(prefix, serial),
                    serialNumber = serial,
                    batchCode = batchCode,
                    status = QrStickerStatus.UNUSED.name,
                    printCount = 1,
                    reprintCount = 0,
                    createdAtMs = now,
                    updatedAtMs = now,
                    allocatedToStaffId = staff.id,
                    allocatedToStaffName = staff.displayName,
                    isSpareSticker = isSpare
                )
            }
            qrSerialDao.insertStickers(items)

            val batch = QrSerialBatchEntity(
                batchCode = batchCode,
                startSerial = startNum,
                endSerial = endNum,
                startQrId = items.first().qrCodeId,
                endQrId = items.last().qrCodeId,
                quantity = totalQty,
                isReprint = false,
                stickerWidthMm = layout.stickerWidthMm,
                stickerHeightMm = layout.stickerHeightMm,
                pageSize = layout.pageSize.name,
                rowsPerPage = layout.effectiveRows(),
                colsPerPage = layout.effectiveCols(),
                marginMm = layout.marginLeftMm,
                horizontalSpacingMm = layout.horizontalSpacingMm,
                verticalSpacingMm = layout.verticalSpacingMm,
                createdByAdminId = admin.id,
                createdByAdminName = admin.displayName,
                createdAtMs = now,
                allocatedToStaffId = staff.id,
                allocatedToStaffName = staff.displayName,
                spareCountIncluded = spareQty
            )
            val batchId = qrSerialDao.insertBatch(batch)

            qrSerialDao.upsertSerialState(
                state.copy(
                    lastAllocatedSerial = endNum,
                    totalGenerated = state.totalGenerated + totalQty,
                    totalPrinted = state.totalPrinted + totalQty,
                    updatedAtMs = now
                )
            )
            smartDao.insertAuditEventIgnore(
                QrSmartAuditEventEntity(
                    eventKey = "ALLOC_$batchCode",
                    transactionId = batchCode,
                    activeQrCodeId = "${items.first().qrCodeId}..${items.last().qrCodeId}",
                    eventType = "QR_STAFF_ALLOCATION",
                    actorId = admin.id,
                    actorName = admin.displayName,
                    actorRole = admin.role.name,
                    details = "Allocated $standardQuantity standard + $spareQty extra Spare QRs (${items.first().qrCodeId} to ${items.last().qrCodeId}) to Staff ${staff.displayName}. Stock unchanged.",
                    businessDate = businessDate,
                    timestampMs = now
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "QR_STAFF_ALLOCATION",
                    role = admin.role.name,
                    actorName = admin.displayName,
                    details = "Allocated $totalQty QRs ($standardQuantity + $spareQty spares) to ${staff.displayName}: ${items.first().qrCodeId}..${items.last().qrCodeId}",
                    timestampMs = now
                )
            )
            val standardIds = items.take(standardQuantity).map { it.qrCodeId }
            val spareIds = items.drop(standardQuantity).map { it.qrCodeId }
            out = StaffQrAllocationBatchResult(
                batch = batch.copy(id = batchId),
                standardQrIds = standardIds,
                spareQrIds = spareIds,
                allQrIds = items.map { it.qrCodeId }
            )
        }
        val result = out!!
        return OperationResult.Success(
            "Allocated ${result.standardQrIds.size} QR + ${result.spareQrIds.size} Spare QR stickers (${result.batch.startQrId} – ${result.batch.endQrId}) to ${staff.displayName}."
        ) to result
    }

    suspend fun computeStaffQrAllocationSummaries(): List<StaffQrAllocationSummary> {
        val staffUsers = userDao.getAllUsersOnce().filter { it.role == UserRole.STAFF }
        val stickers = qrSerialDao.getAllStickersOnce()
        val replacements = smartDao.getAllReplacementsOnce()
        return staffUsers.map { staff ->
            val mine = stickers.filter { it.allocatedToStaffId == staff.id }
            val unusedSpares = mine.filter { it.isSpareSticker && it.status == QrStickerStatus.UNUSED.name }
            StaffQrAllocationSummary(
                staffId = staff.id,
                staffName = staff.displayName,
                totalAllocated = mine.size,
                standardAllocated = mine.count { !it.isSpareSticker },
                spareAllocated = mine.count { it.isSpareSticker },
                usedCount = mine.count { it.status == QrStickerStatus.ASSIGNED.name },
                unusedStandardCount = mine.count { !it.isSpareSticker && it.status == QrStickerStatus.UNUSED.name },
                unusedSpareCount = unusedSpares.size,
                replacedCount = replacements.count { it.staffId == staff.id && it.status == "COMPLETED" },
                retiredCount = mine.count { it.status == QrStickerStatus.RETIRED.name },
                unusedSpareQrIds = unusedSpares.map { it.qrCodeId }
            )
        }
    }

    // =========================================================================
    // 2. UNIVERSAL MULTI-CYLINDER BATCH QR VALIDATION & ATOMIC SAVE ENTRY
    // =========================================================================

    /**
     * Automatically validates a scanned QR against workflow rules, Full/Empty status,
     * retired/replaced state, location, duplicates in the current batch, and active transaction locks.
     * NEVER updates stock.
     */
    suspend fun validateBatchScanItem(
        rawQrCodeId: String,
        workflow: SmartQrBatchWorkflow,
        actor: UserAccountEntity,
        alreadyAcceptedQrIds: Set<String>,
        sourceVehicleId: Long? = null,
        targetVehicleId: Long? = null,
        customerName: String = "",
        businessDate: String = todayDate(),
        allowedProductIds: Set<Long>? = null
    ): BatchScanItemResult {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()
        if (allowedProductIds != null && allowedProductIds.isEmpty()) {
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "Select at least one gas product before scanning."
            )
        }
        if (qrId.isBlank()) {
            return BatchScanItemResult(qrCodeId = rawQrCodeId, status = BatchScanStatus.INVALID, reason = "Empty QR code.")
        }
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = "View-Only / Guest accounts cannot scan or save entries.")
        }
        if (workflow.isAdminOnly && actor.role != UserRole.ADMIN) {
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = "Admin authorization required for '${workflow.title}'.")
        }
        if ((workflow == SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT || workflow == SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN) &&
            !canExecuteJinuRefillingWrite(actor)
        ) {
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = "Only JINU or Admin can execute JINU – Refilling scans.")
        }
        if (qrId.uppercase(Locale.US) in alreadyAcceptedQrIds.map { it.uppercase(Locale.US) }) {
            logRejectedScanAudit(actor, qrId, workflow.title, "Duplicate scan in current batch", businessDate, now)
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.DUPLICATE,
                reason = "Duplicate scan: '$qrId' is already in this batch."
            )
        }

        // Check sticker lifecycle first (retired / replaced / damaged)
        val sticker = qrSerialDao.getStickerByQrId(qrId)
        if (sticker != null && sticker.status == QrStickerStatus.RETIRED.name) {
            val repInfo = if (sticker.replacedByQrId.isNotBlank()) " Replaced by ${sticker.replacedByQrId}." else ""
            val msg = "Retired / Replaced QR '$qrId' cannot be used.$repInfo"
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = msg)
        }
        if (sticker != null && sticker.status == QrStickerStatus.DAMAGED.name) {
            val msg = "QR '$qrId' is marked DAMAGED and must be replaced before scanning."
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = msg)
        }

        val cylinder = cylinderDao.getByQrCodeId(qrId)
        if (cylinder == null) {
            val supportsDirectOnboarding = workflow in setOf(
                SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY,
                SmartQrBatchWorkflow.STORE_FULL_INWARD,
                SmartQrBatchWorkflow.STORE_EMPTY_INWARD,
                SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION,
                SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN,
                SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR
            )
            // Remove unnecessary manual Permanent QR Registration gate: valid new/unused QR stickers
            // onboard seamlessly inside normal Purchase Full / Empty Receive / Smart Batch QR workflows
            // whenever a gas product is selected.
            if (supportsDirectOnboarding) {
                val targetProdId = allowedProductIds?.firstOrNull()
                val product = targetProdId?.let { productDao.getProductById(it) }
                if (product != null) {
                    val inferredBrand = QrInventoryAutomationConstants.normalizeBrandKey("", product.name)
                        .let { if (it == "STANDARD") "C&A GAS" else it }
                    val inferredFill = workflow.expectedFillStatus ?: CylinderFillStatus.EMPTY
                    val inferredLoc = when (workflow) {
                        SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                        SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY,
                        SmartQrBatchWorkflow.STORE_FULL_INWARD,
                        SmartQrBatchWorkflow.STORE_EMPTY_INWARD -> CylinderLocationType.MAIN_STORE
                        else -> CylinderLocationType.CUSTOMER
                    }
                    val draftCylinder = CylinderQrEntity(
                        qrCodeId = qrId,
                        cylinderIdentityId = qrId,
                        productId = product.id,
                        productName = product.name,
                        gasCategory = product.category,
                        companyName = inferredBrand,
                        cylinderSize = "Standard",
                        fillStatus = inferredFill,
                        locationType = inferredLoc,
                        isActive = true,
                        createdAtMs = now,
                        updatedAtMs = now,
                        lastOperationSummary = "Auto-onboarded via ${workflow.title}"
                    )
                    return BatchScanItemResult(
                        qrCodeId = qrId,
                        status = BatchScanStatus.ACCEPTED,
                        reason = "New QR Auto-Ready (${inferredFill.label} • ${product.name})",
                        cylinder = draftCylinder,
                        cylinderIdentityId = qrId,
                        productId = product.id,
                        productName = product.name,
                        categoryName = product.category.displayName,
                        brandCompany = inferredBrand,
                        cylinderSize = draftCylinder.cylinderSize,
                        detectedFillStatus = inferredFill,
                        detectedLocation = inferredLoc,
                        scannedAtMs = now,
                        isAutoOnboardNewQr = true
                    )
                }
            }
            val msg = if (supportsDirectOnboarding) {
                "Select a gas product above to scan & auto-link new QR '$qrId'."
            } else {
                "QR '$qrId' is not in active stock for '${workflow.title}'."
            }
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = msg)
        }

        if (!cylinder.isActive || cylinder.replacedByQrCodeId.isNotBlank()) {
            val msg = "Old / Replaced QR '$qrId' is permanently retired (Active QR: ${cylinder.replacedByQrCodeId.ifBlank { "None" }})."
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return BatchScanItemResult(qrCodeId = qrId, status = BatchScanStatus.INVALID, reason = msg, cylinder = cylinder)
        }

        fun invalidWithCylinder(reason: String): BatchScanItemResult {
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = reason,
                cylinder = cylinder,
                cylinderIdentityId = cylinder.effectiveCylinderId,
                productId = cylinder.productId,
                productName = cylinder.productName,
                categoryName = cylinder.gasCategory.displayName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                detectedFillStatus = cylinder.fillStatus,
                detectedLocation = cylinder.locationType
            )
        }

        // Active-transaction conflict guard: prevent scanning a cylinder currently at Old Empty Collection
        // in regular store/customer workflows until Admin releases it.
        if (cylinder.locationType == CylinderLocationType.OLD_EMPTY_COLLECTION &&
            workflow != SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR
        ) {
            val msg = "Cylinder '$qrId' is locked in Old Empty Collection awaiting Admin verification."
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return invalidWithCylinder(msg)
        }

        // Mandatory selected product validation (Section 2)
        if (allowedProductIds != null && cylinder.productId !in allowedProductIds) {
            val msg = "Wrong product: '$qrId' is ${cylinder.productName} (${cylinder.companyName}), which is not in your selected products."
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.PRODUCT_MISMATCH,
                reason = msg,
                cylinder = cylinder,
                cylinderIdentityId = cylinder.effectiveCylinderId,
                productId = cylinder.productId,
                productName = cylinder.productName,
                categoryName = cylinder.gasCategory.displayName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                detectedFillStatus = cylinder.fillStatus,
                detectedLocation = cylinder.locationType,
                scannedAtMs = now
            )
        }

        // Strict expected Full/Empty validation
        val expectedFill = workflow.expectedFillStatus
        if (expectedFill != null && cylinder.fillStatus != expectedFill) {
            val msg = when {
                expectedFill == CylinderFillStatus.EMPTY && cylinder.fillStatus == CylinderFillStatus.FULL ->
                    "INVALID EMPTY SCAN – Cylinder '$qrId' (${cylinder.productName}) is FULL and cannot be scanned in an Empty workflow."
                expectedFill == CylinderFillStatus.FULL && cylinder.fillStatus == CylinderFillStatus.EMPTY ->
                    "INVALID FULL SCAN – Cylinder '$qrId' (${cylinder.productName}) is EMPTY and cannot be scanned in a Full workflow."
                else -> "Cylinder '$qrId' status is ${cylinder.fillStatus.label}, expected ${expectedFill.label}."
            }
            logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
            return invalidWithCylinder(msg)
        }

        // Workflow-specific location & active-refill validation
        when (workflow) {
            SmartQrBatchWorkflow.STORE_PURCHASE_FULL -> {
                if (cylinder.locationType == CylinderLocationType.MAIN_STORE &&
                    cylinder.fillStatus == CylinderFillStatus.FULL &&
                    cylinder.lastOperationSummary.startsWith("Purchase Full", ignoreCase = true)
                ) {
                    val msg = "Duplicate purchase blocked: '$qrId' is already purchased & Full in Main Store."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.STORE_SUPPLIER_EMPTY_RETURN -> {
                if (cylinder.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = "Cannot return '$qrId' to supplier: cylinder is at ${cylinder.locationDisplayLabel}, not Main Store (duplicate return blocked)."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE -> {
                if (cylinder.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = "Wrong location: '$qrId' is at ${cylinder.locationDisplayLabel}, not Main Store."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY -> {
                if (cylinder.locationType != CylinderLocationType.VEHICLE) {
                    val msg = "Wrong location: '$qrId' is at ${cylinder.locationDisplayLabel}, not loaded on a Vehicle."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
                if (sourceVehicleId != null && cylinder.vehicleId != null && cylinder.vehicleId != sourceVehicleId) {
                    val msg = "Wrong vehicle: '$qrId' belongs to ${cylinder.vehicleName}, not selected vehicle."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.VEHICLE_FULL_RETURN_TO_STORE,
            SmartQrBatchWorkflow.VEHICLE_EMPTY_RETURN_TO_STORE,
            SmartQrBatchWorkflow.VEHICLE_TO_VEHICLE_TRANSFER -> {
                if (cylinder.locationType != CylinderLocationType.VEHICLE) {
                    val msg = "Wrong location: '$qrId' is at ${cylinder.locationDisplayLabel}, not on a Vehicle."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
                if (sourceVehicleId != null && cylinder.vehicleId != null && cylinder.vehicleId != sourceVehicleId) {
                    val msg = "Wrong vehicle: '$qrId' is assigned to ${cylinder.vehicleName}, not selected source vehicle."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
                if (workflow == SmartQrBatchWorkflow.VEHICLE_TO_VEHICLE_TRANSFER &&
                    sourceVehicleId != null && targetVehicleId != null && sourceVehicleId == targetVehicleId
                ) {
                    return invalidWithCylinder("Source and target vehicles must be different.")
                }
            }
            SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE -> {
                if (cylinder.fillStatus == CylinderFillStatus.FULL) {
                    val expectedLoc = if (sourceVehicleId != null) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE
                    if (cylinder.locationType != expectedLoc) {
                        val msg = "Full cylinder '$qrId' is at ${cylinder.locationDisplayLabel}, expected ${expectedLoc.label}."
                        logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                        return invalidWithCylinder(msg)
                    }
                    if (sourceVehicleId != null && cylinder.vehicleId != null && cylinder.vehicleId != sourceVehicleId) {
                        val msg = "Full cylinder '$qrId' belongs to ${cylinder.vehicleName}, not selected vehicle."
                        logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                        return invalidWithCylinder(msg)
                    }
                } else if (cylinder.fillStatus == CylinderFillStatus.EMPTY) {
                    if (cylinder.locationType == CylinderLocationType.REFILL_PLANT) {
                        val msg = "Cylinder '$qrId' is currently out at Refill Plant and cannot be returned by customer."
                        logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                        return invalidWithCylinder(msg)
                    }
                } else {
                    return invalidWithCylinder("Damaged cylinder '$qrId' cannot be used in Customer Exchange.")
                }
            }
            SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN -> {
                if (customerName.isNotBlank()) {
                    val openForCust = smartDao.getOpenPendingForCustomer(customerName)
                    val matchingBrand = openForCust.filter {
                        it.productId == cylinder.productId &&
                            QrInventoryAutomationConstants.isSameBrand(it.brandCompany, it.productName, cylinder.companyName, cylinder.productName)
                    }
                    if (openForCust.isEmpty()) {
                        val msg = "No open Customer Empty Pending balance found for '$customerName'."
                        logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                        return invalidWithCylinder(msg)
                    }
                    if (matchingBrand.isEmpty()) {
                        val cylBrand = QrInventoryAutomationConstants.normalizeBrandKey(cylinder.companyName, cylinder.productName)
                        val msg = "Brand / Product mismatch: '$customerName' has no open $cylBrand (${cylinder.productName}) pending balance. Arab Gas & Emirates Gas are strictly separate."
                        logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                        return invalidWithCylinder(msg)
                    }
                }
                if (cylinder.locationType == CylinderLocationType.MAIN_STORE || cylinder.locationType == CylinderLocationType.REFILL_PLANT) {
                    val msg = "Cylinder '$qrId' is already at ${cylinder.locationDisplayLabel} and cannot be scanned as Customer Pending Empty Return."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT -> {
                if (cylinder.locationType != CylinderLocationType.MAIN_STORE) {
                    val msg = "Wrong location: '$qrId' is at ${cylinder.locationDisplayLabel}, not in Main Store."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
                val alreadyOut = smartDao.getActiveRefillOrderForQr(qrId)
                if (alreadyOut != null) {
                    val msg = "Cylinder '$qrId' is already issued for Refill (${alreadyOut.refillBatchCode})."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN -> {
                val activeOrder = smartDao.getActiveRefillOrderForQr(qrId)
                if (activeOrder == null || cylinder.locationType != CylinderLocationType.REFILL_PLANT) {
                    val msg = "Cylinder '$qrId' was NOT issued for Refill (or was already returned Full). Duplicate/unissued refill return blocked."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR -> {
                if (cylinder.locationType == CylinderLocationType.MAIN_STORE || cylinder.locationType == CylinderLocationType.REFILL_PLANT) {
                    val msg = "Cylinder '$qrId' is already at ${cylinder.locationDisplayLabel}; Old Empty Collector is for collected external old empties only."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
                val existingOld = smartDao.getActiveOldEmptyByQr(qrId)
                if (existingOld != null) {
                    val msg = "Cylinder '$qrId' is already recorded in Old Empty Collection (${existingOld.collectionBatchCode})."
                    logRejectedScanAudit(actor, qrId, workflow.title, msg, businessDate, now)
                    return invalidWithCylinder(msg)
                }
            }
            SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY,
            SmartQrBatchWorkflow.STORE_FULL_INWARD,
            SmartQrBatchWorkflow.STORE_EMPTY_INWARD,
            SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION -> Unit
        }

        return BatchScanItemResult(
            qrCodeId = qrId,
            status = BatchScanStatus.ACCEPTED,
            reason = "Verified (${cylinder.fillStatus.label} • ${cylinder.productName} • ${cylinder.locationDisplayLabel})",
            cylinder = cylinder,
            cylinderIdentityId = cylinder.effectiveCylinderId,
            productId = cylinder.productId,
            productName = cylinder.productName,
            categoryName = cylinder.gasCategory.displayName,
            brandCompany = cylinder.companyName,
            cylinderSize = cylinder.cylinderSize,
            detectedFillStatus = cylinder.fillStatus,
            detectedLocation = cylinder.locationType,
            scannedAtMs = now
        )
    }

    /**
     * Single atomic SAVE ENTRY for a multi-cylinder batch scan.
     * Guarantees all-or-nothing database transaction: if ANY validation or stock check fails,
     * the entire transaction rolls back with ZERO partial stock updates!
     * Idempotent via [batchTransactionId].
     */
    suspend fun commitSmartQrBatch(
        workflow: SmartQrBatchWorkflow,
        actor: UserAccountEntity,
        qrCodeIds: List<String>,
        businessDate: String,
        sourceVehicleId: Long? = null,
        targetVehicleId: Long? = null,
        customerName: String = "",
        customerPhone: String = "",
        supplierName: String = "",
        notes: String = "",
        batchTransactionId: String = "SMART-BATCH-${UUID.randomUUID()}",
        allowedProductIds: Set<Long>? = null
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("View-Only / Guest accounts cannot save stock transactions.")
        }
        if (workflow.isAdminOnly && actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can save '${workflow.title}'.")
        }
        if ((workflow == SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT || workflow == SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN) &&
            !canExecuteJinuRefillingWrite(actor)
        ) {
            return OperationResult.ValidationError("Only JINU or Admin can save JINU – Refilling batches.")
        }
        if (qrCodeIds.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one valid cylinder QR before pressing SAVE ENTRY.")
        }
        if (workflow.requiresCustomerName && customerName.isBlank()) {
            return OperationResult.ValidationError("Please enter Customer Name before saving.")
        }
        if (workflow.requiresSupplierName && supplierName.isBlank()) {
            return OperationResult.ValidationError("Please enter Supplier / Plant Name before saving.")
        }

        // Idempotency guard: prevent duplicate commit if SAVE ENTRY is tapped twice
        if (smartDao.getAuditByTransactionId(batchTransactionId) != null) {
            return OperationResult.ValidationError("This batch ($batchTransactionId) was already saved. Duplicate save prevented.")
        }

        val normalizedIds = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normalizedIds.size != normalizedIds.map { it.uppercase(Locale.US) }.distinct().size) {
            return OperationResult.ValidationError("Batch contains duplicate QR serials. Remove duplicates before saving.")
        }

        val resolvedSourceVehicleId = sourceVehicleId
            ?: (if (workflow == SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE) targetVehicleId else null)
            ?: if (actor.role == UserRole.STAFF) vehicleDao.getVehicleByStaffUserId(actor.id)?.id else null
        val sourceVehicle = resolvedSourceVehicleId?.let { vehicleDao.getVehicleById(it) }
        val targetVehicle = targetVehicleId?.let { vehicleDao.getVehicleById(it) }

        if (workflow.requiresVehicle && sourceVehicle == null) {
            return OperationResult.ValidationError("Please select a valid Vehicle before saving.")
        }
        if (workflow.requiresTargetVehicle && targetVehicle == null) {
            return OperationResult.ValidationError("Please select a Target Vehicle before saving.")
        }
        if (workflow.requiresTargetVehicle && sourceVehicle != null && targetVehicle != null && sourceVehicle.id == targetVehicle.id) {
            return OperationResult.ValidationError("Source and Target vehicles must be different.")
        }

        val now = System.currentTimeMillis()
        val cleanCustomer = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val cleanSupplier = supplierName.trim()
        val cleanNotes = notes.trim()
        var successSummary = ""

        try {
            db.withTransaction {
                // Re-validate EVERY QR inside the atomic transaction lock so stale state can never commit partially
                val seenInTx = mutableSetOf<String>()
                val validatedCylinders = mutableListOf<CylinderQrEntity>()
                for (qrId in normalizedIds) {
                    val check = validateBatchScanItem(
                        rawQrCodeId = qrId,
                        workflow = workflow,
                        actor = actor,
                        alreadyAcceptedQrIds = seenInTx,
                        sourceVehicleId = sourceVehicle?.id,
                        targetVehicleId = targetVehicle?.id,
                        customerName = cleanCustomer,
                        allowedProductIds = allowedProductIds,
                        businessDate = businessDate
                    )
                    if (check.status != BatchScanStatus.ACCEPTED || check.cylinder == null) {
                        throw BatchAbortException("Batch aborted (zero stock changed): ${check.reason}")
                    }
                    // Seamlessly persist auto-onboarded QR into cylinder_qr_registry (zero Admin pre-registration gate!)
                    val persistedCylinder = if (check.isAutoOnboardNewQr && cylinderDao.getByQrCodeId(qrId) == null) {
                        cylinderDao.insert(check.cylinder)
                        qrSerialDao.getStickerByQrId(qrId)?.let { st ->
                            qrSerialDao.updateSticker(
                                st.copy(
                                    status = QrStickerStatus.ASSIGNED.name,
                                    assignedProductId = check.cylinder.productId,
                                    assignedProductName = check.cylinder.productName,
                                    updatedAtMs = now
                                )
                            )
                        }
                        check.cylinder
                    } else {
                        check.cylinder
                    }
                    seenInTx.add(qrId)
                    validatedCylinders.add(persistedCylinder)
                }

                // Helper to insert stock transaction with strict StockCalculator negative-stock validation
                suspend fun recordAtomicStockTx(
                    type: TransactionType,
                    productId: Long,
                    vehicleId: Long?,
                    targetVehId: Long? = null,
                    qty: Int = 1,
                    txNotes: String,
                    purchaseCompany: String = "",
                    custName: String = "",
                    remoteKey: String
                ): Long {
                    val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                    val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                    val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(productId, openings, txs)
                    val (vehFull, vehEmpty) = if (vehicleId != null) {
                        StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
                    } else 0 to 0

                    when (type) {
                        TransactionType.VEHICLE_FULL_RECEIVED,
                        TransactionType.STORE_FULL_DISPATCH_DIRECT -> if (storeFull < qty) {
                            throw BatchAbortException("Insufficient Main Store Full stock ($storeFull) for product #$productId. Entire batch rolled back.")
                        }
                        TransactionType.STORE_EMPTY_DISPATCH -> if (storeEmpty < qty) {
                            throw BatchAbortException("Insufficient Main Store Empty stock ($storeEmpty) for product #$productId. Entire batch rolled back.")
                        }
                        TransactionType.VEHICLE_CUSTOMER_SALE,
                        TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
                        TransactionType.VEHICLE_TRANSFER_FULL_OUT -> if (vehFull < qty) {
                            throw BatchAbortException("Insufficient Vehicle Full stock ($vehFull) for product #$productId. Entire batch rolled back.")
                        }
                        TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,
                        TransactionType.VEHICLE_TRANSFER_EMPTY_OUT -> if (vehEmpty < qty) {
                            throw BatchAbortException("Insufficient Vehicle Empty stock ($vehEmpty) for product #$productId. Entire batch rolled back.")
                        }
                        else -> Unit
                    }

                    val resolvedVehName = vehicleId?.let { vid -> vehicleDao.getVehicleById(vid)?.name }
                    return txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate,
                            timestamp = now,
                            type = type,
                            productId = productId,
                            vehicleId = vehicleId,
                            vehicleName = resolvedVehName,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            quantity = qty,
                            purchaseCompanyName = purchaseCompany,
                            customerName = custName,
                            notes = txNotes,
                            remoteId = remoteKey,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                }

                when (workflow) {
                    SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                    SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY,
                    SmartQrBatchWorkflow.STORE_FULL_INWARD,
                    SmartQrBatchWorkflow.STORE_EMPTY_INWARD -> {
                        val txType = when (workflow) {
                            SmartQrBatchWorkflow.STORE_PURCHASE_FULL -> TransactionType.STORE_PURCHASE_FULL
                            SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY -> TransactionType.STORE_PURCHASE_EMPTY
                            SmartQrBatchWorkflow.STORE_FULL_INWARD -> TransactionType.STORE_FULL_INWARD
                            else -> TransactionType.STORE_EMPTY_INWARD
                        }
                        val nextFill = if (txType == TransactionType.STORE_PURCHASE_FULL || txType == TransactionType.STORE_FULL_INWARD) {
                            CylinderFillStatus.FULL
                        } else CylinderFillStatus.EMPTY

                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = null,
                                txNotes = "[QR:${cyl.qrCodeId} | ${workflow.title}] $cleanNotes".trim(),
                                purchaseCompany = cleanSupplier,
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = nextFill,
                                locationType = CylinderLocationType.MAIN_STORE,
                                vehicleId = null,
                                vehicleName = "",
                                supplierName = cleanSupplier.ifBlank { cyl.supplierName },
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "${workflow.title} by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, cleanSupplier, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = "${workflow.title} saved for ${validatedCylinders.size} cylinder(s)."
                    }

                    SmartQrBatchWorkflow.STORE_SUPPLIER_EMPTY_RETURN -> {
                        val supplier = cleanSupplier.ifBlank { "Gas Supplier" }
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txId = recordAtomicStockTx(
                                type = TransactionType.STORE_EMPTY_DISPATCH,
                                productId = cyl.productId,
                                vehicleId = null,
                                txNotes = "[QR:${cyl.qrCodeId} | Supplier Empty Return → $supplier] $cleanNotes".trim(),
                                purchaseCompany = supplier,
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = CylinderLocationType.REFILL_PLANT,
                                vehicleId = null,
                                vehicleName = "",
                                supplierName = supplier,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "Supplier Empty Return → $supplier by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, supplier, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = "Supplier Empty Return saved: ${validatedCylinders.size} Empty cylinder(s) returned from Main Store to $supplier."
                    }

                    SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE -> {
                        val veh = sourceVehicle!!
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txId = recordAtomicStockTx(
                                type = TransactionType.VEHICLE_FULL_RECEIVED,
                                productId = cyl.productId,
                                vehicleId = veh.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Dispatch Batch] $cleanNotes".trim(),
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.VEHICLE,
                                vehicleId = veh.id,
                                vehicleName = veh.name,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "Dispatched to ${veh.name} by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, veh.name, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = "Dispatched ${validatedCylinders.size} Full cylinder(s) from Main Store to ${veh.name}."
                    }

                    SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY -> {
                        val useVehicle = sourceVehicle != null
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txType = if (useVehicle) TransactionType.VEHICLE_CUSTOMER_SALE else TransactionType.STORE_FULL_DISPATCH_DIRECT
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = sourceVehicle?.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Full Delivery → $cleanCustomer] $cleanNotes".trim(),
                                custName = cleanCustomer,
                                remoteKey = "${batchTransactionId}_DEL_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.CUSTOMER,
                                vehicleId = null,
                                vehicleName = "",
                                customerName = cleanCustomer,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "Delivered Full to $cleanCustomer by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, cleanCustomer, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        // Create brand-separated Customer Empty Pending per (productId, normalizedBrand)
                        val groupedByBrand = validatedCylinders.groupBy { cyl ->
                            cyl.productId to QrInventoryAutomationConstants.normalizeBrandKey(cyl.companyName, cyl.productName)
                        }
                        groupedByBrand.forEach { (key, list) ->
                            val sample = list.first()
                            val brandKeySafe = key.second.replace(" ", "_")
                            smartDao.insertCustomerEmptyPending(
                                CustomerEmptyPendingRecordEntity(
                                    recordKey = "${batchTransactionId}_PEND_${sample.productId}_$brandKeySafe",
                                    exchangeBatchCode = batchTransactionId,
                                    customerName = cleanCustomer,
                                    customerPhone = cleanPhone,
                                    productId = sample.productId,
                                    productName = sample.productName,
                                    categoryName = sample.gasCategory.displayName,
                                    brandCompany = sample.companyName,
                                    cylinderSize = sample.cylinderSize,
                                    fullDeliveredQty = list.size,
                                    emptyReceivedQty = 0,
                                    emptyPendingQty = list.size,
                                    deliveredQrIdsCsv = list.joinToString(",") { it.qrCodeId },
                                    returnedQrIdsCsv = "",
                                    vehicleId = sourceVehicle?.id,
                                    vehicleName = sourceVehicle?.name.orEmpty(),
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    businessDate = businessDate,
                                    status = "OPEN",
                                    notes = cleanNotes,
                                    createdAtMs = now,
                                    updatedAtMs = now
                                )
                            )
                            recordAtomicStockTx(
                                type = TransactionType.CUSTOMER_EMPTY_PENDING_ADD,
                                productId = sample.productId,
                                vehicleId = sourceVehicle?.id,
                                qty = list.size,
                                txNotes = "[QR Full Delivery Pending: ${list.size} empty due (${sample.companyName})] $cleanNotes".trim(),
                                custName = cleanCustomer,
                                remoteKey = "${batchTransactionId}_PENDTX_${sample.productId}_$brandKeySafe"
                            )
                        }
                        successSummary = "Delivered ${validatedCylinders.size} Full cylinder(s) to $cleanCustomer (${validatedCylinders.size} Customer Empty Pending tracked)."
                    }

                    SmartQrBatchWorkflow.VEHICLE_FULL_RETURN_TO_STORE,
                    SmartQrBatchWorkflow.VEHICLE_EMPTY_RETURN_TO_STORE -> {
                        val veh = sourceVehicle!!
                        val isEmptyStoreReceive = workflow == SmartQrBatchWorkflow.VEHICLE_EMPTY_RETURN_TO_STORE
                        val txType = if (isEmptyStoreReceive) {
                            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
                        } else TransactionType.VEHICLE_FULL_RETURN_TO_STORE
                        var clearedPendingHolds = 0
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = veh.id,
                                txNotes = "[QR:${cyl.qrCodeId} | ${workflow.title}] $cleanNotes".trim(),
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val updated = cyl.copy(
                                locationType = CylinderLocationType.MAIN_STORE,
                                vehicleId = null,
                                vehicleName = "",
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "${workflow.title} from ${veh.name} confirmed by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            if (isEmptyStoreReceive) {
                                // Clear Staff Empty Cylinder Pending (SCANNED – EMPTY IN VEHICLE – STORE RECEIVE PENDING -> RECEIVED_BY_STORE)
                                val activeHold = pendingEmptyDao.getActiveHoldByQr(cyl.qrCodeId)
                                if (activeHold != null) {
                                    pendingEmptyDao.update(
                                        activeHold.copy(
                                            status = PendingEmptyReturnStatus.RECEIVED_BY_STORE.name,
                                            receivedByStoreActorId = actor.id,
                                            receivedByStoreActorName = actor.displayName,
                                            receivedAtMs = now,
                                            linkedReceiveTxId = txId
                                        )
                                    )
                                    clearedPendingHolds++
                                }
                            }
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, veh.name, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = if (isEmptyStoreReceive) {
                            "Store Receive Confirmed for ${validatedCylinders.size} Empty cylinder(s) from ${veh.name}: Vehicle Empty -${validatedCylinders.size}, Main Store Empty +${validatedCylinders.size}" +
                                if (clearedPendingHolds > 0) " ($clearedPendingHolds Staff Pending cleared)." else "."
                        } else {
                            "Returned ${validatedCylinders.size} Full cylinder(s) from ${veh.name} to Main Store."
                        }
                    }

                    SmartQrBatchWorkflow.VEHICLE_TO_VEHICLE_TRANSFER -> {
                        val src = sourceVehicle!!
                        val dst = targetVehicle!!
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val isFull = cyl.fillStatus == CylinderFillStatus.FULL
                            val outTxId = recordAtomicStockTx(
                                type = if (isFull) TransactionType.VEHICLE_TRANSFER_FULL_OUT else TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                                productId = cyl.productId,
                                vehicleId = src.id,
                                targetVehId = dst.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Transfer ${src.name} → ${dst.name}] $cleanNotes".trim(),
                                remoteKey = "${batchTransactionId}_OUT_$idx"
                            )
                            recordAtomicStockTx(
                                type = if (isFull) TransactionType.VEHICLE_TRANSFER_FULL_IN else TransactionType.VEHICLE_TRANSFER_EMPTY_IN,
                                productId = cyl.productId,
                                vehicleId = dst.id,
                                targetVehId = src.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Transfer ${src.name} → ${dst.name}] $cleanNotes".trim(),
                                remoteKey = "${batchTransactionId}_IN_$idx"
                            )
                            val updated = cyl.copy(
                                locationType = CylinderLocationType.VEHICLE,
                                vehicleId = dst.id,
                                vehicleName = dst.name,
                                updatedAtMs = now,
                                lastOperationSummary = "Transferred ${src.name} → ${dst.name} by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, outTxId, "${src.name} → ${dst.name}", "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = "Transferred ${validatedCylinders.size} cylinder(s) from ${src.name} to ${dst.name}."
                    }

                    SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE -> {
                        val fullDelivered = validatedCylinders.filter { it.fillStatus == CylinderFillStatus.FULL }
                        val emptyReturned = validatedCylinders.filter { it.fillStatus == CylinderFillStatus.EMPTY }
                        val useVehicle = sourceVehicle != null

                        // 1. Deliver Full cylinders to customer
                        fullDelivered.forEachIndexed { idx, cyl ->
                            val txType = if (useVehicle) TransactionType.VEHICLE_CUSTOMER_SALE else TransactionType.STORE_FULL_DISPATCH_DIRECT
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = sourceVehicle?.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Customer Exchange Full Out] $cleanNotes".trim(),
                                custName = cleanCustomer,
                                remoteKey = "${batchTransactionId}_FULL_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.CUSTOMER,
                                vehicleId = null,
                                vehicleName = "",
                                customerName = cleanCustomer,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "Delivered Full to $cleanCustomer by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            insertBatchScanLog(cyl, updated, "Customer Exchange (Full Out)", actor, businessDate, now, txId, cleanCustomer, "${batchTransactionId}_F_$idx", cleanNotes)
                        }

                        // 2. Receive Empty cylinders from customer
                        //    If received into a Vehicle, ALSO create Staff Empty Cylinder Pending
                        //    (SCANNED – EMPTY IN VEHICLE – STORE RECEIVE PENDING) without changing Main Store Empty Stock!
                        emptyReturned.forEachIndexed { idx, cyl ->
                            val txType = if (useVehicle) TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER else TransactionType.STORE_EMPTY_FROM_CUSTOMER
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = sourceVehicle?.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Customer Exchange Empty In] $cleanNotes".trim(),
                                custName = cleanCustomer,
                                remoteKey = "${batchTransactionId}_EMP_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = if (useVehicle) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                                vehicleId = sourceVehicle?.id,
                                vehicleName = sourceVehicle?.name.orEmpty(),
                                customerName = cleanCustomer,
                                isPendingEmptyReturn = useVehicle,
                                updatedAtMs = now,
                                lastOperationSummary = if (useVehicle) {
                                    "${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL} (${sourceVehicle?.name})"
                                } else {
                                    "Empty received from $cleanCustomer by ${actor.displayName}"
                                }
                            )
                            cylinderDao.update(updated)
                            if (useVehicle && sourceVehicle != null) {
                                createOrRefreshStaffEmptyPendingRecord(
                                    cyl = updated,
                                    actor = actor,
                                    vehicleId = sourceVehicle.id,
                                    vehicleName = sourceVehicle.name,
                                    customerName = cleanCustomer,
                                    businessDate = businessDate,
                                    now = now,
                                    keySuffix = "${batchTransactionId}_EXCH_$idx",
                                    extraNotes = cleanNotes
                                )
                            }
                            insertBatchScanLog(cyl, updated, "Customer Exchange (Empty In)", actor, businessDate, now, txId, cleanCustomer, "${batchTransactionId}_E_$idx", cleanNotes)
                        }

                        // 3. Auto-calculate & save Customer Empty Cylinder Pending strictly separated by
                        //    (productId, normalizedBrand) so Arab Gas & Emirates Gas NEVER mix!
                        var totalPendingCreated = 0
                        val fullByKey = fullDelivered.groupBy {
                            it.productId to QrInventoryAutomationConstants.normalizeBrandKey(it.companyName, it.productName)
                        }
                        val emptyByKey = emptyReturned.groupBy {
                            it.productId to QrInventoryAutomationConstants.normalizeBrandKey(it.companyName, it.productName)
                        }
                        val allKeys = (fullByKey.keys + emptyByKey.keys)
                        for (key in allKeys) {
                            val fList = fullByKey[key].orEmpty()
                            val eList = emptyByKey[key].orEmpty()
                            val pendingQty = (fList.size - eList.size).coerceAtLeast(0)
                            if (pendingQty > 0) {
                                totalPendingCreated += pendingQty
                                val sample = fList.first()
                                val brandSafe = key.second.replace(" ", "_")
                                smartDao.insertCustomerEmptyPending(
                                    CustomerEmptyPendingRecordEntity(
                                        recordKey = "${batchTransactionId}_PEND_${sample.productId}_$brandSafe",
                                        exchangeBatchCode = batchTransactionId,
                                        customerName = cleanCustomer,
                                        customerPhone = cleanPhone,
                                        productId = sample.productId,
                                        productName = sample.productName,
                                        categoryName = sample.gasCategory.displayName,
                                        brandCompany = sample.companyName,
                                        cylinderSize = sample.cylinderSize,
                                        fullDeliveredQty = fList.size,
                                        emptyReceivedQty = eList.size,
                                        emptyPendingQty = pendingQty,
                                        deliveredQrIdsCsv = fList.joinToString(",") { it.qrCodeId },
                                        returnedQrIdsCsv = eList.joinToString(",") { it.qrCodeId },
                                        vehicleId = sourceVehicle?.id,
                                        vehicleName = sourceVehicle?.name.orEmpty(),
                                        staffId = actor.id,
                                        staffName = actor.displayName,
                                        businessDate = businessDate,
                                        status = if (eList.isEmpty()) "OPEN" else "PARTIAL",
                                        notes = cleanNotes,
                                        createdAtMs = now,
                                        updatedAtMs = now
                                    )
                                )
                                // Mirror legacy Customer Pending Empty balance so existing Reports stay 100% synced!
                                recordAtomicStockTx(
                                    type = TransactionType.CUSTOMER_EMPTY_PENDING_ADD,
                                    productId = sample.productId,
                                    vehicleId = sourceVehicle?.id,
                                    qty = pendingQty,
                                    txNotes = "[QR Exchange Pending: $pendingQty empty due (${sample.companyName})] $cleanNotes".trim(),
                                    custName = cleanCustomer,
                                    remoteKey = "${batchTransactionId}_PENDTX_${sample.productId}_$brandSafe"
                                )
                            }
                        }
                        successSummary = buildString {
                            append("Customer Exchange saved for $cleanCustomer: ${fullDelivered.size} Full delivered, ${emptyReturned.size} Empty received.")
                            if (totalPendingCreated > 0) {
                                append(" Empty Pending tracked: $totalPendingCreated cylinder(s).")
                            }
                        }
                    }

                    SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION -> {
                        val useVehicle = sourceVehicle != null
                        var reducedPending = 0
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txType = if (useVehicle) TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER else TransactionType.STORE_EMPTY_FROM_CUSTOMER
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = sourceVehicle?.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Empty Collection] $cleanNotes".trim(),
                                custName = cleanCustomer,
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            // If customer has an open Empty Pending matching BOTH Product AND Brand (Arab Gas vs Emirates Gas), reduce it safely!
                            val matchingOpen = smartDao.getOpenPendingForCustomerAndProduct(cleanCustomer, cyl.productId)
                                .firstOrNull { rec ->
                                    rec.emptyPendingQty > 0 && QrInventoryAutomationConstants.isSameBrand(
                                        rec.brandCompany, rec.productName, cyl.companyName, cyl.productName
                                    )
                                }
                            if (matchingOpen != null) {
                                val newPending = (matchingOpen.emptyPendingQty - 1).coerceAtLeast(0)
                                val newReturnedCsv = listOf(matchingOpen.returnedQrIdsCsv, cyl.qrCodeId)
                                    .filter { it.isNotBlank() }
                                    .joinToString(",")
                                smartDao.updateCustomerEmptyPending(
                                    matchingOpen.copy(
                                        emptyReceivedQty = matchingOpen.emptyReceivedQty + 1,
                                        emptyPendingQty = newPending,
                                        returnedQrIdsCsv = newReturnedCsv,
                                        status = if (newPending == 0) "CLEARED" else "PARTIAL",
                                        updatedAtMs = now
                                    )
                                )
                                reducedPending++
                            }
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = if (useVehicle) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                                vehicleId = sourceVehicle?.id,
                                vehicleName = sourceVehicle?.name.orEmpty(),
                                customerName = cleanCustomer,
                                isPendingEmptyReturn = useVehicle,
                                updatedAtMs = now,
                                lastOperationSummary = if (useVehicle) {
                                    "${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL} (${sourceVehicle?.name})"
                                } else {
                                    "Empty collected from $cleanCustomer by ${actor.displayName}"
                                }
                            )
                            cylinderDao.update(updated)
                            if (useVehicle && sourceVehicle != null) {
                                createOrRefreshStaffEmptyPendingRecord(
                                    cyl = updated,
                                    actor = actor,
                                    vehicleId = sourceVehicle.id,
                                    vehicleName = sourceVehicle.name,
                                    customerName = cleanCustomer,
                                    businessDate = businessDate,
                                    now = now,
                                    keySuffix = "${batchTransactionId}_COLL_$idx",
                                    extraNotes = cleanNotes
                                )
                            }
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, cleanCustomer, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = buildString {
                            append("Collected ${validatedCylinders.size} Empty cylinder(s) from $cleanCustomer")
                            if (useVehicle && sourceVehicle != null) {
                                append(" into ${sourceVehicle.name} (${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL})")
                            } else {
                                append(" into Main Store")
                            }
                            if (reducedPending > 0) append(" • Reduced Customer Empty Pending by $reducedPending")
                            append(".")
                        }
                    }

                    SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN -> {
                        val useVehicle = sourceVehicle != null
                        var settledCount = 0
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            // STRICT BRAND & PRODUCT SEPARATION: Arab Gas NEVER settles Emirates Gas pending!
                            val openForProd = smartDao.getOpenPendingForCustomerAndProduct(cleanCustomer, cyl.productId)
                            val targetRecord = openForProd.firstOrNull { rec ->
                                rec.emptyPendingQty > 0 && QrInventoryAutomationConstants.isSameBrand(
                                    rec.brandCompany, rec.productName, cyl.companyName, cyl.productName
                                )
                            } ?: throw BatchAbortException(
                                "Brand/Product mismatch or zero remaining Empty Pending for '$cleanCustomer' on ${cyl.productName} (${cyl.companyName}). Arab Gas and Emirates Gas are tracked strictly separately. Entire batch rolled back."
                            )

                            val txType = if (useVehicle) TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER else TransactionType.STORE_EMPTY_FROM_CUSTOMER
                            val txId = recordAtomicStockTx(
                                type = txType,
                                productId = cyl.productId,
                                vehicleId = sourceVehicle?.id,
                                txNotes = "[QR:${cyl.qrCodeId} | Empty Pending Return for $cleanCustomer] $cleanNotes".trim(),
                                custName = cleanCustomer,
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val newEmptyReceived = targetRecord.emptyReceivedQty + 1
                            val newPending = (targetRecord.emptyPendingQty - 1).coerceAtLeast(0)
                            val newReturnedCsv = listOf(targetRecord.returnedQrIdsCsv, cyl.qrCodeId)
                                .filter { it.isNotBlank() }
                                .joinToString(",")
                            smartDao.updateCustomerEmptyPending(
                                targetRecord.copy(
                                    emptyReceivedQty = newEmptyReceived,
                                    emptyPendingQty = newPending,
                                    returnedQrIdsCsv = newReturnedCsv,
                                    status = if (newPending == 0) "CLEARED" else "PARTIAL",
                                    updatedAtMs = now
                                )
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = if (useVehicle) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                                vehicleId = sourceVehicle?.id,
                                vehicleName = sourceVehicle?.name.orEmpty(),
                                customerName = cleanCustomer,
                                isPendingEmptyReturn = useVehicle,
                                updatedAtMs = now,
                                lastOperationSummary = if (useVehicle) {
                                    "${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL} (${sourceVehicle?.name})"
                                } else {
                                    "Empty Pending Return settled for $cleanCustomer by ${actor.displayName}"
                                }
                            )
                            cylinderDao.update(updated)
                            if (useVehicle && sourceVehicle != null) {
                                createOrRefreshStaffEmptyPendingRecord(
                                    cyl = updated,
                                    actor = actor,
                                    vehicleId = sourceVehicle.id,
                                    vehicleName = sourceVehicle.name,
                                    customerName = cleanCustomer,
                                    businessDate = businessDate,
                                    now = now,
                                    keySuffix = "${batchTransactionId}_PREM_$idx",
                                    extraNotes = cleanNotes
                                )
                            }
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, cleanCustomer, "${batchTransactionId}_$idx", cleanNotes)
                            settledCount++
                        }
                        successSummary = if (useVehicle && sourceVehicle != null) {
                            "Settled $settledCount Customer Empty Pending cylinder(s) for $cleanCustomer into ${sourceVehicle.name} (${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL})."
                        } else {
                            "Settled $settledCount Customer Empty Pending cylinder(s) for $cleanCustomer."
                        }
                    }

                    SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT -> {
                        val plant = cleanSupplier.ifBlank { "Refill Plant" }
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val txId = recordAtomicStockTx(
                                type = TransactionType.STORE_EMPTY_DISPATCH,
                                productId = cyl.productId,
                                vehicleId = null,
                                txNotes = "[QR:${cyl.qrCodeId} | JINU Refill Empty Out → $plant] $cleanNotes".trim(),
                                purchaseCompany = plant,
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = CylinderLocationType.REFILL_PLANT,
                                vehicleId = null,
                                vehicleName = "",
                                supplierName = plant,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "JINU Refill Out → $plant by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            smartDao.insertJinuRefill(
                                JinuRefillOrderEntity(
                                    refillOrderKey = "${batchTransactionId}_REFILL_$idx",
                                    refillBatchCode = batchTransactionId,
                                    qrCodeId = cyl.qrCodeId,
                                    cylinderIdentityId = cyl.effectiveCylinderId,
                                    productId = cyl.productId,
                                    productName = cyl.productName,
                                    categoryName = cyl.gasCategory.displayName,
                                    brandCompany = cyl.companyName,
                                    cylinderSize = cyl.cylinderSize,
                                    supplierPlantName = plant,
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    businessDate = businessDate,
                                    issuedAtMs = now,
                                    status = "SENT_FOR_REFILL",
                                    issueTxId = txId,
                                    notes = cleanNotes
                                )
                            )
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, plant, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = "JINU Refilling: Issued ${validatedCylinders.size} Empty cylinder(s) from Main Store to $plant."
                    }

                    SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN -> {
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val openRefill = smartDao.getActiveRefillOrderForQr(cyl.qrCodeId)
                                ?: throw BatchAbortException("Cylinder '${cyl.qrCodeId}' was not issued for Refill or was already returned. Entire batch rolled back.")
                            val plant = cleanSupplier.ifBlank { openRefill.supplierPlantName }
                            val txId = recordAtomicStockTx(
                                type = TransactionType.STORE_FULL_INWARD,
                                productId = cyl.productId,
                                vehicleId = null,
                                txNotes = "[QR:${cyl.qrCodeId} | JINU Refill Return Full ← $plant] $cleanNotes".trim(),
                                purchaseCompany = plant,
                                remoteKey = "${batchTransactionId}_$idx"
                            )
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.MAIN_STORE,
                                vehicleId = null,
                                vehicleName = "",
                                supplierName = plant,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "JINU Refill Returned Full to Store by ${actor.displayName}"
                            )
                            cylinderDao.update(updated)
                            smartDao.updateJinuRefill(
                                openRefill.copy(
                                    status = "RETURNED_FULL",
                                    returnedAtMs = now,
                                    returnedByStaffId = actor.id,
                                    returnedByStaffName = actor.displayName,
                                    returnTxId = txId,
                                    notes = if (cleanNotes.isNotBlank()) "${openRefill.notes} | $cleanNotes".trim(' ', '|') else openRefill.notes
                                )
                            )
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, txId, plant, "${batchTransactionId}_$idx", cleanNotes)
                        }
                        successSummary = "JINU Refilling: Returned ${validatedCylinders.size} refilled Full cylinder(s) to Main Store."
                    }

                    SmartQrBatchWorkflow.OLD_EMPTY_COLLECTOR -> {
                        // STRICT RULE (Section 11 & 15): Old Empty Collection MUST NOT automatically add to usable Store Stock!
                        validatedCylinders.forEachIndexed { idx, cyl ->
                            val updated = cyl.copy(
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = CylinderLocationType.OLD_EMPTY_COLLECTION,
                                vehicleId = null,
                                vehicleName = "",
                                customerName = cleanCustomer.ifBlank { cyl.customerName },
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "Collected into Old Empty Collector by ${actor.displayName} (Awaiting Admin Verification)"
                            )
                            cylinderDao.update(updated)
                            smartDao.insertOldEmptyCollection(
                                OldEmptyCollectionEntity(
                                    collectionKey = "${batchTransactionId}_OLD_$idx",
                                    collectionBatchCode = batchTransactionId,
                                    qrCodeId = cyl.qrCodeId,
                                    cylinderIdentityId = cyl.effectiveCylinderId,
                                    productId = cyl.productId,
                                    productName = cyl.productName,
                                    categoryName = cyl.gasCategory.displayName,
                                    brandCompany = cyl.companyName,
                                    cylinderSize = cyl.cylinderSize,
                                    sourceCustomerName = cleanCustomer,
                                    sourcePhone = cleanPhone,
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    businessDate = businessDate,
                                    registrationType = "EXISTING_QR",
                                    verificationStatus = "PENDING_VERIFICATION",
                                    notes = cleanNotes,
                                    collectedAtMs = now
                                )
                            )
                            insertBatchScanLog(cyl, updated, workflow.title, actor, businessDate, now, null, cleanCustomer, "${batchTransactionId}_$idx", "Old Empty Collection (Not added to usable Store Stock yet)")
                        }
                        successSummary = "Old Empty Collector: Recorded ${validatedCylinders.size} Old Empty cylinder(s). Held separately until Admin verification (usable Store Stock unchanged)."
                    }
                }

                // Record batch-level idempotency & audit event
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "BATCH_$batchTransactionId",
                        transactionId = batchTransactionId,
                        activeQrCodeId = validatedCylinders.joinToString(",") { it.qrCodeId }.take(240),
                        eventType = "BATCH_SAVE_${workflow.name}",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        details = successSummary,
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
            }
            return OperationResult.Success(successSummary)
        } catch (abort: BatchAbortException) {
            return OperationResult.ValidationError(abort.message ?: "Batch validation failed; zero stock changed.")
        } catch (e: Exception) {
            return OperationResult.ValidationError("Batch save rolled back (zero stock changed): ${e.localizedMessage ?: "Database error"}")
        }
    }

    // =========================================================================
    // 3. DAMAGED QR STICKER REPLACEMENT – BOTH FULL & EMPTY CYLINDERS (SEC 14)
    // =========================================================================

    /**
     * Replaces a damaged QR sticker on an existing FULL or EMPTY cylinder using an unused Spare QR
     * allocated to the Staff member (or Admin).
     * - If [oldQrReadable] is true: swaps immediately inside an atomic transaction.
     * - If [oldQrReadable] is false (unreadable/missing sticker): Staff must select the verified existing
     *   cylinder identity (never guessed!) and if Actor is Staff, creates a PENDING_ADMIN_VERIFICATION request
     *   so Admin verifies before finalizing the swap.
     * - GUARANTEES:
     *   * Works for BOTH Full and Empty cylinders
     *   * Old QR is permanently marked RETIRED/replaced and blocked from future scanning
     *   * New Spare QR becomes the ONLY active QR for that cylinder
     *   * Preserves EXACT original cylinderIdentityId, product, brand, size, Full/Empty status, location, and ALL history
     *   * ZERO stock change & ZERO new cylinder created!
     */
    suspend fun submitDamagedQrReplacement(
        actor: UserAccountEntity,
        rawOldQrCodeId: String,
        rawNewSpareQrCodeId: String,
        oldQrReadable: Boolean,
        reason: String = "Damaged QR sticker replaced",
        businessDate: String = todayDate()
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("View-Only / Guest accounts cannot replace QR stickers.")
        }
        val oldQrId = QrInventoryCoordinator.normalizeQrCodeId(rawOldQrCodeId)
        val newSpareQrId = QrInventoryCoordinator.normalizeQrCodeId(rawNewSpareQrCodeId)
        if (oldQrId.isBlank() || newSpareQrId.isBlank()) {
            return OperationResult.ValidationError("Both Existing Cylinder QR and New Spare QR must be specified.")
        }
        if (oldQrId.equals(newSpareQrId, ignoreCase = true)) {
            return OperationResult.ValidationError("New Spare QR cannot be identical to the Old Damaged QR.")
        }

        val existingCylinder = cylinderDao.getByQrCodeId(oldQrId)
            ?: return OperationResult.ValidationError("Existing cylinder '$oldQrId' not found. System never guesses cylinder identity.")
        if (!existingCylinder.isActive || existingCylinder.replacedByQrCodeId.isNotBlank()) {
            return OperationResult.ValidationError("Cylinder QR '$oldQrId' was already replaced or retired.")
        }

        // Validate New Spare QR
        val newSticker = qrSerialDao.getStickerByQrId(newSpareQrId)
            ?: return OperationResult.ValidationError("New QR '$newSpareQrId' is not an official C&A GAS QR sticker.")
        if (newSticker.status != QrStickerStatus.UNUSED.name) {
            return OperationResult.ValidationError("New QR '$newSpareQrId' is already ${newSticker.status} and cannot be reused.")
        }
        if (cylinderDao.getByQrCodeId(newSpareQrId) != null) {
            return OperationResult.ValidationError("New QR '$newSpareQrId' is already assigned to another cylinder.")
        }
        if (actor.role == UserRole.STAFF) {
            if (newSticker.allocatedToStaffId != actor.id) {
                return OperationResult.ValidationError("Spare QR '$newSpareQrId' is not allocated to ${actor.displayName}. Use only your allocated Spare QR.")
            }
            if (!newSticker.isSpareSticker) {
                return OperationResult.ValidationError("QR '$newSpareQrId' is not a Spare QR sticker. Use an unused Spare QR allocated to you.")
            }
        }

        val cleanReason = reason.trim().ifBlank { "Damaged QR sticker replaced" }
        val now = System.currentTimeMillis()
        val repCode = "QREP-${SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(now))}-${(100..999).random()}"

        // Unreadable old QR submitted by Staff -> requires Admin verification before finalizing!
        val needsAdminVerify = !oldQrReadable && actor.role != UserRole.ADMIN

        if (needsAdminVerify) {
            db.withTransaction {
                qrSerialDao.updateSticker(
                    newSticker.copy(
                        status = QrStickerStatus.PENDING_REGISTRATION.name,
                        assignedProductId = existingCylinder.productId,
                        assignedProductName = existingCylinder.productName,
                        updatedAtMs = now
                    )
                )
                smartDao.insertReplacement(
                    QrReplacementHistoryEntity(
                        replacementCode = repCode,
                        cylinderIdentityId = existingCylinder.effectiveCylinderId,
                        oldQrCodeId = existingCylinder.qrCodeId,
                        newQrCodeId = newSpareQrId,
                        productId = existingCylinder.productId,
                        productName = existingCylinder.productName,
                        categoryName = existingCylinder.gasCategory.displayName,
                        brandCompany = existingCylinder.companyName,
                        cylinderSize = existingCylinder.cylinderSize,
                        fillStatus = existingCylinder.fillStatus.name,
                        locationType = existingCylinder.locationType.name,
                        locationLabel = existingCylinder.locationDisplayLabel,
                        oldQrReadable = false,
                        requiresAdminVerification = true,
                        status = "PENDING_ADMIN_VERIFICATION",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        reason = cleanReason,
                        timestampMs = now
                    )
                )
                notificationDao.insertIgnore(
                    AppNotificationEntity(
                        remoteId = "QREP_PEND_$repCode",
                        targetScope = "ADMIN_OWNER",
                        targetStaffId = 0L,
                        category = NotificationCategory.STORE_APPROVAL.name,
                        title = "UNREADABLE QR REPLACEMENT – ADMIN VERIFICATION REQUIRED",
                        message = "${actor.displayName} requested replacing unreadable QR ${existingCylinder.qrCodeId} (${existingCylinder.fillStatus.label} ${existingCylinder.productName}) with Spare QR $newSpareQrId.",
                        isUrgent = true,
                        createdAtMs = now
                    )
                )
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "QREP_REQ_$repCode",
                        transactionId = repCode,
                        cylinderIdentityId = existingCylinder.effectiveCylinderId,
                        activeQrCodeId = existingCylinder.qrCodeId,
                        relatedQrCodeId = newSpareQrId,
                        eventType = "QR_REPLACEMENT_PENDING_VERIFY",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = existingCylinder.fillStatus.name,
                        newStatus = existingCylinder.fillStatus.name,
                        previousLocation = existingCylinder.locationDisplayLabel,
                        newLocation = existingCylinder.locationDisplayLabel,
                        details = "Unreadable old QR replacement submitted for Admin verification ($cleanReason). Stock unchanged.",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
            }
            return OperationResult.Success(
                "Replacement request $repCode submitted for Admin Verification (${existingCylinder.qrCodeId} → $newSpareQrId). Stock unchanged."
            )
        }

        // Immediate atomic swap (old QR readable OR executed directly by Admin)
        executeAtomicQrSwap(
            existingCylinder = existingCylinder,
            newSticker = newSticker,
            actor = actor,
            verifiedByAdminName = if (actor.role == UserRole.ADMIN) actor.displayName else "Direct Scan Verified",
            oldQrReadable = oldQrReadable,
            reason = cleanReason,
            repCode = repCode,
            pendingRecord = null,
            businessDate = businessDate,
            now = now
        )
        return OperationResult.Success(
            "Damaged QR replaced: ${existingCylinder.qrCodeId} (RETIRED) → $newSpareQrId (ACTIVE) for ${existingCylinder.fillStatus.label} ${existingCylinder.productName}. Same cylinder identity & history preserved; zero stock change."
        )
    }

    suspend fun approvePendingQrReplacement(
        admin: UserAccountEntity,
        replacementId: Long,
        businessDate: String = todayDate()
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can verify and approve unreadable QR replacements.")
        }
        val req = smartDao.getReplacementById(replacementId)
            ?: return OperationResult.ValidationError("Replacement request not found.")
        if (req.status != "PENDING_ADMIN_VERIFICATION") {
            return OperationResult.ValidationError("Replacement request ${req.replacementCode} is already ${req.status}.")
        }
        val existingCylinder = cylinderDao.getByQrCodeId(req.oldQrCodeId)
            ?: return OperationResult.ValidationError("Original cylinder ${req.oldQrCodeId} no longer exists.")
        if (!existingCylinder.isActive) {
            return OperationResult.ValidationError("Original cylinder ${req.oldQrCodeId} was already retired/replaced.")
        }
        val newSticker = qrSerialDao.getStickerByQrId(req.newQrCodeId)
            ?: return OperationResult.ValidationError("Spare sticker ${req.newQrCodeId} not found.")

        executeAtomicQrSwap(
            existingCylinder = existingCylinder,
            newSticker = newSticker,
            actor = admin,
            verifiedByAdminName = admin.displayName,
            oldQrReadable = false,
            reason = req.reason,
            repCode = req.replacementCode,
            pendingRecord = req,
            businessDate = businessDate,
            now = System.currentTimeMillis()
        )
        return OperationResult.Success(
            "Admin verified & completed QR replacement ${req.oldQrCodeId} → ${req.newQrCodeId} (${existingCylinder.fillStatus.label} ${existingCylinder.productName}). Zero stock change."
        )
    }

    suspend fun rejectPendingQrReplacement(
        admin: UserAccountEntity,
        replacementId: Long,
        reason: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can reject QR replacement requests.")
        }
        val req = smartDao.getReplacementById(replacementId)
            ?: return OperationResult.ValidationError("Replacement request not found.")
        if (req.status != "PENDING_ADMIN_VERIFICATION") {
            return OperationResult.ValidationError("Request is already ${req.status}.")
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            smartDao.updateReplacement(
                req.copy(
                    status = "REJECTED",
                    verifiedByAdminName = admin.displayName,
                    verifiedAtMs = now,
                    reason = "${req.reason} | Rejected: ${reason.trim().ifBlank { "Verification failed" }}"
                )
            )
            qrSerialDao.getStickerByQrId(req.newQrCodeId)?.let { st ->
                qrSerialDao.updateSticker(
                    st.copy(
                        status = QrStickerStatus.UNUSED.name,
                        assignedProductId = null,
                        assignedProductName = "",
                        updatedAtMs = now
                    )
                )
            }
        }
        return OperationResult.Success("Rejected QR replacement ${req.replacementCode}; spare QR ${req.newQrCodeId} returned to UNUSED.")
    }

    private suspend fun executeAtomicQrSwap(
        existingCylinder: CylinderQrEntity,
        newSticker: QrStickerItemEntity,
        actor: UserAccountEntity,
        verifiedByAdminName: String,
        oldQrReadable: Boolean,
        reason: String,
        repCode: String,
        pendingRecord: QrReplacementHistoryEntity?,
        businessDate: String,
        now: Long
    ) {
        val identityId = existingCylinder.effectiveCylinderId
        db.withTransaction {
            // 1. Permanently retire the old QR in cylinder_qr_registry (keeps full history link)
            cylinderDao.update(
                existingCylinder.copy(
                    isActive = false,
                    cylinderIdentityId = identityId,
                    replacedByQrCodeId = newSticker.qrCodeId,
                    updatedAtMs = now,
                    lastOperationSummary = "QR RETIRED – Replaced by ${newSticker.qrCodeId} ($reason)"
                )
            )
            // 2. Link the new Spare QR to the EXACT SAME physical cylinder identity, status & location
            cylinderDao.insert(
                existingCylinder.copy(
                    qrCodeId = newSticker.qrCodeId,
                    cylinderIdentityId = identityId,
                    replacedByQrCodeId = "",
                    isActive = true,
                    updatedAtMs = now,
                    lastOperationSummary = "Active QR (Replaced damaged ${existingCylinder.qrCodeId})"
                )
            )
            // 3. Permanently mark old sticker RETIRED (blocked from ever being reactivated/reused)
            qrSerialDao.getStickerByQrId(existingCylinder.qrCodeId)?.let { oldSt ->
                qrSerialDao.updateSticker(
                    oldSt.copy(
                        status = QrStickerStatus.RETIRED.name,
                        replacedByQrId = newSticker.qrCodeId,
                        retiredReason = reason,
                        updatedAtMs = now
                    )
                )
            }
            // 4. Mark new Spare sticker ASSIGNED
            qrSerialDao.updateSticker(
                newSticker.copy(
                    status = QrStickerStatus.ASSIGNED.name,
                    assignedProductId = existingCylinder.productId,
                    assignedProductName = existingCylinder.productName,
                    updatedAtMs = now
                )
            )
            // 5. Update or insert Replacement History record
            if (pendingRecord != null) {
                smartDao.updateReplacement(
                    pendingRecord.copy(
                        status = "COMPLETED",
                        verifiedByAdminName = verifiedByAdminName,
                        verifiedAtMs = now
                    )
                )
            } else {
                smartDao.insertReplacement(
                    QrReplacementHistoryEntity(
                        replacementCode = repCode,
                        cylinderIdentityId = identityId,
                        oldQrCodeId = existingCylinder.qrCodeId,
                        newQrCodeId = newSticker.qrCodeId,
                        productId = existingCylinder.productId,
                        productName = existingCylinder.productName,
                        categoryName = existingCylinder.gasCategory.displayName,
                        brandCompany = existingCylinder.companyName,
                        cylinderSize = existingCylinder.cylinderSize,
                        fillStatus = existingCylinder.fillStatus.name,
                        locationType = existingCylinder.locationType.name,
                        locationLabel = existingCylinder.locationDisplayLabel,
                        oldQrReadable = oldQrReadable,
                        requiresAdminVerification = !oldQrReadable,
                        status = "COMPLETED",
                        staffId = actor.id,
                        staffName = actor.displayName,
                        verifiedByAdminName = verifiedByAdminName,
                        verifiedAtMs = now,
                        reason = reason,
                        timestampMs = now
                    )
                )
            }
            // 6. Log scan history & audit event (ZERO stock transactions!)
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "QREP_LOG_${repCode}_$now",
                    qrCodeId = newSticker.qrCodeId,
                    operationCode = "DAMAGED_QR_REPLACEMENT",
                    operationTitle = "Damaged QR Sticker Replaced (${existingCylinder.fillStatus.label})",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = existingCylinder.productId,
                    productName = existingCylinder.productName,
                    beforeStatus = "${existingCylinder.qrCodeId} (${existingCylinder.fillStatus.label} @ ${existingCylinder.locationDisplayLabel})",
                    afterStatus = "${newSticker.qrCodeId} (${existingCylinder.fillStatus.label} @ ${existingCylinder.locationDisplayLabel})",
                    stockMovementSummary = "Zero Stock Change • Cylinder Identity $identityId Preserved",
                    counterpartyName = verifiedByAdminName,
                    notes = reason
                )
            )
            smartDao.insertAuditEventIgnore(
                QrSmartAuditEventEntity(
                    eventKey = "QREP_DONE_$repCode",
                    transactionId = repCode,
                    cylinderIdentityId = identityId,
                    activeQrCodeId = newSticker.qrCodeId,
                    relatedQrCodeId = existingCylinder.qrCodeId,
                    eventType = "QR_REPLACEMENT_COMPLETED",
                    actorId = actor.id,
                    actorName = actor.displayName,
                    actorRole = actor.role.name,
                    previousStatus = existingCylinder.fillStatus.name,
                    newStatus = existingCylinder.fillStatus.name,
                    previousLocation = existingCylinder.locationDisplayLabel,
                    newLocation = existingCylinder.locationDisplayLabel,
                    details = "Replaced damaged QR ${existingCylinder.qrCodeId} (RETIRED) with ${newSticker.qrCodeId} (ACTIVE) on same cylinder $identityId. Verified by $verifiedByAdminName. Zero stock change.",
                    businessDate = businessDate,
                    timestampMs = now
                )
            )
        }
    }

    // =========================================================================
    // 4. NEW OLD EMPTY CYLINDER REGISTRATION USING SPARE QR (SECTION 15)
    // =========================================================================

    /**
     * Registers a NEW Old Empty Cylinder that currently has NO QR code using Staff's allocated unused Spare QR.
     * STRICT GUARANTEES (Section 15):
     * - Creates a BRAND NEW cylinder identity (NOT treated as damaged QR replacement!)
     * - Sets Fill Status = EMPTY, Location = OLD_EMPTY_COLLECTION
     * - Marks Staff's Spare QR sticker ASSIGNED so it cannot be reused
     * - Records inside OldEmptyCollectionEntity (registrationType = NEW_SPARE_QR_REGISTRATION, verificationStatus = PENDING_VERIFICATION)
     * - DOES NOT automatically add to usable Store Stock until Admin explicitly processes it!
     */
    suspend fun registerNewOldEmptyWithSpareQr(
        actor: UserAccountEntity,
        rawSpareQrCodeId: String,
        productId: Long,
        brandCompany: String,
        cylinderSizeOverride: String,
        sourceCustomerName: String = "",
        sourcePhone: String = "",
        notes: String = "",
        businessDate: String = todayDate()
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("View-Only / Guest accounts cannot register Old Empty cylinders.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawSpareQrCodeId)
        val sticker = qrSerialDao.getStickerByQrId(qrId)
            ?: return OperationResult.ValidationError("QR '$qrId' is not an official C&A GAS QR sticker.")
        if (sticker.status != QrStickerStatus.UNUSED.name) {
            return OperationResult.ValidationError("QR '$qrId' is already ${sticker.status} and cannot be reused.")
        }
        if (cylinderDao.getByQrCodeId(qrId) != null) {
            return OperationResult.ValidationError("QR '$qrId' is already linked to an existing cylinder.")
        }
        if (actor.role == UserRole.STAFF) {
            if (sticker.allocatedToStaffId != actor.id) {
                return OperationResult.ValidationError("Spare QR '$qrId' is not allocated to ${actor.displayName}.")
            }
            if (!sticker.isSpareSticker) {
                return OperationResult.ValidationError("QR '$qrId' is not a Spare QR. Use an unused Spare QR allocated to you.")
            }
        }
        val product = productDao.getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found in Product Master.")

        val now = System.currentTimeMillis()
        val cleanBrand = brandCompany.trim().ifBlank { "C&A GAS" }
        val cleanSize = cylinderSizeOverride.trim().ifBlank { product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel } }
        val cleanCustomer = sourceCustomerName.trim()
        val cleanNotes = notes.trim()
        val batchCode = "OLD-SPARE-${SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(now))}-${(100..999).random()}"

        db.withTransaction {
            val newCylinder = CylinderQrEntity(
                qrCodeId = qrId,
                companyName = cleanBrand,
                productId = product.id,
                productName = product.name,
                cylinderSize = cleanSize,
                gasCategory = product.category,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.OLD_EMPTY_COLLECTION,
                customerName = cleanCustomer,
                isPendingEmptyReturn = false,
                isActive = true,
                createdAtMs = now,
                updatedAtMs = now,
                lastOperationSummary = "New Old Empty Registered with Spare QR by ${actor.displayName}",
                cylinderIdentityId = qrId,
                replacedByQrCodeId = ""
            )
            cylinderDao.insert(newCylinder)
            qrSerialDao.updateSticker(
                sticker.copy(
                    status = QrStickerStatus.ASSIGNED.name,
                    assignedProductId = product.id,
                    assignedProductName = product.name,
                    updatedAtMs = now
                )
            )
            smartDao.insertOldEmptyCollection(
                OldEmptyCollectionEntity(
                    collectionKey = "${batchCode}_$qrId",
                    collectionBatchCode = batchCode,
                    qrCodeId = qrId,
                    cylinderIdentityId = qrId,
                    productId = product.id,
                    productName = product.name,
                    categoryName = product.category.displayName,
                    brandCompany = cleanBrand,
                    cylinderSize = cleanSize,
                    sourceCustomerName = cleanCustomer,
                    sourcePhone = sourcePhone.trim(),
                    staffId = actor.id,
                    staffName = actor.displayName,
                    businessDate = businessDate,
                    registrationType = "NEW_SPARE_QR_REGISTRATION",
                    verificationStatus = "PENDING_VERIFICATION",
                    notes = cleanNotes,
                    collectedAtMs = now
                )
            )
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "OLD_NEW_SPARE_${qrId}_$now",
                    qrCodeId = qrId,
                    operationCode = "OLD_EMPTY_NEW_SPARE_REGISTRATION",
                    operationTitle = "New Old Empty Cylinder Registered (Spare QR)",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = product.id,
                    productName = product.name,
                    beforeStatus = "Unlabelled Old Empty",
                    afterStatus = "EMPTY @ Old Empty Collection (Pending Admin Verification)",
                    stockMovementSummary = "New Cylinder Identity Created • Usable Store Stock Unchanged",
                    counterpartyName = cleanCustomer,
                    notes = cleanNotes
                )
            )
            smartDao.insertAuditEventIgnore(
                QrSmartAuditEventEntity(
                    eventKey = "OLD_SPARE_AUD_${batchCode}_$qrId",
                    transactionId = batchCode,
                    cylinderIdentityId = qrId,
                    activeQrCodeId = qrId,
                    eventType = "OLD_EMPTY_NEW_SPARE_REG",
                    actorId = actor.id,
                    actorName = actor.displayName,
                    actorRole = actor.role.name,
                    previousStatus = "UNLABELLED",
                    newStatus = "EMPTY",
                    previousLocation = "EXTERNAL",
                    newLocation = "Old Empty Collection",
                    details = "Registered NEW Old Empty Cylinder $qrId (${product.name}, $cleanBrand, $cleanSize) using Staff Spare QR. NOT a replacement; NOT added to usable Store Stock.",
                    businessDate = businessDate,
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success(
            "Registered NEW Old Empty Cylinder '$qrId' (${product.name} • $cleanBrand) in Old Empty Collection. Usable Store Stock unchanged until Admin verification."
        )
    }

    /**
     * Admin-only authorized workflow to verify an Old Empty Collection cylinder and optionally move it
     * into usable Main Store Empty stock (+1 Store Empty Inward).
     */
    suspend fun processOldEmptyCollection(
        admin: UserAccountEntity,
        collectionId: Long,
        moveToUsableStoreStock: Boolean,
        businessDate: String = todayDate(),
        notes: String = ""
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can verify or move Old Empty Collection cylinders into usable Store Stock.")
        }
        val rec = smartDao.getOldEmptyById(collectionId)
            ?: return OperationResult.ValidationError("Old Empty Collection record not found.")
        if (rec.verificationStatus == "MOVED_TO_USABLE_STORE_STOCK") {
            return OperationResult.ValidationError("Cylinder ${rec.qrCodeId} was already moved to usable Store Stock.")
        }
        val cyl = cylinderDao.getByQrCodeId(rec.qrCodeId)
            ?: return OperationResult.ValidationError("Cylinder ${rec.qrCodeId} not found in QR registry.")

        val now = System.currentTimeMillis()
        val cleanNotes = notes.trim()

        db.withTransaction {
            val activeMode = db.adminManualSalesDao().getOperatingModeOnce()?.operatingMode
            val activeLedgerMode = StockCalculator.normalizeLedgerMode(activeMode)
            if (moveToUsableStoreStock) {
                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.STORE_EMPTY_INWARD,
                        productId = rec.productId,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = admin.id,
                        staffName = admin.displayName,
                        quantity = 1,
                        notes = "[QR:${rec.qrCodeId} | Admin Verified Old Empty → Usable Store Stock] $cleanNotes".trim(),
                        remoteId = "OLD_TO_STORE_${rec.id}_$now",
                        operatingMode = activeLedgerMode
                    )
                )
                cylinderDao.update(
                    cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = CylinderLocationType.MAIN_STORE,
                        updatedAtMs = now,
                        lastOperationSummary = "Moved from Old Empty Collection to Usable Main Store Stock by ${admin.displayName}"
                    )
                )
                smartDao.updateOldEmptyCollection(
                    rec.copy(
                        verificationStatus = "MOVED_TO_USABLE_STORE_STOCK",
                        processedByAdminName = admin.displayName,
                        processedAtMs = now,
                        linkedStoreInwardTxId = txId,
                        notes = if (cleanNotes.isNotBlank()) "${rec.notes} | $cleanNotes".trim(' ', '|') else rec.notes
                    )
                )
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "OLD_MOVE_${rec.id}_$now",
                        transactionId = "OLD_TO_STORE_${rec.id}",
                        cylinderIdentityId = cyl.effectiveCylinderId,
                        activeQrCodeId = cyl.qrCodeId,
                        eventType = "OLD_EMPTY_MOVED_TO_STORE",
                        actorId = admin.id,
                        actorName = admin.displayName,
                        actorRole = admin.role.name,
                        previousStatus = "EMPTY",
                        newStatus = "EMPTY",
                        previousLocation = "Old Empty Collection",
                        newLocation = "Main Store",
                        details = "Admin verified Old Empty ${rec.qrCodeId} (${rec.productName}) and moved +1 Empty to usable Main Store Stock.",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
            } else {
                smartDao.updateOldEmptyCollection(
                    rec.copy(
                        verificationStatus = "VERIFIED_HOLD",
                        processedByAdminName = admin.displayName,
                        processedAtMs = now,
                        notes = if (cleanNotes.isNotBlank()) "${rec.notes} | $cleanNotes".trim(' ', '|') else rec.notes
                    )
                )
            }
        }
        return if (moveToUsableStoreStock) {
            OperationResult.Success("Verified ${rec.qrCodeId} (${rec.productName}) and moved +1 Empty into usable Main Store Stock.")
        } else {
            OperationResult.Success("Marked ${rec.qrCodeId} as Admin-Verified (held in Old Empty Collection; Store Stock unchanged).")
        }
    }

    // =========================================================================
    // 8. INLINE MISSING / DAMAGED QR STICKER GENERATION & REPLACEMENT (SEC 9)
    // =========================================================================

    /**
     * Generates 1 or multiple new unique official C&A GAS QR codes directly inside Empty Receive,
     * Smart Batch QR, or Smart Exchange without requiring Admin pre-registration!
     * - If [oldQrCodeId] is provided and exists: atomically retires the old QR (`isActive = false`,
     *   `replacedByQrCodeId = newQrId`, old sticker `RETIRED`), preserves the exact cylinder identity
     *   & historical tracking, and guarantees NEVER 2 active QR codes for the same cylinder.
     * - If [oldQrCodeId] is blank (missing/unreadable sticker): binds [count] newly generated unique
     *   QRs to [productId] as EMPTY cylinders at CUSTOMER (ready to scan & verify immediately in the
     *   same transaction), with ZERO stock balance change until the batch is saved!
     * - Logs complete immutable replacement & audit trail (Staff/Admin ID, vehicle, date, time, reason).
     */
    suspend fun generateAndBindReplacementQrsInline(
        actor: UserAccountEntity,
        productId: Long,
        count: Int = 1,
        oldQrCodeId: String = "",
        brandCompanyOverride: String = "",
        customerName: String = "",
        vehicleId: Long? = null,
        reason: String = "Missing or damaged QR sticker replaced inline",
        businessDate: String = todayDate()
    ): Pair<OperationResult, InlineQrReplacementBatchResult?> {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner / Supervisor / Guest accounts cannot generate replacement QR codes.") to null
        }
        if (count !in 1..50) {
            return OperationResult.ValidationError("Replacement QR count must be between 1 and 50.") to null
        }
        val cleanOldQr = QrInventoryCoordinator.normalizeQrCodeId(oldQrCodeId)
        if (cleanOldQr.isNotBlank() && count != 1) {
            return OperationResult.ValidationError("Replacing a specific existing QR code ('$cleanOldQr') must generate exactly 1 replacement QR.") to null
        }
        val product = db.productDao().getProductById(productId)
            ?: return OperationResult.ValidationError("Select a valid gas product before generating a replacement QR.") to null
        val vehicle = vehicleId?.let { vehicleDao.getVehicleById(it) }
            ?: if (actor.role == UserRole.STAFF) vehicleDao.getVehicleByStaffUserId(actor.id) else null

        val existingOldCylinder = if (cleanOldQr.isNotBlank()) {
            val found = cylinderDao.getByQrCodeId(cleanOldQr)
                ?: return OperationResult.ValidationError("Old QR '$cleanOldQr' was not found in the cylinder registry.") to null
            if (!found.isActive || found.replacedByQrCodeId.isNotBlank()) {
                return OperationResult.ValidationError("Old QR '$cleanOldQr' was already replaced or retired (Active QR: ${found.replacedByQrCodeId.ifBlank { "None" }}).") to null
            }
            found
        } else null

        val now = System.currentTimeMillis()
        val cleanReason = reason.trim().ifBlank { "Missing or damaged QR sticker replaced inline" }
        val cleanCustomer = customerName.trim()
        val generatedQrs = mutableListOf<String>()
        var retiredQr: String? = null

        db.withTransaction {
            val state = qrSerialDao.getSerialStateOnce() ?: QrSerialStateEntity(id = 1)
            var nextSerial = maxOf(state.lastAllocatedSerial, qrSerialDao.getMaxAllocatedSerialNumber())
            val prefix = state.prefix.ifBlank { "CAG" }
            val batchCode = "INLINE-QR-${SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(now))}-${(100..999).random()}"

            val resolvedBrand = brandCompanyOverride.trim().ifBlank {
                existingOldCylinder?.companyName?.ifBlank { null }
                    ?: when {
                        product.name.contains("Arab Gas", ignoreCase = true) -> "Arab Gas"
                        product.name.contains("Emirates Gas", ignoreCase = true) -> "Emirates Gas"
                        else -> "C&A GAS"
                    }
            }
            val resolvedSize = existingOldCylinder?.cylinderSize?.ifBlank { null }
                ?: product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel }

            repeat(count) { idx ->
                var newQrId: String
                do {
                    nextSerial++
                    newQrId = QrMasterWorkflowCoordinator.formatQrSerial(prefix, nextSerial)
                } while (cylinderDao.getByQrCodeId(newQrId) != null || qrSerialDao.getStickerByQrId(newQrId) != null)

                qrSerialDao.insertStickers(
                    listOf(
                        QrStickerItemEntity(
                            qrCodeId = newQrId,
                            serialNumber = nextSerial,
                            batchCode = batchCode,
                            status = QrStickerStatus.ASSIGNED.name,
                            assignedProductId = existingOldCylinder?.productId ?: product.id,
                            assignedProductName = existingOldCylinder?.productName ?: product.name,
                            isSpareSticker = false,
                            allocatedToStaffId = actor.id,
                            allocatedToStaffName = actor.displayName,
                            printCount = 1,
                            reprintCount = 0,
                            createdAtMs = now,
                            updatedAtMs = now
                        )
                    )
                )

                if (existingOldCylinder != null && idx == 0) {
                    val identity = existingOldCylinder.effectiveCylinderId
                    val repCode = "QREP-INL-${SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(now))}-${(100..999).random()}"

                    // 1. Permanently retire old QR so NEVER 2 active QRs exist for the same cylinder
                    cylinderDao.update(
                        existingOldCylinder.copy(
                            isActive = false,
                            replacedByQrCodeId = newQrId,
                            updatedAtMs = now,
                            lastOperationSummary = "RETIRED & Replaced inline by $newQrId (${actor.displayName}): $cleanReason"
                        )
                    )
                    qrSerialDao.getStickerByQrId(existingOldCylinder.qrCodeId)?.let { oldSticker ->
                        qrSerialDao.updateSticker(
                            oldSticker.copy(
                                status = QrStickerStatus.RETIRED.name,
                                replacedByQrId = newQrId,
                                retiredReason = cleanReason,
                                updatedAtMs = now
                            )
                        )
                    }

                    // 2. Insert replacement active QR preserving exact cylinderIdentityId & current state
                    cylinderDao.insert(
                        existingOldCylinder.copy(
                            qrCodeId = newQrId,
                            cylinderIdentityId = identity,
                            replacedByQrCodeId = "",
                            isActive = true,
                            updatedAtMs = now,
                            lastOperationSummary = "Inline Replacement QR (replaces ${existingOldCylinder.qrCodeId}) by ${actor.displayName}"
                        )
                    )

                    smartDao.insertReplacement(
                        QrReplacementHistoryEntity(
                            replacementCode = repCode,
                            cylinderIdentityId = identity,
                            oldQrCodeId = existingOldCylinder.qrCodeId,
                            newQrCodeId = newQrId,
                            productId = existingOldCylinder.productId,
                            productName = existingOldCylinder.productName,
                            categoryName = existingOldCylinder.gasCategory.displayName,
                            brandCompany = existingOldCylinder.companyName,
                            cylinderSize = existingOldCylinder.cylinderSize,
                            fillStatus = existingOldCylinder.fillStatus.name,
                            locationType = existingOldCylinder.locationType.name,
                            locationLabel = existingOldCylinder.locationDisplayLabel,
                            oldQrReadable = true,
                            requiresAdminVerification = false,
                            status = "COMPLETED",
                            staffId = actor.id,
                            staffName = actor.displayName,
                            verifiedByAdminName = actor.displayName,
                            verifiedAtMs = now,
                            reason = cleanReason,
                            timestampMs = now
                        )
                    )
                    smartDao.insertAuditEventIgnore(
                        QrSmartAuditEventEntity(
                            eventKey = "INLINE_QREP_${repCode}_$idx",
                            transactionId = repCode,
                            cylinderIdentityId = identity,
                            activeQrCodeId = newQrId,
                            relatedQrCodeId = existingOldCylinder.qrCodeId,
                            eventType = "INLINE_QR_REPLACEMENT",
                            actorId = actor.id,
                            actorName = actor.displayName,
                            actorRole = actor.role.name,
                            previousStatus = existingOldCylinder.fillStatus.name,
                            newStatus = existingOldCylinder.fillStatus.name,
                            previousLocation = existingOldCylinder.locationDisplayLabel,
                            newLocation = existingOldCylinder.locationDisplayLabel,
                            details = "Inline QR replacement: ${existingOldCylinder.qrCodeId} retired → $newQrId active (${vehicle?.name ?: "Store"}). Reason: $cleanReason. Stock unchanged.",
                            businessDate = businessDate,
                            timestampMs = now
                        )
                    )
                    retiredQr = existingOldCylinder.qrCodeId
                } else {
                    val identity = "CYL-$newQrId"
                    val newCyl = CylinderQrEntity(
                        qrCodeId = newQrId,
                        cylinderIdentityId = identity,
                        companyName = resolvedBrand,
                        productId = product.id,
                        productName = product.name,
                        cylinderSize = resolvedSize,
                        gasCategory = product.category,
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = CylinderLocationType.CUSTOMER,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        isPendingEmptyReturn = false,
                        isActive = true,
                        createdAtMs = now,
                        updatedAtMs = now,
                        lastOperationSummary = "Inline Replacement QR created for missing/damaged sticker by ${actor.displayName}"
                    )
                    cylinderDao.insert(newCyl)
                    smartDao.insertReplacement(
                        QrReplacementHistoryEntity(
                            replacementCode = "QNEW-$newQrId-$now",
                            cylinderIdentityId = identity,
                            oldQrCodeId = "MISSING_STICKER",
                            newQrCodeId = newQrId,
                            productId = product.id,
                            productName = product.name,
                            categoryName = product.category.displayName,
                            brandCompany = resolvedBrand,
                            cylinderSize = resolvedSize,
                            fillStatus = CylinderFillStatus.EMPTY.name,
                            locationType = CylinderLocationType.CUSTOMER.name,
                            locationLabel = if (cleanCustomer.isNotBlank()) "Customer: $cleanCustomer" else "Customer",
                            oldQrReadable = false,
                            requiresAdminVerification = false,
                            status = "COMPLETED",
                            staffId = actor.id,
                            staffName = actor.displayName,
                            verifiedByAdminName = actor.displayName,
                            verifiedAtMs = now,
                            reason = cleanReason,
                            timestampMs = now
                        )
                    )
                    smartDao.insertAuditEventIgnore(
                        QrSmartAuditEventEntity(
                            eventKey = "INLINE_QNEW_${newQrId}_$now",
                            transactionId = batchCode,
                            cylinderIdentityId = identity,
                            activeQrCodeId = newQrId,
                            relatedQrCodeId = "MISSING_STICKER",
                            eventType = "INLINE_MISSING_QR_CREATED",
                            actorId = actor.id,
                            actorName = actor.displayName,
                            actorRole = actor.role.name,
                            previousStatus = "MISSING_QR",
                            newStatus = "EMPTY",
                            previousLocation = cleanCustomer.ifBlank { "Customer" },
                            newLocation = cleanCustomer.ifBlank { "Customer" },
                            details = "Generated new unique QR $newQrId for missing/damaged sticker on ${product.name} ($resolvedBrand) via ${vehicle?.name ?: "Store"}. Reason: $cleanReason.",
                            businessDate = businessDate,
                            timestampMs = now
                        )
                    )
                }
                generatedQrs.add(newQrId)
            }

            qrSerialDao.upsertSerialState(
                state.copy(
                    lastAllocatedSerial = nextSerial,
                    totalGenerated = state.totalGenerated + generatedQrs.size,
                    totalPrinted = state.totalPrinted + generatedQrs.size,
                    updatedAtMs = now
                )
            )
        }

        val summary = if (retiredQr != null) {
            "Replaced damaged QR $retiredQr → ${generatedQrs.first()} (old QR permanently retired, cylinder history preserved, ready to scan)."
        } else {
            "Generated ${generatedQrs.size} unique replacement QR(s) (${generatedQrs.joinToString(", ")}) for ${product.name}. Ready to scan & verify immediately."
        }
        return OperationResult.Success(summary) to InlineQrReplacementBatchResult(
            isSuccess = true,
            message = summary,
            generatedQrIds = generatedQrs,
            retiredOldQrIds = listOfNotNull(retiredQr)
        )
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private suspend fun createOrRefreshStaffEmptyPendingRecord(
        cyl: CylinderQrEntity,
        actor: UserAccountEntity,
        vehicleId: Long,
        vehicleName: String,
        customerName: String,
        businessDate: String,
        now: Long,
        keySuffix: String,
        extraNotes: String
    ) {
        val existing = pendingEmptyDao.getActiveHoldByQr(cyl.qrCodeId)
        val noteText = buildString {
            append("FROM_VEHICLE_EMPTY | ")
            append(QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL)
            if (extraNotes.isNotBlank()) append(" | $extraNotes")
        }
        if (existing == null) {
            pendingEmptyDao.insert(
                PendingEmptyReturnEntity(
                    holdKey = "STAFF_EMP_${cyl.qrCodeId}_$keySuffix",
                    qrCodeId = cyl.qrCodeId,
                    productId = cyl.productId,
                    productName = cyl.productName,
                    gasCategory = cyl.gasCategory.displayName,
                    brandCompany = cyl.companyName,
                    cylinderSize = cyl.cylinderSize,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    vehicleId = vehicleId,
                    vehicleName = vehicleName,
                    customerName = customerName,
                    businessDate = businessDate,
                    status = PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name,
                    returnedAtMs = now,
                    notes = noteText
                )
            )
        }
    }

    private suspend fun insertBatchScanLog(
        before: CylinderQrEntity,
        after: CylinderQrEntity,
        operationTitle: String,
        actor: UserAccountEntity,
        businessDate: String,
        now: Long,
        linkedTxId: Long?,
        counterparty: String,
        sessionKey: String,
        notes: String
    ) {
        scanLogDao.insert(
            CylinderQrScanLogEntity(
                scanSessionKey = sessionKey,
                qrCodeId = before.qrCodeId,
                operationCode = "SMART_BATCH",
                operationTitle = operationTitle,
                role = actor.role,
                actorId = actor.id,
                actorName = actor.displayName,
                businessDate = businessDate,
                timestampMs = now,
                productId = before.productId,
                productName = before.productName,
                beforeStatus = "${before.fillStatus.label} @ ${before.locationDisplayLabel}",
                afterStatus = "${after.fillStatus.label} @ ${after.locationDisplayLabel}",
                stockMovementSummary = operationTitle,
                linkedTransactionId = linkedTxId,
                counterpartyName = counterparty,
                notes = notes
            )
        )
    }

    private suspend fun logRejectedScanAudit(
        actor: UserAccountEntity,
        qrId: String,
        workflowTitle: String,
        reason: String,
        businessDate: String,
        now: Long
    ) {
        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = "REJ_${qrId}_${now}_${(100..999).random()}",
                activeQrCodeId = qrId,
                eventType = "SCAN_REJECTED",
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                details = "[$workflowTitle] Rejected – Zero Stock Change: $reason",
                businessDate = businessDate,
                timestampMs = now
            )
        )
    }

    private fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private class BatchAbortException(message: String) : RuntimeException(message)
}
