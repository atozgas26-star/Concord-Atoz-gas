package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.AccountingAccountEntity
import com.example.data.local.AccountingEntryEntity
import com.example.data.local.AccountingJournalEntity
import com.example.data.local.CustomerFeedbackEntity
import com.example.data.local.CustomerNotificationLogEntity
import com.example.data.local.CustomerNotificationTemplateEntity
import com.example.data.local.CustomerOrderEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.EnterpriseAuditLogEntity
import com.example.data.local.EnterpriseExpenseEntity
import com.example.data.local.EnterpriseInvoiceEntity
import com.example.data.local.EnterprisePaymentEntity
import com.example.data.local.LoyaltyReferralConfigEntity
import com.example.data.local.LoyaltyRewardLedgerEntity
import com.example.data.local.SupplierPayableEntity
import com.example.data.local.VatConfigEntity
import com.example.data.model.AuthSession
import com.example.data.model.OperationResult
import com.example.data.remote.Enterprise4CloudSync
import com.example.data.repository.BalanceSheetReport
import com.example.data.repository.CashFlowReport
import com.example.data.repository.Customer360Snapshot
import com.example.data.repository.Enterprise4Coordinator
import com.example.data.repository.EnterpriseBiSnapshot
import com.example.data.repository.EnterpriseReportPreset
import com.example.data.repository.OrderItemDraft
import com.example.data.repository.ProfitAndLossReport
import com.example.data.repository.TrialBalanceReport
import com.example.data.repository.UaeVatMode
import com.example.data.repository.VatReturnReport
import com.example.export.EnterpriseInvoicePdfExporter
import com.example.export.ReportExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

