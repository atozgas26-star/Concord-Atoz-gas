package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * All 13 simple Staff Smart QR operations using one scanner and one reusable transaction form.
 * Each operation is bound to an Admin-controlled StaffFeaturePermission so Staff only sees and
 * executes explicitly authorized operations.
 */
enum class StaffQrOperationType(
    val label: String,
    val shortLabel: String,
    val requiredPermission: StaffFeaturePermission,
    val requiresCustomer: Boolean = false,
    val requiresLpgCompany: Boolean = false,
    val requiresTargetVehicle: Boolean = false,
    val isStoreScope: Boolean = false,
    val tracksEmptyCylinder: Boolean = false
) {
    VEHICLE_LOADING(
        label = "Vehicle Loading",
        shortLabel = "Load Vehicle",
        requiredPermission = StaffFeaturePermission.DELIVERY_ENTRIES
    ),
    VEHICLE_UNLOADING(
        label = "Vehicle Unloading",
        shortLabel = "Unload Vehicle",
        requiredPermission = StaffFeaturePermission.FULL_RETURN_TO_STORE
    ),
    CUSTOMER_DELIVERY(
        label = "Customer Delivery",
        shortLabel = "Cust Delivery",
        requiredPermission = StaffFeaturePermission.FULL_OUT,
        requiresCustomer = true
    ),
    CUSTOMER_EXCHANGE(
        label = "Customer Exchange",
        shortLabel = "Cust Exchange",
        requiredPermission = StaffFeaturePermission.CUSTOMER_EXCHANGE,
        requiresCustomer = true,
        tracksEmptyCylinder = true
    ),
    LPG_EXCHANGE(
        label = "LPG Exchange",
        shortLabel = "LPG Exchange",
        requiredPermission = StaffFeaturePermission.LPG_EXCHANGE,
        requiresCustomer = true,
        requiresLpgCompany = true,
        tracksEmptyCylinder = true
    ),
    INDUSTRIAL_GAS_EXCHANGE(
        label = "Industrial Gas Exchange",
        shortLabel = "Ind Exchange",
        requiredPermission = StaffFeaturePermission.INDUSTRIAL_DELIVERY,
        requiresCustomer = true,
        tracksEmptyCylinder = true
    ),
    FULL_RETURN_TO_STORE(
        label = "Full Return to Store",
        shortLabel = "Full Return",
        requiredPermission = StaffFeaturePermission.FULL_RETURN_TO_STORE
    ),
    EMPTY_RETURN(
        label = "Empty Return",
        shortLabel = "Empty Return",
        requiredPermission = StaffFeaturePermission.EMPTY_IN,
        tracksEmptyCylinder = true
    ),
    STOCK_OUT(
        label = "Stock Out",
        shortLabel = "Stock Out",
        requiredPermission = StaffFeaturePermission.FULL_OUT,
        requiresCustomer = true
    ),
    STOCK_IN(
        label = "Stock In",
        shortLabel = "Stock In",
        requiredPermission = StaffFeaturePermission.PURCHASE_ENTRY,
        isStoreScope = true
    ),
    STORE_TRANSFER(
        label = "Store Transfer",
        shortLabel = "Store Transfer",
        requiredPermission = StaffFeaturePermission.STORE_TRANSFER,
        isStoreScope = true
    ),
    VEHICLE_TRANSFER(
        label = "Vehicle Transfer",
        shortLabel = "Vehicle Transfer",
        requiredPermission = StaffFeaturePermission.VEHICLE_TRANSFER,
        requiresTargetVehicle = true
    ),
    STOCK_VERIFICATION(
        label = "Stock Verification",
        shortLabel = "Stock Verify",
        requiredPermission = StaffFeaturePermission.STOCK_VERIFICATION
    );

    companion object {
        fun fromNameOrNull(raw: String?): StaffQrOperationType? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class StaffQrBatchSyncStatus(val label: String) {
    PENDING("Pending"),
    SYNCED("Synced"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): StaffQrBatchSyncStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * Product identified immediately after scanning a QR code.
 */
data class StaffQrScannedProductInfo(
    val rawQrCode: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val productCategory: ProductCategory,
    val vehicleFullStock: Int,
    val vehicleEmptyStock: Int,
    val storeFullStock: Int,
    val storeEmptyStock: Int,
    val matchedCylinderQrId: String? = null
)

/**
 * Single grouped line item inside an active Staff Smart QR Batch session.
 * Repeated scans of the same product automatically merge and increment quantity.
 */
data class StaffQrBatchDraftItem(
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val productCategory: ProductCategory,
    val quantity: Int,
    val availableVehicleFull: Int,
    val availableVehicleEmpty: Int,
    val availableStoreFull: Int,
    val availableStoreEmpty: Int,
    val scannedQrCodes: List<String> = emptyList(),
    val returnedEmptyQty: Int = quantity
)

/**
 * Pure helper operations for automatic product grouping, quantity updates, removal,
 * totals calculation, and summary/JSON serialization.
 */
object StaffQrBatchGrouper {
    fun addOrGroupScan(
        current: List<StaffQrBatchDraftItem>,
        scanned: StaffQrScannedProductInfo,
        addQuantity: Int = 1
    ): List<StaffQrBatchDraftItem> {
        val safeQty = addQuantity.coerceAtLeast(1)
        val idx = current.indexOfFirst { it.productId == scanned.productId }
        val normalizedQr = scanned.rawQrCode.trim()
        return if (idx >= 0) {
            current.mapIndexed { i, item ->
                if (i == idx) {
                    val mergedQrs = if (normalizedQr.isNotEmpty() && normalizedQr !in item.scannedQrCodes) {
                        item.scannedQrCodes + normalizedQr
                    } else {
                        item.scannedQrCodes
                    }
                    val nextQty = (item.quantity + safeQty).coerceAtMost(100_000)
                    item.copy(
                        quantity = nextQty,
                        returnedEmptyQty = nextQty,
                        availableVehicleFull = scanned.vehicleFullStock,
                        availableVehicleEmpty = scanned.vehicleEmptyStock,
                        availableStoreFull = scanned.storeFullStock,
                        availableStoreEmpty = scanned.storeEmptyStock,
                        scannedQrCodes = mergedQrs
                    )
                } else {
                    item
                }
            }
        } else {
            current + StaffQrBatchDraftItem(
                productId = scanned.productId,
                productName = scanned.productName,
                categoryName = scanned.categoryName,
                productCategory = scanned.productCategory,
                quantity = safeQty,
                availableVehicleFull = scanned.vehicleFullStock,
                availableVehicleEmpty = scanned.vehicleEmptyStock,
                availableStoreFull = scanned.storeFullStock,
                availableStoreEmpty = scanned.storeEmptyStock,
                scannedQrCodes = if (normalizedQr.isNotEmpty()) listOf(normalizedQr) else emptyList(),
                returnedEmptyQty = safeQty
            )
        }
    }

    fun updateQuantity(
        current: List<StaffQrBatchDraftItem>,
        productId: Long,
        newQuantity: Int
    ): List<StaffQrBatchDraftItem> {
        if (newQuantity <= 0) return current.filterNot { it.productId == productId }
        val clamped = newQuantity.coerceAtMost(100_000)
        return current.map { item ->
            if (item.productId == productId) {
                item.copy(quantity = clamped, returnedEmptyQty = clamped)
            } else {
                item
            }
        }
    }

    fun removeProduct(
        current: List<StaffQrBatchDraftItem>,
        productId: Long
    ): List<StaffQrBatchDraftItem> = current.filterNot { it.productId == productId }

    fun totalProducts(items: List<StaffQrBatchDraftItem>): Int = items.size

    fun totalQuantity(items: List<StaffQrBatchDraftItem>): Int = items.sumOf { it.quantity }

    fun buildReadableSummary(items: List<StaffQrBatchDraftItem>): String =
        items.joinToString(", ") { "${it.productName} – ${it.quantity}" }

    fun encodeItemsJson(
        items: List<StaffQrBatchDraftItem>,
        discrepanciesByProductId: Map<Long, Int> = emptyMap()
    ): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("productId", item.productId)
            obj.put("productName", item.productName)
            obj.put("categoryName", item.categoryName)
            obj.put("quantity", item.quantity)
            obj.put("availableVehicleFull", item.availableVehicleFull)
            obj.put("availableVehicleEmpty", item.availableVehicleEmpty)
            discrepanciesByProductId[item.productId]?.let { diff ->
                obj.put("discrepancy", diff)
            }
            arr.put(obj)
        }
        return arr.toString()
    }
}

/**
 * Durable local & cloud-synced record of every Staff Smart QR Batch Entry.
 * Supports atomic offline queuing, idempotent duplicate prevention via unique batchKey,
 * Pending / Synced / Failed tracking, Admin audit & discrepancy review, and Owner read-only visibility.
 */
@Entity(
    tableName = "staff_qr_batch_entries",
    indices = [
        Index(value = ["batchKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["syncStatus"]),
        Index(value = ["timestampMs"]),
        Index(value = ["remoteId"], unique = true)
    ]
)
data class StaffQrBatchEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchKey: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val operationType: String,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val targetVehicleId: Long? = null,
    val targetVehicleName: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val lpgReturnCompany: String = "",
    val totalProducts: Int,
    val totalQuantity: Int,
    val itemsSummary: String,
    val itemsJson: String = "[]",
    val discrepancySummary: String = "",
    val hasDiscrepancy: Boolean = false,
    val notes: String = "",
    val syncStatus: String = StaffQrBatchSyncStatus.PENDING.name,
    val syncError: String = "",
    val remoteId: String? = null
) {
    val parsedSyncStatus: StaffQrBatchSyncStatus
        get() = StaffQrBatchSyncStatus.fromRaw(syncStatus)

    val parsedOperationType: StaffQrOperationType?
        get() = StaffQrOperationType.fromNameOrNull(operationType)
}

@Dao
interface StaffQrBatchDao {
    @Query("SELECT * FROM staff_qr_batch_entries ORDER BY timestampMs DESC LIMIT :limit")
    fun observeAllBatches(limit: Int = 300): Flow<List<StaffQrBatchEntryEntity>>

    @Query("SELECT * FROM staff_qr_batch_entries WHERE staffId = :staffId ORDER BY timestampMs DESC LIMIT :limit")
    fun observeBatchesForStaff(staffId: Long, limit: Int = 200): Flow<List<StaffQrBatchEntryEntity>>

    @Query("SELECT * FROM staff_qr_batch_entries ORDER BY timestampMs DESC")
    suspend fun getAllBatchesOnce(): List<StaffQrBatchEntryEntity>

    @Query("SELECT * FROM staff_qr_batch_entries WHERE batchKey = :batchKey LIMIT 1")
    suspend fun getByBatchKey(batchKey: String): StaffQrBatchEntryEntity?

    @Query("SELECT * FROM staff_qr_batch_entries WHERE syncStatus != 'SYNCED' ORDER BY timestampMs ASC")
    suspend fun getPendingOrFailedOnce(): List<StaffQrBatchEntryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: StaffQrBatchEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entry: StaffQrBatchEntryEntity): Long

    @Query(
        "UPDATE staff_qr_batch_entries SET syncStatus = :syncStatus, syncError = :syncError, remoteId = :remoteId WHERE batchKey = :batchKey"
    )
    suspend fun updateSyncState(
        batchKey: String,
        syncStatus: String,
        syncError: String,
        remoteId: String?
    )
}
