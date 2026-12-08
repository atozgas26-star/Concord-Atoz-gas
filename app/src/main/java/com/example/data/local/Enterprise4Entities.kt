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
 * C&A GAS — Enterprise Upgrade 4.0 Additive Room Entities & DAO (DB v19).
 *
 * Strictly additive and backward-compatible with DB v1–v18:
 * - Never alters or resets existing users, PINs, products, vehicles, stock_transactions,
 *   QR Smart Exchange, C&A Smart Exchange (Arab Gas vs Emirates Gas), or Smart Fleet 3.0 tables.
 * - Immutable audit logs (`enterprise_audit_logs`) and posted double-entry journals
 *   intentionally omit DELETE operations so financial/security history cannot be tampered with.
 */

@Entity(
    tableName = "enterprise_customers",
    indices = [
        Index(value = ["customerCode"], unique = true),
        Index(value = ["normalizedMobile"]),
        Index(value = ["category"]),
        Index(value = ["status"]),
        Index(value = ["referralCode"], unique = true)
    ]
)
data class CustomerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerCode: String,
    val name: String,
    val mobileNumber: String,
    val normalizedMobile: String,
    val whatsappNumber: String = "",
    val email: String = "",
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** RESIDENTIAL, COMMERCIAL, INDUSTRIAL, REGULAR, NEW_CUSTOMER, VIP */
    val category: String = "RESIDENTIAL",
    /** ACTIVE, INACTIVE, ON_HOLD */
    val status: String = "ACTIVE",
    val deliveryArea: String = "Umm Al Quwain",
    val deliveryInstructions: String = "",
    val notes: String = "",
    val customerTrn: String = "",
    val creditLimitAed: Double = 0.0,
    val outstandingBalanceAed: Double = 0.0,
    val referralCode: String,
    val referredByCustomerId: Long? = null,
    val cashbackBalanceAed: Double = 0.0,
    val loyaltyPoints: Int = 0,
    val createdBy: String = "Admin",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false,
    val lastDeliveryAtMs: Long = 0L,
    val mergedIntoCustomerId: Long? = null
)

@Entity(
    tableName = "enterprise_customer_feedback",
    indices = [
        Index(value = ["feedbackKey"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["entryType"])
    ]
)
data class CustomerFeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feedbackKey: String,
    val customerId: Long,
    val customerName: String,
    /** COMPLAINT or FEEDBACK */
    val entryType: String = "FEEDBACK",
    val rating: Int = 5,
    val message: String,
    /** OPEN, RESOLVED */
    val status: String = "OPEN",
    val resolutionNotes: String = "",
    val recordedBy: String = "Admin",
    val createdAtMs: Long = System.currentTimeMillis(),
    val resolvedAtMs: Long = 0L
)

@Entity(
    tableName = "enterprise_orders",
    indices = [
        Index(value = ["orderNumber"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["status"]),
        Index(value = ["assignedStaffId"]),
        Index(value = ["businessDate"])
    ]
)
data class CustomerOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String,
    val businessDate: String,
    val customerId: Long,
    val customerName: String,
    val customerMobile: String = "",
    val customerAddress: String = "",
    val customerLat: Double? = null,
    val customerLng: Double? = null,
    /** NEW_ORDER, CONFIRMED, ASSIGNED, PREPARING, OUT_FOR_DELIVERY, DELIVERED, FAILED_DELIVERY, CANCELLED */
    val status: String = "NEW_ORDER",
    val isUrgent: Boolean = false,
    val scheduledDeliveryDate: String = "",
    val deliveryInstructions: String = "",
    val notes: String = "",
    val itemsSummary: String = "",
    val totalCylinders: Int = 0,
    /** EXCLUSIVE, INCLUSIVE, ZERO_RATED, EXEMPT */
    val taxMode: String = "EXCLUSIVE",
    val vatRatePercent: Double = 5.0,
    val subtotalAed: Double = 0.0,
    val discountAed: Double = 0.0,
    val deliveryChargeAed: Double = 0.0,
    val deliveryChargeTaxable: Boolean = true,
    val vatAmountAed: Double = 0.0,
    val grandTotalAed: Double = 0.0,
    val assignedStaffId: Long = 0L,
    val assignedStaffName: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val linkedDispatchKey: String = "",
    val linkedInvoiceNumber: String = "",
    val cancelReason: String = "",
    val createdBy: String = "Admin",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "enterprise_order_items",
    indices = [
        Index(value = ["orderId"]),
        Index(value = ["productId"])
    ]
)
data class CustomerOrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val productId: Long,
    val productName: String,
    val categoryName: String = "",
    val quantity: Int,
    val unitPriceAed: Double,
    val lineTotalAed: Double
)

