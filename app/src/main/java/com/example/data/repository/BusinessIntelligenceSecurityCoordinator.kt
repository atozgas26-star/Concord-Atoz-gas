package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AnomalyVerificationStatus
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AppNotificationEntity
import com.example.data.local.CentralSmartAuditLogEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.DailyStockReconciliationEntity
import com.example.data.local.LowStockThresholdScope
import com.example.data.local.ProductEntity
import com.example.data.local.ReconciliationVerificationStatus
import com.example.data.local.SmartAnomalyAlertEntity
import com.example.data.local.SmartAnomalyType
import com.example.data.local.SmartLowStockThresholdEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationTargetScope
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SmartLowStockAlertRow(
    val thresholdKey: String,
    val scopeType: String,
    val targetName: String,
    val gasCategory: String,
    val cylinderState: String, // FULL or EMPTY
    val currentStock: Int,
    val minimumStock: Int,
    val shortage: Int
)

data class UnifiedAuditRow(
    val auditKey: String,
    val userId: Long,
    val userName: String,
    val userRole: String,
    val actionPerformed: String,
    val qrSerialNumber: String,
    val productName: String,
    val gasCategory: String,
    val vehicleName: String,
    val customerName: String,
    val businessDate: String,
    val timestampMs: Long,
    val previousValue: String,
    val newValue: String,
    val transactionRef: String,
    val verificationStatus: String
)

/**
 * **C&A GAS – ESSENTIAL BUSINESS INTELLIGENCE & SECURITY COORDINATOR (v11.2.0)**
 *
 * Non-destructively integrates with existing Room tables & coordinators to power:
 * - Feature 1: Smart Theft & Anomaly Detection (Admin investigation mandatory; anomalies != proof of theft)
 * - Feature 3: Daily Stock Reconciliation (Store + Vehicles, Full/Empty, LPG/Industrial/MCG/Arab Gas/Emirates Gas)
 * - Feature 5: Smart Low Stock Alert configuration & evaluation (no automatic purchases)
 * - Feature 7: Centralized Strictly Append-Only Secure Smart Audit Log + Admin report export
 */
