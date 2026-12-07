package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.PurchaseQrBatchEntity
import com.example.data.local.PurchaseQrItemEntity
import com.example.data.local.QrSupplyChainSyncStatus
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StaffQrBatchEntryEntity
import com.example.data.local.StaffQrBatchSyncStatus
import com.example.data.local.StaffQrOperationType
import com.example.data.local.StockTransactionEntity
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEmptyReturnItemEntity
import com.example.data.local.SupplierEmptyReturnStatus
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationTargetScope
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PurchaseQrScanValidation(
    val qrCodeId: String,
    val accepted: Boolean,
    val isDuplicate: Boolean = false,
    val message: String,
    val existingCylinder: CylinderQrEntity? = null
)

data class SupplierHandoverQrValidation(
    val qrCodeId: String,
    val accepted: Boolean,
    val isDuplicate: Boolean = false,
    val message: String,
    val cylinder: CylinderQrEntity? = null
)

data class QrMovementValidation(
    val qrCodeId: String,
    val accepted: Boolean,
    val isDuplicate: Boolean = false,
    val message: String,
    val cylinder: CylinderQrEntity? = null
)

data class AdminQrOperationsDashboardSnapshot(
    // 1. Purchase QR Summary
    val totalPurchasedCylinders: Int = 0,
    val purchaseQrScanned: Int = 0,
    val purchaseQrAccepted: Int = 0,
    val purchaseQrRejected: Int = 0,
    val storeFullAddedFromPurchase: Int = 0,
    val storeEmptyAddedFromPurchase: Int = 0,

    // 2. Store to Vehicle Loading
    val totalFullCylindersLoaded: Int = 0,
    val vehicleWiseLoading: List<Pair<String, Int>> = emptyList(),
    val staffWiseLoading: List<Pair<String, Int>> = emptyList(),
    val productWiseLoading: List<Pair<String, Int>> = emptyList(),
    val loadingQrSerialHistory: List<CylinderQrScanLogEntity> = emptyList(),

    // 3. Customer Empty Return
    val customerEmptyReturnsCount: Int = 0,
    val vehicleEmptyStockTotal: Int = 0,
    val customerPendingEmptyTotal: Int = 0,
    val verifiedCustomerReturnCount: Int = 0,

    // 4. Store Empty Receive
    val storeReceivePendingCount: Int = 0,
    val storeReceiveVerifiedCount: Int = 0,
    val totalEmptyReceivedAtStore: Int = 0,
    val vehicleWiseEmptyReturns: List<Pair<String, Int>> = emptyList(),

    // 5. Supplier Empty Return
    val supplierReturnPendingCount: Int = 0,
    val supplierHandoverScannedCount: Int = 0,
    val supplierReturnCompletedCount: Int = 0,
    val totalEmptyReturnedToSupplier: Int = 0,
    val supplierWiseReturnHistory: List<Pair<String, Int>> = emptyList(),

    // 6. Offline / Cloud Sync status
    val syncPendingCount: Int = 0,
    val syncCompletedCount: Int = 0
)

/**
 * C&A GAS v9.8.0 — Central QR Inventory, Purchase, Store Loading, Customer Empty Return
 * & Empty Cylinder Supplier Return Coordinator.
 *
 * Enforces:
 * - Single physical QR = single physical cylinder (never in two active stock locations at once)
 * - Strict product, brand (Arab Gas vs Emirates Gas), condition (Full/Empty), and location validation
 * - Atomic Room transactions with unique idempotent keys for safe offline/cloud sync
 * - Real-time Admin notifications for every major QR supply-chain milestone
 */
