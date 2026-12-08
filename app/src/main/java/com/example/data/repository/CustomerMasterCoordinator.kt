package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CustomerMergeAuditEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Result of creating a new Customer Master profile, including structured duplicate detection
 * when an existing customer shares the same name or normalized mobile number.
 */
sealed class CustomerCreateResult {
    data class Created(val customer: CustomerProfileEntity, val message: String) : CustomerCreateResult()
    data class DuplicateWarning(
        val matches: List<CustomerProfileEntity>,
        val message: String
    ) : CustomerCreateResult()
    data class ValidationError(val message: String) : CustomerCreateResult()
}

/**
 * Full Customer Profile summary displayed when Admin or Staff touches a customer's name
 * (Feature C: Name, Customer ID, Mobile, Address, Current Cylinder Balance, Last Delivery,
 * Previous Exchanges, Pending Empty Returns, and Customer Transaction History).
 */
data class CustomerMasterProfileSnapshot(
    val customer: CustomerProfileEntity,
    val activeCylindersAtCustomer: List<CylinderQrEntity>,
    val currentCylinderBalance: Int,
    val lastDeliveryDate: String,
    val lastDeliverySummary: String,
    val previousExchangesCount: Int,
    val pendingEmptyRecords: List<CustomerEmptyPendingRecordEntity>,
    val totalPendingEmptyQty: Int,
    val ledgerHistory: List<SmartQrMovementLedgerEntity>,
    val stockTransactions: List<StockTransactionEntity>
)

/**
 * **C&A GAS – ONE CUSTOMER MASTER DATABASE ENGINE (v11.0.0)**
 *
 * Manages permanent Customer profiles in `enterprise_customers` with auto-generated unique
 * Customer IDs (`CA-CUST-0001`, ...), fast search by name/mobile/ID, recently-used ordering,
 * duplicate warning/prevention, and Admin-authorized non-destructive duplicate merging.
 */