class BusinessIntelligenceSecurityCoordinator(
    private val db: ConcordDatabase
) {
    private val biDao = db.biSecurityDao()
    private val antiTheftDao = db.antiTheftDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val productDao = db.productDao()
    private val vehicleDao = db.vehicleDao()
    private val cylinderDao = db.qrCylinderDao()
    private val manualDao = db.manualStockControlDao()
    private val notificationDao = db.appNotificationDao()

    val anomalyAlertsFlow: Flow<List<SmartAnomalyAlertEntity>> = biDao.observeAnomalyAlerts()
    val reconciliationsFlow: Flow<List<DailyStockReconciliationEntity>> = biDao.observeAllReconciliations()
    val lowStockThresholdsFlow: Flow<List<SmartLowStockThresholdEntity>> = biDao.observeLowStockThresholds()
    val centralAuditLogsFlow: Flow<List<CentralSmartAuditLogEntity>> = biDao.observeCentralAuditLogs()

    companion object {
        const val ANOMALY_DISCLAIMER =
            "Important: An anomaly is not proof of theft. Admin must investigate and confirm before taking action."

        fun canViewExecutiveIntelligence(role: UserRole): Boolean =
            role == UserRole.ADMIN || role == UserRole.OWNER_VIEW || role == UserRole.SUPERVISOR

        fun canModifySecurityOrConfig(role: UserRole): Boolean =
            role == UserRole.ADMIN

        fun canViewBonusMonetaryValue(role: UserRole): Boolean =
            role == UserRole.ADMIN || role == UserRole.OWNER_VIEW || role == UserRole.SUPERVISOR

        fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    // =========================================================================
    // FEATURE 2: ON-DUTY TRACKING SAFEGUARD (AUTO-STOP ON DUTY END)
    // =========================================================================

    suspend fun closeActiveTrackingSessionOnDutyEnd(
        staffId: Long,
        businessDate: String,
        stoppedAtMs: Long = System.currentTimeMillis()
    ): Boolean {
        val activeSession = db.nextUpdateDao().getTrackingSessionOnce(staffId, businessDate)
        if (activeSession != null && activeSession.isActive) {
            db.nextUpdateDao().upsertTrackingSession(
                activeSession.copy(
                    isActive = false,
                    stoppedAtMs = stoppedAtMs,
                    stopReason = "DUTY_ENDED_AUTOMATICALLY",
                    lastHeartbeatMs = stoppedAtMs
                )
            )
            return true
        }
        return false
    }

    // =========================================================================
    // FEATURE 7: CENTRALIZED STRICTLY APPEND-ONLY SECURE SMART AUDIT LOG
    // =========================================================================

    suspend fun appendCentralAudit(
        actor: UserAccountEntity,
        actionPerformed: String,
        qrSerialNumber: String = "",
        productName: String = "",
        gasCategory: String = "",
        vehicleName: String = "",
        customerName: String = "",
        previousValue: String = "",
        newValue: String = "",
        transactionRef: String = "",
        verificationStatus: String = "RECORDED",
        businessDate: String = todayIso(),
        auditKey: String = "AUD_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
    ): Long {
        return biDao.appendCentralAuditLog(
            CentralSmartAuditLogEntity(
                auditKey = auditKey,
                userId = actor.id,
                userName = actor.displayName,
                userRole = actor.role.name,
                actionPerformed = actionPerformed.trim(),
                qrSerialNumber = qrSerialNumber.trim(),
                productName = productName.trim(),
                gasCategory = gasCategory.trim(),
                vehicleName = vehicleName.trim(),
                customerName = customerName.trim(),
                businessDate = businessDate,
                timestampMs = System.currentTimeMillis(),
                previousValue = previousValue.take(400),
                newValue = newValue.take(400),
                transactionRef = transactionRef.take(80),
                verificationStatus = verificationStatus.take(64)
            )
        )
    }

    suspend fun buildUnifiedAuditFeed(limit: Int = 400): List<UnifiedAuditRow> {
        val central = biDao.getAllCentralAuditLogsOnce().map { c ->
            UnifiedAuditRow(
                auditKey = c.auditKey,
                userId = c.userId,
                userName = c.userName,
                userRole = c.userRole,
                actionPerformed = c.actionPerformed,
                qrSerialNumber = c.qrSerialNumber,
                productName = c.productName,
                gasCategory = c.gasCategory,
                vehicleName = c.vehicleName,
                customerName = c.customerName,
                businessDate = c.businessDate,
                timestampMs = c.timestampMs,
                previousValue = c.previousValue,
                newValue = c.newValue,
                transactionRef = c.transactionRef,
                verificationStatus = c.verificationStatus
            )
        }
        val permanent = antiTheftDao.getAllPermanentAuditLogsOnce().map { p ->
            UnifiedAuditRow(
                auditKey = "PERM_${p.auditKey}",
                userId = if (p.isAdminCorrection && p.adminId > 0L) p.adminId else p.staffId,
                userName = if (p.isAdminCorrection && p.adminName.isNotBlank()) p.adminName else p.staffName.ifBlank { p.adminName },
                userRole = if (p.isAdminCorrection) UserRole.ADMIN.name else UserRole.STAFF.name,
                actionPerformed = p.operationType,
                qrSerialNumber = p.qrCodeId,
                productName = p.productName,
                gasCategory = p.brandName,
                vehicleName = p.vehicleName,
                customerName = p.customerName,
                businessDate = p.businessDate,
                timestampMs = p.timestampMs,
                previousValue = "${p.previousStatus}@${p.previousLocation}".trim('@'),
                newValue = "${p.newStatus}@${p.newLocation}".trim('@'),
                transactionRef = p.transactionRef,
                verificationStatus = if (p.isAdminCorrection) "ADMIN_CORRECTION" else "PERMANENT_LOG"
            )
        }
        return (central + permanent)
            .distinctBy { it.auditKey }
            .sortedByDescending { it.timestampMs }
            .take(limit)
    }

    fun exportAuditCsv(rows: List<UnifiedAuditRow>): String {
        val header = "Date,Timestamp,UserID,UserName,Role,Action,QRSerial,Product,Category,Vehicle,Customer,PreviousValue,NewValue,TxRef,VerificationStatus"
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
        return buildString {
            appendLine(header)
            rows.forEach { r ->
                appendLine(
                    listOf(
                        esc(r.businessDate),
                        esc(dateFmt.format(Date(r.timestampMs))),
                        r.userId.toString(),
                        esc(r.userName),
                        esc(r.userRole),
                        esc(r.actionPerformed),
                        esc(r.qrSerialNumber),
                        esc(r.productName),
                        esc(r.gasCategory),
                        esc(r.vehicleName),
                        esc(r.customerName),
                        esc(r.previousValue),
                        esc(r.newValue),
                        esc(r.transactionRef),
                        esc(r.verificationStatus)
                    ).joinToString(",")
                )
            }
        }
    }

    // =========================================================================
    // FEATURE 1: SMART THEFT & ANOMALY DETECTION (7 DETECTION RULES)
    // =========================================================================

    suspend fun recordSmartAnomalyAlert(
        alertType: String,
        severity: String = "HIGH",
        businessDate: String = todayIso(),
        staffId: Long = 0L,
        staffName: String = "",
        vehicleId: Long? = null,
        vehicleName: String = "",
        qrSerialNumber: String = "",
        productName: String = "",
        gasCategory: String = "",
        previousStockSummary: String = "",
        currentStockSummary: String = "",
        details: String,
        alertKey: String = "ANOM_${alertType}_${businessDate}_${UUID.randomUUID().toString().take(8)}"
    ): Long {
        val now = System.currentTimeMillis()
        val inserted = biDao.insertAnomalyAlertIgnore(
            SmartAnomalyAlertEntity(
                alertKey = alertKey,
                alertType = alertType,
                severity = severity,
                businessDate = businessDate,
                timestampMs = now,
                staffId = staffId,
                staffName = staffName,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                qrSerialNumber = qrSerialNumber,
                productName = productName,
                gasCategory = gasCategory,
                previousStockSummary = previousStockSummary,
                currentStockSummary = currentStockSummary,
                details = details,
                verificationStatus = AnomalyVerificationStatus.PENDING_INVESTIGATION
            )
        )
        if (inserted > 0L) {
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "anom_notif_$alertKey",
                    targetScope = NotificationTargetScope.ADMIN_OWNER.name,
                    category = NotificationCategory.SECURITY_ALERT.name,
                    title = "Smart Anomaly: ${SmartAnomalyType.labelOf(alertType)}",
                    message = "$details ($ANOMALY_DISCLAIMER)",
                    isUrgent = severity == "CRITICAL",
                    createdAtMs = now
                )
            )
        }
        return inserted
    }

    /**
     * Scans existing anti-theft alerts, stock movements, vehicle balances, and manual stock audit logs
     * for [businessDate] and surfaces all 7 anomaly classes without duplicating already-logged alerts.
     */
    suspend fun runAnomalyDetectionScan(businessDate: String = todayIso()): Int {
        var newAlerts = 0
        val now = System.currentTimeMillis()
        val antiTheftAlerts = antiTheftDao.getAllAlertsOnce()
        val products = productDao.getAllProductsOnce().associateBy { it.id }
        val vehicles = vehicleDao.getAllVehiclesOnce().filter { it.isActive }
        val openings = openingDao.getAllOpeningsOnce()
        val allTxs = txDao.getAllTransactionsOnce()
        val dayTxs = allTxs.filter { it.businessDate == businessDate }

        // 1-3 & 6: Map existing Anti-Theft security alerts (Duplicate QR, Unauthorized Transfer, QR/Product Mismatch, Unauthorized Adjustment)
        for (a in antiTheftAlerts.filter { it.businessDate == businessDate }) {
            val mappedType = when (a.alertType) {
                AntiTheftAlertType.DUPLICATE_QR -> SmartAnomalyType.DUPLICATE_QR
                AntiTheftAlertType.UNAUTHORIZED_VEHICLE -> SmartAnomalyType.UNAUTHORIZED_TRANSFER
                AntiTheftAlertType.WRONG_CYLINDER_QR -> SmartAnomalyType.QR_PRODUCT_MISMATCH
                AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT -> SmartAnomalyType.UNAUTHORIZED_MANUAL_ADJUSTMENT
                else -> null
            } ?: continue
            val key = "SYNC_AT_${a.alertKey}"
            val id = recordSmartAnomalyAlert(
                alertType = mappedType,
                severity = a.severity,
                businessDate = a.businessDate,
                staffId = a.staffId,
                staffName = a.staffName,
                vehicleId = a.vehicleId,
                vehicleName = a.vehicleName,
                qrSerialNumber = a.qrCodeId,
                productName = a.productName,
                gasCategory = a.brandName,
                previousStockSummary = a.expectedInfo,
                currentStockSummary = a.scannedInfo,
                details = a.details,
                alertKey = key
            )
            if (id > 0L) newAlerts++
        }

        // 4. Unexpected vehicle stock reductions (negative closing balance or unexplained large outbound drop)
        for (v in vehicles) {
            val rows = StockCalculator.calculateVehicleRowsForDate(
                date = businessDate,
                vehicle = v,
                products = products.values.filter { it.isActive },
                openings = openings,
                transactions = allTxs
            )
            for (row in rows) {
                if (row.fullBalance < 0 || row.emptyBalance < 0) {
                    val key = "NEG_VEH_${businessDate}_${v.id}_${row.product.id}"
                    val id = recordSmartAnomalyAlert(
                        alertType = SmartAnomalyType.UNEXPECTED_VEHICLE_STOCK_DROP,
                        severity = "CRITICAL",
                        businessDate = businessDate,
                        staffId = v.staffUserId,
                        staffName = v.name,
                        vehicleId = v.id,
                        vehicleName = v.name,
                        productName = row.product.name,
                        gasCategory = row.product.category.displayName,
                        previousStockSummary = "Opening Full=${row.oldFull}, Empty=${row.oldEmpty}",
                        currentStockSummary = "Closing Full=${row.fullBalance}, Empty=${row.emptyBalance}",
                        details = "Vehicle ${v.name} has negative stock balance for ${row.product.name} (Full=${row.fullBalance}, Empty=${row.emptyBalance}). Admin investigation required.",
                        alertKey = key
                    )
                    if (id > 0L) newAlerts++
                }
            }
        }

        // 5. Unusual full and empty cylinder movements (delivered Full vs collected Empty gap >= 10 on same vehicle/day)
        val byVehicle = dayTxs.filter { it.vehicleId != null }.groupBy { it.vehicleId!! }
        for ((vid, vTxs) in byVehicle) {
            val vName = vTxs.firstOrNull()?.vehicleName ?: vehicles.firstOrNull { it.id == vid }?.name.orEmpty()
            val fullDelivered = vTxs.filter {
                it.type == TransactionType.VEHICLE_CUSTOMER_SALE || it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE
            }.sumOf { it.quantity }
            val emptyCollected = vTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }.sumOf { it.quantity }
            val gap = kotlin.math.abs(fullDelivered - emptyCollected)
            if (fullDelivered >= 10 && gap >= 10) {
                val key = "UNUSUAL_FE_${businessDate}_$vid"
                val id = recordSmartAnomalyAlert(
                    alertType = SmartAnomalyType.UNUSUAL_FULL_EMPTY_MOVEMENT,
                    severity = "MEDIUM",
                    businessDate = businessDate,
                    staffId = vTxs.first().staffId,
                    staffName = vTxs.first().staffName,
                    vehicleId = vid,
                    vehicleName = vName,
                    previousStockSummary = "Full Delivered=$fullDelivered",
                    currentStockSummary = "Empty Collected=$emptyCollected (Gap=$gap)",
                    details = "Unusual Full vs Empty variance on $vName ($businessDate): Full Delivered=$fullDelivered vs Empty Collected=$emptyCollected (gap $gap).",
                    alertKey = key
                )
                if (id > 0L) newAlerts++
            }
        }

        // 6. Unauthorized manual stock adjustments from manual_stock_audit_logs
        val manualLogs = manualDao.getAllAuditLogsOnce()
        for (ml in manualLogs.filter { it.eventKind == "BLOCKED_ATTEMPT" }) {
            val key = "UNAUTH_MAN_${ml.auditCode}"
            val id = recordSmartAnomalyAlert(
                alertType = SmartAnomalyType.UNAUTHORIZED_MANUAL_ADJUSTMENT,
                severity = "HIGH",
                businessDate = businessDate,
                staffId = ml.usedByUserId,
                staffName = ml.usedByName,
                previousStockSummary = "Policy: LOCKED",
                currentStockSummary = "Blocked Manual Stock Attempt",
                details = "Unauthorized manual stock entry attempt by ${ml.usedByName}: ${ml.reason}",
                alertKey = key
            )
            if (id > 0L) newAlerts++
        }

        // 7. Repeated failed or suspicious operations (>= 3 blocked/alert events by same staff within 24h)
        val last24h = now - 24L * 60L * 60L * 1000L
        val recentByStaff = antiTheftAlerts
            .filter { it.timestampMs >= last24h && it.staffId > 0L }
            .groupBy { it.staffId }
        for ((staffId, alerts) in recentByStaff) {
            if (alerts.size >= 3) {
                val sample = alerts.first()
                val key = "REPEATED_SUSP_${businessDate}_$staffId"
                val id = recordSmartAnomalyAlert(
                    alertType = SmartAnomalyType.REPEATED_SUSPICIOUS_OPS,
                    severity = "CRITICAL",
                    businessDate = businessDate,
                    staffId = staffId,
                    staffName = sample.staffName,
                    vehicleId = sample.vehicleId,
                    vehicleName = sample.vehicleName,
                    qrSerialNumber = sample.qrCodeId,
                    previousStockSummary = "Threshold: 3 alerts / 24h",
                    currentStockSummary = "${alerts.size} blocked/suspicious events in 24h",
                    details = "Staff ${sample.staffName} triggered ${alerts.size} blocked/suspicious QR operations in 24 hours. Admin investigation required.",
                    alertKey = key
                )
                if (id > 0L) newAlerts++
            }
        }
        return newAlerts
    }

    /**
     * Admin-only investigation & verification of an anomaly alert.
     * Owner, Supervisor, and Staff are strictly blocked from modifying anomaly status.
     */
    suspend fun verifyAnomalyAlertByAdmin(
        actor: UserAccountEntity,
        alertId: Long,
        newStatus: String,
        investigationNotes: String,
        businessDate: String = todayIso()
    ): OperationResult {
        if (!canModifySecurityOrConfig(actor.role)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot verify or modify anomaly alerts. Admin investigation is required.")
        }
        if (newStatus !in setOf(
                AnomalyVerificationStatus.UNDER_INVESTIGATION,
                AnomalyVerificationStatus.CONFIRMED_ISSUE,
                AnomalyVerificationStatus.DISMISSED_FALSE_POSITIVE
            )
        ) {
            return OperationResult.ValidationError("Invalid anomaly verification status: $newStatus")
        }
        val cleanNotes = investigationNotes.trim()
        if (cleanNotes.length < 3) {
            return OperationResult.ValidationError("Enter Admin investigation notes (at least 3 characters) before updating anomaly status.")
        }
        val existing = biDao.getAnomalyAlertById(alertId)
            ?: return OperationResult.ValidationError("Anomaly alert #$alertId not found.")
        val now = System.currentTimeMillis()
        db.withTransaction {
            biDao.updateAnomalyVerificationByAdmin(
                alertId = alertId,
                status = newStatus,
                adminId = actor.id,
                adminName = actor.displayName,
                notes = cleanNotes,
                verifiedAtMs = now
            )
            appendCentralAudit(
                actor = actor,
                actionPerformed = "ANOMALY_VERIFICATION_UPDATED",
                qrSerialNumber = existing.qrSerialNumber,
                productName = existing.productName,
                gasCategory = existing.gasCategory,
                vehicleName = existing.vehicleName,
                previousValue = existing.verificationStatus,
                newValue = "$newStatus ($cleanNotes)",
                transactionRef = existing.alertKey,
                verificationStatus = newStatus,
                businessDate = businessDate
            )
        }
        return OperationResult.Success("Anomaly alert updated to ${AnomalyVerificationStatus.labelOf(newStatus)} by ${actor.displayName}.")
    }

    // =========================================================================
    // FEATURE 3: DAILY STOCK RECONCILIATION (NEVER AUTO-OVERWRITES STOCK/QR!)
    // Formula: Opening + Received + Transfers In - Deliveries - Transfers Out = Expected Closing
    // =========================================================================

    suspend fun computeDailyStockReconciliation(
        businessDate: String = todayIso(),
        recordedOverrides: Map<String, Pair<Int, Int>> = emptyMap()
    ): List<DailyStockReconciliationEntity> {
        val products = productDao.getAllProductsOnce().filter { it.isActive }
        val vehicles = vehicleDao.getAllVehiclesOnce().filter { it.isActive }
        val openings = openingDao.getAllOpeningsOnce()
        val allTxs = txDao.getAllTransactionsOnce()
        val cylinders = cylinderDao.getAllOnce().filter { it.isActive }
        val existingSaved = biDao.getReconciliationsForDateOnce(businessDate).associateBy { it.reconciliationKey }
        val now = System.currentTimeMillis()

        val result = mutableListOf<DailyStockReconciliationEntity>()

        // A. MAIN STORE — per Product (covering LPG, Industrial Gas, Small 48 CFT, MCG)
        val storeRows = StockCalculator.calculateStoreRowsForDate(businessDate, products, openings, allTxs)
        for (row in storeRows) {
            val dayTxs = allTxs.filter { it.businessDate == businessDate && it.productId == row.product.id }
            val receivedFull = dayTxs.filter {
                it.type == TransactionType.STORE_PURCHASE_FULL ||
                    it.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE ||
                    it.type == TransactionType.STORE_FULL_INWARD ||
                    it.type == TransactionType.STORE_ADJUST_FULL_IN
            }.sumOf { it.quantity }
            val transfersInFull = dayTxs.filter {
                it.type == TransactionType.VEHICLE_FULL_RETURN_TO_STORE ||
                    it.type == TransactionType.STORE_CUSTOMER_CHANGE_FULL_IN
            }.sumOf { it.quantity }
            val deliveriesFull = dayTxs.filter {
                it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT ||
                    it.type == TransactionType.STORE_CUSTOMER_CHANGE_FULL_OUT ||
                    it.type == TransactionType.STORE_ADJUST_FULL_OUT
            }.sumOf { it.quantity }
            val transfersOutFull = dayTxs.filter {
                it.type == TransactionType.VEHICLE_FULL_RECEIVED
            }.sumOf { it.quantity }

            val receivedEmpty = dayTxs.filter {
                it.type == TransactionType.STORE_PURCHASE_EMPTY ||
                    it.type == TransactionType.STORE_EMPTY_INWARD ||
                    it.type == TransactionType.STORE_EMPTY_FROM_CUSTOMER ||
                    it.type == TransactionType.STORE_ADJUST_EMPTY_IN
            }.sumOf { it.quantity }
            val transfersInEmpty = dayTxs.filter {
                it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE ||
                    it.type == TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_IN
            }.sumOf { it.quantity }
            val deliveriesEmpty = dayTxs.filter {
                it.type == TransactionType.STORE_EMPTY_DISPATCH ||
                    it.type == TransactionType.STORE_PURCHASE_COMPLAINT_REPLACE ||
                    it.type == TransactionType.STORE_CUSTOMER_CHANGE_EMPTY_OUT ||
                    it.type == TransactionType.STORE_ADJUST_EMPTY_OUT
            }.sumOf { it.quantity }
            val transfersOutEmpty = dayTxs.filter {
                it.type == TransactionType.VEHICLE_EMPTY_RECEIVED
            }.sumOf { it.quantity }

            val expectedFull = row.openingFull + receivedFull + transfersInFull - deliveriesFull - transfersOutFull
            val expectedEmpty = row.openingEmpty + receivedEmpty + transfersInEmpty - deliveriesEmpty - transfersOutEmpty

            val key = "RECON_${businessDate}_STORE_PROD_${row.product.id}"
            val qrStoreFull = cylinders.count { it.productId == row.product.id && it.locationType == CylinderLocationType.MAIN_STORE && it.fillStatus == CylinderFillStatus.FULL }
            val qrStoreEmpty = cylinders.count { it.productId == row.product.id && it.locationType == CylinderLocationType.MAIN_STORE && it.fillStatus == CylinderFillStatus.EMPTY }
            val hasQrForProduct = (qrStoreFull + qrStoreEmpty) > 0
            val defaultRecordedFull = if (hasQrForProduct) qrStoreFull else row.storeFullBalance
            val defaultRecordedEmpty = if (hasQrForProduct) qrStoreEmpty else row.storeEmptyBalance
            val (recFull, recEmpty) = recordedOverrides[key] ?: (defaultRecordedFull to defaultRecordedEmpty)
            val discFull = recFull - expectedFull
            val discEmpty = recEmpty - expectedEmpty
            val prev = existingSaved[key]

            result.add(
                DailyStockReconciliationEntity(
                    id = prev?.id ?: 0L,
                    reconciliationKey = key,
                    businessDate = businessDate,
                    timestampMs = now,
                    scope = "MAIN_STORE",
                    vehicleId = 0L,
                    vehicleName = "Main Store",
                    groupType = "PRODUCT",
                    groupName = row.product.name,
                    gasCategory = row.product.category.displayName,
                    brandName = if (row.product.category == ProductCategory.COOKING_GAS) "LPG (Arab/Emirates)" else "C&A GAS",
                    openingFull = row.openingFull,
                    receivedFull = receivedFull,
                    transfersInFull = transfersInFull,
                    deliveriesFull = deliveriesFull,
                    transfersOutFull = transfersOutFull,
                    expectedClosingFull = expectedFull,
                    recordedClosingFull = recFull,
                    discrepancyFull = discFull,
                    openingEmpty = row.openingEmpty,
                    receivedEmpty = receivedEmpty,
                    transfersInEmpty = transfersInEmpty,
                    deliveriesEmpty = deliveriesEmpty,
                    transfersOutEmpty = transfersOutEmpty,
                    expectedClosingEmpty = expectedEmpty,
                    recordedClosingEmpty = recEmpty,
                    discrepancyEmpty = discEmpty,
                    hasDiscrepancy = discFull != 0 || discEmpty != 0,
                    verificationStatus = prev?.verificationStatus ?: ReconciliationVerificationStatus.PENDING_ADMIN_VERIFICATION,
                    verifiedByAdminId = prev?.verifiedByAdminId ?: 0L,
                    verifiedByAdminName = prev?.verifiedByAdminName.orEmpty(),
                    verificationNotes = prev?.verificationNotes.orEmpty(),
                    verifiedAtMs = prev?.verifiedAtMs ?: 0L
                )
            )
        }

        // B. BRAND-WISE RECONCILIATION (Arab Gas & Emirates Gas — Main Store + Fleet)
        listOf("Arab Gas", "Emirates Gas").forEach { brand ->
            val brandPrior = allTxs.filter { it.businessDate < businessDate && it.purchaseCompanyName.equals(brand, ignoreCase = true) }
            val brandDay = allTxs.filter { it.businessDate == businessDate && it.purchaseCompanyName.equals(brand, ignoreCase = true) }
            val openFull = brandPrior.sumOf { StockCalculator.storeFullDelta(it) }
            val recInFull = brandDay.filter { it.type == TransactionType.STORE_PURCHASE_FULL || it.type == TransactionType.STORE_FULL_INWARD }.sumOf { it.quantity }
            val trInFull = brandDay.filter { it.type == TransactionType.VEHICLE_FULL_RETURN_TO_STORE }.sumOf { it.quantity }
            val delOutFull = brandDay.filter { it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT }.sumOf { it.quantity }
            val trOutFull = brandDay.filter { it.type == TransactionType.VEHICLE_FULL_RECEIVED }.sumOf { it.quantity }
            val expFull = openFull + recInFull + trInFull - delOutFull - trOutFull

            val openEmpty = brandPrior.sumOf { StockCalculator.storeEmptyDelta(it) }
            val recInEmpty = brandDay.filter { it.type == TransactionType.STORE_PURCHASE_EMPTY || it.type == TransactionType.STORE_EMPTY_INWARD }.sumOf { it.quantity }
            val trInEmpty = brandDay.filter { it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE }.sumOf { it.quantity }
            val delOutEmpty = brandDay.filter { it.type == TransactionType.STORE_EMPTY_DISPATCH }.sumOf { it.quantity }
            val trOutEmpty = brandDay.filter { it.type == TransactionType.VEHICLE_EMPTY_RECEIVED }.sumOf { it.quantity }
            val expEmpty = openEmpty + recInEmpty + trInEmpty - delOutEmpty - trOutEmpty

            val brandCyls = cylinders.filter { it.companyName.equals(brand, ignoreCase = true) && it.locationType == CylinderLocationType.MAIN_STORE }
            val key = "RECON_${businessDate}_BRAND_${brand.replace(" ", "_").uppercase(Locale.US)}"
            val defRecFull = if (brandCyls.isNotEmpty()) brandCyls.count { it.fillStatus == CylinderFillStatus.FULL } else expFull
            val defRecEmpty = if (brandCyls.isNotEmpty()) brandCyls.count { it.fillStatus == CylinderFillStatus.EMPTY } else expEmpty
            val (recFull, recEmpty) = recordedOverrides[key] ?: (defRecFull to defRecEmpty)
            val discFull = recFull - expFull
            val discEmpty = recEmpty - expEmpty
            val prev = existingSaved[key]

            result.add(
                DailyStockReconciliationEntity(
                    id = prev?.id ?: 0L,
                    reconciliationKey = key,
                    businessDate = businessDate,
                    timestampMs = now,
                    scope = "MAIN_STORE",
                    vehicleId = 0L,
                    vehicleName = "Main Store",
                    groupType = "BRAND",
                    groupName = brand,
                    gasCategory = ProductCategory.COOKING_GAS.displayName,
                    brandName = brand,
                    openingFull = openFull,
                    receivedFull = recInFull,
                    transfersInFull = trInFull,
                    deliveriesFull = delOutFull,
                    transfersOutFull = trOutFull,
                    expectedClosingFull = expFull,
                    recordedClosingFull = recFull,
                    discrepancyFull = discFull,
                    openingEmpty = openEmpty,
                    receivedEmpty = recInEmpty,
                    transfersInEmpty = trInEmpty,
                    deliveriesEmpty = delOutEmpty,
                    transfersOutEmpty = trOutEmpty,
                    expectedClosingEmpty = expEmpty,
                    recordedClosingEmpty = recEmpty,
                    discrepancyEmpty = discEmpty,
                    hasDiscrepancy = discFull != 0 || discEmpty != 0,
                    verificationStatus = prev?.verificationStatus ?: ReconciliationVerificationStatus.PENDING_ADMIN_VERIFICATION,
                    verifiedByAdminId = prev?.verifiedByAdminId ?: 0L,
                    verifiedByAdminName = prev?.verifiedByAdminName.orEmpty(),
                    verificationNotes = prev?.verificationNotes.orEmpty(),
                    verifiedAtMs = prev?.verifiedAtMs ?: 0L
                )
            )
        }

        // C. INDIVIDUAL VEHICLES — per active Vehicle (aggregated + product breakdown)
        for (v in vehicles) {
            val vRows = StockCalculator.calculateVehicleRowsForDate(businessDate, v, products, openings, allTxs)
            val vDayTxs = allTxs.filter { it.businessDate == businessDate && it.vehicleId == v.id }
            val openFull = vRows.sumOf { it.oldFull }
            val receivedFull = vDayTxs.filter {
                it.type == TransactionType.VEHICLE_FULL_RECEIVED ||
                    it.type == TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_IN ||
                    it.type == TransactionType.VEHICLE_ADJUST_FULL_IN
            }.sumOf { it.quantity }
            val transfersInFull = vDayTxs.filter { it.type == TransactionType.VEHICLE_TRANSFER_FULL_IN }.sumOf { it.quantity }
            val deliveriesFull = vDayTxs.filter {
                it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                    it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE ||
                    it.type == TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE ||
                    it.type == TransactionType.VEHICLE_CUSTOMER_CHANGE_FULL_OUT ||
                    it.type == TransactionType.VEHICLE_ADJUST_FULL_OUT
            }.sumOf { it.quantity }
            val transfersOutFull = vDayTxs.filter {
                it.type == TransactionType.VEHICLE_TRANSFER_FULL_OUT ||
                    it.type == TransactionType.VEHICLE_FULL_RETURN_TO_STORE ||
                    it.type == TransactionType.VEHICLE_FULL_RETURN_DISPATCH
            }.sumOf { it.quantity }
            val expectedFull = openFull + receivedFull + transfersInFull - deliveriesFull - transfersOutFull

            val openEmpty = vRows.sumOf { it.oldEmpty }
            val receivedEmpty = vDayTxs.filter {
                it.type == TransactionType.VEHICLE_EMPTY_RECEIVED ||
                    it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER ||
                    it.type == TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE ||
                    it.type == TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_IN ||
                    it.type == TransactionType.VEHICLE_ADJUST_EMPTY_IN
            }.sumOf { it.quantity }
            val transfersInEmpty = vDayTxs.filter { it.type == TransactionType.VEHICLE_TRANSFER_EMPTY_IN }.sumOf { it.quantity }
            val deliveriesEmpty = vDayTxs.filter {
                it.type == TransactionType.VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT ||
                    it.type == TransactionType.VEHICLE_ADJUST_EMPTY_OUT
            }.sumOf { it.quantity }
            val transfersOutEmpty = vDayTxs.filter {
                it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE ||
                    it.type == TransactionType.VEHICLE_EMPTY_RETURN_DISPATCH ||
                    it.type == TransactionType.VEHICLE_TRANSFER_EMPTY_OUT
            }.sumOf { it.quantity }
            val expectedEmpty = openEmpty + receivedEmpty + transfersInEmpty - deliveriesEmpty - transfersOutEmpty

            val key = "RECON_${businessDate}_VEH_${v.id}"
            val vCyls = cylinders.filter { it.locationType == CylinderLocationType.VEHICLE && it.vehicleId == v.id }
            val defRecFull = if (vCyls.isNotEmpty()) vCyls.count { it.fillStatus == CylinderFillStatus.FULL } else vRows.sumOf { it.fullBalance }
            val defRecEmpty = if (vCyls.isNotEmpty()) vCyls.count { it.fillStatus == CylinderFillStatus.EMPTY } else vRows.sumOf { it.emptyBalance }
            val (recFull, recEmpty) = recordedOverrides[key] ?: (defRecFull to defRecEmpty)
            val discFull = recFull - expectedFull
            val discEmpty = recEmpty - expectedEmpty
            val prev = existingSaved[key]

            result.add(
                DailyStockReconciliationEntity(
                    id = prev?.id ?: 0L,
                    reconciliationKey = key,
                    businessDate = businessDate,
                    timestampMs = now,
                    scope = "VEHICLE",
                    vehicleId = v.id,
                    vehicleName = v.name,
                    groupType = "CATEGORY",
                    groupName = "All Cylinders (${v.name})",
                    gasCategory = "ALL_CATEGORIES",
                    brandName = "ALL",
                    openingFull = openFull,
                    receivedFull = receivedFull,
                    transfersInFull = transfersInFull,
                    deliveriesFull = deliveriesFull,
                    transfersOutFull = transfersOutFull,
                    expectedClosingFull = expectedFull,
                    recordedClosingFull = recFull,
                    discrepancyFull = discFull,
                    openingEmpty = openEmpty,
                    receivedEmpty = receivedEmpty,
                    transfersInEmpty = transfersInEmpty,
                    deliveriesEmpty = deliveriesEmpty,
                    transfersOutEmpty = transfersOutEmpty,
                    expectedClosingEmpty = expectedEmpty,
                    recordedClosingEmpty = recEmpty,
                    discrepancyEmpty = discEmpty,
                    hasDiscrepancy = discFull != 0 || discEmpty != 0,
                    verificationStatus = prev?.verificationStatus ?: ReconciliationVerificationStatus.PENDING_ADMIN_VERIFICATION,
                    verifiedByAdminId = prev?.verifiedByAdminId ?: 0L,
                    verifiedByAdminName = prev?.verifiedByAdminName.orEmpty(),
                    verificationNotes = prev?.verificationNotes.orEmpty(),
                    verifiedAtMs = prev?.verifiedAtMs ?: 0L
                )
            )
        }
        return result
    }

    /**
     * Persists the daily reconciliation snapshot WITHOUT ever overwriting existing cylinder ownership,
     * QR registration, or stock transaction records.
     */
    suspend fun saveDailyStockReconciliationSnapshot(
        actor: UserAccountEntity,
        businessDate: String = todayIso(),
        recordedOverrides: Map<String, Pair<Int, Int>> = emptyMap()
    ): OperationResult {
        if (!canModifySecurityOrConfig(actor.role)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot save stock reconciliation snapshots. Admin only.")
        }
        val rows = computeDailyStockReconciliation(businessDate, recordedOverrides)
        db.withTransaction {
            rows.forEach { biDao.upsertReconciliation(it) }
            val discCount = rows.count { it.hasDiscrepancy }
            appendCentralAudit(
                actor = actor,
                actionPerformed = "DAILY_STOCK_RECONCILIATION_COMPUTED",
                previousValue = "Date=$businessDate",
                newValue = "Rows=${rows.size}, Discrepancies=$discCount (No auto-overwrite)",
                transactionRef = "RECON-$businessDate",
                verificationStatus = ReconciliationVerificationStatus.PENDING_ADMIN_VERIFICATION,
                businessDate = businessDate
            )
        }
        val discCount = rows.count { it.hasDiscrepancy }
        return OperationResult.Success(
            "Daily reconciliation saved for $businessDate (${rows.size} rows, $discCount discrepancies). Admin verification required before any stock correction."
        )
    }

    /**
     * Admin-only mandatory verification of a reconciliation line.
     * NEVER automatically alters stock balances or QR ownership.
     */
    suspend fun verifyReconciliationByAdmin(
        actor: UserAccountEntity,
        reconciliationKey: String,
        verificationNotes: String,
        businessDate: String = todayIso()
    ): OperationResult {
        if (!canModifySecurityOrConfig(actor.role)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot verify daily stock reconciliation. Admin verification is mandatory.")
        }
        val cleanNotes = verificationNotes.trim()
        if (cleanNotes.length < 3) {
            return OperationResult.ValidationError("Enter verification notes (minimum 3 characters).")
        }
        val existing = biDao.getReconciliationByKey(reconciliationKey)
            ?: return OperationResult.ValidationError("Reconciliation entry '$reconciliationKey' not found.")
        val newStatus = if (existing.hasDiscrepancy) {
            ReconciliationVerificationStatus.ADMIN_VERIFIED_DISCREPANCY
        } else {
            ReconciliationVerificationStatus.ADMIN_VERIFIED_MATCH
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            biDao.verifyReconciliationByAdmin(
                reconciliationKey = reconciliationKey,
                status = newStatus,
                adminId = actor.id,
                adminName = actor.displayName,
                notes = cleanNotes,
                verifiedAtMs = now
            )
            appendCentralAudit(
                actor = actor,
                actionPerformed = "DAILY_RECONCILIATION_VERIFIED",
                productName = existing.groupName,
                gasCategory = existing.gasCategory,
                vehicleName = existing.vehicleName,
                previousValue = "Expected(F=${existing.expectedClosingFull},E=${existing.expectedClosingEmpty}) vs Recorded(F=${existing.recordedClosingFull},E=${existing.recordedClosingEmpty})",
                newValue = "$newStatus: $cleanNotes",
                transactionRef = reconciliationKey,
                verificationStatus = newStatus,
                businessDate = businessDate
            )
        }
        return OperationResult.Success("Reconciliation '${existing.groupName}' verified by ${actor.displayName} ($newStatus).")
    }

    // =========================================================================
    // FEATURE 5: SMART LOW STOCK ALERT (NEVER CREATES AUTOMATIC PURCHASES!)
    // =========================================================================

    suspend fun upsertLowStockThresholdByAdmin(
        actor: UserAccountEntity,
        thresholdKey: String,
        scopeType: String,
        targetName: String,
        gasCategory: String,
        productId: Long = 0L,
        minFullQty: Int,
        minEmptyQty: Int,
        isEnabled: Boolean = true,
        businessDate: String = todayIso()
    ): OperationResult {
        if (!canModifySecurityOrConfig(actor.role)) {
            return OperationResult.ValidationError("${actor.role.displayLabel} cannot edit low stock thresholds. Admin only.")
        }
        if (minFullQty < 0 || minEmptyQty < 0) {
            return OperationResult.ValidationError("Minimum stock levels cannot be negative.")
        }
        val now = System.currentTimeMillis()
        val existing = biDao.getThresholdByKey(thresholdKey)
        db.withTransaction {
            if (existing != null) {
                biDao.updateThreshold(
                    existing.copy(
                        minFullQty = minFullQty,
                        minEmptyQty = minEmptyQty,
                        isEnabled = isEnabled,
                        updatedByAdminId = actor.id,
                        updatedByAdminName = actor.displayName,
                        updatedAtMs = now
                    )
                )
            } else {
                biDao.insertThresholdIgnore(
                    SmartLowStockThresholdEntity(
                        thresholdKey = thresholdKey,
                        scopeType = scopeType,
                        targetName = targetName,
                        gasCategory = gasCategory,
                        productId = productId,
                        minFullQty = minFullQty,
                        minEmptyQty = minEmptyQty,
                        isEnabled = isEnabled,
                        updatedByAdminId = actor.id,
                        updatedByAdminName = actor.displayName,
                        updatedAtMs = now
                    )
                )
            }
            appendCentralAudit(
                actor = actor,
                actionPerformed = "LOW_STOCK_THRESHOLD_UPDATED",
                productName = targetName,
                gasCategory = gasCategory,
                previousValue = existing?.let { "MinFull=${it.minFullQty}, MinEmpty=${it.minEmptyQty}" } ?: "Not set",
                newValue = "MinFull=$minFullQty, MinEmpty=$minEmptyQty, Enabled=$isEnabled",
                transactionRef = thresholdKey,
                verificationStatus = "ADMIN_CONFIGURED",
                businessDate = businessDate
            )
        }
        return OperationResult.Success("Saved low stock threshold for $targetName (Min Full=$minFullQty, Min Empty=$minEmptyQty).")
    }

    /**
     * Evaluates all enabled thresholds across Arab Gas, Emirates Gas, Industrial Gas, Small 48 CFT,
     * MCG, and active Products (both Full and Empty). Strictly read-only — NEVER creates purchases.
     */
    suspend fun evaluateSmartLowStockAlerts(businessDate: String = todayIso()): List<SmartLowStockAlertRow> {
        val thresholds = biDao.getAllLowStockThresholdsOnce().filter { it.isEnabled }
        val products = productDao.getAllProductsOnce().filter { it.isActive }
        val openings = openingDao.getAllOpeningsOnce()
        val allTxs = txDao.getAllTransactionsOnce()
        val cylinders = cylinderDao.getAllOnce().filter { it.isActive }
        val storeRows = StockCalculator.calculateStoreRowsForDate(businessDate, products, openings, allTxs)
        return evaluateSmartLowStockPure(thresholds, products, storeRows, cylinders, allTxs)
    }

    fun evaluateSmartLowStockPure(
        thresholds: List<SmartLowStockThresholdEntity>,
        products: List<ProductEntity>,
        storeRows: List<com.example.data.model.StoreStockRow>,
        cylinders: List<com.example.data.local.CylinderQrEntity>,
        allTxs: List<StockTransactionEntity>
    ): List<SmartLowStockAlertRow> {
        val alerts = mutableListOf<SmartLowStockAlertRow>()
        val rowByProductId = storeRows.associateBy { it.product.id }

        for (t in thresholds.filter { it.isEnabled }) {
            val (currentFull, currentEmpty) = when (t.scopeType) {
                LowStockThresholdScope.BRAND -> {
                    val brandCyls = cylinders.filter {
                        it.companyName.equals(t.targetName, ignoreCase = true) &&
                            it.locationType == CylinderLocationType.MAIN_STORE
                    }
                    if (brandCyls.isNotEmpty()) {
                        brandCyls.count { it.fillStatus == CylinderFillStatus.FULL } to
                            brandCyls.count { it.fillStatus == CylinderFillStatus.EMPTY }
                    } else {
                        val brandTxs = allTxs.filter { it.purchaseCompanyName.equals(t.targetName, ignoreCase = true) }
                        val f = brandTxs.sumOf { StockCalculator.storeFullDelta(it) }.coerceAtLeast(0)
                        val e = brandTxs.sumOf { StockCalculator.storeEmptyDelta(it) }.coerceAtLeast(0)
                        f to e
                    }
                }
                LowStockThresholdScope.CATEGORY -> {
                    val catRows = storeRows.filter { it.product.category.name == t.gasCategory }
                    catRows.sumOf { it.storeFullBalance }.coerceAtLeast(0) to
                        catRows.sumOf { it.storeEmptyBalance }.coerceAtLeast(0)
                }
                else -> {
                    val r = rowByProductId[t.productId]
                    (r?.storeFullBalance ?: 0).coerceAtLeast(0) to (r?.storeEmptyBalance ?: 0).coerceAtLeast(0)
                }
            }

            if (t.minFullQty > 0 && currentFull < t.minFullQty) {
                alerts.add(
                    SmartLowStockAlertRow(
                        thresholdKey = t.thresholdKey,
                        scopeType = t.scopeType,
                        targetName = t.targetName,
                        gasCategory = t.gasCategory,
                        cylinderState = "FULL",
                        currentStock = currentFull,
                        minimumStock = t.minFullQty,
                        shortage = t.minFullQty - currentFull
                    )
                )
            }
            if (t.minEmptyQty > 0 && currentEmpty < t.minEmptyQty) {
                alerts.add(
                    SmartLowStockAlertRow(
                        thresholdKey = t.thresholdKey,
                        scopeType = t.scopeType,
                        targetName = t.targetName,
                        gasCategory = t.gasCategory,
                        cylinderState = "EMPTY",
                        currentStock = currentEmpty,
                        minimumStock = t.minEmptyQty,
                        shortage = t.minEmptyQty - currentEmpty
                    )
                )
            }
        }
        return alerts.sortedByDescending { it.shortage }
    }
}
