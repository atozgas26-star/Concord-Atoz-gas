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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.material3.Switch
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
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.model.StaffQrAllocationSummary
import com.example.data.model.UserRole
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoyalElectricBlue

/**
 * Combined operational hub for:
 * - Tab 0: Damaged QR Sticker Replacement (BOTH Full & Empty cylinders, Staff Spare QR, Readable immediate swap OR Unreadable Admin Verification; zero stock change, preserves cylinder identity & history).
 * - Tab 1: Customer Empty Pending Tracker & Partial/Complete Empty Pending Return via QR batch scan.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QrReplacementAndPendingScreen(
    viewerRole: UserRole,
    viewerUserId: Long,
    initialTab: Int = 0,
    activeCylinders: List<CylinderQrEntity>,
    replacements: List<QrReplacementHistoryEntity>,
    pendingReplacements: List<QrReplacementHistoryEntity>,
    customerEmptyPendingRecords: List<CustomerEmptyPendingRecordEntity>,
    staffAllocations: List<StaffQrAllocationSummary>,
    onSubmitDamagedReplacement: (
        oldQrCodeId: String,
        newSpareQrCodeId: String,
        oldQrReadable: Boolean,
        reason: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onApprovePendingReplacement: (Long) -> Unit,
    onRejectPendingReplacement: (Long, String) -> Unit,
    onOpenEmptyPendingReturnScanner: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isAdmin = viewerRole == UserRole.ADMIN
    val isReadOnly = viewerRole.isReadOnlyRole || viewerRole == UserRole.GUEST
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    var oldQrInput by remember { mutableStateOf("") }
    var newSpareQrInput by remember { mutableStateOf("") }
    var oldQrReadable by remember { mutableStateOf(true) }
    var reasonInput by remember { mutableStateOf("Damaged / Torn QR Sticker") }
    var cylinderSearch by remember { mutableStateOf("") }

    val myUnusedSpares = remember(staffAllocations, viewerUserId, isAdmin) {
        if (isAdmin) staffAllocations.flatMap { it.unusedSpareQrIds }
        else staffAllocations.firstOrNull { it.staffId == viewerUserId }?.unusedSpareQrIds ?: emptyList()
    }

    val filteredActiveCylinders = remember(activeCylinders, cylinderSearch) {
        val q = cylinderSearch.trim().lowercase()
        activeCylinders.filter { it.isActive }.filter { cyl ->
            q.isBlank() ||
                cyl.qrCodeId.lowercase().contains(q) ||
                cyl.productName.lowercase().contains(q) ||
                cyl.companyName.lowercase().contains(q)
        }.take(12)
    }

    val openPendingRecords = remember(customerEmptyPendingRecords) {
        customerEmptyPendingRecords.filter { it.emptyPendingQty > 0 }
    }
    val totalPendingEmptyQty = remember(openPendingRecords) {
        openPendingRecords.sumOf { it.emptyPendingQty }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("QR Replacement & Empty Pending", fontWeight = FontWeight.ExtraBold)
                        Text(
                            if (isReadOnly) "${viewerRole.displayLabel} • Read-Only" else "Zero Stock Change Replacement & Pending Tracker",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("qr_replace_pending_back")) {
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
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("QR Replace (${pendingReplacements.size} Pending)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Empty Pending ($totalPendingEmptyQty)") }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    // Admin Verification Queue for Unreadable Damaged QR Replacements
                    if (isAdmin && pendingReplacements.isNotEmpty()) {
                        item {
                            Text(
                                "Pending Admin Verification (${pendingReplacements.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CategoryMetallicOrange
                            )
                        }
                        items(pendingReplacements, key = { "pend_${it.id}" }) { rep ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CategoryMetallicOrange)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "${rep.oldQrCodeId} → ${rep.newQrCodeId}",
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        "${rep.productName} (${rep.brandCompany} ${rep.cylinderSize}) • ${rep.fillStatus} @ ${rep.locationLabel}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "Requested by ${rep.staffName} • Reason: ${rep.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onApprovePendingReplacement(rep.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("approve_qr_replace_${rep.id}")
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Verify & Swap", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { onRejectPendingReplacement(rep.id, "Admin verification rejected") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, tint = BrandRedBright, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Reject", color = BrandRedBright, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Replacement Submission Form (Staff & Admin)
                    if (!isReadOnly) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f))
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Replace Damaged QR Sticker (Full or Empty)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        "Permanently retires the old QR, transfers the EXACT same Cylinder Identity, Fill Status (Full or Empty), Location & History to the new Spare QR. Zero stock change, zero new cylinder.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Old QR Sticker Still Readable?", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (oldQrReadable) "Readable: swaps immediately" else "Unreadable: requires verified selection + Admin Verification",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = oldQrReadable,
                                            onCheckedChange = { oldQrReadable = it },
                                            modifier = Modifier.testTag("qr_replace_readable_switch")
                                        )
                                    }

                                    OutlinedTextField(
                                        value = oldQrInput,
                                        onValueChange = { oldQrInput = it.uppercase() },
                                        label = { Text("Old Damaged Cylinder QR ID *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("qr_replace_old_input")
                                    )

                                    OutlinedTextField(
                                        value = cylinderSearch,
                                        onValueChange = { cylinderSearch = it },
                                        label = { Text("Search Active Cylinder (Full or Empty) to Pick") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (filteredActiveCylinders.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            filteredActiveCylinders.forEach { cyl ->
                                                FilterChip(
                                                    selected = oldQrInput == cyl.qrCodeId,
                                                    onClick = { oldQrInput = cyl.qrCodeId },
                                                    label = {
                                                        Text(
                                                            "${cyl.qrCodeId} (${cyl.fillStatus.label})",
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    if (myUnusedSpares.isNotEmpty()) {
                                        Text("Available Unused Spare QR Stickers:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            myUnusedSpares.take(10).forEach { qr ->
                                                FilterChip(
                                                    selected = newSpareQrInput == qr,
                                                    onClick = { newSpareQrInput = qr },
                                                    label = { Text(qr, fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = newSpareQrInput,
                                        onValueChange = { newSpareQrInput = it.uppercase() },
                                        label = { Text("New Unused Spare QR ID *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("qr_replace_new_spare_input")
                                    )

                                    OutlinedTextField(
                                        value = reasonInput,
                                        onValueChange = { reasonInput = it },
                                        label = { Text("Replacement Reason") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {
                                            onSubmitDamagedReplacement(
                                                oldQrInput.trim(),
                                                newSpareQrInput.trim(),
                                                oldQrReadable,
                                                reasonInput.trim()
                                            ) {
                                                oldQrInput = ""
                                                newSpareQrInput = ""
                                            }
                                        },
                                        enabled = oldQrInput.isNotBlank() && newSpareQrInput.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("qr_replace_submit_button")
                                    ) {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (oldQrReadable || isAdmin) "Replace QR Sticker Now" else "Submit for Admin Verification",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Replacement History Log
                    item {
                        Text(
                            "QR Replacement Audit History (${replacements.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(replacements, key = { "hist_${it.id}" }) { rep ->
                        val color = when (rep.status) {
                            "COMPLETED" -> BrandGreenPrimary
                            "REJECTED" -> BrandRedBright
                            else -> CategoryMetallicOrange
                        }
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${rep.oldQrCodeId} → ${rep.newQrCodeId}", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                                    Text(rep.status, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                                }
                                Text(
                                    "${rep.productName} • ${rep.fillStatus} • Identity: ${rep.cylinderIdentityId}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "By ${rep.staffName} • ${rep.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Tab 1: Customer Empty Pending & Partial/Complete Return
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, CategoryMetallicOrange.copy(alpha = 0.5f))
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Customer Empty Cylinder Pending Balance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Total Open Empty Pending: $totalPendingEmptyQty cylinder(s) across ${openPendingRecords.size} open exchange(s). Unreturned empties are NEVER counted as Store Stock.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!isReadOnly) {
                                    Button(
                                        onClick = onOpenEmptyPendingReturnScanner,
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("open_empty_pending_return_scanner")
                                    ) {
                                        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Scan Customer Empty Pending Return (Partial / Full)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (customerEmptyPendingRecords.isEmpty()) {
                        item {
                            Text(
                                "No Customer Empty Pending records yet. When a customer receives more Full cylinders than Empty cylinders returned in Customer Exchange, the difference appears here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(customerEmptyPendingRecords, key = { it.id }) { rec ->
                            val isCleared = rec.emptyPendingQty <= 0
                            val color = if (isCleared) BrandGreenPrimary else CategoryMetallicOrange
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(rec.customerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                        Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.16f)) {
                                            Text(
                                                text = if (isCleared) "CLEARED" else "PENDING: ${rec.emptyPendingQty}",
                                                color = color,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "${rec.productName} • ${rec.brandCompany} • ${rec.cylinderSize}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Full Delivered: ${rec.fullDeliveredQty} • Empty Returned: ${rec.emptyReceivedQty} • Staff: ${rec.staffName} • ${rec.businessDate}",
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
}
