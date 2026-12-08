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
 * 1. Damaged QR Sticker Replacement History (Section 14).
 * Works for BOTH Full and Empty cylinders.
 * Preserves original cylinderIdentityId, product, brand, size, Full/Empty status, location, and movement history.
 * Creates ZERO stock change and ZERO new physical cylinder.
 */
@Entity(
    tableName = "qr_replacement_history",
    indices = [
        Index(value = ["replacementCode"], unique = true),
        Index(value = ["cylinderIdentityId"]),
        Index(value = ["oldQrCodeId"]),
        Index(value = ["newQrCodeId"]),
        Index(value = ["status"]),
        Index(value = ["timestampMs"])
    ]
)
data class QrReplacementHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val replacementCode: String,
    val cylinderIdentityId: String,
    val oldQrCodeId: String,
    val newQrCodeId: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandCompany: String,
    val cylinderSize: String,
    val fillStatus: String, // FULL or EMPTY
    val locationType: String,
    val locationLabel: String,
    val oldQrReadable: Boolean = true,
    val requiresAdminVerification: Boolean = false,
    val status: String = "COMPLETED", // COMPLETED, PENDING_ADMIN_VERIFICATION, REJECTED
    val staffId: Long,
    val staffName: String,
    val verifiedByAdminName: String = "",
    val verifiedAtMs: Long = 0L,
    val reason: String = "Damaged QR sticker replaced",
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 2. Dedicated JINU – REFILLING Tracking Table (Section 9).
 * Tracks every Empty cylinder taken out from Store for external Refill and every Full cylinder returned to Store.
 * Prevents duplicate returns and blocks returning cylinders that were never issued for Refill.
 */
