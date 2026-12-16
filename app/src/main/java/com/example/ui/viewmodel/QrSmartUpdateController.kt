package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.flow.catch
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CustomerMergeAuditEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.JinuRefillOrderEntity
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.SivanCylinderSize
import com.example.data.local.SivanDistributionRecordEntity
import com.example.data.local.SivanPurchaseBatchEntity
import com.example.data.local.SivanPurchaseBrand
import com.example.data.local.SivanPurchaseItemEntity
import com.example.data.local.SmartExchangeDirectSaleEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrMovementLedgerEntity
import com.example.data.local.SmartQrOfflineQueueEntity
import com.example.data.local.SmartQrPendingEmptyStoreReturnEntity
import com.example.data.local.SmartQrPendingFullReturnEntity
import com.example.data.local.AnomalyVerificationStatus
import com.example.data.local.CentralSmartAuditLogEntity
import com.example.data.local.DailyStockReconciliationEntity
import com.example.data.local.SmartAnomalyAlertEntity
import com.example.data.local.SmartLowStockThresholdEntity
import com.example.data.repository.BusinessIntelligenceSnapshot
import com.example.data.repository.SivanPurchaseQrScanValidation
import com.example.data.repository.SmartLowStockAlertRow
import com.example.data.repository.SmartQrScanMasterCoordinator
import com.example.data.model.AuthSession
import com.example.data.model.AutomatedStockSummary
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CentralQrDashboardMetrics
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderFullDrilldown
import com.example.data.model.DirectSalePaymentMethod
import com.example.data.model.DirectSalePaymentStatus
import com.example.data.model.InlineQrReplacementBatchResult
import com.example.data.model.OperationResult
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.SmartQrReportKind
import com.example.data.model.StaffQrAllocationSummary
import com.example.data.repository.CustomerCreateResult
import com.example.data.repository.CustomerMasterProfileSnapshot
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OfflineSyncReport
import com.example.data.repository.VehicleTransferQrBreakdown
import com.example.export.QrStickerPdfGenerator
import com.example.export.ReportExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.StaffFeaturePermission

/**
 * Modular ViewModel controller encapsulating all reactive streams and actions for the
 * C&A GAS Complete QR Smart Scanner, Cylinder Tracking & Stock Management Update.
 */
