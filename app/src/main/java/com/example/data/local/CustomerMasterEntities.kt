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
 * Immutable audit record for Admin-authorized duplicate customer resolution.
 * Duplicate profiles are marked `MERGED` and all historical transactions, exchanges,
 * and pending empty records are re-linked to [primaryCustomerId] — ZERO history is ever deleted.
 */
@Entity(
    tableName = "customer_merge_audit",
    indices = [
        Index(value = ["mergeKey"], unique = true),
        Index(value = ["primaryCustomerId"]),
        Index(value = ["mergedCustomerId"]),
        Index(value = ["timestampMs"])
    ]
)
data class CustomerMergeAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mergeKey: String,
    val primaryCustomerId: Long,
    val primaryCustomerCode: String,
    val primaryCustomerName: String,
    val mergedCustomerId: Long,
    val mergedCustomerCode: String,
    val mergedCustomerName: String,
    val relinkedTransactionsCount: Int = 0,
    val relinkedLedgerCount: Int = 0,
    val relinkedPendingCount: Int = 0,
    val relinkedOrdersCount: Int = 0,
    val adminId: Long,
    val adminName: String,
    val reason: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 2-Phase **EMPTY RETURN STORE** transfer record (Vehicle Empty -> Store Empty).
 * Phase 1: Staff scans customer-collected Empty cylinders in Vehicle -> `PENDING_STORE_RECEIPT`
 *          (Vehicle Empty stock stays intact until physical Store receipt confirmation).
 * Phase 2: Store staff physically scans the same QR codes upon arrival -> `CONFIRMED_STORE_RECEIPT`
 *          -> Atomically executes `Vehicle Empty -1 -> Store Empty +1` exactly once.
 */
@Entity(
    tableName = "smart_qr_pending_empty_store_returns",
    indices = [
        Index(value = ["returnKey"], unique = true),
        Index(value = ["qrCodeId"]),
        Index(value = ["status"]),
        Index(value = ["sourceVehicleId"]),
        Index(value = ["businessDate"])
    ]
)
data class SmartQrPendingEmptyStoreReturnEntity(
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
    val status: String = "PENDING_STORE_RECEIPT", // PENDING_STORE_RECEIPT, CONFIRMED_STORE_RECEIPT, REJECTED
    val confirmedByUserId: Long? = null,
    val confirmedByUserName: String = "",
    val confirmedAtMs: Long = 0L,
    val notes: String = ""
)

@Dao
interface CustomerMasterDao {
    // --- Customer Master Queries ---
    @Query("SELECT * FROM enterprise_customers WHERE status != 'MERGED' ORDER BY CASE WHEN lastDeliveryAtMs > 0 THEN 0 ELSE 1 END, lastDeliveryAtMs DESC, updatedAtMs DESC, name ASC")
    fun observeActiveCustomersOrderedByRecent(): Flow<List<CustomerProfileEntity>>

    @Query("SELECT * FROM enterprise_customers WHERE status != 'MERGED' ORDER BY name ASC")
    suspend fun getActiveCustomersOnce(): List<CustomerProfileEntity>

    @Query("SELECT * FROM enterprise_customers WHERE status != 'MERGED' AND lastDeliveryAtMs > 0 ORDER BY lastDeliveryAtMs DESC LIMIT :limit")
    suspend fun getRecentlyUsedCustomersOnce(limit: Int = 8): List<CustomerProfileEntity>

    @Query(
        """
        SELECT * FROM enterprise_customers
        WHERE status != 'MERGED'
          AND (
            LOWER(name) LIKE '%' || LOWER(:query) || '%'
            OR normalizedMobile LIKE '%' || :digitsQuery || '%'
            OR LOWER(customerCode) LIKE '%' || LOWER(:query) || '%'
          )
        ORDER BY lastDeliveryAtMs DESC, name ASC
        """
    )
    suspend fun searchActiveCustomers(query: String, digitsQuery: String): List<CustomerProfileEntity>

    @Query("SELECT * FROM enterprise_customers WHERE status != 'MERGED' AND LOWER(TRIM(name)) = LOWER(TRIM(:name))")
    suspend fun findActiveByExactName(name: String): List<CustomerProfileEntity>

    @Query("SELECT * FROM enterprise_customers WHERE status != 'MERGED' AND normalizedMobile != '' AND normalizedMobile = :normalizedMobile")
    suspend fun findActiveByNormalizedMobile(normalizedMobile: String): List<CustomerProfileEntity>

    @Query("SELECT COUNT(*) FROM enterprise_customers")
    suspend fun countAllCustomers(): Int

    @Query("UPDATE enterprise_customers SET lastDeliveryAtMs = :timestampMs, updatedAtMs = :timestampMs WHERE id = :customerId")
    suspend fun touchLastDelivery(customerId: Long, timestampMs: Long)