@Entity(
    tableName = "jinu_refill_orders",
    indices = [
        Index(value = ["refillOrderKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["status"]),
        Index(value = ["staffId"]),
        Index(value = ["issuedAtMs"])
    ]
)
data class JinuRefillOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val refillOrderKey: String,
    val refillBatchCode: String,
    val qrCodeId: String,
    val cylinderIdentityId: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandCompany: String = "C&A GAS",
    val cylinderSize: String = "",
    val supplierPlantName: String = "Refill Plant",
    val staffId: Long,
    val staffName: String,
    val businessDate: String,
    val issuedAtMs: Long = System.currentTimeMillis(),
    val returnedAtMs: Long = 0L,
    val returnedByStaffId: Long = 0L,
    val returnedByStaffName: String = "",
    val status: String = "SENT_FOR_REFILL", // SENT_FOR_REFILL, RETURNED_FULL
    val issueTxId: Long? = null,
    val returnTxId: Long? = null,
    val notes: String = ""
)

/**
 * 3. Customer Empty Cylinder Pending Tracker (Section 10).
 * Automatically created when Customer Cylinder Exchange has Empty Returned < Full Delivered.
 * Supports partial and complete Empty Pending Return via QR scanning.
 * Unreturned empty cylinders NEVER count as available Store Stock.
 */
@Entity(
    tableName = "customer_empty_pending_records",
    indices = [
        Index(value = ["recordKey"], unique = true),
        Index(value = ["customerName"]),
        Index(value = ["status"]),
        Index(value = ["staffId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class CustomerEmptyPendingRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordKey: String,
    val exchangeBatchCode: String,
    val customerName: String,
    val customerPhone: String = "",
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandCompany: String = "C&A GAS",
    val cylinderSize: String = "",
    val fullDeliveredQty: Int,
    val emptyReceivedQty: Int,
    val emptyPendingQty: Int,
    val deliveredQrIdsCsv: String = "",
    val returnedQrIdsCsv: String = "",
    val vehicleId: Long? = null,
    val vehicleName: String = "",
    val staffId: Long,
    val staffName: String,
    val businessDate: String,
    val status: String = "OPEN", // OPEN, PARTIAL, CLEARED
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val customerId: Long? = null,
    val customerCode: String = ""
)

/**
 * 4. Dedicated OLD EMPTY COLLECTOR Records (Sections 11 & 15).
 * Strictly separated from Customer Exchange, JINU Refill, Purchase Entry, and Empty Pending Return.
 * Collected Old Empty cylinders — including newly registered ones using Staff's unused Spare QR —
 * are NEVER automatically added to usable Store Stock until authorized Admin verification & processing.
 */
@Entity(
    tableName = "old_empty_collections",
    indices = [
        Index(value = ["collectionKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["verificationStatus"]),
        Index(value = ["staffId"]),
        Index(value = ["collectedAtMs"])
    ]
)
data class OldEmptyCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionKey: String,
    val collectionBatchCode: String,
    val qrCodeId: String,
    val cylinderIdentityId: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandCompany: String = "C&A GAS",
    val cylinderSize: String = "",
    val sourceCustomerName: String = "",
    val sourcePhone: String = "",
    val staffId: Long,
    val staffName: String,
    val businessDate: String,
    val registrationType: String = "EXISTING_QR", // EXISTING_QR, NEW_SPARE_QR_REGISTRATION
    val verificationStatus: String = "PENDING_VERIFICATION", // PENDING_VERIFICATION, VERIFIED_HOLD, MOVED_TO_USABLE_STORE_STOCK
    val processedByAdminName: String = "",
    val processedAtMs: Long = 0L,
    val linkedStoreInwardTxId: Long? = null,
    val notes: String = "",
    val collectedAtMs: Long = System.currentTimeMillis()
)

/**
 * 5. Complete Traceable QR Smart Audit Events (Section 18).
 * Immutable append-only audit log for every QR generation, allocation, spare registration,
 * batch save, replacement, retirement, JINU refill, pending settlement, and rejected/duplicate scan.
 */
@Entity(
    tableName = "qr_smart_audit_events",
    indices = [
        Index(value = ["eventKey"], unique = true),
        Index(value = ["cylinderIdentityId"]),
        Index(value = ["activeQrCodeId"]),
        Index(value = ["eventType"]),
        Index(value = ["timestampMs"])
    ]
)
data class QrSmartAuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventKey: String,
    val transactionId: String = "",
    val cylinderIdentityId: String = "",
    val activeQrCodeId: String = "",
    val relatedQrCodeId: String = "",
    val eventType: String, // QR_ALLOCATION, BATCH_SAVE, QR_REPLACEMENT, QR_RETIRED, JINU_REFILL_OUT, JINU_REFILL_RETURN, PENDING_RETURN, OLD_EMPTY_COLLECTED, OLD_EMPTY_NEW_SPARE_REG, OLD_EMPTY_MOVED_TO_STORE, SCAN_REJECTED
    val actorId: Long,
    val actorName: String,
    val actorRole: String,
    val previousStatus: String = "",
    val newStatus: String = "",
    val previousLocation: String = "",
    val newLocation: String = "",
    val details: String,
    val businessDate: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface QrSmartDao {
    // --- QR Replacement History ---
    @Query("SELECT * FROM qr_replacement_history ORDER BY timestampMs DESC")
    fun observeAllReplacements(): Flow<List<QrReplacementHistoryEntity>>

    @Query("SELECT * FROM qr_replacement_history ORDER BY timestampMs DESC")
    suspend fun getAllReplacementsOnce(): List<QrReplacementHistoryEntity>

    @Query("SELECT * FROM qr_replacement_history WHERE status = 'PENDING_ADMIN_VERIFICATION' ORDER BY timestampMs DESC")
    fun observePendingReplacements(): Flow<List<QrReplacementHistoryEntity>>

    @Query("SELECT * FROM qr_replacement_history WHERE UPPER(cylinderIdentityId) = UPPER(:identityId) OR UPPER(oldQrCodeId) = UPPER(:qrId) OR UPPER(newQrCodeId) = UPPER(:qrId) ORDER BY timestampMs DESC")
    suspend fun getReplacementsForCylinderOnce(identityId: String, qrId: String): List<QrReplacementHistoryEntity>

    @Query("SELECT * FROM qr_replacement_history WHERE id = :id LIMIT 1")
    suspend fun getReplacementById(id: Long): QrReplacementHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReplacement(entity: QrReplacementHistoryEntity): Long

    @Update
    suspend fun updateReplacement(entity: QrReplacementHistoryEntity)

    // --- JINU Refill Orders ---
    @Query("SELECT * FROM jinu_refill_orders ORDER BY issuedAtMs DESC")
    fun observeAllJinuRefills(): Flow<List<JinuRefillOrderEntity>>

    @Query("SELECT * FROM jinu_refill_orders ORDER BY issuedAtMs DESC")
    suspend fun getAllJinuRefillsOnce(): List<JinuRefillOrderEntity>

    @Query("SELECT * FROM jinu_refill_orders WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND status = 'SENT_FOR_REFILL' ORDER BY issuedAtMs DESC LIMIT 1")
    suspend fun getActiveRefillOrderForQr(qrCodeId: String): JinuRefillOrderEntity?

    @Query("SELECT * FROM jinu_refill_orders WHERE status = 'SENT_FOR_REFILL' ORDER BY issuedAtMs DESC")
    fun observePendingJinuRefills(): Flow<List<JinuRefillOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJinuRefill(entity: JinuRefillOrderEntity): Long

    @Update
    suspend fun updateJinuRefill(entity: JinuRefillOrderEntity)

    // --- Customer Empty Pending Records ---
    @Query("SELECT * FROM customer_empty_pending_records ORDER BY updatedAtMs DESC")
    fun observeAllCustomerEmptyPending(): Flow<List<CustomerEmptyPendingRecordEntity>>

    @Query("SELECT * FROM customer_empty_pending_records ORDER BY updatedAtMs DESC")
    suspend fun getAllCustomerEmptyPendingOnce(): List<CustomerEmptyPendingRecordEntity>

    @Query("SELECT * FROM customer_empty_pending_records WHERE id = :id LIMIT 1")
    suspend fun getCustomerEmptyPendingById(id: Long): CustomerEmptyPendingRecordEntity?

    @Query("SELECT * FROM customer_empty_pending_records WHERE LOWER(TRIM(customerName)) = LOWER(TRIM(:customerName)) AND productId = :productId AND status != 'CLEARED' ORDER BY createdAtMs ASC")
    suspend fun getOpenPendingForCustomerAndProduct(customerName: String, productId: Long): List<CustomerEmptyPendingRecordEntity>

    @Query("SELECT * FROM customer_empty_pending_records WHERE LOWER(TRIM(customerName)) = LOWER(TRIM(:customerName)) AND status != 'CLEARED' ORDER BY createdAtMs ASC")
    suspend fun getOpenPendingForCustomer(customerName: String): List<CustomerEmptyPendingRecordEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomerEmptyPending(entity: CustomerEmptyPendingRecordEntity): Long

    @Update
    suspend fun updateCustomerEmptyPending(entity: CustomerEmptyPendingRecordEntity)

    // --- Old Empty Collector ---
    @Query("SELECT * FROM old_empty_collections ORDER BY collectedAtMs DESC")
    fun observeAllOldEmptyCollections(): Flow<List<OldEmptyCollectionEntity>>

    @Query("SELECT * FROM old_empty_collections ORDER BY collectedAtMs DESC")
    suspend fun getAllOldEmptyCollectionsOnce(): List<OldEmptyCollectionEntity>

    @Query("SELECT * FROM old_empty_collections WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND verificationStatus != 'MOVED_TO_USABLE_STORE_STOCK' LIMIT 1")
    suspend fun getActiveOldEmptyByQr(qrCodeId: String): OldEmptyCollectionEntity?

    @Query("SELECT * FROM old_empty_collections WHERE id = :id LIMIT 1")
    suspend fun getOldEmptyById(id: Long): OldEmptyCollectionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOldEmptyCollection(entity: OldEmptyCollectionEntity): Long

    @Update
    suspend fun updateOldEmptyCollection(entity: OldEmptyCollectionEntity)

    // --- Audit Events ---
    @Query("SELECT * FROM qr_smart_audit_events ORDER BY timestampMs DESC LIMIT 500")
    fun observeRecentAuditEvents(): Flow<List<QrSmartAuditEventEntity>>

    @Query("SELECT * FROM qr_smart_audit_events ORDER BY timestampMs DESC")
    suspend fun getAllAuditEventsOnce(): List<QrSmartAuditEventEntity>

    @Query("SELECT * FROM qr_smart_audit_events WHERE UPPER(cylinderIdentityId) = UPPER(:identityId) OR UPPER(activeQrCodeId) = UPPER(:qrId) OR UPPER(relatedQrCodeId) = UPPER(:qrId) ORDER BY timestampMs DESC")
    suspend fun getAuditEventsForCylinderOnce(identityId: String, qrId: String): List<QrSmartAuditEventEntity>

    @Query("SELECT * FROM qr_smart_audit_events WHERE transactionId = :txId LIMIT 1")
    suspend fun getAuditByTransactionId(txId: String): QrSmartAuditEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditEventIgnore(event: QrSmartAuditEventEntity): Long
}
