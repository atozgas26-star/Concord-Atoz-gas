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
 * Separates Full Cylinder Deliveries, Empty Cylinder Returns, and Pending Empty Settlements
 * across storage, pending-balance calculations, and transaction history.
 */
enum class DailyManualEntryKind(val label: String) {
    FULL_SALE("Full Delivered"),
    EMPTY_RETURN("Empty Returned"),
    PENDING_SETTLEMENT("Pending Return Settled");

    val isEmptyInward: Boolean
        get() = this == EMPTY_RETURN || this == PENDING_SETTLEMENT

    companion object {
        fun fromRaw(raw: String?): DailyManualEntryKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: FULL_SALE
    }
}

/**
 * Product categories for Daily Manual Sales Entry.
 * [entryCategories] defines the exact 3 active categories shown in the entry screen:
 * LPG, Industrial Gas, and 48 CFT Small.
 * [MCG] is retained strictly for backward-compatible reading of legacy historical rows.
 */
enum class DailyManualGasCategory(val displayName: String) {
    LPG("LPG"),
    INDUSTRIAL_GAS("Industrial Gas"),
    SMALL_48_CFT("48 CFT Small"),
    MCG("MCG");

    companion object {
        val entryCategories: List<DailyManualGasCategory> = listOf(
            LPG,
            INDUSTRIAL_GAS,
            SMALL_48_CFT
        )

        fun fromRaw(raw: String?): DailyManualGasCategory {
            val trimmed = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(trimmed, ignoreCase = true) ||
                    it.displayName.equals(trimmed, ignoreCase = true)
            } ?: when {
                trimmed.replace(" ", "").equals("48cftsmall", ignoreCase = true) -> SMALL_48_CFT
                else -> INDUSTRIAL_GAS
            }
        }
    }
}

