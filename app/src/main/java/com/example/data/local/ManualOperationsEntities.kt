package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "manual_purchases",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["productId"]),
        Index(value = ["supplierName"]),
        Index(value = ["invoiceNumber"])
    ]
)
data class ManualPurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val idempotencyKey: String,
    val purchaseRef: String,
    val businessDate: String,
    val supplierId: Long? = null,
    val supplierName: String,
    val invoiceNumber: String = "",
    val categoryId: Long = 0L,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val conditionStatus: String = "FULL", // "FULL" or "EMPTY"
    val quantity: Int,
    val unitCostAed: Double = 0.0,
    val totalAmountAed: Double = 0.0,
    val remarks: String = "",
    val linkedTxId: Long? = null,
    val isDeleted: Boolean = false,
    val editCount: Int = 0,
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val updatedByAdminId: Long,
    val updatedByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_opening_snapshots",
    indices = [
        Index(value = ["businessDate", "staffId", "vehicleId", "productId"], unique = true),
        Index(value = ["staffId"]),
        Index(value = ["businessDate"])
    ]
)
data class ManualOpeningStockSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val openingFull: Int = 0,
    val openingEmpty: Int = 0,
    val unresolvedPendingQty: Int = 0,
    val carriedFromClosingId: Long? = null,
    val isAutoCarriedForward: Boolean = false,
    val updatedByAdminId: Long = 0L,
    val updatedByAdminName: String = "System",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_trips",
    indices = [
        Index(value = ["tripKey"], unique = true),
        Index(value = ["tripReference"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"])
    ]
)
data class ManualTripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripKey: String,
    val tripReference: String,
    val businessDate: String,
    val shiftLabel: String = "TRIP_1", // Legacy column kept for compatibility; stores TRIP_1, TRIP_2, ...
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val remarks: String = "",
    val totalFullLoaded: Int = 0,
    val totalEmptyReturned: Int = 0,
    val linkedTxIdsCsv: String = "",
    val isDeleted: Boolean = false,
    val editCount: Int = 0,
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val updatedByAdminId: Long,
    val updatedByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val tripNumber: Int = 1,
    val saveStatus: String = "SAVED",
    val createdByRole: String = "ADMIN"
)

@Entity(
    tableName = "manual_trip_items",
    indices = [
        Index(value = ["tripId"]),
        Index(value = ["tripKey"]),
        Index(value = ["productId"])
    ]
)
data class ManualTripItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val tripKey: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val fullLoadedQty: Int = 0,
    val emptyReturnedQty: Int = 0,
    val linkedLoadTxId: Long? = null,
    val linkedReturnTxId: Long? = null,
    val isActive: Boolean = true
)

