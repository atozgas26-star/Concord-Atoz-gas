package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomerMergeAuditEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.data.repository.CustomerCreateResult
import com.example.data.repository.CustomerMasterCoordinator
import com.example.data.repository.CustomerMasterProfileSnapshot
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.launch

/**
 * **C&A GAS – ONE CUSTOMER MASTER MANAGEMENT SCREEN (v11.0.0)**
 *
 * Shared permanent Customer Database for Admin, Staff, and Read-Only Owner/Supervisor:
 *  - Feature A: Create New Customer (auto-generated unique `CA-CUST-xxxx` ID + duplicate warning)
 *  - Feature B: Instant search by Name, Mobile, or Customer ID + Recently Used strip
 *  - Feature C: Touch any customer name -> opens full Customer Profile (Balance, Last Delivery,
 *               Exchanges, Pending Empties, Permanent Transaction History)
 *  - Feature D & E: Start Next Delivery / First-Time Delivery directly in Smart QR Scan
 *  - Admin Duplicate Resolution: Non-destructive merge re-linking ALL history with audit log
 */
@Composable
fun CustomerMasterScreen(
    currentUser: UserAccountEntity,
    customers: List<CustomerProfileEntity>,
    mergeAudits: List<CustomerMergeAuditEntity> = emptyList(),
    startInCreateMode: Boolean = false,
    onCreateCustomer: suspend (
        name: String,
        mobile: String,
        address: String,
        type: String,
        notes: String,
        adminOverrideDuplicate: Boolean
    ) -> CustomerCreateResult,
    onLoadProfileSnapshot: suspend (customerId: Long) -> CustomerMasterProfileSnapshot?,
    onMergeDuplicateCustomers: suspend (
        primaryCustomerId: Long,
        duplicateCustomerId: Long,
        reason: String
    ) -> OperationResult,
    onStartSmartQrForCustomer: (CustomerProfileEntity, SmartQrMasterOperation) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()

    val canCreate = CustomerMasterCoordinator.canCreateCustomer(currentUser.role)
    val canMerge = CustomerMasterCoordinator.canMergeDuplicates(currentUser.role)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCreateForm by rememberSaveable { mutableStateOf(startInCreateMode && canCreate) }
    var selectedCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var profileSnapshot by remember { mutableStateOf<CustomerMasterProfileSnapshot?>(null) }

    // Create form fields
    var nameInput by rememberSaveable { mutableStateOf("") }
    var mobileInput by rememberSaveable { mutableStateOf("") }
    var addressInput by rememberSaveable { mutableStateOf("") }
    var typeInput by rememberSaveable { mutableStateOf("RESIDENTIAL") }
    var notesInput by rememberSaveable { mutableStateOf("") }
    var duplicateMatches by remember { mutableStateOf<List<CustomerProfileEntity>>(emptyList()) }

    // Admin merge state
    var showMergePanel by rememberSaveable { mutableStateOf(false) }
    var duplicateToMergeId by rememberSaveable { mutableStateOf<Long?>(null) }
    var mergeReasonInput by rememberSaveable { mutableStateOf("") }

    // Feedback banner
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val filteredCustomers = remember(customers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) customers
        else {
            val digits = CustomerMasterCoordinator.normalizeMobile(q)
            customers.filter { c ->
                c.name.contains(q, ignoreCase = true) ||
                    c.customerCode.contains(q, ignoreCase = true) ||
                    (digits.isNotBlank() && c.normalizedMobile.contains(digits))
            }
        }
    }
    val recentCustomers = remember(customers) {
        customers.filter { it.lastDeliveryAtMs > 0L }.take(6)
    }

    LaunchedEffect(selectedCustomerId, customers) {
        profileSnapshot = selectedCustomerId?.let { onLoadProfileSnapshot(it) }
    }

    fun submitCreate(andStartDelivery: Boolean, adminOverride: Boolean = false) {
        if (isBusy) return
        scope.launch {
            isBusy = true
            try {
                when (
                    val res = onCreateCustomer(
                        nameInput,
                        mobileInput,
                        addressInput,
                        typeInput,
                        notesInput,
                        adminOverride
                    )
                ) {
                    is CustomerCreateResult.Created -> {
                        duplicateMatches = emptyList()
                        statusMessage = res.message
                        statusIsError = false
                        nameInput = ""
                        mobileInput = ""
                        addressInput = ""
                        notesInput = ""
                        showCreateForm = false
                        selectedCustomerId = res.customer.id
                        if (andStartDelivery) {
                            onStartSmartQrForCustomer(
                                res.customer,
                                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY
                            )
                        }
                    }
                    is CustomerCreateResult.DuplicateWarning -> {
                        duplicateMatches = res.matches
                        statusMessage = res.message
                        statusIsError = true
                    }
                    is CustomerCreateResult.ValidationError -> {
                        duplicateMatches = emptyList()
                        statusMessage = res.message
                        statusIsError = true
                    }
                }
            } finally {
                isBusy = false
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = if (isDark) ObsidianMidnight else CaGasLightBg,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(CaGasDeepBlue, CaGasPrimaryBlue, CaGasElectricCyan)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("customer_master_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = "CUSTOMER MANAGEMENT",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "${customers.size} Active Customers • ${currentUser.role.displayLabel}",
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    if (canCreate) {
                        Surface(
                            onClick = { showCreateForm = !showCreateForm },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.testTag("customer_create_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (showCreateForm) Icons.Default.Close else Icons.Default.PersonAdd,
                                    contentDescription = "New Customer",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showCreateForm) "Close" else "+ New",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("customer_master_list"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!statusMessage.isNullOrBlank()) {
                item(key = "customer_status_banner") {
                    val bannerColor = if (statusIsError) CaGasError else CaGasSuccess
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bannerColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_status_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (statusIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = bannerColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ArcticWhite else bannerColor
                            )
                        }
                    }
                }
            }

            // FEATURE A: CREATE NEW CUSTOMER INLINE CARD (Admin & Staff only)
            if (showCreateForm && canCreate) {
                item(key = "customer_create_form") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.25.dp, CaGasSuccess.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_create_form_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Create New Customer (Auto Unique ID)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CaGasSuccess
                            )
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = {
                                    nameInput = it
                                    duplicateMatches = emptyList()
                                },
                                label = { Text("Customer Name *") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_name_input")
                            )
                            OutlinedTextField(
                                value = mobileInput,
                                onValueChange = {
                                    mobileInput = it
                                    duplicateMatches = emptyList()
                                },
                                label = { Text("Mobile Number (Optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_mobile_input")
                            )
                            OutlinedTextField(
                                value = addressInput,
                                onValueChange = { addressInput = it },
                                label = { Text("Address / Location (Optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_address_input")
                            )
                            Text(
                                text = "Customer Type",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CustomerMasterCoordinator.CUSTOMER_TYPES.forEach { t ->
                                    FilterChip(
                                        selected = typeInput == t,
                                        onClick = { typeInput = t },
                                        label = { Text(t) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = notesInput,
                                onValueChange = { notesInput = it },
                                label = { Text("Notes (Optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_notes_input")
                            )

                            if (duplicateMatches.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CaGasWarning.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, CaGasWarning.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("customer_duplicate_warning_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CaGasWarning, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "Existing Customer Match Found",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = CaGasWarning
                                            )
                                        }
                                        duplicateMatches.forEach { existing ->
                                            OutlinedButton(
                                                onClick = {
                                                    selectedCustomerId = existing.id
                                                    showCreateForm = false
                                                    duplicateMatches = emptyList()
                                                    statusMessage = "Loaded existing customer ${existing.name} (${existing.customerCode})."
                                                    statusIsError = false
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("customer_use_existing_${existing.id}")
                                            ) {
                                                Text("Use Existing: ${existing.name} (${existing.customerCode})")
                                            }
                                        }
                                        if (currentUser.role == UserRole.ADMIN) {
                                            OutlinedButton(
                                                onClick = { submitCreate(andStartDelivery = false, adminOverride = true) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("customer_admin_override_create")
                                            ) {
                                                Text("Admin Override: Create Anyway")
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { submitCreate(andStartDelivery = false) },
                                    enabled = nameInput.trim().length >= 2 && !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("customer_save_button")
                                ) {
                                    Text("Save Customer", fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { submitCreate(andStartDelivery = true) },
                                    enabled = nameInput.trim().length >= 2 && !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("customer_save_and_deliver_button")
                                ) {
                                    Text("Save & Deliver", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // SEARCH BAR (Name, Mobile, or Customer ID)
            item(key = "customer_search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Customers") },
                    label = { Text("Search Customer Name, Mobile, or ID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_search_input")
                )
            }

            // RECENTLY USED CUSTOMERS
            if (recentCustomers.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "customer_recent_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "RECENTLY USED CUSTOMERS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CaGasPrimaryBlue
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("customer_recent_strip"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentCustomers.forEach { rc ->
                                FilterChip(
                                    selected = selectedCustomerId == rc.id,
                                    onClick = { selectedCustomerId = rc.id },
                                    label = { Text("${rc.name} (${rc.customerCode})") },
                                    modifier = Modifier.testTag("customer_recent_chip_${rc.id}")
                                )
                            }
                        }
                    }
                }
            }

            // FEATURE C: SELECTED CUSTOMER PROFILE PANEL
            profileSnapshot?.let { snap ->
                item(key = "customer_profile_${snap.customer.id}") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.5.dp, CaGasPrimaryBlue.copy(alpha = 0.55f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_profile_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snap.customer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = if (isDark) ArcticWhite else CaGasDeepBlue
                                    )
                                    Text(
                                        text = "${snap.customer.customerCode} • ${snap.customer.category}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CaGasPrimaryBlue
                                    )
                                }
                                IconButton(onClick = { selectedCustomerId = null }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close Profile")
                                }
                            }
                            if (snap.customer.mobileNumber.isNotBlank() || snap.customer.address.isNotBlank()) {
                                Text(
                                    text = listOf(
                                        snap.customer.mobileNumber.takeIf { it.isNotBlank() }?.let { "Mobile: $it" },
                                        snap.customer.address.takeIf { it.isNotBlank() }?.let { "Address: $it" }
                                    ).filterNotNull().joinToString("  •  "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProfileMetricTile("Cylinders Held", "${snap.currentCylinderBalance}", CaGasPrimaryBlue, Modifier.weight(1f))
                                ProfileMetricTile("Exchanges", "${snap.previousExchangesCount}", CaGasSuccess, Modifier.weight(1f))
                                ProfileMetricTile("Pending Empty", "${snap.totalPendingEmptyQty}", CaGasWarning, Modifier.weight(1f))
                            }
                            Text(
                                text = "Last Delivery: ${snap.lastDeliveryDate} • ${snap.lastDeliverySummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (canCreate) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onStartSmartQrForCustomer(
                                                snap.customer,
                                                SmartQrMasterOperation.FULL_CYLINDER_DELIVERY
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CaGasPrimaryBlue),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("customer_profile_start_qr_delivery")
                                    ) {
                                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Next Delivery", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onStartSmartQrForCustomer(
                                                snap.customer,
                                                SmartQrMasterOperation.CUSTOMER_FULL_EXCHANGE
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("customer_profile_start_qr_exchange")
                                    ) {
                                        Text("Full Exchange", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Admin-only Duplicate Customer Merge Section
                            if (canMerge && customers.size > 1) {
                                HorizontalDivider()
                                OutlinedButton(
                                    onClick = { showMergePanel = !showMergePanel },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("customer_admin_merge_toggle")
                                ) {
                                    Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (showMergePanel) "Hide Duplicate Merge" else "Admin: Merge Duplicate Into This Customer")
                                }
                                if (showMergePanel) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("customer_admin_merge_section"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Select duplicate customer to merge into ${snap.customer.name} (${snap.customer.customerCode}). All transaction history will be preserved and re-linked:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CaGasWarning
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            customers.filter { it.id != snap.customer.id }.take(12).forEach { dup ->
                                                FilterChip(
                                                    selected = duplicateToMergeId == dup.id,
                                                    onClick = { duplicateToMergeId = dup.id },
                                                    label = { Text("${dup.name} (${dup.customerCode})") },
                                                    modifier = Modifier.testTag("customer_merge_candidate_${dup.id}")
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = mergeReasonInput,
                                            onValueChange = { mergeReasonInput = it },
                                            label = { Text("Merge Audit Reason *") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("customer_merge_reason_input")
                                        )
                                        Button(
                                            onClick = {
                                                val dupId = duplicateToMergeId ?: return@Button
                                                scope.launch {
                                                    val res = onMergeDuplicateCustomers(snap.customer.id, dupId, mergeReasonInput)
                                                    when (res) {
                                                        is OperationResult.Success -> {
                                                            statusMessage = res.message
                                                            statusIsError = false
                                                            mergeReasonInput = ""
                                                            duplicateToMergeId = null
                                                            showMergePanel = false
                                                            profileSnapshot = onLoadProfileSnapshot(snap.customer.id)
                                                        }
                                                        is OperationResult.ValidationError -> {
                                                            statusMessage = res.message
                                                            statusIsError = true
                                                        }
                                                        is OperationResult.InsufficientStock -> {
                                                            statusMessage = res.message
                                                            statusIsError = true
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = duplicateToMergeId != null && mergeReasonInput.trim().length >= 3,
                                            colors = ButtonDefaults.buttonColors(containerColor = CaGasWarning),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("customer_merge_confirm_button")
                                        ) {
                                            Text("Confirm Non-Destructive Merge", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            // Customer Transaction History
                            HorizontalDivider()
                            Text(
                                text = "Transaction History (${snap.ledgerHistory.size} Smart QR • ${snap.stockTransactions.size} Stock Logs)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (snap.ledgerHistory.isEmpty() && snap.stockTransactions.isEmpty()) {
                                Text(
                                    text = "No deliveries or exchanges recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(
                                    modifier = Modifier.testTag("customer_profile_history_list"),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    snap.ledgerHistory.take(8).forEach { entry ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (isDark) ObsidianSurface else CaGasLightBg,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = "${entry.operationType.replace("_", " ")} • ${entry.transactionId}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${entry.businessDate} • ${entry.productSummary}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "F:${entry.fullTransferredQty} E:${entry.emptyTransferredQty}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Black,
                                                color = CaGasPrimaryBlue
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CUSTOMER LIST (Touch any customer name -> opens profile)
            item(key = "customer_list_header") {
                Text(
                    text = "CUSTOMER DIRECTORY (${filteredCustomers.size}) — Touch Name for Profile",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) CaGasElectricCyan else CaGasDeepBlue
                )
            }

            if (filteredCustomers.isEmpty()) {
                item(key = "customer_empty_state") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.People, contentDescription = null, tint = CaGasPrimaryBlue, modifier = Modifier.size(32.dp))
                            Text("No matching customers found.", fontWeight = FontWeight.Bold)
                            Text(
                                text = if (canCreate) "Tap + New above to save a permanent Customer Profile." else "No customer records match your search.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredCustomers, key = { it.id }) { customer ->
                    val isSelected = selectedCustomerId == customer.id
                    Surface(
                        onClick = { selectedCustomerId = customer.id },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) CaGasPrimaryBlue.copy(alpha = 0.12f)
                        else if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) CaGasPrimaryBlue else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_row_${customer.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(customer.customerCode)
                                        if (customer.mobileNumber.isNotBlank()) append(" • ${customer.mobileNumber}")
                                        if (customer.address.isNotBlank()) append(" • ${customer.address}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CaGasPrimaryBlue.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = customer.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CaGasPrimaryBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (canMerge && mergeAudits.isNotEmpty()) {
                item(key = "customer_merge_audit_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) ObsidianElevated else Color.White,
                        border = BorderStroke(1.dp, CaGasWarning.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Duplicate Merge Audit Trail (${mergeAudits.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            mergeAudits.take(5).forEach { audit ->
                                Text(
                                    text = "${audit.businessDate}: ${audit.mergedCustomerName} (${audit.mergedCustomerCode}) → ${audit.primaryCustomerName} (${audit.primaryCustomerCode}) • Re-linked ${audit.relinkedTransactionsCount} txs by ${audit.adminName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = accent)
        }
    }
}

/**
 * Reusable **Customer Quick Selection + Inline Create Customer** card embedded directly
 * inside Smart QR Scan (Features B, C, D, and E).
 */
@Composable
internal fun SmartQrCustomerQuickSelectCard(
    customers: List<CustomerProfileEntity>,
    selectedCustomer: CustomerProfileEntity?,
    selectedProfileSnapshot: CustomerMasterProfileSnapshot?,
    canCreate: Boolean,
    onSelectCustomer: (CustomerProfileEntity?) -> Unit,
    onCreateCustomerInline: suspend (
        name: String,
        mobile: String,
        address: String
    ) -> CustomerCreateResult,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var showInlineCreate by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newMobile by rememberSaveable { mutableStateOf("") }
    var newAddress by rememberSaveable { mutableStateOf("") }
    var inlineFeedback by remember { mutableStateOf<String?>(null) }
    var duplicateList by remember { mutableStateOf<List<CustomerProfileEntity>>(emptyList()) }

    val matching = remember(customers, query) {
        val q = query.trim()
        if (q.isBlank()) customers.take(6)
        else {
            val digits = CustomerMasterCoordinator.normalizeMobile(q)
            customers.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.customerCode.contains(q, ignoreCase = true) ||
                    (digits.isNotBlank() && it.normalizedMobile.contains(digits))
            }.take(8)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) ObsidianSurface else CaGasLightBg,
        border = BorderStroke(1.dp, CaGasPrimaryBlue.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_qr_customer_quick_select_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Customer Quick Selection",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = CaGasPrimaryBlue
                )
                if (canCreate) {
                    OutlinedButton(
                        onClick = { showInlineCreate = !showInlineCreate },
                        modifier = Modifier.testTag("smart_qr_inline_create_customer")
                    ) {
                        Text(if (showInlineCreate) "Cancel" else "+ New Customer", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (selectedCustomer != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CaGasSuccess.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CaGasSuccess.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_qr_selected_customer_profile")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${selectedCustomer.name} (${selectedCustomer.customerCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ArcticWhite else CaGasDeepBlue
                            )
                            val snap = selectedProfileSnapshot
                            Text(
                                text = if (snap != null) {
                                    "Cylinders: ${snap.currentCylinderBalance} • Pending Empty: ${snap.totalPendingEmptyQty} • Last: ${snap.lastDeliveryDate}"
                                } else {
                                    listOf(
                                        selectedCustomer.mobileNumber.takeIf { it.isNotBlank() },
                                        selectedCustomer.address.takeIf { it.isNotBlank() }
                                    ).filterNotNull().joinToString(" • ").ifBlank { "Customer Profile Loaded" }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onSelectCustomer(null) },
                            modifier = Modifier.testTag("smart_qr_clear_customer")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Change Customer", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (showInlineCreate && canCreate) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it; duplicateList = emptyList() },
                    label = { Text("New Customer Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_qr_new_customer_name")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newMobile,
                        onValueChange = { newMobile = it; duplicateList = emptyList() },
                        label = { Text("Mobile (Opt)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_qr_new_customer_mobile")
                    )
                    OutlinedTextField(
                        value = newAddress,
                        onValueChange = { newAddress = it },
                        label = { Text("Address (Opt)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_qr_new_customer_address")
                    )
                }
                if (duplicateList.isNotEmpty()) {
                    duplicateList.forEach { dup ->
                        OutlinedButton(
                            onClick = {
                                onSelectCustomer(dup)
                                showInlineCreate = false
                                duplicateList = emptyList()
                                inlineFeedback = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Duplicate found — Use ${dup.name} (${dup.customerCode})")
                        }
                    }
                }
                Button(
                    onClick = {
                        scope.launch {
                            when (val res = onCreateCustomerInline(newName, newMobile, newAddress)) {
                                is CustomerCreateResult.Created -> {
                                    onSelectCustomer(res.customer)
                                    newName = ""
                                    newMobile = ""
                                    newAddress = ""
                                    showInlineCreate = false
                                    duplicateList = emptyList()
                                    inlineFeedback = res.message
                                }
                                is CustomerCreateResult.DuplicateWarning -> {
                                    duplicateList = res.matches
                                    inlineFeedback = res.message
                                }
                                is CustomerCreateResult.ValidationError -> {
                                    inlineFeedback = res.message
                                }
                            }
                        }
                    },
                    enabled = newName.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = CaGasSuccess),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("smart_qr_save_new_customer_button")
                ) {
                    Text("Save & Select Customer", fontWeight = FontWeight.Bold)
                }
            } else if (selectedCustomer == null) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Search Name, Mobile, or Customer ID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_qr_customer_search")
                )
                if (matching.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        matching.forEach { c ->
                            Surface(
                                onClick = {
                                    onSelectCustomer(c)
                                    query = ""
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDark) ObsidianElevated else Color.White,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("smart_qr_pick_customer_${c.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${c.customerCode}${if (c.mobileNumber.isNotBlank()) " • ${c.mobileNumber}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Select",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CaGasPrimaryBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!inlineFeedback.isNullOrBlank()) {
                Text(
                    text = inlineFeedback.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (duplicateList.isNotEmpty()) CaGasWarning else CaGasSuccess,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
