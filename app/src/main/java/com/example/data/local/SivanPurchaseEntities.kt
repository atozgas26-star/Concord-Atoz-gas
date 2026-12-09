package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Strictly ONLY two Cooking Gas brands permitted in SIVAN Purchase QR Scan.
 */
enum class SivanPurchaseBrand(val displayName: String, val code: String) {
    ARAB_GAS("Arab Gas", "ARAB"),
    EMIRATES_GAS("Emirates Gas", "EMIRATES");

    companion object {
        fun fromRaw(raw: String?): SivanPurchaseBrand? {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) ||
                    it.displayName.equals(clean, ignoreCase = true) ||
                    it.code.equals(clean, ignoreCase = true)
            }
        }
    }
}

/**
 * Supported existing LPG cylinder sizes for SIVAN Cooking Gas Refill Purchase.
 */
enum class SivanCylinderSize(val label: String, val numericKg: Int) {
    KG_11("11 KG", 11),
    KG_22("22 KG", 22),
    KG_44("44 KG", 44);

    companion object {
        fun fromRaw(raw: String?): SivanCylinderSize? {
            val clean = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) ||
                    it.label.equals(clean, ignoreCase = true) ||
                    clean.contains("${it.numericKg}")
            }
        }
    }
}

enum class SivanPurchaseStatus(val label: String) {
    PENDING_STORE_RECEIVING("Pending Store Receiving"),
    PARTIALLY_CONFIRMED("Partially Confirmed"),
    CONFIRMED_STORE_RECEIVING("Confirmed in Main Store"),
    ADMIN_VERIFIED("Admin Verified");

    companion object {
        fun fromRaw(raw: String?): SivanPurchaseStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_STORE_RECEIVING
    }
}

enum class SivanItemOutcome(val label: String) {
    PENDING_STORE_RECEIVING("Pending Store Receiving"),
    CONFIRMED_MAIN_STORE("Confirmed in Main Store"),
    MISSING("Missing at Receiving"),
    REJECTED("Rejected at Receiving"),
    DISTRIBUTED_TO_STAFF("Distributed to Staff");

    companion object {
        fun fromRaw(raw: String?): SivanItemOutcome =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_STORE_RECEIVING
    }
}

/**
 * SIVAN Cooking Gas Refill Purchase Batch Header (v11.1.0).
 *
 * Enforces two-phase Main Store protection:
 *  - Phase 1 (PENDING_STORE_RECEIVING): SIVAN scans refilled LPG cylinders (Arab Gas / Emirates Gas,
 *    11 / 22 / 44 KG) in his vehicle. Main Store Stock is NOT incremented yet.
 *  - Phase 2 (CONFIRMED_STORE_RECEIVING): Admin or authorized Store Staff physically confirms
 *    receiving -> ONLY accepted cylinders enter Main Store Full Stock via existing stock ledger.
 *    Missing and Rejected cylinders are recorded separately.
 *  - Phase 3 (ADMIN_VERIFIED + Distribution): Admin verifies & distributes accepted cylinders from
 *    Main Store to the existing 6 Staff members using the existing VEHICLE_FULL_RECEIVED workflow.
 */
@Entity(
    tableName = "sivan_purchase_batches",
    indices = [
        Index(value = ["batchKey"], unique = true),
        Index(value = ["purchaseReference"]),
        Index(value = ["businessDate"]),
        Index(value = ["status"]),
        Index(value = ["brandName"]),
        Index(value = ["timestampMs"])
    ]
)
data class SivanPurchaseBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchKey: String,
    val purchaseReference: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val sivanStaffId: Long,
    val sivanStaffName: String,
    val vehicleId: Long? = null,
    val vehicleName: String = "SIVAN",
    val brandName: String, // Strictly "Arab Gas" or "Emirates Gas"
    val cylinderSize: String, // Strictly "11 KG", "22 KG", or "44 KG"
    val productId: Long,
    val productName: String,
    val scannedCount: Int,
    val acceptedCount: Int = 0,
    val duplicateCount: Int = 0,
    val pendingCount: Int = 0,
    val missingCount: Int = 0,
    val rejectedCount: Int = 0,
    val distributedCount: Int = 0,
    val qrSerialsCsv: String = "",
    val acceptedQrSerialsCsv: String = "",
    val missingQrSerialsCsv: String = "",
    val rejectedQrSerialsCsv: String = "",
    val status: String = SivanPurchaseStatus.PENDING_STORE_RECEIVING.name,
    val receivedByUserId: Long? = null,
    val receivedByUserName: String = "",
    val receivedAtMs: Long = 0L,
    val adminVerifiedById: Long? = null,
    val adminVerifiedByName: String = "",
    val adminVerifiedAtMs: Long = 0L,
    val linkedPurchaseTxId: Long? = null,
    val notes: String = ""
) {
    val parsedStatus: SivanPurchaseStatus
        get() = SivanPurchaseStatus.fromRaw(status)

    val qrSerialList: List<String>
        get() = qrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val acceptedQrSerialList: List<String>
        get() = acceptedQrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val missingQrSerialList: List<String>
        get() = missingQrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val rejectedQrSerialList: List<String>
        get() = rejectedQrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * Individual physical cylinder QR line inside a SIVAN Purchase Batch.
 */
@Entity(
    tableName = "sivan_purchase_items",
    indices = [
        Index(value = ["batchKey"]),
        Index(value = ["qrCodeId"]),
        Index(value = ["scanOutcome"]),
        Index(value = ["batchKey", "qrCodeId"], unique = true)
    ]
)
data class SivanPurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchKey: String,
    val qrCodeId: String,
    val brandName: String,
    val cylinderSize: String,
    val productId: Long,
    val productName: String,
    val scanOutcome: String = SivanItemOutcome.PENDING_STORE_RECEIVING.name,
    val reason: String = "",
    val scannedAtMs: Long = System.currentTimeMillis(),
    val confirmedAtMs: Long = 0L,
    val distributedToVehicleId: Long? = null,
    val distributedToStaffName: String = "",
    val distributedAtMs: Long = 0L,
    val linkedDistributionTxId: Long? = null
) {
    val parsedOutcome: SivanItemOutcome
        get() = SivanItemOutcome.fromRaw(scanOutcome)
}

