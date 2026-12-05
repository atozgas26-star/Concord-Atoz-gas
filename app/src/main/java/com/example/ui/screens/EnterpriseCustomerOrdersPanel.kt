package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomerNotificationLogEntity
import com.example.data.local.CustomerOrderEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.LoyaltyReferralConfigEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.data.repository.Customer360Snapshot
import com.example.data.repository.Enterprise4Coordinator
import com.example.data.repository.OrderItemDraft
import com.example.data.repository.UaeVatMode
import java.util.Locale

private val NavyPrimary = Color(0xFF0A1D4A)
private val RoyalBlue = Color(0xFF1D4ED8)
private val ElectricCyan = Color(0xFF0284C7)
private val MetallicOrange = Color(0xFFEA580C)
private val EmeraldOk = Color(0xFF047857)
private val SoftSurface = Color(0xFFF8FAFC)
private val SlateBorder = Color(0xFFE2E8F0)

@Composable
fun EnterpriseCustomersPanel(
    role: UserRole,
    customers: List<CustomerProfileEntity>,
    selected360: Customer360Snapshot?,
    loyaltyConfig: LoyaltyReferralConfigEntity,
    notificationLogs: List<CustomerNotificationLogEntity>,
    onSelectCustomer360: (Long?) -> Unit,
    onCreateCustomer: (name: String, mobile: String, whatsapp: String, address: String, category: String, area: String, creditLimit: Double, trn: String, refCode: String) -> Unit,
    onUpdateCreditLimit: (customerId: Long, newLimit: Double, reason: String) -> Unit,
    onRecordFeedback: (customerId: Long, type: String, rating: Int, msg: String) -> Unit,
    onQueueNotification: (customerId: Long, eventCode: String, langCode: String) -> Unit,
    onUpdateLoyaltyConfig: (LoyaltyReferralConfigEntity) -> Unit
) {
    val context = LocalContext.current
    val isAdmin = role == UserRole.ADMIN
    val isReadOnly = role == UserRole.OWNER_VIEW
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showLoyaltyDialog by remember { mutableStateOf(false) }

    val filtered = remember(customers, searchQuery, categoryFilter) {
        customers.filter { c ->
            val matchCat = categoryFilter == "ALL" || c.category == categoryFilter
            val q = searchQuery.trim().lowercase(Locale.US)
            val matchQ = q.isEmpty() ||
                c.name.lowercase(Locale.US).contains(q) ||
                c.mobileNumber.contains(q) ||
                c.customerCode.lowercase(Locale.US).contains(q) ||
                c.deliveryArea.lowercase(Locale.US).contains(q)
            matchCat && matchQ
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isReadOnly) {
                Button(
                    onClick = { showAddCustomerDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("enterprise_add_customer_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Customer", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Customer", fontWeight = FontWeight.SemiBold)
                }
            }
            if (isAdmin) {
                OutlinedButton(
                    onClick = { showLoyaltyDialog = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("enterprise_loyalty_config_btn")
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = "Loyalty Config", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Loyalty")
                }
            }
        }

        // Search & Category Chips
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search customers by name, mobile, code, area") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("enterprise_customer_search")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (listOf("ALL") + Enterprise4Coordinator.CUSTOMER_CATEGORIES).forEach { cat ->
                FilterChip(
                    selected = categoryFilter == cat,
                    onClick = { categoryFilter = cat },
                    label = { Text(cat.replace('_', ' '), fontSize = 12.sp) }
                )
            }
        }

        // Loyalty Summary Strip
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFFED7AA), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("C&A GAS Loyalty & Referral Program", fontWeight = FontWeight.Bold, color = NavyPrimary, fontSize = 13.sp)
                    Text(
                        "Referrer: AED ${String.format(Locale.US, "%.0f", loyaltyConfig.referrerRewardAed)} • New Customer: AED ${String.format(Locale.US, "%.0f", loyaltyConfig.newCustomerRewardAed)} • Min Order: AED ${String.format(Locale.US, "%.0f", loyaltyConfig.minimumOrderAmountAed)}",
                        fontSize = 11.sp,
                        color = Color(0xFF9A3412)
                    )
                }
                Text(
                    if (loyaltyConfig.programEnabled) "ACTIVE" else "PAUSED",
                    color = if (loyaltyConfig.programEnabled) EmeraldOk else Color.Gray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        // Customers List
        if (filtered.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            ) {
                Text(
                    "No customers found. Tap 'New Customer' to create a 360° UAE customer profile.",
                    modifier = Modifier.padding(16.dp),
                    color = Color(0xFF475569),
                    fontSize = 13.sp
                )
            }
        } else {
            filtered.forEach { customer ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                        .clickable { onSelectCustomer360(customer.id) }
                        .testTag("enterprise_customer_card_${customer.customerCode}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFEFF6FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(customer.name, fontWeight = FontWeight.Bold, color = NavyPrimary, fontSize = 15.sp)
                                    Text("${customer.customerCode} • ${customer.mobileNumber} • ${customer.deliveryArea}", fontSize = 12.sp, color = Color(0xFF64748B))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFE0F2FE))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(customer.category, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElectricCyan)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Balance: AED ${String.format(Locale.US, "%.2f", customer.outstandingBalanceAed)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (customer.outstandingBalanceAed > 0.0) MetallicOrange else EmeraldOk
                            )
                            Text(
                                "Limit: AED ${String.format(Locale.US, "%.0f", customer.creditLimitAed)} • Cashback: AED ${String.format(Locale.US, "%.2f", customer.cashbackBalanceAed)}",
                                fontSize = 11.sp,
                                color = Color(0xFF475569)
                            )
                        }
                        Text("Ref Code: ${customer.referralCode} • Points: ${customer.loyaltyPoints} • Tap for 360° Profile", fontSize = 11.sp, color = RoyalBlue)
                    }
                }
            }
        }

        // Recent Localized Notification Templates Sent
        if (notificationLogs.isNotEmpty()) {
            Text("Recent Customer Alerts (6 Languages)", fontWeight = FontWeight.Bold, color = NavyPrimary, fontSize = 14.sp)
            notificationLogs.take(4).forEach { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SoftSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${log.customerName} • ${log.eventCode} [${log.languageCode.uppercase(Locale.US)}]", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = NavyPrimary)
                        Text(log.renderedMessage, fontSize = 12.sp, color = Color(0xFF334155))
                    }
                }
            }
        }
    }

    // Customer 360° Detail Dialog
    selected360?.let { snap ->
        var newLimitText by remember(snap.customer.id) { mutableStateOf(String.format(Locale.US, "%.0f", snap.creditLimitAed)) }
        var feedbackText by remember { mutableStateOf("") }
        var feedbackType by remember { mutableStateOf("FEEDBACK") }
        var selectedLang by remember { mutableStateOf("en") }

        AlertDialog(
            onDismissRequest = { onSelectCustomer360(null) },
            title = { Text("Customer 360° — ${snap.customer.name}", fontWeight = FontWeight.Bold, color = NavyPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${snap.customer.customerCode} • ${snap.customer.category} • ${snap.customer.status}", fontSize = 12.sp, color = RoyalBlue, fontWeight = FontWeight.SemiBold)
                    Text("Mobile: ${snap.customer.mobileNumber} | Area: ${snap.customer.deliveryArea}", fontSize = 12.sp)
                    if (snap.customer.address.isNotBlank()) Text("Address: ${snap.customer.address}", fontSize = 12.sp)
                    if (snap.customer.latitude != null && snap.customer.longitude != null) {
                        OutlinedButton(onClick = {
                            val uri = Uri.parse("geo:${snap.customer.latitude},${snap.customer.longitude}?q=${snap.customer.latitude},${snap.customer.longitude}(${Uri.encode(snap.customer.name)})")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }) {
                            Icon(Icons.Filled.LocationOn, contentDescription = "Open Maps", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open in Google Maps")
                        }
                    }

                    HorizontalDivider()
                    Text("Financial Summary (AED)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                    Text("Invoiced: AED ${String.format(Locale.US, "%.2f", snap.totalInvoicedAed)} | Paid: AED ${String.format(Locale.US, "%.2f", snap.totalPaidAed)}", fontSize = 12.sp)
                    Text("Outstanding: AED ${String.format(Locale.US, "%.2f", snap.outstandingBalanceAed)} | Available Credit: AED ${String.format(Locale.US, "%.2f", snap.availableCreditAed)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MetallicOrange)

                    HorizontalDivider()
                    Text("Separate Gas Brand Empty Balances", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Arab Gas Empty Pending: ${snap.arabGasPendingEmpty}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RoyalBlue)
                        Text("Emirates Gas Empty: ${snap.emiratesGasPendingEmpty}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = EmeraldOk)
                    }
                    Text("Orders: ${snap.totalOrders} (${snap.deliveredOrders} delivered) • Loyalty: ${snap.customer.loyaltyPoints} pts • Cashback: AED ${String.format(Locale.US, "%.2f", snap.customer.cashbackBalanceAed)}", fontSize = 12.sp)

                    if (isAdmin) {
                        HorizontalDivider()
                        Text("Admin Credit Limit Control", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newLimitText,
                                onValueChange = { newLimitText = it },
                                label = { Text("Limit AED") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                newLimitText.toDoubleOrNull()?.let { lim ->
                                    onUpdateCreditLimit(snap.customer.id, lim, "Admin 360 update")
                                }
                            }) { Text("Save") }
                        }
                    }

                    if (!isReadOnly) {
                        HorizontalDivider()
                        Text("Send 6-Language Customer Alert", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("en" to "EN", "ar" to "AR", "ml" to "ML", "ta" to "TA", "hi" to "HI", "ps" to "PS").forEach { (code, lbl) ->
                                FilterChip(selected = selectedLang == code, onClick = { selectedLang = code }, label = { Text(lbl, fontSize = 11.sp) })
                            }
                        }
                        OutlinedButton(onClick = { onQueueNotification(snap.customer.id, "PAYMENT_REMINDER", selectedLang) }) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Prepare Balance Reminder ($selectedLang)")
                        }

                        HorizontalDivider()
                        Text("Log Complaint / Feedback (${snap.complaintsCount} complaints)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = feedbackType == "FEEDBACK", onClick = { feedbackType = "FEEDBACK" }, label = { Text("Feedback") })
                            FilterChip(selected = feedbackType == "COMPLAINT", onClick = { feedbackType = "COMPLAINT" }, label = { Text("Complaint") })
                        }
                        OutlinedTextField(
                            value = feedbackText,
                            onValueChange = { feedbackText = it },
                            label = { Text("Details") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = {
                            if (feedbackText.isNotBlank()) {
                                onRecordFeedback(snap.customer.id, feedbackType, 5, feedbackText)
                                feedbackText = ""
                            }
                        }) { Text("Save $feedbackType") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onSelectCustomer360(null) }) { Text("Close") }
            }
        )
    }

    // Add Customer Dialog
    if (showAddCustomerDialog) {
        var name by remember { mutableStateOf("") }
        var mobile by remember { mutableStateOf("+971") }
        var address by remember { mutableStateOf("") }
        var area by remember { mutableStateOf("Umm Al Quwain") }
        var category by remember { mutableStateOf("RESIDENTIAL") }
        var creditLimit by remember { mutableStateOf("0") }
        var trn by remember { mutableStateOf("") }
        var refCode by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddCustomerDialog = false },
            title = { Text("Add Customer Profile", fontWeight = FontWeight.Bold, color = NavyPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("cust_name_input"))
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile / WhatsApp *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("cust_mobile_input"))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Delivery Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Delivery Area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Enterprise4Coordinator.CUSTOMER_CATEGORIES.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = 11.sp) })
                        }
                    }
                    if (isAdmin) {
                        OutlinedTextField(
                            value = creditLimit,
                            onValueChange = { creditLimit = it },
                            label = { Text("Credit Limit (AED)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(value = trn, onValueChange = { trn = it }, label = { Text("Customer UAE TRN (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = refCode, onValueChange = { refCode = it }, label = { Text("Referral Code Used (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateCustomer(name, mobile, mobile, address, category, area, creditLimit.toDoubleOrNull() ?: 0.0, trn, refCode)
                        showAddCustomerDialog = false
                    },
                    modifier = Modifier.testTag("cust_save_btn")
                ) { Text("Save Customer") }
            },
            dismissButton = { TextButton(onClick = { showAddCustomerDialog = false }) { Text("Cancel") } }
        )
    }

    // Loyalty Config Dialog (Admin)
    if (showLoyaltyDialog && isAdmin) {
        var enabled by remember { mutableStateOf(loyaltyConfig.programEnabled) }
        var refReward by remember { mutableStateOf(loyaltyConfig.referrerRewardAed.toString()) }
        var newReward by remember { mutableStateOf(loyaltyConfig.newCustomerRewardAed.toString()) }
        var minOrder by remember { mutableStateOf(loyaltyConfig.minimumOrderAmountAed.toString()) }

        AlertDialog(
            onDismissRequest = { showLoyaltyDialog = false },
            title = { Text("Loyalty & Referral Rules (AED)", fontWeight = FontWeight.Bold, color = NavyPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Program Active")
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    OutlinedTextField(value = refReward, onValueChange = { refReward = it }, label = { Text("Referrer Reward (AED)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = newReward, onValueChange = { newReward = it }, label = { Text("New Customer Reward (AED)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = minOrder, onValueChange = { minOrder = it }, label = { Text("Min Order Amount (AED)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateLoyaltyConfig(
                        loyaltyConfig.copy(
                            programEnabled = enabled,
                            referrerRewardAed = refReward.toDoubleOrNull() ?: 10.0,
                            newCustomerRewardAed = newReward.toDoubleOrNull() ?: 5.0,
                            minimumOrderAmountAed = minOrder.toDoubleOrNull() ?: 50.0
                        )
                    )
                    showLoyaltyDialog = false
                }) { Text("Save Rules") }
            },
            dismissButton = { TextButton(onClick = { showLoyaltyDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun EnterpriseOrdersPanel(
    role: UserRole,
    customers: List<CustomerProfileEntity>,
    products: List<ProductEntity>,
    staffUsers: List<UserAccountEntity>,
    vehicles: List<VehicleEntity>,
    orders: List<CustomerOrderEntity>,
    onCreateOrder: (customerId: Long, items: List<OrderItemDraft>, discount: Double, delivery: Double, urgent: Boolean, scheduledDate: String, instructions: String, mode: UaeVatMode) -> Unit,
    onRepeatOrder: (Long) -> Unit,
    onUpdateOrderStatus: (orderId: Long, status: String, staffId: Long, staffName: String, vehId: Long, vehName: String, reason: String) -> Unit,
    onConvertOrderToInvoice: (CustomerOrderEntity) -> Unit
) {
    val isReadOnly = role == UserRole.OWNER_VIEW
    val isAdmin = role == UserRole.ADMIN
    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateOrderDialog by remember { mutableStateOf(false) }
    var cancelOrderTarget by remember { mutableStateOf<CustomerOrderEntity?>(null) }

    val filteredOrders = remember(orders, statusFilter) {
        if (statusFilter == "ALL") orders else orders.filter { it.status == statusFilter }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!isReadOnly) {
            Button(
                onClick = { showCreateOrderDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("enterprise_create_order_btn")
            ) {
                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create New Customer Order (UAE VAT 5%)", fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (listOf("ALL") + Enterprise4Coordinator.ORDER_STATUSES).forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(st.replace('_', ' '), fontSize = 11.sp) }
                )
            }
        }

        if (filteredOrders.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            ) {
                Text(
                    "No orders in this status. Creating an order calculates UAE VAT and integrates with Smart Fleet without altering stock until actual delivery.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
            }
        } else {
            filteredOrders.forEach { order ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                        .testTag("enterprise_order_card_${order.orderNumber}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${order.orderNumber} • ${order.customerName}" + if (order.isUrgent) " [URGENT]" else "",
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                order.status.replace('_', ' '),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (order.status) {
                                    "DELIVERED" -> EmeraldOk
                                    "CANCELLED", "FAILED_DELIVERY" -> Color(0xFFB91C1C)
                                    else -> RoyalBlue
                                }
                            )
                        }
                        Text("${order.itemsSummary} (${order.totalCylinders} cyl)", fontSize = 12.sp, color = Color(0xFF334155))
                        Text(
                            "Total: AED ${String.format(Locale.US, "%.2f", order.grandTotalAed)} (VAT: AED ${String.format(Locale.US, "%.2f", order.vatAmountAed)}) • Date: ${order.scheduledDeliveryDate}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyPrimary
                        )
                        if (order.assignedStaffName.isNotBlank()) {
                            Text("Fleet Dispatch: ${order.assignedStaffName} (${order.vehicleName})", fontSize = 11.sp, color = ElectricCyan)
                        }
                        if (order.linkedInvoiceNumber.isNotBlank()) {
                            Text("Tax Invoice: ${order.linkedInvoiceNumber}", fontSize = 11.sp, color = EmeraldOk, fontWeight = FontWeight.SemiBold)
                        }

                        if (!isReadOnly && order.status != "CANCELLED") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val nextStep = when (order.status) {
                                    "NEW_ORDER" -> "CONFIRMED"
                                    "CONFIRMED" -> "ASSIGNED"
                                    "ASSIGNED" -> "OUT_FOR_DELIVERY"
                                    "PREPARING" -> "OUT_FOR_DELIVERY"
                                    "OUT_FOR_DELIVERY" -> "DELIVERED"
                                    else -> null
                                }
                                if (nextStep != null) {
                                    val firstStaff = staffUsers.firstOrNull { it.role == UserRole.STAFF && it.isActive }
                                    val firstVeh = vehicles.firstOrNull { it.staffUserId == firstStaff?.id } ?: vehicles.firstOrNull()
                                    Button(
                                        onClick = {
                                            onUpdateOrderStatus(
                                                order.id,
                                                nextStep,
                                                firstStaff?.id ?: 0L,
                                                firstStaff?.displayName.orEmpty(),
                                                firstVeh?.id ?: 0L,
                                                firstVeh?.name.orEmpty(),
                                                ""
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
                                        modifier = Modifier.heightIn(min = 42.dp)
                                    ) { Text("Mark ${nextStep.replace('_', ' ')}", fontSize = 12.sp) }
                                }
                                if (order.linkedInvoiceNumber.isBlank()) {
                                    OutlinedButton(onClick = { onConvertOrderToInvoice(order) }) {
                                        Text("Issue VAT Invoice", fontSize = 12.sp)
                                    }
                                }
                                OutlinedButton(onClick = { onRepeatOrder(order.id) }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Repeat", fontSize = 12.sp)
                                }
                                if (order.status != "DELIVERED") {
                                    TextButton(onClick = { cancelOrderTarget = order }) {
                                        Text("Cancel", color = Color(0xFFB91C1C), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateOrderDialog) {
        var selectedCustId by remember { mutableStateOf(customers.firstOrNull()?.id ?: 0L) }
        var selectedProdId by remember { mutableStateOf(products.firstOrNull()?.id ?: 0L) }
        var qtyText by remember { mutableStateOf("2") }
        var unitPriceText by remember { mutableStateOf("85") }
        var deliveryText by remember { mutableStateOf("10") }
        var discountText by remember { mutableStateOf("0") }
        var isUrgent by remember { mutableStateOf(false) }
        var taxMode by remember { mutableStateOf(UaeVatMode.EXCLUSIVE) }

        AlertDialog(
            onDismissRequest = { showCreateOrderDialog = false },
            title = { Text("New Customer Order", fontWeight = FontWeight.Bold, color = NavyPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (customers.isEmpty()) {
                        Text("Create a customer first in the Customers 360 tab.", color = MetallicOrange)
                    } else {
                        Text("Select Customer:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            customers.take(10).forEach { c ->
                                FilterChip(selected = selectedCustId == c.id, onClick = { selectedCustId = c.id }, label = { Text(c.name, fontSize = 11.sp) })
                            }
                        }
                        Text("Select Product:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            products.take(10).forEach { p ->
                                FilterChip(selected = selectedProdId == p.id, onClick = { selectedProdId = p.id }, label = { Text(p.name, fontSize = 11.sp) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = unitPriceText, onValueChange = { unitPriceText = it }, label = { Text("Unit AED") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Urgent Delivery Request", fontSize = 13.sp)
                            Switch(checked = isUrgent, onCheckedChange = { isUrgent = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = customers.isNotEmpty() && products.isNotEmpty(),
                    onClick = {
                        val prod = products.firstOrNull { it.id == selectedProdId } ?: products.first()
                        val qty = qtyText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val price = unitPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        onCreateOrder(
                            selectedCustId,
                            listOf(OrderItemDraft(prod.id, prod.name, prod.category.name, qty, price)),
                            if (isAdmin) discountText.toDoubleOrNull() ?: 0.0 else 0.0,
                            deliveryText.toDoubleOrNull() ?: 0.0,
                            isUrgent,
                            Enterprise4Coordinator.todayIsoDate(),
                            "",
                            taxMode
                        )
                        showCreateOrderDialog = false
                    }
                ) { Text("Create Order") }
            },
            dismissButton = { TextButton(onClick = { showCreateOrderDialog = false }) { Text("Cancel") } }
        )
    }

    cancelOrderTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { cancelOrderTarget = null },
            title = { Text("Cancel Order ${target.orderNumber}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Cancellation Reason (Required for Audit)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateOrderStatus(target.id, "CANCELLED", 0L, "", 0L, "", reason)
                        cancelOrderTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
                ) { Text("Confirm Cancel") }
            },
            dismissButton = { TextButton(onClick = { cancelOrderTarget = null }) { Text("Keep Order") } }
        )
    }
}
