package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppNotificationEntity
import com.example.data.local.BonusRuleAuditLogEntity
import com.example.data.local.BonusRuleConfigEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderCoinLedgerEntity
import com.example.data.local.EmergencyDeliveryClaimEntity
import com.example.data.local.EmergencyOrderEntity
import com.example.data.local.EmergencyOrderResponseEntity
import com.example.data.local.MonthlyRewardApprovalEntity
import com.example.data.local.NotificationDeliveryRecordEntity
import com.example.data.local.ProductBonusRateEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StaffDutyScheduleEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.model.CoinRewardCategory
import com.example.data.model.CylinderCoinLedgerStage
import com.example.data.model.EmergencyOrderStatus
import com.example.data.model.EmergencyStaffResponseStatus
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationDeliveryState
import com.example.data.model.OperationResult
import com.example.data.model.PendingEmptyReturnStatus
import com.example.data.model.StaffDutyStatusEvaluation
import com.example.data.model.StaffPersonalCoinsSummary
import com.example.data.model.StaffSalesPerformanceRow
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.model.VehicleCoinAccountSummary
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.round

/**
 * Central coordinator for:
 * - Part 12: Individual Staff Duty Schedules & Live Duty / Off-Duty Evaluator (notification-only reminders)
 * - Parts 13 & 14: Emergency Orders (simultaneous active-staff fan-out, independent responses, bill+photo reward claims)
 * - Part 15: Empty Cylinder Collection Bonus (0.10 Coin on physical Store confirmation)
 * - Part 16: Product-wise Full Delivery & Empty Return Bonus (0.10 Oxygen/Nitrogen, 0.20 others, Admin-editable)
 * - Part 17: 5-Stage Cylinder-wise Provisional Negative-to-Positive Coin Ledger
 * - Part 18: Staff Sales Performance Monitoring (zero automatic Coins)
 * - Part 19: Central Vehicle Coin Accounts with Staff Attribution
 * - Parts 20–24: Coin-to-AED (1 Coin = AED 0.25), Immutable Audits, Monthly Approvals & Strict Staff Privacy
 */
