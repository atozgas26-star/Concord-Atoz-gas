package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountingJournalEntity
import com.example.data.local.EnterpriseAuditLogEntity
import com.example.data.local.EnterpriseExpenseEntity
import com.example.data.local.SupplierPayableEntity
import com.example.data.model.UserRole
import com.example.data.repository.BalanceSheetReport
import com.example.data.repository.CashFlowReport
import com.example.data.repository.Enterprise4Coordinator
import com.example.data.repository.EnterpriseReportPreset
import com.example.data.repository.ProfitAndLossReport
import com.example.data.repository.TrialBalanceReport
import com.example.data.repository.VatReturnReport
import java.util.Locale

private val AccNavy = Color(0xFF0A1D4A)
private val AccBlue = Color(0xFF1D4ED8)
private val AccEmerald = Color(0xFF047857)
private val AccOrange = Color(0xFFEA580C)
private val AccBorder = Color(0xFFE2E8F0)

@Composable
fun EnterpriseAccountingPanel(
    role: UserRole,
    trialBalance: TrialBalanceReport,
    profitAndLoss: ProfitAndLossReport,
    balanceSheet: BalanceSheetReport,
    cashFlow: CashFlowReport,
    vatReturn: VatReturnReport,
    journals: List<AccountingJournalEntity>,
    expenses: List<EnterpriseExpenseEntity>,
    supplierPayables: List<SupplierPayableEntity>,
    onRecordExpense: (category: String, desc: String, netAed: Double, includeVat: Boolean, method: String, receiptUri: String) -> Unit,
    onApproveExpense: (Long) -> Unit,
    onRecordSupplierPurchase: (supplier: String, invNo: String, items: String, netAed: Double, includeVat: Boolean) -> Unit,
    onPaySupplier: (payableId: Long, amountAed: Double, method: String) -> Unit,
    onReverseJournal: (journalId: Long, reason: String) -> Unit
) {
    val isAdmin = role == UserRole.ADMIN
    val isReadOnly = role == UserRole.OWNER_VIEW
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var reverseTarget by remember { mutableStateOf<AccountingJournalEntity?>(null) }
    var subView by remember { mutableStateOf("STATEMENTS") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!isReadOnly) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showExpenseDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = AccBlue),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("enterprise_add_expense_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Expense")
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = { showSupplierDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("enterprise_add_payable_btn")
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Supplier Payable")
                    }
                }
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("STATEMENTS" to "Statements & VAT", "TRIAL_BALANCE" to "Trial Balance", "JOURNALS" to "Journals (${journals.size})", "EXPENSES" to "Expenses (${expenses.size})", "PAYABLES" to "Payables (${supplierPayables.size})").forEach { (k, lbl) ->
                FilterChip(selected = subView == k, onClick = { subView = k }, label = { Text(lbl, fontSize = 12.sp) })
            }
        }

        when (subView) {
            "STATEMENTS" -> {
                // Profit & Loss Card
                StatementCard(
                    title = "Profit & Loss Statement (${profitAndLoss.currency})",
                    subtitle = "${profitAndLoss.periodLabel} • ${profitAndLoss.accountingBasis}"
                ) {
                    StatementLine("Sales Revenue (Net of VAT)", profitAndLoss.salesRevenueAed, AccEmerald)
                    StatementLine("Purchase Expense", profitAndLoss.purchaseExpenseAed, AccOrange)
                    StatementLine("Gross Profit", profitAndLoss.grossProfitAed, AccNavy, bold = true)
                    StatementLine("Operating Expenses", profitAndLoss.operatingExpensesAed, AccOrange)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    StatementLine("Net Profit / (Loss)", profitAndLoss.netProfitAed, if (profitAndLoss.netProfitAed >= 0) AccEmerald else Color(0xFFB91C1C), bold = true)
                }

                // Balance Sheet Card
                StatementCard(
                    title = "Balance Sheet (${balanceSheet.currency})",
                    subtitle = "As of ${balanceSheet.asOfDate} • ${balanceSheet.accountingBasis} • ${if (balanceSheet.isBalanced) "BALANCED" else "CHECK"}"
                ) {
                    StatementLine("Cash on Hand + Bank", balanceSheet.cashAed + balanceSheet.bankAed, AccNavy)
                    StatementLine("Accounts Receivable", balanceSheet.accountsReceivableAed, AccBlue)
                    StatementLine("VAT Input (Recoverable)", balanceSheet.vatInputAed, AccBlue)
                    StatementLine("Total Assets", balanceSheet.totalAssetsAed, AccNavy, bold = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    StatementLine("Accounts Payable + VAT Output", balanceSheet.totalLiabilitiesAed, AccOrange)
                    StatementLine("Equity & Retained Earnings", balanceSheet.equityAndRetainedEarningsAed, AccEmerald, bold = true)
                }

                // Cash Flow & UAE VAT Return Card
                StatementCard(
                    title = "UAE VAT Return Summary (TRN: ${vatReturn.companyTrn})",
                    subtitle = "${vatReturn.periodLabel} • Currency: AED"
                ) {
                    StatementLine("Output VAT (5% Sales)", vatReturn.outputVatAed, AccOrange)
                    StatementLine("Input VAT (Expenses + Purchases)", vatReturn.totalInputVatAed, AccEmerald)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    StatementLine("Net UAE VAT Payable", vatReturn.netVatPayableAed, AccNavy, bold = true)
                    StatementLine("Net Cash & Bank Flow", cashFlow.netCashFlowAed, AccBlue)
                }
            }

            "TRIAL_BALANCE" -> {
                StatementCard(
                    title = "Trial Balance (${trialBalance.currency})",
                    subtitle = "${trialBalance.periodLabel} • Status: ${if (trialBalance.isBalanced) "BALANCED (DR == CR)" else "UNBALANCED"}"
                ) {
                    trialBalance.rows.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${row.accountCode} ${row.accountName}", fontSize = 12.sp, color = AccNavy, modifier = Modifier.weight(1f))
                            Text(
                                "DR ${String.format(Locale.US, "%.2f", row.totalDebitAed)} | CR ${String.format(Locale.US, "%.2f", row.totalCreditAed)}",
                                fontSize = 11.sp,
                                color = Color(0xFF334155)
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("GRAND TOTAL", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AccNavy)
                        Text(
                            "DR ${String.format(Locale.US, "%.2f", trialBalance.grandTotalDebitAed)} | CR ${String.format(Locale.US, "%.2f", trialBalance.grandTotalCreditAed)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (trialBalance.isBalanced) AccEmerald else Color(0xFFB91C1C)
                        )
                    }
                }
            }

            "JOURNALS" -> {
                if (journals.isEmpty()) {
                    Text("No accounting journals posted yet. Invoices, payments, expenses, and purchases automatically post balanced double-entry journals.", fontSize = 13.sp, color = Color(0xFF475569))
                } else {
                    journals.forEach { jrn ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().border(1.dp, AccBorder, RoundedCornerShape(12.dp))) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${jrn.journalNumber} • ${jrn.sourceType}", fontWeight = FontWeight.Bold, color = AccNavy, fontSize = 13.sp)
                                    Text("AED ${String.format(Locale.US, "%.2f", jrn.totalDebitAed)}", fontWeight = FontWeight.Bold, color = AccBlue, fontSize = 13.sp)
                                }
                                Text(jrn.description, fontSize = 12.sp, color = Color(0xFF334155))
                                Text("${jrn.businessDate} • DR == CR Balanced • By ${jrn.createdBy}", fontSize = 11.sp, color = AccEmerald)
                                if (isAdmin && jrn.sourceType != "REVERSAL") {
                                    TextButton(onClick = { reverseTarget = jrn }) {
                                        Text("Post Reversal Entry (Audit-Safe)", color = Color(0xFFB91C1C), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "EXPENSES" -> {
                expenses.forEach { exp ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().border(1.dp, AccBorder, RoundedCornerShape(12.dp))) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${exp.category} • ${exp.description}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AccNavy, modifier = Modifier.weight(1f))
                                Text("AED ${String.format(Locale.US, "%.2f", exp.totalAmountAed)}", fontWeight = FontWeight.Bold, color = AccOrange, fontSize = 13.sp)
                            }
                            Text("Net: AED ${String.format(Locale.US, "%.2f", exp.netAmountAed)} | VAT: AED ${String.format(Locale.US, "%.2f", exp.vatAmountAed)} | ${exp.paymentMethod} | ${exp.approvalStatus}", fontSize = 11.sp, color = Color(0xFF475569))
                            if (isAdmin && exp.approvalStatus == "PENDING") {
                                Button(onClick = { onApproveExpense(exp.id) }, colors = ButtonDefaults.buttonColors(containerColor = AccEmerald)) {
                                    Text("Approve & Post to Ledger", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            "PAYABLES" -> {
                supplierPayables.forEach { pay ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().border(1.dp, AccBorder, RoundedCornerShape(12.dp))) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${pay.supplierName} (#${pay.purchaseInvoiceNo})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AccNavy)
                                Text(pay.status, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (pay.status == "PAID") AccEmerald else AccOrange)
                            }
                            Text("Total: AED ${String.format(Locale.US, "%.2f", pay.totalAmountAed)} (VAT: AED ${String.format(Locale.US, "%.2f", pay.vatAmountAed)}) | Paid: AED ${String.format(Locale.US, "%.2f", pay.paidAmountAed)}", fontSize = 12.sp)
                            val rem = (pay.totalAmountAed - pay.paidAmountAed).coerceAtLeast(0.0)
                            if (isAdmin && rem > 0.0) {
                                Button(onClick = { onPaySupplier(pay.id, rem, "BANK_TRANSFER") }, colors = ButtonDefaults.buttonColors(containerColor = AccBlue)) {
                                    Text("Settle Remaining AED ${String.format(Locale.US, "%.2f", rem)}", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Expense Dialog with Zero-Permission Android Photo Picker
    if (showExpenseDialog) {
        var category by remember { mutableStateOf("FUEL") }
        var desc by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var includeVat by remember { mutableStateOf(true) }
        var method by remember { mutableStateOf("CASH") }
        var receiptUri by remember { mutableStateOf("") }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) receiptUri = uri.toString()
        }

        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("Record Company Expense (AED)", fontWeight = FontWeight.Bold, color = AccNavy) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Enterprise4Coordinator.EXPENSE_CATEGORIES.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, fontSize = 10.sp) })
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Net Amount (AED) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Include 5% Recoverable UAE VAT")
                        Switch(checked = includeVat, onCheckedChange = { includeVat = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = method == "CASH", onClick = { method = "CASH" }, label = { Text("Cash") })
                        FilterChip(selected = method == "BANK_TRANSFER", onClick = { method = "BANK_TRANSFER" }, label = { Text("Bank Transfer") })
                    }
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receiptUri.isBlank()) "Attach Receipt (Photo Picker)" else "Receipt Attached")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRecordExpense(category, desc, amount.toDoubleOrNull() ?: 0.0, includeVat, method, receiptUri)
                    showExpenseDialog = false
                }) { Text("Save Expense") }
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text("Cancel") } }
        )
    }

    // Supplier Purchase Payable Dialog
    if (showSupplierDialog && isAdmin) {
        var supplier by remember { mutableStateOf("") }
        var invNo by remember { mutableStateOf("") }
        var items by remember { mutableStateOf("LPG Bulk Gas Refill") }
        var amount by remember { mutableStateOf("") }
        var includeVat by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showSupplierDialog = false },
            title = { Text("Record Supplier Payable", fontWeight = FontWeight.Bold, color = AccNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier Name *") }, singleLine = true)
                    OutlinedTextField(value = invNo, onValueChange = { invNo = it }, label = { Text("Supplier Invoice # *") }, singleLine = true)
                    OutlinedTextField(value = items, onValueChange = { items = it }, label = { Text("Items Summary") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Net Amount (AED) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Include 5% Input VAT")
                        Switch(checked = includeVat, onCheckedChange = { includeVat = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRecordSupplierPurchase(supplier, invNo, items, amount.toDoubleOrNull() ?: 0.0, includeVat)
                    showSupplierDialog = false
                }) { Text("Post Payable") }
            },
            dismissButton = { TextButton(onClick = { showSupplierDialog = false }) { Text("Cancel") } }
        )
    }

    // Journal Reversal Dialog
    reverseTarget?.let { jrn ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reverseTarget = null },
            title = { Text("Reverse Journal ${jrn.journalNumber}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Posts an opposite balanced reversal journal while preserving the original entry permanently for audit integrity.", fontSize = 12.sp)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Audit Reason *") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReverseJournal(jrn.id, reason)
                    reverseTarget = null
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))) { Text("Post Reversal") }
            },
            dismissButton = { TextButton(onClick = { reverseTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun EnterpriseReportsAndAuditPanel(
    role: UserRole,
    preset: EnterpriseReportPreset,
    dateRange: Pair<String, String>,
    auditLogs: List<EnterpriseAuditLogEntity>,
    onSelectPreset: (EnterpriseReportPreset) -> Unit,
    onExportReport: (reportKey: String, asExcel: Boolean) -> Unit
) {
    val canViewAudit = role == UserRole.ADMIN || role == UserRole.OWNER_VIEW
    val reportSpecs = listOf(
        Triple("SALES_VAT", "Sales & UAE VAT 5% Report", "All tax invoices, credit notes, VAT breakdown, and payment status."),
        Triple("PROFIT_LOSS", "Profit & Loss + UAE VAT Return", "Revenue, purchases, operating expenses, net profit, and net UAE VAT payable."),
        Triple("TRIAL_BALANCE", "Double-Entry Trial Balance", "All 11 general ledger accounts with debit, credit, and balanced verification."),
        Triple("ORDERS_DELIVERY", "Orders & Fleet Delivery Report", "Customer order fulfillment, assigned drivers, and cylinder counts."),
        Triple("AUDIT_LOG", "Immutable Security & Financial Audit", "Tamper-resistant chronological actor, role, and before/after record history.")
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Date Range Filter Presets
        Text("Report Period: ${dateRange.first} to ${dateRange.second}", fontWeight = FontWeight.Bold, color = AccNavy, fontSize = 13.sp)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EnterpriseReportPreset.entries.filter { it != EnterpriseReportPreset.CUSTOM }.forEach { p ->
                FilterChip(
                    selected = preset == p,
                    onClick = { onSelectPreset(p) },
                    label = { Text(p.label, fontSize = 11.sp) }
                )
            }
        }

        // Exportable Business Reports Hub
        reportSpecs.forEach { (key, title, desc) ->
            if (key == "AUDIT_LOG" && !canViewAudit) return@forEach
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AccBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = AccBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(title, fontWeight = FontWeight.Bold, color = AccNavy, fontSize = 14.sp)
                    }
                    Text(desc, fontSize = 12.sp, color = Color(0xFF475569))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExportReport(key, false) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccNavy),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("export_pdf_$key")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export PDF", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { onExportReport(key, true) },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("export_xlsx_$key")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Excel", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Security & Immutable Audit Center
        if (canViewAudit) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFBBF7D0), RoundedCornerShape(14.dp))
                    .testTag("enterprise_audit_center_banner")
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = AccEmerald)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Tamper-Resistant Enterprise Audit Center", fontWeight = FontWeight.Bold, color = AccNavy, fontSize = 13.sp)
                        Text("Append-only financial & security logs. Neither Admin nor Staff can alter or delete audit history.", fontSize = 11.sp, color = Color(0xFF166534))
                    }
                }
            }

            auditLogs.take(20).forEach { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().border(1.dp, AccBorder, RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${log.actionType} (${log.recordId})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AccNavy)
                            Text("${log.actorName} [${log.actorRole}]", fontSize = 11.sp, color = AccBlue, fontWeight = FontWeight.SemiBold)
                        }
                        if (log.newValue.isNotBlank()) Text("Details: ${log.newValue}", fontSize = 11.sp, color = Color(0xFF334155))
                        if (log.reason.isNotBlank()) Text("Reason: ${log.reason}", fontSize = 11.sp, color = AccOrange)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AccBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AccEmerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, fontWeight = FontWeight.Bold, color = AccNavy, fontSize = 14.sp)
            }
            Text(subtitle, fontSize = 11.sp, color = Color(0xFF64748B))
            Spacer(Modifier.size(4.dp))
            content()
        }
    }
}

@Composable
private fun StatementLine(label: String, amountAed: Double, valueColor: Color, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = AccNavy)
        Text(
            "AED ${String.format(Locale.US, "%.2f", amountAed)}",
            fontSize = 12.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