class CustomerMasterCoordinator(
    private val db: ConcordDatabase
) {
    private val enterpriseDao = db.enterprise4Dao()
    private val masterDao = db.customerMasterDao()
    private val cylinderDao = db.qrCylinderDao()
    private val smartDao = db.qrSmartDao()

    val activeCustomersFlow: Flow<List<CustomerProfileEntity>> =
        masterDao.observeActiveCustomersOrderedByRecent()

    val mergeAuditsFlow: Flow<List<CustomerMergeAuditEntity>> =
        masterDao.observeMergeAudits()

    companion object {
        val CUSTOMER_TYPES: List<String> = listOf(
            "RESIDENTIAL",
            "COMMERCIAL",
            "RESTAURANT",
            "INDUSTRIAL",
            "REGULAR",
            "VIP"
        )

        fun normalizeMobile(raw: String): String =
            raw.filter { it.isDigit() }

        fun canCreateCustomer(role: UserRole): Boolean =
            role == UserRole.ADMIN || role == UserRole.STAFF

        fun canMergeDuplicates(role: UserRole): Boolean =
            role == UserRole.ADMIN

        private fun todayDate(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    /**
     * Searches active (non-merged) customers by Name, Mobile Number, or Customer ID.
     */
    suspend fun searchCustomers(query: String): List<CustomerProfileEntity> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return masterDao.getActiveCustomersOnce()
        }
        val digits = normalizeMobile(trimmed)
        return masterDao.searchActiveCustomers(
            query = trimmed,
            digitsQuery = if (digits.isNotBlank()) digits else "__NO_DIGITS_MATCH__"
        )
    }

    suspend fun getRecentlyUsedCustomers(limit: Int = 8): List<CustomerProfileEntity> =
        masterDao.getRecentlyUsedCustomersOnce(limit)

    /**
     * Checks whether any active customer already exists with the same name or mobile number.
     */
    suspend fun findPotentialDuplicates(
        customerName: String,
        mobileNumber: String
    ): List<CustomerProfileEntity> {
        val byName = if (customerName.trim().isNotBlank()) {
            masterDao.findActiveByExactName(customerName.trim())
        } else emptyList()
        val normMob = normalizeMobile(mobileNumber)
        val byMobile = if (normMob.length >= 6) {
            masterDao.findActiveByNormalizedMobile(normMob)
        } else emptyList()
        return (byName + byMobile).distinctBy { it.id }
    }

    /**
     * Feature A & E: Creates a new permanent Customer profile with an automatically generated
     * unique Customer ID (`CA-CUST-xxxx`). Prevents accidental duplicate creation by returning
     * [CustomerCreateResult.DuplicateWarning] when same name or mobile already exists.
     */
    suspend fun createCustomer(
        actor: UserAccountEntity,
        name: String,
        mobileNumber: String = "",
        address: String = "",
        customerType: String = "RESIDENTIAL",
        notes: String = "",
        allowDuplicateOverrideByAdmin: Boolean = false,
        businessDate: String = todayDate()
    ): CustomerCreateResult {
        if (!canCreateCustomer(actor.role)) {
            return CustomerCreateResult.ValidationError("${actor.role.displayLabel} has view-only access and cannot create customers.")
        }
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanName.length < 2) {
            return CustomerCreateResult.ValidationError("Customer Name is required (minimum 2 characters).")
        }
        val cleanMobile = mobileNumber.trim()
        val normMobile = normalizeMobile(cleanMobile)
        if (cleanMobile.isNotBlank() && normMobile.length < 7) {
            return CustomerCreateResult.ValidationError("Enter a valid mobile number (at least 7 digits) or leave optional mobile blank.")
        }

        val duplicates = findPotentialDuplicates(cleanName, cleanMobile)
        if (duplicates.isNotEmpty() && !(allowDuplicateOverrideByAdmin && actor.role == UserRole.ADMIN)) {
            val matchSummary = duplicates.joinToString(", ") {
                "${it.name} (${it.customerCode}${if (it.mobileNumber.isNotBlank()) " • ${it.mobileNumber}" else ""})"
            }
            return CustomerCreateResult.DuplicateWarning(
                matches = duplicates,
                message = "Duplicate customer warning: $matchSummary already exists. Select the existing customer instead of creating a duplicate."
            )
        }

        val now = System.currentTimeMillis()
        val typeClean = customerType.trim().uppercase(Locale.US).ifBlank { "RESIDENTIAL" }

        return try {
            val created = db.withTransaction {
                val seq = masterDao.countAllCustomers() + 1
                var code = "CA-CUST-${seq.toString().padStart(4, '0')}"
                val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
                if (enterpriseDao.getAllCustomersOnce().any { it.customerCode.equals(code, ignoreCase = true) }) {
                    code = "CA-CUST-${seq.toString().padStart(4, '0')}-$suffix"
                }
                val referralCode = "REF-${code.takeLast(4)}-$suffix"
                val entity = CustomerProfileEntity(
                    customerCode = code,
                    name = cleanName,
                    mobileNumber = cleanMobile,
                    normalizedMobile = normMobile,
                    address = address.trim(),
                    category = typeClean,
                    status = "ACTIVE",
                    notes = notes.trim(),
                    referralCode = referralCode,
                    createdBy = "${actor.displayName} (${actor.role.name})",
                    createdAtMs = now,
                    updatedAtMs = now,
                    lastDeliveryAtMs = 0L
                )
                val id = enterpriseDao.insertCustomer(entity)
                val saved = enterpriseDao.getCustomerById(id) ?: entity.copy(id = id)

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "CUST_CREATE_${saved.customerCode}_$now",
                        activeQrCodeId = saved.customerCode,
                        eventType = "CUSTOMER_CREATED",
                        actorId = actor.id,
                        actorName = actor.displayName,
                        actorRole = actor.role.name,
                        details = "Created Customer ${saved.name} (${saved.customerCode}, Mobile=${saved.mobileNumber.ifBlank { "N/A" }}, Type=${saved.category})",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
                saved
            }
            CustomerCreateResult.Created(
                customer = created,
                message = "Customer '${created.name}' saved permanently (${created.customerCode})."
            )
        } catch (e: Exception) {
            CustomerCreateResult.ValidationError(e.message ?: "Unable to save customer profile.")
        }
    }

    /**
     * Feature C: Loads complete live profile snapshot for any customer (touch-to-open).
     */
    suspend fun loadCustomerProfileSnapshot(customerId: Long): CustomerMasterProfileSnapshot? {
        val customer = enterpriseDao.getCustomerById(customerId) ?: return null
        val ledger = masterDao.getLedgerForCustomerOnce(customer.id, customer.name)
        val txs = masterDao.getTransactionsForCustomerOnce(customer.id, customer.name)
        val pendingRecords = masterDao.getPendingEmptiesForCustomerOnce(customer.id, customer.name)
        val activeAtCustomer = cylinderDao.getAllOnce().filter {
            it.isActive &&
                it.replacedByQrCodeId.isBlank() &&
                it.locationType == CylinderLocationType.CUSTOMER &&
                it.customerName.trim().equals(customer.name.trim(), ignoreCase = true)
        }

        val lastLedgerDelivery = ledger.firstOrNull {
            it.operationType == "FULL_CYLINDER_DELIVERY" || it.operationType == "CUSTOMER_FULL_EXCHANGE"
        }
        val lastDeliveryDate = lastLedgerDelivery?.businessDate
            ?: txs.firstOrNull()?.businessDate
            ?: "No deliveries yet"
        val lastDeliverySummary = lastLedgerDelivery?.let {
            "${it.operationType.replace("_", " ")} • ${it.productSummary} (Full ${it.fullTransferredQty}, Empty ${it.emptyTransferredQty})"
        } ?: txs.firstOrNull()?.let {
            "${it.type.name.replace("_", " ")} x${it.quantity}"
        } ?: "First-time customer"

        val exchangesCount = ledger.count { it.operationType == "CUSTOMER_FULL_EXCHANGE" }
        val openPendingQty = pendingRecords
            .filter { it.status != "CLEARED" && it.emptyPendingQty > 0 }
            .sumOf { it.emptyPendingQty }

        return CustomerMasterProfileSnapshot(
            customer = customer,
            activeCylindersAtCustomer = activeAtCustomer,
            currentCylinderBalance = activeAtCustomer.size,
            lastDeliveryDate = lastDeliveryDate,
            lastDeliverySummary = lastDeliverySummary,
            previousExchangesCount = exchangesCount,
            pendingEmptyRecords = pendingRecords,
            totalPendingEmptyQty = openPendingQty,
            ledgerHistory = ledger,
            stockTransactions = txs
        )
    }

    /**
     * Admin-Authorized Duplicate Customer Resolution:
     * Merges [duplicateCustomerId] into [primaryCustomerId], atomically re-linking ALL
     * transactions, Smart QR ledger entries, pending empties, orders, and cylinder records
     * to the surviving permanent Customer ID — NEVER deleting any transaction history!
     */
    suspend fun mergeDuplicateCustomersAtomic(
        admin: UserAccountEntity,
        primaryCustomerId: Long,
        duplicateCustomerId: Long,
        reason: String,
        businessDate: String = todayDate()
    ): OperationResult {
        if (!canMergeDuplicates(admin.role)) {
            return OperationResult.ValidationError("Only Admin is authorized to merge duplicate customer profiles.")
        }
        if (primaryCustomerId == duplicateCustomerId) {
            return OperationResult.ValidationError("Select two different customer profiles to merge.")
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return OperationResult.ValidationError("Enter an audit reason before merging duplicate customers.")
        }
        val primary = enterpriseDao.getCustomerById(primaryCustomerId)
            ?: return OperationResult.ValidationError("Primary customer profile not found.")
        val duplicate = enterpriseDao.getCustomerById(duplicateCustomerId)
            ?: return OperationResult.ValidationError("Duplicate customer profile not found.")
        if (primary.status == "MERGED") {
            return OperationResult.ValidationError("Primary customer '${primary.name}' is already merged.")
        }
        if (duplicate.status == "MERGED") {
            return OperationResult.ValidationError("Customer '${duplicate.name}' was already merged.")
        }

        val now = System.currentTimeMillis()
        return try {
            val summaryMsg = db.withTransaction {
                val txRelinked = masterDao.relinkTransactions(
                    primaryId = primary.id,
                    primaryCode = primary.customerCode,
                    primaryName = primary.name,
                    duplicateId = duplicate.id,
                    duplicateName = duplicate.name
                )
                val ledgerRelinked = masterDao.relinkSmartQrLedger(
                    primaryId = primary.id,
                    primaryCode = primary.customerCode,
                    primaryName = primary.name,
                    duplicateId = duplicate.id,
                    duplicateName = duplicate.name
                )
                val pendingRelinked = masterDao.relinkPendingEmptyRecords(
                    primaryId = primary.id,
                    primaryCode = primary.customerCode,
                    primaryName = primary.name,
                    duplicateId = duplicate.id,
                    duplicateName = duplicate.name
                )
                val ordersRelinked = masterDao.relinkEnterpriseOrders(
                    primaryId = primary.id,
                    primaryName = primary.name,
                    duplicateId = duplicate.id
                )
                masterDao.relinkCylindersByCustomerName(primary.name, duplicate.name)

                // Preserve any missing contact info on the primary record without losing data
                val updatedPrimary = primary.copy(
                    mobileNumber = primary.mobileNumber.ifBlank { duplicate.mobileNumber },
                    normalizedMobile = primary.normalizedMobile.ifBlank { duplicate.normalizedMobile },
                    address = primary.address.ifBlank { duplicate.address },
                    notes = listOf(primary.notes, duplicate.notes).filter { it.isNotBlank() }.distinct().joinToString(" | "),
                    lastDeliveryAtMs = maxOf(primary.lastDeliveryAtMs, duplicate.lastDeliveryAtMs),
                    updatedAtMs = now
                )
                enterpriseDao.updateCustomer(updatedPrimary)

                // Mark duplicate as MERGED (never deleted!)
                enterpriseDao.updateCustomer(
                    duplicate.copy(
                        status = "MERGED",
                        mergedIntoCustomerId = primary.id,
                        notes = "${duplicate.notes} [Merged into ${primary.customerCode} by ${admin.displayName}: $cleanReason]".trim(),
                        updatedAtMs = now
                    )
                )

                val mergeKey = "CMERGE_${primary.customerCode}_${duplicate.customerCode}_$now"
                masterDao.insertMergeAudit(
                    CustomerMergeAuditEntity(
                        mergeKey = mergeKey,
                        primaryCustomerId = primary.id,
                        primaryCustomerCode = primary.customerCode,
                        primaryCustomerName = primary.name,
                        mergedCustomerId = duplicate.id,
                        mergedCustomerCode = duplicate.customerCode,
                        mergedCustomerName = duplicate.name,
                        relinkedTransactionsCount = txRelinked,
                        relinkedLedgerCount = ledgerRelinked,
                        relinkedPendingCount = pendingRelinked,
                        relinkedOrdersCount = ordersRelinked,
                        adminId = admin.id,
                        adminName = admin.displayName,
                        reason = cleanReason,
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )

                smartDao.insertAuditEventIgnore(
                    QrSmartAuditEventEntity(
                        eventKey = "AUD_$mergeKey",
                        activeQrCodeId = primary.customerCode,
                        eventType = "CUSTOMER_DUPLICATE_MERGED",
                        actorId = admin.id,
                        actorName = admin.displayName,
                        actorRole = admin.role.name,
                        details = "Merged ${duplicate.name} (${duplicate.customerCode}) into ${primary.name} (${primary.customerCode}). Re-linked $txRelinked txs, $ledgerRelinked QR logs, $pendingRelinked pending empties. Reason: $cleanReason",
                        businessDate = businessDate,
                        timestampMs = now
                    )
                )
                "Merged '${duplicate.name}' (${duplicate.customerCode}) into '${primary.name}' (${primary.customerCode}). Preserved & re-linked all history ($txRelinked txs, $ledgerRelinked QR logs, $pendingRelinked pending)."
            }
            OperationResult.Success(summaryMsg, createdId = primary.id)
        } catch (e: Exception) {
            OperationResult.ValidationError(e.message ?: "Duplicate merge failed.")
        }
    }
}
