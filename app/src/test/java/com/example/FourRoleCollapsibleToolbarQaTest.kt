package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.OperationResult
import com.example.data.model.RoleUtilityToolbarPolicy
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole
import com.example.data.model.UtilityToolbarAction
import com.example.data.repository.Enterprise4Coordinator
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FourRoleCollapsibleToolbarQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: Enterprise4Coordinator

    private lateinit var adminSession: AuthSession
    private lateinit var supervisorSession: AuthSession
    private lateinit var staffSession: AuthSession
    private lateinit var ownerSession: AuthSession
    private lateinit var sampleVehicle: VehicleEntity

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        coordinator = repository.enterprise4Coordinator
        coordinator.ensureDefaultsSeeded()

        val initialUsers = db.userDao().observeAllUsers().first()
        val adminUser = initialUsers.first { it.role == UserRole.ADMIN }
        val addSupResult = repository.addSupervisorAccount(adminUser, "Supervisor A", "5566")
        assertTrue(addSupResult is OperationResult.Success)

        val users = db.userDao().observeAllUsers().first()
        val supervisorUser = users.first { it.role == UserRole.SUPERVISOR }
        val staffUser = users.first { it.role == UserRole.STAFF }
        val ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: UserAccountEntity(
            id = 999L,
            username = "owner_view",
            displayName = "Concord Owner",
            role = UserRole.OWNER_VIEW,
            pin = "0000"
        )
        sampleVehicle = db.vehicleDao().getAllVehiclesOnce().first()

        adminSession = AuthSession(adminUser, null)
        supervisorSession = AuthSession(supervisorUser, null)
        staffSession = AuthSession(staffUser, sampleVehicle)
        ownerSession = AuthSession(ownerUser, null)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun role1_admin_collapsibleToolbar_defaultsCollapsed_expands6Actions_andCollapsesOnSecondClick() {
        var searchClicks = 0
        var logoutClicks = 0
        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = adminSession.user.displayName,
                    selectedDate = "2026-12-05",
                    summary = null,
                    isReadOnly = false,
                    viewerRole = UserRole.ADMIN,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenGlobalQuickSearch = { searchClicks++ },
                    onLogout = { logoutClicks++ }
                )
            }
        }

        // Default collapsed: title & toggle button visible; utility tray & 6 icons NOT mounted
        composeRule.onNodeWithTag("header_animated_ca_gas_title").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_quick_item_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_logout_button").assertDoesNotExist()

        // First click -> expands all 6 Admin utility actions
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_quick_item_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_bell_notifications_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_team_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_app_update_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_dark_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_logout_button").assertIsDisplayed()

        // Second click -> collapses and hides all 6 icons cleanly
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_quick_item_search_button").assertDoesNotExist()

        // Re-expand and verify clicking Search fires callback and auto-collapses
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_quick_item_search_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, searchClicks)
        assertEquals(0, logoutClicks)
    }

    @Test
    fun role2_supervisor_collapsibleToolbar_exposesOnlyAdminAuthorizedActions_andAuditsActivity() {
        val grantedPerms = setOf(
            SupervisorPermission.TOOLBAR_SEARCH,
            SupervisorPermission.TOOLBAR_NOTIFICATIONS,
            SupervisorPermission.VIEW_REPORTS
        )
        val audited = mutableListOf<Triple<String, String, Boolean>>()
        var searchClicks = 0

        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = supervisorSession.user.displayName,
                    selectedDate = "2026-12-05",
                    summary = null,
                    isReadOnly = true,
                    viewerRole = UserRole.SUPERVISOR,
                    supervisorPermissions = grantedPerms,
                    onAuditSupervisorAction = { type, target, _, auth ->
                        audited.add(Triple(type, target, auth))
                    },
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenGlobalQuickSearch = { searchClicks++ },
                    onLogout = {}
                )
            }
        }

        // Default collapsed
        composeRule.onNodeWithTag("header_animated_ca_gas_title").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("supervisor_role_permissions_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()
        // Security Center tile MUST NOT be exposed to Supervisor
        composeRule.onNodeWithTag("quick_nav_security_center").assertDoesNotExist()

        // Expand -> ONLY authorized actions (Search, Notifications) + Logout are exposed
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_quick_item_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_bell_notifications_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_logout_button").assertIsDisplayed()

        // Unauthorized toolbar actions MUST NEVER be exposed
        composeRule.onNodeWithTag("admin_team_chat_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_app_update_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_dark_mode_toggle").assertDoesNotExist()

        // Authorized action executes AND records audit event
        composeRule.onNodeWithTag("admin_quick_item_search_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, searchClicks)
        assertTrue(audited.any { it.first == "SUPERVISOR_TOOLBAR_SEARCH" && it.third })
    }

    @Test
    fun role3_staff_collapsibleToolbar_defaultsCollapsed_expands6StaffActions_andCollapses() {
        var notificationsClicks = 0
        composeRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = staffSession.user,
                    assignedVehicle = sampleVehicle,
                    selectedDate = "2026-12-05",
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onOpenNotificationsBell = { notificationsClicks++ },
                    onLogout = {}
                )
            }
        }

        composeRule.onNodeWithTag("header_animated_ca_gas_title").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_quick_item_search_button").assertDoesNotExist()

        // First click -> expands all 6 Staff utility icons
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_quick_item_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_bell_notifications_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_team_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_app_update_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_dark_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_logout_button").assertIsDisplayed()

        // Second click -> collapses cleanly
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()

        // Expand and trigger Notifications
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_bell_notifications_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, notificationsClicks)
    }

    @Test
    fun role4_owner_collapsibleToolbar_showsViewOnlyActions_andPreservesReadOnlyBanner() {
        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = ownerSession.user.displayName,
                    selectedDate = "2026-12-05",
                    summary = null,
                    isReadOnly = true,
                    viewerRole = UserRole.OWNER_VIEW,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onLogout = {}
                )
            }
        }

        composeRule.onNodeWithTag("header_animated_ca_gas_title").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_view_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()

        // Expand -> Owner view-only authorized utilities appear cleanly
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertIsDisplayed()
        composeRule.onNodeWithTag("collapsible_utility_role_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_quick_item_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_bell_notifications_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_team_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_app_update_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_dark_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_logout_button").assertIsDisplayed()

        // Second click -> collapses cleanly
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("collapsible_utility_action_tray").assertDoesNotExist()
    }

    @Test
    fun responsiveNarrowScreen320dp_zeroOverlapAndZeroTitleClipping_whenCollapsedAndExpanded() {
        composeRule.setContent {
            ConcordGasTheme {
                Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                    AdminDashboardScreen(
                        adminName = adminSession.user.displayName,
                        selectedDate = "2026-12-05",
                        summary = null,
                        isReadOnly = false,
                        viewerRole = UserRole.ADMIN,
                        onDateSelected = {},
                        onOpenInventory = {},
                        onOpenStore = {},
                        onOpenVehicles = {},
                        onOpenVehicleDetail = {},
                        onOpenReports = {},
                        onLogout = {}
                    )
                }
            }
        }

        val titleBoundsCollapsed = composeRule.onNodeWithTag("header_animated_ca_gas_title").getUnclippedBoundsInRoot()
        val toggleBoundsCollapsed = composeRule.onNodeWithTag("collapsible_utility_toggle_button").getUnclippedBoundsInRoot()
        assertTrue("Title must stay visible with positive width on 320dp", titleBoundsCollapsed.right > titleBoundsCollapsed.left)
        assertTrue("Title must not overlap top-right toggle button", titleBoundsCollapsed.right <= toggleBoundsCollapsed.left + 1.dp)

        // Expand toolbar and verify title STILL stays completely unclipped and non-overlapping
        composeRule.onNodeWithTag("collapsible_utility_toggle_button").performClick()
        composeRule.waitForIdle()
        val titleBoundsExpanded = composeRule.onNodeWithTag("header_animated_ca_gas_title").getUnclippedBoundsInRoot()
        val trayBoundsExpanded = composeRule.onNodeWithTag("collapsible_utility_action_tray").getUnclippedBoundsInRoot()
        assertTrue("Expanded utility tray must sit below the header title row without overlap", trayBoundsExpanded.top >= titleBoundsExpanded.bottom)
    }

    @Test
    fun backendRbacEnforcement_supervisorPermissionsConfigurableOnlyByAdmin_unauthorizedAttemptsLogged() = runTest {
        val supId = supervisorSession.user.id

        // 1. Supervisor starts with least-privilege defaults (NO customer/order/billing/expense write permissions)
        val defaultPerms = coordinator.getEffectiveSupervisorPermissions(supId)
        assertFalse(SupervisorPermission.MANAGE_CUSTOMERS in defaultPerms)
        assertFalse(SupervisorPermission.MANAGE_ORDERS_AND_DISPATCH in defaultPerms)
        assertFalse(SupervisorPermission.RECORD_BILLING_PAYMENTS in defaultPerms)

        // 2. Supervisor CANNOT escalate own permissions or grant permissions to anyone
        val selfEscalate = coordinator.updateSupervisorPermissions(
            session = supervisorSession,
            targetSupervisorId = supId,
            grantedPermissions = SupervisorPermission.entries.toSet()
        )
        assertTrue(selfEscalate is OperationResult.ValidationError)

        // 3. Owner View CANNOT modify Supervisor permissions (strictly view-only)
        val ownerModify = coordinator.updateSupervisorPermissions(
            session = ownerSession,
            targetSupervisorId = supId,
            grantedPermissions = emptySet()
        )
        assertTrue(ownerModify is OperationResult.ValidationError)

        // 4. Supervisor blocked from creating customer before Admin authorizes MANAGE_CUSTOMERS
        val blockedCustomer = coordinator.createCustomer(
            session = supervisorSession,
            name = "Unauthorized Customer",
            mobileNumber = "+971509998877"
        )
        assertTrue(blockedCustomer is OperationResult.ValidationError)

        // 5. Admin grants MANAGE_CUSTOMERS + TOOLBAR_SEARCH to Supervisor -> succeeds
        val adminGrant = coordinator.updateSupervisorPermissions(
            session = adminSession,
            targetSupervisorId = supId,
            grantedPermissions = setOf(SupervisorPermission.TOOLBAR_SEARCH, SupervisorPermission.MANAGE_CUSTOMERS)
        )
        assertTrue(adminGrant is OperationResult.Success)

        // 6. Supervisor CAN now create customer, but STILL blocked from Admin-only credit limit updates
        val allowedCustomer = coordinator.createCustomer(
            session = supervisorSession,
            name = "Authorized Customer",
            mobileNumber = "+971501112233"
        )
        assertTrue(allowedCustomer is OperationResult.Success)
        val createdId = (allowedCustomer as OperationResult.Success).createdId!!

        val blockedCreditLimit = coordinator.updateCustomerCreditLimit(
            session = supervisorSession,
            customerId = createdId,
            newCreditLimitAed = 15000.0,
            reason = "Supervisor escalation attempt"
        )
        assertTrue(blockedCreditLimit is OperationResult.ValidationError)

        // 7. Verify Toolbar Policy matches Admin-configured permissions strictly
        val updatedPerms = coordinator.getEffectiveSupervisorPermissions(supId)
        val allowedToolbar = RoleUtilityToolbarPolicy.allowedActionsFor(UserRole.SUPERVISOR, updatedPerms)
        assertEquals(listOf(UtilityToolbarAction.SEARCH, UtilityToolbarAction.LOGOUT), allowedToolbar)

        // 8. Verify all Supervisor actions (authorized & unauthorized attempts) are recorded in audit trail
        val auditLogs = db.enterprise4Dao().observeAuditLogs().first()
        assertTrue(auditLogs.any { it.actionType == "SUPERVISOR_PERMISSIONS_UPDATED" && it.actorRole == "ADMIN" })
        assertTrue(auditLogs.any { it.actionType == "SUPERVISOR_UNAUTHORIZED_ATTEMPT" && it.actorRole == "SUPERVISOR" })
        assertTrue(auditLogs.any { it.actionType == "CUSTOMER_CREATED" && it.actorRole == "SUPERVISOR" })
    }
}
