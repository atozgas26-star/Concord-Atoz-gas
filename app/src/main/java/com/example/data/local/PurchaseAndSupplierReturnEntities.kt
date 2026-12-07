package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

enum class QrSupplyChainSyncStatus(val label: String) {
    PENDING("Sync Pending"),
    SYNCED("Sync Completed"),
    FAILED("Sync Retry Pending");

    companion object {
        fun fromRaw(raw: String?): QrSupplyChainSyncStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class SupplierEmptyReturnStatus(val label: String) {
    PREPARED("Prepared (Pending Handover)"),
    HANDOVER_CONFIRMED("Handover Confirmed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): SupplierEmptyReturnStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PREPARED
    }
}

/**
 * Admin Purchase QR Batch Header (v9.8.0).
 * Records every physical cylinder QR scanned and verified during Admin Purchase,
 * atomically linked to Store Full or Store Empty stock additions.
 */
@Entity(
    tableName = "purchase_qr_batches",
    indices = [
        Index(value = ["batchKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["supplierName"]),
        Index(value = ["productId"]),
        Index(value = ["syncStatus"])
    ]
)
data class PurchaseQrBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchKey: String,
    val referenceNumber: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val supplierId: Long? = null,
    val supplierName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val brandName: String,
    val conditionStatus: String, // "FULL" or "EMPTY"
    val scannedCount: Int,
    val acceptedCount: Int,
    val rejectedCount: Int = 0,
    val duplicateCount: Int = 0,
    val qrSerialsCsv: String = "",
    val notes: String = "",
    val actorId: Long,
    val actorName: String,
    val actorRole: String = "ADMIN",
    val linkedTransactionId: Long? = null,
    val syncStatus: String = QrSupplyChainSyncStatus.PENDING.name,
    val syncError: String = "",
    val remoteId: String? = null
) {
    val parsedSyncStatus: QrSupplyChainSyncStatus
        get() = QrSupplyChainSyncStatus.fromRaw(syncStatus)

    val qrSerialList: List<String>
        get() = qrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * Individual QR validation record inside an Admin Purchase QR Batch.
 */
@Entity(
    tableName = "purchase_qr_items",
    indices = [
        Index(value = ["batchKey"]),
        Index(value = ["qrCodeId"]),
        Index(value = ["batchKey", "qrCodeId"], unique = true)
    ]
)
data class PurchaseQrItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchKey: String,
    val qrCodeId: String,
    val productId: Long,
    val productName: String,
    val brandName: String,
    val conditionStatus: String, // "FULL" or "EMPTY"
    val outcome: String = "ACCEPTED", // "ACCEPTED", "REJECTED", "DUPLICATE"
    val reason: String = "",
    val scannedAtMs: Long = System.currentTimeMillis()
)

/**
 * Empty Cylinder Return to Supplier Batch Header (v9.8.0).
 *
 * Two-phase stock accounting:
 * - Phase A (PREPARED): Admin prepares Supplier Return & views available Store Empty cylinders.
 *   Store Empty stock is NOT deducted during preparation.
 * - Phase B (HANDOVER_CONFIRMED): At actual physical handover, Admin scans every Empty Cylinder QR
 *   and confirms physical handover to Supplier -> Store Empty decreases atomically, QR location
 *   changes to REFILL_PLANT (Supplier Returned), and a printable Supplier Return Receipt is generated.
 */
@Entity(
    tableName = "supplier_empty_return_batches",
    indices = [
        Index(value = ["returnKey"], unique = true),
        Index(value = ["returnReference"]),
        Index(value = ["businessDate"]),
        Index(value = ["supplierName"]),
        Index(value = ["productId"]),
        Index(value = ["status"]),
        Index(value = ["syncStatus"])
    ]
)
data class SupplierEmptyReturnBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnKey: String,
    val returnReference: String,
    val originalPurchaseRef: String = "",
    val businessDate: String,
    val preparedAtMs: Long = System.currentTimeMillis(),
    val handoverConfirmedAtMs: Long = 0L,
    val supplierId: Long? = null,
    val supplierName: String,
    val categoryName: String,
    val productId: Long,
    val productName: String,
    val brandName: String,
    val cylinderCondition: String = "EMPTY",
    val returnReason: String,
    val plannedQty: Int = 0,
    val handoverScannedQty: Int = 0,
    val qrSerialsCsv: String = "",
    val status: String = SupplierEmptyReturnStatus.PREPARED.name,
    val preparedById: Long,
    val preparedByName: String,
    val verifiedById: Long = 0L,
    val verifiedByName: String = "",
    val supplierReceivedByName: String = "",
    val linkedTransactionId: Long? = null,
    val notes: String = "",
    val syncStatus: String = QrSupplyChainSyncStatus.PENDING.name,
    val syncError: String = "",
    val remoteId: String? = null
) {
    val parsedStatus: SupplierEmptyReturnStatus
        get() = SupplierEmptyReturnStatus.fromRaw(status)

    val parsedSyncStatus: QrSupplyChainSyncStatus
        get() = QrSupplyChainSyncStatus.fromRaw(syncStatus)

    val qrSerialList: List<String>
        get() = qrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * Individual Empty Cylinder QR verified during Supplier Handover QR Scanning.
 */
@Entity(
    tableName = "supplier_empty_return_items",
    indices = [
        Index(value = ["returnKey"]),
        Index(value = ["qrCodeId"]),
        Index(value = ["returnKey", "qrCodeId"], unique = true)
    ]
)
data class SupplierEmptyReturnItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnKey: String,
    val qrCodeId: String,
    val productId: Long,
    val productName: String,
    val brandName: String,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val verifiedByName: String = ""
)

@Dao
interface PurchaseAndSupplierReturnDao {
    // --- Purchase QR Batches ---
    @Query("SELECT * FROM purchase_qr_batches ORDER BY timestampMs DESC")
    fun observeAllPurchaseQrBatches(): Flow<List<PurchaseQrBatchEntity>>

    @Query("SELECT * FROM purchase_qr_batches ORDER BY timestampMs DESC")
    suspend fun getAllPurchaseQrBatchesOnce(): List<PurchaseQrBatchEntity>

    @Query("SELECT * FROM purchase_qr_batches WHERE batchKey = :batchKey LIMIT 1")
    suspend fun getPurchaseQrBatchByKey(batchKey: String): PurchaseQrBatchEntity?

    @Query("SELECT * FROM purchase_qr_batches WHERE syncStatus IN ('PENDING', 'FAILED') ORDER BY timestampMs ASC")
    suspend fun getPendingPurchaseQrBatchesOnce(): List<PurchaseQrBatchEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseQrBatch(batch: PurchaseQrBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPurchaseQrBatchIgnore(batch: PurchaseQrBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseQrItems(items: List<PurchaseQrItemEntity>)

    @Query("SELECT * FROM purchase_qr_items WHERE batchKey = :batchKey ORDER BY scannedAtMs ASC")
    suspend fun getPurchaseQrItemsOnce(batchKey: String): List<PurchaseQrItemEntity>

    @Query(
        """
        UPDATE purchase_qr_batches
        SET syncStatus = :syncStatus,
            syncError = :syncError,
            remoteId = COALESCE(:remoteId, remoteId)
        WHERE batchKey = :batchKey
        """
    )
    suspend fun updatePurchaseBatchSyncState(
        batchKey: String,
        syncStatus: String,
        syncError: String,
        remoteId: String?
    )

    // --- Supplier Empty Return Batches ---
    @Query("SELECT * FROM supplier_empty_return_batches ORDER BY preparedAtMs DESC")
    fun observeAllSupplierReturnBatches(): Flow<List<SupplierEmptyReturnBatchEntity>>

    @Query("SELECT * FROM supplier_empty_return_batches ORDER BY preparedAtMs DESC")
    suspend fun getAllSupplierReturnBatchesOnce(): List<SupplierEmptyReturnBatchEntity>

    @Query("SELECT * FROM supplier_empty_return_batches WHERE returnKey = :returnKey LIMIT 1")
    suspend fun getSupplierReturnByKey(returnKey: String): SupplierEmptyReturnBatchEntity?

    @Query("SELECT * FROM supplier_empty_return_batches WHERE syncStatus IN ('PENDING', 'FAILED') ORDER BY preparedAtMs ASC")
    suspend fun getPendingSupplierReturnBatchesOnce(): List<SupplierEmptyReturnBatchEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupplierReturnBatch(batch: SupplierEmptyReturnBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSupplierReturnBatchIgnore(batch: SupplierEmptyReturnBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierReturnItems(items: List<SupplierEmptyReturnItemEntity>)

    @Query("SELECT * FROM supplier_empty_return_items WHERE returnKey = :returnKey ORDER BY scannedAtMs ASC")
    suspend fun getSupplierReturnItemsOnce(returnKey: String): List<SupplierEmptyReturnItemEntity>

    @Query("SELECT * FROM supplier_empty_return_items ORDER BY scannedAtMs DESC")
    fun observeAllSupplierReturnItems(): Flow<List<SupplierEmptyReturnItemEntity>>

    @Query(
        """
        UPDATE supplier_empty_return_batches
        SET handoverScannedQty = :handoverScannedQty,
            qrSerialsCsv = :qrSerialsCsv,
            status = :status,
            handoverConfirmedAtMs = :handoverConfirmedAtMs,
            verifiedById = :verifiedById,
            verifiedByName = :verifiedByName,
            supplierReceivedByName = :supplierReceivedByName,
            linkedTransactionId = :linkedTransactionId,
            syncStatus = :syncStatus,
            syncError = ''
        WHERE returnKey = :returnKey
        """
    )
    suspend fun confirmSupplierReturnHandover(
        returnKey: String,
        handoverScannedQty: Int,
        qrSerialsCsv: String,
        status: String,
        handoverConfirmedAtMs: Long,
        verifiedById: Long,
        verifiedByName: String,
        supplierReceivedByName: String,
        linkedTransactionId: Long,
        syncStatus: String
    )

    @Query(
        """
        UPDATE supplier_empty_return_batches
        SET syncStatus = :syncStatus,
            syncError = :syncError,
            remoteId = COALESCE(:remoteId, remoteId)
        WHERE returnKey = :returnKey
        """
    )
    suspend fun updateSupplierReturnSyncState(
        returnKey: String,
        syncStatus: String,
        syncError: String,
        remoteId: String?
    )
}
