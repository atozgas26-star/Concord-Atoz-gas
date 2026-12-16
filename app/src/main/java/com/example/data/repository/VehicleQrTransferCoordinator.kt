package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.SmartQrCodeParser
import com.example.data.local.StockTransactionEntity
import com.example.data.local.TransferStockType
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleQrScannedCylinder
import com.example.data.local.VehicleQrTransferEntity
import com.example.data.local.VehicleTransferBatchAggregator
import com.example.data.local.VehicleTransferEntryMode
import com.example.data.local.VehicleTransferProductLine
import com.example.data.local.VehicleTransferScanLeg
import com.example.data.local.VehicleTransferSyncStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Backend coordinator for C&A GAS Smart QR Vehicle-to-Vehicle Cylinder Transfer (v9.4.0).
 *
 * Guarantees:
 * 1. Full backward compatibility with existing/old C&A GAS QR codes AND new structured QR formats.
 * 2. Strict role-based enforcement on backend:
 *    - Admin: QR scan + Manual entry + Batch QR scan + Audited corrections + Optional negative-stock override with reason.
 *    - Staff: QR scanning ONLY (when authorized by Admin) — zero manual quantity entry, zero overrides, zero deletions.
 *    - Owner: Strictly view-only (all write attempts rejected and audit-logged).
 * 3. Independent asymmetric stock calculation per vehicle & product (never assumes symmetric 1:1 exchange).
 * 4. Atomic all-or-nothing Room transaction updating both vehicles, cylinder registry, transfer record, and audit log.
 * 5. Idempotent duplicate prevention (both in-batch QR duplicates and duplicate transaction submission).
 * 6. Offline-first persistence (`PENDING` -> automatic cloud sync -> `SYNCED` / `FAILED`).
 */
