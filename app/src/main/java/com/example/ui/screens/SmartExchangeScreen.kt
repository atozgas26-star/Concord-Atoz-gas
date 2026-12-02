package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.QrOperationCategory
import com.example.data.model.SmartExchangeCalculator
import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.UserRole
import com.example.data.repository.SmartExchangeCoordinator
import com.example.ui.components.BrandHeaderBanner
import com.example.ui.components.EnterpriseExpandableSection
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.LiveQrCameraScannerBox
import com.example.ui.components.QrProductSelectorSection
import com.example.ui.components.RoleHeaderPalettes
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.TextSecondaryDark
import com.example.util.StaffGuideLanguage
import com.example.util.StaffVoiceGuidanceController
import com.example.util.StaffVoicePrompt
import com.example.util.rememberStaffVoiceGuidance
import kotlinx.coroutines.launch

private enum class SmartExchangeCameraTarget { FULL, EMPTY, NONE }

/**
 * Dedicated **C&A SMART EXCHANGE** module (Sections 3–10).
 * Combines Full Cylinder Sale/Delivery, Empty Cylinder Return, Automatic Empty Pending Calculation,
 * Add Pending, One Atomic Save Entry, Future Pending Empty Return (Manual Search + QR Identification),
 * and Read-Only History & Pending List inside one unified module.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartExchangeScreen(
    viewerRole: UserRole,
    actorDisplayName: String,
    staffPermissions: Set<StaffFeaturePermission>,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    assignedVehicleId: Long?,
    knownCustomerNames: List<String>,
    pendingRecords: List<CustomerEmptyPendingRecordEntity>,
    auditEvents: List<QrSmartAuditEventEntity>,
    onValidateFullQr: suspend (
        rawQr: String,
        selectedProductIds: Set<Long>,
        alreadyScannedFull: Set<String>,
        alreadyScannedEmpty: Set<String>,
        sourceVehicleId: Long?
    ) -> BatchScanItemResult,
    onValidateEmptyQr: suspend (
        rawQr: String,
        selectedProductIds: Set<Long>,
        alreadyScannedEmpty: Set<String>,
        alreadyScannedFull: Set<String>
    ) -> BatchScanItemResult,
    onCommitSmartExchange: (
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        addPendingConfirmed: Boolean,
        sourceVehicleId: Long?,
        notes: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onValidatePendingReturnQr: suspend (
        rawQr: String,
        selectedProductIds: Set<Long>,
        alreadyScannedItems: List<SmartExchangePendingReturnScanItem>,
        selectedPendingRecordId: Long?
    ) -> SmartExchangePendingReturnScanItem,
    onCommitPendingReturnBatch: (
        selectedProductIds: Set<Long>,
        acceptedItems: List<SmartExchangePendingReturnScanItem>,
        sourceVehicleId: Long?,
        notes: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onGenerateReplacementQrsInline: ((
        productId: Long,
        count: Int,
        oldQr: String,
        customerName: String,
        vehicleId: Long?,
        reason: String,
        onGenerated: (List<String>) -> Unit
    ) -> Unit)? = null,
    onOpenQrOperationCategory: ((QrOperationCategory) -> Unit)? = null,
    onOpenReturnHistory: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val isDark = LocalIsDarkTheme.current
    val hasViewAccess = SmartExchangeCoordinator.hasViewAccess(viewerRole, staffPermissions)
    val hasWriteAccess = SmartExchangeCoordinator.hasWriteAccess(viewerRole, staffPermissions)
    val isReadOnly = !hasWriteAccess && hasViewAccess

    // Staff-friendly optional voice guidance + bilingual English/Tamil support (extensible via StaffGuideLanguage)
    val voiceController = rememberStaffVoiceGuidance()
    var voiceEnabled by remember { mutableStateOf(false) }
    var guideLanguage by remember { mutableStateOf(StaffGuideLanguage.ENGLISH) }

    // Tabs: Write-enabled users get [Smart Exchange, Pending Return, History & Pending];
    // Owner View & Supervisor get strictly [History & Pending] (View-Only).
    var selectedTab by remember(hasWriteAccess) { mutableIntStateOf(if (hasWriteAccess) 0 else 2) }

    val openPendingCount = remember(pendingRecords) {
        pendingRecords.count { it.emptyPendingQty > 0 && it.status != "CLEARED" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}

        Column(modifier = Modifier.fillMaxSize()) {
            BrandHeaderBanner(
                title = if (guideLanguage == StaffGuideLanguage.TAMIL) "ஸ்மார்ட் எக்ஸ்சேஞ்ச்" else "C&A SMART EXCHANGE",
                subtitle = when {
                    !hasViewAccess -> "Permission Required"
                    isReadOnly -> "${viewerRole.displayLabel} • View-Only Access • $openPendingCount Open Pending"
                    guideLanguage == StaffGuideLanguage.TAMIL -> "முழு + காலி + நிலுவை QR ஸ்கேன் • $actorDisplayName"
                    else -> "Full Sale + Empty Return + Auto Pending • $actorDisplayName"
                },
                headerGradient = when (viewerRole) {
                    UserRole.ADMIN -> RoleHeaderPalettes.AdminGradient
                    UserRole.STAFF -> RoleHeaderPalettes.StaffGradient
                    else -> RoleHeaderPalettes.OwnerGradient
                },
                accentBarColor = when (viewerRole) {
                    UserRole.ADMIN -> RoleHeaderPalettes.AdminAccent
                    UserRole.STAFF -> RoleHeaderPalettes.StaffAccent
                    else -> RoleHeaderPalettes.OwnerAccent
                },
                trailingContent = {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("smart_exchange_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    }
                }
            )

            if (hasWriteAccess) {
                Surface(
                    color = if (isDark) Color(0xFF132238) else Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                guideLanguage = if (guideLanguage == StaffGuideLanguage.ENGLISH) {
                                    StaffGuideLanguage.TAMIL
                                } else {
                                    StaffGuideLanguage.ENGLISH
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = RoyalElectricBlue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("smart_exchange_lang_toggle")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (guideLanguage == StaffGuideLanguage.TAMIL) "தமிழ் / EN" else "EN / தமிழ்",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = {
                                val next = !voiceEnabled
                                voiceEnabled = next
                                if (next) {
                                    voiceController.speak(StaffVoicePrompt.SCAN_CYLINDER, guideLanguage, enabled = true)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (voiceEnabled) BrandGreenPrimary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (voiceEnabled) BrandGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("smart_exchange_voice_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = if (voiceEnabled) "Voice Guidance On" else "Voice Guidance Off",
                                    tint = if (voiceEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (guideLanguage == StaffGuideLanguage.TAMIL) {
                                        if (voiceEnabled) "குரல் ON" else "குரல் OFF"
                                    } else {
                                        if (voiceEnabled) "Voice ON" else "Voice OFF"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (voiceEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (!hasViewAccess) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Restricted",
                        tint = CategoryMetallicOrange,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "C&A Smart Exchange Restricted",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Ask Admin to enable the 'C&A Smart Exchange' permission for your Staff account inside Security Center.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onBack, modifier = Modifier.testTag("smart_exchange_restricted_back")) {
                        Text("Return to Dashboard")
                    }
                }
                return@Column
            }

            if (hasWriteAccess) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Smart Exchange", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("smart_exchange_tab_exchange")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Pending Return ($openPendingCount)", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("smart_exchange_tab_pending_return")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("History", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("smart_exchange_tab_history")
                    )
                }
            } else {
                Surface(
                    color = CategoryMetallicOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CategoryMetallicOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = CategoryMetallicOrange)
                        Text(
                            text = "${viewerRole.displayLabel} View-Only Mode — View Smart Exchange transactions, Full/Empty summaries, and Customer Empty Pending records. Editing and saving are disabled.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> SmartExchangeUnifiedWorkflowContent(
                    viewerRole = viewerRole,
                    products = products,
                    vehicles = vehicles,
                    assignedVehicleId = assignedVehicleId,
                    knownCustomerNames = knownCustomerNames,
                    pendingRecords = pendingRecords,
                    guideLanguage = guideLanguage,
                    voiceEnabled = voiceEnabled,
                    voiceController = voiceController,
                    onValidateFullQr = onValidateFullQr,
                    onValidateEmptyQr = onValidateEmptyQr,
                    onCommitSmartExchange = onCommitSmartExchange,
                    onGenerateReplacementQrsInline = onGenerateReplacementQrsInline,
                    onOpenQrOperationCategory = onOpenQrOperationCategory,
                    onOpenExchangeHistory = {
                        if (onOpenReturnHistory != null) {
                            onOpenReturnHistory()
                        } else {
                            selectedTab = 2
                        }
                    }
                )
                1 -> SmartExchangePendingReturnTabContent(
                    viewerRole = viewerRole,
                    products = products,
                    vehicles = vehicles,
                    assignedVehicleId = assignedVehicleId,
                    pendingRecords = pendingRecords,
                    onValidatePendingReturnQr = onValidatePendingReturnQr,
                    onCommitPendingReturnBatch = onCommitPendingReturnBatch
                )
                else -> SmartExchangeHistoryAndPendingTabContent(
                    pendingRecords = pendingRecords,
                    auditEvents = auditEvents
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartExchangeUnifiedWorkflowContent(
    viewerRole: UserRole,
    products: List<ProductEntity>,
    vehicles: List<VehicleEntity>,
    assignedVehicleId: Long?,
    knownCustomerNames: List<String>,
    pendingRecords: List<CustomerEmptyPendingRecordEntity>,
    guideLanguage: StaffGuideLanguage,
    voiceEnabled: Boolean,
    voiceController: StaffVoiceGuidanceController,
    onValidateFullQr: suspend (String, Set<Long>, Set<String>, Set<String>, Long?) -> BatchScanItemResult,
    onValidateEmptyQr: suspend (String, Set<Long>, Set<String>, Set<String>) -> BatchScanItemResult,
    onCommitSmartExchange: (
        String, String, Set<Long>, Set<Long>, List<String>, List<String>, Boolean, Long?, String, () -> Unit
    ) -> Unit,
    onGenerateReplacementQrsInline: ((Long, Int, String, String, Long?, String, (List<String>) -> Unit) -> Unit)? = null,
    onOpenQrOperationCategory: ((QrOperationCategory) -> Unit)? = null,
    onOpenExchangeHistory: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // For Admin: null = Main Store dispatch, or choose any Vehicle; for Staff: defaults to assigned vehicle.
    var sourceVehicleId by remember(viewerRole, assignedVehicleId) {
        mutableStateOf(if (viewerRole == UserRole.STAFF) assignedVehicleId else null)
    }

    // Step 2 & 3: Full Cylinder product selection + scanning
    var selectedFullProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var fullManualQr by remember { mutableStateOf("") }
    val fullScannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var fullFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    // Step 5: Empty Cylinder product selection + scanning (same screen!)
    var selectedEmptyProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var emptyManualQr by remember { mutableStateOf("") }
    val emptyScannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var emptyFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var activeCamera by remember { mutableStateOf(SmartExchangeCameraTarget.FULL) }
    var addPendingPrepared by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val acceptedFull = fullScannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
    val acceptedEmpty = emptyScannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
    val acceptedFullQrSet = acceptedFull.map { it.qrCodeId }.toSet()
    val acceptedEmptyQrSet = acceptedEmpty.map { it.qrCodeId }.toSet()

    val summary = remember(acceptedFull.toList(), acceptedEmpty.toList()) {
        SmartExchangeCalculator.computeSummary(acceptedFull, acceptedEmpty)
    }

    // Reset Add Pending confirmation whenever pending counts change so staff always verifies the latest pending summary
    LaunchedEffect(summary.emptyPendingTotal, summary.fullDeliveredTotal, summary.emptyReturnedTotal) {
        if (summary.emptyPendingTotal == 0 || summary.hasExcessEmptyError) {
            addPendingPrepared = false
        }
    }

    val customerSuggestions = remember(knownCustomerNames, pendingRecords) {
        (pendingRecords.map { it.customerName to it.customerPhone } + knownCustomerNames.map { it to "" })
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first.trim().lowercase() }
            .take(8)
    }

    var visualOpsExpanded by remember(viewerRole) { mutableStateOf(viewerRole == UserRole.STAFF) }

    fun scanFullQr(raw: String) {
        if (raw.isBlank()) return
        if (selectedFullProductIds.isEmpty()) {
            fullFeedback = true to "Select at least one gas product before scanning Full cylinders."
            voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
            return
        }
        scope.launch {
            val res = onValidateFullQr(
                raw.trim(),
                selectedFullProductIds,
                acceptedFullQrSet,
                acceptedEmptyQrSet,
                sourceVehicleId
            )
            fullScannedItems.add(0, res)
            fullFeedback = if (res.status == BatchScanStatus.ACCEPTED) {
                voiceController.speak(StaffVoicePrompt.FULL_RECEIVED, guideLanguage, voiceEnabled)
                false to "Full Accepted: ${res.qrCodeId} • ${res.productName} (${res.cylinderSize})"
            } else {
                voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
                true to "${res.status.label}: ${res.qrCodeId} — ${res.reason}"
            }
            addPendingPrepared = false
        }
    }

    fun scanEmptyQr(raw: String) {
        if (raw.isBlank()) return
        if (selectedEmptyProductIds.isEmpty()) {
            emptyFeedback = true to "Select at least one Empty Cylinder product before scanning."
            voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
            return
        }
        scope.launch {
            val res = onValidateEmptyQr(
                raw.trim(),
                selectedEmptyProductIds,
                acceptedEmptyQrSet,
                acceptedFullQrSet
            )
            emptyScannedItems.add(0, res)
            emptyFeedback = if (res.status == BatchScanStatus.ACCEPTED) {
                voiceController.speak(StaffVoicePrompt.EMPTY_RECEIVED, guideLanguage, voiceEnabled)
                false to "Empty Accepted: ${res.qrCodeId} • ${res.productName} (${res.cylinderSize})"
            } else {
                voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
                true to "${res.status.label}: ${res.qrCodeId} — ${res.reason}"
            }
            addPendingPrepared = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_exchange_workflow_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. STAFF-FRIENDLY QR-FIRST VISUAL OPERATIONS HUB (All 11 Icon-First Operation Cards)
        item(key = "se_visual_staff_operations_hub") {
            EnterpriseExpandableSection(
                title = if (guideLanguage == StaffGuideLanguage.TAMIL) {
                    "விரைவு QR செயல்பாடுகள் (11)"
                } else {
                    "Visual QR Operations (11 Scan Actions)"
                },
                subtitle = if (guideLanguage == StaffGuideLanguage.TAMIL) {
                    "படத்தை தட்டி உடனே QR ஸ்கேன் செய்யவும்"
                } else {
                    "Tap any icon card to scan cylinder QR immediately • Minimal typing"
                },
                icon = Icons.Default.QrCodeScanner,
                accentColor = BrandGreenPrimary,
                badgeText = if (voiceEnabled) "VOICE ON" else "QR-FIRST",
                expanded = visualOpsExpanded,
                onToggle = { visualOpsExpanded = !visualOpsExpanded },
                headerTestTag = "smart_exchange_visual_ops_hub"
            ) {
                StaffVisualOperationsHubGrid(
                    language = guideLanguage,
                    onSelectOperation = { op ->
                        voiceController.speak(StaffVoicePrompt.SCAN_CYLINDER, guideLanguage, voiceEnabled)
                        when {
                            op == QrOperationCategory.STAFF_EXCHANGE_HISTORY -> onOpenExchangeHistory()
                            onOpenQrOperationCategory != null -> onOpenQrOperationCategory(op)
                            op == QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER ||
                                op == QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE -> {
                                activeCamera = SmartExchangeCameraTarget.EMPTY
                                visualOpsExpanded = false
                            }
                            else -> {
                                activeCamera = SmartExchangeCameraTarget.FULL
                                visualOpsExpanded = false
                            }
                        }
                    }
                )
            }
        }

        // 1. CUSTOMER SELECTION
        item(key = "se_step_1_customer") {
            SmartExchangeStepCard(stepNumber = "1", title = "Customer Selection", accentColor = RoyalElectricBlue) {
                if (customerSuggestions.isNotEmpty()) {
                    Text("Quick Select Customer", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        customerSuggestions.forEach { (name, phone) ->
                            FilterChip(
                                selected = customerName.equals(name, ignoreCase = true),
                                onClick = {
                                    customerName = name
                                    if (phone.isNotBlank()) customerPhone = phone
                                },
                                label = { Text(name, maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Customer Name *") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_exchange_customer_name")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Customer Mobile Number") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_exchange_customer_phone")
                )
                if (viewerRole == UserRole.ADMIN && vehicles.isNotEmpty()) {
                    Text("Dispatch / Return Source", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = sourceVehicleId == null,
                            onClick = { sourceVehicleId = null },
                            label = { Text("Main Store") }
                        )
                        vehicles.forEach { v ->
                            FilterChip(
                                selected = sourceVehicleId == v.id,
                                onClick = { sourceVehicleId = v.id },
                                label = { Text(v.name) }
                            )
                        }
                    }
                }
            }
        }

        // 2. FULL CYLINDER PRODUCT SELECTION (MANDATORY)
        item(key = "se_step_2_full_products") {
            QrProductSelectorSection(
                title = "2. Select Full Cylinder Products (Mandatory)",
                subtitle = "Select one or multiple LPG / Industrial products to unlock Full QR scanning",
                products = products,
                selectedProductIds = selectedFullProductIds,
                onToggleProduct = { id ->
                    selectedFullProductIds = if (id in selectedFullProductIds) selectedFullProductIds - id else selectedFullProductIds + id
                    if (selectedFullProductIds.isNotEmpty() && activeCamera == SmartExchangeCameraTarget.NONE) {
                        activeCamera = SmartExchangeCameraTarget.FULL
                    }
                },
                onClearSelection = { selectedFullProductIds = emptySet() },
                accentColor = RoyalElectricBlue,
                tagPrefix = "smart_exchange_full_product"
            )
        }

        // 3. FULL CYLINDER MULTIPLE QR SCANNER
        item(key = "se_step_3_full_scanner") {
            val canScanFull = selectedFullProductIds.isNotEmpty()
            SmartExchangeStepCard(stepNumber = "3", title = "Full Cylinder QR Scanner", accentColor = RoyalElectricBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (canScanFull) "Ready to scan multiple Full Cylinders" else "Locked — select Full product(s) above",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canScanFull) BrandGreenPrimary else CategoryMetallicOrange,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = {
                            activeCamera = if (activeCamera == SmartExchangeCameraTarget.FULL) SmartExchangeCameraTarget.NONE else SmartExchangeCameraTarget.FULL
                        },
                        enabled = canScanFull,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (activeCamera == SmartExchangeCameraTarget.FULL) "Pause Camera" else "Use Camera")
                    }
                }
                if (activeCamera == SmartExchangeCameraTarget.FULL) {
                    LiveQrCameraScannerBox(
                        accentColor = RoyalElectricBlue,
                        isScanningActive = canScanFull,
                        onQrCodeDetected = { raw -> scanFullQr(raw) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = fullManualQr,
                        onValueChange = { fullManualQr = it.uppercase() },
                        enabled = canScanFull,
                        label = { Text(if (canScanFull) "Full Cylinder QR Serial" else "Select Product to Unlock") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_exchange_full_qr_input")
                    )
                    Button(
                        onClick = {
                            val code = fullManualQr.trim()
                            if (code.isNotBlank()) {
                                scanFullQr(code)
                                fullManualQr = ""
                            }
                        },
                        enabled = canScanFull && fullManualQr.isNotBlank(),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("smart_exchange_full_qr_scan_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Full QR")
                        Spacer(Modifier.width(4.dp))
                        Text("Scan", fontWeight = FontWeight.Bold)
                    }
                }
                fullFeedback?.let { (isErr, msg) ->
                    SmartExchangeAlertBanner(isError = isErr, message = msg)
                }
            }
        }

        // 4. FULL CYLINDER SCANNED SUMMARY
        item(key = "se_step_4_full_summary") {
            SmartExchangeStepCard(stepNumber = "4", title = "Full Cylinder Scanned Summary", accentColor = RoyalElectricBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Full Cylinders Delivered: ${summary.fullDeliveredTotal}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalElectricBlue
                    )
                    if (fullScannedItems.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                fullScannedItems.clear()
                                fullFeedback = null
                                addPendingPrepared = false
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (summary.fullBreakdown.isEmpty()) {
                    Text(
                        text = "No Full Cylinders scanned yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    summary.fullBreakdown.forEach { row ->
                        Text(
                            text = "• ${row.productName} (${row.brandCompany} ${row.cylinderSize}) — ${row.fullCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (fullScannedItems.isNotEmpty()) {
                    HorizontalDivider()
                    fullScannedItems.forEach { item ->
                        SmartExchangeScannedItemRow(item = item) {
                            fullScannedItems.remove(item)
                            addPendingPrepared = false
                        }
                    }
                }
            }
        }

        // 5. EMPTY CYLINDER PRODUCT SELECTION & QR SCANNER (IMMEDIATELY BELOW ON SAME SCREEN)
        item(key = "se_step_5_empty_products") {
            QrProductSelectorSection(
                title = "5. Select Empty Cylinder Return Products",
                subtitle = "Select Empty Cylinder products returned by customer (Full QRs are strictly rejected)",
                products = products,
                selectedProductIds = selectedEmptyProductIds,
                onToggleProduct = { id ->
                    selectedEmptyProductIds = if (id in selectedEmptyProductIds) selectedEmptyProductIds - id else selectedEmptyProductIds + id
                    if (selectedEmptyProductIds.isNotEmpty()) {
                        activeCamera = SmartExchangeCameraTarget.EMPTY
                    }
                },
                onClearSelection = { selectedEmptyProductIds = emptySet() },
                onSelectSuggested = if (selectedFullProductIds.isNotEmpty()) {
                    {
                        selectedEmptyProductIds = selectedFullProductIds
                        activeCamera = SmartExchangeCameraTarget.EMPTY
                    }
                } else null,
                suggestedLabel = if (selectedFullProductIds.isNotEmpty()) "Match Full Products (${selectedFullProductIds.size})" else null,
                accentColor = CategoryMetallicOrange,
                tagPrefix = "smart_exchange_empty_product"
            )
        }

        item(key = "se_step_5b_empty_scanner") {
            val canScanEmpty = selectedEmptyProductIds.isNotEmpty()
            SmartExchangeStepCard(stepNumber = "5B", title = "Empty Cylinder QR Scanner", accentColor = CategoryMetallicOrange) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (canScanEmpty) "Ready to scan returned Empty Cylinders" else "Locked — select Empty product(s) above",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canScanEmpty) BrandGreenPrimary else CategoryMetallicOrange,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = {
                            activeCamera = if (activeCamera == SmartExchangeCameraTarget.EMPTY) SmartExchangeCameraTarget.NONE else SmartExchangeCameraTarget.EMPTY
                        },
                        enabled = canScanEmpty,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (activeCamera == SmartExchangeCameraTarget.EMPTY) "Pause Camera" else "Use Camera")
                    }
                }
                if (activeCamera == SmartExchangeCameraTarget.EMPTY) {
                    LiveQrCameraScannerBox(
                        accentColor = CategoryMetallicOrange,
                        isScanningActive = canScanEmpty,
                        onQrCodeDetected = { raw -> scanEmptyQr(raw) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = emptyManualQr,
                        onValueChange = { emptyManualQr = it.uppercase() },
                        enabled = canScanEmpty,
                        label = { Text(if (canScanEmpty) "Empty Cylinder QR Serial" else "Select Empty Product to Unlock") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_exchange_empty_qr_input")
                    )
                    Button(
                        onClick = {
                            val code = emptyManualQr.trim()
                            if (code.isNotBlank()) {
                                scanEmptyQr(code)
                                emptyManualQr = ""
                            }
                        },
                        enabled = canScanEmpty && emptyManualQr.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CategoryMetallicOrange),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("smart_exchange_empty_qr_scan_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Empty QR")
                        Spacer(Modifier.width(4.dp))
                        Text("Scan", fontWeight = FontWeight.Bold)
                    }
                }
                if (onGenerateReplacementQrsInline != null) {
                    OutlinedButton(
                        onClick = {
                            val targetProdId = selectedEmptyProductIds.firstOrNull() ?: return@OutlinedButton
                            onGenerateReplacementQrsInline(
                                targetProdId,
                                1,
                                "",
                                customerName.trim(),
                                sourceVehicleId,
                                "Missing or damaged sticker on returned Empty cylinder"
                            ) { generated ->
                                generated.forEach { qr -> scanEmptyQr(qr) }
                            }
                        },
                        enabled = canScanEmpty,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("smart_exchange_inline_generate_empty_qr")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Generate New Empty QR", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Missing / Damaged Sticker? Generate New QR & Scan", fontWeight = FontWeight.Bold)
                    }
                }
                emptyFeedback?.let { (isErr, msg) ->
                    SmartExchangeAlertBanner(isError = isErr, message = msg)
                }
            }
        }

        // 6. EMPTY CYLINDER SCANNED SUMMARY
        item(key = "se_step_6_empty_summary") {
            SmartExchangeStepCard(stepNumber = "6", title = "Empty Cylinder Scanned Summary", accentColor = CategoryMetallicOrange) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Empty Cylinders Returned: ${summary.emptyReturnedTotal}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = CategoryMetallicOrange
                    )
                    if (emptyScannedItems.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                emptyScannedItems.clear()
                                emptyFeedback = null
                                addPendingPrepared = false
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (summary.emptyBreakdown.isEmpty()) {
                    Text(
                        text = "No Empty Cylinders scanned yet (0 returned = full pending if Full Cylinders delivered).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    summary.emptyBreakdown.forEach { row ->
                        Text(
                            text = "• ${row.productName} (${row.brandCompany} ${row.cylinderSize}) — ${row.emptyCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (emptyScannedItems.isNotEmpty()) {
                    HorizontalDivider()
                    emptyScannedItems.forEach { item ->
                        SmartExchangeScannedItemRow(item = item) {
                            emptyScannedItems.remove(item)
                            addPendingPrepared = false
                        }
                    }
                }
            }
        }

        // 7. AUTOMATIC EMPTY PENDING CALCULATION
        item(key = "se_step_7_auto_pending") {
            SmartExchangeStepCard(stepNumber = "7", title = "Automatic Empty Pending Calculation", accentColor = BrandGreenPrimary) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricPill("Full Delivered", summary.fullDeliveredTotal, RoyalElectricBlue, Modifier.weight(1f))
                    MetricPill("Empty Returned", summary.emptyReturnedTotal, BrandGreenPrimary, Modifier.weight(1f))
                    MetricPill(
                        "Empty Pending",
                        summary.emptyPendingTotal,
                        if (summary.emptyPendingTotal > 0) CategoryMetallicOrange else BrandGreenPrimary,
                        Modifier.weight(1f)
                    )
                }
                if (summary.hasExcessEmptyError) {
                    SmartExchangeAlertBanner(isError = true, message = summary.excessEmptyErrorMessage)
                }
                if (summary.productLines.isNotEmpty()) {
                    HorizontalDivider()
                    summary.productLines.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${line.productName} (${line.brandCompany} ${line.cylinderSize})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Full ${line.fullDeliveredQty} − Empty ${line.emptyReturnedQty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (line.excessEmptyQty > 0) {
                                    "EXCESS +${line.excessEmptyQty}"
                                } else {
                                    "Pending: ${line.emptyPendingQty}"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    line.excessEmptyQty > 0 -> BrandRedBright
                                    line.emptyPendingQty > 0 -> CategoryMetallicOrange
                                    else -> BrandGreenPrimary
                                }
                            )
                        }
                    }
                }
            }
        }

        // 8. ADD PENDING (Automatically displayed ONLY when Empty Pending > 0 and no excess error)
        if (summary.emptyPendingTotal > 0 && !summary.hasExcessEmptyError) {
            item(key = "se_step_8_add_pending") {
                SmartExchangeStepCard(stepNumber = "8", title = "Add Pending", accentColor = CategoryMetallicOrange) {
                    Text(
                        text = "Automatic pending detected: ${summary.emptyPendingTotal} Empty Cylinder(s) will be recorded under Customer Empty Pending (NOT added to available Store Stock).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { addPendingPrepared = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (addPendingPrepared) BrandGreenPrimary else CategoryMetallicOrange
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("smart_exchange_add_pending_button")
                    ) {
                        Icon(if (addPendingPrepared) Icons.Default.CheckCircle else Icons.Default.AddTask, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (addPendingPrepared) {
                                "PENDING PREPARED (${summary.emptyPendingTotal} Empty Pending)"
                            } else {
                                "ADD PENDING (${summary.emptyPendingTotal} Empty)"
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (addPendingPrepared) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CategoryMetallicOrange.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, CategoryMetallicOrange),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Pending Record Preview — ${customerName.ifBlank { "Enter Customer Name Above" }}${if (customerPhone.isNotBlank()) " ($customerPhone)" else ""}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                summary.productLines.filter { it.emptyPendingQty > 0 }.forEach { line ->
                                    Text(
                                        text = "• ${line.productName} | ${line.brandCompany} | ${line.cylinderSize} → Pending Qty: ${line.emptyPendingQty}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9. COMPLETE TRANSACTION SUMMARY + 10. ONE FINAL SAVE ENTRY
        item(key = "se_step_9_10_summary_save") {
            SmartExchangeStepCard(stepNumber = "9–10", title = "Complete Transaction Summary & Save Entry", accentColor = BrandGreenPrimary) {
                Text(
                    text = "Customer: ${customerName.ifBlank { "Not Selected" }}${if (customerPhone.isNotBlank()) " • $customerPhone" else ""}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                HorizontalDivider()
                SummaryRowLine("Full Cylinders Delivered", summary.fullDeliveredTotal.toString(), RoyalElectricBlue)
                SummaryRowLine("Empty Cylinders Returned", summary.emptyReturnedTotal.toString(), BrandGreenPrimary)
                SummaryRowLine(
                    "Empty Cylinders Pending",
                    summary.emptyPendingTotal.toString(),
                    if (summary.emptyPendingTotal > 0) CategoryMetallicOrange else BrandGreenPrimary
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Transaction Remarks (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val needsAddPendingFirst = summary.emptyPendingTotal > 0 && !addPendingPrepared
                if (needsAddPendingFirst) {
                    Text(
                        text = "Tap 'ADD PENDING' in Step 8 above to confirm the ${summary.emptyPendingTotal} pending empty record(s) before saving.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CategoryMetallicOrange,
                        fontWeight = FontWeight.Bold
                    )
                }
                val canSave = !isSaving &&
                    customerName.isNotBlank() &&
                    acceptedFull.isNotEmpty() &&
                    !summary.hasExcessEmptyError &&
                    !needsAddPendingFirst
                Button(
                    onClick = {
                        isSaving = true
                        onCommitSmartExchange(
                            customerName.trim(),
                            customerPhone.trim(),
                            selectedFullProductIds,
                            selectedEmptyProductIds,
                            acceptedFull.map { it.qrCodeId },
                            acceptedEmpty.map { it.qrCodeId },
                            addPendingPrepared,
                            sourceVehicleId,
                            notes.trim()
                        ) {
                            voiceController.speak(StaffVoicePrompt.OPERATION_COMPLETED, guideLanguage, voiceEnabled)
                            isSaving = false
                            fullScannedItems.clear()
                            emptyScannedItems.clear()
                            fullFeedback = null
                            emptyFeedback = null
                            notes = ""
                            addPendingPrepared = false
                        }
                    },
                    enabled = canSave,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("smart_exchange_save_entry_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSaving) "Saving Entry..." else "SAVE ENTRY",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
internal fun SmartExchangeStepCard(
    stepNumber: String,
    title: String,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = accentColor.copy(alpha = 0.16f)) {
                    Text(
                        text = "STEP $stepNumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            }
            content()
        }
    }
}

@Composable
internal fun SmartExchangeAlertBanner(isError: Boolean, message: String) {
    val tint = if (isError) BrandRedBright else BrandGreenPrimary
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, tint),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(message, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun SmartExchangeScannedItemRow(
    item: BatchScanItemResult,
    onRemove: () -> Unit
) {
    val badgeColor = when (item.status) {
        BatchScanStatus.ACCEPTED -> BrandGreenPrimary
        BatchScanStatus.DUPLICATE -> CategoryMetallicOrange
        BatchScanStatus.PRODUCT_MISMATCH, BatchScanStatus.INVALID -> BrandRedBright
        BatchScanStatus.PENDING_REGISTRATION -> RoyalElectricBlue
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = badgeColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (item.status == BatchScanStatus.ACCEPTED) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = item.status.label,
                        tint = badgeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(item.qrCodeId, fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = item.status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                }
                if (item.productName.isNotBlank()) {
                    Text(
                        text = "${item.productName} • ${item.brandCompany} • ${item.cylinderSize}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.reason.isNotBlank()) {
                    Text(item.reason, style = MaterialTheme.typography.labelSmall, color = badgeColor)
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Remove item")
            }
        }
    }
}

@Composable
internal fun MetricPill(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun SummaryRowLine(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

private data class StaffVisualOpSpec(
    val category: QrOperationCategory,
    val englishLabel: String,
    val tamilLabel: String,
    val icon: ImageVector,
    val accentColor: Color
)

private val StaffSmartExchangeVisualOps = listOf(
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE,
        englishLabel = "Receive Full\nfrom Store",
        tamilLabel = "ஸ்டோரிலிருந்து\nமுழு சிலிண்டர்",
        icon = Icons.Default.Inventory2,
        accentColor = Color(0xFF0F766E)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_CUSTOMER_SALE,
        englishLabel = "Customer Sale",
        tamilLabel = "வாடிக்கையாளர்\nவிற்பனை",
        icon = Icons.Default.PointOfSale,
        accentColor = Color(0xFFDC2626)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER,
        englishLabel = "Empty Received\n(Customer)",
        tamilLabel = "வாடிக்கையாளர்\nகாலி சிலிண்டர்",
        icon = Icons.AutoMirrored.Filled.AssignmentReturn,
        accentColor = Color(0xFF1D4ED8)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
        englishLabel = "Return Empty\nto Store",
        tamilLabel = "ஸ்டோருக்கு\nகாலி திரும்ப",
        icon = Icons.Default.Warehouse,
        accentColor = Color(0xFFC2410C)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_NEW_CUSTOMER_FULL_SET,
        englishLabel = "New Customer\nFull Set",
        tamilLabel = "புதிய வாடிக்கையாளர்\nமுழு செட்",
        icon = Icons.Default.PersonAdd,
        accentColor = Color(0xFF4338CA)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_COMPLAINT_REPLACE,
        englishLabel = "Complaint /\nReplacement",
        tamilLabel = "புகார் /\nசிலிண்டர் மாற்று",
        icon = Icons.Default.Build,
        accentColor = Color(0xFF7E22CE)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_FULL_RETURN_TO_STORE,
        englishLabel = "Full Return\nto Store",
        tamilLabel = "முழு சிலிண்டர்\nஸ்டோர் திரும்ப",
        icon = Icons.AutoMirrored.Filled.Undo,
        accentColor = Color(0xFF047857)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_CUSTOMER_CHANGE,
        englishLabel = "Customer Change\n(Full / Empty)",
        tamilLabel = "வாடிக்கையாளர்\nமாற்றம்",
        icon = Icons.Default.SwapHoriz,
        accentColor = Color(0xFF9333EA)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE,
        englishLabel = "LPG & Industrial\nGas Exchange",
        tamilLabel = "எல்பிஜி & கேஸ்\nமாற்றம்",
        icon = Icons.Default.PropaneTank,
        accentColor = Color(0xFFFF6B1A)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_EXCHANGE_HISTORY,
        englishLabel = "Exchange History",
        tamilLabel = "மாற்ற\nவரலாறு",
        icon = Icons.Default.History,
        accentColor = Color(0xFF1D63ED)
    ),
    StaffVisualOpSpec(
        category = QrOperationCategory.STAFF_VEHICLE_TRANSFER,
        englishLabel = "Vehicle to Vehicle\nTransfer",
        tamilLabel = "வாகனத்திற்கு\nவாகன மாற்றம்",
        icon = Icons.Default.LocalShipping,
        accentColor = Color(0xFF0284C7)
    )
)

@Composable
private fun StaffVisualOperationsHubGrid(
    language: StaffGuideLanguage,
    onSelectOperation: (QrOperationCategory) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StaffSmartExchangeVisualOps.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { spec ->
                    Surface(
                        onClick = { onSelectOperation(spec.category) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) {
                            spec.accentColor.copy(alpha = 0.16f)
                        } else {
                            Color.White
                        },
                        border = BorderStroke(1.5.dp, spec.accentColor.copy(alpha = if (isDark) 0.50f else 0.35f)),
                        shadowElevation = if (isDark) 0.dp else 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                            .testTag("smart_exchange_op_card_${spec.category.name}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = spec.accentColor.copy(alpha = 0.16f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = spec.englishLabel,
                                            tint = spec.accentColor,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = "Scan QR",
                                    tint = spec.accentColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (language == StaffGuideLanguage.TAMIL) spec.tamilLabel else spec.englishLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) ArcticWhite else DeepNavyText,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

