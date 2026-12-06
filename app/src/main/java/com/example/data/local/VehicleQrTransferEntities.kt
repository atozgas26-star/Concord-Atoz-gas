package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.data.model.ProductCategory
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stock state of a scanned cylinder inside a Vehicle-to-Vehicle Smart QR Transfer.
 */
enum class TransferStockType(val label: String) {
    FULL("Full"),
    EMPTY("Empty");

    companion object {
        fun fromRawOrNull(raw: String?): TransferStockType? {
            val clean = raw?.trim()?.uppercase().orEmpty()
            return when {
                clean == "FULL" || clean == "F" || clean == "FILLED" -> FULL
                clean == "EMPTY" || clean == "E" || clean == "MT" -> EMPTY
                else -> null
            }
        }
    }
}

/**
 * Independent legs for Vehicle-to-Vehicle cylinder transfer.
 * Allows recording exact real-world asymmetric counts (e.g., Fawad sends 20 Full & receives 18 Empty;
 * Fazal receives 18 Full & sends 18 Empty) without ever assuming symmetric 1:1 exchange.
 */
enum class VehicleTransferScanLeg(
    val shortLabel: String,
    val description: String,
    val stockType: TransferStockType
) {
    LINKED_FULL_SEND(
        shortLabel = "Full Sent (From → To)",
        description = "Counts Full sent by From Vehicle and received by To Vehicle",
        stockType = TransferStockType.FULL
    ),
    LINKED_EMPTY_RETURN(
        shortLabel = "Empty Return (To → From)",
        description = "Counts Empty sent by To Vehicle and received by From Vehicle",
        stockType = TransferStockType.EMPTY
    ),
    FROM_FULL_SENT_ONLY(
        shortLabel = "From: Full Sent Only",
        description = "Independent count of Full cylinders leaving From Vehicle (-Full)",
        stockType = TransferStockType.FULL
    ),
    FROM_EMPTY_RECEIVED_ONLY(
        shortLabel = "From: Empty Recv Only",
        description = "Independent count of Empty cylinders arriving at From Vehicle (+Empty)",
        stockType = TransferStockType.EMPTY
    ),
    TO_FULL_RECEIVED_ONLY(
        shortLabel = "To: Full Recv Only",
        description = "Independent count of Full cylinders arriving at To Vehicle (+Full)",
        stockType = TransferStockType.FULL
    ),
    TO_EMPTY_SENT_ONLY(
        shortLabel = "To: Empty Sent Only",
        description = "Independent count of Empty cylinders leaving To Vehicle (-Empty)",
        stockType = TransferStockType.EMPTY
    )
}

enum class VehicleTransferEntryMode(val label: String) {
    QR_SCAN("QR Scan"),
    MANUAL("Admin Manual");

    companion object {
        fun fromRaw(raw: String?): VehicleTransferEntryMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: QR_SCAN
    }
}

enum class VehicleTransferSyncStatus(val label: String) {
    PENDING("Pending"),
    SYNCED("Synced"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): VehicleTransferSyncStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * Parsed metadata extracted from either legacy/existing C&A GAS QR codes OR new structured QR formats.
 */
data class SmartQrParsedPayload(
    val rawQr: String,
    val normalizedQrId: String,
    val productIdHint: Long? = null,
    val productNameHint: String = "",
    val cylinderSizeHint: String = "",
    val categoryHint: String = "",
    val companyBrandHint: String = "",
    val stockTypeHint: TransferStockType? = null,
    val isLegacyFormat: Boolean = true
)

/**
 * Backward-compatible C&A GAS QR code parser.
 *
 * Supports:
 * 1. Existing/Old C&A GAS physical QR codes (e.g., `CAG-OXY-0001`, `CGA-QR-00124`, `CG-11KG-001`)
 * 2. Legacy product QRs (`PROD:5`, `CAG-PROD-5`, `CGA-PROD:5`)
 * 3. Legacy pipe/delimited QRs (`C&A|OXYGEN 20 KG|FULL|C&A GAS|SN001` or `LPG|22 KG|EMPTY|EMIRATES GAS|QR09`)
 * 4. New JSON v2 Smart QR codes (`{"v":2,"qr":"CAG2-OXY-901","productId":5,"product":"Oxygen","size":"20 KG","category":"INDUSTRIAL_GAS","company":"C&A GAS","stockType":"FULL"}`)
 * 5. New URI / key-value Smart QR codes (`cagas://cyl?id=CAG2-901&product=Oxygen&size=20KG&company=Arab+Gas&type=EMPTY` or `ID=...;PROD=...;TYPE=FULL`)
 */
object SmartQrCodeParser {