class QrSmartUpdateController(
    private val scope: CoroutineScope,
    private val repository: InventoryRepository,
    private val sessionFlow: StateFlow<AuthSession?>,
    private val selectedDateFlow: StateFlow<String>,
    private val onFeedback: (isError: Boolean, title: String, message: String) -> Unit
) {
    private val coordinator = repository.qrSmartCoordinator
    private val smartExchange = repository.smartExchangeCoordinator
    private val smartExchangeSystem = repository.smartExchangeSystemCoordinator
    private val smartQrMaster = repository.smartQrScanMasterCoordinator
    private val customerMaster = repository.customerMasterCoordinator
    private val sivanPurchase = repository.sivanPurchaseCoordinator
    private val biSecurity = repository.biSecurityCoordinator
    private val biAnalytics = repository.biAnalyticsEngine
    private val dashboardBuilder = repository.qrSmartDashboardReportBuilder
    private val smartExchangeCommitInFlight = AtomicBoolean(false)
    private val smartQrMasterCommitInFlight = AtomicBoolean(false)

    val smartAnomalyAlerts: StateFlow<List<SmartAnomalyAlertEntity>> = biSecurity.anomalyAlertsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val dailyReconciliations: StateFlow<List<DailyStockReconciliationEntity>> = biSecurity.reconciliationsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val smartLowStockThresholds: StateFlow<List<SmartLowStockThresholdEntity>> = biSecurity.lowStockThresholdsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val centralAuditLogs: StateFlow<List<CentralSmartAuditLogEntity>> = biSecurity.centralAuditLogsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    private val _smartLowStockAlerts = MutableStateFlow<List<SmartLowStockAlertRow>>(emptyList())
    val smartLowStockAlerts: StateFlow<List<SmartLowStockAlertRow>> = _smartLowStockAlerts.asStateFlow()

    private val _biSnapshot = MutableStateFlow<BusinessIntelligenceSnapshot?>(null)
    val biSnapshot: StateFlow<BusinessIntelligenceSnapshot?> = _biSnapshot.asStateFlow()

    val sivanPurchaseBatches: StateFlow<List<SivanPurchaseBatchEntity>> = sivanPurchase.batchesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val sivanPendingBatches: StateFlow<List<SivanPurchaseBatchEntity>> = sivanPurchase.pendingBatchesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val sivanPurchaseItems: StateFlow<List<SivanPurchaseItemEntity>> = sivanPurchase.itemsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val sivanDistributions: StateFlow<List<SivanDistributionRecordEntity>> = sivanPurchase.distributionsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val activeCustomers: StateFlow<List<CustomerProfileEntity>> = customerMaster.activeCustomersFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val customerMergeAudits: StateFlow<List<CustomerMergeAuditEntity>> = customerMaster.mergeAuditsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val smartQrMasterLedger: StateFlow<List<SmartQrMovementLedgerEntity>> = smartQrMaster.ledgerFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val smartQrPendingFullReturns: StateFlow<List<SmartQrPendingFullReturnEntity>> = smartQrMaster.pendingFullReturnsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val smartQrPendingEmptyStoreReturns: StateFlow<List<SmartQrPendingEmptyStoreReturnEntity>> = smartQrMaster.pendingEmptyStoreReturnsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val smartQrOfflineQueue: StateFlow<List<SmartQrOfflineQueueEntity>> = smartQrMaster.offlineQueueFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val directSales: StateFlow<List<SmartExchangeDirectSaleEntity>> = smartExchangeSystem.directSalesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val pendingStoreReceives: StateFlow<List<PendingEmptyReturnEntity>> = smartExchangeSystem.pendingStoreReceivesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val replacements: StateFlow<List<QrReplacementHistoryEntity>> = coordinator.replacementsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val pendingReplacements: StateFlow<List<QrReplacementHistoryEntity>> = coordinator.pendingReplacementsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val jinuRefillOrders: StateFlow<List<JinuRefillOrderEntity>> = coordinator.jinuRefillOrdersFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val pendingJinuRefills: StateFlow<List<JinuRefillOrderEntity>> = coordinator.pendingJinuRefillsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val customerEmptyPendingRecords: StateFlow<List<CustomerEmptyPendingRecordEntity>> = coordinator.customerEmptyPendingFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val oldEmptyCollections: StateFlow<List<OldEmptyCollectionEntity>> = coordinator.oldEmptyCollectionsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val auditEvents: StateFlow<List<QrSmartAuditEventEntity>> = coordinator.auditEventsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    val allCylindersIncludingRetired: StateFlow<List<CylinderQrEntity>> = coordinator.allCylindersIncludingRetiredFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "QrSmartCtrl")

    private val _centralMetrics = MutableStateFlow(CentralQrDashboardMetrics())
    val centralMetrics: StateFlow<CentralQrDashboardMetrics> = _centralMetrics.asStateFlow()

    private val _automatedStockSummary = MutableStateFlow(AutomatedStockSummary())
    val automatedStockSummary: StateFlow<AutomatedStockSummary> = _automatedStockSummary.asStateFlow()

    private val _staffAllocations = MutableStateFlow<List<StaffQrAllocationSummary>>(emptyList())
    val staffAllocations: StateFlow<List<StaffQrAllocationSummary>> = _staffAllocations.asStateFlow()

    private val _latestStaffAllocPdfFile = MutableStateFlow<File?>(null)
    val latestStaffAllocPdfFile: StateFlow<File?> = _latestStaffAllocPdfFile.asStateFlow()

    private val _latestStaffAllocPdfLabel = MutableStateFlow("")
    val latestStaffAllocPdfLabel: StateFlow<String> = _latestStaffAllocPdfLabel.asStateFlow()

    private val _latestStaffAllocPdfPreviews = MutableStateFlow<List<Bitmap>>(emptyList())
    val latestStaffAllocPdfPreviews: StateFlow<List<Bitmap>> = _latestStaffAllocPdfPreviews.asStateFlow()

    private val _isGeneratingStaffPdf = MutableStateFlow(false)
    val isGeneratingStaffPdf: StateFlow<Boolean> = _isGeneratingStaffPdf.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            combine(
                repository.qrMasterCoordinator.stickerInventoryFlow,
                coordinator.allCylindersIncludingRetiredFlow,
                coordinator.jinuRefillOrdersFlow,
                coordinator.customerEmptyPendingFlow,
                coordinator.oldEmptyCollectionsFlow
            ) { _, _, _, _, _ -> Unit }
                .conflate()
                .catch { err ->
                    Log.w("QrSmartUpdateCtrl", "Non-fatal QR dashboard stream error", err)
                }
                .collect {
                    delay(250)
                    refreshDashboardAndAllocations()
                }
        }
        scope.launch(Dispatchers.IO) {
            combine(
                repository.transactionsFlow,
                repository.qrMasterCoordinator.activePendingEmptyHoldsFlow,
                coordinator.customerEmptyPendingFlow,
                selectedDateFlow
            ) { _, _, _, date -> date }
                .conflate()
                .catch { err ->
                    Log.w("QrSmartUpdateCtrl", "Non-fatal automated stock stream error", err)
                }
                .collect { date ->
                    delay(200)
                    _automatedStockSummary.value = runCatching {
                        repository.computeAutomatedStockSummary()
                    }.getOrDefault(AutomatedStockSummary())
                }
        }
    }

    fun refreshDashboardAndAllocations() {
        scope.launch(Dispatchers.IO) {
            _centralMetrics.value = runCatching {
                dashboardBuilder.computeCentralDashboardMetrics()
            }.getOrDefault(CentralQrDashboardMetrics())
            _staffAllocations.value = runCatching {
                coordinator.computeStaffQrAllocationSummaries()
            }.getOrDefault(emptyList())
            _automatedStockSummary.value = runCatching {
                repository.computeAutomatedStockSummary()
            }.getOrDefault(AutomatedStockSummary())
            _smartLowStockAlerts.value = runCatching {
                biSecurity.evaluateSmartLowStockAlerts(selectedDateFlow.value)
            }.getOrDefault(emptyList())
            val viewer = sessionFlow.value?.user
            if (viewer != null) {
                _biSnapshot.value = runCatching {
                    biAnalytics.buildSnapshot(
                        viewerRole = viewer.role,
                        businessDate = selectedDateFlow.value
                    )
                }.getOrNull()
            }
        }
    }

    // =========================================================================
    // 1. STAFF-WISE A4 QR ALLOCATION (+2 EXTRA SPARES) & PDF PRINTING
    // =========================================================================

    fun allocateStaffQrSheetAndGeneratePdf(
        context: Context,
        staffId: Long,
        standardQuantity: Int,
        extraSpares: Int = 2,
        layout: QrStickerPdfLayoutConfig = QrStickerPdfLayoutConfig()
    ) {
        val actor = sessionFlow.value?.user ?: return
        if (_isGeneratingStaffPdf.value) return
        scope.launch {
            _isGeneratingStaffPdf.value = true
            try {
                val (res, data) = withContext(Dispatchers.IO) {
                    coordinator.allocateStaffQrSheetWithSpares(
                        admin = actor,
                        targetStaffId = staffId,
                        standardQuantity = standardQuantity,
                        includeExtraSpares = extraSpares,
                        layout = layout,
                        businessDate = selectedDateFlow.value
                    )
                }
                if (res is OperationResult.Success && data != null) {
                    val pdfRes = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.generateStickerPdfFile(
                            context = context,
                            qrIds = data.allQrIds,
                            layout = layout,
                            fileNamePrefix = "cagas_staff_${data.batch.allocatedToStaffName.replace(" ", "_")}_${data.batch.startQrId}",
                            isReprint = false
                        )
                    }
                    val previews = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.renderPdfPreviewBitmaps(pdfRes.file, maxPages = 2)
                    }
                    _latestStaffAllocPdfFile.value = pdfRes.file
                    _latestStaffAllocPdfLabel.value = "${data.batch.allocatedToStaffName}: ${data.batch.startQrId} – ${data.batch.endQrId} (${data.standardQrIds.size} Std + ${data.spareQrIds.size} Spare)"
                    _latestStaffAllocPdfPreviews.value = previews
                    refreshDashboardAndAllocations()
                    onFeedback(false, "Staff QR Sheet Allocated", "${res.message} A4 PDF ready (${pdfRes.pageCount} page(s)).")
                } else {
                    onFeedback(true, "Staff QR Allocation", resultText(res))
                }
            } catch (e: Exception) {
                onFeedback(true, "Staff QR PDF Failed", e.localizedMessage ?: "Unable to generate Staff QR PDF.")
            } finally {
                _isGeneratingStaffPdf.value = false
            }
        }
    }

    fun downloadLatestStaffPdf(context: Context) {
        val file = _latestStaffAllocPdfFile.value ?: run {
            onFeedback(true, "No Staff PDF Ready", "Allocate a Staff QR sheet first.")
            return
        }
        scope.launch {
            val saved = withContext(Dispatchers.IO) { QrStickerPdfGenerator.savePdfToDownloads(context, file) }
            saved.onSuccess { path -> onFeedback(false, "Staff QR PDF Saved", "Saved to $path") }
                .onFailure { err -> onFeedback(true, "Download Failed", err.localizedMessage ?: "Failed to save PDF.") }
        }
    }

    fun printLatestStaffPdf(context: Context) {
        val file = _latestStaffAllocPdfFile.value ?: run {
            onFeedback(true, "No Staff PDF Ready", "Allocate a Staff QR sheet first.")
            return
        }
        QrStickerPdfGenerator.printPdfWithAndroidPrintManager(
            context = context,
            pdfFile = file,
            jobName = "C&A GAS Staff QR Sheet - ${_latestStaffAllocPdfLabel.value}"
        ).onFailure { err ->
            onFeedback(true, "Print Failed", err.localizedMessage ?: "Unable to open Print Manager.")
        }
    }

    // =========================================================================
    // 2. UNIVERSAL BATCH QR VALIDATION & ATOMIC SAVE ENTRY
    // =========================================================================

    suspend fun validateBatchScan(
        rawQrCodeId: String,
        workflow: SmartQrBatchWorkflow,
        alreadyAcceptedQrIds: Set<String>,
        sourceVehicleId: Long? = null,
        targetVehicleId: Long? = null,
        customerName: String = "",
        allowedProductIds: Set<Long>? = null
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawQrCodeId, com.example.data.model.BatchScanStatus.INVALID, "Not signed in.")
        return withContext(Dispatchers.IO) {
            coordinator.validateBatchScanItem(
                rawQrCodeId = rawQrCodeId,
                workflow = workflow,
                actor = actor,
                alreadyAcceptedQrIds = alreadyAcceptedQrIds,
                sourceVehicleId = sourceVehicleId,
                targetVehicleId = targetVehicleId,
                customerName = customerName,
                businessDate = selectedDateFlow.value,
                allowedProductIds = allowedProductIds
            )
        }
    }

    // =========================================================================
    // 2B. C&A SMART EXCHANGE + FUTURE PENDING EMPTY RETURN (ATOMIC)
    // =========================================================================

    suspend fun validateSmartExchangeFullQr(
        rawQrCodeId: String,
        selectedProductIds: Set<Long>,
        alreadyScannedFullQrIds: Set<String>,
        alreadyScannedEmptyQrIds: Set<String>,
        sourceVehicleId: Long?,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawQrCodeId, com.example.data.model.BatchScanStatus.INVALID, "Not signed in.")
        return withContext(Dispatchers.IO) {
            smartExchange.validateFullCylinderScan(
                rawQrCodeId = rawQrCodeId,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedFullQrIds = alreadyScannedFullQrIds,
                alreadyScannedEmptyQrIds = alreadyScannedEmptyQrIds,
                sourceVehicleId = sourceVehicleId,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun validateSmartExchangeEmptyQr(
        rawQrCodeId: String,
        selectedProductIds: Set<Long>,
        alreadyScannedEmptyQrIds: Set<String>,
        alreadyScannedFullQrIds: Set<String>,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawQrCodeId, com.example.data.model.BatchScanStatus.INVALID, "Not signed in.")
        return withContext(Dispatchers.IO) {
            smartExchange.validateEmptyCylinderScan(
                rawQrCodeId = rawQrCodeId,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedEmptyQrIds = alreadyScannedEmptyQrIds,
                alreadyScannedFullQrIds = alreadyScannedFullQrIds,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    fun commitSmartExchange(
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        addPendingConfirmed: Boolean,
        sourceVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>,
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                smartExchange.commitSmartExchangeAtomic(
                    actor = actor,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    selectedFullProductIds = selectedFullProductIds,
                    selectedEmptyProductIds = selectedEmptyProductIds,
                    fullQrCodeIds = fullQrCodeIds,
                    emptyQrCodeIds = emptyQrCodeIds,
                    addPendingConfirmed = addPendingConfirmed,
                    sourceVehicleId = sourceVehicleId,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            dispatchResult("C&A Smart Exchange", res) {
                refreshDashboardAndAllocations()
                onSuccess()
            }
        }
    }

    /**
     * Suspend, double-click-safe atomic Smart Exchange save returning the exact OperationResult
     * so the UI can preserve the temporary draft on validation failure or display the generated
     * Transaction ID confirmation card on success.
     */
    suspend fun commitSmartExchangeDetailed(
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        addPendingConfirmed: Boolean,
        sourceVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("Not signed in. Please sign in and retry.")
        if (!smartExchangeCommitInFlight.compareAndSet(false, true)) {
            return OperationResult.ValidationError("Save already in progress. Duplicate save prevented.")
        }
        return try {
            val res = withContext(Dispatchers.IO) {
                smartExchange.commitSmartExchangeAtomic(
                    actor = actor,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    selectedFullProductIds = selectedFullProductIds,
                    selectedEmptyProductIds = selectedEmptyProductIds,
                    fullQrCodeIds = fullQrCodeIds,
                    emptyQrCodeIds = emptyQrCodeIds,
                    addPendingConfirmed = addPendingConfirmed,
                    sourceVehicleId = sourceVehicleId,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            if (res is OperationResult.Success) {
                refreshDashboardAndAllocations()
                onFeedback(false, "C&A Smart Exchange", res.message)
            }
            res
        } finally {
            smartExchangeCommitInFlight.set(false)
        }
    }

    suspend fun logSmartExchangeDraftQrRemoval(
        qrCodeId: String,
        scanDirection: String,
        customerName: String,
        reason: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("Not signed in.")
        return withContext(Dispatchers.IO) {
            smartExchange.recordDraftScanRemovalAudit(
                actor = actor,
                qrCodeId = qrCodeId,
                scanDirection = scanDirection,
                customerName = customerName,
                reason = reason,
                businessDate = selectedDateFlow.value,
                staffPermissions = staffPermissions
            )
        }
    }

    fun recordAdminSmartExchangeCorrection(
        originalTransactionId: String,
        correctionSummary: String,
        reason: String
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                smartExchange.recordAdminSmartExchangeCorrection(
                    actor = actor,
                    originalTransactionId = originalTransactionId,
                    correctionSummary = correctionSummary,
                    reason = reason,
                    businessDate = selectedDateFlow.value
                )
            }
            dispatchResult("Smart Exchange Audit Correction", res)
        }
    }

    suspend fun validatePendingEmptyReturnQr(
        rawQrCodeId: String,
        selectedProductIds: Set<Long>,
        alreadyScannedItems: List<SmartExchangePendingReturnScanItem>,
        selectedPendingRecordId: Long?,
        staffPermissions: Set<StaffFeaturePermission>
    ): SmartExchangePendingReturnScanItem {
        val actor = sessionFlow.value?.user
            ?: return SmartExchangePendingReturnScanItem(
                qrCodeId = rawQrCodeId,
                status = com.example.data.model.BatchScanStatus.INVALID,
                reason = "Not signed in."
            )
        return withContext(Dispatchers.IO) {
            smartExchange.identifyAndValidatePendingReturnQr(
                rawQrCodeId = rawQrCodeId,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedItems = alreadyScannedItems,
                selectedPendingRecordId = selectedPendingRecordId,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    fun commitPendingEmptyReturnBatch(
        selectedProductIds: Set<Long>,
        acceptedItems: List<SmartExchangePendingReturnScanItem>,
        sourceVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>,
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                smartExchange.commitPendingEmptyReturnBatchAtomic(
                    actor = actor,
                    selectedProductIds = selectedProductIds,
                    acceptedItems = acceptedItems,
                    sourceVehicleId = sourceVehicleId,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            dispatchResult("Future Pending Empty Return", res) {
                refreshDashboardAndAllocations()
                onSuccess()
            }
        }
    }

    // =========================================================================
    // 2B. COMPLETE SMART EXCHANGE SYSTEM (4 INDEPENDENT OPERATIONS + STORE RECEIVE)
    // =========================================================================

    suspend fun validateSystemFullQr(
        rawQrCodeId: String,
        selectedProductIds: Set<Long>,
        alreadyScannedQrIds: Set<String>,
        sourceVehicleId: Long?,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, "No active session.")
        return withContext(Dispatchers.IO) {
            smartExchangeSystem.validateAvailableFullQr(
                rawQrCodeId = rawQrCodeId,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedQrIds = alreadyScannedQrIds,
                sourceVehicleId = sourceVehicleId,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun validateSystemEmptyQr(
        rawQrCodeId: String,
        selectedProductIds: Set<Long>,
        alreadyScannedQrIds: Set<String>,
        isOldEmptyCollection: Boolean,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, "No active session.")
        return withContext(Dispatchers.IO) {
            smartExchangeSystem.validateEmptyCollectionQr(
                rawQrCodeId = rawQrCodeId,
                actor = actor,
                selectedProductIds = selectedProductIds,
                alreadyScannedQrIds = alreadyScannedQrIds,
                isOldEmptyCollection = isOldEmptyCollection,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun commitFullCylinderDelivery(
        customerName: String,
        customerPhone: String,
        selectedFullProductIds: Set<Long>,
        selectedEmptyProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        sourceVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        if (!smartExchangeCommitInFlight.compareAndSet(false, true)) {
            return OperationResult.ValidationError("Delivery save is already in progress. Duplicate submit prevented.")
        }
        return try {
            val res = withContext(Dispatchers.IO) {
                smartExchangeSystem.commitFullCylinderDeliveryAtomic(
                    actor = actor,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    selectedFullProductIds = selectedFullProductIds,
                    selectedEmptyProductIds = selectedEmptyProductIds,
                    fullQrCodeIds = fullQrCodeIds,
                    emptyQrCodeIds = emptyQrCodeIds,
                    sourceVehicleId = sourceVehicleId,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            if (res is OperationResult.Success) {
                scope.launch(Dispatchers.IO) { refreshDashboardAndAllocations() }
            }
            res
        } finally {
            smartExchangeCommitInFlight.set(false)
        }
    }

    suspend fun commitStandaloneEmptyCollection(
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        emptyQrCodeIds: List<String>,
        sourceVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        if (!smartExchangeCommitInFlight.compareAndSet(false, true)) {
            return OperationResult.ValidationError("Empty collection save is already in progress.")
        }
        return try {
            val res = withContext(Dispatchers.IO) {
                smartExchangeSystem.commitStandaloneEmptyCollectionAtomic(
                    actor = actor,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    selectedProductIds = selectedProductIds,
                    emptyQrCodeIds = emptyQrCodeIds,
                    sourceVehicleId = sourceVehicleId,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            if (res is OperationResult.Success) {
                scope.launch(Dispatchers.IO) { refreshDashboardAndAllocations() }
            }
            res
        } finally {
            smartExchangeCommitInFlight.set(false)
        }
    }

    suspend fun commitDirectFullSale(
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        fullQrCodeIds: List<String>,
        unitSalePrice: Double,
        paymentMethod: DirectSalePaymentMethod,
        paymentStatus: DirectSalePaymentStatus,
        sourceVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        if (!smartExchangeCommitInFlight.compareAndSet(false, true)) {
            return OperationResult.ValidationError("Direct sale save is already in progress.")
        }
        return try {
            val res = withContext(Dispatchers.IO) {
                smartExchangeSystem.commitDirectFullSaleAtomic(
                    actor = actor,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    selectedProductIds = selectedProductIds,
                    fullQrCodeIds = fullQrCodeIds,
                    unitSalePrice = unitSalePrice,
                    paymentMethod = paymentMethod,
                    paymentStatus = paymentStatus,
                    sourceVehicleId = sourceVehicleId,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            if (res is OperationResult.Success) {
                scope.launch(Dispatchers.IO) { refreshDashboardAndAllocations() }
            }
            res
        } finally {
            smartExchangeCommitInFlight.set(false)
        }
    }

    suspend fun commitOldEmptyCustomerCollection(
        customerName: String,
        customerPhone: String,
        selectedProductIds: Set<Long>,
        oldEmptyQrCodeIds: List<String>,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        if (!smartExchangeCommitInFlight.compareAndSet(false, true)) {
            return OperationResult.ValidationError("Old Empty collection save is already in progress.")
        }
        return try {
            val res = withContext(Dispatchers.IO) {
                smartExchangeSystem.commitOldEmptyCustomerCollectionAtomic(
                    actor = actor,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    selectedProductIds = selectedProductIds,
                    oldEmptyQrCodeIds = oldEmptyQrCodeIds,
                    businessDate = selectedDateFlow.value,
                    notes = notes,
                    staffPermissions = staffPermissions
                )
            }
            if (res is OperationResult.Success) {
                scope.launch(Dispatchers.IO) { refreshDashboardAndAllocations() }
            }
            res
        } finally {
            smartExchangeCommitInFlight.set(false)
        }
    }

    suspend fun confirmStorePhysicalReceiveQr(
        rawQrCodeId: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        return withContext(Dispatchers.IO) {
            val res = smartExchangeSystem.confirmStorePhysicalReceiveQrAtomic(
                actor = actor,
                rawQrCodeId = rawQrCodeId,
                businessDate = selectedDateFlow.value,
                notes = notes,
                staffPermissions = staffPermissions
            )
            if (res is OperationResult.Success) {
                refreshDashboardAndAllocations()
            }
            res
        }
    }

    // =========================================================================
    // 2C-0. CUSTOMER MASTER MANAGEMENT (CREATE, SEARCH, PROFILE, ADMIN MERGE)
    // =========================================================================

    suspend fun searchCustomers(query: String): List<CustomerProfileEntity> =
        withContext(Dispatchers.IO) { customerMaster.searchCustomers(query) }

    suspend fun createCustomerProfile(
        name: String,
        mobileNumber: String = "",
        address: String = "",
        customerType: String = "RESIDENTIAL",
        notes: String = "",
        allowDuplicateOverrideByAdmin: Boolean = false
    ): CustomerCreateResult {
        val actor = sessionFlow.value?.user
            ?: return CustomerCreateResult.ValidationError("No active user session.")
        return withContext(Dispatchers.IO) {
            customerMaster.createCustomer(
                actor = actor,
                name = name,
                mobileNumber = mobileNumber,
                address = address,
                customerType = customerType,
                notes = notes,
                allowDuplicateOverrideByAdmin = allowDuplicateOverrideByAdmin,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun loadCustomerProfileSnapshot(customerId: Long): CustomerMasterProfileSnapshot? =
        withContext(Dispatchers.IO) { customerMaster.loadCustomerProfileSnapshot(customerId) }

    suspend fun mergeDuplicateCustomers(
        primaryCustomerId: Long,
        duplicateCustomerId: Long,
        reason: String
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        return withContext(Dispatchers.IO) {
            val res = customerMaster.mergeDuplicateCustomersAtomic(
                admin = actor,
                primaryCustomerId = primaryCustomerId,
                duplicateCustomerId = duplicateCustomerId,
                reason = reason,
                businessDate = selectedDateFlow.value
            )
            if (res is OperationResult.Success) {
                refreshDashboardAndAllocations()
            }
            res
        }
    }

    // =========================================================================
    // 2C. SMART QR SCAN MASTER (UNIFIED QR-FIRST SYSTEM + OFFLINE SYNC)
    // =========================================================================

    suspend fun validateSmartQrMasterScan(
        operation: SmartQrMasterOperation,
        rawQrCodeId: String,
        alreadyScannedQrIds: Set<String>,
        sourceVehicleId: Long?,
        expectedProductId: Long?,
        expectedBrand: String,
        staffPermissions: Set<StaffFeaturePermission>,
        exchangeScanFillMode: CylinderFillStatus? = null
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, "No active user session.")
        if ((operation == SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN ||
                operation == SmartQrMasterOperation.SUPPLIER_REPLACEMENT) &&
            !SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)
        ) {
            return BatchScanItemResult(rawQrCodeId, BatchScanStatus.INVALID, "Access denied: ${operation.title} is Admin only.")
        }
        return withContext(Dispatchers.IO) {
            smartQrMaster.validateQrForOperation(
                operation = operation,
                rawQrCodeId = rawQrCodeId,
                actor = actor,
                alreadyScannedQrIds = alreadyScannedQrIds,
                sourceVehicleId = sourceVehicleId,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value,
                exchangeScanFillMode = exchangeScanFillMode
            )
        }
    }

    suspend fun previewSmartQrVehicleTransfer(
        fromVehicleId: Long,
        toVehicleId: Long,
        verifiedItems: List<BatchScanItemResult>,
        expectedFullQty: Int,
        expectedEmptyQty: Int
    ): VehicleTransferQrBreakdown = withContext(Dispatchers.IO) {
        smartQrMaster.previewVehicleToVehicleBreakdown(
            fromVehicleId = fromVehicleId,
            toVehicleId = toVehicleId,
            verifiedItems = verifiedItems,
            expectedFullQty = expectedFullQty,
            expectedEmptyQty = expectedEmptyQty
        )
    }

    private suspend fun executeSmartQrMasterGuarded(
        block: suspend (com.example.data.local.UserAccountEntity, String) -> OperationResult
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        if (!smartQrMasterCommitInFlight.compareAndSet(false, true)) {
            return OperationResult.ValidationError("Operation already in progress. Duplicate submission blocked.")
        }
        return try {
            val res = withContext(Dispatchers.IO) {
                block(actor, selectedDateFlow.value)
            }
            if (res is OperationResult.Success) {
                scope.launch(Dispatchers.IO) { refreshDashboardAndAllocations() }
            }
            res
        } finally {
            smartQrMasterCommitInFlight.set(false)
        }
    }

    suspend fun commitSmartQrLoadingEmpty(
        destinationVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitLoadingEmptyAtomic(
            actor = actor,
            destinationVehicleId = destinationVehicleId,
            qrCodeIds = qrCodeIds,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun commitSmartQrFullDelivery(
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        qrCodeIds: List<String>,
        createPendingEmpty: Boolean,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitFullCylinderDeliveryAtomic(
            actor = actor,
            customerId = customerId,
            customerCode = customerCode,
            customerName = customerName,
            sourceVehicleId = sourceVehicleId,
            qrCodeIds = qrCodeIds,
            createPendingEmpty = createPendingEmpty,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun commitSmartQrCustomerFullExchange(
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        fullQrCodeIds: List<String>,
        emptyQrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitCustomerFullExchangeAtomic(
            actor = actor,
            customerId = customerId,
            customerCode = customerCode,
            customerName = customerName,
            sourceVehicleId = sourceVehicleId,
            fullQrCodeIds = fullQrCodeIds,
            emptyQrCodeIds = emptyQrCodeIds,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun submitSmartQrEmptyReturnStorePending(
        sourceVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.submitEmptyReturnStorePendingAtomic(
            actor = actor,
            sourceVehicleId = sourceVehicleId,
            qrCodeIds = qrCodeIds,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun confirmSmartQrEmptyReturnStoreReceipt(
        rawQrCodeId: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.confirmEmptyReturnStoreReceiptAtomic(
            storeActor = actor,
            rawQrCodeId = rawQrCodeId,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun commitSmartQrAuthorizedEmptyCollection(
        customerId: Long?,
        customerCode: String,
        customerName: String,
        receivingVehicleId: Long?,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitAuthorizedEmptyCollectionAtomic(
            actor = actor,
            customerName = customerName,
            receivingVehicleId = receivingVehicleId,
            qrCodeIds = qrCodeIds,
            customerId = customerId,
            customerCode = customerCode,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun commitSmartQrEmptyReturn(
        customerName: String,
        receivingVehicleId: Long?,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = commitSmartQrAuthorizedEmptyCollection(
        customerId = null,
        customerCode = "",
        customerName = customerName,
        receivingVehicleId = receivingVehicleId,
        qrCodeIds = qrCodeIds,
        expectedProductId = expectedProductId,
        expectedBrand = expectedBrand,
        notes = notes,
        staffPermissions = staffPermissions
    )

    suspend fun recordSmartQrPendingEmpty(
        customerName: String,
        productId: Long,
        brandCompany: String,
        pendingQty: Int,
        vehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>,
        customerId: Long? = null,
        customerCode: String = ""
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.recordPendingEmptyAtomic(
            actor = actor,
            customerName = customerName,
            productId = productId,
            brandCompany = brandCompany,
            pendingQty = pendingQty,
            vehicleId = vehicleId,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions,
            customerId = customerId,
            customerCode = customerCode
        )
    }

    suspend fun verifySmartQrPendingEmptyReturn(
        pendingRecordId: Long,
        qrCodeIds: List<String>,
        receivingVehicleId: Long?,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.verifyPendingEmptyQrReturnAtomic(
            actor = actor,
            pendingRecordId = pendingRecordId,
            qrCodeIds = qrCodeIds,
            receivingVehicleId = receivingVehicleId,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun commitSmartQrFullStoreExchange(
        destinationVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitFullStoreExchangeAtomic(
            actor = actor,
            destinationVehicleId = destinationVehicleId,
            qrCodeIds = qrCodeIds,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun submitSmartQrFullReturnPending(
        sourceVehicleId: Long,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.submitFullReturnToStorePendingAtomic(
            actor = actor,
            sourceVehicleId = sourceVehicleId,
            qrCodeIds = qrCodeIds,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun confirmSmartQrFullReturnStoreReceipt(
        rawQrCodeId: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.confirmFullReturnStoreReceiptAtomic(
            storeActor = actor,
            rawQrCodeId = rawQrCodeId,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun commitSmartQrVehicleTransfer(
        fromVehicleId: Long,
        toVehicleId: Long,
        qrCodeIds: List<String>,
        expectedFullQty: Int,
        expectedEmptyQty: Int,
        expectedProductId: Long?,
        expectedBrand: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitVehicleToVehicleTransferAtomic(
            actor = actor,
            fromVehicleId = fromVehicleId,
            toVehicleId = toVehicleId,
            qrCodeIds = qrCodeIds,
            expectedFullQty = expectedFullQty,
            expectedEmptyQty = expectedEmptyQty,
            expectedProductId = expectedProductId,
            expectedBrand = expectedBrand,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun validateSmartQrSupplierReplacementNewQr(
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawNewQrCodeId, BatchScanStatus.INVALID, "No active user session.")
        if (!SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)) {
            return BatchScanItemResult(rawNewQrCodeId, BatchScanStatus.INVALID, "Access denied: Supplier Replacement is Admin only.")
        }
        return withContext(Dispatchers.IO) {
            smartQrMaster.validateSupplierReplacementNewQr(
                rawNewQrCodeId = rawNewQrCodeId,
                rawOldQrCodeId = rawOldQrCodeId,
                actor = actor,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun commitSmartQrSupplierEmptyReturn(
        supplierId: Long?,
        supplierName: String,
        qrCodeIds: List<String>,
        expectedProductId: Long?,
        expectedBrand: String,
        categoryName: String,
        returnReason: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        if (!SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)) {
            OperationResult.ValidationError("Access denied: Supplier Empty Return is Admin only.")
        } else {
            smartQrMaster.commitSupplierEmptyReturnAtomic(
                actor = actor,
                supplierId = supplierId,
                supplierName = supplierName,
                qrCodeIds = qrCodeIds,
                expectedProductId = expectedProductId,
                expectedBrand = expectedBrand,
                categoryName = categoryName,
                returnReason = returnReason,
                businessDate = date,
                notes = notes,
                staffPermissions = staffPermissions
            )
        }
    }

    suspend fun commitSmartQrSupplierReplacement(
        supplierName: String,
        rawOldQrCodeId: String,
        rawNewQrCodeId: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        if (!SmartQrScanMasterCoordinator.isAdminSupplierQrAuthorized(actor)) {
            OperationResult.ValidationError("Access denied: Supplier Replacement is Admin only.")
        } else {
            smartQrMaster.commitSupplierReplacementAtomic(
                actor = actor,
                supplierName = supplierName,
                rawOldQrCodeId = rawOldQrCodeId,
                rawNewQrCodeId = rawNewQrCodeId,
                businessDate = date,
                notes = notes,
                staffPermissions = staffPermissions
            )
        }
    }

    suspend fun validateSmartQrCustomerReplacementOldQr(
        rawOldQrCodeId: String,
        customerName: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawOldQrCodeId, BatchScanStatus.INVALID, "No active user session.")
        return withContext(Dispatchers.IO) {
            smartQrMaster.validateCustomerReplacementOldQr(
                rawOldQrCodeId = rawOldQrCodeId,
                customerName = customerName,
                actor = actor,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun validateSmartQrCustomerReplacementNewQr(
        rawNewQrCodeId: String,
        rawOldQrCodeId: String,
        sourceVehicleId: Long?,
        staffPermissions: Set<StaffFeaturePermission>
    ): BatchScanItemResult {
        val actor = sessionFlow.value?.user
            ?: return BatchScanItemResult(rawNewQrCodeId, BatchScanStatus.INVALID, "No active user session.")
        return withContext(Dispatchers.IO) {
            smartQrMaster.validateCustomerReplacementNewQr(
                rawNewQrCodeId = rawNewQrCodeId,
                rawOldQrCodeId = rawOldQrCodeId,
                sourceVehicleId = sourceVehicleId,
                actor = actor,
                staffPermissions = staffPermissions,
                businessDate = selectedDateFlow.value
            )
        }
    }

    suspend fun commitSmartQrCustomerReplacement(
        customerId: Long?,
        customerCode: String,
        customerName: String,
        sourceVehicleId: Long?,
        rawOldQrCodeId: String,
        rawNewQrCodeId: String,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission>
    ): OperationResult = executeSmartQrMasterGuarded { actor, date ->
        smartQrMaster.commitCustomerCylinderReplacementAtomic(
            actor = actor,
            customerId = customerId,
            customerCode = customerCode,
            customerName = customerName,
            sourceVehicleId = sourceVehicleId,
            rawOldQrCodeId = rawOldQrCodeId,
            rawNewQrCodeId = rawNewQrCodeId,
            businessDate = date,
            notes = notes,
            staffPermissions = staffPermissions
        )
    }

    suspend fun enqueueSmartQrOfflineOperation(
        operation: SmartQrMasterOperation,
        qrCodeIds: List<String>,
        sourceVehicleId: Long?,
        targetVehicleId: Long?,
        customerName: String,
        expectedFullQty: Int,
        expectedEmptyQty: Int,
        notes: String,
        customerId: Long? = null,
        customerCode: String = "",
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        val actor = sessionFlow.value?.user
            ?: return OperationResult.ValidationError("No active user session.")
        if (!SmartQrScanMasterCoordinator.isOperationAllowed(operation, actor, staffPermissions)) {
            return OperationResult.ValidationError("Access denied: ${operation.title} is not permitted for ${actor.role.displayLabel}.")
        }
        return withContext(Dispatchers.IO) {
            smartQrMaster.enqueueOfflineOperation(
                actor = actor,
                operation = operation,
                qrCodeIds = qrCodeIds,
                sourceVehicleId = sourceVehicleId,
                targetVehicleId = targetVehicleId,
                customerName = customerName,
                expectedFullQty = expectedFullQty,
                expectedEmptyQty = expectedEmptyQty,
                businessDate = selectedDateFlow.value,
                notes = notes,
                customerId = customerId,
                customerCode = customerCode
            )
        }
    }

    suspend fun syncSmartQrOfflineQueue(): OfflineSyncReport {
        val actor = sessionFlow.value?.user
            ?: return OfflineSyncReport(0, 0, 0, 0)
        return withContext(Dispatchers.IO) {
            val report = smartQrMaster.syncPendingOfflineQueue(actor)
            if (report.syncedCount > 0) {
                refreshDashboardAndAllocations()
            }
            report
        }
    }

    fun commitBatchScan(
        workflow: SmartQrBatchWorkflow,
        qrCodeIds: List<String>,
        sourceVehicleId: Long? = null,
        targetVehicleId: Long? = null,
        customerName: String = "",
        customerPhone: String = "",
        supplierName: String = "",
        notes: String = "",
        allowedProductIds: Set<Long>? = null,
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.commitSmartQrBatch(
                    workflow = workflow,
                    actor = actor,
                    qrCodeIds = qrCodeIds,
                    businessDate = selectedDateFlow.value,
                    sourceVehicleId = sourceVehicleId,
                    targetVehicleId = targetVehicleId,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    supplierName = supplierName,
                    notes = notes,
                    allowedProductIds = allowedProductIds
                )
            }
            dispatchResult(workflow.title, res) {
                refreshDashboardAndAllocations()
                onSuccess()
            }
        }
    }

    /**
     * Inline Missing / Damaged QR Sticker Generation & Replacement directly inside
     * Empty Receive, Smart Batch QR, or Smart Exchange (zero Admin pre-registration gate).
     */
    fun generateReplacementQrsInline(
        productId: Long,
        count: Int = 1,
        oldQrCodeId: String = "",
        brandCompanyOverride: String = "",
        customerName: String = "",
        vehicleId: Long? = null,
        reason: String = "Missing or damaged QR sticker replaced inline",
        onGenerated: (InlineQrReplacementBatchResult) -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val (res, batchResult) = withContext(Dispatchers.IO) {
                coordinator.generateAndBindReplacementQrsInline(
                    actor = actor,
                    productId = productId,
                    count = count,
                    oldQrCodeId = oldQrCodeId,
                    brandCompanyOverride = brandCompanyOverride,
                    customerName = customerName,
                    vehicleId = vehicleId,
                    reason = reason,
                    businessDate = selectedDateFlow.value
                )
            }
            dispatchResult("Inline QR Replacement", res) {
                refreshDashboardAndAllocations()
                if (batchResult != null) {
                    onGenerated(batchResult)
                }
            }
        }
    }

    // =========================================================================
    // 3. DAMAGED QR STICKER REPLACEMENT (FULL & EMPTY)
    // =========================================================================

    fun submitDamagedQrReplacement(
        oldQrCodeId: String,
        newSpareQrCodeId: String,
        oldQrReadable: Boolean,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.submitDamagedQrReplacement(
                    actor = actor,
                    rawOldQrCodeId = oldQrCodeId,
                    rawNewSpareQrCodeId = newSpareQrCodeId,
                    oldQrReadable = oldQrReadable,
                    reason = reason,
                    businessDate = selectedDateFlow.value
                )
            }
            dispatchResult("Damaged QR Replacement", res) {
                refreshDashboardAndAllocations()
                onSuccess()
            }
        }
    }

    fun approvePendingQrReplacement(replacementId: Long) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.approvePendingQrReplacement(actor, replacementId, selectedDateFlow.value)
            }
            dispatchResult("QR Replacement Verification", res) { refreshDashboardAndAllocations() }
        }
    }

    fun rejectPendingQrReplacement(replacementId: Long, reason: String) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.rejectPendingQrReplacement(actor, replacementId, reason)
            }
            dispatchResult("QR Replacement Rejected", res) { refreshDashboardAndAllocations() }
        }
    }

    // =========================================================================
    // 4. OLD EMPTY COLLECTOR — NEW SPARE QR REGISTRATION & ADMIN PROCESSING
    // =========================================================================

    fun registerNewOldEmptyWithSpareQr(
        spareQrCodeId: String,
        productId: Long,
        brandCompany: String,
        cylinderSize: String,
        sourceCustomerName: String,
        sourcePhone: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.registerNewOldEmptyWithSpareQr(
                    actor = actor,
                    rawSpareQrCodeId = spareQrCodeId,
                    productId = productId,
                    brandCompany = brandCompany,
                    cylinderSizeOverride = cylinderSize,
                    sourceCustomerName = sourceCustomerName,
                    sourcePhone = sourcePhone,
                    notes = notes,
                    businessDate = selectedDateFlow.value
                )
            }
            dispatchResult("New Old Empty Registration", res) {
                refreshDashboardAndAllocations()
                onSuccess()
            }
        }
    }

    fun processOldEmptyCollection(
        collectionId: Long,
        moveToUsableStoreStock: Boolean,
        notes: String = ""
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                coordinator.processOldEmptyCollection(
                    admin = actor,
                    collectionId = collectionId,
                    moveToUsableStoreStock = moveToUsableStoreStock,
                    businessDate = selectedDateFlow.value,
                    notes = notes
                )
            }
            dispatchResult("Old Empty Verification", res) { refreshDashboardAndAllocations() }
        }
    }

    // =========================================================================
    // 5. INDIVIDUAL CYLINDER FULL DRILL-DOWN & 14 PDF / EXCEL REPORTS
    // =========================================================================

    suspend fun loadCylinderDrilldown(qrCodeId: String): CylinderFullDrilldown? =
        withContext(Dispatchers.IO) {
            dashboardBuilder.loadCylinderFullDrilldown(qrCodeId)
        }

    fun exportSmartQrReport(
        context: Context,
        kind: SmartQrReportKind,
        asPdf: Boolean,
        onExportReady: (File, String) -> Unit
    ) {
        val session = sessionFlow.value ?: return
        val generatedBy = "${session.user.displayName} (${session.user.role.name})"
        val date = selectedDateFlow.value
        scope.launch {
            try {
                val table = withContext(Dispatchers.IO) {
                    dashboardBuilder.buildSmartQrReportTable(kind, generatedBy, date)
                }
                val ext = if (asPdf) "pdf" else "xlsx"
                val mime = if (asPdf) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                val outFile = withContext(Dispatchers.IO) {
                    val file = ReportExporter.createExportFile(context, "${kind.filePrefix}_$date", ext)
                    if (asPdf) ReportExporter.writePdfToFile(table, file) else ReportExporter.writeXlsxToFile(table, file)
                    file
                }
                onExportReady(outFile, mime)
            } catch (e: Exception) {
                onFeedback(true, "QR Report Export Failed", e.localizedMessage ?: "Unable to export report.")
            }
        }
    }

    private fun dispatchResult(title: String, res: OperationResult, onSuccess: () -> Unit = {}) {
        when (res) {
            is OperationResult.Success -> {
                onFeedback(false, title, res.message)
                onSuccess()
            }
            is OperationResult.ValidationError -> onFeedback(true, title, res.message)
            is OperationResult.InsufficientStock -> onFeedback(true, title, res.message)
        }
    }

    suspend fun validateSivanPurchaseQr(
        rawQrCodeId: String,
        selectedBrand: SivanPurchaseBrand?,
        selectedSize: SivanCylinderSize?,
        alreadyScannedQrIds: Set<String>,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): SivanPurchaseQrScanValidation {
        val actor = sessionFlow.value?.user
            ?: return SivanPurchaseQrScanValidation(rawQrCodeId, false, message = "Login required.")
        return withContext(Dispatchers.IO) {
            sivanPurchase.validateSivanPurchaseQr(
                rawQrCodeId = rawQrCodeId,
                selectedBrand = selectedBrand,
                selectedSize = selectedSize,
                actor = actor,
                alreadyScannedQrIds = alreadyScannedQrIds,
                staffPermissions = staffPermissions
            )
        }
    }

    suspend fun submitSivanPurchaseBatch(
        brand: SivanPurchaseBrand,
        size: SivanCylinderSize,
        qrIds: List<String>,
        vehicleId: Long?,
        vehicleName: String,
        duplicateAttempts: Int,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            sivanPurchase.submitSivanPurchaseBatchAtomic(
                actor = actor,
                brand = brand,
                cylinderSize = size,
                qrCodeIds = qrIds,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                duplicateAttemptsCount = duplicateAttempts,
                businessDate = selectedDateFlow.value,
                notes = notes,
                staffPermissions = staffPermissions
            )
        }
        dispatchResult("SIVAN Purchase QR Scan", res)
        return res
    }

    suspend fun confirmSivanStoreReceiving(
        batchKey: String,
        confirmedQrIds: List<String>,
        missingQrIds: List<String>,
        rejectedQrIds: List<String>,
        notes: String,
        staffPermissions: Set<StaffFeaturePermission> = StaffFeaturePermission.entries.toSet()
    ): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            sivanPurchase.confirmSivanStoreReceivingAtomic(
                storeActor = actor,
                batchKey = batchKey,
                confirmedQrIds = confirmedQrIds,
                missingQrIds = missingQrIds,
                rejectedQrIds = rejectedQrIds,
                rejectionNotes = notes,
                businessDate = selectedDateFlow.value,
                staffPermissions = staffPermissions
            )
        }
        dispatchResult("Store Receiving Confirmed", res)
        return res
    }

    suspend fun verifySivanPurchaseByAdmin(batchKey: String, notes: String): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            sivanPurchase.verifySivanPurchaseByAdminAtomic(
                admin = actor,
                batchKey = batchKey,
                verificationNotes = notes,
                businessDate = selectedDateFlow.value
            )
        }
        dispatchResult("Admin Verification", res)
        return res
    }

    suspend fun distributeSivanStockToStaff(
        batchKey: String,
        targetVehicleId: Long,
        qrIds: List<String>,
        notes: String
    ): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            sivanPurchase.distributeSivanStockToStaffAtomic(
                admin = actor,
                batchKey = batchKey,
                targetVehicleId = targetVehicleId,
                qrCodeIds = qrIds,
                businessDate = selectedDateFlow.value,
                notes = notes
            )
        }
        dispatchResult("6-Staff Distribution", res)
        return res
    }

    // =========================================================================
    // BUSINESS INTELLIGENCE, ANOMALY DETECTION, RECONCILIATION & SECURE AUDIT
    // =========================================================================

    fun refreshBusinessIntelligence() {
        val viewer = sessionFlow.value?.user ?: return
        scope.launch(Dispatchers.IO) {
            _smartLowStockAlerts.value = runCatching {
                biSecurity.evaluateSmartLowStockAlerts(selectedDateFlow.value)
            }.getOrDefault(emptyList())
            _biSnapshot.value = runCatching {
                biAnalytics.buildSnapshot(
                    viewerRole = viewer.role,
                    businessDate = selectedDateFlow.value
                )
            }.getOrNull()
        }
    }

    suspend fun runSmartAnomalyScan(): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        if (actor.role != com.example.data.model.UserRole.ADMIN) {
            return OperationResult.ValidationError("Admin only: anomaly scan requires Admin permissions.")
        }
        val res = withContext(Dispatchers.IO) {
            val created = biSecurity.runAnomalyDetectionScan(selectedDateFlow.value)
            _smartLowStockAlerts.value = biSecurity.evaluateSmartLowStockAlerts(selectedDateFlow.value)
            OperationResult.Success(
                "Anomaly scan complete: $created new alert(s) recorded. Admin investigation required before action."
            )
        }
        refreshBusinessIntelligence()
        dispatchResult("Smart Anomaly Scan", res)
        return res
    }

    suspend fun verifySmartAnomalyAlert(
        alertId: Long,
        newStatus: String,
        notes: String
    ): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            biSecurity.verifyAnomalyAlertByAdmin(
                actor = actor,
                alertId = alertId,
                newStatus = newStatus,
                investigationNotes = notes,
                businessDate = selectedDateFlow.value
            )
        }
        refreshBusinessIntelligence()
        dispatchResult("Anomaly Verification", res)
        return res
    }

    suspend fun computeAndSaveDailyReconciliation(): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            biSecurity.saveDailyStockReconciliationSnapshot(
                actor = actor,
                businessDate = selectedDateFlow.value
            )
        }
        refreshBusinessIntelligence()
        dispatchResult("Daily Stock Reconciliation", res)
        return res
    }

    suspend fun verifyDailyReconciliation(
        reconciliationKey: String,
        notes: String
    ): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            biSecurity.verifyReconciliationByAdmin(
                actor = actor,
                reconciliationKey = reconciliationKey,
                verificationNotes = notes,
                businessDate = selectedDateFlow.value
            )
        }
        refreshBusinessIntelligence()
        dispatchResult("Reconciliation Verification", res)
        return res
    }

    suspend fun saveLowStockThreshold(
        thresholdKey: String,
        scopeType: String,
        targetName: String,
        gasCategory: String,
        productId: Long,
        minFullQty: Int,
        minEmptyQty: Int,
        isEnabled: Boolean
    ): OperationResult {
        val actor = sessionFlow.value?.user ?: return OperationResult.ValidationError("Login required.")
        val res = withContext(Dispatchers.IO) {
            biSecurity.upsertLowStockThresholdByAdmin(
                actor = actor,
                thresholdKey = thresholdKey,
                scopeType = scopeType,
                targetName = targetName,
                gasCategory = gasCategory,
                productId = productId,
                minFullQty = minFullQty,
                minEmptyQty = minEmptyQty,
                isEnabled = isEnabled,
                businessDate = selectedDateFlow.value
            )
        }
        refreshBusinessIntelligence()
        dispatchResult("Low Stock Threshold", res)
        return res
    }

    suspend fun exportCentralAuditCsv(context: Context): Result<File> {
        val actor = sessionFlow.value?.user ?: return Result.failure(IllegalStateException("Login required."))
        if (actor.role != com.example.data.model.UserRole.ADMIN) {
            return Result.failure(SecurityException("Only Admin can export audit reports."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val rows = biSecurity.buildUnifiedAuditFeed(limit = 500)
                val csv = biSecurity.exportAuditCsv(rows)
                val outDir = File(context.cacheDir, "audit_exports").apply { mkdirs() }
                val file = File(outDir, "ca_gas_smart_audit_${selectedDateFlow.value}_${System.currentTimeMillis()}.csv")
                file.writeText(csv)
                file
            }
        }
    }

    private fun resultText(res: OperationResult): String = when (res) {
        is OperationResult.Success -> res.message
        is OperationResult.ValidationError -> res.message
        is OperationResult.InsufficientStock -> res.message
    }
}
