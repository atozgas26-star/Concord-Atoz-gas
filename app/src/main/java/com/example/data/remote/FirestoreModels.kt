package com.example.data.remote

import androidx.annotation.Keep
import com.example.auth.AdminCredentialCrypto
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.ProductCategory
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.STAFF.name,
    val activeWorkspaceId: String = "",
    val linkedStaffUsername: String = "",
    val linkedStaffRole: String = "",
    val autoDriveBackupEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudWorkspaceInvite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val ownerUid: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudWorkspace(
    @DocumentId val id: String = "",
    val companyName: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val activeInviteCode: String = "",
    val lastJoinInviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudStaffAccount(
    @DocumentId val id: String = "",
    val localId: Long = 0L,
    val username: String = "",
    val displayName: String = "",
    val role: String = UserRole.STAFF.name,
    val pin: String = "",
    val pinHash: String = "",
    val active: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun matchesPin(inputPin: String): Boolean {
        if (pinHash.isNotBlank()) {
            return AdminCredentialCrypto.verifyPassword(inputPin, pinHash)
        }
        return pin.isNotBlank() && pin == inputPin
    }

    fun resolvedPinHash(): String = when {
        pinHash.isNotBlank() -> pinHash
        pin.isNotBlank() -> AdminCredentialCrypto.hashPassword(pin)
        else -> ""
    }

    fun toEntity(): UserAccountEntity = UserAccountEntity(
        id = localId,
        username = username,
        displayName = displayName,
        role = UserRole.entries.firstOrNull { it.name == role } ?: UserRole.STAFF,
        pin = "",
        pinHash = resolvedPinHash(),
        isActive = active
    )

    companion object {
        fun toCreateMap(
            entity: UserAccountEntity,
            memberUids: List<String>,
            uid: String
        ): Map<String, Any> {
            val safeHash = entity.pinHash.ifBlank {
                if (entity.pin.isNotBlank()) AdminCredentialCrypto.hashPassword(entity.pin) else ""
            }
            return mapOf(
                "localId" to entity.id,
                "username" to entity.username,
                "displayName" to entity.displayName,
                "role" to entity.role.name,
                "pin" to "",
                "pinHash" to safeHash,
                "active" to entity.isActive,
                "memberUids" to memberUids,
                "updatedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudVehicle(
    @DocumentId val id: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val staffUserId: Long = 0L,
    val active: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): VehicleEntity = VehicleEntity(
        id = localId,
        name = name,
        staffUserId = staffUserId,
        isActive = active
    )

    companion object {
        fun toCreateMap(
            entity: VehicleEntity,
            memberUids: List<String>,
            uid: String
        ): Map<String, Any> = mapOf(
            "localId" to entity.id,
            "name" to entity.name,
            "staffUserId" to entity.staffUserId,
            "active" to entity.isActive,
            "memberUids" to memberUids,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudProductCategory(
    @DocumentId val id: String = "",
    val localId: Long = 0L,
    val code: String = "",
    val name: String = "",
    val description: String = "",
    val iconKey: String = "GAS_CYLINDER",
    val categoryType: String = "INDUSTRIAL_REGULAR",
    val legacyEnum: String = ProductCategory.INDUSTRIAL_GAS.name,
    val sortOrder: Int = 10,
    val active: Boolean = true,
    val systemDefault: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): ProductCategoryEntity = ProductCategoryEntity(
        id = localId,
        code = code,
        name = name,
        description = description,
        iconKey = iconKey,
        categoryType = categoryType,
        legacyEnum = ProductCategory.entries.firstOrNull { it.name == legacyEnum } ?: ProductCategory.INDUSTRIAL_GAS,
        sortOrder = sortOrder,
        isActive = active,
        isSystemDefault = systemDefault
    )

    companion object {
        fun toCreateMap(
            entity: ProductCategoryEntity,
            memberUids: List<String>,
            uid: String
        ): Map<String, Any> = mapOf(
            "localId" to entity.id,
            "code" to entity.code.take(64),
            "name" to entity.name.take(100),
            "description" to entity.description.take(240),
            "iconKey" to entity.iconKey.take(40),
            "categoryType" to entity.categoryType.take(40),
            "legacyEnum" to entity.legacyEnum.name,
            "sortOrder" to entity.sortOrder,
            "active" to entity.isActive,
            "systemDefault" to entity.isSystemDefault,
            "memberUids" to memberUids,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudProduct(
    @DocumentId val id: String = "",
    val localId: Long = 0L,
    val category: String = ProductCategory.INDUSTRIAL_GAS.name,
    val categoryId: Long = 0L,
    val name: String = "",
    val sortOrder: Int = 0,
    val active: Boolean = true,
    val cylinderSizeKg: String = "",
    val unit: String = "Cylinder",
    val unitType: String = com.example.data.model.ProductUnitType.CYLINDER.name,
    val description: String = "",
    val iconKey: String = "CYLINDER",
    val memberUids: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): ProductEntity {
        val parsedCat = ProductCategory.entries.firstOrNull { it.name == category } ?: ProductCategory.INDUSTRIAL_GAS
        val parsedUnitType = com.example.data.model.ProductUnitType.fromRaw(unitType.ifBlank { unit })
        return ProductEntity(
            id = localId,
            category = parsedCat,
            categoryId = if (categoryId > 0L) categoryId else parsedCat.defaultCategoryId,
            name = name,
            sortOrder = sortOrder,
            isActive = active,
            cylinderSizeKg = cylinderSizeKg,
            unit = unit.ifBlank { parsedUnitType.shortUnit },
            description = description,
            iconKey = iconKey.ifBlank { "CYLINDER" },
            unitType = parsedUnitType
        )
    }

    companion object {
        fun toCreateMap(
            entity: ProductEntity,
            memberUids: List<String>,
            uid: String
        ): Map<String, Any> = mapOf(
            "localId" to entity.id,
            "category" to entity.category.name,
            "categoryId" to entity.categoryId,
            "name" to entity.name,
            "sortOrder" to entity.sortOrder,
            "active" to entity.isActive,
            "cylinderSizeKg" to entity.cylinderSizeKg.take(40),
            "unit" to entity.unit.take(30),
            "unitType" to entity.unitType.name,
            "description" to entity.description.take(240),
            "iconKey" to entity.iconKey.take(40),
            "memberUids" to memberUids,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudOpeningStock(
    @DocumentId val id: String = "",
    val scope: String = "STORE",
    val vehicleId: Long = 0L,
    val productId: Long = 0L,
    val openingFull: Int = 0,
    val openingEmpty: Int = 0,
    val updatedBy: String = "System",
    val memberUids: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingLocalId: Long = 0L): OpeningStockEntity = OpeningStockEntity(
        id = existingLocalId,
        scope = scope,
        vehicleId = vehicleId,
        productId = productId,
        openingFull = openingFull,
        openingEmpty = openingEmpty,
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedBy = updatedBy
    )

    companion object {
        fun docIdFor(scope: String, vehicleId: Long, productId: Long): String =
            "open_${scope}_${vehicleId}_$productId"

        fun toCreateMap(
            entity: OpeningStockEntity,
            memberUids: List<String>,
            uid: String
        ): Map<String, Any> = mapOf(
            "scope" to entity.scope,
            "vehicleId" to entity.vehicleId,
            "productId" to entity.productId,
            "openingFull" to entity.openingFull,
            "openingEmpty" to entity.openingEmpty,
            "updatedBy" to entity.updatedBy,
            "memberUids" to memberUids,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudStockTransaction(
    @DocumentId val id: String = "",
    val clientTxId: String = "",
    val businessDate: String = "",
    val clientTimestampMs: Long = 0L,
    val type: String = TransactionType.VEHICLE_CUSTOMER_SALE.name,
    val productId: Long = 0L,
    val vehicleId: Long? = null,
    val vehicleName: String? = null,
    val staffId: Long = 0L,
    val staffName: String = "",
    val quantity: Int = 0,
    val purchaseCompanyName: String = "",
    val customerName: String = "",
    val notes: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): StockTransactionEntity? {
        val parsedType = TransactionType.entries.firstOrNull { it.name == type } ?: return null
        val slug = clientTxId.ifBlank { id }
        if (slug.isBlank()) return null
        return StockTransactionEntity(
            id = 0L,
            businessDate = businessDate,
            timestamp = clientTimestampMs.takeIf { it > 0L } ?: (createdAt?.toDate()?.time ?: System.currentTimeMillis()),
            type = parsedType,
            productId = productId,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            staffId = staffId,
            staffName = staffName,
            quantity = quantity,
            purchaseCompanyName = purchaseCompanyName,
            customerName = customerName,
            notes = notes,
            remoteId = slug
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun toCreateMap(
            entity: StockTransactionEntity,
            remoteTxId: String,
            memberUids: List<String>,
            uid: String
        ): Map<String, Any> = mapOf(
            "clientTxId" to remoteTxId,
            "businessDate" to entity.businessDate,
            "clientTimestampMs" to entity.timestamp,
            "type" to entity.type.name,
            "productId" to entity.productId,
            "vehicleId" to entity.vehicleId,
            "vehicleName" to entity.vehicleName,
            "staffId" to entity.staffId,
            "staffName" to entity.staffName,
            "quantity" to entity.quantity,
            "purchaseCompanyName" to entity.purchaseCompanyName.takeIf { it.isNotBlank() },
            "customerName" to entity.customerName.takeIf { it.isNotBlank() },
            "notes" to entity.notes,
            "createdByUid" to uid,
            "memberUids" to memberUids,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CloudAdminSettings(
    @DocumentId val id: String = "",
    val settingId: String = "drive_backup",
    val autoDriveBackupEnabled: Boolean = false,
    val lastDriveBackupAtMs: Long = 0L,
    val lastDriveFileId: String = "",
    val lastDriveBackupStatus: String = "",
    val driveAccountEmail: String = "",
    val themePreset: String = "",
    val autoLogoutMode: String = "",
    val adminLoginUsername: String = "",
    val adminPasswordHash: String = "",
    val adminRecoveryEmail: String = "",
    val adminPinHash: String = "",
    val adminPinUpdatedAtMs: Long = 0L,
    val ownerViewPasswordHash: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAdminReportSnapshot(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val reportType: String = "",
    val reportTitle: String = "",
    val subtitle: String = "",
    val businessDate: String = "",
    val yearMonth: String = "",
    val generatedBy: String = "",
    val rowCount: Int = 0,
    val summaryTotals: String = "",
    val driveFileId: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudStaffLoginEvent(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleName: String = "",
    val loginTimestampMs: Long = 0L,
    val loginByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudStaffAttendance(
    @DocumentId val id: String = "",
    val attendanceId: String = "",
    val businessDate: String = "",
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleName: String = "",
    val dutyStartMs: Long = 0L,
    val lunchOutMs: Long = 0L,
    val lunchInMs: Long = 0L,
    val dutyCloseMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val updatedByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.StaffAttendanceEntity =
        com.example.data.local.StaffAttendanceEntity(
            id = existingId,
            remoteId = attendanceId.ifBlank { id },
            businessDate = businessDate,
            staffId = staffId,
            staffName = staffName,
            vehicleName = vehicleName,
            dutyStartMs = dutyStartMs,
            lunchOutMs = lunchOutMs,
            lunchInMs = lunchInMs,
            dutyCloseMs = dutyCloseMs,
            updatedAtMs = updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
}

@Keep
@IgnoreExtraProperties
data class CloudPendingStoreTransfer(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val businessDate: String = "",
    val direction: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val productCategory: String = "",
    val quantity: Int = 0,
    val staffId: Long = 0L,
    val staffName: String = "",
    val notes: String = "",
    val status: String = "PENDING",
    val requestedAtMs: Long = 0L,
    val reviewedAtMs: Long = 0L,
    val reviewedBy: String = "",
    val reviewNotes: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.PendingStoreTransferEntity =
        com.example.data.local.PendingStoreTransferEntity(
            id = existingId,
            remoteId = requestId.ifBlank { id },
            businessDate = businessDate,
            direction = direction,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            productId = productId,
            productName = productName,
            productCategory = productCategory,
            quantity = quantity,
            staffId = staffId,
            staffName = staffName,
            notes = notes,
            status = status,
            requestedAtMs = requestedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            reviewedAtMs = reviewedAtMs,
            reviewedBy = reviewedBy,
            reviewNotes = reviewNotes
        )
}

@Keep
@IgnoreExtraProperties
data class CloudAppNotification(
    @DocumentId val id: String = "",
    val notifId: String = "",
    val targetScope: String = "ALL",
    val targetStaffId: Long = 0L,
    val category: String = "INFO",
    val title: String = "",
    val message: String = "",
    val isUrgent: Boolean = false,
    val createdAtMs: Long = 0L,
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L, existingRead: Boolean = false): com.example.data.local.AppNotificationEntity =
        com.example.data.local.AppNotificationEntity(
            id = existingId,
            remoteId = notifId.ifBlank { id },
            targetScope = targetScope,
            targetStaffId = targetStaffId,
            category = category,
            title = title,
            message = message,
            isUrgent = isUrgent,
            isRead = existingRead,
            createdAtMs = createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
}

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
    @DocumentId val id: String = "",
    val messageId: String = "",
    val channel: String = "TEAM_CHAT",
    val senderId: Long = 0L,
    val senderName: String = "",
    val senderRole: String = "STAFF",
    val message: String = "",
    val isImportant: Boolean = false,
    val createdAtMs: Long = 0L,
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toEntity(): com.example.data.local.ChatMessageEntity =
        com.example.data.local.ChatMessageEntity(
            id = 0L,
            remoteId = messageId.ifBlank { id },
            channel = channel,
            senderId = senderId,
            senderName = senderName,
            senderRole = senderRole,
            message = message,
            isImportant = isImportant,
            createdAtMs = createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
}

@Keep
@IgnoreExtraProperties
data class CloudTypingStatus(
    @DocumentId val id: String = "",
    val typingId: String = "",
    val channel: String = "TEAM_CHAT",
    val senderName: String = "",
    val senderRole: String = "STAFF",
    val isTyping: Boolean = false,
    val updatedAtMs: Long = 0L,
    val updatedByUid: String = ""
)

@Keep
@IgnoreExtraProperties
data class CloudStaffQrBatch(
    @DocumentId val id: String = "",
    val batchKey: String = "",
    val businessDate: String = "",
    val timestampMs: Long = 0L,
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val targetVehicleId: Long? = null,
    val targetVehicleName: String = "",
    val operationType: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val lpgReturnCompany: String = "",
    val notes: String = "",
    val itemsJson: String = "[]",
    val itemsSummary: String = "",
    val totalProducts: Int = 0,
    val totalQuantity: Int = 0,
    val discrepancySummary: String = "",
    val hasDiscrepancy: Boolean = false,
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.StaffQrBatchEntryEntity {
        val key = batchKey.ifBlank { id }
        val opName = com.example.data.local.StaffQrOperationType.fromNameOrNull(operationType)?.name
            ?: com.example.data.local.StaffQrOperationType.CUSTOMER_DELIVERY.name
        return com.example.data.local.StaffQrBatchEntryEntity(
            id = existingId,
            batchKey = key,
            businessDate = businessDate,
            timestampMs = timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            operationType = opName,
            staffId = staffId,
            staffName = staffName,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            targetVehicleId = targetVehicleId,
            targetVehicleName = targetVehicleName,
            customerName = customerName,
            customerPhone = customerPhone,
            lpgReturnCompany = lpgReturnCompany,
            totalProducts = totalProducts,
            totalQuantity = totalQuantity,
            itemsSummary = itemsSummary,
            itemsJson = itemsJson,
            discrepancySummary = discrepancySummary,
            hasDiscrepancy = hasDiscrepancy,
            notes = notes,
            syncStatus = com.example.data.local.StaffQrBatchSyncStatus.SYNCED.name,
            syncError = "",
            remoteId = key
        )
    }

    companion object {
        fun toCreateMap(
            entry: com.example.data.local.StaffQrBatchEntryEntity,
            members: List<String>,
            uid: String
        ): Map<String, Any?> = mapOf(
            "batchKey" to entry.batchKey,
            "businessDate" to entry.businessDate,
            "timestampMs" to entry.timestampMs,
            "staffId" to entry.staffId,
            "staffName" to entry.staffName,
            "vehicleId" to entry.vehicleId,
            "vehicleName" to entry.vehicleName,
            "targetVehicleId" to entry.targetVehicleId,
            "targetVehicleName" to entry.targetVehicleName,
            "operationType" to entry.operationType,
            "customerName" to entry.customerName,
            "customerPhone" to entry.customerPhone,
            "lpgReturnCompany" to entry.lpgReturnCompany,
            "notes" to entry.notes,
            "itemsJson" to entry.itemsJson,
            "itemsSummary" to entry.itemsSummary,
            "totalProducts" to entry.totalProducts,
            "totalQuantity" to entry.totalQuantity,
            "discrepancySummary" to entry.discrepancySummary,
            "hasDiscrepancy" to entry.hasDiscrepancy,
            "createdByUid" to uid,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudVehicleQrTransfer(
    @DocumentId val id: String = "",
    val transferKey: String = "",
    val referenceNumber: String = "",
    val businessDate: String = "",
    val timestampMs: Long = 0L,
    val fromVehicleId: Long = 0L,
    val fromVehicleName: String = "",
    val toVehicleId: Long = 0L,
    val toVehicleName: String = "",
    val staffId: Long = 0L,
    val staffName: String = "",
    val staffRole: String = "STAFF",
    val entryMode: String = "QR_SCAN",
    val totalProducts: Int = 0,
    val totalFromFullSent: Int = 0,
    val totalFromEmptyReceived: Int = 0,
    val totalToFullReceived: Int = 0,
    val totalToEmptySent: Int = 0,
    val scannedQrCount: Int = 0,
    val summaryText: String = "",
    val itemsJson: String = "[]",
    val hasVariance: Boolean = false,
    val varianceSummary: String = "",
    val usedAdminOverride: Boolean = false,
    val overrideReason: String = "",
    val correctedFromRef: String = "",
    val notes: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.VehicleQrTransferEntity {
        val key = transferKey.ifBlank { id }
        val ref = referenceNumber.ifBlank { key }
        return com.example.data.local.VehicleQrTransferEntity(
            id = existingId,
            transferKey = key,
            referenceNumber = ref,
            businessDate = businessDate,
            timestampMs = timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            fromVehicleId = fromVehicleId,
            fromVehicleName = fromVehicleName,
            toVehicleId = toVehicleId,
            toVehicleName = toVehicleName,
            staffId = staffId,
            staffName = staffName,
            staffRole = staffRole,
            entryMode = com.example.data.local.VehicleTransferEntryMode.fromRaw(entryMode).name,
            totalProducts = totalProducts,
            totalFromFullSent = totalFromFullSent,
            totalFromEmptyReceived = totalFromEmptyReceived,
            totalToFullReceived = totalToFullReceived,
            totalToEmptySent = totalToEmptySent,
            scannedQrCount = scannedQrCount,
            summaryText = summaryText,
            itemsJson = itemsJson,
            hasVariance = hasVariance,
            varianceSummary = varianceSummary,
            usedAdminOverride = usedAdminOverride,
            overrideReason = overrideReason,
            correctedFromRef = correctedFromRef,
            notes = notes,
            syncStatus = com.example.data.local.VehicleTransferSyncStatus.SYNCED.name,
            syncError = "",
            remoteId = key
        )
    }

    companion object {
        fun toCreateMap(
            entry: com.example.data.local.VehicleQrTransferEntity,
            members: List<String>,
            uid: String
        ): Map<String, Any?> = mapOf(
            "transferKey" to entry.transferKey,
            "referenceNumber" to entry.referenceNumber,
            "businessDate" to entry.businessDate,
            "timestampMs" to entry.timestampMs,
            "fromVehicleId" to entry.fromVehicleId,
            "fromVehicleName" to entry.fromVehicleName,
            "toVehicleId" to entry.toVehicleId,
            "toVehicleName" to entry.toVehicleName,
            "staffId" to entry.staffId,
            "staffName" to entry.staffName,
            "staffRole" to entry.staffRole,
            "entryMode" to entry.entryMode,
            "totalProducts" to entry.totalProducts,
            "totalFromFullSent" to entry.totalFromFullSent,
            "totalFromEmptyReceived" to entry.totalFromEmptyReceived,
            "totalToFullReceived" to entry.totalToFullReceived,
            "totalToEmptySent" to entry.totalToEmptySent,
            "scannedQrCount" to entry.scannedQrCount,
            "summaryText" to entry.summaryText,
            "itemsJson" to entry.itemsJson,
            "hasVariance" to entry.hasVariance,
            "varianceSummary" to entry.varianceSummary,
            "usedAdminOverride" to entry.usedAdminOverride,
            "overrideReason" to entry.overrideReason,
            "correctedFromRef" to entry.correctedFromRef,
            "notes" to entry.notes,
            "createdByUid" to uid,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudAdminStoreOpBatch(
    @DocumentId val id: String = "",
    val batchKey: String = "",
    val referenceNumber: String = "",
    val businessDate: String = "",
    val timestampMs: Long = 0L,
    val operationType: String = "",
    val actorId: Long = 0L,
    val actorName: String = "",
    val actorRole: String = "ADMIN",
    val deviceInfo: String = "Android",
    val sourceLabel: String = "Main Store",
    val destinationLabel: String = "Main Store",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val partyName: String = "",
    val entryMode: String = "MIXED",
    val totalProducts: Int = 0,
    val totalFullQty: Int = 0,
    val totalEmptyQty: Int = 0,
    val exchangeBalanceQty: Int = 0,
    val scannedQrCount: Int = 0,
    val summaryText: String = "",
    val itemsJson: String = "[]",
    val notes: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.AdminStoreOpBatchEntity {
        val key = batchKey.ifBlank { id }
        return com.example.data.local.AdminStoreOpBatchEntity(
            id = existingId,
            batchKey = key,
            referenceNumber = referenceNumber.ifBlank { key },
            businessDate = businessDate,
            timestampMs = timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            operationType = com.example.data.local.AdminStoreOpType.fromRaw(operationType).name,
            actorId = actorId,
            actorName = actorName,
            actorRole = actorRole,
            deviceInfo = deviceInfo,
            sourceLabel = sourceLabel,
            destinationLabel = destinationLabel,
            vehicleId = vehicleId.takeIf { it > 0L },
            vehicleName = vehicleName,
            partyName = partyName,
            entryMode = entryMode,
            totalProducts = totalProducts,
            totalFullQty = totalFullQty,
            totalEmptyQty = totalEmptyQty,
            exchangeBalanceQty = exchangeBalanceQty,
            scannedQrCount = scannedQrCount,
            summaryText = summaryText,
            itemsJson = itemsJson,
            notes = notes,
            syncStatus = com.example.data.local.AdminStoreOpSyncStatus.SYNCED.name,
            syncError = "",
            remoteId = key
        )
    }

    companion object {
        fun toCreateMap(
            entry: com.example.data.local.AdminStoreOpBatchEntity,
            members: List<String>,
            uid: String
        ): Map<String, Any?> = mapOf(
            "batchKey" to entry.batchKey,
            "referenceNumber" to entry.referenceNumber,
            "businessDate" to entry.businessDate,
            "timestampMs" to entry.timestampMs,
            "operationType" to entry.operationType,
            "actorId" to entry.actorId,
            "actorName" to entry.actorName,
            "actorRole" to entry.actorRole,
            "deviceInfo" to entry.deviceInfo,
            "sourceLabel" to entry.sourceLabel,
            "destinationLabel" to entry.destinationLabel,
            "vehicleId" to (entry.vehicleId ?: 0L),
            "vehicleName" to entry.vehicleName,
            "partyName" to entry.partyName,
            "entryMode" to entry.entryMode,
            "totalProducts" to entry.totalProducts,
            "totalFullQty" to entry.totalFullQty,
            "totalEmptyQty" to entry.totalEmptyQty,
            "exchangeBalanceQty" to entry.exchangeBalanceQty,
            "scannedQrCount" to entry.scannedQrCount,
            "summaryText" to entry.summaryText,
            "itemsJson" to entry.itemsJson,
            "notes" to entry.notes,
            "createdByUid" to uid,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudStaffManualAccessPolicy(
    @DocumentId val id: String = "",
    val staffDocId: String = "",
    val targetUserId: Long = 0L,
    val targetUserName: String = "",
    val targetUserRole: String = "STAFF",
    val isUnlocked: Boolean = false,
    val allowedOperationsCsv: String = "",
    val grantedByAdminId: Long = 0L,
    val grantedByAdminName: String = "",
    val grantReason: String = "",
    val grantedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val revokedByAdminName: String = "",
    val revokedAtMs: Long = 0L,
    val deviceInfo: String = "Android",
    val updatedAtMs: Long = 0L,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): com.example.data.local.ManualStockPermissionEntity =
        com.example.data.local.ManualStockPermissionEntity(
            targetUserId = targetUserId,
            targetUserName = targetUserName,
            targetUserRole = targetUserRole,
            isUnlocked = isUnlocked,
            allowedOperationsCsv = allowedOperationsCsv,
            grantedByAdminId = grantedByAdminId,
            grantedByAdminName = grantedByAdminName,
            grantReason = grantReason,
            grantedAtMs = grantedAtMs,
            expiresAtMs = expiresAtMs,
            revokedByAdminName = revokedByAdminName,
            revokedAtMs = revokedAtMs,
            deviceInfo = deviceInfo,
            updatedAtMs = updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        )

    companion object {
        fun docIdFor(targetUserId: Long): String = "staff_manual_$targetUserId"

        fun toWriteMap(
            perm: com.example.data.local.ManualStockPermissionEntity,
            uid: String
        ): Map<String, Any?> = mapOf(
            "staffDocId" to docIdFor(perm.targetUserId),
            "targetUserId" to perm.targetUserId,
            "targetUserName" to perm.targetUserName.trim().take(100).ifBlank { "Staff" },
            "targetUserRole" to perm.targetUserRole.trim().take(32).ifBlank { "STAFF" },
            "isUnlocked" to perm.isUnlocked,
            "allowedOperationsCsv" to perm.allowedOperationsCsv.trim().take(400),
            "grantedByAdminId" to perm.grantedByAdminId.coerceAtLeast(0L),
            "grantedByAdminName" to perm.grantedByAdminName.trim().take(100),
            "grantReason" to perm.grantReason.trim().take(240),
            "grantedAtMs" to perm.grantedAtMs.coerceAtLeast(0L),
            "expiresAtMs" to perm.expiresAtMs.coerceAtLeast(0L),
            "revokedByAdminName" to perm.revokedByAdminName.trim().take(100),
            "revokedAtMs" to perm.revokedAtMs.coerceAtLeast(0L),
            "deviceInfo" to perm.deviceInfo.trim().take(120).ifBlank { "Android" },
            "updatedAtMs" to perm.updatedAtMs.coerceAtLeast(1L),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudVehicleEmptyReturnBatch(
    @DocumentId val id: String = "",
    val returnKey: String = "",
    val referenceNumber: String = "",
    val businessDate: String = "",
    val submittedAtMs: Long = 0L,
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val staffId: Long = 0L,
    val staffName: String = "",
    val staffRole: String = "STAFF",
    val entryMode: String = "QR_SCAN",
    val totalScannedQty: Int = 0,
    val acceptedQty: Int = 0,
    val rejectedQty: Int = 0,
    val pendingQty: Int = 0,
    val productSummary: String = "",
    val brandSummary: String = "",
    val itemsJson: String = "[]",
    val status: String = "PENDING",
    val returnKind: String = "EMPTY",
    val adminReceiverId: Long = 0L,
    val adminReceiverName: String = "",
    val confirmedAtMs: Long = 0L,
    val notes: String = "",
    val deviceInfo: String = "Android",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.VehicleEmptyReturnBatchEntity {
        val key = returnKey.ifBlank { id }
        return com.example.data.local.VehicleEmptyReturnBatchEntity(
            id = existingId,
            returnKey = key,
            referenceNumber = referenceNumber.ifBlank { key },
            businessDate = businessDate,
            submittedAtMs = submittedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            staffId = staffId,
            staffName = staffName,
            staffRole = staffRole,
            entryMode = entryMode,
            totalScannedQty = totalScannedQty,
            acceptedQty = acceptedQty,
            rejectedQty = rejectedQty,
            pendingQty = pendingQty,
            productSummary = productSummary,
            brandSummary = brandSummary,
            status = com.example.data.local.VehicleEmptyReturnStatus.fromRaw(status).name,
            adminReceiverId = adminReceiverId.takeIf { it > 0L },
            adminReceiverName = adminReceiverName,
            confirmedAtMs = confirmedAtMs,
            notes = notes,
            deviceInfo = deviceInfo,
            syncStatus = com.example.data.local.VehicleEmptyReturnSyncStatus.SYNCED.name,
            syncError = "",
            remoteId = key,
            returnKind = com.example.data.local.VehicleReturnKind.fromRaw(returnKind).name
        )
    }

    fun decodeItems(): List<com.example.data.local.VehicleEmptyReturnItemEntity> {
        val key = returnKey.ifBlank { id }
        if (key.isBlank() || itemsJson.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(itemsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qr = obj.optString("qrCodeId").trim()
                    if (qr.isBlank()) continue
                    add(
                        com.example.data.local.VehicleEmptyReturnItemEntity(
                            returnKey = key,
                            qrCodeId = qr,
                            productId = obj.optLong("productId", 0L),
                            productName = obj.optString("productName", "Cylinder"),
                            categoryName = obj.optString("categoryName", ""),
                            brandName = obj.optString("brandName", "C&A GAS"),
                            cylinderSize = obj.optString("cylinderSize", ""),
                            cylinderFillStatus = if (returnKind.equals("FULL", ignoreCase = true)) "FULL" else "EMPTY",
                            decision = com.example.data.local.VehicleEmptyReturnItemDecision
                                .fromRaw(obj.optString("decision", "PENDING")).name,
                            verifiedByAdminQrScan = obj.optBoolean("verifiedByAdminQrScan", false),
                            rejectionReason = obj.optString("rejectionReason", ""),
                            decidedAtMs = confirmedAtMs,
                            decidedByAdminId = adminReceiverId.takeIf { it > 0L },
                            decidedByAdminName = adminReceiverName
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun toCreateMap(
            batch: com.example.data.local.VehicleEmptyReturnBatchEntity,
            itemsJson: String,
            members: List<String>,
            uid: String
        ): Map<String, Any?> = mapOf(
            "returnKey" to batch.returnKey,
            "referenceNumber" to batch.referenceNumber,
            "businessDate" to batch.businessDate,
            "submittedAtMs" to batch.submittedAtMs,
            "vehicleId" to batch.vehicleId,
            "vehicleName" to batch.vehicleName.trim().take(100),
            "staffId" to batch.staffId,
            "staffName" to batch.staffName.trim().take(100),
            "staffRole" to batch.staffRole.trim().take(32),
            "entryMode" to batch.entryMode.trim().take(32),
            "totalScannedQty" to batch.totalScannedQty,
            "acceptedQty" to batch.acceptedQty,
            "rejectedQty" to batch.rejectedQty,
            "pendingQty" to batch.pendingQty,
            "productSummary" to batch.productSummary.trim().take(1000),
            "brandSummary" to batch.brandSummary.trim().take(500),
            "itemsJson" to itemsJson.take(32000),
            "status" to batch.status,
            "returnKind" to batch.parsedReturnKind.name,
            "adminReceiverId" to (batch.adminReceiverId ?: 0L),
            "adminReceiverName" to batch.adminReceiverName.trim().take(100),
            "confirmedAtMs" to batch.confirmedAtMs.coerceAtLeast(0L),
            "notes" to batch.notes.trim().take(500),
            "deviceInfo" to batch.deviceInfo.trim().take(120).ifBlank { "Android" },
            "createdByUid" to uid,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toConfirmUpdateMap(
            batch: com.example.data.local.VehicleEmptyReturnBatchEntity,
            itemsJson: String,
            members: List<String>
        ): Map<String, Any?> = mapOf(
            "acceptedQty" to batch.acceptedQty,
            "rejectedQty" to batch.rejectedQty,
            "pendingQty" to batch.pendingQty,
            "itemsJson" to itemsJson.take(32000),
            "status" to batch.status,
            "adminReceiverId" to (batch.adminReceiverId ?: 0L),
            "adminReceiverName" to batch.adminReceiverName.trim().take(100),
            "confirmedAtMs" to batch.confirmedAtMs.coerceAtLeast(0L),
            "notes" to batch.notes.trim().take(500),
            "memberUids" to members,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudPurchaseQrBatch(
    @DocumentId val id: String = "",
    val batchKey: String = "",
    val referenceNumber: String = "",
    val businessDate: String = "",
    val timestampMs: Long = 0L,
    val supplierId: Long = 0L,
    val supplierName: String = "",
    val categoryName: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val brandName: String = "",
    val conditionStatus: String = "FULL",
    val scannedCount: Int = 0,
    val acceptedCount: Int = 0,
    val rejectedCount: Int = 0,
    val duplicateCount: Int = 0,
    val qrSerialsCsv: String = "",
    val notes: String = "",
    val actorId: Long = 0L,
    val actorName: String = "",
    val actorRole: String = "ADMIN",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.PurchaseQrBatchEntity {
        val key = batchKey.ifBlank { id }
        return com.example.data.local.PurchaseQrBatchEntity(
            id = existingId,
            batchKey = key,
            referenceNumber = referenceNumber.ifBlank { key },
            businessDate = businessDate,
            timestampMs = timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            supplierId = supplierId.takeIf { it > 0L },
            supplierName = supplierName,
            categoryName = categoryName,
            productId = productId,
            productName = productName,
            brandName = brandName,
            conditionStatus = conditionStatus,
            scannedCount = scannedCount,
            acceptedCount = acceptedCount,
            rejectedCount = rejectedCount,
            duplicateCount = duplicateCount,
            qrSerialsCsv = qrSerialsCsv,
            notes = notes,
            actorId = actorId,
            actorName = actorName,
            actorRole = actorRole,
            syncStatus = com.example.data.local.QrSupplyChainSyncStatus.SYNCED.name,
            syncError = "",
            remoteId = key
        )
    }

    companion object {
        fun toCreateMap(
            batch: com.example.data.local.PurchaseQrBatchEntity,
            members: List<String>,
            uid: String
        ): Map<String, Any?> = mapOf(
            "batchKey" to batch.batchKey,
            "referenceNumber" to batch.referenceNumber.trim().take(64),
            "businessDate" to batch.businessDate,
            "timestampMs" to batch.timestampMs,
            "supplierId" to (batch.supplierId ?: 0L),
            "supplierName" to batch.supplierName.trim().take(120),
            "categoryName" to batch.categoryName.trim().take(80),
            "productId" to batch.productId,
            "productName" to batch.productName.trim().take(120),
            "brandName" to batch.brandName.trim().take(80),
            "conditionStatus" to batch.conditionStatus,
            "scannedCount" to batch.scannedCount,
            "acceptedCount" to batch.acceptedCount,
            "rejectedCount" to batch.rejectedCount,
            "duplicateCount" to batch.duplicateCount,
            "qrSerialsCsv" to batch.qrSerialsCsv.take(16000),
            "notes" to batch.notes.trim().take(300),
            "actorId" to batch.actorId,
            "actorName" to batch.actorName.trim().take(100),
            "actorRole" to batch.actorRole.trim().take(32),
            "createdByUid" to uid,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudSupplierEmptyReturnBatch(
    @DocumentId val id: String = "",
    val returnKey: String = "",
    val returnReference: String = "",
    val originalPurchaseRef: String = "",
    val businessDate: String = "",
    val preparedAtMs: Long = 0L,
    val handoverConfirmedAtMs: Long = 0L,
    val supplierId: Long = 0L,
    val supplierName: String = "",
    val categoryName: String = "",
    val productId: Long = 0L,
    val productName: String = "",
    val brandName: String = "",
    val cylinderCondition: String = "EMPTY",
    val returnReason: String = "",
    val plannedQty: Int = 0,
    val handoverScannedQty: Int = 0,
    val qrSerialsCsv: String = "",
    val status: String = "PREPARED",
    val preparedById: Long = 0L,
    val preparedByName: String = "",
    val verifiedById: Long = 0L,
    val verifiedByName: String = "",
    val supplierReceivedByName: String = "",
    val notes: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingId: Long = 0L): com.example.data.local.SupplierEmptyReturnBatchEntity {
        val key = returnKey.ifBlank { id }
        return com.example.data.local.SupplierEmptyReturnBatchEntity(
            id = existingId,
            returnKey = key,
            returnReference = returnReference.ifBlank { key },
            originalPurchaseRef = originalPurchaseRef,
            businessDate = businessDate,
            preparedAtMs = preparedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            handoverConfirmedAtMs = handoverConfirmedAtMs,
            supplierId = supplierId.takeIf { it > 0L },
            supplierName = supplierName,
            categoryName = categoryName,
            productId = productId,
            productName = productName,
            brandName = brandName,
            cylinderCondition = cylinderCondition.ifBlank { "EMPTY" },
            returnReason = returnReason,
            plannedQty = plannedQty,
            handoverScannedQty = handoverScannedQty,
            qrSerialsCsv = qrSerialsCsv,
            status = com.example.data.local.SupplierEmptyReturnStatus.fromRaw(status).name,
            preparedById = preparedById,
            preparedByName = preparedByName,
            verifiedById = verifiedById,
            verifiedByName = verifiedByName,
            supplierReceivedByName = supplierReceivedByName,
            notes = notes,
            syncStatus = com.example.data.local.QrSupplyChainSyncStatus.SYNCED.name,
            syncError = "",
            remoteId = key
        )
    }

    companion object {
        fun toCreateMap(
            batch: com.example.data.local.SupplierEmptyReturnBatchEntity,
            members: List<String>,
            uid: String
        ): Map<String, Any?> = mapOf(
            "returnKey" to batch.returnKey,
            "returnReference" to batch.returnReference.trim().take(64),
            "originalPurchaseRef" to batch.originalPurchaseRef.trim().take(64),
            "businessDate" to batch.businessDate,
            "preparedAtMs" to batch.preparedAtMs,
            "handoverConfirmedAtMs" to batch.handoverConfirmedAtMs.coerceAtLeast(0L),
            "supplierId" to (batch.supplierId ?: 0L),
            "supplierName" to batch.supplierName.trim().take(120),
            "categoryName" to batch.categoryName.trim().take(80),
            "productId" to batch.productId,
            "productName" to batch.productName.trim().take(120),
            "brandName" to batch.brandName.trim().take(80),
            "cylinderCondition" to "EMPTY",
            "returnReason" to batch.returnReason.trim().take(240),
            "plannedQty" to batch.plannedQty.coerceAtLeast(0),
            "handoverScannedQty" to batch.handoverScannedQty.coerceAtLeast(0),
            "qrSerialsCsv" to batch.qrSerialsCsv.take(16000),
            "status" to batch.parsedStatus.name,
            "preparedById" to batch.preparedById,
            "preparedByName" to batch.preparedByName.trim().take(100),
            "verifiedById" to batch.verifiedById.coerceAtLeast(0L),
            "verifiedByName" to batch.verifiedByName.trim().take(100),
            "supplierReceivedByName" to batch.supplierReceivedByName.trim().take(100),
            "notes" to batch.notes.trim().take(300),
            "createdByUid" to uid,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toHandoverUpdateMap(
            batch: com.example.data.local.SupplierEmptyReturnBatchEntity,
            members: List<String>
        ): Map<String, Any?> = mapOf(
            "handoverConfirmedAtMs" to batch.handoverConfirmedAtMs.coerceAtLeast(0L),
            "handoverScannedQty" to batch.handoverScannedQty.coerceAtLeast(0),
            "qrSerialsCsv" to batch.qrSerialsCsv.take(16000),
            "status" to batch.parsedStatus.name,
            "verifiedById" to batch.verifiedById.coerceAtLeast(0L),
            "verifiedByName" to batch.verifiedByName.trim().take(100),
            "supplierReceivedByName" to batch.supplierReceivedByName.trim().take(100),
            "notes" to batch.notes.trim().take(300),
            "memberUids" to members,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}