@Entity(
    tableName = "enterprise_notification_templates",
    indices = [Index(value = ["eventCode"], unique = true)]
)
data class CustomerNotificationTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventCode: String,
    val title: String,
    val templateEn: String,
    val templateAr: String,
    val templateMl: String,
    val templateTa: String,
    val templateHi: String,
    val templatePs: String,
    val isActive: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "enterprise_notification_logs",
    indices = [
        Index(value = ["logKey"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class CustomerNotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val logKey: String,
    val customerId: Long,
    val customerName: String,
    val eventCode: String,
    val languageCode: String,
    /** IN_APP, WHATSAPP_TEMPLATE */
    val channel: String = "WHATSAPP_TEMPLATE",
    val renderedMessage: String,
    val status: String = "QUEUED",
    val sentBy: String = "System",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "enterprise_loyalty_config")
data class LoyaltyReferralConfigEntity(
    @PrimaryKey val id: Int = 1,
    val programEnabled: Boolean = true,
    val referrerRewardAed: Double = 10.0,
    val newCustomerRewardAed: Double = 5.0,
    val minimumOrderAmountAed: Double = 50.0,
    val cashbackExpiryDays: Int = 90,
    val maxRewardPerCustomerAed: Double = 500.0,
    val pointsPer10Aed: Int = 1,
    val updatedBy: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "enterprise_loyalty_ledger",
    indices = [
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class LoyaltyRewardLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dedupeKey: String,
    val customerId: Long,
    val customerName: String,
    /** REFERRAL_BONUS, WELCOME_BONUS, ORDER_POINTS, CASHBACK_REDEEM, ADMIN_ADJUST */
    val rewardType: String,
    val cashbackDeltaAed: Double = 0.0,
    val pointsDelta: Int = 0,
    val referenceId: String = "",
    val notes: String = "",
    val recordedBy: String = "System",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "enterprise_vat_config")
data class VatConfigEntity(
    @PrimaryKey val id: Int = 1,
    val companyName: String = "C&A GAS — Industrial & LPG Distribution",
    val companyAddress: String = "Umm Al Quwain, United Arab Emirates",
    val companyPhone: String = "+971 6 765 0000",
    val companyTrn: String = "100000000000003",
    val defaultVatRatePercent: Double = 5.0,
    val deliveryChargeTaxable: Boolean = true,
    /** EXCLUSIVE or INCLUSIVE */
    val defaultTaxMode: String = "EXCLUSIVE",
    val invoicePrefix: String = "CA-INV",
    val creditNotePrefix: String = "CA-CN",
    val nextInvoiceSequence: Long = 1001L,
    val nextCreditNoteSequence: Long = 101L,
    val updatedBy: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "enterprise_invoices",
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["invoiceDate"]),
        Index(value = ["paymentStatus"])
    ]
)
data class EnterpriseInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val dedupeKey: String,
    val orderId: Long? = null,
    val orderNumber: String = "",
    val customerId: Long,
    val customerName: String,
    val customerMobile: String = "",
    val customerAddress: String = "",
    val customerTrn: String = "",
    /** CASH, CREDIT, CREDIT_NOTE */
    val invoiceType: String = "CASH",
    /** EXCLUSIVE, INCLUSIVE, ZERO_RATED, EXEMPT */
    val taxMode: String = "EXCLUSIVE",
    val invoiceDate: String,
    val dueDate: String,
    val subtotalAed: Double,
    val discountAed: Double = 0.0,
    val deliveryChargeAed: Double = 0.0,
    val deliveryChargeTaxable: Boolean = true,
    val taxableAmountAed: Double,
    val vatRatePercent: Double = 5.0,
    val vatAmountAed: Double,
    val grandTotalAed: Double,
    val paidAmountAed: Double = 0.0,
    val balanceDueAed: Double,
    /** UNPAID, PARTIAL, PAID, CANCELLED, REFUNDED */
    val paymentStatus: String = "UNPAID",
    val staffId: Long = 0L,
    val staffName: String = "",
    val vehicleId: Long = 0L,
    val vehicleName: String = "",
    val referenceInvoiceNumber: String = "",
    val cancelReason: String = "",
    val notes: String = "",
    val createdBy: String = "Admin",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "enterprise_invoice_items",
    indices = [Index(value = ["invoiceId"])]
)
data class EnterpriseInvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val productId: Long = 0L,
    val productName: String,
    val quantity: Int,
    val unitPriceAed: Double,
    val lineTotalAed: Double
)

