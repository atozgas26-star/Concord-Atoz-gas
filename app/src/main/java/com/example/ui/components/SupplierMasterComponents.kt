package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.SupplierEntity
import com.example.data.model.TransactionDisplayItem
import com.example.data.model.TransactionType
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenContainer
import com.example.ui.theme.BrandGreenOnContainer
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.TextSecondaryDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SupplierFormInput(
    val companyName: String,
    val contactPerson: String,
    val mobileNumber: String,
    val whatsAppNumber: String,
    val email: String,
    val address: String,
    val trnVatNumber: String,
    val notes: String,
    val isActive: Boolean = true
)

/**
 * Shared Searchable Purchase Company / Supplier Selector used in BOTH
 * Full Cylinder Purchase and Purchase Empty modules.
 */
@Composable
fun SearchableSupplierPicker(
    selectedCompanyName: String,
    suppliers: List<SupplierEntity>,
    recentFallbackCompanies: List<String> = emptyList(),
    onSelectCompany: (String) -> Unit,
    onCreateNewSupplier: ((SupplierFormInput, onSaved: (SupplierEntity) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val activeSuppliers = remember(suppliers) {
        suppliers.filter { it.isActive }.sortedBy { it.companyName.lowercase(Locale.US) }
    }

    val mergedSuggestions = remember(activeSuppliers, recentFallbackCompanies, searchQuery) {
        val knownLower = activeSuppliers.map { it.companyName.trim().lowercase(Locale.US) }.toSet()
        val extraLegacy = recentFallbackCompanies
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.lowercase(Locale.US) !in knownLower }
            .distinctBy { it.lowercase(Locale.US) }
            .map { SupplierEntity(id = 0L, companyName = it) }

        val combined = activeSuppliers + extraLegacy
        val q = searchQuery.trim()
        if (q.isEmpty()) combined
        else combined.filter { sup ->
            sup.companyName.contains(q, ignoreCase = true) ||
                sup.contactPerson.contains(q, ignoreCase = true) ||
                sup.mobileNumber.contains(q, ignoreCase = true) ||
                sup.trnVatNumber.contains(q, ignoreCase = true)
        }
    }

    val selectedEntity = remember(selectedCompanyName, activeSuppliers) {
        activeSuppliers.firstOrNull { it.companyName.equals(selectedCompanyName.trim(), ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shared_supplier_picker"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Purchase Company / Supplier",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else DeepNavyText
            )
            if (onCreateNewSupplier != null) {
                Surface(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color = BrandGreenPrimary,
                    modifier = Modifier.testTag("supplier_create_new_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Create New Company",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Create New Company",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Selected Supplier Badge
        if (selectedCompanyName.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) BrandGreenPrimary.copy(alpha = 0.22f) else BrandGreenContainer,
                border = BorderStroke(1.2.dp, BrandGreenPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_supplier_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Selected supplier",
                            tint = if (isDark) ArcticWhite else BrandGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedCompanyName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ArcticWhite else BrandGreenOnContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                selectedEntity?.contactPerson?.takeIf { it.isNotBlank() },
                                selectedEntity?.mobileNumber?.takeIf { it.isNotBlank() },
                                selectedEntity?.trnVatNumber?.takeIf { it.isNotBlank() }?.let { "TRN: $it" }
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { onSelectCompany("") },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear selected supplier",
                            tint = if (isDark) ArcticWhite else BrandGreenOnContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Searchable supplier selection input (also allows typing a company name directly)
        OutlinedTextField(
            value = searchQuery.ifEmpty { selectedCompanyName },
            onValueChange = { input ->
                if (input.length <= 120) {
                    searchQuery = input
                    onSelectCompany(input)
                }
            },
            label = { Text("Search or Select Saved Supplier") },
            placeholder = { Text("Search by company, contact, mobile, or TRN...") },
            leadingIcon = {
                Icon(Icons.Default.Business, contentDescription = "Supplier search")
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty() || selectedCompanyName.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            searchQuery = ""
                            onSelectCompany("")
                        }
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear supplier search", modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tx_purchase_company_input")
        )

        // Saved suppliers list
        if (mergedSuggestions.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) ObsidianSurface else PureWhite,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 156.dp)
                    .testTag("supplier_picker_list")
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        mergedSuggestions,
                        key = { "${it.id}_${it.companyName.lowercase(Locale.US)}" }
                    ) { supplier ->
                        val isSelected = selectedCompanyName.equals(supplier.companyName, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                RoyalElectricBlue.copy(alpha = if (isDark) 0.28f else 0.14f)
                            } else {
                                Color.Transparent
                            },
                            border = if (isSelected) BorderStroke(1.dp, RoyalElectricBlue) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCompany(supplier.companyName)
                                    searchQuery = ""
                                }
                                .testTag("supplier_option_${supplier.companyName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = supplier.companyName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isDark) ArcticWhite else DeepNavyText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOfNotNull(
                                        supplier.contactPerson.takeIf { it.isNotBlank() },
                                        supplier.mobileNumber.takeIf { it.isNotBlank() },
                                        supplier.trnVatNumber.takeIf { it.isNotBlank() }?.let { "TRN $it" }
                                    ).joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = RoyalElectricBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (searchQuery.isNotBlank()) {
            Text(
                text = "No saved supplier matches \"$searchQuery\". Tap \"Create New Company\" to save permanently.",
                style = MaterialTheme.typography.labelSmall,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
            )
        }
    }

    if (showCreateDialog && onCreateNewSupplier != null) {
        CreateOrEditSupplierDialog(
            initialSupplier = null,
            prefillCompanyName = searchQuery.ifBlank { selectedCompanyName },
            existingSuppliers = suppliers,
            onDismiss = { showCreateDialog = false },
            onSave = { form ->
                onCreateNewSupplier(form) { saved ->
                    onSelectCompany(saved.companyName)
                    searchQuery = ""
                }
                showCreateDialog = false
            }
        )
    }
}

/**
 * Create New Company / Edit Supplier Form with all 8 required fields:
 * 1. Company Name (Required)
 * 2. Contact Person
 * 3. Mobile Number
 * 4. WhatsApp Number
 * 5. Email
 * 6. Address
 * 7. TRN / VAT Number
 * 8. Notes
 */
@Composable
fun CreateOrEditSupplierDialog(
    initialSupplier: SupplierEntity?,
    prefillCompanyName: String = "",
    existingSuppliers: List<SupplierEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (SupplierFormInput) -> Unit
) {
    val isEdit = initialSupplier != null
    var companyName by remember(initialSupplier?.id) {
        mutableStateOf(initialSupplier?.companyName ?: prefillCompanyName)
    }
    var contactPerson by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.contactPerson ?: "") }
    var mobileNumber by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.mobileNumber ?: "") }
    var whatsAppNumber by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.whatsAppNumber ?: "") }
    var email by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.email ?: "") }
    var address by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.address ?: "") }
    var trnVatNumber by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.trnVatNumber ?: "") }
    var notes by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.notes ?: "") }
    var isActive by remember(initialSupplier?.id) { mutableStateOf(initialSupplier?.isActive ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .heightIn(max = 720.dp)
                .testTag("supplier_editor_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SignatureAccentHairline(height = 2.5.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEdit) "Edit Supplier Details" else "Create New Company",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isEdit) {
                                    "Updates Supplier Master only • Historical purchase snapshots remain intact"
                                } else {
                                    "Saved permanently & shared across Full Purchase and Purchase Empty"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = {
                                if (it.length <= 120) {
                                    companyName = it
                                    validationError = null
                                }
                            },
                            label = { Text("Company Name *") },
                            placeholder = { Text("e.g., Emirates Gas Plant LLC") },
                            leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                            singleLine = true,
                            isError = validationError != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_field_company_name")
                        )

                        OutlinedTextField(
                            value = contactPerson,
                            onValueChange = { if (it.length <= 100) contactPerson = it },
                            label = { Text("Contact Person") },
                            placeholder = { Text("e.g., Ahmed Al Mansoori") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_field_contact_person")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = mobileNumber,
                                onValueChange = { if (it.length <= 32) mobileNumber = it },
                                label = { Text("Mobile Number") },
                                placeholder = { Text("+971 50 ...") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("supplier_field_mobile")
                            )
                            OutlinedTextField(
                                value = whatsAppNumber,
                                onValueChange = { if (it.length <= 32) whatsAppNumber = it },
                                label = { Text("WhatsApp Number") },
                                placeholder = { Text("+971 50 ...") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("supplier_field_whatsapp")
                            )
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { if (it.length <= 120) email = it },
                            label = { Text("Email") },
                            placeholder = { Text("orders@supplier.ae") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_field_email")
                        )

                        OutlinedTextField(
                            value = address,
                            onValueChange = { if (it.length <= 240) address = it },
                            label = { Text("Address") },
                            placeholder = { Text("Industrial Area, Sharjah / Dubai, UAE") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_field_address")
                        )

                        OutlinedTextField(
                            value = trnVatNumber,
                            onValueChange = { if (it.length <= 60) trnVatNumber = it },
                            label = { Text("TRN / VAT Number") },
                            placeholder = { Text("e.g., 100456789000003") },
                            leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_field_trn")
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { if (it.length <= 300) notes = it },
                            label = { Text("Notes") },
                            placeholder = { Text("Delivery schedule, credit terms, remarks...") },
                            leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supplier_field_notes")
                        )

                        if (isEdit) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isActive) "Active Supplier" else "Archived Supplier",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Switch(checked = isActive, onCheckedChange = { isActive = it })
                            }
                        }
                    }

                    validationError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ErrorDarkRed,
                            modifier = Modifier.testTag("supplier_form_error")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("supplier_form_cancel_btn")
                        ) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = {
                                val cleanName = companyName.trim()
                                if (cleanName.isBlank()) {
                                    validationError = "Company Name is required."
                                    return@Button
                                }
                                val dup = existingSuppliers.firstOrNull {
                                    it.id != (initialSupplier?.id ?: -1L) &&
                                        it.companyName.trim().equals(cleanName, ignoreCase = true)
                                }
                                if (dup != null) {
                                    validationError = "Supplier \"${dup.companyName}\" already exists."
                                    return@Button
                                }
                                onSave(
                                    SupplierFormInput(
                                        companyName = cleanName,
                                        contactPerson = contactPerson.trim(),
                                        mobileNumber = mobileNumber.trim(),
                                        whatsAppNumber = whatsAppNumber.trim(),
                                        email = email.trim(),
                                        address = address.trim(),
                                        trnVatNumber = trnVatNumber.trim(),
                                        notes = notes.trim(),
                                        isActive = isActive
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            modifier = Modifier.testTag("supplier_form_save_btn")
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Admin Supplier Master Management panel:
 * - Search suppliers
 * - Create New Company / Edit existing supplier
 * - View supplier-wise purchase history & open linked purchase transactions
 */
@Composable
fun SupplierManagementSection(
    suppliers: List<SupplierEntity>,
    allTransactions: List<TransactionDisplayItem>,
    onAddSupplier: (SupplierFormInput) -> Unit,
    onUpdateSupplier: (Long, SupplierFormInput) -> Unit,
    isAdmin: Boolean = true,
    onToggleSupplierActive: ((SupplierEntity, Boolean) -> Unit)? = null,
    onDeleteOrArchiveSupplier: ((SupplierEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var deletingSupplier by remember { mutableStateOf<Pair<SupplierEntity, Int>?>(null) }
    var historySupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    val purchaseTransactions = remember(allTransactions) {
        allTransactions.filter {
            it.transaction.type == TransactionType.STORE_PURCHASE_FULL ||
                it.transaction.type == TransactionType.STORE_PURCHASE_EMPTY ||
                it.transaction.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE
        }
    }

    val filteredSuppliers = remember(suppliers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) suppliers
        else suppliers.filter { s ->
            s.companyName.contains(q, ignoreCase = true) ||
                s.contactPerson.contains(q, ignoreCase = true) ||
                s.mobileNumber.contains(q, ignoreCase = true) ||
                s.trnVatNumber.contains(q, ignoreCase = true) ||
                s.address.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("supplier_management_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LuxuryGlassCard(
            shape = RoundedCornerShape(18.dp),
            accentGlow = RoyalElectricBlue,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shared Supplier Master (${suppliers.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) ArcticWhite else DeepNavyText
                        )
                        Text(
                            text = "Shared across Full Cylinder Purchase & Purchase Empty",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                        )
                    }
                    if (isAdmin) {
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("admin_add_supplier_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Company", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MetallicOrange.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MetallicOrange.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("supplier_view_only_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "View-Only Access",
                                    tint = MetallicOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "View Only",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MetallicOrange
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search supplier name, contact, mobile, TRN...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search suppliers") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear supplier search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_supplier_search_field")
                )
            }
        }

        if (filteredSuppliers.isEmpty()) {
            LuxuryGlassCard(
                shape = RoundedCornerShape(16.dp),
                accentGlow = RoyalElectricBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (searchQuery.isBlank()) {
                        "No suppliers saved yet. Tap \"New Company\" to add your first gas supplier."
                    } else {
                        "No suppliers match \"$searchQuery\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            filteredSuppliers.forEach { supplier ->
                val linkedTxs = remember(purchaseTransactions, supplier.companyName) {
                    purchaseTransactions.filter {
                        it.transaction.purchaseCompanyName.trim().equals(supplier.companyName.trim(), ignoreCase = true)
                    }
                }
                val totalFullQty = linkedTxs
                    .filter { it.transaction.type == TransactionType.STORE_PURCHASE_FULL }
                    .sumOf { it.transaction.quantity }
                val totalEmptyQty = linkedTxs
                    .filter { it.transaction.type == TransactionType.STORE_PURCHASE_EMPTY }
                    .sumOf { it.transaction.quantity }

                LuxuryGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    accentGlow = if (supplier.isActive) RoyalElectricBlue else MetallicOrange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_card_${supplier.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = supplier.companyName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) ArcticWhite else DeepNavyText
                                    )
                                    if (!supplier.isActive) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MetallicOrange.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = "ARCHIVED",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MetallicOrange,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                val contactLine = listOfNotNull(
                                    supplier.contactPerson.takeIf { it.isNotBlank() },
                                    supplier.mobileNumber.takeIf { it.isNotBlank() },
                                    supplier.trnVatNumber.takeIf { it.isNotBlank() }?.let { "TRN: $it" }
                                ).joinToString(" • ")
                                if (contactLine.isNotBlank()) {
                                    Text(
                                        text = contactLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                    )
                                }
                                if (supplier.address.isNotBlank()) {
                                    Text(
                                        text = supplier.address,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isAdmin) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(
                                        onClick = { editingSupplier = supplier },
                                        modifier = Modifier.testTag("supplier_edit_btn_${supplier.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit ${supplier.companyName}",
                                            tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                                        )
                                    }
                                    if (onToggleSupplierActive != null) {
                                        IconButton(
                                            onClick = { onToggleSupplierActive(supplier, !supplier.isActive) },
                                            modifier = Modifier.testTag("supplier_archive_toggle_btn_${supplier.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (supplier.isActive) Icons.Default.Archive else Icons.Default.Restore,
                                                contentDescription = if (supplier.isActive) "Archive ${supplier.companyName}" else "Restore ${supplier.companyName}",
                                                tint = if (supplier.isActive) MetallicOrange else BrandGreenPrimary
                                            )
                                        }
                                    }
                                    if (onDeleteOrArchiveSupplier != null) {
                                        IconButton(
                                            onClick = { deletingSupplier = supplier to linkedTxs.size },
                                            modifier = Modifier.testTag("supplier_delete_btn_${supplier.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete or archive ${supplier.companyName}",
                                                tint = ErrorDarkRed
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Entries: ${linkedTxs.size} • Full: $totalFullQty • Empty: $totalEmptyQty",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) ElectricBlueGlow else RoyalElectricBlue
                            )
                            TextButton(
                                onClick = { historySupplier = supplier },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("supplier_history_btn_${supplier.id}")
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Purchase History", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (isAdmin && showCreateDialog) {
        CreateOrEditSupplierDialog(
            initialSupplier = null,
            existingSuppliers = suppliers,
            onDismiss = { showCreateDialog = false },
            onSave = { form ->
                onAddSupplier(form)
                showCreateDialog = false
            }
        )
    }

    if (isAdmin) {
        editingSupplier?.let { sup ->
            CreateOrEditSupplierDialog(
                initialSupplier = sup,
                existingSuppliers = suppliers,
                onDismiss = { editingSupplier = null },
                onSave = { form ->
                    onUpdateSupplier(sup.id, form)
                    editingSupplier = null
                }
            )
        }

        deletingSupplier?.let { (sup, linkedCount) ->
            AlertDialog(
                onDismissRequest = { deletingSupplier = null },
                title = {
                    Text(
                        text = if (linkedCount > 0) "Archive Supplier Safely?" else "Delete Unused Supplier?",
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                text = {
                    Text(
                        text = if (linkedCount > 0) {
                            "\"${sup.companyName}\" has $linkedCount linked purchase transaction(s). " +
                                "To protect your historical purchase records, it will be safely archived (deactivated) instead of permanently deleted."
                        } else {
                            "\"${sup.companyName}\" has no linked purchase transactions and can be permanently removed from Supplier Master."
                        }
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onDeleteOrArchiveSupplier?.invoke(sup)
                            deletingSupplier = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (linkedCount > 0) MetallicOrange else ErrorDarkRed
                        ),
                        modifier = Modifier.testTag("supplier_confirm_delete_archive_btn")
                    ) {
                        Text(if (linkedCount > 0) "Archive Safely" else "Delete", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingSupplier = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    historySupplier?.let { sup ->
        val linked = purchaseTransactions.filter {
            it.transaction.purchaseCompanyName.trim().equals(sup.companyName.trim(), ignoreCase = true)
        }
        SupplierPurchaseHistoryDialog(
            supplier = sup,
            transactions = linked,
            onDismiss = { historySupplier = null }
        )
    }
}

/**
 * Supplier-Wise Purchase History dialog with clickable linked purchase transactions.
 */
@Composable
fun SupplierPurchaseHistoryDialog(
    supplier: SupplierEntity,
    transactions: List<TransactionDisplayItem>,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var inspectingTx by remember { mutableStateOf<TransactionDisplayItem?>(null) }

    val totalFull = transactions
        .filter { it.transaction.type == TransactionType.STORE_PURCHASE_FULL }
        .sumOf { it.transaction.quantity }
    val totalEmpty = transactions
        .filter { it.transaction.type == TransactionType.STORE_PURCHASE_EMPTY }
        .sumOf { it.transaction.quantity }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
                .testTag("supplier_history_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SignatureAccentHairline(height = 2.5.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = supplier.companyName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ArcticWhite else DeepNavyText
                            )
                            Text(
                                text = "Supplier Purchase History • ${transactions.size} linked transaction(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close history")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoyalElectricBlue.copy(alpha = if (isDark) 0.2f else 0.09f),
                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Full Purchased", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                                Text(totalFull.toString(), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold, color = BrandGreenPrimary)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Empty Purchased", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                                Text(totalEmpty.toString(), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold, color = MetallicOrange)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Entries", style = MaterialTheme.typography.labelSmall, color = if (isDark) TextSecondaryDark else DarkSlateSecondary)
                                Text(transactions.size.toString(), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold, color = RoyalElectricBlue)
                            }
                        }
                    }

                    if (transactions.isEmpty()) {
                        Text(
                            text = "No purchase transactions recorded yet for ${supplier.companyName}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(transactions, key = { it.transaction.id }) { item ->
                                val tx = item.transaction
                                val timeStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(tx.timestamp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) ObsidianSurface else PureWhite,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { inspectingTx = item }
                                        .testTag("supplier_linked_tx_${tx.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${item.productName} • Qty ${tx.quantity}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) ArcticWhite else DeepNavyText
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (tx.type == TransactionType.STORE_PURCHASE_FULL) {
                                                    BrandGreenPrimary.copy(alpha = 0.16f)
                                                } else {
                                                    MetallicOrange.copy(alpha = 0.16f)
                                                }
                                            ) {
                                                Text(
                                                    text = tx.type.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (tx.type == TransactionType.STORE_PURCHASE_FULL) BrandGreenPrimary else MetallicOrange,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${tx.businessDate} • $timeStr • By ${tx.staffName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                        )
                                        if (tx.notes.isNotBlank()) {
                                            Text(
                                                text = "Notes: ${tx.notes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(onClick = onDismiss) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    inspectingTx?.let { item ->
        val tx = item.transaction
        val formattedTime = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(tx.timestamp))
        AlertDialog(
            onDismissRequest = { inspectingTx = null },
            title = { Text("Purchase Transaction #${tx.id}", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Supplier Snapshot: ${tx.purchaseCompanyName}", fontWeight = FontWeight.Bold)
                    Text("Type: ${tx.type.label}")
                    Text("Product: ${item.productName} (${item.productCategory.displayName})")
                    Text("Quantity: ${tx.quantity}")
                    Text("Business Date: ${tx.businessDate}")
                    Text("Recorded At: $formattedTime")
                    Text("Recorded By: ${tx.staffName}")
                    if (tx.notes.isNotBlank()) {
                        Text("Notes / Invoice: ${tx.notes}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { inspectingTx = null }) { Text("Close") }
            }
        )
    }
}
