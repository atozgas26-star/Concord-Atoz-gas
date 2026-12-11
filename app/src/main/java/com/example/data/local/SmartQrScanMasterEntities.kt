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
 * **ONE CENTRAL SMART QR SCAN SYSTEM** (C&A GAS Final Master Update v11.0.0)
 *
 * Replaces duplicate standalone Smart Exchange and old separate Empty Return menus with one
 * unified, QR-first workflow across ALL LPG, Industrial Gas, MCG, and NCC products:
 *  1. Full Cylinder Delivery (Customer Quick Select -> Scan Full QR -> Deliver & update balance)
 *  2. Customer Full Exchange (Customer -> Scan Full QR + Returned Empty QR -> Atomic Exchange)
 *  3. Empty Return Store (2-Phase: Vehicle Empty QR scan -> Store Staff Physical Confirm -> Veh -1 / Store +1)
 *  4. Authorized Empty Collection (Customer/Field Empty QR pickup linked to Customer ID)
 *  5. Pending Empty (Track Customer Pending Empties & verify physical Empty QR return)
 *  6. Full Cylinder Store Exchange (Store Full -1 -> Destination Vehicle Full +1)
 *  7. Full Cylinder Return to Store (2-Phase: Vehicle Full -> Store Verify -> Veh -1 / Store +1)
 *  8. Loading Empty (Store Empty -1 -> Destination Vehicle Empty +1)
 *  9. Vehicle-to-Vehicle Transfer (ONLY inside Smart QR Scan; Full & Empty + Extra Full/Empty)
 */
enum class SmartQrMasterOperation(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val testTagKey: String,
    val requiresCustomer: Boolean = false
) {
    FULL_CYLINDER_DELIVERY(
        title = "Full Cylinder Delivery",
        shortTitle = "Full Delivery",
        subtitle = "Deliver Full QR to Customer",
        testTagKey = "smart_qr_op_full_delivery",
        requiresCustomer = true
    ),
    CUSTOMER_FULL_EXCHANGE(
        title = "Customer Full Exchange",
        shortTitle = "Full Exchange",
        subtitle = "Deliver Full QR + Collect Empty QR",
        testTagKey = "smart_qr_op_customer_full_exchange",
        requiresCustomer = true
    ),
    EMPTY_RETURN_STORE(
        title = "Empty Return Store",
        shortTitle = "Empty → Store",
        subtitle = "Vehicle Empty → Store Confirm (+1)",
        testTagKey = "smart_qr_op_empty_return_store",
        requiresCustomer = false
    ),
    AUTHORIZED_EMPTY_COLLECTION(
        title = "Authorized Empty Collection",
        shortTitle = "Empty Pickup",
        subtitle = "Collect Customer Empty QR",
        testTagKey = "smart_qr_op_authorized_empty_collection",
        requiresCustomer = true
    ),
    PENDING_EMPTY(
        title = "Pending Empty",
        shortTitle = "Pending Empty",
        subtitle = "Track & Verify Pending Empties",
        testTagKey = "smart_qr_op_pending_empty",
        requiresCustomer = true
    ),
    FULL_CYLINDER_STORE_EXCHANGE(
        title = "Full Cylinder Store Exchange",
        shortTitle = "Store → Veh Full",
        subtitle = "Store Full -1 → Vehicle Full +1",
        testTagKey = "smart_qr_op_full_store_exchange",
        requiresCustomer = false
    ),
    FULL_CYLINDER_RETURN_TO_STORE(
        title = "Full Cylinder Return to Store",
        shortTitle = "Full → Store",
        subtitle = "Vehicle Full → Store Verify (+1)",
        testTagKey = "smart_qr_op_full_return_store",
        requiresCustomer = false
    ),
    LOADING_EMPTY(
        title = "Loading Empty",
        shortTitle = "Load Empty",
        subtitle = "Store Empty -1 → Vehicle Empty +1",
        testTagKey = "smart_qr_op_loading_empty",
        requiresCustomer = false
    ),
    VEHICLE_TO_VEHICLE_TRANSFER(
        title = "Vehicle-to-Vehicle Transfer",
        shortTitle = "Vehicle Transfer",
        subtitle = "From → To Vehicle Full & Empty",
        testTagKey = "smart_qr_op_vehicle_transfer",
        requiresCustomer = false
    ),
    SUPPLIER_EMPTY_RETURN(
        title = "Supplier Empty Return",
        shortTitle = "Supplier Return",
        subtitle = "Return Store Empty QR → Supplier",
        testTagKey = "smart_qr_op_supplier_empty_return",
        requiresCustomer = false
    ),
    SUPPLIER_REPLACEMENT(
        title = "Supplier Replacement",
        shortTitle = "Supplier Replace",
        subtitle = "Old Damaged QR → Replacement QR",
        testTagKey = "smart_qr_op_supplier_replacement",
        requiresCustomer = false
    ),
    CUSTOMER_CYLINDER_REPLACEMENT(
        title = "Customer Cylinder Replacement",
        shortTitle = "Customer Replace",
        subtitle = "Old Damaged QR → New QR (Customer)",
        testTagKey = "smart_qr_op_customer_replacement",
        requiresCustomer = true
    )
}