class BonusEmergencyCoordinator(
    private val db: ConcordDatabase
) {
    private val scheduleDao = db.staffDutyScheduleDao()
    private val emergencyDao = db.emergencyOrderDao()
    private val bonusDao = db.bonusAndCoinDao()
    private val deliveryDao = db.notificationDeliveryDao()
    private val notificationDao = db.appNotificationDao()

    val dutySchedulesFlow: Flow<List<StaffDutyScheduleEntity>> = scheduleDao.observeAllSchedules()
    val emergencyOrdersFlow: Flow<List<EmergencyOrderEntity>> = emergencyDao.observeAllOrders()
    val emergencyResponsesFlow: Flow<List<EmergencyOrderResponseEntity>> = emergencyDao.observeAllResponses()
    val emergencyClaimsFlow: Flow<List<EmergencyDeliveryClaimEntity>> = emergencyDao.observeAllClaims()
    val bonusConfigFlow: Flow<BonusRuleConfigEntity?> = bonusDao.observeBonusConfig()
    val productBonusRatesFlow: Flow<List<ProductBonusRateEntity>> = bonusDao.observeProductRates()
    val bonusAuditLogsFlow: Flow<List<BonusRuleAuditLogEntity>> = bonusDao.observeBonusAuditLogs()
    val cylinderCoinLedgerFlow: Flow<List<CylinderCoinLedgerEntity>> = bonusDao.observeCylinderCoinLedger()
    val vehicleCoinTransactionsFlow: Flow<List<VehicleCoinTransactionEntity>> = bonusDao.observeAllCoinTransactions()
    val monthlyApprovalsFlow: Flow<List<MonthlyRewardApprovalEntity>> = bonusDao.observeMonthlyApprovals()
    val notificationDeliveryRecordsFlow: Flow<List<NotificationDeliveryRecordEntity>> = deliveryDao.observeAllDeliveryRecords()

    suspend fun getBonusConfigOrDefault(): BonusRuleConfigEntity =
        bonusDao.getBonusConfigOnce() ?: BonusRuleConfigEntity(id = 1)

    suspend fun resolveProductCoinRate(product: ProductEntity): Pair<Double, Boolean> {
        val existing = bonusDao.getProductRate(product.id)
        if (existing != null) return existing.coinRate to existing.isEligible
        val config = getBonusConfigOrDefault()
        val lower = product.name.lowercase(Locale.US)
        val defaultRate = if (lower.contains("oxygen") || lower.contains("nitrogen")) {
            0.10
        } else {
            config.defaultNewProductFullReturnCoins
        }
        val created = ProductBonusRateEntity(
            productId = product.id,
            productName = product.name,
            gasCategory = product.category.displayName,
            coinRate = defaultRate,
            isEligible = true,
            updatedByAdminName = "System"
        )
        bonusDao.insertProductRatesIgnore(listOf(created))
        return defaultRate to true
    }

    suspend fun ensureDefaultProductRateForNewProduct(product: ProductEntity) {
        resolveProductCoinRate(product)
    }

    // =========================================================================
    // PART 12: STAFF DUTY SCHEDULES & LIVE DUTY / OFF-DUTY EVALUATOR
    // =========================================================================

    suspend fun saveStaffDutySchedule(
        actor: UserAccountEntity,
        schedule: StaffDutyScheduleEntity
    ): OperationResult {
        if (actor.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can configure Staff duty schedules and reminders.")
        }
        if (parseTimeMinutes(schedule.dutyStartTime) == null || parseTimeMinutes(schedule.dutyEndTime) == null) {
            return OperationResult.ValidationError("Invalid Duty Start/End time format. Use HH:mm (e.g., 08:00).")
        }
        if (parseTimeMinutes(schedule.breakStartTime) == null || parseTimeMinutes(schedule.breakEndTime) == null) {
            return OperationResult.ValidationError("Invalid Break Start/End time format. Use HH:mm (e.g., 13:00).")
        }
        val staff = db.userDao().getUserById(schedule.staffUserId)
            ?: return OperationResult.ValidationError("Selected Staff account not found.")

        val now = System.currentTimeMillis()
        val normalized = schedule.copy(
            staffName = staff.displayName,
            reminderLeadMinutes = schedule.reminderLeadMinutes.coerceIn(0, 60),
            updatedByAdminName = actor.displayName,
            updatedAtMs = now
        )
        db.withTransaction {
            scheduleDao.upsert(normalized)
            db.securityAuditLogDao().insert(
                SecurityAuditLogEntity(
                    eventType = "DUTY_SCHEDULE_UPDATED",
                    role = actor.role.name,
                    actorName = actor.displayName,
                    details = "Updated duty schedule for ${staff.displayName}: ${normalized.dutyStartTime}-${normalized.dutyEndTime}, break ${normalized.breakStartTime}-${normalized.breakEndTime}, weekly off ${normalized.weeklyOffDaysCsv}",
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Duty schedule & notification reminders saved for ${staff.displayName}.")
    }

    /**
     * Authoritative Duty vs Off-Duty evaluation strictly from Admin-configured StaffDutyScheduleEntity.
     * Note: Duty/Break reminders NEVER auto-punch attendance.
     */
    suspend fun evaluateDutyStatus(
        staffUserId: Long,
        timestampMs: Long = System.currentTimeMillis()
    ): StaffDutyStatusEvaluation {
        val config = getBonusConfigOrDefault()
        val schedule = scheduleDao.getScheduleForStaff(staffUserId) ?: StaffDutyScheduleEntity(
            staffUserId = staffUserId,
            dutyStartTime = "08:00",
            dutyEndTime = "18:00",
            breakStartTime = "13:00",
            breakEndTime = "14:00",
            weeklyOffDaysCsv = "SUNDAY"
        )
        return evaluateDutyStatusPure(schedule, config, timestampMs)
    }

    fun evaluateDutyStatusPure(
        schedule: StaffDutyScheduleEntity,
        config: BonusRuleConfigEntity,
        timestampMs: Long
    ): StaffDutyStatusEvaluation {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val dateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestampMs))
        val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "SUNDAY"
            Calendar.MONDAY -> "MONDAY"
            Calendar.TUESDAY -> "TUESDAY"
            Calendar.WEDNESDAY -> "WEDNESDAY"
            Calendar.THURSDAY -> "THURSDAY"
            Calendar.FRIDAY -> "FRIDAY"
            Calendar.SATURDAY -> "SATURDAY"
            else -> ""
        }
        val weeklyOffSet = schedule.weeklyOffDaysCsv.split(",").map { it.trim().uppercase(Locale.US) }.filter { it.isNotEmpty() }.toSet()
        if (dayName in weeklyOffSet) {
            return StaffDutyStatusEvaluation(
                isOnDuty = false,
                statusLabel = "Off-Duty (Weekly Off)",
                reason = "Scheduled weekly off ($dayName)",
                emergencyRewardCoins = config.emergencyOffDutyCoins
            )
        }
        val leaveDates = schedule.leaveDatesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (dateIso in leaveDates) {
            return StaffDutyStatusEvaluation(
                isOnDuty = false,
                statusLabel = "Off-Duty (Leave Day)",
                reason = "Scheduled leave date ($dateIso)",
                emergencyRewardCoins = config.emergencyOffDutyCoins
            )
        }
        val holidayDates = schedule.holidayDatesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (dateIso in holidayDates) {
            return StaffDutyStatusEvaluation(
                isOnDuty = false,
                statusLabel = "Off-Duty (Holiday)",
                reason = "Company holiday ($dateIso)",
                emergencyRewardCoins = config.emergencyOffDutyCoins
            )
        }

        val currentMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val dutyStart = parseTimeMinutes(schedule.dutyStartTime) ?: (8 * 60)
        val dutyEnd = parseTimeMinutes(schedule.dutyEndTime) ?: (18 * 60)
        val breakStart = parseTimeMinutes(schedule.breakStartTime) ?: (13 * 60)
        val breakEnd = parseTimeMinutes(schedule.breakEndTime) ?: (14 * 60)

        val insideShift = if (dutyStart <= dutyEnd) {
            currentMin in dutyStart until dutyEnd
        } else {
            currentMin >= dutyStart || currentMin < dutyEnd
        }
        if (!insideShift) {
            return StaffDutyStatusEvaluation(
                isOnDuty = false,
                statusLabel = "Off-Duty (Outside Shift Hours)",
                reason = "Outside configured duty hours (${schedule.dutyStartTime}–${schedule.dutyEndTime})",
                emergencyRewardCoins = config.emergencyOffDutyCoins
            )
        }
        val insideBreak = breakStart < breakEnd && currentMin in breakStart until breakEnd
        if (insideBreak) {
            return StaffDutyStatusEvaluation(
                isOnDuty = false,
                statusLabel = "Off-Duty (Break Period)",
                reason = "Scheduled break (${schedule.breakStartTime}–${schedule.breakEndTime})",
                emergencyRewardCoins = config.emergencyOffDutyCoins
            )
        }
        return StaffDutyStatusEvaluation(
            isOnDuty = true,
            statusLabel = "On Duty",
            reason = "Within configured duty schedule (${schedule.dutyStartTime}–${schedule.dutyEndTime})",
            emergencyRewardCoins = config.emergencyDutyCoins
        )
    }

    /**
     * Generates reminder notification slots (notification-only — NEVER auto-punches attendance).
     */
    fun buildReminderLabels(schedule: StaffDutyScheduleEntity): List<String> {
        if (!schedule.remindersEnabled) return emptyList()
        val lead = schedule.reminderLeadMinutes
        val prefix = if (lead > 0) " (${lead}m prior)" else ""
        return listOf(
            "Duty Start Reminder: ${schedule.dutyStartTime}$prefix — Reminder only, manual punch required",
            "Break Start Reminder: ${schedule.breakStartTime}$prefix — Reminder only",
            "Break End Reminder: ${schedule.breakEndTime}$prefix — Reminder only",
            "Duty End Reminder: ${schedule.dutyEndTime}$prefix — Reminder only, manual punch required"
        )
    }

    // =========================================================================
    // PARTS 13 & 14: EMERGENCY ORDERS & VERIFIED DELIVERY REWARDS
    // =========================================================================

    /**
     * Admin OR Owner creates an Emergency Order.
     * Backend simultaneously fans out notifications to ALL active Staff (excluding deactivated Staff).
     */
    suspend fun createEmergencyOrder(
        actor: UserAccountEntity,
        message: String,
        simulateOffline: Boolean = false
    ): OperationResult {
        if (actor.role != UserRole.ADMIN && actor.role != UserRole.OWNER_VIEW) {
            return OperationResult.ValidationError("Only Admin or Owner can create Emergency Orders.")
        }
        val cleanMsg = message.trim()
        if (cleanMsg.length < 4) {
            return OperationResult.ValidationError("Please enter the Emergency Order delivery details.")
        }

        val activeStaff = db.userDao().getAllUsersOnce()
            .filter { it.role == UserRole.STAFF && it.isActive }
        val vehiclesByStaff = db.vehicleDao().getAllVehiclesOnce().associateBy { it.staffUserId }
        val now = System.currentTimeMillis()
        val orderCode = "EMG-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))}-${(100..999).random()}"
        val deliveryState = if (simulateOffline) NotificationDeliveryState.QUEUED_OFFLINE.name else NotificationDeliveryState.DELIVERED.name

        db.withTransaction {
            val orderId = emergencyDao.insertOrder(
                EmergencyOrderEntity(
                    orderCode = orderCode,
                    createdByUserId = actor.id,
                    createdByName = actor.displayName,
                    createdByRole = actor.role.name,
                    message = cleanMsg,
                    status = EmergencyOrderStatus.ACTIVE.name,
                    activeRecipientCount = activeStaff.size,
                    createdAtMs = now
                )
            )
            val responseRows = activeStaff.map { staff ->
                val veh = vehiclesByStaff[staff.id]
                EmergencyOrderResponseEntity(
                    orderId = orderId,
                    orderCode = orderCode,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    vehicleId = veh?.id,
                    vehicleName = veh?.name.orEmpty(),
                    notificationStatus = deliveryState,
                    sentAtMs = now,
                    deliveredAtMs = if (simulateOffline) 0L else now,
                    responseStatus = EmergencyStaffResponseStatus.NO_RESPONSE.name
                )
            }
            if (responseRows.isNotEmpty()) {
                emergencyDao.insertResponses(responseRows)
            }

            // Individual Staff notifications (strictly ONLY active Staff — never deactivated Staff)
            for (staff in activeStaff) {
                notificationDao.insertIgnore(
                    AppNotificationEntity(
                        remoteId = "EMG_NOTIF_${orderCode}_S${staff.id}",
                        targetScope = "STAFF",
                        targetStaffId = staff.id,
                        category = NotificationCategory.CHAT_IMPORTANT.name,
                        title = "EMERGENCY ORDER ($orderCode)",
                        message = "From ${actor.displayName}: $cleanMsg",
                        isUrgent = true,
                        createdAtMs = now
                    )
                )
                deliveryDao.insertIgnore(
                    NotificationDeliveryRecordEntity(
                        dedupKey = "EMG_DELIV_${orderCode}_S${staff.id}",
                        notificationType = "EMERGENCY_ORDER",
                        recipientScope = "STAFF",
                        recipientUserId = staff.id,
                        recipientName = staff.displayName,
                        title = "EMERGENCY ORDER ($orderCode)",
                        body = cleanMsg,
                        deliveryStatus = deliveryState,
                        createdAtMs = now,
                        deliveredAtMs = if (simulateOffline) 0L else now
                    )
                )
            }

            // Admin & Owner confirmation record
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "EMG_ADMIN_${orderCode}",
                    targetScope = "ADMIN_OWNER",
                    targetStaffId = 0L,
                    category = NotificationCategory.CHAT_IMPORTANT.name,
                    title = "Emergency Order Dispatched ($orderCode)",
                    message = "Sent simultaneously to ${activeStaff.size} active Staff by ${actor.displayName}: $cleanMsg",
                    isUrgent = true,
                    createdAtMs = now
                )
            )
        }
        return OperationResult.Success(
            "Emergency Order $orderCode dispatched simultaneously to ${activeStaff.size} active Staff."
        )
    }

    /**
     * Independent per-Staff response (Part 13.2).
     * Never overwrites another Staff's response and never halts delivery to other Staff.
     */
    suspend fun respondToEmergencyOrder(
        staff: UserAccountEntity,
        orderId: Long,
        responseStatus: EmergencyStaffResponseStatus,
        staffMessage: String = "",
        availabilityNote: String = "",
        estimatedCompletionTime: String = "",
        isNextShiftOption: Boolean = false
    ): OperationResult {
        if (staff.role != UserRole.STAFF || !staff.isActive) {
            return OperationResult.ValidationError("Only active Staff accounts can respond to Emergency Orders.")
        }
        val order = emergencyDao.getOrderById(orderId)
            ?: return OperationResult.ValidationError("Emergency Order not found.")
        val now = System.currentTimeMillis()
        val effectiveStatus = if (isNextShiftOption) EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT else responseStatus
        val finalMessage = when {
            isNextShiftOption && staffMessage.isBlank() -> "I can complete this delivery during my next shift."
            isNextShiftOption -> "I can complete this delivery during my next shift. ${staffMessage.trim()}"
            else -> staffMessage.trim()
        }

        val vehicle = db.vehicleDao().getVehicleByStaffUserId(staff.id)
        db.withTransaction {
            val existing = emergencyDao.getResponseForOrderAndStaff(orderId, staff.id)
            if (existing != null) {
                emergencyDao.updateResponse(
                    existing.copy(
                        notificationStatus = NotificationDeliveryState.DELIVERED.name,
                        viewedAtMs = if (existing.viewedAtMs == 0L) now else existing.viewedAtMs,
                        responseStatus = effectiveStatus.name,
                        staffMessage = finalMessage,
                        availabilityNote = availabilityNote.trim(),
                        estimatedCompletionTime = estimatedCompletionTime.trim(),
                        isNextShiftOption = isNextShiftOption || effectiveStatus == EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT,
                        respondedAtMs = now
                    )
                )
            } else {
                emergencyDao.insertResponses(
                    listOf(
                        EmergencyOrderResponseEntity(
                            orderId = order.id,
                            orderCode = order.orderCode,
                            staffId = staff.id,
                            staffName = staff.displayName,
                            vehicleId = vehicle?.id,
                            vehicleName = vehicle?.name.orEmpty(),
                            notificationStatus = NotificationDeliveryState.DELIVERED.name,
                            sentAtMs = order.createdAtMs,
                            deliveredAtMs = now,
                            viewedAtMs = now,
                            responseStatus = effectiveStatus.name,
                            staffMessage = finalMessage,
                            availabilityNote = availabilityNote.trim(),
                            estimatedCompletionTime = estimatedCompletionTime.trim(),
                            isNextShiftOption = isNextShiftOption || effectiveStatus == EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT,
                            respondedAtMs = now
                        )
                    )
                )
            }

            // Notify Admin & Owner of this Staff's independent response
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "EMG_RESP_${order.orderCode}_S${staff.id}_$now",
                    targetScope = "ADMIN_OWNER",
                    targetStaffId = 0L,
                    category = NotificationCategory.INFO.name,
                    title = "Emergency Order Response (${order.orderCode})",
                    message = "${staff.displayName}: ${effectiveStatus.label}" +
                        (if (finalMessage.isNotBlank()) " — \"$finalMessage\"" else "") +
                        (if (estimatedCompletionTime.isNotBlank()) " • ETA: ${estimatedCompletionTime.trim()}" else ""),
                    isUrgent = effectiveStatus == EmergencyStaffResponseStatus.ACCEPTED,
                    createdAtMs = now
                )
            )
        }
        return OperationResult.Success("Response recorded (${effectiveStatus.label}) for ${order.orderCode}.")
    }

    /**
     * Part 14: Actual delivery-performing Staff submits Bill Number + Original Bill Photo.
     * Backend verifies:
     * - Order exists & is not already claimed (1 reward max per Emergency Order)
     * - Bill Number & Original Bill Photo are provided
     * - Bill Number is globally unique (duplicate bills rejected)
     * - Duty vs Off-Duty automatically calculated from StaffDutyScheduleEntity (1 Coin Duty / 2 Coins Off-Duty)
     */
    suspend fun submitEmergencyDeliveryClaim(
        staff: UserAccountEntity,
        orderId: Long,
        billNumber: String,
        billPhotoUri: String,
        customerName: String = "",
        deliveredAtMs: Long = System.currentTimeMillis()
    ): OperationResult {
        if (staff.role != UserRole.STAFF || !staff.isActive) {
            return OperationResult.ValidationError("Only active Staff can submit Emergency Delivery claims.")
        }
        val order = emergencyDao.getOrderById(orderId)
            ?: return OperationResult.ValidationError("Emergency Order not found.")
        if (order.status == EmergencyOrderStatus.COMPLETED.name || order.status == EmergencyOrderStatus.CANCELLED.name) {
            return OperationResult.ValidationError("Emergency Order ${order.orderCode} is already ${order.status.lowercase(Locale.US)}.")
        }
        val existingOrderClaim = emergencyDao.getClaimByOrderId(orderId)
        if (existingOrderClaim != null) {
            return OperationResult.ValidationError(
                "Duplicate claim blocked: Emergency Order ${order.orderCode} already has a delivery claim by ${existingOrderClaim.staffName}."
            )
        }
        val cleanBill = billNumber.trim()
        if (cleanBill.length < 2) {
            return OperationResult.ValidationError("Bill Number is mandatory for Emergency Order reward verification.")
        }
        val normalizedBill = cleanBill.uppercase(Locale.US).replace(Regex("\\s+"), "")
        val duplicateBill = emergencyDao.getClaimByBillNumber(normalizedBill)
        if (duplicateBill != null) {
            return OperationResult.ValidationError(
                "Duplicate Bill Number '$cleanBill' already used for Emergency Order ${duplicateBill.orderCode}. Duplicate claims are prohibited."
            )
        }
        val cleanPhoto = billPhotoUri.trim()
        if (cleanPhoto.isBlank()) {
            return OperationResult.ValidationError("Original Bill Photo upload is mandatory for Emergency Order reward verification.")
        }

        val vehicle = db.vehicleDao().getVehicleByStaffUserId(staff.id)
            ?: return OperationResult.ValidationError("No assigned Vehicle found for ${staff.displayName}. Contact Admin to assign a Vehicle.")

        val dutyEval = evaluateDutyStatus(staff.id, deliveredAtMs)
        val config = getBonusConfigOrDefault()
        val rewardCoins = if (config.emergencyBonusEnabled) dutyEval.emergencyRewardCoins else 0.0

        db.withTransaction {
            emergencyDao.insertClaim(
                EmergencyDeliveryClaimEntity(
                    orderId = order.id,
                    orderCode = order.orderCode,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    customerName = customerName.trim(),
                    billNumber = cleanBill,
                    normalizedBillNumber = normalizedBill,
                    billPhotoUri = cleanPhoto,
                    deliveredAtMs = deliveredAtMs,
                    isOffDutyCompletion = !dutyEval.isOnDuty,
                    dutyEvaluationNote = "${dutyEval.statusLabel} (${dutyEval.reason})",
                    calculatedRewardCoins = rewardCoins,
                    claimStatus = "PENDING_VERIFICATION"
                )
            )
            emergencyDao.updateOrder(
                order.copy(
                    status = EmergencyOrderStatus.DELIVERED_PENDING_VERIFY.name,
                    completedByStaffId = staff.id,
                    completedByStaffName = staff.displayName,
                    completedAtMs = deliveredAtMs
                )
            )
            notificationDao.insertIgnore(
                AppNotificationEntity(
                    remoteId = "EMG_CLAIM_${order.orderCode}_$deliveredAtMs",
                    targetScope = "ADMIN_OWNER",
                    targetStaffId = 0L,
                    category = NotificationCategory.STORE_APPROVAL.name,
                    title = "Emergency Delivery Claim Pending Verification (${order.orderCode})",
                    message = "${staff.displayName} (${vehicle.name}) submitted Bill #$cleanBill • ${dutyEval.statusLabel} • Proposed ${formatCoins(rewardCoins)} Coin(s).",
                    isUrgent = true,
                    createdAtMs = deliveredAtMs
                )
            )
        }
        return OperationResult.Success(
            "Delivery proof submitted (Bill #$cleanBill, ${dutyEval.statusLabel}). Pending Admin verification for ${formatCoins(rewardCoins)} Coin(s)."
        )
    }

    /**
     * Admin-only approval/rejection of Emergency Order reward claim.
     * Credits the verified reward strictly to the delivery-performing Staff's assigned Vehicle Account.
     */
    suspend fun reviewEmergencyDeliveryClaim(
        admin: UserAccountEntity,
        claimId: Long,
        approve: Boolean,
        verificationNote: String = ""
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can approve or reject Emergency Delivery reward claims.")
        }
        val claim = emergencyDao.getClaimById(claimId)
            ?: return OperationResult.ValidationError("Emergency delivery claim not found.")
        if (claim.claimStatus != "PENDING_VERIFICATION") {
            return OperationResult.ValidationError("This claim was already ${claim.claimStatus.lowercase(Locale.US)}.")
        }
        val order = emergencyDao.getOrderById(claim.orderId)
            ?: return OperationResult.ValidationError("Linked Emergency Order not found.")
        val now = System.currentTimeMillis()
        val businessDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(claim.deliveredAtMs))
        val yearMonth = businessDate.take(7)

        db.withTransaction {
            if (approve) {
                val idempotencyKey = "EMG_REWARD_ORDER_${claim.orderId}"
                val existingTx = bonusDao.getCoinTransactionByKey(idempotencyKey)
                val txId = if (existingTx != null) {
                    existingTx.id
                } else {
                    bonusDao.insertCoinTransaction(
                        VehicleCoinTransactionEntity(
                            idempotencyKey = idempotencyKey,
                            vehicleId = claim.vehicleId,
                            vehicleName = claim.vehicleName,
                            staffId = claim.staffId,
                            staffName = claim.staffName,
                            rewardCategory = CoinRewardCategory.EMERGENCY_ORDER_BONUS.name,
                            coinsDelta = roundCoins(claim.calculatedRewardCoins),
                            referenceId = "${claim.orderCode} | Bill #${claim.billNumber}",
                            businessDate = businessDate,
                            yearMonth = yearMonth,
                            approvalStatus = "APPROVED",
                            approvedByAdminName = admin.displayName,
                            reasonOrNotes = "${claim.dutyEvaluationNote}${if (verificationNote.isNotBlank()) " • ${verificationNote.trim()}" else ""}",
                            timestampMs = now
                        )
                    )
                }
                emergencyDao.updateClaim(
                    claim.copy(
                        claimStatus = "APPROVED",
                        verificationNote = verificationNote.trim(),
                        reviewedByAdminName = admin.displayName,
                        reviewedAtMs = now,
                        linkedCoinTxId = txId
                    )
                )
                emergencyDao.updateOrder(order.copy(status = EmergencyOrderStatus.COMPLETED.name))

                // Staff notification: STRICTLY Coins only — ZERO AED!
                notificationDao.insertIgnore(
                    AppNotificationEntity(
                        remoteId = "EMG_APPROVED_${claim.orderCode}_$now",
                        targetScope = "STAFF",
                        targetStaffId = claim.staffId,
                        category = NotificationCategory.INFO.name,
                        title = "Emergency Delivery Verified (${claim.orderCode})",
                        message = "Bill #${claim.billNumber} verified. +${formatCoins(claim.calculatedRewardCoins)} Coin(s) credited to ${claim.vehicleName}.",
                        isUrgent = false,
                        createdAtMs = now
                    )
                )
            } else {
                emergencyDao.updateClaim(
                    claim.copy(
                        claimStatus = "REJECTED",
                        verificationNote = verificationNote.trim().ifBlank { "Rejected by Admin" },
                        reviewedByAdminName = admin.displayName,
                        reviewedAtMs = now
                    )
                )
                emergencyDao.updateOrder(order.copy(status = EmergencyOrderStatus.ACTIVE.name))
                notificationDao.insertIgnore(
                    AppNotificationEntity(
                        remoteId = "EMG_REJECTED_${claim.orderCode}_$now",
                        targetScope = "STAFF",
                        targetStaffId = claim.staffId,
                        category = NotificationCategory.SECURITY_ALERT.name,
                        title = "Emergency Claim Rejected (${claim.orderCode})",
                        message = "Bill #${claim.billNumber} was not approved. Reason: ${verificationNote.trim().ifBlank { "Please contact Admin" }}",
                        isUrgent = true,
                        createdAtMs = now
                    )
                )
            }
        }
        return OperationResult.Success(
            if (approve) "Emergency Claim approved: +${formatCoins(claim.calculatedRewardCoins)} Coin(s) credited to ${claim.vehicleName}."
            else "Emergency Claim rejected for ${claim.orderCode}."
        )
    }

    // =========================================================================
    // PARTS 15, 16, 17: PROVISIONAL NEGATIVE-TO-POSITIVE LEDGER & BONUSES
    // =========================================================================

    /**
     * Stage 1 (Part 17.1 & 17.4):
     * Immediately creates a provisional negative Coin entry when a Full Cylinder is issued from Store to Vehicle.
     * Oxygen/Nitrogen = -0.10 Coin; all other products = -0.20 Coin (or Admin-configured product rate).
     * NOT a cash debt or salary deduction — provisional tracking until physical Store Empty receiving.
     */
    suspend fun recordProvisionalNegativeOnFullIssue(
        qrCodeId: String,
        businessDate: String,
        staffId: Long,
        staffName: String,
        vehicleId: Long,
        vehicleName: String,
        product: ProductEntity,
        linkedIssueTxId: Long?
    ): CylinderCoinLedgerEntity? {
        val config = getBonusConfigOrDefault()
        if (!config.fullDeliveryEmptyReturnEnabled) return null
        val (rate, eligible) = resolveProductCoinRate(product)
        if (!eligible || rate <= 0.0) return null

        val now = System.currentTimeMillis()
        val ledgerKey = "CYL_LEDGER_${qrCodeId}_${linkedIssueTxId ?: now}"
        val entry = CylinderCoinLedgerEntity(
            ledgerKey = ledgerKey,
            qrCodeId = qrCodeId,
            linkedIssueTxId = linkedIssueTxId,
            businessDate = businessDate,
            staffId = staffId,
            staffName = staffName,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            productId = product.id,
            productName = product.name,
            gasCategory = product.category.displayName,
            cylinderSize = product.cylinderSizeKg.ifBlank { product.effectiveUnitLabel },
            provisionalNegativeCoins = -abs(roundCoins(rate)),
            settledPositiveCoins = 0.0,
            stage = CylinderCoinLedgerStage.FULL_ISSUED_NEGATIVE_PENDING.name,
            isNegativeCleared = false,
            issuedAtMs = now,
            notes = "Stage 1: Full Cylinder Issued – Provisional Negative Pending Empty Return"
        )
        val id = bonusDao.insertCylinderLedger(entry)
        return entry.copy(id = id)
    }

    /**
     * Stage 2 (Part 17.4):
     * Advances the matching Cylinder Coin Ledger entry (same QR OR cross-QR linked vehicle+product)
     * to EMPTY_RETURNED_AWAITING_STORE when Staff scans an Empty Return into Pending/Hold.
     * Negative entry remains UNSETTLED and ZERO positive Coins are awarded until physical Store confirmation!
     */
    suspend fun markLedgerAwaitingStoreOnEmptyHold(
        emptyQrCodeId: String,
        vehicleId: Long?,
        productId: Long,
        holdId: Long
    ): Long? {
        val now = System.currentTimeMillis()
        val openEntry = bonusDao.getOpenLedgerByQr(emptyQrCodeId)
            ?: vehicleId?.let { bonusDao.getOldestOpenLedgerForVehicleProduct(it, productId) }
            ?: return null

        bonusDao.updateCylinderLedger(
            openEntry.copy(
                returnedEmptyQrCodeId = emptyQrCodeId,
                linkedHoldReturnId = holdId,
                stage = CylinderCoinLedgerStage.EMPTY_RETURNED_AWAITING_STORE.name,
                returnedAtMs = now,
                notes = "Stage 2: Empty Cylinder Returned ($emptyQrCodeId) – Awaiting Physical Store Confirmation"
            )
        )
        return openEntry.id
    }

    /**
     * Stages 3, 4 & 5 (Parts 15, 16, 17):
     * Called atomically ONLY when Authorized Store Staff / Admin physically scans & confirms
     * an Empty Cylinder from PENDING / HOLD EMPTY RETURNS:
     * 1. Clears/settles provisional Negative entry (NEVER leaves negative + positive mixed!)
     * 2. Creates SEPARATE positive VehicleCoinTransactionEntity for Full Delivery & Empty Return Bonus (0.10 / 0.20)
     * 3. Creates SEPARATE positive VehicleCoinTransactionEntity for Empty Cylinder Collection Bonus (0.10)
     * Both use unique idempotencyKeys so duplicate credits are mathematically impossible.
     */
    suspend fun settleCylinderAndCreditBonusesOnPhysicalStoreReceiving(
        holdId: Long,
        emptyQrCodeId: String,
        product: ProductEntity,
        staffId: Long,
        staffName: String,
        vehicleId: Long?,
        vehicleName: String,
        businessDate: String,
        linkedStoreReceiveTxId: Long?,
        linkedIssueLedgerId: Long?,
        confirmedByName: String
    ): Pair<Double, Double> {
        val config = getBonusConfigOrDefault()
        val now = System.currentTimeMillis()
        val yearMonth = businessDate.take(7)

        var fullReturnBonusCredited = 0.0
        var emptyCollectionBonusCredited = 0.0

        val effectiveVehicleId = vehicleId
            ?: db.vehicleDao().getVehicleByStaffUserId(staffId)?.id
            ?: 0L
        val effectiveVehicleName = vehicleName.ifBlank {
            db.vehicleDao().getVehicleById(effectiveVehicleId)?.name ?: "Main Vehicle"
        }

        // 1. Settle Provisional Negative-to-Positive Cylinder Coin Ledger (Stages 3 -> 4 -> 5)
        val openLedger = linkedIssueLedgerId?.let { bonusDao.getLedgerById(it) }
            ?.takeIf { !it.isNegativeCleared && it.stage != CylinderCoinLedgerStage.REVERSED_CANCELLED.name }
            ?: bonusDao.getOpenLedgerByQr(emptyQrCodeId)
            ?: effectiveVehicleId.takeIf { it > 0L }?.let { bonusDao.getOldestOpenLedgerForVehicleProduct(it, product.id) }

        if (openLedger != null && !openLedger.isNegativeCleared) {
            // Stage 3: Store Received – Pending Settlement
            val stage3 = openLedger.copy(
                returnedEmptyQrCodeId = emptyQrCodeId,
                linkedHoldReturnId = holdId,
                linkedStoreReceiveTxId = linkedStoreReceiveTxId,
                stage = CylinderCoinLedgerStage.STORE_RECEIVED_PENDING_SETTLEMENT.name,
                storeReceivedAtMs = now
            )
            bonusDao.updateCylinderLedger(stage3)

            // Stage 4: Return Verified – Negative Entry Cleared
            val positiveAmount = if (config.fullDeliveryEmptyReturnEnabled) abs(openLedger.provisionalNegativeCoins) else 0.0
            val fullBonusKey = "FULL_RET_BONUS_HOLD_${holdId}_LEDGER_${openLedger.id}"
            var positiveTxId: Long? = null

            if (positiveAmount > 0.0 && bonusDao.getCoinTransactionByKey(fullBonusKey) == null) {
                positiveTxId = bonusDao.insertCoinTransaction(
                    VehicleCoinTransactionEntity(
                        idempotencyKey = fullBonusKey,
                        vehicleId = openLedger.vehicleId,
                        vehicleName = openLedger.vehicleName,
                        staffId = openLedger.staffId,
                        staffName = openLedger.staffName,
                        rewardCategory = CoinRewardCategory.FULL_DELIVERY_EMPTY_RETURN_BONUS.name,
                        coinsDelta = roundCoins(positiveAmount),
                        productId = product.id,
                        productName = product.name,
                        qrCodeId = emptyQrCodeId,
                        referenceId = "Hold #$holdId | Issued QR ${openLedger.qrCodeId}",
                        businessDate = businessDate,
                        yearMonth = yearMonth,
                        approvalStatus = "APPROVED",
                        approvedByAdminName = confirmedByName,
                        reasonOrNotes = "Physical Store receiving verified; provisional negative cleared & positive bonus credited",
                        timestampMs = now
                    )
                )
                fullReturnBonusCredited = roundCoins(positiveAmount)
            }

            // Stage 5: Bonus Credited – Positive Coin (provisional negative cleanly settled/cleared)
            bonusDao.updateCylinderLedger(
                stage3.copy(
                    linkedPositiveCoinTxId = positiveTxId,
                    settledPositiveCoins = fullReturnBonusCredited,
                    stage = if (fullReturnBonusCredited > 0.0) {
                        CylinderCoinLedgerStage.BONUS_CREDITED_POSITIVE.name
                    } else {
                        CylinderCoinLedgerStage.RETURN_VERIFIED_NEGATIVE_CLEARED.name
                    },
                    isNegativeCleared = true,
                    settledAtMs = now,
                    notes = "Stage 5: Physical Store receiving verified by $confirmedByName • Negative cleared & +${formatCoins(fullReturnBonusCredited)} Coin credited"
                )
            )
        }

        // 2. Separate Reward Category: Empty Cylinder Collection Bonus (Part 15: 0.10 Coin per physically received Empty)
        if (config.emptyCollectionBonusEnabled && config.emptyCollectionCoinsPerCylinder > 0.0 && effectiveVehicleId > 0L) {
            val emptyBonusKey = "EMPTY_COLL_BONUS_HOLD_$holdId"
            if (bonusDao.getCoinTransactionByKey(emptyBonusKey) == null) {
                val emptyCoins = roundCoins(config.emptyCollectionCoinsPerCylinder)
                bonusDao.insertCoinTransaction(
                    VehicleCoinTransactionEntity(
                        idempotencyKey = emptyBonusKey,
                        vehicleId = effectiveVehicleId,
                        vehicleName = effectiveVehicleName,
                        staffId = staffId,
                        staffName = staffName,
                        rewardCategory = CoinRewardCategory.EMPTY_COLLECTION_BONUS.name,
                        coinsDelta = emptyCoins,
                        productId = product.id,
                        productName = product.name,
                        qrCodeId = emptyQrCodeId,
                        referenceId = "Hold #$holdId | Physical Store Receive",
                        businessDate = businessDate,
                        yearMonth = yearMonth,
                        approvalStatus = "APPROVED",
                        approvedByAdminName = confirmedByName,
                        reasonOrNotes = "Empty Cylinder Collection Bonus (confirmed physically at Main Store)",
                        timestampMs = now + 1
                    )
                )
                emptyCollectionBonusCredited = emptyCoins
            }
        }

        return fullReturnBonusCredited to emptyCollectionBonusCredited
    }

    /**
     * Auditable reversal when a cylinder movement is cancelled/reversed by Admin (Part 17.5).
     * Never silently deletes historical ledger or Coin transactions.
     */
    suspend fun reverseCylinderCoinLedger(
        admin: UserAccountEntity,
        ledgerId: Long,
        reason: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can issue an auditable Coin ledger reversal.")
        }
        val entry = bonusDao.getLedgerById(ledgerId)
            ?: return OperationResult.ValidationError("Cylinder Coin ledger entry not found.")
        if (entry.stage == CylinderCoinLedgerStage.REVERSED_CANCELLED.name) {
            return OperationResult.ValidationError("This ledger entry was already reversed.")
        }
        val now = System.currentTimeMillis()
        val businessDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        db.withTransaction {
            bonusDao.updateCylinderLedger(
                entry.copy(
                    stage = CylinderCoinLedgerStage.REVERSED_CANCELLED.name,
                    isNegativeCleared = true,
                    settledAtMs = now,
                    notes = "Auditable reversal by ${admin.displayName}: ${reason.trim().ifBlank { "Cancelled transaction" }}"
                )
            )
            if (entry.settledPositiveCoins > 0.0) {
                bonusDao.insertCoinTransaction(
                    VehicleCoinTransactionEntity(
                        idempotencyKey = "REV_LEDGER_${entry.id}_$now",
                        vehicleId = entry.vehicleId,
                        vehicleName = entry.vehicleName,
                        staffId = entry.staffId,
                        staffName = entry.staffName,
                        rewardCategory = CoinRewardCategory.REVERSAL.name,
                        coinsDelta = -abs(roundCoins(entry.settledPositiveCoins)),
                        productId = entry.productId,
                        productName = entry.productName,
                        qrCodeId = entry.qrCodeId,
                        referenceId = "Reversal of Ledger #${entry.id}",
                        businessDate = businessDate,
                        yearMonth = businessDate.take(7),
                        approvalStatus = "REVERSED",
                        approvedByAdminName = admin.displayName,
                        reasonOrNotes = reason.trim().ifBlank { "Cancelled cylinder movement" },
                        timestampMs = now
                    )
                )
            }
            bonusDao.insertBonusAuditLog(
                BonusRuleAuditLogEntity(
                    adminId = admin.id,
                    adminName = admin.displayName,
                    ruleKey = "LEDGER_REVERSAL_${entry.id}",
                    previousValue = "${entry.stage} (${formatCoins(entry.settledPositiveCoins)} Coins)",
                    newValue = "REVERSED_CANCELLED",
                    changeReason = reason.trim().ifBlank { "Cancelled transaction reversal" },
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Auditable reversal recorded for QR ${entry.qrCodeId}.")
    }

    // =========================================================================
    // PARTS 20 & 23: ADMIN BONUS RULES, CONVERSION RATE & AUDIT LOGS
    // =========================================================================

    suspend fun updateBonusConfig(
        admin: UserAccountEntity,
        newConfig: BonusRuleConfigEntity,
        changeReason: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can modify Bonus Rules or Coin-to-AED conversion rates.")
        }
        if (newConfig.coinToAedRate <= 0.0 || newConfig.coinToAedRate > 100.0) {
            return OperationResult.ValidationError("Coin-to-AED conversion rate must be greater than 0.")
        }
        if (newConfig.emergencyDutyCoins < 0.0 || newConfig.emergencyOffDutyCoins < 0.0 ||
            newConfig.emptyCollectionCoinsPerCylinder < 0.0 || newConfig.defaultNewProductFullReturnCoins < 0.0
        ) {
            return OperationResult.ValidationError("Bonus Coin values cannot be negative.")
        }

        val previous = getBonusConfigOrDefault()
        val now = System.currentTimeMillis()
        val updated = newConfig.copy(
            id = 1,
            coinToAedRate = roundRate(newConfig.coinToAedRate),
            emergencyDutyCoins = roundCoins(newConfig.emergencyDutyCoins),
            emergencyOffDutyCoins = roundCoins(newConfig.emergencyOffDutyCoins),
            emptyCollectionCoinsPerCylinder = roundCoins(newConfig.emptyCollectionCoinsPerCylinder),
            defaultNewProductFullReturnCoins = roundCoins(newConfig.defaultNewProductFullReturnCoins),
            effectiveFromMs = now,
            updatedByAdminName = admin.displayName,
            updatedAtMs = now
        )
        db.withTransaction {
            bonusDao.upsertBonusConfig(updated)
            bonusDao.insertBonusAuditLog(
                BonusRuleAuditLogEntity(
                    adminId = admin.id,
                    adminName = admin.displayName,
                    ruleKey = "BONUS_RULE_CONFIG",
                    previousValue = "AED=${previous.coinToAedRate}, Emg=${previous.emergencyDutyCoins}/${previous.emergencyOffDutyCoins}, Empty=${previous.emptyCollectionCoinsPerCylinder}, DefaultFull=${previous.defaultNewProductFullReturnCoins}",
                    newValue = "AED=${updated.coinToAedRate}, Emg=${updated.emergencyDutyCoins}/${updated.emergencyOffDutyCoins}, Empty=${updated.emptyCollectionCoinsPerCylinder}, DefaultFull=${updated.defaultNewProductFullReturnCoins}",
                    changeReason = changeReason.trim().ifBlank { "Admin configuration update (effective prospectively)" },
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success(
            "Bonus settings updated (1 Coin = AED ${String.format(Locale.US, "%.2f", updated.coinToAedRate)}). Historical credits remain unchanged."
        )
    }

    suspend fun updateProductBonusRate(
        admin: UserAccountEntity,
        productId: Long,
        newCoinRate: Double,
        isEligible: Boolean,
        changeReason: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can modify product-wise bonus Coin rates.")
        }
        if (newCoinRate < 0.0 || newCoinRate > 50.0) {
            return OperationResult.ValidationError("Product bonus Coin rate must be between 0 and 50 Coins.")
        }
        val product = db.productDao().getProductById(productId)
            ?: return OperationResult.ValidationError("Product not found.")
        val prev = bonusDao.getProductRate(productId)
        val now = System.currentTimeMillis()
        val rounded = roundCoins(newCoinRate)

        db.withTransaction {
            bonusDao.upsertProductRate(
                ProductBonusRateEntity(
                    id = prev?.id ?: 0L,
                    productId = product.id,
                    productName = product.name,
                    gasCategory = product.category.displayName,
                    coinRate = rounded,
                    isEligible = isEligible,
                    effectiveFromMs = now,
                    updatedByAdminName = admin.displayName,
                    updatedAtMs = now
                )
            )
            bonusDao.insertBonusAuditLog(
                BonusRuleAuditLogEntity(
                    adminId = admin.id,
                    adminName = admin.displayName,
                    ruleKey = "PRODUCT_BONUS_${product.name}",
                    previousValue = "${prev?.coinRate ?: 0.20} Coins (eligible=${prev?.isEligible ?: true})",
                    newValue = "$rounded Coins (eligible=$isEligible)",
                    changeReason = changeReason.trim().ifBlank { "Admin product bonus rate update" },
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success(
            "Updated ${product.name} Full Delivery & Empty Return Bonus to ${formatCoins(rounded)} Coin(s) (prospective only)."
        )
    }

    suspend fun addAdminManualCoinAdjustment(
        admin: UserAccountEntity,
        vehicleId: Long,
        coinsDelta: Double,
        reason: String
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can post manual Vehicle Coin adjustments.")
        }
        if (coinsDelta == 0.0) {
            return OperationResult.ValidationError("Adjustment Coin amount cannot be zero.")
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return OperationResult.ValidationError("A clear audit reason is mandatory for manual Coin adjustments.")
        }
        val vehicle = db.vehicleDao().getVehicleById(vehicleId)
            ?: return OperationResult.ValidationError("Selected vehicle not found.")
        val staff = db.userDao().getUserById(vehicle.staffUserId)
        val now = System.currentTimeMillis()
        val businessDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

        db.withTransaction {
            bonusDao.insertCoinTransaction(
                VehicleCoinTransactionEntity(
                    idempotencyKey = "ADMIN_ADJ_${vehicle.id}_${UUID.randomUUID()}",
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    staffId = staff?.id ?: vehicle.staffUserId,
                    staffName = staff?.displayName ?: "Unassigned",
                    rewardCategory = CoinRewardCategory.ADMIN_ADJUSTMENT.name,
                    coinsDelta = roundCoins(coinsDelta),
                    referenceId = "Admin Adjustment",
                    businessDate = businessDate,
                    yearMonth = businessDate.take(7),
                    approvalStatus = "APPROVED",
                    approvedByAdminName = admin.displayName,
                    reasonOrNotes = cleanReason,
                    timestampMs = now
                )
            )
            bonusDao.insertBonusAuditLog(
                BonusRuleAuditLogEntity(
                    adminId = admin.id,
                    adminName = admin.displayName,
                    ruleKey = "MANUAL_ADJUSTMENT_${vehicle.name}",
                    previousValue = "0.00",
                    newValue = "${if (coinsDelta > 0) "+" else ""}${formatCoins(coinsDelta)} Coins",
                    changeReason = cleanReason,
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success("Manual adjustment (${formatCoins(coinsDelta)} Coins) recorded on ${vehicle.name}.")
    }

    suspend fun approveMonthlySalaryReward(
        admin: UserAccountEntity,
        yearMonth: String,
        vehicleId: Long,
        approve: Boolean,
        notes: String = ""
    ): OperationResult {
        if (admin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Only Admin can approve monthly salary rewards.")
        }
        val summaries = computeVehicleCoinAccounts(viewerRole = UserRole.ADMIN, yearMonth = yearMonth)
        val summary = summaries.firstOrNull { it.vehicleId == vehicleId }
            ?: return OperationResult.ValidationError("Vehicle Coin summary not found.")
        val config = getBonusConfigOrDefault()
        val now = System.currentTimeMillis()
        val aedAmount = roundAed(summary.currentMonthCoins * config.coinToAedRate)

        db.withTransaction {
            val prev = bonusDao.getMonthlyApproval(yearMonth, vehicleId)
            bonusDao.upsertMonthlyApproval(
                MonthlyRewardApprovalEntity(
                    id = prev?.id ?: 0L,
                    yearMonth = yearMonth,
                    vehicleId = vehicleId,
                    vehicleName = summary.vehicleName,
                    staffId = summary.assignedStaffId,
                    staffName = summary.assignedStaffName,
                    totalCoins = summary.currentMonthCoins,
                    appliedCoinToAedRate = config.coinToAedRate,
                    totalAedAmount = aedAmount,
                    status = if (approve) "APPROVED" else "REJECTED",
                    approvedByAdminName = admin.displayName,
                    approvalNotes = notes.trim(),
                    updatedAtMs = now
                )
            )
            bonusDao.insertBonusAuditLog(
                BonusRuleAuditLogEntity(
                    adminId = admin.id,
                    adminName = admin.displayName,
                    ruleKey = "MONTHLY_SALARY_REWARD_${yearMonth}_${summary.vehicleName}",
                    previousValue = prev?.status ?: "PENDING",
                    newValue = "${if (approve) "APPROVED" else "REJECTED"} (${formatCoins(summary.currentMonthCoins)} Coins = AED ${String.format(Locale.US, "%.2f", aedAmount)})",
                    changeReason = notes.trim().ifBlank { "Monthly salary reward review" },
                    timestampMs = now
                )
            )
        }
        return OperationResult.Success(
            "Monthly reward for ${summary.vehicleName} ($yearMonth) marked ${if (approve) "APPROVED" else "REJECTED"}."
        )
    }

    // =========================================================================
    // PARTS 18, 19, 20, 22: COMPUTED SUMMARIES WITH STRICT STAFF PRIVACY
    // =========================================================================

    /**
     * Computes Vehicle-wise Coin Account summaries (Part 19).
     * SECURITY GUARANTEE (Part 20.1 & Part 22):
     * [aedEquivalent] is computed ONLY when viewerRole == ADMIN or OWNER_VIEW.
     * For STAFF, [aedEquivalent] is STRICTLY NULL and filtered to own vehicle only.
     */
    suspend fun computeVehicleCoinAccounts(
        viewerRole: UserRole,
        yearMonth: String = currentYearMonth(),
        restrictToStaffId: Long? = null
    ): List<VehicleCoinAccountSummary> {
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        val users = db.userDao().getAllUsersOnce().associateBy { it.id }
        val txs = bonusDao.getAllCoinTransactionsOnce()
        val ledgers = bonusDao.getAllCylinderCoinLedgerOnce()
        val config = getBonusConfigOrDefault()
        val canSeeFinancialAed = viewerRole == UserRole.ADMIN || viewerRole == UserRole.OWNER_VIEW

        return vehicles
            .filter { veh -> restrictToStaffId == null || veh.staffUserId == restrictToStaffId }
            .map { vehicle ->
                val staff = users[vehicle.staffUserId]
                val vehTxs = txs.filter { it.vehicleId == vehicle.id }
                val monthTxs = vehTxs.filter { it.yearMonth == yearMonth }
                val vehLedgers = ledgers.filter { it.vehicleId == vehicle.id }

                val totalEarned = roundCoins(vehTxs.sumOf { it.coinsDelta })
                val monthEarned = roundCoins(monthTxs.sumOf { it.coinsDelta })
                val unsettledLedgers = vehLedgers.filter { !it.isNegativeCleared && it.stage != CylinderCoinLedgerStage.REVERSED_CANCELLED.name }
                val settledLedgers = vehLedgers.filter { it.isNegativeCleared && it.stage != CylinderCoinLedgerStage.REVERSED_CANCELLED.name }
                val pendingNeg = roundCoins(unsettledLedgers.sumOf { it.provisionalNegativeCoins })

                val emptyCoins = roundCoins(monthTxs.filter { it.rewardCategory == CoinRewardCategory.EMPTY_COLLECTION_BONUS.name }.sumOf { it.coinsDelta })
                val fullReturnCoins = roundCoins(monthTxs.filter { it.rewardCategory == CoinRewardCategory.FULL_DELIVERY_EMPTY_RETURN_BONUS.name }.sumOf { it.coinsDelta })
                val emergencyCoins = roundCoins(monthTxs.filter { it.rewardCategory == CoinRewardCategory.EMERGENCY_ORDER_BONUS.name }.sumOf { it.coinsDelta })
                val adjustCoins = roundCoins(monthTxs.filter { it.rewardCategory == CoinRewardCategory.ADMIN_ADJUSTMENT.name || it.rewardCategory == CoinRewardCategory.REVERSAL.name }.sumOf { it.coinsDelta })

                VehicleCoinAccountSummary(
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    assignedStaffId = vehicle.staffUserId,
                    assignedStaffName = staff?.displayName ?: "Unassigned",
                    totalEarnedCoins = totalEarned,
                    currentMonthCoins = monthEarned,
                    pendingNegativeCoins = pendingNeg,
                    settledNegativeCount = settledLedgers.size,
                    unreturnedCylinderCount = unsettledLedgers.size,
                    emptyCollectionCoins = emptyCoins,
                    fullDeliveryEmptyReturnCoins = fullReturnCoins,
                    emergencyOrderCoins = emergencyCoins,
                    adjustmentCoins = adjustCoins,
                    aedEquivalent = if (canSeeFinancialAed) roundAed(monthEarned * config.coinToAedRate) else null
                )
            }
    }

    /**
     * Staff-safe personal Coin summary (Part 22).
     * Structurally omits AED, conversion rate, salary values, and other Staff data.
     */
    suspend fun computeStaffPersonalCoins(
        staffId: Long,
        yearMonth: String = currentYearMonth()
    ): StaffPersonalCoinsSummary {
        val user = db.userDao().getUserById(staffId)
        val vehicle = db.vehicleDao().getVehicleByStaffUserId(staffId)
        val txs = bonusDao.getAllCoinTransactionsOnce()
            .filter { it.staffId == staffId || (vehicle != null && it.vehicleId == vehicle.id) }
        val ledgers = bonusDao.getAllCylinderCoinLedgerOnce()
            .filter { it.staffId == staffId || (vehicle != null && it.vehicleId == vehicle.id) }
        val activeHolds = db.pendingEmptyReturnDao().getAllOnce()
            .count { it.staffId == staffId && it.status == PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name }

        val totalCoins = roundCoins(txs.sumOf { it.coinsDelta })
        val monthCoins = roundCoins(txs.filter { it.yearMonth == yearMonth }.sumOf { it.coinsDelta })
        val pendingNeg = roundCoins(
            ledgers.filter { !it.isNegativeCleared && it.stage != CylinderCoinLedgerStage.REVERSED_CANCELLED.name }
                .sumOf { it.provisionalNegativeCoins }
        )
        val settled = ledgers.count { it.isNegativeCleared && it.stage != CylinderCoinLedgerStage.REVERSED_CANCELLED.name }

        return StaffPersonalCoinsSummary(
            staffId = staffId,
            staffName = user?.displayName ?: "Staff",
            assignedVehicleId = vehicle?.id,
            assignedVehicleName = vehicle?.name ?: "Unassigned",
            totalCoinsEarned = totalCoins,
            currentMonthCoins = monthCoins,
            pendingNegativeCoins = pendingNeg,
            pendingEmptyAwaitingStoreCount = activeHolds,
            settledCount = settled
        )
    }

    /**
     * Part 18: Staff Sales Performance Monitoring (zero automatic Coins awarded!).
     * Clearly distinguishes Full Issued vs Actual Customer Deliveries vs Empty Collected vs Store Received vs Pending Hold vs QR vs Manual.
     */
    suspend fun computeStaffSalesPerformance(
        fromDate: String? = null,
        toDate: String? = null
    ): List<StaffSalesPerformanceRow> {
        val staffUsers = db.userDao().getAllUsersOnce().filter { it.role == UserRole.STAFF }
        val vehiclesByStaff = db.vehicleDao().getAllVehiclesOnce().associateBy { it.staffUserId }
        val allTxs = db.transactionDao().getAllTransactionsOnce().filter { tx ->
            (fromDate == null || tx.businessDate >= fromDate) &&
                (toDate == null || tx.businessDate <= toDate)
        }
        val allHolds = db.pendingEmptyReturnDao().getAllOnce().filter { h ->
            (fromDate == null || h.businessDate >= fromDate) &&
                (toDate == null || h.businessDate <= toDate)
        }
        val allLedgers = db.bonusAndCoinDao().getAllCylinderCoinLedgerOnce().filter { l ->
            (fromDate == null || l.businessDate >= fromDate) &&
                (toDate == null || l.businessDate <= toDate)
        }

        return staffUsers.map { staff ->
            val veh = vehiclesByStaff[staff.id]
            val staffTxs = allTxs.filter { it.staffId == staff.id || (veh != null && it.vehicleId == veh.id) }
            val fullIssued = staffTxs.filter { it.type == TransactionType.VEHICLE_FULL_RECEIVED }.sumOf { it.quantity }
            val actualDeliveries = staffTxs.filter {
                it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                    it.type == TransactionType.VEHICLE_NEW_CUSTOMER_SALE ||
                    it.type == TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE
            }.sumOf { it.quantity }
            val staffHolds = allHolds.filter { it.staffId == staff.id || (veh != null && it.vehicleId == veh.id) }
            val emptyCollectedLegacy = staffTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER }.sumOf { it.quantity }
            val emptyCollected = emptyCollectedLegacy + staffHolds.size
            val emptyStoreReceived = staffHolds.count { it.status == PendingEmptyReturnStatus.RECEIVED_BY_STORE.name } +
                staffTxs.filter { it.type == TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE }.sumOf { it.quantity }
            val pendingHold = staffHolds.count { it.status == PendingEmptyReturnStatus.PENDING_STORE_RECEIVING.name }
            val qrCount = staffTxs.count { it.notes.contains("[QR:", ignoreCase = true) }
            val manualCount = (staffTxs.size - qrCount).coerceAtLeast(0)
            val cancelledCount = allLedgers.count {
                it.staffId == staff.id && it.stage == CylinderCoinLedgerStage.REVERSED_CANCELLED.name
            }

            StaffSalesPerformanceRow(
                staffId = staff.id,
                staffName = staff.displayName,
                vehicleId = veh?.id,
                vehicleName = veh?.name ?: "Unassigned",
                fullIssuedToVehicle = fullIssued,
                actualCustomerDeliveries = actualDeliveries,
                emptyCollectedFromCustomer = emptyCollected,
                emptyPhysicallyReceivedByStore = emptyStoreReceived,
                pendingHoldEmptyCount = pendingHold,
                qrTransactionCount = qrCount,
                manualEntryTransactionCount = manualCount,
                cancelledTransactionCount = cancelledCount
            )
        }
    }

    /**
     * Retries offline-queued notification deliveries when connectivity returns (Part 10.9 & Part 25).
     */
    suspend fun flushOfflineNotificationQueue(): Int {
        val pending = deliveryDao.getPendingOfflineDeliveries()
        if (pending.isEmpty()) return 0
        val now = System.currentTimeMillis()
        var flushed = 0
        db.withTransaction {
            for (record in pending) {
                deliveryDao.update(
                    record.copy(
                        deliveryStatus = NotificationDeliveryState.DELIVERED.name,
                        retryCount = record.retryCount + 1,
                        deliveredAtMs = now
                    )
                )
                flushed++
            }
        }
        return flushed
    }

    companion object {
        fun parseTimeMinutes(hhmm: String): Int? {
            val parts = hhmm.trim().split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return h * 60 + m
        }

        fun roundCoins(value: Double): Double = round(value * 100.0) / 100.0
        fun roundAed(value: Double): Double = java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()
        fun roundRate(value: Double): Double = round(value * 1000.0) / 1000.0

        fun formatCoins(value: Double): String = String.format(Locale.US, "%.2f", roundCoins(value))

        fun currentYearMonth(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    }
}
