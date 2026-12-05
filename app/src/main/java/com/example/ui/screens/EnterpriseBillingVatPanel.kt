package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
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
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.EnterpriseInvoiceEntity
import com.example.data.local.EnterprisePaymentEntity
import com.example.data.local.ProductEntity
import com.example.data.local.VatConfigEntity
import com.example.data.model.UserRole
import com.example.data.repository.OrderItemDraft
import com.example.data.repository.UaeVatCalculator
import com.example.data.repository.UaeVatMode
import java.util.Locale

private val BillNavy = Color(0xFF0A1D4A)
private val BillBlue = Color(0xFF1D4ED8)
private val BillEmerald = Color(0xFF047857)
private val BillOrange = Color(0xFFEA580C)
private val BillBorder = Color(0xFFE2E8F0)

@Composable
fun EnterpriseBillingVatPanel(
    role: UserRole,
    vatConfig: VatConfigEntity,
    customers: List<CustomerProfileEntity>,
    products: List<ProductEntity>,
    invoices: List<EnterpriseInvoiceEntity>,
    payments: List<EnterprisePaymentEntity>,
    onUpdateVatConfig: (VatConfigEntity) -> Unit,
    onCreateInvoice: (customerId: Long, items: List<OrderItemDraft>, invoiceType: String, discount: Double, delivery: Double, taxMode: UaeVatMode, notes: String) -> Unit,
    onRecordPayment: (invoiceId: Long, amount: Double, method: String, notes: String) -> Unit,
    onIssueCreditNote: (invoiceId: Long, reason: String) -> Unit,
    onShareInvoicePdf: (EnterpriseInvoiceEntity) -> Unit
) {
    val isAdmin = role == UserRole.ADMIN
    val isReadOnly = role == UserRole.OWNER_VIEW

    // Live Interactive UAE VAT 5% Calculator state
    var calcAmount by remember { mutableStateOf("200") }
    var calcDiscount by remember { mutableStateOf("0") }
    var calcDelivery by remember { mutableStateOf("10") }
    var calcMode by remember { mutableStateOf(UaeVatMode.EXCLUSIVE) }
    var calcDeliveryTaxable by remember { mutableStateOf(vatConfig.deliveryChargeTaxable) }

    val breakdown = remember(calcAmount, calcDiscount, calcDelivery, calcMode, calcDeliveryTaxable, vatConfig.defaultVatRatePercent) {
        UaeVatCalculator.calculate(
            subtotalAed = calcAmount.toDoubleOrNull() ?: 0.0,
            discountAed = calcDiscount.toDoubleOrNull() ?: 0.0,
            deliveryChargeAed = calcDelivery.toDoubleOrNull() ?: 0.0,
            vatRatePercent = vatConfig.defaultVatRatePercent,
            mode = calcMode,
            deliveryChargeTaxable = calcDeliveryTaxable
        )
    }

    var showCreateInvoiceDialog by remember { mutableStateOf(false) }
    var showVatConfigDialog by remember { mutableStateOf(false) }
    var paymentTargetInvoice by remember { mutableStateOf<EnterpriseInvoiceEntity?>(null) }
    var creditNoteTarget by remember { mutableStateOf<EnterpriseInvoiceEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Top Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isReadOnly) {
                Button(
                    onClick = { showCreateInvoiceDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = BillBlue),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("enterprise_new_invoice_btn")
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New UAE VAT Invoice", fontWeight = FontWeight.SemiBold)
                }
            }
            if (isAdmin) {
                OutlinedButton(
                    onClick = { showVatConfigDialog = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("enterprise_vat_settings_btn")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "VAT Settings", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("TRN / VAT")
                }
            }
        }

        // UAE VAT 5% Calculator Card (Existing Normal & Billing Calculators Untouched)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BillBorder, RoundedCornerShape(16.dp))
                .testTag("enterprise_uae_vat_calculator_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Calculate, contentDescription = null, tint = BillBlue, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "UAE VAT ${String.format(Locale.US, "%.1f", vatConfig.defaultVatRatePercent)}% Precision Calculator (AED)",
                        fontWeight = FontWeight.Bold,
                        color = BillNavy,
                        fontSize = 14.sp
                    )
                }
                Text("Company TRN: ${vatConfig.companyTrn} • Rounding: BigDecimal HALF_UP", fontSize = 11.sp, color = Color(0xFF64748B))

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UaeVatMode.entries.forEach { m ->
                        FilterChip(selected = calcMode == m, onClick = { calcMode = m }, label = { Text(m.name.replace('_', ' '), fontSize = 11.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = calcAmount, onValueChange = { calcAmount = it }, label = { Text("Amount AED") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = calcDiscount, onValueChange = { calcDiscount = it }, label = { Text("Discount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = calcDelivery, onValueChange = { calcDelivery = it }, label = { Text("Delivery") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Apply VAT to Delivery Charge", fontSize = 12.sp, color = Color(0xFF334155))
                    Switch(checked = calcDeliveryTaxable, onCheckedChange = { calcDeliveryTaxable = it })
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF0F9FF))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Taxable Base: AED ${breakdown.taxableAmountAed}  •  VAT (${breakdown.vatRatePercent}%): AED ${breakdown.vatAmountAed}", fontSize = 12.sp, color = BillNavy)
                        Text("Grand Total: AED ${breakdown.grandTotalAed}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = BillBlue)
                    }
                }
            }
        }

        // Card Payment Coming Soon Notice (Explicitly honest — never simulated!)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BillBorder, RoundedCornerShape(12.dp))
                .testTag("enterprise_card_coming_soon_banner")
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CreditCard, contentDescription = null, tint = Color(0xFF64748B))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Accepted Payments: Cash • Bank Transfer • Customer Credit", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = BillNavy)
                    Text("Card / Online Gateway Payment — Coming Soon (no simulated charges)", fontSize = 11.sp, color = Color(0xFF64748B))
                }
            }
        }

        // Invoices List
        Text("UAE Tax Invoices & Credit Notes (${invoices.size})", fontWeight = FontWeight.Bold, color = BillNavy, fontSize = 14.sp)
        if (invoices.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().border(1.dp, BillBorder, RoundedCornerShape(14.dp))) {
                Text("No invoices issued yet. Issue a Cash or Credit UAE VAT invoice above.", modifier = Modifier.padding(16.dp), fontSize = 13.sp, color = Color(0xFF475569))
            }
        } else {
            invoices.forEach { inv ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BillBorder, RoundedCornerShape(14.dp))
                        .testTag("enterprise_invoice_card_${inv.invoiceNumber}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${inv.invoiceNumber} (${inv.invoiceType})", fontWeight = FontWeight.Bold, color = BillNavy, fontSize = 14.sp)
                            Text(
                                inv.paymentStatus,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = when (inv.paymentStatus) {
                                    "PAID" -> BillEmerald
                                    "PARTIAL" -> BillOrange
                                    "REFUNDED", "CANCELLED" -> Color(0xFFB91C1C)
                                    else -> BillBlue
                                }
                            )
                        }
                        Text("${inv.customerName} • Date: ${inv.invoiceDate} • VAT (${String.format(Locale.US, "%.1f", inv.vatRatePercent)}%): AED ${String.format(Locale.US, "%.2f", inv.vatAmountAed)}", fontSize = 12.sp, color = Color(0xFF334155))
                        Text(
                            "Total: AED ${String.format(Locale.US, "%.2f", inv.grandTotalAed)} | Paid: AED ${String.format(Locale.US, "%.2f", inv.paidAmountAed)} | Due: AED ${String.format(Locale.US, "%.2f", inv.balanceDueAed)}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = BillNavy
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onShareInvoicePdf(inv) }) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share PDF", fontSize = 12.sp)
                            }
                            if (!isReadOnly && inv.balanceDueAed > 0.0 && inv.invoiceType != "CREDIT_NOTE" && inv.paymentStatus != "REFUNDED") {
                                Button(
                                    onClick = { paymentTargetInvoice = inv },
                                    colors = ButtonDefaults.buttonColors(containerColor = BillEmerald)
                                ) { Text("Record Payment", fontSize = 12.sp) }
                            }
                            if (isAdmin && inv.invoiceType != "CREDIT_NOTE" && inv.paymentStatus != "REFUNDED") {
                                TextButton(onClick = { creditNoteTarget = inv }) {
                                    Text("Credit Note / Refund", color = Color(0xFFB91C1C), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (payments.isNotEmpty()) {
            Text("Recent Posted Payments (${payments.size})", fontWeight = FontWeight.Bold, color = BillNavy, fontSize = 14.sp)
            payments.take(6).forEach { pay ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)), modifier = Modifier.fillMaxWidth().border(1.dp, BillBorder, RoundedCornerShape(12.dp))) {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("${pay.customerName} • ${pay.invoiceNumber}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = BillNavy)
                            Text("${pay.method} • By ${pay.recordedBy} • ${pay.businessDate}", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                        Text(
                            (if (pay.isRefund) "-AED " else "+AED ") + String.format(Locale.US, "%.2f", pay.amountAed),
                            fontWeight = FontWeight.Bold,
                            color = if (pay.isRefund) Color(0xFFB91C1C) else BillEmerald,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    // Create Invoice Dialog
    if (showCreateInvoiceDialog) {
        var selectedCustId by remember { mutableStateOf(customers.firstOrNull()?.id ?: 0L) }
        var selectedProdId by remember { mutableStateOf(products.firstOrNull()?.id ?: 0L) }
        var qtyText by remember { mutableStateOf("2") }
        var priceText by remember { mutableStateOf("85") }
        var deliveryText by remember { mutableStateOf("0") }
        var discountText by remember { mutableStateOf("0") }
        var invoiceType by remember { mutableStateOf("CASH") }
        var taxMode by remember { mutableStateOf(UaeVatMode.EXCLUSIVE) }

        AlertDialog(
            onDismissRequest = { showCreateInvoiceDialog = false },
            title = { Text("Issue UAE Tax Invoice", fontWeight = FontWeight.Bold, color = BillNavy) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (customers.isEmpty()) {
                        Text("Add a customer first in Customers 360.", color = BillOrange)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            customers.take(10).forEach { c ->
                                FilterChip(selected = selectedCustId == c.id, onClick = { selectedCustId = c.id }, label = { Text(c.name, fontSize = 11.sp) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = invoiceType == "CASH", onClick = { invoiceType = "CASH" }, label = { Text("Cash Invoice") })
                            FilterChip(selected = invoiceType == "CREDIT", onClick = { invoiceType = "CREDIT" }, label = { Text("Credit Invoice") })
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            products.take(10).forEach { p ->
                                FilterChip(selected = selectedProdId == p.id, onClick = { selectedProdId = p.id }, label = { Text(p.name, fontSize = 11.sp) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Unit AED") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = deliveryText, onValueChange = { deliveryText = it }, label = { Text("Delivery AED") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            if (isAdmin) {
                                OutlinedTextField(value = discountText, onValueChange = { discountText = it }, label = { Text("Discount AED") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UaeVatMode.entries.forEach { m ->
                                FilterChip(selected = taxMode == m, onClick = { taxMode = m }, label = { Text(m.name, fontSize = 10.sp) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = customers.isNotEmpty() && products.isNotEmpty(),
                    onClick = {
                        val prod = products.firstOrNull { it.id == selectedProdId } ?: products.first()
                        onCreateInvoice(
                            selectedCustId,
                            listOf(OrderItemDraft(prod.id, prod.name, prod.category.name, qtyText.toIntOrNull()?.coerceAtLeast(1) ?: 1, priceText.toDoubleOrNull() ?: 0.0)),
                            invoiceType,
                            if (isAdmin) discountText.toDoubleOrNull() ?: 0.0 else 0.0,
                            deliveryText.toDoubleOrNull() ?: 0.0,
                            taxMode,
                            "${prod.name} x${qtyText}"
                        )
                        showCreateInvoiceDialog = false
                    }
                ) { Text("Issue Invoice") }
            },
            dismissButton = { TextButton(onClick = { showCreateInvoiceDialog = false }) { Text("Cancel") } }
        )
    }

    // Record Payment Dialog (Cash / Bank Transfer / Credit — Card explicitly disabled Coming Soon)
    paymentTargetInvoice?.let { inv ->
        var amountText by remember(inv.id) { mutableStateOf(String.format(Locale.US, "%.2f", inv.balanceDueAed)) }
        var method by remember { mutableStateOf("CASH") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { paymentTargetInvoice = null },
            title = { Text("Collect Payment — ${inv.invoiceNumber}", fontWeight = FontWeight.Bold, color = BillNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Balance Due: AED ${String.format(Locale.US, "%.2f", inv.balanceDueAed)}", fontWeight = FontWeight.SemiBold, color = BillOrange)
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (AED)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = method == "CASH", onClick = { method = "CASH" }, label = { Text("Cash") })
                        FilterChip(selected = method == "BANK_TRANSFER", onClick = { method = "BANK_TRANSFER" }, label = { Text("Bank Transfer") })
                        FilterChip(selected = false, onClick = {}, enabled = false, label = { Text("Card (Coming Soon)") })
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Receipt Reference / Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRecordPayment(inv.id, amountText.toDoubleOrNull() ?: 0.0, method, notes)
                    paymentTargetInvoice = null
                }) { Text("Post Payment") }
            },
            dismissButton = { TextButton(onClick = { paymentTargetInvoice = null }) { Text("Cancel") } }
        )
    }

    // Credit Note / Refund Dialog
    creditNoteTarget?.let { inv ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creditNoteTarget = null },
            title = { Text("Issue Credit Note — ${inv.invoiceNumber}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This issues a UAE Tax Credit Note and posts a balanced double-entry reversal journal (never deleting historical records).", fontSize = 12.sp)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Refund / Credit Note Reason *") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onIssueCreditNote(inv.id, reason)
                        creditNoteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
                ) { Text("Issue Credit Note") }
            },
            dismissButton = { TextButton(onClick = { creditNoteTarget = null }) { Text("Cancel") } }
        )
    }

    // UAE VAT & TRN Config Dialog
    if (showVatConfigDialog && isAdmin) {
        var trn by remember { mutableStateOf(vatConfig.companyTrn) }
        var rate by remember { mutableStateOf(vatConfig.defaultVatRatePercent.toString()) }
        var prefix by remember { mutableStateOf(vatConfig.invoicePrefix) }
        var deliveryTax by remember { mutableStateOf(vatConfig.deliveryChargeTaxable) }

        AlertDialog(
            onDismissRequest = { showVatConfigDialog = false },
            title = { Text("UAE VAT & Company TRN Settings", fontWeight = FontWeight.Bold, color = BillNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = trn, onValueChange = { trn = it }, label = { Text("UAE Company TRN") }, singleLine = true)
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Default VAT Rate (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Invoice Prefix") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Delivery Charge Taxable")
                        Switch(checked = deliveryTax, onCheckedChange = { deliveryTax = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateVatConfig(
                        vatConfig.copy(
                            companyTrn = trn.trim(),
                            defaultVatRatePercent = rate.toDoubleOrNull() ?: 5.0,
                            invoicePrefix = prefix.trim().ifBlank { "CA-INV" },
                            deliveryChargeTaxable = deliveryTax
                        )
                    )
                    showVatConfigDialog = false
                }) { Text("Save Settings") }
            },
            dismissButton = { TextButton(onClick = { showVatConfigDialog = false }) { Text("Cancel") } }
        )
    }
}
