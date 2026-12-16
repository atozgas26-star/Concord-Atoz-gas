package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.BonusRuleAuditLogEntity
import com.example.data.local.BonusRuleConfigEntity
import com.example.data.local.CylinderCoinLedgerEntity
import com.example.data.local.EmergencyDeliveryClaimEntity
import com.example.data.local.EmergencyOrderEntity
import com.example.data.local.EmergencyOrderResponseEntity
import com.example.data.local.InvalidQrScanAlertEntity
import com.example.data.local.MonthlyRewardApprovalEntity
import com.example.data.local.NotificationDeliveryRecordEntity
import com.example.data.local.PendingEmptyReturnEntity
import com.example.data.local.ProductBonusRateEntity
import com.example.data.local.QrRegistrationRequestEntity
import com.example.data.local.QrSerialBatchEntity
import com.example.data.local.QrStickerItemEntity
import com.example.data.local.StaffDutyScheduleEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.model.AuthSession
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.EmergencyStaffResponseStatus
import com.example.data.model.InvalidScanReviewStatus
import com.example.data.model.OperationResult
import com.example.data.model.QrSerialDashboardStats
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.StaffPersonalCoinsSummary
import com.example.data.model.StaffSalesPerformanceRow
import com.example.data.model.UserRole
import com.example.data.model.VehicleCoinAccountSummary
import com.example.data.repository.BonusEmergencyCoordinator
import com.example.data.repository.InventoryRepository
import com.example.export.QrStickerPdfGenerator
import com.example.export.ReportExporter
import com.example.export.ReportTable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class MasterReportExportKind(val title: String, val filePrefix: String) {
    VEHICLE_COINS_SUMMARY("Vehicle Coin Account & Monthly Salary Report", "cagas_vehicle_coins"),
    CYLINDER_COIN_LEDGER("Cylinder-Wise Provisional Negative-to-Positive Coin Ledger", "cagas_cylinder_coin_ledger"),
    STAFF_SALES_PERFORMANCE("Staff Sales Performance Report", "cagas_staff_sales_performance"),
    EMERGENCY_ORDERS_REPORT("Emergency Orders & Delivery Rewards Report", "cagas_emergency_orders"),
    PENDING_EMPTY_RETURNS("Pending & Confirmed Empty Returns Report", "cagas_empty_returns"),
    INVALID_SCAN_ALERTS("Invalid Cylinder Scan Security Alerts Report", "cagas_invalid_scan_alerts"),
    BONUS_RULE_AUDIT("Bonus Rules & Conversion Audit Log", "cagas_bonus_audit")
}

/**
 * Modular ViewModel controller encapsulating all reactive state and commands for the
 * C&A GAS Complete Master Update (Parts 5–26).
 */
