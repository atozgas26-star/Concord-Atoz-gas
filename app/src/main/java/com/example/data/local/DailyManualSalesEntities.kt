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
 * Separates Full Cylinder Sales from Empty Cylinder Returns strictly across storage,
 * calculations, and UI reporting inside Daily Manual Sales Entry.
 */
enum class DailyManualEntryKind(val label: String) {
    FULL_SALE("Full Sale"),
    EMPTY_RETURN("Empty Return");

    companion object {
        fun fromRaw(raw: String?): DailyManualEntryKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: FULL_SALE
    }
}

/**
 * Exact consolidated Gas Categories for Daily Manual Sales Entry (Full & Empty).
 */
enum class DailyManualGasCategory(val displayName: String) {
    LPG("LPG"),
    INDUSTRIAL_GAS("Industrial Gas"),
    MCG("MCG");

    companion object {
        fun fromRaw(raw: String?): DailyManualGasCategory =
            entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    it.displayName.equals(raw?.trim(), ignoreCase = true)
            } ?: INDUSTRIAL_GAS
    }
}

/**
 * Defines a structured gas entry option inside the consolidated Daily Manual Sales catalog.
 * Shared identically by both Full Cylinder Sales Entry and Empty Cylinder Return Entry.
 */
data class DailyManualCatalogOption(
    val optionKey: String,
    val category: DailyManualGasCategory,
    val brand: String,
    val gasType: String,
    val displayLabel: String
)

object DailyManualCatalog {
    const val BRAND_ARAB_GAS = "Arab Gas"
    const val BRAND_EMIRATES_GAS = "Emirates Gas"
    const val BRAND_CA_GAS = "C&A GAS"
    const val SMALL_48_CFT_DISPLAY_NAME = "48 CFT Small"

    val lpgBrands: List<String> = listOf(BRAND_ARAB_GAS, BRAND_EMIRATES_GAS)
    val lpgSizes: List<String> = listOf("11 KG", "22 KG", "44 KG")

    val industrialGasTypes: List<String> = listOf(
        "Oxygen",
        "Acetylene",
        "Argon",
        "Argon Mix",
        "CO2 20 KG",
        "CO2 30 KG",
        "Nitrogen",
        SMALL_48_CFT_DISPLAY_NAME
    )

    val mcgSizes: List<String> = listOf("22 KG", "44 KG")

    val allOptions: List<DailyManualCatalogOption> = buildList {
        lpgBrands.forEach { brand ->
            lpgSizes.forEach { size ->
                add(
                    DailyManualCatalogOption(
                        optionKey = "LPG|${brand.uppercase()}|${size.uppercase()}",
                        category = DailyManualGasCategory.LPG,
                        brand = brand,
                        gasType = size,
                        displayLabel = "$brand • $size"
                    )
                )
            }
        }
        industrialGasTypes.forEach { gasType ->
            add(
                DailyManualCatalogOption(
                    optionKey = "INDUSTRIAL_GAS||${gasType.uppercase()}",
                    category = DailyManualGasCategory.INDUSTRIAL_GAS,
                    brand = "",
                    gasType = gasType,
                    displayLabel = gasType
                )
            )
        }
        mcgSizes.forEach { size ->
            add(
                DailyManualCatalogOption(
                    optionKey = "MCG||${size.uppercase()}",
                    category = DailyManualGasCategory.MCG,
                    brand = "",
                    gasType = size,
                    displayLabel = "MCG $size"
                )
            )
        }
    }

    fun optionsForCategory(category: DailyManualGasCategory): List<DailyManualCatalogOption> =
        allOptions.filter { it.category == category }

    fun normalizeGasType(category: DailyManualGasCategory, rawGasType: String): String {
        val trimmed = rawGasType.trim()
        val compact = trimmed.replace(" ", "").lowercase()
        if (category == DailyManualGasCategory.INDUSTRIAL_GAS &&
            (compact == "48cft" || compact == "48cftsmall")
        ) {
            return SMALL_48_CFT_DISPLAY_NAME
        }
        return trimmed
    }

    fun normalizeProductDisplayName(rawName: String): String {
        val trimmed = rawName.trim()
        val compact = trimmed.replace(" ", "").lowercase()
        return if (compact == "48cft" || compact == "48cftsmall") {
            SMALL_48_CFT_DISPLAY_NAME
        } else {
            trimmed
        }
    }