    fun parse(rawInput: String): SmartQrParsedPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        // Format A: New JSON Smart QR
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            runCatching {
                val obj = JSONObject(trimmed)
                val qrId = obj.optString("qr")
                    .ifBlank { obj.optString("qrId") }
                    .ifBlank { obj.optString("qrCodeId") }
                    .ifBlank { obj.optString("id") }
                    .ifBlank { trimmed }
                    .trim()
                    .uppercase()
                val pid = when {
                    obj.has("productId") && obj.optLong("productId", 0L) > 0L -> obj.optLong("productId")
                    obj.has("pid") && obj.optLong("pid", 0L) > 0L -> obj.optLong("pid")
                    else -> null
                }
                val productName = obj.optString("product")
                    .ifBlank { obj.optString("productName") }
                    .ifBlank { obj.optString("name") }
                    .trim()
                val size = obj.optString("size")
                    .ifBlank { obj.optString("cylinderSize") }
                    .trim()
                val category = obj.optString("category")
                    .ifBlank { obj.optString("gasCategory") }
                    .trim()
                val company = obj.optString("company")
                    .ifBlank { obj.optString("brand") }
                    .ifBlank { obj.optString("companyBrand") }
                    .trim()
                val stockType = TransferStockType.fromRawOrNull(
                    obj.optString("stockType")
                        .ifBlank { obj.optString("fillStatus") }
                        .ifBlank { obj.optString("status") }
                        .ifBlank { obj.optString("type") }
                )
                return SmartQrParsedPayload(
                    rawQr = trimmed,
                    normalizedQrId = qrId,
                    productIdHint = pid,
                    productNameHint = productName,
                    cylinderSizeHint = size,
                    categoryHint = category,
                    companyBrandHint = normalizeCompanyBrand(company),
                    stockTypeHint = stockType,
                    isLegacyFormat = obj.optInt("v", 2) < 2
                )
            }
        }

        // Format B: New URI format (cagas://cyl?id=...&product=...&type=FULL&company=Arab+Gas)
        if (trimmed.startsWith("cagas://", ignoreCase = true) || trimmed.startsWith("cna://", ignoreCase = true)) {
            val queryPart = trimmed.substringAfter("?", "")
            val params = parseKeyValuePairs(queryPart, '&')
            val qrId = (params["id"] ?: params["qr"] ?: params["qrid"] ?: trimmed).trim().uppercase()
            val pid = (params["productid"] ?: params["pid"])?.toLongOrNull()?.takeIf { it > 0L }
            val prod = (params["product"] ?: params["productname"] ?: params["name"]).orEmpty().replace("+", " ").trim()
            val size = (params["size"] ?: params["cylindersize"]).orEmpty().replace("+", " ").trim()
            val cat = (params["category"] ?: params["cat"]).orEmpty().replace("+", " ").trim()
            val comp = (params["company"] ?: params["brand"]).orEmpty().replace("+", " ").trim()
            val stockType = TransferStockType.fromRawOrNull(params["stocktype"] ?: params["type"] ?: params["status"])
            return SmartQrParsedPayload(
                rawQr = trimmed,
                normalizedQrId = qrId,
                productIdHint = pid,
                productNameHint = prod,
                cylinderSizeHint = size,
                categoryHint = cat,
                companyBrandHint = normalizeCompanyBrand(comp),
                stockTypeHint = stockType,
                isLegacyFormat = false
            )
        }

