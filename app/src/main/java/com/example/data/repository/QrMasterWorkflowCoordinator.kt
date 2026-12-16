package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.InvalidQrScanAlertEntity
import com.example.data.local.NotificationDeliveryRecordEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.QrRegistrationRequestEntity
import com.example.data.local.QrSerialBatchEntity
import com.example.data.local.QrSerialStateEntity
import com.example.data.local.QrStickerItemEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.GlobalQrValidationOutcome
import com.example.data.model.InvalidScanReviewStatus
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationDeliveryState
import com.example.data.model.OperationResult
import com.example.data.model.PendingEmptyReturnStatus
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrSerialDashboardStats
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.QrStickerStatus
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Coordinates Parts 5–10 of the C&A GAS Master Update:
 * - Parts 5 & 6: Continuous atomic QR serial generation (CAG-0001...), batch history & damaged sticker reprint
 * - Part 7: First-time Staff QR Cylinder Registration with Admin-only Approval/Rejection
 * - Part 8: Direct Store Full Cylinder Issue WITHOUT Admin Approval or separate Staff Acceptance
 * - Part 9: Separate PENDING / HOLD EMPTY RETURNS + Physical Store Receiving Confirmation
 * - Part 10: Global Invalid Cylinder Scan Validation & Security Alerts (ALL current & future products)
 */