@Entity(
    tableName = "enterprise_payments",
    indices = [
        Index(value = ["paymentRef"], unique = true),
        Index(value = ["invoiceId"]),
        Index(value = ["customerId"]),
        Index(value = ["businessDate"])
    ]
)
data class EnterprisePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentRef: String,
    val businessDate: String,
    val invoiceId: Long,
    val invoiceNumber: String,
    val customerId: Long,
    val customerName: String,
    val amountAed: Double,
    /** CASH, BANK_TRANSFER, CREDIT_ADJUSTMENT, REFUND (CARD is Coming Soon — never simulated) */
    val method: String = "CASH",
    val isRefund: Boolean = false,
    val notes: String = "",
    val recordedBy: String = "Admin",
    val recordedByRole: String = "ADMIN",
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "enterprise_expenses",
    indices = [
        Index(value = ["expenseKey"], unique = true),
        Index(value = ["businessDate"]),
        Index(value = ["category"]),
        Index(value = ["approvalStatus"])
    ]
)
data class EnterpriseExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseKey: String,
    val businessDate: String,
    /** FUEL, VEHICLE_MAINTENANCE, SALARY, RENT, UTILITIES, OFFICE, DELIVERY, EMERGENCY, OTHER */
    val category: String,
    val description: String,
    val netAmountAed: Double,
    val vatAmountAed: Double = 0.0,
    val totalAmountAed: Double,
    /** CASH, BANK_TRANSFER */
    val paymentMethod: String = "CASH",
    val receiptUri: String = "",
    /** PENDING, APPROVED, REJECTED */
    val approvalStatus: String = "APPROVED",
    val enteredBy: String = "Admin",
    val approvedBy: String = "",
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "enterprise_supplier_payables",
    indices = [
        Index(value = ["purchaseInvoiceNo"], unique = true),
        Index(value = ["supplierName"]),
        Index(value = ["businessDate"]),
        Index(value = ["status"])
    ]
)
data class SupplierPayableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseInvoiceNo: String,
    val businessDate: String,
    val supplierName: String,
    val itemsSummary: String,
    val netAmountAed: Double,
    val vatAmountAed: Double,
    val totalAmountAed: Double,
    val paidAmountAed: Double = 0.0,
    /** UNPAID, PARTIAL, PAID */
    val status: String = "UNPAID",
    val linkedStockTxRef: String = "",
    val notes: String = "",
    val recordedBy: String = "Admin",
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "accounting_accounts",
    indices = [Index(value = ["accountCode"], unique = true)]
)
data class AccountingAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountCode: String,
    val accountName: String,
    /** ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE */
    val accountType: String,
    /** DEBIT or CREDIT */
    val normalBalance: String,
    val isSystemAccount: Boolean = true,
    val isActive: Boolean = true
)

@Entity(
    tableName = "accounting_journals",
    indices = [
        Index(value = ["journalNumber"], unique = true),
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["businessDate"])
    ]
)
data class AccountingJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val journalNumber: String,
    val dedupeKey: String,
    val businessDate: String,
    val description: String,
    /** INVOICE, PAYMENT, REFUND, EXPENSE, SUPPLIER_PURCHASE, SUPPLIER_PAYMENT, REVERSAL, MANUAL */
    val sourceType: String,
    val sourceRef: String = "",
    val totalDebitAed: Double,
    val totalCreditAed: Double,
    val reversalOfJournalId: Long? = null,
    val createdBy: String = "System",
    val createdAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(
    tableName = "accounting_entries",
    indices = [
        Index(value = ["journalId"]),
        Index(value = ["accountCode"])
    ]
)
data class AccountingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val journalId: Long,
    val businessDate: String,
    val accountCode: String,
    val accountName: String,
    val debitAed: Double = 0.0,
    val creditAed: Double = 0.0,
    val lineMemo: String = ""
)

/**
 * Immutable tamper-resistant Enterprise Audit Log.
 * Intentionally provides NO update or delete methods in the DAO.
 */
