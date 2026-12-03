package com.example.data.repository

import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.GpsConnectivityAlertEntity
import com.example.data.local.GpsTrackingConfigEntity
import com.example.data.local.SadEmptyReminderConfigEntity
import com.example.data.local.SadEmptyReminderLogEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffGpsLocationEntity
import com.example.data.local.StaffTrackingSessionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.UserDashboardLayoutEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.i18n.AppLanguage
import com.example.i18n.CaGasStrings
import com.example.i18n.StrKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class AttendanceStep(val stepNumber: Int, val strKey: StrKey) {
    MORNING_PUNCH_IN(1, StrKey.ATTENDANCE_STEP_1_MORNING_IN),
    LUNCH_BREAK_PUNCH_OUT(2, StrKey.ATTENDANCE_STEP_2_LUNCH_OUT),
    AFTER_LUNCH_PUNCH_IN(3, StrKey.ATTENDANCE_STEP_3_AFTER_LUNCH_IN),
    FINAL_DUTY_CLOSE_OUT(4, StrKey.ATTENDANCE_STEP_4_DUTY_CLOSE)
}

enum class DashboardLayoutStyle(val strKey: StrKey) {
    STANDARD(StrKey.CUSTOMIZE_LAYOUT_STANDARD),
    COMPACT(StrKey.CUSTOMIZE_LAYOUT_COMPACT),
    FOCUS(StrKey.CUSTOMIZE_LAYOUT_FOCUS)
}

enum class DashboardWidgetId(
    val key: String,
    val title: String,
    val allowedForAdmin: Boolean,
    val allowedForStaff: Boolean
) {
    // Admin Dashboard widgets
    ADMIN_EXECUTIVE_OVERVIEW("ADMIN_EXECUTIVE_OVERVIEW", "Executive Overview (6 KPIs)", true, false),
    ADMIN_SMART_EXCHANGE("ADMIN_SMART_EXCHANGE", "C&A Smart Exchange", true, false),
    ADMIN_QUICK_NAV("ADMIN_QUICK_NAV", "Quick Navigation Grid", true, false),
    ADMIN_LIVE_GPS_CARD("ADMIN_LIVE_GPS_CARD", "Live Staff GPS Tracking", true, false),
    ADMIN_STAFF_OPS_CARD("ADMIN_STAFF_OPS_CARD", "Staff Attendance & Transfers", true, false),
    ADMIN_SMART_ALERTS("ADMIN_SMART_ALERTS", "Smart Operational Alerts", true, false),
    ADMIN_SAD_EMPTY_REMINDERS("ADMIN_SAD_EMPTY_REMINDERS", "Sad Empty Cylinder Reminders", true, false),
    ADMIN_STOCK_AND_LEDGER("ADMIN_STOCK_AND_LEDGER", "Store Stock & Activity Ledger", true, false),

    // Staff Dashboard widgets (strictly authorized Staff operations only)
    STAFF_TODAY_ATTENDANCE("STAFF_TODAY_ATTENDANCE", "Today's Attendance & Next Action", false, true),
    STAFF_VEHICLE_STOCK("STAFF_VEHICLE_STOCK", "My Vehicle Stock", false, true),
    STAFF_SMART_EXCHANGE("STAFF_SMART_EXCHANGE", "Full Delivery & Empty Return", false, true),
    STAFF_EMPTY_PENDING("STAFF_EMPTY_PENDING", "Empty Pending & Sad Reminders", false, true),
    STAFF_STORE_TRANSFERS("STAFF_STORE_TRANSFERS", "Store Transfer Requests & Status", false, true),
    STAFF_BONUS_COINS("STAFF_BONUS_COINS", "Bonus Coin Balance & Leaderboard", false, true),
    STAFF_LIVE_LOCATION("STAFF_LIVE_LOCATION", "Live Location Sharing Status", false, true),
    STAFF_DAILY_ACTIVITY("STAFF_DAILY_ACTIVITY", "Daily Activity & Notifications", false, true);

    companion object {
        val defaultAdminOrder: List<DashboardWidgetId> = entries.filter { it.allowedForAdmin }
        val defaultStaffOrder: List<DashboardWidgetId> = entries.filter { it.allowedForStaff }

        fun allowedFor(role: UserRole): List<DashboardWidgetId> = when (role) {
            UserRole.ADMIN, UserRole.OWNER_VIEW, UserRole.SUPERVISOR -> defaultAdminOrder
            UserRole.STAFF, UserRole.GUEST -> defaultStaffOrder
        }
    }
}