        // Format C: Semicolon key=value format (ID=CAG2-101;PROD=Oxygen;SIZE=20 KG;BRAND=C&A GAS;TYPE=FULL)
        if (trimmed.contains("=") && trimmed.contains(";")) {
            val params = parseKeyValuePairs(trimmed, ';')
            val qrId = (params["id"] ?: params["qr"] ?: params["code"] ?: trimmed).trim().uppercase()
            val pid = (params["productid"] ?: params["pid"])?.toLongOrNull()?.takeIf { it > 0L }
            val prod = (params["prod"] ?: params["product"] ?: params["name"]).orEmpty().trim()
            val size = (params["size"] ?: params["cylindersize"]).orEmpty().trim()
            val cat = (params["cat"] ?: params["category"]).orEmpty().trim()
            val comp = (params["company"] ?: params["brand"]).orEmpty().trim()
            val stockType = TransferStockType.fromRawOrNull(params["stocktype"] ?: params["type"] ?: params["status"])
            return SmartQrParsedPayload(
                rawQr = trimmed,
                normalizedQrId = qrId,
                productIdHint = pid,
                productNameHint = prod,
                cylinderSizeHint = size,
                categoryHint = cat,
                companyBrandHint = normalizeCompanyBrand(comp),
                stockTypeHint = stockType,
                isLegacyFormat = false
            )
        }

        // Format D: Legacy pipe-delimited C&A GAS format (e.g., C&A|OXYGEN|FULL|C&A GAS|QR001)
        if (trimmed.contains("|")) {
            val parts = trimmed.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            val stockType = parts.firstNotNullOfOrNull { TransferStockType.fromRawOrNull(it) }
            val brand = parts.firstNotNullOfOrNull { detectBrandFromText(it) }.orEmpty()
            val size = parts.firstNotNullOfOrNull { detectSizeFromText(it) }.orEmpty()
            val qrId = parts.lastOrNull()?.uppercase() ?: trimmed.uppercase()
            val prodHint = parts.firstOrNull { token ->
                !token.equals("C&A", ignoreCase = true) &&
                    !token.equals("C&A GAS", ignoreCase = true) &&
                    !token.equals("LPG", ignoreCase = true) &&
                    !token.equals("INDUSTRIAL", ignoreCase = true) &&
                    TransferStockType.fromRawOrNull(token) == null &&
                    detectBrandFromText(token) == null
            }.orEmpty()
            return SmartQrParsedPayload(
                rawQr = trimmed,
                normalizedQrId = qrId,
                productNameHint = prodHint,
                cylinderSizeHint = size,
                companyBrandHint = brand,
                stockTypeHint = stockType,
                isLegacyFormat = true
            )
        }

        // Format E: Legacy Product Master QR (`PROD:<id>`, `CAG-PROD-<id>`, `CGA-PROD:<id>`)
        val prodRegex = Regex("^(?:CAG-PROD-|CGA-PROD[-:]|PROD:)(\\d+)(?::(FULL|EMPTY))?$", RegexOption.IGNORE_CASE)
        val prodMatch = prodRegex.matchEntire(trimmed)
        if (prodMatch != null) {
            val pid = prodMatch.groupValues[1].toLongOrNull()
            val stockType = TransferStockType.fromRawOrNull(prodMatch.groupValues.getOrNull(2))
            return SmartQrParsedPayload(
                rawQr = trimmed,
                normalizedQrId = trimmed.uppercase(),
                productIdHint = pid,
                stockTypeHint = stockType,
                isLegacyFormat = true
            )
        }

        // Format F: Existing/Old C&A GAS serial/cylinder QR code or plain product name
        val upper = trimmed.uppercase()
        val inferredType = when {
            upper.contains("-FULL") || upper.contains("_FULL") || upper.endsWith(" FULL") -> TransferStockType.FULL
            upper.contains("-EMPTY") || upper.contains("_EMPTY") || upper.endsWith(" EMPTY") -> TransferStockType.EMPTY
            else -> null
        }
        return SmartQrParsedPayload(
            rawQr = trimmed,
            normalizedQrId = upper,
            productNameHint = trimmed,
            cylinderSizeHint = detectSizeFromText(trimmed).orEmpty(),
            companyBrandHint = detectBrandFromText(trimmed).orEmpty(),
            stockTypeHint = inferredType,
            isLegacyFormat = true
        )
    }

    private fun parseKeyValuePairs(source: String, delimiter: Char): Map<String, String> {
        val result = mutableMapOf<String, String>()
        source.split(delimiter).forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = pair.substring(0, idx).trim().lowercase()
                val value = pair.substring(idx + 1).trim()
                if (key.isNotEmpty()) result[key] = value
            }
        }
        return result
    }

    fun normalizeCompanyBrand(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        return when {
            clean.contains("ARAB", ignoreCase = true) -> "Arab Gas"
            clean.contains("EMIRATES", ignoreCase = true) -> "Emirates Gas"
            clean.contains("ADNOC", ignoreCase = true) -> "ADNOC Gas"
            clean.contains("C&A", ignoreCase = true) || clean.contains("CONCORD", ignoreCase = true) -> "C&A GAS"
            else -> clean
        }
    }

    fun detectBrandFromText(text: String): String? {
        return when {
            text.contains("ARAB GAS", ignoreCase = true) || text.contains("ARAB_GAS", ignoreCase = true) || text.contains("-AG-", ignoreCase = true) -> "Arab Gas"
            text.contains("EMIRATES GAS", ignoreCase = true) || text.contains("EMIRATES_GAS", ignoreCase = true) || text.contains("-EG-", ignoreCase = true) -> "Emirates Gas"
            text.contains("ADNOC", ignoreCase = true) -> "ADNOC Gas"
            else -> null
        }
    }

    fun detectSizeFromText(text: String): String? {
        val regex = Regex("(\\d+\\s*(?:KG|CFT|L))", RegexOption.IGNORE_CASE)
        return regex.find(text)?.groupValues?.getOrNull(1)?.uppercase()?.replace(Regex("\\s+"), " ")
    }
}

