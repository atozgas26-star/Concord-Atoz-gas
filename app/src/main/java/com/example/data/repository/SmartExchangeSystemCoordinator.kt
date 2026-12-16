package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.PermanentCylinderAuditEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SmartExchangeDirectSaleEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.DirectSalePaymentMethod
import com.example.data.model.DirectSalePaymentStatus
import com.example.data.model.OperationResult
import com.example.data.model.PendingEmptyReturnStatus
import com.example.data.model.QrStickerStatus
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
 * **C&A GAS – COMPLETE SMART EXCHANGE SYSTEM ENGINE (v10.2.0)**
 *
 * Unified, single-engine atomic QR coordinator implementing ALL four independent operations
 * plus Store physical receipt verification with strict controlled lifecycle transitions:
 *  1. FULL CYLINDER DELIVERY (Full Delivery + Empty Collection inside ONE transaction & ONE TX ID;
 *     supports cross-product e.g. Full Oxygen + Empty Nitrogen without ever mixing stock balances!)
 *  2. EMPTY CYLINDER COLLECTION (Independent operation → CUSTOMER_RETURNED_PENDING_STORE)
 *  3. DIRECT FULL CYLINDER SALE (Direct paid purchase → SOLD_TO_CUSTOMER + ownership transfer, NO empty return)
 *  4. OLD EMPTY COLLECTION – CUSTOMER (Independent operation → CUSTOMER_OLD_EMPTY_COLLECTED)
 *  5. STORE PHYSICAL RECEIVING (CUSTOMER_RETURNED_PENDING_STORE / CUSTOMER_OLD_EMPTY_COLLECTED → STORE_EMPTY_RECEIVED, +1 Store Empty Stock ONCE)
 */