data class ResolvedDashboardConfig(
    val orderedWidgets: List<DashboardWidgetId>,
    val hiddenWidgets: Set<DashboardWidgetId>,
    val layoutStyle: DashboardLayoutStyle = DashboardLayoutStyle.STANDARD
) {
    fun isVisible(widget: DashboardWidgetId): Boolean = widget !in hiddenWidgets
}

data class BrandSeparatedEmptyPendingSummary(
    val customerKey: String,
    val customerName: String,
    val customerPhone: String,
    val brandTag: String, // "Arab Gas", "Emirates Gas", or product/industrial label
    val fullDelivered: Int,
    val emptyReturned: Int,
    val emptyPending: Int,
    val lastUpdatedMs: Long,
    val staffId: Long = 0L,
    val staffName: String = ""
)

data class StaffBonusLeaderboardEntry(
    val rank: Int,
    val staffId: Long,
    val staffName: String,
    val vehicleName: String,
    val totalCoins: Double,
    val verifiedEmptyCount: Int
)

enum class GpsIndicatorColor {
    GREEN,  // Live location active
    YELLOW, // GPS or network temporarily unavailable
    GREY,   // Offline or duty completed
    RED     // Permission disabled or tracking error
}

data class LiveStaffTrackingCardModel(
    val staffId: Long,
    val staffName: String,
    val employeeCode: String,
    val vehicleId: Long,
    val vehicleName: String,
    val indicator: GpsIndicatorColor,
    val dutyStatus: String,
    val deliveryStatus: String,
    val isLive: Boolean,
    val isStale: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float,
    val lastUpdatedMs: Long,
    val trackingStartedAtMs: Long,
    val trackingStoppedAtMs: Long,
    val routePointsToday: List<StaffGpsLocationEntity>,
    val distanceKmToday: Double,
    val openAlertMessage: String? = null
)

data class LiveFleetTrackingSnapshot(
    val staffCards: List<LiveStaffTrackingCardModel>,
    val onlineCount: Int,
    val offlineCount: Int,
    val activeDeliveryCount: Int,
    val openAlerts: List<GpsConnectivityAlertEntity>
)

