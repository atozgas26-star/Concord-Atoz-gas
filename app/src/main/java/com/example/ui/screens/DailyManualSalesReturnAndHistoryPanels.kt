package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryAuditLogEntity
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualReturnSubmissionEntity
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.repository.DailyManualCatalogLineInput
import com.example.ui.components.DateSelectorBar

@Composable
internal fun DailyOneTimeReturnTab(
    returnDate: String,
    onReturnDateChange: (String) -> Unit,
    staffList: List<UserAccountEntity>,
    selectedStaffId: Long?,
    onSelectStaff: (Long) -> Unit,
    returnSubmissions: List<DailyManualReturnSubmissionEntity>,
    staffEntries: List<DailyManualStaffEntryEntity>,
    auditLogs: List<DailyManualEntryAuditLogEntity>,
    products: List<ProductEntity>,
    storeFullByProductId: Map<Long, Int>,
    isBusy: Boolean,
    onSubmitOneTimeReturn: (
        businessDate: String,
        staffId: Long,
        lines: List<DailyManualCatalogLineInput>,
        remarks: String,
        onSubmitted: () -> Unit
    ) -> Unit,
    onEditOneTimeReturn: (
        businessDate: String,
        staffId: Long,
        updatedLines: List<DailyManualCatalogLineInput>,
        remarks: String,
        correctionReason: String,
        onUpdated: () -> Unit
    ) -> Unit,
    initialEditModeRequestKey: Long,
    onClearEditModeRequest: () -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf<DailyManualGasCategory?>(null) }
    val returnQtyInputs = remember(returnDate, selectedStaffId) {
        mutableStateMapOf<String, String>()
    }
    var returnRemarks by remember(returnDate, selectedStaffId) { mutableStateOf("") }

    val existingSubmission = if (selectedStaffId == null) {
        null
    } else {
        returnSubmissions.firstOrNull { it.staffId == selectedStaffId && it.businessDate == returnDate }
    }
    val existingLines = if (existingSubmission == null) {
        emptyList()
    } else {
        staffEntries.filter {
            it.submissionGroupKey == existingSubmission.submissionKey &&
                it.parsedEntryKind == DailyManualEntryKind.EMPTY_RETURN
        }
    }

    var isEditingExisting by remember(returnDate, selectedStaffId, initialEditModeRequestKey) {
        mutableStateOf(initialEditModeRequestKey > 0L && existingSubmission != null)
    }
    var correctionReason by remember(returnDate, selectedStaffId, initialEditModeRequestKey) {
        mutableStateOf("")
    }

    // Seed edit map when entering edit mode on existing submission
    LaunchedEffect(isEditingExisting, existingSubmission?.id, existingSubmission?.updatedAtMs, existingLines.size) {
        if (isEditingExisting && existingSubmission != null) {
            returnQtyInputs.clear()
            existingLines.forEach { line ->
                val normGas = DailyManualCatalog.normalizeGasType(line.parsedCategory, line.gasType)
                val matched = DailyManualCatalog.allOptions.firstOrNull { opt ->
                    opt.category == line.parsedCategory &&
                        opt.brand.equals(line.brand, ignoreCase = true) &&
                        opt.gasType.equals(normGas, ignoreCase = true)
                }
                if (matched != null) {
                    returnQtyInputs[matched.optionKey] = line.quantity.toString()
                }
            }
            returnRemarks = existingSubmission.remarks
        }
    }

    val enteredReturnLines = DailyManualCatalog.allOptions.mapNotNull { opt ->
        val q = returnQtyInputs[opt.optionKey]?.toIntOrNull() ?: 0
        if (q > 0) {
            DailyManualCatalogLineInput(
                category = opt.category,
                brand = opt.brand,
                gasType = opt.gasType,
                quantity = q
            )
        } else null
    }
    val totalReturnQty = enteredReturnLines.sumOf { it.quantity }

    val categoriesToShow = if (selectedCategory == null) {
        DailyManualGasCategory.entries
    } else {
        listOf(selectedCategory!!)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("daily_manual_return_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "return_date_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFF047857),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "One-Time Return Date",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    DateSelectorBar(
                        selectedDate = returnDate,
                        onDateSelected = {
                            onClearEditModeRequest()
                            onReturnDateChange(it)
                        },
                        modifier = Modifier.testTag("daily_manual_return_date_bar")
                    )
                }
            }
        }

        item(key = "return_staff_selector") {
            StaffSelectorCard(
                title = "Staff Member (One Return Per Staff / Date)",
                staffList = staffList,
                selectedStaffId = selectedStaffId,
                onSelectStaff = {
                    onClearEditModeRequest()
                    onSelectStaff(it)
                },
                dropdownTestTag = "daily_manual_return_staff_dropdown"
            )
        }

        item(key = "return_status_banner") {
            if (existingSubmission != null && !isEditingExisting) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_manual_return_already_submitted_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFB45309))
                            Text(
                                text = "One-Time Return Already Submitted",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                        }
                        Text(
                            text = "${existingSubmission.staffName} already submitted ${existingSubmission.totalEmptyQty} empty cylinders on ${existingSubmission.businessDate}. Duplicate submissions are blocked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                        if (existingLines.isNotEmpty()) {
                            HorizontalDivider(color = Color(0xFFFDE68A))
                            existingLines.forEach { item ->
                                Text(
                                    text = "• ${DailyManualCatalog.normalizeProductDisplayName(item.productName)}: ${item.quantity} empty (${item.parsedCategory.displayName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                        if (existingSubmission.remarks.isNotBlank()) {
                            Text(
                                text = "Remarks: ${existingSubmission.remarks}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF92400E)
                            )
                        }
                        Text(
                            text = "Edits: ${existingSubmission.editCount} • Updated by ${existingSubmission.updatedByAdminName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF92400E)
                        )
                        Button(
                            onClick = { isEditingExisting = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("daily_manual_return_enter_edit_btn")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit Submitted Return (Audit Logged)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isEditingExisting) Color(0xFFFEF3C7) else Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, if (isEditingExisting) Color(0xFFF59E0B) else Color(0xFF047857)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(
                            if (isEditingExisting) "daily_manual_return_edit_mode_banner"
                            else "daily_manual_return_status_ready"
                        )
                ) {
                    Text(
                        text = if (isEditingExisting && existingSubmission != null) {
                            "EDITING ONE-TIME RETURN • ${existingSubmission.staffName} ($returnDate) — Correction reason required"
                        } else {
                            "READY FOR ONE-TIME EMPTY RETURN • Enter all Empty cylinders across categories in one submission."
                        },
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isEditingExisting) Color(0xFF92400E) else Color(0xFF065F46)
                    )
                }
            }
        }

        if (existingSubmission == null || isEditingExisting) {
            item(key = "return_category_filter") {
                CategoryFilterChipBar(
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    tagPrefix = "daily_manual_return"
                )
            }

            categoriesToShow.forEach { cat ->
                item(key = "return_cat_card_${cat.name}") {
                    CatalogCategoryGroupCard(
                        category = cat,
                        options = DailyManualCatalog.optionsForCategory(cat),
                        quantityMap = returnQtyInputs,
                        isReturnMode = true,
                        products = products,
                        storeFullByProductId = storeFullByProductId,
                        tagPrefix = "daily_manual_return"
                    )
                }
            }

            item(key = "return_submit_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Color(0xFF047857).copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = returnRemarks,
                            onValueChange = { returnRemarks = it.take(300) },
                            label = { Text("Return Remarks (Optional)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_manual_return_remarks_input")
                        )
                        if (isEditingExisting) {
                            OutlinedTextField(
                                value = correctionReason,
                                onValueChange = { correctionReason = it.take(250) },
                                label = { Text("Correction Reason (Mandatory)") },
                                placeholder = { Text("Explain why the one-time return is being corrected") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_manual_return_edit_reason_input")
                            )
                        }
                        Text(
                            text = "${enteredReturnLines.size} gas item(s) • $totalReturnQty empty cylinders",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF047857)
                        )

                        if (isEditingExisting && existingSubmission != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        isEditingExisting = false
                                        correctionReason = ""
                                        onClearEditModeRequest()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("daily_manual_return_cancel_edit_btn")
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        val sId = selectedStaffId ?: return@Button
                                        onEditOneTimeReturn(
                                            returnDate,
                                            sId,
                                            enteredReturnLines,
                                            returnRemarks,
                                            correctionReason
                                        ) {
                                            isEditingExisting = false
                                            correctionReason = ""
                                            onClearEditModeRequest()
                                        }
                                    },
                                    enabled = !isBusy &&
                                        selectedStaffId != null &&
                                        enteredReturnLines.isNotEmpty() &&
                                        correctionReason.trim().length >= 3,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.6f)
                                        .height(50.dp)
                                        .testTag("daily_manual_return_save_edit_btn")
                                ) {
                                    Text("Save Edit ($totalReturnQty)", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    val sId = selectedStaffId ?: return@Button
                                    onSubmitOneTimeReturn(
                                        returnDate,
                                        sId,
                                        enteredReturnLines,
                                        returnRemarks
                                    ) {
                                        returnQtyInputs.clear()
                                        returnRemarks = ""
                                    }
                                },
                                enabled = !isBusy && selectedStaffId != null && enteredReturnLines.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("daily_manual_return_submit_btn")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (totalReturnQty > 0) {
                                        "Submit One-Time Return ($totalReturnQty)"
                                    } else {
                                        "Submit One-Time Return"
                                    },
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "return_audit_logs_section") {
            AuditLogsSectionCard(auditLogs = auditLogs)
        }
    }
}