class SmartExchangeSystemCoordinator(
    private val db: ConcordDatabase
) {
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()
    private val qrSerialDao = db.qrSerialDao()
    private val smartDao = db.qrSmartDao()
    private val pendingEmptyDao = db.pendingEmptyReturnDao()
    private val directSaleDao = db.smartExchangeDirectSaleDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val vehicleDao = db.vehicleDao()

    val directSalesFlow: Flow<List<SmartExchangeDirectSaleEntity>> = directSaleDao.observeAllSales()
    val pendingStoreReceivesFlow: Flow<List<PendingEmptyReturnEntity>> = pendingEmptyDao.observeActivePendingHolds()
    val oldEmptyCollectionsFlow: Flow<List<OldEmptyCollectionEntity>> = smartDao.observeAllOldEmptyCollections()

    companion object {
        fun hasWriteAccess(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> StaffFeaturePermission.SMART_EXCHANGE in staffPermissions ||
                StaffFeaturePermission.STAFF_QR_SCANNER in staffPermissions
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun generateTransactionId(prefix: String, businessDate: String): String {
            val day = businessDate.replace("-", "")
            val suffix = UUID.randomUUID().toString().take(8).uppercase(Locale.US)
            return "$prefix-$day-$suffix"
        }

        private fun todayDate(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    // =========================================================================
    // SHARED UNIFIED QR VALIDATION ENGINE (SECTION 9 & 10)
    // =========================================================================

    private data class CylinderLookup(
        val cylinder: CylinderQrEntity? = null,
        val error: BatchScanItemResult? = null
    )

    private suspend fun lookupActiveCylinder(
        qrId: String,
        actor: UserAccountEntity,
        operationLabel: String,
        businessDate: String,
        now: Long
    ): CylinderLookup {
        val sticker = qrSerialDao.getStickerByQrId(qrId)
        if (sticker != null && sticker.status == QrStickerStatus.RETIRED.name) {
            val msg = "Retired QR '$qrId' is no longer valid. Scan the active replacement sticker."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return CylinderLookup(error = BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now))
        }
        val cyl = cylinderDao.getByQrCodeId(qrId)
        if (cyl == null) {
            val msg = "Unknown QR '$qrId' is not registered in the C&A GAS cylinder registry."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return CylinderLookup(error = BatchScanItemResult(qrId, BatchScanStatus.INVALID, msg, scannedAtMs = now))
        }
        if (!cyl.isActive || cyl.replacedByQrCodeId.isNotBlank()) {
            val msg = "Retired QR '$qrId' was replaced by '${cyl.replacedByQrCodeId}'."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return CylinderLookup(error = itemResult(cyl, BatchScanStatus.INVALID, msg, now))
        }
        return CylinderLookup(cylinder = cyl)
    }

    /**
     * Validates an AVAILABLE_FULL cylinder QR for Operation 1 (Full Delivery) or Operation 3 (Direct Full Sale).
     * Rejects sold cylinders, already delivered cylinders, wrong products, duplicates, and wrong vehicle/location.
     */
    suspend fun validateAvailableFullQr(
        rawQrCodeId: String,
        actor: UserAccountEntity,
        selectedProductIds: Set<Long>,
        alreadyScannedQrIds: Set<String>,
        sourceVehicleId: Long? = null,
        operationLabel: String = "Full Cylinder Delivery",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()

        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, "${actor.role.displayLabel} has view-only access.", scannedAtMs = now)
        }
        if (selectedProductIds.isEmpty()) {
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, "Select category and product before scanning.", scannedAtMs = now)
        }
        if (qrId.isBlank()) {
            return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, "Empty QR code.", scannedAtMs = now)
        }
        if (alreadyScannedQrIds.any { it.equals(qrId, ignoreCase = true) }) {
            val msg = "Duplicate scan blocked: '$qrId' is already in this temporary scan list."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return BatchScanItemResult(qrId, BatchScanStatus.DUPLICATE, msg, scannedAtMs = now)
        }

        val lookup = lookupActiveCylinder(qrId, actor, operationLabel, businessDate, now)
        if (lookup.error != null) return lookup.error
        val cyl = lookup.cylinder!!

        val currentStatus = cyl.resolvedLifecycleStatus
        if (currentStatus == CylinderLifecycleStatus.SOLD_TO_CUSTOMER) {
            val msg = "Already sold: '$qrId' was sold to ${cyl.ownerCustomerName.ifBlank { cyl.customerName }} and cannot be used as available Full stock."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        if (cyl.productId !in selectedProductIds) {
            val msg = "Wrong product: '$qrId' is registered as ${cyl.productName} (${cyl.companyName}), which does not match your selected product."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
        }
        if (currentStatus != CylinderLifecycleStatus.AVAILABLE_FULL || cyl.fillStatus != CylinderFillStatus.FULL) {
            val msg = "Unavailable Full cylinder: '$qrId' is currently ${currentStatus.label} (${cyl.fillStatus.label})."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }

        val expectedLoc = if (sourceVehicleId != null) CylinderLocationType.VEHICLE else CylinderLocationType.MAIN_STORE
        if (cyl.locationType != expectedLoc) {
            val msg = "Wrong stock location: '$qrId' is at ${cyl.locationDisplayLabel}, expected ${expectedLoc.label}."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        if (sourceVehicleId != null && cyl.vehicleId != null && cyl.vehicleId != sourceVehicleId) {
            val msg = "Wrong vehicle: '$qrId' is assigned to ${cyl.vehicleName}, not your dispatch vehicle."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }

        return itemResult(
            cyl = cyl,
            status = BatchScanStatus.ACCEPTED,
            reason = "Verified Full • ${cyl.productName} (${cyl.companyName} ${cyl.cylinderSize})".trim(),
            now = now
        )
    }

    /**
     * Validates an Empty cylinder QR for:
     * - Operation 1 Step B (Empty Collection inside Full Delivery — allows DIFFERENT product from Full!),
     * - Operation 2 (Standalone Empty Cylinder Collection),
     * - Operation 4 (Old Empty Collection – Customer).
     *
     * Rejects: Full cylinders, sold cylinders (unless Old Empty Customer intake explicitly checks empty),
     * already collected (CUSTOMER_RETURNED_PENDING_STORE / CUSTOMER_OLD_EMPTY_COLLECTED),
     * already received at Store (STORE_EMPTY_RECEIVED / MAIN_STORE), duplicates, and wrong product.
     */
    suspend fun validateEmptyCollectionQr(
        rawQrCodeId: String,
        actor: UserAccountEntity,
        selectedProductIds: Set<Long>,
        alreadyScannedQrIds: Set<String>,
        isOldEmptyCollection: Boolean = false,
        operationLabel: String = if (isOldEmptyCollection) "Old Empty Collection – Customer" else "Empty Cylinder Collection",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        businessDate: String = todayDate()
    ): BatchScanItemResult {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()

        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, "${actor.role.displayLabel} has view-only access.", scannedAtMs = now)
        }
        if (selectedProductIds.isEmpty()) {
            return BatchScanItemResult(qrId, BatchScanStatus.INVALID, "Select category and product before scanning Empty cylinders.", scannedAtMs = now)
        }
        if (qrId.isBlank()) {
            return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, "Empty QR code.", scannedAtMs = now)
        }
        if (alreadyScannedQrIds.any { it.equals(qrId, ignoreCase = true) }) {
            val msg = "Duplicate scan blocked: '$qrId' is already in this scan list."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return BatchScanItemResult(qrId, BatchScanStatus.DUPLICATE, msg, scannedAtMs = now)
        }

        val lookup = lookupActiveCylinder(qrId, actor, operationLabel, businessDate, now)
        if (lookup.error != null) return lookup.error
        val cyl = lookup.cylinder!!

        val currentStatus = cyl.resolvedLifecycleStatus
        if (cyl.productId !in selectedProductIds) {
            val msg = "Wrong product: '$qrId' is registered as ${cyl.productName} (${cyl.companyName}), which does not match your selected Empty product."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.PRODUCT_MISMATCH, msg, now)
        }
        if (cyl.fillStatus != CylinderFillStatus.EMPTY) {
            val msg = "Invalid Empty scan: '$qrId' (${cyl.productName}) is ${cyl.fillStatus.label}. Only EMPTY cylinders can be collected."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        if (currentStatus == CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE ||
            currentStatus == CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED
        ) {
            val msg = "Already collected: '$qrId' is already ${currentStatus.label} awaiting Store physical receipt."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
        }
        if (currentStatus == CylinderLifecycleStatus.STORE_EMPTY_RECEIVED ||
            cyl.locationType == CylinderLocationType.MAIN_STORE
        ) {
            val msg = "Already received: '$qrId' is already in Main Store Empty Stock."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        if (!isOldEmptyCollection && currentStatus == CylinderLifecycleStatus.SOLD_TO_CUSTOMER) {
            val msg = "Customer-owned cylinder: '$qrId' was sold directly to ${cyl.ownerCustomerName.ifBlank { cyl.customerName }}. Use Old Empty Collection if taking it back."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }
        if (cyl.locationType == CylinderLocationType.REFILL_PLANT) {
            val msg = "Cylinder '$qrId' is at Refill Plant and cannot be collected from customer."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.INVALID, msg, now)
        }

        // Prevent duplicate pending hold / old empty collection
        val activeHold = pendingEmptyDao.getActiveHoldByQr(cyl.qrCodeId)
        if (activeHold != null) {
            val msg = "Already collected: '$qrId' already has an open Pending Store Receive record."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
        }
        val activeOld = smartDao.getActiveOldEmptyByQr(cyl.qrCodeId)
        if (activeOld != null) {
            val msg = "Already collected: '$qrId' already has an open Old Empty Collection record."
            logRejectedScan(actor, qrId, operationLabel, msg, businessDate, now)
            return itemResult(cyl, BatchScanStatus.DUPLICATE, msg, now)
        }

        return itemResult(
            cyl = cyl,
            status = BatchScanStatus.ACCEPTED,
            reason = if (isOldEmptyCollection) {
                "Verified Old Empty • ${cyl.productName} (${cyl.companyName} ${cyl.cylinderSize})".trim()
            } else {
                "Verified Empty Return • ${cyl.productName} (${cyl.companyName} ${cyl.cylinderSize})".trim()
            },
            now = now
        )
    }

    // =========================================================================
    // OPERATION 1: FULL CYLINDER DELIVERY (FULL + EMPTY IN ONE ATOMIC TRANSACTION)
    // =========================================================================

    /**
     * Atomically commits Full Cylinder Delivery + optional/cross-product Empty Cylinder Collection
     * under EXACTLY ONE [transactionId]:
     * - Full Delivered cylinders deduct from available Full Stock (Store or assigned Vehicle)
     *   and transition AVAILABLE_FULL -> DELIVERED_TO_CUSTOMER.
     * - Empty Collected cylinders (may be same OR DIFFERENT product, e.g. Full Oxygen + Empty Nitrogen!)
     *   transition -> CUSTOMER_RETURNED_PENDING_STORE and create PendingEmptyReturnEntity.
     * - Store Empty Stock is NOT increased yet until Store scans & confirms receipt.
     * - Never mixes product or brand balances; never alters registered QR product identity.
     */
    suspend fun commitFullCylinderDeliveryAtomic(
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        sourceVehicleId: Long?,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        transactionId: String = generateTransactionId("SMX-DEL", businessDate),
        simulateFailureBeforeCommit: Boolean = false
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot save Full Cylinder Deliveries.")
        }
        val cleanCustomer = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val cleanNotes = notes.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Customer name is required.")
        }

        val normFull = fullQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        val normEmpty = emptyQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normFull.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Full cylinder QR before confirming delivery.")
        }

        // Strict duplicate check across both lists
        val upperFull = normFull.map { it.uppercase(Locale.US) }
        val upperEmpty = normEmpty.map { it.uppercase(Locale.US) }
        if (upperFull.distinct().size != upperFull.size || upperEmpty.distinct().size != upperEmpty.size ||
            upperFull.intersect(upperEmpty.toSet()).isNotEmpty()
        ) {
            return OperationResult.ValidationError("Duplicate QR detected in delivery session. Remove duplicates before saving.")
        }

        // Staff vehicle ownership lock
        val sourceVehicle = sourceVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Selected vehicle not found.")
        }
        if (actor.role == UserRole.STAFF && sourceVehicle != null && sourceVehicle.staffUserId != actor.id) {
            return OperationResult.ValidationError("Staff can only dispatch Full cylinders from their assigned vehicle.")
        }

        val now = System.currentTimeMillis()
        val validatedFull = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normFull) {
            val res = validateAvailableFullQr(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = selectedFullProductIds,
                alreadyScannedQrIds = seen,
                sourceVehicleId = sourceVehicle?.id,
                operationLabel = "Full Cylinder Delivery",
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError("Full QR '$qr' rejected: ${res.reason}")
            }
            seen.add(res.qrCodeId)
            validatedFull.add(res.cylinder)
        }

        val validatedEmpty = mutableListOf<CylinderQrEntity>()
        val effectiveEmptySelected = selectedEmptyProductIds.ifEmpty {
            validatedEmpty.map { it.productId }.toSet()
        }
        for (qr in normEmpty) {
            val allowedIds = if (selectedEmptyProductIds.isNotEmpty()) selectedEmptyProductIds
            else cylinderDao.getByQrCodeId(qr)?.let { setOf(it.productId) } ?: emptySet()
            val res = validateEmptyCollectionQr(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = allowedIds,
                alreadyScannedQrIds = seen,
                isOldEmptyCollection = false,
                operationLabel = "Full Delivery – Empty Collection",
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError("Empty QR '$qr' rejected: ${res.reason}")
            }
            seen.add(res.qrCodeId)
            validatedEmpty.add(res.cylinder)
        }

        return try {
            var successMsg = ""
            db.withTransaction {
                // Idempotency guard: safe retry after network failure never duplicates stock movements!
                if (txDao.getTransactionByRemoteId("${transactionId}_FULL_0") != null ||
                    smartDao.getAuditByTransactionId(transactionId) != null
                ) {
                    throw AbortSmartExchangeSystem("Transaction '$transactionId' was already saved. Duplicate submission prevented.")
                }

                // Stock sufficiency check inside transaction (per exact productId — zero mixing!)
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val fullByProd = validatedFull.groupBy { it.productId }
                for ((prodId, cyls) in fullByProd) {
                    val availFull = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, prodId, openings, allTxs).first
                    } else {
                        StockCalculator.currentStoreBalance(prodId, openings, allTxs).first
                    }
                    if (availFull < cyls.size) {
                        val loc = sourceVehicle?.name ?: "Main Store"
                        throw AbortSmartExchangeSystem("Insufficient Full stock for ${cyls.first().productName} at $loc (Available: $availFull, Needed: ${cyls.size}).")
                    }
                }

                val useVehicle = sourceVehicle != null

                // Step A: Deduct Full Stock & transition AVAILABLE_FULL -> DELIVERED_TO_CUSTOMER
                validatedFull.forEachIndexed { idx, cyl ->
                    val prevStatus = cyl.resolvedLifecycleStatus.name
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
                            notes = "[Smart Exchange Delivery $transactionId | Full QR:${cyl.qrCodeId}] $cleanNotes".trim(),
                            customerName = cleanCustomer,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.CUSTOMER,
                        lifecycleStatus = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = false,
                        updatedAtMs = now,
                        lastOperationSummary = "Delivered Full to $cleanCustomer ($transactionId)"
                    )
                    cylinderDao.update(updated)
                    recordCylinderAuditAndScanLog(
                        before = cyl,
                        after = updated,
                        prevLifecycle = prevStatus,
                        newLifecycle = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name,
                        opCode = "SMART_EXCHANGE_FULL_DELIVERY",
                        opTitle = "Full Cylinder Delivery",
                        actor = actor,
                        businessDate = businessDate,
                        now = now,
                        txId = txId,
                        transactionRef = transactionId,
                        customerName = cleanCustomer,
                        sessionKey = "${transactionId}_F_$idx",
                        notes = cleanNotes
                    )
                }

                // Step B: Mark Empty Collected -> CUSTOMER_RETURNED_PENDING_STORE (NO Store Empty Stock increase yet!)
                validatedEmpty.forEachIndexed { idx, cyl ->
                    val prevStatus = cyl.resolvedLifecycleStatus.name
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = CylinderLocationType.PENDING_EMPTY_RETURN,
                        lifecycleStatus = CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name,
                        vehicleId = sourceVehicle?.id,
                        vehicleName = sourceVehicle?.name.orEmpty(),
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = true,
                        updatedAtMs = now,
                        lastOperationSummary = "Returned Empty by $cleanCustomer – Pending Store Receive ($transactionId)"
                    )
                    cylinderDao.update(updated)
                    pendingEmptyDao.insert(
                        PendingEmptyReturnEntity(
                            holdKey = "${transactionId}_PEND_EMP_$idx",
                            qrCodeId = updated.qrCodeId,
                            productId = updated.productId,
                            productName = updated.productName,
                            gasCategory = updated.gasCategory.displayName,
                            brandCompany = updated.companyName,
                            cylinderSize = updated.cylinderSize,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name ?: "Main Store Intake",
                            customerName = cleanCustomer,
                            businessDate = businessDate,
                            status = PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name,
                            returnedAtMs = now,
                            notes = "SMART_EXCHANGE_DELIVERY | TX:$transactionId | CUSTOMER_RETURNED_PENDING_STORE${if (cleanNotes.isNotBlank()) " | $cleanNotes" else ""}"
                        )
                    )
                    recordCylinderAuditAndScanLog(
                        before = cyl,
                        after = updated,
                        prevLifecycle = prevStatus,
                        newLifecycle = CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name,
                        opCode = "SMART_EXCHANGE_DELIVERY_EMPTY_COLLECTED",
                        opTitle = "Full Delivery – Empty Collected (Pending Store)",
                        actor = actor,
                        businessDate = businessDate,
                        now = now,
                        txId = null,
                        transactionRef = transactionId,
                        customerName = cleanCustomer,
                        sessionKey = "${transactionId}_E_$idx",
                        notes = cleanNotes
                    )
                }

                // Simulated crash/network failure hook for Test 11 atomic rollback verification
                if (simulateFailureBeforeCommit) {
                    throw AbortSmartExchangeSystem("Simulated network/commit interruption before database commit.")
                }

                // Single combined audit event linking BOTH Full Delivered & Empty Collected under ONE transactionId
                val fullSummary = validatedFull.joinToString(",") { "${it.qrCodeId}(${it.productName}/${it.companyName})" }
                val emptySummary = validatedEmpty.joinToString(",") { "${it.qrCodeId}(${it.productName}/${it.companyName})" }
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMX_DEL_AUDIT_$transactionId",
                        transactionId = transactionId,
                        activeQrCodeId = validatedFull.first().qrCodeId,
                        relatedQrCodeId = validatedEmpty.firstOrNull()?.qrCodeId.orEmpty(),
                        eventType = "SMART_EXCHANGE_FULL_DELIVERY",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = "AVAILABLE_FULL",
                        newStatus = "DELIVERED:${validatedFull.size},PENDING_STORE_EMPTY:${validatedEmpty.size}",
                        newLocation = cleanCustomer,
                        details = buildString {
                            append("Full Delivery $transactionId | UserID:${actor.id} (${actor.displayName}, ${actor.role.name})")
                            append(" | Customer: $cleanCustomer (${cleanPhone.ifBlank { "No phone" }})")
                            append(" | Full(${validatedFull.size}): [$fullSummary]")
                            append(" | EmptyPendingStore(${validatedEmpty.size}): [${emptySummary.ifBlank { "NONE" }}]")
                            if (cleanNotes.isNotBlank()) append(" | Note: $cleanNotes")
                        },
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                successMsg = "Delivery confirmed ($transactionId): ${validatedFull.size} Full delivered" +
                    if (validatedEmpty.isNotEmpty()) ", ${validatedEmpty.size} Empty collected (Pending Store Receive)."
                    else "."
            }
            OperationResult.Success(successMsg)
        } catch (abort: AbortSmartExchangeSystem) {
            OperationResult.ValidationError(abort.message ?: "Full Cylinder Delivery aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Delivery save failed with zero partial updates: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OPERATION 2: EMPTY CYLINDER COLLECTION (SEPARATE OPERATION)
    // =========================================================================

    suspend fun commitStandaloneEmptyCollectionAtomic(
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        emptyQrCodeIds: List<String>,
        sourceVehicleId: Long?,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        transactionId: String = generateTransactionId("SMX-EMP", businessDate)
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot collect Empty cylinders.")
        }
        val cleanCustomer = customerName.trim().ifBlank { "Walk-In Customer" }
        val cleanNotes = notes.trim()
        val normEmpty = emptyQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normEmpty.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty cylinder QR to confirm collection.")
        }
        if (normEmpty.map { it.uppercase(Locale.US) }.distinct().size != normEmpty.size) {
            return OperationResult.ValidationError("Duplicate QR detected in Empty Collection list.")
        }

        val sourceVehicle = sourceVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
        }
        val now = System.currentTimeMillis()
        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normEmpty) {
            val res = validateEmptyCollectionQr(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedQrIds = seen,
                isOldEmptyCollection = false,
                operationLabel = "Empty Cylinder Collection",
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError("Empty QR '$qr' rejected: ${res.reason}")
            }
            seen.add(res.qrCodeId)
            validated.add(res.cylinder)
        }

        return try {
            var successMsg = ""
            db.withTransaction {
                if (smartDao.getAuditByTransactionId(transactionId) != null) {
                    throw AbortSmartExchangeSystem("Empty Collection '$transactionId' was already saved.")
                }

                validated.forEachIndexed { idx, cyl ->
                    val prevStatus = cyl.resolvedLifecycleStatus.name
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = CylinderLocationType.PENDING_EMPTY_RETURN,
                        lifecycleStatus = CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name,
                        vehicleId = sourceVehicle?.id,
                        vehicleName = sourceVehicle?.name.orEmpty(),
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = true,
                        updatedAtMs = now,
                        lastOperationSummary = "Empty Collected from $cleanCustomer – Pending Store Receive ($transactionId)"
                    )
                    cylinderDao.update(updated)
                    pendingEmptyDao.insert(
                        PendingEmptyReturnEntity(
                            holdKey = "${transactionId}_COL_$idx",
                            qrCodeId = updated.qrCodeId,
                            productId = updated.productId,
                            productName = updated.productName,
                            gasCategory = updated.gasCategory.displayName,
                            brandCompany = updated.companyName,
                            cylinderSize = updated.cylinderSize,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name ?: "Main Store Intake",
                            customerName = cleanCustomer,
                            businessDate = businessDate,
                            status = PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name,
                            returnedAtMs = now,
                            notes = "EMPTY_COLLECTION | TX:$transactionId | CUSTOMER_RETURNED_PENDING_STORE${if (cleanNotes.isNotBlank()) " | $cleanNotes" else ""}"
                        )
                    )
                    recordCylinderAuditAndScanLog(
                        before = cyl,
                        after = updated,
                        prevLifecycle = prevStatus,
                        newLifecycle = CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name,
                        opCode = "SMART_EXCHANGE_EMPTY_COLLECTION",
                        opTitle = "Empty Cylinder Collection (Pending Store)",
                        actor = actor,
                        businessDate = businessDate,
                        now = now,
                        txId = null,
                        transactionRef = transactionId,
                        customerName = cleanCustomer,
                        sessionKey = "${transactionId}_EC_$idx",
                        notes = cleanNotes
                    )
                }

                val qrsCsv = validated.joinToString(",") { "${it.qrCodeId}(${it.productName}/${it.companyName})" }
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMX_EMP_AUDIT_$transactionId",
                        transactionId = transactionId,
                        activeQrCodeId = validated.first().qrCodeId,
                        eventType = "SMART_EXCHANGE_EMPTY_COLLECTION",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = "EMPTY_AT_CUSTOMER",
                        newStatus = CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name,
                        newLocation = cleanCustomer,
                        details = "Empty Collection $transactionId | UserID:${actor.id} (${actor.displayName}, ${actor.role.name}) | Customer: $cleanCustomer (${customerPhone.trim().ifBlank { "No phone" }}) | QRs(${validated.size}): [$qrsCsv]",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
                successMsg = "Empty Collection saved ($transactionId): ${validated.size} Empty cylinder(s) marked Pending Store Receive."
            }
            OperationResult.Success(successMsg)
        } catch (abort: AbortSmartExchangeSystem) {
            OperationResult.ValidationError(abort.message ?: "Empty Collection aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Empty Collection failed: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OPERATION 3: DIRECT FULL CYLINDER SALE – PAID PURCHASE (NO EMPTY RETURN!)
    // =========================================================================

    suspend fun commitDirectFullSaleAtomic(
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        unitSalePrice: Double,
        paymentMethod: DirectSalePaymentMethod,
        paymentStatus: DirectSalePaymentStatus,
        sourceVehicleId: Long?,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        transactionId: String = generateTransactionId("SMX-SALE", businessDate)
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot record Direct Full Cylinder Sales.")
        }
        val cleanCustomer = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val cleanNotes = notes.trim()
        if (cleanCustomer.isBlank()) {
            return OperationResult.ValidationError("Customer name is required for Direct Full Cylinder Sale.")
        }
        if (unitSalePrice <= 0.0) {
            return OperationResult.ValidationError("Unit sale price must be greater than zero.")
        }
        val normFull = fullQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normFull.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one available Full cylinder QR to confirm sale.")
        }
        if (normFull.map { it.uppercase(Locale.US) }.distinct().size != normFull.size) {
            return OperationResult.ValidationError("Duplicate QR detected in Direct Sale list.")
        }

        val sourceVehicle = sourceVehicleId?.let { vid ->
            vehicleDao.getAllVehiclesOnce().firstOrNull { it.id == vid }
                ?: return OperationResult.ValidationError("Selected source vehicle not found.")
        }
        if (actor.role == UserRole.STAFF && sourceVehicle != null && sourceVehicle.staffUserId != actor.id) {
            return OperationResult.ValidationError("Staff can only sell Full cylinders from their assigned vehicle.")
        }

        val now = System.currentTimeMillis()
        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normFull) {
            val res = validateAvailableFullQr(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedQrIds = seen,
                sourceVehicleId = sourceVehicle?.id,
                operationLabel = "Direct Full Cylinder Sale",
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError("Full QR '$qr' rejected: ${res.reason}")
            }
            seen.add(res.qrCodeId)
            validated.add(res.cylinder)
        }

        val totalAmount = unitSalePrice * validated.size
        val useVehicle = sourceVehicle != null

        return try {
            var successMsg = ""
            db.withTransaction {
                if (directSaleDao.getByTransactionId(transactionId) != null ||
                    txDao.getTransactionByRemoteId("${transactionId}_SALE_0") != null
                ) {
                    throw AbortSmartExchangeSystem("Direct Sale '$transactionId' was already saved.")
                }

                // Verify Full Stock availability inside atomic transaction
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                for ((prodId, cyls) in validated.groupBy { it.productId }) {
                    val availFull = if (sourceVehicle != null) {
                        StockCalculator.currentVehicleBalance(sourceVehicle.id, prodId, openings, allTxs).first
                    } else {
                        StockCalculator.currentStoreBalance(prodId, openings, allTxs).first
                    }
                    if (availFull < cyls.size) {
                        throw AbortSmartExchangeSystem("Insufficient Full stock for ${cyls.first().productName} (Available: $availFull, Needed: ${cyls.size}).")
                    }
                }

                // Deduct Full stock & transfer cylinder ownership -> SOLD_TO_CUSTOMER (ZERO empty return created!)
                validated.forEachIndexed { idx, cyl ->
                    val prevStatus = cyl.resolvedLifecycleStatus.name
                    val txType = if (useVehicle) TransactionType.VEHICLE_NEW_CUSTOMER_SALE else TransactionType.STORE_FULL_DISPATCH_DIRECT
                    val txId = txDao.insert(
                        StockTransactionEntity(
                            remoteId = "${transactionId}_SALE_$idx",
                            businessDate = businessDate,
                            timestamp = now,
                            type = txType,
                            productId = cyl.productId,
                            vehicleId = sourceVehicle?.id,
                            vehicleName = sourceVehicle?.name.orEmpty(),
                            quantity = 1,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            notes = "[Direct Full Sale $transactionId | SOLD_TO_CUSTOMER | QR:${cyl.qrCodeId} | Price:$unitSalePrice | ${paymentMethod.label}/${paymentStatus.label}] $cleanNotes".trim(),
                            customerName = cleanCustomer,
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.FULL,
                        locationType = CylinderLocationType.CUSTOMER,
                        lifecycleStatus = CylinderLifecycleStatus.SOLD_TO_CUSTOMER.name,
                        ownerCustomerName = cleanCustomer,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = false,
                        updatedAtMs = now,
                        lastOperationSummary = "SOLD_TO_CUSTOMER: $cleanCustomer ($transactionId • ${paymentMethod.label}/${paymentStatus.label})"
                    )
                    cylinderDao.update(updated)
                    recordCylinderAuditAndScanLog(
                        before = cyl,
                        after = updated,
                        prevLifecycle = prevStatus,
                        newLifecycle = CylinderLifecycleStatus.SOLD_TO_CUSTOMER.name,
                        opCode = "SMART_EXCHANGE_DIRECT_FULL_SALE",
                        opTitle = "Direct Full Cylinder Sale (Ownership Transfer)",
                        actor = actor,
                        businessDate = businessDate,
                        now = now,
                        txId = txId,
                        transactionRef = transactionId,
                        customerName = cleanCustomer,
                        sessionKey = "${transactionId}_DS_$idx",
                        notes = "Unit:$unitSalePrice Total:$totalAmount ${paymentMethod.name}/${paymentStatus.name}"
                    )
                }

                // Persist dedicated Direct Sale financial & ownership record
                val firstCyl = validated.first()
                directSaleDao.insert(
                    SmartExchangeDirectSaleEntity(
                        transactionId = transactionId,
                        businessDate = businessDate,
                        customerName = cleanCustomer,
                        customerPhone = cleanPhone,
                        productId = firstCyl.productId,
                        productName = validated.map { it.productName }.distinct().joinToString(" + "),
                        categoryName = firstCyl.gasCategory.displayName,
                        brandCompany = validated.map { it.companyName }.distinct().joinToString(" / "),
                        cylinderSize = validated.map { it.cylinderSize }.filter { it.isNotBlank() }.distinct().joinToString(", "),
                        quantity = validated.size,
                        qrCodeIdsCsv = validated.joinToString(",") { it.qrCodeId },
                        unitSalePrice = unitSalePrice,
                        totalAmount = totalAmount,
                        paymentMethod = paymentMethod.name,
                        paymentStatus = paymentStatus.name,
                        sourceVehicleId = sourceVehicle?.id,
                        sourceLocationLabel = sourceVehicle?.name ?: "Main Store",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        notes = cleanNotes,
                        timestampMs = now
                    )
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMX_SALE_AUDIT_$transactionId",
                        transactionId = transactionId,
                        activeQrCodeId = firstCyl.qrCodeId,
                        eventType = "SMART_EXCHANGE_DIRECT_FULL_SALE",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = CylinderLifecycleStatus.AVAILABLE_FULL.name,
                        newStatus = CylinderLifecycleStatus.SOLD_TO_CUSTOMER.name,
                        newLocation = cleanCustomer,
                        details = "Direct Full Sale $transactionId | UserID:${actor.id} (${actor.displayName}, ${actor.role.name}) | Customer: $cleanCustomer | Qty:${validated.size} x $unitSalePrice = $totalAmount | Payment:${paymentMethod.label}/${paymentStatus.label} | QRs:[${validated.joinToString(",") { it.qrCodeId }}]",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
                successMsg = "Direct Full Sale confirmed ($transactionId): ${validated.size} cylinder(s) sold to $cleanCustomer (Total: ${"%.2f".format(Locale.US, totalAmount)} • ${paymentStatus.label})."
            }
            OperationResult.Success(successMsg)
        } catch (abort: AbortSmartExchangeSystem) {
            OperationResult.ValidationError(abort.message ?: "Direct Full Sale aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Direct Full Sale failed: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // OPERATION 4: OLD EMPTY COLLECTION – CUSTOMER (COMPLETELY INDEPENDENT)
    // =========================================================================

    suspend fun commitOldEmptyCustomerCollectionAtomic(
        actor: UserAccountEntity,
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        oldEmptyQrCodeIds: List<String>,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        transactionId: String = generateTransactionId("SMX-OLD", businessDate)
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot record Old Empty Collections.")
        }
        val cleanCustomer = customerName.trim().ifBlank { "Customer Old Empty" }
        val cleanPhone = customerPhone.trim()
        val cleanNotes = notes.trim()
        val normQrs = oldEmptyQrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one customer Old Empty cylinder QR.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR detected in Old Empty Collection list.")
        }

        val now = System.currentTimeMillis()
        val validated = mutableListOf<CylinderQrEntity>()
        val seen = mutableSetOf<String>()
        for (qr in normQrs) {
            val res = validateEmptyCollectionQr(
                rawQrCodeId = qr,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedQrIds = seen,
                isOldEmptyCollection = true,
                operationLabel = "Old Empty Collection – Customer",
                staffPermissions = staffPermissions,
                businessDate = businessDate
            )
            if (res.status != BatchScanStatus.ACCEPTED || res.cylinder == null) {
                return OperationResult.ValidationError("Old Empty QR '$qr' rejected: ${res.reason}")
            }
            seen.add(res.qrCodeId)
            validated.add(res.cylinder)
        }

        return try {
            var successMsg = ""
            db.withTransaction {
                if (smartDao.getAuditByTransactionId(transactionId) != null) {
                    throw AbortSmartExchangeSystem("Old Empty Collection '$transactionId' was already saved.")
                }

                validated.forEachIndexed { idx, cyl ->
                    val prevStatus = cyl.resolvedLifecycleStatus.name
                    val updated = cyl.copy(
                        fillStatus = CylinderFillStatus.EMPTY,
                        locationType = CylinderLocationType.OLD_EMPTY_COLLECTION,
                        lifecycleStatus = CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED.name,
                        vehicleId = null,
                        vehicleName = "",
                        customerName = cleanCustomer,
                        responsibleStaffId = actor.id,
                        responsibleStaffName = actor.displayName,
                        lastTransactionRef = transactionId,
                        isPendingEmptyReturn = true,
                        updatedAtMs = now,
                        lastOperationSummary = "Old Empty Collected from $cleanCustomer – Pending Store Verify ($transactionId)"
                    )
                    cylinderDao.update(updated)
                    smartDao.insertOldEmptyCollection(
                        OldEmptyCollectionEntity(
                            collectionKey = "${transactionId}_OLD_$idx",
                            collectionBatchCode = transactionId,
                            qrCodeId = updated.qrCodeId,
                            cylinderIdentityId = updated.effectiveCylinderId,
                            productId = updated.productId,
                            productName = updated.productName,
                            categoryName = updated.gasCategory.displayName,
                            brandCompany = updated.companyName,
                            cylinderSize = updated.cylinderSize,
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
                    recordCylinderAuditAndScanLog(
                        before = cyl,
                        after = updated,
                        prevLifecycle = prevStatus,
                        newLifecycle = CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED.name,
                        opCode = "SMART_EXCHANGE_OLD_EMPTY_COLLECTED",
                        opTitle = "Old Empty Collection – Customer (Pending Store)",
                        actor = actor,
                        businessDate = businessDate,
                        now = now,
                        txId = null,
                        transactionRef = transactionId,
                        customerName = cleanCustomer,
                        sessionKey = "${transactionId}_OE_$idx",
                        notes = cleanNotes
                    )
                }

                val qrsCsv = validated.joinToString(",") { "${it.qrCodeId}(${it.productName}/${it.companyName})" }
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMX_OLD_AUDIT_$transactionId",
                        transactionId = transactionId,
                        activeQrCodeId = validated.first().qrCodeId,
                        eventType = "SMART_EXCHANGE_OLD_EMPTY_COLLECTED",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = "CUSTOMER_OLD_EMPTY",
                        newStatus = CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED.name,
                        newLocation = cleanCustomer,
                        details = "Old Empty Collection $transactionId | UserID:${actor.id} (${actor.displayName}, ${actor.role.name}) | Customer: $cleanCustomer | QRs(${validated.size}): [$qrsCsv]",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
                successMsg = "Old Empty Collection saved ($transactionId): ${validated.size} cylinder(s) logged separately (Pending Store Receive)."
            }
            OperationResult.Success(successMsg)
        } catch (abort: AbortSmartExchangeSystem) {
            OperationResult.ValidationError(abort.message ?: "Old Empty Collection aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Old Empty Collection failed: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // STORE PHYSICAL RECEIVING SCAN (INCREASES STORE EMPTY STOCK EXACTLY ONCE!)
    // =========================================================================

    /**
     * Store staff/Admin physically scans a pending returned or old empty QR at Main Store:
     * - Validates previous status is CUSTOMER_RETURNED_PENDING_STORE or CUSTOMER_OLD_EMPTY_COLLECTED.
     * - Rejects already-received cylinders (STORE_EMPTY_RECEIVED) so Store Empty Stock increases EXACTLY ONCE.
     * - Transitions status -> STORE_EMPTY_RECEIVED, updates Store Empty Stock (+1 for cylinder's exact productId),
     *   and marks matching PendingEmptyReturnEntity or OldEmptyCollectionEntity received.
     */
    suspend fun confirmStorePhysicalReceiveQrAtomic(
        actor: UserAccountEntity,
        rawQrCodeId: String,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        if (!hasWriteAccess(actor.role, staffPermissions)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot confirm Store physical receipt.")
        }
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        if (qrId.isBlank()) {
            return OperationResult.ValidationError("Scan or enter a cylinder QR serial to confirm Store receipt.")
        }
        val now = System.currentTimeMillis()
        val lookup = lookupActiveCylinder(qrId, actor, "Store Empty Receive", businessDate, now)
        if (lookup.error != null) {
            return OperationResult.ValidationError(lookup.error.reason)
        }
        val cyl = lookup.cylinder!!
        val prevLifecycle = cyl.resolvedLifecycleStatus

        if (prevLifecycle == CylinderLifecycleStatus.STORE_EMPTY_RECEIVED) {
            val msg = "Already received: '$qrId' was already confirmed into Main Store Empty Stock. Duplicate receipt blocked."
            logRejectedScan(actor, qrId, "Store Empty Receive", msg, businessDate, now)
            return OperationResult.ValidationError(msg)
        }
        if (prevLifecycle != CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE &&
            prevLifecycle != CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED
        ) {
            val msg = "Invalid Store Receive status: '$qrId' is currently ${prevLifecycle.label}. Only pending returned or old empty cylinders can be received."
            logRejectedScan(actor, qrId, "Store Empty Receive", msg, businessDate, now)
            return OperationResult.ValidationError(msg)
        }

        val receiveTxId = generateTransactionId("SMX-RCV", businessDate)
        return try {
            var successMsg = ""
            db.withTransaction {
                // Re-read inside transaction to enforce concurrency safety & processed-once guarantee
                val fresh = cylinderDao.getByQrCodeId(cyl.qrCodeId)
                    ?: throw AbortSmartExchangeSystem("Cylinder '${cyl.qrCodeId}' no longer exists.")
                val freshStatus = fresh.resolvedLifecycleStatus
                if (freshStatus == CylinderLifecycleStatus.STORE_EMPTY_RECEIVED) {
                    throw AbortSmartExchangeSystem("Already received: '${fresh.qrCodeId}' was already added to Store Empty Stock.")
                }
                if (freshStatus != CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE &&
                    freshStatus != CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED
                ) {
                    throw AbortSmartExchangeSystem("Invalid status transition from ${freshStatus.label} to STORE_EMPTY_RECEIVED.")
                }

                // Increase exact product Store Empty Stock by +1 ONCE
                val storeTxId = txDao.insert(
                    StockTransactionEntity(
                        remoteId = "${receiveTxId}_STORE_EMPTY_IN",
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.STORE_EMPTY_INWARD,
                        productId = fresh.productId,
                        vehicleId = null,
                        vehicleName = "",
                        quantity = 1,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        notes = "[Store Empty Received $receiveTxId | From:${freshStatus.name} | QR:${fresh.qrCodeId} | Brand:${fresh.companyName}] ${notes.trim()}".trim(),
                        customerName = fresh.customerName,
                        operatingMode = StockCalculator.LEDGER_MODE_QR
                    )
                )

                val updated = fresh.copy(
                    fillStatus = CylinderFillStatus.EMPTY,
                    locationType = CylinderLocationType.MAIN_STORE,
                    lifecycleStatus = CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name,
                    vehicleId = null,
                    vehicleName = "",
                    isPendingEmptyReturn = false,
                    responsibleStaffId = actor.id,
                    responsibleStaffName = actor.displayName,
                    lastTransactionRef = receiveTxId,
                    updatedAtMs = now,
                    lastOperationSummary = "STORE_EMPTY_RECEIVED by ${actor.displayName} ($receiveTxId)"
                )
                cylinderDao.update(updated)

                // Settle open PendingEmptyReturnEntity if present
                val activeHold = pendingEmptyDao.getActiveHoldByQr(fresh.qrCodeId)
                if (activeHold != null) {
                    pendingEmptyDao.update(
                        activeHold.copy(
                            status = PendingEmptyReturnStatus.RECEIVED_BY_STORE.name,
                            receivedByStoreActorId = actor.id,
                            receivedByStoreActorName = actor.displayName,
                            receivedAtMs = now,
                            linkedReceiveTxId = storeTxId
                        )
                    )
                }

                // Settle open OldEmptyCollectionEntity if present
                val activeOld = smartDao.getActiveOldEmptyByQr(fresh.qrCodeId)
                if (activeOld != null) {
                    smartDao.updateOldEmptyCollection(
                        activeOld.copy(
                            verificationStatus = "MOVED_TO_USABLE_STORE_STOCK",
                            processedByAdminName = actor.displayName,
                            processedAtMs = now,
                            linkedStoreInwardTxId = storeTxId
                        )
                    )
                }

                recordCylinderAuditAndScanLog(
                    before = fresh,
                    after = updated,
                    prevLifecycle = freshStatus.name,
                    newLifecycle = CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name,
                    opCode = "STORE_EMPTY_RECEIVED",
                    opTitle = "Store Physical Empty Receive",
                    actor = actor,
                    businessDate = businessDate,
                    now = now,
                    txId = storeTxId,
                    transactionRef = receiveTxId,
                    customerName = fresh.customerName,
                    sessionKey = "${receiveTxId}_RCV",
                    notes = notes.trim()
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SMX_RCV_AUDIT_$receiveTxId",
                        transactionId = receiveTxId,
                        activeQrCodeId = fresh.qrCodeId,
                        eventType = "STORE_EMPTY_RECEIVED",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        previousStatus = freshStatus.name,
                        newStatus = CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name,
                        previousLocation = fresh.locationDisplayLabel,
                        newLocation = "Main Store",
                        details = "Store Receive $receiveTxId | QR:${fresh.qrCodeId} (${fresh.productName} / ${fresh.companyName}) | ${freshStatus.name} -> STORE_EMPTY_RECEIVED | Store Empty Stock +1 by ${actor.displayName} (ID:${actor.id})",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
                successMsg = "Store Received '${fresh.qrCodeId}' (${fresh.productName} • ${fresh.companyName}): +1 Store Empty Stock confirmed ($receiveTxId)."
            }
            OperationResult.Success(successMsg)
        } catch (abort: AbortSmartExchangeSystem) {
            OperationResult.ValidationError(abort.message ?: "Store Empty Receive aborted.")
        } catch (e: Exception) {
            OperationResult.ValidationError("Store Empty Receive failed: ${e.message ?: "Database error"}")
        }
    }

    // =========================================================================
    // SECURITY GUARD: BLOCK UNAUTHORIZED MANUAL IDENTITY/OWNERSHIP/STOCK EDITS
    // =========================================================================

    suspend fun guardRestrictedAdminAction(
        actor: UserAccountEntity,
        actionDescription: String,
        targetRef: String,
        businessDate: String = todayDate()
    ): OperationResult {
        if (actor.role == UserRole.ADMIN) {
            return OperationResult.Success("Authorized Admin action.")
        }
        val now = System.currentTimeMillis()
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "ALRT_SMX_GUARD_${now}_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}",
                alertType = AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT,
                severity = "CRITICAL",
                businessDate = businessDate,
                qrCodeId = targetRef,
                expectedInfo = "Admin authorization required for $actionDescription",
                scannedInfo = "Attempted by ${actor.displayName} (${actor.role.name})",
                staffId = actor.id,
                staffName = actor.displayName,
                locationLabel = "Smart Exchange Security Guard",
                details = "Blocked unauthorized '$actionDescription' on '$targetRef' by ${actor.displayName} (${actor.role.name}).",
                timestampMs = now
            )
        )
        return OperationResult.ValidationError(
            "Access denied: ${actor.role.displayLabel} cannot perform $actionDescription. Incident logged."
        )
    }

    // =========================================================================
    // AUDIT & LOGGING HELPERS
    // =========================================================================

    private fun itemResult(
        cyl: CylinderQrEntity,
        status: BatchScanStatus,
        reason: String,
        now: Long
    ): BatchScanItemResult = BatchScanItemResult(
        qrCodeId = cyl.qrCodeId,
        status = status,
        reason = reason,
        cylinder = cyl,
        productId = cyl.productId,
        productName = cyl.productName,
        categoryName = cyl.gasCategory.displayName,
        brandCompany = cyl.companyName,
        cylinderSize = cyl.cylinderSize,
        detectedFillStatus = cyl.fillStatus,
        detectedLocation = cyl.locationType,
        scannedAtMs = now
    )

    private suspend fun recordCylinderAuditAndScanLog(
        before: CylinderQrEntity,
        after: CylinderQrEntity,
        prevLifecycle: String,
        newLifecycle: String,
        opCode: String,
        opTitle: String,
        actor: UserAccountEntity,
        businessDate: String,
        now: Long,
        txId: Long?,
        transactionRef: String,
        customerName: String,
        sessionKey: String,
        notes: String
    ) {
        scanLogDao.insert(
            CylinderQrScanLogEntity(
                scanSessionKey = sessionKey,
                qrCodeId = before.qrCodeId,
                operationCode = opCode,
                operationTitle = opTitle,
                role = actor.role,
                actorId = actor.id,
                actorName = actor.displayName,
                businessDate = businessDate,
                timestampMs = now,
                productId = before.productId,
                productName = before.productName,
                beforeStatus = "$prevLifecycle @ ${before.locationDisplayLabel}",
                afterStatus = "$newLifecycle @ ${after.locationDisplayLabel}",
                stockMovementSummary = "$opTitle ($transactionRef)",
                linkedTransactionId = txId,
                counterpartyName = customerName,
                notes = notes
            )
        )
        db.antiTheftDao().appendAuditLog(
            PermanentCylinderAuditEntity(
                auditKey = "SMX_SYS_${sessionKey}_${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}",
                transactionRef = transactionRef,
                operationType = opCode,
                qrCodeId = before.qrCodeId,
                physicalSerialNumber = before.physicalSerialNumber,
                productId = before.productId,
                productName = before.productName,
                brandName = before.companyName,
                staffId = actor.id,
                staffName = "${actor.displayName} (${actor.role.displayLabel})",
                adminId = if (actor.role == UserRole.ADMIN) actor.id else 0L,
                adminName = if (actor.role == UserRole.ADMIN) actor.displayName else "",
                previousLocation = before.locationDisplayLabel,
                newLocation = after.locationDisplayLabel,
                previousStatus = prevLifecycle,
                newStatus = newLifecycle,
                vehicleId = after.vehicleId ?: before.vehicleId,
                vehicleName = after.vehicleName.ifBlank { before.vehicleName },
                customerName = customerName,
                businessDate = businessDate,
                timestampMs = now
            )
        )
    }

    private suspend fun logRejectedScan(
        actor: UserAccountEntity,
        qrId: String,
        operation: String,
        reason: String,
        businessDate: String,
        now: Long
    ) {
        smartDao.insertAuditEventIgnore(
            QrSmartAuditEventEntity(
                eventKey = "SMX_SYS_REJ_${qrId}_${now}_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}",
                activeQrCodeId = qrId,
                eventType = "SCAN_REJECTED",
                actorId = actor.id,
                actorName = actor.displayName,
                actorRole = actor.role.name,
                details = "[$operation] $reason",
                businessDate = businessDate,
                timestampMs = now
            )
        )
    }

    private class AbortSmartExchangeSystem(message: String) : RuntimeException(message)
}