@Entity(
    tableName = "enterprise_audit_logs",
    indices = [
        Index(value = ["auditKey"], unique = true),
        Index(value = ["actionType"]),
        Index(value = ["recordType"]),
        Index(value = ["timestampMs"])
    ]
)
data class EnterpriseAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val auditKey: String,
    val actorUserId: Long,
    val actorName: String,
    val actorRole: String,
    val actionType: String,
    val recordType: String,
    val recordId: String,
    val previousValue: String = "",
    val newValue: String = "",
    val reason: String = "",
    val deviceInfo: String = "Android",
    val timestampMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

// ============================================================================
// 19. SUPERVISOR RBAC PERMISSION CONFIGURATION (Admin-Configured)
// ============================================================================
@Entity(tableName = "supervisor_permissions")
data class SupervisorPermissionConfigEntity(
    @PrimaryKey val supervisorUserId: Long,
    val supervisorUsername: String = "",
    val supervisorDisplayName: String = "",
    val grantedPermissionsCsv: String = com.example.data.model.SupervisorPermission.DEFAULT_CSV,
    val updatedByAdminName: String = "System",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Dao
interface Enterprise4Dao {
    // ── Customers & Feedback ────────────────────────────────────────────────
    @Query("SELECT * FROM enterprise_customers ORDER BY name ASC")
    fun observeAllCustomers(): Flow<List<CustomerProfileEntity>>

    @Query("SELECT * FROM enterprise_customers ORDER BY name ASC")
    suspend fun getAllCustomersOnce(): List<CustomerProfileEntity>

    @Query("SELECT * FROM enterprise_customers WHERE id = :customerId LIMIT 1")
    suspend fun getCustomerById(customerId: Long): CustomerProfileEntity?

    @Query("SELECT * FROM enterprise_customers WHERE normalizedMobile = :normalizedMobile LIMIT 1")
    suspend fun getCustomerByMobile(normalizedMobile: String): CustomerProfileEntity?

    @Query("SELECT * FROM enterprise_customers WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getCustomerByExactName(name: String): CustomerProfileEntity?

    @Query("SELECT * FROM enterprise_customers WHERE UPPER(referralCode) = UPPER(:code) LIMIT 1")
    suspend fun getCustomerByReferralCode(code: String): CustomerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(customer: CustomerProfileEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerProfileEntity)

    @Query("SELECT * FROM enterprise_customer_feedback ORDER BY createdAtMs DESC")
    fun observeAllFeedback(): Flow<List<CustomerFeedbackEntity>>

    @Query("SELECT * FROM enterprise_customer_feedback WHERE customerId = :customerId ORDER BY createdAtMs DESC")
    suspend fun getFeedbackForCustomerOnce(customerId: Long): List<CustomerFeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFeedback(feedback: CustomerFeedbackEntity): Long

    @Update
    suspend fun updateFeedback(feedback: CustomerFeedbackEntity)

    // ── Orders & Order Items ────────────────────────────────────────────────
    @Query("SELECT * FROM enterprise_orders ORDER BY createdAtMs DESC")
    fun observeAllOrders(): Flow<List<CustomerOrderEntity>>

    @Query("SELECT * FROM enterprise_orders ORDER BY createdAtMs DESC")
    suspend fun getAllOrdersOnce(): List<CustomerOrderEntity>

    @Query("SELECT * FROM enterprise_orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderById(orderId: Long): CustomerOrderEntity?

    @Query("SELECT * FROM enterprise_orders WHERE orderNumber = :orderNumber LIMIT 1")
    suspend fun getOrderByNumber(orderNumber: String): CustomerOrderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrder(order: CustomerOrderEntity): Long

    @Update
    suspend fun updateOrder(order: CustomerOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<CustomerOrderItemEntity>)

    @Query("SELECT * FROM enterprise_order_items WHERE orderId = :orderId ORDER BY id ASC")
    suspend fun getOrderItemsOnce(orderId: Long): List<CustomerOrderItemEntity>

    @Query("SELECT * FROM enterprise_order_items")
    fun observeAllOrderItems(): Flow<List<CustomerOrderItemEntity>>

    // ── Notification Templates & Logs ───────────────────────────────────────
    @Query("SELECT * FROM enterprise_notification_templates ORDER BY id ASC")
    fun observeNotificationTemplates(): Flow<List<CustomerNotificationTemplateEntity>>

    @Query("SELECT * FROM enterprise_notification_templates WHERE eventCode = :eventCode LIMIT 1")
    suspend fun getNotificationTemplate(eventCode: String): CustomerNotificationTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotificationTemplateIfMissing(template: CustomerNotificationTemplateEntity)

    @Query("SELECT * FROM enterprise_notification_logs ORDER BY createdAtMs DESC LIMIT 200")
    fun observeNotificationLogs(): Flow<List<CustomerNotificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotificationLog(log: CustomerNotificationLogEntity): Long

    // ── Loyalty & Referrals ─────────────────────────────────────────────────
    @Query("SELECT * FROM enterprise_loyalty_config WHERE id = 1 LIMIT 1")
    fun observeLoyaltyConfig(): Flow<LoyaltyReferralConfigEntity?>

    @Query("SELECT * FROM enterprise_loyalty_config WHERE id = 1 LIMIT 1")
    suspend fun getLoyaltyConfigOnce(): LoyaltyReferralConfigEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLoyaltyConfigIfMissing(config: LoyaltyReferralConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoyaltyConfig(config: LoyaltyReferralConfigEntity)

    @Query("SELECT * FROM enterprise_loyalty_ledger ORDER BY createdAtMs DESC LIMIT 250")
    fun observeLoyaltyLedger(): Flow<List<LoyaltyRewardLedgerEntity>>

    @Query("SELECT * FROM enterprise_loyalty_ledger WHERE customerId = :customerId ORDER BY createdAtMs DESC")
    suspend fun getLoyaltyLedgerForCustomerOnce(customerId: Long): List<LoyaltyRewardLedgerEntity>

    @Query("SELECT COUNT(*) FROM enterprise_loyalty_ledger WHERE dedupeKey = :dedupeKey")
    suspend fun countLoyaltyByDedupeKey(dedupeKey: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLoyaltyLedger(entry: LoyaltyRewardLedgerEntity): Long

    // ── VAT Config, Invoices & Payments ─────────────────────────────────────
    @Query("SELECT * FROM enterprise_vat_config WHERE id = 1 LIMIT 1")
    fun observeVatConfig(): Flow<VatConfigEntity?>

    @Query("SELECT * FROM enterprise_vat_config WHERE id = 1 LIMIT 1")
    suspend fun getVatConfigOnce(): VatConfigEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVatConfigIfMissing(config: VatConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVatConfig(config: VatConfigEntity)

    @Query("SELECT * FROM enterprise_invoices ORDER BY createdAtMs DESC")
    fun observeAllInvoices(): Flow<List<EnterpriseInvoiceEntity>>

    @Query("SELECT * FROM enterprise_invoices ORDER BY createdAtMs DESC")
    suspend fun getAllInvoicesOnce(): List<EnterpriseInvoiceEntity>

    @Query("SELECT * FROM enterprise_invoices WHERE id = :invoiceId LIMIT 1")
    suspend fun getInvoiceById(invoiceId: Long): EnterpriseInvoiceEntity?

    @Query("SELECT * FROM enterprise_invoices WHERE dedupeKey = :dedupeKey LIMIT 1")
    suspend fun getInvoiceByDedupeKey(dedupeKey: String): EnterpriseInvoiceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoice(invoice: EnterpriseInvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: EnterpriseInvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoiceItems(items: List<EnterpriseInvoiceItemEntity>)

    @Query("SELECT * FROM enterprise_invoice_items WHERE invoiceId = :invoiceId ORDER BY id ASC")
    suspend fun getInvoiceItemsOnce(invoiceId: Long): List<EnterpriseInvoiceItemEntity>

    @Query("SELECT * FROM enterprise_payments ORDER BY recordedAtMs DESC")
    fun observeAllPayments(): Flow<List<EnterprisePaymentEntity>>

    @Query("SELECT * FROM enterprise_payments ORDER BY recordedAtMs DESC")
    suspend fun getAllPaymentsOnce(): List<EnterprisePaymentEntity>

    @Query("SELECT * FROM enterprise_payments WHERE paymentRef = :paymentRef LIMIT 1")
    suspend fun getPaymentByRef(paymentRef: String): EnterprisePaymentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: EnterprisePaymentEntity): Long

    // ── Expenses & Supplier Payables ────────────────────────────────────────
    @Query("SELECT * FROM enterprise_expenses ORDER BY recordedAtMs DESC")
    fun observeAllExpenses(): Flow<List<EnterpriseExpenseEntity>>

    @Query("SELECT * FROM enterprise_expenses ORDER BY recordedAtMs DESC")
    suspend fun getAllExpensesOnce(): List<EnterpriseExpenseEntity>

    @Query("SELECT * FROM enterprise_expenses WHERE id = :expenseId LIMIT 1")
    suspend fun getExpenseById(expenseId: Long): EnterpriseExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExpense(expense: EnterpriseExpenseEntity): Long

    @Update
    suspend fun updateExpense(expense: EnterpriseExpenseEntity)

    @Query("SELECT * FROM enterprise_supplier_payables ORDER BY recordedAtMs DESC")
    fun observeSupplierPayables(): Flow<List<SupplierPayableEntity>>

    @Query("SELECT * FROM enterprise_supplier_payables ORDER BY recordedAtMs DESC")
    suspend fun getSupplierPayablesOnce(): List<SupplierPayableEntity>

    @Query("SELECT * FROM enterprise_supplier_payables WHERE id = :payableId LIMIT 1")
    suspend fun getSupplierPayableById(payableId: Long): SupplierPayableEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupplierPayable(payable: SupplierPayableEntity): Long

    @Update
    suspend fun updateSupplierPayable(payable: SupplierPayableEntity)

    // ── Double-Entry Accounting (Append-Only Journals & Entries) ────────────
    @Query("SELECT * FROM accounting_accounts ORDER BY accountCode ASC")
    fun observeAccountingAccounts(): Flow<List<AccountingAccountEntity>>

    @Query("SELECT * FROM accounting_accounts ORDER BY accountCode ASC")
    suspend fun getAccountingAccountsOnce(): List<AccountingAccountEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountingAccountIfMissing(account: AccountingAccountEntity)

    @Query("SELECT * FROM accounting_journals ORDER BY createdAtMs DESC")
    fun observeAccountingJournals(): Flow<List<AccountingJournalEntity>>

    @Query("SELECT * FROM accounting_journals ORDER BY createdAtMs DESC")
    suspend fun getAccountingJournalsOnce(): List<AccountingJournalEntity>

    @Query("SELECT * FROM accounting_journals WHERE id = :journalId LIMIT 1")
    suspend fun getJournalById(journalId: Long): AccountingJournalEntity?

    @Query("SELECT * FROM accounting_journals WHERE dedupeKey = :dedupeKey LIMIT 1")
    suspend fun getJournalByDedupeKey(dedupeKey: String): AccountingJournalEntity?

    @Query("SELECT COUNT(*) FROM accounting_journals WHERE reversalOfJournalId = :originalJournalId")
    suspend fun countReversalsForJournal(originalJournalId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJournal(journal: AccountingJournalEntity): Long

    @Query("SELECT * FROM accounting_entries ORDER BY id DESC")
    fun observeAccountingEntries(): Flow<List<AccountingEntryEntity>>

    @Query("SELECT * FROM accounting_entries ORDER BY id ASC")
    suspend fun getAccountingEntriesOnce(): List<AccountingEntryEntity>

    @Query("SELECT * FROM accounting_entries WHERE journalId = :journalId ORDER BY id ASC")
    suspend fun getEntriesForJournalOnce(journalId: Long): List<AccountingEntryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccountingEntries(entries: List<AccountingEntryEntity>)

    // ── Immutable Audit Log (Append-Only — NO UPDATE / NO DELETE) ───────────
    @Query("SELECT * FROM enterprise_audit_logs ORDER BY timestampMs DESC LIMIT 400")
    fun observeAuditLogs(): Flow<List<EnterpriseAuditLogEntity>>

    @Query("SELECT * FROM enterprise_audit_logs ORDER BY timestampMs DESC")
    suspend fun getAllAuditLogsOnce(): List<EnterpriseAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLog(entry: EnterpriseAuditLogEntity): Long

    // ── Supervisor RBAC Permission Configurations ───────────────────────────
    @Query("SELECT * FROM supervisor_permissions ORDER BY supervisorUserId ASC")
    fun observeAllSupervisorPermissions(): Flow<List<SupervisorPermissionConfigEntity>>

    @Query("SELECT * FROM supervisor_permissions WHERE supervisorUserId = :supervisorUserId LIMIT 1")
    suspend fun getSupervisorPermissionConfigOnce(supervisorUserId: Long): SupervisorPermissionConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupervisorPermissionConfig(config: SupervisorPermissionConfigEntity)
}
