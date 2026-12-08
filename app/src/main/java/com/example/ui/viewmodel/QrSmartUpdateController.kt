package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.JinuRefillOrderEntity
import com.example.data.local.OldEmptyCollectionEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.model.AuthSession
import com.example.data.model.AutomatedStockSummary
import com.example.data.model.BatchScanItemResult
import com.example.data.model.CentralQrDashboardMetrics
import com.example.data.model.CylinderFullDrilldown
import com.example.data.model.InlineQrReplacementBatchResult
import com.example.data.model.OperationResult
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.SmartQrReportKind
import com.example.data.model.StaffQrAllocationSummary
import com.example.data.repository.InventoryRepository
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
    private val dashboardBuilder = repository.qrSmartDashboardReportBuilder
    private val smartExchangeCommitInFlight = AtomicBoolean(false)

    val replacements: StateFlow<List<QrReplacementHistoryEntity>> = coordinator.replacementsFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingReplacements: StateFlow<List<QrReplacementHistoryEntity>> = coordinator.pendingReplacementsFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val jinuRefillOrders: StateFlow<List<JinuRefillOrderEntity>> = coordinator.jinuRefillOrdersFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingJinuRefills: StateFlow<List<JinuRefillOrderEntity>> = coordinator.pendingJinuRefillsFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customerEmptyPendingRecords: StateFlow<List<CustomerEmptyPendingRecordEntity>> = coordinator.customerEmptyPendingFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val oldEmptyCollections: StateFlow<List<OldEmptyCollectionEntity>> = coordinator.oldEmptyCollectionsFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val auditEvents: StateFlow<List<QrSmartAuditEventEntity>> = coordinator.auditEventsFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allCylindersIncludingRetired: StateFlow<List<CylinderQrEntity>> = coordinator.allCylindersIncludingRetiredFlow
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    private fun resultText(res: OperationResult): String = when (res) {
        is OperationResult.Success -> res.message
        is OperationResult.ValidationError -> res.message
        is OperationResult.InsufficientStock -> res.message
    }
}
