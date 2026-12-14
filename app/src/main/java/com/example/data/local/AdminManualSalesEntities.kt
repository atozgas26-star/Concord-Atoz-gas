package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ProductCategory
import kotlinx.coroutines.flow.Flow

/**
 * Operating Mode configured ONLY by Admin in Settings.
 * Default: [TEMPORARY_MANUAL_OPERATIONS] while QR stickers and scanners are being deployed.
 * Switching to [QR_OPERATIONS_READY] preserves 100% of manual sales history and activates QR-first workflows.
 */
enum class AppOperatingMode(val title: String, val subtitle: String) {
    TEMPORARY_MANUAL_OPERATIONS(
        title = "Temporary Manual Operations",
        subtitle = "Admin records daily staff sales & stock manually while QR stickers/scanners are prepared."
    ),
    QR_OPERATIONS_READY(
        title = "QR Operations Ready",
        subtitle = "Full QR scanning, registration & exchange workflows active with manual sales history preserved."
    );

    companion object {
        fun fromRaw(raw: String?): AppOperatingMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: TEMPORARY_MANUAL_OPERATIONS
    }
}

/**
 * The 4 separated Gas Categories required for Admin Manual Sales Entry.
 * Maintains strict separation between LPG Arab Gas, LPG Emirates Gas, Industrial Gas, and MCG.
 */
enum class ManualGasCategory(
    val displayName: String,
    val brandName: String,
    val primaryProductCategory: ProductCategory
) {
    LPG_ARAB_GAS("LPG Arab Gas", "Arab Gas", ProductCategory.COOKING_GAS),
    LPG_EMIRATES_GAS("LPG Emirates Gas", "Emirates Gas", ProductCategory.COOKING_GAS),
    INDUSTRIAL_GAS("Industrial Gas", "C&A GAS", ProductCategory.INDUSTRIAL_GAS),
    MCG("MCG", "C&A GAS", ProductCategory.MCG_CUTTING_GAS);

    fun matchesProduct(product: ProductEntity): Boolean = when (this) {
        LPG_ARAB_GAS, LPG_EMIRATES_GAS -> product.category == ProductCategory.COOKING_GAS
        INDUSTRIAL_GAS -> product.category == ProductCategory.INDUSTRIAL_GAS || product.category == ProductCategory.SMALL_48_CFT
        MCG -> product.category == ProductCategory.MCG_CUTTING_GAS
    }

    companion object {
        fun fromRaw(raw: String?): ManualGasCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LPG_ARAB_GAS
    }
}

enum class ManualPaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    CARD("Card"),
    CHEQUE("Cheque"),
    CREDIT("Credit / Pending");

    companion object {
        fun fromRaw(raw: String?): ManualPaymentMethod =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CASH
    }
}

