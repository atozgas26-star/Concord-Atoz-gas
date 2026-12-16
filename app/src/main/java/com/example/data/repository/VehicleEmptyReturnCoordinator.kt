package com.example.data.repository

import android.os.Build
import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.SmartQrCodeParser
import com.example.data.local.StockTransactionEntity
import com.example.data.local.TransferStockType
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEmptyReturnBatchEntity
import com.example.data.local.VehicleEmptyReturnItemDecision
import com.example.data.local.VehicleEmptyReturnItemEntity
import com.example.data.local.VehicleEmptyReturnScanDraft
import com.example.data.local.VehicleEmptyReturnStaffReportRow
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.data.local.VehicleEmptyReturnSyncStatus
import com.example.data.local.VehicleEmptyReturnVehicleReportRow
import com.example.data.local.VehicleReturnKind
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Backend coordinator for **Vehicle to Store – Empty Return** (v9.6.0).
 *
 * Strict Two-Phase Accounting:
 * 1. **Staff QR Submit (`PENDING`)**:
 *    - Accepts ONLY EMPTY cylinders (`fillStatus == EMPTY` and QR payload not `FULL`).
 *    - Prevents duplicate QR codes within the active scan batch AND across already-pending returns.
 *    - Decreases **Vehicle Empty Stock** automatically via `TransactionType.VEHICLE_EMPTY_RETURN_DISPATCH`.
 *    - Does NOT increase Store Empty Stock yet (awaits Admin Store Confirmation).
 * 2. **Admin Store Confirmation (`CONFIRMED` / `PARTIALLY_CONFIRMED` / `REJECTED`)**:
 *    - Admin scans and verifies returned cylinders inside Return Details.
 *    - **Accept All / Accept Selected**: increases **Store Empty Stock** automatically via
 *      `TransactionType.STORE_EMPTY_INWARD` (product-wise & brand-wise), updates QR cylinder location to `MAIN_STORE`,
 *      and records Admin receiving ID.
 *    - **Reject Incorrect**: restores Vehicle Empty Stock via `TransactionType.VEHICLE_ADJUST_EMPTY_IN`
 *      and returns QR cylinder to Vehicle (never touches Store Empty Stock, never deletes history).
 *    - **Reject Damaged**: records `TransactionType.VEHICLE_DAMAGED_ADD` and marks cylinder `DAMAGED`
 *      with mandatory reason (never inflates Store Empty Stock, never deletes history).
 *
 * Role-Based Access Control:
 * - **Staff**: QR scanning & submitting vehicle empty returns ONLY; cannot manually edit stock quantities
 *   or confirm/reject store receipts.
 * - **Admin**: Full store receiving, QR verification, accept/reject, and Admin-only manual return entry.
 * - **Owner / Supervisor**: Strictly view-only across submissions and confirmations.
 */
