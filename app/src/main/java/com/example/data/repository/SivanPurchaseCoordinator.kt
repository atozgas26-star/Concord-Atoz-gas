package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.CylinderQrScanLogEntity
import com.example.data.local.PermanentCylinderAuditEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SivanCylinderSize
import com.example.data.local.SivanDistributionRecordEntity
import com.example.data.local.SivanItemOutcome
import com.example.data.local.SivanPurchaseBatchEntity
import com.example.data.local.SivanPurchaseBrand
import com.example.data.local.SivanPurchaseItemEntity
import com.example.data.local.SivanPurchaseStatus
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationTargetScope
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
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
 * Per-QR validation outcome during a SIVAN Cooking Gas Refill Purchase scanning session.
 */
data class SivanPurchaseQrScanValidation(
    val qrCodeId: String,
    val accepted: Boolean,
    val isDuplicate: Boolean = false,
    val message: String,
    val existingCylinder: CylinderQrEntity? = null
)

/**
 * **C&A GAS – SIVAN COOKING GAS REFILL PURCHASE & 6-STAFF DISTRIBUTION ENGINE (v11.1.0)**
 *
 * Implements the complete SIVAN Cooking Gas Refill workflow:
 *   SIVAN REFILL -> VEHICLE TRANSPORT -> MAIN STORE RECEIVING -> QR SCAN ->
 *   PURCHASE CONFIRMATION -> MAIN STORE STOCK -> DISTRIBUTION TO 6 STAFF MEMBERS
 */
