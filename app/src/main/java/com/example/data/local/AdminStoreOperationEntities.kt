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
 * All 14 Admin Store Operations supported inside the unified Admin Store Operations module (v9.5.0).
 * Every write operation supports QR scanning, authorized manual batch entries, multi-product line items,
 * automatic Full/Empty stock & exchange balance calculation, and single final `SAVE ENTRY`.
 */
enum class AdminStoreOpType(
    val title: String,
    val shortTitle: String,
    val description: String,
    val requiresVehicle: Boolean = false,
    val requiresPartyName: Boolean = false,
    val partyLabel: String = "",
    val supportsFullQty: Boolean = true,
    val supportsEmptyQty: Boolean = true,
    val isExchange: Boolean = false,
    val isHistoryTab: Boolean = false,
    val isAdjustmentOrLoss: Boolean = false
) {
    STORE_STOCK_IN(
        title = "Store Stock In",
        shortTitle = "Stock In",
        description = "Add Full and/or Empty cylinders into Main Store stock"
    ),
    STORE_STOCK_OUT(
        title = "Store Stock Out",
        shortTitle = "Stock Out",
        description = "Dispatch Full and/or Empty cylinders out of Main Store"
    ),
    PURCHASE_ENTRY(
        title = "Purchase Entry",
        shortTitle = "Purchase",
        description = "Record supplier Full / Empty cylinder purchase inward",
        requiresPartyName = true,
        partyLabel = "Supplier / Purchase Company"
    ),
    SUPPLIER_ENTRY(
        title = "Supplier Entry",
        shortTitle = "Supplier",
        description = "Receive refilled Full cylinders & dispatch Empties to supplier plant",
        requiresPartyName = true,
        partyLabel = "Supplier Name"
    ),
    SALES_ENTRY(
        title = "Sales Entry",
        shortTitle = "Sales",
        description = "Direct Store cylinder sales dispatch to customer",
        requiresPartyName = true,
        partyLabel = "Customer Name"
    ),
    FULL_CYLINDER_RECEIVE(
        title = "Full Cylinder Receive",
        shortTitle = "Full Receive",
        description = "Receive Full cylinders into Main Store inventory",
        supportsEmptyQty = false
    ),
    EMPTY_CYLINDER_RETURN(
        title = "Empty Cylinder Return",
        shortTitle = "Empty Return",
        description = "Collect returned Empty cylinders into Main Store",
        supportsFullQty = false
    ),
    FULL_EMPTY_EXCHANGE(
        title = "Full / Empty Exchange",
        shortTitle = "Exchange",
        description = "Give Full cylinders & receive Empty cylinders with automatic balance calculation",
        requiresPartyName = true,
        partyLabel = "Customer Name",
        isExchange = true
    ),
    STORE_TO_VEHICLE_TRANSFER(
        title = "Store-to-Vehicle Transfer",
        shortTitle = "Store → Veh",
        description = "Atomically deduct Main Store stock and add to target Vehicle",
        requiresVehicle = true
    ),
    VEHICLE_TO_STORE_TRANSFER(
        title = "Vehicle-to-Store Transfer",
        shortTitle = "Veh → Store",
        description = "Atomically deduct Vehicle Full/Empty stock and return to Main Store",
        requiresVehicle = true
    ),
    STOCK_ADJUSTMENT(
        title = "Stock Adjustment",
        shortTitle = "Adjustment",
        description = "Admin-only Full / Empty stock reconciliation with mandatory audit reason",
        isAdjustmentOrLoss = true
    ),
    DAMAGED_STOCK_ENTRY(
        title = "Damaged Stock Entry",
        shortTitle = "Damaged",
        description = "Log damaged cylinders in Main Store with full audit trail",
        supportsEmptyQty = false,
        isAdjustmentOrLoss = true
    ),
    MISSING_STOCK_ENTRY(
        title = "Missing Stock Entry",
        shortTitle = "Missing",
        description = "Record missing Full / Empty cylinders deducted with mandatory audit trail",
        isAdjustmentOrLoss = true
    ),
    STORE_STOCK_HISTORY(
        title = "Store Stock History",
        shortTitle = "History",
        description = "Review all committed Admin Store Operation batches & sync status",
        isHistoryTab = true
    );

    companion object {
        val executableEntries: List<AdminStoreOpType> = entries.filterNot { it.isHistoryTab }

        fun fromRaw(raw: String?): AdminStoreOpType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: STORE_STOCK_IN
    }
}

/**
 * Permitted Staff manual operations that Admin can selectively authorize when unlocking
 * `STAFF MANUAL ENTRY ACCESS` via Admin Password Verification.
 */
enum class StaffManualOperationScope(val code: String, val label: String) {
    MANUAL_CUSTOMER_DELIVERY("MANUAL_CUSTOMER_DELIVERY", "Manual Delivery Entry"),
    MANUAL_EXCHANGE_QTY("MANUAL_EXCHANGE_QTY", "Manual Full / Empty Exchange Qty"),
    MANUAL_VEHICLE_TRANSFER("MANUAL_VEHICLE_TRANSFER", "Manual Vehicle Transfer Qty"),
    MANUAL_EMPTY_RETURN("MANUAL_EMPTY_RETURN", "Manual Empty Return Entry");

    companion object {
        val ALL_CSV: String = entries.joinToString(",") { it.code }

        fun parseCsv(csv: String?): Set<StaffManualOperationScope> {
            if (csv.isNullOrBlank()) return emptySet()
            return csv.split(",")
                .map { it.trim() }
                .mapNotNull { token -> entries.firstOrNull { it.code.equals(token, ignoreCase = true) } }
                .toSet()
        }

        fun toCsv(scopes: Set<StaffManualOperationScope>): String =
            entries.filter { it in scopes }.joinToString(",") { it.code }
    }
}

