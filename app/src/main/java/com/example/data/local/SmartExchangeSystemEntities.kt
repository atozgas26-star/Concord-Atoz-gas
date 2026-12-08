package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Direct Paid Full Cylinder Sale record (NOT an exchange — transfers cylinder ownership
 * to the customer with payment tracking and zero automatic empty return).
 */
@Entity(
    tableName = "smart_exchange_direct_sales",
    indices = [
        Index(value = ["transactionId"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["customerName"]),
        Index(value = ["timestampMs"])
    ]
)
data class SmartExchangeDirectSaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: String,
    val businessDate: String,
    val customerName: String,
    val customerPhone: String = "",
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val brandCompany: String = "C&A GAS",
    val cylinderSize: String = "",
    val quantity: Int,
    val qrCodeIdsCsv: String,
    val unitSalePrice: Double,
    val totalAmount: Double,
    val paymentMethod: String, // CASH, CARD, BANK_TRANSFER, CREDIT
    val paymentStatus: String, // PAID, PARTIAL, PENDING
    val sourceVehicleId: Long? = null,
    val sourceLocationLabel: String = "Main Store",
    val actorId: Long,
    val actorName: String,
    val actorRole: String,
    val notes: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface SmartExchangeDirectSaleDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(sale: SmartExchangeDirectSaleEntity): Long

    @Query("SELECT * FROM smart_exchange_direct_sales WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getByTransactionId(transactionId: String): SmartExchangeDirectSaleEntity?

    @Query("SELECT * FROM smart_exchange_direct_sales ORDER BY timestampMs DESC LIMIT 300")
    fun observeAllSales(): Flow<List<SmartExchangeDirectSaleEntity>>

    @Query("SELECT * FROM smart_exchange_direct_sales ORDER BY timestampMs DESC")
    suspend fun getAllSalesOnce(): List<SmartExchangeDirectSaleEntity>
}
