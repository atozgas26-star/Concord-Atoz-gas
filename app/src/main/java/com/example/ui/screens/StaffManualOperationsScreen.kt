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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ManualAllowedExchangeComboEntity
import com.example.data.local.ManualComplaintReplacementEntity
import com.example.data.local.ManualCustomerExchangeEntity
import com.example.data.local.ManualOldEmptyCollectionEntity
import com.example.data.local.ManualTripEntity
import com.example.data.local.ManualVehicleComplaintStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.UserRole
import com.example.data.repository.ManualTripInput
import com.example.data.repository.ManualTripLineInput
import com.example.ui.components.DateSelectorBar
import com.example.ui.viewmodel.AppViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StaffManualTab(val label: String, val tag: String) {
    TRIPS("Trips", "staff_manual_tab_trips"),
    OLD_EMPTY("Old Empty", "staff_manual_tab_old_empty"),
    COMPLAINT("Complaint", "staff_manual_tab_complaint"),
    CROSS_EXCHANGE("Exchange", "staff_manual_tab_exchange"),
    MY_HISTORY("History", "staff_manual_tab_history")
}

private val STAFF_COMPLAINT_REASONS = listOf("No Gas", "Gas Leakage", "Damaged Cylinder", "Other")

@Composable
fun StaffManualOperationsOverlayHost(
    viewModel: AppViewModel,
    session: AuthSession?,
    selectedDate: String
) {
    val isOpen by viewModel.showStaffManualOperations.collectAsStateWithLifecycle()
    val assignedVeh = session?.assignedVehicle
    if (!isOpen || session == null || !session.user.isActive || session.user.role != UserRole.STAFF || assignedVeh == null) {
        return
    }

    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val manualTrips by viewModel.manualTrips.collectAsStateWithLifecycle()
    val oldEmptyCollections by viewModel.manualOldEmptyCollections.collectAsStateWithLifecycle()
    val complaints by viewModel.manualComplaints.collectAsStateWithLifecycle()
    val exchanges by viewModel.manualCustomerExchanges.collectAsStateWithLifecycle()
    val vehicleComplaintStock by viewModel.manualVehicleComplaintStock.collectAsStateWithLifecycle()
    val allowedCombos by viewModel.manualAllowedExchangeCombos.collectAsStateWithLifecycle()
    val isBusy by viewModel.dailyManualBusy.collectAsStateWithLifecycle()

    StaffManualOperationsScreen(
        staffUser = session.user,
        assignedVehicle = assignedVeh,
        initialDate = selectedDate,
        products = allProducts,
        myTrips = manualTrips.filter { !it.isDeleted && it.staffId == session.user.id },
        myCollections = oldEmptyCollections.filter { !it.isDeleted && it.staffId == session.user.id },
        myComplaints = complaints.filter { !it.isDeleted && it.staffId == session.user.id },
        myExchanges = exchanges.filter { !it.isDeleted && it.staffId == session.user.id },
        myVehicleComplaintStock = vehicleComplaintStock.filter { it.vehicleId == assignedVeh.id && it.quantity > 0 },
        allowedExchangeCombos = allowedCombos.filter { it.isEnabled },
        isBusy = isBusy,
        onCreateTrip = viewModel::createManualTrip,
        onRecordOldEmptyCollection = { d, s, v, p, q, c, r, cb ->
            viewModel.recordManualOldEmptyCollection(d, s, v, p, q, c, r, onSaved = cb)
        },
        onRecordComplaintReturn = { d, s, v, c, p, q, rsn, rem, cb ->
            viewModel.recordStaffComplaintReturn(d, s, v, c, p, q, rsn, rem, onSaved = cb)
        },
        onCreateCrossExchange = { d, s, v, c, fp, fq, ep, eq, rem, cb ->
            viewModel.createCrossCategoryExchange(d, s, v, c, fp, fq, ep, eq, rem, onSaved = cb)
        },
        onBack = viewModel::closeStaffManualOperations
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffManualOperationsScreen(
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity,
    initialDate: String,
    products: List<ProductEntity>,
    myTrips: List<ManualTripEntity>,
    myCollections: List<ManualOldEmptyCollectionEntity>,
    myComplaints: List<ManualComplaintReplacementEntity>,
    myExchanges: List<ManualCustomerExchangeEntity>,
    myVehicleComplaintStock: List<ManualVehicleComplaintStockEntity>,
    allowedExchangeCombos: List<ManualAllowedExchangeComboEntity>,
    isBusy: Boolean,
    onCreateTrip: (ManualTripInput, () -> Unit) -> Unit,
    onRecordOldEmptyCollection: (String, Long, Long, Long, Int, String, String, () -> Unit) -> Unit,
    onRecordComplaintReturn: (String, Long, Long, String, Long, Int, String, String, () -> Unit) -> Unit,
    onCreateCrossExchange: (String, Long, Long, String, Long, Int, Long, Int, String, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var activeTab by remember { mutableStateOf(StaffManualTab.TRIPS) }
    var businessDate by remember(initialDate) { mutableStateOf(initialDate) }

    // Staff sees ONLY Admin-enabled products for Manual Operations
    val enabledProducts = remember(products) {
        products.filter { it.isActive && it.enabledInManualTrips }
            .sortedWith(compareBy<ProductEntity>({ it.category.ordinal }, { it.name.lowercase(Locale.ROOT) }))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Manual Operations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${staffUser.displayName} • ${assignedVehicle.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("staff_manual_ops_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A4DA2),
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(StaffManualTab.entries, key = { it.name }) { tab ->
                    val selected = activeTab == tab
                    val icon = when (tab) {
                        StaffManualTab.TRIPS -> Icons.Default.LocalShipping
                        StaffManualTab.OLD_EMPTY -> Icons.Default.Recycling
                        StaffManualTab.COMPLAINT -> Icons.Default.ReportProblem
                        StaffManualTab.CROSS_EXCHANGE -> Icons.Default.SwapHoriz
                        StaffManualTab.MY_HISTORY -> Icons.Default.History
                    }
                    Button(
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag(tab.tag),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Color(0xFF0B63CE) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tab.label, fontWeight = FontWeight.Bold)
                    }
                }
            }

            when (activeTab) {
                StaffManualTab.TRIPS -> StaffManualTripsTab(
                    businessDate = businessDate,
                    onDateChanged = { businessDate = it },
                    staffUser = staffUser,
                    assignedVehicle = assignedVehicle,
                    enabledProducts = enabledProducts,
                    myTrips = myTrips,
                    isBusy = isBusy,
                    onCreateTrip = onCreateTrip
                )

                StaffManualTab.OLD_EMPTY -> StaffOldEmptyCollectionTab(
                    businessDate = businessDate,
                    onDateChanged = { businessDate = it },
                    staffUser = staffUser,
                    assignedVehicle = assignedVehicle,
                    enabledProducts = enabledProducts,
                    myCollections = myCollections,
                    isBusy = isBusy,
                    onSaveCollection = onRecordOldEmptyCollection
                )

                StaffManualTab.COMPLAINT -> StaffComplaintReturnTab(
                    businessDate = businessDate,
                    onDateChanged = { businessDate = it },
                    staffUser = staffUser,
                    assignedVehicle = assignedVehicle,
                    enabledProducts = products.filter { it.isActive },
                    myVehicleComplaintStock = myVehicleComplaintStock,
                    myComplaints = myComplaints,
                    isBusy = isBusy,
                    onSaveComplaint = onRecordComplaintReturn
                )

                StaffManualTab.CROSS_EXCHANGE -> StaffCrossCategoryExchangeTab(
                    businessDate = businessDate,
                    onDateChanged = { businessDate = it },
                    staffUser = staffUser,
                    assignedVehicle = assignedVehicle,
                    enabledProducts = enabledProducts,
                    allowedCombos = allowedExchangeCombos,
                    myExchanges = myExchanges,
                    isBusy = isBusy,
                    onSaveExchange = onCreateCrossExchange
                )

                StaffManualTab.MY_HISTORY -> StaffOwnManualHistoryTab(
                    myTrips = myTrips,
                    myCollections = myCollections,
                    myComplaints = myComplaints,
                    myExchanges = myExchanges
                )
            }
        }
    }
}

@Composable
private fun StaffManualTripsTab(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity,
    enabledProducts: List<ProductEntity>,
    myTrips: List<ManualTripEntity>,
    isBusy: Boolean,
    onCreateTrip: (ManualTripInput, () -> Unit) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val emptyInputs = remember { mutableStateMapOf<Long, String>() }
    val fullInputs = remember { mutableStateMapOf<Long, String>() }
    var remarks by remember { mutableStateOf("") }

    val nextTripNumber = remember(myTrips, businessDate, staffUser.id, assignedVehicle.id) {
        (myTrips.filter {
            it.businessDate == businessDate && it.staffId == staffUser.id && it.vehicleId == assignedVehicle.id
        }.maxOfOrNull { it.tripNumber } ?: 0) + 1
    }

    val categoryNames = remember(enabledProducts) { enabledProducts.map { it.category.displayName }.distinct() }
    val visibleProducts = remember(enabledProducts, selectedCategory) {
        enabledProducts.filter { selectedCategory == null || it.category.displayName == selectedCategory }
    }
    val parsedLines = enabledProducts.mapNotNull { p ->
        val f = fullInputs[p.id]?.toIntOrNull() ?: 0
        val e = emptyInputs[p.id]?.toIntOrNull() ?: 0
        if (f > 0 || e > 0) ManualTripLineInput(p.id, f, e) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("staff_manual_trips_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "smt_hdr") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Manual Trips", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                            Text("Assigned: ${assignedVehicle.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF0B63CE), modifier = Modifier.testTag("staff_next_trip_badge")) {
                            Text(
                                text = "Trip $nextTripNumber",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") },
                            modifier = Modifier.height(48.dp)
                        )
                        categoryNames.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }
        }

        items(visibleProducts, key = { it.id }) { prod ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1.2f)) {
                        Text(prod.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text(prod.category.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = emptyInputs[prod.id] ?: "",
                        onValueChange = { emptyInputs[prod.id] = it.filter(Char::isDigit).take(5) },
                        label = { Text("Empty Unload") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = fullInputs[prod.id] ?: "",
                        onValueChange = { fullInputs[prod.id] = it.filter(Char::isDigit).take(5) },
                        label = { Text("Full Load") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }

        item(key = "smt_save") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = remarks, onValueChange = { remarks = it.take(200) }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    enabled = !isBusy && parsedLines.isNotEmpty(),
                    onClick = {
                        onCreateTrip(
                            ManualTripInput(
                                businessDate = businessDate,
                                shiftLabel = "TRIP_$nextTripNumber",
                                staffId = staffUser.id,
                                vehicleId = assignedVehicle.id,
                                lines = parsedLines,
                                remarks = remarks
                            )
                        ) {
                            emptyInputs.clear()
                            fullInputs.clear()
                            remarks = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("staff_trip_save_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Trip $nextTripNumber (${parsedLines.size} items)", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun StaffOldEmptyCollectionTab(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity,
    enabledProducts: List<ProductEntity>,
    myCollections: List<ManualOldEmptyCollectionEntity>,
    isBusy: Boolean,
    onSaveCollection: (String, Long, Long, Long, Int, String, String, () -> Unit) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val filteredProds = remember(enabledProducts, selectedCategory) {
        enabledProducts.filter { selectedCategory == null || it.category.displayName == selectedCategory }
    }
    var selectedProdId by remember(filteredProds) { mutableStateOf(filteredProds.firstOrNull()?.id ?: 0L) }
    var prodMenuOpen by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    val selectedProd = enabledProducts.firstOrNull { it.id == selectedProdId } ?: filteredProds.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("staff_old_empty_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "soe_form") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Old Empty Collection", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Adds collected empty cylinders to ${assignedVehicle.name} Empty Stock first. Store Empty updates only when unloaded via Manual Trips.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") }, modifier = Modifier.height(48.dp))
                        enabledProducts.map { it.category.displayName }.distinct().forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(selectedProd?.name ?: "Select Gas Product", fontWeight = FontWeight.Bold)
                        }
                        DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                            filteredProds.forEach { p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = { selectedProdId = p.id; prodMenuOpen = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Empty Quantity *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_old_empty_qty_input")
                    )
                    OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer / Location (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it.take(180) }, label = { Text("Notes (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    val q = qtyText.toIntOrNull() ?: 0
                    Button(
                        enabled = !isBusy && selectedProd != null && q > 0,
                        onClick = {
                            val pid = selectedProd?.id ?: return@Button
                            onSaveCollection(businessDate, staffUser.id, assignedVehicle.id, pid, q, customerName, remarks) {
                                qtyText = ""; customerName = ""; remarks = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("staff_old_empty_save_btn")
                    ) {
                        Icon(Icons.Default.Recycling, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Old Empty Collection", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        items(myCollections, key = { it.id }) { col ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${col.collectionRef} • ${col.productName} × ${col.quantity}", fontWeight = FontWeight.Bold)
                    Text("${col.businessDate} • ${col.vehicleName}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun StaffComplaintReturnTab(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity,
    enabledProducts: List<ProductEntity>,
    myVehicleComplaintStock: List<ManualVehicleComplaintStockEntity>,
    myComplaints: List<ManualComplaintReplacementEntity>,
    isBusy: Boolean,
    onSaveComplaint: (String, Long, Long, String, Long, Int, String, String, () -> Unit) -> Unit
) {
    var prodId by remember(enabledProducts) { mutableStateOf(enabledProducts.firstOrNull()?.id ?: 0L) }
    var prodMenuOpen by remember { mutableStateOf(false) }
    var customerName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var reasonPreset by remember { mutableStateOf(STAFF_COMPLAINT_REASONS.first()) }
    var notes by remember { mutableStateOf("") }
    val selectedProd = enabledProducts.firstOrNull { it.id == prodId }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("staff_complaint_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "sc_form") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Customer Complaint Return (Step 1)", fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Defective cylinders enter Vehicle Complaint Stock (awaiting Admin Store replacement). Never counted in Normal Empty Stock.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Box {
                        OutlinedButton(onClick = { prodMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Gas Product: ${selectedProd?.name ?: "Select"}")
                        }
                        DropdownMenu(expanded = prodMenuOpen, onDismissRequest = { prodMenuOpen = false }) {
                            enabledProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { prodId = p.id; prodMenuOpen = false }) }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        STAFF_COMPLAINT_REASONS.forEach { r ->
                            FilterChip(selected = reasonPreset == r, onClick = { reasonPreset = r }, label = { Text(r) }, modifier = Modifier.height(48.dp))
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Defective Quantity *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(180) }, label = { Text("Notes / Details") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    val q = qtyText.toIntOrNull() ?: 0
                    val effectiveReason = if (reasonPreset == "Other" && notes.isNotBlank()) notes else reasonPreset
                    Button(
                        enabled = !isBusy && customerName.isNotBlank() && q > 0 && prodId > 0L,
                        onClick = {
                            onSaveComplaint(businessDate, staffUser.id, assignedVehicle.id, customerName, prodId, q, effectiveReason, notes) {
                                customerName = ""; qtyText = ""; notes = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("staff_complaint_save_btn")
                    ) {
                        Icon(Icons.Default.ReportProblem, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Submit Complaint Return", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        if (myVehicleComplaintStock.isNotEmpty()) {
            item(key = "sc_stock_badge") {
                Text(
                    text = "My Vehicle Pending Complaint Stock: " + myVehicleComplaintStock.joinToString { "${it.productName}=${it.quantity}" },
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB45309)
                )
            }
        }
        items(myComplaints, key = { it.id }) { c ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${c.complaintRef} • ${c.customerName} [${c.fulfillmentStatus}]", fontWeight = FontWeight.Bold)
                    Text("${c.returnedProductName} × ${c.returnedQty} (${c.complaintReason})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun StaffCrossCategoryExchangeTab(
    businessDate: String,
    onDateChanged: (String) -> Unit,
    staffUser: UserAccountEntity,
    assignedVehicle: VehicleEntity,
    enabledProducts: List<ProductEntity>,
    allowedCombos: List<ManualAllowedExchangeComboEntity>,
    myExchanges: List<ManualCustomerExchangeEntity>,
    isBusy: Boolean,
    onSaveExchange: (String, Long, Long, String, Long, Int, Long, Int, String, () -> Unit) -> Unit
) {
    var fullProdId by remember(enabledProducts) { mutableStateOf(enabledProducts.firstOrNull()?.id ?: 0L) }
    var emptyProdId by remember(enabledProducts) { mutableStateOf(enabledProducts.drop(1).firstOrNull()?.id ?: enabledProducts.firstOrNull()?.id ?: 0L) }
    var fullMenuOpen by remember { mutableStateOf(false) }
    var emptyMenuOpen by remember { mutableStateOf(false) }
    var customerName by remember { mutableStateOf("") }
    var fullQtyText by remember { mutableStateOf("") }
    var emptyQtyText by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    val selectedFullProd = enabledProducts.firstOrNull { it.id == fullProdId }
    val selectedEmptyProd = enabledProducts.firstOrNull { it.id == emptyProdId }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("staff_cross_exchange_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "sce_form") {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF0B63CE).copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cross-Category Full-to-Empty Exchange", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Give Full of one cylinder type & receive Empty of another (updates Vehicle stock only; Admin rules apply).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (allowedCombos.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            allowedCombos.forEach { combo ->
                                FilterChip(
                                    selected = fullProdId == combo.fullProductId && emptyProdId == combo.emptyProductId,
                                    onClick = {
                                        fullProdId = combo.fullProductId
                                        emptyProdId = combo.emptyProductId
                                    },
                                    label = { Text("${combo.fullProductName} F ↔ ${combo.emptyProductName} E") },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                    DateSelectorBar(selectedDate = businessDate, onDateSelected = onDateChanged)
                    OutlinedTextField(value = customerName, onValueChange = { customerName = it.take(80) }, label = { Text("Customer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Box {
                        OutlinedButton(onClick = { fullMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Full Cylinder Given: ${selectedFullProd?.name ?: "Select"}")
                        }
                        DropdownMenu(expanded = fullMenuOpen, onDismissRequest = { fullMenuOpen = false }) {
                            enabledProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { fullProdId = p.id; fullMenuOpen = false }) }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { emptyMenuOpen = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Empty Cylinder Received: ${selectedEmptyProd?.name ?: "Select"}")
                        }
                        DropdownMenu(expanded = emptyMenuOpen, onDismissRequest = { emptyMenuOpen = false }) {
                            enabledProducts.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { emptyProdId = p.id; emptyMenuOpen = false }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fullQtyText, onValueChange = { fullQtyText = it.filter(Char::isDigit).take(5) }, label = { Text("Full Given *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = emptyQtyText, onValueChange = { emptyQtyText = it.filter(Char::isDigit).take(5) }, label = { Text("Empty Recd *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it.take(180) }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    val fq = fullQtyText.toIntOrNull() ?: 0
                    val eq = emptyQtyText.toIntOrNull() ?: 0
                    Button(
                        enabled = !isBusy && fullProdId != emptyProdId && fq > 0 && eq > 0,
                        onClick = {
                            onSaveExchange(
                                businessDate, staffUser.id, assignedVehicle.id,
                                customerName.ifBlank { "Customer Exchange" },
                                fullProdId, fq, emptyProdId, eq, remarks
                            ) {
                                customerName = ""; fullQtyText = ""; emptyQtyText = ""; remarks = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B63CE)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("staff_cross_exchange_save_btn")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Cross-Category Exchange", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        items(myExchanges, key = { it.id }) { ex ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${ex.exchangeRef} • ${ex.customerName}", fontWeight = FontWeight.Bold)
                    Text("Full Given: ${ex.deliveredProductName}×${ex.deliveredQty} | Empty Recd: ${ex.receivedProductName}×${ex.receivedQty}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun StaffOwnManualHistoryTab(
    myTrips: List<ManualTripEntity>,
    myCollections: List<ManualOldEmptyCollectionEntity>,
    myComplaints: List<ManualComplaintReplacementEntity>,
    myExchanges: List<ManualCustomerExchangeEntity>
) {
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("staff_manual_history_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "sh_trips_hdr") {
            Text("My Trips (${myTrips.size})", fontWeight = FontWeight.ExtraBold, color = Color(0xFF0A4DA2))
        }
        items(myTrips, key = { "ht_${it.id}" }) { t ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Trip ${t.tripNumber} • ${t.tripReference} [${t.saveStatus}]", fontWeight = FontWeight.Bold)
                    Text("${t.businessDate} (${timeFmt.format(Date(t.createdAtMs))}) • Empty Unload=${t.totalEmptyReturned}, Full Load=${t.totalFullLoaded}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "sh_oec_hdr") {
            Text("My Old Empty Collections (${myCollections.size})", fontWeight = FontWeight.ExtraBold, color = Color(0xFF0A4DA2))
        }
        items(myCollections, key = { "hc_${it.id}" }) { c ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${c.collectionRef} • ${c.productName} × ${c.quantity}", fontWeight = FontWeight.Bold)
                    Text("${c.businessDate} • ${c.vehicleName}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "sh_cmp_hdr") {
            Text("My Customer Complaints (${myComplaints.size})", fontWeight = FontWeight.ExtraBold, color = Color(0xFF0A4DA2))
        }
        items(myComplaints, key = { "hcmp_${it.id}" }) { cmp ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${cmp.complaintRef} [${cmp.fulfillmentStatus}] • ${cmp.customerName}", fontWeight = FontWeight.Bold)
                    Text("${cmp.returnedProductName} × ${cmp.returnedQty} (${cmp.complaintReason})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "sh_exc_hdr") {
            Text("My Cross-Category Exchanges (${myExchanges.size})", fontWeight = FontWeight.ExtraBold, color = Color(0xFF0A4DA2))
        }
        items(myExchanges, key = { "hex_${it.id}" }) { ex ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${ex.exchangeRef} • ${ex.customerName}", fontWeight = FontWeight.Bold)
                    Text("Full Out: ${ex.deliveredProductName}×${ex.deliveredQty} | Empty In: ${ex.receivedProductName}×${ex.receivedQty}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
