package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.ProductEntity
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.StaffQrAllocationSummary
import com.example.data.model.UserRole
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue

/**
 * Dedicated OLD EMPTY COLLECTOR module (Sections 8 & 13).
 * Completely separate from Customer Exchange, JINU Refill, Purchase, and Empty Pending Return.
 * - Tab 0: Batch QR Scan of Existing Old Empties (held separately, NOT added to usable Store Stock).
 * - Tab 1: Register NEW Old Empty Cylinder using Staff's Unused Spare QR (creates NEW cylinder identity, NOT replacement).
 * - Tab 2: Collected Queue & Admin Verification (Admin can verify/hold or explicitly move to Usable Store Stock).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OldEmptyCollectorScreen(
    viewerRole: UserRole,
    viewerUserId: Long,
    products: List<ProductEntity>,
    oldEmptyCollections: List<OldEmptyCollectionEntity>,
    staffAllocations: List<StaffQrAllocationSummary>,
    onOpenBatchCollectorScanner: () -> Unit,
    onRegisterNewOldEmptyWithSpareQr: (
        spareQrCodeId: String,
        productId: Long,
        brandCompany: String,
        cylinderSize: String,
        sourceCustomerName: String,
        sourcePhone: String,
        notes: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onProcessOldEmptyCollection: (collectionId: Long, moveToUsableStoreStock: Boolean, notes: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isAdmin = viewerRole == UserRole.ADMIN
    val isReadOnly = viewerRole.isReadOnlyRole || viewerRole == UserRole.GUEST
    var selectedTab by remember { mutableIntStateOf(if (isReadOnly) 2 else 0) }

    val activeProducts = remember(products) { products.filter { it.isActive } }
    var selectedProductId by remember(activeProducts) { mutableStateOf(activeProducts.firstOrNull()?.id ?: 0L) }
    var selectedBrand by remember { mutableStateOf("Arab Gas") }
    var sizeOverride by remember { mutableStateOf("") }
    var spareQrInput by remember { mutableStateOf("") }
    var sourceCustomer by remember { mutableStateOf("") }
    var sourcePhone by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    val myUnusedSpares = remember(staffAllocations, viewerUserId, isAdmin) {
        if (isAdmin) staffAllocations.flatMap { it.unusedSpareQrIds }
        else staffAllocations.firstOrNull { it.staffId == viewerUserId }?.unusedSpareQrIds ?: emptyList()
    }

    val pendingVerificationCount = oldEmptyCollections.count { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" }
    val movedToStoreCount = oldEmptyCollections.count { it.verificationStatus == "MOVED_TO_USABLE_STORE_STOCK" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("OLD EMPTY COLLECTOR", fontWeight = FontWeight.ExtraBold)
                        Text(
                            "Separate Hold • Not Usable Store Stock Until Admin Verified",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("old_empty_collector_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Batch Collect") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("New Spare QR") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Queue ($pendingVerificationCount)") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, CategoryMetallicOrange.copy(alpha = 0.5f))
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Collect Existing Old Empty Cylinders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        "Use this module ONLY for separate old empty cylinder collections. Collected cylinders are held in OLD_EMPTY_COLLECTION and NEVER added to usable Store Stock automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!isReadOnly) {
                                        Button(
                                            onClick = onOpenBatchCollectorScanner,
                                            colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("old_empty_open_batch_scan_button")
                                        ) {
                                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Open Old Empty Batch QR Scanner", fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Text("${viewerRole.displayLabel}: Read-only monitoring mode.", style = MaterialTheme.typography.labelMedium, color = CategoryMetallicOrange)
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f))
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Register NEW Old Empty Cylinder (Spare QR)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        "Creates a brand-new cylinder identity (EMPTY • Old Empty Collection) using an unused Spare QR. Does NOT replace any existing cylinder and does NOT add to usable Store Stock.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isReadOnly) {
                                        Text("${viewerRole.displayLabel}: Registration is restricted.", style = MaterialTheme.typography.labelMedium, color = CategoryMetallicOrange)
                                    } else {
                                        if (myUnusedSpares.isNotEmpty()) {
                                            Text("Tap an Unused Spare QR Sticker:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                myUnusedSpares.take(10).forEach { qr ->
                                                    FilterChip(
                                                        selected = spareQrInput == qr,
                                                        onClick = { spareQrInput = qr },
                                                        label = { Text(qr, fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = spareQrInput,
                                            onValueChange = { spareQrInput = it.uppercase() },
                                            label = { Text("Unused Spare QR Serial *") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("old_empty_spare_qr_input")
                                        )
                                        Text("Select Product (from Product Master):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            activeProducts.forEach { prod ->
                                                FilterChip(
                                                    selected = selectedProductId == prod.id,
                                                    onClick = {
                                                        selectedProductId = prod.id
                                                        if (sizeOverride.isBlank()) sizeOverride = prod.cylinderSizeKg
                                                    },
                                                    label = { Text(prod.name, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                        Text("Brand / Company Metadata:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("Arab Gas", "Emirates Gas", "Standard Industrial", "Other").forEach { brand ->
                                                FilterChip(
                                                    selected = selectedBrand == brand,
                                                    onClick = { selectedBrand = brand },
                                                    label = { Text(brand, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = sizeOverride,
                                            onValueChange = { sizeOverride = it },
                                            label = { Text("Cylinder Size (e.g. 22 KG / 44 KG)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = sourceCustomer,
                                            onValueChange = { sourceCustomer = it },
                                            label = { Text("Source / Customer Name") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = sourcePhone,
                                            onValueChange = { sourcePhone = it },
                                            label = { Text("Contact Phone (Optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = notesInput,
                                            onValueChange = { notesInput = it },
                                            label = { Text("Condition / Collection Notes") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                onRegisterNewOldEmptyWithSpareQr(
                                                    spareQrInput.trim(),
                                                    selectedProductId,
                                                    selectedBrand,
                                                    sizeOverride.trim(),
                                                    sourceCustomer.trim(),
                                                    sourcePhone.trim(),
                                                    notesInput.trim()
                                                ) {
                                                    spareQrInput = ""
                                                    sourceCustomer = ""
                                                    sourcePhone = ""
                                                    notesInput = ""
                                                    selectedTab = 2
                                                }
                                            },
                                            enabled = spareQrInput.isNotBlank() && selectedProductId > 0L,
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("old_empty_register_spare_button")
                                        ) {
                                            Icon(Icons.Default.AddCircle, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Register New Old Empty Cylinder", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item {
                            Text(
                                "Collected Hold: $pendingVerificationCount • Moved to Usable Store Stock: $movedToStoreCount",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (oldEmptyCollections.isEmpty()) {
                            item {
                                Text(
                                    "No old empty cylinders collected yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(oldEmptyCollections, key = { it.id }) { rec ->
                                val isMoved = rec.verificationStatus == "MOVED_TO_USABLE_STORE_STOCK"
                                val accent = if (isMoved) BrandGreenPrimary else CategoryMetallicOrange
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(rec.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                                            Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.16f)) {
                                                Text(
                                                    text = if (isMoved) "IN USABLE STORE" else if (rec.verificationStatus == "VERIFIED_HOLD") "VERIFIED HOLD" else "SEPARATE HOLD",
                                                    color = accent,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            "${rec.productName} • ${rec.brandCompany} • ${rec.cylinderSize}" +
                                                if (rec.registrationType == "NEW_SPARE_QR_REGISTRATION") " • NEW SPARE QR" else " • EXISTING QR",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Collected ${rec.businessDate} by ${rec.staffName} • Source: ${rec.sourceCustomerName.ifBlank { "Unspecified" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isAdmin && !isMoved) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { onProcessOldEmptyCollection(rec.id, false, "Verified in separate hold") },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Verify Hold", style = MaterialTheme.typography.labelSmall)
                                                }
                                                Button(
                                                    onClick = { onProcessOldEmptyCollection(rec.id, true, "Admin moved to usable Store Stock") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                        .testTag("old_empty_move_store_${rec.id}")
                                                ) {
                                                    Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Move to Store", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