class VehicleQrTransferCoordinator(
    private val db: ConcordDatabase,
    private val getStaffPermissions: suspend (Long) -> Set<StaffFeaturePermission>
) {
    private val transferDao = db.vehicleQrTransferDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val vehicleDao = db.vehicleDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()
    private val qrCylinderDao = db.qrCylinderDao()
    private val auditDao = db.securityAuditLogDao()

    private class DuplicateTransferException(message: String) : IllegalStateException(message)
    private class InsufficientTransferStockException(message: String) : IllegalStateException(message)

    fun observeAllTransfers(limit: Int = 300): Flow<List<VehicleQrTransferEntity>> =
        transferDao.observeAllTransfers(limit)

    fun observeTransfersForVehicle(vehicleId: Long, limit: Int = 200): Flow<List<VehicleQrTransferEntity>> =
        transferDao.observeTransfersForVehicle(vehicleId, limit)

    suspend fun getAllTransfersOnce(): List<VehicleQrTransferEntity> =
        transferDao.getAllTransfersOnce()

    suspend fun getPendingOrFailedTransfersOnce(): List<VehicleQrTransferEntity> =
        transferDao.getPendingOrFailedOnce()

    suspend fun markTransferSyncState(
        transferKey: String,
        status: VehicleTransferSyncStatus,
        error: String = "",
        remoteId: String? = null
    ) {
        transferDao.updateSyncState(
            transferKey = transferKey,
            syncStatus = status.name,
            syncError = error.take(240),
            remoteId = remoteId
        )
    }

    /**
     * Checks whether the given user is allowed to perform Vehicle Stock Transfer writes via QR.
     */
    suspend fun canActorScanVehicleTransfer(actor: UserAccountEntity?): Boolean {
        if (actor == null || !actor.isActive) return false
        return when (actor.role) {
            UserRole.ADMIN -> true
            UserRole.STAFF, UserRole.SUPERVISOR -> {
                val perms = getStaffPermissions(actor.id)
                StaffFeaturePermission.STAFF_QR_SCANNER in perms &&
                    StaffFeaturePermission.VEHICLE_TRANSFER in perms
            }
            UserRole.OWNER_VIEW, UserRole.GUEST -> false
        }
    }

    /**
     * Only Admin can use manual quantity entry, negative-stock overrides, or audited corrections.
     */
    fun canActorUseManualTransfer(actor: UserAccountEntity?): Boolean =
        actor != null && actor.isActive && actor.role == UserRole.ADMIN

    fun generateReferenceNumber(nowMs: Long = System.currentTimeMillis()): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "VTF-$dateStamp-$suffix"
    }

    fun generateTransferKey(actorId: Long, nowMs: Long = System.currentTimeMillis()): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "VTFK-$actorId-$nowMs-$suffix"
    }

    /**
     * Resolves an existing/old OR new C&A GAS QR code into a [VehicleQrScannedCylinder]
     * with live stock balances for both vehicles, automatic product/category/size/brand/stock-type
     * detection, and duplicate-in-batch prevention.
     */
    suspend fun resolveQrForTransfer(
        rawQrInput: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        activeLeg: VehicleTransferScanLeg,
        existingScans: List<VehicleQrScannedCylinder>
    ): Pair<VehicleQrScannedCylinder?, String?> {
        if (fromVehicleId <= 0L || toVehicleId <= 0L) {
            return null to "Select both From Vehicle and To Vehicle before scanning."
        }
        if (fromVehicleId == toVehicleId) {
            return null to "From Vehicle and To Vehicle must be different."
        }

        val parsed = SmartQrCodeParser.parse(rawQrInput)
            ?: return null to "Invalid or empty QR code."

        if (VehicleTransferBatchAggregator.isDuplicateQrInBatch(existingScans, parsed.normalizedQrId)) {
            return null to "Duplicate QR scan blocked: '${parsed.normalizedQrId}' is already in this transfer batch."
        }

        val activeProducts = productDao.getAllProductsOnce().filter { it.isActive }
        if (activeProducts.isEmpty()) {
            return null to "No active products configured in Product Master."
        }

        // 1. Existing/old registered C&A GAS cylinder QR lookup (preserves all existing stickers)
        val registeredCylinder = qrCylinderDao.getByQrCodeId(parsed.normalizedQrId)
            ?: qrCylinderDao.getByQrCodeId(parsed.rawQr.trim())

        var product = registeredCylinder?.let { cyl ->
            activeProducts.firstOrNull { it.id == cyl.productId }
        }

        // 2. Direct product ID hint from legacy `PROD:<id>` or new JSON/URI QR
        if (product == null && parsed.productIdHint != null) {
            product = activeProducts.firstOrNull { it.id == parsed.productIdHint }
        }

        // 3. Smart name + cylinder size matching across LPG (11/22/44 KG) and Industrial Gases
        if (product == null && parsed.productNameHint.isNotBlank()) {
            val hintClean = parsed.productNameHint
                .removePrefix("SKU:")
                .removePrefix("sku:")
                .removePrefix("CAG:")
                .removePrefix("cag:")
                .trim()
            val hintWithSize = if (parsed.cylinderSizeHint.isNotBlank() &&
                !hintClean.contains(parsed.cylinderSizeHint, ignoreCase = true)
            ) {
                "$hintClean ${parsed.cylinderSizeHint}"
            } else {
                hintClean
            }
            val normHint = normalizeForMatch(hintClean)
            val normHintWithSize = normalizeForMatch(hintWithSize)

            product = activeProducts.firstOrNull { it.name.equals(hintWithSize, ignoreCase = true) }
                ?: activeProducts.firstOrNull { it.name.equals(hintClean, ignoreCase = true) }
                ?: activeProducts.firstOrNull { normalizeForMatch(it.name) == normHintWithSize }
                ?: activeProducts.firstOrNull { normalizeForMatch(it.name) == normHint }
                ?: activeProducts.firstOrNull { p ->
                    val pNorm = normalizeForMatch(p.name)
                    val pSizeNorm = normalizeForMatch(p.cylinderSizeKg)
                    normHintWithSize.length >= 3 && (
                        pNorm.contains(normHintWithSize) ||
                            normHintWithSize.contains(pNorm) ||
                            (pSizeNorm.isNotEmpty() && normHintWithSize.contains(pSizeNorm) && normHint.isNotEmpty() && pNorm.contains(normHint))
                        )
                }
                ?: activeProducts.firstOrNull { p ->
                    val pNorm = normalizeForMatch(p.name)
                    normHint.length >= 3 && (pNorm.contains(normHint) || normHint.contains(pNorm))
                }
        }

        if (product == null) {
            return null to "Invalid or unrecognized QR code: '${parsed.normalizedQrId}'. Scan a valid C&A GAS QR code."
        }

        val categoryName = categoryDao.getById(product.categoryId)?.name
            ?: product.category.displayName

        val resolvedSize = registeredCylinder?.cylinderSize?.ifBlank { "" }.orEmpty()
            .ifBlank { parsed.cylinderSizeHint }
            .ifBlank { product.cylinderSizeKg }
            .ifBlank { SmartQrCodeParser.detectSizeFromText(product.name).orEmpty() }

        val resolvedBrand = registeredCylinder?.companyName?.ifBlank { "" }.orEmpty()
            .ifBlank { parsed.companyBrandHint }
            .ifBlank { SmartQrCodeParser.detectBrandFromText(product.name).orEmpty() }
            .ifBlank { "C&A GAS" }

        val detectedStockTypeFromQr: TransferStockType? = when {
            registeredCylinder != null -> {
                if (registeredCylinder.fillStatus == CylinderFillStatus.EMPTY) {
                    TransferStockType.EMPTY
                } else {
                    TransferStockType.FULL
                }
            }
            parsed.stockTypeHint != null -> parsed.stockTypeHint
            else -> null
        }

        val effectiveLeg = when (activeLeg) {
            VehicleTransferScanLeg.LINKED_FULL_SEND,
            VehicleTransferScanLeg.LINKED_EMPTY_RETURN -> {
                when (detectedStockTypeFromQr) {
                    TransferStockType.FULL -> VehicleTransferScanLeg.LINKED_FULL_SEND
                    TransferStockType.EMPTY -> VehicleTransferScanLeg.LINKED_EMPTY_RETURN
                    null -> activeLeg
                }
            }
            // Independent legs explicitly chosen by user (e.g., Fawad Full Sent Only vs Fazal Full Recv Only)
            VehicleTransferScanLeg.FROM_FULL_SENT_ONLY,
            VehicleTransferScanLeg.FROM_EMPTY_RECEIVED_ONLY,
            VehicleTransferScanLeg.TO_FULL_RECEIVED_ONLY,
            VehicleTransferScanLeg.TO_EMPTY_SENT_ONLY -> activeLeg
        }

        val resolvedStockType = detectedStockTypeFromQr ?: effectiveLeg.stockType

        val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val txs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val (fromFull, fromEmpty) = StockCalculator.currentVehicleBalance(fromVehicleId, product.id, openings, txs)
        val (toFull, toEmpty) = StockCalculator.currentVehicleBalance(toVehicleId, product.id, openings, txs)

        return VehicleQrScannedCylinder(
            scanKey = "SCAN-${System.nanoTime()}-${UUID.randomUUID().toString().take(4)}",
            rawQrCode = parsed.rawQr,
            normalizedQrId = parsed.normalizedQrId,
            productId = product.id,
            productName = product.name,
            categoryName = categoryName,
            productCategory = product.category,
            cylinderSize = resolvedSize,
            companyBrand = resolvedBrand,
            stockType = resolvedStockType,
            scanLeg = effectiveLeg,
            isLegacyFormat = parsed.isLegacyFormat || registeredCylinder != null,
            fromVehicleFullStock = fromFull,
            fromVehicleEmptyStock = fromEmpty,
            toVehicleFullStock = toFull,
            toVehicleEmptyStock = toEmpty,
            matchedCylinderQrId = registeredCylinder?.qrCodeId
        ) to null
    }

    /**
     * Atomically validates and saves a Vehicle-to-Vehicle Cylinder Transfer.
     *
     * Supports completely independent Full and Empty quantities for both `fromVehicle` and `toVehicle`:
     * - `fromVehicle`: Full `-fromFullSent`, Empty `+fromEmptyReceived`
     * - `toVehicle`: Full `+toFullReceived`, Empty `-toEmptySent`
     *
     * Example (Fawad -> Fazal Oxygen 20 KG):
     * - `fromFullSent = 20`, `fromEmptyReceived = 18` -> Fawad: Full -20, Empty +18
     * - `toFullReceived = 18`, `toEmptySent = 18` -> Fazal: Full +18, Empty -18
     */
    suspend fun commitVehicleTransfer(
        businessDate: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        lines: List<VehicleTransferProductLine>,
        actor: UserAccountEntity?,
        entryMode: VehicleTransferEntryMode = VehicleTransferEntryMode.QR_SCAN,
        scannedQrCount: Int = lines.sumOf { it.scannedQrCodes.size },
        notes: String = "",
        allowAdminNegativeOverride: Boolean = false,
        overrideReason: String = "",
        correctedFromRef: String = "",
        transferKey: String = generateTransferKey(actor?.id ?: 0L),
        referenceNumber: String = generateReferenceNumber()
    ): OperationResult {
        // 1. Strict Backend RBAC Enforcement
        if (actor == null || !actor.isActive) {
            recordAudit(
                eventType = "UNAUTHORIZED_VEHICLE_TRANSFER",
                actor = actor,
                details = "Blocked vehicle transfer attempt by unauthenticated or inactive user.",
                isAlert = true
            )
            return OperationResult.ValidationError("Authentication required to save Vehicle Stock Transfer.")
        }

        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            recordAudit(
                eventType = "OWNER_WRITE_BLOCKED_VEHICLE_TRANSFER",
                actor = actor,
                details = "Owner/Read-Only user '${actor.displayName}' blocked from creating Vehicle Stock Transfer.",
                isAlert = true
            )
            return OperationResult.ValidationError(
                "Access Denied: Owner View is strictly view-only and cannot create or modify Vehicle Stock Transfers."
            )
        }

        val cleanOverrideReason = overrideReason.trim().take(240)
        val cleanCorrectedRef = correctedFromRef.trim().take(64)

        if (actor.role != UserRole.ADMIN) {
            val perms = getStaffPermissions(actor.id)
            if (StaffFeaturePermission.STAFF_QR_SCANNER !in perms ||
                StaffFeaturePermission.VEHICLE_TRANSFER !in perms
            ) {
                recordAudit(
                    eventType = "UNAUTHORIZED_VEHICLE_TRANSFER",
                    actor = actor,
                    details = "User '${actor.displayName}' (${actor.role.name}) lacks Admin authorization for QR Vehicle Stock Transfer.",
                    isAlert = true
                )
                return OperationResult.ValidationError(
                    "Access Denied: Vehicle Stock Transfer via QR is not authorized by Admin for your account."
                )
            }
            if (entryMode != VehicleTransferEntryMode.QR_SCAN) {
                recordAudit(
                    eventType = "STAFF_MANUAL_TRANSFER_BLOCKED",
                    actor = actor,
                    details = "Staff '${actor.displayName}' attempted manual Vehicle Stock Transfer. Staff is strictly QR-only.",
                    isAlert = true
                )
                return OperationResult.ValidationError(
                    "Access Denied: Staff can only perform Vehicle Stock Transfer using QR scanning. Manual entry is restricted to Admin."
                )
            }
            if (allowAdminNegativeOverride) {
                recordAudit(
                    eventType = "STAFF_NEGATIVE_OVERRIDE_BLOCKED",
                    actor = actor,
                    details = "Staff '${actor.displayName}' attempted Admin negative-stock override.",
                    isAlert = true
                )
                return OperationResult.ValidationError(
                    "Access Denied: Negative stock override is restricted to Admin only."
                )
            }
            if (cleanCorrectedRef.isNotBlank()) {
                recordAudit(
                    eventType = "STAFF_CORRECTION_BLOCKED",
                    actor = actor,
                    details = "Staff '${actor.displayName}' attempted transfer correction for $cleanCorrectedRef.",
                    isAlert = true
                )
                return OperationResult.ValidationError(
                    "Access Denied: Audited transfer corrections are restricted to Admin only."
                )
            }
            if (scannedQrCount <= 0) {
                return OperationResult.ValidationError(
                    "Access Denied: Staff must scan valid QR codes before saving a Vehicle Stock Transfer."
                )
            }
            for (line in lines) {
                val distinctQrs = line.scannedQrCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
                if (distinctQrs.isEmpty()) {
                    return OperationResult.ValidationError(
                        "Access Denied: '${line.productName}' has no scanned QR codes. Staff cannot enter manual quantities."
                    )
                }
                if (distinctQrs.size != line.scannedQrCodes.size) {
                    return OperationResult.ValidationError(
                        "Duplicate QR codes detected on '${line.productName}'. Remove duplicates before saving."
                    )
                }
                val minRequiredScans = maxOf(line.fromFullSent, line.toFullReceived) +
                    maxOf(line.fromEmptyReceived, line.toEmptySent)
                if (minRequiredScans > distinctQrs.size) {
                    recordAudit(
                        eventType = "STAFF_QTY_TAMPER_BLOCKED",
                        actor = actor,
                        details = "Staff '${actor.displayName}' submitted quantity ($minRequiredScans) exceeding scanned QR count (${distinctQrs.size}) for ${line.productName}.",
                        isAlert = true
                    )
                    return OperationResult.ValidationError(
                        "Access Denied: Quantities cannot exceed scanned QR codes for Staff transfers."
                    )
                }
            }
        } else {
            if (allowAdminNegativeOverride && cleanOverrideReason.length < 3) {
                return OperationResult.ValidationError(
                    "Admin negative-stock override requires an audit reason (at least 3 characters)."
                )
            }
        }

        // 2. Payload Validation
        if (fromVehicleId <= 0L || toVehicleId <= 0L) {
            return OperationResult.ValidationError("Select both From Vehicle and To Vehicle.")
        }
        if (fromVehicleId == toVehicleId) {
            return OperationResult.ValidationError("From Vehicle and To Vehicle must be different.")
        }
        val activeLines = lines.filter { it.hasAnyMovement }
        if (activeLines.isEmpty()) {
            return OperationResult.ValidationError("Scan or enter at least one cylinder movement before saving.")
        }
        if (activeLines.any {
                it.fromFullSent < 0 || it.fromEmptyReceived < 0 || it.toFullReceived < 0 || it.toEmptySent < 0
            }
        ) {
            return OperationResult.ValidationError("Transfer quantities cannot be negative.")
        }

        val fromVehicle = vehicleDao.getVehicleById(fromVehicleId)
            ?: return OperationResult.ValidationError("Source vehicle not found.")
        val toVehicle = vehicleDao.getVehicleById(toVehicleId)
            ?: return OperationResult.ValidationError("Destination vehicle not found.")
        if (!fromVehicle.isActive || !toVehicle.isActive) {
            return OperationResult.ValidationError("Both selected vehicles must be active.")
        }

        val allProductsById = productDao.getAllProductsOnce().associateBy { it.id }
        for (line in activeLines) {
            if (!allProductsById.containsKey(line.productId)) {
                return OperationResult.ValidationError("Product '${line.productName}' was not found in Product Master.")
            }
        }

        val cleanTransferKey = transferKey.trim().ifEmpty { generateTransferKey(actor.id) }
        val cleanRef = referenceNumber.trim().ifEmpty { generateReferenceNumber() }
        val cleanNotes = notes.trim().take(240)
        val cleanDate = businessDate.trim().ifEmpty {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }

        // 3. Atomic All-Or-Nothing Database Transaction
        return try {
            var overrideWasTriggered = false
            val nowMs = System.currentTimeMillis()
            val summaryText = VehicleTransferBatchAggregator.buildReadableSummary(
                fromVehicleName = fromVehicle.name,
                toVehicleName = toVehicle.name,
                lines = activeLines
            )
            val varianceSummary = VehicleTransferBatchAggregator.buildVarianceSummary(activeLines)
            val hasVariance = activeLines.any { it.hasVariance }

            db.withTransaction {
                if (transferDao.getByTransferKey(cleanTransferKey) != null) {
                    throw DuplicateTransferException(
                        "Duplicate transfer prevented: transfer key '$cleanTransferKey' is already saved."
                    )
                }
                if (transferDao.getByReferenceNumber(cleanRef) != null) {
                    throw DuplicateTransferException(
                        "Duplicate transfer prevented: reference '$cleanRef' already exists."
                    )
                }

                // Re-read authoritative stock balances inside the transaction (QR ledger)
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val existingTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)

                // Validate stock availability for EVERY line before inserting a single transaction
                for (line in activeLines) {
                    val (curFromFull, _) = StockCalculator.currentVehicleBalance(
                        fromVehicleId,
                        line.productId,
                        openings,
                        existingTxs
                    )
                    val (_, curToEmpty) = StockCalculator.currentVehicleBalance(
                        toVehicleId,
                        line.productId,
                        openings,
                        existingTxs
                    )

                    val fromFullShortage = line.fromFullSent > curFromFull
                    val toEmptyShortage = line.toEmptySent > curToEmpty

                    if ((fromFullShortage || toEmptyShortage) && !allowAdminNegativeOverride) {
                        val reason = when {
                            fromFullShortage ->
                                "Insufficient Full stock on ${fromVehicle.name} for ${line.productName} " +
                                    "(Available: $curFromFull, Trying to send: ${line.fromFullSent})."
                            else ->
                                "Insufficient Empty stock on ${toVehicle.name} for ${line.productName} " +
                                    "(Available: $curToEmpty, Trying to send: ${line.toEmptySent})."
                        }
                        throw InsufficientTransferStockException(reason)
                    }
                    if (fromFullShortage || toEmptyShortage) {
                        overrideWasTriggered = true
                    }
                }

                val auditNoteSuffix = buildString {
                    append("Ref: $cleanRef")
                    if (cleanCorrectedRef.isNotBlank()) append(" | Correction of: $cleanCorrectedRef")
                    if (overrideWasTriggered) append(" | Admin Override: $cleanOverrideReason")
                    if (cleanNotes.isNotBlank()) append(" | $cleanNotes")
                }

                // Record independent stock movements for both vehicles
                activeLines.forEachIndexed { idx, line ->
                    val lineTag = "${cleanTransferKey}-L${idx + 1}"
                    if (line.fromFullSent > 0) {
                        txDao.insert(
                            StockTransactionEntity(
                                businessDate = cleanDate,
                                timestamp = nowMs + idx,
                                type = TransactionType.VEHICLE_TRANSFER_FULL_OUT,
                                productId = line.productId,
                                vehicleId = fromVehicle.id,
                                vehicleName = fromVehicle.name,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = line.fromFullSent,
                                notes = "Transfer to ${toVehicle.name} (Full Sent) | $auditNoteSuffix",
                                remoteId = "$lineTag-FFO",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                    }
                    if (line.fromEmptyReceived > 0) {
                        txDao.insert(
                            StockTransactionEntity(
                                businessDate = cleanDate,
                                timestamp = nowMs + idx,
                                type = TransactionType.VEHICLE_TRANSFER_EMPTY_IN,
                                productId = line.productId,
                                vehicleId = fromVehicle.id,
                                vehicleName = fromVehicle.name,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = line.fromEmptyReceived,
                                notes = "Transfer from ${toVehicle.name} (Empty Received) | $auditNoteSuffix",
                                remoteId = "$lineTag-FEI",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                    }
                    if (line.toFullReceived > 0) {
                        txDao.insert(
                            StockTransactionEntity(
                                businessDate = cleanDate,
                                timestamp = nowMs + idx,
                                type = TransactionType.VEHICLE_TRANSFER_FULL_IN,
                                productId = line.productId,
                                vehicleId = toVehicle.id,
                                vehicleName = toVehicle.name,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = line.toFullReceived,
                                notes = "Transfer from ${fromVehicle.name} (Full Received) | $auditNoteSuffix",
                                remoteId = "$lineTag-TFI",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                    }
                    if (line.toEmptySent > 0) {
                        txDao.insert(
                            StockTransactionEntity(
                                businessDate = cleanDate,
                                timestamp = nowMs + idx,
                                type = TransactionType.VEHICLE_TRANSFER_EMPTY_OUT,
                                productId = line.productId,
                                vehicleId = toVehicle.id,
                                vehicleName = toVehicle.name,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = line.toEmptySent,
                                notes = "Transfer to ${fromVehicle.name} (Empty Sent) | $auditNoteSuffix",
                                remoteId = "$lineTag-TEO",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                    }

                    // Update physical QR registry location for any registered cylinder QR in this line
                    for (qrId in line.scannedQrCodes) {
                        val existingCyl = qrCylinderDao.getByQrCodeId(qrId) ?: continue
                        val targetVehicle = if (existingCyl.fillStatus == CylinderFillStatus.EMPTY) {
                            fromVehicle
                        } else {
                            toVehicle
                        }
                        qrCylinderDao.update(
                            existingCyl.copy(
                                locationType = CylinderLocationType.VEHICLE,
                                vehicleId = targetVehicle.id,
                                vehicleName = targetVehicle.name,
                                updatedAtMs = nowMs,
                                lastOperationSummary = "Vehicle Transfer $cleanRef (${fromVehicle.name} ↔ ${toVehicle.name})"
                            )
                        )
                    }
                }

                // Insert linked transfer record (queued offline as PENDING for cloud sync)
                transferDao.insert(
                    VehicleQrTransferEntity(
                        transferKey = cleanTransferKey,
                        referenceNumber = cleanRef,
                        businessDate = cleanDate,
                        timestampMs = nowMs,
                        fromVehicleId = fromVehicle.id,
                        fromVehicleName = fromVehicle.name,
                        toVehicleId = toVehicle.id,
                        toVehicleName = toVehicle.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        entryMode = entryMode.name,
                        totalProducts = activeLines.size,
                        totalFromFullSent = activeLines.sumOf { it.fromFullSent },
                        totalFromEmptyReceived = activeLines.sumOf { it.fromEmptyReceived },
                        totalToFullReceived = activeLines.sumOf { it.toFullReceived },
                        totalToEmptySent = activeLines.sumOf { it.toEmptySent },
                        scannedQrCount = scannedQrCount.coerceAtLeast(0),
                        summaryText = summaryText,
                        itemsJson = VehicleTransferBatchAggregator.encodeLinesJson(activeLines),
                        hasVariance = hasVariance,
                        varianceSummary = varianceSummary,
                        usedAdminOverride = overrideWasTriggered,
                        overrideReason = if (overrideWasTriggered) cleanOverrideReason else "",
                        correctedFromRef = cleanCorrectedRef,
                        notes = cleanNotes,
                        syncStatus = VehicleTransferSyncStatus.PENDING.name,
                        syncError = "",
                        remoteId = null
                    )
                )

                val auditEventType = when {
                    overrideWasTriggered -> "ADMIN_NEGATIVE_STOCK_OVERRIDE"
                    cleanCorrectedRef.isNotBlank() -> "ADMIN_TRANSFER_CORRECTION"
                    else -> "VEHICLE_QR_TRANSFER_SAVED"
                }
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = auditEventType,
                        role = actor.role.name,
                        actorName = actor.displayName,
                        details = buildString {
                            append("Ref $cleanRef (${entryMode.label}): $summaryText")
                            if (varianceSummary.isNotBlank()) append(" | Variance: $varianceSummary")
                            if (overrideWasTriggered) append(" | Override Reason: $cleanOverrideReason")
                            if (cleanCorrectedRef.isNotBlank()) append(" | Corrects: $cleanCorrectedRef")
                        },
                        isAlert = overrideWasTriggered || hasVariance || cleanCorrectedRef.isNotBlank(),
                        timestampMs = nowMs
                    )
                )
            }

            OperationResult.Success(
                buildString {
                    append("Transfer $cleanRef saved (${fromVehicle.name} ↔ ${toVehicle.name}).")
                    if (hasVariance) append(" Variance logged.")
                    if (overrideWasTriggered) append(" Admin override audited.")
                }
            )
        } catch (dup: DuplicateTransferException) {
            OperationResult.ValidationError(dup.message ?: "Duplicate transfer prevented.")
        } catch (stock: InsufficientTransferStockException) {
            OperationResult.InsufficientStock(
                title = "Insufficient Vehicle Stock",
                message = stock.message ?: "Insufficient stock for transfer."
            )
        } catch (ex: Exception) {
            OperationResult.ValidationError("Failed to save Vehicle Stock Transfer: ${ex.message ?: "Unexpected error"}")
        }
    }

    /**
     * Admin-only audited correction that preserves the original historical transfer untouched
     * and creates a new linked correction record referencing `originalReferenceNumber`.
     */
    suspend fun recordAdminTransferCorrection(
        businessDate: String,
        originalReferenceNumber: String,
        fromVehicleId: Long,
        toVehicleId: Long,
        adjustmentLines: List<VehicleTransferProductLine>,
        actor: UserAccountEntity?,
        correctionReason: String,
        allowAdminNegativeOverride: Boolean = false
    ): OperationResult {
        if (actor == null || !actor.isActive || actor.role != UserRole.ADMIN) {
            recordAudit(
                eventType = "UNAUTHORIZED_TRANSFER_CORRECTION",
                actor = actor,
                details = "Non-Admin attempted audited transfer correction for $originalReferenceNumber.",
                isAlert = true
            )
            return OperationResult.ValidationError("Access Denied: Only Admin can record audited transfer corrections.")
        }
        val cleanOrigRef = originalReferenceNumber.trim()
        val original = transferDao.getByReferenceNumber(cleanOrigRef)
            ?: return OperationResult.ValidationError("Original transfer '$cleanOrigRef' was not found.")
        val cleanReason = correctionReason.trim()
        if (cleanReason.length < 3) {
            return OperationResult.ValidationError("Enter a clear correction reason (at least 3 characters).")
        }

        return commitVehicleTransfer(
            businessDate = businessDate,
            fromVehicleId = fromVehicleId,
            toVehicleId = toVehicleId,
            lines = adjustmentLines,
            actor = actor,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0,
            notes = "Admin correction for ${original.referenceNumber}: $cleanReason",
            allowAdminNegativeOverride = allowAdminNegativeOverride,
            overrideReason = if (allowAdminNegativeOverride) cleanReason else "",
            correctedFromRef = original.referenceNumber
        )
    }

    private suspend fun recordAudit(
        eventType: String,
        actor: UserAccountEntity?,
        details: String,
        isAlert: Boolean
    ) {
        runCatching {
            auditDao.insert(
                SecurityAuditLogEntity(
                    eventType = eventType,
                    role = actor?.role?.name ?: "UNKNOWN",
                    actorName = actor?.displayName ?: "Unknown",
                    details = details,
                    isAlert = isAlert,
                    timestampMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun normalizeForMatch(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
}