enum class ManualSaleStatus(val label: String) {
    ACTIVE("Active"),
    CORRECTED("Corrected"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): ManualSaleStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

/**
 * Header record for an Admin-only Manual Sale Entry.
 * Financial records are NEVER physically deleted — only CANCELLED or CORRECTED with mandatory reason.
 */
@Entity(
    tableName = "admin_manual_sales",
    indices = [
        Index(value = ["saleKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["vehicleId"]),
        Index(value = ["customerId"]),
        Index(value = ["customerName"]),
        Index(value = ["status"]),
        Index(value = ["saleTimestampMs"])
    ]
)
data class AdminManualSaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleKey: String,
    val saleReference: String,
    val businessDate: String, // ISO yyyy-MM-dd
    val saleTimestampMs: Long,
    val staffId: Long,
    val staffName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val customerId: Long? = null,
    val customerCode: String = "",
    val customerName: String,
    val customerPhone: String = "",
    val totalFullDelivered: Int = 0,
    val totalEmptyCollected: Int = 0,
    val totalAmountAed: Double = 0.0,
    val amountReceivedAed: Double = 0.0,
    val outstandingBalanceAed: Double = 0.0,
    val paymentMethod: String = ManualPaymentMethod.CASH.name,
    val notes: String = "",
    val status: String = ManualSaleStatus.ACTIVE.name,
    val adminOverrideUsed: Boolean = false,
    val adminOverrideReason: String = "",
    val cancellationOrCorrectionReason: String = "",
    val correctedFromSaleId: Long? = null,
    val replacedBySaleId: Long? = null,
    val itemCount: Int = 0,
    val itemsSummary: String = "",
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedByAdminId: Long = createdByAdminId,
    val updatedByAdminName: String = createdByAdminName,
    val updatedAtMs: Long = createdAtMs
) {
    val parsedStatus: ManualSaleStatus
        get() = ManualSaleStatus.fromRaw(status)

    val parsedPaymentMethod: ManualPaymentMethod
        get() = ManualPaymentMethod.fromRaw(paymentMethod)
}

/**
 * Product line item inside an [AdminManualSaleEntity] supporting multiple products per sale
 * and keeping LPG Arab Gas, LPG Emirates Gas, Industrial Gas, and MCG completely separate.
 */
@Entity(
    tableName = "admin_manual_sale_items",
    indices = [
        Index(value = ["saleId"]),
        Index(value = ["saleKey"]),
        Index(value = ["businessDate"]),
        Index(value = ["gasCategory"]),
        Index(value = ["productId"])
    ]
)
data class AdminManualSaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val saleKey: String,
    val businessDate: String,
    val gasCategory: String, // ManualGasCategory.name
    val brandName: String, // Arab Gas / Emirates Gas / C&A GAS
    val productId: Long,
    val productName: String,
    val fullDeliveredQty: Int = 0,
    val emptyCollectedQty: Int = 0,
    val unitSellingPriceAed: Double = 0.0,
    val lineTotalAed: Double = 0.0,
    val linkedFullTxId: Long? = null,
    val linkedEmptyTxId: Long? = null,
    val isActive: Boolean = true
) {
    val parsedGasCategory: ManualGasCategory
        get() = ManualGasCategory.fromRaw(gasCategory)
}

/**
 * Admin-only Manual Stock Adjustment record (Vehicle or Main Store) preserving separate
 * Arab Gas, Emirates Gas, Industrial Gas, and MCG balances with mandatory audit reason.
 */
@Entity(
    tableName = "admin_manual_stock_adjustments",
    indices = [
        Index(value = ["adjustmentKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["scope"]),
        Index(value = ["vehicleId"]),
        Index(value = ["gasCategory"]),
        Index(value = ["productId"]),
        Index(value = ["timestampMs"])
    ]
)
data class AdminManualStockAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val adjustmentKey: String,
    val referenceNumber: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val scope: String, // "VEHICLE" or "STORE"
    val vehicleId: Long? = null,
    val vehicleName: String = "Main Store",
    val gasCategory: String, // ManualGasCategory.name
    val brandName: String,
    val productId: Long,
    val productName: String,
    val fullDelta: Int = 0,
    val emptyDelta: Int = 0,
    val previousFull: Int = 0,
    val newFull: Int = 0,
    val previousEmpty: Int = 0,
    val newEmpty: Int = 0,
    val reason: String,
    val adminOverrideUsed: Boolean = false,
    val adminId: Long,
    val adminName: String,
    val linkedFullTxId: Long? = null,
    val linkedEmptyTxId: Long? = null
) {
    val parsedGasCategory: ManualGasCategory
        get() = ManualGasCategory.fromRaw(gasCategory)
}

/**
 * STRICT APPEND-ONLY audit trail for Admin Manual Sales, Corrections, Cancellations,
 * Payments, Manual Stock Adjustments, Operating Mode changes, and Blocked Unauthorized Attempts.
 */
@Entity(
    tableName = "admin_manual_sales_audit_logs",
    indices = [
        Index(value = ["auditKey"], unique = true),
        Index(value = ["saleId"]),
        Index(value = ["actionType"]),
        Index(value = ["adminId"]),
        Index(value = ["businessDate"]),
        Index(value = ["timestampMs"])
    ]
)
data class AdminManualSaleAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val auditKey: String,
    val saleId: Long? = null,
    val saleReference: String = "",
    val actionType: String, // SALE_CREATED, SALE_CORRECTED, SALE_CANCELLED, PAYMENT_RECORDED, MANUAL_STOCK_ADJUSTMENT, OPERATING_MODE_CHANGED, UNAUTHORIZED_ACCESS_BLOCKED
    val adminId: Long,
    val adminName: String,
    val actorRole: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val previousValuesJson: String = "",
    val updatedValuesJson: String = "",
    val reason: String = "",
    val overrideUsed: Boolean = false
)

/**
 * Singleton row storing Admin's selected Operating Mode (default: TEMPORARY_MANUAL_OPERATIONS).
 */
@Entity(tableName = "app_operating_mode_config")
data class AppOperatingModeConfigEntity(
    @PrimaryKey val id: Int = 1,
    val operatingMode: String = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS.name,
    val updatedByAdminId: Long = 0L,
    val updatedByAdminName: String = "System",
    val updatedAtMs: Long = 0L,
    val reason: String = "Default temporary manual operations mode"
) {
    val parsedMode: AppOperatingMode
        get() = AppOperatingMode.fromRaw(operatingMode)
}

/**
 * Room DAO for Admin-Only Manual Sales Entry & Operating Mode.
 * Deliberately exposes ZERO delete queries for sales, items, adjustments, or audit logs so
 * financial history can NEVER be permanently erased.
 */
@Dao
interface AdminManualSalesDao {
    // --- Manual Sales ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSale(sale: AdminManualSaleEntity): Long

