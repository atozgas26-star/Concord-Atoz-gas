package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.PermanentCylinderAuditEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.PendingEmptyReturnStatus
import com.example.data.model.QrInventoryAutomationConstants
import com.example.data.model.QrStickerStatus
import com.example.data.model.SmartExchangeCalculator
import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Dedicated coordinator for **C&A SMART EXCHANGE** + **Product-Based Multiple QR Scanning**:
 * - Mandatory LPG / Industrial Gas product selection before enabling QR scanning.
 * - Single unified workflow combining Full Cylinder Sale/Delivery + Empty Cylinder Return
 *   + Automatic Empty Pending Calculation (`Full - Empty`) + Add Pending + One Atomic Save Entry.
 * - Future Pending Empty Return via Manual Customer Search OR QR Auto-Identification with
 *   partial and multi-product batch return support.
 * - Strict role enforcement: Admin (full), Staff (Admin-controlled permission), Owner & Supervisor (view-only).
 * - Pending Empty Cylinders NEVER count as available Store or Vehicle Stock.
 */
class SmartExchangeCoordinator(
    private val db: ConcordDatabase
) {
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()
    private val qrSerialDao = db.qrSerialDao()
    private val smartDao = db.qrSmartDao()
    private val pendingEmptyDao = db.pendingEmptyReturnDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val vehicleDao = db.vehicleDao()

    companion object {
        fun hasWriteAccess(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> StaffFeaturePermission.SMART_EXCHANGE in staffPermissions
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun hasViewAccess(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN, UserRole.OWNER_VIEW, UserRole.SUPERVISOR -> true
            UserRole.STAFF -> StaffFeaturePermission.SMART_EXCHANGE in staffPermissions
            UserRole.GUEST -> false
        }

        fun searchPendingRecords(
            records: List<CustomerEmptyPendingRecordEntity>,
            query: String,
            onlyOutstanding: Boolean = true
        ): List<CustomerEmptyPendingRecordEntity> {
            val base = if (onlyOutstanding) {
                records.filter { it.emptyPendingQty > 0 && it.status != "CLEARED" }
            } else {
                records
            }
            val q = query.trim().lowercase(Locale.US)
            if (q.isBlank()) return base.sortedByDescending { it.updatedAtMs }
            return base.filter { r ->
                r.customerName.lowercase(Locale.US).contains(q) ||
                    r.customerPhone.lowercase(Locale.US).contains(q) ||
                    r.productName.lowercase(Locale.US).contains(q) ||
                    r.brandCompany.lowercase(Locale.US).contains(q) ||
                    r.exchangeBatchCode.lowercase(Locale.US).contains(q) ||
                    r.recordKey.lowercase(Locale.US).contains(q) ||
                    r.deliveredQrIdsCsv.lowercase(Locale.US).contains(q)
            }.sortedByDescending { it.updatedAtMs }
        }
    }

    // =========================================================================
    // 1. PRODUCT-BASED FULL CYLINDER QR VALIDATION (SECTION 4)
    // =========================================================================

    suspend fun validateFullCylinderScan(
        rawQrCodeId: String,
        actor: UserAccountEntity,
        selectedProductIds: Set<Long>,
        alreadyScannedFullQrIds: Set<String>,
        alreadyScannedEmptyQrIds: Set<String> = emptySet(),
        sourceVehicleId: Long? = null,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()

        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "${actor.role.displayLabel} does not have write permission for C&A Smart Exchange."
            )
        }
        if (selectedProductIds.isEmpty()) {
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "Select at least one gas product before scanning Full cylinders."
            )
        }
        if (qrId.isBlank()) {
            return BatchScanItemResult(qrCodeId = rawQrCodeId, status = BatchScanStatus.INVALID, reason = "Empty QR code.")
        }

        val upperQr = qrId.uppercase(Locale.US)
        if (upperQr in alreadyScannedFullQrIds.map { it.uppercase(Locale.US) } ||
            upperQr in alreadyScannedEmptyQrIds.map { it.uppercase(Locale.US) }
        ) {
            logRejectedAudit(actor, qrId, "Smart Exchange – Full Scan", "Duplicate QR scan in batch", businessDate, now)
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.DUPLICATE,
                reason = "Duplicate scan: '$qrId' has already been scanned in this Smart Exchange."
            )
        }

        val lookup = lookupActiveValidCylinder(qrId, actor, "Smart Exchange – Full Scan", businessDate, now)
        if (lookup.errorResult != null) return lookup.errorResult
        val cylinder = lookup.cylinder!!

        // Mandatory Product Check
        if (cylinder.productId !in selectedProductIds) {
            val msg = "Wrong product: '$qrId' is ${cylinder.productName} (${cylinder.companyName}), which was not selected for Full Delivery."
            logRejectedAudit(actor, qrId, "Smart Exchange – Full Scan", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
        }

        // Strict Full status check
        if (cylinder.fillStatus != CylinderFillStatus.FULL) {
            val msg = "Invalid Full scan: '$qrId' (${cylinder.productName}) is ${cylinder.fillStatus.label}, not FULL."
            logRejectedAudit(actor, qrId, "Smart Exchange – Full Scan", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.INVALID, msg, now)
        }

        // Location check
        if (cylinder.locationType == CylinderLocationType.OLD_EMPTY_COLLECTION ||
            cylinder.locationType == CylinderLocationType.REFILL_PLANT
        ) {
            val msg = "Cylinder '$qrId' is at ${cylinder.locationDisplayLabel} and cannot be delivered."
            logRejectedAudit(actor, qrId, "Smart Exchange – Full Scan", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.INVALID, msg, now)
        }

        val expectedLoc = if (sourceVehicleId != null) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE
        if (cylinder.locationType != expectedLoc) {
            val msg = "Wrong location: Full cylinder '$qrId' is at ${cylinder.locationDisplayLabel}, expected ${expectedLoc.label}."
            logRejectedAudit(actor, qrId, "Smart Exchange – Full Scan", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.INVALID, msg, now)
        }
        if (sourceVehicleId != null && cylinder.vehicleId != null && cylinder.vehicleId != sourceVehicleId) {
            val msg = "Wrong vehicle: '$qrId' belongs to ${cylinder.vehicleName}, not selected dispatch vehicle."
            logRejectedAudit(actor, qrId, "Smart Exchange – Full Scan", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.INVALID, msg, now)
        }

        return itemResult(
            cylinder = cylinder,
            status = BatchScanStatus.ACCEPTED,
            reason = "Accepted Full • ${cylinder.productName} (${cylinder.companyName} ${cylinder.cylinderSize})".trim(),
            now = now
        )
    }

    // =========================================================================
    // 2. PRODUCT-BASED EMPTY CYLINDER QR VALIDATION (SECTION 5)
    // =========================================================================

    suspend fun validateEmptyCylinderScan(
        rawQrCodeId: String,
        actor: UserAccountEntity,
        selectedProductIds: Set<Long>,
        alreadyScannedEmptyQrIds: Set<String>,
        alreadyScannedFullQrIds: Set<String> = emptySet(),
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()

        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "${actor.role.displayLabel} does not have write permission for C&A Smart Exchange."
            )
        }
        if (selectedProductIds.isEmpty()) {
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "Select at least one Empty cylinder product before scanning."
            )
        }
        if (qrId.isBlank()) {
            return BatchScanItemResult(qrCodeId = rawQrCodeId, status = BatchScanStatus.INVALID, reason = "Empty QR code.")
        }

        val upperQr = qrId.uppercase(Locale.US)
        if (upperQr in alreadyScannedEmptyQrIds.map { it.uppercase(Locale.US) } ||
            upperQr in alreadyScannedFullQrIds.map { it.uppercase(Locale.US) }
        ) {
            logRejectedAudit(actor, qrId, "Smart Exchange – Empty Return", "Duplicate QR scan in batch", businessDate, now)
            return BatchScanItemResult(
                qrCodeId = qrId,
                status = BatchScanStatus.DUPLICATE,
                reason = "Duplicate scan: '$qrId' has already been scanned in this Smart Exchange."
            )
        }

        val lookup = lookupActiveValidCylinder(qrId, actor, "Smart Exchange – Empty Return", businessDate, now)
        if (lookup.errorResult != null) return lookup.errorResult
        val cylinder = lookup.cylinder!!

        // Mandatory Product Check
        if (cylinder.productId !in selectedProductIds) {
            val msg = "Wrong product: '$qrId' is ${cylinder.productName} (${cylinder.companyName}), which was not selected for Empty Return."
            logRejectedAudit(actor, qrId, "Smart Exchange – Empty Return", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
        }

        // Strict Empty status check — Full QR codes MUST be rejected in Empty Return section!
        if (cylinder.fillStatus != CylinderFillStatus.EMPTY) {
            val msg = "INVALID EMPTY SCAN – '$qrId' (${cylinder.productName}) is ${cylinder.fillStatus.label}. Full cylinders cannot be accepted in Empty Return."
            logRejectedAudit(actor, qrId, "Smart Exchange – Empty Return", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.INVALID, msg, now)
        }

        if (cylinder.locationType == CylinderLocationType.REFILL_PLANT ||
            cylinder.locationType == CylinderLocationType.OLD_EMPTY_COLLECTION ||
            cylinder.locationType == CylinderLocationType.MAIN_STORE
        ) {
            val msg = "Empty cylinder '$qrId' is already at ${cylinder.locationDisplayLabel} and cannot be returned by customer."
            logRejectedAudit(actor, qrId, "Smart Exchange – Empty Return", msg, businessDate, now)
            return itemResult(cylinder, BatchScanStatus.INVALID, msg, now)
        }

        return itemResult(
            cylinder = cylinder,
            status = BatchScanStatus.ACCEPTED,
            reason = "Accepted Empty • ${cylinder.productName} (${cylinder.companyName} ${cylinder.cylinderSize})".trim(),
            now = now
        )
    }

    // =========================================================================
    // 3. ONE FINAL ATOMIC SAVE ENTRY FOR C&A SMART EXCHANGE (SECTIONS 6 & 7)
    // =========================================================================

    suspend fun commitSmartExchangeAtomic(
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String = "",
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        addPendingConfirmed: Boolean,
        sourceVehicleId: Long? = null,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        transactionId: String = "SMX-${businessDate.replace("-", "")}-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} does not have permission to save C&A Smart Exchange entries.")
        }
        val cleanCustomer = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val cleanNotes = notes.trim()

        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Please select or enter a Customer Name before saving.")
        }
        if (selectedFullProductIds.isEmpty()) {
            return OperationResult.ValidationError("Select at least one Full gas product before saving.")
        }
        if (fullQrCodeIds.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Full Cylinder QR code before saving.")
        }
        if (emptyQrCodeIds.isNotEmpty() && selectedEmptyProductIds.isEmpty()) {
            return OperationResult.ValidationError("Select at least one Empty gas product for scanned Empty cylinders.")
        }

        val normFull = fullQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        val normEmpty = emptyQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }

        if (normFull.size != normFull.distinct().size || normEmpty.size != normEmpty.distinct().size) {
            return OperationResult.ValidationError("Duplicate QR codes detected in batch. Save aborted with zero stock changes.")
        }
        if (normFull.intersect(normEmpty.toSet()).isNotEmpty()) {
            return OperationResult.ValidationError("The same QR code cannot appear in both Full Delivered and Empty Returned.")
        }

        val now = System.currentTimeMillis()
        val sourceVehicle = if (sourceVehicleId != null) {
            vehicleDao.getVehicleById(sourceVehicleId)
                ?: return OperationResult.ValidationError("Selected dispatch vehicle not found.")
        } else null

        // Enforce Staff assigned-vehicle responsibility lock
        if (actor.role == UserRole.STAFF && sourceVehicle != null &&
            sourceVehicle.staffUserId != null && sourceVehicle.staffUserId != actor.id
        ) {
            return OperationResult.ValidationError(
                "Unauthorized vehicle access: ${actor.displayName} is not assigned to ${sourceVehicle.name}."
            )
        }

        val validatedFull = mutableListOf<BatchScanItemResult>()
        val seenFull = mutableSetOf<String>()
        for (qr in normFull) {
            val check = validateFullCylinderScan(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = selectedFullProductIds,
                alreadyScannedFullQrIds = seenFull,
                sourceVehicleId = sourceVehicle?.id,
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (check.status != BatchScanStatus.ACCEPTED || check.cylinder == null) {
                return OperationResult.ValidationError("Full QR validation failed for '$qr': ${check.reason} Entire Smart Exchange rolled back.")
            }
            seenFull.add(check.qrCodeId)
            validatedFull.add(check)
        }

        val validatedEmpty = mutableListOf<BatchScanItemResult>()
        val seenEmpty = mutableSetOf<String>()
        for (qr in normEmpty) {
            val check = validateEmptyCylinderScan(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = selectedEmptyProductIds,
                alreadyScannedEmptyQrIds = seenEmpty,
                alreadyScannedFullQrIds = seenFull,
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (check.status != BatchScanStatus.ACCEPTED || check.cylinder == null) {
                return OperationResult.ValidationError("Empty QR validation failed for '$qr': ${check.reason} Entire Smart Exchange rolled back.")
            }
            seenEmpty.add(check.qrCodeId)
            validatedEmpty.add(check)
        }

        val summary = SmartExchangeCalculator.computeSummary(validatedFull, validatedEmpty)
        if (summary.hasExcessEmptyError) {
            return OperationResult.ValidationError(summary.excessEmptyErrorMessage)
        }
        if (summary.emptyPendingTotal > 0 && !addPendingConfirmed) {
            return OperationResult.ValidationError(
                "Empty Pending (${summary.emptyPendingTotal}) detected. Tap 'Add Pending' to prepare customer pending records before Save Entry."
            )
        }

        return try {
            var successMsg = ""
            db.withTransaction {
                // Idempotency guard on unique transactionId
                val existingFullTx = txDao.getTransactionByRemoteId("${transactionId}_FULL_0")
                if (existingFullTx != null) {
                    throw SmartExchangeAbortException("Smart Exchange transaction '$transactionId' was already saved.")
                }

                // Stock sufficiency verification inside atomic transaction
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val fullByProd = validatedFull.mapNotNull { it.cylinder }.groupBy { it.productId }
                for ((prodId, cyls) in fullByProd) {
                    val availableFull = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, prodId, openings, allTxs).first
                    } else {
                        StockCalculator.currentStoreBalance(prodId, openings, allTxs).first
                    }
                    if (availableFull < cyls.size) {
                        val locLabel = sourceVehicle?.name ?: "Main Store"
                        throw SmartExchangeAbortException(
                            "Insufficient Full stock for ${cyls.first().productName} at $locLabel (Available: $availableFull, Needed: ${cyls.size}). Save aborted with zero partial updates."
                        )
                    }
                }

                val useVehicle = sourceVehicle != null

                // 1. Save Full Cylinder delivery records & move QR cylinders to CUSTOMER
                validatedFull.mapNotNull { it.cylinder }.forEachIndexed { idx, cyl ->
                    val txType = if (useVehicle) TransactionType.VEHICLE_CUSTOMER_SALE else TransactionType.STORE_FULL_DISPATCH_DIRECT
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${transactionId}_FULL_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Smart Exchange $transactionId | Full Out QR:${cyl.qrCodeId}] $cleanNotes".trim(),
                            customerName = cleanCustomer,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.CUSTOMER,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = false,
                        updatedAtMs = now,
                        lastOperationSummary = "Smart Exchange Full delivered to $cleanCustomer ($transactionId) by ${actor.displayName}"
                    )
                    cylinderDao.update(updated)
                    insertScanLog(cyl, updated, "C&A Smart Exchange (Full Delivered)", actor, businessDate, now, txId, cleanCustomer, "${transactionId}_F_$idx", cleanNotes)
                    db.antiTheftDao().appendAuditLog(
                        PermanentCylinderAuditEntity(
                            auditKey = "SMX_PERM_${transactionId}_F_$idx",
                            transactionRef = transactionId,
                            operationType = "SMART_EXCHANGE_FULL_DELIVERED",
                            qrCodeId = cyl.qrCodeId,
                            physicalSerialNumber = cyl.physicalSerialNumber,
                            productId = cyl.productId,
                            productName = cyl.productName,
                            brandName = cyl.companyName,
                            staffId = actor.id,
                            staffName = "${actor.displayName} (${actor.role.displayLabel})",
                            adminId = if (actor.role == UserRole.ADMIN) actor.id else 0L,
                            adminName = if (actor.role == UserRole.ADMIN) actor.displayName else "",
                            previousLocation = cyl.locationDisplayLabel,
                            newLocation = updated.locationDisplayLabel,
                            previousStatus = cyl.fillStatus.label,
                            newStatus = updated.fillStatus.label,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            customerName = cleanCustomer,
                            businessDate = businessDate,
                            timestampMs = now
                        )
                    )
                }

                // 2. Save Empty Cylinder return records & move QR cylinders into Store / Vehicle stock
                validatedEmpty.mapNotNull { it.cylinder }.forEachIndexed { idx, cyl ->
                    val txType = if (useVehicle) TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER else TransactionType.STORE_EMPTY_FROM_CUSTOMER
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${transactionId}_EMP_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Smart Exchange $transactionId | Empty In QR:${cyl.qrCodeId}] $cleanNotes".trim(),
                            customerName = cleanCustomer,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = if (useVehicle) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                        vehicleId = sourceVehicle?.id,
                        vehicleName = sourceVehicle?.name.orEmpty(),
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = useVehicle,
                        updatedAtMs = now,
                        lastOperationSummary = if (useVehicle) {
                            "${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL} (${sourceVehicle?.name})"
                        } else {
                            "Smart Exchange Empty returned by $cleanCustomer ($transactionId) via ${actor.displayName}"
                        }
                    )
                    cylinderDao.update(updated)
                    if (useVehicle && sourceVehicle != null) {
                        val existingHold = pendingEmptyDao.getActiveHoldByQr(updated.qrCodeId)
                        if (existingHold == null) {
                            pendingEmptyDao.insert(
                                PendingEmptyReturnEntity(
                                    holdKey = "SMX_EMP_${updated.qrCodeId}_${transactionId}_$idx",
                                    qrCodeId = updated.qrCodeId,
                                    productId = updated.productId,
                                    productName = updated.productName,
                                    gasCategory = updated.gasCategory.displayName,
                                    brandCompany = updated.companyName,
                                    cylinderSize = updated.cylinderSize,
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    vehicleId = sourceVehicle.id,
                                    vehicleName = sourceVehicle.name,
                                    customerName = cleanCustomer,
                                    businessDate = businessDate,
                                    status = PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name,
                                    returnedAtMs = now,
                                    notes = "FROM_VEHICLE_EMPTY | ${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL}${if (cleanNotes.isNotBlank()) " | $cleanNotes" else ""}"
                                )
                            )
                        }
                    }
                    insertScanLog(cyl, updated, "C&A Smart Exchange (Empty Returned)", actor, businessDate, now, txId, cleanCustomer, "${transactionId}_E_$idx", cleanNotes)
                    db.antiTheftDao().appendAuditLog(
                        PermanentCylinderAuditEntity(
                            auditKey = "SMX_PERM_${transactionId}_E_$idx",
                            transactionRef = transactionId,
                            operationType = "SMART_EXCHANGE_EMPTY_RETURNED",
                            qrCodeId = cyl.qrCodeId,
                            physicalSerialNumber = cyl.physicalSerialNumber,
                            productId = cyl.productId,
                            productName = cyl.productName,
                            brandName = cyl.companyName,
                            staffId = actor.id,
                            staffName = "${actor.displayName} (${actor.role.displayLabel})",
                            adminId = if (actor.role == UserRole.ADMIN) actor.id else 0L,
                            adminName = if (actor.role == UserRole.ADMIN) actor.displayName else "",
                            previousLocation = cyl.locationDisplayLabel,
                            newLocation = updated.locationDisplayLabel,
                            previousStatus = cyl.fillStatus.label,
                            newStatus = updated.fillStatus.label,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            customerName = cleanCustomer,
                            businessDate = businessDate,
                            timestampMs = now
                        )
                    )
                }

                // 3. Create Customer Empty Pending records ONLY when emptyPendingQty > 0
                //    Strictly separated by (productId, normalizedBrand) so Arab Gas & Emirates Gas NEVER mix!
                //    NOTE: Pending Empty Cylinders are NEVER counted as available Store or Vehicle Stock!
                val fullCylsByKey = validatedFull.mapNotNull { it.cylinder }.groupBy {
                    it.productId to QrInventoryAutomationConstants.normalizeBrandKey(it.companyName, it.productName)
                }
                val emptyCylsByKey = validatedEmpty.mapNotNull { it.cylinder }.groupBy {
                    it.productId to QrInventoryAutomationConstants.normalizeBrandKey(it.companyName, it.productName)
                }
                var pendingRecordsCreated = 0
                for (line in summary.productLines) {
                    if (line.emptyPendingQty > 0) {
                        val brandKey = QrInventoryAutomationConstants.normalizeBrandKey(line.brandCompany, line.productName)
                        val key = line.productId to brandKey
                        val fList = fullCylsByKey[key].orEmpty()
                        val eList = emptyCylsByKey[key].orEmpty()
                        val brandSafe = brandKey.replace(" ", "_")
                        smartDao.insertCustomerEmptyPending(
                            CustomerEmptyPendingRecordEntity(
                                recordKey = "${transactionId}_PEND_${line.productId}_$brandSafe",
                                exchangeBatchCode = transactionId,
                                customerName = cleanCustomer,
                                customerPhone = cleanPhone,
                                productId = line.productId,
                                productName = line.productName,
                                categoryName = line.categoryName,
                                brandCompany = line.brandCompany,
                                cylinderSize = line.cylinderSize,
                                fullDeliveredQty = line.fullDeliveredQty,
                                emptyReceivedQty = line.emptyReturnedQty,
                                emptyPendingQty = line.emptyPendingQty,
                                deliveredQrIdsCsv = fList.joinToString(",") { it.qrCodeId },
                                returnedQrIdsCsv = eList.joinToString(",") { it.qrCodeId },
                                vehicleId = sourceVehicle?.id,
                                vehicleName = sourceVehicle?.name.orEmpty(),
                                staffId = actor.id,
                                staffName = actor.displayName,
                                businessDate = businessDate,
                                status = if (line.emptyReturnedQty == 0) "OPEN" else "PARTIAL",
                                notes = cleanNotes,
                                createdAtMs = now,
                                updatedAtMs = now
                            )
                        )
                        pendingRecordsCreated++
                    }
                }

                // 4. Append immutable Smart Exchange audit record with unique Transaction ID, User ID, Role & ALL QR serials
                val fullQrsCsv = normFull.joinToString(",")
                val emptyQrsCsv = normEmpty.joinToString(",")
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMX_AUDIT_$transactionId",
                        transactionId = transactionId,
                        activeQrCodeId = normFull.firstOrNull().orEmpty(),
                        eventType = "SMART_EXCHANGE_SAVE",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        newStatus = "FULL:${summary.fullDeliveredTotal},EMPTY:${summary.emptyReturnedTotal},PENDING:${summary.emptyPendingTotal}",
                        newLocation = cleanCustomer,
                        details = buildString {
                            append("Smart Exchange $transactionId | UserID:${actor.id} (${actor.displayName}, ${actor.role.name})")
                            append(" | Customer: $cleanCustomer (${cleanPhone.ifBlank { "No mobile" }})")
                            append(" | Full(${summary.fullDeliveredTotal}): [$fullQrsCsv]")
                            append(" | Empty(${summary.emptyReturnedTotal}): [${emptyQrsCsv.ifBlank { "NONE" }}]")
                            append(" | Pending: ${summary.emptyPendingTotal}")
                            if (cleanNotes.isNotBlank()) append(" | Note: $cleanNotes")
                        },
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                successMsg = buildString {
                    append("Smart Exchange saved ($transactionId) for $cleanCustomer: ")
                    append("${summary.fullDeliveredTotal} Full delivered, ${summary.emptyReturnedTotal} Empty returned")
                    if (summary.emptyPendingTotal > 0) {
                        append(", ${summary.emptyPendingTotal} Empty Pending tracked ($pendingRecordsCreated record(s)).")
                    } else {
                        append(" (0 Pending).")
                    }
                }
            }
            OperationResult.Success(successMsg)
        } catch (abort: SmartExchangeAbortException) {
            OperationResult.ValidationError(abort.message ?: "Smart Exchange aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Smart Exchange save failed: ${e.message ?: "Unknown database error"}")
        }
    }

    // =========================================================================
    // 3B. AUDITED PRE-SAVE DRAFT QR REMOVAL & ADMIN-ONLY TRANSACTION CORRECTION
    // =========================================================================

    /**
     * Records an immutable audit entry whenever an authorized Admin or Staff user removes
     * an incorrectly scanned cylinder from the temporary Smart Exchange draft before saving.
     * Read-only roles (Owner / Supervisor) and unauthorized Staff are strictly denied.
     */
    suspend fun recordDraftScanRemovalAudit(
        actor: UserAccountEntity,
        qrCodeId: String,
        scanDirection: String, // "FULL" or "EMPTY"
        customerName: String,
        reason: String,
        businessDate: String = todayDate(),
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError(
                "${actor.role.displayLabel} does not have permission to modify Smart Exchange draft scans."
            )
        }
        val cleanQr = QrInventoryCoordinator.normalizeQrCodeId(qrCodeId)
        val cleanReason = reason.trim().ifBlank { "Incorrectly scanned cylinder removed before save" }
        val now = System.currentTimeMillis()
        val eventKey = "SMX_RM_${cleanQr}_${now}_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"

        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = eventKey,
                activeQrCodeId = cleanQr,
                eventType = "SMART_EXCHANGE_DRAFT_QR_REMOVED",
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                newStatus = "REMOVED_FROM_${scanDirection.uppercase(Locale.US)}_DRAFT",
                newLocation = customerName.trim().ifBlank { "Draft" },
                details = "Removed $scanDirection draft QR '$cleanQr' before save by ${actor.displayName} (ID:${actor.id}, ${actor.role.name}) | Customer: ${customerName.trim().ifBlank { "Unselected" }} | Reason: $cleanReason",
                businessDate = businessDate,
                timestampMs = now
            )
        )
        db.antiTheftDao().appendAuditLog(
            PermanentCylinderAuditEntity(
                auditKey = "PERM_$eventKey",
                transactionRef = "DRAFT_REMOVAL",
                operationType = "SMART_EXCHANGE_DRAFT_QR_REMOVED",
                qrCodeId = cleanQr,
                staffId = actor.id,
                staffName = "${actor.displayName} (${actor.role.displayLabel})",
                adminId = if (actor.role == UserRole.ADMIN) actor.id else 0L,
                adminName = if (actor.role == UserRole.ADMIN) actor.displayName else "",
                previousStatus = "SCANNED_$scanDirection",
                newStatus = "REMOVED_PRE_SAVE",
                customerName = customerName.trim(),
                correctionReason = cleanReason,
                businessDate = businessDate,
                timestampMs = now
            )
        )
        return OperationResult.Success("Removed '$cleanQr' from $scanDirection draft (logged to audit history).")
    }

    /**
     * Admin-only post-save Smart Exchange correction note with permanent append-only audit trail.
     * Original transaction entries are NEVER modified or deleted.
     * Staff, Owner, and Supervisor attempts are strictly blocked and logged as security alerts.
     */
    suspend fun recordAdminSmartExchangeCorrection(
        actor: UserAccountEntity,
        originalTransactionId: String,
        correctionSummary: String,
        reason: String,
        businessDate: String = todayDate()
    ): OperationResult {
        val cleanTxId = originalTransactionId.trim()
        val cleanSummary = correctionSummary.trim()
        val cleanReason = reason.trim()
        val now = System.currentTimeMillis()

        if (actor.role != UserRole.ADMIN) {
            db.antiTheftDao().insertAlert(
                AntiTheftSecurityAlertEntity(
                    alertKey = "ALRT_SMX_CORR_${now}_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}",
                    alertType = AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT,
                    severity = "CRITICAL",
                    businessDate = businessDate,
                    qrCodeId = cleanTxId,
                    expectedInfo = "Admin authorization required for Smart Exchange correction",
                    scannedInfo = "Attempted by ${actor.displayName} (${actor.role.name})",
                    staffId = actor.id,
                    staffName = actor.displayName,
                    locationLabel = "Smart Exchange History",
                    details = "Unauthorized Smart Exchange history modification attempt on '$cleanTxId' by ${actor.displayName} (${actor.role.name}).",
                    timestampMs = now
                )
            )
            return OperationResult.ValidationError(
                "Only Admin can record Smart Exchange transaction corrections. Attempt logged."
            )
        }
        if (cleanTxId.isBlank() || cleanSummary.isBlank() || cleanReason.isBlank()) {
            return OperationResult.ValidationError("Transaction ID, correction details, and reason are required.")
        }

        val correctionKey = "SMX_CORR_${cleanTxId}_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = correctionKey,
                transactionId = cleanTxId,
                activeQrCodeId = cleanTxId,
                eventType = "SMART_EXCHANGE_ADMIN_CORRECTION",
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                newStatus = "ADMIN_CORRECTION_APPENDED",
                details = "Admin Correction on $cleanTxId by ${actor.displayName} (ID:${actor.id}) | Change: $cleanSummary | Reason: $cleanReason",
                businessDate = businessDate,
                timestampMs = now
            )
        )
        db.antiTheftDao().appendAuditLog(
            PermanentCylinderAuditEntity(
                auditKey = "PERM_$correctionKey",
                transactionRef = cleanTxId,
                originalAuditKey = "SMX_AUDIT_$cleanTxId",
                isAdminCorrection = true,
                correctionReason = "$cleanSummary — Reason: $cleanReason",
                operationType = "SMART_EXCHANGE_ADMIN_CORRECTION",
                qrCodeId = cleanTxId,
                staffId = actor.id,
                staffName = actor.displayName,
                adminId = actor.id,
                adminName = actor.displayName,
                businessDate = businessDate,
                timestampMs = now
            )
        )
        return OperationResult.Success("Admin correction appended to audit history for $cleanTxId (original preserved).")
    }

    // =========================================================================
    // 4. FUTURE PENDING EMPTY RETURN — QR IDENTIFICATION & ATOMIC SETTLEMENT (SECTION 8)
    // =========================================================================

    /**
     * Scans an Empty Cylinder QR in Future Pending Empty Return mode:
     * - Enforces mandatory Product Selection (LPG / Industrial).
     * - Rejects Full cylinders, wrong products, retired QRs, duplicates.
     * - Automatically identifies the linked Customer Empty Pending Transaction via QR lineage,
     *   explicit manual selection, or Customer + Product matching.
     */
    suspend fun identifyAndValidatePendingReturnQr(
        rawQrCodeId: String,
        actor: UserAccountEntity,
        selectedProductIds: Set<Long>,
        alreadyScannedItems: List<SmartExchangePendingReturnScanItem>,
        selectedPendingRecordId: Long? = null,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): SmartExchangePendingReturnScanItem {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()

        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "${actor.role.displayLabel} cannot process Future Pending Empty Returns.",
                scannedAtMs = now
            )
        }
        if (selectedProductIds.isEmpty()) {
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = "Select at least one gas product before scanning returned Empty cylinders.",
                scannedAtMs = now
            )
        }
        if (qrId.isBlank()) {
            return SmartExchangePendingReturnScanItem(
                qrCodeId = rawQrCodeId,
                status = BatchScanStatus.INVALID,
                reason = "Empty QR code.",
                scannedAtMs = now
            )
        }

        val acceptedAlready = alreadyScannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
        if (qrId.uppercase(Locale.US) in acceptedAlready.map { it.qrCodeId.uppercase(Locale.US) }) {
            logRejectedAudit(actor, qrId, "Future Pending Empty Return", "Duplicate QR scan", businessDate, now)
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.DUPLICATE,
                reason = "Duplicate scan: '$qrId' is already in this Pending Return batch.",
                scannedAtMs = now
            )
        }

        val lookup = lookupActiveValidCylinder(qrId, actor, "Future Pending Empty Return", businessDate, now)
        if (lookup.errorResult != null) {
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = lookup.errorResult.status,
                reason = lookup.errorResult.reason,
                cylinder = lookup.errorResult.cylinder,
                scannedAtMs = now
            )
        }
        val cylinder = lookup.cylinder!!

        // Mandatory Product Check
        if (cylinder.productId !in selectedProductIds) {
            val msg = "Wrong product: '$qrId' is ${cylinder.productName} (${cylinder.companyName}), which was not selected."
            logRejectedAudit(actor, qrId, "Future Pending Empty Return", msg, businessDate, now)
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.PRODUCT_MISMATCH,
                reason = msg,
                cylinder = cylinder,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                scannedAtMs = now
            )
        }

        // Strict Empty validation
        if (cylinder.fillStatus != CylinderFillStatus.EMPTY) {
            val msg = "INVALID EMPTY RETURN – '$qrId' (${cylinder.productName}) is ${cylinder.fillStatus.label}. Only EMPTY cylinders can settle pending empty balances."
            logRejectedAudit(actor, qrId, "Future Pending Empty Return", msg, businessDate, now)
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = msg,
                cylinder = cylinder,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                scannedAtMs = now
            )
        }

        if (cylinder.locationType == CylinderLocationType.MAIN_STORE ||
            cylinder.locationType == CylinderLocationType.REFILL_PLANT ||
            cylinder.locationType == CylinderLocationType.OLD_EMPTY_COLLECTION
        ) {
            val msg = "Cylinder '$qrId' is already at ${cylinder.locationDisplayLabel} and cannot be returned again."
            logRejectedAudit(actor, qrId, "Future Pending Empty Return", msg, businessDate, now)
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = msg,
                cylinder = cylinder,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                scannedAtMs = now
            )
        }

        // Identify linked Customer Empty Pending Transaction
        val allOpenRecords = smartDao.getAllCustomerEmptyPendingOnce()
            .filter { it.emptyPendingQty > 0 && it.status != "CLEARED" }

        // Prevent duplicate returns of a QR already settled in returnedQrIdsCsv
        val alreadyReturnedInDb = allOpenRecords.any { rec ->
            rec.returnedQrIdsCsv.split(",").any { it.trim().equals(qrId, ignoreCase = true) }
        }
        if (alreadyReturnedInDb) {
            val msg = "Duplicate return blocked: '$qrId' was already recorded as returned."
            logRejectedAudit(actor, qrId, "Future Pending Empty Return", msg, businessDate, now)
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.DUPLICATE,
                reason = msg,
                cylinder = cylinder,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                scannedAtMs = now
            )
        }

        val queuedCountByRecordId = acceptedAlready.groupingBy { it.pendingRecordId }.eachCount()
        fun remainingFor(rec: CustomerEmptyPendingRecordEntity): Int =
            rec.emptyPendingQty - (queuedCountByRecordId[rec.id] ?: 0)

        // All historical QR IDs for this cylinder's permanent identity (survives damaged QR replacements!)
        val identityQrs = cylinderDao.getByIdentityIdOnce(cylinder.effectiveCylinderId)
            .map { it.qrCodeId.uppercase(Locale.US) }
            .toSet() + qrId.uppercase(Locale.US)

        // Priority 1: Direct QR match inside deliveredQrIdsCsv on an open pending record (with strict Brand check)
        val qrMatchedRecord = allOpenRecords.firstOrNull { rec ->
            remainingFor(rec) > 0 &&
                rec.productId == cylinder.productId &&
                QrInventoryAutomationConstants.isSameBrand(rec.brandCompany, rec.productName, cylinder.companyName, cylinder.productName) &&
                rec.deliveredQrIdsCsv.split(",").any { it.trim().uppercase(Locale.US) in identityQrs }
        }

        // Priority 2: Explicitly selected Pending Record via Manual Customer Search (with strict Brand check)
        val manualSelectedRecord = if (qrMatchedRecord == null && selectedPendingRecordId != null) {
            val picked = allOpenRecords.firstOrNull { it.id == selectedPendingRecordId }
            if (picked != null &&
                picked.productId == cylinder.productId &&
                QrInventoryAutomationConstants.isSameBrand(picked.brandCompany, picked.productName, cylinder.companyName, cylinder.productName) &&
                remainingFor(picked) > 0
            ) picked else null
        } else null

        // Priority 3: Customer name + Product + Brand match from cylinder's last customer
        val customerMatchedRecord = if (qrMatchedRecord == null && manualSelectedRecord == null && cylinder.customerName.isNotBlank()) {
            allOpenRecords.firstOrNull { rec ->
                remainingFor(rec) > 0 &&
                    rec.productId == cylinder.productId &&
                    QrInventoryAutomationConstants.isSameBrand(rec.brandCompany, rec.productName, cylinder.companyName, cylinder.productName) &&
                    rec.customerName.equals(cylinder.customerName.trim(), ignoreCase = true)
            }
        } else null

        val matched = qrMatchedRecord ?: manualSelectedRecord ?: customerMatchedRecord
        if (matched == null) {
            val hint = if (selectedPendingRecordId != null) {
                "Selected pending record has no remaining pending balance for ${cylinder.productName}."
            } else {
                "No open Customer Empty Pending record found for '${cylinder.qrCodeId}' (${cylinder.productName}). Search and select the customer's pending record first."
            }
            logRejectedAudit(actor, qrId, "Future Pending Empty Return", hint, businessDate, now)
            return SmartExchangePendingReturnScanItem(
                qrCodeId = qrId,
                status = BatchScanStatus.INVALID,
                reason = hint,
                cylinder = cylinder,
                productId = cylinder.productId,
                productName = cylinder.productName,
                brandCompany = cylinder.companyName,
                cylinderSize = cylinder.cylinderSize,
                scannedAtMs = now
            )
        }

        val remainingBefore = remainingFor(matched)
        val remainingAfter = (remainingBefore - 1).coerceAtLeast(0)
        return SmartExchangePendingReturnScanItem(
            qrCodeId = qrId,
            status = BatchScanStatus.ACCEPTED,
            reason = if (qrMatchedRecord != null) {
                "Auto-linked by QR to ${matched.customerName} (${matched.exchangeBatchCode}) • Remaining: $remainingAfter"
            } else {
                "Matched to ${matched.customerName} (${matched.exchangeBatchCode}) • Remaining: $remainingAfter"
            },
            cylinder = cylinder,
            pendingRecordId = matched.id,
            pendingTransactionId = matched.exchangeBatchCode,
            customerName = matched.customerName,
            customerPhone = matched.customerPhone,
            productId = matched.productId,
            productName = matched.productName,
            brandCompany = matched.brandCompany,
            cylinderSize = matched.cylinderSize,
            originalPendingQty = matched.emptyPendingQty,
            remainingPendingAfterScan = remainingAfter,
            matchedAutomaticallyByQr = qrMatchedRecord != null,
            scannedAtMs = now
        )
    }

    /**
     * One final atomic SAVE ENTRY for Future Pending Empty Returns (supports partial returns
     * and multiple products / cylinders in one batch).
     * Store (or Vehicle) Empty Stock increases ONLY AFTER this atomic save succeeds!
     */
    suspend fun commitPendingEmptyReturnBatchAtomic(
        actor: UserAccountEntity,
        selectedProductIds: Set<Long>,
        acceptedItems: List<SmartExchangePendingReturnScanItem>,
        sourceVehicleId: Long? = null,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        returnBatchId: String = "SMXRET-${businessDate.replace("-", "")}-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot save Future Pending Empty Returns.")
        }
        if (selectedProductIds.isEmpty()) {
            return OperationResult.ValidationError("Select at least one gas product before saving Pending Empty Returns.")
        }
        val validItems = acceptedItems.filter { it.status == BatchScanStatus.ACCEPTED && it.pendingRecordId != null }
        if (validItems.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one valid Empty Cylinder QR before saving.")
        }
        if (validItems.map { it.qrCodeId.uppercase(Locale.US) }.distinct().size != validItems.size) {
            return OperationResult.ValidationError("Duplicate QR codes found in Pending Return batch.")
        }

        val now = System.currentTimeMillis()
        val cleanNotes = notes.trim()
        val targetVehicle = if (sourceVehicleId != null) {
            vehicleDao.getVehicleById(sourceVehicleId)
                ?: return OperationResult.ValidationError("Selected vehicle not found.")
        } else null

        return try {
            var settledCount = 0
            var totalRemainingAfter = 0
            db.withTransaction {
                if (txDao.getTransactionByRemoteId("${returnBatchId}_0") != null) {
                    throw SmartExchangeAbortException("Pending Return batch '$returnBatchId' was already saved.")
                }

                val useVehicle = targetVehicle != null
                validItems.forEachIndexed { idx, item ->
                    val qrId = QrInventoryCoordinator.normalizeQrCodeId(item.qrCodeId)
                    val cyl = cylinderDao.getByQrCodeId(qrId)
                        ?: throw SmartExchangeAbortException("Cylinder '$qrId' not found. Batch rolled back.")
                    if (!cyl.isActive || cyl.replacedByQrCodeId.isNotBlank()) {
                        throw SmartExchangeAbortException("Cylinder '$qrId' is retired. Batch rolled back.")
                    }
                    if (cyl.productId !in selectedProductIds) {
                        throw SmartExchangeAbortException("Cylinder '$qrId' (${cyl.productName}) is not in selected products. Batch rolled back.")
                    }
                    if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
                        throw SmartExchangeAbortException("Cylinder '$qrId' is ${cyl.fillStatus.label}, not EMPTY. Batch rolled back.")
                    }
                    if (cyl.locationType == CylinderLocationType.MAIN_STORE || cyl.locationType == CylinderLocationType.REFILL_PLANT) {
                        throw SmartExchangeAbortException("Cylinder '$qrId' is already at ${cyl.locationDisplayLabel}. Duplicate return blocked.")
                    }

                    val recId = item.pendingRecordId!!
                    val liveRec = smartDao.getAllCustomerEmptyPendingOnce().firstOrNull { it.id == recId }
                        ?: throw SmartExchangeAbortException("Pending record #$recId not found. Batch rolled back.")
                    if (liveRec.emptyPendingQty <= 0 || liveRec.status == "CLEARED") {
                        throw SmartExchangeAbortException("Pending record ${liveRec.exchangeBatchCode} for ${liveRec.customerName} is already cleared. Over-return blocked.")
                    }
                    if (liveRec.productId != cyl.productId ||
                        !QrInventoryAutomationConstants.isSameBrand(liveRec.brandCompany, liveRec.productName, cyl.companyName, cyl.productName)
                    ) {
                        throw SmartExchangeAbortException("Product or brand mismatch (Arab Gas vs Emirates Gas) between cylinder '$qrId' and pending record ${liveRec.exchangeBatchCode}.")
                    }

                    val txType = if (useVehicle) TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER else TransactionType.STORE_EMPTY_FROM_CUSTOMER
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${returnBatchId}_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = targetVehicle?.id,
                            vehicleName = targetVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Pending Empty Return $returnBatchId | Orig:${liveRec.exchangeBatchCode} | QR:$qrId] $cleanNotes".trim(),
                            customerName = liveRec.customerName,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )

                    val newReceived = liveRec.emptyReceivedQty + 1
                    val newPending = (liveRec.emptyPendingQty - 1).coerceAtLeast(0)
                    val newStatus = if (newPending == 0) "CLEARED" else "PARTIAL"
                    val newReturnedCsv = listOf(liveRec.returnedQrIdsCsv, qrId)
                        .filter { it.isNotBlank() }
                        .joinToString(",")

                    smartDao.updateCustomerEmptyPending(
                        liveRec.copy(
                            emptyReceivedQty = newReceived,
                            emptyPendingQty = newPending,
                            returnedQrIdsCsv = newReturnedCsv,
                            status = newStatus,
                            updatedAtMs = now
                        )
                    )

                    val updatedCyl = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = if (useVehicle) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE,
                        vehicleId = targetVehicle?.id,
                        vehicleName = targetVehicle?.name.orEmpty(),
                        customerName = liveRec.customerName,
                        isPendingEmptyReturn = useVehicle,
                        updatedAtMs = now,
                        lastOperationSummary = if (useVehicle) {
                            "${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL} (${targetVehicle?.name})"
                        } else {
                            "Future Pending Empty Returned for ${liveRec.customerName} (${liveRec.exchangeBatchCode}) by ${actor.displayName}"
                        }
                    )
                    cylinderDao.update(updatedCyl)
                    if (useVehicle && targetVehicle != null) {
                        val existingHold = pendingEmptyDao.getActiveHoldByQr(updatedCyl.qrCodeId)
                        if (existingHold == null) {
                            pendingEmptyDao.insert(
                                PendingEmptyReturnEntity(
                                    holdKey = "SMXRET_EMP_${updatedCyl.qrCodeId}_${returnBatchId}_$idx",
                                    qrCodeId = updatedCyl.qrCodeId,
                                    productId = updatedCyl.productId,
                                    productName = updatedCyl.productName,
                                    gasCategory = updatedCyl.gasCategory.displayName,
                                    brandCompany = updatedCyl.companyName,
                                    cylinderSize = updatedCyl.cylinderSize,
                                    staffId = actor.id,
                                    staffName = actor.displayName,
                                    vehicleId = targetVehicle.id,
                                    vehicleName = targetVehicle.name,
                                    customerName = liveRec.customerName,
                                    businessDate = businessDate,
                                    status = PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name,
                                    returnedAtMs = now,
                                    notes = "FROM_VEHICLE_EMPTY | ${QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL}${if (cleanNotes.isNotBlank()) " | $cleanNotes" else ""}"
                                )
                            )
                        }
                    }
                    insertScanLog(cyl, updatedCyl, "Smart Exchange – Future Pending Empty Return", actor, businessDate, now, txId, liveRec.customerName, "${returnBatchId}_$idx", cleanNotes)
                    settledCount++
                }

                totalRemainingAfter = smartDao.getAllCustomerEmptyPendingOnce()
                    .filter { it.id in validItems.mapNotNull { i -> i.pendingRecordId }.toSet() }
                    .sumOf { it.emptyPendingQty }

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMXRET_AUDIT_$returnBatchId",
                        transactionId = returnBatchId,
                        activeQrCodeId = validItems.first().qrCodeId,
                        eventType = "SMART_EXCHANGE_PENDING_RETURN",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        newStatus = "RETURNED:$settledCount,REMAINING:$totalRemainingAfter",
                        newLocation = targetVehicle?.name ?: "Main Store",
                        details = "Future Pending Return $returnBatchId • Settled $settledCount empty cylinder(s) into ${targetVehicle?.name ?: "Main Store"} • Remaining pending on touched records: $totalRemainingAfter",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
            }
            OperationResult.Success(
                "Saved Future Pending Empty Return ($returnBatchId): $settledCount cylinder(s) returned to ${targetVehicle?.name ?: "Main Store"}. Remaining pending on updated record(s): $totalRemainingAfter."
            )
        } catch (abort: SmartExchangeAbortException) {
            OperationResult.ValidationError(abort.message ?: "Pending Empty Return aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Pending Empty Return save failed: ${e.message ?: "Unknown database error"}")
        }
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private data class CylinderLookupOutcome(
        val cylinder: CylinderQrEntity? = null,
        val errorResult: BatchScanItemResult? = null
    )

    private suspend fun lookupActiveValidCylinder(
        qrId: String,
        actor: UserAccountEntity,
        workflowLabel: String,
        businessDate: String,
        now: Long
    ): CylinderLookupOutcome {
        val sticker = qrSerialDao.getStickerByQrId(qrId)
        if (sticker != null && sticker.status == QrStickerStatus.RETIRED.name) {
            val repInfo = if (sticker.replacedByQrId.isNotBlank()) " Active QR: ${sticker.replacedByQrId}." else ""
            val msg = "Retired / Replaced QR '$qrId' is permanently blocked.$repInfo"
            logRejectedAudit(actor, qrId, workflowLabel, msg, businessDate, now)
            return CylinderLookupOutcome(errorResult = BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now))
        }
        if (sticker != null && sticker.status == QrStickerStatus.DAMAGED.name) {
            val msg = "QR '$qrId' is marked DAMAGED and must be replaced before scanning."
            logRejectedAudit(actor, qrId, workflowLabel, msg, businessDate, now)
            return CylinderLookupOutcome(errorResult = BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now))
        }

        val cylinder = cylinderDao.getByQrCodeId(qrId)
        if (cylinder == null) {
            val err = when {
                sticker != null && sticker.status == QrStickerStatus.UNUSED.name ->
                    BatchScanItemResult(qrId, BatchScanStatus.PENDING_REGISTRATION, "Unused QR '$qrId' must be registered to a cylinder first.", scannedAtMs = now)
                sticker != null && sticker.status == QrStickerStatus.PENDING_REGISTRATION.name ->
                    BatchScanItemResult(qrId, BatchScanStatus.PENDING_REGISTRATION, "QR '$qrId' is awaiting Admin registration approval.", scannedAtMs = now)
                else -> {
                    val msg = "Unregistered / invalid QR '$qrId' not found in C&A GAS cylinder registry."
                    logRejectedAudit(actor, qrId, workflowLabel, msg, businessDate, now)
                    BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now)
                }
            }
            return CylinderLookupOutcome(errorResult = err)
        }

        if (!cylinder.isActive || cylinder.replacedByQrCodeId.isNotBlank()) {
            val msg = "Old / Replaced QR '$qrId' is retired (Active QR: ${cylinder.replacedByQrCodeId.ifBlank { "None" }})."
            logRejectedAudit(actor, qrId, workflowLabel, msg, businessDate, now)
            return CylinderLookupOutcome(errorResult = itemResult(cylinder, BatchScanStatus.INVALID, msg, now))
        }

        return CylinderLookupOutcome(cylinder = cylinder)
    }

    private fun itemResult(
        cylinder: CylinderQrEntity,
        status: BatchScanStatus,
        reason: String,
        now: Long
    ): BatchScanItemResult = BatchScanItemResult(
        qrCodeId = cylinder.qrCodeId,
        status = status,
        reason = reason,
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

    private suspend fun insertScanLog(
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
                operationCode = "SMART_EXCHANGE",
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

    private suspend fun logRejectedAudit(
        actor: UserAccountEntity,
        qrId: String,
        workflowTitle: String,
        reason: String,
        businessDate: String,
        now: Long
    ) {
        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = "SMX_REJ_${qrId}_${now}_${(100..999).random()}",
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

    private class SmartExchangeAbortException(message: String) : RuntimeException(message)
}