    fun displayNameFor(
        category: DailyManualGasCategory,
        brand: String,
        gasType: String
    ): String {
        val normalizedGas = normalizeGasType(category, gasType)
        return when (category) {
            DailyManualGasCategory.LPG ->
                if (brand.isNotBlank()) "$brand $normalizedGas" else "LPG $normalizedGas"
            DailyManualGasCategory.INDUSTRIAL_GAS -> normalizedGas
            DailyManualGasCategory.MCG ->
                if (normalizedGas.startsWith("MCG", ignoreCase = true)) normalizedGas else "MCG $normalizedGas"
        }
    }

    fun inferCatalogSpec(product: ProductEntity, brandHint: String = ""): Triple<DailyManualGasCategory, String, String> {
        val cleanName = product.name.trim()
        val norm = cleanName.replace(" ", "").lowercase()
        return when (product.category) {
            ProductCategory.COOKING_GAS -> {
                val brand = when {
                    brandHint.equals(BRAND_ARAB_GAS, ignoreCase = true) ||
                        cleanName.contains("Arab Gas", ignoreCase = true) -> BRAND_ARAB_GAS
                    brandHint.equals(BRAND_EMIRATES_GAS, ignoreCase = true) ||
                        cleanName.contains("Emirates Gas", ignoreCase = true) -> BRAND_EMIRATES_GAS
                    else -> brandHint.trim()
                }
                val gasType = when {
                    norm.contains("11kg") || product.cylinderSizeKg.contains("11", ignoreCase = true) -> "11 KG"
                    norm.contains("22kg") || product.cylinderSizeKg.contains("22", ignoreCase = true) -> "22 KG"
                    norm.contains("44kg") || product.cylinderSizeKg.contains("44", ignoreCase = true) -> "44 KG"
                    else -> product.cylinderSizeKg.ifBlank { cleanName }
                }
                Triple(DailyManualGasCategory.LPG, brand, gasType)
            }
            ProductCategory.MCG_CUTTING_GAS -> {
                val gasType = when {
                    norm.contains("22kg") || product.cylinderSizeKg.contains("22", ignoreCase = true) -> "22 KG"
                    norm.contains("44kg") || product.cylinderSizeKg.contains("44", ignoreCase = true) -> "44 KG"
                    else -> product.cylinderSizeKg.ifBlank { cleanName }
                }
                Triple(DailyManualGasCategory.MCG, "", gasType)
            }
            ProductCategory.SMALL_48_CFT -> {
                Triple(DailyManualGasCategory.INDUSTRIAL_GAS, "", SMALL_48_CFT_DISPLAY_NAME)
            }
            ProductCategory.INDUSTRIAL_GAS -> {
                val matched = when {
                    norm == "48cft" || norm == "48cftsmall" -> SMALL_48_CFT_DISPLAY_NAME
                    else -> industrialGasTypes.firstOrNull {
                        it.replace(" ", "").equals(norm, ignoreCase = true)
                    } ?: cleanName
                }
                Triple(DailyManualGasCategory.INDUSTRIAL_GAS, "", matched)
            }
        }
    }

