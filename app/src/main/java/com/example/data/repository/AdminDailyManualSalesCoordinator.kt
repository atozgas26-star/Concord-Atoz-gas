package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.CloudSyncRepository
import java.util.UUID

/**
 * Single product quantity row submitted in Admin Daily Manual Sales Entry.
 */
data class DailyManualSaleLineInput(
    val productId: Long,
    val quantity: Int
)

/**
 * Outcome for Admin-only Daily Manual Sales Entry operations.
 */
sealed class DailyManualSalesResult {
    data class Success(
        val message: String,
        val affectedTransactions: List<StockTransactionEntity> = emptyList()
    ) : DailyManualSalesResult()

    data class PermissionDenied(val message: String) : DailyManualSalesResult()

    data class InsufficientStock(
        val title: String,
        val message: String
    ) : DailyManualSalesResult()

    data class ValidationError(val message: String) : DailyManualSalesResult()
}

/**
 * Admin-only coordinator for Daily Manual Sales Entry.
 *
 * Records daily total sales quantities per gas product (no individual customer or cylinder
 * records required) directly into `stock_transactions` using
 * [TransactionType.STORE_FULL_DISPATCH_DIRECT] tagged with [REMOTE_ID_PREFIX], so Store Full
 * stock, reports, transaction history, and cloud sync remain 100% consistent without altering
 * existing database schemas or unrelated workflows.
 */