    @Update
    suspend fun updateSale(sale: AdminManualSaleEntity)

    @Query("SELECT * FROM admin_manual_sales WHERE saleKey = :saleKey LIMIT 1")
    suspend fun getSaleByKey(saleKey: String): AdminManualSaleEntity?

    @Query("SELECT * FROM admin_manual_sales WHERE id = :saleId LIMIT 1")
    suspend fun getSaleById(saleId: Long): AdminManualSaleEntity?

    @Query("SELECT * FROM admin_manual_sales ORDER BY saleTimestampMs DESC, id DESC")
    fun observeAllSales(): Flow<List<AdminManualSaleEntity>>

    @Query("SELECT * FROM admin_manual_sales ORDER BY saleTimestampMs DESC, id DESC")
    suspend fun getAllSalesOnce(): List<AdminManualSaleEntity>

    @Query("SELECT * FROM admin_manual_sales WHERE businessDate = :date ORDER BY saleTimestampMs DESC, id DESC")
    fun observeSalesForDate(date: String): Flow<List<AdminManualSaleEntity>>

    @Query("SELECT * FROM admin_manual_sales WHERE status = 'ACTIVE' AND outstandingBalanceAed > 0.009 ORDER BY saleTimestampMs DESC")
    fun observePendingPaymentSales(): Flow<List<AdminManualSaleEntity>>

    // --- Sale Items ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleItems(items: List<AdminManualSaleItemEntity>): List<Long>

    @Query("SELECT * FROM admin_manual_sale_items WHERE saleId = :saleId ORDER BY id ASC")
    suspend fun getItemsForSaleOnce(saleId: Long): List<AdminManualSaleItemEntity>

    @Query("SELECT * FROM admin_manual_sale_items ORDER BY id DESC")
    fun observeAllSaleItems(): Flow<List<AdminManualSaleItemEntity>>

    @Query("SELECT * FROM admin_manual_sale_items ORDER BY id DESC")
    suspend fun getAllSaleItemsOnce(): List<AdminManualSaleItemEntity>

    @Query("UPDATE admin_manual_sale_items SET isActive = 0 WHERE saleId = :saleId")
    suspend fun deactivateItemsForSale(saleId: Long)

    // --- Manual Stock Adjustments ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockAdjustment(adjustment: AdminManualStockAdjustmentEntity): Long

    @Query("SELECT * FROM admin_manual_stock_adjustments WHERE adjustmentKey = :key LIMIT 1")
    suspend fun getStockAdjustmentByKey(key: String): AdminManualStockAdjustmentEntity?

    @Query("SELECT * FROM admin_manual_stock_adjustments ORDER BY timestampMs DESC, id DESC")
    fun observeAllStockAdjustments(): Flow<List<AdminManualStockAdjustmentEntity>>

    @Query("SELECT * FROM admin_manual_stock_adjustments ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllStockAdjustmentsOnce(): List<AdminManualStockAdjustmentEntity>

    // --- Strict Append-Only Audit Logs ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLogIgnore(log: AdminManualSaleAuditLogEntity): Long

    @Query("SELECT * FROM admin_manual_sales_audit_logs ORDER BY timestampMs DESC, id DESC LIMIT 500")
    fun observeAuditLogs(): Flow<List<AdminManualSaleAuditLogEntity>>

    @Query("SELECT * FROM admin_manual_sales_audit_logs ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllAuditLogsOnce(): List<AdminManualSaleAuditLogEntity>

    // --- Operating Mode Config ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperatingMode(config: AppOperatingModeConfigEntity)

    @Query("SELECT * FROM app_operating_mode_config WHERE id = 1 LIMIT 1")
    fun observeOperatingMode(): Flow<AppOperatingModeConfigEntity?>

    @Query("SELECT * FROM app_operating_mode_config WHERE id = 1 LIMIT 1")
    suspend fun getOperatingModeOnce(): AppOperatingModeConfigEntity?
}
