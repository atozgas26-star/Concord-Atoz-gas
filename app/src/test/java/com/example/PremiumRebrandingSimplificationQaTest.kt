package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiBriefUiState
import com.example.ai.AiChatUiState
import com.example.ai.CaGasOperationalSnapshot
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.NotificationPreferences
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.first
import com.example.notifications.OperationsQuickNotificationManager
import com.example.ui.components.NotificationPreferencesPanel
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CaGasAiAssistantScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MidnightNavyBrand
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PremiumRebrandingSimplificationQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun officialCorporatePalette_andBrandStrings_matchBrandSpecification() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("C&A GAS", context.getString(R.string.app_name))
        assertEquals("SMART GAS MANAGEMENT", context.getString(R.string.brand_tagline))
        assertEquals(
            "Premium Business. Simple Operations.",
            context.getString(R.string.brand_secondary_message)
        )

        assertEquals(0xFF12345BUL, MidnightNavyBrand.value shr 32)
        assertEquals(0xFF2374D8UL, RoyalBluePrimary.value shr 32)
        assertEquals(0xFF398BFFUL, ElectricBlueBright.value shr 32)
        assertEquals(0xFFE97826UL, MetallicOrange.value shr 32)
        assertEquals(0xFFF1F4F8UL, PlatinumWhiteBg.value shr 32)
        assertEquals(0xFFFFFFFFUL, PureWhite.value shr 32)
        assertEquals(0xFF172B45UL, DeepNavyText.value shr 32)
    }

    @Test
    fun quickNotificationActions_enforceStrictRolePermissions_forAllFourRoles() {
        val adminActions = OperationsQuickNotificationManager.authorizedActionsForRole(UserRole.ADMIN)
        assertEquals(
            listOf(
                OperationsQuickNotificationManager.ACTION_SCAN_QR,
                OperationsQuickNotificationManager.ACTION_STOCK_IN,
                OperationsQuickNotificationManager.ACTION_STOCK_OUT
            ),
            adminActions.map { it.actionId }
        )

        val staffActions = OperationsQuickNotificationManager.authorizedActionsForRole(UserRole.STAFF)
        assertEquals(
            listOf(
                OperationsQuickNotificationManager.ACTION_SCAN_QR,
                OperationsQuickNotificationManager.ACTION_START_DUTY,
                OperationsQuickNotificationManager.ACTION_STOCK_OUT
            ),
            staffActions.map { it.actionId }
        )

        // Supervisor with ONLY VIEW_REPORTS gets Scan QR + Reports, NEVER Stock In
        val restrictedSupActions = OperationsQuickNotificationManager.authorizedActionsForRole(
            role = UserRole.SUPERVISOR,
            supervisorPermissions = setOf(SupervisorPermission.VIEW_REPORTS)
        )
        assertTrue(restrictedSupActions.any { it.actionId == OperationsQuickNotificationManager.ACTION_OPEN_REPORTS })
        assertFalse(restrictedSupActions.any { it.actionId == OperationsQuickNotificationManager.ACTION_STOCK_IN })

        // Owner View is strictly read-only: NEVER exposes Stock In, Stock Out, or Scan QR mutation
        val ownerActions = OperationsQuickNotificationManager.authorizedActionsForRole(UserRole.OWNER_VIEW)
        assertEquals(
            listOf(OperationsQuickNotificationManager.ACTION_OPEN_REPORTS),
            ownerActions.map { it.actionId }
        )
    }

    @Test
    fun notificationDeduplication_suppressesDuplicateAlertsWithinFiveMinutes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = InventoryRepository(db)
            val first = repo.createAppNotification(
                AppNotificationEntity(
                    remoteId = "notif_low_1",
                    targetScope = "ADMIN_OWNER",
                    category = "LOW_STOCK",
                    title = "Low Stock Alert",
                    message = "Arab Gas 11 KG fell below 5 cylinders"
                )
            )
            val duplicate = repo.createAppNotification(
                AppNotificationEntity(
                    remoteId = "notif_low_2",
                    targetScope = "ADMIN_OWNER",
                    category = "LOW_STOCK",
                    title = "Low Stock Alert",
                    message = "Arab Gas 11 KG fell below 5 cylinders"
                )
            )
            assertEquals("Duplicate alert should return existing notification id", first.id, duplicate.id)
            assertEquals(
                "Database should contain only 1 deduplicated notification",
                1,
                db.appNotificationDao().observeAll().first().size
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun adminDashboard_expandCollapseRemembersLastSection_andShowsProminentQrHero() {
        var savedSection = ""
        var qrLaunched = false
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = "Admin Master",
                    selectedDate = "2026-12-05",
                    summary = null,
                    isReadOnly = false,
                    viewerRole = UserRole.ADMIN,
                    pendingCloudSyncCount = 0,
                    isCloudSynced = true,
                    lastExpandedSectionKey = "",
                    onSaveExpandedSectionKey = { savedSection = it },
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenQrScanFolder = { qrLaunched = true },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Tap prominent QR Scanner Hero CTA
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_open_qr_scan_folder"))
        composeRule.onNodeWithTag("admin_qr_hero_card").assertExists()
        composeRule.onNodeWithTag("admin_qr_hero_scan_now_button").performClick()
        assertTrue("Prominent QR Hero SCAN NOW should launch QR scanner", qrLaunched)

        // Expand Inventory Management section and confirm last-expanded section callback fires
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_expandable_directory"))
        composeRule.onNodeWithTag("expand_inventory_management_header").performClick()
        composeRule.waitForIdle()
        assertEquals("sec_inventory", savedSection)

        // Clicking again collapses and clears persisted section key
        composeRule.onNodeWithTag("expand_inventory_management_header").performClick()
        composeRule.waitForIdle()
        assertEquals("", savedSection)
    }

    @Test
    fun staffDashboard_displaysProminentQrHero_andSimplifiedQuickOperations() {
        var qrOpened = false
        val staffUser = UserAccountEntity(
            id = 21L,
            username = "staff_ali",
            displayName = "Ali",
            role = UserRole.STAFF
        )
        val vehicle = VehicleEntity(id = 3L, name = "Vehicle 03", staffUserId = 21L)
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staffUser,
                    assignedVehicle = vehicle,
                    selectedDate = "2026-12-05",
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onOpenQrScanFolder = { qrOpened = true },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_qr_hero_scan_now_button"))
        composeRule.onNodeWithTag("staff_qr_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_qr_hero_scan_now_button").performClick()
        assertTrue("Staff QR Hero SCAN NOW should open QR scanner", qrOpened)

        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_simplified_quick_actions"))
        composeRule.onNodeWithTag("staff_quick_receive_full").assertExists()
        composeRule.onNodeWithTag("staff_quick_customer_sale").assertExists()
        composeRule.onNodeWithTag("staff_quick_cylinder_exchange").assertExists()
        composeRule.onNodeWithTag("staff_quick_empty_return").assertExists()
        composeRule.onNodeWithTag("staff_quick_my_transactions").assertExists()
        composeRule.onNodeWithTag("staff_quick_my_vehicle_stock").assertExists()
    }

    @Test
    fun aiAssistant_showsAllSixAdvisoryPrompts() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                CaGasAiAssistantScreen(
                    snapshot = CaGasOperationalSnapshot(
                        selectedDate = "2026-12-05",
                        roleLabel = "ADMIN",
                        userName = "Admin",
                        storeFullCount = 45,
                        storeEmptyCount = 22,
                        fleetFullCount = 18,
                        fleetEmptyCount = 9,
                        activeVehicleCount = 4,
                        todaySalesCount = 12,
                        pendingTransfersCount = 1,
                        arabGasEmptyPending = 3,
                        emiratesGasEmptyPending = 2,
                        otherEmptyPending = 0,
                        onlineGpsDrivers = 3,
                        lowStockItemNames = listOf("Oxygen 40L")
                    ),
                    activeLanguage = AppLanguage.ENGLISH,
                    messages = emptyList(),
                    chatState = AiChatUiState.Idle,
                    briefState = AiBriefUiState.Idle,
                    onSendMessage = {},
                    onGenerateBrief = {},
                    onClearChat = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        for (i in 0 until 6) {
            composeRule.onNodeWithTag("ai_quick_prompt_$i").assertExists()
        }
        composeRule.onNodeWithText("AI Business Assistant").assertIsDisplayed()
    }

    @Test
    fun notificationPreferencesPanel_togglesQuickNotificationActionsCleanly() {
        var latestPrefs = NotificationPreferences()
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NotificationPreferencesPanel(
                        preferences = latestPrefs,
                        onPreferencesChange = { latestPrefs = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notification_preferences_panel").assertExists()
        composeRule.onNodeWithTag("notif_pref_quick_actions").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("Enabling Quick Notification Actions should update preference", latestPrefs.quickActionsNotificationEnabled)
    }
}