class AdminDailyManualSalesCoordinator(
    private val db: ConcordDatabase,
    private val cloudSync: CloudSyncRepository? = null
) {
    private val txDao = db.transactionDao()
    private val productDao = db.productDao()
    private val openingDao = db.openingStockDao()

    private val isoDateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private fun requireActiveAdmin(actor: UserAccountEntity?): DailyManualSalesResult.PermissionDenied? {
        if (actor == null) {
            return DailyManualSalesResult.PermissionDenied(
                "Authentication required. Only Admin can manage Daily Manual Sales Entry."
            )
        }
        if (!actor.isActive) {
            return DailyManualSalesResult.PermissionDenied(
                "Account '${actor.displayName}' is inactive and cannot perform Daily Manual Sales Entry."
            )
        }
        if (actor.role != UserRole.ADMIN) {
            return DailyManualSalesResult.PermissionDenied(
                "Access Denied: Daily Manual Sales Entry is strictly restricted to Admin accounts."
            )
        }
        return null
    }

    /**
     * Atomically records one or more product daily total sales for [businessDate],
     * deducting Store Full stock and writing transaction history entries.
     */
    suspend fun saveDailyManualSalesAtomic(
        actor: UserAccountEntity?,
        businessDate: String,
        lines: List<DailyManualSaleLineInput>,
        remarks: String = ""
    ): DailyManualSalesResult {
        requireActiveAdmin(actor)?.let { return it }
        val admin = actor!!

        val cleanDate = businessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        if (lines.isEmpty()) {
            return DailyManualSalesResult.ValidationError("Enter at least one gas product with quantity sold.")
        }
        for (line in lines) {
            if (line.quantity <= 0 || line.quantity > MAX_DAILY_QUANTITY) {
                return DailyManualSalesResult.ValidationError(
                    "Each product quantity sold must be between 1 and $MAX_DAILY_QUANTITY."
                )
            }
        }

        // Merge duplicate product rows cleanly so stock checks are exact.
        val mergedLines = lines
            .groupBy { it.productId }
            .map { (productId, grouped) ->
                DailyManualSaleLineInput(
                    productId = productId,
                    quantity = grouped.sumOf { it.quantity }
                )
            }

        val cleanRemarks = remarks.trim().take(300)
        val insertedEntities = mutableListOf<StockTransactionEntity>()

        val localResult = db.withTransaction {
            val openings = openingDao.getAllOpeningsOnce()
            val allTxs = txDao.getAllTransactionsOnce()

            val validatedPairs = mutableListOf<Pair<ProductEntity, Int>>()
            for (line in mergedLines) {
                val product = productDao.getProductById(line.productId)
                    ?: return@withTransaction DailyManualSalesResult.ValidationError(
                        "Selected gas product (ID ${line.productId}) was not found."
                    )
                if (!product.isActive) {
                    return@withTransaction DailyManualSalesResult.ValidationError(
                        "${product.name} is inactive and cannot be recorded."
                    )
                }
                val (liveStoreFull, _) = StockCalculator.currentStoreBalance(
                    productId = product.id,
                    openings = openings,
                    transactions = allTxs
                )
                if (liveStoreFull < line.quantity) {
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Cannot record ${line.quantity} × ${product.name}.\nAvailable Store Full stock: $liveStoreFull."
                    )
                }
                validatedPairs += product to line.quantity
            }

            val baseTimestamp = System.currentTimeMillis()
            validatedPairs.forEachIndexed { idx, (product, qty) ->
                val remoteId = "$REMOTE_ID_PREFIX${UUID.randomUUID()}"
                val entity = StockTransactionEntity(
                    businessDate = cleanDate,
                    timestamp = baseTimestamp + idx,
                    type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
                    productId = product.id,
                    vehicleId = null,
                    vehicleName = null,
                    staffId = admin.id,
                    staffName = admin.displayName,
                    quantity = qty,
                    purchaseCompanyName = "",
                    customerName = DAILY_MANUAL_SALES_LABEL,
                    notes = cleanRemarks,
                    remoteId = remoteId
                )
                val insertedId = txDao.insert(entity)
                insertedEntities += entity.copy(id = insertedId)
            }

            val totalQty = validatedPairs.sumOf { it.second }
            val summary = if (validatedPairs.size == 1) {
                val (product, qty) = validatedPairs.first()
                "Saved Daily Manual Sale: $qty × ${product.name} ($cleanDate)."
            } else {
                "Saved ${validatedPairs.size} products ($totalQty total cylinders) for $cleanDate."
            }
            DailyManualSalesResult.Success(
                message = summary,
                affectedTransactions = insertedEntities.toList()
            )
        }

        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && sync != null) {
            insertedEntities.forEach { entity ->
                runCatching { sync.pushTransaction(entity) }
            }
        }
        return localResult
    }

    /**
     * Admin-only atomic edit of an existing Daily Manual Sales Entry record.
     * Re-validates Store Full stock across both old and new products before committing.
     */
    suspend fun updateDailyManualSaleAtomic(
        actor: UserAccountEntity?,
        transactionId: Long,
        newBusinessDate: String,
        newProductId: Long,
        newQuantity: Int,
        newRemarks: String
    ): DailyManualSalesResult {
        requireActiveAdmin(actor)?.let { return it }

        val cleanDate = newBusinessDate.trim()
        if (!isoDateRegex.matches(cleanDate)) {
            return DailyManualSalesResult.ValidationError("Please choose a valid sales date (YYYY-MM-DD).")
        }
        if (newQuantity <= 0 || newQuantity > MAX_DAILY_QUANTITY) {
            return DailyManualSalesResult.ValidationError(
                "Total quantity sold must be between 1 and $MAX_DAILY_QUANTITY."
            )
        }
        val cleanRemarks = newRemarks.trim().take(300)
        var updatedEntity: StockTransactionEntity? = null

        val localResult = db.withTransaction {
            val existing = txDao.getTransactionById(transactionId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "Daily Manual Sales entry was not found."
                )
            if (!isDailyManualSaleTransaction(existing)) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "This transaction is not a Daily Manual Sales entry and cannot be edited here."
                )
            }
            val newProduct = productDao.getProductById(newProductId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "Selected gas product was not found."
                )

            val candidate = existing.copy(
                businessDate = cleanDate,
                productId = newProductId,
                quantity = newQuantity,
                notes = cleanRemarks
            )

            val openings = openingDao.getAllOpeningsOnce()
            val simulatedTxs = txDao.getAllTransactionsOnce().map { tx ->
                if (tx.id == transactionId) candidate else tx
            }

            val affectedProductIds = setOf(existing.productId, newProductId)
            for (productId in affectedProductIds) {
                val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(
                    productId = productId,
                    openings = openings,
                    transactions = simulatedTxs
                )
                if (storeFull < 0 || storeEmpty < 0) {
                    val productName = productDao.getProductById(productId)?.name ?: "Product #$productId"
                    return@withTransaction DailyManualSalesResult.InsufficientStock(
                        title = "Insufficient Store Full Stock",
                        message = "Updating $productName to $newQuantity would result in negative Store stock (Full=$storeFull, Empty=$storeEmpty)."
                    )
                }
            }

            txDao.update(candidate)
            updatedEntity = candidate
            DailyManualSalesResult.Success(
                message = "Updated Daily Manual Sale: $newQuantity × ${newProduct.name} ($cleanDate).",
                affectedTransactions = listOf(candidate)
            )
        }

        val pushed = updatedEntity
        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && pushed != null && sync != null) {
            runCatching { sync.pushTransactionUpdate(pushed) }
        }
        return localResult
    }

    /**
     * Admin-only atomic delete of an existing Daily Manual Sales Entry record,
     * restoring the deducted Store Full stock.
     */
    suspend fun deleteDailyManualSaleAtomic(
        actor: UserAccountEntity?,
        transactionId: Long
    ): DailyManualSalesResult {
        requireActiveAdmin(actor)?.let { return it }

        var deletedRemoteId: String? = null
        var deletedEntity: StockTransactionEntity? = null

        val localResult = db.withTransaction {
            val existing = txDao.getTransactionById(transactionId)
                ?: return@withTransaction DailyManualSalesResult.ValidationError(
                    "Daily Manual Sales entry was not found."
                )
            if (!isDailyManualSaleTransaction(existing)) {
                return@withTransaction DailyManualSalesResult.ValidationError(
                    "This transaction is not a Daily Manual Sales entry and cannot be deleted here."
                )
            }

            val openings = openingDao.getAllOpeningsOnce()
            val remainingTxs = txDao.getAllTransactionsOnce().filter { it.id != transactionId }
            val (storeFull, storeEmpty) = StockCalculator.currentStoreBalance(
                productId = existing.productId,
                openings = openings,
                transactions = remainingTxs
            )
            if (storeFull < 0 || storeEmpty < 0) {
                return@withTransaction DailyManualSalesResult.InsufficientStock(
                    title = "Cannot Delete Entry",
                    message = "Deleting this entry would result in negative Store stock (Full=$storeFull, Empty=$storeEmpty)."
                )
            }

            val productName = productDao.getProductById(existing.productId)?.name ?: "Product"
            deletedRemoteId = existing.remoteId
            deletedEntity = existing
            txDao.deleteById(transactionId)
            DailyManualSalesResult.Success(
                message = "Deleted ${existing.quantity} × $productName (${existing.businessDate}) and restored Store stock.",
                affectedTransactions = listOf(existing)
            )
        }

        val remoteId = deletedRemoteId
        val sync = cloudSync
        if (localResult is DailyManualSalesResult.Success && remoteId != null && sync != null) {
            runCatching { sync.deleteCloudTransaction(remoteId) }
        }
        return localResult
    }

    companion object {
        const val REMOTE_ID_PREFIX = "DMS_"
        const val DAILY_MANUAL_SALES_LABEL = "Daily Manual Sales"
        const val MAX_DAILY_QUANTITY = 100_000

        fun isDailyManualSaleTransaction(tx: StockTransactionEntity): Boolean {
            return tx.type == TransactionType.STORE_FULL_DISPATCH_DIRECT &&
                tx.remoteId?.startsWith(REMOTE_ID_PREFIX) == true
        }
    }
}
