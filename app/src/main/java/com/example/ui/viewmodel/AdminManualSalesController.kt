package com.example.ui.viewmodel

import com.example.data.local.AdminManualSaleAuditLogEntity
import com.example.data.local.AdminManualSaleEntity
import com.example.data.local.AdminManualSaleItemEntity
import com.example.data.local.AdminManualStockAdjustmentEntity
import com.example.data.local.AppOperatingMode
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualPaymentMethod
import com.example.data.local.SessionPreferences
import com.example.data.model.AdminManualSalesReportEngine
import com.example.data.model.AuthSession
import com.example.data.model.ManualSaleDraftInput
import com.example.data.model.ManualSalesActionResult
import com.example.data.model.ManualSalesReportSnapshot
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.AdminManualSalesCoordinator
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel delegate controller for C&A GAS Admin-Only Manual Sales Entry (Temporary Mode)
 * and Operating Mode switching.
 *
 * Enforces Admin-only write access in UI/Controller layer while delegating final atomic
 * permission & stock verification to [AdminManualSalesCoordinator] and [CloudSyncRepository].
 */
class AdminManualSalesController(
    private val scope: CoroutineScope,
    private val coordinator: AdminManualSalesCoordinator,
    private val cloudSync: CloudSyncRepository?,
    private val sessionPreferences: SessionPreferences?,
    private val sessionFlow: StateFlow<AuthSession?>,
    private val selectedDateFlow: StateFlow<String>,
    private val onFeedback: (isError: Boolean, title: String, message: String) -> Unit
) {
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastInsufficientStock = MutableStateFlow<ManualSalesActionResult.InsufficientStock?>(null)
    val lastInsufficientStock: StateFlow<ManualSalesActionResult.InsufficientStock?> = _lastInsufficientStock.asStateFlow()

    val operatingMode: StateFlow<AppOperatingMode> = coordinator.observeOperatingMode()
        .map { it?.parsedMode ?: AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS }
        .catch { err ->
            Log.w("AdminManualSalesCtrl", "Non-fatal operatingMode flow error", err)
            emit(AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS)
        }
        .stateIn(scope, SharingStarted.Eagerly, AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS)

    val allSales: StateFlow<List<AdminManualSaleEntity>> = coordinator.observeAllSales()
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "AdminManualSalesCtrl")

    val allSaleItems: StateFlow<List<AdminManualSaleItemEntity>> = coordinator.observeAllSaleItems()
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "AdminManualSalesCtrl")

    val allStockAdjustments: StateFlow<List<AdminManualStockAdjustmentEntity>> = coordinator.observeAllStockAdjustments()
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "AdminManualSalesCtrl")

    val auditLogs: StateFlow<List<AdminManualSaleAuditLogEntity>> = coordinator.observeAuditLogs()
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "AdminManualSalesCtrl")

    val allOpenings: StateFlow<List<com.example.data.local.OpeningStockEntity>> = coordinator.observeOpenings()
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList(), "AdminManualSalesCtrl")

    private val manualDataFlow = combine(
        selectedDateFlow,
        coordinator.observeAllSales(),
        coordinator.observeAllSaleItems(),
        coordinator.observeAllStockAdjustments()
    ) { date, sales, items, adjustments ->
        ManualDataBundle(date, sales, items, adjustments)
    }

    private val stockDataFlow = combine(
        coordinator.observeProducts(),
        coordinator.observeVehicles(),
        coordinator.observeOpenings(),
        coordinator.observeTransactions()
    ) { products, vehicles, openings, transactions ->
        StockDataBundle(products, vehicles, openings, transactions)
    }

    val reportSnapshot: StateFlow<ManualSalesReportSnapshot> = combine(
        manualDataFlow,
        stockDataFlow
    ) { manual, stock ->
        AdminManualSalesReportEngine.computeSnapshot(
            selectedDate = manual.selectedDate,
            sales = manual.sales,
            items = manual.items,
            adjustments = manual.adjustments,
            products = stock.products,
            vehicles = stock.vehicles,
            openings = stock.openings,
            transactions = stock.transactions
        )
    }
        .flowOn(Dispatchers.Default)
        .safeStateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ManualSalesReportSnapshot(selectedDate = selectedDateFlow.value),
            tag = "AdminManualSalesCtrl"
        )

    fun clearInsufficientStockAlert() {
        _lastInsufficientStock.value = null
    }

    fun createManualSale(
        input: ManualSaleDraftInput,
        onResult: (ManualSalesActionResult) -> Unit = {}
    ) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            _lastInsufficientStock.value = null
            try {
                val res = coordinator.createManualSaleAtomic(sessionFlow.value, input)
                handleResult(res)
                if (res is ManualSalesActionResult.Success) {
                    res.sale?.let { cloudSync?.pushAdminManualSale(it) }
                    res.auditLog?.let { cloudSync?.pushAdminManualSaleAuditLog(it) }
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun correctManualSale(
        originalSaleId: Long,
        updatedInput: ManualSaleDraftInput,
        correctionReason: String,
        onResult: (ManualSalesActionResult) -> Unit = {}
    ) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            _lastInsufficientStock.value = null
            try {
                val res = coordinator.correctManualSaleSafe(
                    actor = sessionFlow.value,
                    originalSaleId = originalSaleId,
                    updatedInput = updatedInput,
                    correctionReason = correctionReason
                )
                handleResult(res)
                if (res is ManualSalesActionResult.Success) {
                    res.sale?.let { cloudSync?.pushAdminManualSale(it) }
                    res.auditLog?.let { cloudSync?.pushAdminManualSaleAuditLog(it) }
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun cancelManualSale(
        saleId: Long,
        cancellationReason: String,
        onResult: (ManualSalesActionResult) -> Unit = {}
    ) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            try {
                val res = coordinator.cancelManualSaleAtomic(sessionFlow.value, saleId, cancellationReason)
                handleResult(res)
                if (res is ManualSalesActionResult.Success) {
                    res.sale?.let { cloudSync?.pushAdminManualSale(it) }
                    res.auditLog?.let { cloudSync?.pushAdminManualSaleAuditLog(it) }
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun recordPendingPayment(
        saleId: Long,
        additionalAmountAed: Double,
        paymentMethod: ManualPaymentMethod,
        notes: String,
        onResult: (ManualSalesActionResult) -> Unit = {}
    ) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            try {
                val res = coordinator.recordPendingPaymentAtomic(
                    actor = sessionFlow.value,
                    saleId = saleId,
                    additionalAmountAed = additionalAmountAed,
                    paymentMethod = paymentMethod,
                    notes = notes
                )
                handleResult(res)
                if (res is ManualSalesActionResult.Success) {
                    res.sale?.let { cloudSync?.pushAdminManualSale(it) }
                    res.auditLog?.let { cloudSync?.pushAdminManualSaleAuditLog(it) }
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun performManualStockAdjustment(
        adjustmentKey: String,
        businessDate: String,
        scopeTarget: String,
        vehicleId: Long?,
        gasCategory: ManualGasCategory,
        productId: Long,
        fullDelta: Int,
        emptyDelta: Int,
        reason: String,
        allowNegativeStockOverride: Boolean,
        onResult: (ManualSalesActionResult) -> Unit = {}
    ) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            _lastInsufficientStock.value = null
            try {
                val res = coordinator.performManualStockAdjustmentAtomic(
                    actor = sessionFlow.value,
                    adjustmentKey = adjustmentKey,
                    businessDate = businessDate,
                    scope = scopeTarget,
                    vehicleId = vehicleId,
                    gasCategory = gasCategory,
                    productId = productId,
                    fullDelta = fullDelta,
                    emptyDelta = emptyDelta,
                    reason = reason,
                    allowNegativeStockOverride = allowNegativeStockOverride
                )
                handleResult(res)
                if (res is ManualSalesActionResult.Success) {
                    res.adjustment?.let { cloudSync?.pushAdminManualStockAdjustment(it) }
                    res.auditLog?.let { cloudSync?.pushAdminManualSaleAuditLog(it) }
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setOperatingMode(
        newMode: AppOperatingMode,
        reason: String = "",
        onResult: (ManualSalesActionResult) -> Unit = {}
    ) {
        if (_isBusy.value) return
        scope.launch {
            _isBusy.value = true
            try {
                val res = coordinator.setOperatingModeAtomic(sessionFlow.value, newMode, reason)
                handleResult(res)
                if (res is ManualSalesActionResult.Success) {
                    sessionPreferences?.setOperatingMode(newMode)
                    cloudSync?.pushOperatingModeSetting(newMode)
                    res.auditLog?.let { cloudSync?.pushAdminManualSaleAuditLog(it) }
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun handleResult(result: ManualSalesActionResult) {
        when (result) {
            is ManualSalesActionResult.Success -> {
                onFeedback(false, "Saved", result.message)
            }
            is ManualSalesActionResult.PermissionDenied -> {
                onFeedback(true, "Admin Access Required", result.message)
            }
            is ManualSalesActionResult.InsufficientStock -> {
                _lastInsufficientStock.value = result
                onFeedback(true, result.title, result.message)
            }
            is ManualSalesActionResult.DuplicateBlocked -> {
                onFeedback(true, "Duplicate Prevented", result.message)
            }
            is ManualSalesActionResult.ValidationError -> {
                onFeedback(true, "Check Entry", result.message)
            }
        }
    }

    private data class ManualDataBundle(
        val selectedDate: String,
        val sales: List<AdminManualSaleEntity>,
        val items: List<AdminManualSaleItemEntity>,
        val adjustments: List<AdminManualStockAdjustmentEntity>
    )

    private data class StockDataBundle(
        val products: List<com.example.data.local.ProductEntity>,
        val vehicles: List<com.example.data.local.VehicleEntity>,
        val openings: List<com.example.data.local.OpeningStockEntity>,
        val transactions: List<com.example.data.local.StockTransactionEntity>
    )
}
