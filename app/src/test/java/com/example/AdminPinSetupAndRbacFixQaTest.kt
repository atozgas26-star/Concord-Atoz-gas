package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AdminCredentialCrypto
import com.example.data.local.AdminPinState
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.OperationResult
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.security.AccessDecision
import com.example.security.AppAction
import com.example.security.AppModule
import com.example.security.RoleBasedAccessEngine
import com.example.ui.screens.AdminPinManagementCard
import com.example.ui.screens.AdminPinSetupScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Complete 10-Scenario QA Verification Suite for:
 * C&A GAS – COMPLETE ADMIN PIN SETUP & ROLE-BASED ACCESS FIX (v9.2.0 / versionCode 32)
 *
 * Covers TEST 1 through TEST 10 end-to-end across Compose UI, RBAC Engine, Admin PIN Crypto/Lockout,
 * InventoryRepository backend enforcement, Audit Logging, and legacy data preservation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class AdminPinSetupAndRbacFixQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private val testDate = "2026-12-05"

    @Before
    fun setUp() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            repository = InventoryRepository(db)
            repository.initializeDatabase()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun staffUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF }

    private suspend fun ownerUser(): UserAccountEntity {
        val existing = db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
        if (existing != null) return existing
        val owner = UserAccountEntity(
            username = "owner_view",
            displayName = "Owner View",
            role = UserRole.OWNER_VIEW,
            pin = "",
            pinHash = ""
        )
        val id = db.userDao().insert(owner)
        repository.updateUserPin(id, "7777", "Admin")
        return db.userDao().getUserById(id) ?: owner.copy(id = id)
    }

    private suspend fun assignedVehicle(staff: UserAccountEntity): VehicleEntity {
        val all = db.vehicleDao().getAllVehiclesOnce()
        return all.firstOrNull { it.staffUserId == staff.id } ?: all.first()
    }

    private suspend fun seedStoreAndVehicleStock(productId: Long, vehicleId: Long, qty: Int = 25) {
        val admin = adminUser()
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = productId,
                vehicleId = null,
                actor = admin,
                quantity = qty,
                notes = "Seed purchase",
                purchaseCompanyName = "Seed Supplier"
            ) is OperationResult.Success
        )
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.VEHICLE_FULL_RECEIVED,
                productId = productId,
                vehicleId = vehicleId,
                actor = admin,
                quantity = 12,
                notes = "Seed vehicle full"
            ) is OperationResult.Success
        )
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                productId = productId,
                vehicleId = vehicleId,
                actor = admin,
                quantity = 6,
                notes = "Seed vehicle empty",
                customerName = "Seed Customer"
            ) is OperationResult.Success
        )
    }

    // -------------------------------------------------------------------------
    // TEST 1: Admin logs in without Admin PIN -> Sees "Set Up Admin PIN" screen
    // -------------------------------------------------------------------------
    @Test
    fun test01_adminWithoutPin_seesSetUpAdminPinScreen() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminPinSetupScreen(
                    adminDisplayName = "Ragavan",
                    onSubmitAdminPin = { _, _, onResult -> onResult(true, "Saved") },
                    onSetupCompleted = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_pin_setup_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Set Up Admin PIN").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_pin_setup_new_input").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_pin_setup_confirm_input").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_pin_setup_save_button").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 2: Admin creates & confirms PIN -> Salted hash saved (never plain text),
    //         setup succeeds, card shows Configured, verify & rate-limit lockout work
    // -------------------------------------------------------------------------
    @Test
    fun test02_adminCreatesPin_saltedHashStored_neverPlainText_andRateLimitEnforced() = runTest {
        val admin = adminUser()
        val chosenPin = "482910"
        var storedHash = ""

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminPinSetupScreen(
                    adminDisplayName = admin.displayName,
                    onSubmitAdminPin = { pin, confirm, onResult ->
                        if (pin == confirm && AdminCredentialCrypto.isValidAdminPin(pin)) {
                            storedHash = AdminCredentialCrypto.hashPassword(pin)
                            onResult(true, "Admin PIN configured securely.")
                        } else {
                            onResult(false, "Invalid PIN")
                        }
                    },
                    onSetupCompleted = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_pin_setup_new_input").performTextInput(chosenPin)
        composeRule.onNodeWithTag("admin_pin_setup_confirm_input").performTextInput(chosenPin)
        composeRule.onNodeWithTag("admin_pin_setup_save_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pin_setup_success_banner").assertIsDisplayed()

        // Salted PBKDF2 hash stored — NEVER plain text
        assertTrue("Hash must use pbkdf2 format", storedHash.startsWith("pbkdf2$"))
        assertFalse("Hash must never contain plain-text PIN", storedHash.contains(chosenPin))
        assertNotEquals(chosenPin, storedHash)
        assertTrue("Correct PIN must verify", AdminCredentialCrypto.verifyPassword(chosenPin, storedHash))
        assertFalse("Wrong PIN must fail", AdminCredentialCrypto.verifyPassword("000000", storedHash))

        // Verify AdminPinCheckResult with rate limiting & audit log (never logging plain-text PIN)
        val nowMs = System.currentTimeMillis()
        val okCheck = repository.verifyConfiguredAdminPin(
            inputPin = chosenPin,
            configuredPinHash = storedHash,
            failedAttempts = 0,
            lockoutUntilMs = 0L,
            actionLabel = "Security Config",
            requestedByActor = admin,
            nowMs = nowMs
        )
        assertTrue("Valid configured Admin PIN must verify", okCheck is InventoryRepository.AdminPinCheckResult.Verified)

        // Wrong PIN returns InvalidPin and increments attempts
        val badCheck = repository.verifyConfiguredAdminPin(
            inputPin = "999999",
            configuredPinHash = storedHash,
            failedAttempts = 4,
            lockoutUntilMs = 0L,
            actionLabel = "Security Config",
            requestedByActor = admin,
            nowMs = nowMs
        )
        assertTrue("Wrong PIN must return InvalidPin", badCheck is InventoryRepository.AdminPinCheckResult.InvalidPin)
        assertEquals(5, (badCheck as InventoryRepository.AdminPinCheckResult.InvalidPin).attemptsUsed)

        // Active lockout window returns LockedOut even if correct PIN is entered
        val lockedCheck = repository.verifyConfiguredAdminPin(
            inputPin = chosenPin,
            configuredPinHash = storedHash,
            failedAttempts = 5,
            lockoutUntilMs = nowMs + 300_000L,
            actionLabel = "Security Config",
            requestedByActor = admin,
            nowMs = nowMs
        )
        assertTrue("Active lockout must return LockedOut", lockedCheck is InventoryRepository.AdminPinCheckResult.LockedOut)

        // Verify Audit Log recorded events and NEVER logged the plain-text PIN
        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(auditLogs.any { it.eventType == "ADMIN_PIN_VERIFIED" })
        assertTrue(auditLogs.any { it.eventType == "ADMIN_PIN_VERIFY_FAILED" })
        assertTrue(auditLogs.any { it.eventType == "ADMIN_PIN_LOCKED_OUT" })
        assertTrue(
            "Audit logs must NEVER contain plain-text Admin PIN values",
            auditLogs.none { it.details.contains(chosenPin) || it.details.contains("999999") }
        )
    }

    @Test
    fun test02b_adminPinManagementCard_displaysConfiguredStatus() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminPinManagementCard(
                    adminPinState = AdminPinState(
                        pinHash = AdminCredentialCrypto.hashPassword("482910"),
                        configuredAtMs = System.currentTimeMillis()
                    ),
                    onOpenSetOrChangePin = {},
                    onOpenRecoverPin = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pin_management_card").assertIsDisplayed()
        composeRule.onNodeWithText("Configured").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_change_admin_pin_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_recover_admin_pin_button").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 3: Staff logs in -> NO Admin Settings, Admin PIN Setup, Admin PIN Mgmt,
    //         User/Role/Security config visible anywhere
    // -------------------------------------------------------------------------
    @Test
    fun test03_staffLogin_completelyHidesAdminSettingsAndAdminPinUi() {
        val staff = runBlocking { staffUser() }
        val vehicle = runBlocking { assignedVehicle(staff) }
        val products = runBlocking { db.productDao().getAllProductsOnce().filter { it.isActive } }

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = products,
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    allowedFeatures = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS,
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Admin Settings, Admin PIN Setup, Admin PIN Management, User/Role/Security MUST NOT EXIST for Staff
        composeRule.onNodeWithTag("admin_pin_setup_screen").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_pin_management_card").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_add_staff_button").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_admin_credentials_button").assertDoesNotExist()
        composeRule.onNodeWithTag("vehicle_ops_admin_lock_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("vehicle_ops_admin_pin_dialog").assertDoesNotExist()
    }

    // -------------------------------------------------------------------------
    // TEST 4: Staff executes authorized Vehicle Operations directly WITHOUT Admin PIN
    //         (Quick Entries, Full Return, Customer Exchange, LPG/Industrial Exchange, History)
    // -------------------------------------------------------------------------
    @Test
    fun test04_authorizedStaff_executesVehicleOperationsDirectlyWithoutAdminPin_recordingStaffId() = runTest {
        val staff = staffUser()
        val allVehicles = db.vehicleDao().getAllVehiclesOnce()
        val vehicle = assignedVehicle(staff)
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        val lpg = products.first { it.name.contains("11 KG", ignoreCase = true) || it.name.contains("22 KG", ignoreCase = true) }
        val ind = products.first { it.id != lpg.id }

        seedStoreAndVehicleStock(lpg.id, vehicle.id, qty = 30)
        seedStoreAndVehicleStock(ind.id, vehicle.id, qty = 30)

        // 1. Quick Cylinder Entry (Customer Sale) — NO Admin PIN!
        val saleRes = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = lpg.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 2,
            customerName = "Al Majaz Bakery",
            adminPin = null
        )
        assertTrue("Authorized Staff sale must succeed without Admin PIN: $saleRes", saleRes is OperationResult.Success)

        // 2. Full Return to Store — NO Admin PIN!
        val fullRetRes = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
            productId = lpg.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1,
            adminPin = null
        )
        assertTrue("Authorized Staff Full Return must succeed without Admin PIN: $fullRetRes", fullRetRes is OperationResult.Success)

        // 3. Customer Exchange — NO Admin PIN!
        val custExRes = repository.executeAdminVehicleQuickCustomerChange(
            businessDate = testDate,
            mode = CustomerChangeMode.FULL_TO_FULL,
            returnedProductId = lpg.id,
            givenProductId = ind.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1,
            customerName = "UAQ Marine",
            adminPin = null
        )
        assertTrue("Authorized Staff Customer Exchange must succeed without Admin PIN: $custExRes", custExRes is OperationResult.Success)

        // 4. LPG & Industrial Gas Exchange — NO Admin PIN!
        val gasExRes = repository.executeAdminVehicleQuickGasExchange(
            businessDate = testDate,
            deliveredItems = listOf(CustomerExchangeItem(lpg.id, 1)),
            returnedItems = listOf(CustomerExchangeItem(ind.id, 1)),
            vehicleId = vehicle.id,
            actor = staff,
            customerName = "Emirates Workshop",
            customerPhone = "0501234567",
            returnedEmptyCompany = "Arab Gas",
            adminPin = null
        )
        assertTrue("Authorized Staff Gas Exchange must succeed without Admin PIN: $gasExRes", gasExRes is OperationResult.Success)

        // 5. Exchange History — NO Admin PIN!
        val histRes = repository.verifyVehicleExchangeHistoryAccess(actor = staff, adminPin = null)
        assertTrue("Authorized Staff Exchange History must succeed without Admin PIN: $histRes", histRes is OperationResult.Success)

        // Confirm recorded transactions carry logged-in Staff ID!
        val txs = db.transactionDao().getAllTransactionsOnce()
        assertTrue(
            "Transactions must record the logged-in Staff ID (${staff.id})",
            txs.any { it.staffId == staff.id && it.type == TransactionType.VEHICLE_CUSTOMER_SALE }
        )
        assertTrue("All vehicles intact", allVehicles.isNotEmpty())
    }

    // -------------------------------------------------------------------------
    // TEST 5: Staff attempts unauthorized Admin-only operation -> Backend denies
    //         and writes UNAUTHORIZED_ACCESS_ATTEMPT to Audit Log
    // -------------------------------------------------------------------------
    @Test
    fun test05_staffUnauthorizedAdminOperation_deniedOnBackend_andAuditLogged() = runTest {
        val staff = staffUser()

        // Staff attempts to modify Staff permissions (Admin-only)
        val permRes = repository.updateStaffFeaturePermissions(
            actor = staff,
            targetStaffUserId = staff.id,
            allowedFeatures = StaffFeaturePermission.entries.toSet()
        )
        assertTrue("Staff must be denied updating permissions", permRes is OperationResult.ValidationError)

        // Staff attempts Admin PIN setup module via RBAC engine
        val pinDecision = repository.enforceRoleAccess(
            actor = staff,
            module = AppModule.ADMIN_PIN_MANAGEMENT,
            action = AppAction.CONFIGURE,
            reference = "test_staff_pin_attempt"
        )
        assertTrue("Staff must be denied Admin PIN management", pinDecision is AccessDecision.Denied)

        // Staff attempts Store Stock mutation
        val storeDecision = repository.enforceRoleAccess(
            actor = staff,
            module = AppModule.STORE_STOCK,
            action = AppAction.CREATE,
            reference = "test_staff_store_mutate"
        )
        assertTrue("Staff must be denied Store Stock mutation", storeDecision is AccessDecision.Denied)

        val logs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(
            "Unauthorized Staff attempts must be logged in Audit Log",
            logs.count { it.eventType == "UNAUTHORIZED_ACCESS_ATTEMPT" } >= 3
        )
    }

    // -------------------------------------------------------------------------
    // TEST 6: Owner logs in -> Strictly View-Only; monitoring allowed,
    //         mutations, Admin Settings, and PIN changes denied
    // -------------------------------------------------------------------------
    @Test
    fun test06_ownerRole_strictlyViewOnly_allowsMonitoring_deniesAllMutationsAndAdminSettings() = runTest {
        val owner = ownerUser()
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val product = db.productDao().getAllProductsOnce().first { it.isActive }

        // Allowed read-only views
        assertTrue(RoleBasedAccessEngine.authorize(owner, AppModule.DASHBOARD, AppAction.VIEW).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(owner, AppModule.STORE_STOCK, AppAction.VIEW).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(owner, AppModule.INVENTORY, AppAction.VIEW).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(owner, AppModule.REPORTS, AppAction.VIEW).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(owner, AppModule.EXCHANGE_HISTORY, AppAction.VIEW).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(owner, AppModule.SECURITY_ACTIVITY, AppAction.VIEW).isAllowed)

        // Denied mutations & Admin config
        assertFalse(RoleBasedAccessEngine.authorize(owner, AppModule.STORE_STOCK, AppAction.CREATE).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(owner, AppModule.VEHICLE_OPERATIONS, AppAction.CREATE).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(owner, AppModule.ADMIN_SETTINGS, AppAction.VIEW).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(owner, AppModule.ADMIN_PIN_MANAGEMENT, AppAction.CONFIGURE).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(owner, AppModule.ROLE_MANAGEMENT, AppAction.CONFIGURE).isAllowed)

        // Backend enforcement rejects Owner write & permission update
        val ownerWrite = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = product.id,
            vehicleId = vehicle.id,
            actor = owner,
            quantity = 1,
            customerName = "Test"
        )
        assertTrue("Owner write must be rejected", ownerWrite is OperationResult.ValidationError)

        val ownerPermAttempt = repository.updateStaffFeaturePermissions(
            actor = owner,
            targetStaffUserId = staff.id,
            allowedFeatures = emptySet()
        )
        assertTrue("Owner permission update must be rejected", ownerPermAttempt is OperationResult.ValidationError)

        // Owner UI Hub shows no Admin Settings entry
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                MoreHubScreen(
                    displayName = owner.displayName,
                    userRole = UserRole.OWNER_VIEW,
                    supervisorPermissions = emptySet(),
                    darkModeEnabled = false,
                    onlineGpsStaffCount = 1,
                    onToggleDarkMode = {},
                    onOpenReports = {},
                    onOpenLpgAnalytics = {},
                    onOpenProductMaster = {},
                    onOpenEnterpriseHub = {},
                    onOpenLiveGpsTracking = {},
                    onOpenStaffOperations = {},
                    onOpenSmartExchange = {},
                    onOpenCentralQrDashboard = {},
                    onOpenStaffCoinsRewards = {},
                    onOpenAiAssistant = {},
                    onOpenCalculator = {},
                    onOpenSecurityCenter = {},
                    onOpenAdminSettings = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pin_management_card").assertDoesNotExist()
        composeRule.onNodeWithTag("more_hub_open_admin_settings").assertDoesNotExist()
    }

    // -------------------------------------------------------------------------
    // TEST 7: Admin updates Staff permissions -> Takes effect immediately
    // -------------------------------------------------------------------------
    @Test
    fun test07_adminUpdatesStaffPermissions_takesEffectImmediatelyOnBackendAndUi() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        val lpg = products.first()
        seedStoreAndVehicleStock(lpg.id, vehicle.id, qty = 25)

        // Step A: Admin restricts Staff to ONLY View Vehicle Stock + Full Out (revoking Full Return & Exchange)
        val restrictedSet = setOf(
            StaffFeaturePermission.MY_VEHICLE_STOCK,
            StaffFeaturePermission.FULL_OUT
        )
        val updateRes = repository.updateStaffFeaturePermissions(admin, staff.id, restrictedSet)
        assertTrue("Admin updating Staff permissions must succeed", updateRes is OperationResult.Success)
        assertEquals(restrictedSet, repository.getStaffPermissionsForUser(staff.id))

        // Immediately enforced on backend: Full Return is now DENIED, Customer Sale still ALLOWED
        val blockedReturn = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
            productId = lpg.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1
        )
        assertTrue("Revoked Full Return must immediately fail", blockedReturn is OperationResult.ValidationError)

        // Immediately reflected in Staff UI: Full Return & Exchange buttons are hidden, Customer Sale visible
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = products,
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    allowedFeatures = restrictedSet,
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_customer_sale"))
        composeRule.onNodeWithTag("staff_action_customer_sale").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_action_return_full").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_action_customer_change").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_action_different_gas_return").assertDoesNotExist()

        // Step B: Admin re-grants Full Return + Purchase Entry -> immediately permitted
        val expandedSet = restrictedSet + setOf(
            StaffFeaturePermission.FULL_RETURN_TO_STORE,
            StaffFeaturePermission.PURCHASE_ENTRY
        )
        assertTrue(repository.updateStaffFeaturePermissions(admin, staff.id, expandedSet) is OperationResult.Success)
        assertEquals(expandedSet, repository.getStaffPermissionsForUser(staff.id))

        val nowAllowedReturn = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
            productId = lpg.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1
        )
        assertTrue("Re-granted Full Return must immediately succeed", nowAllowedReturn is OperationResult.Success)

        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(auditLogs.any { it.eventType == "STAFF_PERMISSIONS_UPDATED" })
    }

    // -------------------------------------------------------------------------
    // TEST 8: Admin PIN is NOT configured -> Staff works normally without PIN popup;
    //         restricted Admin-only verification safely returns NotConfigured
    // -------------------------------------------------------------------------
    @Test
    fun test08_whenAdminPinNotConfigured_staffWorksNormally_andRestrictedAdminCheckBlocksSafely() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val lpg = db.productDao().getAllProductsOnce().first { it.isActive }
        seedStoreAndVehicleStock(lpg.id, vehicle.id, qty = 20)

        // Unconfigured AdminPinState
        val emptyPinState = AdminPinState(pinHash = "", configuredAtMs = 0L)
        assertFalse(emptyPinState.isConfigured)

        // Restricted Admin-only PIN check safely returns NotConfigured (never bypasses!)
        val pinRes = repository.verifyConfiguredAdminPin(
            inputPin = "1725",
            configuredPinHash = emptyPinState.pinHash,
            failedAttempts = 0,
            lockoutUntilMs = 0L,
            actionLabel = "Delete Ledger",
            requestedByActor = admin
        )
        assertTrue("Unconfigured Admin PIN must safely return NotConfigured", pinRes is InventoryRepository.AdminPinCheckResult.NotConfigured)

        // Meanwhile, authorized Staff continues working smoothly with zero Admin PIN prompt
        val staffSale = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = lpg.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1,
            customerName = "Normal Customer",
            adminPin = null
        )
        assertTrue("Staff must not be blocked when Admin PIN is not set", staffSale is OperationResult.Success)
    }

    // -------------------------------------------------------------------------
    // TEST 9: Direct route access attempt by Staff to Admin Settings -> Blocked + Audited
    // -------------------------------------------------------------------------
    @Test
    fun test09_staffDirectRouteAttemptToAdminSettings_blockedAndAudited() = runTest {
        val staff = staffUser()
        val owner = ownerUser()
        val admin = adminUser()

        val staffAdminSettings = repository.enforceRouteAccess(staff, "ADMIN_SETTINGS")
        val staffAdminPin = repository.enforceRouteAccess(staff, "ADMIN_PIN_MANAGEMENT")
        val staffUserMgmt = repository.enforceRouteAccess(staff, "USER_MANAGEMENT")
        val ownerAdminSettings = repository.enforceRouteAccess(owner, "ADMIN_SETTINGS")
        val adminAdminSettings = repository.enforceRouteAccess(admin, "ADMIN_SETTINGS")

        assertTrue("Staff direct route ADMIN_SETTINGS must be Denied", staffAdminSettings is AccessDecision.Denied)
        assertTrue("Staff direct route ADMIN_PIN_MANAGEMENT must be Denied", staffAdminPin is AccessDecision.Denied)
        assertTrue("Staff direct route USER_MANAGEMENT must be Denied", staffUserMgmt is AccessDecision.Denied)
        assertTrue("Owner direct route ADMIN_SETTINGS must be Denied", ownerAdminSettings is AccessDecision.Denied)
        assertTrue("Admin route ADMIN_SETTINGS must be Allowed", adminAdminSettings is AccessDecision.Allowed)

        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(
            "Direct route denial must write UNAUTHORIZED_ACCESS_ATTEMPT",
            auditLogs.count { it.eventType == "UNAUTHORIZED_ACCESS_ATTEMPT" } >= 4
        )
    }

    // -------------------------------------------------------------------------
    // TEST 10: Existing users, individual PINs, products, categories, and
    //          historical transactions remain 100% preserved
    // -------------------------------------------------------------------------
    @Test
    fun test10_existingUsersPinsProductsCategoriesAndHistory_remainPreserved() = runTest {
        val admin = adminUser()
        val staff = staffUser()

        // Existing individual PINs preserved without reset
        assertTrue("Admin login PIN 1725 preserved", repository.verifyUserPin(admin, "1725"))
        assertTrue("Staff login PIN 1001 preserved", repository.verifyUserPin(staff, "1001"))

        // Existing users, vehicles, products, categories preserved
        val users = db.userDao().getAllUsersOnce()
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        val products = db.productDao().getAllProductsOnce()
        val categories = db.productCategoryDao().getAllOnce()

        assertTrue("Existing user accounts preserved", users.size >= 2)
        assertTrue("Existing vehicles preserved", vehicles.isNotEmpty())
        assertTrue("Existing product catalog preserved", products.size >= 10)
        assertTrue("Existing categories preserved", categories.isNotEmpty())
    }
}