/**
 * Single resolved QR scan inside an active Vehicle Stock Transfer session.
 * Retaining individual scan entries allows one-tap removal of any accidental scan before saving
 * while guaranteeing strict duplicate QR prevention within the batch.
 */
data class VehicleQrScannedCylinder(
    val scanKey: String,
    val rawQrCode: String,
    val normalizedQrId: String,
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val productCategory: ProductCategory,
    val cylinderSize: String,
    val companyBrand: String,
    val stockType: TransferStockType,
    val scanLeg: VehicleTransferScanLeg,
    val isLegacyFormat: Boolean,
    val fromVehicleFullStock: Int,
    val fromVehicleEmptyStock: Int,
    val toVehicleFullStock: Int,
    val toVehicleEmptyStock: Int,
    val matchedCylinderQrId: String? = null
)

/**
 * Aggregated transfer line for one product showing all 4 independent Full/Empty movement counts
 * between `fromVehicle` and `toVehicle`.
 */
data class VehicleTransferProductLine(
    val productId: Long,
    val productName: String,
    val categoryName: String,
    val productCategory: ProductCategory,
    val cylinderSize: String = "",
    val companyBrand: String = "",
    val fromFullSent: Int = 0,
    val fromEmptyReceived: Int = 0,
    val toFullReceived: Int = 0,
    val toEmptySent: Int = 0,
    val fromCurrentFull: Int = 0,
    val fromCurrentEmpty: Int = 0,
    val toCurrentFull: Int = 0,
    val toCurrentEmpty: Int = 0,
    val scannedQrCodes: List<String> = emptyList()
) {
    val fromFullDelta: Int get() = -fromFullSent
    val fromEmptyDelta: Int get() = +fromEmptyReceived
    val toFullDelta: Int get() = +toFullReceived
    val toEmptyDelta: Int get() = -toEmptySent

    val fromProjectedFull: Int get() = fromCurrentFull - fromFullSent
    val fromProjectedEmpty: Int get() = fromCurrentEmpty + fromEmptyReceived
    val toProjectedFull: Int get() = toCurrentFull + toFullReceived
    val toProjectedEmpty: Int get() = toCurrentEmpty - toEmptySent

    val hasAnyMovement: Boolean
        get() = fromFullSent > 0 || fromEmptyReceived > 0 || toFullReceived > 0 || toEmptySent > 0

    val fullVariance: Int get() = toFullReceived - fromFullSent
    val emptyVariance: Int get() = fromEmptyReceived - toEmptySent
    val hasVariance: Boolean get() = fullVariance != 0 || emptyVariance != 0
}

/**
 * Pure aggregator that converts scanned cylinder records (or Admin manual lines) into grouped
 * product transfer summaries, prevents duplicate QR scans, removes accidental scans, and encodes JSON.
 */
object VehicleTransferBatchAggregator {

    fun isDuplicateQrInBatch(
        existingScans: List<VehicleQrScannedCylinder>,
        normalizedQrId: String
    ): Boolean {
        val target = normalizedQrId.trim().uppercase()
        if (target.isEmpty()) return false
        return existingScans.any { it.normalizedQrId.equals(target, ignoreCase = true) }
    }

