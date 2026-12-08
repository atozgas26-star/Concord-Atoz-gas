package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.ProductCategory
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow

/**
 * Permanent physical cylinder QR identity table.
 * Rule: ONE physical cylinder = ONE permanent QR sticker = ONE unique qrCodeId
 * that works seamlessly across EVERY Staff and Admin QR folder.
 */
@Entity(
    tableName = "cylinder_qr_registry",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["locationType"]),
        Index(value = ["vehicleId"])
    ]
)
data class CylinderQrEntity(
    @PrimaryKey val qrCodeId: String,
    val companyName: String = "C&A GAS",
    val productId: Long,
    val productName: String,
    val cylinderSize: String = "",
    val gasCategory: ProductCategory = ProductCategory.INDUSTRIAL_GAS,
    val fillStatus: CylinderFillStatus = CylinderFillStatus.FULL,
    val locationType: CylinderLocationType = CylinderLocationType.MAIN_STORE,
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val customerName: String = "",
    val supplierName: String = "",
    val isPendingEmptyReturn: Boolean = false,
    val isActive: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val lastOperationSummary: String = "Registered",
    val cylinderIdentityId: String = "",
    val replacedByQrCodeId: String = "",
    val physicalSerialNumber: String = "",
    val responsibleStaffId: Long? = null,
    val responsibleStaffName: String = "",
    val lastTransactionRef: String = "",
    val lifecycleStatus: String = "",
    val ownerCustomerName: String = ""
) {
    val effectiveCylinderId: String
        get() = cylinderIdentityId.ifBlank { qrCodeId }

    /**
     * Resolves the authoritative controlled lifecycle status for both newly updated and
     * pre-existing legacy QR registrations without altering any existing records.
     */
    val resolvedLifecycleStatus: com.example.data.model.CylinderLifecycleStatus
        get() = com.example.data.model.CylinderLifecycleStatus.fromRawOrNull(lifecycleStatus)
            ?: when {
                locationType == CylinderLocationType.DAMAGED_QUARANTINE || fillStatus == CylinderFillStatus.DAMAGED ->
                    com.example.data.model.CylinderLifecycleStatus.DAMAGED_QUARANTINE
                locationType == CylinderLocationType.OLD_EMPTY_COLLECTION ->
                    com.example.data.model.CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED
                locationType == CylinderLocationType.PENDING_EMPTY_RETURN ||
                    (isPendingEmptyReturn && fillStatus == CylinderFillStatus.EMPTY) ->
                    com.example.data.model.CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE
                locationType == CylinderLocationType.REFILL_PLANT ->
                    com.example.data.model.CylinderLifecycleStatus.AT_REFILL_PLANT
                fillStatus == CylinderFillStatus.FULL &&
                    (locationType == CylinderLocationType.MAIN_STORE || locationType == CylinderLocationType.VEHICLE) ->
                    com.example.data.model.CylinderLifecycleStatus.AVAILABLE_FULL
                fillStatus == CylinderFillStatus.FULL && locationType == CylinderLocationType.CUSTOMER ->
                    com.example.data.model.CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER
                fillStatus == CylinderFillStatus.EMPTY && locationType == CylinderLocationType.MAIN_STORE ->
                    com.example.data.model.CylinderLifecycleStatus.STORE_EMPTY_RECEIVED
                else -> com.example.data.model.CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER
            }

    val locationDisplayLabel: String
        get() = when (locationType) {
            CylinderLocationType.MAIN_STORE -> "Main Store"
            CylinderLocationType.VEHICLE -> if (vehicleName.isNotBlank()) "Vehicle: $vehicleName" else "Vehicle"
            CylinderLocationType.CUSTOMER -> if (customerName.isNotBlank()) "Customer: $customerName" else "Customer"
            CylinderLocationType.REFILL_PLANT -> if (supplierName.isNotBlank()) "Refill Plant: $supplierName" else "Refill Plant"
            CylinderLocationType.SUPPLIER -> if (supplierName.isNotBlank()) "Supplier: $supplierName" else "Supplier"
            CylinderLocationType.PENDING_EMPTY_RETURN -> if (customerName.isNotBlank()) "Pending Empty Return ($customerName)" else "Pending Empty Return"
            CylinderLocationType.DAMAGED_QUARANTINE -> "Damaged / Quarantine"
            CylinderLocationType.OLD_EMPTY_COLLECTION -> "Old Empty Collection"
        }
}

