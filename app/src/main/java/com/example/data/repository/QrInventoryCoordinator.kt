package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrScanPreviewEngine
import com.example.data.model.QrScanPreviewResult
import com.example.data.model.QrStockAdjustmentMode
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import java.util.UUID

/**
 * Coordinates ONE permanent QR sticker per physical cylinder with the existing central
 * Room InventoryRepository & StockCalculator engine.
 *
 * Guarantees:
 * - Strict Admin / Staff / Owner RBAC enforced at the data layer
 * - Duplicate-scan & double-transaction protection (session key + cooldown window)
 * - Zero negative stock (verified via QrScanPreviewEngine + central InventoryRepository)
 * - Complete immutable lifecycle audit history per physical cylinder
 */
class QrInventoryCoordinator(
    private val db: ConcordDatabase,
    private val inventoryRepository: InventoryRepository
) {
    private val cylinderDao = db.qrCylinderDao()
    private val scanLogDao = db.qrScanLogDao()

    val activeCylindersFlow: Flow<List<CylinderQrEntity>> = cylinderDao.observeAllActiveCylinders()
    val recentScanLogsFlow: Flow<List<CylinderQrScanLogEntity>> = scanLogDao.observeRecentLogs()

    fun observeHistoryForCylinder(qrCodeId: String): Flow<List<CylinderQrScanLogEntity>> =
        scanLogDao.observeHistoryForCylinder(normalizeQrCodeId(qrCodeId))

    suspend fun lookupCylinder(rawPayload: String): CylinderQrEntity? {
        val normalized = normalizeQrCodeId(rawPayload)
        if (normalized.isBlank()) return null
        return cylinderDao.getByQrCodeId(normalized)
    }

    suspend fun getCylinderHistoryOnce(qrCodeId: String): List<CylinderQrScanLogEntity> =
        scanLogDao.getHistoryForCylinderOnce(normalizeQrCodeId(qrCodeId))

    suspend fun generateNextQrCodeId(product: ProductEntity): String {
        val shortCode = product.name
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
            .take(5)
            .ifBlank { "CYL" }
        val existingCount = cylinderDao.getAllOnce().count { it.productId == product.id }
        var seq = existingCount + 1
        while (seq < 100_000) {
            val candidate = "CAG-$shortCode-${seq.toString().padStart(4, '0')}"
            if (cylinderDao.getByQrCodeId(candidate) == null) {
                return candidate
            }
            seq++
        }
        return "CAG-$shortCode-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    }

    /**
     * Admin-only: registers ONE permanent QR sticker for a physical cylinder.
     * Rejects duplicate QR IDs and non-Admin accounts.
     */
    suspend fun registerPermanentCylinder(
        actor: UserAccountEntity,
        rawQrCodeId: String,
        companyName: String,
        productId: Long,
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String = "",
        businessDate: String
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can register or issue permanent cylinder QR stickers.")
        }
        val qrId = normalizeQrCodeId(rawQrCodeId)
        if (qrId.length < 4) {
            return OperationResult.ValidationError("Permanent QR ID must be at least 4 characters (e.g. CAG-OXY-0001).")
        }
        val product = db.productDao().getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found.")
        val existing = cylinderDao.getByQrCodeId(qrId)
        if (existing != null) {
            return OperationResult.ValidationError(
                "Permanent QR ID '$qrId' is already assigned to ${existing.productName} (${existing.locationDisplayLabel}). One physical cylinder = one permanent QR sticker."
            )
        }
        val vehicle = if (initialLocationType == CylinderLocationType.VEHICLE && initialVehicleId != null) {
            db.vehicleDao().getVehicleById(initialVehicleId)
                ?: return OperationResult.ValidationError("Selected vehicle not found.")
        } else null

        val now = System.currentTimeMillis()
        val entity = CylinderQrEntity(
            qrCodeId = qrId,
            companyName = companyName.trim().ifBlank { "C&A GAS" },
            productId = product.id,
            productName = product.name,
            cylinderSize = product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel },
            gasCategory = product.category,
            fillStatus = initialFillStatus,
            locationType = initialLocationType,
            vehicleId = vehicle?.id,
            vehicleName = vehicle?.name.orEmpty(),
            customerName = if (initialLocationType == CylinderLocationType.CUSTOMER) supplierOrCustomerName.trim() else "",
            supplierName = if (initialLocationType == CylinderLocationType.REFILL_PLANT || initialLocationType == CylinderLocationType.MAIN_STORE) supplierOrCustomerName.trim() else "",
            isPendingEmptyReturn = false,
            isActive = true,
            createdAtMs = now,
            updatedAtMs = now,
            lastOperationSummary = "Permanent QR Registered by ${actor.displayName}"
        )

        db.withTransaction {
            cylinderDao.insert(entity)
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "REG_${qrId}_$now",
                    qrCodeId = qrId,
                    operationCode = QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR.name,
                    operationTitle = QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR.title,
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = product.id,
                    productName = product.name,
                    beforeStatus = "Unregistered",
                    afterStatus = "${entity.fillStatus.label} @ ${entity.locationDisplayLabel}",
                    stockMovementSummary = "Permanent QR Sticker Created (No balance change)",
                    counterpartyName = supplierOrCustomerName.trim(),
                    notes = "Company: ${entity.companyName} | Size: ${entity.cylinderSize}"
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "QR_PERMANENT_REGISTER",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    phoneE164 = "",
                    deviceLabel = "QR Registry",
                    details = "Registered permanent QR $qrId for ${product.name} (${entity.companyName}) at ${entity.locationDisplayLabel}",
                    isAlert = false,
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Permanent QR '$qrId' registered for ${product.name}.")
    }

    /**
     * Admin-only: directly links an unlinked QR code (e.g. CAG-0001) to a physical cylinder
     * inside the normal QR Scan workflow without requiring Smart Batch QR.
     *
     * Guarantees:
     * - Strictly Admin-only (unauthorized Staff/Owner/Guest attempts are rejected & audited)
     * - Validates QR format and global uniqueness (never overwrites an existing linked QR or its history)
     * - Rejects retired/replaced QR stickers
     * - Preserves all existing stock balances and historical transactions
     */
    suspend fun linkUnlinkedCylinderQr(
        actor: UserAccountEntity,
        rawQrCodeId: String,
        productId: Long,
        companyName: String,
        cylinderSize: String = "",
        initialFillStatus: CylinderFillStatus,
        initialLocationType: CylinderLocationType,
        initialVehicleId: Long?,
        supplierOrCustomerName: String = "",
        businessDate: String
    ): OperationResult {
        val now = System.currentTimeMillis()
        val qrId = normalizeQrCodeId(rawQrCodeId)
        if (actor.role != UserRole.ADMIN) {
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "QR_LINK_BLOCKED",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    phoneE164 = "",
                    deviceLabel = "Normal QR Scanner",
                    details = "Blocked unauthorized initial QR linking attempt for '$qrId' by ${actor.displayName} (${actor.role.name})",
                    isAlert = true,
                    timestampMs = now
                )
            )
            return OperationResult.ValidationError(
                "Only Admin can perform initial QR linking. Unauthorized Staff cannot create or modify cylinder identity links."
            )
        }
        if (qrId.length < 4) {
            return OperationResult.ValidationError("Cylinder QR ID must be at least 4 characters (e.g. CAG-0001).")
        }

        val existing = cylinderDao.getByQrCodeId(qrId)
        if (existing != null) {
            return OperationResult.ValidationError(
                "Duplicate QR Rejected: '$qrId' is already linked to ${existing.productName} (${existing.fillStatus.label} @ ${existing.locationDisplayLabel}). Existing QR identity and cylinder history are preserved."
            )
        }

        val existingSticker = db.qrSerialDao().getStickerByQrId(qrId)
        if (existingSticker != null && (
                existingSticker.status.equals("RETIRED", ignoreCase = true) ||
                existingSticker.status.equals("REPLACED", ignoreCase = true) ||
                existingSticker.status.equals("DAMAGED", ignoreCase = true)
            )
        ) {
            return OperationResult.ValidationError(
                "QR '$qrId' was previously retired/replaced and cannot be re-linked. Use a new unique QR sticker."
            )
        }

        val product = db.productDao().getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found.")

        val vehicle = if (initialLocationType == CylinderLocationType.VEHICLE) {
            val vid = initialVehicleId
                ?: return OperationResult.ValidationError("Please select a vehicle for Vehicle location.")
            db.vehicleDao().getVehicleById(vid)
                ?: return OperationResult.ValidationError("Selected vehicle not found.")
        } else null

        val cleanCompany = companyName.trim().ifBlank { "C&A GAS" }.take(80)
        val cleanSize = cylinderSize.trim().ifBlank {
            product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel }
        }.take(40)
        val cleanCounterparty = supplierOrCustomerName.trim().take(120)

        val entity = CylinderQrEntity(
            qrCodeId = qrId,
            companyName = cleanCompany,
            productId = product.id,
            productName = product.name,
            cylinderSize = cleanSize,
            gasCategory = product.category,
            fillStatus = initialFillStatus,
            locationType = initialLocationType,
            vehicleId = vehicle?.id,
            vehicleName = vehicle?.name.orEmpty(),
            customerName = if (initialLocationType == CylinderLocationType.CUSTOMER) cleanCounterparty else "",
            supplierName = if (initialLocationType == CylinderLocationType.REFILL_PLANT || initialLocationType == CylinderLocationType.MAIN_STORE) cleanCounterparty else "",
            isPendingEmptyReturn = false,
            isActive = true,
            createdAtMs = now,
            updatedAtMs = now,
            lastOperationSummary = "Linked via Normal QR Scan by ${actor.displayName}"
        )

        db.withTransaction {
            cylinderDao.insert(entity)
            if (existingSticker != null) {
                db.qrSerialDao().updateSticker(
                    existingSticker.copy(
                        status = "ASSIGNED",
                        assignedProductId = product.id,
                        assignedProductName = product.name,
                        updatedAtMs = now
                    )
                )
            }
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = "LINK_${qrId}_$now",
                    qrCodeId = qrId,
                    operationCode = "ADMIN_NORMAL_QR_LINK",
                    operationTitle = "Normal QR Cylinder Linking",
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = product.id,
                    productName = product.name,
                    beforeStatus = "Unlinked QR",
                    afterStatus = "${entity.fillStatus.label} @ ${entity.locationDisplayLabel}",
                    stockMovementSummary = "Cylinder QR Linked (No balance change)",
                    counterpartyName = cleanCounterparty,
                    notes = "Brand: $cleanCompany | Size: $cleanSize"
                )
            )
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "ADMIN_NORMAL_QR_LINK",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    phoneE164 = "",
                    deviceLabel = "Normal QR Scanner",
                    details = "Linked QR '$qrId' to ${product.name} ($cleanSize, $cleanCompany) as ${entity.fillStatus.label} @ ${entity.locationDisplayLabel}",
                    isAlert = false,
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success(
            "Cylinder QR '$qrId' linked to ${product.name} ($cleanSize • $cleanCompany • ${entity.fillStatus.label} @ ${entity.locationDisplayLabel})."
        )
    }

    /**
     * Evaluates a live Plus / Minus / Exchange preview against current Room balances
     * without mutating any inventory.
     */
    suspend fun previewQrScan(
        rawQrCodeId: String,
        operation: QrOperationCategory,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission>,
        assignedVehicleId: Long?,
        selectedVehicleId: Long?,
        targetVehicleId: Long?,
        exchangeProductId: Long?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String
    ): Pair<QrScanPreviewResult?, String?> {
        val qrId = normalizeQrCodeId(rawQrCodeId)
        val cylinder = cylinderDao.getByQrCodeId(qrId)
        if (cylinder == null) {
            val msg = if (actor.role == UserRole.ADMIN) {
                "Cylinder QR '$qrId' is not yet linked to a cylinder. Enter or select the cylinder details below and confirm linking."
            } else {
                "Cylinder QR '$qrId' is not yet linked to a cylinder. Only Admin can perform initial QR linking."
            }
            return null to msg
        }

        // Part 10 Global Invalid Scan Validation: FULL cylinder (not delivered to customer) scanned as Empty Return
        val isEmptyReturnOp = operation == QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER ||
            operation == QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE ||
            operation == QrOperationCategory.STAFF_REFILL_MANAGEMENT ||
            operation == QrOperationCategory.ADMIN_STORE_EMPTY_RECD_VEH ||
            operation == QrOperationCategory.ADMIN_STORE_EMPTY_INWARD
        if (isEmptyReturnOp &&
            cylinder.fillStatus == CylinderFillStatus.FULL &&
            cylinder.locationType != CylinderLocationType.CUSTOMER
        ) {
            val outcome = inventoryRepository.qrMasterCoordinator.validateScanGlobally(
                rawQrCodeId = qrId,
                operation = operation,
                actor = actor,
                vehicleId = assignedVehicleId ?: selectedVehicleId,
                recordAlertOnFailure = true
            )
            return null to "${outcome.alertTitle}: ${outcome.staffWarningMessage}"
        }

        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        val assignedVeh = assignedVehicleId?.let { vid -> vehicles.firstOrNull { it.id == vid } }
        val selectedVeh = selectedVehicleId?.let { vid -> vehicles.firstOrNull { it.id == vid } }
        val targetVeh = targetVehicleId?.let { vid -> vehicles.firstOrNull { it.id == vid } }
        val exchangeProd = exchangeProductId?.let { pid -> db.productDao().getProductById(pid) }
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val transactions = db.transactionDao().getAllTransactionsOnce()

        val preview = QrScanPreviewEngine.computePreview(
            cylinder = cylinder,
            operation = operation,
            userRole = actor.role,
            staffPermissions = staffPermissions,
            assignedVehicle = assignedVeh,
            selectedVehicle = selectedVeh,
            targetVehicle = targetVeh,
            exchangeProduct = exchangeProd,
            exchangeMode = exchangeMode,
            adjustmentMode = adjustmentMode,
            customerName = customerName,
            supplierName = supplierName,
            openings = openings,
            transactions = transactions
        )
        return preview to preview.validationError
    }

    /**
     * Confirms a verified QR scan operation:
     * 1. Enforces role + permission + idempotency + anti-duplicate-scan cooldown
     * 2. Re-validates balances via QrScanPreviewEngine
     * 3. Executes stock movement through the EXACT existing central InventoryRepository
     * 4. Updates permanent CylinderQrEntity state & writes immutable CylinderQrScanLogEntity
     */
    suspend fun confirmQrOperation(
        scanSessionKey: String,
        businessDate: String,
        rawQrCodeId: String,
        operation: QrOperationCategory,
        actor: UserAccountEntity,
        staffPermissions: Set<StaffFeaturePermission>,
        assignedVehicleId: Long?,
        selectedVehicleId: Long?,
        targetVehicleId: Long?,
        exchangeProductId: Long?,
        exchangeMode: CustomerChangeMode,
        adjustmentMode: QrStockAdjustmentMode,
        customerName: String,
        supplierName: String,
        returnedEmptyCompany: String = "",
        notes: String = ""
    ): OperationResult {
        if (actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Owner View / Guest accounts are strictly read-only and cannot confirm QR stock updates.")
        }
        if (operation.isHistoryOrLookupOnly || operation.isAdminManagementAction) {
            return OperationResult.ValidationError("This QR folder is read-only / management only and does not post a stock movement.")
        }

        val cleanKey = scanSessionKey.trim().ifBlank { UUID.randomUUID().toString() }
        if (scanLogDao.getBySessionKey(cleanKey) != null) {
            return OperationResult.ValidationError("Duplicate scan blocked: this scan confirmation was already processed.")
        }

        val qrId = normalizeQrCodeId(rawQrCodeId)
        val now = System.currentTimeMillis()
        val latestSame = scanLogDao.getLatestForCylinderAndOperation(qrId, operation.name)
        if (latestSame != null && (now - latestSame.timestampMs) in 0L..DUPLICATE_SCAN_COOLDOWN_MS) {
            return OperationResult.ValidationError(
                "Duplicate scan prevented: '$qrId' was already scanned for '${operation.title}' just seconds ago."
            )
        }

        val (preview, errorMsg) = previewQrScan(
            rawQrCodeId = qrId,
            operation = operation,
            actor = actor,
            staffPermissions = staffPermissions,
            assignedVehicleId = assignedVehicleId,
            selectedVehicleId = selectedVehicleId,
            targetVehicleId = targetVehicleId,
            exchangeProductId = exchangeProductId,
            exchangeMode = exchangeMode,
            adjustmentMode = adjustmentMode,
            customerName = customerName,
            supplierName = supplierName
        )
        if (preview == null || !preview.isValid) {
            return OperationResult.ValidationError(errorMsg ?: "Invalid QR scan operation.")
        }

        val cylinder = preview.cylinder
        val effectiveVehicleId = if (actor.role == UserRole.STAFF) assignedVehicleId else selectedVehicleId
        val qrAuditNote = buildString {
            append("[QR:$qrId | ${operation.title}]")
            if (notes.isNotBlank()) append(" ${notes.trim()}")
        }

        // Route stock update exclusively through the central InventoryRepository!
        val repoResult: OperationResult = when (operation) {
            QrOperationCategory.STAFF_VEHICLE_TRANSFER,
            QrOperationCategory.ADMIN_VEHICLE_TRANSFER -> {
                val srcId = effectiveVehicleId
                    ?: return OperationResult.ValidationError("Source vehicle required.")
                val dstId = targetVehicleId
                    ?: return OperationResult.ValidationError("Target vehicle required.")
                val fullQty = if (cylinder.fillStatus == CylinderFillStatus.FULL) 1 else 0
                val emptyQty = if (cylinder.fillStatus != CylinderFillStatus.FULL) 1 else 0
                inventoryRepository.transferBetweenVehicles(
                    businessDate = businessDate,
                    sourceVehicleId = srcId,
                    targetVehicleId = dstId,
                    productId = cylinder.productId,
                    fullQuantity = fullQty,
                    emptyQuantity = emptyQty,
                    actor = actor,
                    notes = qrAuditNote
                )
            }

            QrOperationCategory.STAFF_CUSTOMER_CHANGE,
            QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE -> {
                val vehId = if (operation == QrOperationCategory.ADMIN_STORE_CUSTOMER_CHANGE) null else effectiveVehicleId
                inventoryRepository.recordCustomerProductChange(
                    businessDate = businessDate,
                    mode = exchangeMode,
                    returnedProductId = cylinder.productId,
                    givenProductId = if (exchangeMode == CustomerChangeMode.RETURN_EMPTY) null else exchangeProductId,
                    vehicleId = vehId,
                    actor = actor,
                    quantity = 1,
                    customerName = customerName.trim(),
                    notes = qrAuditNote
                )
            }

            QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE,
            QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN -> {
                val retProdId = exchangeProductId
                    ?: return OperationResult.ValidationError("Please select the returned empty gas product.")
                val vehId = if (operation == QrOperationCategory.ADMIN_STORE_DIFF_GAS_RETURN) null else effectiveVehicleId
                inventoryRepository.recordDifferentGasReturn(
                    businessDate = businessDate,
                    deliveredItems = listOf(CustomerExchangeItem(productId = cylinder.productId, quantity = 1)),
                    returnedItems = listOf(CustomerExchangeItem(productId = retProdId, quantity = 1)),
                    vehicleId = vehId,
                    actor = actor,
                    customerName = customerName.trim(),
                    customerPhone = "",
                    notes = qrAuditNote,
                    submissionKey = "QR_$cleanKey",
                    returnedEmptyCompany = returnedEmptyCompany.trim()
                )
            }

            else -> {
                val txType = preview.mappedTransactionType
                    ?: return OperationResult.ValidationError("Unsupported QR transaction mapping.")
                val txVehicleId = if (txType.isVehicleLevel || operation == QrOperationCategory.STAFF_NO_EMPTY_PENDING_RETURN) {
                    effectiveVehicleId
                } else {
                    null
                }
                inventoryRepository.recordTransaction(
                    businessDate = businessDate,
                    type = txType,
                    productId = cylinder.productId,
                    vehicleId = txVehicleId,
                    actor = actor,
                    quantity = 1,
                    notes = qrAuditNote,
                    purchaseCompanyName = supplierName.trim(),
                    customerName = customerName.trim()
                )
            }
        }

        if (repoResult !is OperationResult.Success) {
            return repoResult
        }

        val movementSummary = preview.movementLines.joinToString(" | ") { line ->
            "${line.locationLabel} ${line.metricLabel} ${line.formattedDelta} (${line.beforeValue}→${line.afterValue})"
        }.ifBlank { preview.exchangePreviewNote ?: operation.title }

        val updatedCylinder = cylinder.copy(
            fillStatus = preview.nextFillStatus,
            locationType = preview.nextLocationType,
            vehicleId = preview.nextVehicleId,
            vehicleName = preview.nextVehicleName,
            customerName = preview.nextCustomerName,
            supplierName = preview.nextSupplierName,
            isPendingEmptyReturn = preview.nextPendingEmptyReturn,
            updatedAtMs = now,
            lastOperationSummary = "${operation.title} by ${actor.displayName}"
        )

        val latestTxId = db.transactionDao().getAllTransactionsOnce()
            .maxByOrNull { it.id }?.id

        db.withTransaction {
            cylinderDao.update(updatedCylinder)
            scanLogDao.insert(
                CylinderQrScanLogEntity(
                    scanSessionKey = cleanKey,
                    qrCodeId = qrId,
                    operationCode = operation.name,
                    operationTitle = operation.title,
                    role = actor.role,
                    actorId = actor.id,
                    actorName = actor.displayName,
                    businessDate = businessDate,
                    timestampMs = now,
                    productId = cylinder.productId,
                    productName = cylinder.productName,
                    beforeStatus = preview.beforeStateSummary,
                    afterStatus = preview.afterStateSummary,
                    stockMovementSummary = movementSummary,
                    linkedTransactionId = latestTxId,
                    counterpartyName = customerName.trim().ifBlank { supplierName.trim() }.ifBlank { preview.nextVehicleName },
                    notes = notes.trim()
                )
            )
            // Part 8 & Part 17.1: Direct Store Full Issue immediately creates Stage 1 Provisional Negative Coin Entry
            if ((operation == QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE ||
                    operation == QrOperationCategory.ADMIN_STORE_DISPATCH_TO_VEHICLE) &&
                preview.nextVehicleId != null
            ) {
                val product = db.productDao().getProductById(cylinder.productId)
                val targetVeh = db.vehicleDao().getVehicleById(preview.nextVehicleId)
                val assignedStaff = targetVeh?.let { db.userDao().getUserById(it.staffUserId) }
                if (product != null && targetVeh != null) {
                    inventoryRepository.bonusEmergencyCoordinator.recordProvisionalNegativeOnFullIssue(
                        qrCodeId = qrId,
                        businessDate = businessDate,
                        staffId = assignedStaff?.id ?: actor.id,
                        staffName = assignedStaff?.displayName ?: actor.displayName,
                        vehicleId = targetVeh.id,
                        vehicleName = targetVeh.name,
                        product = product,
                        linkedIssueTxId = latestTxId
                    )
                }
            }
        }

        return OperationResult.Success("QR Confirmed (${operation.title}): $qrId • $movementSummary")
    }

    companion object {
        const val DUPLICATE_SCAN_COOLDOWN_MS = 15_000L

        fun normalizeQrCodeId(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            // Accept both direct QR code ("CAG-OXY-0001") and structured payload ("CAGAS|CAG-OXY-0001|...")
            val extracted = if (trimmed.contains("|")) {
                val parts = trimmed.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.size >= 2 && parts[0].equals("CAGAS", ignoreCase = true)) parts[1] else parts.first()
            } else {
                trimmed
            }
            return extracted.uppercase(Locale.US).take(64)
        }
    }
}