    fun removeScan(
        existingScans: List<VehicleQrScannedCylinder>,
        scanKey: String
    ): List<VehicleQrScannedCylinder> = existingScans.filterNot { it.scanKey == scanKey }

    fun aggregateScans(scans: List<VehicleQrScannedCylinder>): List<VehicleTransferProductLine> {
        if (scans.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Long, MutableList<VehicleQrScannedCylinder>>()
        scans.forEach { scan ->
            grouped.getOrPut(scan.productId) { mutableListOf() }.add(scan)
        }
        return grouped.values.map { list ->
            val first = list.first()
            var fromFullSent = 0
            var fromEmptyRecv = 0
            var toFullRecv = 0
            var toEmptySent = 0
            val qrIds = mutableListOf<String>()
            var resolvedBrand = ""
            var resolvedSize = ""

            list.forEach { s ->
                qrIds.add(s.normalizedQrId)
                if (resolvedBrand.isBlank() && s.companyBrand.isNotBlank()) resolvedBrand = s.companyBrand
                if (resolvedSize.isBlank() && s.cylinderSize.isNotBlank()) resolvedSize = s.cylinderSize
                when (s.scanLeg) {
                    VehicleTransferScanLeg.LINKED_FULL_SEND -> {
                        fromFullSent += 1
                        toFullRecv += 1
                    }
                    VehicleTransferScanLeg.LINKED_EMPTY_RETURN -> {
                        fromEmptyRecv += 1
                        toEmptySent += 1
                    }
                    VehicleTransferScanLeg.FROM_FULL_SENT_ONLY -> fromFullSent += 1
                    VehicleTransferScanLeg.FROM_EMPTY_RECEIVED_ONLY -> fromEmptyRecv += 1
                    VehicleTransferScanLeg.TO_FULL_RECEIVED_ONLY -> toFullRecv += 1
                    VehicleTransferScanLeg.TO_EMPTY_SENT_ONLY -> toEmptySent += 1
                }
            }

            VehicleTransferProductLine(
                productId = first.productId,
                productName = first.productName,
                categoryName = first.categoryName,
                productCategory = first.productCategory,
                cylinderSize = resolvedSize,
                companyBrand = resolvedBrand,
                fromFullSent = fromFullSent,
                fromEmptyReceived = fromEmptyRecv,
                toFullReceived = toFullRecv,
                toEmptySent = toEmptySent,
                fromCurrentFull = first.fromVehicleFullStock,
                fromCurrentEmpty = first.fromVehicleEmptyStock,
                toCurrentFull = first.toVehicleFullStock,
                toCurrentEmpty = first.toVehicleEmptyStock,
                scannedQrCodes = qrIds
            )
        }
    }

    fun buildReadableSummary(
        fromVehicleName: String,
        toVehicleName: String,
        lines: List<VehicleTransferProductLine>
    ): String {
        if (lines.isEmpty()) return "No items"
        val itemsText = lines.joinToString("; ") { line ->
            val brandSuffix = if (line.companyBrand.isNotBlank()) " [${line.companyBrand}]" else ""
            "${line.productName}$brandSuffix ($fromVehicleName: -${line.fromFullSent}F/+${line.fromEmptyReceived}E | $toVehicleName: +${line.toFullReceived}F/-${line.toEmptySent}E)"
        }
        return "$fromVehicleName ↔ $toVehicleName: $itemsText"
    }

    fun buildVarianceSummary(lines: List<VehicleTransferProductLine>): String {
        val parts = mutableListOf<String>()
        lines.forEach { line ->
            if (line.hasVariance) {
                val chunks = mutableListOf<String>()
                if (line.fullVariance != 0) {
                    chunks.add("Full sent ${line.fromFullSent} vs recv ${line.toFullReceived}")
                }
                if (line.emptyVariance != 0) {
                    chunks.add("Empty recv ${line.fromEmptyReceived} vs sent ${line.toEmptySent}")
                }
                parts.add("${line.productName}: ${chunks.joinToString(", ")}")
            }
        }
        return parts.joinToString(" | ")
    }

    fun encodeLinesJson(lines: List<VehicleTransferProductLine>): String {
        val arr = JSONArray()
        lines.forEach { line ->
            val obj = JSONObject()
            obj.put("productId", line.productId)
            obj.put("productName", line.productName)
            obj.put("categoryName", line.categoryName)
            obj.put("cylinderSize", line.cylinderSize)
            obj.put("companyBrand", line.companyBrand)
            obj.put("fromFullSent", line.fromFullSent)
            obj.put("fromEmptyReceived", line.fromEmptyReceived)
            obj.put("toFullReceived", line.toFullReceived)
            obj.put("toEmptySent", line.toEmptySent)
            obj.put("scannedQrCodes", JSONArray(line.scannedQrCodes))
            arr.put(obj)
        }
        return arr.toString()
    }
}

/**
 * Durable linked record of a Vehicle-to-Vehicle Smart QR Cylinder Transfer (v9.4.0).
 * Stores exact independent Full/Empty movements for both vehicles, unique reference number,
 * idempotent `transferKey`, offline sync state, Admin override & correction audit linkage.
 */
@Entity(
    tableName = "vehicle_qr_transfers",
    indices = [
        Index(value = ["transferKey"], unique = true),
        Index(value = ["referenceNumber"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["fromVehicleId"]),
        Index(value = ["toVehicleId"]),
        Index(value = ["staffId"]),
        Index(value = ["syncStatus"]),
        Index(value = ["timestampMs"]),
        Index(value = ["remoteId"], unique = true)
    ]
)
data class VehicleQrTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transferKey: String,
    val referenceNumber: String,
    val businessDate: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val fromVehicleId: Long,
    val fromVehicleName: String,
    val toVehicleId: Long,
    val toVehicleName: String,
    val staffId: Long,
    val staffName: String,
    val staffRole: String,
    val entryMode: String = VehicleTransferEntryMode.QR_SCAN.name,
    val totalProducts: Int,
    val totalFromFullSent: Int,
    val totalFromEmptyReceived: Int,
    val totalToFullReceived: Int,
    val totalToEmptySent: Int,
    val scannedQrCount: Int = 0,
    val summaryText: String,
    val itemsJson: String = "[]",
    val hasVariance: Boolean = false,
    val varianceSummary: String = "",
    val usedAdminOverride: Boolean = false,
    val overrideReason: String = "",
    val correctedFromRef: String = "",
    val notes: String = "",
    val syncStatus: String = VehicleTransferSyncStatus.PENDING.name,
    val syncError: String = "",
    val remoteId: String? = null
) {
    val parsedEntryMode: VehicleTransferEntryMode
        get() = VehicleTransferEntryMode.fromRaw(entryMode)

    val parsedSyncStatus: VehicleTransferSyncStatus
        get() = VehicleTransferSyncStatus.fromRaw(syncStatus)
}

@Dao
interface VehicleQrTransferDao {
    @Query("SELECT * FROM vehicle_qr_transfers ORDER BY timestampMs DESC LIMIT :limit")
    fun observeAllTransfers(limit: Int = 300): Flow<List<VehicleQrTransferEntity>>