@Entity(
    tableName = "manual_customer_pendings",
    indices = [
        Index(value = ["pendingKey"], unique = true),
        Index(value = ["staffId", "productId", "createdAtMs"]),
        Index(value = ["status"]),
        Index(value = ["businessDate"])
    ]
)
data class ManualCustomerPendingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pendingKey: String,
    val tripId: Long? = null,
    val tripReference: String = "",
    val businessDate: String,
    val customerName: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val originalQty: Int,
    val clearedQty: Int = 0,
    val remainingQty: Int,
    val status: String = "PENDING", // PENDING, PARTIALLY_CLEARED, CLEARED, UNRESOLVED
    val isUnresolved: Boolean = false,
    val remarks: String = "",
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_pending_clearances",
    indices = [
        Index(value = ["clearanceKey"], unique = true),
        Index(value = ["pendingId"]),
        Index(value = ["staffId"]),
        Index(value = ["businessDate"])
    ]
)
data class ManualPendingClearanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clearanceKey: String,
    val pendingId: Long? = null,
    val pendingKey: String = "",
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val customerName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val clearedQty: Int = 0,
    val extraEmptyQty: Int = 0,
    val clearanceType: String = "FIFO_MATCH", // FIFO_MATCH, EXTRA_EMPTY, MANUAL_SETTLE
    val sourceTxRef: String = "",
    val remarks: String = "",
    val actorAdminId: Long,
    val actorAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_vehicle_transfers",
    indices = [
        Index(value = ["transferKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["sourceVehicleId"]),
        Index(value = ["destVehicleId"])
    ]
)
data class ManualVehicleTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transferKey: String,
    val transferRef: String,
    val businessDate: String,
    val sourceVehicleId: Long,
    val sourceVehicleName: String,
    val destVehicleId: Long,
    val destVehicleName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val fullQty: Int = 0,
    val emptyQty: Int = 0,
    val remarks: String = "",
    val linkedTxIdsCsv: String = "",
    val isDeleted: Boolean = false,
    val editCount: Int = 0,
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val updatedByAdminId: Long,
    val updatedByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_customer_exchanges",
    indices = [
        Index(value = ["exchangeKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["customerName"])
    ]
)
data class ManualCustomerExchangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exchangeKey: String,
    val exchangeRef: String,
    val businessDate: String,
    val customerName: String,
    val receivedCategoryName: String,
    val receivedProductId: Long,
    val receivedProductName: String,
    val receivedStatus: String = "EMPTY", // EMPTY or FULL
    val receivedQty: Int,
    val deliveredCategoryName: String,
    val deliveredProductId: Long,
    val deliveredProductName: String,
    val deliveredStatus: String = "FULL", // FULL or EMPTY
    val deliveredQty: Int,
    val isMismatchConfirmed: Boolean = false,
    val remarks: String = "",
    val adminId: Long,
    val adminName: String,
    val linkedTxIdsCsv: String = "",
    val isDeleted: Boolean = false,
    val editCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val exchangeScope: String = "STORE", // "STORE" or "VEHICLE" (Cross-Category Full-to-Empty)
    val approvalStatus: String = "APPROVED" // "APPROVED", "PENDING"
)

@Entity(
    tableName = "manual_complaint_replacements",
    indices = [
        Index(value = ["complaintKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["customerName"])
    ]
)
data class ManualComplaintReplacementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val complaintKey: String,
    val complaintRef: String,
    val businessDate: String,
    val customerName: String,
    val returnedCategoryName: String,
    val returnedProductId: Long,
    val returnedProductName: String,
    val returnedQty: Int,
    val complaintReason: String,
    val quarantineBucket: String = "COMPLAINT", // COMPLAINT / QUARANTINE / DAMAGED
    val replacementCategoryName: String = "",
    val replacementProductId: Long? = null,
    val replacementProductName: String = "",
    val replacementStatus: String = "FULL",
    val replacementQty: Int = 0,
    val replacementSource: String = "STORE", // STORE or VEHICLE
    val replacementVehicleId: Long? = null,
    val fulfillmentStatus: String = "REPLACED", // REPLACED or PENDING
    val remarks: String = "",
    val linkedTxIdsCsv: String = "",
    val isDeleted: Boolean = false,
    val editCount: Int = 0,
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val updatedByAdminId: Long,
    val updatedByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val receivedAtStore: Boolean = true,
    val approvedByAdminId: Long = 0L,
    val approvedByAdminName: String = ""
)

@Entity(
    tableName = "manual_quarantine_stock",
    indices = [
        Index(value = ["bucket", "productId"], unique = true)
    ]
)
data class ManualQuarantineStockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bucket: String, // COMPLAINT, QUARANTINE, DAMAGED
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val quantity: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_vehicle_complaint_stock",
    indices = [Index(value = ["vehicleId", "productId"], unique = true)]
)
data class ManualVehicleComplaintStockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val vehicleName: String,
    val staffId: Long,
    val staffName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val quantity: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_allowed_exchange_combos",
    indices = [Index(value = ["comboKey"], unique = true)]
)
data class ManualAllowedExchangeComboEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val comboKey: String, // "${fullProductId}_${emptyProductId}"
    val fullProductId: Long,
    val fullProductName: String,
    val fullCategoryName: String,
    val emptyProductId: Long,
    val emptyProductName: String,
    val emptyCategoryName: String,
    val isEnabled: Boolean = true,
    val updatedByAdminName: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_old_empty_collections",
    indices = [
        Index(value = ["collectionKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["staffId", "vehicleId"])
    ]
)
data class ManualOldEmptyCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionKey: String,
    val collectionRef: String,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val categoryId: Long = 0L,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val customerName: String = "",
    val remarks: String = "",
    val linkedTxId: Long? = null,
    val createdByRole: String = "STAFF",
    val isDeleted: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "manual_final_closings",
    indices = [
        Index(value = ["closingKey"], unique = true),
        Index(value = ["activeLockKey"], unique = true),
        Index(value = ["businessDate", "staffId", "vehicleId"])
    ]
)
data class ManualFinalClosingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val closingKey: String,
    val activeLockKey: String, // "ACTIVE_${businessDate}_${staffId}_${vehicleId}" or "REVOKED_${closingKey}"
    val closingRef: String,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val expectedFull: Int = 0,
    val expectedEmpty: Int = 0,
    val physicalFull: Int = 0,
    val physicalEmpty: Int = 0,
    val shortageFull: Int = 0,
    val shortageEmpty: Int = 0,
    val excessFull: Int = 0,
    val excessEmpty: Int = 0,
    val unresolvedPendingCarriedQty: Int = 0,
    val lineBreakdownJson: String = "[]",
    val approvalNotes: String = "",
    val correctionReason: String = "",
    val approvedByAdminId: Long,
    val approvedByAdminName: String,
    val carriedForwardNextDate: String = "",
    val isDeleted: Boolean = false,
    val editCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reset_snapshot_backups",
    indices = [Index(value = ["snapshotKey"], unique = true)]
)
data class ResetSnapshotBackupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val snapshotKey: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val recordCountSummary: String,
    val payloadJson: String,
    val status: String = "BACKUP_CREATED" // BACKUP_CREATED, RESET_COMPLETED, ABORTED
)