/**
 * Durable before/after balance & audit ledger for every Smart QR Scan movement across LPG,
 * Industrial Gas, MCG, NCC, and all future products. Uses unique [idempotencyKey] to prevent
 * duplicate stock movements during double-taps or offline synchronization.
 */
@Entity(
    tableName = "smart_qr_movement_ledger",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["transactionId"]),
        Index(value = ["operationType"]),
        Index(value = ["businessDate"]),
        Index(value = ["status"]),
        Index(value = ["timestampMs"])
    ]
)
data class SmartQrMovementLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val idempotencyKey: String,
    val transactionId: String,
    val operationType: String, // SmartQrMasterOperation.name
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val qrCodeIdsCsv: String,
    val productSummary: String,
    val brandSummary: String,
    val fromLocationType: String = "",
    val fromVehicleId: Long? = null,
    val fromVehicleName: String = "",
    val toLocationType: String = "",
    val toVehicleId: Long? = null,
    val toVehicleName: String = "",
    val customerName: String = "",
    val fullTransferredQty: Int = 0,
    val emptyTransferredQty: Int = 0,
    val expectedFullQty: Int = 0,
    val expectedEmptyQty: Int = 0,
    val extraFullQty: Int = 0,
    val extraEmptyQty: Int = 0,
    val shortageFullQty: Int = 0,
    val shortageEmptyQty: Int = 0,
    val sourceFullBefore: Int = 0,
    val sourceFullAfter: Int = 0,
    val sourceEmptyBefore: Int = 0,
    val sourceEmptyAfter: Int = 0,
    val destFullBefore: Int = 0,
    val destFullAfter: Int = 0,
    val destEmptyBefore: Int = 0,
    val destEmptyAfter: Int = 0,
    val status: String = "COMPLETED", // COMPLETED, PENDING_STORE_CONFIRM, CONFIRMED, CONFLICT_INVESTIGATION
    val staffId: Long,
    val staffName: String,
    val staffRole: String,
    val confirmedByAdminId: Long? = null,
    val confirmedByAdminName: String = "",
    val confirmedAtMs: Long = 0L,
    val notes: String = "",
    val customerId: Long? = null,
    val customerCode: String = ""
)

/**
 * Pending physical Store receipt queue for **Operation 5: Full Cylinder Return to Store**.
 * Phase 1 records `PENDING_STORE_CONFIRM` without inflating Store Full Stock.
 * Phase 2 Store physical QR verification confirms receipt (`CONFIRMED`), deducting Source Vehicle
 * Full by 1 and adding Store Full by 1 exactly once.
 */