    @Query("SELECT * FROM vehicle_qr_transfers WHERE fromVehicleId = :vehicleId OR toVehicleId = :vehicleId ORDER BY timestampMs DESC LIMIT :limit")
    fun observeTransfersForVehicle(vehicleId: Long, limit: Int = 200): Flow<List<VehicleQrTransferEntity>>

    @Query("SELECT * FROM vehicle_qr_transfers ORDER BY timestampMs DESC")
    suspend fun getAllTransfersOnce(): List<VehicleQrTransferEntity>

    @Query("SELECT * FROM vehicle_qr_transfers WHERE transferKey = :transferKey LIMIT 1")
    suspend fun getByTransferKey(transferKey: String): VehicleQrTransferEntity?

    @Query("SELECT * FROM vehicle_qr_transfers WHERE referenceNumber = :referenceNumber LIMIT 1")
    suspend fun getByReferenceNumber(referenceNumber: String): VehicleQrTransferEntity?

    @Query("SELECT * FROM vehicle_qr_transfers WHERE syncStatus != 'SYNCED' ORDER BY timestampMs ASC")
    suspend fun getPendingOrFailedOnce(): List<VehicleQrTransferEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: VehicleQrTransferEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: VehicleQrTransferEntity): Long

    @Query(
        "UPDATE vehicle_qr_transfers SET syncStatus = :syncStatus, syncError = :syncError, remoteId = :remoteId WHERE transferKey = :transferKey"
    )
    suspend fun updateSyncState(
        transferKey: String,
        syncStatus: String,
        syncError: String,
        remoteId: String?
    )
}