class MasterUpdateController(
    private val scope: CoroutineScope,
    private val repository: InventoryRepository,
    private val sessionFlow: StateFlow<AuthSession?>,
    private val selectedDateFlow: StateFlow<String>,
    private val onFeedback: (isError: Boolean, title: String, message: String) -> Unit
) {
    private val qrMaster = repository.qrMasterCoordinator
    private val bonusMaster = repository.bonusEmergencyCoordinator

    private val _selectedYearMonth = MutableStateFlow(BonusEmergencyCoordinator.currentYearMonth())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _latestPdfFile = MutableStateFlow<File?>(null)
    val latestPdfFile: StateFlow<File?> = _latestPdfFile.asStateFlow()

    private val _latestPdfLabel = MutableStateFlow("")
    val latestPdfLabel: StateFlow<String> = _latestPdfLabel.asStateFlow()

    private val _latestPdfPreviewPages = MutableStateFlow<List<Bitmap>>(emptyList())
    val latestPdfPreviewPages: StateFlow<List<Bitmap>> = _latestPdfPreviewPages.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    val qrSerialBatches: StateFlow<List<QrSerialBatchEntity>> = qrMaster.serialBatchesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val qrStickerInventory: StateFlow<List<QrStickerItemEntity>> = qrMaster.stickerInventoryFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val qrSerialStats: StateFlow<QrSerialDashboardStats> = combine(
        qrMaster.serialStateFlow,
        qrMaster.stickerInventoryFlow
    ) { state, stickers ->
        val prefix = state?.prefix?.ifBlank { "CAG" } ?: "CAG"
        val maxSerial = maxOf(state?.lastAllocatedSerial ?: 0, stickers.maxOfOrNull { it.serialNumber } ?: 0)
        QrSerialDashboardStats(
            totalGenerated = maxOf(state?.totalGenerated ?: 0, stickers.size),
            lastGeneratedSerial = if (maxSerial > 0) com.example.data.repository.QrMasterWorkflowCoordinator.formatQrSerial(prefix, maxSerial) else "None",
            nextAvailableSerial = com.example.data.repository.QrMasterWorkflowCoordinator.formatQrSerial(prefix, maxSerial + 1),
            totalPrinted = state?.totalPrinted ?: 0,
            totalAssigned = stickers.count { it.status == com.example.data.model.QrStickerStatus.ASSIGNED.name },
            totalUnused = stickers.count { it.status == com.example.data.model.QrStickerStatus.UNUSED.name },
            totalPendingRegistration = stickers.count { it.status == com.example.data.model.QrStickerStatus.PENDING_REGISTRATION.name },
            totalDamaged = stickers.count { it.status == com.example.data.model.QrStickerStatus.DAMAGED.name },
            totalReprinted = state?.totalReprinted ?: 0
        )
    }.safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), QrSerialDashboardStats(), "MasterUpdateCtrl")

    val qrRegistrationRequests: StateFlow<List<QrRegistrationRequestEntity>> = qrMaster.registrationRequestsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val pendingRegistrationCount: StateFlow<Int> = qrRegistrationRequests
        .map { list -> list.count { it.status == "PENDING" } }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), 0, "MasterUpdateCtrl")

    val activePendingEmptyHolds: StateFlow<List<PendingEmptyReturnEntity>> = qrMaster.activePendingEmptyHoldsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val allPendingEmptyReturns: StateFlow<List<PendingEmptyReturnEntity>> = qrMaster.allPendingEmptyReturnsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val invalidScanAlerts: StateFlow<List<InvalidQrScanAlertEntity>> = qrMaster.invalidScanAlertsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val openInvalidScanCount: StateFlow<Int> = invalidScanAlerts
        .map { list -> list.count { it.reviewStatus == InvalidScanReviewStatus.OPEN.name } }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), 0, "MasterUpdateCtrl")

    val dutySchedules: StateFlow<List<StaffDutyScheduleEntity>> = bonusMaster.dutySchedulesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val emergencyOrders: StateFlow<List<EmergencyOrderEntity>> = bonusMaster.emergencyOrdersFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val emergencyResponses: StateFlow<List<EmergencyOrderResponseEntity>> = bonusMaster.emergencyResponsesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val emergencyClaims: StateFlow<List<EmergencyDeliveryClaimEntity>> = bonusMaster.emergencyClaimsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val bonusConfig: StateFlow<BonusRuleConfigEntity> = bonusMaster.bonusConfigFlow
        .map { it ?: BonusRuleConfigEntity(id = 1) }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), BonusRuleConfigEntity(id = 1), "MasterUpdateCtrl")

    val productBonusRates: StateFlow<List<ProductBonusRateEntity>> = bonusMaster.productBonusRatesFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val bonusAuditLogs: StateFlow<List<BonusRuleAuditLogEntity>> = bonusMaster.bonusAuditLogsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val cylinderCoinLedger: StateFlow<List<CylinderCoinLedgerEntity>> = bonusMaster.cylinderCoinLedgerFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val vehicleCoinTransactions: StateFlow<List<VehicleCoinTransactionEntity>> = bonusMaster.vehicleCoinTransactionsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val monthlyApprovals: StateFlow<List<MonthlyRewardApprovalEntity>> = bonusMaster.monthlyApprovalsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    val notificationDeliveries: StateFlow<List<NotificationDeliveryRecordEntity>> = bonusMaster.notificationDeliveryRecordsFlow
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "MasterUpdateCtrl")

    private val _vehicleCoinAccounts = MutableStateFlow<List<VehicleCoinAccountSummary>>(emptyList())
    val vehicleCoinAccounts: StateFlow<List<VehicleCoinAccountSummary>> = _vehicleCoinAccounts.asStateFlow()

    private val _staffPersonalCoins = MutableStateFlow<StaffPersonalCoinsSummary?>(null)
    val staffPersonalCoins: StateFlow<StaffPersonalCoinsSummary?> = _staffPersonalCoins.asStateFlow()

    private val _staffSalesPerformance = MutableStateFlow<List<StaffSalesPerformanceRow>>(emptyList())
    val staffSalesPerformance: StateFlow<List<StaffSalesPerformanceRow>> = _staffSalesPerformance.asStateFlow()

    init {
        // Reactively refresh computed Coin & Sales Performance tables whenever underlying Room streams change
        scope.launch(Dispatchers.IO) {
            combine(
                sessionFlow,
                _selectedYearMonth,
                bonusMaster.vehicleCoinTransactionsFlow,
                bonusMaster.cylinderCoinLedgerFlow,
                bonusMaster.bonusConfigFlow
            ) { session, ym, _, _, _ -> session to ym }
                .conflate()
                .catch { err ->
                    Log.w("MasterUpdateCtrl", "Non-fatal bonus dashboard stream error", err)
                }
                .collect { (session, ym) ->
                    delay(200)
                    refreshComputedDashboards(session, ym)
                }
        }
        scope.launch(Dispatchers.IO) {
            combine(
                repository.transactionsFlow,
                qrMaster.allPendingEmptyReturnsFlow
            ) { _, _ -> Unit }
                .conflate()
                .catch { err ->
                    Log.w("MasterUpdateCtrl", "Non-fatal staff sales performance stream error", err)
                }
                .collect {
                    delay(250)
                    _staffSalesPerformance.value = runCatching {
                        bonusMaster.computeStaffSalesPerformance()
                    }.getOrDefault(emptyList())
                }
        }
    }

    private suspend fun refreshComputedDashboards(session: AuthSession?, ym: String) {
        if (session == null) {
            _vehicleCoinAccounts.value = emptyList()
            _staffPersonalCoins.value = null
            return
        }
        val role = session.user.role
        if (role == UserRole.ADMIN || role.isReadOnlyRole) {
            _vehicleCoinAccounts.value = runCatching {
                bonusMaster.computeVehicleCoinAccounts(viewerRole = role, yearMonth = ym)
            }.getOrDefault(emptyList())
            _staffPersonalCoins.value = null
        } else if (role == UserRole.STAFF) {
            // STRICT STAFF PRIVACY: only own vehicle, strictly zero AED
            _vehicleCoinAccounts.value = runCatching {
                bonusMaster.computeVehicleCoinAccounts(
                    viewerRole = UserRole.STAFF,
                    yearMonth = ym,
                    restrictToStaffId = session.user.id
                )
            }.getOrDefault(emptyList())
            _staffPersonalCoins.value = runCatching {
                bonusMaster.computeStaffPersonalCoins(staffId = session.user.id, yearMonth = ym)
            }.getOrNull()
        }
    }

    fun selectYearMonth(yearMonth: String) {
        if (yearMonth.matches(Regex("\\d{4}-\\d{2}"))) {
            _selectedYearMonth.value = yearMonth
        }
    }

    // =========================================================================
    // PARTS 5 & 6: CONTINUOUS QR SERIAL GENERATION, PDF PREVIEW, DOWNLOAD, PRINT
    // =========================================================================

    fun generateQrBatchAndPdf(
        context: Context,
        quantity: Int,
        layout: QrStickerPdfLayoutConfig
    ) {
        val actor = sessionFlow.value?.user ?: return
        if (_isGeneratingPdf.value) return
        scope.launch {
            _isGeneratingPdf.value = true
            try {
                val (res, batchData) = withContext(Dispatchers.IO) {
                    qrMaster.allocateContinuousQrBatch(actor, quantity, layout)
                }
                if (res is OperationResult.Success && batchData != null) {
                    val pdfResult = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.generateStickerPdfFile(
                            context = context,
                            qrIds = batchData.qrIds,
                            layout = layout,
                            fileNamePrefix = "cagas_${batchData.batch.startQrId}_to_${batchData.batch.endQrId}",
                            isReprint = false
                        )
                    }
                    val previews = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.renderPdfPreviewBitmaps(pdfResult.file, maxPages = 3)
                    }
                    _latestPdfFile.value = pdfResult.file
                    _latestPdfLabel.value = "${batchData.batch.startQrId} – ${batchData.batch.endQrId} (${pdfResult.stickerCount} stickers, ${pdfResult.pageCount} page(s))"
                    _latestPdfPreviewPages.value = previews
                    onFeedback(false, "QR Batch Generated", "${res.message} PDF ready (${pdfResult.pageCount} page(s)).")
                } else {
                    onFeedback(true, "QR Serial Generation", resultMessage(res))
                }
            } catch (e: Exception) {
                onFeedback(true, "PDF Generation Failed", e.localizedMessage ?: "Unable to generate QR PDF.")
            } finally {
                _isGeneratingPdf.value = false
            }
        }
    }

    fun reprintDamagedStickerAndPdf(
        context: Context,
        qrCodeId: String,
        layout: QrStickerPdfLayoutConfig,
        reason: String = "Damaged sticker replacement"
    ) {
        val actor = sessionFlow.value?.user ?: return
        if (_isGeneratingPdf.value) return
        scope.launch {
            _isGeneratingPdf.value = true
            try {
                val (res, batch) = withContext(Dispatchers.IO) {
                    qrMaster.reprintDamagedStickerSameQrId(actor, qrCodeId, layout, reason)
                }
                if (res is OperationResult.Success && batch != null) {
                    val pdfResult = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.generateStickerPdfFile(
                            context = context,
                            qrIds = listOf(batch.reprintQrId),
                            layout = layout,
                            fileNamePrefix = "cagas_reprint_${batch.reprintQrId}",
                            isReprint = true
                        )
                    }
                    val previews = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.renderPdfPreviewBitmaps(pdfResult.file, maxPages = 1)
                    }
                    _latestPdfFile.value = pdfResult.file
                    _latestPdfLabel.value = "REPRINT: ${batch.reprintQrId} (Same Permanent ID)"
                    _latestPdfPreviewPages.value = previews
                    onFeedback(false, "Damaged Sticker Reprint", res.message)
                } else {
                    onFeedback(true, "Reprint Blocked", resultMessage(res))
                }
            } catch (e: Exception) {
                onFeedback(true, "Reprint PDF Failed", e.localizedMessage ?: "Unable to create reprint PDF.")
            } finally {
                _isGeneratingPdf.value = false
            }
        }
    }

    fun downloadLatestPdfToDevice(context: Context) {
        val file = _latestPdfFile.value
        if (file == null || !file.exists()) {
            onFeedback(true, "No PDF Ready", "Generate a QR batch or reprint first.")
            return
        }
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                QrStickerPdfGenerator.savePdfToDownloads(context, file)
            }
            saved.onSuccess { path ->
                onFeedback(false, "PDF Saved", "QR Sticker PDF downloaded to $path")
            }.onFailure { err ->
                onFeedback(true, "Download Failed", err.localizedMessage ?: "Failed to save PDF.")
            }
        }
    }

    fun printLatestPdf(context: Context) {
        val file = _latestPdfFile.value
        if (file == null || !file.exists()) {
            onFeedback(true, "No PDF Ready", "Generate a QR batch or reprint first.")
            return
        }
        QrStickerPdfGenerator.printPdfWithAndroidPrintManager(
            context = context,
            pdfFile = file,
            jobName = "C&A GAS QR Stickers - ${_latestPdfLabel.value}"
        ).onFailure { err ->
            onFeedback(true, "Print Failed", err.localizedMessage ?: "Unable to open Android Print Manager.")
        }
    }

    fun downloadHistoricalBatchPdf(
        context: Context,
        batch: com.example.data.local.QrSerialBatchEntity
    ) {
        val actor = sessionFlow.value?.user ?: return
        if (_isGeneratingPdf.value) return
        scope.launch {
            _isGeneratingPdf.value = true
            try {
                val (res, exportData) = withContext(Dispatchers.IO) {
                    qrMaster.resolveHistoricalBatchForExport(actor, batch, isReprint = false)
                }
                if (res is OperationResult.Success && exportData != null) {
                    val pdfResult = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.generateStickerPdfFile(
                            context = context,
                            qrIds = exportData.qrIds,
                            layout = exportData.layout,
                            fileNamePrefix = "cagas_${batch.startQrId}_to_${batch.endQrId}_redownload",
                            isReprint = batch.isReprint
                        )
                    }
                    val previews = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.renderPdfPreviewBitmaps(pdfResult.file, maxPages = 3)
                    }
                    _latestPdfFile.value = pdfResult.file
                    _latestPdfLabel.value = "${batch.startQrId} – ${batch.endQrId} (${pdfResult.stickerCount} original stickers)"
                    _latestPdfPreviewPages.value = previews
                    val saved = withContext(Dispatchers.IO) {
                        QrStickerPdfGenerator.savePdfToDownloads(context, pdfResult.file)
                    }
                    saved.onSuccess { path ->
                        onFeedback(false, "Historical Batch Downloaded", "Saved exact original QR batch (${batch.startQrId} – ${batch.endQrId}) to $path")
                    }.onFailure { err ->
                        onFeedback(true, "Download Failed", err.localizedMessage ?: "Failed to save PDF.")
                    }
                } else {
                    onFeedback(true, "Download Blocked", resultMessage(res))
                }
            } catch (e: Exception) {
                onFeedback(true, "Historical PDF Failed", e.localizedMessage ?: "Unable to recreate historical QR batch PDF.")
            } finally {
                _isGeneratingPdf.value = false
            }
        }
    }

    fun reprintHistoricalBatchPdf(
        context: Context,
        batch: com.example.data.local.QrSerialBatchEntity
    ) {
        val actor = sessionFlow.value?.user ?: return
        if (_isGeneratingPdf.value) return
        scope.launch {
            _isGeneratingPdf.value = true
            try {
                val (res, exportData) = withContext(Dispatchers.IO) {
                    qrMaster.resolveHistoricalBatchForExport(actor, batch, isReprint = true)
                }
                if (res is OperationResult.Success && exportData != null) {
                    val pdfResult = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.generateStickerPdfFile(
                            context = context,
                            qrIds = exportData.qrIds,
                            layout = exportData.layout,
                            fileNamePrefix = "cagas_${batch.startQrId}_to_${batch.endQrId}_reprint",
                            isReprint = true
                        )
                    }
                    val previews = withContext(Dispatchers.Default) {
                        QrStickerPdfGenerator.renderPdfPreviewBitmaps(pdfResult.file, maxPages = 3)
                    }
                    _latestPdfFile.value = pdfResult.file
                    _latestPdfLabel.value = "REPRINT: ${batch.startQrId} – ${batch.endQrId} (${pdfResult.stickerCount} exact stickers)"
                    _latestPdfPreviewPages.value = previews
                    QrStickerPdfGenerator.printPdfWithAndroidPrintManager(
                        context = context,
                        pdfFile = pdfResult.file,
                        jobName = "C&A GAS QR Reprint - ${batch.startQrId} to ${batch.endQrId}"
                    ).onFailure { err ->
                        onFeedback(true, "Print Failed", err.localizedMessage ?: "Unable to open Android Print Manager.")
                    }
                } else {
                    onFeedback(true, "Reprint Blocked", resultMessage(res))
                }
            } catch (e: Exception) {
                onFeedback(true, "Reprint Failed", e.localizedMessage ?: "Unable to reprint historical QR batch.")
            } finally {
                _isGeneratingPdf.value = false
            }
        }
    }

    // =========================================================================
    // PARTS 7, 8, 9, 10: REGISTRATION, DIRECT FULL ISSUE, HOLD & ALERTS
    // =========================================================================

    fun submitFirstTimeQrRegistration(
        qrCodeId: String,
        productId: Long,
        brandCompany: String,
        cylinderSize: String,
        physicalLocation: CylinderLocationType,
        vehicleId: Long?,
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.submitFirstTimeQrRegistration(
                    actor = actor,
                    rawQrCodeId = qrCodeId,
                    productId = productId,
                    brandCompany = brandCompany,
                    cylinderSizeOverride = cylinderSize,
                    physicalLocation = physicalLocation,
                    vehicleId = vehicleId
                )
            }
            dispatchResult("QR Cylinder Registration", res, onSuccess)
        }
    }

    fun approveQrRegistration(requestId: Long, initialFillStatus: CylinderFillStatus = CylinderFillStatus.FULL) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.approveQrRegistration(actor, requestId, initialFillStatus, selectedDateFlow.value)
            }
            dispatchResult("QR Registration Approval", res)
        }
    }

    fun rejectQrRegistration(requestId: Long, reason: String) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.rejectQrRegistration(actor, requestId, reason)
            }
            dispatchResult("QR Registration Rejection", res)
        }
    }

    fun recordStaffEmptyReturnToHold(
        qrCodeId: String,
        vehicleId: Long?,
        customerName: String,
        fromVehicleEmptyStock: Boolean = false,
        notes: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.recordStaffEmptyReturnToHold(
                    actor = actor,
                    rawQrCodeId = qrCodeId,
                    vehicleId = vehicleId,
                    customerName = customerName,
                    businessDate = selectedDateFlow.value,
                    fromVehicleEmptyStock = fromVehicleEmptyStock,
                    notes = notes
                )
            }
            dispatchResult("Pending / Hold Empty Return", res, onSuccess)
        }
    }

    fun confirmStorePhysicalEmptyReceiving(qrCodeId: String, onSuccess: () -> Unit = {}) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.confirmStorePhysicalEmptyReceiving(actor, qrCodeId, selectedDateFlow.value)
            }
            dispatchResult("Confirm Store Receive", res, onSuccess)
        }
    }

    fun confirmStorePhysicalEmptyReceivingBatch(qrCodeIds: List<String>, onSuccess: () -> Unit = {}) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.confirmStorePhysicalEmptyReceivingBatch(actor, qrCodeIds, selectedDateFlow.value)
            }
            dispatchResult("Confirm Store Receive (Batch)", res, onSuccess)
        }
    }

    fun updateInvalidScanReviewStatus(alertId: Long, status: InvalidScanReviewStatus) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                qrMaster.updateInvalidScanReviewStatus(actor, alertId, status)
            }
            dispatchResult("Security Alert Review", res)
        }
    }

    // =========================================================================
    // PARTS 12, 13, 14: DUTY SCHEDULES & EMERGENCY ORDERS
    // =========================================================================

    fun saveStaffDutySchedule(schedule: StaffDutyScheduleEntity) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.saveStaffDutySchedule(actor, schedule)
            }
            dispatchResult("Duty Schedule", res)
        }
    }

    fun createEmergencyOrder(message: String, onSuccess: () -> Unit = {}) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.createEmergencyOrder(actor, message)
            }
            dispatchResult("Emergency Order", res, onSuccess)
        }
    }

    fun respondToEmergencyOrder(
        orderId: Long,
        status: EmergencyStaffResponseStatus,
        staffMessage: String = "",
        availabilityNote: String = "",
        eta: String = "",
        isNextShift: Boolean = false
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.respondToEmergencyOrder(
                    staff = actor,
                    orderId = orderId,
                    responseStatus = status,
                    staffMessage = staffMessage,
                    availabilityNote = availabilityNote,
                    estimatedCompletionTime = eta,
                    isNextShiftOption = isNextShift
                )
            }
            dispatchResult("Emergency Response", res)
        }
    }

    fun submitEmergencyDeliveryClaim(
        orderId: Long,
        billNumber: String,
        billPhotoUri: String,
        customerName: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.submitEmergencyDeliveryClaim(
                    staff = actor,
                    orderId = orderId,
                    billNumber = billNumber,
                    billPhotoUri = billPhotoUri,
                    customerName = customerName
                )
            }
            dispatchResult("Emergency Delivery Proof", res, onSuccess)
        }
    }

    fun reviewEmergencyDeliveryClaim(claimId: Long, approve: Boolean, note: String = "") {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.reviewEmergencyDeliveryClaim(actor, claimId, approve, note)
            }
            dispatchResult("Emergency Claim Review", res)
        }
    }

    // =========================================================================
    // PARTS 15–24: BONUS SETTINGS, ADJUSTMENTS, MONTHLY APPROVALS & EXPORTS
    // =========================================================================

    fun updateBonusConfig(config: BonusRuleConfigEntity, reason: String) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.updateBonusConfig(actor, config, reason)
            }
            dispatchResult("Bonus Rules & Conversion", res)
        }
    }

    fun updateProductBonusRate(productId: Long, newRate: Double, isEligible: Boolean, reason: String) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.updateProductBonusRate(actor, productId, newRate, isEligible, reason)
            }
            dispatchResult("Product Bonus Rate", res)
        }
    }

    fun addManualCoinAdjustment(vehicleId: Long, coinsDelta: Double, reason: String) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.addAdminManualCoinAdjustment(actor, vehicleId, coinsDelta, reason)
            }
            dispatchResult("Manual Coin Adjustment", res)
        }
    }

    fun approveMonthlySalaryReward(yearMonth: String, vehicleId: Long, approve: Boolean, notes: String = "") {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.approveMonthlySalaryReward(actor, yearMonth, vehicleId, approve, notes)
            }
            dispatchResult("Monthly Salary Approval", res)
        }
    }

    fun reverseCylinderCoinLedger(ledgerId: Long, reason: String) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                bonusMaster.reverseCylinderCoinLedger(actor, ledgerId, reason)
            }
            dispatchResult("Coin Ledger Reversal", res)
        }
    }

    /**
     * Generates role-safe PDF or Excel (.xlsx) reports for Master Update modules (Part 24).
     * Strictly redacts all AED / financial values whenever a Staff user exports personal data.
     */
    fun exportMasterReport(
        context: Context,
        kind: MasterReportExportKind,
        asPdf: Boolean,
        onExportReady: (File, String) -> Unit
    ) {
        val session = sessionFlow.value ?: return
        val role = session.user.role
        val allowFinancialAed = role == UserRole.ADMIN || role.isReadOnlyRole
        val ym = _selectedYearMonth.value

        scope.launch {
            try {
                val table = withContext(Dispatchers.IO) {
                    buildMasterReportTable(kind, session, allowFinancialAed, ym)
                }
                val ext = if (asPdf) "pdf" else "xlsx"
                val mime = if (asPdf) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                val outFile = withContext(Dispatchers.IO) {
                    val f = ReportExporter.createExportFile(context, "${kind.filePrefix}_$ym", ext)
                    if (asPdf) ReportExporter.writePdfToFile(table, f) else ReportExporter.writeXlsxToFile(table, f)
                    f
                }
                onExportReady(outFile, mime)
            } catch (e: Exception) {
                onFeedback(true, "Report Export Failed", e.localizedMessage ?: "Failed to generate export.")
            }
        }
    }

    private suspend fun buildMasterReportTable(
        kind: MasterReportExportKind,
        session: AuthSession,
        allowFinancialAed: Boolean,
        yearMonth: String
    ): ReportTable {
        val generatedBy = "${session.user.displayName} (${session.user.role.name})"
        return when (kind) {
            MasterReportExportKind.VEHICLE_COINS_SUMMARY -> {
                val rows = bonusMaster.computeVehicleCoinAccounts(
                    viewerRole = session.user.role,
                    yearMonth = yearMonth,
                    restrictToStaffId = if (session.user.role == UserRole.STAFF) session.user.id else null
                )
                val headers = if (allowFinancialAed) {
                    listOf("Vehicle", "Assigned Staff", "Empty Bonus", "Full+Return", "Emergency", "Month Coins", "Pending Neg", "AED Equiv")
                } else {
                    listOf("Vehicle", "Assigned Staff", "Empty Bonus", "Full+Return", "Emergency", "Month Coins", "Pending Neg")
                }
                val body = rows.map { r ->
                    val base = mutableListOf(
                        r.vehicleName,
                        r.assignedStaffName,
                        BonusEmergencyCoordinator.formatCoins(r.emptyCollectionCoins),
                        BonusEmergencyCoordinator.formatCoins(r.fullDeliveryEmptyReturnCoins),
                        BonusEmergencyCoordinator.formatCoins(r.emergencyOrderCoins),
                        BonusEmergencyCoordinator.formatCoins(r.currentMonthCoins),
                        BonusEmergencyCoordinator.formatCoins(r.pendingNegativeCoins)
                    )
                    if (allowFinancialAed) {
                        base.add("AED ${String.format(Locale.US, "%.2f", r.aedEquivalent ?: 0.0)}")
                    }
                    base
                }
                ReportTable(
                    reportTitle = "${kind.title} ($yearMonth)",
                    subtitle = "C&A GAS • Umm Al Quwain, UAE",
                    generatedBy = generatedBy,
                    headers = headers,
                    rows = body
                )
            }
            MasterReportExportKind.CYLINDER_COIN_LEDGER -> {
                val list = cylinderCoinLedger.value.let { all ->
                    if (session.user.role == UserRole.STAFF) all.filter { it.staffId == session.user.id } else all
                }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "5-Stage Provisional Negative-to-Positive Cylinder Coin Tracking",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "QR ID", "Product", "Vehicle", "Staff", "Provisional", "Settled +", "Stage"),
                    rows = list.map { e ->
                        listOf(
                            e.businessDate,
                            e.qrCodeId,
                            e.productName,
                            e.vehicleName,
                            e.staffName,
                            BonusEmergencyCoordinator.formatCoins(e.provisionalNegativeCoins),
                            BonusEmergencyCoordinator.formatCoins(e.settledPositiveCoins),
                            e.stage
                        )
                    }
                )
            }
            MasterReportExportKind.STAFF_SALES_PERFORMANCE -> {
                val list = bonusMaster.computeStaffSalesPerformance().let { all ->
                    if (session.user.role == UserRole.STAFF) all.filter { it.staffId == session.user.id } else all
                }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "Performance Monitoring Only (Zero Automatic Coins)",
                    generatedBy = generatedBy,
                    headers = listOf("Staff", "Vehicle", "Full Issued", "Deliveries", "Empty Coll", "Store Recd", "Pending Hold", "QR / Manual"),
                    rows = list.map { r ->
                        listOf(
                            r.staffName,
                            r.vehicleName,
                            r.fullIssuedToVehicle.toString(),
                            r.actualCustomerDeliveries.toString(),
                            r.emptyCollectedFromCustomer.toString(),
                            r.emptyPhysicallyReceivedByStore.toString(),
                            r.pendingHoldEmptyCount.toString(),
                            "${r.qrTransactionCount} / ${r.manualEntryTransactionCount}"
                        )
                    }
                )
            }
            MasterReportExportKind.EMERGENCY_ORDERS_REPORT -> {
                val claims = emergencyClaims.value.let { all ->
                    if (session.user.role == UserRole.STAFF) all.filter { it.staffId == session.user.id } else all
                }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "Verified Emergency Deliveries & Reward Claims",
                    generatedBy = generatedBy,
                    headers = listOf("Order Code", "Staff", "Vehicle", "Bill #", "Shift Mode", "Coins", "Status"),
                    rows = claims.map { c ->
                        listOf(
                            c.orderCode,
                            c.staffName,
                            c.vehicleName,
                            c.billNumber,
                            if (c.isOffDutyCompletion) "Off-Duty (2)" else "Duty (1)",
                            BonusEmergencyCoordinator.formatCoins(c.calculatedRewardCoins),
                            c.claimStatus
                        )
                    }
                )
            }
            MasterReportExportKind.PENDING_EMPTY_RETURNS -> {
                val holds = allPendingEmptyReturns.value.let { all ->
                    if (session.user.role == UserRole.STAFF) all.filter { it.staffId == session.user.id } else all
                }
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "Pending / Hold Empty Returns & Physical Store Receiving Log",
                    generatedBy = generatedBy,
                    headers = listOf("Date", "QR ID", "Product", "Staff", "Vehicle", "Status", "Store Confirmed By"),
                    rows = holds.map { h ->
                        listOf(h.businessDate, h.qrCodeId, h.productName, h.staffName, h.vehicleName, h.status, h.receivedByStoreActorName.ifBlank { "-" })
                    }
                )
            }
            MasterReportExportKind.INVALID_SCAN_ALERTS -> {
                val alerts = if (allowFinancialAed) invalidScanAlerts.value else emptyList()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "Immutable Invalid Cylinder Scan Security Activity History",
                    generatedBy = generatedBy,
                    headers = listOf("Incident", "Staff", "QR ID", "Product", "Expected/Actual", "Attempt", "Result", "Review"),
                    rows = alerts.map { a ->
                        listOf(
                            a.incidentCode,
                            a.staffName,
                            a.qrCodeId,
                            a.productName,
                            "${a.expectedStatus} / ${a.actualStatus}",
                            a.scanAttemptType,
                            a.resultSummary,
                            a.reviewStatus
                        )
                    }
                )
            }
            MasterReportExportKind.BONUS_RULE_AUDIT -> {
                val audits = if (allowFinancialAed) bonusAuditLogs.value else emptyList()
                ReportTable(
                    reportTitle = kind.title,
                    subtitle = "Immutable Admin Bonus & Conversion Rate Change Audit Trail",
                    generatedBy = generatedBy,
                    headers = listOf("Admin", "Rule Key", "Previous", "New", "Reason"),
                    rows = audits.map { a ->
                        listOf(a.adminName, a.ruleKey, a.previousValue, a.newValue, a.changeReason)
                    }
                )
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

    private fun resultMessage(res: OperationResult): String = when (res) {
        is OperationResult.Success -> res.message
        is OperationResult.ValidationError -> res.message
        is OperationResult.InsufficientStock -> res.message
    }
}