    fun resolveMatchingProduct(
        products: List<ProductEntity>,
        category: DailyManualGasCategory,
        brand: String,
        gasType: String
    ): ProductEntity? {
        val activeFirst = products.sortedWith(
            compareByDescending<ProductEntity> { it.isActive }
                .thenBy { it.sortOrder }
                .thenBy { it.id }
        )
        val targetNorm = normalizeGasType(category, gasType).replace(" ", "").lowercase()
        return when (category) {
            DailyManualGasCategory.LPG -> {
                val brandNorm = brand.replace(" ", "").lowercase()
                val lpgProds = activeFirst.filter { it.category == ProductCategory.COOKING_GAS }
                lpgProds.firstOrNull { p ->
                    p.isActive &&
                        brandNorm.isNotBlank() &&
                        p.name.replace(" ", "").lowercase().contains(brandNorm) &&
                        (p.name.replace(" ", "").lowercase().contains(targetNorm) ||
                            p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm)
                } ?: lpgProds.firstOrNull { p ->
                    p.isActive && (
                        p.name.replace(" ", "").lowercase() == targetNorm ||
                            p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm ||
                            p.name.replace(" ", "").lowercase().contains(targetNorm)
                        )
                } ?: lpgProds.firstOrNull { p ->
                    p.name.replace(" ", "").lowercase().contains(targetNorm) ||
                        p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm
                }
            }
            DailyManualGasCategory.INDUSTRIAL_GAS -> {
                if (targetNorm == "48cftsmall" || targetNorm.contains("48cft")) {
                    // Prefer an explicit 48 CFT Small / 48 CFT product master row first if present,
                    // then fall back deterministically to the primary SMALL_48_CFT product so both
                    // Sales Entry and Return Empty always use the exact same existing product ID.
                    activeFirst.firstOrNull {
                        it.isActive && (
                            it.name.replace(" ", "").equals("48cftsmall", ignoreCase = true) ||
                                it.name.replace(" ", "").equals("48cft", ignoreCase = true)
                            )
                    } ?: activeFirst.firstOrNull { it.category == ProductCategory.SMALL_48_CFT && it.isActive }
                        ?: activeFirst.firstOrNull { it.category == ProductCategory.SMALL_48_CFT }
                        ?: activeFirst.firstOrNull {
                            it.category == ProductCategory.INDUSTRIAL_GAS &&
                                it.name.replace(" ", "").lowercase().contains("48cft")
                        }
                } else {
                    val indProds = activeFirst.filter { it.category == ProductCategory.INDUSTRIAL_GAS }
                    indProds.firstOrNull {
                        it.name.replace(" ", "").equals(targetNorm, ignoreCase = true)
                    } ?: indProds.firstOrNull {
                        it.name.replace(" ", "").lowercase().contains(targetNorm)
                    }
                }
            }
            DailyManualGasCategory.MCG -> {
                val mcgProds = activeFirst.filter { it.category == ProductCategory.MCG_CUTTING_GAS }
                mcgProds.firstOrNull { p ->
                    p.isActive && (
                        p.name.replace(" ", "").lowercase().contains(targetNorm) ||
                            p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm
                        )
                } ?: mcgProds.firstOrNull { p ->
                    p.name.replace(" ", "").lowercase().contains(targetNorm) ||
                        p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm
                }
            }
        }
    }
}

/**
 * Unified row for both Staff-Wise Daily Full Sales Entry (`entryKind = FULL_SALE`)
 * and Staff-Wise One-Time Empty Return Entry (`entryKind = EMPTY_RETURN`).
 * Full and Empty entries are ALWAYS stored with separate [entryKind] values.
 */
@Entity(
    tableName = "daily_manual_staff_entries",
    indices = [
        Index(value = ["entryKey"], unique = true),
        Index(value = ["submissionGroupKey"]),
        Index(value = ["entryKind"]),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["category"]),
        Index(value = ["linkedTransactionId"])
    ]
)
data class DailyManualStaffEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryKey: String,
    val submissionGroupKey: String,
    val entryKind: String, // DailyManualEntryKind.name
    val businessDate: String, // yyyy-MM-dd
    val staffId: Long,
    val staffName: String,
    val category: String, // DailyManualGasCategory.name
    val brand: String = "",
    val gasType: String,
    val productId: Long? = null,
    val productName: String,
    val quantity: Int,
    val remarks: String = "",
    val linkedTransactionId: Long? = null,
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedByAdminId: Long = createdByAdminId,
    val updatedByAdminName: String = createdByAdminName,
    val updatedAtMs: Long = createdAtMs
) {
    val parsedEntryKind: DailyManualEntryKind
        get() = DailyManualEntryKind.fromRaw(entryKind)

    val parsedCategory: DailyManualGasCategory
        get() = DailyManualGasCategory.fromRaw(category)
}

/**
 * Guarantees strictly ONE Empty Cylinder Return submission per Staff Member per Business Date.
 * Database-level unique index on (staffId, businessDate) blocks duplicate submissions atomically.
 */