/**
 * Structured product entry option inside Daily Manual Sales Entry.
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

    val lpgProducts: List<String> = listOf(
        "11 KG",
        "20 KG",
        "44 KG"
    )

    val industrialGasTypes: List<String> = listOf(
        "Oxygen",
        "Acetylene",
        "Argon",
        "Argon Mix",
        "CO2 20 KG",
        "CO2 30 KG",
        "Nitrogen 10 Cubic",
        "Nitrogen Mix"
    )

    val small48CftProducts: List<String> = listOf(
        "Oxygen 48",
        "Acetylene 48",
        "Argon 48",
        "Mix 48",
        "CO2 5 KG",
        "Nitrogen 48"
    )

    // Kept for legacy historical compatibility only
    val mcgSizes: List<String> = listOf("22 KG", "44 KG")

    val allOptions: List<DailyManualCatalogOption> = buildList {
        lpgProducts.forEach { size ->
            add(
                DailyManualCatalogOption(
                    optionKey = "LPG|${size.uppercase()}",
                    category = DailyManualGasCategory.LPG,
                    brand = "",
                    gasType = size,
                    displayLabel = size
                )
            )
        }
        industrialGasTypes.forEach { gasType ->
            add(
                DailyManualCatalogOption(
                    optionKey = "INDUSTRIAL_GAS|${gasType.uppercase()}",
                    category = DailyManualGasCategory.INDUSTRIAL_GAS,
                    brand = "",
                    gasType = gasType,
                    displayLabel = gasType
                )
            )
        }
        small48CftProducts.forEach { smallGas ->
            add(
                DailyManualCatalogOption(
                    optionKey = "SMALL_48_CFT|${smallGas.uppercase()}",
                    category = DailyManualGasCategory.SMALL_48_CFT,
                    brand = "",
                    gasType = smallGas,
                    displayLabel = smallGas
                )
            )
        }
    }

    fun optionsForCategory(category: DailyManualGasCategory): List<DailyManualCatalogOption> {
        val active = allOptions.filter { it.category == category }
        if (active.isNotEmpty()) return active
        return if (category == DailyManualGasCategory.MCG) {
            mcgSizes.map { size ->
                DailyManualCatalogOption(
                    optionKey = "MCG|${size.uppercase()}",
                    category = DailyManualGasCategory.MCG,
                    brand = "",
                    gasType = size,
                    displayLabel = "MCG $size"
                )
            }
        } else {
            emptyList()
        }
    }

    fun normalizeGasType(category: DailyManualGasCategory, rawGasType: String): String {
        val trimmed = rawGasType.trim()
        val compact = trimmed.replace(" ", "").lowercase()
        return when (category) {
            DailyManualGasCategory.LPG -> when {
                compact == "11kg" -> "11 KG"
                compact == "20kg" -> "20 KG"
                compact == "22kg" -> "22 KG"
                compact == "44kg" -> "44 KG"
                else -> trimmed
            }
            DailyManualGasCategory.INDUSTRIAL_GAS -> when {
                compact == "48cft" || compact == "48cftsmall" -> SMALL_48_CFT_DISPLAY_NAME
                compact == "nitrogen10cubic" -> "Nitrogen 10 Cubic"
                compact == "nitrogenmix" -> "Nitrogen Mix"
                compact == "co220kg" -> "CO2 20 KG"
                compact == "co230kg" -> "CO2 30 KG"
                compact == "argonmix" -> "Argon Mix"
                else -> industrialGasTypes.firstOrNull {
                    it.replace(" ", "").equals(compact, ignoreCase = true)
                } ?: trimmed
            }
            DailyManualGasCategory.SMALL_48_CFT -> when {
                compact == "oxygen48" || compact == "oxygen48cft" -> "Oxygen 48"
                compact == "acetylene48" || compact == "acetylene48cft" -> "Acetylene 48"
                compact == "argon48" || compact == "argon48cft" -> "Argon 48"
                compact == "mix48" || compact == "argonmix48" || compact == "argonmix48cft" -> "Mix 48"
                compact == "co25kg" -> "CO2 5 KG"
                compact == "nitrogen48" || compact == "nitrogen48cft" -> "Nitrogen 48"
                else -> small48CftProducts.firstOrNull {
                    it.replace(" ", "").equals(compact, ignoreCase = true)
                } ?: trimmed
            }
            DailyManualGasCategory.MCG -> when {
                compact == "22kg" -> "22 KG"
                compact == "44kg" -> "44 KG"
                else -> trimmed
            }
        }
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
            DailyManualGasCategory.SMALL_48_CFT -> normalizedGas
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
                    norm.contains("20kg") || product.cylinderSizeKg.contains("20", ignoreCase = true) -> "20 KG"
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
                val mappedGas = when {
                    norm.contains("oxygen") -> "Oxygen 48"
                    norm.contains("acetylene") -> "Acetylene 48"
                    norm.contains("mix") -> "Mix 48"
                    norm.contains("argon") -> "Argon 48"
                    norm.contains("co2") -> "CO2 5 KG"
                    norm.contains("nitrogen") -> "Nitrogen 48"
                    else -> cleanName
                }
                Triple(DailyManualGasCategory.SMALL_48_CFT, "", mappedGas)
            }
            ProductCategory.INDUSTRIAL_GAS -> {
                val matched = when {
                    norm == "48cft" || norm == "48cftsmall" -> SMALL_48_CFT_DISPLAY_NAME
                    norm == "nitrogen" -> "Nitrogen 10 Cubic"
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
                        (p.name.replace(" ", "").lowercase() == targetNorm ||
                            p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm ||
                            p.name.replace(" ", "").lowercase().contains(targetNorm))
                } ?: lpgProds.firstOrNull { p ->
                    p.isActive && (
                        p.name.replace(" ", "").lowercase() == targetNorm ||
                            p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm ||
                            p.name.replace(" ", "").lowercase() == "lpg$targetNorm"
                        )
                } ?: lpgProds.firstOrNull { p ->
                    p.name.replace(" ", "").lowercase() == targetNorm ||
                        p.cylinderSizeKg.replace(" ", "").lowercase() == targetNorm
                }
            }
            DailyManualGasCategory.INDUSTRIAL_GAS -> {
                if (targetNorm == "48cftsmall" || targetNorm == "48cft") {
                    activeFirst.firstOrNull {
                        it.isActive && (
                            it.name.replace(" ", "").equals("48cftsmall", ignoreCase = true) ||
                                it.name.replace(" ", "").equals("48cft", ignoreCase = true)
                            )
                    } ?: activeFirst.firstOrNull { it.category == ProductCategory.SMALL_48_CFT && it.isActive }
                        ?: activeFirst.firstOrNull { it.category == ProductCategory.SMALL_48_CFT }
                } else {
                    val indProds = activeFirst.filter { it.category == ProductCategory.INDUSTRIAL_GAS }
                    indProds.firstOrNull {
                        it.name.replace(" ", "").equals(targetNorm, ignoreCase = true)
                    } ?: when (targetNorm) {
                        // Existing database seeds plain "Nitrogen" for the 10-cubic cylinder
                        "nitrogen10cubic" -> indProds.firstOrNull {
                            it.name.replace(" ", "").equals("nitrogen", ignoreCase = true)
                        }
                        else -> null
                    }
                }
            }
            DailyManualGasCategory.SMALL_48_CFT -> {
                val smallProds = activeFirst.filter { it.category == ProductCategory.SMALL_48_CFT }
                val candidateKeys: Set<String> = when (targetNorm) {
                    "oxygen48" -> setOf("oxygen48", "oxygen48cft")
                    "acetylene48" -> setOf("acetylene48", "acetylene48cft")
                    "argon48" -> setOf("argon48", "argon48cft")
                    "mix48" -> setOf("mix48", "argonmix48", "argonmix48cft")
                    "co25kg" -> setOf("co25kg")
                    "nitrogen48" -> setOf("nitrogen48", "nitrogen48cft")
                    else -> setOf(targetNorm, "${targetNorm}cft")
                }
                smallProds.firstOrNull { prod ->
                    prod.name.replace(" ", "").lowercase() in candidateKeys
                } ?: activeFirst.firstOrNull { prod ->
                    prod.name.replace(" ", "").lowercase() in candidateKeys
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
 * Unified row for Daily Manual Sales Entry:
 * - `FULL_SALE`: Full cylinders delivered
 * - `EMPTY_RETURN`: Empty cylinders returned during delivery
 * - `PENDING_SETTLEMENT`: Subsequent empty cylinders returned to settle a pending balance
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
 * Preserved schema v34 table for historical one-time return submission records.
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
 * Append-only audit trail for Daily Manual Sales entries, pending empty settlements,
 * edits, deletes, and unauthorized access blocks.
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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLogIgnore(log: DailyManualEntryAuditLogEntity): Long

    @Query("SELECT * FROM daily_manual_entry_audit_logs ORDER BY timestampMs DESC, id DESC LIMIT 500")
    fun observeAuditLogs(): Flow<List<DailyManualEntryAuditLogEntity>>

    @Query("SELECT * FROM daily_manual_entry_audit_logs ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllAuditLogsOnce(): List<DailyManualEntryAuditLogEntity>
}