class SivanPurchaseCoordinator(
    private val db: ConcordDatabase
) {
    private val sivanDao = db.sivanPurchaseDao()
    private val cylinderDao = db.qrCylinderDao()
    private val qrSerialDao = db.qrSerialDao()
    private val scanLogDao = db.qrScanLogDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val productDao = db.productDao()
    private val vehicleDao = db.vehicleDao()
    private val userDao = db.userDao()
    private val smartDao = db.qrSmartDao()
    private val notificationDao = db.appNotificationDao()

    val batchesFlow: Flow<List<SivanPurchaseBatchEntity>> = sivanDao.observeAllBatches()
    val pendingBatchesFlow: Flow<List<SivanPurchaseBatchEntity>> = sivanDao.observePendingBatches()
    val itemsFlow: Flow<List<SivanPurchaseItemEntity>> = sivanDao.observeAllItems()
    val distributionsFlow: Flow<List<SivanDistributionRecordEntity>> = sivanDao.observeAllDistributions()

    companion object {
        val ALLOWED_BRANDS: List<SivanPurchaseBrand> = SivanPurchaseBrand.entries
        val ALLOWED_SIZES: List<SivanCylinderSize> = SivanCylinderSize.entries

        /**
         * SIVAN Purchase is strictly restricted to Sivan's assigned account (plus Admin).
         * No other normal Staff account (Nadeem, Fazalamin, Fawad, Ragavan, Jinu, SAJAN)
         * may scan or submit SIVAN refill purchases.
         */
        fun isSivanAccount(user: UserAccountEntity): Boolean =
            user.role == UserRole.STAFF && (
                user.username.trim().equals("sivan", ignoreCase = true) ||
                    user.displayName.trim().equals("sivan", ignoreCase = true)
                )

        fun canAccessSivanPurchase(user: UserAccountEntity): Boolean =
            user.role == UserRole.ADMIN || isSivanAccount(user)

        fun canScanPurchase(
            actor: UserAccountEntity,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (actor.role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> isSivanAccount(actor) && (
                StaffFeaturePermission.STAFF_QR_SCANNER in staffPermissions ||
                    StaffFeaturePermission.PURCHASE_ENTRY in staffPermissions
                )
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun canScanPurchase(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> StaffFeaturePermission.STAFF_QR_SCANNER in staffPermissions ||
                StaffFeaturePermission.PURCHASE_ENTRY in staffPermissions
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun canConfirmStoreReceiving(
            role: UserRole,
            staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
        ): Boolean = when (role) {
            UserRole.ADMIN -> true
            UserRole.STAFF -> StaffFeaturePermission.STORE_TRANSFER in staffPermissions ||
                StaffFeaturePermission.STOCK_VERIFICATION in staffPermissions
            UserRole.OWNER_VIEW, UserRole.SUPERVISOR, UserRole.GUEST -> false
        }

        fun canAdminVerifyOrDistribute(role: UserRole): Boolean = role == UserRole.ADMIN

        fun resolveExistingLpgProduct(
            products: List<ProductEntity>,
            brand: SivanPurchaseBrand,
            size: SivanCylinderSize
        ): ProductEntity? {
            val active = products.filter { it.isActive }
            val lpgCandidates = active.filter { p ->
                p.category == ProductCategory.COOKING_GAS ||
                    p.name.contains("LPG", ignoreCase = true) ||
                    p.name.contains("COOKING", ignoreCase = true) ||
                    p.name.contains("ARAB GAS", ignoreCase = true) ||
                    p.name.contains("EMIRATES GAS", ignoreCase = true)
            }
            val sizeToken = size.numericKg.toString()
            val sizeMatched = lpgCandidates.filter { p ->
                p.cylinderSizeKg.contains(sizeToken, ignoreCase = true) ||
                    p.name.contains("${sizeToken}kg", ignoreCase = true) ||
                    p.name.contains("$sizeToken kg", ignoreCase = true) ||
                    p.name.contains(sizeToken)
            }
            val brandAndSize = sizeMatched.firstOrNull { p ->
                p.name.contains(brand.displayName, ignoreCase = true) ||
                    p.name.contains(brand.code, ignoreCase = true)
            }
            return brandAndSize ?: sizeMatched.firstOrNull()
        }

        fun resolveDistributionTargets(
            users: List<UserAccountEntity>,
            vehicles: List<VehicleEntity>
        ): List<Pair<UserAccountEntity?, VehicleEntity>> {
            val usersById = users.associateBy { it.id }
            val activeVehicles = vehicles.filter { it.isActive }
            val nonSivan = activeVehicles.filter { v ->
                val driver = usersById[v.staffUserId]
                val isSivanVehicle = v.name.equals("SIVAN", ignoreCase = true) ||
                    driver?.username.equals("sivan", ignoreCase = true) ||
                    driver?.displayName.equals("Sivan", ignoreCase = true)
                !isSivanVehicle
            }
            val list = if (nonSivan.isNotEmpty()) nonSivan else activeVehicles
            return list.map { v -> usersById[v.staffUserId] to v }
        }

        private fun generateRef(prefix: String, businessDate: String): String {
            val day = businessDate.replace("-", "")
            val suffix = UUID.randomUUID().toString().take(6).uppercase(Locale.US)
            return "$prefix-$day-$suffix"
        }

        private fun todayDate(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    suspend fun validateSivanPurchaseQr(
        rawQrCodeId: String,
        selectedBrand: SivanPurchaseBrand?,
        selectedSize: SivanCylinderSize?,
        actor: UserAccountEntity,
        alreadyScannedQrIds: Set<String> = emptySet(),
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): SivanPurchaseQrScanValidation {
        val qrId = QrInventoryCoordinator.normalizeQrCodeId(rawQrCodeId)
        if (!canScanPurchase(actor, staffPermissions)) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = qrId,
                accepted = false,
                message = "${actor.role.displayLabel} has view-only access and cannot scan SIVAN purchases."
            )
        }
        if (selectedBrand == null) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = qrId,
                accepted = false,
                message = "Select Brand (Arab Gas or Emirates Gas) before scanning QR codes."
            )
        }
        if (selectedSize == null) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = qrId,
                accepted = false,
                message = "Select LPG Cylinder Size (11 KG, 22 KG, or 44 KG) before scanning QR codes."
            )
        }
        if (qrId.isBlank() || qrId.length < 3) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = rawQrCodeId.trim(),
                accepted = false,
                message = "Invalid QR warning: '$rawQrCodeId' is not a valid C&A GAS cylinder QR serial."
            )
        }
        if (alreadyScannedQrIds.any { it.equals(qrId, ignoreCase = true) }) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = qrId,
                accepted = false,
                isDuplicate = true,
                message = "Duplicate QR blocked: '$qrId' was already scanned in this SIVAN purchase session."
            )
        }

        val sticker = qrSerialDao.getStickerByQrId(qrId)
        if (sticker != null && sticker.status == QrStickerStatus.RETIRED.name) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = qrId,
                accepted = false,
                message = "Invalid QR warning: '$qrId' is a retired sticker and cannot be purchased."
            )
        }

        val alreadyPending = sivanDao.getActivePendingItemByQr(qrId)
        if (alreadyPending != null) {
            return SivanPurchaseQrScanValidation(
                qrCodeId = qrId,
                accepted = false,
                isDuplicate = true,
                message = "Duplicate QR blocked: '$qrId' is already Pending Store Receiving in batch ${alreadyPending.batchKey}."
            )
        }

        val existing = cylinderDao.getByQrCodeId(qrId)
        if (existing != null) {
            if (!existing.isActive || existing.replacedByQrCodeId.isNotBlank()) {
                return SivanPurchaseQrScanValidation(
                    qrCodeId = qrId,
                    accepted = false,
                    message = "Invalid QR warning: '$qrId' is inactive or replaced by '${existing.replacedByQrCodeId}'.",
                    existingCylinder = existing
                )
            }
            if (existing.gasCategory != ProductCategory.COOKING_GAS) {
                return SivanPurchaseQrScanValidation(
                    qrCodeId = qrId,
                    accepted = false,
                    message = "Invalid QR warning: '$qrId' is ${existing.productName} (${existing.gasCategory.displayName}), not Cooking Gas LPG.",
                    existingCylinder = existing
                )
            }
            val existingBrand = SivanPurchaseBrand.fromRaw(existing.companyName)
            if (existingBrand != null && existingBrand != selectedBrand) {
                return SivanPurchaseQrScanValidation(
                    qrCodeId = qrId,
                    accepted = false,
                    message = "Wrong brand warning: '$qrId' is registered as ${existingBrand.displayName}, not ${selectedBrand.displayName}.",
                    existingCylinder = existing
                )
            }
            val existingSize = SivanCylinderSize.fromRaw(existing.cylinderSize.ifBlank { existing.productName })
            if (existingSize != null && existingSize != selectedSize) {
                return SivanPurchaseQrScanValidation(
                    qrCodeId = qrId,
                    accepted = false,
                    message = "Wrong cylinder size warning: '$qrId' is ${existingSize.label}, not ${selectedSize.label}.",
                    existingCylinder = existing
                )
            }
            if (existing.locationType == CylinderLocationType.MAIN_STORE && existing.fillStatus == CylinderFillStatus.FULL) {
                return SivanPurchaseQrScanValidation(
                    qrCodeId = qrId,
                    accepted = false,
                    isDuplicate = true,
                    message = "Duplicate QR blocked: '$qrId' is already FULL inside Main Store stock.",
                    existingCylinder = existing
                )
            }
        }

        return SivanPurchaseQrScanValidation(
            qrCodeId = qrId,
            accepted = true,
            message = "QR '$qrId' verified for ${selectedBrand.displayName} • ${selectedSize.label} (Pending Store Receiving).",
            existingCylinder = existing
        )
    }

    suspend fun submitSivanPurchaseBatchAtomic(
        actor: UserAccountEntity,
        brand: SivanPurchaseBrand,
        cylinderSize: SivanCylinderSize,
        qrCodeIds: List<String>,
        vehicleId: Long? = null,
        vehicleName: String = "SIVAN",
        duplicateAttemptsCount: Int = 0,
        businessDate: String = todayDate(),
        notes: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet(),
        batchKey: String = generateRef("SIV-BATCH", businessDate)
    ): OperationResult {
        if (!canScanPurchase(actor, staffPermissions)) {
            return OperationResult.ValidationError("Access denied: SIVAN Purchase is exclusively available to Sivan's assigned account and Admin.")
        }
        val normalizedQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normalizedQrs.isEmpty()) {
            return OperationResult.ValidationError("Scan at least one cylinder QR code before submitting.")
        }
        if (normalizedQrs.map { it.uppercase(Locale.US) }.distinct().size != normalizedQrs.size) {
            return OperationResult.ValidationError("Duplicate QR codes detected in batch. Remove duplicates first.")
        }
        if (sivanDao.getBatchByKey(batchKey) != null) {
            return OperationResult.ValidationError("Duplicate SIVAN purchase batch blocked ($batchKey).")
        }

        val allProducts = productDao.getAllProductsOnce()
        val matchedProduct = resolveExistingLpgProduct(allProducts, brand, cylinderSize)
            ?: return OperationResult.ValidationError(
                "No active LPG ${cylinderSize.label} product found in catalog for ${brand.displayName}."
            )

        val seen = mutableSetOf<String>()
        for (qr in normalizedQrs) {
            val v = validateSivanPurchaseQr(
                rawQrCodeId = qr,
                selectedBrand = brand,
                selectedSize = cylinderSize,
                actor = actor,
                alreadyScannedQrIds = seen,
                staffPermissions = staffPermissions
            )
            if (!v.accepted) {
                return OperationResult.ValidationError(v.message)
            }
            seen.add(v.qrCodeId)
        }

        val resolvedVehicle = vehicleId?.let { vid -> vehicleDao.getVehicleById(vid) }
            ?: vehicleDao.getAllVehiclesOnce().firstOrNull { it.staffUserId == actor.id }
            ?: vehicleDao.getAllVehiclesOnce().firstOrNull { it.name.equals("SIVAN", ignoreCase = true) }
        val resolvedVehicleName = resolvedVehicle?.name ?: vehicleName.ifBlank { "SIVAN" }
        val now = System.currentTimeMillis()
        val purchaseRef = generateRef("SIV-PUR", businessDate)

        return try {
            val createdId = db.withTransaction {
                val batch = SivanPurchaseBatchEntity(
                    batchKey = batchKey,
                    purchaseReference = purchaseRef,
                    businessDate = businessDate,
                    timestampMs = now,
                    sivanStaffId = actor.id,
                    sivanStaffName = actor.displayName,
                    vehicleId = resolvedVehicle?.id,
                    vehicleName = resolvedVehicleName,
                    brandName = brand.displayName,
                    cylinderSize = cylinderSize.label,
                    productId = matchedProduct.id,
                    productName = matchedProduct.name,
                    scannedCount = normalizedQrs.size,
                    acceptedCount = 0,
                    duplicateCount = duplicateAttemptsCount.coerceAtLeast(0),
                    pendingCount = normalizedQrs.size,
                    missingCount = 0,
                    rejectedCount = 0,
                    distributedCount = 0,
                    qrSerialsCsv = normalizedQrs.joinToString(","),
                    status = SivanPurchaseStatus.PENDING_STORE_RECEIVING.name,
                    notes = notes.trim()
                )
                val insertedId = sivanDao.insertBatchIgnore(batch)
                if (insertedId <= 0L) {
                    throw IllegalStateException("Duplicate batch key ($batchKey).")
                }

                val items = normalizedQrs.map { qr ->
                    SivanPurchaseItemEntity(
                        batchKey = batchKey,
                        qrCodeId = qr,
                        brandName = brand.displayName,
                        cylinderSize = cylinderSize.label,
                        productId = matchedProduct.id,
                        productName = matchedProduct.name,
                        scanOutcome = SivanItemOutcome.PENDING_STORE_RECEIVING.name,
                        reason = "Scanned by ${actor.displayName} • Pending Store Receiving",
                        scannedAtMs = now
                    )
                }
                sivanDao.insertItemsIgnore(items)

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SIV_SUBMIT_${purchaseRef}_$now",
                        activeQrCodeId = normalizedQrs.first(),
                        eventType = "SIVAN_PURCHASE_PENDING_RECEIVING",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        details = "SIVAN Refill Purchase $purchaseRef submitted (${brand.displayName} ${cylinderSize.label} x${normalizedQrs.size}, Vehicle=$resolvedVehicleName). Pending Store Receiving — Main Store Stock unchanged.",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                notificationDao.insertIgnore(
                    AppNotificationEntity(
                        remoteId = "siv_pur_${purchaseRef}_$now",
                        targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                        category = NotificationCategory.STORE_APPROVAL.name,
                        title = "SIVAN Purchase Pending Receiving",
                        message = "$purchaseRef • ${brand.displayName} ${cylinderSize.label} x${normalizedQrs.size} from ${actor.displayName} ($resolvedVehicleName) awaiting physical Store confirmation.",
                        isUrgent = false,
                        createdAtMs = now
                    )
                )
                insertedId
            }
            OperationResult.Success(
                message = "$purchaseRef submitted (${brand.displayName} ${cylinderSize.label} x${normalizedQrs.size}) — Pending Store Receiving. Main Store Stock will update after physical Store confirmation.",
                createdId = createdId
            )
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Unable to submit SIVAN purchase batch.")
        }
    }

    suspend fun confirmSivanStoreReceivingAtomic(
        storeActor: UserAccountEntity,
        batchKey: String,
        confirmedQrIds: List<String>,
        missingQrIds: List<String> = emptyList(),
        rejectedQrIds: List<String> = emptyList(),
        rejectionNotes: String = "",
        businessDate: String = todayDate(),
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        if (!canConfirmStoreReceiving(storeActor.role, staffPermissions)) {
            return OperationResult.ValidationError("${storeActor.role.displayLabel} is not authorized to confirm Store Receiving.")
        }
        val batch = sivanDao.getBatchByKey(batchKey)
            ?: return OperationResult.ValidationError("SIVAN purchase batch '$batchKey' not found.")
        if (batch.parsedStatus != SivanPurchaseStatus.PENDING_STORE_RECEIVING) {
            return OperationResult.ValidationError(
                "Duplicate receiving confirmation blocked: ${batch.purchaseReference} was already confirmed (${batch.parsedStatus.label})."
            )
        }

        val items = sivanDao.getItemsForBatchOnce(batchKey)
        if (items.isEmpty()) {
            return OperationResult.ValidationError("No scanned QR items found in ${batch.purchaseReference}.")
        }

        val acceptedSet = confirmedQrIds.map { QrInventoryCoordinator.normalizeQrCodeId(it).uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
        val missingSet = missingQrIds.map { QrInventoryCoordinator.normalizeQrCodeId(it).uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
        val rejectedSet = rejectedQrIds.map { QrInventoryCoordinator.normalizeQrCodeId(it).uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()

        if ((acceptedSet intersect missingSet).isNotEmpty() ||
            (acceptedSet intersect rejectedSet).isNotEmpty() ||
            (missingSet intersect rejectedSet).isNotEmpty()
        ) {
            return OperationResult.ValidationError("A QR serial cannot be marked Accepted, Missing, and Rejected at the same time.")
        }

        val batchQrSet = items.map { it.qrCodeId.uppercase(Locale.US) }.toSet()
        val unknownInput = (acceptedSet + missingSet + rejectedSet) - batchQrSet
        if (unknownInput.isNotEmpty()) {
            return OperationResult.ValidationError("QR serial(s) not part of ${batch.purchaseReference}: ${unknownInput.joinToString(", ")}")
        }
        if (acceptedSet.isEmpty() && missingSet.isEmpty() && rejectedSet.isEmpty()) {
            return OperationResult.ValidationError("Confirm at least one cylinder (or mark missing/rejected) to finalize Store Receiving.")
        }

        val now = System.currentTimeMillis()
        val cleanNotes = rejectionNotes.trim()

        return try {
            val summary = db.withTransaction {
                val freshBatch = sivanDao.getBatchByKey(batchKey)
                    ?: throw IllegalStateException("Batch disappeared.")
                if (freshBatch.parsedStatus != SivanPurchaseStatus.PENDING_STORE_RECEIVING) {
                    throw IllegalStateException("Duplicate receiving confirmation blocked for ${freshBatch.purchaseReference}.")
                }

                val acceptedQrs = mutableListOf<String>()
                val missingQrs = mutableListOf<String>()
                val rejectedQrs = mutableListOf<String>()

                for (item in items) {
                    val key = item.qrCodeId.uppercase(Locale.US)
                    val newOutcome = when {
                        key in acceptedSet -> SivanItemOutcome.CONFIRMED_MAIN_STORE
                        key in rejectedSet -> SivanItemOutcome.REJECTED
                        key in missingSet -> SivanItemOutcome.MISSING
                        else -> SivanItemOutcome.MISSING
                    }
                    when (newOutcome) {
                        SivanItemOutcome.CONFIRMED_MAIN_STORE -> acceptedQrs.add(item.qrCodeId)
                        SivanItemOutcome.MISSING -> missingQrs.add(item.qrCodeId)
                        SivanItemOutcome.REJECTED -> rejectedQrs.add(item.qrCodeId)
                        else -> Unit
                    }
                    sivanDao.updateItem(
                        item.copy(
                            scanOutcome = newOutcome.name,
                            reason = when (newOutcome) {
                                SivanItemOutcome.CONFIRMED_MAIN_STORE -> "Physical receipt confirmed by ${storeActor.displayName}"
                                SivanItemOutcome.MISSING -> cleanNotes.ifBlank { "Missing at physical Store Receiving" }
                                SivanItemOutcome.REJECTED -> cleanNotes.ifBlank { "Rejected at physical Store Receiving" }
                                else -> item.reason
                            },
                            confirmedAtMs = now
                        )
                    )
                }

                var linkedTxId: Long? = null
                if (acceptedQrs.isNotEmpty()) {
                    linkedTxId = txDao.insert(
                        StockTransactionEntity(
                            businessDate = businessDate,
                            timestamp = now,
                            type = TransactionType.STORE_PURCHASE_FULL,
                            productId = freshBatch.productId,
                            vehicleId = null,
                            staffId = storeActor.id,
                            staffName = storeActor.displayName,
                            quantity = acceptedQrs.size,
                            purchaseCompanyName = freshBatch.brandName,
                            notes = "SIVAN Purchase Confirmed (${freshBatch.purchaseReference}) • ${freshBatch.brandName} ${freshBatch.cylinderSize} • Driver: ${freshBatch.sivanStaffName} (${freshBatch.vehicleName}) • QRs: ${acceptedQrs.joinToString(",")}",
                            operatingMode = StockCalculator.LEDGER_MODE_QR
                        )
                    )

                    for (qr in acceptedQrs) {
                        val existing = cylinderDao.getByQrCodeId(qr)
                        val beforeStatus = if (existing != null) "${existing.fillStatus.name}@${existing.locationType.name}" else "NEW@SIVAN_VEHICLE"
                        val prevLoc = existing?.vehicleName?.ifBlank { existing.locationType.name } ?: freshBatch.vehicleName
                        val prevFill = existing?.fillStatus?.name ?: "EMPTY"

                        val updatedEntity = if (existing != null) {
                            existing.copy(
                                companyName = freshBatch.brandName,
                                productId = freshBatch.productId,
                                productName = freshBatch.productName,
                                cylinderSize = freshBatch.cylinderSize,
                                gasCategory = ProductCategory.COOKING_GAS,
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.MAIN_STORE,
                                vehicleId = null,
                                vehicleName = "",
                                customerName = "",
                                supplierName = freshBatch.brandName,
                                isPendingEmptyReturn = false,
                                isActive = true,
                                updatedAtMs = now,
                                lastOperationSummary = "SIVAN Purchase Confirmed (${freshBatch.purchaseReference})",
                                responsibleStaffId = storeActor.id,
                                responsibleStaffName = storeActor.displayName,
                                lastTransactionRef = freshBatch.purchaseReference,
                                lifecycleStatus = "IN_MAIN_STORE_FULL"
                            )
                        } else {
                            CylinderQrEntity(
                                qrCodeId = qr,
                                companyName = freshBatch.brandName,
                                productId = freshBatch.productId,
                                productName = freshBatch.productName,
                                cylinderSize = freshBatch.cylinderSize,
                                gasCategory = ProductCategory.COOKING_GAS,
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.MAIN_STORE,
                                supplierName = freshBatch.brandName,
                                isActive = true,
                                createdAtMs = now,
                                updatedAtMs = now,
                                lastOperationSummary = "SIVAN Purchase Confirmed (${freshBatch.purchaseReference})",
                                physicalSerialNumber = qr,
                                responsibleStaffId = storeActor.id,
                                responsibleStaffName = storeActor.displayName,
                                lastTransactionRef = freshBatch.purchaseReference,
                                lifecycleStatus = "IN_MAIN_STORE_FULL"
                            )
                        }
                        if (existing != null) {
                            cylinderDao.update(updatedEntity)
                        } else {
                            cylinderDao.insert(updatedEntity)
                        }

                        scanLogDao.insert(
                            CylinderQrScanLogEntity(
                                scanSessionKey = "SIV_RCV_${freshBatch.purchaseReference}_${qr}_$now",
                                qrCodeId = qr,
                                operationCode = "SIVAN_PURCHASE_CONFIRMED",
                                operationTitle = "SIVAN Purchase Store Receiving",
                                role = storeActor.role,
                                actorId = storeActor.id,
                                actorName = storeActor.displayName,
                                businessDate = businessDate,
                                timestampMs = now,
                                productId = freshBatch.productId,
                                productName = freshBatch.productName,
                                beforeStatus = beforeStatus,
                                afterStatus = "FULL@MAIN_STORE",
                                stockMovementSummary = "${freshBatch.brandName} ${freshBatch.cylinderSize} -> Main Store Full +1 (${freshBatch.purchaseReference})",
                                linkedTransactionId = linkedTxId,
                                counterpartyName = "${freshBatch.sivanStaffName} (${freshBatch.vehicleName})",
                                notes = "Confirmed by ${storeActor.displayName}"
                            )
                        )

                        db.antiTheftDao().appendAuditLog(
                            PermanentCylinderAuditEntity(
                                auditKey = "AUD_SIV_RCV_${freshBatch.purchaseReference}_${qr}_${UUID.randomUUID().toString().take(5)}",
                                transactionRef = freshBatch.purchaseReference,
                                operationType = "SIVAN_PURCHASE_CONFIRMED",
                                qrCodeId = qr,
                                productId = freshBatch.productId,
                                productName = freshBatch.productName,
                                brandName = freshBatch.brandName,
                                staffId = storeActor.id,
                                staffName = storeActor.displayName,
                                previousLocation = prevLoc,
                                newLocation = "MAIN_STORE",
                                previousStatus = prevFill,
                                newStatus = "FULL",
                                vehicleId = freshBatch.vehicleId,
                                vehicleName = freshBatch.vehicleName,
                                customerName = "",
                                businessDate = businessDate,
                                timestampMs = now
                            )
                        )
                    }
                }

                val newStatus = if (missingQrs.isEmpty() && rejectedQrs.isEmpty()) {
                    SivanPurchaseStatus.CONFIRMED_STORE_RECEIVING
                } else {
                    SivanPurchaseStatus.PARTIALLY_CONFIRMED
                }

                sivanDao.updateBatch(
                    freshBatch.copy(
                        acceptedCount = acceptedQrs.size,
                        pendingCount = 0,
                        missingCount = missingQrs.size,
                        rejectedCount = rejectedQrs.size,
                        acceptedQrSerialsCsv = acceptedQrs.joinToString(","),
                        missingQrSerialsCsv = missingQrs.joinToString(","),
                        rejectedQrSerialsCsv = rejectedQrs.joinToString(","),
                        status = newStatus.name,
                        receivedByUserId = storeActor.id,
                        receivedByUserName = storeActor.displayName,
                        receivedAtMs = now,
                        linkedPurchaseTxId = linkedTxId,
                        notes = if (cleanNotes.isNotBlank()) {
                            listOf(freshBatch.notes, "Store Receiving: $cleanNotes").filter { it.isNotBlank() }.joinToString(" | ")
                        } else freshBatch.notes
                    )
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SIV_RCV_CONFIRM_${freshBatch.purchaseReference}_$now",
                        activeQrCodeId = acceptedQrs.firstOrNull() ?: freshBatch.qrSerialList.firstOrNull().orEmpty(),
                        eventType = "SIVAN_PURCHASE_STORE_CONFIRMED",
                        actorId = storeActor.id,
                        actorName = storeActor.displayName,
                        actorRole = storeActor.role.name,
                        details = "Store Receiving confirmed for ${freshBatch.purchaseReference}: Accepted=${acceptedQrs.size} (Main Store Full +${acceptedQrs.size}), Missing=${missingQrs.size}, Rejected=${rejectedQrs.size}.",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                "Store Receiving confirmed (${freshBatch.purchaseReference}): ${acceptedQrs.size} added to Main Store Full Stock, ${missingQrs.size} missing, ${rejectedQrs.size} rejected."
            }
            OperationResult.Success(summary)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Store Receiving confirmation failed.")
        }
    }

    suspend fun verifySivanPurchaseByAdminAtomic(
        admin: UserAccountEntity,
        batchKey: String,
        verificationNotes: String = "",
        businessDate: String = todayDate()
    ): OperationResult {
        if (!canAdminVerifyOrDistribute(admin.role)) {
            return OperationResult.ValidationError("Only Admin can verify SIVAN Purchase batches.")
        }
        val batch = sivanDao.getBatchByKey(batchKey)
            ?: return OperationResult.ValidationError("SIVAN Purchase batch not found.")
        if (batch.parsedStatus == SivanPurchaseStatus.PENDING_STORE_RECEIVING) {
            return OperationResult.ValidationError("Confirm physical Store Receiving before Admin Verification.")
        }
        if (batch.parsedStatus == SivanPurchaseStatus.ADMIN_VERIFIED) {
            return OperationResult.ValidationError("${batch.purchaseReference} is already verified by Admin (${batch.adminVerifiedByName}).")
        }

        val now = System.currentTimeMillis()
        return try {
            db.withTransaction {
                sivanDao.updateBatch(
                    batch.copy(
                        status = SivanPurchaseStatus.ADMIN_VERIFIED.name,
                        adminVerifiedById = admin.id,
                        adminVerifiedByName = admin.displayName,
                        adminVerifiedAtMs = now,
                        notes = if (verificationNotes.isNotBlank()) {
                            listOf(batch.notes, "Admin Verify: ${verificationNotes.trim()}").filter { it.isNotBlank() }.joinToString(" | ")
                        } else batch.notes
                    )
                )
                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SIV_ADMIN_VER_${batch.purchaseReference}_$now",
                        activeQrCodeId = batch.acceptedQrSerialList.firstOrNull() ?: batch.purchaseReference,
                        eventType = "SIVAN_PURCHASE_ADMIN_VERIFIED",
                        actorId = admin.id,
                        actorName = admin.displayName,
                        actorRole = admin.role.name,
                        details = "Admin ${admin.displayName} verified ${batch.purchaseReference} (${batch.brandName} ${batch.cylinderSize}, Accepted=${batch.acceptedCount}, Missing=${batch.missingCount}, Rejected=${batch.rejectedCount}).",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
            }
            OperationResult.Success("${batch.purchaseReference} marked Admin Verified by ${admin.displayName}.")
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Admin verification failed.")
        }
    }

    suspend fun distributeSivanStockToStaffAtomic(
        admin: UserAccountEntity,
        batchKey: String,
        targetVehicleId: Long,
        qrCodeIds: List<String>,
        businessDate: String = todayDate(),
        notes: String = ""
    ): OperationResult {
        if (!canAdminVerifyOrDistribute(admin.role)) {
            return OperationResult.ValidationError("Only Admin can distribute Main Store stock to Staff members.")
        }
        val batch = sivanDao.getBatchByKey(batchKey)
            ?: return OperationResult.ValidationError("SIVAN purchase batch not found.")
        if (batch.parsedStatus == SivanPurchaseStatus.PENDING_STORE_RECEIVING) {
            return OperationResult.ValidationError("Cannot distribute before Store Receiving confirmation.")
        }
        val normQrs = qrCodeIds.map { QrInventoryCoordinator.normalizeQrCodeId(it) }.filter { it.isNotBlank() }
        if (normQrs.isEmpty()) {
            return OperationResult.ValidationError("Select at least one confirmed cylinder QR to distribute.")
        }
        if (normQrs.map { it.uppercase(Locale.US) }.distinct().size != normQrs.size) {
            return OperationResult.ValidationError("Duplicate QR blocked in Staff distribution.")
        }
        val targetVehicle = vehicleDao.getVehicleById(targetVehicleId)
            ?: return OperationResult.ValidationError("Target Staff vehicle not found.")
        val targetStaff = userDao.getUserById(targetVehicle.staffUserId)
        val targetStaffName = targetStaff?.displayName ?: targetVehicle.name

        val now = System.currentTimeMillis()
        val distKey = generateRef("SIV-DIST", businessDate)

        return try {
            val resultMsg = db.withTransaction {
                val freshBatch = sivanDao.getBatchByKey(batchKey)
                    ?: throw IllegalStateException("Batch not found.")
                val items = sivanDao.getItemsForBatchOnce(batchKey)
                val availableByQr = items
                    .filter { it.parsedOutcome == SivanItemOutcome.CONFIRMED_MAIN_STORE }
                    .associateBy { it.qrCodeId.uppercase(Locale.US) }

                val toDistribute = mutableListOf<SivanPurchaseItemEntity>()
                for (qr in normQrs) {
                    val item = availableByQr[qr.uppercase(Locale.US)]
                        ?: throw IllegalStateException("QR '$qr' is not available in Main Store from ${freshBatch.purchaseReference} (already distributed, missing, or rejected).")
                    toDistribute.add(item)
                }

                // Prevent negative Main Store Full stock using existing StockCalculator (QR ledger only)
                val openings = openingDao.getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val allTxs = txDao.getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
                val (storeFullBefore, _) = StockCalculator.currentStoreBalance(freshBatch.productId, openings, allTxs)
                if (storeFullBefore < toDistribute.size) {
                    throw IllegalStateException(
                        "Insufficient Main Store Full stock for ${freshBatch.productName} (Available: $storeFullBefore, Requested: ${toDistribute.size})."
                    )
                }

                // Reuse EXISTING stock transfer workflow (VEHICLE_FULL_RECEIVED: Store Full -N, Vehicle Full +N)
                val transferTxId = txDao.insert(
                    StockTransactionEntity(
                        businessDate = businessDate,
                        timestamp = now,
                        type = TransactionType.VEHICLE_FULL_RECEIVED,
                        productId = freshBatch.productId,
                        vehicleId = targetVehicle.id,
                        vehicleName = targetVehicle.name,
                        staffId = admin.id,
                        staffName = admin.displayName,
                        quantity = toDistribute.size,
                        notes = "SIVAN Distribution (${freshBatch.purchaseReference}) -> $targetStaffName (${targetVehicle.name}) • ${freshBatch.brandName} ${freshBatch.cylinderSize} • QRs: ${normQrs.joinToString(",")}",
                        operatingMode = StockCalculator.LEDGER_MODE_QR
                    )
                )

                for (item in toDistribute) {
                    sivanDao.updateItem(
                        item.copy(
                            scanOutcome = SivanItemOutcome.DISTRIBUTED_TO_STAFF.name,
                            distributedToVehicleId = targetVehicle.id,
                            distributedToStaffName = targetStaffName,
                            distributedAtMs = now,
                            linkedDistributionTxId = transferTxId
                        )
                    )

                    val existingCyl = cylinderDao.getByQrCodeId(item.qrCodeId)
                    if (existingCyl != null) {
                        cylinderDao.update(
                            existingCyl.copy(
                                fillStatus = CylinderFillStatus.FULL,
                                locationType = CylinderLocationType.VEHICLE,
                                vehicleId = targetVehicle.id,
                                vehicleName = targetVehicle.name,
                                updatedAtMs = now,
                                lastOperationSummary = "SIVAN Main Store Distribution -> $targetStaffName (${targetVehicle.name})",
                                responsibleStaffId = targetStaff?.id ?: admin.id,
                                responsibleStaffName = targetStaffName,
                                lastTransactionRef = distKey,
                                lifecycleStatus = "AVAILABLE_FULL"
                            )
                        )
                    }

                    scanLogDao.insert(
                        CylinderQrScanLogEntity(
                            scanSessionKey = "SIV_DIST_${distKey}_${item.qrCodeId}_$now",
                            qrCodeId = item.qrCodeId,
                            operationCode = "SIVAN_STORE_TO_STAFF_DIST",
                            operationTitle = "SIVAN Main Store -> Staff Distribution",
                            role = admin.role,
                            actorId = admin.id,
                            actorName = admin.displayName,
                            businessDate = businessDate,
                            timestampMs = now,
                            productId = freshBatch.productId,
                            productName = freshBatch.productName,
                            beforeStatus = "FULL@MAIN_STORE",
                            afterStatus = "FULL@VEHICLE:${targetVehicle.name}",
                            stockMovementSummary = "Main Store Full -1 -> $targetStaffName (${targetVehicle.name}) Full +1 ($distKey)",
                            linkedTransactionId = transferTxId,
                            counterpartyName = targetStaffName,
                            notes = notes.trim()
                        )
                    )

                    db.antiTheftDao().appendAuditLog(
                        PermanentCylinderAuditEntity(
                            auditKey = "AUD_SIV_DIST_${distKey}_${item.qrCodeId}_${UUID.randomUUID().toString().take(5)}",
                            transactionRef = distKey,
                            operationType = "SIVAN_STORE_TO_STAFF_DIST",
                            qrCodeId = item.qrCodeId,
                            productId = freshBatch.productId,
                            productName = freshBatch.productName,
                            brandName = freshBatch.brandName,
                            staffId = targetStaff?.id ?: admin.id,
                            staffName = targetStaffName,
                            previousLocation = "MAIN_STORE",
                            newLocation = targetVehicle.name,
                            previousStatus = "FULL",
                            newStatus = "FULL",
                            vehicleId = targetVehicle.id,
                            vehicleName = targetVehicle.name,
                            customerName = "",
                            businessDate = businessDate,
                            timestampMs = now
                        )
                    )
                }

                sivanDao.insertDistributionIgnore(
                    SivanDistributionRecordEntity(
                        distributionKey = distKey,
                        batchKey = freshBatch.batchKey,
                        purchaseReference = freshBatch.purchaseReference,
                        businessDate = businessDate,
                        timestampMs = now,
                        brandName = freshBatch.brandName,
                        cylinderSize = freshBatch.cylinderSize,
                        productId = freshBatch.productId,
                        productName = freshBatch.productName,
                        targetStaffUserId = targetStaff?.id,
                        targetStaffName = targetStaffName,
                        targetVehicleId = targetVehicle.id,
                        targetVehicleName = targetVehicle.name,
                        quantity = toDistribute.size,
                        qrSerialsCsv = toDistribute.joinToString(",") { it.qrCodeId },
                        adminUserId = admin.id,
                        adminUserName = admin.displayName,
                        linkedTransferTxId = transferTxId,
                        notes = notes.trim()
                    )
                )

                sivanDao.updateBatch(
                    freshBatch.copy(
                        distributedCount = freshBatch.distributedCount + toDistribute.size
                    )
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "SIV_DIST_EVT_${distKey}_$now",
                        activeQrCodeId = toDistribute.first().qrCodeId,
                        eventType = "SIVAN_MAIN_STORE_DISTRIBUTED_TO_STAFF",
                        actorId = admin.id,
                        actorName = admin.displayName,
                        actorRole = admin.role.name,
                        details = "Distributed ${toDistribute.size} x ${freshBatch.brandName} ${freshBatch.cylinderSize} from Main Store (${freshBatch.purchaseReference}) -> $targetStaffName (${targetVehicle.name}).",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                "Distributed ${toDistribute.size} x ${freshBatch.brandName} ${freshBatch.cylinderSize} to $targetStaffName (${targetVehicle.name}). Main Store & Staff Vehicle stock updated."
            }
            OperationResult.Success(resultMsg)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Staff distribution failed.")
        }
    }
}
