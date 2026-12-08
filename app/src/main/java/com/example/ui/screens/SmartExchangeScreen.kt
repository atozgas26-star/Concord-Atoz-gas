package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PropaneTank
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SmartExchangeDirectSaleEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.DirectSalePaymentMethod
import com.example.data.model.DirectSalePaymentStatus
import com.example.data.model.OperationResult
import com.example.data.model.QrOperationCategory
import com.example.data.model.SmartExchangeCalculator
import com.example.data.model.SmartExchangeOperation
import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.UserRole
import com.example.data.repository.SmartExchangeCoordinator
import com.example.ui.components.BrandHeaderBanner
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

private data class PendingRemovalRequest(
    val item: BatchScanItemResult,
    val scanDirection: String // "FULL" or "EMPTY"
)

private data class SavedExchangeConfirmation(
    val message: String,
    val customerName: String,
    val fullQrs: List<String>,
    val emptyQrs: List<String>,
    val pendingQty: Int
)

/**
 * **C&A GAS – SMART EXCHANGE (MULTIPLE QR ENTRY & ONE-CLICK SAVE)**
 *
 * Exact 8-Step Customer Delivery & Empty Return Workflow for both Admin and Staff:
 *  STEP 1: Select Customer
 *  STEP 2: Select LPG / Industrial / MCG Product Category & Products
 *  STEP 3: Scan Multiple Full Cylinders
 *  STEP 4: Deliver Full Cylinders to Customer (Draft Only — Not Saved Yet)
 *  STEP 5 & 6: Collect & Scan Returned Empty Cylinders
 *  STEP 7: Complete Transaction Summary & Pending Empty Balance Confirmation
 *  STEP 8: ONE-CLICK SAVE TRANSACTION (Atomic, Double-Click Safe, Preserves Draft on Error)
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
    onCommitSmartExchangeDetailed: (suspend (
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        addPendingConfirmed: Boolean,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult)? = null,
    onLogDraftQrRemoval: (suspend (
        qrCodeId: String,
        scanDirection: String,
        customerName: String,
        reason: String
    ) -> OperationResult)? = null,
    onAdminCorrectTransaction: ((
        txId: String,
        correctionSummary: String,
        reason: String
    ) -> Unit)? = null,
    initialOperation: SmartExchangeOperation = SmartExchangeOperation.FULL_CYLINDER_DELIVERY,
    pendingStoreReceives: List<PendingEmptyReturnEntity> = emptyList(),
    oldEmptyCollections: List<OldEmptyCollectionEntity> = emptyList(),
    directSales: List<SmartExchangeDirectSaleEntity> = emptyList(),
    onValidateSystemFullQr: (suspend (
        rawQr: String,
        selectedProductIds: Set<Long>,
        alreadyScanned: Set<String>,
        sourceVehicleId: Long?
    ) -> BatchScanItemResult)? = null,
    onValidateSystemEmptyQr: (suspend (
        rawQr: String,
        selectedProductIds: Set<Long>,
        alreadyScanned: Set<String>,
        isOldEmpty: Boolean
    ) -> BatchScanItemResult)? = null,
    onCommitFullDelivery: (suspend (
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrIds: List<String>,
        emptyQrIds: List<String>,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult)? = null,
    onCommitStandaloneEmptyCollection: (suspend (
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        emptyQrIds: List<String>,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult)? = null,
    onCommitDirectFullSale: (suspend (
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        fullQrIds: List<String>,
        unitSalePrice: Double,
        paymentMethod: DirectSalePaymentMethod,
        paymentStatus: DirectSalePaymentStatus,
        sourceVehicleId: Long?,
        notes: String
    ) -> OperationResult)? = null,
    onCommitOldEmptyCustomerCollection: (suspend (
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        oldEmptyQrIds: List<String>,
        notes: String
    ) -> OperationResult)? = null,
    onConfirmStorePhysicalReceiveQr: (suspend (
        rawQr: String,
        notes: String
    ) -> OperationResult)? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val isDark = LocalIsDarkTheme.current
    val hasViewAccess = SmartExchangeCoordinator.hasViewAccess(viewerRole, staffPermissions)
    val hasWriteAccess = SmartExchangeCoordinator.hasWriteAccess(viewerRole, staffPermissions)
    val isReadOnly = !hasWriteAccess && hasViewAccess

    val voiceController = rememberStaffVoiceGuidance()
    var voiceEnabled by remember { mutableStateOf(false) }
    var guideLanguage by remember { mutableStateOf(StaffGuideLanguage.ENGLISH) }

    val hasUnified4OpSystem = onValidateSystemFullQr != null &&
        onValidateSystemEmptyQr != null &&
        onCommitFullDelivery != null &&
        onCommitStandaloneEmptyCollection != null &&
        onCommitDirectFullSale != null &&
        onCommitOldEmptyCustomerCollection != null &&
        onConfirmStorePhysicalReceiveQr != null

    var activeOperation by remember(initialOperation) { mutableStateOf(initialOperation) }
    var selectedTab by remember(hasWriteAccess) { mutableIntStateOf(if (hasWriteAccess) 0 else 2) }
    val totalPendingStoreCount = remember(pendingStoreReceives, oldEmptyCollections) {
        pendingStoreReceives.size + oldEmptyCollections.count { it.verificationStatus != "MOVED_TO_USABLE_STORE_STOCK" }
    }

    val openPendingCount = remember(pendingRecords) {
        pendingRecords.count { it.emptyPendingQty > 0 && it.status != "CLEARED" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            BrandHeaderBanner(
                title = if (guideLanguage == StaffGuideLanguage.TAMIL) "ஸ்மார்ட் எக்ஸ்சேஞ்ச்" else "SMART EXCHANGE",
                subtitle = when {
                    !hasViewAccess -> "Permission Required"
                    isReadOnly -> "${viewerRole.displayLabel} • View-Only Access • $openPendingCount Open Pending"
                    guideLanguage == StaffGuideLanguage.TAMIL -> "பல QR ஸ்கேன் & ஒரு கிளிக் சேமிப்பு • $actorDisplayName"
                    else -> "Multiple Full & Empty QR Entry • One-Click Save • $actorDisplayName"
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
                0 -> if (hasUnified4OpSystem) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        SmartExchangeOperationSelectorBar(
                            selectedOperation = activeOperation,
                            pendingStoreReceiveCount = totalPendingStoreCount,
                            onSelectOperation = { activeOperation = it }
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            when (activeOperation) {
                                SmartExchangeOperation.FULL_CYLINDER_DELIVERY -> FullCylinderDeliveryPanel(
                                    viewerRole = viewerRole,
                                    products = products,
                                    vehicles = vehicles,
                                    assignedVehicleId = assignedVehicleId,
                                    knownCustomerNames = knownCustomerNames,
                                    onValidateFullQr = onValidateSystemFullQr!!,
                                    onValidateEmptyQr = onValidateSystemEmptyQr!!,
                                    onCommitDelivery = onCommitFullDelivery!!,
                                    onLogDraftRemoval = onLogDraftQrRemoval
                                )
                                SmartExchangeOperation.EMPTY_CYLINDER_COLLECTION -> EmptyCylinderCollectionPanel(
                                    viewerRole = viewerRole,
                                    products = products,
                                    assignedVehicleId = assignedVehicleId,
                                    onValidateEmptyQr = onValidateSystemEmptyQr!!,
                                    onCommitEmptyCollection = onCommitStandaloneEmptyCollection!!
                                )
                                SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE -> DirectFullSalePanel(
                                    viewerRole = viewerRole,
                                    products = products,
                                    vehicles = vehicles,
                                    assignedVehicleId = assignedVehicleId,
                                    recentDirectSales = directSales,
                                    onValidateFullQr = onValidateSystemFullQr!!,
                                    onCommitDirectSale = onCommitDirectFullSale!!
                                )
                                SmartExchangeOperation.OLD_EMPTY_COLLECTION_CUSTOMER -> OldEmptyCustomerPanel(
                                    products = products,
                                    oldEmptyHistory = oldEmptyCollections,
                                    onValidateOldEmptyQr = onValidateSystemEmptyQr!!,
                                    onCommitOldEmpty = onCommitOldEmptyCustomerCollection!!
                                )
                                SmartExchangeOperation.STORE_EMPTY_RECEIVING -> StorePhysicalReceivePanel(
                                    pendingStoreReceives = pendingStoreReceives,
                                    oldEmptyCollections = oldEmptyCollections,
                                    onConfirmStoreReceiveQr = onConfirmStorePhysicalReceiveQr!!
                                )
                            }
                        }
                    }
                } else {
                    SmartExchangeUnifiedWorkflowContent(
                        viewerRole = viewerRole,
                        actorDisplayName = actorDisplayName,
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
                        onCommitSmartExchangeDetailed = onCommitSmartExchangeDetailed,
                        onLogDraftQrRemoval = onLogDraftQrRemoval,
                        onGenerateReplacementQrsInline = onGenerateReplacementQrsInline
                    )
                }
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
                    auditEvents = auditEvents,
                    viewerRole = viewerRole,
                    onAdminCorrectTransaction = onAdminCorrectTransaction
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartExchangeUnifiedWorkflowContent(
    viewerRole: UserRole,
    actorDisplayName: String,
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
    onCommitSmartExchangeDetailed: (suspend (
        String, String, Set<Long>, Set<Long>, List<String>, List<String>, Boolean, Long?, String
    ) -> OperationResult)? = null,
    onLogDraftQrRemoval: (suspend (String, String, String, String) -> OperationResult)? = null,
    onGenerateReplacementQrsInline: ((Long, Int, String, String, Long?, String, (List<String>) -> Unit) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // For Admin: null = Main Store dispatch, or choose any Vehicle; for Staff: locked to assigned vehicle.
    var sourceVehicleId by remember(viewerRole, assignedVehicleId) {
        mutableStateOf(if (viewerRole == UserRole.STAFF) assignedVehicleId else null)
    }

    // Step 2 & 3: Product selection (LPG / Industrial / MCG) + Multiple Full QR scanning
    var selectedFullProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var fullManualQr by remember { mutableStateOf("") }
    val fullScannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var fullFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    // Step 4: Explicit Full Delivery Draft Checkpoint (never auto-saves after Full scans alone!)
    var fullDeliveredToCustomerConfirmed by remember { mutableStateOf(false) }

    // Step 5 & 6: Multiple Empty Return QR scanning (auto-includes delivered Full product IDs!)
    var selectedEmptyProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var emptyManualQr by remember { mutableStateOf("") }
    val emptyScannedItems = remember { mutableStateListOf<BatchScanItemResult>() }
    var emptyFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var activeCamera by remember { mutableStateOf(SmartExchangeCameraTarget.FULL) }
    var addPendingPrepared by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveErrorMessage by remember { mutableStateOf<String?>(null) }
    var savedConfirmation by remember { mutableStateOf<SavedExchangeConfirmation?>(null) }

    // Audited pre-save removal confirmation dialog
    var pendingRemoval by remember { mutableStateOf<PendingRemovalRequest?>(null) }
    var removalReason by remember { mutableStateOf("Incorrect cylinder scanned") }

    val acceptedFull = fullScannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
    val acceptedEmpty = emptyScannedItems.filter { it.status == BatchScanStatus.ACCEPTED }
    val acceptedFullQrSet = acceptedFull.map { it.qrCodeId }.toSet()
    val acceptedEmptyQrSet = acceptedEmpty.map { it.qrCodeId }.toSet()

    val effectiveEmptyProductIds = remember(selectedEmptyProductIds, selectedFullProductIds) {
        if (selectedEmptyProductIds.isEmpty()) selectedFullProductIds else selectedEmptyProductIds
    }

    val summary = remember(acceptedFull.toList(), acceptedEmpty.toList()) {
        SmartExchangeCalculator.computeSummary(acceptedFull, acceptedEmpty)
    }

    // Reset pending confirmation whenever totals change so user always confirms the exact current pending balance
    LaunchedEffect(summary.emptyPendingTotal, summary.fullDeliveredTotal, summary.emptyReturnedTotal) {
        if (summary.emptyPendingTotal == 0 || summary.hasExcessEmptyError) {
            addPendingPrepared = false
        }
        if (acceptedFull.isEmpty()) {
            fullDeliveredToCustomerConfirmed = false
        }
    }

    val customerSuggestions = remember(knownCustomerNames, pendingRecords) {
        (pendingRecords.map { it.customerName to it.customerPhone } + knownCustomerNames.map { it to "" })
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first.trim().lowercase() }
            .take(8)
    }

    val sourceVehicleLabel = remember(sourceVehicleId, vehicles) {
        if (sourceVehicleId == null) "Main Store"
        else vehicles.firstOrNull { it.id == sourceVehicleId }?.name ?: "Vehicle #$sourceVehicleId"
    }

    fun scanFullQr(raw: String) {
        if (raw.isBlank()) return
        savedConfirmation = null
        saveErrorMessage = null
        if (selectedFullProductIds.isEmpty()) {
            fullFeedback = true to "Step 2 required: Select LPG / Industrial / MCG product(s) before scanning Full cylinders."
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
                // Auto-include delivered product in Empty Return allowed set so Step 6 works smoothly
                if (res.productId > 0L && res.productId !in selectedEmptyProductIds) {
                    selectedEmptyProductIds = selectedEmptyProductIds + res.productId
                }
                false to "Full Scanned (#${fullScannedItems.count { it.status == BatchScanStatus.ACCEPTED }}): ${res.qrCodeId} • ${res.productName} (${res.cylinderSize})"
            } else {
                voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
                true to "${res.status.label}: ${res.qrCodeId} — ${res.reason}"
            }
            addPendingPrepared = false
        }
    }

    fun scanEmptyQr(raw: String) {
        if (raw.isBlank()) return
        savedConfirmation = null
        saveErrorMessage = null
        val allowedEmptyProds = effectiveEmptyProductIds
        if (allowedEmptyProds.isEmpty()) {
            emptyFeedback = true to "Select at least one Empty Cylinder product before scanning."
            voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
            return
        }
        scope.launch {
            val res = onValidateEmptyQr(
                raw.trim(),
                allowedEmptyProds,
                acceptedEmptyQrSet,
                acceptedFullQrSet
            )
            emptyScannedItems.add(0, res)
            emptyFeedback = if (res.status == BatchScanStatus.ACCEPTED) {
                voiceController.speak(StaffVoicePrompt.EMPTY_RECEIVED, guideLanguage, voiceEnabled)
                fullDeliveredToCustomerConfirmed = true
                false to "Empty Scanned (#${emptyScannedItems.count { it.status == BatchScanStatus.ACCEPTED }}): ${res.qrCodeId} • ${res.productName} (${res.cylinderSize})"
            } else {
                voiceController.speak(StaffVoicePrompt.PLEASE_SCAN_AGAIN, guideLanguage, voiceEnabled)
                true to "${res.status.label}: ${res.qrCodeId} — ${res.reason}"
            }
            addPendingPrepared = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("smart_exchange_workflow_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        // HERO HEADER: SMART EXCHANGE + LARGE QR ICON + LIVE COUNTERS + FULL/EMPTY QUICK SWITCH
        item(key = "se_hero_dashboard") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.5.dp, RoyalElectricBlue.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_exchange_hero_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0E47A1), Color(0xFF1769D2), Color(0xFF1557B0))
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = "Smart Exchange Multi-QR Scanner",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SMART EXCHANGE",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = if (acceptedFull.isEmpty() && acceptedEmpty.isEmpty()) {
                                    "Multi-QR Customer Delivery & Empty Return"
                                } else {
                                    "DRAFT ACTIVE • Not Saved Until Step 8"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (acceptedFull.isNotEmpty()) Color(0xFFFFD580) else Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (acceptedFull.isNotEmpty()) CategoryMetallicOrange else Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.testTag("smart_exchange_draft_badge")
                        ) {
                            Text(
                                text = if (acceptedFull.isNotEmpty()) "DRAFT" else "READY",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Live Instant Counters
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroCounterTile(
                            label = "FULL SCANNED",
                            value = summary.fullDeliveredTotal,
                            accent = Color(0xFF93C5FD),
                            modifier = Modifier.weight(1f).testTag("smart_exchange_counter_full")
                        )
                        HeroCounterTile(
                            label = "EMPTY SCANNED",
                            value = summary.emptyReturnedTotal,
                            accent = Color(0xFF86EFAC),
                            modifier = Modifier.weight(1f).testTag("smart_exchange_counter_empty")
                        )
                        HeroCounterTile(
                            label = "PENDING EMPTY",
                            value = summary.emptyPendingTotal,
                            accent = Color(0xFFFCD34D),
                            modifier = Modifier.weight(1f).testTag("smart_exchange_counter_pending")
                        )
                    }

                    // Large FULL SCAN & EMPTY SCAN Buttons (C&A GAS Blue & Orange)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                activeCamera = SmartExchangeCameraTarget.FULL
                                val targetIdx = if (savedConfirmation != null) 4 else 3
                                scope.launch { listState.animateScrollToItem(targetIdx) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeCamera == SmartExchangeCameraTarget.FULL) Color.White else Color.White.copy(alpha = 0.18f),
                                contentColor = if (activeCamera == SmartExchangeCameraTarget.FULL) Color(0xFF0E47A1) else Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("smart_exchange_full_scan_mode_btn")
                        ) {
                            Icon(Icons.Default.PropaneTank, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("FULL SCAN (${summary.fullDeliveredTotal})", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                if (selectedEmptyProductIds.isEmpty() && selectedFullProductIds.isNotEmpty()) {
                                    selectedEmptyProductIds = selectedFullProductIds
                                }
                                activeCamera = SmartExchangeCameraTarget.EMPTY
                                val targetIdx = if (savedConfirmation != null) 6 else 5
                                scope.launch { listState.animateScrollToItem(targetIdx) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeCamera == SmartExchangeCameraTarget.EMPTY) CategoryMetallicOrange else CategoryMetallicOrange.copy(alpha = 0.85f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("smart_exchange_empty_scan_mode_btn")
                        ) {
                            Icon(Icons.Default.Recycling, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("EMPTY SCAN (${summary.emptyReturnedTotal})", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // CLEAR SUCCESS CONFIRMATION CARD AFTER ONE-CLICK SAVE
        savedConfirmation?.let { conf ->
            item(key = "se_saved_confirmation") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandGreenPrimary.copy(alpha = 0.14f)),
                    border = BorderStroke(1.5.dp, BrandGreenPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_exchange_saved_confirmation")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Saved", tint = BrandGreenPrimary)
                                Text(
                                    text = "TRANSACTION SAVED",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = BrandGreenPrimary
                                )
                            }
                            IconButton(onClick = { savedConfirmation = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss confirmation")
                            }
                        }
                        Text(conf.message, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Full QRs (${conf.fullQrs.size}): ${conf.fullQrs.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono
                        )
                        Text(
                            text = "Empty QRs (${conf.emptyQrs.size}): ${conf.emptyQrs.joinToString(", ").ifBlank { "None (Pending: ${conf.pendingQty})" }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
            }
        }

        // STEP 1: SELECT CUSTOMER
        item(key = "se_step_1_customer") {
            SmartExchangeStepCard(stepNumber = "1", title = "Select Customer", accentColor = RoyalElectricBlue) {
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
                    Text("Dispatch / Return Source (Admin)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
                } else if (viewerRole == UserRole.STAFF) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RoyalElectricBlue.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, tint = RoyalElectricBlue, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Assigned Vehicle: $sourceVehicleLabel (QR Scan Only • No Manual Stock Edits)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalElectricBlue
                            )
                        }
                    }
                }
            }
        }

        // STEP 2: SELECT LPG / INDUSTRIAL / MCG CATEGORY & PRODUCTS
        item(key = "se_step_2_full_products") {
            QrProductSelectorSection(
                title = "STEP 2: Select LPG / Industrial / MCG Products",
                subtitle = "Choose one or multiple products & cylinder sizes in the same transaction",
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

        // STEP 3: SCAN ALL FULL CYLINDERS BEING DELIVERED (MULTIPLE QR)
        item(key = "se_step_3_full_scanner") {
            val canScanFull = selectedFullProductIds.isNotEmpty()
            SmartExchangeStepCard(stepNumber = "3", title = "Scan Full Cylinders Being Delivered", accentColor = RoyalElectricBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (canScanFull) "Full Scanned: ${summary.fullDeliveredTotal} • Keep scanning multiple QRs" else "Locked — complete Step 2 above",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canScanFull) BrandGreenPrimary else CategoryMetallicOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            activeCamera = if (activeCamera == SmartExchangeCameraTarget.FULL) SmartExchangeCameraTarget.NONE else SmartExchangeCameraTarget.FULL
                        },
                        enabled = canScanFull,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (activeCamera == SmartExchangeCameraTarget.FULL) "Pause Camera" else "Open Camera")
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
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue),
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

                // Instant Full Scanned Breakdown & Audited Removal List
                if (summary.fullBreakdown.isNotEmpty() || fullScannedItems.isNotEmpty()) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Full Cylinders in Draft: ${summary.fullDeliveredTotal}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoyalElectricBlue
                        )
                        if (fullScannedItems.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        fullScannedItems.toList().forEach { item ->
                                            onLogDraftQrRemoval?.invoke(
                                                item.qrCodeId,
                                                "FULL",
                                                customerName.trim(),
                                                "Cleared Full draft list before save"
                                            )
                                        }
                                        fullScannedItems.clear()
                                        fullFeedback = null
                                        addPendingPrepared = false
                                        fullDeliveredToCustomerConfirmed = false
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    summary.fullBreakdown.forEach { row ->
                        Text(
                            text = "• ${row.productName} (${row.brandCompany} ${row.cylinderSize}) — ${row.fullCount} Full",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    fullScannedItems.forEach { item ->
                        SmartExchangeScannedItemRow(item = item) {
                            removalReason = "Incorrect Full cylinder scanned"
                            pendingRemoval = PendingRemovalRequest(item, "FULL")
                        }
                    }
                }
            }
        }

        // STEP 4: DELIVER FULL CYLINDERS TO CUSTOMER (DRAFT CHECKPOINT — NEVER SAVES YET!)
        item(key = "se_step_4_deliver_checkpoint") {
            SmartExchangeStepCard(
                stepNumber = "4",
                title = "Deliver Full Cylinders to Customer",
                accentColor = if (fullDeliveredToCustomerConfirmed) BrandGreenPrimary else RoyalElectricBlue
            ) {
                Text(
                    text = if (acceptedFull.isEmpty()) {
                        "Scan all Full Cylinders in Step 3 first. Transaction remains in a temporary draft until Empty Return is completed or Pending Empty balance is confirmed."
                    } else {
                        "${acceptedFull.size} Full Cylinder(s) staged in draft (NOT saved yet). Hand over Full Cylinders to ${customerName.ifBlank { "the customer" }}, then collect Empty Cylinders in Step 5–6."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        fullDeliveredToCustomerConfirmed = true
                        if (selectedEmptyProductIds.isEmpty() && selectedFullProductIds.isNotEmpty()) {
                            selectedEmptyProductIds = selectedFullProductIds
                        }
                        activeCamera = SmartExchangeCameraTarget.EMPTY
                        val targetIdx = if (savedConfirmation != null) 6 else 5
                        scope.launch { listState.animateScrollToItem(targetIdx) }
                    },
                    enabled = acceptedFull.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (fullDeliveredToCustomerConfirmed) BrandGreenPrimary else RoyalElectricBlue
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("smart_exchange_deliver_full_checkpoint_btn")
                ) {
                    Icon(
                        imageVector = if (fullDeliveredToCustomerConfirmed) Icons.Default.CheckCircle else Icons.Default.LocalShipping,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (fullDeliveredToCustomerConfirmed) {
                            "FULL DELIVERED — READY FOR EMPTY RETURN"
                        } else {
                            "DELIVER FULL (${acceptedFull.size}) → COLLECT EMPTIES"
                        },
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // STEP 5 & 6: COLLECT & SCAN RETURNED EMPTY CYLINDERS (MULTIPLE QR)
        item(key = "se_step_5_6_empty_scanner") {
            val canScanEmpty = effectiveEmptyProductIds.isNotEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QrProductSelectorSection(
                    title = "STEP 5: Collect Empty Cylinders (Product Filter)",
                    subtitle = "Auto-matches delivered products, or add extra Empty return products/sizes",
                    products = products,
                    selectedProductIds = effectiveEmptyProductIds,
                    onToggleProduct = { id ->
                        val base = effectiveEmptyProductIds
                        selectedEmptyProductIds = if (id in base) base - id else base + id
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
                    suggestedLabel = if (selectedFullProductIds.isNotEmpty()) "Match Delivered Products (${selectedFullProductIds.size})" else null,
                    accentColor = CategoryMetallicOrange,
                    tagPrefix = "smart_exchange_empty_product"
                )

                SmartExchangeStepCard(stepNumber = "6", title = "Scan Returned Empty Cylinders", accentColor = CategoryMetallicOrange) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (canScanEmpty) "Empty Scanned: ${summary.emptyReturnedTotal} • Full QRs strictly rejected" else "Locked — select product(s) above",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canScanEmpty) BrandGreenPrimary else CategoryMetallicOrange,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                activeCamera = if (activeCamera == SmartExchangeCameraTarget.EMPTY) SmartExchangeCameraTarget.NONE else SmartExchangeCameraTarget.EMPTY
                            },
                            enabled = canScanEmpty,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (activeCamera == SmartExchangeCameraTarget.EMPTY) "Pause Camera" else "Open Camera")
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
                                val targetProdId = effectiveEmptyProductIds.firstOrNull() ?: return@OutlinedButton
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

                    // Instant Empty Scanned Breakdown & Audited Removal List
                    if (summary.emptyBreakdown.isNotEmpty() || emptyScannedItems.isNotEmpty()) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Empty Cylinders in Draft: ${summary.emptyReturnedTotal}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CategoryMetallicOrange
                            )
                            if (emptyScannedItems.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            emptyScannedItems.toList().forEach { item ->
                                                onLogDraftQrRemoval?.invoke(
                                                    item.qrCodeId,
                                                    "EMPTY",
                                                    customerName.trim(),
                                                    "Cleared Empty draft list before save"
                                                )
                                            }
                                            emptyScannedItems.clear()
                                            emptyFeedback = null
                                            addPendingPrepared = false
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        summary.emptyBreakdown.forEach { row ->
                            Text(
                                text = "• ${row.productName} (${row.brandCompany} ${row.cylinderSize}) — ${row.emptyCount} Empty",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        emptyScannedItems.forEach { item ->
                            SmartExchangeScannedItemRow(item = item) {
                                removalReason = "Incorrect Empty cylinder scanned"
                                pendingRemoval = PendingRemovalRequest(item, "EMPTY")
                            }
                        }
                    }
                }
            }
        }

        // STEP 7: COMPLETE TRANSACTION SUMMARY + PENDING EMPTY BALANCE CONFIRMATION
        item(key = "se_step_7_summary_and_pending") {
            SmartExchangeStepCard(stepNumber = "7", title = "Complete Transaction Summary", accentColor = BrandGreenPrimary) {
                Text(
                    text = "Customer: ${customerName.ifBlank { "Not Selected" }}${if (customerPhone.isNotBlank()) " • $customerPhone" else ""}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Operator: $actorDisplayName (${viewerRole.displayLabel}) • Source: $sourceVehicleLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                                    text = "Full ${line.fullDeliveredQty} − Empty ${line.emptyReturnedQty} = Pending ${line.emptyPendingQty}",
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

                // Mandatory Pending Balance Confirmation when Empty Returned < Full Delivered
                if (summary.emptyPendingTotal > 0 && !summary.hasExcessEmptyError) {
                    HorizontalDivider()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CategoryMetallicOrange.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, CategoryMetallicOrange),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Outstanding Empty Balance: ${summary.emptyPendingTotal} Cylinder(s)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CategoryMetallicOrange
                            )
                            Text(
                                text = "Missing empties are NEVER marked as returned. Confirm this pending balance so it is linked to ${customerName.ifBlank { "this customer" }} for collection in a later transaction.",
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
                                        "PENDING BALANCE CONFIRMED (${summary.emptyPendingTotal} Empty)"
                                    } else {
                                        "CONFIRM PENDING BALANCE (${summary.emptyPendingTotal} Empty)"
                                    },
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // STEP 8: ONE-CLICK SAVE TRANSACTION (ATOMIC + DOUBLE-CLICK SAFE + DRAFT PRESERVED ON ERROR)
        item(key = "se_step_8_save_transaction") {
            SmartExchangeStepCard(stepNumber = "8", title = "One-Click Save Transaction", accentColor = RoyalElectricBlue) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Transaction Remarks (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                saveErrorMessage?.let { err ->
                    SmartExchangeAlertBanner(isError = true, message = "$err Draft preserved — fix and retry.")
                }
                val needsPendingConfirm = summary.emptyPendingTotal > 0 && !addPendingPrepared
                if (needsPendingConfirm) {
                    Text(
                        text = "Confirm the ${summary.emptyPendingTotal} pending empty balance in Step 7 above before pressing SAVE TRANSACTION.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CategoryMetallicOrange,
                        fontWeight = FontWeight.Bold
                    )
                }
                val canSave = !isSaving &&
                    customerName.isNotBlank() &&
                    acceptedFull.isNotEmpty() &&
                    !summary.hasExcessEmptyError &&
                    !needsPendingConfirm
                Button(
                    onClick = {
                        if (isSaving) return@Button
                        isSaving = true
                        saveErrorMessage = null
                        val custClean = customerName.trim()
                        val phoneClean = customerPhone.trim()
                        val fullQrsSnapshot = acceptedFull.map { it.qrCodeId }
                        val emptyQrsSnapshot = acceptedEmpty.map { it.qrCodeId }
                        val emptyProdsForSave = if (emptyQrsSnapshot.isEmpty()) emptySet() else effectiveEmptyProductIds
                        val pendingSnapshot = summary.emptyPendingTotal

                        if (onCommitSmartExchangeDetailed != null) {
                            scope.launch {
                                val result = onCommitSmartExchangeDetailed(
                                    custClean,
                                    phoneClean,
                                    selectedFullProductIds,
                                    emptyProdsForSave,
                                    fullQrsSnapshot,
                                    emptyQrsSnapshot,
                                    addPendingPrepared,
                                    sourceVehicleId,
                                    notes.trim()
                                )
                                isSaving = false
                                when (result) {
                                    is OperationResult.Success -> {
                                        voiceController.speak(StaffVoicePrompt.OPERATION_COMPLETED, guideLanguage, voiceEnabled)
                                        savedConfirmation = SavedExchangeConfirmation(
                                            message = result.message,
                                            customerName = custClean,
                                            fullQrs = fullQrsSnapshot,
                                            emptyQrs = emptyQrsSnapshot,
                                            pendingQty = pendingSnapshot
                                        )
                                        fullScannedItems.clear()
                                        emptyScannedItems.clear()
                                        fullFeedback = null
                                        emptyFeedback = null
                                        notes = ""
                                        addPendingPrepared = false
                                        fullDeliveredToCustomerConfirmed = false
                                        listState.animateScrollToItem(0)
                                    }
                                    is OperationResult.ValidationError -> {
                                        saveErrorMessage = result.message
                                    }
                                    is OperationResult.InsufficientStock -> {
                                        saveErrorMessage = result.message
                                    }
                                }
                            }
                        } else {
                            onCommitSmartExchange(
                                custClean,
                                phoneClean,
                                selectedFullProductIds,
                                emptyProdsForSave,
                                fullQrsSnapshot,
                                emptyQrsSnapshot,
                                addPendingPrepared,
                                sourceVehicleId,
                                notes.trim()
                            ) {
                                voiceController.speak(StaffVoicePrompt.OPERATION_COMPLETED, guideLanguage, voiceEnabled)
                                isSaving = false
                                savedConfirmation = SavedExchangeConfirmation(
                                    message = "Smart Exchange saved for $custClean (${fullQrsSnapshot.size} Full, ${emptyQrsSnapshot.size} Empty, $pendingSnapshot Pending).",
                                    customerName = custClean,
                                    fullQrs = fullQrsSnapshot,
                                    emptyQrs = emptyQrsSnapshot,
                                    pendingQty = pendingSnapshot
                                )
                                fullScannedItems.clear()
                                emptyScannedItems.clear()
                                fullFeedback = null
                                emptyFeedback = null
                                notes = ""
                                addPendingPrepared = false
                                fullDeliveredToCustomerConfirmed = false
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        }
                    },
                    enabled = canSave,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("smart_exchange_save_entry_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isSaving) "SAVING TRANSACTION..." else "SAVE TRANSACTION",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
        }

        // Audited Pre-Save Removal Confirmation Overlay
        pendingRemoval?.let { req ->
            BackHandler { pendingRemoval = null }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = { pendingRemoval = null }),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .clickable(enabled = false, onClick = {})
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Remove Scanned Cylinder?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Remove ${req.scanDirection} QR '${req.item.qrCodeId}' (${req.item.productName.ifBlank { "Rejected scan" }}) from this draft? This action is recorded in the audit log.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = removalReason,
                            onValueChange = { removalReason = it },
                            label = { Text("Removal Reason *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smart_exchange_remove_reason_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = { pendingRemoval = null }) {
                                Text("Keep")
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = {
                                    val reasonText = removalReason.trim().ifBlank { "Incorrect cylinder scanned" }
                                    scope.launch {
                                        onLogDraftQrRemoval?.invoke(
                                            req.item.qrCodeId,
                                            req.scanDirection,
                                            customerName.trim(),
                                            reasonText
                                        )
                                        if (req.scanDirection == "FULL") {
                                            fullScannedItems.remove(req.item)
                                        } else {
                                            emptyScannedItems.remove(req.item)
                                        }
                                        addPendingPrepared = false
                                        pendingRemoval = null
                                        removalReason = "Incorrect cylinder scanned"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandRedBright),
                                modifier = Modifier.testTag("smart_exchange_confirm_remove_button")
                            ) {
                                Text("Remove & Log", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCounterTile(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("smart_exchange_remove_${item.qrCodeId}")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Remove scanned cylinder")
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
