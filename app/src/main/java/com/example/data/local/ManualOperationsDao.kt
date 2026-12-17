package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ManualOperationsDao {

    // ---- Manual Purchases ----
    @Query("SELECT * FROM manual_purchases WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActivePurchases(): Flow<List<ManualPurchaseEntity>>

    @Query("SELECT * FROM manual_purchases WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActivePurchasesOnce(): List<ManualPurchaseEntity>

    @Query("SELECT * FROM manual_purchases ORDER BY id ASC")
    suspend fun getAllPurchasesOnce(): List<ManualPurchaseEntity>

    @Query("SELECT * FROM manual_purchases WHERE id = :id LIMIT 1")
    suspend fun getPurchaseById(id: Long): ManualPurchaseEntity?

    @Query("SELECT * FROM manual_purchases WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getPurchaseByKey(key: String): ManualPurchaseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchase(item: ManualPurchaseEntity): Long

    @Update
    suspend fun updatePurchase(item: ManualPurchaseEntity)

    @Query("DELETE FROM manual_purchases")
    suspend fun deleteAllPurchases()

    // ---- Opening Stock Snapshots ----
    @Query("SELECT * FROM manual_opening_snapshots ORDER BY businessDate DESC, staffName ASC, productName ASC")
    fun observeOpeningSnapshots(): Flow<List<ManualOpeningStockSnapshotEntity>>

    @Query("SELECT * FROM manual_opening_snapshots WHERE businessDate = :businessDate AND staffId = :staffId AND vehicleId = :vehicleId")
    suspend fun getOpeningSnapshotsForStaffDate(
        businessDate: String,
        staffId: Long,
        vehicleId: Long
    ): List<ManualOpeningStockSnapshotEntity>

    @Query("SELECT * FROM manual_opening_snapshots WHERE businessDate = :businessDate AND staffId = :staffId AND vehicleId = :vehicleId AND productId = :productId LIMIT 1")
    suspend fun getOpeningSnapshot(
        businessDate: String,
        staffId: Long,
        vehicleId: Long,
        productId: Long
    ): ManualOpeningStockSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpeningSnapshot(item: ManualOpeningStockSnapshotEntity): Long

    @Query("DELETE FROM manual_opening_snapshots")
    suspend fun deleteAllOpeningSnapshots()

    // ---- Manual Trips ----
    @Query("SELECT * FROM manual_trips WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActiveTrips(): Flow<List<ManualTripEntity>>

    @Query("SELECT * FROM manual_trips WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActiveTripsOnce(): List<ManualTripEntity>

    @Query("SELECT * FROM manual_trips ORDER BY id ASC")
    suspend fun getAllTripsOnce(): List<ManualTripEntity>

    @Query("SELECT * FROM manual_trips WHERE id = :tripId LIMIT 1")
    suspend fun getTripById(tripId: Long): ManualTripEntity?

    @Query("SELECT * FROM manual_trips WHERE tripKey = :tripKey LIMIT 1")
    suspend fun getTripByKey(tripKey: String): ManualTripEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTrip(trip: ManualTripEntity): Long

    @Update
    suspend fun updateTrip(trip: ManualTripEntity)

    @Query("SELECT * FROM manual_trip_items WHERE isActive = 1 ORDER BY id ASC")
    fun observeActiveTripItems(): Flow<List<ManualTripItemEntity>>

    @Query("SELECT * FROM manual_trip_items WHERE tripId = :tripId AND isActive = 1 ORDER BY id ASC")
    suspend fun getTripItems(tripId: Long): List<ManualTripItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTripItems(items: List<ManualTripItemEntity>): List<Long>

    @Query("UPDATE manual_trip_items SET isActive = 0 WHERE tripId = :tripId")
    suspend fun deactivateTripItems(tripId: Long)

    @Query("DELETE FROM manual_trip_items")
    suspend fun deleteAllTripItems()

    @Query("DELETE FROM manual_trips")
    suspend fun deleteAllTrips()

    // ---- Customer Pending & FIFO Clearances ----
    @Query("SELECT * FROM manual_customer_pendings ORDER BY createdAtMs ASC, id ASC")
    fun observeAllPendings(): Flow<List<ManualCustomerPendingEntity>>

    @Query("SELECT * FROM manual_customer_pendings ORDER BY createdAtMs ASC, id ASC")
    suspend fun getAllPendingsOnce(): List<ManualCustomerPendingEntity>

    @Query("SELECT * FROM manual_customer_pendings WHERE id = :id LIMIT 1")
    suspend fun getPendingById(id: Long): ManualCustomerPendingEntity?

    @Query("SELECT * FROM manual_customer_pendings WHERE pendingKey = :key LIMIT 1")
    suspend fun getPendingByKey(key: String): ManualCustomerPendingEntity?

    @Query(
        """
        SELECT * FROM manual_customer_pendings
        WHERE staffId = :staffId
          AND productId = :productId
          AND remainingQty > 0
          AND status IN ('PENDING', 'PARTIALLY_CLEARED', 'UNRESOLVED')
        ORDER BY createdAtMs ASC, id ASC
        """
    )
    suspend fun getFifoOpenPendingsForStaffProduct(staffId: Long, productId: Long): List<ManualCustomerPendingEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPending(item: ManualCustomerPendingEntity): Long

    @Update
    suspend fun updatePending(item: ManualCustomerPendingEntity)

    @Query("DELETE FROM manual_customer_pendings")
    suspend fun deleteAllPendings()

    @Query("SELECT * FROM manual_pending_clearances ORDER BY createdAtMs DESC, id DESC")
    fun observeAllClearances(): Flow<List<ManualPendingClearanceEntity>>

    @Query("SELECT * FROM manual_pending_clearances ORDER BY createdAtMs DESC, id DESC")
    suspend fun getAllClearancesOnce(): List<ManualPendingClearanceEntity>

    @Query("SELECT * FROM manual_pending_clearances WHERE clearanceKey = :key LIMIT 1")
    suspend fun getClearanceByKey(key: String): ManualPendingClearanceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertClearance(item: ManualPendingClearanceEntity): Long

    @Query("DELETE FROM manual_pending_clearances")
    suspend fun deleteAllClearances()

    // ---- Vehicle-to-Vehicle Manual Transfers ----
    @Query("SELECT * FROM manual_vehicle_transfers WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActiveTransfers(): Flow<List<ManualVehicleTransferEntity>>

    @Query("SELECT * FROM manual_vehicle_transfers WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActiveTransfersOnce(): List<ManualVehicleTransferEntity>

    @Query("SELECT * FROM manual_vehicle_transfers WHERE id = :id LIMIT 1")
    suspend fun getTransferById(id: Long): ManualVehicleTransferEntity?

    @Query("SELECT * FROM manual_vehicle_transfers WHERE transferKey = :key LIMIT 1")
    suspend fun getTransferByKey(key: String): ManualVehicleTransferEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransfer(item: ManualVehicleTransferEntity): Long

    @Update
    suspend fun updateTransfer(item: ManualVehicleTransferEntity)

    @Query("DELETE FROM manual_vehicle_transfers")
    suspend fun deleteAllTransfers()

    // ---- Customer Gas Type Exchanges ----
    @Query("SELECT * FROM manual_customer_exchanges WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActiveExchanges(): Flow<List<ManualCustomerExchangeEntity>>

    @Query("SELECT * FROM manual_customer_exchanges WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActiveExchangesOnce(): List<ManualCustomerExchangeEntity>

    @Query("SELECT * FROM manual_customer_exchanges WHERE id = :id LIMIT 1")
    suspend fun getExchangeById(id: Long): ManualCustomerExchangeEntity?

    @Query("SELECT * FROM manual_customer_exchanges WHERE exchangeKey = :key LIMIT 1")
    suspend fun getExchangeByKey(key: String): ManualCustomerExchangeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExchange(item: ManualCustomerExchangeEntity): Long

    @Update
    suspend fun updateExchange(item: ManualCustomerExchangeEntity)

    @Query("DELETE FROM manual_customer_exchanges")
    suspend fun deleteAllExchanges()

    // ---- Complaint & Quarantine Replacements ----
    @Query("SELECT * FROM manual_complaint_replacements WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActiveComplaints(): Flow<List<ManualComplaintReplacementEntity>>

    @Query("SELECT * FROM manual_complaint_replacements WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActiveComplaintsOnce(): List<ManualComplaintReplacementEntity>

    @Query("SELECT * FROM manual_complaint_replacements WHERE id = :id LIMIT 1")
    suspend fun getComplaintById(id: Long): ManualComplaintReplacementEntity?

    @Query("SELECT * FROM manual_complaint_replacements WHERE complaintKey = :key LIMIT 1")
    suspend fun getComplaintByKey(key: String): ManualComplaintReplacementEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertComplaint(item: ManualComplaintReplacementEntity): Long

    @Update
    suspend fun updateComplaint(item: ManualComplaintReplacementEntity)

    @Query("DELETE FROM manual_complaint_replacements")
    suspend fun deleteAllComplaints()

    @Query("SELECT * FROM manual_quarantine_stock ORDER BY bucket ASC, productName ASC")
    fun observeQuarantineStock(): Flow<List<ManualQuarantineStockEntity>>

    @Query("SELECT * FROM manual_quarantine_stock ORDER BY bucket ASC, productName ASC")
    suspend fun getQuarantineStockOnce(): List<ManualQuarantineStockEntity>

    @Query("SELECT * FROM manual_quarantine_stock WHERE bucket = :bucket AND productId = :productId LIMIT 1")
    suspend fun getQuarantineRow(bucket: String, productId: Long): ManualQuarantineStockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuarantineRow(item: ManualQuarantineStockEntity): Long

    @Query("DELETE FROM manual_quarantine_stock")
    suspend fun deleteAllQuarantineStock()

    // ---- Final Closings ----
    @Query("SELECT * FROM manual_final_closings WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActiveFinalClosings(): Flow<List<ManualFinalClosingEntity>>

    @Query("SELECT * FROM manual_final_closings WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActiveFinalClosingsOnce(): List<ManualFinalClosingEntity>

    @Query("SELECT * FROM manual_final_closings ORDER BY id ASC")
    suspend fun getAllClosingsOnce(): List<ManualFinalClosingEntity>

    @Query("SELECT * FROM manual_final_closings WHERE id = :id LIMIT 1")
    suspend fun getFinalClosingById(id: Long): ManualFinalClosingEntity?

    @Query("SELECT * FROM manual_final_closings WHERE activeLockKey = :activeLockKey LIMIT 1")
    suspend fun getFinalClosingByActiveLock(activeLockKey: String): ManualFinalClosingEntity?

    @Query(
        """
        SELECT * FROM manual_final_closings
        WHERE isDeleted = 0 AND staffId = :staffId AND vehicleId = :vehicleId AND businessDate < :beforeDate
        ORDER BY businessDate DESC, createdAtMs DESC LIMIT 1
        """
    )
    suspend fun getPreviousFinalClosing(staffId: Long, vehicleId: Long, beforeDate: String): ManualFinalClosingEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFinalClosing(item: ManualFinalClosingEntity): Long

    @Update
    suspend fun updateFinalClosing(item: ManualFinalClosingEntity)

    @Query("DELETE FROM manual_final_closings")
    suspend fun deleteAllFinalClosings()

    @Query("SELECT COALESCE(MAX(tripNumber), 0) FROM manual_trips WHERE isDeleted = 0 AND businessDate = :businessDate AND staffId = :staffId AND vehicleId = :vehicleId")
    suspend fun getMaxTripNumberForStaffVehicleDate(businessDate: String, staffId: Long, vehicleId: Long): Int

    @Query("SELECT * FROM manual_trips WHERE isDeleted = 0 AND businessDate = :businessDate AND staffId = :staffId AND vehicleId = :vehicleId ORDER BY tripNumber ASC, createdAtMs ASC")
    suspend fun getActiveTripsForStaffVehicleDate(businessDate: String, staffId: Long, vehicleId: Long): List<ManualTripEntity>

    // ---- Vehicle Complaint Stock ----
    @Query("SELECT * FROM manual_vehicle_complaint_stock ORDER BY vehicleName ASC, productName ASC")
    fun observeVehicleComplaintStock(): Flow<List<ManualVehicleComplaintStockEntity>>

    @Query("SELECT * FROM manual_vehicle_complaint_stock ORDER BY vehicleName ASC, productName ASC")
    suspend fun getVehicleComplaintStockOnce(): List<ManualVehicleComplaintStockEntity>

    @Query("SELECT * FROM manual_vehicle_complaint_stock WHERE vehicleId = :vehicleId AND productId = :productId LIMIT 1")
    suspend fun getVehicleComplaintRow(vehicleId: Long, productId: Long): ManualVehicleComplaintStockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicleComplaintRow(item: ManualVehicleComplaintStockEntity): Long

    @Query("DELETE FROM manual_vehicle_complaint_stock")
    suspend fun deleteAllVehicleComplaintStock()

    // ---- Allowed Cross-Category Exchange Combos ----
    @Query("SELECT * FROM manual_allowed_exchange_combos ORDER BY fullCategoryName ASC, fullProductName ASC, emptyProductName ASC")
    fun observeAllowedExchangeCombos(): Flow<List<ManualAllowedExchangeComboEntity>>

    @Query("SELECT * FROM manual_allowed_exchange_combos ORDER BY fullCategoryName ASC, fullProductName ASC, emptyProductName ASC")
    suspend fun getAllowedExchangeCombosOnce(): List<ManualAllowedExchangeComboEntity>

    @Query("SELECT * FROM manual_allowed_exchange_combos WHERE comboKey = :comboKey LIMIT 1")
    suspend fun getAllowedExchangeComboByKey(comboKey: String): ManualAllowedExchangeComboEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllowedExchangeCombo(item: ManualAllowedExchangeComboEntity): Long

    @Query("DELETE FROM manual_allowed_exchange_combos WHERE id = :id")
    suspend fun deleteAllowedExchangeComboById(id: Long)

    // ---- Manual Old Empty Collections (Staff Vehicle First -> Store via Trip) ----
    @Query("SELECT * FROM manual_old_empty_collections WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    fun observeActiveOldEmptyCollections(): Flow<List<ManualOldEmptyCollectionEntity>>

    @Query("SELECT * FROM manual_old_empty_collections WHERE isDeleted = 0 ORDER BY businessDate DESC, createdAtMs DESC, id DESC")
    suspend fun getActiveOldEmptyCollectionsOnce(): List<ManualOldEmptyCollectionEntity>

    @Query("SELECT * FROM manual_old_empty_collections WHERE collectionKey = :key LIMIT 1")
    suspend fun getOldEmptyCollectionByKey(key: String): ManualOldEmptyCollectionEntity?

    @Query("SELECT * FROM manual_old_empty_collections WHERE id = :id LIMIT 1")
    suspend fun getOldEmptyCollectionById(id: Long): ManualOldEmptyCollectionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOldEmptyCollection(item: ManualOldEmptyCollectionEntity): Long

    @Update
    suspend fun updateOldEmptyCollection(item: ManualOldEmptyCollectionEntity)

    @Query("DELETE FROM manual_old_empty_collections")
    suspend fun deleteAllOldEmptyCollections()

    // ---- Reset Backups ----
    @Query("SELECT * FROM reset_snapshot_backups ORDER BY createdAtMs DESC LIMIT 5")
    fun observeResetBackups(): Flow<List<ResetSnapshotBackupEntity>>

    @Query("SELECT * FROM reset_snapshot_backups ORDER BY createdAtMs DESC LIMIT 5")
    suspend fun getRecentResetBackupsOnce(): List<ResetSnapshotBackupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResetBackup(item: ResetSnapshotBackupEntity): Long

    @Query("UPDATE reset_snapshot_backups SET status = :status WHERE id = :id")
    suspend fun updateResetBackupStatus(id: Long, status: String)
}