@Entity(
    tableName = "smart_qr_pending_full_returns",
    indices = [
        Index(value = ["returnKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["status"]),
        Index(value = ["sourceVehicleId"]),
        Index(value = ["businessDate"])
    ]
)
data class SmartQrPendingFullReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnKey: String,
    val transactionId: String,
    val qrCodeId: String,
    val productId: Long,
    val productName: String,
    val brandCompany: String,
    val categoryName: String,
    val sourceVehicleId: Long,
    val sourceVehicleName: String,
    val businessDate: String,
    val submittedByUserId: Long,
    val submittedByUserName: String,
    val submittedAtMs: Long = System.currentTimeMillis(),
    val status: String = "PENDING_STORE_CONFIRM", // PENDING_STORE_CONFIRM, CONFIRMED, REJECTED
    val confirmedByUserId: Long? = null,
    val confirmedByUserName: String = "",
    val confirmedAtMs: Long = 0L,
    val notes: String = ""
)

/**
 * Durable offline queue for Smart QR Scan operations with strict [idempotencyKey] deduplication
 * and explicit conflict logging (never silently overwrites stock balances on sync).
 */
@Entity(
    tableName = "smart_qr_offline_queue",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["syncStatus"]),
        Index(value = ["businessDate"]),
        Index(value = ["queuedAtMs"])
    ]
)
data class SmartQrOfflineQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val idempotencyKey: String,
    val operationType: String, // SmartQrMasterOperation.name
    val qrCodeIdsCsv: String,
    val sourceVehicleId: Long? = null,
    val targetVehicleId: Long? = null,
    val customerName: String = "",
    val expectedFullQty: Int = 0,
    val expectedEmptyQty: Int = 0,
    val expectedProductId: Long? = null,
    val expectedBrand: String = "",
    val businessDate: String,
    val actorId: Long,
    val actorName: String,
    val actorRole: String,
    val notes: String = "",
    val syncStatus: String = "QUEUED", // QUEUED, SYNCED, CONFLICT
    val conflictReason: String = "",
    val queuedAtMs: Long = System.currentTimeMillis(),
    val syncedAtMs: Long = 0L,
    val customerId: Long? = null,
    val customerCode: String = ""
)

@Dao
interface SmartQrScanMasterDao {
    // --- Movement Ledger ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLedger(entry: SmartQrMovementLedgerEntity): Long

    @Query("SELECT * FROM smart_qr_movement_ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getLedgerByIdempotencyKey(key: String): SmartQrMovementLedgerEntity?

    @Query("SELECT * FROM smart_qr_movement_ledger ORDER BY timestampMs DESC LIMIT 400")
    fun observeAllLedger(): Flow<List<SmartQrMovementLedgerEntity>>

    @Query("SELECT * FROM smart_qr_movement_ledger ORDER BY timestampMs DESC")
    suspend fun getAllLedgerOnce(): List<SmartQrMovementLedgerEntity>

    // --- Pending Full Returns to Store ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPendingFullReturn(entry: SmartQrPendingFullReturnEntity): Long

    @Update
    suspend fun updatePendingFullReturn(entry: SmartQrPendingFullReturnEntity)

    @Query("SELECT * FROM smart_qr_pending_full_returns WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND status = 'PENDING_STORE_CONFIRM' LIMIT 1")
    suspend fun getActivePendingFullReturnByQr(qrCodeId: String): SmartQrPendingFullReturnEntity?

    @Query("SELECT * FROM smart_qr_pending_full_returns WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) ORDER BY submittedAtMs DESC LIMIT 1")
    suspend fun getLatestPendingFullReturnByQr(qrCodeId: String): SmartQrPendingFullReturnEntity?

    @Query("SELECT * FROM smart_qr_pending_full_returns WHERE status = 'PENDING_STORE_CONFIRM' ORDER BY submittedAtMs DESC")
    fun observeActivePendingFullReturns(): Flow<List<SmartQrPendingFullReturnEntity>>

    @Query("SELECT * FROM smart_qr_pending_full_returns ORDER BY submittedAtMs DESC")
    suspend fun getAllPendingFullReturnsOnce(): List<SmartQrPendingFullReturnEntity>

    // --- Offline Sync Queue ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOfflineQueueIgnore(entry: SmartQrOfflineQueueEntity): Long

    @Update
    suspend fun updateOfflineQueue(entry: SmartQrOfflineQueueEntity)

    @Query("SELECT * FROM smart_qr_offline_queue WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getOfflineQueueByKey(key: String): SmartQrOfflineQueueEntity?

    @Query("SELECT * FROM smart_qr_offline_queue WHERE syncStatus = 'QUEUED' ORDER BY queuedAtMs ASC")
    suspend fun getQueuedOfflineItemsOnce(): List<SmartQrOfflineQueueEntity>

    @Query("SELECT * FROM smart_qr_offline_queue ORDER BY queuedAtMs DESC LIMIT 200")
    fun observeAllOfflineQueue(): Flow<List<SmartQrOfflineQueueEntity>>

    @Query("SELECT * FROM smart_qr_offline_queue ORDER BY queuedAtMs DESC")
    suspend fun getAllOfflineQueueOnce(): List<SmartQrOfflineQueueEntity>
}