class QrMasterWorkflowCoordinator(
    private val db: ConcordDatabase,
    private val inventoryRepository: InventoryRepository,
    private val bonusCoordinator: BonusEmergencyCoordinator
) {
    private val qrSerialDao = db.qrSerialDao()
    private val registrationDao = db.qrRegistrationRequestDao()
    private val pendingEmptyDao = db.pendingEmptyReturnDao()
    private val invalidAlertDao = db.invalidQrScanAlertDao()
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()
    private val notificationDao = db.appNotificationDao()
    private val deliveryDao = db.notificationDeliveryDao()

    val serialStateFlow: Flow<QrSerialStateEntity?> = qrSerialDao.observeSerialState()
    val serialBatchesFlow: Flow<List<QrSerialBatchEntity>> = qrSerialDao.observeBatches()
    val stickerInventoryFlow: Flow<List<QrStickerItemEntity>> = qrSerialDao.observeAllStickers()
    val registrationRequestsFlow: Flow<List<QrRegistrationRequestEntity>> = registrationDao.observeAllRequests()
    val pendingRegistrationRequestsFlow: Flow<List<QrRegistrationRequestEntity>> = registrationDao.observePendingRequests()
    val allPendingEmptyReturnsFlow: Flow<List<PendingEmptyReturnEntity>> = pendingEmptyDao.observeAllReturns()
    val activePendingEmptyHoldsFlow: Flow<List<PendingEmptyReturnEntity>> = pendingEmptyDao.observeActivePendingHolds()
    val invalidScanAlertsFlow: Flow<List<InvalidQrScanAlertEntity>> = invalidAlertDao.observeAllAlerts()

    // =========================================================================
    // PARTS 5 & 6: CONTINUOUS QR SERIAL GENERATION & DAMAGED STICKER REPRINT
    // =========================================================================

    data class AllocatedBatchResult(
        val batch: QrSerialBatchEntity,
        val qrIds: List<String>
    )

    /**
     * Atomically allocates the next continuous QR serial range (e.g., CAG-0001..CAG-0100, then CAG-0101..CAG-0200).
     * Never restarts, never reuses damaged/retired serials, and NEVER changes inventory stock!
     */
    suspend fun allocateContinuousQrBatch(
        admin: UserAccountEntity,
        quantity: Int,
        layout: QrStickerPdfLayoutConfig = QrStickerPdfLayoutConfig(),
        pdfFilePath: String = ""
    ): Pair<OperationResult, AllocatedBatchResult?> {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can generate QR sticker serials.") to null
        }
        if (quantity !in 1..2000) {
            return OperationResult.ValidationError("Batch quantity must be between 1 and 2000 stickers.") to null
        }

        val now = System.currentTimeMillis()
        var allocated: AllocatedBatchResult? = null

        db.withTransaction {
            val state = qrSerialDao.getSerialStateOnce() ?: QrSerialStateEntity(id = 1)
            val maxExisting = maxOf(state.lastAllocatedSerial, qrSerialDao.getMaxAllocatedSerialNumber())
            val startNum = maxExisting + 1
            val endNum = maxExisting + quantity
            val prefix = state.prefix.ifBlank { "CAG" }
            val batchCode = "BATCH-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))}-${startNum}"

            val items = (startNum..endNum).map { serial ->
                QrStickerItemEntity(
                    qrCodeId = formatQrSerial(prefix, serial),
                    serialNumber = serial,
                    batchCode = batchCode,
                    status = QrStickerStatus.UNUSED.name,
                    printCount = 1,
                    reprintCount = 0,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            }
            qrSerialDao.insertStickers(items)

            val batch = QrSerialBatchEntity(
                batchCode = batchCode,
                startSerial = startNum,
                endSerial = endNum,
                startQrId = items.first().qrCodeId,
                endQrId = items.last().qrCodeId,
                quantity = quantity,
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
                pdfFilePath = pdfFilePath,
                createdAtMs = now
            )
            val batchId = qrSerialDao.insertBatch(batch)

            qrSerialDao.upsertSerialState(
                state.copy(
                    lastAllocatedSerial = endNum,
                    totalGenerated = state.totalGenerated + quantity,
                    totalPrinted = state.totalPrinted + quantity,
                    updatedAtMs = now
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "QR_BATCH_GENERATED",
                    role = admin.role.name,
                    actorName = admin.displayName,
                    details = "Generated continuous QR batch $batchCode (${batch.startQrId} to ${batch.endQrId}, qty=$quantity, ${layout.stickerWidthMm}×${layout.stickerHeightMm}mm). Stock unchanged.",
                    timestampMs = now
                )
            )
            allocated = AllocatedBatchResult(
                batch = batch.copy(id = batchId),
                qrIds = items.map { it.qrCodeId }
            )
        }

        val result = allocated!!
        return OperationResult.Success(
            "Generated $quantity continuous QR stickers (${result.batch.startQrId} – ${result.batch.endQrId}). Stock balance unchanged."
        ) to result
    }

    data class HistoricalBatchExportData(
        val batch: QrSerialBatchEntity,
        val qrIds: List<String>,
        val layout: QrStickerPdfLayoutConfig
    )

    /**
     * Resolves the EXACT original QR sticker identities and layout (e.g., 40×40mm, A4 4×6) for any
     * historical batch so Admin can re-download the PDF or reprint stickers WITHOUT creating
     * duplicate QR codes, WITHOUT incrementing serial counters, and WITHOUT altering stock.
     */
    suspend fun resolveHistoricalBatchForExport(
        actor: UserAccountEntity,
        batch: QrSerialBatchEntity,
        isReprint: Boolean
    ): Pair<OperationResult, HistoricalBatchExportData?> {
        if (isReprint && actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can reprint historical QR sticker batches.") to null
        }
        if (!isReprint && actor.role != UserRole.ADMIN && actor.role != UserRole.OWNER_VIEW) {
            return OperationResult.ValidationError("You do not have permission to download QR sticker batches.") to null
        }

        val resolvedQrIds: List<String> = when {
            batch.isReprint && batch.reprintQrId.isNotBlank() -> listOf(batch.reprintQrId)
            else -> {
                val fromDb = qrSerialDao.getStickersByBatchCodeOnce(batch.batchCode).map { it.qrCodeId }
                if (fromDb.isNotEmpty()) {
                    fromDb
                } else if (batch.startSerial > 0 && batch.endSerial >= batch.startSerial) {
                    val prefix = batch.startQrId.substringBefore("-", "CAG").ifBlank { "CAG" }
                    (batch.startSerial..batch.endSerial).map { serial -> formatQrSerial(prefix, serial) }
                } else {
                    emptyList()
                }
            }
        }

        if (resolvedQrIds.isEmpty()) {
            return OperationResult.ValidationError("No original QR sticker IDs found for batch ${batch.batchCode}.") to null
        }

        val parsedPageSize = runCatching {
            com.example.data.model.QrPdfPageSize.valueOf(batch.pageSize)
        }.getOrDefault(com.example.data.model.QrPdfPageSize.A4)

        val layout = QrStickerPdfLayoutConfig(
            stickerWidthMm = batch.stickerWidthMm.coerceAtLeast(15f),
            stickerHeightMm = batch.stickerHeightMm.coerceAtLeast(15f),
            pageSize = parsedPageSize,
            rowsPerPage = batch.rowsPerPage.coerceAtLeast(1),
            colsPerPage = batch.colsPerPage.coerceAtLeast(1),
            marginLeftMm = batch.marginMm.coerceAtLeast(0f),
            marginTopMm = batch.marginMm.coerceAtLeast(0f),
            marginRightMm = batch.marginMm.coerceAtLeast(0f),
            marginBottomMm = batch.marginMm.coerceAtLeast(0f),
            horizontalSpacingMm = batch.horizontalSpacingMm.coerceAtLeast(0f),
            verticalSpacingMm = batch.verticalSpacingMm.coerceAtLeast(0f)
        )

        // Only record an audit event for Admin actions; Owner remains strictly read-only.
        if (actor.role == UserRole.ADMIN) {
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = if (isReprint) "QR_HISTORICAL_BATCH_REPRINTED" else "QR_HISTORICAL_BATCH_DOWNLOADED",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    details = "${if (isReprint) "Reprinted" else "Re-downloaded"} historical QR batch ${batch.batchCode} (${resolvedQrIds.first()} to ${resolvedQrIds.last()}, qty=${resolvedQrIds.size}) using exact original QR IDs. Zero duplicate serials created.",
                    timestampMs = System.currentTimeMillis()
                )
            )
        }

        return OperationResult.Success(
            "${if (isReprint) "Reprint ready" else "PDF ready"} for ${batch.startQrId} – ${batch.endQrId} (${resolvedQrIds.size} exact original QR stickers)."
        ) to HistoricalBatchExportData(batch = batch, qrIds = resolvedQrIds, layout = layout)
    }

    /**
     * Marks a damaged sticker and logs an authorized reprint using the EXACT SAME QR ID.
     * Does NOT allocate a new serial number and does NOT alter stock balance (Part 5 & Part 6).
     */
    suspend fun reprintDamagedStickerSameQrId(
        admin: UserAccountEntity,
        rawQrCodeId: String,
        layout: QrStickerPdfLayoutConfig = QrStickerPdfLayoutConfig(),
        markAsDamagedReason: String = "Damaged / unreadable sticker replaced"
    ): Pair<OperationResult, QrSerialBatchEntity?> {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can reprint damaged QR stickers.") to null
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val sticker = qrSerialDao.getStickerByQrId(qrId)
        val existingCylinder = cylinderDao.getByQrCodeId(qrId)
        if (sticker == null && existingCylinder == null) {
            return OperationResult.ValidationError("QR ID '$qrId' was not found in the official C&A GAS QR registry.") to null
        }
        val now = System.currentTimeMillis()
        var batchResult: QrSerialBatchEntity? = null

        db.withTransaction {
            val state = qrSerialDao.getSerialStateOnce() ?: QrSerialStateEntity(id = 1)
            if (sticker != null) {
                qrSerialDao.updateSticker(
                    sticker.copy(
                        // Preserve ASSIGNED status if already assigned to a cylinder, otherwise keep current valid status
                        status = if (existingCylinder != null) QrStickerStatus.ASSIGNED.name else sticker.status,
                        printCount = sticker.printCount + 1,
                        reprintCount = sticker.reprintCount + 1,
                        updatedAtMs = now
                    )
                )
            }
            val batch = QrSerialBatchEntity(
                batchCode = "REPRINT-${qrId}-${SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(now))}",
                startSerial = sticker?.serialNumber ?: 0,
                endSerial = sticker?.serialNumber ?: 0,
                startQrId = qrId,
                endQrId = qrId,
                quantity = 1,
                isReprint = true,
                reprintQrId = qrId,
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
                createdAtMs = now
            )
            val id = qrSerialDao.insertBatch(batch)
            qrSerialDao.upsertSerialState(
                state.copy(
                    totalPrinted = state.totalPrinted + 1,
                    totalReprinted = state.totalReprinted + 1,
                    updatedAtMs = now
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "QR_STICKER_REPRINT",
                    role = admin.role.name,
                    actorName = admin.displayName,
                    details = "Reprinted damaged QR sticker with SAME permanent ID $qrId ($markAsDamagedReason). No new serial created; stock unchanged.",
                    timestampMs = now
                )
            )
            batchResult = batch.copy(id = id)
        }
        return OperationResult.Success("Reprint prepared for permanent QR '$qrId' (same QR ID preserved, no new serial, zero stock change).") to batchResult
    }

    suspend fun markStickerStatus(
        admin: UserAccountEntity,
        rawQrCodeId: String,
        newStatus: QrStickerStatus
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can update QR sticker lifecycle status.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val sticker = qrSerialDao.getStickerByQrId(qrId)
            ?: return OperationResult.ValidationError("Sticker '$qrId' not found.")
        qrSerialDao.updateSticker(sticker.copy(status = newStatus.name, updatedAtMs = System.currentTimeMillis()))
        return OperationResult.Success("QR Sticker $qrId updated to ${newStatus.label}.")
    }

    suspend fun computeQrSerialStats(): QrSerialDashboardStats {
        val state = qrSerialDao.getSerialStateOnce() ?: QrSerialStateEntity(id = 1)
        val stickers = qrSerialDao.getAllStickersOnce()
        val prefix = state.prefix.ifBlank { "CAG" }
        val maxSerial = maxOf(state.lastAllocatedSerial, stickers.maxOfOrNull { it.serialNumber } ?: 0)
        return QrSerialDashboardStats(
            totalGenerated = maxOf(state.totalGenerated, stickers.size),
            lastGeneratedSerial = if (maxSerial > 0) formatQrSerial(prefix, maxSerial) else "None",
            nextAvailableSerial = formatQrSerial(prefix, maxSerial + 1),
            totalPrinted = state.totalPrinted,
            totalAssigned = stickers.count { it.status == QrStickerStatus.ASSIGNED.name },
            totalUnused = stickers.count { it.status == QrStickerStatus.UNUSED.name },
            totalPendingRegistration = stickers.count { it.status == QrStickerStatus.PENDING_REGISTRATION.name },
            totalDamaged = stickers.count { it.status == QrStickerStatus.DAMAGED.name },
            totalReprinted = state.totalReprinted
        )
    }

    // =========================================================================
    // PART 7: FIRST-TIME QR CYLINDER REGISTRATION & ADMIN APPROVAL
    // =========================================================================

    suspend fun checkQrStickerRegistrationState(rawQrCodeId: String): QrStickerItemEntity? {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        if (qrId.isBlank()) return null
        return qrSerialDao.getStickerByQrId(qrId)
    }

    /**
     * Staff or Admin scans an UNUSED official C&A GAS QR sticker for the first time and submits
     * a cylinder registration request for Admin approval (zero stock change!).
     */
    suspend fun submitFirstTimeQrRegistration(
        actor: UserAccountEntity,
        rawQrCodeId: String,
        productId: Long,
        brandCompany: String,
        cylinderSizeOverride: String,
        physicalLocation: CylinderLocationType,
        vehicleId: Long?
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Guest accounts cannot submit QR registration requests.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val sticker = qrSerialDao.getStickerByQrId(qrId)
            ?: return OperationResult.ValidationError(
                "Invalid / External QR '$qrId': Only official C&A GAS generated QR stickers can be registered."
            )
        if (sticker.status == QrStickerStatus.RETIRED.name || sticker.status == QrStickerStatus.DAMAGED.name) {
            return OperationResult.ValidationError("QR Sticker '$qrId' is ${sticker.status} and cannot be registered.")
        }
        if (cylinderDao.getByQrCodeId(qrId) != null || sticker.status == QrStickerStatus.ASSIGNED.name) {
            return OperationResult.ValidationError("QR Sticker '$qrId' is already permanently assigned to a cylinder.")
        }
        if (sticker.status == QrStickerStatus.PENDING_REGISTRATION.name) {
            return OperationResult.ValidationError("QR Sticker '$qrId' already has a registration request pending Admin approval.")
        }
        val product = db.productDao().getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found in Product Master.")
        val vehicle = vehicleId?.let { db.vehicleDao().getVehicleById(it) }
            ?: if (actor.role == UserRole.STAFF) db.vehicleDao().getVehicleByStaffUserId(actor.id) else null

        val now = System.currentTimeMillis()
        val reqKey = "QR_REG_${qrId}_$now"
        val cleanBrand = brandCompany.trim().ifBlank { "C&A GAS" }
        val cleanSize = cylinderSizeOverride.trim().ifBlank { product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel } }

        db.withTransaction {
            registrationDao.insert(
                QrRegistrationRequestEntity(
                    requestKey = reqKey,
                    qrCodeId = qrId,
                    gasCategory = product.category.displayName,
                    brandCompany = cleanBrand,
                    productId = product.id,
                    productName = product.name,
                    cylinderSize = cleanSize,
                    physicalLocation = physicalLocation.name,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name.orEmpty(),
                    staffId = actor.id,
                    staffName = actor.displayName,
                    scannedAtMs = now,
                    status = "PENDING"
                )
            )
            qrSerialDao.updateSticker(
                sticker.copy(
                    status = QrStickerStatus.PENDING_REGISTRATION.name,
                    assignedProductId = product.id,
                    assignedProductName = product.name,
                    updatedAtMs = now
                )
            )
            // Immediate Admin notification (Part 7.2)
            val title = "NEW CYLINDER QR REGISTRATION REQUEST"
            val body = "Staff: ${actor.displayName} | QR: $qrId | ${product.name} ($cleanBrand, $cleanSize) | Location: ${physicalLocation.label}"
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "QR_REG_ADMIN_$reqKey",
                    targetScope = "ADMIN_OWNER",
                    targetStaffId = 0L,
                    category = NotificationCategory.STORE_APPROVAL.name,
                    title = title,
                    message = body,
                    isUrgent = true,
                    createdAtMs = now
                )
            )
            deliveryDao.insertIgnore(
                NotificationDeliveryRecordEntity(
                    dedupKey = "QR_REG_DELIV_$reqKey",
                    notificationType = "QR_REGISTRATION_REQUEST",
                    recipientScope = "ADMIN",
                    title = title,
                    body = body,
                    deliveryStatus = NotificationDeliveryState.DELIVERED.name,
                    createdAtMs = now,
                    deliveredAtMs = now
                )
            )
        }
        return OperationResult.Success(
            "QR Registration submitted for '$qrId' (${product.name}). Status: PENDING Admin Approval. Stock unchanged."
        )
    }

    /**
     * Admin-only approval of a first-time QR Cylinder Registration request (Part 7.3).
     * Creates permanent CylinderQrEntity and marks sticker ASSIGNED with ZERO stock change.
     */
    suspend fun approveQrRegistration(
        admin: UserAccountEntity,
        requestId: Long,
        initialFillStatus: CylinderFillStatus = CylinderFillStatus.FULL,
        businessDate: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can approve QR cylinder registrations.")
        }
        val req = registrationDao.getById(requestId)
            ?: return OperationResult.ValidationError("Registration request not found.")
        if (req.status != "PENDING") {
            return OperationResult.ValidationError("This QR registration request was already ${req.status}.")
        }
        if (cylinderDao.getByQrCodeId(req.qrCodeId) != null) {
            return OperationResult.ValidationError("QR ID '${req.qrCodeId}' is already assigned to an existing cylinder.")
        }
        val product = db.productDao().getProductById(req.productId)
            ?: return OperationResult.ValidationError("Product '${req.productName}' no longer exists.")
        val locationType = CylinderLocationType.fromRaw(req.physicalLocation)
        val now = System.currentTimeMillis()

        db.withTransaction {
            val cylinder = CylinderQrEntity(
                qrCodeId = req.qrCodeId,
                companyName = req.brandCompany,
                productId = product.id,
                productName = product.name,
                cylinderSize = req.cylinderSize,
                gasCategory = product.category,
                fillStatus = initialFillStatus,
                locationType = locationType,
                vehicleId = if (locationType == CylinderLocationType.VEHICLE) req.vehicleId else null,
                vehicleName = if (locationType == CylinderLocationType.VEHICLE) req.vehicleName else "",
                isPendingEmptyReturn = false,
                isActive = true,
                createdAtMs = now,
                updatedAtMs = now,
                lastOperationSummary = "QR Registration Approved by ${admin.displayName}"
            )
            cylinderDao.insert(cylinder)
            registrationDao.update(
                req.copy(
                    status = "APPROVED",
                    reviewedByAdminName = admin.displayName,
                    reviewedAtMs = now
                )
            )
            qrSerialDao.getStickerByQrId(req.qrCodeId)?.let { sticker ->
                qrSerialDao.updateSticker(
                    sticker.copy(
                        status = QrStickerStatus.ASSIGNED.name,
                        assignedProductId = product.id,
                        assignedProductName = product.name,
                        updatedAtMs = now
                    )
                )
            }
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "REG_APPROVE_${req.qrCodeId}_$now",
                    qrCodeId = req.qrCodeId,
                    operationCode = QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR.name,
                    operationTitle = "First-Time QR Registration Approved",
                    role = admin.role,
                    actorId = admin.id,
                    actorName = admin.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = product.id,
                    productName = product.name,
                    beforeStatus = "PENDING Registration",
                    afterStatus = "${initialFillStatus.label} @ ${locationType.label}",
                    stockMovementSummary = "QR Assigned Permanently (Zero Stock Change)",
                    counterpartyName = req.staffName,
                    notes = "Submitted by ${req.staffName}; approved by ${admin.displayName}"
                )
            )
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "QR_REG_OK_${req.id}_$now",
                    targetScope = "STAFF",
                    targetStaffId = req.staffId,
                    category = NotificationCategory.INFO.name,
                    title = "QR Registration Approved (${req.qrCodeId})",
                    message = "Admin ${admin.displayName} approved ${req.qrCodeId} (${product.name}). Permanent QR is now active.",
                    createdAtMs = now
                )
            )
        }
        return OperationResult.Success("Approved permanent QR '${req.qrCodeId}' for ${product.name} (zero stock balance change).")
    }

    suspend fun rejectQrRegistration(
        admin: UserAccountEntity,
        requestId: Long,
        reason: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can reject QR cylinder registrations.")
        }
        val req = registrationDao.getById(requestId)
            ?: return OperationResult.ValidationError("Registration request not found.")
        if (req.status != "PENDING") {
            return OperationResult.ValidationError("This QR registration request was already ${req.status}.")
        }
        val cleanReason = reason.trim().ifBlank { "Rejected by Admin during verification" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            registrationDao.update(
                req.copy(
                    status = "REJECTED",
                    reviewedByAdminName = admin.displayName,
                    reviewedAtMs = now,
                    rejectionReason = cleanReason
                )
            )
            qrSerialDao.getStickerByQrId(req.qrCodeId)?.let { sticker ->
                qrSerialDao.updateSticker(
                    sticker.copy(
                        status = QrStickerStatus.UNUSED.name,
                        assignedProductId = null,
                        assignedProductName = "",
                        updatedAtMs = now
                    )
                )
            }
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "QR_REG_REJ_${req.id}_$now",
                    targetScope = "STAFF",
                    targetStaffId = req.staffId,
                    category = NotificationCategory.SECURITY_ALERT.name,
                    title = "QR Registration Rejected (${req.qrCodeId})",
                    message = "Admin ${admin.displayName} rejected ${req.qrCodeId}: $cleanReason",
                    isUrgent = true,
                    createdAtMs = now
                )
            )
        }
        return OperationResult.Success("Rejected QR registration '${req.qrCodeId}' and notified ${req.staffName}.")
    }

    // =========================================================================
    // PART 10: GLOBAL INVALID CYLINDER SCAN VALIDATION & SECURITY ALERTS
    // =========================================================================

    /**
     * Globally validates a QR scan for ALL existing & future Product Master products (no hardcoded categories).
     * When a FULL cylinder is mistakenly scanned under Empty Return / Empty Collection:
     * - Immediately rejects with exact message:
     *   "INVALID EMPTY RETURN – FULL CYLINDER"
     *   "This cylinder is currently registered as FULL and cannot be scanned as an Empty Return. Please verify the physical cylinder before proceeding."
     * - Records immutable InvalidQrScanAlertEntity
     * - Dispatches immediate Staff Warning + Admin Alert + Owner Alert ("INVALID CYLINDER SCAN ALERT")
     * - Queues offline notification record if offline
     * - Leaves ALL stock balances, cylinder status & cylinder location UNCHANGED.
     */
    suspend fun validateScanGlobally(
        rawQrCodeId: String,
        operation: QrOperationCategory,
        actor: UserAccountEntity,
        vehicleId: Long? = null,
        recordAlertOnFailure: Boolean = true,
        simulateOffline: Boolean = false
    ): GlobalQrValidationOutcome {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val cylinder = cylinderDao.getByQrCodeId(qrId)
        if (cylinder == null) {
            val sticker = qrSerialDao.getStickerByQrId(qrId)
            return when {
                sticker != null && sticker.status == QrStickerStatus.UNUSED.name -> GlobalQrValidationOutcome(
                    isValid = false,
                    isUnregisteredOfficialSticker = true,
                    alertTitle = "NEW OFFICIAL C&A GAS QR STICKER",
                    staffWarningMessage = "Official QR '$qrId' is not assigned yet. Open First-Time Cylinder QR Registration to submit for Admin approval."
                )
                sticker != null && sticker.status == QrStickerStatus.PENDING_REGISTRATION.name -> GlobalQrValidationOutcome(
                    isValid = false,
                    isPendingAdminApproval = true,
                    alertTitle = "QR REGISTRATION PENDING ADMIN APPROVAL",
                    staffWarningMessage = "QR '$qrId' is awaiting Admin approval and cannot be used for stock operations yet."
                )
                else -> GlobalQrValidationOutcome(
                    isValid = false,
                    alertTitle = "UNREGISTERED / EXTERNAL QR CODE",
                    staffWarningMessage = "QR '$qrId' is not a registered C&A GAS cylinder sticker."
                )
            }
        }

        val isEmptyReturnOperation = operation == QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER ||
            operation == QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE ||
            operation == QrOperationCategory.STAFF_REFILL_MANAGEMENT ||
            operation == QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH ||
            operation == QrOperationCategory.ADMIN_STORE_EMPTY_INWARD

        if (isEmptyReturnOperation && cylinder.fillStatus == CylinderFillStatus.FULL) {
            val alertTitle = "INVALID EMPTY RETURN – FULL CYLINDER"
            val staffWarning = "This cylinder is currently registered as FULL and cannot be scanned as an Empty Return. Please verify the physical cylinder before proceeding."
            val incidentId = if (recordAlertOnFailure) {
                logInvalidScanSecurityAlert(
                    cylinder = cylinder,
                    actor = actor,
                    vehicleId = vehicleId,
                    expectedStatus = "EMPTY",
                    actualStatus = "FULL",
                    scanAttemptType = operation.title,
                    rejectionMessage = "$alertTitle: $staffWarning",
                    simulateOffline = simulateOffline
                )
            } else null

            return GlobalQrValidationOutcome(
                isValid = false,
                alertTitle = alertTitle,
                staffWarningMessage = staffWarning,
                expectedStatus = "EMPTY",
                actualStatus = "FULL",
                incidentId = incidentId
            )
        }

        val isFullRequiredOperation = operation == QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE ||
            operation == QrOperationCategory.STAFF_CUSTOMER_SALE ||
            operation == QrOperationCategory.STAFF_NEW_CUSTOMER_FULL_SET ||
            operation == QrOperationCategory.STAFF_FULL_RETURN_TO_STORE ||
            operation == QrOperationCategory.ADMIN_STORE_DISPATCH_TO_VEHICLE

        if (isFullRequiredOperation && cylinder.fillStatus == CylinderFillStatus.EMPTY) {
            val alertTitle = "INVALID FULL SCAN – EMPTY CYLINDER"
            val staffWarning = "This cylinder (${cylinder.qrCodeId} • ${cylinder.productName}) is registered as EMPTY and cannot be scanned for '${operation.title}'."
            val incidentId = if (recordAlertOnFailure) {
                logInvalidScanSecurityAlert(
                    cylinder = cylinder,
                    actor = actor,
                    vehicleId = vehicleId,
                    expectedStatus = "FULL",
                    actualStatus = "EMPTY",
                    scanAttemptType = operation.title,
                    rejectionMessage = "$alertTitle: $staffWarning",
                    simulateOffline = simulateOffline
                )
            } else null

            return GlobalQrValidationOutcome(
                isValid = false,
                alertTitle = alertTitle,
                staffWarningMessage = staffWarning,
                expectedStatus = "FULL",
                actualStatus = "EMPTY",
                incidentId = incidentId
            )
        }

        return GlobalQrValidationOutcome(isValid = true)
    }

    private suspend fun logInvalidScanSecurityAlert(
        cylinder: CylinderQrEntity,
        actor: UserAccountEntity,
        vehicleId: Long?,
        expectedStatus: String,
        actualStatus: String,
        scanAttemptType: String,
        rejectionMessage: String,
        simulateOffline: Boolean
    ): String {
        val now = System.currentTimeMillis()
        val incidentCode = "INV-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))}-${(100..999).random()}"
        val vehicle = vehicleId?.let { db.vehicleDao().getVehicleById(it) }
            ?: db.vehicleDao().getVehicleByStaffUserId(actor.id)
        val deliveryState = if (simulateOffline) NotificationDeliveryState.QUEUED_OFFLINE.name else NotificationDeliveryState.DELIVERED.name

        val alertTitle = "INVALID CYLINDER SCAN ALERT"
        val alertBody = "Staff: ${actor.displayName} (${vehicle?.name ?: "Store"}) | QR: ${cylinder.qrCodeId} | " +
            "${cylinder.productName} (${cylinder.gasCategory.displayName}, ${cylinder.companyName}, ${cylinder.cylinderSize}) | " +
            "Expected: $expectedStatus, Actual: $actualStatus | Attempt: $scanAttemptType | Result: Rejected – No Stock Change"

        db.withTransaction {
            invalidAlertDao.insert(
                InvalidQrScanAlertEntity(
                    incidentCode = incidentCode,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name.orEmpty(),
                    qrCodeId = cylinder.qrCodeId,
                    productId = cylinder.productId,
                    productName = cylinder.productName,
                    gasCategory = cylinder.gasCategory.displayName,
                    brandCompany = cylinder.companyName,
                    cylinderSize = cylinder.cylinderSize,
                    expectedStatus = expectedStatus,
                    actualStatus = actualStatus,
                    currentLocation = cylinder.locationDisplayLabel,
                    scanAttemptType = scanAttemptType,
                    rejectionMessage = rejectionMessage,
                    resultSummary = "Rejected – No Stock Change",
                    notificationDeliveryStatus = deliveryState,
                    reviewStatus = InvalidScanReviewStatus.OPEN.name,
                    timestampMs = now
                )
            )
            // Immediate Admin & Owner notification
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "INV_ADMIN_OWNER_$incidentCode",
                    targetScope = "ADMIN_OWNER",
                    targetStaffId = 0L,
                    category = NotificationCategory.SECURITY_ALERT.name,
                    title = alertTitle,
                    message = alertBody,
                    isUrgent = true,
                    createdAtMs = now
                )
            )
            // Immediate Staff warning notification
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "INV_STAFF_$incidentCode",
                    targetScope = "STAFF",
                    targetStaffId = actor.id,
                    category = NotificationCategory.SECURITY_ALERT.name,
                    title = "INVALID EMPTY RETURN – FULL CYLINDER",
                    message = rejectionMessage,
                    isUrgent = true,
                    createdAtMs = now
                )
            )
            // Tracked delivery records for Admin & Owner (supports offline retry queue)
            deliveryDao.insertIgnore(
                NotificationDeliveryRecordEntity(
                    dedupKey = "INV_DELIV_ADMIN_$incidentCode",
                    notificationType = "INVALID_CYLINDER_SCAN_ALERT",
                    recipientScope = "ADMIN",
                    title = alertTitle,
                    body = alertBody,
                    deliveryStatus = deliveryState,
                    createdAtMs = now,
                    deliveredAtMs = if (simulateOffline) 0L else now
                )
            )
            deliveryDao.insertIgnore(
                NotificationDeliveryRecordEntity(
                    dedupKey = "INV_DELIV_OWNER_$incidentCode",
                    notificationType = "INVALID_CYLINDER_SCAN_ALERT",
                    recipientScope = "OWNER_VIEW",
                    title = alertTitle,
                    body = alertBody,
                    deliveryStatus = deliveryState,
                    createdAtMs = now,
                    deliveredAtMs = if (simulateOffline) 0L else now
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "INVALID_CYLINDER_SCAN_ALERT",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    details = "$incidentCode • $alertBody",
                    isAlert = true,
                    timestampMs = now
                )
            )
        }
        return incidentCode
    }

    /**
     * Admin-only: marks an Invalid Scan Alert as REVIEWED or RESOLVED.
     * STRICT GUARANTEE: NEVER modifies the original audit record fields or any stock balance!
     */
    suspend fun updateInvalidScanReviewStatus(
        admin: UserAccountEntity,
        alertId: Long,
        newStatus: InvalidScanReviewStatus
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can mark Invalid Scan Alerts as Reviewed or Resolved.")
        }
        val existing = invalidAlertDao.getById(alertId)
            ?: return OperationResult.ValidationError("Invalid scan alert not found.")
        invalidAlertDao.updateReviewStatus(
            alertId = existing.id,
            status = newStatus.name,
            adminName = admin.displayName,
            reviewedAtMs = System.currentTimeMillis()
        )
        return OperationResult.Success("Alert ${existing.incidentCode} marked ${newStatus.label} (original audit & stock preserved).")
    }

    // =========================================================================
    // PART 8: DIRECT STORE FULL CYLINDER ISSUE (NO ADMIN APPROVAL / NO STAFF ACCEPT)
    // =========================================================================

    /**
     * Store Staff or Admin scans a registered Full Cylinder QR in Main Store and issues it
     * directly to the assigned Staff / Vehicle WITHOUT Admin Approval or separate Staff Acceptance.
     * Immediately updates:
     * - Main Store Full Stock (-1)
     * - Assigned Vehicle Full Stock (+1)
     * - Cylinder Location = Assigned Vehicle
     * - Creates Stage 1 provisional Negative Coin entry (-0.10 Oxygen/Nitrogen, -0.20 others)
     */
    suspend fun executeDirectStoreFullIssue(
        actor: UserAccountEntity,
        rawQrCodeId: String,
        targetVehicleId: Long,
        businessDate: String,
        notes: String = ""
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Guest accounts cannot issue cylinders.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val validation = validateScanGlobally(
            rawQrCodeId = qrId,
            operation = QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE,
            actor = actor,
            vehicleId = targetVehicleId,
            recordAlertOnFailure = true
        )
        if (!validation.isValid) {
            return OperationResult.ValidationError("${validation.alertTitle}: ${validation.staffWarningMessage}")
        }
        val cylinder = cylinderDao.getByQrCodeId(qrId)
            ?: return OperationResult.ValidationError("Cylinder QR '$qrId' not found.")
        if (cylinder.locationType != CylinderLocationType.MAIN_STORE) {
            return OperationResult.ValidationError(
                "Cylinder '$qrId' is currently at ${cylinder.locationDisplayLabel}, not in Main Store."
            )
        }
        val vehicle = db.vehicleDao().getVehicleById(targetVehicleId)
            ?: return OperationResult.ValidationError("Assigned Vehicle not found.")
        val assignedStaff = db.userDao().getUserById(vehicle.staffUserId)
        val product = db.productDao().getProductById(cylinder.productId)
            ?: return OperationResult.ValidationError("Product '${cylinder.productName}' not found.")

        val issueNote = buildString {
            append("[QR:$qrId | Direct Store Full Issue]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }
        val txResult = inventoryRepository.recordTransaction(
            businessDate = businessDate,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = product.id,
            vehicleId = vehicle.id,
            actor = actor,
            quantity = 1,
            notes = issueNote
        )
        if (txResult !is OperationResult.Success) {
            return txResult
        }

        val now = System.currentTimeMillis()
        val latestTxId = db.transactionDao().getAllTransactionsOnce().maxByOrNull { it.id }?.id

        db.withTransaction {
            cylinderDao.update(
                cylinder.copy(
                    fillStatus = CylinderFillStatus.FULL,
                    locationType = CylinderLocationType.VEHICLE,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    isPendingEmptyReturn = false,
                    updatedAtMs = now,
                    lastOperationSummary = "Direct Store Full Issue to ${vehicle.name} by ${actor.displayName}"
                )
            )
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "DIRECT_ISSUE_${qrId}_${UUID.randomUUID()}",
                    qrCodeId = qrId,
                    operationCode = QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE.name,
                    operationTitle = "Direct Store Full Issue (No Approval)",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = product.id,
                    productName = product.name,
                    beforeStatus = "FULL @ Main Store",
                    afterStatus = "FULL @ ${vehicle.name}",
                    stockMovementSummary = "Main Store Full -1 | ${vehicle.name} Full +1",
                    linkedTransactionId = latestTxId,
                    counterpartyName = vehicle.name,
                    notes = notes.trim()
                )
            )
            bonusCoordinator.recordProvisionalNegativeOnFullIssue(
                qrCodeId = qrId,
                businessDate = businessDate,
                staffId = assignedStaff?.id ?: actor.id,
                staffName = assignedStaff?.displayName ?: actor.displayName,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                product = product,
                linkedIssueTxId = latestTxId
            )
        }
        return OperationResult.Success(
            "Direct Store Full Issue confirmed for $qrId (${product.name}): Main Store Full -1, ${vehicle.name} Full +1."
        )
    }

    // =========================================================================
    // PART 9: PENDING / HOLD EMPTY RETURNS & PHYSICAL STORE RECEIVING
    // =========================================================================

    /**
     * Part 9.1 & 9.2:
     * When Staff scans a Customer Empty Return (or Vehicle Empty Return to Store),
     * moves the cylinder into PENDING / HOLD EMPTY RETURNS WITHOUT increasing Main Store Empty Stock
     * and WITHOUT awarding any Coins until physical Store confirmation!
     */
    suspend fun recordStaffEmptyReturnToHold(
        actor: UserAccountEntity,
        rawQrCodeId: String,
        vehicleId: Long?,
        customerName: String,
        businessDate: String,
        fromVehicleEmptyStock: Boolean = false,
        notes: String = "",
        simulateOffline: Boolean = false
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Guest accounts cannot submit empty cylinder returns.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val validation = validateScanGlobally(
            rawQrCodeId = qrId,
            operation = if (fromVehicleEmptyStock) QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE else QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER,
            actor = actor,
            vehicleId = vehicleId,
            recordAlertOnFailure = true,
            simulateOffline = simulateOffline
        )
        if (!validation.isValid) {
            return OperationResult.ValidationError("${validation.alertTitle}: ${validation.staffWarningMessage}")
        }
        val existingHold = pendingEmptyDao.getActiveHoldByQr(qrId)
        if (existingHold != null) {
            return OperationResult.ValidationError(
                "Cylinder '$qrId' is already in PENDING / HOLD EMPTY RETURNS awaiting physical Store confirmation."
            )
        }
        val cylinder = cylinderDao.getByQrCodeId(qrId)
            ?: return OperationResult.ValidationError("Cylinder QR '$qrId' not found.")
        val vehicle = vehicleId?.let { db.vehicleDao().getVehicleById(it) }
            ?: db.vehicleDao().getVehicleByStaffUserId(actor.id)

        val now = System.currentTimeMillis()
        val holdKey = "HOLD_${qrId}_$now"
        val sourceMarker = if (fromVehicleEmptyStock) "FROM_VEHICLE_EMPTY" else "FROM_CUSTOMER_EMPTY"

        db.withTransaction {
            val holdId = pendingEmptyDao.insert(
                PendingEmptyReturnEntity(
                    holdKey = holdKey,
                    qrCodeId = qrId,
                    productId = cylinder.productId,
                    productName = cylinder.productName,
                    gasCategory = cylinder.gasCategory.displayName,
                    brandCompany = cylinder.companyName,
                    cylinderSize = cylinder.cylinderSize,
                    staffId = actor.id,
                    staffName = actor.displayName,
                    vehicleId = vehicle?.id,
                    vehicleName = vehicle?.name.orEmpty(),
                    customerName = customerName.trim(),
                    businessDate = businessDate,
                    status = PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name,
                    returnedAtMs = now,
                    notes = "$sourceMarker${if (notes.isNotBlank()) " | ${notes.trim()}" else ""}"
                )
            )
            // Advance linked Cylinder Coin Ledger to Stage 2 (Awaiting Store Confirmation — still unsettled!)
            val linkedLedgerId = bonusCoordinator.markLedgerAwaitingStoreOnEmptyHold(
                emptyQrCodeId = qrId,
                vehicleId = vehicle?.id,
                productId = cylinder.productId,
                holdId = holdId
            )
            if (linkedLedgerId != null) {
                pendingEmptyDao.getById(holdId)?.let { saved ->
                    pendingEmptyDao.update(saved.copy(linkedIssueLedgerId = linkedLedgerId))
                }
            }
            cylinderDao.update(
                cylinder.copy(
                    fillStatus = CylinderFillStatus.EMPTY,
                    isPendingEmptyReturn = true,
                    vehicleId = vehicle?.id ?: cylinder.vehicleId,
                    vehicleName = vehicle?.name ?: cylinder.vehicleName,
                    customerName = customerName.trim().ifBlank { cylinder.customerName },
                    updatedAtMs = now,
                    lastOperationSummary = "Moved to Pending/Hold Empty Returns by ${actor.displayName}"
                )
            )
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "EMPTY_HOLD_${qrId}_$now",
                    qrCodeId = qrId,
                    operationCode = QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER.name,
                    operationTitle = "Empty Return → Pending / Hold",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = cylinder.productId,
                    productName = cylinder.productName,
                    beforeStatus = "${cylinder.fillStatus.label} @ ${cylinder.locationDisplayLabel}",
                    afterStatus = "EMPTY @ PENDING_STORE_RECEIVING (Hold)",
                    stockMovementSummary = "Pending/Hold +1 | Main Store Empty 0 (Awaiting Store Physical Scan)",
                    counterpartyName = customerName.trim().ifBlank { vehicle?.name.orEmpty() },
                    notes = notes.trim()
                )
            )
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "HOLD_EMPTY_$holdKey",
                    targetScope = "ADMIN_OWNER",
                    targetStaffId = 0L,
                    category = NotificationCategory.STORE_APPROVAL.name,
                    title = "Empty Return Pending Store Receiving ($qrId)",
                    message = "${actor.displayName} (${vehicle?.name ?: "Staff"}) placed $qrId (${cylinder.productName}) in Pending/Hold. Scan physically at Store to confirm.",
                    createdAtMs = now
                )
            )
        }
        return OperationResult.Success(
            "Empty cylinder '$qrId' moved to PENDING / HOLD EMPTY RETURNS. Main Store Empty Stock will update only after physical Store scan confirmation."
        )
    }

    /**
     * Part 9.3, 15, 16, 17:
     * Authorized Store Staff / Admin physically scans the SAME QR in PENDING / HOLD EMPTY RETURNS
     * and confirms physical Store receiving:
     * - Removes cylinder from Pending / Hold (marks RECEIVED_BY_STORE)
     * - Updates cylinder Location = Main Store, Status = EMPTY
     * - Adds +1 to Main Store Empty Stock
     * - Prevents duplicate confirmation
     * - Settles provisional Negative Coin entry (Stages 3 -> 4 -> 5) & credits separate positive bonuses
     *   (Full Delivery & Empty Return Bonus + Empty Collection Bonus 0.10) to assigned Vehicle Account!
     */
    suspend fun confirmStorePhysicalEmptyReceiving(
        storeActor: UserAccountEntity,
        rawQrCodeId: String,
        businessDate: String
    ): OperationResult {
        if (storeActor.role.isReadOnlyRole || storeActor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Guest accounts cannot confirm physical Store receiving.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val activeHold = pendingEmptyDao.getActiveHoldByQr(qrId)
            ?: return OperationResult.ValidationError(
                "No active Pending / Hold Empty Return found for QR '$qrId' (already confirmed or not yet returned by Staff)."
            )
        val cylinder = cylinderDao.getByQrCodeId(qrId)
            ?: return OperationResult.ValidationError("Cylinder QR '$qrId' not found in registry.")
        if (cylinder.fillStatus == CylinderFillStatus.FULL) {
            // Defense-in-depth global validation even at Store receiving time!
            validateScanGlobally(
                rawQrCodeId = qrId,
                operation = QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH,
                actor = storeActor,
                vehicleId = activeHold.vehicleId,
                recordAlertOnFailure = true
            )
            return OperationResult.ValidationError("INVALID EMPTY RETURN – FULL CYLINDER: '$qrId' is registered as FULL.")
        }
        val product = db.productDao().getProductById(activeHold.productId)
            ?: return OperationResult.ValidationError("Product '${activeHold.productName}' not found.")

        // Determine exact stock transaction type:
        // If hold came from Vehicle Empty stock AND vehicle currently has >=1 Empty, deduct Vehicle Empty & add Store Empty.
        // Otherwise post STORE_EMPTY_FROM_CUSTOMER (+1 Main Store Empty, Vehicle Empty unchanged per Part 9.2 table).
        val cameFromVehicleEmpty = activeHold.notes.contains("FROM_VEHICLE_EMPTY") && activeHold.vehicleId != null
        val useVehicleEmptyReturnTx = if (cameFromVehicleEmpty && activeHold.vehicleId != null) {
            val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
            val txs = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
            val vehicle = db.vehicleDao().getVehicleById(activeHold.vehicleId)
            if (vehicle != null) {
                val rows = StockCalculator.calculateVehicleRowsForDate(businessDate, vehicle, listOf(product), openings, txs)
                (rows.firstOrNull()?.emptyBalance ?: 0) >= 1
            } else false
        } else false

        val txType = if (useVehicleEmptyReturnTx) {
            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE
        } else {
            TransactionType.STORE_EMPTY_FROM_CUSTOMER
        }
        val txResult = inventoryRepository.recordTransaction(
            businessDate = businessDate,
            type = txType,
            productId = product.id,
            vehicleId = if (useVehicleEmptyReturnTx) activeHold.vehicleId else null,
            actor = storeActor,
            quantity = 1,
            notes = "[QR:$qrId | Physical Store Empty Receiving | Hold #${activeHold.id} | By ${activeHold.staffName}]",
            customerName = activeHold.customerName,
            operatingMode = StockCalculator.LEDGER_MODE_QR
        )
        if (txResult !is OperationResult.Success) {
            return txResult
        }

        val now = System.currentTimeMillis()
        val latestTxId = db.transactionDao().getAllTransactionsOnce().maxByOrNull { it.id }?.id
        var bonusSummary = ""

        db.withTransaction {
            pendingEmptyDao.update(
                activeHold.copy(
                    status = PendingEmptyReturnStatus.RECEIVED_BY_STORE.name,
                    receivedByStoreActorId = storeActor.id,
                    receivedByStoreActorName = storeActor.displayName,
                    receivedAtMs = now,
                    linkedReceiveTxId = latestTxId
                )
            )
            cylinderDao.update(
                cylinder.copy(
                    fillStatus = CylinderFillStatus.EMPTY,
                    locationType = CylinderLocationType.MAIN_STORE,
                    vehicleId = null,
                    vehicleName = "",
                    isPendingEmptyReturn = false,
                    updatedAtMs = now,
                    lastOperationSummary = "Physical Store Empty Receiving Confirmed by ${storeActor.displayName}"
                )
            )
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "STORE_RECV_EMPTY_${qrId}_${activeHold.id}",
                    qrCodeId = qrId,
                    operationCode = QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH.name,
                    operationTitle = "Physical Store Empty Receiving Confirmed",
                    role = storeActor.role,
                    actorId = storeActor.id,
                    actorName = storeActor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = product.id,
                    productName = product.name,
                    beforeStatus = "EMPTY @ PENDING_STORE_RECEIVING",
                    afterStatus = "EMPTY @ Main Store",
                    stockMovementSummary = "Pending/Hold -1 | Main Store Empty +1",
                    linkedTransactionId = latestTxId,
                    counterpartyName = activeHold.staffName,
                    notes = "Physically verified by ${storeActor.displayName}"
                )
            )
            val (fullReturnCoins, emptyCollCoins) = bonusCoordinator.settleCylinderAndCreditBonusesOnPhysicalStoreReceiving(
                holdId = activeHold.id,
                emptyQrCodeId = qrId,
                product = product,
                staffId = activeHold.staffId,
                staffName = activeHold.staffName,
                vehicleId = activeHold.vehicleId,
                vehicleName = activeHold.vehicleName,
                businessDate = businessDate,
                linkedStoreReceiveTxId = latestTxId,
                linkedIssueLedgerId = activeHold.linkedIssueLedgerId,
                confirmedByName = storeActor.displayName
            )
            val totalNewCoins = BonusEmergencyCoordinator.roundCoins(fullReturnCoins + emptyCollCoins)
            bonusSummary = if (totalNewCoins > 0.0) {
                " • Vehicle Coins credited: +${BonusEmergencyCoordinator.formatCoins(totalNewCoins)} Coin(s)"
            } else ""

            // Staff notification: STRICTLY Coins only — ZERO AED!
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "STORE_RECV_STAFF_${activeHold.id}_$now",
                    targetScope = "STAFF",
                    targetStaffId = activeHold.staffId,
                    category = NotificationCategory.INFO.name,
                    title = "Empty Return Confirmed by Store ($qrId)",
                    message = "Physical Store receiving confirmed for $qrId (${product.name}).${bonusSummary}",
                    createdAtMs = now
                )
            )
        }
        return OperationResult.Success(
            "Physical Store Empty Receiving confirmed for '$qrId' (${product.name}): Main Store Empty +1, Pending/Hold -1$bonusSummary."
        )
    }

    /**
     * Multi-QR Confirm Store Receive helper for confirming multiple Staff Empty Pending cylinders
     * in a single click/batch from the Store Receiving screen.
     */
    suspend fun confirmStorePhysicalEmptyReceivingBatch(
        storeActor: UserAccountEntity,
        rawQrCodeIds: List<String>,
        businessDate: String
    ): OperationResult {
        if (storeActor.role.isReadOnlyRole || storeActor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Guest accounts cannot confirm Store Empty Receiving.")
        }
        val uniqueQrs = rawQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }
            .filter { it.isNotBlank() }
            .distinct()
        if (uniqueQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan or select at least one Empty cylinder QR to confirm Store Receive.")
        }
        var confirmed = 0
        for (qr in uniqueQrs) {
            val res = confirmStorePhysicalEmptyReceiving(
                storeActor = storeActor,
                rawQrCodeId = qr,
                businessDate = businessDate
            )
            if (res !is OperationResult.Success) {
                return if (confirmed > 0) {
                    OperationResult.ValidationError("Confirmed $confirmed cylinder(s), stopped at '$qr': ${(res as? OperationResult.ValidationError)?.message ?: "Error"}")
                } else {
                    res
                }
            }
            confirmed++
        }
        return OperationResult.Success("Store Receive Confirmed for $confirmed Empty cylinder(s): Vehicle Empty -$confirmed, Main Store Empty +$confirmed, Staff Empty Pending cleared.")
    }

    companion object {
        fun formatQrSerial(prefix: String, serial: Int): String =
            "${prefix.uppercase(Locale.US)}-${serial.toString().padStart(4, '0')}"
    }
}