enum class AdminStoreOpSyncStatus(val label: String) {
    PENDING("Pending"),
    SYNCED("Synced"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): AdminStoreOpSyncStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * One product line inside a multi-product Admin Store Operations batch before saving.
 */
data class AdminStoreOpLineItem(
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val productCategory: ProductCategory,
    val fullQty: Int = 0,
    val emptyQty: Int = 0,
    val isAdjustmentIncrease: Boolean = true,
    val currentStoreFull: Int = 0,
    val currentStoreEmpty: Int = 0,
    val currentVehicleFull: Int = 0,
    val currentVehicleEmpty: Int = 0,
    val scannedQrCodes: List<String> = emptyList(),
    val entrySource: String = "MANUAL" // QR_SCAN or MANUAL
) {
    /** For Full / Empty Exchange: outstanding empty cylinders owed by customer (fullOut - emptyIn). */
    val exchangeBalance: Int get() = fullQty - emptyQty
    val totalCylinders: Int get() = fullQty + emptyQty
}

object AdminStoreOpBatchHelper {
    fun encodeItemsJson(items: List<AdminStoreOpLineItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("productId", item.productId)
            obj.put("productName", item.productName)
            obj.put("categoryName", item.categoryName)
            obj.put("fullQty", item.fullQty)
            obj.put("emptyQty", item.emptyQty)
            obj.put("isAdjustmentIncrease", item.isAdjustmentIncrease)
            obj.put("exchangeBalance", item.exchangeBalance)
            obj.put("entrySource", item.entrySource)
            obj.put("scannedQrCodes", JSONArray(item.scannedQrCodes))
            arr.put(obj)
        }
        return arr.toString()
    }

    fun buildSummary(opType: AdminStoreOpType, items: List<AdminStoreOpLineItem>): String {
        if (items.isEmpty()) return "No products"
        return items.joinToString("; ") { item ->
            when {
                opType.isExchange -> "${item.productName} (Full Out ${item.fullQty}, Empty In ${item.emptyQty}, Bal ${item.exchangeBalance})"
                opType == AdminStoreOpType.STOCK_ADJUSTMENT -> {
                    val sign = if (item.isAdjustmentIncrease) "+" else "-"
                    "${item.productName} (${sign}${item.fullQty}F / ${sign}${item.emptyQty}E)"
                }
                item.fullQty > 0 && item.emptyQty > 0 -> "${item.productName} (${item.fullQty}F, ${item.emptyQty}E)"
                item.fullQty > 0 -> "${item.productName} (${item.fullQty} Full)"
                else -> "${item.productName} (${item.emptyQty} Empty)"
            }
        }
    }
}

/**
 * Durable multi-product batch record for Admin Store Operations (v9.5.0).
 * Supports offline queuing, idempotent sync via unique `batchKey` and `referenceNumber`,
 * automatic Full/Empty/Exchange balance totals, and device-level audit traceability.
 */
@Entity(
    tableName = "admin_store_op_batches",
    indices = [
        Index(value = ["batchKey"], unique = true),
        Index(value = ["referenceNumber"], unique = true),
        Index(value = ["operationType"]),
        Index(value = ["businessDate"]),
        Index(value = ["syncStatus"]),
        Index(value = ["timestampMs"]),
        Index(value = ["remoteId"], unique = true)
    ]
)
data class AdminStoreOpBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchKey: String,
    val referenceNumber: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val operationType: String,
    val actorId: Long,
    val actorName: String,
    val actorRole: String,
    val deviceInfo: String = "Android",
    val sourceLabel: String = "Main Store",
    val destinationLabel: String = "Main Store",
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val partyName: String = "",
    val entryMode: String = "MIXED", // QR_SCAN, MANUAL, MIXED
    val totalProducts: Int,
    val totalFullQty: Int,
    val totalEmptyQty: Int,
    val exchangeBalanceQty: Int = 0,
    val scannedQrCount: Int = 0,
    val summaryText: String,
    val itemsJson: String = "[]",
    val notes: String = "",
    val syncStatus: String = AdminStoreOpSyncStatus.PENDING.name,
    val syncError: String = "",
    val remoteId: String? = null
) {
    val parsedOperationType: AdminStoreOpType
        get() = AdminStoreOpType.fromRaw(operationType)

    val parsedSyncStatus: AdminStoreOpSyncStatus
        get() = AdminStoreOpSyncStatus.fromRaw(syncStatus)
}

@Dao
interface AdminStoreOpBatchDao {
    @Query("SELECT * FROM admin_store_op_batches ORDER BY timestampMs DESC LIMIT :limit")
    fun observeAllBatches(limit: Int = 300): Flow<List<AdminStoreOpBatchEntity>>

    @Query("SELECT * FROM admin_store_op_batches ORDER BY timestampMs DESC")
    suspend fun getAllBatchesOnce(): List<AdminStoreOpBatchEntity>

    @Query("SELECT * FROM admin_store_op_batches WHERE batchKey = :batchKey LIMIT 1")
    suspend fun getByBatchKey(batchKey: String): AdminStoreOpBatchEntity?

    @Query("SELECT * FROM admin_store_op_batches WHERE syncStatus != 'SYNCED' ORDER BY timestampMs ASC")
    suspend fun getPendingOrFailedOnce(): List<AdminStoreOpBatchEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AdminStoreOpBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: AdminStoreOpBatchEntity): Long

    @Query(
        "UPDATE admin_store_op_batches SET syncStatus = :syncStatus, syncError = :syncError, remoteId = :remoteId WHERE batchKey = :batchKey"
    )
    suspend fun updateSyncState(
        batchKey: String,
        syncStatus: String,
        syncError: String,
        remoteId: String?
    )
}