class VehicleEmptyReturnCoordinator(
    private val db: ConcordDatabase
) {
    private val dao = db.vehicleEmptyReturnDao()
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val vehicleDao = db.vehicleDao()
    private val openingDao = db.openingStockDao()
    private val txDao = db.transactionDao()
    private val qrCylinderDao = db.qrCylinderDao()
    private val qrScanLogDao = db.qrScanLogDao()
    private val auditDao = db.securityAuditLogDao()

    private class DuplicateReturnException(message: String) : IllegalStateException(message)
    private class InsufficientVehicleEmptyException(message: String) : IllegalStateException(message)

    fun observeAllBatches(limit: Int = 300): Flow<List<VehicleEmptyReturnBatchEntity>> =
        dao.observeAllBatches(limit)

    fun observeAllItems(limit: Int = 2000): Flow<List<VehicleEmptyReturnItemEntity>> =
        dao.observeAllItems(limit)

    fun observeItemsForBatch(returnKey: String): Flow<List<VehicleEmptyReturnItemEntity>> =
        dao.observeItemsForBatch(returnKey)

    suspend fun getAllBatchesOnce(): List<VehicleEmptyReturnBatchEntity> = dao.getAllBatchesOnce()

    suspend fun getBatchByKeyOnce(returnKey: String): VehicleEmptyReturnBatchEntity? = dao.getBatchByKey(returnKey)

    suspend fun getItemsForBatchOnce(returnKey: String): List<VehicleEmptyReturnItemEntity> =
        dao.getItemsForBatchOnce(returnKey)

    suspend fun getPendingOrFailedBatchesOnce(): List<VehicleEmptyReturnBatchEntity> =
        dao.getPendingOrFailedBatchesOnce()

    suspend fun markBatchSyncState(
        returnKey: String,
        status: VehicleEmptyReturnSyncStatus,
        error: String = "",
        remoteId: String? = null
    ) {
        dao.updateSyncState(
            returnKey = returnKey,
            syncStatus = status.name,
            syncError = error.take(240),
            remoteId = remoteId
        )
    }

    fun generateReturnKey(staffId: Long, nowMs: Long = System.currentTimeMillis()): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "VERK-$staffId-$nowMs-$suffix"
    }

    fun generateReferenceNumber(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "VER-$stamp-$suffix"
    }

    fun currentDeviceInfo(): String {
        val mfg = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val sdk = Build.VERSION.SDK_INT
        val combined = listOf(mfg, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android" }
        return "$combined (API $sdk)"
    }

    suspend fun resolveEmptyCylinderQrForReturn(
        rawQrInput: String,
        vehicleId: Long,
        existingScans: List<VehicleEmptyReturnScanDraft>,
        actor: UserAccountEntity
    ): Pair<VehicleEmptyReturnScanDraft?, String?> = resolveCylinderQrForReturn(
        rawQrInput = rawQrInput,
        vehicleId = vehicleId,
        existingScans = existingScans,
        actor = actor,
        returnKind = VehicleReturnKind.EMPTY
    )

    suspend fun resolveFullCylinderQrForReturn(
        rawQrInput: String,
        vehicleId: Long,
        existingScans: List<VehicleEmptyReturnScanDraft>,
        actor: UserAccountEntity
    ): Pair<VehicleEmptyReturnScanDraft?, String?> = resolveCylinderQrForReturn(
        rawQrInput = rawQrInput,
        vehicleId = vehicleId,
        existingScans = existingScans,
        actor = actor,
        returnKind = VehicleReturnKind.FULL
    )

    /**
     * Resolves a scanned cylinder QR/barcode for **Vehicle to Store – Empty OR Full Return** (v9.7.0).
     *
     * Enforces:
     * 1. Rejects View-Only (Owner / Supervisor) and Guest accounts.
     * 2. Rejects duplicate QR codes already in the active batch OR already in a `PENDING` return in DB.
     * 3. **STRICT FILL-STATUS GUARD**:
     *    - [VehicleReturnKind.EMPTY]: rejects any `FULL` cylinder.
     *    - [VehicleReturnKind.FULL]: rejects any `EMPTY` cylinder.
     * 4. Resolves product, category, brand (`Arab Gas`, `Emirates Gas`, `C&A GAS`, etc.), size,
     *    and live Vehicle available balance.
     */
    suspend fun resolveCylinderQrForReturn(
        rawQrInput: String,
        vehicleId: Long,
        existingScans: List<VehicleEmptyReturnScanDraft>,
        actor: UserAccountEntity,
        returnKind: VehicleReturnKind = VehicleReturnKind.EMPTY
    ): Pair<VehicleEmptyReturnScanDraft?, String?> {
        if (!actor.isActive || actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return null to "View-Only accounts cannot scan cylinders for Vehicle Return to Store."
        }
        val parsed = SmartQrCodeParser.parse(rawQrInput)
            ?: return null to "Invalid or empty QR code."

        val normalizedQr = parsed.normalizedQrId

        // 1. Prevent duplicate scan within the same batch
        if (existingScans.any { it.qrCodeId.equals(normalizedQr, ignoreCase = true) }) {
            return null to "Duplicate QR blocked: '$normalizedQr' is already scanned in this return batch."
        }

        // 2. Prevent duplicate scan if QR is already pending store confirmation in DB
        if (dao.countActivePendingQr(normalizedQr) > 0) {
            return null to "Duplicate QR blocked: '$normalizedQr' is already submitted in a Pending Store Return."
        }

        val activeProducts = productDao.getAllProductsOnce().filter { it.isActive }
        if (activeProducts.isEmpty()) {
            return null to "No active products configured in Product Master."
        }

        val registeredCyl = qrCylinderDao.getByQrCodeId(normalizedQr)
            ?: qrCylinderDao.getByQrCodeId(parsed.rawQr.trim())

        // 3. STRICT FILL-STATUS GUARD
        if (returnKind == VehicleReturnKind.EMPTY) {
            val isFullFromRegistry = registeredCyl != null && registeredCyl.fillStatus == CylinderFillStatus.FULL
            val isFullFromPayload = parsed.stockTypeHint == TransferStockType.FULL
            if (isFullFromRegistry || isFullFromPayload) {
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "VEHICLE_EMPTY_RETURN_FULL_BLOCKED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = currentDeviceInfo(),
                        details = "Blocked FULL cylinder '$normalizedQr' from being accepted in Vehicle → Store Empty Return (Vehicle ID:$vehicleId).",
                        isAlert = true
                    )
                )
                return null to "FULL cylinder rejected: '$normalizedQr' is FULL. Only EMPTY cylinders can be returned here."
            }
        } else {
            val isEmptyFromRegistry = registeredCyl != null && registeredCyl.fillStatus == CylinderFillStatus.EMPTY
            val isEmptyFromPayload = parsed.stockTypeHint == TransferStockType.EMPTY
            if (isEmptyFromRegistry || isEmptyFromPayload) {
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "VEHICLE_FULL_RETURN_EMPTY_BLOCKED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = currentDeviceInfo(),
                        details = "Blocked EMPTY cylinder '$normalizedQr' from being accepted in Vehicle → Store Full Return (Vehicle ID:$vehicleId).",
                        isAlert = true
                    )
                )
                return null to "EMPTY cylinder rejected: '$normalizedQr' is EMPTY. Only FULL cylinders can be returned here."
            }
        }

        // Also block inactive cylinders
        if (registeredCyl != null && !registeredCyl.isActive) {
            return null to "Cylinder '$normalizedQr' is retired or inactive and cannot be returned."
        }

        // 3b. STRICT LOCATION & VEHICLE OWNERSHIP GUARD (v9.8.0)
        if (registeredCyl != null) {
            if (registeredCyl.locationType == CylinderLocationType.VEHICLE &&
                registeredCyl.vehicleId != null &&
                registeredCyl.vehicleId != vehicleId
            ) {
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "VEHICLE_RETURN_WRONG_VEHICLE_BLOCKED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = currentDeviceInfo(),
                        details = "Blocked QR '$normalizedQr' assigned to vehicle '${registeredCyl.vehicleName}' (ID:${registeredCyl.vehicleId}) from being returned via Vehicle ID:$vehicleId.",
                        isAlert = true
                    )
                )
                return null to "Invalid location: Cylinder '$normalizedQr' belongs to vehicle '${registeredCyl.vehicleName.ifBlank { "ID:${registeredCyl.vehicleId}" }}', not the selected vehicle."
            }
            if (registeredCyl.locationType == CylinderLocationType.MAIN_STORE ||
                registeredCyl.locationType == CylinderLocationType.REFILL_PLANT
            ) {
                val locLabel = if (registeredCyl.locationType == CylinderLocationType.MAIN_STORE) "Main Store" else "Supplier / Refill Plant"
                return null to "Invalid location: Cylinder '$normalizedQr' is already in $locLabel and not on the selected vehicle."
            }
        }

        // 4. Resolve product (registered QR -> productIdHint -> productNameHint)
        var product = registeredCyl?.let { cyl -> activeProducts.firstOrNull { it.id == cyl.productId } }
        if (product == null && parsed.productIdHint != null) {
            product = activeProducts.firstOrNull { it.id == parsed.productIdHint }
        }
        if (product == null && parsed.productNameHint.isNotBlank()) {
            val cleanHint = parsed.productNameHint
                .removePrefix("SKU:").removePrefix("sku:")
                .removePrefix("CAG:").removePrefix("cag:")
                .trim()
            val normHint = cleanHint.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            product = activeProducts.firstOrNull { p ->
                val pNorm = p.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                pNorm == normHint || pNorm.contains(normHint) || (normHint.length >= 4 && normHint.contains(pNorm))
            }
        }
        if (product == null) {
            return null to "Unrecognized QR '$normalizedQr'. No matching active C&A GAS product found."
        }

        val categories = categoryDao.getAllOnce().associateBy { it.id }
        val categoryName = categories[product.categoryId]?.name ?: product.category.displayName

        val resolvedBrand = registeredCyl?.companyName?.takeIf { it.isNotBlank() }
            ?: parsed.companyBrandHint.takeIf { it.isNotBlank() }
            ?: inferBrandFromProductName(product.name)

        val resolvedSize = registeredCyl?.cylinderSize?.takeIf { it.isNotBlank() }
            ?: parsed.cylinderSizeHint.ifBlank { product.name }

        val openings = openingDao.getAllOpeningsOnce()
        val txs = txDao.getAllTransactionsOnce()
        val (vehFull, vehEmpty) = StockCalculator.currentVehicleBalance(vehicleId, product.id, openings, txs)

        return VehicleEmptyReturnScanDraft(
            qrCodeId = normalizedQr,
            productId = product.id,
            productName = product.name,
            categoryName = categoryName,
            productCategory = product.category,
            brandName = resolvedBrand,
            cylinderSize = resolvedSize,
            vehicleEmptyAvailable = if (returnKind == VehicleReturnKind.FULL) vehFull else vehEmpty,
            returnKind = returnKind
        ) to null
    }

    /**
     * Phase 1: Submits a scanned multi-QR **Vehicle to Store – Empty Return** batch.
     *
     * - Staff MUST use QR scans only (cannot manually edit quantities) and MUST submit for their assigned vehicle
     *   (or Admin can submit on behalf of any vehicle).
     * - Owner & Supervisor are strictly view-only and blocked.
     * - Immediately decreases **Vehicle Empty Stock** via `VEHICLE_EMPTY_RETURN_DISPATCH` (Store Empty unchanged).
     * - Enters `PENDING` status for Admin Store Confirmation.
     * - Records Staff ID, Vehicle ID, Date/Time, QR Serials, Product/Brand summaries, and immutable Audit Log.
     */
    suspend fun submitVehicleEmptyReturn(
        actor: UserAccountEntity,
        vehicleId: Long,
        assignedVehicleIdForStaff: Long?,
        scannedItems: List<VehicleEmptyReturnScanDraft>,
        businessDate: String = todayDate(),
        notes: String = "",
        returnKey: String = generateReturnKey(actor.id),
        deviceInfo: String = currentDeviceInfo()
    ): OperationResult = submitVehicleReturn(
        actor = actor,
        vehicleId = vehicleId,
        assignedVehicleIdForStaff = assignedVehicleIdForStaff,
        scannedItems = scannedItems,
        returnKind = VehicleReturnKind.EMPTY,
        businessDate = businessDate,
        notes = notes,
        returnKey = returnKey,
        deviceInfo = deviceInfo
    )

    suspend fun submitVehicleFullReturn(
        actor: UserAccountEntity,
        vehicleId: Long,
        assignedVehicleIdForStaff: Long?,
        scannedItems: List<VehicleEmptyReturnScanDraft>,
        businessDate: String = todayDate(),
        notes: String = "",
        returnKey: String = generateReturnKey(actor.id),
        deviceInfo: String = currentDeviceInfo()
    ): OperationResult = submitVehicleReturn(
        actor = actor,
        vehicleId = vehicleId,
        assignedVehicleIdForStaff = assignedVehicleIdForStaff,
        scannedItems = scannedItems,
        returnKind = VehicleReturnKind.FULL,
        businessDate = businessDate,
        notes = notes,
        returnKey = returnKey,
        deviceInfo = deviceInfo
    )

    /**
     * Phase 1: Submits a scanned multi-QR **Vehicle to Store – Empty OR Full Return** batch.
     *
     * - Staff MUST use QR scans only and MUST submit for their assigned vehicle.
     * - Owner & Supervisor are strictly view-only and blocked.
     * - For EMPTY: immediately decreases Vehicle Empty Stock (`VEHICLE_EMPTY_RETURN_DISPATCH`); Store Empty unchanged until Admin confirms.
     * - For FULL: immediately decreases Vehicle Full Stock (`VEHICLE_FULL_RETURN_DISPATCH`); Store Full unchanged until Admin confirms.
     */
    suspend fun submitVehicleReturn(
        actor: UserAccountEntity,
        vehicleId: Long,
        assignedVehicleIdForStaff: Long?,
        scannedItems: List<VehicleEmptyReturnScanDraft>,
        returnKind: VehicleReturnKind = VehicleReturnKind.EMPTY,
        businessDate: String = todayDate(),
        notes: String = "",
        returnKey: String = generateReturnKey(actor.id),
        deviceInfo: String = currentDeviceInfo()
    ): OperationResult {
        val now = System.currentTimeMillis()
        val isFull = returnKind == VehicleReturnKind.FULL
        val kindWord = if (isFull) "Full" else "Empty"

        if (!actor.isActive) {
            return OperationResult.ValidationError("User account is inactive.")
        }
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            auditDao.insert(
                SecurityAuditLogEntity(
                    eventType = if (isFull) "VEHICLE_FULL_RETURN_UNAUTHORIZED" else "VEHICLE_EMPTY_RETURN_UNAUTHORIZED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = deviceInfo,
                    details = "Blocked ${actor.role.displayLabel} attempt to submit Vehicle → Store $kindWord Return.",
                    isAlert = true,
                    timestampMs = now
                )
            )
            return OperationResult.ValidationError("${actor.role.displayLabel} is strictly View-Only and cannot submit returns.")
        }
        if (actor.role == UserRole.STAFF && assignedVehicleIdForStaff != null && assignedVehicleIdForStaff != vehicleId) {
            return OperationResult.ValidationError("Staff can only submit $kindWord Returns from their own assigned vehicle.")
        }
        if (scannedItems.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one ${kindWord.uppercase(Locale.US)} cylinder QR code before submitting.")
        }

        val distinctQrs = scannedItems.map { it.qrCodeId.trim().uppercase(Locale.US) }.toSet()
        if (distinctQrs.size != scannedItems.size) {
            return OperationResult.ValidationError("Duplicate QR codes detected in batch. Remove duplicates before submitting.")
        }

        val vehicle = vehicleDao.getVehicleById(vehicleId)
            ?: return OperationResult.ValidationError("Selected vehicle not found.")

        val baseRef = generateReferenceNumber(now)
        val referenceNumber = if (isFull) baseRef.replaceFirst("VER-", "VFR-") else baseRef
        val cleanNotes = notes.trim().take(300)

        val byProduct = scannedItems.groupBy { it.productId }
        val productSummary = byProduct.values.joinToString(", ") { list ->
            "${list.first().productName} ×${list.size}"
        }
        val brandSummary = scannedItems.groupBy { it.brandName.ifBlank { "C&A GAS" } }
            .entries.joinToString(", ") { (brand, list) -> "$brand ×${list.size}" }

        return try {
            db.withTransaction {
                if (dao.getBatchByKey(returnKey) != null) {
                    throw DuplicateReturnException("Duplicate return submission prevented (key: $returnKey).")
                }

                for (draft in scannedItems) {
                    if (dao.countActivePendingQr(draft.qrCodeId) > 0) {
                        throw DuplicateReturnException("QR '${draft.qrCodeId}' is already pending Store confirmation.")
                    }
                    val reg = qrCylinderDao.getByQrCodeId(draft.qrCodeId)
                    if (!isFull && reg != null && reg.fillStatus == CylinderFillStatus.FULL) {
                        throw DuplicateReturnException("FULL cylinder '${draft.qrCodeId}' cannot be submitted as an Empty Return.")
                    }
                    if (isFull && reg != null && reg.fillStatus == CylinderFillStatus.EMPTY) {
                        throw DuplicateReturnException("EMPTY cylinder '${draft.qrCodeId}' cannot be submitted as a Full Return.")
                    }
                    if (reg != null &&
                        reg.locationType == CylinderLocationType.VEHICLE &&
                        reg.vehicleId != null &&
                        reg.vehicleId != vehicleId
                    ) {
                        throw DuplicateReturnException(
                            "Invalid location: Cylinder '${draft.qrCodeId}' belongs to vehicle '${reg.vehicleName}', not ${vehicle.name}."
                        )
                    }
                    if (reg != null &&
                        (reg.locationType == CylinderLocationType.MAIN_STORE ||
                            reg.locationType == CylinderLocationType.REFILL_PLANT)
                    ) {
                        val locLabel = if (reg.locationType == CylinderLocationType.MAIN_STORE) "Main Store" else "Supplier / Refill Plant"
                        throw DuplicateReturnException(
                            "Invalid location: Cylinder '${draft.qrCodeId}' is currently in $locLabel."
                        )
                    }
                }

                // Validate Vehicle Stock per product before deducting
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val existingTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                for ((productId, list) in byProduct) {
                    val (vehFull, vehEmpty) = StockCalculator.currentVehicleBalance(vehicle.id, productId, openings, existingTxs)
                    val available = if (isFull) vehFull else vehEmpty
                    if (list.size > available) {
                        throw InsufficientVehicleEmptyException(
                            "Insufficient ${vehicle.name} $kindWord stock for ${list.first().productName}: available $available, scanned ${list.size}."
                        )
                    }
                }

                // 1. Insert Batch Header (PENDING Store Confirmation)
                dao.insertBatch(
                    VehicleEmptyReturnBatchEntity(
                        returnKey = returnKey,
                        referenceNumber = referenceNumber,
                        businessDate = businessDate,
                        submittedAtMs = now,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        staffRole = actor.role.name,
                        entryMode = "QR_SCAN",
                        totalScannedQty = scannedItems.size,
                        acceptedQty = 0,
                        rejectedQty = 0,
                        pendingQty = scannedItems.size,
                        productSummary = productSummary,
                        brandSummary = brandSummary,
                        status = VehicleEmptyReturnStatus.PENDING.name,
                        notes = cleanNotes,
                        deviceInfo = deviceInfo,
                        syncStatus = VehicleEmptyReturnSyncStatus.PENDING.name,
                        returnKind = returnKind.name
                    )
                )

                // 2. Insert Individual QR Item rows
                dao.insertItems(
                    scannedItems.map { d ->
                        VehicleEmptyReturnItemEntity(
                            returnKey = returnKey,
                            qrCodeId = d.qrCodeId.trim().uppercase(Locale.US),
                            productId = d.productId,
                            productName = d.productName,
                            categoryName = d.categoryName,
                            brandName = d.brandName.ifBlank { "C&A GAS" },
                            cylinderSize = d.cylinderSize,
                            cylinderFillStatus = if (isFull) CylinderFillStatus.FULL.name else CylinderFillStatus.EMPTY.name,
                            decision = VehicleEmptyReturnItemDecision.PENDING.name,
                            verifiedByAdminQrScan = false
                        )
                    }
                )

                // 3. Automatically decrease Vehicle Stock per product+brand (Store untouched until Admin confirms!)
                val dispatchTxType = if (isFull) {
                    TransactionType.VEHICLE_FULL_RETURN_DISPATCH
                } else {
                    TransactionType.VEHICLE_EMPTY_RETURN_DISPATCH
                }
                val tagPrefix = if (isFull) "[V2S-FULL-SUBMIT]" else "[V2S-EMPTY-SUBMIT]"
                val groupedByProductBrand = scannedItems.groupBy { it.productId to it.brandName.ifBlank { "C&A GAS" } }
                for ((key, list) in groupedByProductBrand) {
                    val (productId, brandName) = key
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate,
                            timestamp = now,
                            type = dispatchTxType,
                            productId = productId,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            quantity = list.size,
                            notes = "$tagPrefix Ref=$referenceNumber | Brand=$brandName | Pending Store Confirm" +
                                if (cleanNotes.isNotBlank()) " | $cleanNotes" else "",
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )

                    for (draft in list) {
                        val reg = qrCylinderDao.getByQrCodeId(draft.qrCodeId)
                        if (reg != null) {
                            qrCylinderDao.update(
                                reg.copy(
                                    fillStatus = if (isFull) CylinderFillStatus.FULL else CylinderFillStatus.EMPTY,
                                    isPendingEmptyReturn = true,
                                    lastOperationSummary = "PENDING_${returnKind.name}_RETURN:$referenceNumber by ${actor.displayName}",
                                    updatedAtMs = now
                                )
                            )
                        }
                        qrScanLogDao.insert(
                            CylinderQrScanLogEntity(
                                scanSessionKey = "$returnKey-${draft.qrCodeId}",
                                qrCodeId = draft.qrCodeId,
                                operationCode = if (isFull) "VEHICLE_TO_STORE_FULL_RETURN_SUBMIT" else "VEHICLE_TO_STORE_EMPTY_RETURN_SUBMIT",
                                operationTitle = "Vehicle → Store $kindWord Return (Submitted)",
                                role = actor.role,
                                actorId = actor.id,
                                actorName = actor.displayName,
                                businessDate = businessDate,
                                timestampMs = now,
                                productId = productId,
                                productName = draft.productName,
                                beforeStatus = "VEHICLE_${returnKind.name} (${vehicle.name})",
                                afterStatus = "PENDING_STORE_CONFIRM",
                                stockMovementSummary = "${vehicle.name} $kindWord -1 (Pending Store Confirm) | Brand: $brandName",
                                linkedTransactionId = txId,
                                counterpartyName = vehicle.name,
                                notes = "Ref=$referenceNumber"
                            )
                        )
                    }
                }

                // 4. Immutable Security & Audit Log + Immediate Admin Notification
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = if (isFull) "VEHICLE_FULL_RETURN_SUBMITTED" else "VEHICLE_EMPTY_RETURN_SUBMITTED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (StaffID:${actor.id})",
                        deviceLabel = deviceInfo,
                        details = "Ref=$referenceNumber | Kind=${returnKind.name} | Vehicle=${vehicle.name} (ID:${vehicle.id}) | Qty=${scannedItems.size} $kindWord | Products=$productSummary | Brands=$brandSummary",
                        isAlert = false,
                        timestampMs = now
                    )
                )
                db.appNotificationDao().upsert(
                    com.example.data.local.AppNotificationEntity(
                        remoteId = "notif_ver_submit_$returnKey",
                        targetScope = com.example.data.model.NotificationTargetScope.ADMIN_OWNER.name,
                        targetStaffId = 0L,
                        category = com.example.data.model.NotificationCategory.STORE_APPROVAL.name,
                        title = "Store Receive Pending • ${vehicle.name}",
                        message = "${actor.displayName} arrived with ${scannedItems.size} $kindWord cylinder(s) ($productSummary) for Store Receive verification (Ref: $referenceNumber).",
                        isUrgent = true,
                        isRead = false,
                        createdAtMs = now
                    )
                )
            }

            OperationResult.Success(
                "Submitted ${scannedItems.size} $kindWord cylinder(s) from ${vehicle.name} to Store (Ref: $referenceNumber). Vehicle $kindWord Stock updated; awaiting Admin Store Receiving confirmation."
            )
        } catch (dup: DuplicateReturnException) {
            OperationResult.ValidationError(dup.message ?: "Duplicate return blocked.")
        } catch (ins: InsufficientVehicleEmptyException) {
            OperationResult.InsufficientStock(
                title = "Insufficient Vehicle $kindWord Stock",
                message = ins.message ?: "Vehicle does not have enough $kindWord cylinders."
            )
        } catch (e: Exception) {
            OperationResult.ValidationError("Could not submit $kindWord Return: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    /**
     * Admin-only manual Vehicle → Store Empty Return entry (never exposed to Staff, Owner, or Supervisor).
     */
    suspend fun submitAdminManualEmptyReturn(
        actor: UserAccountEntity,
        vehicleId: Long,
        productId: Long,
        brandName: String,
        quantity: Int,
        businessDate: String = todayDate(),
        notes: String = "",
        deviceInfo: String = currentDeviceInfo()
    ): OperationResult {
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can record manual Vehicle → Store Empty Return entries.")
        }
        if (quantity <= 0) {
            return OperationResult.ValidationError("Quantity must be greater than zero.")
        }
        val product = productDao.getProductById(productId)
            ?: return OperationResult.ValidationError("Selected product not found.")
        val categories = categoryDao.getAllOnce().associateBy { it.id }
        val categoryName = categories[product.categoryId]?.name ?: product.category.displayName
        val cleanBrand = brandName.trim().ifBlank { inferBrandFromProductName(product.name) }
        val now = System.currentTimeMillis()
        val returnKey = generateReturnKey(actor.id, now)
        val syntheticDrafts = (1..quantity).map { idx ->
            VehicleEmptyReturnScanDraft(
                qrCodeId = "ADM-MAN-${returnKey.takeLast(6)}-${idx.toString().padStart(3, '0')}",
                productId = product.id,
                productName = product.name,
                categoryName = categoryName,
                productCategory = product.category,
                brandName = cleanBrand,
                cylinderSize = product.name,
                vehicleEmptyAvailable = quantity
            )
        }
        val result = submitVehicleEmptyReturn(
            actor = actor,
            vehicleId = vehicleId,
            assignedVehicleIdForStaff = null,
            scannedItems = syntheticDrafts,
            businessDate = businessDate,
            notes = "[ADMIN MANUAL] ${notes.trim()}".trim(),
            returnKey = returnKey,
            deviceInfo = deviceInfo
        )
        if (result is OperationResult.Success) {
            // Mark entryMode as ADMIN_MANUAL
            dao.getBatchByKey(returnKey)?.let { b ->
                dao.upsertBatch(b.copy(entryMode = "ADMIN_MANUAL"))
            }
        }
        return result
    }

    /**
     * Phase 2A: Admin scans a returned cylinder QR inside Return Details to verify physical receipt.
     */
    suspend fun verifyReturnedCylinderByAdminQrScan(
        actor: UserAccountEntity,
        returnKey: String,
        rawQrInput: String
    ): Pair<Boolean, String> {
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return false to "Only Admin can verify returned cylinders at Store."
        }
        val parsed = SmartQrCodeParser.parse(rawQrInput)
            ?: return false to "Invalid QR code."
        val qrId = parsed.normalizedQrId
        val items = dao.getItemsForBatchOnce(returnKey)
        val match = items.firstOrNull { it.qrCodeId.equals(qrId, ignoreCase = true) }
            ?: return false to "QR '$qrId' does NOT belong to this return batch."
        if (match.parsedDecision.isFinal) {
            return false to "QR '$qrId' was already finalized as ${match.parsedDecision.label}."
        }
        if (match.verifiedByAdminQrScan) {
            return true to "QR '$qrId' (${match.productName} • ${match.brandName}) is already verified."
        }
        dao.markItemVerifiedByQr(returnKey, match.qrCodeId, true)
        return true to "Verified EMPTY cylinder '$qrId' (${match.productName} • ${match.brandName})."
    }

    /**
     * Phase 2B: Admin confirms Store Receive for accepted and/or rejected items in ONE atomic transaction.
     *
     * Supports:
     * - **Accept All**: pass all pending item IDs in [acceptedItemIds].
     * - **Accept Selected**: pass subset of pending item IDs in [acceptedItemIds].
     * - **Reject Incorrect**: restores Vehicle Empty Stock (`VEHICLE_ADJUST_EMPTY_IN`), Store Empty unchanged.
     * - **Reject Damaged**: records `VEHICLE_DAMAGED_ADD` + marks QR cylinder `DAMAGED`, Store Empty unchanged.
     *
     * Never deletes historical transactions. Prevents duplicate confirmation of already-decided items.
     */
    suspend fun confirmStoreReceive(
        actor: UserAccountEntity,
        returnKey: String,
        acceptedItemIds: Set<Long>,
        rejectedIncorrectItemIds: Set<Long> = emptySet(),
        rejectedDamagedItemIds: Set<Long> = emptySet(),
        rejectionReason: String = "",
        businessDate: String = todayDate(),
        deviceInfo: String = currentDeviceInfo()
    ): OperationResult {
        val now = System.currentTimeMillis()
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            auditDao.insert(
                SecurityAuditLogEntity(
                    eventType = "VEHICLE_EMPTY_RETURN_CONFIRM_UNAUTHORIZED",
                    role = actor.role.name,
                    actorName = "${actor.displayName} (ID:${actor.id})",
                    deviceLabel = deviceInfo,
                    details = "Blocked ${actor.role.displayLabel} attempt to confirm Store Receive for $returnKey.",
                    isAlert = true,
                    timestampMs = now
                )
            )
            return OperationResult.ValidationError("Only Admin can confirm Store Receive or reject returned cylinders.")
        }

        val overlap = (acceptedItemIds intersect rejectedIncorrectItemIds) +
            (acceptedItemIds intersect rejectedDamagedItemIds) +
            (rejectedIncorrectItemIds intersect rejectedDamagedItemIds)
        if (overlap.isNotEmpty()) {
            return OperationResult.ValidationError("A cylinder cannot be both accepted and rejected in the same confirmation.")
        }

        val allTargetIds = acceptedItemIds + rejectedIncorrectItemIds + rejectedDamagedItemIds
        if (allTargetIds.isEmpty()) {
            return OperationResult.ValidationError("Select at least one pending cylinder to Accept or Reject.")
        }

        val cleanReason = rejectionReason.trim().take(240)
        if ((rejectedIncorrectItemIds.isNotEmpty() || rejectedDamagedItemIds.isNotEmpty()) && cleanReason.isBlank()) {
            return OperationResult.ValidationError("Please enter a reason when rejecting incorrect or damaged cylinders.")
        }

        return try {
            var newlyAccepted = 0
            var newlyRejectedIncorrect = 0
            var newlyRejectedDamaged = 0
            var batchRef = ""
            var vehName = ""

            db.withTransaction {
                val batch = dao.getBatchByKey(returnKey)
                    ?: throw IllegalStateException("Empty Return batch not found.")
                batchRef = batch.referenceNumber
                vehName = batch.vehicleName

                val items = dao.getItemsForBatchOnce(returnKey)
                val pendingById = items
                    .filter { it.parsedDecision == VehicleEmptyReturnItemDecision.PENDING }
                    .associateBy { it.id }

                val toAccept = acceptedItemIds.mapNotNull { pendingById[it] }
                val toRejectIncorrect = rejectedIncorrectItemIds.mapNotNull { pendingById[it] }
                val toRejectDamaged = rejectedDamagedItemIds.mapNotNull { pendingById[it] }

                if (toAccept.isEmpty() && toRejectIncorrect.isEmpty() && toRejectDamaged.isEmpty()) {
                    throw DuplicateReturnException("All selected cylinders have already been confirmed or rejected.")
                }

                val isFullBatch = batch.parsedReturnKind == VehicleReturnKind.FULL
                val kindLabel = if (isFullBatch) "Full" else "Empty"
                val kindUpper = if (isFullBatch) "FULL" else "EMPTY"

                // 1. ACCEPTED CYLINDERS -> Automatically increase Store Full or Store Empty Stock (product-wise & brand-wise)
                if (toAccept.isNotEmpty()) {
                    val grouped = toAccept.groupBy { it.productId to it.brandName }
                    for ((key, list) in grouped) {
                        val (productId, brandName) = key
                        val txId = txDao.insert(
                            StockTransactionEntity(
                                businessDate = businessDate,
                                timestamp = now,
                                type = if (isFullBatch) TransactionType.STORE_FULL_INWARD else TransactionType.STORE_EMPTY_INWARD,
                                productId = productId,
                                vehicleId = batch.vehicleId,
                                vehicleName = batch.vehicleName,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = list.size,
                                notes = "[V2S-$kindUpper-STORE-CONFIRMED] Ref=${batch.referenceNumber} | FromVehicle=${batch.vehicleName} | Staff=${batch.staffName} (ID:${batch.staffId}) | AdminReceiver=${actor.displayName} (ID:${actor.id}) | Brand=$brandName",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                        for (item in list) {
                            dao.updateItemDecision(
                                itemId = item.id,
                                decision = VehicleEmptyReturnItemDecision.ACCEPTED.name,
                                rejectionReason = "",
                                decidedAtMs = now,
                                adminId = actor.id,
                                adminName = actor.displayName
                            )
                            val reg = qrCylinderDao.getByQrCodeId(item.qrCodeId)
                            if (reg != null) {
                                qrCylinderDao.update(
                                    reg.copy(
                                        fillStatus = if (isFullBatch) CylinderFillStatus.FULL else CylinderFillStatus.EMPTY,
                                        locationType = CylinderLocationType.MAIN_STORE,
                                        vehicleId = null,
                                        vehicleName = "",
                                        isPendingEmptyReturn = false,
                                        lastOperationSummary = "STORE_RECEIVED:${batch.referenceNumber} by ${actor.displayName}",
                                        updatedAtMs = now
                                    )
                                )
                            }
                            qrScanLogDao.insert(
                                CylinderQrScanLogEntity(
                                    scanSessionKey = "${batch.returnKey}-CONF-${item.qrCodeId}",
                                    qrCodeId = item.qrCodeId,
                                    operationCode = "VEHICLE_TO_STORE_${kindUpper}_CONFIRMED",
                                    operationTitle = "Store Receive Confirmed ($kindLabel Return)",
                                    role = actor.role,
                                    actorId = actor.id,
                                    actorName = actor.displayName,
                                    businessDate = businessDate,
                                    timestampMs = now,
                                    productId = productId,
                                    productName = item.productName,
                                    beforeStatus = "PENDING_STORE_CONFIRM (${batch.vehicleName})",
                                    afterStatus = "MAIN_STORE_$kindUpper",
                                    stockMovementSummary = "Store $kindLabel +1 (${item.productName} • $brandName) | AdminID:${actor.id}",
                                    linkedTransactionId = txId,
                                    counterpartyName = batch.vehicleName,
                                    notes = "Ref=${batch.referenceNumber} | StaffID=${batch.staffId}"
                                )
                            )
                        }
                    }
                    newlyAccepted = toAccept.size
                }

                // 2. REJECTED (INCORRECT) -> Restore Vehicle Full or Empty Stock; Store untouched
                if (toRejectIncorrect.isNotEmpty()) {
                    val grouped = toRejectIncorrect.groupBy { it.productId to it.brandName }
                    for ((key, list) in grouped) {
                        val (productId, brandName) = key
                        val txId = txDao.insert(
                            StockTransactionEntity(
                                businessDate = businessDate,
                                timestamp = now,
                                type = if (isFullBatch) TransactionType.VEHICLE_ADJUST_FULL_IN else TransactionType.VEHICLE_ADJUST_EMPTY_IN,
                                productId = productId,
                                vehicleId = batch.vehicleId,
                                vehicleName = batch.vehicleName,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = list.size,
                                notes = "[V2S-$kindUpper-REJECTED-INCORRECT] Ref=${batch.referenceNumber} | Restored to ${batch.vehicleName} | Brand=$brandName | Reason=$cleanReason",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                        for (item in list) {
                            dao.updateItemDecision(
                                itemId = item.id,
                                decision = VehicleEmptyReturnItemDecision.REJECTED_INCORRECT.name,
                                rejectionReason = cleanReason,
                                decidedAtMs = now,
                                adminId = actor.id,
                                adminName = actor.displayName
                            )
                            val reg = qrCylinderDao.getByQrCodeId(item.qrCodeId)
                            if (reg != null) {
                                qrCylinderDao.update(
                                    reg.copy(
                                        locationType = CylinderLocationType.VEHICLE,
                                        vehicleId = batch.vehicleId,
                                        vehicleName = batch.vehicleName,
                                        isPendingEmptyReturn = false,
                                        lastOperationSummary = "RETURN_REJECTED_INCORRECT:${batch.referenceNumber} ($cleanReason)",
                                        updatedAtMs = now
                                    )
                                )
                            }
                            qrScanLogDao.insert(
                                CylinderQrScanLogEntity(
                                    scanSessionKey = "${batch.returnKey}-REJ-${item.qrCodeId}",
                                    qrCodeId = item.qrCodeId,
                                    operationCode = "VEHICLE_TO_STORE_${kindUpper}_REJECTED",
                                    operationTitle = "$kindLabel Return Rejected (Incorrect)",
                                    role = actor.role,
                                    actorId = actor.id,
                                    actorName = actor.displayName,
                                    businessDate = businessDate,
                                    timestampMs = now,
                                    productId = productId,
                                    productName = item.productName,
                                    beforeStatus = "PENDING_STORE_CONFIRM",
                                    afterStatus = "RETURNED_TO_VEHICLE (${batch.vehicleName})",
                                    stockMovementSummary = "${batch.vehicleName} $kindLabel +1 restored | Store $kindLabel unchanged | Reason: $cleanReason",
                                    linkedTransactionId = txId,
                                    counterpartyName = batch.vehicleName,
                                    notes = "Ref=${batch.referenceNumber}"
                                )
                            )
                        }
                    }
                    newlyRejectedIncorrect = toRejectIncorrect.size
                }

                // 3. REJECTED (DAMAGED) -> Track as Damaged; Store untouched
                if (toRejectDamaged.isNotEmpty()) {
                    val grouped = toRejectDamaged.groupBy { it.productId to it.brandName }
                    for ((key, list) in grouped) {
                        val (productId, brandName) = key
                        val txId = txDao.insert(
                            StockTransactionEntity(
                                businessDate = businessDate,
                                timestamp = now,
                                type = TransactionType.VEHICLE_DAMAGED_ADD,
                                productId = productId,
                                vehicleId = batch.vehicleId,
                                vehicleName = batch.vehicleName,
                                staffId = actor.id,
                                staffName = actor.displayName,
                                quantity = list.size,
                                notes = "[V2S-$kindUpper-REJECTED-DAMAGED] Ref=${batch.referenceNumber} | Brand=$brandName | Reason=$cleanReason",
                                operatingMode = StockCalculator.LEDGER_MODE_QR
                            )
                        )
                        for (item in list) {
                            dao.updateItemDecision(
                                itemId = item.id,
                                decision = VehicleEmptyReturnItemDecision.REJECTED_DAMAGED.name,
                                rejectionReason = cleanReason,
                                decidedAtMs = now,
                                adminId = actor.id,
                                adminName = actor.displayName
                            )
                            val reg = qrCylinderDao.getByQrCodeId(item.qrCodeId)
                            if (reg != null) {
                                qrCylinderDao.update(
                                    reg.copy(
                                        fillStatus = CylinderFillStatus.DAMAGED,
                                        isPendingEmptyReturn = false,
                                        lastOperationSummary = "RETURN_REJECTED_DAMAGED:${batch.referenceNumber} ($cleanReason)",
                                        updatedAtMs = now
                                    )
                                )
                            }
                            qrScanLogDao.insert(
                                CylinderQrScanLogEntity(
                                    scanSessionKey = "${batch.returnKey}-DMG-${item.qrCodeId}",
                                    qrCodeId = item.qrCodeId,
                                    operationCode = "VEHICLE_TO_STORE_${kindUpper}_DAMAGED",
                                    operationTitle = "$kindLabel Return Rejected (Damaged)",
                                    role = actor.role,
                                    actorId = actor.id,
                                    actorName = actor.displayName,
                                    businessDate = businessDate,
                                    timestampMs = now,
                                    productId = productId,
                                    productName = item.productName,
                                    beforeStatus = "PENDING_STORE_CONFIRM",
                                    afterStatus = "DAMAGED",
                                    stockMovementSummary = "Marked DAMAGED (${item.productName} • $brandName) | Store Empty unchanged | Reason: $cleanReason",
                                    linkedTransactionId = txId,
                                    counterpartyName = batch.vehicleName,
                                    notes = "Ref=${batch.referenceNumber}"
                                )
                            )
                        }
                    }
                    newlyRejectedDamaged = toRejectDamaged.size
                }

                // 4. Recalculate batch header totals & status
                val refreshedItems = dao.getItemsForBatchOnce(returnKey)
                val totalAccepted = refreshedItems.count { it.parsedDecision == VehicleEmptyReturnItemDecision.ACCEPTED }
                val totalRejected = refreshedItems.count {
                    it.parsedDecision == VehicleEmptyReturnItemDecision.REJECTED_INCORRECT ||
                        it.parsedDecision == VehicleEmptyReturnItemDecision.REJECTED_DAMAGED
                }
                val totalPending = refreshedItems.count { it.parsedDecision == VehicleEmptyReturnItemDecision.PENDING }
                val nextStatus = when {
                    totalPending == 0 && totalAccepted > 0 -> VehicleEmptyReturnStatus.CONFIRMED
                    totalPending == 0 && totalAccepted == 0 -> VehicleEmptyReturnStatus.REJECTED
                    totalAccepted > 0 || totalRejected > 0 -> VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED
                    else -> VehicleEmptyReturnStatus.PENDING
                }

                dao.updateBatchConfirmation(
                    returnKey = returnKey,
                    acceptedQty = totalAccepted,
                    rejectedQty = totalRejected,
                    pendingQty = totalPending,
                    status = nextStatus.name,
                    adminReceiverId = actor.id,
                    adminReceiverName = actor.displayName,
                    confirmedAtMs = now
                )

                // 5. Immutable Admin Audit Record
                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "VEHICLE_EMPTY_RETURN_STORE_CONFIRMED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (AdminID:${actor.id})",
                        deviceLabel = deviceInfo,
                        details = "Ref=${batch.referenceNumber} | Vehicle=${batch.vehicleName} (ID:${batch.vehicleId}) | Staff=${batch.staffName} (ID:${batch.staffId}) | Accepted=+$newlyAccepted | RejectedIncorrect=$newlyRejectedIncorrect | RejectedDamaged=$newlyRejectedDamaged | Status=${nextStatus.name}" +
                            if (cleanReason.isNotBlank()) " | Reason=$cleanReason" else "",
                        isAlert = (newlyRejectedIncorrect + newlyRejectedDamaged) > 0,
                        timestampMs = now
                    )
                )
            }

            OperationResult.Success(
                buildString {
                    append("Store Receive confirmed for $vehName ($batchRef): ")
                    val parts = mutableListOf<String>()
                    if (newlyAccepted > 0) parts += "Store Empty +$newlyAccepted"
                    if (newlyRejectedIncorrect > 0) parts += "$newlyRejectedIncorrect rejected (returned to vehicle)"
                    if (newlyRejectedDamaged > 0) parts += "$newlyRejectedDamaged marked damaged"
                    append(parts.joinToString(", "))
                    append(".")
                }
            )
        } catch (dup: DuplicateReturnException) {
            OperationResult.ValidationError(dup.message ?: "Already confirmed.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Could not confirm Store Receive: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    companion object {
        fun inferBrandFromProductName(productName: String): String {
            val upper = productName.uppercase(Locale.US)
            return when {
                upper.contains("ARAB GAS") || upper.contains("ARAB") -> "Arab Gas"
                upper.contains("EMIRATES GAS") || upper.contains("EMIRATES") -> "Emirates Gas"
                upper.contains("ADNOC") -> "ADNOC"
                upper.contains("MCG") -> "MCG"
                else -> "C&A GAS"
            }
        }

        fun buildStaffReports(batches: List<VehicleEmptyReturnBatchEntity>): List<VehicleEmptyReturnStaffReportRow> {
            return batches.groupBy { it.staffId to it.staffName }
                .map { (key, list) ->
                    VehicleEmptyReturnStaffReportRow(
                        staffId = key.first,
                        staffName = key.second,
                        vehicleNames = list.map { it.vehicleName }.distinct().joinToString(", "),
                        totalBatches = list.size,
                        totalSubmittedQty = list.sumOf { it.totalScannedQty },
                        totalPendingQty = list.sumOf { it.pendingQty },
                        totalAcceptedQty = list.sumOf { it.acceptedQty },
                        totalRejectedQty = list.sumOf { it.rejectedQty }
                    )
                }
                .sortedByDescending { it.totalSubmittedQty }
        }

        fun buildVehicleReports(batches: List<VehicleEmptyReturnBatchEntity>): List<VehicleEmptyReturnVehicleReportRow> {
            return batches.groupBy { it.vehicleId to it.vehicleName }
                .map { (key, list) ->
                    VehicleEmptyReturnVehicleReportRow(
                        vehicleId = key.first,
                        vehicleName = key.second,
                        totalBatches = list.size,
                        totalSubmittedQty = list.sumOf { it.totalScannedQty },
                        totalPendingQty = list.sumOf { it.pendingQty },
                        totalAcceptedQty = list.sumOf { it.acceptedQty },
                        totalRejectedQty = list.sumOf { it.rejectedQty },
                        brandBreakdown = list.map { it.brandSummary }.filter { it.isNotBlank() }.distinct().take(3).joinToString(" • ")
                    )
                }
                .sortedByDescending { it.totalSubmittedQty }
        }
    }

    private fun todayDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
