package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.data.model.ProductCategory
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Kind of two-phase Vehicle → Store return batch (v9.7.0).
 * - [EMPTY]: Vehicle to Store – Empty Return (default, 100% compatible with v9.6.0 rows)
 * - [FULL]: Vehicle to Store – Full Return (decreases Vehicle Full immediately; Store Full increases only after Admin Store Receiving confirmation)
 */
enum class VehicleReturnKind(val label: String, val shortLabel: String) {
    EMPTY("Empty Cylinder Return", "EMPTY"),
    FULL("Full Cylinder Return", "FULL");

    companion object {
        fun fromRaw(raw: String?): VehicleReturnKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EMPTY
    }
}

/**
 * Lifecycle status of a **Vehicle to Store – Empty / Full Return** batch (v9.6.0 / v9.7.0).
 */
enum class VehicleEmptyReturnStatus(val label: String) {
    PENDING("Pending Store Confirm"),
    PARTIALLY_CONFIRMED("Partially Confirmed"),
    CONFIRMED("Store Confirmed"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): VehicleEmptyReturnStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * Per-cylinder Admin store verification decision inside a Vehicle → Store Empty Return batch.
 */
enum class VehicleEmptyReturnItemDecision(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    REJECTED_INCORRECT("Rejected (Incorrect)"),
    REJECTED_DAMAGED("Rejected (Damaged)");

    val isFinal: Boolean
        get() = this != PENDING

    companion object {
        fun fromRaw(raw: String?): VehicleEmptyReturnItemDecision =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class VehicleEmptyReturnSyncStatus(val label: String) {
    PENDING("Pending"),
    SYNCED("Synced"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): VehicleEmptyReturnSyncStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * In-memory scanned empty cylinder item before Staff taps "Submit Return to Store".
 */
data class VehicleEmptyReturnScanDraft(
    val qrCodeId: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val productCategory: ProductCategory,
    val brandName: String,
    val cylinderSize: String,
    val vehicleEmptyAvailable: Int,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val returnKind: VehicleReturnKind = VehicleReturnKind.EMPTY
)

/**
 * Durable batch header for **Vehicle to Store – Empty Return** (v9.6.0).
 *
 * Phase 1 (Staff QR Submit):
 * - Immediately reduces Vehicle Empty Stock via `VEHICLE_EMPTY_RETURN_DISPATCH`.
 * - Enters `PENDING` status so Admin sees it in `Vehicle Empty Returns – Pending`.
 *
 * Phase 2 (Admin Store Receive Confirmation):
 * - Accepted cylinders increase Store Empty Stock via `STORE_EMPTY_INWARD`.
 * - Rejected Incorrect cylinders restore Vehicle Empty Stock via `VEHICLE_ADJUST_EMPTY_IN`.
 * - Rejected Damaged cylinders log `VEHICLE_DAMAGED_ADD` without inflating Store Empty Stock.
 * - Historical transactions are NEVER deleted.
 */
@Entity(
    tableName = "vehicle_empty_return_batches",
    indices = [
        Index(value = ["returnKey"], unique = true),
        Index(value = ["referenceNumber"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["status"]),
        Index(value = ["vehicleId"]),
        Index(value = ["staffId"]),
        Index(value = ["submittedAtMs"]),
        Index(value = ["syncStatus"]),
        Index(value = ["remoteId"], unique = true)
    ]
)
data class VehicleEmptyReturnBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnKey: String,
    val referenceNumber: String,
    val businessDate: String, // ISO yyyy-MM-dd
    val submittedAtMs: Long = System.currentTimeMillis(),
    val vehicleId: Long,
    val vehicleName: String,
    val staffId: Long,
    val staffName: String,
    val staffRole: String,
    val entryMode: String = "QR_SCAN", // QR_SCAN (Staff) or ADMIN_MANUAL (Admin only)
    val totalScannedQty: Int,
    val acceptedQty: Int = 0,
    val rejectedQty: Int = 0,
    val pendingQty: Int = totalScannedQty,
    val productSummary: String,
    val brandSummary: String,
    val status: String = VehicleEmptyReturnStatus.PENDING.name,
    val adminReceiverId: Long? = null,
    val adminReceiverName: String = "",
    val confirmedAtMs: Long = 0L,
    val notes: String = "",
    val deviceInfo: String = "Android",
    val syncStatus: String = VehicleEmptyReturnSyncStatus.PENDING.name,
    val syncError: String = "",
    val remoteId: String? = null,
    val returnKind: String = VehicleReturnKind.EMPTY.name
) {
    val parsedStatus: VehicleEmptyReturnStatus
        get() = VehicleEmptyReturnStatus.fromRaw(status)

    val parsedSyncStatus: VehicleEmptyReturnSyncStatus
        get() = VehicleEmptyReturnSyncStatus.fromRaw(syncStatus)

    val parsedReturnKind: VehicleReturnKind
        get() = VehicleReturnKind.fromRaw(returnKind)
}

/**
 * Individual scanned EMPTY cylinder line inside a [VehicleEmptyReturnBatchEntity].
 * Tracks QR serial, product, brand, Admin QR verification check, and Accept/Reject decision.
 */
@Entity(
    tableName = "vehicle_empty_return_items",
    indices = [
        Index(value = ["returnKey"]),
        Index(value = ["qrCodeId"]),
        Index(value = ["returnKey", "qrCodeId"], unique = true),
        Index(value = ["productId"]),
        Index(value = ["decision"])
    ]
)
data class VehicleEmptyReturnItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnKey: String,
    val qrCodeId: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandName: String,
    val cylinderSize: String = "",
    val cylinderFillStatus: String = "EMPTY",
    val decision: String = VehicleEmptyReturnItemDecision.PENDING.name,
    val verifiedByAdminQrScan: Boolean = false,
    val rejectionReason: String = "",
    val decidedAtMs: Long = 0L,
    val decidedByAdminId: Long? = null,
    val decidedByAdminName: String = ""
) {
    val parsedDecision: VehicleEmptyReturnItemDecision
        get() = VehicleEmptyReturnItemDecision.fromRaw(decision)
}

/**
 * Aggregated live dashboard metrics for Vehicle → Store Empty Returns.
 */
data class VehicleEmptyReturnLiveSummary(
    val vehicleEmptyStockTotal: Int = 0,
    val emptyReturnPendingCount: Int = 0,
    val fullReturnPendingCount: Int = 0,
    val pendingBatchCount: Int = 0,
    val pendingEmptyBatchCount: Int = 0,
    val pendingFullBatchCount: Int = 0,
    val storeEmptyStockTotal: Int = 0,
    val todaysVehicleReturnsQty: Int = 0,
    val todaysConfirmedQty: Int = 0
)

data class VehicleEmptyReturnStaffReportRow(
    val staffId: Long,
    val staffName: String,
    val vehicleNames: String,
    val totalBatches: Int,
    val totalSubmittedQty: Int,
    val totalPendingQty: Int,
    val totalAcceptedQty: Int,
    val totalRejectedQty: Int
)

data class VehicleEmptyReturnVehicleReportRow(
    val vehicleId: Long,
    val vehicleName: String,
    val totalBatches: Int,
    val totalSubmittedQty: Int,
    val totalPendingQty: Int,
    val totalAcceptedQty: Int,
    val totalRejectedQty: Int,
    val brandBreakdown: String
)

object VehicleEmptyReturnJsonHelper {
    fun encodeItemsJson(items: List<VehicleEmptyReturnItemEntity>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("qrCodeId", item.qrCodeId)
            obj.put("productId", item.productId)
            obj.put("productName", item.productName)
            obj.put("categoryName", item.categoryName)
            obj.put("brandName", item.brandName)
            obj.put("cylinderSize", item.cylinderSize)
            obj.put("decision", item.decision)
            obj.put("verifiedByAdminQrScan", item.verifiedByAdminQrScan)
            obj.put("rejectionReason", item.rejectionReason)
            arr.put(obj)
        }
        return arr.toString()
    }
}

@Dao
interface VehicleEmptyReturnDao {
    @Query("SELECT * FROM vehicle_empty_return_batches ORDER BY submittedAtMs DESC LIMIT :limit")
    fun observeAllBatches(limit: Int = 300): Flow<List<VehicleEmptyReturnBatchEntity>>

    @Query("SELECT * FROM vehicle_empty_return_items ORDER BY id DESC LIMIT :limit")
    fun observeAllItems(limit: Int = 2000): Flow<List<VehicleEmptyReturnItemEntity>>

    @Query("SELECT * FROM vehicle_empty_return_items WHERE returnKey = :returnKey ORDER BY id ASC")
    fun observeItemsForBatch(returnKey: String): Flow<List<VehicleEmptyReturnItemEntity>>

    @Query("SELECT * FROM vehicle_empty_return_batches ORDER BY submittedAtMs DESC")
    suspend fun getAllBatchesOnce(): List<VehicleEmptyReturnBatchEntity>

    @Query("SELECT * FROM vehicle_empty_return_batches WHERE returnKey = :returnKey LIMIT 1")
    suspend fun getBatchByKey(returnKey: String): VehicleEmptyReturnBatchEntity?

    @Query("SELECT * FROM vehicle_empty_return_batches WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getBatchByRemoteId(remoteId: String): VehicleEmptyReturnBatchEntity?

    @Query("SELECT * FROM vehicle_empty_return_items WHERE returnKey = :returnKey ORDER BY id ASC")
    suspend fun getItemsForBatchOnce(returnKey: String): List<VehicleEmptyReturnItemEntity>

    @Query("SELECT * FROM vehicle_empty_return_batches WHERE syncStatus IN ('PENDING', 'FAILED') ORDER BY submittedAtMs ASC")
    suspend fun getPendingOrFailedBatchesOnce(): List<VehicleEmptyReturnBatchEntity>

    @Query(
        """
        SELECT COUNT(*) FROM vehicle_empty_return_items
        WHERE UPPER(qrCodeId) = UPPER(:qrCodeId)
          AND decision = 'PENDING'
        """
    )
    suspend fun countActivePendingQr(qrCodeId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBatch(entity: VehicleEmptyReturnBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatch(entity: VehicleEmptyReturnBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<VehicleEmptyReturnItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<VehicleEmptyReturnItemEntity>)

    @Query(
        """
        UPDATE vehicle_empty_return_items
        SET verifiedByAdminQrScan = :verified
        WHERE returnKey = :returnKey AND UPPER(qrCodeId) = UPPER(:qrCodeId)
        """
    )
    suspend fun markItemVerifiedByQr(returnKey: String, qrCodeId: String, verified: Boolean = true)

    @Query(
        """
        UPDATE vehicle_empty_return_items
        SET decision = :decision,
            rejectionReason = :rejectionReason,
            decidedAtMs = :decidedAtMs,
            decidedByAdminId = :adminId,
            decidedByAdminName = :adminName
        WHERE id = :itemId
        """
    )
    suspend fun updateItemDecision(
        itemId: Long,
        decision: String,
        rejectionReason: String,
        decidedAtMs: Long,
        adminId: Long,
        adminName: String
    )

    @Query(
        """
        UPDATE vehicle_empty_return_batches
        SET acceptedQty = :acceptedQty,
            rejectedQty = :rejectedQty,
            pendingQty = :pendingQty,
            status = :status,
            adminReceiverId = :adminReceiverId,
            adminReceiverName = :adminReceiverName,
            confirmedAtMs = :confirmedAtMs,
            syncStatus = 'PENDING'
        WHERE returnKey = :returnKey
        """
    )
    suspend fun updateBatchConfirmation(
        returnKey: String,
        acceptedQty: Int,
        rejectedQty: Int,
        pendingQty: Int,
        status: String,
        adminReceiverId: Long,
        adminReceiverName: String,
        confirmedAtMs: Long
    )

    @Query(
        """
        UPDATE vehicle_empty_return_batches
        SET syncStatus = :syncStatus,
            syncError = :syncError,
            remoteId = COALESCE(:remoteId, remoteId)
        WHERE returnKey = :returnKey
        """
    )
    suspend fun updateSyncState(
        returnKey: String,
        syncStatus: String,
        syncError: String = "",
        remoteId: String? = null
    )
}