/**
 * Distribution audit log linking confirmed SIVAN Main Store refill stock to the existing 6 Staff members.
 */
@Entity(
    tableName = "sivan_distribution_records",
    indices = [
        Index(value = ["distributionKey"], unique = true),
        Index(value = ["batchKey"]),
        Index(value = ["targetVehicleId"]),
        Index(value = ["businessDate"]),
        Index(value = ["timestampMs"])
    ]
)
data class SivanDistributionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val distributionKey: String,
    val batchKey: String,
    val purchaseReference: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val brandName: String,
    val cylinderSize: String,
    val productId: Long,
    val productName: String,
    val targetStaffUserId: Long? = null,
    val targetStaffName: String,
    val targetVehicleId: Long,
    val targetVehicleName: String,
    val quantity: Int,
    val qrSerialsCsv: String = "",
    val adminUserId: Long,
    val adminUserName: String,
    val linkedTransferTxId: Long? = null,
    val notes: String = ""
) {
    val qrSerialList: List<String>
        get() = qrSerialsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Dao
interface SivanPurchaseDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBatchIgnore(batch: SivanPurchaseBatchEntity): Long

    @Update
    suspend fun updateBatch(batch: SivanPurchaseBatchEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItemsIgnore(items: List<SivanPurchaseItemEntity>)

    @Update
    suspend fun updateItem(item: SivanPurchaseItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDistributionIgnore(record: SivanDistributionRecordEntity): Long

    @Query("SELECT * FROM sivan_purchase_batches ORDER BY timestampMs DESC")
    fun observeAllBatches(): Flow<List<SivanPurchaseBatchEntity>>

    @Query("SELECT * FROM sivan_purchase_batches WHERE status = 'PENDING_STORE_RECEIVING' ORDER BY timestampMs DESC")
    fun observePendingBatches(): Flow<List<SivanPurchaseBatchEntity>>

    @Query("SELECT * FROM sivan_purchase_items ORDER BY scannedAtMs DESC")
    fun observeAllItems(): Flow<List<SivanPurchaseItemEntity>>

    @Query("SELECT * FROM sivan_distribution_records ORDER BY timestampMs DESC")
    fun observeAllDistributions(): Flow<List<SivanDistributionRecordEntity>>

    @Query("SELECT * FROM sivan_purchase_batches WHERE batchKey = :batchKey LIMIT 1")
    suspend fun getBatchByKey(batchKey: String): SivanPurchaseBatchEntity?

    @Query("SELECT * FROM sivan_purchase_batches ORDER BY timestampMs DESC")
    suspend fun getAllBatchesOnce(): List<SivanPurchaseBatchEntity>

    @Query("SELECT * FROM sivan_purchase_items WHERE batchKey = :batchKey ORDER BY id ASC")
    suspend fun getItemsForBatchOnce(batchKey: String): List<SivanPurchaseItemEntity>

    @Query(
        """
        SELECT * FROM sivan_purchase_items
        WHERE UPPER(qrCodeId) = UPPER(:qrCodeId)
          AND scanOutcome = 'PENDING_STORE_RECEIVING'
        LIMIT 1
        """
    )
    suspend fun getActivePendingItemByQr(qrCodeId: String): SivanPurchaseItemEntity?

    @Query("SELECT * FROM sivan_distribution_records ORDER BY timestampMs DESC")
    suspend fun getAllDistributionsOnce(): List<SivanDistributionRecordEntity>

    @Query("SELECT * FROM sivan_distribution_records WHERE batchKey = :batchKey ORDER BY timestampMs DESC")
    suspend fun getDistributionsForBatchOnce(batchKey: String): List<SivanDistributionRecordEntity>
}
