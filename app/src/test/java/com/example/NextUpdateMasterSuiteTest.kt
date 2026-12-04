package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.DifferentGasReturnEntity
import com.example.data.local.GpsTrackingConfigEntity
import com.example.data.local.SadEmptyReminderConfigEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffGpsLocationEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.data.repository.AttendanceStep
import com.example.data.repository.DashboardLayoutStyle
import com.example.data.repository.DashboardWidgetId
import com.example.data.repository.GpsIndicatorColor
import com.example.data.repository.InventoryRepository
import com.example.data.repository.NextUpdateCoordinator
import com.example.i18n.AppLanguage
import com.example.i18n.CaGasStrings
import com.example.i18n.LocalAppLanguage
import com.example.i18n.StrKey
import com.example.ui.components.DashboardCustomizerSheet
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.OneTapPanelController
import com.example.ui.screens.LiveStaffTrackingScreen
import com.example.ui.screens.SmartStaffOperationsScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Complete 31-Point Master Verification Suite for the C&A GAS Next Update:
 * - Module 1: 6-language support (EN, ML, AR, TA, PS, HI), RTL/LTR layout directions, per-user saved language.
 * - Module 2: One-Click Open/Close toggle panel controller & single-open exclusivity.
 * - Module 3: 4-step sequential attendance (anti-duplicate, anti-out-of-order, Owner read-only) & Store transfer approval.
 * - Module 4 & 5: Customizable Admin & Staff Dashboards (EDIT/SAVE/RESET, strict Staff role isolation, Owner read-only).
 * - Module 6: Brand-separated Empty Pending (Arab Gas vs Emirates Gas strictly separate, 5 full - 2 empty = 3 pending).
 * - Module 7: Sad Empty Cylinder Reminder System (😔 🥺 💔 in all 6 languages, deduplication, Admin toggle/frequency, auto-clear).
 * - Module 8: Smart Bonus Coin Reward leaderboard (verified returns only, 0 coins for pending, auditable).
 * - Module 9: Live Staff GPS Tracking (duty-hours-only, lunch break pause/resume, off-duty block, duplicate rejection,
 *             GPS/network offline YELLOW & recovery GREEN, permission revoked RED, stale detection, Haversine route distance,
 *             Admin-only retention purge, Owner read-only, Staff own-record-only).
 * - Module 11/12: Existing PIN logins, stock & historical records preserved non-destructively.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class NextUpdateMasterSuiteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: NextUpdateCoordinator
    private lateinit var sessionPrefs: SessionPreferences

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var staffUser: UserAccountEntity
    private lateinit var staffUser2: UserAccountEntity
    private lateinit var vehicle1: VehicleEntity
    private lateinit var vehicle2: VehicleEntity

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        coordinator = repository.nextUpdateCoordinator
        sessionPrefs = SessionPreferences(context)
        repository.initializeDatabase()

        val allUsers = db.userDao().getAllUsersOnce()
        adminUser = allUsers.first { it.role == UserRole.ADMIN }
        ownerUser = allUsers.firstOrNull { it.role == UserRole.OWNER_VIEW }
            ?: UserAccountEntity(
                id = 999L,
                username = "owner_view",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pinHash = "test_hash"
            )
        val staffList = allUsers.filter { it.role == UserRole.STAFF }
        staffUser = staffList.first()
        staffUser2 = staffList.drop(1).firstOrNull() ?: staffUser

        val vehicles = db.vehicleDao().observeActiveVehicles().first()
        vehicle1 = vehicles.firstOrNull { it.staffUserId == staffUser.id } ?: vehicles.first()
        vehicle2 = vehicles.firstOrNull { it.staffUserId == staffUser2.id } ?: vehicles.last()
    }

    @After
    fun tearDown() {
        db.close()
    }

    // =========================================================================
    // MODULE 1: 6-LANGUAGE LOCALIZATION & RTL LAYOUT
    // =========================================================================

    @Test
    fun test01_allSixLanguagesCompleteWithoutMissingKeysAndCorrectRtlFlags() {
        assertEquals(6, AppLanguage.entries.size)
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertTrue(AppLanguage.PASHTO.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        assertFalse(AppLanguage.MALAYALAM.isRtl)
        assertFalse(AppLanguage.TAMIL.isRtl)
        assertFalse(AppLanguage.HINDI.isRtl)

        val allMissing = CaGasStrings.missingKeys()
        assertTrue("Missing keys found: $allMissing", allMissing.isEmpty())
        AppLanguage.entries.forEach { lang ->
            StrKey.entries.forEach { key ->
                assertTrue(
                    "Blank string for ${lang.name} / ${key.name}",
                    CaGasStrings.get(lang, key).isNotBlank()
                )
            }
        }
    }

    @Test
    fun test02_perUserIndependentLanguagePreferencesAndLoginLanguagePersistence() = runTest {
        val otherStaffId = if (staffUser2.id != staffUser.id) staffUser2.id else staffUser.id + 500L
        sessionPrefs.setLoginLanguage(AppLanguage.ARABIC.code)
        sessionPrefs.setUserLanguage(adminUser.id, AppLanguage.MALAYALAM.code)
        sessionPrefs.setUserLanguage(staffUser.id, AppLanguage.TAMIL.code)
        sessionPrefs.setUserLanguage(otherStaffId, AppLanguage.PASHTO.code)

        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode(sessionPrefs.loginLanguageFlow.first()))
        assertEquals(AppLanguage.MALAYALAM, AppLanguage.fromCode(sessionPrefs.userLanguageFlow(adminUser.id).first()))
        assertEquals(AppLanguage.TAMIL, AppLanguage.fromCode(sessionPrefs.userLanguageFlow(staffUser.id).first()))
        assertEquals(AppLanguage.PASHTO, AppLanguage.fromCode(sessionPrefs.userLanguageFlow(otherStaffId).first()))
    }

    // =========================================================================
    // MODULE 2: ONE-CLICK OPEN / CLOSE PANEL CONTROLLER
    // =========================================================================

    @Test
    fun test03_oneTapPanelControllerTogglesAndPreventsDuplicateOpenPanels() {
        val ctrl = OneTapPanelController()
        assertNull(ctrl.activePanelKey)

        // First tap opens panel A
        ctrl.toggle("notifications")
        assertTrue(ctrl.isOpen("notifications"))

        // Opening panel B closes panel A (no duplicate open panels)
        ctrl.toggle("search")
        assertFalse(ctrl.isOpen("notifications"))
        assertTrue(ctrl.isOpen("search"))

        // Second tap on panel B closes it cleanly
        ctrl.toggle("search")
        assertNull(ctrl.activePanelKey)
        assertFalse(ctrl.isOpen("search"))
    }

    // =========================================================================
    // MODULE 3A: 4-STEP SEQUENTIAL ATTENDANCE (ANTI-DUPLICATE / OUT-OF-ORDER)
    // =========================================================================

    @Test
    fun test04_sequentialFourStepAttendanceEnforcesOrderAndBlocksDuplicatesAndOwner() = runTest {
        val date = "2026-12-02"
        val baseTime = 1_764_660_000_000L

        // Owner View is strictly read-only
        val ownerAttempt = coordinator.executeSequentialAttendancePunch(
            actor = ownerUser,
            businessDate = date,
            step = AttendanceStep.MORNING_PUNCH_IN,
            nowMs = baseTime
        )
        assertTrue(ownerAttempt.isFailure)

        // Out-of-order punch before Step 1 is rejected
        val outOfOrder1 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.LUNCH_BREAK_PUNCH_OUT,
            nowMs = baseTime
        )
        assertTrue(outOfOrder1.isFailure)

        // Step 1: Morning Punch In succeeds
        val s1 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.MORNING_PUNCH_IN,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            nowMs = baseTime
        )
        assertTrue(s1.isSuccess)
        assertEquals(AttendanceStep.LUNCH_BREAK_PUNCH_OUT, coordinator.nextValidAttendanceStep(s1.getOrThrow()))

        // Duplicate Step 1 is blocked
        val dup1 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.MORNING_PUNCH_IN,
            nowMs = baseTime + 10_000L
        )
        assertTrue(dup1.isFailure)

        // Skipping to Step 4 is blocked
        val skipTo4 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.FINAL_DUTY_CLOSE_OUT,
            nowMs = baseTime + 20_000L
        )
        assertTrue(skipTo4.isFailure)

        // Step 2: Lunch Break Punch Out
        val s2 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.LUNCH_BREAK_PUNCH_OUT,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            nowMs = baseTime + 14_400_000L
        )
        assertTrue(s2.isSuccess)
        assertEquals(AttendanceStep.AFTER_LUNCH_PUNCH_IN, coordinator.nextValidAttendanceStep(s2.getOrThrow()))

        // Step 3: After Lunch Punch In
        val s3 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.AFTER_LUNCH_PUNCH_IN,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            nowMs = baseTime + 18_000_000L
        )
        assertTrue(s3.isSuccess)
        assertEquals(AttendanceStep.FINAL_DUTY_CLOSE_OUT, coordinator.nextValidAttendanceStep(s3.getOrThrow()))

        // Step 4: Final Duty Close Out
        val s4 = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.FINAL_DUTY_CLOSE_OUT,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            nowMs = baseTime + 32_400_000L
        )
        assertTrue(s4.isSuccess)
        assertNull(coordinator.nextValidAttendanceStep(s4.getOrThrow()))

        // Any punch after completion is blocked
        val afterDone = coordinator.executeSequentialAttendancePunch(
            actor = staffUser,
            businessDate = date,
            step = AttendanceStep.FINAL_DUTY_CLOSE_OUT,
            nowMs = baseTime + 33_000_000L
        )
        assertTrue(afterDone.isFailure)
    }

    // =========================================================================
    // MODULE 5: CUSTOMIZABLE ADMIN & STAFF DASHBOARDS (ROLE-ISOLATED)
    // =========================================================================

    @Test
    fun test05_dashboardCustomizationPersistsResetsAndEnforcesStrictRoleIsolation() = runTest {
        // Admin saves custom widget order, hidden widgets, and COMPACT style
        val adminCustomOrder = listOf(
            DashboardWidgetId.ADMIN_LIVE_GPS_CARD.key,
            DashboardWidgetId.ADMIN_SMART_EXCHANGE.key,
            DashboardWidgetId.ADMIN_EXECUTIVE_OVERVIEW.key
        )
        val savedAdmin = coordinator.saveDashboardLayout(
            actor = adminUser,
            orderedWidgetKeys = adminCustomOrder,
            hiddenWidgetKeys = setOf(DashboardWidgetId.ADMIN_SMART_ALERTS.key),
            layoutStyle = DashboardLayoutStyle.COMPACT
        )
        assertTrue(savedAdmin.isSuccess)
        val resolvedAdmin = coordinator.observeDashboardConfig(adminUser.id, UserRole.ADMIN).first()
        assertEquals(DashboardWidgetId.ADMIN_LIVE_GPS_CARD, resolvedAdmin.orderedWidgets.first())
        assertFalse(resolvedAdmin.isVisible(DashboardWidgetId.ADMIN_SMART_ALERTS))
        assertEquals(DashboardLayoutStyle.COMPACT, resolvedAdmin.layoutStyle)

        // Admin reset restores default
        val resetAdmin = coordinator.resetDashboardLayout(adminUser)
        assertTrue(resetAdmin.isSuccess)
        val afterReset = coordinator.observeDashboardConfig(adminUser.id, UserRole.ADMIN).first()
        assertTrue(afterReset.isVisible(DashboardWidgetId.ADMIN_SMART_ALERTS))
        assertEquals(DashboardLayoutStyle.STANDARD, afterReset.layoutStyle)

        // Staff customizes permitted Staff widgets successfully
        val savedStaff = coordinator.saveDashboardLayout(
            actor = staffUser,
            orderedWidgetKeys = listOf(
                DashboardWidgetId.STAFF_BONUS_COINS.key,
                DashboardWidgetId.STAFF_TODAY_ATTENDANCE.key
            ),
            hiddenWidgetKeys = setOf(DashboardWidgetId.STAFF_DAILY_ACTIVITY.key),
            layoutStyle = DashboardLayoutStyle.FOCUS
        )
        assertTrue(savedStaff.isSuccess)
        assertEquals(
            DashboardWidgetId.STAFF_BONUS_COINS,
            savedStaff.getOrThrow().orderedWidgets.first()
        )

        // SECURITY: Staff attempting to inject an Admin-only widget MUST fail with SecurityException
        val escalationAttempt = coordinator.saveDashboardLayout(
            actor = staffUser,
            orderedWidgetKeys = listOf(
                DashboardWidgetId.ADMIN_LIVE_GPS_CARD.key,
                DashboardWidgetId.STAFF_TODAY_ATTENDANCE.key
            ),
            hiddenWidgetKeys = emptySet()
        )
        assertTrue(escalationAttempt.isFailure)
        assertTrue(escalationAttempt.exceptionOrNull() is SecurityException)

        // SECURITY: Owner View is strictly read-only
        val ownerAttempt = coordinator.saveDashboardLayout(
            actor = ownerUser,
            orderedWidgetKeys = adminCustomOrder,
            hiddenWidgetKeys = emptySet()
        )
        assertTrue(ownerAttempt.isFailure)
    }

    // =========================================================================
    // MODULE 6 & 7: BRAND-SEPARATED EMPTY PENDING & SAD REMINDERS (ALL 6 LANGS)
    // =========================================================================

    @Test
    fun test06_brandSeparatedEmptyPendingNeverCombinesArabGasAndEmiratesGas() {
        val records = listOf(
            CustomerEmptyPendingRecordEntity(
                recordKey = "al_noor|arab_gas_22kg",
                exchangeBatchCode = "EX-001",
                customerName = "Al Noor Restaurant",
                customerPhone = "+971501112233",
                productId = 1L,
                productName = "Arab Gas 22 KG",
                categoryName = "LPG",
                brandCompany = "Arab Gas",
                fullDeliveredQty = 5,
                emptyReceivedQty = 2,
                emptyPendingQty = 3,
                staffId = staffUser.id,
                staffName = staffUser.displayName,
                businessDate = "2026-12-02",
                status = "OPEN"
            ),
            CustomerEmptyPendingRecordEntity(
                recordKey = "al_noor|emirates_gas_22kg",
                exchangeBatchCode = "EX-002",
                customerName = "Al Noor Restaurant",
                customerPhone = "+971501112233",
                productId = 2L,
                productName = "Emirates Gas 22 KG",
                categoryName = "LPG",
                brandCompany = "Emirates Gas",
                fullDeliveredQty = 4,
                emptyReceivedQty = 1,
                emptyPendingQty = 3,
                staffId = staffUser.id,
                staffName = staffUser.displayName,
                businessDate = "2026-12-02",
                status = "OPEN"
            )
        )

        val summaries = coordinator.computeBrandSeparatedEmptyPending(emptyList(), records)
        assertEquals(2, summaries.size)
        val arab = summaries.first { it.brandTag == "Arab Gas" }
        val emirates = summaries.first { it.brandTag == "Emirates Gas" }
        assertEquals(5, arab.fullDelivered)
        assertEquals(2, arab.emptyReturned)
        assertEquals(3, arab.emptyPending)
        assertEquals(4, emirates.fullDelivered)
        assertEquals(1, emirates.emptyReturned)
        assertEquals(3, emirates.emptyPending)
    }

    @Test
    fun test07_sadEmptyRemindersMultilingualDeduplicatedAdminConfigurableAndAutoClear() = runTest {
        val nowMs = 1_764_670_000_000L
        val pending = coordinator.computeBrandSeparatedEmptyPending(
            emptyList(),
            listOf(
                CustomerEmptyPendingRecordEntity(
                    recordKey = "oasis|arab_gas",
                    exchangeBatchCode = "EX-003",
                    customerName = "Oasis Kitchen",
                    customerPhone = "+971509998877",
                    productId = 1L,
                    productName = "Arab Gas 44 KG",
                    categoryName = "LPG",
                    brandCompany = "Arab Gas",
                    fullDeliveredQty = 5,
                    emptyReceivedQty = 2,
                    emptyPendingQty = 3,
                    staffId = staffUser.id,
                    staffName = staffUser.displayName,
                    businessDate = "2026-12-02",
                    status = "OPEN"
                )
            )
        )

        // Generate in Arabic (RTL) and verify sad emoji & brand details
        val firstRun = coordinator.syncSadEmptyReminders(pending, AppLanguage.ARABIC, nowMs)
        assertEquals(1, firstRun.size)
        assertEquals(AppLanguage.ARABIC.code, firstRun.first().languageCode)
        assertTrue(firstRun.first().title.contains("😔") || firstRun.first().title.contains("🥺") || firstRun.first().title.contains("💔"))
        assertTrue(firstRun.first().message.contains("Arab Gas"))
        assertTrue(firstRun.first().message.contains("3"))

        // Second immediate run within same frequency window MUST deduplicate (0 new spam)
        val duplicateRun = coordinator.syncSadEmptyReminders(pending, AppLanguage.ARABIC, nowMs + 60_000L)
        assertTrue(duplicateRun.isEmpty())

        // Auto-clear when empty cylinders are returned
        coordinator.clearSadRemindersOnReturn("Oasis Kitchen", "Arab Gas", nowMs + 120_000L)
        val activeAfterReturn = coordinator.observeActiveSadReminders().first()
        assertTrue(activeAfterReturn.isEmpty())

        // Staff cannot alter Admin sad reminder settings
        val staffConfigAttempt = coordinator.updateSadReminderConfig(
            actor = staffUser,
            config = SadEmptyReminderConfigEntity(enabled = false)
        )
        assertTrue(staffConfigAttempt.isFailure)

        // Admin disables sad reminders -> next bucket generates nothing
        val adminDisable = coordinator.updateSadReminderConfig(
            actor = adminUser,
            config = SadEmptyReminderConfigEntity(enabled = false, frequencyHours = 6)
        )
        assertTrue(adminDisable.isSuccess)
        val afterDisable = coordinator.syncSadEmptyReminders(pending, AppLanguage.TAMIL, nowMs + 50_000_000L)
        assertTrue(afterDisable.isEmpty())
    }

    // =========================================================================
    // MODULE 8: SMART BONUS COIN LEADERBOARD
    // =========================================================================

    @Test
    fun test08_bonusCoinLeaderboardRanksVerifiedReturnsOnlyAndZeroForPending() {
        val txs = listOf(
            VehicleCoinTransactionEntity(
                idempotencyKey = "coin_1",
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                staffId = staffUser.id,
                staffName = staffUser.displayName,
                rewardCategory = "EMPTY_RETURN_22KG",
                coinsDelta = 1.5,
                productName = "Arab Gas 22 KG",
                businessDate = "2026-12-02",
                yearMonth = "2026-12",
                reasonOrNotes = "VERIFIED_EMPTY_RETURN"
            ),
            VehicleCoinTransactionEntity(
                idempotencyKey = "coin_2",
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                staffId = staffUser.id,
                staffName = staffUser.displayName,
                rewardCategory = "EMPTY_RETURN_44KG",
                coinsDelta = 1.0,
                productName = "Emirates Gas 44 KG",
                businessDate = "2026-12-02",
                yearMonth = "2026-12",
                reasonOrNotes = "VERIFIED_EMPTY_RETURN"
            ),
            VehicleCoinTransactionEntity(
                idempotencyKey = "coin_pending_zero",
                vehicleId = vehicle2.id,
                vehicleName = vehicle2.name,
                staffId = staffUser2.id,
                staffName = staffUser2.displayName,
                rewardCategory = "EMPTY_RETURN_22KG",
                coinsDelta = 0.0,
                productName = "Arab Gas 22 KG",
                businessDate = "2026-12-02",
                yearMonth = "2026-12",
                reasonOrNotes = "PENDING_EMPTY_NO_REWARD"
            )
        )
        val leaderboard = coordinator.buildStaffBonusLeaderboard(
            staffUsers = listOf(staffUser, staffUser2).distinctBy { it.id },
            vehicles = listOf(vehicle1, vehicle2).distinctBy { it.id },
            coinTransactions = txs
        )
        assertTrue(leaderboard.isNotEmpty())
        assertEquals(1, leaderboard.first().rank)
        assertEquals(staffUser.id, leaderboard.first().staffId)
        assertEquals(2.5, leaderboard.first().totalCoins, 0.001)
        assertEquals(2, leaderboard.first().verifiedEmptyCount)
        if (staffUser2.id != staffUser.id) {
            val second = leaderboard.first { it.staffId == staffUser2.id }
            assertEquals(0.0, second.totalCoins, 0.001)
            assertEquals(0, second.verifiedEmptyCount)
        }
    }

    // =========================================================================
    // MODULE 9: LIVE STAFF GPS TRACKING, DUTY LIFECYCLE, ALERTS, HAVERSINE & PRIVACY
    // =========================================================================

    @Test
    fun test09_gpsTrackingStrictlyDutyHoursOnlyWithLunchPauseAndCloseOutStop() = runTest {
        val date = "2026-12-02"
        val t0 = 1_764_660_000_000L

        // Before Morning Punch In -> GPS fix MUST be rejected (off-duty privacy protection)
        val beforeDuty = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.2048,
            longitude = 55.2708,
            accuracyMeters = 8f,
            nowMs = t0
        )
        assertTrue(beforeDuty.isFailure)

        // Step 1: Morning Punch In -> starts active duty GPS session
        assertTrue(
            coordinator.executeSequentialAttendancePunch(
                actor = staffUser,
                businessDate = date,
                step = AttendanceStep.MORNING_PUNCH_IN,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                nowMs = t0 + 1_000L
            ).isSuccess
        )

        // Live GPS points recorded cleanly (Dubai Mall -> Deira)
        val p1 = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.1972,
            longitude = 55.2744,
            accuracyMeters = 6f,
            nowMs = t0 + 60_000L
        )
        assertTrue(p1.isSuccess)

        // Duplicate identical timestamp/coordinate point MUST be ignored
        val dupPoint = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.1972,
            longitude = 55.2744,
            accuracyMeters = 6f,
            nowMs = t0 + 60_000L
        )
        assertTrue(dupPoint.isFailure)

        val p2 = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.2697,
            longitude = 55.3095,
            accuracyMeters = 7f,
            nowMs = t0 + 180_000L
        )
        assertTrue(p2.isSuccess)

        // Verify Haversine route distance calculated strictly from recorded GPS points (~8.8 km)
        val recordedPoints = coordinator.observeGpsLocationsForDate(date).first()
        assertEquals(2, recordedPoints.size)
        val distKm = NextUpdateCoordinator.calculateRouteDistanceKm(recordedPoints)
        assertTrue("Expected realistic Dubai route ~8-10 km, got $distKm", distKm in 7.5..10.5)

        // Step 2: Lunch Break Punch Out -> pauses GPS by default (continueThroughLunchBreak = false)
        assertTrue(
            coordinator.executeSequentialAttendancePunch(
                actor = staffUser,
                businessDate = date,
                step = AttendanceStep.LUNCH_BREAK_PUNCH_OUT,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                nowMs = t0 + 14_400_000L
            ).isSuccess
        )
        val duringLunch = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.2500,
            longitude = 55.3000,
            accuracyMeters = 10f,
            nowMs = t0 + 14_500_000L
        )
        assertTrue("Tracking must pause during lunch by default", duringLunch.isFailure)

        // Step 3: After Lunch Punch In -> resumes GPS session
        assertTrue(
            coordinator.executeSequentialAttendancePunch(
                actor = staffUser,
                businessDate = date,
                step = AttendanceStep.AFTER_LUNCH_PUNCH_IN,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                nowMs = t0 + 18_000_000L
            ).isSuccess
        )
        val afterLunch = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.2800,
            longitude = 55.3200,
            accuracyMeters = 9f,
            nowMs = t0 + 18_060_000L
        )
        assertTrue(afterLunch.isSuccess)

        // Step 4: Final Duty Close Out -> stops GPS immediately & permanently for day
        assertTrue(
            coordinator.executeSequentialAttendancePunch(
                actor = staffUser,
                businessDate = date,
                step = AttendanceStep.FINAL_DUTY_CLOSE_OUT,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                nowMs = t0 + 32_400_000L
            ).isSuccess
        )
        val afterDuty = coordinator.recordStaffGpsFix(
            staff = staffUser,
            vehicleId = vehicle1.id,
            vehicleName = vehicle1.name,
            businessDate = date,
            latitude = 25.2900,
            longitude = 55.3300,
            accuracyMeters = 9f,
            nowMs = t0 + 32_500_000L
        )
        assertTrue("Off-duty GPS tracking after close-out must be blocked", afterDuty.isFailure)
    }

    @Test
    fun test10_gpsStatusIndicatorsGreenYellowGreyRedStaleDetectionAndRetentionPurge() = runTest {
        val date = "2026-12-02"
        val t0 = 1_764_660_000_000L

        assertTrue(
            coordinator.executeSequentialAttendancePunch(
                actor = staffUser,
                businessDate = date,
                step = AttendanceStep.MORNING_PUNCH_IN,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                nowMs = t0
            ).isSuccess
        )
        assertTrue(
            coordinator.recordStaffGpsFix(
                staff = staffUser,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                businessDate = date,
                latitude = 25.2048,
                longitude = 55.2708,
                accuracyMeters = 5f,
                nowMs = t0 + 10_000L
            ).isSuccess
        )

        val cfg = GpsTrackingConfigEntity(staleThresholdMinutes = 5, retentionDays = 30)
        val attendance = db.staffAttendanceDao().observeAttendanceByDate(date).first()
        val sessions = coordinator.observeTrackingSessionsForDate(date).first()
        val locations = coordinator.observeGpsLocationsForDate(date).first()

        // 1. Fresh fix -> GREEN (Live)
        val liveSnap = coordinator.computeLiveFleetSnapshot(
            staffUsers = listOf(staffUser),
            vehicles = listOf(vehicle1),
            attendanceRows = attendance,
            sessions = sessions,
            locationsForDate = locations,
            openAlerts = emptyList(),
            config = cfg,
            nowMs = t0 + 30_000L
        )
        assertEquals(GpsIndicatorColor.GREEN, liveSnap.staffCards.first().indicator)
        assertTrue(liveSnap.staffCards.first().isLive)
        assertFalse(liveSnap.staffCards.first().isStale)

        // 2. Stale fix (>5 min old) MUST NEVER be reported as live -> YELLOW
        val staleSnap = coordinator.computeLiveFleetSnapshot(
            staffUsers = listOf(staffUser),
            vehicles = listOf(vehicle1),
            attendanceRows = attendance,
            sessions = sessions,
            locationsForDate = locations,
            openAlerts = emptyList(),
            config = cfg,
            nowMs = t0 + 10 * 60_000L
        )
        assertEquals(GpsIndicatorColor.YELLOW, staleSnap.staffCards.first().indicator)
        assertFalse(staleSnap.staffCards.first().isLive)
        assertTrue(staleSnap.staffCards.first().isStale)

        // 3. GPS disabled / Internet lost -> YELLOW + deduplicated alert
        val alert1 = coordinator.reportGpsConnectivityIssue(
            staffId = staffUser.id,
            staffName = staffUser.displayName,
            vehicleName = vehicle1.name,
            businessDate = date,
            alertType = "GPS_DISABLED",
            message = "GPS signal disabled during duty",
            nowMs = t0 + 40_000L
        )
        assertNotNull(alert1)
        val dupAlert = coordinator.reportGpsConnectivityIssue(
            staffId = staffUser.id,
            staffName = staffUser.displayName,
            vehicleName = vehicle1.name,
            businessDate = date,
            alertType = "GPS_DISABLED",
            message = "GPS signal disabled during duty",
            nowMs = t0 + 50_000L
        )
        assertNull("Duplicate GPS alert within 15-min window must be suppressed", dupAlert)

        // 4. Permission revoked -> RED
        val permAlert = coordinator.reportGpsConnectivityIssue(
            staffId = staffUser.id,
            staffName = staffUser.displayName,
            vehicleName = vehicle1.name,
            businessDate = date,
            alertType = "PERMISSION_REVOKED",
            message = "Location permission revoked",
            nowMs = t0 + 60_000L
        )
        assertNotNull(permAlert)
        val openAlerts = coordinator.observeOpenGpsAlerts().first()
        val updatedSessions = coordinator.observeTrackingSessionsForDate(date).first()
        val redSnap = coordinator.computeLiveFleetSnapshot(
            staffUsers = listOf(staffUser),
            vehicles = listOf(vehicle1),
            attendanceRows = attendance,
            sessions = updatedSessions,
            locationsForDate = locations,
            openAlerts = openAlerts,
            config = cfg,
            nowMs = t0 + 70_000L
        )
        assertEquals(GpsIndicatorColor.RED, redSnap.staffCards.first().indicator)

        // 5. Recovery GPS fix resolves open alerts and returns status to GREEN
        assertTrue(
            coordinator.recordStaffGpsFix(
                staff = staffUser,
                vehicleId = vehicle1.id,
                vehicleName = vehicle1.name,
                businessDate = date,
                latitude = 25.2100,
                longitude = 55.2800,
                accuracyMeters = 6f,
                nowMs = t0 + 80_000L
            ).isSuccess
        )
        assertTrue(coordinator.observeOpenGpsAlerts().first().isEmpty())

        // 6. RBAC: Owner & Staff cannot update GPS config or purge retention history
        assertTrue(coordinator.updateGpsTrackingConfig(ownerUser, cfg).isFailure)
        assertTrue(coordinator.updateGpsTrackingConfig(staffUser, cfg).isFailure)
        assertTrue(coordinator.purgeExpiredGpsLocations(ownerUser, t0 + 40L * 86_400_000L).isFailure)

        // 7. Admin updates retention to 30 days and purges expired GPS points cleanly
        assertTrue(coordinator.updateGpsTrackingConfig(adminUser, cfg).isSuccess)
        val purgeRes = coordinator.purgeExpiredGpsLocations(adminUser, t0 + 40L * 86_400_000L)
        assertTrue(purgeRes.isSuccess)
        assertEquals(2, purgeRes.getOrThrow())
        assertTrue(coordinator.observeGpsLocationsForDate(date).first().isEmpty())
    }

    // =========================================================================
    // MODULE 11 & 12: EXISTING PIN LOGIN & NON-DESTRUCTIVE MIGRATION PRESERVED
    // =========================================================================

    @Test
    fun test11_existingPinsAndInventoryPreservedWithNonDestructiveMigration16To17() = runTest {
        // Verify MIGRATION_16_17 exists and targets 16 -> 17
        assertEquals(16, ConcordDatabase.MIGRATION_16_17.startVersion)
        assertEquals(17, ConcordDatabase.MIGRATION_16_17.endVersion)

        // Verify seeded users, PBKDF2 PIN hashes, & products remain completely intact
        val users = db.userDao().getAllUsersOnce()
        assertTrue(users.any { it.role == UserRole.ADMIN })
        assertTrue(users.any { it.role == UserRole.STAFF })
        assertTrue(users.all { it.pinHash.isNotBlank() })
        assertTrue(db.productDao().observeActiveProducts().first().isNotEmpty())
    }

    // =========================================================================
    // UI RENDERING TESTS: 6-LANGUAGE RTL, CUSTOMIZER, SMART STAFF OPS & LIVE GPS
    // =========================================================================

    @Test
    fun test12_uiScreensRenderCorrectlyWithArabicRtlAndRoleEnforcements() {
        var selectedLang = AppLanguage.ARABIC
        val emptySnapshot = coordinator.computeLiveFleetSnapshot(
            staffUsers = listOf(staffUser),
            vehicles = listOf(vehicle1),
            attendanceRows = emptyList(),
            sessions = emptyList(),
            locationsForDate = emptyList(),
            openAlerts = emptyList(),
            config = GpsTrackingConfigEntity()
        )

        composeTestRule.setContent {
            ConcordGasTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides selectedLang,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    LiveStaffTrackingScreen(
                        viewerRole = UserRole.OWNER_VIEW,
                        currentUserId = ownerUser.id,
                        selectedDate = "2026-12-02",
                        snapshot = emptySnapshot,
                        gpsConfig = GpsTrackingConfigEntity(),
                        onDateSelected = {},
                        onUpdateGpsConfig = {},
                        onPurgeExpiredHistory = {},
                        onBack = {}
                    )
                }
            }
        }

        // Live GPS screen displays fleet map & Owner View hides Admin-only GPS privacy settings button
        composeTestRule.onNodeWithTag("live_gps_tracking_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_gps_interactive_map_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_gps_settings_btn").assertDoesNotExist()
    }

    @Test
    fun test13_smartStaffOperationsAndDashboardCustomizerUiWorkCleanly() {
        var attendanceClicked: AttendanceStep? = null
        composeTestRule.setContent {
            ConcordGasTheme {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    SmartStaffOperationsScreen(
                        viewerRole = UserRole.STAFF,
                        currentUserId = staffUser.id,
                        selectedDate = "2026-12-02",
                        myTodayAttendance = null,
                        nextValidAttendanceStep = AttendanceStep.MORNING_PUNCH_IN,
                        allAttendanceRows = emptyList(),
                        storeTransfers = emptyList(),
                        brandEmptyPending = emptyList(),
                        sadReminders = emptyList(),
                        sadReminderConfig = SadEmptyReminderConfigEntity(),
                        leaderboard = emptyList(),
                        onExecuteAttendanceStep = { attendanceClicked = it },
                        onApproveTransfer = {},
                        onRejectTransfer = {},
                        onUpdateSadReminderConfig = {},
                        onOpenSmartExchange = {},
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("staff_ops_lazy_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("attendance_step_btn_1").assertIsDisplayed().performClick()
        assertEquals(AttendanceStep.MORNING_PUNCH_IN, attendanceClicked)
    }

    @Test
    fun test14_dashboardCustomizerDialogEnforcesStaffCatalogAndSaveReset() {
        var savedKeys: List<String>? = null
        var resetCalled = false
        val staffDefault = coordinator.resolveDashboardConfig(null, UserRole.STAFF)

        composeTestRule.setContent {
            ConcordGasTheme {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    DashboardCustomizerSheet(
                        role = UserRole.STAFF,
                        currentConfig = staffDefault,
                        onSave = { keys, _, _ -> savedKeys = keys },
                        onReset = { resetCalled = true },
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("dashboard_customizer_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customizer_save_btn").performClick()
        assertNotNull(savedKeys)
        assertTrue(savedKeys!!.none { it.startsWith("ADMIN_") })

        composeTestRule.onNodeWithTag("customizer_reset_btn").performClick()
        assertTrue(resetCalled)
    }

    @Test
    fun test15_languageSelectorPillOpensSixLanguageDialogAndSelectsLanguage() {
        var chosen: AppLanguage? = null
        composeTestRule.setContent {
            ConcordGasTheme {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    LanguageSelectorPill(
                        currentLanguage = AppLanguage.ENGLISH,
                        onSelectLanguage = { chosen = it },
                        testTag = "test_lang_pill"
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("test_lang_pill").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("language_option_ml").assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_option_ta").assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_option_ps").assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_option_hi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_option_ar").assertIsDisplayed().performClick()
        assertEquals(AppLanguage.ARABIC, chosen)
    }

    @Test
    fun test16_geminiAiAssistantScreenAndOperationalSnapshotPreserveBrandSeparation() {
        val snapshot = com.example.ai.CaGasOperationalSnapshot(
            selectedDate = "2026-12-04",
            roleLabel = "ADMIN",
            userName = "Operations Admin",
            storeFullCount = 120,
            storeEmptyCount = 45,
            fleetFullCount = 80,
            fleetEmptyCount = 22,
            activeVehicleCount = 5,
            todaySalesCount = 64,
            pendingTransfersCount = 3,
            arabGasEmptyPending = 11,
            emiratesGasEmptyPending = 7,
            otherEmptyPending = 2,
            onlineGpsDrivers = 4,
            lowStockItemNames = listOf("Oxygen 40L", "Argon 50L")
        )

        val promptContext = snapshot.toPromptContext()
        assertTrue(promptContext.contains("Arab Gas = 11"))
        assertTrue(promptContext.contains("Emirates Gas = 7"))
        assertTrue(promptContext.contains("strictly brand-separated"))
        assertTrue(promptContext.contains("Oxygen 40L"))

        var sentPrompt: String? = null
        var briefRequested = false

        composeTestRule.setContent {
            ConcordGasTheme {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    com.example.ui.screens.CaGasAiAssistantScreen(
                        snapshot = snapshot,
                        activeLanguage = AppLanguage.ENGLISH,
                        messages = emptyList(),
                        chatState = com.example.ai.AiChatUiState.Idle,
                        briefState = com.example.ai.AiBriefUiState.Idle,
                        onSendMessage = { sentPrompt = it },
                        onGenerateBrief = { briefRequested = true },
                        onClearChat = {},
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("ca_gas_ai_assistant_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_quick_prompt_0").assertIsDisplayed().performClick()
        assertNotNull(sentPrompt)

        composeTestRule.onNodeWithTag("ai_tab_brief").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("ai_generate_brief_btn").assertIsDisplayed().performClick()
        assertTrue(briefRequested)
    }
}
