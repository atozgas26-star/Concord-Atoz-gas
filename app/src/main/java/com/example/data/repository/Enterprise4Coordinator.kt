package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountingAccountEntity
import com.example.data.local.AccountingEntryEntity
import com.example.data.local.AccountingJournalEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerFeedbackEntity
import com.example.data.local.CustomerNotificationLogEntity
import com.example.data.local.CustomerNotificationTemplateEntity
import com.example.data.local.CustomerOrderEntity
import com.example.data.local.CustomerOrderItemEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.EnterpriseAuditLogEntity
import com.example.data.local.EnterpriseExpenseEntity
import com.example.data.local.EnterpriseInvoiceEntity
import com.example.data.local.EnterpriseInvoiceItemEntity
import com.example.data.local.EnterprisePaymentEntity
import com.example.data.local.FleetDispatchAssignmentEntity
import com.example.data.local.LoyaltyReferralConfigEntity
import com.example.data.local.LoyaltyRewardLedgerEntity
import com.example.data.local.SupplierPayableEntity
import com.example.data.local.SupervisorPermissionConfigEntity
import com.example.data.local.VatConfigEntity
import com.example.data.model.AuthSession
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole
import com.example.export.ReportTable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

// ── Domain Models & Financial Report Snapshots ───────────────────────────────

enum class EnterpriseReportPreset(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    CUSTOM("Custom Range")
}

data class OrderItemDraft(
    val productId: Long,
    val productName: String,
    val categoryName: String = "",
    val quantity: Int,
    val unitPriceAed: Double
)

data class Customer360Snapshot(
    val customer: CustomerProfileEntity,
    val totalOrders: Int,
    val deliveredOrders: Int,
    val totalInvoicedAed: Double,
    val totalPaidAed: Double,
    val outstandingBalanceAed: Double,
    val creditLimitAed: Double,
    val availableCreditAed: Double,
    val arabGasPendingEmpty: Int,
    val emiratesGasPendingEmpty: Int,
    val totalFullCylindersDelivered: Int,
    val totalEmptyCylindersReturned: Int,
    val complaintsCount: Int,
    val feedbackCount: Int,
    val orders: List<CustomerOrderEntity>,
    val invoices: List<EnterpriseInvoiceEntity>,
    val payments: List<EnterprisePaymentEntity>,
    val feedbackList: List<CustomerFeedbackEntity>,
    val loyaltyLedger: List<LoyaltyRewardLedgerEntity>
)

data class TrialBalanceRow(
    val accountCode: String,
    val accountName: String,
    val accountType: String,
    val totalDebitAed: Double,
    val totalCreditAed: Double,
    val netBalanceAed: Double
)

data class TrialBalanceReport(
    val periodLabel: String,
    val currency: String = "AED",
    val accountingBasis: String = "Accrual Double-Entry",
    val rows: List<TrialBalanceRow>,
    val grandTotalDebitAed: Double,
    val grandTotalCreditAed: Double,
    val isBalanced: Boolean
)

data class ProfitAndLossReport(
    val periodLabel: String,
    val currency: String = "AED",
    val accountingBasis: String = "Accrual Double-Entry",
    val salesRevenueAed: Double,
    val purchaseExpenseAed: Double,
    val operatingExpensesAed: Double,
    val grossProfitAed: Double,
    val netProfitAed: Double
)

data class BalanceSheetReport(
    val asOfDate: String,
    val currency: String = "AED",
    val accountingBasis: String = "Accrual Double-Entry",
    val cashAed: Double,
    val bankAed: Double,
    val accountsReceivableAed: Double,
    val vatInputAed: Double,
    val totalAssetsAed: Double,
    val accountsPayableAed: Double,
    val vatOutputAed: Double,
    val customerAdvancesAed: Double,
    val totalLiabilitiesAed: Double,
    val equityAndRetainedEarningsAed: Double,
    val isBalanced: Boolean
)

data class CashFlowReport(
    val periodLabel: String,
    val currency: String = "AED",
    val cashInflowAed: Double,
    val bankInflowAed: Double,
    val cashOutflowAed: Double,
    val bankOutflowAed: Double,
    val netCashFlowAed: Double
)

data class VatReturnReport(
    val periodLabel: String,
    val currency: String = "AED",
    val companyTrn: String,
    val taxableSalesAed: Double,
    val outputVatAed: Double,
    val inputVatExpensesAed: Double,
    val inputVatPurchasesAed: Double,
    val totalInputVatAed: Double,
    val netVatPayableAed: Double
)

data class EnterpriseBiSnapshot(
    val totalCustomers: Int,
    val activeOrdersCount: Int,
    val deliveredOrdersCount: Int,
    val totalSalesAed: Double,
    val totalCollectedAed: Double,
    val totalReceivableAed: Double,
    val totalExpensesAed: Double,
    val netProfitAed: Double,
    val netVatPayableAed: Double,
    val dailyRevenueTrend: List<Pair<String, Double>>,
    val categoryBreakdown: List<Pair<String, Double>>
)

/**
 * C&A GAS Enterprise Upgrade 4.0 Master Coordinator.
 *
 * Enforces:
 * - Zero auto-deduction of physical cylinder stock on Order creation/confirmation.
 * - Strict RBAC (Owner strictly read-only; Staff scoped; Admin authorized).
 * - Separate Arab Gas vs Emirates Gas balances (never merged).
 * - Decimal-safe [BigDecimal] UAE VAT 5% calculations & balanced Double-Entry Accounting.
 * - Card Payment explicitly disabled ("Coming Soon") — never simulated.
 * - Immutable audit logs & append-only posted accounting journals (corrections via reversals only).
 */
class Enterprise4Coordinator(private val db: ConcordDatabase) {

    private val dao = db.enterprise4Dao()