class Enterprise4Controller(
    private val scope: CoroutineScope,
    private val coordinator: Enterprise4Coordinator,
    private val cloudSyncProvider: () -> Enterprise4CloudSync?,
    private val sessionFlow: StateFlow<AuthSession?>,
    private val onFeedback: (isError: Boolean, title: String, message: String) -> Unit
) {
    val customers: StateFlow<List<CustomerProfileEntity>> =
        coordinator.customersFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val feedbackList: StateFlow<List<CustomerFeedbackEntity>> =
        coordinator.feedbackFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val orders: StateFlow<List<CustomerOrderEntity>> =
        coordinator.ordersFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val notificationTemplates: StateFlow<List<CustomerNotificationTemplateEntity>> =
        coordinator.notificationTemplatesFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val notificationLogs: StateFlow<List<CustomerNotificationLogEntity>> =
        coordinator.notificationLogsFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val loyaltyConfig: StateFlow<LoyaltyReferralConfigEntity> =
        coordinator.loyaltyConfigFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), LoyaltyReferralConfigEntity(), "Enterprise4Ctrl")
    val loyaltyLedger: StateFlow<List<LoyaltyRewardLedgerEntity>> =
        coordinator.loyaltyLedgerFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val vatConfig: StateFlow<VatConfigEntity> =
        coordinator.vatConfigFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), VatConfigEntity(), "Enterprise4Ctrl")
    val invoices: StateFlow<List<EnterpriseInvoiceEntity>> =
        coordinator.invoicesFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val payments: StateFlow<List<EnterprisePaymentEntity>> =
        coordinator.paymentsFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val expenses: StateFlow<List<EnterpriseExpenseEntity>> =
        coordinator.expensesFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val supplierPayables: StateFlow<List<SupplierPayableEntity>> =
        coordinator.supplierPayablesFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val accounts: StateFlow<List<AccountingAccountEntity>> =
        coordinator.accountsFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val journals: StateFlow<List<AccountingJournalEntity>> =
        coordinator.journalsFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val entries: StateFlow<List<AccountingEntryEntity>> =
        coordinator.entriesFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")
    val auditLogs: StateFlow<List<EnterpriseAuditLogEntity>> =
        coordinator.auditLogsFlow.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "Enterprise4Ctrl")

    private val _reportPreset = MutableStateFlow(EnterpriseReportPreset.THIS_MONTH)
    val reportPreset: StateFlow<EnterpriseReportPreset> = _reportPreset.asStateFlow()

    private val _customStartDate = MutableStateFlow(Enterprise4Coordinator.todayIsoDate())
    val customStartDate: StateFlow<String> = _customStartDate.asStateFlow()

    private val _customEndDate = MutableStateFlow(Enterprise4Coordinator.todayIsoDate())
    val customEndDate: StateFlow<String> = _customEndDate.asStateFlow()

    val activeDateRange: StateFlow<Pair<String, String>> = combine(
        _reportPreset,
        _customStartDate,
        _customEndDate
    ) { preset, customStart, customEnd ->
        Enterprise4Coordinator.resolveDateRange(preset, customStart, customEnd)
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        Enterprise4Coordinator.resolveDateRange(EnterpriseReportPreset.THIS_MONTH),
        "Enterprise4Ctrl"
    )

    val trialBalance: StateFlow<TrialBalanceReport> = combine(
        accounts,
        entries,
        activeDateRange
    ) { accs, ents, (start, end) ->
        coordinator.buildTrialBalance(accs, ents, start, end)
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        TrialBalanceReport("Current Period", rows = emptyList(), grandTotalDebitAed = 0.0, grandTotalCreditAed = 0.0, isBalanced = true),
        "Enterprise4Ctrl"
    )

    val profitAndLoss: StateFlow<ProfitAndLossReport> = combine(
        accounts,
        entries,
        activeDateRange
    ) { accs, ents, (start, end) ->
        coordinator.buildProfitAndLoss(accs, ents, start, end)
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        ProfitAndLossReport("Current Period", salesRevenueAed = 0.0, purchaseExpenseAed = 0.0, operatingExpensesAed = 0.0, grossProfitAed = 0.0, netProfitAed = 0.0),
        "Enterprise4Ctrl"
    )

    val balanceSheet: StateFlow<BalanceSheetReport> = combine(
        accounts,
        entries,
        activeDateRange
    ) { accs, ents, (_, end) ->
        coordinator.buildBalanceSheet(accs, ents, end)
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        BalanceSheetReport(Enterprise4Coordinator.todayIsoDate(), cashAed = 0.0, bankAed = 0.0, accountsReceivableAed = 0.0, vatInputAed = 0.0, totalAssetsAed = 0.0, accountsPayableAed = 0.0, vatOutputAed = 0.0, customerAdvancesAed = 0.0, totalLiabilitiesAed = 0.0, equityAndRetainedEarningsAed = 0.0, isBalanced = true),
        "Enterprise4Ctrl"
    )

    val cashFlow: StateFlow<CashFlowReport> = combine(
        entries,
        activeDateRange
    ) { ents, (start, end) ->
        coordinator.buildCashFlow(ents, start, end)
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        CashFlowReport("Current Period", cashInflowAed = 0.0, bankInflowAed = 0.0, cashOutflowAed = 0.0, bankOutflowAed = 0.0, netCashFlowAed = 0.0),
        "Enterprise4Ctrl"
    )

    val vatReturn: StateFlow<VatReturnReport> = combine(
        vatConfig,
        invoices,
        expenses,
        supplierPayables,
        activeDateRange
    ) { cfg, invs, exps, pays, (start, end) ->
        coordinator.buildVatReturn(cfg, invs, exps, pays, start, end)
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        VatReturnReport("Current Period", companyTrn = "", taxableSalesAed = 0.0, outputVatAed = 0.0, inputVatExpensesAed = 0.0, inputVatPurchasesAed = 0.0, totalInputVatAed = 0.0, netVatPayableAed = 0.0),
        "Enterprise4Ctrl"
    )

    val biSnapshot: StateFlow<EnterpriseBiSnapshot> = combine(
        combine(customers, orders, invoices, payments) { c, o, i, p -> Quad(c, o, i, p) },
        combine(expenses, supplierPayables, accounts, entries) { e, s, a, en -> Quad(e, s, a, en) },
        vatConfig,
        activeDateRange
    ) { part1, part2, cfg, (start, end) ->
        coordinator.buildBiSnapshot(
            customers = part1.first,
            orders = part1.second,
            invoices = part1.third,
            payments = part1.fourth,
            expenses = part2.first,
            payables = part2.second,
            accounts = part2.third,
            entries = part2.fourth,
            vatConfig = cfg,
            startDate = start,
            endDate = end
        )
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5_000),
        EnterpriseBiSnapshot(0, 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, emptyList(), emptyList()),
        "Enterprise4Ctrl"
    )

    private val _selectedCustomer360 = MutableStateFlow<Customer360Snapshot?>(null)
    val selectedCustomer360: StateFlow<Customer360Snapshot?> = _selectedCustomer360.asStateFlow()

    fun setReportPreset(preset: EnterpriseReportPreset) {
        _reportPreset.value = preset
    }

    fun setCustomDateRange(start: String, end: String) {
        _customStartDate.value = start
        _customEndDate.value = end
        _reportPreset.value = EnterpriseReportPreset.CUSTOM
    }

    fun loadCustomer360(customerId: Long?) {
        if (customerId == null) {
            _selectedCustomer360.value = null
            return
        }
        scope.launch {
            _selectedCustomer360.value = withContext(Dispatchers.IO) {
                coordinator.getCustomer360Profile(customerId)
            }
        }
    }

    private fun handleResult(result: OperationResult, title: String) {
        when (result) {
            is OperationResult.Success -> onFeedback(false, title, result.message)
            is OperationResult.ValidationError -> onFeedback(true, title, result.message)
            is OperationResult.InsufficientStock -> onFeedback(true, result.title.ifBlank { title }, result.message)
        }
    }

    fun createCustomer(
        name: String,
        mobile: String,
        whatsapp: String,
        address: String,
        category: String,
        deliveryArea: String,
        creditLimitAed: Double,
        customerTrn: String,
        referralCodeUsed: String,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.createCustomer(
                    session = session,
                    name = name,
                    mobileNumber = mobile,
                    whatsappNumber = whatsapp,
                    address = address,
                    latitude = latitude,
                    longitude = longitude,
                    category = category,
                    deliveryArea = deliveryArea,
                    customerTrn = customerTrn,
                    creditLimitAed = creditLimitAed,
                    referralCodeUsed = referralCodeUsed
                )
            }
            handleResult(res, "Customer CRM")
            if (res is OperationResult.Success) {
                customers.value.firstOrNull { it.id == res.createdId }?.let { c ->
                    launch(Dispatchers.IO) { runCatching { cloudSyncProvider()?.pushCustomer(c) } }
                }
            }
        }
    }

    fun updateCustomerCreditLimit(customerId: Long, newLimitAed: Double, reason: String) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.updateCustomerCreditLimit(session, customerId, newLimitAed, reason)
            }
            handleResult(res, "Credit Limit")
            if (res is OperationResult.Success) loadCustomer360(customerId)
        }
    }

    fun recordCustomerFeedback(customerId: Long, entryType: String, rating: Int, message: String) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.recordCustomerFeedback(session, customerId, entryType, rating, message)
            }
            handleResult(res, "Customer Feedback")
            if (res is OperationResult.Success) loadCustomer360(customerId)
        }
    }

    fun createOrder(
        customerId: Long,
        items: List<OrderItemDraft>,
        discountAed: Double,
        deliveryChargeAed: Double,
        isUrgent: Boolean,
        scheduledDate: String,
        instructions: String,
        taxMode: UaeVatMode
    ) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.createOrder(
                    session = session,
                    customerId = customerId,
                    items = items,
                    discountAed = discountAed,
                    deliveryChargeAed = deliveryChargeAed,
                    isUrgent = isUrgent,
                    scheduledDeliveryDate = scheduledDate,
                    deliveryInstructions = instructions,
                    taxMode = taxMode
                )
            }
            handleResult(res, "Order Management")
            if (res is OperationResult.Success) {
                orders.value.firstOrNull { it.id == res.createdId }?.let { o ->
                    launch(Dispatchers.IO) { runCatching { cloudSyncProvider()?.pushOrder(o) } }
                }
            }
        }
    }

    fun repeatOrder(orderId: Long) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) { coordinator.repeatOrder(session, orderId) }
            handleResult(res, "Repeat Order")
        }
    }

    fun updateOrderStatus(
        orderId: Long,
        newStatus: String,
        staffId: Long = 0L,
        staffName: String = "",
        vehicleId: Long = 0L,
        vehicleName: String = "",
        reason: String = "",
        notifyLang: String = "en"
    ) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.updateOrderStatusAndDispatch(
                    session = session,
                    orderId = orderId,
                    newStatus = newStatus,
                    assignedStaffId = staffId,
                    assignedStaffName = staffName,
                    vehicleId = vehicleId,
                    vehicleName = vehicleName,
                    reason = reason,
                    notifyLanguageCode = notifyLang
                )
            }
            handleResult(res, "Order Workflow")
        }
    }

    fun queueCustomerNotification(customerId: Long, eventCode: String, languageCode: String, orderRef: String = "") {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.queueCustomerNotification(session, customerId, eventCode, languageCode, orderRef)
            }
            handleResult(res, "Customer Alert")
        }
    }

    fun updateLoyaltyConfig(config: LoyaltyReferralConfigEntity) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) { coordinator.updateLoyaltyConfig(session, config) }
            handleResult(res, "Loyalty Config")
        }
    }

    fun updateVatConfig(config: VatConfigEntity) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) { coordinator.updateVatConfig(session, config) }
            handleResult(res, "UAE VAT Config")
            if (res is OperationResult.Success) {
                launch(Dispatchers.IO) { runCatching { cloudSyncProvider()?.pushVatConfig(config) } }
            }
        }
    }

    fun createInvoice(
        customerId: Long,
        items: List<OrderItemDraft>,
        invoiceType: String,
        discountAed: Double,
        deliveryChargeAed: Double,
        taxMode: UaeVatMode,
        orderId: Long? = null,
        notes: String = ""
    ) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.createInvoice(
                    session = session,
                    customerId = customerId,
                    items = items,
                    invoiceType = invoiceType,
                    discountAed = discountAed,
                    deliveryChargeAed = deliveryChargeAed,
                    taxMode = taxMode,
                    orderId = orderId,
                    notes = notes
                )
            }
            handleResult(res, "UAE VAT Billing")
            if (res is OperationResult.Success) {
                invoices.value.firstOrNull { it.id == res.createdId }?.let { inv ->
                    launch(Dispatchers.IO) { runCatching { cloudSyncProvider()?.pushInvoice(inv) } }
                }
            }
        }
    }

    fun recordPayment(invoiceId: Long, amountAed: Double, method: String, notes: String = "") {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.recordPayment(session, invoiceId, amountAed, method, notes)
            }
            handleResult(res, "Payment Collection")
        }
    }

    fun issueCreditNote(invoiceId: Long, reason: String) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.issueCreditNoteAndRefund(session, invoiceId, reason)
            }
            handleResult(res, "Credit Note & Refund")
        }
    }

    fun recordExpense(
        category: String,
        description: String,
        netAmountAed: Double,
        includeVat5Percent: Boolean,
        paymentMethod: String,
        receiptUri: String = ""
    ) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.recordOperatingExpense(
                    session = session,
                    category = category,
                    description = description,
                    netAmountAed = netAmountAed,
                    includeVat5Percent = includeVat5Percent,
                    paymentMethod = paymentMethod,
                    receiptUri = receiptUri
                )
            }
            handleResult(res, "Expense Management")
        }
    }

    fun approveExpense(expenseId: Long) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) { coordinator.approveExpense(session, expenseId) }
            handleResult(res, "Expense Approval")
        }
    }

    fun recordSupplierPurchase(
        supplierName: String,
        invoiceNo: String,
        itemsSummary: String,
        netAmountAed: Double,
        includeVat5Percent: Boolean
    ) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.recordSupplierPurchasePayable(
                    session = session,
                    supplierName = supplierName,
                    purchaseInvoiceNo = invoiceNo,
                    itemsSummary = itemsSummary,
                    netAmountAed = netAmountAed,
                    includeVat5Percent = includeVat5Percent
                )
            }
            handleResult(res, "Supplier Payable")
        }
    }

    fun paySupplierPayable(payableId: Long, amountAed: Double, method: String) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) { coordinator.paySupplierPayable(session, payableId, amountAed, method) }
            handleResult(res, "Supplier Payment")
        }
    }

    fun reverseJournal(journalId: Long, reason: String) {
        val session = sessionFlow.value ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) { coordinator.reverseJournalEntry(session, journalId, reason) }
            handleResult(res, "Accounting Reversal")
        }
    }

    fun shareTaxInvoicePdf(context: Context, invoice: EnterpriseInvoiceEntity) {
        scope.launch {
            runCatching {
                val cfg = vatConfig.value
                val file = withContext(Dispatchers.IO) {
                    val items = listOf(
                        com.example.data.local.EnterpriseInvoiceItemEntity(
                            invoiceId = invoice.id,
                            productName = invoice.notes.ifBlank { "C&A GAS Supply (${invoice.invoiceNumber})" },
                            quantity = 1,
                            unitPriceAed = invoice.subtotalAed,
                            lineTotalAed = invoice.subtotalAed
                        )
                    )
                    EnterpriseInvoicePdfExporter.exportInvoiceToFile(context, invoice, items, cfg)
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "C&A GAS Tax Invoice ${invoice.invoiceNumber}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Share C&A GAS Tax Invoice PDF"))
            }.onFailure { err ->
                onFeedback(true, "PDF Export", err.message ?: "Unable to export invoice PDF.")
            }
        }
    }

    fun exportEnterpriseReport(context: Context, reportKey: String, asExcel: Boolean) {
        val session = sessionFlow.value ?: return
        scope.launch {
            runCatching {
                val (start, end) = activeDateRange.value
                val table = coordinator.buildExportableReportTable(
                    reportKey = reportKey,
                    generatedBy = session.name,
                    startDate = start,
                    endDate = end,
                    invoices = invoices.value,
                    expenses = expenses.value,
                    orders = orders.value,
                    accounts = accounts.value,
                    entries = entries.value,
                    vatConfig = vatConfig.value,
                    payables = supplierPayables.value,
                    auditLogs = auditLogs.value
                )
                val ext = if (asExcel) "xlsx" else "pdf"
                val mime = if (asExcel) "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" else "application/pdf"
                val file = withContext(Dispatchers.IO) {
                    val f = ReportExporter.createExportFile(context, "ca_gas_$reportKey", ext)
                    FileOutputStream(f).use { out ->
                        if (asExcel) ReportExporter.writeXlsx(table, out) else ReportExporter.writePdf(table, out)
                    }
                    f
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, table.reportTitle)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Share ${table.reportTitle}"))
                onFeedback(false, "Report Exported", "${table.reportTitle} exported as ${ext.uppercase()}.")
            }.onFailure { err ->
                onFeedback(true, "Export Error", err.message ?: "Unable to export report.")
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