class QrSupplyChainCoordinator(
    private val db: ConcordDatabase
) {
    private val supplyDao = db.purchaseAndSupplierReturnDao()
    private val qrCylinderDao = db.qrCylinderDao()
    private val qrScanLogDao = db.qrScanLogDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val productDao = db.productDao()
    private val vehicleDao = db.vehicleDao()
    private val notificationDao = db.appNotificationDao()
    private val auditDao = db.securityAuditLogDao()
    private val staffQrBatchDao = db.staffQrBatchDao()
    private val vehicleEmptyReturnDao = db.vehicleEmptyReturnDao()
    private val qrSmartDao = db.qrSmartDao()

    fun observePurchaseQrBatches(): Flow<List<PurchaseQrBatchEntity>> =
        supplyDao.observeAllPurchaseQrBatches()

    fun observeSupplierReturnBatches(): Flow<List<SupplierEmptyReturnBatchEntity>> =
        supplyDao.observeAllSupplierReturnBatches()

    fun observeAllSupplierReturnItems(): Flow<List<SupplierEmptyReturnItemEntity>> =
        supplyDao.observeAllSupplierReturnItems()

    suspend fun getAllPurchaseQrBatchesOnce(): List<PurchaseQrBatchEntity> =
        supplyDao.getAllPurchaseQrBatchesOnce()

    suspend fun getPendingPurchaseQrBatchesOnce(): List<PurchaseQrBatchEntity> =
        supplyDao.getPendingPurchaseQrBatchesOnce()

    suspend fun getAllSupplierReturnBatchesOnce(): List<SupplierEmptyReturnBatchEntity> =
        supplyDao.getAllSupplierReturnBatchesOnce()

    suspend fun getPendingSupplierReturnBatchesOnce(): List<SupplierEmptyReturnBatchEntity> =
        supplyDao.getPendingSupplierReturnBatchesOnce()

    suspend fun getSupplierReturnItemsOnce(returnKey: String): List<SupplierEmptyReturnItemEntity> =
        supplyDao.getSupplierReturnItemsOnce(returnKey)

    suspend fun markPurchaseBatchSyncState(
        batchKey: String,
        status: QrSupplyChainSyncStatus,
        error: String = "",
        remoteId: String? = null
    ) {
        supplyDao.updatePurchaseBatchSyncState(batchKey, status.name, error.take(240), remoteId)
    }

    suspend fun markSupplierReturnSyncState(
        returnKey: String,
        status: QrSupplyChainSyncStatus,
        error: String = "",
        remoteId: String? = null
    ) {
        supplyDao.updateSupplierReturnSyncState(returnKey, status.name, error.take(240), remoteId)
    }

    // =========================================================================
    // 1. ADMIN PURCHASE — CYLINDER QR SCANNER
    // =========================================================================

    suspend fun validatePurchaseQrScan(
        rawQrInput: String,
        productId: Long,
        brandName: String,
        condition: CylinderFillStatus,
        alreadyScannedQrs: Set<String>,
        actor: UserAccountEntity
    ): PurchaseQrScanValidation {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrInput)
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return PurchaseQrScanValidation(qrId, false, false, "Only Admin can scan Purchase cylinder QRs.")
        }
        if (condition != CylinderFillStatus.FULL && condition != CylinderFillStatus.EMPTY) {
            return PurchaseQrScanValidation(qrId, false, false, "Purchase condition must be Full or Empty.")
        }
        if (qrId.length < 4) {
            return PurchaseQrScanValidation(qrId, false, false, "Invalid QR code format: '$rawQrInput'.")
        }
        if (qrId in alreadyScannedQrs.map { it.uppercase(Locale.US) }) {
            return PurchaseQrScanValidation(qrId, false, true, "Duplicate QR rejected in this purchase batch: $qrId.")
        }

        val product = productDao.getProductById(productId)
            ?: return PurchaseQrScanValidation(qrId, false, false, "Selected product not found.")

        val existing = qrCylinderDao.getByQrCodeId(qrId)
        if (existing != null) {
            if (!existing.isActive) {
                return PurchaseQrScanValidation(qrId, false, false, "Retired/replaced QR '$qrId' cannot be purchased.", existing)
            }
            if (existing.productId != product.id) {
                return PurchaseQrScanValidation(
                    qrId, false, false,
                    "Product mismatch: QR '$qrId' is registered as ${existing.productName}, not ${product.name}.",
                    existing
                )
            }
            val cleanBrand = brandName.trim()
            if (cleanBrand.isNotEmpty() && existing.companyName.isNotBlank() &&
                !brandsCompatible(existing.companyName, cleanBrand)
            ) {
                return PurchaseQrScanValidation(
                    qrId, false, false,
                    "Brand mismatch: QR '$qrId' belongs to ${existing.companyName}, not $cleanBrand.",
                    existing
                )
            }
            // Prevent duplicate purchase registration of cylinders already sitting in active store/vehicle/customer stock
            if (existing.locationType == CylinderLocationType.MAIN_STORE ||
                existing.locationType == CylinderLocationType.VEHICLE ||
                existing.locationType == CylinderLocationType.CUSTOMER
            ) {
                return PurchaseQrScanValidation(
                    qrId, false, true,
                    "Duplicate purchase rejected: QR '$qrId' is already in active stock (${existing.locationDisplayLabel}).",
                    existing
                )
            }
            return PurchaseQrScanValidation(
                qrId, true, false,
                "Verified returning QR '$qrId' (${existing.productName} • ${existing.companyName}) for ${condition.label} purchase.",
                existing
            )
        }

        return PurchaseQrScanValidation(
            qrId, true, false,
            "Verified new QR '$qrId' for ${product.name} (${brandName.ifBlank { "C&A GAS" }} • ${condition.label}).",
            null
        )
    }

    suspend fun confirmAdminPurchaseQrBatch(
        actor: UserAccountEntity,
        supplierId: Long?,
        supplierName: String,
        categoryName: String,
        productId: Long,
        brandName: String,
        condition: CylinderFillStatus,
        referenceNumber: String,
        acceptedQrCodes: List<String>,
        rejectedCount: Int = 0,
        duplicateCount: Int = 0,
        businessDate: String = todayDate(),
        notes: String = "",
        batchKey: String = "PQR-${actor.id}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    ): OperationResult {
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can confirm QR Purchase entries.")
        }
        if (condition != CylinderFillStatus.FULL && condition != CylinderFillStatus.EMPTY) {
            return OperationResult.ValidationError("Purchase condition must be FULL or EMPTY.")
        }
        val cleanSupplier = supplierName.trim()
        if (cleanSupplier.isEmpty()) {
            return OperationResult.ValidationError("Select or enter a Supplier before confirming Purchase.")
        }
        val normalizedQrs = acceptedQrCodes.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.length >= 4 }
        if (normalizedQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one valid cylinder QR before confirming Purchase.")
        }
        val distinctQrs = normalizedQrs.distinct()
        if (distinctQrs.size != normalizedQrs.size) {
            return OperationResult.ValidationError("Duplicate QR codes detected in Purchase list.")
        }
        val product = productDao.getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found.")

        val cleanBrand = brandName.trim().ifBlank { "C&A GAS" }
        val cleanRef = referenceNumber.trim().ifBlank {
            "PUR-${businessDate.replace("-", "")}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"
        }
        val cleanNotes = notes.trim().take(280)
        val now = System.currentTimeMillis()

        return try {
            val qty = distinctQrs.size
            db.withTransaction {
                if (supplyDao.getPurchaseQrBatchByKey(batchKey) != null) {
                    throw IllegalStateException("Duplicate Purchase batch prevented ($batchKey).")
                }

                // Re-validate every QR inside atomic lock
                for (qrId in distinctQrs) {
                    val existing = qrCylinderDao.getByQrCodeId(qrId)
                    if (existing != null) {
                        if (!existing.isActive) {
                            throw IllegalArgumentException("Retired QR '$qrId' cannot be purchased.")
                        }
                        if (existing.productId != product.id) {
                            throw IllegalArgumentException("Product mismatch on QR '$qrId' (${existing.productName}).")
                        }
                        if (existing.companyName.isNotBlank() && !brandsCompatible(existing.companyName, cleanBrand)) {
                            throw IllegalArgumentException("Brand mismatch on QR '$qrId' (${existing.companyName} vs $cleanBrand).")
                        }
                        if (existing.locationType == CylinderLocationType.MAIN_STORE ||
                            existing.locationType == CylinderLocationType.VEHICLE ||
                            existing.locationType == CylinderLocationType.CUSTOMER
                        ) {
                            throw IllegalStateException("Duplicate purchase rejected: QR '$qrId' is already in active stock (${existing.locationDisplayLabel}).")
                        }
                    }
                }

                val txType = if (condition == CylinderFillStatus.FULL) {
                    TransactionType.STORE_PURCHASE_FULL
                } else {
                    TransactionType.STORE_PURCHASE_EMPTY
                }

                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = now,
                        type = txType,
                        productId = product.id,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        quantity = qty,
                        purchaseCompanyName = cleanSupplier,
                        customerName = "",
                        notes = "[PURCHASE-QR $cleanRef] Brand=$cleanBrand | Condition=${condition.label} | QRs=${distinctQrs.size}" +
                            if (cleanNotes.isNotEmpty()) " | $cleanNotes" else ""
                    )
                )

                val itemRows = mutableListOf<PurchaseQrItemEntity>()
                for (qrId in distinctQrs) {
                    val existing = qrCylinderDao.getByQrCodeId(qrId)
                    val beforeLabel = existing?.let { "${it.fillStatus.label} @ ${it.locationDisplayLabel}" } ?: "Unregistered / Supplier"
                    if (existing != null) {
                        qrCylinderDao.update(
                            existing.copy(
                                companyName = cleanBrand,
                                fillStatus = condition,
                                locationType = CylinderLocationType.MAIN_STORE,
                                vehicleId = null,
                                vehicleName = "",
                                customerName = "",
                                supplierName = cleanSupplier,
                                isPendingEmptyReturn = false,
                                updatedAtMs = now,
                                lastOperationSummary = "PURCHASE_CONFIRMED:$cleanRef ($cleanSupplier)"
                            )
                        )
                    } else {
                        qrCylinderDao.insert(
                            CylinderQrEntity(
                                qrCodeId = qrId,
                                companyName = cleanBrand,
                                productId = product.id,
                                productName = product.name,
                                cylinderSize = product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel },
                                gasCategory = product.category,
                                fillStatus = condition,
                                locationType = CylinderLocationType.MAIN_STORE,
                                vehicleId = null,
                                vehicleName = "",
                                customerName = "",
                                supplierName = cleanSupplier,
                                isPendingEmptyReturn = false,
                                isActive = true,
                                createdAtMs = now,
                                updatedAtMs = now,
                                lastOperationSummary = "PURCHASE_CONFIRMED:$cleanRef ($cleanSupplier)"
                            )
                        )
                    }

                    itemRows.add(
                        PurchaseQrItemEntity(
                            batchKey = batchKey,
                            qrCodeId = qrId,
                            productId = product.id,
                            productName = product.name,
                            brandName = cleanBrand,
                            conditionStatus = condition.name,
                            outcome = "ACCEPTED",
                            scannedAtMs = now
                        )
                    )

                    qrScanLogDao.insert(
                        CylinderQrScanLogEntity(
                            scanSessionKey = "${batchKey}_$qrId",
                            qrCodeId = qrId,
                            operationCode = if (condition == CylinderFillStatus.FULL) "ADMIN_PURCHASE_QR_FULL" else "ADMIN_PURCHASE_QR_EMPTY",
                            operationTitle = "Admin Purchase QR (${condition.label})",
                            role = actor.role,
                            actorId = actor.id,
                            actorName = actor.displayName,
                            businessDate = businessDate,
                            timestampMs = now,
                            productId = product.id,
                            productName = product.name,
                            beforeStatus = beforeLabel,
                            afterStatus = "${condition.label} @ Main Store",
                            stockMovementSummary = "Store ${condition.label} +1 ($cleanSupplier • $cleanBrand)",
                            linkedTransactionId = txId,
                            counterpartyName = cleanSupplier,
                            notes = "Ref=$cleanRef"
                        )
                    )
                }

                supplyDao.insertPurchaseQrBatch(
                    PurchaseQrBatchEntity(
                        batchKey = batchKey,
                        referenceNumber = cleanRef,
                        businessDate = businessDate,
                        timestampMs = now,
                        supplierId = supplierId,
                        supplierName = cleanSupplier,
                        categoryName = categoryName.ifBlank { product.category.displayName },
                        productId = product.id,
                        productName = product.name,
                        brandName = cleanBrand,
                        conditionStatus = condition.name,
                        scannedCount = qty + rejectedCount + duplicateCount,
                        acceptedCount = qty,
                        rejectedCount = rejectedCount,
                        duplicateCount = duplicateCount,
                        qrSerialsCsv = distinctQrs.joinToString(","),
                        notes = cleanNotes,
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        linkedTransactionId = txId,
                        syncStatus = QrSupplyChainSyncStatus.PENDING.name
                    )
                )
                supplyDao.insertPurchaseQrItems(itemRows)

                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "ADMIN_PURCHASE_QR_CONFIRMED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = "Admin Purchase QR",
                        details = "Purchase $cleanRef from $cleanSupplier: $qty × ${product.name} ($cleanBrand, ${condition.label}) added to Store.",
                        isAlert = false,
                        timestampMs = now
                    )
                )

                notifyAdmins(
                    remoteId = "notif_purchase_qr_$batchKey",
                    category = NotificationCategory.STORE_APPROVAL,
                    title = "Purchase QR Completed ($cleanRef)",
                    message = "${actor.displayName} registered $qty ${condition.label} ${product.name} ($cleanBrand) from $cleanSupplier into Store.",
                    timestampMs = now
                )
            }
            OperationResult.Success(
                "Purchase $cleanRef confirmed: $qty × ${product.name} (${condition.label}) added to Store."
            )
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to confirm Purchase QR batch.")
        }
    }

    // =========================================================================
    // 2. STAFF STORE FULL LOADING TO VEHICLE (QR-VERIFIED + ADMIN DASHBOARD SYNC)
    // =========================================================================

    suspend fun validateStoreLoadingQr(
        rawQrInput: String,
        productId: Long,
        brandName: String,
        alreadyScannedQrs: Set<String>,
        actor: UserAccountEntity
    ): QrMovementValidation {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrInput)
        if (!actor.isActive || actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return QrMovementValidation(qrId, false, false, "Read-only accounts cannot load Store cylinders.")
        }
        if (qrId in alreadyScannedQrs.map { it.uppercase(Locale.US) }) {
            return QrMovementValidation(qrId, false, true, "Duplicate QR rejected in loading batch: $qrId.")
        }
        val reg = qrCylinderDao.getByQrCodeId(qrId)
            ?: return QrMovementValidation(qrId, false, false, "Unregistered QR '$qrId'. Only registered Store Full cylinders can be loaded.")
        if (!reg.isActive) {
            return QrMovementValidation(qrId, false, false, "Retired QR '$qrId' cannot be loaded.", reg)
        }
        if (reg.locationType != CylinderLocationType.MAIN_STORE) {
            return QrMovementValidation(
                qrId, false, false,
                "Invalid location: QR '$qrId' is at ${reg.locationDisplayLabel}, not in Main Store.",
                reg
            )
        }
        if (reg.fillStatus != CylinderFillStatus.FULL) {
            return QrMovementValidation(
                qrId, false, false,
                "Invalid condition: QR '$qrId' is ${reg.fillStatus.label}. Only FULL Store cylinders can be loaded.",
                reg
            )
        }
        if (reg.productId != productId) {
            return QrMovementValidation(
                qrId, false, false,
                "Product mismatch: QR '$qrId' is ${reg.productName}.",
                reg
            )
        }
        if (brandName.isNotBlank() && reg.companyName.isNotBlank() && !brandsCompatible(reg.companyName, brandName)) {
            return QrMovementValidation(
                qrId, false, false,
                "Brand mismatch: QR '$qrId' is ${reg.companyName}, not $brandName.",
                reg
            )
        }
        return QrMovementValidation(qrId, true, false, "Verified Store Full QR '$qrId' (${reg.productName}).", reg)
    }

    suspend fun commitStaffStoreLoadingQrBatch(
        actor: UserAccountEntity,
        vehicleId: Long,
        assignedVehicleIdForStaff: Long?,
        productId: Long,
        brandName: String,
        qrCodes: List<String>,
        businessDate: String = todayDate(),
        notes: String = "",
        batchKey: String = "SLD-${actor.id}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    ): OperationResult {
        if (!actor.isActive || actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only accounts cannot load Store cylinders.")
        }
        if (actor.role == UserRole.STAFF && assignedVehicleIdForStaff != null && assignedVehicleIdForStaff != vehicleId) {
            return OperationResult.ValidationError("Staff can only load cylinders onto their own assigned vehicle.")
        }
        val normalizedQrs = qrCodes.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotEmpty() }
        if (normalizedQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Store Full cylinder QR to load.")
        }
        val distinctQrs = normalizedQrs.distinct()
        if (distinctQrs.size != normalizedQrs.size) {
            return OperationResult.ValidationError("Duplicate QR codes rejected in Store Loading batch.")
        }
        val vehicle = vehicleDao.getVehicleById(vehicleId)
            ?: return OperationResult.ValidationError("Selected vehicle not found.")
        val product = productDao.getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found.")
        val cleanBrand = brandName.trim().ifBlank { "C&A GAS" }
        val now = System.currentTimeMillis()

        return try {
            val qty = distinctQrs.size
            db.withTransaction {
                if (staffQrBatchDao.getByBatchKey(batchKey) != null) {
                    throw IllegalStateException("Duplicate Store Loading batch prevented ($batchKey).")
                }

                val openings = openingDao.getAllOpeningsOnce()
                val txs = txDao.getAllTransactionsOnce()
                val (storeFull, _) = StockCalculator.currentStoreBalance(product.id, openings, txs)
                if (storeFull < qty) {
                    throw IllegalArgumentException("Insufficient Store Full stock for ${product.name}: available $storeFull, scanned $qty.")
                }

                for (qrId in distinctQrs) {
                    val reg = qrCylinderDao.getByQrCodeId(qrId)
                        ?: throw IllegalArgumentException("QR '$qrId' is not registered.")
                    if (reg.locationType != CylinderLocationType.MAIN_STORE) {
                        throw IllegalArgumentException("Invalid location: QR '$qrId' is at ${reg.locationDisplayLabel}, not Main Store.")
                    }
                    if (reg.fillStatus != CylinderFillStatus.FULL) {
                        throw IllegalArgumentException("Invalid condition: QR '$qrId' is ${reg.fillStatus.label}, expected FULL.")
                    }
                    if (reg.productId != product.id) {
                        throw IllegalArgumentException("Product mismatch on QR '$qrId' (${reg.productName}).")
                    }
                    if (reg.companyName.isNotBlank() && !brandsCompatible(reg.companyName, cleanBrand)) {
                        throw IllegalArgumentException("Brand mismatch on QR '$qrId' (${reg.companyName} vs $cleanBrand).")
                    }
                }

                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_FULL_RECEIVED,
                        productId = product.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        quantity = qty,
                        purchaseCompanyName = cleanBrand,
                        notes = "[STORE-LOADING-QR $batchKey] Brand=$cleanBrand | QRs=${distinctQrs.joinToString(",")}" +
                            if (notes.isNotBlank()) " | ${notes.trim()}" else ""
                    )
                )

                for (qrId in distinctQrs) {
                    val reg = qrCylinderDao.getByQrCodeId(qrId)!!
                    qrCylinderDao.update(
                        reg.copy(
                            locationType = CylinderLocationType.VEHICLE,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            customerName = "",
                            fillStatus = CylinderFillStatus.FULL,
                            updatedAtMs = now,
                            lastOperationSummary = "STORE_LOADED_TO:${vehicle.name} by ${actor.displayName}"
                        )
                    )
                    qrScanLogDao.insert(
                        CylinderQrScanLogEntity(
                            scanSessionKey = "${batchKey}_$qrId",
                            qrCodeId = qrId,
                            operationCode = "STAFF_STORE_FULL_LOADING",
                            operationTitle = "Store Full Loading → ${vehicle.name}",
                            role = actor.role,
                            actorId = actor.id,
                            actorName = actor.displayName,
                            businessDate = businessDate,
                            timestampMs = now,
                            productId = product.id,
                            productName = product.name,
                            beforeStatus = "FULL @ Main Store",
                            afterStatus = "FULL @ Vehicle: ${vehicle.name}",
                            stockMovementSummary = "Store Full -1 • ${vehicle.name} Full +1 ($cleanBrand)",
                            linkedTransactionId = txId,
                            counterpartyName = vehicle.name,
                            notes = "Batch=$batchKey | StaffID=${actor.id}"
                        )
                    )
                }

                staffQrBatchDao.insert(
                    StaffQrBatchEntryEntity(
                        batchKey = batchKey,
                        businessDate = businessDate,
                        timestampMs = now,
                        operationType = StaffQrOperationType.VEHICLE_LOADING.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        lpgReturnCompany = cleanBrand,
                        totalProducts = 1,
                        totalQuantity = qty,
                        itemsSummary = "${product.name} ($cleanBrand) ×$qty",
                        itemsJson = "[{\"productId\":${product.id},\"productName\":\"${product.name}\",\"quantity\":$qty,\"qrs\":\"${distinctQrs.joinToString(",")}\"}]",
                        notes = notes.trim(),
                        syncStatus = StaffQrBatchSyncStatus.PENDING.name
                    )
                )

                notifyAdmins(
                    remoteId = "notif_store_load_$batchKey",
                    category = NotificationCategory.TRANSFER_EXTRA,
                    title = "Store Full Loaded → ${vehicle.name}",
                    message = "${actor.displayName} loaded $qty × ${product.name} ($cleanBrand) onto ${vehicle.name}.",
                    timestampMs = now
                )
            }
            OperationResult.Success("Loaded $qty Full ${product.name} cylinder(s) onto ${vehicle.name}.")
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to load Store Full cylinders.")
        }
    }

    // =========================================================================
    // 3. STAFF CUSTOMER EMPTY CYLINDER RETURN (QR-VERIFIED + PENDING RECONCILE)
    // =========================================================================

    suspend fun commitStaffCustomerEmptyReturnQrBatch(
        actor: UserAccountEntity,
        vehicleId: Long,
        assignedVehicleIdForStaff: Long?,
        customerName: String,
        productId: Long,
        brandName: String,
        qrCodes: List<String>,
        businessDate: String = todayDate(),
        notes: String = "",
        batchKey: String = "CER-${actor.id}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    ): OperationResult {
        if (!actor.isActive || actor.role.isReadOnlyRole || actor.role == UserRole.GUEST) {
            return OperationResult.ValidationError("Read-only accounts cannot record customer empty returns.")
        }
        if (actor.role == UserRole.STAFF && assignedVehicleIdForStaff != null && assignedVehicleIdForStaff != vehicleId) {
            return OperationResult.ValidationError("Staff can only receive customer empty returns into their own assigned vehicle.")
        }
        val cleanCustomer = customerName.trim()
        if (cleanCustomer.isEmpty()) {
            return OperationResult.ValidationError("Customer name is required for Customer Empty Return.")
        }
        val normalizedQrs = qrCodes.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotEmpty() }
        if (normalizedQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty cylinder QR returned by the customer.")
        }
        val distinctQrs = normalizedQrs.distinct()
        if (distinctQrs.size != normalizedQrs.size) {
            return OperationResult.ValidationError("Duplicate QR rejected in Customer Empty Return.")
        }
        val vehicle = vehicleDao.getVehicleById(vehicleId)
            ?: return OperationResult.ValidationError("Vehicle not found.")
        val product = productDao.getProductById(productId)
            ?: return OperationResult.ValidationError("Product not found.")
        val cleanBrand = brandName.trim().ifBlank { "C&A GAS" }
        val now = System.currentTimeMillis()

        return try {
            val qty = distinctQrs.size
            db.withTransaction {
                if (staffQrBatchDao.getByBatchKey(batchKey) != null) {
                    throw IllegalStateException("Duplicate Customer Empty Return prevented ($batchKey).")
                }

                for (qrId in distinctQrs) {
                    val reg = qrCylinderDao.getByQrCodeId(qrId)
                        ?: throw IllegalArgumentException("Unregistered QR '$qrId' rejected.")
                    if (!reg.isActive) {
                        throw IllegalArgumentException("Retired QR '$qrId' rejected.")
                    }
                    if (reg.fillStatus != CylinderFillStatus.EMPTY) {
                        throw IllegalArgumentException("Invalid condition: QR '$qrId' is ${reg.fillStatus.label}. Only EMPTY cylinders can be accepted in Customer Empty Return.")
                    }
                    if (reg.productId != product.id) {
                        throw IllegalArgumentException("Product mismatch: QR '$qrId' is ${reg.productName}, not ${product.name}.")
                    }
                    if (reg.companyName.isNotBlank() && !brandsCompatible(reg.companyName, cleanBrand)) {
                        throw IllegalArgumentException("Brand mismatch: QR '$qrId' belongs to ${reg.companyName}, not $cleanBrand.")
                    }
                    val validCustomerMatch = reg.locationType == CylinderLocationType.CUSTOMER &&
                        (reg.customerName.isBlank() || reg.customerName.equals(cleanCustomer, ignoreCase = true))
                    val validVehicleMatch = reg.locationType == CylinderLocationType.VEHICLE &&
                        reg.vehicleId == vehicle.id &&
                        reg.isPendingEmptyReturn
                    if (!validCustomerMatch && !validVehicleMatch) {
                        throw IllegalArgumentException(
                            "Invalid location: QR '$qrId' is at ${reg.locationDisplayLabel} (not assigned to customer '$cleanCustomer' or vehicle '${vehicle.name}')."
                        )
                    }
                }

                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                        productId = product.id,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        quantity = qty,
                        purchaseCompanyName = cleanBrand,
                        customerName = cleanCustomer,
                        notes = "[CUSTOMER-EMPTY-RETURN-QR $batchKey] Brand=$cleanBrand | QRs=${distinctQrs.joinToString(",")}" +
                            if (notes.isNotBlank()) " | ${notes.trim()}" else ""
                    )
                )

                for (qrId in distinctQrs) {
                    val reg = qrCylinderDao.getByQrCodeId(qrId)!!
                    val before = "${reg.fillStatus.label} @ ${reg.locationDisplayLabel}"
                    qrCylinderDao.update(
                        reg.copy(
                            locationType = CylinderLocationType.VEHICLE,
                            vehicleId = vehicle.id,
                            vehicleName = vehicle.name,
                            customerName = "",
                            fillStatus = CylinderFillStatus.EMPTY,
                            isPendingEmptyReturn = false,
                            updatedAtMs = now,
                            lastOperationSummary = "CUSTOMER_EMPTY_RETURNED:$cleanCustomer → ${vehicle.name}"
                        )
                    )
                    qrScanLogDao.insert(
                        CylinderQrScanLogEntity(
                            scanSessionKey = "${batchKey}_$qrId",
                            qrCodeId = qrId,
                            operationCode = "STAFF_CUSTOMER_EMPTY_RETURN",
                            operationTitle = "Customer Empty Return → ${vehicle.name}",
                            role = actor.role,
                            actorId = actor.id,
                            actorName = actor.displayName,
                            businessDate = businessDate,
                            timestampMs = now,
                            productId = product.id,
                            productName = product.name,
                            beforeStatus = before,
                            afterStatus = "EMPTY @ Vehicle: ${vehicle.name}",
                            stockMovementSummary = "${vehicle.name} Empty +1 • Customer '$cleanCustomer' Pending -1 ($cleanBrand)",
                            linkedTransactionId = txId,
                            counterpartyName = cleanCustomer,
                            notes = "Batch=$batchKey"
                        )
                    )
                }

                // Reconcile matching CustomerEmptyPendingRecordEntity rows (brand-safe: never mix Arab Gas & Emirates Gas)
                var remainingToReconcile = qty
                val openPending = qrSmartDao.getAllCustomerEmptyPendingOnce().filter { rec ->
                    rec.status != "CLEARED" &&
                        rec.customerName.equals(cleanCustomer, ignoreCase = true) &&
                        rec.productId == product.id &&
                        rec.emptyPendingQty > 0 &&
                        (rec.brandCompany.isBlank() || brandsCompatible(rec.brandCompany, cleanBrand))
                }
                for (rec in openPending) {
                    if (remainingToReconcile <= 0) break
                    val deduct = minOf(remainingToReconcile, rec.emptyPendingQty)
                    val newEmptyReturned = rec.emptyReceivedQty + deduct
                    val newPending = (rec.emptyPendingQty - deduct).coerceAtLeast(0)
                    qrSmartDao.updateCustomerEmptyPending(
                        rec.copy(
                            emptyReceivedQty = newEmptyReturned,
                            emptyPendingQty = newPending,
                            status = if (newPending == 0) "CLEARED" else "OPEN",
                            updatedAtMs = now
                        )
                    )
                    remainingToReconcile -= deduct
                }

                staffQrBatchDao.insert(
                    StaffQrBatchEntryEntity(
                        batchKey = batchKey,
                        businessDate = businessDate,
                        timestampMs = now,
                        operationType = StaffQrOperationType.EMPTY_RETURN.name,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.name,
                        customerName = cleanCustomer,
                        lpgReturnCompany = cleanBrand,
                        totalProducts = 1,
                        totalQuantity = qty,
                        itemsSummary = "${product.name} ($cleanBrand) ×$qty",
                        itemsJson = "[{\"productId\":${product.id},\"productName\":\"${product.name}\",\"quantity\":$qty,\"qrs\":\"${distinctQrs.joinToString(",")}\"}]",
                        notes = notes.trim(),
                        syncStatus = StaffQrBatchSyncStatus.PENDING.name
                    )
                )

                notifyAdmins(
                    remoteId = "notif_cust_empty_$batchKey",
                    category = NotificationCategory.INFO,
                    title = "Customer Empty Return (${vehicle.name})",
                    message = "${actor.displayName} collected $qty Empty ${product.name} ($cleanBrand) from $cleanCustomer.",
                    timestampMs = now
                )
            }
            OperationResult.Success("Customer Empty Return recorded: $qty × ${product.name} from $cleanCustomer added to ${vehicle.name} Empty stock.")
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to record Customer Empty Return.")
        }
    }

    // =========================================================================
    // 4. EMPTY CYLINDER RETURN TO SUPPLIER (TWO-PHASE + PHYSICAL HANDOVER QR)
    // =========================================================================

    suspend fun getAvailableStoreEmptyCylinders(
        productId: Long? = null,
        brandName: String? = null
    ): List<CylinderQrEntity> {
        return qrCylinderDao.getAllOnce().filter { cyl ->
            cyl.isActive &&
                cyl.locationType == CylinderLocationType.MAIN_STORE &&
                cyl.fillStatus == CylinderFillStatus.EMPTY &&
                (productId == null || cyl.productId == productId) &&
                (brandName.isNullOrBlank() || cyl.companyName.isBlank() || brandsCompatible(cyl.companyName, brandName))
        }
    }

    /**
     * Phase A: Prepare Supplier Empty Return.
     * STRICT RULE: Does NOT deduct Store Empty stock until physical handover QR confirmation!
     */
    suspend fun prepareSupplierEmptyReturn(
        actor: UserAccountEntity,
        supplierId: Long?,
        supplierName: String,
        originalPurchaseRef: String = "",
        categoryName: String = "",
        productId: Long,
        brandName: String,
        returnReason: String,
        plannedQty: Int = 0,
        businessDate: String = todayDate(),
        notes: String = "",
        returnKey: String = "SRET-${actor.id}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"
    ): OperationResult {
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can prepare Empty Cylinder Returns to Supplier.")
        }
        val cleanSupplier = supplierName.trim()
        if (cleanSupplier.isEmpty()) {
            return OperationResult.ValidationError("Select a Supplier for Empty Cylinder Return.")
        }
        val cleanReason = returnReason.trim()
        if (cleanReason.isEmpty()) {
            return OperationResult.ValidationError("Enter a return reason before preparing Supplier Return.")
        }
        val product = productDao.getProductById(productId)
            ?: return OperationResult.ValidationError("Selected gas product not found.")

        val cleanBrand = brandName.trim().ifBlank { "C&A GAS" }
        val now = System.currentTimeMillis()
        val ref = "SR-${businessDate.replace("-", "")}-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"

        return try {
            db.withTransaction {
                if (supplyDao.getSupplierReturnByKey(returnKey) != null) {
                    throw IllegalStateException("Duplicate Supplier Return prevented ($returnKey).")
                }
                supplyDao.insertSupplierReturnBatch(
                    SupplierEmptyReturnBatchEntity(
                        returnKey = returnKey,
                        returnReference = ref,
                        originalPurchaseRef = originalPurchaseRef.trim(),
                        businessDate = businessDate,
                        preparedAtMs = now,
                        supplierId = supplierId,
                        supplierName = cleanSupplier,
                        categoryName = categoryName.ifBlank { product.category.displayName },
                        productId = product.id,
                        productName = product.name,
                        brandName = cleanBrand,
                        cylinderCondition = CylinderFillStatus.EMPTY.name,
                        returnReason = cleanReason,
                        plannedQty = plannedQty.coerceAtLeast(0),
                        handoverScannedQty = 0,
                        qrSerialsCsv = "",
                        status = SupplierEmptyReturnStatus.PREPARED.name,
                        preparedById = actor.id,
                        preparedByName = actor.displayName,
                        notes = notes.trim().take(280),
                        syncStatus = QrSupplyChainSyncStatus.PENDING.name
                    )
                )

                notifyAdmins(
                    remoteId = "notif_sup_ret_prep_$returnKey",
                    category = NotificationCategory.STORE_APPROVAL,
                    title = "Supplier Empty Return Prepared ($ref)",
                    message = "${actor.displayName} prepared Empty Return to $cleanSupplier for ${product.name} ($cleanBrand). Ready for physical handover QR scan.",
                    timestampMs = now
                )
            }
            OperationResult.Success("Supplier Empty Return $ref prepared (Key: $returnKey). Store Empty stock unchanged until physical handover.")
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to prepare Supplier Empty Return.")
        }
    }

    /**
     * Phase B: Validate every Empty Cylinder QR during physical Supplier Handover scanning.
     */
    suspend fun validateSupplierHandoverQr(
        rawQrInput: String,
        returnKey: String,
        alreadyScannedQrs: Set<String>,
        actor: UserAccountEntity
    ): SupplierHandoverQrValidation {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrInput)
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return SupplierHandoverQrValidation(qrId, false, false, "Only Admin can scan Supplier Handover QRs.")
        }
        val batch = supplyDao.getSupplierReturnByKey(returnKey)
            ?: return SupplierHandoverQrValidation(qrId, false, false, "Supplier Return reference not found.")
        if (batch.parsedStatus != SupplierEmptyReturnStatus.PREPARED) {
            return SupplierHandoverQrValidation(qrId, false, false, "Supplier Return ${batch.returnReference} is already ${batch.parsedStatus.label}.")
        }
        if (qrId in alreadyScannedQrs.map { it.uppercase(Locale.US) }) {
            return SupplierHandoverQrValidation(qrId, false, true, "Duplicate QR rejected in handover scan: $qrId.")
        }

        val reg = qrCylinderDao.getByQrCodeId(qrId)
            ?: return SupplierHandoverQrValidation(qrId, false, false, "Unregistered QR '$qrId' cannot be returned to Supplier.")
        if (!reg.isActive) {
            return SupplierHandoverQrValidation(qrId, false, false, "Retired QR '$qrId' rejected.", reg)
        }
        if (reg.locationType != CylinderLocationType.MAIN_STORE) {
            return SupplierHandoverQrValidation(
                qrId, false, false,
                "Invalid location: QR '$qrId' is at ${reg.locationDisplayLabel}, not in Main Store.",
                reg
            )
        }
        if (reg.fillStatus != CylinderFillStatus.EMPTY) {
            return SupplierHandoverQrValidation(
                qrId, false, false,
                "Invalid condition: QR '$qrId' is ${reg.fillStatus.label}. Only EMPTY Store cylinders can be handed over to Supplier.",
                reg
            )
        }
        if (reg.productId != batch.productId) {
            return SupplierHandoverQrValidation(
                qrId, false, false,
                "Product mismatch: QR '$qrId' is ${reg.productName}, expected ${batch.productName}.",
                reg
            )
        }
        if (batch.brandName.isNotBlank() && reg.companyName.isNotBlank() && !brandsCompatible(reg.companyName, batch.brandName)) {
            return SupplierHandoverQrValidation(
                qrId, false, false,
                "Brand mismatch: QR '$qrId' belongs to ${reg.companyName}, expected ${batch.brandName}.",
                reg
            )
        }
        return SupplierHandoverQrValidation(
            qrId, true, false,
            "Verified Store Empty QR '$qrId' (${reg.productName} • ${reg.companyName}) ready for handover to ${batch.supplierName}.",
            reg
        )
    }

    /**
     * Phase C: Confirm actual physical handover to Supplier.
     * ONLY here does Store Empty decrease, QR location move to REFILL_PLANT (Supplier Returned),
     * and the printable Supplier Return Receipt become finalized.
     */
    suspend fun confirmSupplierReturnHandover(
        actor: UserAccountEntity,
        returnKey: String,
        scannedQrCodes: List<String>,
        supplierReceivedByName: String,
        businessDate: String = todayDate()
    ): OperationResult {
        if (!actor.isActive || actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can confirm physical handover to Supplier.")
        }
        val cleanReceiver = supplierReceivedByName.trim()
        if (cleanReceiver.isEmpty()) {
            return OperationResult.ValidationError("Enter the Supplier Receiver name to confirm physical handover.")
        }
        val normalizedQrs = scannedQrCodes.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotEmpty() }
        if (normalizedQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one Empty Cylinder QR before confirming handover.")
        }
        val distinctQrs = normalizedQrs.distinct()
        if (distinctQrs.size != normalizedQrs.size) {
            return OperationResult.ValidationError("Duplicate QR codes rejected during Supplier handover.")
        }
        val now = System.currentTimeMillis()

        return try {
            var completedRef = ""
            var supplierName = ""
            var productName = ""
            val qty = distinctQrs.size

            db.withTransaction {
                val batch = supplyDao.getSupplierReturnByKey(returnKey)
                    ?: throw IllegalStateException("Supplier Empty Return not found.")
                if (batch.parsedStatus != SupplierEmptyReturnStatus.PREPARED) {
                    throw IllegalStateException("Supplier Return ${batch.returnReference} is already ${batch.parsedStatus.label}.")
                }
                completedRef = batch.returnReference
                supplierName = batch.supplierName
                productName = batch.productName

                val openings = openingDao.getAllOpeningsOnce()
                val txs = txDao.getAllTransactionsOnce()
                val (_, storeEmpty) = StockCalculator.currentStoreBalance(batch.productId, openings, txs)
                if (storeEmpty < qty) {
                    throw IllegalArgumentException("Insufficient Store Empty stock for ${batch.productName}: available $storeEmpty, handover scanned $qty.")
                }

                for (qrId in distinctQrs) {
                    val reg = qrCylinderDao.getByQrCodeId(qrId)
                        ?: throw IllegalArgumentException("QR '$qrId' is not registered.")
                    if (reg.locationType != CylinderLocationType.MAIN_STORE) {
                        throw IllegalArgumentException("Invalid location: QR '$qrId' is at ${reg.locationDisplayLabel}, not Main Store.")
                    }
                    if (reg.fillStatus != CylinderFillStatus.EMPTY) {
                        throw IllegalArgumentException("Invalid condition: QR '$qrId' is ${reg.fillStatus.label}, expected EMPTY.")
                    }
                    if (reg.productId != batch.productId) {
                        throw IllegalArgumentException("Product mismatch on QR '$qrId' (${reg.productName}).")
                    }
                    if (batch.brandName.isNotBlank() && reg.companyName.isNotBlank() && !brandsCompatible(reg.companyName, batch.brandName)) {
                        throw IllegalArgumentException("Brand mismatch on QR '$qrId' (${reg.companyName} vs ${batch.brandName}).")
                    }
                }

                val txId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.STORE_EMPTY_DISPATCH,
                        productId = batch.productId,
                        vehicleId = null,
                        vehicleName = null,
                        staffId = actor.id,
                        staffName = actor.displayName,
                        quantity = qty,
                        purchaseCompanyName = batch.supplierName,
                        customerName = cleanReceiver,
                        notes = "[SUPPLIER-EMPTY-RETURN ${batch.returnReference}] Brand=${batch.brandName} | Reason=${batch.returnReason} | ReceivedBy=$cleanReceiver | QRs=${distinctQrs.joinToString(",")}"
                    )
                )

                val itemRows = mutableListOf<SupplierEmptyReturnItemEntity>()
                for (qrId in distinctQrs) {
                    val reg = qrCylinderDao.getByQrCodeId(qrId)!!
                    qrCylinderDao.update(
                        reg.copy(
                            locationType = CylinderLocationType.REFILL_PLANT,
                            supplierName = batch.supplierName,
                            vehicleId = null,
                            vehicleName = "",
                            customerName = "",
                            fillStatus = CylinderFillStatus.EMPTY,
                            isPendingEmptyReturn = false,
                            updatedAtMs = now,
                            lastOperationSummary = "SUPPLIER_RETURNED:${batch.returnReference} → ${batch.supplierName}"
                        )
                    )
                    itemRows.add(
                        SupplierEmptyReturnItemEntity(
                            returnKey = batch.returnKey,
                            qrCodeId = qrId,
                            productId = batch.productId,
                            productName = batch.productName,
                            brandName = batch.brandName,
                            scannedAtMs = now,
                            verifiedByName = actor.displayName
                        )
                    )
                    qrScanLogDao.insert(
                        CylinderQrScanLogEntity(
                            scanSessionKey = "${batch.returnKey}_HANDOVER_$qrId",
                            qrCodeId = qrId,
                            operationCode = "SUPPLIER_EMPTY_RETURN_HANDOVER",
                            operationTitle = "Empty Cylinder Return to Supplier",
                            role = actor.role,
                            actorId = actor.id,
                            actorName = actor.displayName,
                            businessDate = businessDate,
                            timestampMs = now,
                            productId = batch.productId,
                            productName = batch.productName,
                            beforeStatus = "EMPTY @ Main Store",
                            afterStatus = "Supplier Returned (${batch.supplierName})",
                            stockMovementSummary = "Store Empty -1 • Handed over to ${batch.supplierName} (Recd by $cleanReceiver)",
                            linkedTransactionId = txId,
                            counterpartyName = batch.supplierName,
                            notes = "Ref=${batch.returnReference} | Reason=${batch.returnReason}"
                        )
                    )
                }

                supplyDao.insertSupplierReturnItems(itemRows)
                supplyDao.confirmSupplierReturnHandover(
                    returnKey = batch.returnKey,
                    handoverScannedQty = qty,
                    qrSerialsCsv = distinctQrs.joinToString(","),
                    status = SupplierEmptyReturnStatus.HANDOVER_CONFIRMED.name,
                    handoverConfirmedAtMs = now,
                    verifiedById = actor.id,
                    verifiedByName = actor.displayName,
                    supplierReceivedByName = cleanReceiver,
                    linkedTransactionId = txId,
                    syncStatus = QrSupplyChainSyncStatus.PENDING.name
                )

                auditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "SUPPLIER_EMPTY_RETURN_CONFIRMED",
                        role = actor.role.name,
                        actorName = "${actor.displayName} (ID:${actor.id})",
                        deviceLabel = "Supplier Handover QR",
                        details = "Confirmed handover ${batch.returnReference}: $qty Empty ${batch.productName} (${batch.brandName}) handed to ${batch.supplierName} (Received by $cleanReceiver).",
                        isAlert = false,
                        timestampMs = now
                    )
                )

                notifyAdmins(
                    remoteId = "notif_sup_ret_done_${batch.returnKey}",
                    category = NotificationCategory.STORE_APPROVAL,
                    title = "Supplier Handover Completed (${batch.returnReference})",
                    message = "$qty Empty ${batch.productName} (${batch.brandName}) handed over to ${batch.supplierName}. Received by $cleanReceiver.",
                    timestampMs = now
                )
            }
            OperationResult.Success(
                "Supplier Handover $completedRef confirmed: $qty Empty $productName returned to $supplierName. Store Empty deducted by $qty."
            )
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Failed to confirm Supplier Handover.")
        }
    }

    // =========================================================================
    // 5. LIVE ADMIN QR OPERATIONS DASHBOARD AGGREGATION (100% REAL DB DATA)
    // =========================================================================

    suspend fun computeQrOperationsSnapshot(): AdminQrOperationsDashboardSnapshot {
        val purchaseBatches = supplyDao.getAllPurchaseQrBatchesOnce()
        val supplierReturns = supplyDao.getAllSupplierReturnBatchesOnce()
        val vehicleReturns = vehicleEmptyReturnDao.getAllBatchesOnce()
        val allTxs = txDao.getAllTransactionsOnce()
        val openings = openingDao.getAllOpeningsOnce()
        val products = productDao.getAllProductsOnce()
        val vehicles = vehicleDao.getAllVehiclesOnce()
        val customerPending = qrSmartDao.getAllCustomerEmptyPendingOnce().filter { it.status != "CLEARED" && it.emptyPendingQty > 0 }
        val staffBatches = staffQrBatchDao.getAllBatchesOnce()

        // 1. Purchase QR Summary
        val purchaseAccepted = purchaseBatches.sumOf { it.acceptedCount }
        val purchaseRejected = purchaseBatches.sumOf { it.rejectedCount + it.duplicateCount }
        val purchaseScanned = purchaseBatches.sumOf { it.scannedCount }
        val storeFullAdded = purchaseBatches.filter { it.conditionStatus.equals("FULL", true) }.sumOf { it.acceptedCount }
        val storeEmptyAdded = purchaseBatches.filter { it.conditionStatus.equals("EMPTY", true) }.sumOf { it.acceptedCount }

        // 2. Store to Vehicle Loading
        val loadingTxs = allTxs.filter { it.type == TransactionType.VEHICLE_FULL_RECEIVED }
        val productNameById = products.associate { it.id to it.name }
        val totalLoaded = loadingTxs.sumOf { it.quantity }
        val vehicleWiseLoading = loadingTxs.groupBy { it.vehicleName?.ifBlank { "Vehicle" } ?: "Vehicle" }
            .map { (k, v) -> k to v.sumOf { it.quantity } }
            .sortedByDescending { it.second }
        val staffWiseLoading = loadingTxs.groupBy { it.staffName.ifBlank { "Staff" } }
            .map { (k, v) -> k to v.sumOf { it.quantity } }
            .sortedByDescending { it.second }
        val productWiseLoading = loadingTxs.groupBy { productNameById[it.productId] ?: "Product #${it.productId}" }
            .map { (k, v) -> k to v.sumOf { it.quantity } }
            .sortedByDescending { it.second }

        val loadingScanLogs = qrCylinderDao.getAllOnce().flatMap { cyl ->
            qrScanLogDao.getHistoryForCylinderOnce(cyl.qrCodeId)
        }.filter {
            it.operationCode.contains("LOADING", ignoreCase = true) ||
                it.operationCode.contains("STORE_FULL_ISSUE", ignoreCase = true)
        }.sortedByDescending { it.timestampMs }.take(40)

        // 3. Customer Empty Return
        val customerEmptyTxs = allTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }
        val customerEmptyCount = customerEmptyTxs.sumOf { it.quantity }
        var vehicleEmptyTotal = 0
        for (v in vehicles) {
            for (p in products) {
                vehicleEmptyTotal += StockCalculator.currentVehicleBalance(v.id, p.id, openings, allTxs).second.coerceAtLeast(0)
            }
        }
        val customerPendingTotal = customerPending.sumOf { it.emptyPendingQty }

        // 4. Store Empty Receive
        val emptyReturnBatches = vehicleReturns.filter { it.returnKind.equals("EMPTY", true) }
        val storeReceivePending = emptyReturnBatches.sumOf { it.pendingQty }
        val storeReceiveVerified = emptyReturnBatches.count {
            it.parsedStatus == VehicleEmptyReturnStatus.CONFIRMED || it.parsedStatus == VehicleEmptyReturnStatus.PARTIALLY_CONFIRMED
        }
        val totalEmptyReceived = emptyReturnBatches.sumOf { it.acceptedQty }
        val vehicleWiseEmptyReturns = emptyReturnBatches.groupBy { it.vehicleName }
            .map { (k, v) -> k to v.sumOf { it.totalScannedQty } }
            .sortedByDescending { it.second }

        // 5. Supplier Empty Return
        val supPending = supplierReturns.count { it.parsedStatus == SupplierEmptyReturnStatus.PREPARED }
        val supHandoverScanned = supplierReturns.sumOf { it.handoverScannedQty }
        val supCompleted = supplierReturns.count { it.parsedStatus == SupplierEmptyReturnStatus.HANDOVER_CONFIRMED }
        val supTotalReturned = supplierReturns
            .filter { it.parsedStatus == SupplierEmptyReturnStatus.HANDOVER_CONFIRMED }
            .sumOf { it.handoverScannedQty }
        val supplierWiseHistory = supplierReturns
            .filter { it.parsedStatus == SupplierEmptyReturnStatus.HANDOVER_CONFIRMED }
            .groupBy { it.supplierName }
            .map { (k, v) -> k to v.sumOf { it.handoverScannedQty } }
            .sortedByDescending { it.second }

        // 6. Offline / Cloud Sync summary across all QR supply-chain batches
        val pendingSync = purchaseBatches.count { it.parsedSyncStatus != QrSupplyChainSyncStatus.SYNCED } +
            supplierReturns.count { it.parsedSyncStatus != QrSupplyChainSyncStatus.SYNCED } +
            staffBatches.count { it.parsedSyncStatus != StaffQrBatchSyncStatus.SYNCED } +
            vehicleReturns.count { it.syncStatus != "SYNCED" }
        val completedSync = purchaseBatches.count { it.parsedSyncStatus == QrSupplyChainSyncStatus.SYNCED } +
            supplierReturns.count { it.parsedSyncStatus == QrSupplyChainSyncStatus.SYNCED } +
            staffBatches.count { it.parsedSyncStatus == StaffQrBatchSyncStatus.SYNCED } +
            vehicleReturns.count { it.syncStatus == "SYNCED" }

        return AdminQrOperationsDashboardSnapshot(
            totalPurchasedCylinders = purchaseAccepted,
            purchaseQrScanned = purchaseScanned,
            purchaseQrAccepted = purchaseAccepted,
            purchaseQrRejected = purchaseRejected,
            storeFullAddedFromPurchase = storeFullAdded,
            storeEmptyAddedFromPurchase = storeEmptyAdded,
            totalFullCylindersLoaded = totalLoaded,
            vehicleWiseLoading = vehicleWiseLoading,
            staffWiseLoading = staffWiseLoading,
            productWiseLoading = productWiseLoading,
            loadingQrSerialHistory = loadingScanLogs,
            customerEmptyReturnsCount = customerEmptyCount,
            vehicleEmptyStockTotal = vehicleEmptyTotal,
            customerPendingEmptyTotal = customerPendingTotal,
            verifiedCustomerReturnCount = customerEmptyTxs.size,
            storeReceivePendingCount = storeReceivePending,
            storeReceiveVerifiedCount = storeReceiveVerified,
            totalEmptyReceivedAtStore = totalEmptyReceived,
            vehicleWiseEmptyReturns = vehicleWiseEmptyReturns,
            supplierReturnPendingCount = supPending,
            supplierHandoverScannedCount = supHandoverScanned,
            supplierReturnCompletedCount = supCompleted,
            totalEmptyReturnedToSupplier = supTotalReturned,
            supplierWiseReturnHistory = supplierWiseHistory,
            syncPendingCount = pendingSync,
            syncCompletedCount = completedSync
        )
    }

    private suspend fun notifyAdmins(
        remoteId: String,
        category: NotificationCategory,
        title: String,
        message: String,
        timestampMs: Long
    ) {
        notificationDao.upsert(
            AppNotificationEntity(
                remoteId = remoteId,
                targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                targetStaffId = 0L,
                category = category.name,
                title = title,
                message = message,
                isUrgent = false,
                isRead = false,
                createdAtMs = timestampMs
            )
        )
    }

    companion object {
        fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun brandsCompatible(existingBrand: String, requestedBrand: String): Boolean {
            val a = existingBrand.trim().lowercase(Locale.US)
            val b = requestedBrand.trim().lowercase(Locale.US)
            if (a.isEmpty() || b.isEmpty()) return true
            if (a == b) return true
            // Strictly never mix Arab Gas and Emirates Gas
            val aIsArab = a.contains("arab")
            val bIsArab = b.contains("arab")
            val aIsEmirates = a.contains("emirates")
            val bIsEmirates = b.contains("emirates")
            if ((aIsArab && bIsEmirates) || (aIsEmirates && bIsArab)) return false
            if ((aIsArab || aIsEmirates) && (bIsArab || bIsEmirates)) return aIsArab == bIsArab
            // Generic C&A GAS / Concord Gas compatibility for industrial gas
            val genericBrands = setOf("c&a gas", "ca gas", "concord gas", "industrial gas")
            if (a in genericBrands && b in genericBrands) return true
            return false
        }
    }
}