    companion object {
        const val ACC_CASH = "1000"
        const val ACC_BANK = "1010"
        const val ACC_AR = "1100"
        const val ACC_VAT_INPUT = "1200"
        const val ACC_AP = "2000"
        const val ACC_VAT_OUTPUT = "2100"
        const val ACC_CUSTOMER_ADVANCES = "2200"
        const val ACC_OWNER_EQUITY = "3000"
        const val ACC_SALES_REVENUE = "4000"
        const val ACC_PURCHASE_EXPENSE = "5000"
        const val ACC_OPERATING_EXPENSES = "5100"

        val ORDER_STATUSES = listOf(
            "NEW_ORDER",
            "CONFIRMED",
            "ASSIGNED",
            "PREPARING",
            "OUT_FOR_DELIVERY",
            "DELIVERED",
            "FAILED_DELIVERY",
            "CANCELLED"
        )

        val CUSTOMER_CATEGORIES = listOf(
            "RESIDENTIAL",
            "COMMERCIAL",
            "INDUSTRIAL",
            "REGULAR",
            "NEW_CUSTOMER",
            "VIP"
        )

        val EXPENSE_CATEGORIES = listOf(
            "FUEL",
            "VEHICLE_MAINTENANCE",
            "SALARY",
            "RENT",
            "UTILITIES",
            "OFFICE",
            "DELIVERY",
            "EMERGENCY",
            "OTHER"
        )

        fun defaultChartOfAccounts(): List<AccountingAccountEntity> = listOf(
            AccountingAccountEntity(accountCode = ACC_CASH, accountName = "Cash on Hand", accountType = "ASSET", normalBalance = "DEBIT"),
            AccountingAccountEntity(accountCode = ACC_BANK, accountName = "Bank Account (UAE)", accountType = "ASSET", normalBalance = "DEBIT"),
            AccountingAccountEntity(accountCode = ACC_AR, accountName = "Accounts Receivable", accountType = "ASSET", normalBalance = "DEBIT"),
            AccountingAccountEntity(accountCode = ACC_VAT_INPUT, accountName = "VAT Input (Recoverable)", accountType = "ASSET", normalBalance = "DEBIT"),
            AccountingAccountEntity(accountCode = ACC_AP, accountName = "Accounts Payable", accountType = "LIABILITY", normalBalance = "CREDIT"),
            AccountingAccountEntity(accountCode = ACC_VAT_OUTPUT, accountName = "VAT Output (UAE 5%)", accountType = "LIABILITY", normalBalance = "CREDIT"),
            AccountingAccountEntity(accountCode = ACC_CUSTOMER_ADVANCES, accountName = "Customer Advances", accountType = "LIABILITY", normalBalance = "CREDIT"),
            AccountingAccountEntity(accountCode = ACC_OWNER_EQUITY, accountName = "Owner Equity", accountType = "EQUITY", normalBalance = "CREDIT"),
            AccountingAccountEntity(accountCode = ACC_SALES_REVENUE, accountName = "Sales Revenue", accountType = "REVENUE", normalBalance = "CREDIT"),
            AccountingAccountEntity(accountCode = ACC_PURCHASE_EXPENSE, accountName = "Purchase Expense", accountType = "EXPENSE", normalBalance = "DEBIT"),
            AccountingAccountEntity(accountCode = ACC_OPERATING_EXPENSES, accountName = "Operating Expenses", accountType = "EXPENSE", normalBalance = "DEBIT")
        )

        fun defaultNotificationTemplates(nowMs: Long = System.currentTimeMillis()): List<CustomerNotificationTemplateEntity> = listOf(
            CustomerNotificationTemplateEntity(
                eventCode = "ORDER_CONFIRMED",
                title = "Order Confirmed",
                templateEn = "Dear {customer}, your C&A GAS order #{order} (AED {amount}) is confirmed. Thank you!",
                templateAr = "عزيزي {customer}، تم تأكيد طلبك من C&A GAS رقم #{order} بقيمة {amount} درهم. شكراً لك!",
                templateMl = "പ്രിയ {customer}, നിങ്ങളുടെ C&A GAS ഓർഡർ #{order} (AED {amount}) സ്ഥിരീകരിച്ചു. നന്ദി!",
                templateTa = "அன்புள்ள {customer}, உங்கள் C&A GAS ஆர்டர் #{order} (AED {amount}) உறுதி செய்யப்பட்டது. நன்றி!",
                templateHi = "प्रिय {customer}, आपका C&A GAS ऑर्डर #{order} (AED {amount}) कन्फर्म हो गया है। धन्यवाद!",
                templatePs = "ګران {customer}، ستاسو د C&A GAS امر #{order} (AED {amount}) تایید شو. مننه!",
                updatedAtMs = nowMs
            ),
            CustomerNotificationTemplateEntity(
                eventCode = "OUT_FOR_DELIVERY",
                title = "Out for Delivery",
                templateEn = "Dear {customer}, C&A GAS driver {staff} is on the way with order #{order}.",
                templateAr = "عزيزي {customer}، السائق {staff} من C&A GAS في طريقه لتوصيل طلبك #{order}.",
                templateMl = "പ്രിയ {customer}, C&A GAS ഡ്രൈവർ {staff} ഓർഡർ #{order} വിതരണത്തിനായി പുറപ്പെട്ടു.",
                templateTa = "அன்புள்ள {customer}, C&A GAS ஓட்டுநர் {staff} உங்கள் ஆர்டர் #{order}-ஐ எடுத்துக்கொண்டு வருகிறார்.",
                templateHi = "प्रिय {customer}, C&A GAS ड्राइवर {staff} आपका ऑर्डर #{order} लेकर आ रहे हैं।",
                templatePs = "ګران {customer}، د C&A GAS چلوونکی {staff} ستاسو امر #{order} راوړي.",
                updatedAtMs = nowMs
            ),
            CustomerNotificationTemplateEntity(
                eventCode = "DELIVERY_COMPLETED",
                title = "Delivery Completed",
                templateEn = "Dear {customer}, order #{order} has been delivered by C&A GAS. Total: AED {amount}.",
                templateAr = "عزيزي {customer}، تم تسليم طلبك #{order} من C&A GAS بنجاح. الإجمالي: {amount} درهم.",
                templateMl = "പ്രിയ {customer}, C&A GAS ഓർഡർ #{order} വിജയകരമായി വിതരണം ചെയ്തു. ആകെ: AED {amount}.",
                templateTa = "அன்புள்ள {customer}, C&A GAS ஆர்டர் #{order} வெற்றிகரமாக வழங்கப்பட்டது. மொத்தம்: AED {amount}.",
                templateHi = "प्रिय {customer}, C&A GAS ऑर्डर #{order} सफलतापूर्वक डिलीवर हो गया। कुल: AED {amount}।",
                templatePs = "ګران {customer}، ستاسو د C&A GAS امر #{order} په بریالیتوب سره وسپارل شو. مجموعه: AED {amount}.",
                updatedAtMs = nowMs
            ),
            CustomerNotificationTemplateEntity(
                eventCode = "PAYMENT_RECEIPT",
                title = "Payment Received",
                templateEn = "Dear {customer}, C&A GAS received AED {amount} for #{order}. Thank you!",
                templateAr = "عزيزي {customer}، استلمت C&A GAS مبلغ {amount} درهم للفاتورة #{order}. شكراً لك!",
                templateMl = "പ്രിയ {customer}, #{order} നായി C&A GAS-ന് AED {amount} ലഭിച്ചു. നന്ദി!",
                templateTa = "அன்புள்ள {customer}, #{order}-க்காக AED {amount} பெறப்பட்டது. நன்றி!",
                templateHi = "प्रिय {customer}, C&A GAS को #{order} के लिए AED {amount} प्राप्त हुए। धन्यवाद!",
                templatePs = "ګران {customer}، C&A GAS د #{order} لپاره AED {amount} ترلاسه کړل. مننه!",
                updatedAtMs = nowMs
            ),
            CustomerNotificationTemplateEntity(
                eventCode = "PAYMENT_REMINDER",
                title = "Balance Reminder",
                templateEn = "Dear {customer}, friendly reminder of outstanding balance AED {amount} with C&A GAS.",
                templateAr = "عزيزي {customer}، تذكير ودي بوجود رصيد مستحق قدره {amount} درهم لدى C&A GAS.",
                templateMl = "പ്രിയ {customer}, C&A GAS-ൽ AED {amount} കുടിശ്ശികയുണ്ടെന്ന് ഓർമ്മിപ്പിക്കുന്നു.",
                templateTa = "அன்புள்ள {customer}, C&A GAS-இல் நிலுவைத் தொகை AED {amount} உள்ளதை நினைவூட்டுகிறோம்.",
                templateHi = "प्रिय {customer}, C&A GAS में आपकी बकाया राशि AED {amount} का अनुस्मारक।",
                templatePs = "ګران {customer}، په C&A GAS کې ستاسو پاتې حساب AED {amount} دی.",
                updatedAtMs = nowMs
            )
        )

        fun normalizePhone(raw: String): String = raw.filter { it.isDigit() }

        fun todayIsoDate(nowMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

        fun resolveDateRange(
            preset: EnterpriseReportPreset,
            customStart: String = todayIsoDate(),
            customEnd: String = todayIsoDate(),
            nowMs: Long = System.currentTimeMillis()
        ): Pair<String, String> {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            return when (preset) {
                EnterpriseReportPreset.TODAY -> {
                    val d = fmt.format(cal.time)
                    d to d
                }
                EnterpriseReportPreset.YESTERDAY -> {
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                    val d = fmt.format(cal.time)
                    d to d
                }
                EnterpriseReportPreset.THIS_WEEK -> {
                    val end = fmt.format(cal.time)
                    cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                    val start = fmt.format(cal.time)
                    start to end
                }
                EnterpriseReportPreset.THIS_MONTH -> {
                    val end = fmt.format(cal.time)
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    val start = fmt.format(cal.time)
                    start to end
                }
                EnterpriseReportPreset.LAST_MONTH -> {
                    cal.add(Calendar.MONTH, -1)
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    val start = fmt.format(cal.time)
                    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    val end = fmt.format(cal.time)
                    start to end
                }
                EnterpriseReportPreset.CUSTOM -> {
                    val s = customStart.ifBlank { fmt.format(Date(nowMs)) }
                    val e = customEnd.ifBlank { s }
                    if (s <= e) s to e else e to s
                }
            }
        }
    }

    // ── Reactive Flows ───────────────────────────────────────────────────────
    val customersFlow: Flow<List<CustomerProfileEntity>> = dao.observeAllCustomers()
    val feedbackFlow: Flow<List<CustomerFeedbackEntity>> = dao.observeAllFeedback()
    val ordersFlow: Flow<List<CustomerOrderEntity>> = dao.observeAllOrders()
    val orderItemsFlow: Flow<List<CustomerOrderItemEntity>> = dao.observeAllOrderItems()
    val notificationTemplatesFlow: Flow<List<CustomerNotificationTemplateEntity>> = dao.observeNotificationTemplates()
    val notificationLogsFlow: Flow<List<CustomerNotificationLogEntity>> = dao.observeNotificationLogs()
    val loyaltyConfigFlow: Flow<LoyaltyReferralConfigEntity> = dao.observeLoyaltyConfig().map { it ?: LoyaltyReferralConfigEntity() }
    val loyaltyLedgerFlow: Flow<List<LoyaltyRewardLedgerEntity>> = dao.observeLoyaltyLedger()
    val vatConfigFlow: Flow<VatConfigEntity> = dao.observeVatConfig().map { it ?: VatConfigEntity() }
    val invoicesFlow: Flow<List<EnterpriseInvoiceEntity>> = dao.observeAllInvoices()
    val paymentsFlow: Flow<List<EnterprisePaymentEntity>> = dao.observeAllPayments()
    val expensesFlow: Flow<List<EnterpriseExpenseEntity>> = dao.observeAllExpenses()
    val supplierPayablesFlow: Flow<List<SupplierPayableEntity>> = dao.observeSupplierPayables()
    val accountsFlow: Flow<List<AccountingAccountEntity>> = dao.observeAccountingAccounts()
    val journalsFlow: Flow<List<AccountingJournalEntity>> = dao.observeAccountingJournals()
    val entriesFlow: Flow<List<AccountingEntryEntity>> = dao.observeAccountingEntries()
    val auditLogsFlow: Flow<List<EnterpriseAuditLogEntity>> = dao.observeAuditLogs()

    // ── Seed Defaults Non-Destructively ──────────────────────────────────────
    suspend fun ensureDefaultsSeeded() {
        val now = System.currentTimeMillis()
        dao.insertVatConfigIfMissing(VatConfigEntity(updatedAtMs = now))
        dao.insertLoyaltyConfigIfMissing(LoyaltyReferralConfigEntity(updatedAtMs = now))
        defaultChartOfAccounts().forEach { dao.insertAccountingAccountIfMissing(it) }
        defaultNotificationTemplates(now).forEach { dao.insertNotificationTemplateIfMissing(it) }
    }

    val supervisorPermissionsFlow: Flow<List<SupervisorPermissionConfigEntity>> =
        dao.observeAllSupervisorPermissions()

    suspend fun getEffectiveSupervisorPermissions(supervisorUserId: Long): Set<com.example.data.model.SupervisorPermission> {
        val cfg = dao.getSupervisorPermissionConfigOnce(supervisorUserId)
        return com.example.data.model.SupervisorPermission.parseCsv(cfg?.grantedPermissionsCsv)
    }

    /**
     * Admin-only API to configure permissions for a Supervisor account.
     * Supervisors, Staff, and Owner View are strictly blocked and any attempt is recorded in the audit log.
     */
    suspend fun updateSupervisorPermissions(
        session: AuthSession,
        targetSupervisorId: Long,
        grantedPermissions: Set<com.example.data.model.SupervisorPermission>,
        reason: String = ""
    ): OperationResult {
        requireAdmin(session, "configure Supervisor permissions")?.let { err ->
            if (session.role == UserRole.SUPERVISOR) {
                appendAuditLog(
                    session = session,
                    actionType = "SUPERVISOR_UNAUTHORIZED_ATTEMPT",
                    recordType = "SUPERVISOR_PERMISSION",
                    recordId = targetSupervisorId.toString(),
                    reason = "Blocked attempt to modify Supervisor permissions"
                )
            }
            return err
        }
        return db.withTransaction {
            val target = db.userDao().getUserById(targetSupervisorId)
                ?: return@withTransaction OperationResult.ValidationError("Supervisor account not found.")
            if (target.role != UserRole.SUPERVISOR) {
                return@withTransaction OperationResult.ValidationError(
                    "Permissions can only be assigned to Supervisor accounts (selected user is ${target.role.name})."
                )
            }
            val prevCsv = dao.getSupervisorPermissionConfigOnce(targetSupervisorId)?.grantedPermissionsCsv
                ?: com.example.data.model.SupervisorPermission.DEFAULT_CSV
            val newCsv = com.example.data.model.SupervisorPermission.toCsv(grantedPermissions)
            val now = System.currentTimeMillis()
            dao.upsertSupervisorPermissionConfig(
                SupervisorPermissionConfigEntity(
                    supervisorUserId = target.id,
                    supervisorUsername = target.username,
                    supervisorDisplayName = target.displayName,
                    grantedPermissionsCsv = newCsv,
                    updatedByAdminName = session.name,
                    updatedAtMs = now,
                    syncedToCloud = false
                )
            )
            appendAuditLog(
                session = session,
                actionType = "SUPERVISOR_PERMISSIONS_UPDATED",
                recordType = "SUPERVISOR_PERMISSION",
                recordId = target.id.toString(),
                previousValue = prevCsv,
                newValue = newCsv,
                reason = reason.ifBlank { "Updated by Admin ${session.name}" }
            )
            OperationResult.Success(
                "Updated permissions for Supervisor ${target.displayName} (${grantedPermissions.size} granted).",
                createdId = target.id
            )
        }
    }

    // ── RBAC Guards ──────────────────────────────────────────────────────────
    private fun requireWritable(session: AuthSession): OperationResult.ValidationError? {
        return when (session.role) {
            UserRole.OWNER_VIEW -> OperationResult.ValidationError("Owner View is strictly read-only.")
            UserRole.GUEST -> OperationResult.ValidationError("Guest mode cannot modify company records.")
            UserRole.ADMIN, UserRole.STAFF, UserRole.SUPERVISOR -> null
        }
    }

    private suspend fun requireWritableOrSupervisorPermission(
        session: AuthSession,
        requiredForSupervisor: com.example.data.model.SupervisorPermission,
        actionDescription: String
    ): OperationResult.ValidationError? {
        requireWritable(session)?.let { return it }
        if (session.role == UserRole.SUPERVISOR) {
            val granted = getEffectiveSupervisorPermissions(session.userId)
            if (requiredForSupervisor !in granted) {
                appendAuditLog(
                    session = session,
                    actionType = "SUPERVISOR_UNAUTHORIZED_ATTEMPT",
                    recordType = "RBAC_GUARD",
                    recordId = requiredForSupervisor.name,
                    reason = "Blocked Supervisor attempt to $actionDescription"
                )
                return OperationResult.ValidationError(
                    "Supervisor '${session.name}' is not authorized to $actionDescription (requires Admin permission: ${requiredForSupervisor.label})."
                )
            }
        }
        return null
    }

    private suspend fun requireAdmin(session: AuthSession, action: String): OperationResult.ValidationError? {
        return when (session.role) {
            UserRole.ADMIN -> null
            UserRole.OWNER_VIEW -> OperationResult.ValidationError("Owner View is strictly read-only and cannot $action.")
            UserRole.SUPERVISOR -> {
                appendAuditLog(
                    session = session,
                    actionType = "SUPERVISOR_UNAUTHORIZED_ATTEMPT",
                    recordType = "ADMIN_ONLY_GUARD",
                    recordId = session.userId.toString(),
                    reason = "Blocked Supervisor attempt to $action"
                )
                OperationResult.ValidationError("Supervisor accounts are not authorized to $action (Admin only).")
            }
            UserRole.STAFF -> OperationResult.ValidationError("Staff accounts are not authorized to $action.")
            UserRole.GUEST -> OperationResult.ValidationError("Guest mode is not authorized to $action.")
        }
    }

    // ── Immutable Audit Helper ───────────────────────────────────────────────
    suspend fun appendAuditLog(
        session: AuthSession,
        actionType: String,
        recordType: String,
        recordId: String,
        previousValue: String = "",
        newValue: String = "",
        reason: String = ""
    ) {
        val now = System.currentTimeMillis()
        dao.insertAuditLog(
            EnterpriseAuditLogEntity(
                auditKey = "AUD_${now}_${UUID.randomUUID().toString().take(8)}",
                actorUserId = session.userId,
                actorName = session.name,
                actorRole = session.role.name,
                actionType = actionType,
                recordType = recordType,
                recordId = recordId,
                previousValue = previousValue.take(400),
                newValue = newValue.take(400),
                reason = reason.take(240),
                timestampMs = now
            )
        )
    }

    // ═════════════════════════════════════════════════════════════════════════
    // MODULE 1: SMART CUSTOMER MANAGEMENT, 360° PROFILE, ORDERS, LOYALTY
    // ═════════════════════════════════════════════════════════════════════════

    suspend fun createCustomer(
        session: AuthSession,
        name: String,
        mobileNumber: String,
        whatsappNumber: String = "",
        email: String = "",
        address: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        category: String = "RESIDENTIAL",
        deliveryArea: String = "Umm Al Quwain",
        deliveryInstructions: String = "",
        notes: String = "",
        customerTrn: String = "",
        creditLimitAed: Double = 0.0,
        referralCodeUsed: String = ""
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session,
            com.example.data.model.SupervisorPermission.MANAGE_CUSTOMERS,
            "create customer profiles"
        )?.let { return it }
        if (creditLimitAed > 0.0 && session.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can set customer credit limits.")
        }
        val cleanName = name.trim()
        val cleanMobile = mobileNumber.trim()
        val normalized = normalizePhone(cleanMobile)
        if (cleanName.isBlank()) return OperationResult.ValidationError("Customer name is required.")
        if (normalized.length < 7) return OperationResult.ValidationError("Valid mobile number is required.")

        return db.withTransaction {
            ensureDefaultsSeeded()
            // Duplicate detection (mobile OR exact name)
            dao.getCustomerByMobile(normalized)?.let { existing ->
                return@withTransaction OperationResult.ValidationError(
                    "Duplicate customer detected: ${existing.name} (${existing.customerCode}) already uses this mobile number."
                )
            }
            dao.getCustomerByExactName(cleanName)?.let { existing ->
                return@withTransaction OperationResult.ValidationError(
                    "Duplicate customer detected: ${existing.name} (${existing.customerCode}) already exists."
                )
            }

            val now = System.currentTimeMillis()
            val allCount = dao.getAllCustomersOnce().size + 1
            val customerCode = String.format(Locale.US, "CUST-%04d", allCount)
            val ownReferral = "CAG-${UUID.randomUUID().toString().uppercase(Locale.US).take(6)}"

            var referrer: CustomerProfileEntity? = null
            if (referralCodeUsed.isNotBlank()) {
                referrer = dao.getCustomerByReferralCode(referralCodeUsed.trim())
                if (referrer == null) {
                    return@withTransaction OperationResult.ValidationError("Referral code '${referralCodeUsed.trim()}' was not found.")
                }
            }

            val safeCat = if (category in CUSTOMER_CATEGORIES) category else "RESIDENTIAL"
            val newId = dao.insertCustomer(
                CustomerProfileEntity(
                    customerCode = customerCode,
                    name = cleanName,
                    mobileNumber = cleanMobile,
                    normalizedMobile = normalized,
                    whatsappNumber = whatsappNumber.trim().ifBlank { cleanMobile },
                    email = email.trim(),
                    address = address.trim(),
                    latitude = latitude,
                    longitude = longitude,
                    category = safeCat,
                    status = "ACTIVE",
                    deliveryArea = deliveryArea.trim().ifBlank { "Umm Al Quwain" },
                    deliveryInstructions = deliveryInstructions.trim(),
                    notes = notes.trim(),
                    customerTrn = customerTrn.trim(),
                    creditLimitAed = if (session.role == UserRole.ADMIN) creditLimitAed.coerceAtLeast(0.0) else 0.0,
                    referralCode = ownReferral,
                    referredByCustomerId = referrer?.id,
                    createdBy = session.name,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )

            appendAuditLog(
                session = session,
                actionType = "CUSTOMER_CREATED",
                recordType = "CUSTOMER",
                recordId = customerCode,
                newValue = "$cleanName | $safeCat | CreditLimit: AED ${UaeVatCalculator.bd(creditLimitAed)}"
            )

            OperationResult.Success("Customer $cleanName ($customerCode) created.", createdId = newId)
        }
    }

    suspend fun updateCustomerCreditLimit(
        session: AuthSession,
        customerId: Long,
        newCreditLimitAed: Double,
        reason: String
    ): OperationResult {
        requireAdmin(session, "change customer credit limits")?.let { return it }
        if (newCreditLimitAed < 0.0) return OperationResult.ValidationError("Credit limit cannot be negative.")
        return db.withTransaction {
            val customer = dao.getCustomerById(customerId)
                ?: return@withTransaction OperationResult.ValidationError("Customer not found.")
            val oldLimit = customer.creditLimitAed
            val cleanLimit = UaeVatCalculator.bd(newCreditLimitAed).toDouble()
            dao.updateCustomer(
                customer.copy(
                    creditLimitAed = cleanLimit,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            appendAuditLog(
                session = session,
                actionType = "CREDIT_LIMIT_UPDATED",
                recordType = "CUSTOMER",
                recordId = customer.customerCode,
                previousValue = "AED ${UaeVatCalculator.bd(oldLimit)}",
                newValue = "AED ${UaeVatCalculator.bd(cleanLimit)}",
                reason = reason.ifBlank { "Admin credit policy update" }
            )
            OperationResult.Success("Updated credit limit for ${customer.name} to AED ${UaeVatCalculator.bd(cleanLimit)}.")
        }
    }

    suspend fun recordCustomerFeedback(
        session: AuthSession,
        customerId: Long,
        entryType: String,
        rating: Int,
        message: String
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session = session,
            requiredForSupervisor = SupervisorPermission.MANAGE_CUSTOMERS,
            actionDescription = "record customer feedback or complaints"
        )?.let { return it }
        val cleanMsg = message.trim()
        if (cleanMsg.isBlank()) return OperationResult.ValidationError("Please enter feedback or complaint details.")
        return db.withTransaction {
            val customer = dao.getCustomerById(customerId)
                ?: return@withTransaction OperationResult.ValidationError("Customer not found.")
            val type = if (entryType == "COMPLAINT") "COMPLAINT" else "FEEDBACK"
            val now = System.currentTimeMillis()
            val id = dao.insertFeedback(
                CustomerFeedbackEntity(
                    feedbackKey = "FB_${customerId}_${now}_${UUID.randomUUID().toString().take(6)}",
                    customerId = customer.id,
                    customerName = customer.name,
                    entryType = type,
                    rating = rating.coerceIn(1, 5),
                    message = cleanMsg,
                    status = if (type == "COMPLAINT") "OPEN" else "RESOLVED",
                    recordedBy = session.name,
                    createdAtMs = now
                )
            )
            appendAuditLog(
                session = session,
                actionType = "CUSTOMER_$type",
                recordType = "CUSTOMER",
                recordId = customer.customerCode,
                newValue = cleanMsg
            )
            OperationResult.Success("Recorded $type for ${customer.name}.", createdId = id)
        }
    }

    /**
     * Builds the Customer 360° Profile with strictly separate Arab Gas and Emirates Gas empty balances.
     */
    suspend fun getCustomer360Profile(customerId: Long): Customer360Snapshot? {
        val customer = dao.getCustomerById(customerId) ?: return null
        val orders = dao.getAllOrdersOnce().filter { it.customerId == customerId }
        val invoices = dao.getAllInvoicesOnce().filter { it.customerId == customerId && it.paymentStatus != "CANCELLED" }
        val payments = dao.getAllPaymentsOnce().filter { it.customerId == customerId }
        val feedback = dao.getFeedbackForCustomerOnce(customerId)
        val loyalty = dao.getLoyaltyLedgerForCustomerOnce(customerId)

        // Strict brand separation: Arab Gas vs Emirates Gas from existing C&A GAS tables (NEVER merged!)
        val normalizedName = customer.name.trim().lowercase(Locale.US)
        val pendingEmptyRecords = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
            .filter { it.customerName.trim().lowercase(Locale.US) == normalizedName && it.status != "CLEARED" }
        val arabPending = pendingEmptyRecords.filter {
            it.brandCompany.contains("arab", ignoreCase = true) || it.productName.contains("arab", ignoreCase = true)
        }.sumOf { it.emptyPendingQty }
        val emiratesPending = pendingEmptyRecords.filter {
            it.brandCompany.contains("emirates", ignoreCase = true) || it.productName.contains("emirates", ignoreCase = true)
        }.sumOf { it.emptyPendingQty }

        val dgrRecords = db.differentGasReturnDao().getAllOnce()
            .filter { it.customerName.trim().lowercase(Locale.US) == normalizedName }
        val deliveredFull = dgrRecords.sumOf { it.totalDeliveredQty } + orders.filter { it.status == "DELIVERED" }.sumOf { it.totalCylinders }
        val returnedEmpty = dgrRecords.sumOf { it.totalReturnedQty }

        val totalInvoiced = invoices.filter { it.invoiceType != "CREDIT_NOTE" }
            .fold(BigDecimal.ZERO) { acc, inv -> acc.add(UaeVatCalculator.bd(inv.grandTotalAed)) }
        val totalPaid = payments.fold(BigDecimal.ZERO) { acc, p ->
            val amt = UaeVatCalculator.bd(p.amountAed)
            if (p.isRefund) acc.subtract(amt) else acc.add(amt)
        }.coerceAtLeast(BigDecimal.ZERO)
        val availableCredit = UaeVatCalculator.bd(customer.creditLimitAed)
            .subtract(UaeVatCalculator.bd(customer.outstandingBalanceAed))
            .coerceAtLeast(BigDecimal.ZERO)

        return Customer360Snapshot(
            customer = customer,
            totalOrders = orders.size,
            deliveredOrders = orders.count { it.status == "DELIVERED" },
            totalInvoicedAed = UaeVatCalculator.round2(totalInvoiced).toDouble(),
            totalPaidAed = UaeVatCalculator.round2(totalPaid).toDouble(),
            outstandingBalanceAed = customer.outstandingBalanceAed,
            creditLimitAed = customer.creditLimitAed,
            availableCreditAed = availableCredit.toDouble(),
            arabGasPendingEmpty = arabPending,
            emiratesGasPendingEmpty = emiratesPending,
            totalFullCylindersDelivered = deliveredFull,
            totalEmptyCylindersReturned = returnedEmpty,
            complaintsCount = feedback.count { it.entryType == "COMPLAINT" },
            feedbackCount = feedback.count { it.entryType == "FEEDBACK" },
            orders = orders,
            invoices = invoices,
            payments = payments,
            feedbackList = feedback,
            loyaltyLedger = loyalty
        )
    }

    /**
     * Creates a multi-product customer order with UAE VAT 5% calculation and oversell guard.
     * CRITICAL: Creating an order NEVER deducts physical stock balances.
     */
    suspend fun createOrder(
        session: AuthSession,
        customerId: Long,
        items: List<OrderItemDraft>,
        discountAed: Double = 0.0,
        deliveryChargeAed: Double = 0.0,
        isUrgent: Boolean = false,
        scheduledDeliveryDate: String = todayIsoDate(),
        deliveryInstructions: String = "",
        notes: String = "",
        taxMode: UaeVatMode = UaeVatMode.EXCLUSIVE
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session,
            com.example.data.model.SupervisorPermission.MANAGE_ORDERS_AND_DISPATCH,
            "create customer orders"
        )?.let { return it }
        if (items.isEmpty() || items.any { it.quantity <= 0 || it.unitPriceAed < 0.0 }) {
            return OperationResult.ValidationError("Add at least one valid product with quantity > 0.")
        }
        if (discountAed > 0.0 && session.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin is authorized to apply order discounts.")
        }

        return db.withTransaction {
            ensureDefaultsSeeded()
            val customer = dao.getCustomerById(customerId)
                ?: return@withTransaction OperationResult.ValidationError("Customer not found.")
            if (customer.status != "ACTIVE") {
                return@withTransaction OperationResult.ValidationError("Customer ${customer.name} is ${customer.status} and cannot place new orders.")
            }

            // Prevent overselling by checking total available Full stock across Store + Vehicles
            // (ONLY validates availability — NEVER modifies stock tables!)
            val allVehicles = db.vehicleDao().getAllVehiclesOnce().filter { it.isActive }
            val openings = db.openingStockDao().getAllOpeningsOnce()
            val txs = db.transactionDao().getAllTransactionsOnce()

            for (item in items) {
                if (item.productId > 0L) {
                    val storeFull = StockCalculator.currentStoreBalance(item.productId, openings, txs).first
                    val vehicleFull = allVehicles.sumOf { v ->
                        StockCalculator.currentVehicleBalance(v.id, item.productId, openings, txs).first
                    }
                    val available = storeFull + vehicleFull
                    // Only enforce hard oversell cap if product has tracked stock > 0 or opening stock exists
                    if (openings.isNotEmpty() && available > 0 && item.quantity > available) {
                        return@withTransaction OperationResult.ValidationError(
                            "Insufficient available stock for ${item.productName}: requested ${item.quantity}, available $available."
                        )
                    }
                }
            }

            val vatConfig = dao.getVatConfigOnce() ?: VatConfigEntity()
            val breakdown = UaeVatCalculator.calculateFromLines(
                lines = items.map { UaeVatLineInput(it.productName, it.quantity, it.unitPriceAed) },
                discountAed = discountAed,
                deliveryChargeAed = deliveryChargeAed,
                vatRatePercent = vatConfig.defaultVatRatePercent,
                mode = taxMode,
                deliveryChargeTaxable = vatConfig.deliveryChargeTaxable
            )

            val now = System.currentTimeMillis()
            val seq = dao.getAllOrdersOnce().size + 1
            val orderNumber = String.format(Locale.US, "ORD-%05d", seq)
            val summary = items.joinToString(", ") { "${it.productName} x${it.quantity}" }

            val orderId = dao.insertOrder(
                CustomerOrderEntity(
                    orderNumber = orderNumber,
                    businessDate = todayIsoDate(now),
                    customerId = customer.id,
                    customerName = customer.name,
                    customerMobile = customer.mobileNumber,
                    customerAddress = customer.address,
                    customerLat = customer.latitude,
                    customerLng = customer.longitude,
                    status = "NEW_ORDER",
                    isUrgent = isUrgent,
                    scheduledDeliveryDate = scheduledDeliveryDate.ifBlank { todayIsoDate(now) },
                    deliveryInstructions = deliveryInstructions.ifBlank { customer.deliveryInstructions },
                    notes = notes.trim(),
                    itemsSummary = summary,
                    totalCylinders = items.sumOf { it.quantity },
                    taxMode = taxMode.name,
                    vatRatePercent = breakdown.vatRatePercent.toDouble(),
                    subtotalAed = breakdown.subtotalDouble,
                    discountAed = breakdown.discountDouble,
                    deliveryChargeAed = breakdown.deliveryChargeDouble,
                    deliveryChargeTaxable = breakdown.deliveryChargeTaxable,
                    vatAmountAed = breakdown.vatAmountDouble,
                    grandTotalAed = breakdown.grandTotalDouble,
                    createdBy = session.name,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )

            dao.insertOrderItems(
                items.map {
                    val lineTotal = UaeVatCalculator.round2(
                        BigDecimal.valueOf(it.quantity.toLong()).multiply(UaeVatCalculator.bd(it.unitPriceAed))
                    ).toDouble()
                    CustomerOrderItemEntity(
                        orderId = orderId,
                        productId = it.productId,
                        productName = it.productName,
                        categoryName = it.categoryName,
                        quantity = it.quantity,
                        unitPriceAed = UaeVatCalculator.bd(it.unitPriceAed).toDouble(),
                        lineTotalAed = lineTotal
                    )
                }
            )

            appendAuditLog(
                session = session,
                actionType = "ORDER_CREATED",
                recordType = "ORDER",
                recordId = orderNumber,
                newValue = "${customer.name} | $summary | Grand Total AED ${breakdown.grandTotalAed}"
            )
            OperationResult.Success("Order $orderNumber created (AED ${breakdown.grandTotalAed}). Stock untouched until actual delivery.", createdId = orderId)
        }
    }

    suspend fun repeatOrder(session: AuthSession, previousOrderId: Long): OperationResult {
        requireWritable(session)?.let { return it }
        val prev = dao.getOrderById(previousOrderId)
            ?: return OperationResult.ValidationError("Original order not found.")
        val prevItems = dao.getOrderItemsOnce(previousOrderId)
        if (prevItems.isEmpty()) return OperationResult.ValidationError("Original order has no line items.")
        val mode = runCatching { UaeVatMode.valueOf(prev.taxMode) }.getOrDefault(UaeVatMode.EXCLUSIVE)
        return createOrder(
            session = session,
            customerId = prev.customerId,
            items = prevItems.map {
                OrderItemDraft(
                    productId = it.productId,
                    productName = it.productName,
                    categoryName = it.categoryName,
                    quantity = it.quantity,
                    unitPriceAed = it.unitPriceAed
                )
            },
            discountAed = if (session.role == UserRole.ADMIN) prev.discountAed else 0.0,
            deliveryChargeAed = prev.deliveryChargeAed,
            isUrgent = false,
            scheduledDeliveryDate = todayIsoDate(),
            deliveryInstructions = prev.deliveryInstructions,
            notes = "Repeat of ${prev.orderNumber}",
            taxMode = mode
        )
    }

    suspend fun updateOrderStatusAndDispatch(
        session: AuthSession,
        orderId: Long,
        newStatus: String,
        assignedStaffId: Long = 0L,
        assignedStaffName: String = "",
        vehicleId: Long = 0L,
        vehicleName: String = "",
        reason: String = "",
        notifyLanguageCode: String = "en"
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session,
            com.example.data.model.SupervisorPermission.MANAGE_ORDERS_AND_DISPATCH,
            "update order status or dispatch"
        )?.let { return it }
        if (newStatus !in ORDER_STATUSES) return OperationResult.ValidationError("Invalid order status: $newStatus.")
        if (newStatus == "CANCELLED" && reason.trim().length < 3) {
            return OperationResult.ValidationError("Cancellation reason is mandatory.")
        }

        return db.withTransaction {
            val order = dao.getOrderById(orderId)
                ?: return@withTransaction OperationResult.ValidationError("Order not found.")
            if (session.role == UserRole.STAFF && order.assignedStaffId != 0L && order.assignedStaffId != session.userId) {
                return@withTransaction OperationResult.ValidationError("Staff can only update orders assigned to them.")
            }
            if (order.status == "CANCELLED") {
                return@withTransaction OperationResult.ValidationError("Cancelled orders cannot be reopened.")
            }
            if (order.status == "CONFIRMED" && newStatus == "CONFIRMED") {
                return@withTransaction OperationResult.ValidationError("Order ${order.orderNumber} is already confirmed (duplicate confirmation blocked).")
            }

            val now = System.currentTimeMillis()
            val effStaffId = if (assignedStaffId > 0L) assignedStaffId else order.assignedStaffId
            val effStaffName = assignedStaffName.ifBlank { order.assignedStaffName }
            val effVehId = if (vehicleId > 0L) vehicleId else order.vehicleId
            val effVehName = vehicleName.ifBlank { order.vehicleName }

            var dispatchKey = order.linkedDispatchKey
            // Seamless integration with Smart Fleet 3.0 Dispatch when order is assigned/dispatched
            if ((newStatus == "ASSIGNED" || newStatus == "OUT_FOR_DELIVERY") && effStaffId > 0L && dispatchKey.isBlank()) {
                dispatchKey = "DISP_ORD_${order.orderNumber}_${now}"
                db.smartFleetDao().upsertDispatch(
                    FleetDispatchAssignmentEntity(
                        assignmentKey = dispatchKey,
                        businessDate = order.businessDate,
                        customerName = order.customerName,
                        customerPhone = order.customerMobile,
                        customerAddress = order.customerAddress,
                        customerLat = order.customerLat,
                        customerLng = order.customerLng,
                        productSummary = "${order.orderNumber}: ${order.itemsSummary}",
                        priority = if (order.isUrgent) "URGENT" else "NORMAL",
                        sequenceOrder = 1,
                        assignedStaffId = effStaffId,
                        assignedStaffName = effStaffName,
                        vehicleId = effVehId,
                        vehicleName = effVehName,
                        status = if (newStatus == "OUT_FOR_DELIVERY") "IN_TRANSIT" else "PENDING",
                        notes = order.deliveryInstructions,
                        createdBy = session.name,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
            }

            dao.updateOrder(
                order.copy(
                    status = newStatus,
                    assignedStaffId = effStaffId,
                    assignedStaffName = effStaffName,
                    vehicleId = effVehId,
                    vehicleName = effVehName,
                    linkedDispatchKey = dispatchKey,
                    cancelReason = if (newStatus == "CANCELLED") reason.trim() else order.cancelReason,
                    updatedAtMs = now
                )
            )

            // Queue localized customer notification log for key milestones
            val eventCode = when (newStatus) {
                "CONFIRMED" -> "ORDER_CONFIRMED"
                "OUT_FOR_DELIVERY" -> "OUT_FOR_DELIVERY"
                "DELIVERED" -> "DELIVERY_COMPLETED"
                else -> null
            }
            if (eventCode != null) {
                logRenderedNotificationLocked(
                    customerId = order.customerId,
                    customerName = order.customerName,
                    eventCode = eventCode,
                    languageCode = notifyLanguageCode,
                    orderRef = order.orderNumber,
                    amountAed = order.grandTotalAed,
                    staffName = effStaffName.ifBlank { session.name },
                    sentBy = session.name
                )
            }

            // Trigger Loyalty & Referral rewards once order is DELIVERED (with anti-abuse dedupe)
            if (newStatus == "DELIVERED") {
                awardLoyaltyAndReferralLocked(order, session.name)
            }

            appendAuditLog(
                session = session,
                actionType = "ORDER_STATUS_$newStatus",
                recordType = "ORDER",
                recordId = order.orderNumber,
                previousValue = order.status,
                newValue = "$newStatus (Staff: ${effStaffName.ifBlank { "Unassigned" }})",
                reason = reason
            )

            OperationResult.Success("Order ${order.orderNumber} updated to $newStatus.")
        }
    }

    private suspend fun logRenderedNotificationLocked(
        customerId: Long,
        customerName: String,
        eventCode: String,
        languageCode: String,
        orderRef: String,
        amountAed: Double,
        staffName: String,
        sentBy: String
    ) {
        val template = dao.getNotificationTemplate(eventCode) ?: return
        val raw = when (languageCode.lowercase(Locale.US)) {
            "ar" -> template.templateAr
            "ml" -> template.templateMl
            "ta" -> template.templateTa
            "hi" -> template.templateHi
            "ps" -> template.templatePs
            else -> template.templateEn
        }
        val rendered = raw
            .replace("{customer}", customerName)
            .replace("{order}", orderRef)
            .replace("{amount}", UaeVatCalculator.bd(amountAed).toPlainString())
            .replace("{staff}", staffName.ifBlank { "C&A GAS Team" })
        val now = System.currentTimeMillis()
        dao.insertNotificationLog(
            CustomerNotificationLogEntity(
                logKey = "NTF_${eventCode}_${customerId}_${now}_${UUID.randomUUID().toString().take(6)}",
                customerId = customerId,
                customerName = customerName,
                eventCode = eventCode,
                languageCode = languageCode.lowercase(Locale.US),
                channel = "WHATSAPP_TEMPLATE",
                renderedMessage = rendered,
                status = "READY",
                sentBy = sentBy,
                createdAtMs = now
            )
        )
    }

    suspend fun queueCustomerNotification(
        session: AuthSession,
        customerId: Long,
        eventCode: String,
        languageCode: String,
        orderRef: String = "",
        amountAed: Double = 0.0
    ): OperationResult {
        requireWritable(session)?.let { return it }
        return db.withTransaction {
            ensureDefaultsSeeded()
            val customer = dao.getCustomerById(customerId)
                ?: return@withTransaction OperationResult.ValidationError("Customer not found.")
            logRenderedNotificationLocked(
                customerId = customer.id,
                customerName = customer.name,
                eventCode = eventCode,
                languageCode = languageCode,
                orderRef = orderRef.ifBlank { customer.customerCode },
                amountAed = if (amountAed > 0.0) amountAed else customer.outstandingBalanceAed,
                staffName = session.name,
                sentBy = session.name
            )
            OperationResult.Success("Localized $eventCode notification prepared for ${customer.name} ($languageCode).")
        }
    }

    private suspend fun awardLoyaltyAndReferralLocked(order: CustomerOrderEntity, actorName: String) {
        val config = dao.getLoyaltyConfigOnce() ?: return
        if (!config.programEnabled) return
        if (order.grandTotalAed < config.minimumOrderAmountAed) return

        val customer = dao.getCustomerById(order.customerId) ?: return
        val now = System.currentTimeMillis()

        // 1. Order Loyalty Points (idempotent per order)
        val ptsKey = "PTS_ORD_${order.orderNumber}"
        if (dao.countLoyaltyByDedupeKey(ptsKey) == 0 && config.pointsPer10Aed > 0) {
            val earnedPts = ((order.grandTotalAed / 10.0).toInt() * config.pointsPer10Aed).coerceAtLeast(1)
            dao.insertLoyaltyLedger(
                LoyaltyRewardLedgerEntity(
                    dedupeKey = ptsKey,
                    customerId = customer.id,
                    customerName = customer.name,
                    rewardType = "ORDER_POINTS",
                    cashbackDeltaAed = 0.0,
                    pointsDelta = earnedPts,
                    referenceId = order.orderNumber,
                    notes = "Order delivered reward points",
                    recordedBy = actorName,
                    createdAtMs = now
                )
            )
            dao.updateCustomer(
                customer.copy(
                    loyaltyPoints = customer.loyaltyPoints + earnedPts,
                    updatedAtMs = now
                )
            )
        }

        // 2. Referral Rewards (first delivered qualifying order only — prevents duplicate referral abuse!)
        val referrerId = customer.referredByCustomerId
        if (referrerId != null && referrerId != customer.id) {
            val refDedupeKey = "REF_FIRST_ORDER_${customer.id}"
            if (dao.countLoyaltyByDedupeKey(refDedupeKey) == 0) {
                val referrer = dao.getCustomerById(referrerId)
                if (referrer != null) {
                    val freshCustomer = dao.getCustomerById(customer.id) ?: customer
                    val newCustReward = config.newCustomerRewardAed
                        .coerceAtMost((config.maxRewardPerCustomerAed - freshCustomer.cashbackBalanceAed).coerceAtLeast(0.0))
                    val referrerReward = config.referrerRewardAed
                        .coerceAtMost((config.maxRewardPerCustomerAed - referrer.cashbackBalanceAed).coerceAtLeast(0.0))

                    if (newCustReward > 0.0) {
                        dao.insertLoyaltyLedger(
                            LoyaltyRewardLedgerEntity(
                                dedupeKey = refDedupeKey,
                                customerId = freshCustomer.id,
                                customerName = freshCustomer.name,
                                rewardType = "WELCOME_BONUS",
                                cashbackDeltaAed = newCustReward,
                                referenceId = order.orderNumber,
                                notes = "New customer referral welcome cashback",
                                recordedBy = actorName,
                                createdAtMs = now
                            )
                        )
                        dao.updateCustomer(
                            freshCustomer.copy(
                                cashbackBalanceAed = UaeVatCalculator.bd(freshCustomer.cashbackBalanceAed + newCustReward).toDouble(),
                                updatedAtMs = now
                            )
                        )
                    }
                    if (referrerReward > 0.0) {
                        dao.insertLoyaltyLedger(
                            LoyaltyRewardLedgerEntity(
                                dedupeKey = "REF_BONUS_${referrer.id}_FOR_${customer.id}",
                                customerId = referrer.id,
                                customerName = referrer.name,
                                rewardType = "REFERRAL_BONUS",
                                cashbackDeltaAed = referrerReward,
                                referenceId = order.orderNumber,
                                notes = "Referral reward for referring ${customer.name}",
                                recordedBy = actorName,
                                createdAtMs = now
                            )
                        )
                        dao.updateCustomer(
                            referrer.copy(
                                cashbackBalanceAed = UaeVatCalculator.bd(referrer.cashbackBalanceAed + referrerReward).toDouble(),
                                updatedAtMs = now
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun updateLoyaltyConfig(session: AuthSession, config: LoyaltyReferralConfigEntity): OperationResult {
        requireAdmin(session, "configure loyalty and referral rewards")?.let { return it }
        return db.withTransaction {
            val saved = config.copy(id = 1, updatedBy = session.name, updatedAtMs = System.currentTimeMillis())
            dao.upsertLoyaltyConfig(saved)
            appendAuditLog(
                session = session,
                actionType = "LOYALTY_CONFIG_UPDATED",
                recordType = "LOYALTY_CONFIG",
                recordId = "1",
                newValue = "Enabled=${saved.programEnabled}, Referrer=AED ${saved.referrerRewardAed}, NewCust=AED ${saved.newCustomerRewardAed}"
            )
            OperationResult.Success("Loyalty & referral configuration saved.")
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // MODULE 2: SMART BILLING, UAE VAT 5%, PAYMENTS, CREDIT NOTES & REFUNDS
    // ═════════════════════════════════════════════════════════════════════════

    suspend fun updateVatConfig(session: AuthSession, config: VatConfigEntity): OperationResult {
        requireAdmin(session, "modify UAE VAT and invoice settings")?.let { return it }
        if (config.defaultVatRatePercent < 0.0 || config.defaultVatRatePercent > 100.0) {
            return OperationResult.ValidationError("VAT rate must be between 0% and 100%.")
        }
        return db.withTransaction {
            val existing = dao.getVatConfigOnce() ?: VatConfigEntity()
            val updated = config.copy(
                id = 1,
                nextInvoiceSequence = maxOf(existing.nextInvoiceSequence, config.nextInvoiceSequence),
                nextCreditNoteSequence = maxOf(existing.nextCreditNoteSequence, config.nextCreditNoteSequence),
                updatedBy = session.name,
                updatedAtMs = System.currentTimeMillis()
            )
            dao.upsertVatConfig(updated)
            appendAuditLog(
                session = session,
                actionType = "VAT_CONFIG_UPDATED",
                recordType = "VAT_CONFIG",
                recordId = "1",
                previousValue = "VAT ${existing.defaultVatRatePercent}%, TRN ${existing.companyTrn}",
                newValue = "VAT ${updated.defaultVatRatePercent}%, TRN ${updated.companyTrn}"
            )
            OperationResult.Success("UAE VAT & billing settings updated.")
        }
    }

    suspend fun createInvoice(
        session: AuthSession,
        customerId: Long,
        items: List<OrderItemDraft>,
        invoiceType: String = "CASH",
        discountAed: Double = 0.0,
        deliveryChargeAed: Double = 0.0,
        taxMode: UaeVatMode = UaeVatMode.EXCLUSIVE,
        orderId: Long? = null,
        dueDate: String = todayIsoDate(),
        notes: String = "",
        dedupeKeyOverride: String? = null
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session,
            com.example.data.model.SupervisorPermission.RECORD_BILLING_PAYMENTS,
            "create tax invoices"
        )?.let { return it }
        if (items.isEmpty() || items.any { it.quantity <= 0 || it.unitPriceAed < 0.0 }) {
            return OperationResult.ValidationError("Invoice requires at least one valid line item.")
        }
        if (discountAed > 0.0 && session.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin is authorized to apply invoice discounts.")
        }

        return db.withTransaction {
            ensureDefaultsSeeded()
            val customer = dao.getCustomerById(customerId)
                ?: return@withTransaction OperationResult.ValidationError("Customer not found.")
            val dedupeKey = dedupeKeyOverride?.takeIf { it.isNotBlank() }
                ?: if (orderId != null) "INV_ORDER_$orderId" else "INV_MANUAL_${customerId}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"

            dao.getInvoiceByDedupeKey(dedupeKey)?.let { existing ->
                return@withTransaction OperationResult.ValidationError(
                    "Duplicate invoice prevented: Invoice ${existing.invoiceNumber} already exists for this reference."
                )
            }

            val vatConfig = dao.getVatConfigOnce() ?: VatConfigEntity()
            val breakdown = UaeVatCalculator.calculateFromLines(
                lines = items.map { UaeVatLineInput(it.productName, it.quantity, it.unitPriceAed) },
                discountAed = discountAed,
                deliveryChargeAed = deliveryChargeAed,
                vatRatePercent = vatConfig.defaultVatRatePercent,
                mode = taxMode,
                deliveryChargeTaxable = vatConfig.deliveryChargeTaxable
            )

            // Credit limit enforcement on Credit invoices
            if (invoiceType == "CREDIT" && customer.creditLimitAed > 0.0) {
                val projected = UaeVatCalculator.bd(customer.outstandingBalanceAed).add(breakdown.grandTotalAed)
                if (projected > UaeVatCalculator.bd(customer.creditLimitAed) && session.role != UserRole.ADMIN) {
                    return@withTransaction OperationResult.ValidationError(
                        "Credit limit exceeded for ${customer.name} (Limit: AED ${UaeVatCalculator.bd(customer.creditLimitAed)}, Projected: AED $projected). Admin override required."
                    )
                }
            }

            val now = System.currentTimeMillis()
            val invDate = todayIsoDate(now)
            val seq = vatConfig.nextInvoiceSequence
            val invoiceNumber = "${vatConfig.invoicePrefix}-${seq}"
            dao.upsertVatConfig(vatConfig.copy(nextInvoiceSequence = seq + 1, updatedAtMs = now))

            val linkedOrder = orderId?.let { dao.getOrderById(it) }
            val invId = dao.insertInvoice(
                EnterpriseInvoiceEntity(
                    invoiceNumber = invoiceNumber,
                    dedupeKey = dedupeKey,
                    orderId = orderId,
                    orderNumber = linkedOrder?.orderNumber.orEmpty(),
                    customerId = customer.id,
                    customerName = customer.name,
                    customerMobile = customer.mobileNumber,
                    customerAddress = customer.address,
                    customerTrn = customer.customerTrn,
                    invoiceType = if (invoiceType == "CREDIT") "CREDIT" else "CASH",
                    taxMode = taxMode.name,
                    invoiceDate = invDate,
                    dueDate = dueDate.ifBlank { invDate },
                    subtotalAed = breakdown.subtotalDouble,
                    discountAed = breakdown.discountDouble,
                    deliveryChargeAed = breakdown.deliveryChargeDouble,
                    deliveryChargeTaxable = breakdown.deliveryChargeTaxable,
                    taxableAmountAed = breakdown.taxableAmountDouble,
                    vatRatePercent = breakdown.vatRatePercent.toDouble(),
                    vatAmountAed = breakdown.vatAmountDouble,
                    grandTotalAed = breakdown.grandTotalDouble,
                    paidAmountAed = 0.0,
                    balanceDueAed = breakdown.grandTotalDouble,
                    paymentStatus = "UNPAID",
                    staffId = session.userId,
                    staffName = session.name,
                    vehicleId = session.assignedVehicleId ?: 0L,
                    vehicleName = session.assignedVehicleName.orEmpty(),
                    notes = notes.trim(),
                    createdBy = session.name,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )

            dao.insertInvoiceItems(
                items.map {
                    val lineTotal = UaeVatCalculator.round2(
                        BigDecimal.valueOf(it.quantity.toLong()).multiply(UaeVatCalculator.bd(it.unitPriceAed))
                    ).toDouble()
                    EnterpriseInvoiceItemEntity(
                        invoiceId = invId,
                        productId = it.productId,
                        productName = it.productName,
                        quantity = it.quantity,
                        unitPriceAed = UaeVatCalculator.bd(it.unitPriceAed).toDouble(),
                        lineTotalAed = lineTotal
                    )
                }
            )

            if (linkedOrder != null) {
                dao.updateOrder(linkedOrder.copy(linkedInvoiceNumber = invoiceNumber, updatedAtMs = now))
            }

            // Update customer Accounts Receivable balance
            val newOutstanding = UaeVatCalculator.bd(customer.outstandingBalanceAed)
                .add(breakdown.grandTotalAed).toDouble()
            dao.updateCustomer(customer.copy(outstandingBalanceAed = newOutstanding, updatedAtMs = now))

            // Post balanced Double-Entry Journal:
            // DR Accounts Receivable (grandTotal)
            //   CR Sales Revenue (grandTotal - vatAmount)
            //   CR VAT Output (vatAmount, if > 0)
            val netRevenue = UaeVatCalculator.round2(breakdown.grandTotalAed.subtract(breakdown.vatAmountAed))
            val journalLines = mutableListOf(
                JournalLineDraft(ACC_AR, "Accounts Receivable", debit = breakdown.grandTotalAed, credit = BigDecimal.ZERO, memo = "Invoice $invoiceNumber — ${customer.name}"),
                JournalLineDraft(ACC_SALES_REVENUE, "Sales Revenue", debit = BigDecimal.ZERO, credit = netRevenue, memo = "Sales revenue $invoiceNumber")
            )
            if (breakdown.vatAmountAed > BigDecimal.ZERO) {
                journalLines.add(
                    JournalLineDraft(ACC_VAT_OUTPUT, "VAT Output (UAE 5%)", debit = BigDecimal.ZERO, credit = breakdown.vatAmountAed, memo = "UAE VAT ${breakdown.vatRatePercent}% on $invoiceNumber")
                )
            }
            postBalancedJournalLocked(
                dedupeKey = "JRN_INV_$invoiceNumber",
                businessDate = invDate,
                description = "Sales Invoice $invoiceNumber — ${customer.name}",
                sourceType = "INVOICE",
                sourceRef = invoiceNumber,
                lines = journalLines,
                createdBy = session.name
            )

            appendAuditLog(
                session = session,
                actionType = "INVOICE_CREATED",
                recordType = "INVOICE",
                recordId = invoiceNumber,
                newValue = "${customer.name} | Total AED ${breakdown.grandTotalAed} | VAT AED ${breakdown.vatAmountAed}"
            )

            OperationResult.Success("Tax Invoice $invoiceNumber issued (AED ${breakdown.grandTotalAed}).", createdId = invId)
        }
    }

    suspend fun recordPayment(
        session: AuthSession,
        invoiceId: Long,
        amountAed: Double,
        method: String,
        notes: String = "",
        paymentRefOverride: String? = null
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session,
            com.example.data.model.SupervisorPermission.RECORD_BILLING_PAYMENTS,
            "record customer payments"
        )?.let { return it }
        if (method.equals("CARD", ignoreCase = true) || method.equals("CREDIT_CARD", ignoreCase = true)) {
            return OperationResult.ValidationError("Card payment is Coming Soon — please record Cash, Bank Transfer, or Credit.")
        }
        val cleanMethod = when (method.uppercase(Locale.US)) {
            "CASH", "BANK_TRANSFER", "CREDIT_ADJUSTMENT" -> method.uppercase(Locale.US)
            else -> return OperationResult.ValidationError("Unsupported payment method: $method.")
        }
        val payAmt = UaeVatCalculator.bd(amountAed)
        if (payAmt <= BigDecimal.ZERO) return OperationResult.ValidationError("Payment amount must be greater than AED 0.00.")

        return db.withTransaction {
            ensureDefaultsSeeded()
            val invoice = dao.getInvoiceById(invoiceId)
                ?: return@withTransaction OperationResult.ValidationError("Invoice not found.")
            if (invoice.paymentStatus == "CANCELLED" || invoice.invoiceType == "CREDIT_NOTE") {
                return@withTransaction OperationResult.ValidationError("Cannot record payment against ${invoice.paymentStatus} document ${invoice.invoiceNumber}.")
            }
            val dueBd = UaeVatCalculator.bd(invoice.balanceDueAed)
            if (payAmt > dueBd) {
                return@withTransaction OperationResult.ValidationError(
                    "Payment AED $payAmt exceeds balance due AED $dueBd on ${invoice.invoiceNumber}."
                )
            }

            val ref = paymentRefOverride?.takeIf { it.isNotBlank() }
                ?: "PAY_${invoice.invoiceNumber}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            dao.getPaymentByRef(ref)?.let {
                return@withTransaction OperationResult.ValidationError("Duplicate payment blocked (Ref: $ref).")
            }

            val now = System.currentTimeMillis()
            val today = todayIsoDate(now)
            val payId = dao.insertPayment(
                EnterprisePaymentEntity(
                    paymentRef = ref,
                    businessDate = today,
                    invoiceId = invoice.id,
                    invoiceNumber = invoice.invoiceNumber,
                    customerId = invoice.customerId,
                    customerName = invoice.customerName,
                    amountAed = payAmt.toDouble(),
                    method = cleanMethod,
                    isRefund = false,
                    notes = notes.trim(),
                    recordedBy = session.name,
                    recordedByRole = session.role.name,
                    recordedAtMs = now
                )
            )

            val newPaid = UaeVatCalculator.bd(invoice.paidAmountAed).add(payAmt)
            val newDue = UaeVatCalculator.round2(UaeVatCalculator.bd(invoice.grandTotalAed).subtract(newPaid).coerceAtLeast(BigDecimal.ZERO))
            val newStatus = if (newDue.compareTo(BigDecimal.ZERO) == 0) "PAID" else "PARTIAL"
            dao.updateInvoice(
                invoice.copy(
                    paidAmountAed = newPaid.toDouble(),
                    balanceDueAed = newDue.toDouble(),
                    paymentStatus = newStatus,
                    updatedAtMs = now
                )
            )

            dao.getCustomerById(invoice.customerId)?.let { cust ->
                val updatedBal = UaeVatCalculator.bd(cust.outstandingBalanceAed).subtract(payAmt).coerceAtLeast(BigDecimal.ZERO)
                dao.updateCustomer(cust.copy(outstandingBalanceAed = updatedBal.toDouble(), updatedAtMs = now))
            }

            // Balanced Double-Entry Journal: DR Cash/Bank / CR Accounts Receivable
            val debitAcc = if (cleanMethod == "BANK_TRANSFER") ACC_BANK to "Bank Account (UAE)" else ACC_CASH to "Cash on Hand"
            postBalancedJournalLocked(
                dedupeKey = "JRN_PAY_$ref",
                businessDate = today,
                description = "Payment $ref for ${invoice.invoiceNumber} ($cleanMethod)",
                sourceType = "PAYMENT",
                sourceRef = ref,
                lines = listOf(
                    JournalLineDraft(debitAcc.first, debitAcc.second, debit = payAmt, credit = BigDecimal.ZERO, memo = "Receipt $ref"),
                    JournalLineDraft(ACC_AR, "Accounts Receivable", debit = BigDecimal.ZERO, credit = payAmt, memo = "Settle ${invoice.invoiceNumber}")
                ),
                createdBy = session.name
            )

            appendAuditLog(
                session = session,
                actionType = "PAYMENT_RECORDED",
                recordType = "PAYMENT",
                recordId = ref,
                newValue = "AED $payAmt ($cleanMethod) on ${invoice.invoiceNumber} -> $newStatus"
            )
            OperationResult.Success("Payment AED $payAmt recorded ($newStatus).", createdId = payId)
        }
    }

    suspend fun issueCreditNoteAndRefund(
        session: AuthSession,
        invoiceId: Long,
        reason: String
    ): OperationResult {
        requireAdmin(session, "issue refunds or credit notes")?.let { return it }
        if (reason.trim().length < 3) return OperationResult.ValidationError("Reason is required for a credit note / refund.")

        return db.withTransaction {
            ensureDefaultsSeeded()
            val invoice = dao.getInvoiceById(invoiceId)
                ?: return@withTransaction OperationResult.ValidationError("Invoice not found.")
            if (invoice.paymentStatus == "REFUNDED" || invoice.paymentStatus == "CANCELLED") {
                return@withTransaction OperationResult.ValidationError("Invoice ${invoice.invoiceNumber} is already ${invoice.paymentStatus}.")
            }

            val vatConfig = dao.getVatConfigOnce() ?: VatConfigEntity()
            val now = System.currentTimeMillis()
            val today = todayIsoDate(now)
            val cnSeq = vatConfig.nextCreditNoteSequence
            val cnNumber = "${vatConfig.creditNotePrefix}-$cnSeq"
            dao.upsertVatConfig(vatConfig.copy(nextCreditNoteSequence = cnSeq + 1, updatedAtMs = now))

            val grandTotal = UaeVatCalculator.bd(invoice.grandTotalAed)
            val vatAmt = UaeVatCalculator.bd(invoice.vatAmountAed)
            val netRev = UaeVatCalculator.round2(grandTotal.subtract(vatAmt))
            val paidAmt = UaeVatCalculator.bd(invoice.paidAmountAed)
            val unpaidPortion = UaeVatCalculator.round2(grandTotal.subtract(paidAmt).coerceAtLeast(BigDecimal.ZERO))

            val cnId = dao.insertInvoice(
                invoice.copy(
                    id = 0L,
                    invoiceNumber = cnNumber,
                    dedupeKey = "CN_FOR_${invoice.invoiceNumber}",
                    invoiceType = "CREDIT_NOTE",
                    invoiceDate = today,
                    dueDate = today,
                    paidAmountAed = 0.0,
                    balanceDueAed = 0.0,
                    paymentStatus = "REFUNDED",
                    referenceInvoiceNumber = invoice.invoiceNumber,
                    cancelReason = reason.trim(),
                    createdBy = session.name,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )

            dao.updateInvoice(
                invoice.copy(
                    paymentStatus = "REFUNDED",
                    balanceDueAed = 0.0,
                    cancelReason = reason.trim(),
                    updatedAtMs = now
                )
            )

            if (paidAmt > BigDecimal.ZERO) {
                dao.insertPayment(
                    EnterprisePaymentEntity(
                        paymentRef = "REFUND_$cnNumber",
                        businessDate = today,
                        invoiceId = invoice.id,
                        invoiceNumber = invoice.invoiceNumber,
                        customerId = invoice.customerId,
                        customerName = invoice.customerName,
                        amountAed = paidAmt.toDouble(),
                        method = "REFUND",
                        isRefund = true,
                        notes = "Credit Note $cnNumber: ${reason.trim()}",
                        recordedBy = session.name,
                        recordedByRole = session.role.name,
                        recordedAtMs = now
                    )
                )
            }

            if (unpaidPortion > BigDecimal.ZERO) {
                dao.getCustomerById(invoice.customerId)?.let { cust ->
                    val newBal = UaeVatCalculator.bd(cust.outstandingBalanceAed).subtract(unpaidPortion).coerceAtLeast(BigDecimal.ZERO)
                    dao.updateCustomer(cust.copy(outstandingBalanceAed = newBal.toDouble(), updatedAtMs = now))
                }
            }

            // Balanced Double-Entry Reversal for Credit Note:
            // DR Sales Revenue (netRev) + DR VAT Output (vatAmt)
            //   CR Cash (paidAmt, if refunded cash) + CR Accounts Receivable (unpaidPortion, if unpaid)
            val lines = mutableListOf<JournalLineDraft>()
            lines.add(JournalLineDraft(ACC_SALES_REVENUE, "Sales Revenue", debit = netRev, credit = BigDecimal.ZERO, memo = "Credit Note $cnNumber"))
            if (vatAmt > BigDecimal.ZERO) {
                lines.add(JournalLineDraft(ACC_VAT_OUTPUT, "VAT Output (UAE 5%)", debit = vatAmt, credit = BigDecimal.ZERO, memo = "VAT reversal $cnNumber"))
            }
            if (paidAmt > BigDecimal.ZERO) {
                lines.add(JournalLineDraft(ACC_CASH, "Cash on Hand", debit = BigDecimal.ZERO, credit = paidAmt, memo = "Refund paid $cnNumber"))
            }
            if (unpaidPortion > BigDecimal.ZERO) {
                lines.add(JournalLineDraft(ACC_AR, "Accounts Receivable", debit = BigDecimal.ZERO, credit = unpaidPortion, memo = "AR cleared $cnNumber"))
            }
            postBalancedJournalLocked(
                dedupeKey = "JRN_CN_$cnNumber",
                businessDate = today,
                description = "Credit Note $cnNumber reversing ${invoice.invoiceNumber}",
                sourceType = "REFUND",
                sourceRef = cnNumber,
                lines = lines,
                createdBy = session.name
            )

            appendAuditLog(
                session = session,
                actionType = "CREDIT_NOTE_ISSUED",
                recordType = "INVOICE",
                recordId = cnNumber,
                previousValue = "${invoice.invoiceNumber} (${invoice.paymentStatus})",
                newValue = "REFUNDED AED $grandTotal",
                reason = reason.trim()
            )
            OperationResult.Success("Credit Note $cnNumber issued for ${invoice.invoiceNumber}.", createdId = cnId)
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // MODULE 3: DOUBLE-ENTRY ACCOUNTING, EXPENSES, SUPPLIER PAYABLES & LEDGERS
    // ═════════════════════════════════════════════════════════════════════════

    private data class JournalLineDraft(
        val accountCode: String,
        val accountName: String,
        val debit: BigDecimal,
        val credit: BigDecimal,
        val memo: String
    )

    private suspend fun postBalancedJournalLocked(
        dedupeKey: String,
        businessDate: String,
        description: String,
        sourceType: String,
        sourceRef: String,
        lines: List<JournalLineDraft>,
        createdBy: String,
        reversalOfJournalId: Long? = null
    ): Long {
        dao.getJournalByDedupeKey(dedupeKey)?.let { return it.id }
        require(lines.size >= 2) { "Double-entry journal must have at least 2 lines." }
        val totalDebit = UaeVatCalculator.round2(lines.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.debit) })
        val totalCredit = UaeVatCalculator.round2(lines.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.credit) })
        require(totalDebit.compareTo(BigDecimal.ZERO) > 0 && totalDebit.compareTo(totalCredit) == 0) {
            "Unbalanced double-entry journal rejected: Debits ($totalDebit) != Credits ($totalCredit)."
        }

        val now = System.currentTimeMillis()
        val seq = dao.getAccountingJournalsOnce().size + 1
        val journalNumber = String.format(Locale.US, "JRN-%05d", seq)
        val journalId = dao.insertJournal(
            AccountingJournalEntity(
                journalNumber = journalNumber,
                dedupeKey = dedupeKey,
                businessDate = businessDate,
                description = description,
                sourceType = sourceType,
                sourceRef = sourceRef,
                totalDebitAed = totalDebit.toDouble(),
                totalCreditAed = totalCredit.toDouble(),
                reversalOfJournalId = reversalOfJournalId,
                createdBy = createdBy,
                createdAtMs = now
            )
        )
        dao.insertAccountingEntries(
            lines.map { line ->
                AccountingEntryEntity(
                    journalId = journalId,
                    businessDate = businessDate,
                    accountCode = line.accountCode,
                    accountName = line.accountName,
                    debitAed = UaeVatCalculator.round2(line.debit).toDouble(),
                    creditAed = UaeVatCalculator.round2(line.credit).toDouble(),
                    lineMemo = line.memo
                )
            }
        )
        return journalId
    }

    /**
     * Posts a balanced reversal journal for a previously posted journal.
     * NEVER deletes or mutates posted historical accounting records.
     */
    suspend fun reverseJournalEntry(
        session: AuthSession,
        journalId: Long,
        reason: String
    ): OperationResult {
        requireAdmin(session, "post accounting reversal entries")?.let { return it }
        if (reason.trim().length < 3) return OperationResult.ValidationError("Reversal reason is mandatory.")
        return db.withTransaction {
            val original = dao.getJournalById(journalId)
                ?: return@withTransaction OperationResult.ValidationError("Journal entry not found.")
            if (dao.countReversalsForJournal(journalId) > 0) {
                return@withTransaction OperationResult.ValidationError("Journal ${original.journalNumber} has already been reversed.")
            }
            val origEntries = dao.getEntriesForJournalOnce(journalId)
            if (origEntries.isEmpty()) return@withTransaction OperationResult.ValidationError("Journal has no lines to reverse.")

            val today = todayIsoDate()
            val reversalId = postBalancedJournalLocked(
                dedupeKey = "REV_OF_${original.id}",
                businessDate = today,
                description = "Reversal of ${original.journalNumber}: ${reason.trim()}",
                sourceType = "REVERSAL",
                sourceRef = original.journalNumber,
                lines = origEntries.map { entry ->
                    JournalLineDraft(
                        accountCode = entry.accountCode,
                        accountName = entry.accountName,
                        debit = UaeVatCalculator.bd(entry.creditAed),
                        credit = UaeVatCalculator.bd(entry.debitAed),
                        memo = "Reversal: ${entry.lineMemo}"
                    )
                },
                createdBy = session.name,
                reversalOfJournalId = original.id
            )

            appendAuditLog(
                session = session,
                actionType = "JOURNAL_REVERSED",
                recordType = "ACCOUNTING_JOURNAL",
                recordId = original.journalNumber,
                newValue = "Reversal Journal ID #$reversalId",
                reason = reason.trim()
            )
            OperationResult.Success("Posted balanced reversal journal for ${original.journalNumber}.", createdId = reversalId)
        }
    }

    suspend fun recordOperatingExpense(
        session: AuthSession,
        category: String,
        description: String,
        netAmountAed: Double,
        includeVat5Percent: Boolean,
        paymentMethod: String = "CASH",
        receiptUri: String = "",
        businessDate: String = todayIsoDate()
    ): OperationResult {
        requireWritableOrSupervisorPermission(
            session,
            com.example.data.model.SupervisorPermission.RECORD_OPERATING_EXPENSES,
            "record operating expenses"
        )?.let { return it }
        val cleanDesc = description.trim()
        if (cleanDesc.isBlank()) return OperationResult.ValidationError("Expense description is required.")
        if (netAmountAed <= 0.0) return OperationResult.ValidationError("Expense amount must be greater than 0.")
        val safeCat = if (category in EXPENSE_CATEGORIES) category else "OTHER"
        val safeMethod = if (paymentMethod == "BANK_TRANSFER") "BANK_TRANSFER" else "CASH"

        return db.withTransaction {
            ensureDefaultsSeeded()
            val vatConfig = dao.getVatConfigOnce() ?: VatConfigEntity()
            val calc = UaeVatCalculator.calculate(
                subtotalAed = netAmountAed,
                vatRatePercent = if (includeVat5Percent) vatConfig.defaultVatRatePercent else 0.0,
                mode = if (includeVat5Percent) UaeVatMode.EXCLUSIVE else UaeVatMode.ZERO_RATED
            )
            val now = System.currentTimeMillis()
            val key = "EXP_${now}_${UUID.randomUUID().toString().take(6)}"
            val isApproved = session.role == UserRole.ADMIN
            val id = dao.insertExpense(
                EnterpriseExpenseEntity(
                    expenseKey = key,
                    businessDate = businessDate.ifBlank { todayIsoDate(now) },
                    category = safeCat,
                    description = cleanDesc,
                    netAmountAed = calc.subtotalDouble,
                    vatAmountAed = calc.vatAmountDouble,
                    totalAmountAed = calc.grandTotalDouble,
                    paymentMethod = safeMethod,
                    receiptUri = receiptUri,
                    approvalStatus = if (isApproved) "APPROVED" else "PENDING",
                    enteredBy = session.name,
                    approvedBy = if (isApproved) session.name else "",
                    recordedAtMs = now
                )
            )
            if (isApproved) {
                postExpenseJournalLocked(key, businessDate.ifBlank { todayIsoDate(now) }, safeCat, cleanDesc, calc, safeMethod, session.name)
            }
            appendAuditLog(
                session = session,
                actionType = if (isApproved) "EXPENSE_POSTED" else "EXPENSE_SUBMITTED",
                recordType = "EXPENSE",
                recordId = key,
                newValue = "$safeCat | AED ${calc.grandTotalAed} (VAT AED ${calc.vatAmountAed})"
            )
            OperationResult.Success(
                if (isApproved) "Expense AED ${calc.grandTotalAed} posted to ledger." else "Expense submitted for Admin approval.",
                createdId = id
            )
        }
    }

    suspend fun approveExpense(session: AuthSession, expenseId: Long): OperationResult {
        requireAdmin(session, "approve expenses")?.let { return it }
        return db.withTransaction {
            ensureDefaultsSeeded()
            val exp = dao.getExpenseById(expenseId)
                ?: return@withTransaction OperationResult.ValidationError("Expense not found.")
            if (exp.approvalStatus == "APPROVED") {
                return@withTransaction OperationResult.ValidationError("Expense is already approved.")
            }
            dao.updateExpense(exp.copy(approvalStatus = "APPROVED", approvedBy = session.name))
            val calc = UaeVatBreakdown(
                subtotalAed = UaeVatCalculator.bd(exp.netAmountAed),
                discountAed = BigDecimal.ZERO.setScale(2),
                netItemsAfterDiscountAed = UaeVatCalculator.bd(exp.netAmountAed),
                deliveryChargeAed = BigDecimal.ZERO.setScale(2),
                taxableAmountAed = UaeVatCalculator.bd(exp.netAmountAed),
                vatRatePercent = if (exp.vatAmountAed > 0.0) BigDecimal("5.00") else BigDecimal.ZERO.setScale(2),
                vatAmountAed = UaeVatCalculator.bd(exp.vatAmountAed),
                grandTotalAed = UaeVatCalculator.bd(exp.totalAmountAed),
                mode = UaeVatMode.EXCLUSIVE,
                deliveryChargeTaxable = false
            )
            postExpenseJournalLocked(exp.expenseKey, exp.businessDate, exp.category, exp.description, calc, exp.paymentMethod, session.name)
            appendAuditLog(session, "EXPENSE_APPROVED", "EXPENSE", exp.expenseKey, "PENDING", "APPROVED")
            OperationResult.Success("Expense approved and posted to accounting ledger.")
        }
    }

    private suspend fun postExpenseJournalLocked(
        expenseKey: String,
        businessDate: String,
        category: String,
        description: String,
        calc: UaeVatBreakdown,
        paymentMethod: String,
        actorName: String
    ) {
        val creditAcc = if (paymentMethod == "BANK_TRANSFER") ACC_BANK to "Bank Account (UAE)" else ACC_CASH to "Cash on Hand"
        val lines = mutableListOf(
            JournalLineDraft(ACC_OPERATING_EXPENSES, "Operating Expenses", debit = calc.subtotalAed, credit = BigDecimal.ZERO, memo = "$category: $description")
        )
        if (calc.vatAmountAed > BigDecimal.ZERO) {
            lines.add(JournalLineDraft(ACC_VAT_INPUT, "VAT Input (Recoverable)", debit = calc.vatAmountAed, credit = BigDecimal.ZERO, memo = "Input VAT on $category"))
        }
        lines.add(JournalLineDraft(creditAcc.first, creditAcc.second, debit = BigDecimal.ZERO, credit = calc.grandTotalAed, memo = "Paid $category expense"))
        postBalancedJournalLocked(
            dedupeKey = "JRN_EXP_$expenseKey",
            businessDate = businessDate,
            description = "Expense ($category): $description",
            sourceType = "EXPENSE",
            sourceRef = expenseKey,
            lines = lines,
            createdBy = actorName
        )
    }

    suspend fun recordSupplierPurchasePayable(
        session: AuthSession,
        supplierName: String,
        purchaseInvoiceNo: String,
        itemsSummary: String,
        netAmountAed: Double,
        includeVat5Percent: Boolean,
        linkedStockTxRef: String = "",
        businessDate: String = todayIsoDate()
    ): OperationResult {
        requireAdmin(session, "record supplier purchase payables")?.let { return it }
        if (supplierName.isBlank() || purchaseInvoiceNo.isBlank()) {
            return OperationResult.ValidationError("Supplier name and purchase invoice number are required.")
        }
        if (netAmountAed <= 0.0) return OperationResult.ValidationError("Purchase amount must be greater than 0.")
        return db.withTransaction {
            ensureDefaultsSeeded()
            val vatConfig = dao.getVatConfigOnce() ?: VatConfigEntity()
            val calc = UaeVatCalculator.calculate(
                subtotalAed = netAmountAed,
                vatRatePercent = if (includeVat5Percent) vatConfig.defaultVatRatePercent else 0.0,
                mode = if (includeVat5Percent) UaeVatMode.EXCLUSIVE else UaeVatMode.ZERO_RATED
            )
            val now = System.currentTimeMillis()
            val date = businessDate.ifBlank { todayIsoDate(now) }
            val id = dao.insertSupplierPayable(
                SupplierPayableEntity(
                    purchaseInvoiceNo = purchaseInvoiceNo.trim(),
                    businessDate = date,
                    supplierName = supplierName.trim(),
                    itemsSummary = itemsSummary.trim().ifBlank { "Gas Stock Purchase" },
                    netAmountAed = calc.subtotalDouble,
                    vatAmountAed = calc.vatAmountDouble,
                    totalAmountAed = calc.grandTotalDouble,
                    paidAmountAed = 0.0,
                    status = "UNPAID",
                    linkedStockTxRef = linkedStockTxRef.trim(),
                    recordedBy = session.name,
                    recordedAtMs = now
                )
            )

            // Balanced Double-Entry Journal: DR Purchase Expense + DR VAT Input / CR Accounts Payable
            val lines = mutableListOf(
                JournalLineDraft(ACC_PURCHASE_EXPENSE, "Purchase Expense", debit = calc.subtotalAed, credit = BigDecimal.ZERO, memo = "Purchase ${purchaseInvoiceNo.trim()} — ${supplierName.trim()}")
            )
            if (calc.vatAmountAed > BigDecimal.ZERO) {
                lines.add(JournalLineDraft(ACC_VAT_INPUT, "VAT Input (Recoverable)", debit = calc.vatAmountAed, credit = BigDecimal.ZERO, memo = "Input VAT ${purchaseInvoiceNo.trim()}"))
            }
            lines.add(JournalLineDraft(ACC_AP, "Accounts Payable", debit = BigDecimal.ZERO, credit = calc.grandTotalAed, memo = "Payable to ${supplierName.trim()}"))
            postBalancedJournalLocked(
                dedupeKey = "JRN_PUR_${purchaseInvoiceNo.trim()}",
                businessDate = date,
                description = "Supplier Purchase ${purchaseInvoiceNo.trim()} — ${supplierName.trim()}",
                sourceType = "SUPPLIER_PURCHASE",
                sourceRef = purchaseInvoiceNo.trim(),
                lines = lines,
                createdBy = session.name
            )
            appendAuditLog(session, "SUPPLIER_PURCHASE_POSTED", "SUPPLIER_PAYABLE", purchaseInvoiceNo.trim(), newValue = "${supplierName.trim()} | AED ${calc.grandTotalAed}")
            OperationResult.Success("Supplier payable ${purchaseInvoiceNo.trim()} posted (AED ${calc.grandTotalAed}).", createdId = id)
        }
    }

    suspend fun paySupplierPayable(
        session: AuthSession,
        payableId: Long,
        amountAed: Double,
        paymentMethod: String = "BANK_TRANSFER"
    ): OperationResult {
        requireAdmin(session, "pay supplier payables")?.let { return it }
        val amt = UaeVatCalculator.bd(amountAed)
        if (amt <= BigDecimal.ZERO) return OperationResult.ValidationError("Payment amount must be greater than 0.")
        val safeMethod = if (paymentMethod == "CASH") "CASH" else "BANK_TRANSFER"

        return db.withTransaction {
            val payable = dao.getSupplierPayableById(payableId)
                ?: return@withTransaction OperationResult.ValidationError("Supplier payable not found.")
            val remaining = UaeVatCalculator.bd(payable.totalAmountAed).subtract(UaeVatCalculator.bd(payable.paidAmountAed))
            if (amt > remaining) {
                return@withTransaction OperationResult.ValidationError("Payment AED $amt exceeds supplier balance AED $remaining.")
            }
            val newPaid = UaeVatCalculator.bd(payable.paidAmountAed).add(amt)
            val newStatus = if (newPaid.compareTo(UaeVatCalculator.bd(payable.totalAmountAed)) >= 0) "PAID" else "PARTIAL"
            dao.updateSupplierPayable(payable.copy(paidAmountAed = newPaid.toDouble(), status = newStatus))

            val today = todayIsoDate()
            val creditAcc = if (safeMethod == "CASH") ACC_CASH to "Cash on Hand" else ACC_BANK to "Bank Account (UAE)"
            postBalancedJournalLocked(
                dedupeKey = "JRN_SUPPAY_${payable.id}_${System.currentTimeMillis()}",
                businessDate = today,
                description = "Supplier Payment to ${payable.supplierName} (${payable.purchaseInvoiceNo})",
                sourceType = "SUPPLIER_PAYMENT",
                sourceRef = payable.purchaseInvoiceNo,
                lines = listOf(
                    JournalLineDraft(ACC_AP, "Accounts Payable", debit = amt, credit = BigDecimal.ZERO, memo = "Settle ${payable.purchaseInvoiceNo}"),
                    JournalLineDraft(creditAcc.first, creditAcc.second, debit = BigDecimal.ZERO, credit = amt, memo = "Paid via $safeMethod")
                ),
                createdBy = session.name
            )
            appendAuditLog(session, "SUPPLIER_PAYMENT_POSTED", "SUPPLIER_PAYABLE", payable.purchaseInvoiceNo, newValue = "Paid AED $amt ($safeMethod) -> $newStatus")
            OperationResult.Success("Paid AED $amt to ${payable.supplierName} ($newStatus).")
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // FINANCIAL STATEMENTS & ADVANCED BI REPORTS
    // ═════════════════════════════════════════════════════════════════════════

    fun buildTrialBalance(
        accounts: List<AccountingAccountEntity>,
        entries: List<AccountingEntryEntity>,
        startDate: String,
        endDate: String
    ): TrialBalanceReport {
        val filtered = entries.filter { it.businessDate >= startDate && it.businessDate <= endDate }
        val byAcc = filtered.groupBy { it.accountCode }
        val rows = accounts.map { acc ->
            val list = byAcc[acc.accountCode].orEmpty()
            val dr = UaeVatCalculator.round2(list.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.debitAed)) })
            val cr = UaeVatCalculator.round2(list.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.creditAed)) })
            val net = if (acc.normalBalance == "DEBIT") dr.subtract(cr) else cr.subtract(dr)
            TrialBalanceRow(
                accountCode = acc.accountCode,
                accountName = acc.accountName,
                accountType = acc.accountType,
                totalDebitAed = dr.toDouble(),
                totalCreditAed = cr.toDouble(),
                netBalanceAed = UaeVatCalculator.round2(net).toDouble()
            )
        }
        val grandDr = UaeVatCalculator.round2(rows.fold(BigDecimal.ZERO) { a, r -> a.add(UaeVatCalculator.bd(r.totalDebitAed)) })
        val grandCr = UaeVatCalculator.round2(rows.fold(BigDecimal.ZERO) { a, r -> a.add(UaeVatCalculator.bd(r.totalCreditAed)) })
        return TrialBalanceReport(
            periodLabel = "$startDate to $endDate",
            rows = rows,
            grandTotalDebitAed = grandDr.toDouble(),
            grandTotalCreditAed = grandCr.toDouble(),
            isBalanced = grandDr.compareTo(grandCr) == 0
        )
    }

    fun buildProfitAndLoss(
        accounts: List<AccountingAccountEntity>,
        entries: List<AccountingEntryEntity>,
        startDate: String,
        endDate: String
    ): ProfitAndLossReport {
        val tb = buildTrialBalance(accounts, entries, startDate, endDate).rows.associateBy { it.accountCode }
        val sales = UaeVatCalculator.bd(tb[ACC_SALES_REVENUE]?.netBalanceAed ?: 0.0)
        val purchases = UaeVatCalculator.bd(tb[ACC_PURCHASE_EXPENSE]?.netBalanceAed ?: 0.0)
        val opEx = UaeVatCalculator.bd(tb[ACC_OPERATING_EXPENSES]?.netBalanceAed ?: 0.0)
        val gross = UaeVatCalculator.round2(sales.subtract(purchases))
        val net = UaeVatCalculator.round2(gross.subtract(opEx))
        return ProfitAndLossReport(
            periodLabel = "$startDate to $endDate",
            salesRevenueAed = sales.toDouble(),
            purchaseExpenseAed = purchases.toDouble(),
            operatingExpensesAed = opEx.toDouble(),
            grossProfitAed = gross.toDouble(),
            netProfitAed = net.toDouble()
        )
    }

    fun buildBalanceSheet(
        accounts: List<AccountingAccountEntity>,
        entries: List<AccountingEntryEntity>,
        asOfDate: String = todayIsoDate()
    ): BalanceSheetReport {
        val tb = buildTrialBalance(accounts, entries, "2000-01-01", asOfDate).rows.associateBy { it.accountCode }
        val cash = UaeVatCalculator.bd(tb[ACC_CASH]?.netBalanceAed ?: 0.0)
        val bank = UaeVatCalculator.bd(tb[ACC_BANK]?.netBalanceAed ?: 0.0)
        val ar = UaeVatCalculator.bd(tb[ACC_AR]?.netBalanceAed ?: 0.0)
        val vatIn = UaeVatCalculator.bd(tb[ACC_VAT_INPUT]?.netBalanceAed ?: 0.0)
        val totalAssets = UaeVatCalculator.round2(cash.add(bank).add(ar).add(vatIn))

        val ap = UaeVatCalculator.bd(tb[ACC_AP]?.netBalanceAed ?: 0.0)
        val vatOut = UaeVatCalculator.bd(tb[ACC_VAT_OUTPUT]?.netBalanceAed ?: 0.0)
        val custAdv = UaeVatCalculator.bd(tb[ACC_CUSTOMER_ADVANCES]?.netBalanceAed ?: 0.0)
        val totalLiab = UaeVatCalculator.round2(ap.add(vatOut).add(custAdv))

        val equityBase = UaeVatCalculator.bd(tb[ACC_OWNER_EQUITY]?.netBalanceAed ?: 0.0)
        val pnl = buildProfitAndLoss(accounts, entries, "2000-01-01", asOfDate)
        val totalEquity = UaeVatCalculator.round2(equityBase.add(UaeVatCalculator.bd(pnl.netProfitAed)))
        val balanced = totalAssets.compareTo(UaeVatCalculator.round2(totalLiab.add(totalEquity))) == 0

        return BalanceSheetReport(
            asOfDate = asOfDate,
            cashAed = cash.toDouble(),
            bankAed = bank.toDouble(),
            accountsReceivableAed = ar.toDouble(),
            vatInputAed = vatIn.toDouble(),
            totalAssetsAed = totalAssets.toDouble(),
            accountsPayableAed = ap.toDouble(),
            vatOutputAed = vatOut.toDouble(),
            customerAdvancesAed = custAdv.toDouble(),
            totalLiabilitiesAed = totalLiab.toDouble(),
            equityAndRetainedEarningsAed = totalEquity.toDouble(),
            isBalanced = balanced
        )
    }

    fun buildCashFlow(
        entries: List<AccountingEntryEntity>,
        startDate: String,
        endDate: String
    ): CashFlowReport {
        val filtered = entries.filter { it.businessDate >= startDate && it.businessDate <= endDate }
        val cashIn = filtered.filter { it.accountCode == ACC_CASH }.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.debitAed)) }
        val cashOut = filtered.filter { it.accountCode == ACC_CASH }.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.creditAed)) }
        val bankIn = filtered.filter { it.accountCode == ACC_BANK }.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.debitAed)) }
        val bankOut = filtered.filter { it.accountCode == ACC_BANK }.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.creditAed)) }
        val net = UaeVatCalculator.round2(cashIn.add(bankIn).subtract(cashOut).subtract(bankOut))
        return CashFlowReport(
            periodLabel = "$startDate to $endDate",
            cashInflowAed = UaeVatCalculator.round2(cashIn).toDouble(),
            bankInflowAed = UaeVatCalculator.round2(bankIn).toDouble(),
            cashOutflowAed = UaeVatCalculator.round2(cashOut).toDouble(),
            bankOutflowAed = UaeVatCalculator.round2(bankOut).toDouble(),
            netCashFlowAed = net.toDouble()
        )
    }

    fun buildVatReturn(
        vatConfig: VatConfigEntity,
        invoices: List<EnterpriseInvoiceEntity>,
        expenses: List<EnterpriseExpenseEntity>,
        payables: List<SupplierPayableEntity>,
        startDate: String,
        endDate: String
    ): VatReturnReport {
        val activeInvoices = invoices.filter {
            it.invoiceDate >= startDate && it.invoiceDate <= endDate && it.paymentStatus != "CANCELLED"
        }
        val salesTaxable = activeInvoices.fold(BigDecimal.ZERO) { acc, inv ->
            val amt = UaeVatCalculator.bd(inv.taxableAmountAed)
            if (inv.invoiceType == "CREDIT_NOTE") acc.subtract(amt) else acc.add(amt)
        }
        val outputVat = activeInvoices.fold(BigDecimal.ZERO) { acc, inv ->
            val amt = UaeVatCalculator.bd(inv.vatAmountAed)
            if (inv.invoiceType == "CREDIT_NOTE") acc.subtract(amt) else acc.add(amt)
        }
        val inputExpVat = expenses.filter {
            it.businessDate >= startDate && it.businessDate <= endDate && it.approvalStatus == "APPROVED"
        }.fold(BigDecimal.ZERO) { acc, e -> acc.add(UaeVatCalculator.bd(e.vatAmountAed)) }
        val inputPurVat = payables.filter {
            it.businessDate >= startDate && it.businessDate <= endDate
        }.fold(BigDecimal.ZERO) { acc, p -> acc.add(UaeVatCalculator.bd(p.vatAmountAed)) }

        val totalInput = UaeVatCalculator.round2(inputExpVat.add(inputPurVat))
        val netPayable = UaeVatCalculator.round2(outputVat.subtract(totalInput))
        return VatReturnReport(
            periodLabel = "$startDate to $endDate",
            companyTrn = vatConfig.companyTrn,
            taxableSalesAed = UaeVatCalculator.round2(salesTaxable).toDouble(),
            outputVatAed = UaeVatCalculator.round2(outputVat).toDouble(),
            inputVatExpensesAed = UaeVatCalculator.round2(inputExpVat).toDouble(),
            inputVatPurchasesAed = UaeVatCalculator.round2(inputPurVat).toDouble(),
            totalInputVatAed = totalInput.toDouble(),
            netVatPayableAed = netPayable.toDouble()
        )
    }

    fun buildBiSnapshot(
        customers: List<CustomerProfileEntity>,
        orders: List<CustomerOrderEntity>,
        invoices: List<EnterpriseInvoiceEntity>,
        payments: List<EnterprisePaymentEntity>,
        expenses: List<EnterpriseExpenseEntity>,
        payables: List<SupplierPayableEntity>,
        accounts: List<AccountingAccountEntity>,
        entries: List<AccountingEntryEntity>,
        vatConfig: VatConfigEntity,
        startDate: String,
        endDate: String
    ): EnterpriseBiSnapshot {
        val periodInvoices = invoices.filter {
            it.invoiceDate >= startDate && it.invoiceDate <= endDate && it.paymentStatus != "CANCELLED" && it.invoiceType != "CREDIT_NOTE"
        }
        val periodPayments = payments.filter { it.businessDate >= startDate && it.businessDate <= endDate }
        val periodExpenses = expenses.filter {
            it.businessDate >= startDate && it.businessDate <= endDate && it.approvalStatus == "APPROVED"
        }
        val periodOrders = orders.filter { it.businessDate >= startDate && it.businessDate <= endDate }

        val totalSales = periodInvoices.fold(BigDecimal.ZERO) { a, i -> a.add(UaeVatCalculator.bd(i.grandTotalAed)) }
        val totalCollected = periodPayments.fold(BigDecimal.ZERO) { a, p ->
            val v = UaeVatCalculator.bd(p.amountAed)
            if (p.isRefund) a.subtract(v) else a.add(v)
        }.coerceAtLeast(BigDecimal.ZERO)
        val totalReceivable = customers.fold(BigDecimal.ZERO) { a, c -> a.add(UaeVatCalculator.bd(c.outstandingBalanceAed)) }
        val totalExpenses = periodExpenses.fold(BigDecimal.ZERO) { a, e -> a.add(UaeVatCalculator.bd(e.totalAmountAed)) }

        val pnl = buildProfitAndLoss(accounts, entries, startDate, endDate)
        val vat = buildVatReturn(vatConfig, invoices, expenses, payables, startDate, endDate)

        val trend = periodInvoices.groupBy { it.invoiceDate }
            .entries.sortedBy { it.key }.takeLast(7)
            .map { (date, list) ->
                date.takeLast(5) to list.fold(BigDecimal.ZERO) { a, i -> a.add(UaeVatCalculator.bd(i.grandTotalAed)) }.toDouble()
            }

        val catBreakdown = periodExpenses.groupBy { it.category }
            .entries.sortedByDescending { (_, l) -> l.sumOf { it.totalAmountAed } }
            .take(5)
            .map { (cat, l) -> cat to UaeVatCalculator.bd(l.sumOf { it.totalAmountAed }).toDouble() }

        return EnterpriseBiSnapshot(
            totalCustomers = customers.size,
            activeOrdersCount = periodOrders.count { it.status !in listOf("DELIVERED", "CANCELLED") },
            deliveredOrdersCount = periodOrders.count { it.status == "DELIVERED" },
            totalSalesAed = UaeVatCalculator.round2(totalSales).toDouble(),
            totalCollectedAed = UaeVatCalculator.round2(totalCollected).toDouble(),
            totalReceivableAed = UaeVatCalculator.round2(totalReceivable).toDouble(),
            totalExpensesAed = UaeVatCalculator.round2(totalExpenses).toDouble(),
            netProfitAed = pnl.netProfitAed,
            netVatPayableAed = vat.netVatPayableAed,
            dailyRevenueTrend = trend,
            categoryBreakdown = catBreakdown
        )
    }

    fun buildExportableReportTable(
        reportKey: String,
        generatedBy: String,
        startDate: String,
        endDate: String,
        invoices: List<EnterpriseInvoiceEntity>,
        expenses: List<EnterpriseExpenseEntity>,
        orders: List<CustomerOrderEntity>,
        accounts: List<AccountingAccountEntity>,
        entries: List<AccountingEntryEntity>,
        vatConfig: VatConfigEntity,
        payables: List<SupplierPayableEntity>,
        auditLogs: List<EnterpriseAuditLogEntity>
    ): ReportTable {
        val period = "$startDate to $endDate • Currency: AED"
        return when (reportKey) {
            "SALES_VAT" -> {
                val filtered = invoices.filter { it.invoiceDate >= startDate && it.invoiceDate <= endDate }
                val totalNet = filtered.sumOf { it.taxableAmountAed }
                val totalVat = filtered.sumOf { it.vatAmountAed }
                val totalGrand = filtered.sumOf { it.grandTotalAed }
                ReportTable(
                    reportTitle = "C&A GAS Sales & UAE VAT Invoice Report",
                    subtitle = "$period • TRN: ${vatConfig.companyTrn}",
                    generatedBy = generatedBy,
                    headers = listOf("Invoice #", "Date", "Customer", "Type", "Taxable AED", "VAT AED", "Total AED", "Status"),
                    rows = filtered.map {
                        listOf(
                            it.invoiceNumber,
                            it.invoiceDate,
                            it.customerName,
                            it.invoiceType,
                            String.format(Locale.US, "%.2f", it.taxableAmountAed),
                            String.format(Locale.US, "%.2f", it.vatAmountAed),
                            String.format(Locale.US, "%.2f", it.grandTotalAed),
                            it.paymentStatus
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL (${filtered.size})",
                        "",
                        "",
                        "",
                        String.format(Locale.US, "%.2f", totalNet),
                        String.format(Locale.US, "%.2f", totalVat),
                        String.format(Locale.US, "%.2f", totalGrand),
                        ""
                    )
                )
            }

            "TRIAL_BALANCE" -> {
                val tb = buildTrialBalance(accounts, entries, startDate, endDate)
                ReportTable(
                    reportTitle = "C&A GAS Trial Balance (${tb.accountingBasis})",
                    subtitle = "$period • Balanced: ${if (tb.isBalanced) "YES" else "NO"}",
                    generatedBy = generatedBy,
                    headers = listOf("Code", "Account Name", "Type", "Debit (AED)", "Credit (AED)", "Net Balance (AED)"),
                    rows = tb.rows.map {
                        listOf(
                            it.accountCode,
                            it.accountName,
                            it.accountType,
                            String.format(Locale.US, "%.2f", it.totalDebitAed),
                            String.format(Locale.US, "%.2f", it.totalCreditAed),
                            String.format(Locale.US, "%.2f", it.netBalanceAed)
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL",
                        "",
                        "",
                        String.format(Locale.US, "%.2f", tb.grandTotalDebitAed),
                        String.format(Locale.US, "%.2f", tb.grandTotalCreditAed),
                        if (tb.isBalanced) "BALANCED" else "CHECK"
                    )
                )
            }

            "PROFIT_LOSS" -> {
                val pnl = buildProfitAndLoss(accounts, entries, startDate, endDate)
                val vat = buildVatReturn(vatConfig, invoices, expenses, payables, startDate, endDate)
                ReportTable(
                    reportTitle = "C&A GAS Profit & Loss + UAE VAT Return",
                    subtitle = "$period • Basis: ${pnl.accountingBasis}",
                    generatedBy = generatedBy,
                    headers = listOf("Statement Line", "Amount (AED)", "Notes"),
                    rows = listOf(
                        listOf("Sales Revenue", String.format(Locale.US, "%.2f", pnl.salesRevenueAed), "Accrual sales net of VAT"),
                        listOf("Purchase Expense", String.format(Locale.US, "%.2f", pnl.purchaseExpenseAed), "Supplier gas stock purchases"),
                        listOf("Gross Profit", String.format(Locale.US, "%.2f", pnl.grossProfitAed), "Sales - Purchases"),
                        listOf("Operating Expenses", String.format(Locale.US, "%.2f", pnl.operatingExpensesAed), "Fuel, maintenance, rent, salary, etc."),
                        listOf("Net Profit / (Loss)", String.format(Locale.US, "%.2f", pnl.netProfitAed), "Accrual Double-Entry"),
                        listOf("UAE VAT Output (5%)", String.format(Locale.US, "%.2f", vat.outputVatAed), "Collected on tax invoices"),
                        listOf("UAE VAT Input (Recoverable)", String.format(Locale.US, "%.2f", vat.totalInputVatAed), "Expenses + Purchases VAT"),
                        listOf("Net UAE VAT Payable", String.format(Locale.US, "%.2f", vat.netVatPayableAed), "TRN: ${vat.companyTrn}")
                    )
                )
            }

            "ORDERS_DELIVERY" -> {
                val filtered = orders.filter { it.businessDate >= startDate && it.businessDate <= endDate }
                ReportTable(
                    reportTitle = "C&A GAS Orders & Delivery Performance Report",
                    subtitle = period,
                    generatedBy = generatedBy,
                    headers = listOf("Order #", "Date", "Customer", "Items", "Assigned Staff", "Status", "Total AED"),
                    rows = filtered.map {
                        listOf(
                            it.orderNumber,
                            it.businessDate,
                            it.customerName,
                            it.itemsSummary,
                            it.assignedStaffName.ifBlank { "Unassigned" },
                            it.status,
                            String.format(Locale.US, "%.2f", it.grandTotalAed)
                        )
                    },
                    footerTotals = listOf(
                        "TOTAL (${filtered.size})",
                        "",
                        "",
                        "${filtered.sumOf { it.totalCylinders }} cyl",
                        "",
                        "Delivered: ${filtered.count { it.status == "DELIVERED" }}",
                        String.format(Locale.US, "%.2f", filtered.sumOf { it.grandTotalAed })
                    )
                )
            }

            else -> {
                ReportTable(
                    reportTitle = "C&A GAS Immutable Security & Financial Audit Log",
                    subtitle = period,
                    generatedBy = generatedBy,
                    headers = listOf("Actor", "Role", "Action", "Record Type", "Record ID", "Details", "Reason"),
                    rows = auditLogs.take(150).map {
                        listOf(
                            it.actorName,
                            it.actorRole,
                            it.actionType,
                            it.recordType,
                            it.recordId,
                            it.newValue,
                            it.reason
                        )
                    }
                )
            }
        }
    }
}