    // --- Non-Destructive Duplicate Merge Re-linking (NEVER deletes history) ---
    @Query(
        """
        UPDATE stock_transactions
        SET customerId = :primaryId, customerCode = :primaryCode, customerName = :primaryName
        WHERE customerId = :duplicateId OR (customerId IS NULL AND LOWER(TRIM(customerName)) = LOWER(TRIM(:duplicateName)))
        """
    )
    suspend fun relinkTransactions(primaryId: Long, primaryCode: String, primaryName: String, duplicateId: Long, duplicateName: String): Int

    @Query(
        """
        UPDATE smart_qr_movement_ledger
        SET customerId = :primaryId, customerCode = :primaryCode, customerName = :primaryName
        WHERE customerId = :duplicateId OR (customerId IS NULL AND LOWER(TRIM(customerName)) = LOWER(TRIM(:duplicateName)))
        """
    )
    suspend fun relinkSmartQrLedger(primaryId: Long, primaryCode: String, primaryName: String, duplicateId: Long, duplicateName: String): Int

    @Query(
        """
        UPDATE customer_empty_pending_records
        SET customerId = :primaryId, customerCode = :primaryCode, customerName = :primaryName
        WHERE customerId = :duplicateId OR (customerId IS NULL AND LOWER(TRIM(customerName)) = LOWER(TRIM(:duplicateName)))
        """
    )
    suspend fun relinkPendingEmptyRecords(primaryId: Long, primaryCode: String, primaryName: String, duplicateId: Long, duplicateName: String): Int

    @Query("UPDATE enterprise_orders SET customerId = :primaryId, customerName = :primaryName WHERE customerId = :duplicateId")
    suspend fun relinkEnterpriseOrders(primaryId: Long, primaryName: String, duplicateId: Long): Int

    @Query("UPDATE cylinder_qr_registry SET customerName = :primaryName WHERE LOWER(TRIM(customerName)) = LOWER(TRIM(:duplicateName))")
    suspend fun relinkCylindersByCustomerName(primaryName: String, duplicateName: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMergeAudit(entry: CustomerMergeAuditEntity): Long

    @Query("SELECT * FROM customer_merge_audit ORDER BY timestampMs DESC LIMIT 100")
    fun observeMergeAudits(): Flow<List<CustomerMergeAuditEntity>>

    @Query("SELECT * FROM customer_merge_audit ORDER BY timestampMs DESC")
    suspend fun getAllMergeAuditsOnce(): List<CustomerMergeAuditEntity>

    // --- Customer Profile History Queries ---
    @Query(
        """
        SELECT * FROM smart_qr_movement_ledger
        WHERE customerId = :customerId OR (customerId IS NULL AND LOWER(TRIM(customerName)) = LOWER(TRIM(:customerName)))
        ORDER BY timestampMs DESC LIMIT 100
        """
    )
    suspend fun getLedgerForCustomerOnce(customerId: Long, customerName: String): List<SmartQrMovementLedgerEntity>

    @Query(
        """
        SELECT * FROM stock_transactions
        WHERE customerId = :customerId OR (customerId IS NULL AND LOWER(TRIM(customerName)) = LOWER(TRIM(:customerName)))
        ORDER BY timestamp DESC LIMIT 100
        """
    )
    suspend fun getTransactionsForCustomerOnce(customerId: Long, customerName: String): List<StockTransactionEntity>

    @Query(
        """
        SELECT * FROM customer_empty_pending_records
        WHERE customerId = :customerId OR (customerId IS NULL AND LOWER(TRIM(customerName)) = LOWER(TRIM(:customerName)))
        ORDER BY updatedAtMs DESC
        """
    )
    suspend fun getPendingEmptiesForCustomerOnce(customerId: Long, customerName: String): List<CustomerEmptyPendingRecordEntity>

    // --- 2-Phase Empty Return Store Queue ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPendingEmptyStoreReturn(entry: SmartQrPendingEmptyStoreReturnEntity): Long

    @Update
    suspend fun updatePendingEmptyStoreReturn(entry: SmartQrPendingEmptyStoreReturnEntity)

    @Query("SELECT * FROM smart_qr_pending_empty_store_returns WHERE UPPER(qrCodeId) = UPPER(:qrCodeId) AND status = 'PENDING_STORE_RECEIPT' LIMIT 1")
    suspend fun getActivePendingEmptyStoreReturnByQr(qrCodeId: String): SmartQrPendingEmptyStoreReturnEntity?

    @Query("SELECT * FROM smart_qr_pending_empty_store_returns WHERE status = 'PENDING_STORE_RECEIPT' ORDER BY submittedAtMs DESC")
    fun observeActivePendingEmptyStoreReturns(): Flow<List<SmartQrPendingEmptyStoreReturnEntity>>

    @Query("SELECT * FROM smart_qr_pending_empty_store_returns ORDER BY submittedAtMs DESC")
    suspend fun getAllPendingEmptyStoreReturnsOnce(): List<SmartQrPendingEmptyStoreReturnEntity>
}