class NextUpdateCoordinator(
    private val database: ConcordDatabase
) {
    private val dao = database.nextUpdateDao()

    // =========================================================================
    // MODULE 3A: 4-STEP SEQUENTIAL DAILY DUTY ATTENDANCE + DUTY-LINKED GPS
    // =========================================================================

    fun nextValidAttendanceStep(attendance: StaffAttendanceEntity?): AttendanceStep? {
        if (attendance == null || attendance.dutyStartMs <= 0L) return AttendanceStep.MORNING_PUNCH_IN
        if (attendance.lunchOutMs <= 0L) return AttendanceStep.LUNCH_BREAK_PUNCH_OUT
        if (attendance.lunchInMs <= 0L) return AttendanceStep.AFTER_LUNCH_PUNCH_IN
        if (attendance.dutyCloseMs <= 0L) return AttendanceStep.FINAL_DUTY_CLOSE_OUT
        return null // All 4 sequential steps completed
    }

    suspend fun executeSequentialAttendancePunch(
        actor: UserAccountEntity,
        businessDate: String,
        step: AttendanceStep,
        vehicleId: Long = 0L,
        vehicleName: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): Result<StaffAttendanceEntity> {
        if (actor.role.isReadOnlyRole) {
            return Result.failure(IllegalStateException("Owner View is read-only and cannot record attendance punches."))
        }
        val existing = database.staffAttendanceDao().getForStaffAndDate(businessDate, actor.id)
        val expected = nextValidAttendanceStep(existing)
        if (expected == null) {
            return Result.failure(IllegalStateException("All 4 daily duty punches are already completed for $businessDate."))
        }
        if (step.stepNumber < expected.stepNumber) {
            return Result.failure(IllegalStateException("Duplicate punch blocked: ${step.name} was already recorded."))
        }
        if (step.stepNumber > expected.stepNumber) {
            return Result.failure(IllegalStateException("Out-of-order punch blocked: complete ${expected.name} first."))
        }

        val base = existing ?: StaffAttendanceEntity(
            remoteId = "att_${businessDate}_${actor.id}",
            businessDate = businessDate,
            staffId = actor.id,
            staffName = actor.displayName,
            vehicleName = vehicleName,
            updatedAtMs = nowMs
        )
        val safeNow = maxOf(nowMs, base.updatedAtMs + 1L)
        val updated = when (step) {
            AttendanceStep.MORNING_PUNCH_IN -> base.copy(dutyStartMs = safeNow, updatedAtMs = safeNow)
            AttendanceStep.LUNCH_BREAK_PUNCH_OUT -> base.copy(lunchOutMs = safeNow, updatedAtMs = safeNow)
            AttendanceStep.AFTER_LUNCH_PUNCH_IN -> base.copy(lunchInMs = safeNow, updatedAtMs = safeNow)
            AttendanceStep.FINAL_DUTY_CLOSE_OUT -> base.copy(dutyCloseMs = safeNow, updatedAtMs = safeNow)
        }
        database.staffAttendanceDao().upsert(updated)

        // Transparent duty-hours GPS session lifecycle (Module 9B)
        val gpsConfig = dao.getGpsConfigOnce() ?: GpsTrackingConfigEntity()
        val sessionKey = "gps_sess_${businessDate}_${actor.id}"
        val prevSession = dao.getTrackingSessionOnce(actor.id, businessDate)
        when (step) {
            AttendanceStep.MORNING_PUNCH_IN -> {
                if (gpsConfig.trackingEnabledDuringDuty) {
                    dao.upsertTrackingSession(
                        StaffTrackingSessionEntity(
                            id = prevSession?.id ?: 0L,
                            sessionKey = sessionKey,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            vehicleId = vehicleId,
                            vehicleName = vehicleName,
                            businessDate = businessDate,
                            isActive = true,
                            startedAtMs = safeNow,
                            stoppedAtMs = 0L,
                            stopReason = "",
                            continueDuringLunch = gpsConfig.continueThroughLunchBreak,
                            lastHeartbeatMs = safeNow,
                            lastTrackingState = "LIVE",
                            privacyNoticeAcknowledgedAtMs = safeNow
                        )
                    )
                }
            }
            AttendanceStep.LUNCH_BREAK_PUNCH_OUT -> {
                if (prevSession != null && !gpsConfig.continueThroughLunchBreak) {
                    dao.upsertTrackingSession(
                        prevSession.copy(
                            isActive = false,
                            stoppedAtMs = safeNow,
                            stopReason = "LUNCH_BREAK",
                            lastTrackingState = "OFFLINE"
                        )
                    )
                }
            }
            AttendanceStep.AFTER_LUNCH_PUNCH_IN -> {
                if (gpsConfig.trackingEnabledDuringDuty) {
                    dao.upsertTrackingSession(
                        (prevSession ?: StaffTrackingSessionEntity(
                            sessionKey = sessionKey,
                            staffId = actor.id,
                            staffName = actor.displayName,
                            vehicleId = vehicleId,
                            vehicleName = vehicleName,
                            businessDate = businessDate,
                            startedAtMs = safeNow,
                            privacyNoticeAcknowledgedAtMs = safeNow
                        )).copy(
                            isActive = true,
                            stoppedAtMs = 0L,
                            stopReason = "",
                            lastHeartbeatMs = safeNow,
                            lastTrackingState = "LIVE"
                        )
                    )
                }
            }
            AttendanceStep.FINAL_DUTY_CLOSE_OUT -> {
                if (prevSession != null) {
                    dao.upsertTrackingSession(
                        prevSession.copy(
                            isActive = false,
                            stoppedAtMs = safeNow,
                            stopReason = "DUTY_CLOSED",
                            lastTrackingState = "OFFLINE"
                        )
                    )
                }
                dao.resolveGpsAlertsForStaff(actor.id, safeNow)
            }
        }

        database.securityAuditLogDao().insert(
            SecurityAuditLogEntity(
                eventType = "ATTENDANCE_${step.name}",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Sequential attendance step ${step.stepNumber}/4 (${step.name}) recorded for $businessDate",
                timestampMs = safeNow
            )
        )
        return Result.success(updated)
    }

    // =========================================================================
    // MODULE 5: CUSTOMIZABLE ADMIN & STAFF DASHBOARDS (ROLE-ISOLATED)
    // =========================================================================

    fun observeDashboardConfig(userId: Long, role: UserRole): Flow<ResolvedDashboardConfig> {
        return dao.observeDashboardLayout(userId).map { entity ->
            resolveDashboardConfig(entity, role)
        }
    }

    fun resolveDashboardConfig(entity: UserDashboardLayoutEntity?, role: UserRole): ResolvedDashboardConfig {
        val allowed = DashboardWidgetId.allowedFor(role)
        val allowedMap = allowed.associateBy { it.key }
        if (entity == null) {
            return ResolvedDashboardConfig(
                orderedWidgets = allowed,
                hiddenWidgets = emptySet(),
                layoutStyle = DashboardLayoutStyle.STANDARD
            )
        }
        val parsedOrder = entity.orderedWidgetKeysCsv
            .split(",")
            .mapNotNull { allowedMap[it.trim()] }
            .distinct()
        val missing = allowed.filter { it !in parsedOrder }
        val hidden = entity.hiddenWidgetKeysCsv
            .split(",")
            .mapNotNull { allowedMap[it.trim()] }
            .toSet()
        val style = DashboardLayoutStyle.entries.firstOrNull { it.name == entity.layoutStyle }
            ?: DashboardLayoutStyle.STANDARD
        return ResolvedDashboardConfig(
            orderedWidgets = parsedOrder + missing,
            hiddenWidgets = hidden,
            layoutStyle = style
        )
    }

    suspend fun saveDashboardLayout(
        actor: UserAccountEntity,
        orderedWidgetKeys: List<String>,
        hiddenWidgetKeys: Set<String>,
        layoutStyle: DashboardLayoutStyle = DashboardLayoutStyle.STANDARD,
        pinnedQuickActions: List<String> = emptyList()
    ): Result<ResolvedDashboardConfig> {
        if (actor.role.isReadOnlyRole) {
            return Result.failure(IllegalStateException("Owner View is read-only and cannot modify dashboard settings."))
        }
        val allowed = DashboardWidgetId.allowedFor(actor.role)
        val allowedKeys = allowed.map { it.key }.toSet()
        // Security enforcement: strictly reject or drop any widget outside actor's permitted role catalog
        val unauthorized = (orderedWidgetKeys + hiddenWidgetKeys).filter { it.isNotBlank() && it !in allowedKeys }
        if (unauthorized.isNotEmpty() && actor.role == UserRole.STAFF) {
            return Result.failure(SecurityException("Staff cannot add or customize Admin-only widgets: ${unauthorized.joinToString()}"))
        }
        val safeOrdered = orderedWidgetKeys.filter { it in allowedKeys }.distinct() +
            allowed.map { it.key }.filter { it !in orderedWidgetKeys }
        val safeHidden = hiddenWidgetKeys.filter { it in allowedKeys }.distinct()
        val entity = UserDashboardLayoutEntity(
            userId = actor.id,
            role = actor.role.name,
            orderedWidgetKeysCsv = safeOrdered.joinToString(","),
            hiddenWidgetKeysCsv = safeHidden.joinToString(","),
            layoutStyle = layoutStyle.name,
            pinnedQuickActionsCsv = pinnedQuickActions.joinToString(","),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertDashboardLayout(entity)
        return Result.success(resolveDashboardConfig(entity, actor.role))
    }

    suspend fun resetDashboardLayout(actor: UserAccountEntity): Result<ResolvedDashboardConfig> {
        if (actor.role.isReadOnlyRole) {
            return Result.failure(IllegalStateException("Owner View is read-only."))
        }
        dao.deleteDashboardLayout(actor.id)
        return Result.success(resolveDashboardConfig(null, actor.role))
    }

    // =========================================================================
    // MODULE 6 & 7: BRAND-SEPARATED EMPTY PENDING & SAD REMINDER SYSTEM
    // =========================================================================

    /**
     * Computes customer-wise Empty Pending while strictly separating Arab Gas and Emirates Gas.
     * Never combines Arab Gas and Emirates Gas empty balances.
     */
    fun computeBrandSeparatedEmptyPending(
        exchanges: List<DifferentGasReturnEntity>,
        smartPendingRecords: List<CustomerEmptyPendingRecordEntity>
    ): List<BrandSeparatedEmptyPendingSummary> {
        val resultMap = linkedMapOf<String, BrandSeparatedEmptyPendingSummary>()

        // 1. Live Smart Exchange pending records (already customer + product/brand scoped)
        smartPendingRecords
            .filter { it.emptyPendingQty > 0 && it.status != "CLEARED" }
            .groupBy { rec ->
                val brand = detectBrandTag(rec.productName, rec.brandCompany)
                "${rec.customerName.trim().lowercase()}|${brand.lowercase()}"
            }
            .forEach { (key, group) ->
                val first = group.first()
                val brand = detectBrandTag(first.productName, first.brandCompany)
                val full = group.sumOf { it.fullDeliveredQty }
                val ret = group.sumOf { it.emptyReceivedQty }
                val pending = (full - ret).coerceAtLeast(0)
                if (pending > 0) {
                    resultMap[key] = BrandSeparatedEmptyPendingSummary(
                        customerKey = key,
                        customerName = first.customerName,
                        customerPhone = first.customerPhone,
                        brandTag = brand,
                        fullDelivered = full,
                        emptyReturned = ret,
                        emptyPending = pending,
                        lastUpdatedMs = group.maxOf { it.updatedAtMs },
                        staffId = first.staffId,
                        staffName = first.staffName
                    )
                }
            }

        // 2. Different Gas / LPG Brand-wise exchange records (strict Arab Gas vs Emirates Gas separation)
        exchanges
            .groupBy { ex ->
                val brand = detectBrandTag("${ex.deliveredSummary} ${ex.returnedSummary}", ex.returnedEmptyCompany)
                "${ex.customerName.trim().lowercase()}|${brand.lowercase()}"
            }
            .forEach { (key, group) ->
                val first = group.first()
                val brand = detectBrandTag("${first.deliveredSummary} ${first.returnedSummary}", first.returnedEmptyCompany)
                val full = group.sumOf { it.totalDeliveredQty }
                val ret = group.sumOf { it.totalReturnedQty }
                val pending = (full - ret).coerceAtLeast(0)
                if (pending > 0 && key !in resultMap) {
                    resultMap[key] = BrandSeparatedEmptyPendingSummary(
                        customerKey = key,
                        customerName = first.customerName,
                        customerPhone = first.customerPhone,
                        brandTag = brand,
                        fullDelivered = full,
                        emptyReturned = ret,
                        emptyPending = pending,
                        lastUpdatedMs = group.maxOf { it.timestamp },
                        staffId = first.staffId,
                        staffName = first.staffName
                    )
                }
            }

        return resultMap.values.sortedByDescending { it.emptyPending }
    }

    fun detectBrandTag(productText: String, explicitBrand: String): String {
        val combined = "$explicitBrand $productText"
        return when {
            combined.contains("Arab Gas", ignoreCase = true) -> "Arab Gas"
            combined.contains("Emirates Gas", ignoreCase = true) -> "Emirates Gas"
            explicitBrand.isNotBlank() -> explicitBrand.trim()
            else -> "Industrial / Standard"
        }
    }

    fun observeSadReminderConfig(): Flow<SadEmptyReminderConfigEntity> =
        dao.observeSadReminderConfig().map { it ?: SadEmptyReminderConfigEntity() }

    fun observeActiveSadReminders(): Flow<List<SadEmptyReminderLogEntity>> =
        dao.observeActiveSadReminders()

    suspend fun updateSadReminderConfig(
        actor: UserAccountEntity,
        config: SadEmptyReminderConfigEntity
    ): Result<SadEmptyReminderConfigEntity> {
        if (actor.role != UserRole.ADMIN) {
            return Result.failure(SecurityException("Only Admin can configure Empty Cylinder Reminder settings."))
        }
        val safe = config.copy(
            id = 1,
            frequencyHours = config.frequencyHours.coerceIn(1, 168),
            updatedBy = actor.displayName,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertSadReminderConfig(safe)
        return Result.success(safe)
    }

    /**
     * Generates deduplicated, respectful, multilingual Sad Empty Cylinder Reminders (😔 🥺 💔).
     * Automatically clears reminders for customers whose pending count reached 0.
     */
    suspend fun syncSadEmptyReminders(
        pendingSummaries: List<BrandSeparatedEmptyPendingSummary>,
        language: AppLanguage,
        nowMs: Long = System.currentTimeMillis()
    ): List<SadEmptyReminderLogEntity> {
        val config = dao.getSadReminderConfigOnce() ?: SadEmptyReminderConfigEntity()
        if (!config.enabled) return emptyList()

        val created = mutableListOf<SadEmptyReminderLogEntity>()
        val bucketMs = config.frequencyHours.coerceAtLeast(1) * 3_600_000L
        val timeBucket = nowMs / bucketMs

        val enabledTemplates = buildList {
            if (config.enableWhereIsEmpty) add(Triple("WHERE_IS_EMPTY", StrKey.SAD_REMINDER_TITLE_1, StrKey.SAD_REMINDER_BODY_1))
            if (config.enableDontForget) add(Triple("DONT_FORGET", StrKey.SAD_REMINDER_TITLE_2, StrKey.SAD_REMINDER_BODY_2))
            if (config.enableStillMissing) add(Triple("STILL_MISSING", StrKey.SAD_REMINDER_TITLE_3, StrKey.SAD_REMINDER_BODY_3))
        }
        if (enabledTemplates.isEmpty()) return emptyList()

        pendingSummaries.forEachIndexed { idx, summary ->
            if (summary.emptyPending <= 0) {
                dao.clearSadRemindersForCustomer(summary.customerKey, nowMs)
                return@forEachIndexed
            }
            val (templateType, titleKey, bodyKey) = enabledTemplates[idx % enabledTemplates.size]
            val dedupeKey = "sad_${summary.customerKey}_${timeBucket}"
            if (dao.getSadReminderByDedupeKey(dedupeKey) != null) return@forEachIndexed

            val title = CaGasStrings.get(language, titleKey)
            val body = "${summary.customerName} (${summary.brandTag}: ${summary.emptyPending} empty) — ${CaGasStrings.get(language, bodyKey)}"
            val log = SadEmptyReminderLogEntity(
                dedupeKey = dedupeKey,
                customerKey = summary.customerKey,
                customerName = summary.customerName,
                brandTag = summary.brandTag,
                pendingCount = summary.emptyPending,
                templateType = templateType,
                title = title,
                message = body,
                languageCode = language.code,
                targetStaffId = summary.staffId,
                isCleared = false,
                createdAtMs = nowMs
            )
            val insertedId = dao.insertSadReminderIgnore(log)
            if (insertedId > 0L) {
                created.add(log.copy(id = insertedId))
                database.appNotificationDao().insertIgnore(
                    AppNotificationEntity(
                        remoteId = "notif_$dedupeKey",
                        targetScope = if (summary.staffId > 0L) "STAFF" else "ALL",
                        targetStaffId = summary.staffId,
                        category = "LOW_STOCK",
                        title = title,
                        message = body,
                        isUrgent = false,
                        isRead = false,
                        createdAtMs = nowMs
                    )
                )
            }
        }
        return created
    }

    suspend fun clearSadRemindersOnReturn(customerName: String, brandTag: String, nowMs: Long = System.currentTimeMillis()) {
        val key = "${customerName.trim().lowercase()}|${brandTag.trim().lowercase()}"
        dao.clearSadRemindersForCustomer(key, nowMs)
    }

    // =========================================================================
    // MODULE 8: STAFF BONUS COIN LEADERBOARD
    // =========================================================================

    fun buildStaffBonusLeaderboard(
        staffUsers: List<UserAccountEntity>,
        vehicles: List<VehicleEntity>,
        coinTransactions: List<VehicleCoinTransactionEntity>
    ): List<StaffBonusLeaderboardEntry> {
        val vehicleByStaff = vehicles.associateBy { it.staffUserId }
        val grouped = coinTransactions.groupBy { it.staffId }
        val rows = staffUsers
            .filter { it.role == UserRole.STAFF }
            .map { staff ->
                val txs = grouped[staff.id].orEmpty()
                val totalCoins = BonusEmergencyCoordinator.roundCoins(txs.sumOf { it.coinsDelta })
                val verifiedReturns = txs.count { it.coinsDelta > 0.0 }
                StaffBonusLeaderboardEntry(
                    rank = 0,
                    staffId = staff.id,
                    staffName = staff.displayName,
                    vehicleName = vehicleByStaff[staff.id]?.name ?: "Unassigned",
                    totalCoins = totalCoins,
                    verifiedEmptyCount = verifiedReturns
                )
            }
            .sortedByDescending { it.totalCoins }
        return rows.mapIndexed { index, row -> row.copy(rank = index + 1) }
    }

    // =========================================================================
    // MODULE 9: LIVE STAFF GPS TRACKING, ROUTE HISTORY, ALERTS & PRIVACY
    // =========================================================================

    fun observeGpsConfig(): Flow<GpsTrackingConfigEntity> =
        dao.observeGpsConfig().map { it ?: GpsTrackingConfigEntity() }

    fun observeGpsLocationsForDate(businessDate: String): Flow<List<StaffGpsLocationEntity>> =
        dao.observeGpsLocationsForDate(businessDate)

    fun observeTrackingSessionsForDate(businessDate: String): Flow<List<StaffTrackingSessionEntity>> =
        dao.observeTrackingSessionsForDate(businessDate)

    fun observeOpenGpsAlerts(): Flow<List<GpsConnectivityAlertEntity>> =
        dao.observeOpenGpsAlerts()

    suspend fun updateGpsTrackingConfig(
        actor: UserAccountEntity,
        config: GpsTrackingConfigEntity
    ): Result<GpsTrackingConfigEntity> {
        if (actor.role != UserRole.ADMIN) {
            return Result.failure(SecurityException("Only Admin can modify GPS tracking and retention settings."))
        }
        val safe = config.copy(
            id = 1,
            updateIntervalSeconds = config.updateIntervalSeconds.coerceIn(10, 600),
            staleThresholdMinutes = config.staleThresholdMinutes.coerceIn(1, 60),
            offlineAlertMinutes = config.offlineAlertMinutes.coerceIn(5, 180),
            retentionDays = config.retentionDays.coerceIn(7, 365),
            updatedBy = actor.displayName,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertGpsConfig(safe)
        database.securityAuditLogDao().insert(
            SecurityAuditLogEntity(
                eventType = "GPS_PRIVACY_CONFIG_UPDATED",
                role = actor.role.name,
                actorName = actor.displayName,
                details = "Updated GPS interval=${safe.updateIntervalSeconds}s, lunchTracking=${safe.continueThroughLunchBreak}, retention=${safe.retentionDays}d",
                timestampMs = safe.updatedAtMs
            )
        )
        return Result.success(safe)
    }

    suspend fun recordStaffGpsFix(
        staff: UserAccountEntity,
        vehicleId: Long,
        vehicleName: String,
        businessDate: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float,
        speedMps: Float = 0f,
        bearing: Float = 0f,
        deliveryStatus: String = "ACTIVE_ROUTE",
        provider: String = "GPS",
        nowMs: Long = System.currentTimeMillis()
    ): Result<StaffGpsLocationEntity> {
        // Privacy guard: NEVER track outside authorized active duty session
        val session = dao.getTrackingSessionOnce(staff.id, businessDate)
        if (session == null || !session.isActive) {
            return Result.failure(IllegalStateException("Location sharing blocked: Staff is not in an active duty tracking session."))
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || (latitude == 0.0 && longitude == 0.0)) {
            return Result.failure(IllegalArgumentException("Invalid GPS coordinates."))
        }
        val bucketSecond = nowMs / 1000L
        val pointKey = "gps_${staff.id}_${businessDate}_${bucketSecond}_${(latitude * 10_000).toLong()}_${(longitude * 10_000).toLong()}"
        val entity = StaffGpsLocationEntity(
            pointKey = pointKey,
            staffId = staff.id,
            staffName = staff.displayName,
            employeeCode = "EMP-${staff.id.toString().padStart(3, '0')}",
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            businessDate = businessDate,
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters.coerceAtLeast(0f),
            speedMps = speedMps.coerceAtLeast(0f),
            bearing = bearing,
            dutyStatus = "ON_DUTY",
            deliveryStatus = deliveryStatus,
            trackingState = "LIVE",
            provider = provider,
            recordedAtMs = nowMs
        )
        val insertedId = dao.insertGpsLocationIgnore(entity)
        if (insertedId <= 0L) {
            return Result.failure(IllegalStateException("Duplicate GPS point ignored."))
        }
        dao.upsertTrackingSession(
            session.copy(
                lastHeartbeatMs = nowMs,
                lastTrackingState = "LIVE"
            )
        )
        // Connectivity/GPS recovered — resolve any open GPS alerts for this staff
        dao.resolveGpsAlertsForStaff(staff.id, nowMs)
        return Result.success(entity.copy(id = insertedId))
    }

    suspend fun reportGpsConnectivityIssue(
        staffId: Long,
        staffName: String,
        vehicleName: String,
        businessDate: String,
        alertType: String,
        message: String,
        nowMs: Long = System.currentTimeMillis()
    ): GpsConnectivityAlertEntity? {
        val session = dao.getTrackingSessionOnce(staffId, businessDate)
        val newState = when (alertType) {
            "PERMISSION_REVOKED", "UNEXPECTED_STOP" -> "PERMISSION_OR_ERROR"
            else -> "SIGNAL_UNAVAILABLE"
        }
        if (session != null && session.isActive) {
            dao.upsertTrackingSession(session.copy(lastTrackingState = newState))
        }
        // Deduplicate alerts per 15-minute window to prevent notification spam
        val windowBucket = nowMs / (15 * 60_000L)
        val alertKey = "gps_alert_${staffId}_${alertType}_${windowBucket}"
        val alert = GpsConnectivityAlertEntity(
            alertKey = alertKey,
            staffId = staffId,
            staffName = staffName,
            vehicleName = vehicleName,
            alertType = alertType,
            message = message,
            isResolved = false,
            createdAtMs = nowMs
        )
        val id = dao.insertGpsAlertIgnore(alert)
        if (id > 0L) {
            database.appNotificationDao().insertIgnore(
                AppNotificationEntity(
                    remoteId = "notif_$alertKey",
                    targetScope = "ADMIN_OWNER",
                    category = "SYSTEM_ALERT",
                    title = "GPS Alert: $staffName ($vehicleName)",
                    message = message,
                    isUrgent = alertType == "PERMISSION_REVOKED" || alertType == "UNEXPECTED_STOP",
                    isRead = false,
                    createdAtMs = nowMs
                )
            )
            return alert.copy(id = id)
        }
        return null
    }

    suspend fun purgeExpiredGpsLocations(
        actor: UserAccountEntity,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Int> {
        if (actor.role != UserRole.ADMIN) {
            return Result.failure(SecurityException("Only Admin can run location retention cleanup."))
        }
        val config = dao.getGpsConfigOnce() ?: GpsTrackingConfigEntity()
        val cutoffMs = nowMs - (config.retentionDays.toLong() * 86_400_000L)
        val deleted = dao.purgeExpiredGpsLocations(cutoffMs)
        return Result.success(deleted)
    }

    fun computeLiveFleetSnapshot(
        staffUsers: List<UserAccountEntity>,
        vehicles: List<VehicleEntity>,
        attendanceRows: List<StaffAttendanceEntity>,
        sessions: List<StaffTrackingSessionEntity>,
        locationsForDate: List<StaffGpsLocationEntity>,
        openAlerts: List<GpsConnectivityAlertEntity>,
        config: GpsTrackingConfigEntity,
        nowMs: Long = System.currentTimeMillis()
    ): LiveFleetTrackingSnapshot {
        val vehicleByStaff = vehicles.associateBy { it.staffUserId }
        val attendanceByStaff = attendanceRows.associateBy { it.staffId }
        val sessionByStaff = sessions.associateBy { it.staffId }
        val locationsByStaff = locationsForDate.groupBy { it.staffId }
        val alertByStaff = openAlerts.associateBy { it.staffId }
        val staleWindowMs = config.staleThresholdMinutes.coerceAtLeast(1) * 60_000L

        val cards = staffUsers
            .filter { it.role == UserRole.STAFF }
            .map { staff ->
                val veh = vehicleByStaff[staff.id]
                val att = attendanceByStaff[staff.id]
                val sess = sessionByStaff[staff.id]
                val route = locationsByStaff[staff.id].orEmpty().sortedBy { it.recordedAtMs }
                val latest = route.lastOrNull()
                val alert = alertByStaff[staff.id]
                val dutyLabel = att?.statusLabel() ?: "Not Punched In"
                val isDutyActive = sess?.isActive == true
                val ageMs = if (latest != null) (nowMs - latest.recordedAtMs).coerceAtLeast(0L) else Long.MAX_VALUE
                val isStale = latest == null || ageMs > staleWindowMs

                val indicator = when {
                    alert?.alertType == "PERMISSION_REVOKED" || sess?.lastTrackingState == "PERMISSION_OR_ERROR" ->
                        GpsIndicatorColor.RED
                    !isDutyActive ->
                        GpsIndicatorColor.GREY
                    alert != null || sess.lastTrackingState == "SIGNAL_UNAVAILABLE" || isStale ->
                        GpsIndicatorColor.YELLOW
                    else ->
                        GpsIndicatorColor.GREEN
                }

                LiveStaffTrackingCardModel(
                    staffId = staff.id,
                    staffName = staff.displayName,
                    employeeCode = "EMP-${staff.id.toString().padStart(3, '0')}",
                    vehicleId = veh?.id ?: 0L,
                    vehicleName = veh?.name ?: "Unassigned",
                    indicator = indicator,
                    dutyStatus = dutyLabel,
                    deliveryStatus = latest?.deliveryStatus ?: if (isDutyActive) "ON_DUTY" else "OFF_DUTY",
                    isLive = indicator == GpsIndicatorColor.GREEN,
                    isStale = isStale,
                    latitude = latest?.latitude,
                    longitude = latest?.longitude,
                    accuracyMeters = latest?.accuracyMeters ?: 0f,
                    lastUpdatedMs = latest?.recordedAtMs ?: sess?.lastHeartbeatMs ?: 0L,
                    trackingStartedAtMs = sess?.startedAtMs ?: 0L,
                    trackingStoppedAtMs = sess?.stoppedAtMs ?: 0L,
                    routePointsToday = route,
                    distanceKmToday = calculateRouteDistanceKm(route),
                    openAlertMessage = alert?.message
                )
            }

        return LiveFleetTrackingSnapshot(
            staffCards = cards,
            onlineCount = cards.count { it.indicator == GpsIndicatorColor.GREEN },
            offlineCount = cards.count { it.indicator == GpsIndicatorColor.GREY },
            activeDeliveryCount = cards.count { it.indicator == GpsIndicatorColor.GREEN || it.indicator == GpsIndicatorColor.YELLOW },
            openAlerts = openAlerts
        )
    }

    companion object {
        /**
         * Calculates true distance travelled ONLY from recorded sequential GPS points using Haversine formula.
         */
        fun calculateRouteDistanceKm(points: List<StaffGpsLocationEntity>): Double {
            if (points.size < 2) return 0.0
            var totalMeters = 0.0
            for (i in 1 until points.size) {
                val p1 = points[i - 1]
                val p2 = points[i]
                totalMeters += haversineMeters(p1.latitude, p1.longitude, p2.latitude, p2.longitude)
            }
            return kotlin.math.round((totalMeters / 1000.0) * 100.0) / 100.0
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
