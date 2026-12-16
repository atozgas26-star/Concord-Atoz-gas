package com.example.ui.viewmodel

import android.content.Context
import com.example.data.local.GpsTrackingConfigEntity
import com.example.data.local.SadEmptyReminderConfigEntity
import com.example.data.local.SadEmptyReminderLogEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffTrackingSessionEntity
import com.example.data.model.AuthSession
import com.example.data.model.UserRole
import com.example.data.repository.AttendanceStep
import com.example.data.repository.BrandSeparatedEmptyPendingSummary
import com.example.data.repository.DashboardLayoutStyle
import com.example.data.repository.InventoryRepository
import com.example.data.repository.LiveFleetTrackingSnapshot
import com.example.data.repository.NextUpdateCoordinator
import com.example.data.repository.ResolvedDashboardConfig
import com.example.data.repository.StaffBonusLeaderboardEntry
import com.example.i18n.AppLanguage
import com.example.location.StaffDutyLocationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NextUpdateController(
    private val scope: CoroutineScope,
    private val repository: InventoryRepository,
    private val coordinator: NextUpdateCoordinator,
    private val sessionPreferences: SessionPreferences?,
    private val sessionFlow: StateFlow<AuthSession?>,
    private val selectedDateFlow: StateFlow<String>,
    private val onFeedback: (isError: Boolean, title: String, message: String) -> Unit
) {
    private val controllerHandler = nonFatalCoroutineExceptionHandler("NextUpdateCtrl")
    private val _fallbackLanguage = MutableStateFlow(AppLanguage.ENGLISH)

    val activeLanguage: StateFlow<AppLanguage> = sessionFlow
        .flatMapLatest { session ->
            val prefs = sessionPreferences
            when {
                prefs == null -> _fallbackLanguage
                session != null -> prefs.userLanguageFlow(session.user.id).map { AppLanguage.fromCode(it) }
                else -> prefs.loginLanguageFlow.map { AppLanguage.fromCode(it) }
            }
        }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), AppLanguage.ENGLISH, "NextUpdateCtrl")

    val dashboardConfig: StateFlow<ResolvedDashboardConfig> = sessionFlow
        .flatMapLatest { session ->
            if (session == null) {
                flowOf(coordinator.resolveDashboardConfig(null, UserRole.ADMIN))
            } else {
                coordinator.observeDashboardConfig(session.user.id, session.user.role)
            }
        }
        .safeStateIn(
            scope,
            SharingStarted.WhileSubscribed(5000),
            coordinator.resolveDashboardConfig(null, UserRole.ADMIN),
            "NextUpdateCtrl"
        )

    val sadReminderConfig: StateFlow<SadEmptyReminderConfigEntity> =
        coordinator.observeSadReminderConfig()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), SadEmptyReminderConfigEntity(), "NextUpdateCtrl")

    val activeSadReminders: StateFlow<List<SadEmptyReminderLogEntity>> =
        coordinator.observeActiveSadReminders()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "NextUpdateCtrl")

    val brandEmptyPending: StateFlow<List<BrandSeparatedEmptyPendingSummary>> = combine(
        repository.differentGasReturnsFlow,
        repository.customerEmptyPendingFlow
    ) { exchanges, smartPending ->
        coordinator.computeBrandSeparatedEmptyPending(exchanges, smartPending)
    }.safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "NextUpdateCtrl")

    val staffLeaderboard: StateFlow<List<StaffBonusLeaderboardEntry>> = combine(
        repository.usersFlow,
        repository.vehiclesFlow,
        repository.bonusEmergencyCoordinator.vehicleCoinTransactionsFlow
    ) { users, vehicles, txs ->
        coordinator.buildStaffBonusLeaderboard(users, vehicles, txs)
    }.safeStateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList(), "NextUpdateCtrl")

    val gpsConfig: StateFlow<GpsTrackingConfigEntity> =
        coordinator.observeGpsConfig()
            .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), GpsTrackingConfigEntity(), "NextUpdateCtrl")

    val liveFleetSnapshot: StateFlow<LiveFleetTrackingSnapshot> = combine(
        repository.usersFlow,
        repository.vehiclesFlow,
        selectedDateFlow.flatMapLatest { date ->
            combine(
                repository.observeAttendanceByDate(date),
                coordinator.observeTrackingSessionsForDate(date),
                coordinator.observeGpsLocationsForDate(date)
            ) { att, sess, locs -> Triple(att, sess, locs) }
        },
        coordinator.observeOpenGpsAlerts(),
        gpsConfig
    ) { users, vehicles, dateTriple, alerts, cfg ->
        coordinator.computeLiveFleetSnapshot(
            staffUsers = users,
            vehicles = vehicles,
            attendanceRows = dateTriple.first,
            sessions = dateTriple.second,
            locationsForDate = dateTriple.third,
            openAlerts = alerts,
            config = cfg
        )
    }.safeStateIn(
        scope,
        SharingStarted.WhileSubscribed(5000),
        LiveFleetTrackingSnapshot(emptyList(), 0, 0, 0, emptyList()),
        "NextUpdateCtrl"
    )

    val myTodayAttendance: StateFlow<StaffAttendanceEntity?> = combine(
        sessionFlow,
        selectedDateFlow
    ) { session, date -> session to date }
        .flatMapLatest { (session, date) ->
            if (session == null) flowOf(null)
            else repository.observeAttendanceByDate(date).map { rows ->
                rows.firstOrNull { it.staffId == session.user.id }
            }
        }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), null, "NextUpdateCtrl")

    val nextValidAttendanceStep: StateFlow<AttendanceStep?> = myTodayAttendance
        .map { coordinator.nextValidAttendanceStep(it) }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), AttendanceStep.MORNING_PUNCH_IN, "NextUpdateCtrl")

    val myTrackingSession: StateFlow<StaffTrackingSessionEntity?> = combine(
        sessionFlow,
        selectedDateFlow
    ) { session, date -> session to date }
        .flatMapLatest { (session, date) ->
            if (session == null) flowOf(null)
            else coordinator.observeTrackingSessionsForDate(date).map { sessions ->
                sessions.firstOrNull { it.staffId == session.user.id }
            }
        }
        .safeStateIn(scope, SharingStarted.WhileSubscribed(5000), null, "NextUpdateCtrl")

    fun selectLanguage(language: AppLanguage) {
        _fallbackLanguage.value = language
        scope.launch(controllerHandler) {
            val prefs = sessionPreferences ?: return@launch
            val userId = sessionFlow.value?.user?.id
            if (userId != null) {
                prefs.setUserLanguage(userId, language.code)
            } else {
                prefs.setLoginLanguage(language.code)
            }
        }
    }

    fun executeAttendanceStep(step: AttendanceStep, context: Context? = null) {
        val session = sessionFlow.value ?: return
        val date = selectedDateFlow.value
        scope.launch(controllerHandler) {
            val res = coordinator.executeSequentialAttendancePunch(
                actor = session.user,
                businessDate = date,
                step = step,
                vehicleId = session.assignedVehicle?.id ?: 0L,
                vehicleName = session.assignedVehicle?.name.orEmpty()
            )
            res.onSuccess {
                // Transparent Foreground GPS lifecycle linked to Duty Punch In / Close Out
                if (context != null && session.user.role == UserRole.STAFF) {
                    val cfg = gpsConfig.value
                    when (step) {
                        AttendanceStep.MORNING_PUNCH_IN, AttendanceStep.AFTER_LUNCH_PUNCH_IN -> {
                            if (cfg.trackingEnabledDuringDuty && StaffDutyLocationService.hasLocationPermission(context)) {
                                StaffDutyLocationService.startDutyTracking(
                                    context = context,
                                    staffId = session.user.id,
                                    staffName = session.user.displayName,
                                    vehicleId = session.assignedVehicle?.id ?: 0L,
                                    vehicleName = session.assignedVehicle?.name.orEmpty(),
                                    businessDate = date,
                                    intervalSeconds = cfg.updateIntervalSeconds
                                )
                            } else if (cfg.trackingEnabledDuringDuty && !StaffDutyLocationService.hasLocationPermission(context)) {
                                coordinator.reportGpsConnectivityIssue(
                                    staffId = session.user.id,
                                    staffName = session.user.displayName,
                                    vehicleName = session.assignedVehicle?.name.orEmpty(),
                                    businessDate = date,
                                    alertType = "PERMISSION_REVOKED",
                                    message = "Location permission is disabled. Grant GPS permission for duty tracking."
                                )
                            }
                        }
                        AttendanceStep.LUNCH_BREAK_PUNCH_OUT -> {
                            if (!cfg.continueThroughLunchBreak) {
                                StaffDutyLocationService.stopDutyTracking(context)
                            }
                        }
                        AttendanceStep.FINAL_DUTY_CLOSE_OUT -> {
                            StaffDutyLocationService.stopDutyTracking(context)
                        }
                    }
                }
                onFeedback(false, "Attendance Saved", "${step.name.replace('_', ' ')} recorded successfully.")
            }.onFailure { err ->
                onFeedback(true, "Attendance Blocked", err.message ?: "Unable to record attendance step.")
            }
        }
    }

    fun saveDashboardLayout(
        orderedKeys: List<String>,
        hiddenKeys: Set<String>,
        layoutStyle: DashboardLayoutStyle
    ) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch(controllerHandler) {
            coordinator.saveDashboardLayout(actor, orderedKeys, hiddenKeys, layoutStyle)
                .onSuccess { onFeedback(false, "Dashboard Saved", "Personalized dashboard layout saved.") }
                .onFailure { onFeedback(true, "Customization Blocked", it.message ?: "Unable to save layout.") }
        }
    }

    fun resetDashboardLayout() {
        val actor = sessionFlow.value?.user ?: return
        scope.launch(controllerHandler) {
            coordinator.resetDashboardLayout(actor)
                .onSuccess { onFeedback(false, "Dashboard Reset", "Dashboard restored to default layout.") }
                .onFailure { onFeedback(true, "Reset Blocked", it.message ?: "Unable to reset layout.") }
        }
    }

    fun updateSadReminderConfig(config: SadEmptyReminderConfigEntity) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch(controllerHandler) {
            coordinator.updateSadReminderConfig(actor, config)
                .onSuccess { onFeedback(false, "Reminders Updated", "Sad Empty Cylinder Reminder settings saved.") }
                .onFailure { onFeedback(true, "Permission Denied", it.message ?: "Admin only.") }
        }
    }

    fun syncSadRemindersNow() {
        scope.launch(controllerHandler) {
            coordinator.syncSadEmptyReminders(
                pendingSummaries = brandEmptyPending.value,
                language = activeLanguage.value
            )
        }
    }

    fun updateGpsConfig(config: GpsTrackingConfigEntity) {
        val actor = sessionFlow.value?.user ?: return
        scope.launch(controllerHandler) {
            coordinator.updateGpsTrackingConfig(actor, config)
                .onSuccess { onFeedback(false, "GPS Settings Saved", "Live tracking & retention policy updated.") }
                .onFailure { onFeedback(true, "Permission Denied", it.message ?: "Admin only.") }
        }
    }

    fun purgeExpiredGpsLocations() {
        val actor = sessionFlow.value?.user ?: return
        scope.launch(controllerHandler) {
            coordinator.purgeExpiredGpsLocations(actor)
                .onSuccess { count -> onFeedback(false, "Retention Cleanup", "Removed $count expired GPS history points.") }
                .onFailure { onFeedback(true, "Permission Denied", it.message ?: "Admin only.") }
        }
    }

    fun handleGpsPermissionResult(granted: Boolean, context: Context) {
        val session = sessionFlow.value ?: return
        val date = selectedDateFlow.value
        scope.launch(controllerHandler) {
            if (granted) {
                val activeSess = myTrackingSession.value
                if (activeSess?.isActive == true && session.user.role == UserRole.STAFF) {
                    StaffDutyLocationService.startDutyTracking(
                        context = context,
                        staffId = session.user.id,
                        staffName = session.user.displayName,
                        vehicleId = session.assignedVehicle?.id ?: 0L,
                        vehicleName = session.assignedVehicle?.name.orEmpty(),
                        businessDate = date,
                        intervalSeconds = gpsConfig.value.updateIntervalSeconds
                    )
                }
                onFeedback(false, "GPS Enabled", "Duty location sharing permission granted.")
            } else {
                coordinator.reportGpsConnectivityIssue(
                    staffId = session.user.id,
                    staffName = session.user.displayName,
                    vehicleName = session.assignedVehicle?.name.orEmpty(),
                    businessDate = date,
                    alertType = "PERMISSION_REVOKED",
                    message = "Location permission denied by ${session.user.displayName}."
                )
                onFeedback(true, "GPS Permission Needed", "Location permission is required during active duty hours.")
            }
        }
    }
}