@Entity(
    tableName = "daily_manual_return_submissions",
    indices = [
        Index(value = ["submissionKey"], unique = true),
        Index(value = ["staffId", "businessDate"], unique = true),
        Index(value = ["businessDate"])
    ]
)
data class DailyManualReturnSubmissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val submissionKey: String,
    val businessDate: String,
    val staffId: Long,
    val staffName: String,
    val totalEmptyQty: Int,
    val remarks: String = "",
    val editCount: Int = 0,
    val createdByAdminId: Long,
    val createdByAdminName: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedByAdminId: Long = createdByAdminId,
    val updatedByAdminName: String = createdByAdminName,
    val updatedAtMs: Long = createdAtMs
)

/**
 * Append-only audit trail for Daily Manual Full Sales & One-Time Return changes,
 * including duplicate return blocks and unauthorized access attempts.
 */
@Entity(
    tableName = "daily_manual_entry_audit_logs",
    indices = [
        Index(value = ["auditKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["staffId"]),
        Index(value = ["entryKind"]),
        Index(value = ["actionType"]),
        Index(value = ["timestampMs"])
    ]
)
data class DailyManualEntryAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val auditKey: String,
    val entryKind: String,
    val actionType: String,
    val businessDate: String,
    val staffId: Long? = null,
    val staffName: String = "",
    val actorId: Long,
    val actorName: String,
    val actorRole: String,
    val previousValuesSummary: String = "",
    val updatedValuesSummary: String = "",
    val reason: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface DailyManualSalesDao {
    // --- Staff Full Sales & Empty Return Lines ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: DailyManualStaffEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntries(entries: List<DailyManualStaffEntryEntity>): List<Long>

    @Update
    suspend fun updateEntry(entry: DailyManualStaffEntryEntity)

    @Query("DELETE FROM daily_manual_staff_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("DELETE FROM daily_manual_staff_entries WHERE submissionGroupKey = :groupKey")
    suspend fun deleteEntriesByGroupKey(groupKey: String)

    @Query("SELECT * FROM daily_manual_staff_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: Long): DailyManualStaffEntryEntity?

    @Query("SELECT * FROM daily_manual_staff_entries WHERE linkedTransactionId = :txId LIMIT 1")
    suspend fun getEntryByLinkedTxId(txId: Long): DailyManualStaffEntryEntity?

    @Query("SELECT * FROM daily_manual_staff_entries WHERE submissionGroupKey = :groupKey ORDER BY id ASC")
    suspend fun getEntriesByGroupKey(groupKey: String): List<DailyManualStaffEntryEntity>

    @Query("SELECT * FROM daily_manual_staff_entries ORDER BY businessDate DESC, updatedAtMs DESC, id DESC")
    fun observeAllEntries(): Flow<List<DailyManualStaffEntryEntity>>

    @Query("SELECT * FROM daily_manual_staff_entries ORDER BY businessDate DESC, updatedAtMs DESC, id DESC")
    suspend fun getAllEntriesOnce(): List<DailyManualStaffEntryEntity>

    // --- One-Time Return Submissions (1 per Staff per Date) ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnSubmission(submission: DailyManualReturnSubmissionEntity): Long

    @Update
    suspend fun updateReturnSubmission(submission: DailyManualReturnSubmissionEntity)

    @Query("SELECT * FROM daily_manual_return_submissions WHERE staffId = :staffId AND businessDate = :businessDate LIMIT 1")
    suspend fun getReturnSubmissionForStaffDate(staffId: Long, businessDate: String): DailyManualReturnSubmissionEntity?

    @Query("SELECT * FROM daily_manual_return_submissions ORDER BY businessDate DESC, updatedAtMs DESC, id DESC")
    fun observeAllReturnSubmissions(): Flow<List<DailyManualReturnSubmissionEntity>>

    @Query("SELECT * FROM daily_manual_return_submissions ORDER BY businessDate DESC, updatedAtMs DESC, id DESC")
    suspend fun getAllReturnSubmissionsOnce(): List<DailyManualReturnSubmissionEntity>

    // --- Append-Only Audit Logs ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLogIgnore(log: DailyManualEntryAuditLogEntity): Long

    @Query("SELECT * FROM daily_manual_entry_audit_logs ORDER BY timestampMs DESC, id DESC LIMIT 500")
    fun observeAuditLogs(): Flow<List<DailyManualEntryAuditLogEntity>>

    @Query("SELECT * FROM daily_manual_entry_audit_logs ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllAuditLogsOnce(): List<DailyManualEntryAuditLogEntity>
}