/**
 * Immutable audit log & individual cylinder lifecycle history for every confirmed QR scan.
 * Enforces unique [scanSessionKey] to guarantee zero duplicate scans / double transactions.
 */
@Entity(
    tableName = "cylinder_qr_scan_logs",
    indices = [
        Index(value = ["scanSessionKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["businessDate"]),
        Index(value = ["timestampMs"])
    ]
)
data class CylinderQrScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanSessionKey: String,
    val qrCodeId: String,
    val operationCode: String,
    val operationTitle: String,
    val role: UserRole,
    val actorId: Long,
    val actorName: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val productId: Long,
    val productName: String,
    val beforeStatus: String,
    val afterStatus: String,
    val stockMovementSummary: String,
    val linkedTransactionId: Long? = null,
    val counterpartyName: String = "",
    val notes: String = ""
)

@Dao
interface QrCylinderDao {
    @Query("SELECT * FROM cylinder_qr_registry WHERE isActive = 1 ORDER BY updatedAtMs DESC")
    fun observeAllActiveCylinders(): Flow<List<CylinderQrEntity>>

    @Query("SELECT * FROM cylinder_qr_registry ORDER BY updatedAtMs DESC")
    fun observeAllCylindersIncludingRetired(): Flow<List<CylinderQrEntity>>

    @Query("SELECT * FROM cylinder_qr_registry ORDER BY updatedAtMs DESC")
    suspend fun getAllOnce(): List<CylinderQrEntity>

    @Query("SELECT * FROM cylinder_qr_registry WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) LIMIT 1")
    suspend fun getByQrCodeId(qrCodeId: String): CylinderQrEntity?

    @Query("SELECT * FROM cylinder_qr_registry WHERE UPPER(cylinderIdentityId) = UPPER(:identityId) OR UPPER(qrCodeId) = UPPER(:identityId) ORDER BY updatedAtMs DESC")
    suspend fun getByIdentityIdOnce(identityId: String): List<CylinderQrEntity>

    @Query("SELECT * FROM cylinder_qr_registry WHERE physicalSerialNumber != '' AND UPPER(physicalSerialNumber) = UPPER(:physicalSerial) ORDER BY isActive DESC, updatedAtMs DESC")
    suspend fun getByPhysicalSerialOnce(physicalSerial: String): List<CylinderQrEntity>

    @Query("SELECT * FROM cylinder_qr_registry WHERE vehicleId = :vehicleId AND isActive = 1 ORDER BY updatedAtMs DESC")
    fun observeByVehicle(vehicleId: Long): Flow<List<CylinderQrEntity>>

    @Query("SELECT * FROM cylinder_qr_registry WHERE vehicleId = :vehicleId AND isActive = 1 ORDER BY updatedAtMs DESC")
    suspend fun getActiveByVehicleOnce(vehicleId: Long): List<CylinderQrEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(cylinder: CylinderQrEntity): Long

    @Update
    suspend fun update(cylinder: CylinderQrEntity)

    @Query("SELECT COUNT(*) FROM cylinder_qr_registry WHERE isActive = 1")
    suspend fun countActive(): Int
}

@Dao
interface QrScanLogDao {
    @Query("SELECT * FROM cylinder_qr_scan_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<CylinderQrScanLogEntity>>

    @Query("SELECT * FROM cylinder_qr_scan_logs WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) ORDER BY timestampMs DESC")
    fun observeHistoryForCylinder(qrCodeId: String): Flow<List<CylinderQrScanLogEntity>>

    @Query("SELECT * FROM cylinder_qr_scan_logs WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) ORDER BY timestampMs DESC")
    suspend fun getHistoryForCylinderOnce(qrCodeId: String): List<CylinderQrScanLogEntity>

    @Query("SELECT * FROM cylinder_qr_scan_logs WHERE UPPER(qrCodeId) IN (:qrCodeIdsUpper) ORDER BY timestampMs DESC")
    suspend fun getHistoryForQrSetOnce(qrCodeIdsUpper: List<String>): List<CylinderQrScanLogEntity>

    @Query("SELECT * FROM cylinder_qr_scan_logs WHERE scanSessionKey = :sessionKey LIMIT 1")
    suspend fun getBySessionKey(sessionKey: String): CylinderQrScanLogEntity?

    @Query("SELECT * FROM cylinder_qr_scan_logs WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND operationCode = :operationCode ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLatestForCylinderAndOperation(qrCodeId: String, operationCode: String): CylinderQrScanLogEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(log: CylinderQrScanLogEntity): Long
}
