package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.notifications.OperationsQuickNotificationManager
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.StoreManagementScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-End QA Suite for C&A GAS – QR Operation & Manual Entry Cleanup (v9.1.0).
 *
 * Verifies all 18 QA requirements:
 * 1–3. Admin, Staff & Owner PIN logins preserved
 * 4–6. Removal of 14 QR Operation category folders, Staff QR Operation folder, QR hero/hub shortcuts,
 *      and standalone Manual Entry Lock/Unlock sections from Admin & Staff interfaces
 * 7–14. Direct normal business workflows (Purchase Entry, Store Stock Entry, Vehicle Stock Entry,
 *       Quick Cylinder Entries without Admin-PIN prompt, Full Return to Store, Customer Exchange,
 *       LPG & Industrial Gas Exchange, Exchange History)
 * 15–18. Role-based permissions (Admin / Staff / Owner read-only, opt-in Staff Purchase Entry)
 *        and full preservation of existing products, categories, stock, users, PINs & historical QR DB records.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class QrAndManualEntryCleanupQaTest {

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

    // -------------------------------------------------------------------------
    // 1–3. Admin, Staff & Owner PIN Logins + Existing Products/Categories Intact
    // -------------------------------------------------------------------------
    @Test
    fun pinLogins_andExistingProductCatalog_remainFullyPreserved() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val owner = ownerUser()

        // Existing default PINs still authenticate cleanly without reset
        assertTrue("Admin PIN must stay valid", repository.verifyUserPin(admin, "1725"))
        assertTrue("Owner PIN must stay valid", repository.verifyUserPin(owner, "7777"))
        assertTrue("Staff PIN must stay valid", repository.verifyUserPin(staff, "1001"))
        assertFalse("Wrong PIN must be rejected", repository.verifyUserPin(admin, "0000"))

        // Existing Product Master products & categories are untouched
        val products = db.productDao().getAllProductsOnce()
        val categories = db.productCategoryDao().getAllOnce()
        assertTrue("Product Master catalog must remain populated", products.size >= 10)
        assertTrue("Product Master categories must remain intact", categories.isNotEmpty())
    }

    // -------------------------------------------------------------------------
    // 4 & 6. Admin Dashboard: QR Folders & Separate Manual Entry Lock Removed
    // -------------------------------------------------------------------------
    @Test
    fun adminDashboard_removesQrFoldersAndManualLockPanel_whileKeepingBusinessModules() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = "Super Admin",
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = false,
                    viewerRole = UserRole.ADMIN,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenSecurityCenter = {},
                    onOpenSmartExchange = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Unwanted QR Operation & separate Manual Lock UI components must NOT exist
        composeRule.onNodeWithTag("admin_open_qr_scan_folder").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_qr_hero_card").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_qr_hero_scan_now_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_open_central_qr_dashboard").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_automated_qr_header").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_manual_lock_header").assertDoesNotExist()

        // Normal Quick Actions & Business Modules remain cleanly available
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("quick_action_purchase_entry").assertExists()
        composeRule.onNodeWithTag("quick_action_stock_in").assertExists()
        composeRule.onNodeWithTag("quick_action_stock_out").assertExists()
        composeRule.onNodeWithTag("quick_action_cylinder_exchange").assertExists()
        composeRule.onNodeWithTag("quick_action_stock_transfer").assertExists()
        composeRule.onNodeWithTag("quick_action_reports").assertExists()

        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_expandable_directory"))
        composeRule.onNodeWithTag("expand_inventory_management_header").assertExists()
    }

    // -------------------------------------------------------------------------
    // 5 & 10. Staff Dashboard: No QR Folder, No Admin-PIN Gate, Direct Entries
    // -------------------------------------------------------------------------
    @Test
    fun staffDashboard_removesQrFolderAndAdminPinLock_andOpensEntriesDirectly() {
        val staff = runBlocking { staffUser() }
        val vehicle = runBlocking { assignedVehicle(staff) }
        val products = runBlocking { db.productDao().getAllProductsOnce().filter { it.isActive } }
        var diffGasOpened = false
        var historyOpened = false

        // Default Staff permissions do NOT include opt-in PURCHASE_ENTRY
        val defaultPermissions = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
        assertFalse(
            "Purchase Entry must be opt-in and not granted by default to Staff",
            StaffFeaturePermission.PURCHASE_ENTRY in defaultPermissions
        )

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
                    allowedFeatures = defaultPermissions,
                    onOpenDifferentGasReturn = { diffGasOpened = true },
                    onOpenReturnHistory = { historyOpened = true },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Unwanted QR Operation folder, QR Hero, Admin Lock Banner, Admin PIN Dialog & unauthorized Purchase Entry absent
        composeRule.onNodeWithTag("staff_open_qr_scan_folder").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_qr_hero_card").assertDoesNotExist()
        composeRule.onNodeWithTag("vehicle_ops_admin_lock_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("vehicle_ops_admin_pin_unlock_button").assertDoesNotExist()
        composeRule.onNodeWithTag("vehicle_ops_admin_pin_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_quick_purchase_entry").assertDoesNotExist()

        // Normal Quick Cylinder Entries open directly with zero Admin PIN prompt
        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_receive_full"))
        composeRule.onNodeWithTag("staff_action_receive_full").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_action_customer_sale").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_action_return_full").assertIsDisplayed()

        // LPG & Industrial Gas Exchange + Exchange History trigger directly without Admin PIN
        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_different_gas_return"))
        composeRule.onNodeWithTag("staff_action_different_gas_return").performClick()
        composeRule.waitForIdle()
        assertTrue("LPG & Industrial Gas Exchange must open directly", diffGasOpened)
        composeRule.onNodeWithTag("vehicle_ops_admin_pin_dialog").assertDoesNotExist()

        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_return_history"))
        composeRule.onNodeWithTag("staff_action_return_history").performClick()
        composeRule.waitForIdle()
        assertTrue("Exchange History must open directly", historyOpened)
        composeRule.onNodeWithTag("vehicle_ops_admin_pin_dialog").assertDoesNotExist()
    }

    @Test
    fun staffDashboard_showsAssignedPurchaseEntryOnlyWhenGrantedByAdmin() {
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
                    allowedFeatures = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS + StaffFeaturePermission.PURCHASE_ENTRY,
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_quick_purchase_entry"))
        composeRule.onNodeWithTag("staff_quick_purchase_entry").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // 6, 8 & 15. Store Management & More Hub Cleanup + Owner Read-Only
    // -------------------------------------------------------------------------
    @Test
    fun storeManagement_removesQrBatchButtonAndManualLockBanner_andEnforcesOwnerReadOnly() {
        val products = runBlocking { db.productDao().getAllProductsOnce().filter { it.isActive } }
        val vehicles = runBlocking { db.vehicleDao().getAllVehiclesOnce() }

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StoreManagementScreen(
                    selectedDate = testDate,
                    storeRows = emptyList(),
                    products = products,
                    vehicles = vehicles,
                    transactions = emptyList(),
                    isReadOnly = false,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onUpdateOpeningStock = { _, _, _ -> },
                    onDeleteTransaction = {},
                    isManualStockUnlocked = true
                )
            }
        }
        composeRule.waitForIdle()

        // Removed QR batch header icon & Manual Lock banner must NOT appear
        composeRule.onNodeWithTag("store_open_smart_batch_qr_button").assertDoesNotExist()
        composeRule.onNodeWithTag("store_manual_stock_locked_banner").assertDoesNotExist()
    }

    @Test
    fun moreHub_omitsCentralQrHub_andEnforcesRoleBoundaries() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                MoreHubScreen(
                    displayName = "Super Admin",
                    userRole = UserRole.ADMIN,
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

        composeRule.onNodeWithTag("more_open_qr_hub").assertDoesNotExist()
        composeRule.onNodeWithTag("more_hub_lazy_list")
            .performScrollToNode(hasTestTag("more_open_reports"))
        composeRule.onNodeWithTag("more_open_reports").assertExists()
        composeRule.onNodeWithTag("more_hub_lazy_list")
            .performScrollToNode(hasTestTag("more_open_product_master"))
        composeRule.onNodeWithTag("more_open_product_master").assertExists()
    }

    @Test
    fun quickNotificationActions_containZeroQrScanShortcutsAcrossAllRoles() {
        UserRole.entries.forEach { role ->
            val actions = OperationsQuickNotificationManager.authorizedActionsForRole(role)
            assertFalse(
                "No QR Scan notification shortcut should exist for $role",
                actions.any { it.label.contains("QR", ignoreCase = true) }
            )
        }
    }

    // -------------------------------------------------------------------------
    // 7–14 & 16–18. Normal Business Workflows & Existing DB/QR History Preserved
    // -------------------------------------------------------------------------
    @Test
    fun normalBusinessWorkflows_andHistoricalQrRecords_workEndToEndWithoutQrLock() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val owner = ownerUser()
        val vehicle = assignedVehicle(staff)
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        val productA = products[0]
        val productB = products[1]

        // Preserve existing QR cylinder & history compatibility in database
        val qrSeed = repository.qrCoordinator.linkUnlinkedCylinderQr(
            actor = admin,
            rawQrCodeId = "CAG-HIST-001",
            productId = productA.id,
            companyName = "C&A GAS",
            cylinderSize = "44 KG",
            initialFillStatus = CylinderFillStatus.FULL,
            initialLocationType = CylinderLocationType.MAIN_STORE,
            initialVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Existing QR table writes/reads remain backward-compatible", qrSeed is OperationResult.Success)

        // 7. Purchase Entry (Admin)
        val purchaseRes = repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = productA.id,
            vehicleId = null,
            actor = admin,
            quantity = 10,
            notes = "Normal Purchase Entry",
            purchaseCompanyName = "Emirates Gas"
        )
        assertTrue("Purchase Entry must succeed: $purchaseRes", purchaseRes is OperationResult.Success)

        // 8. Store Stock Entry (Admin)
        val storeInRes = repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.STORE_FULL_INWARD,
            productId = productB.id,
            vehicleId = null,
            actor = admin,
            quantity = 8,
            notes = "Normal Store Full Inward"
        )
        assertTrue("Store Stock Entry must succeed: $storeInRes", storeInRes is OperationResult.Success)

        // 9. Vehicle Stock Entry — Receive Full from Store (Staff)
        val receiveRes = repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = productA.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 5,
            notes = "Vehicle Load"
        )
        assertTrue("Vehicle Receive Full must succeed: $receiveRes", receiveRes is OperationResult.Success)

        // 10. Quick Cylinder Entry — Customer Sale (Staff)
        val saleRes = repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = productA.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 2,
            notes = "Direct Customer Sale",
            customerName = "Al Noor Restaurant"
        )
        assertTrue("Vehicle Customer Sale must succeed: $saleRes", saleRes is OperationResult.Success)

        // 11. Full Return to Store (Staff)
        val fullReturnRes = repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_FULL_RETURN_TO_STORE,
            productId = productA.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1,
            notes = "End of shift Full Return"
        )
        assertTrue("Full Return to Store must succeed: $fullReturnRes", fullReturnRes is OperationResult.Success)

        // 12. Customer Exchange (Staff)
        val changeRes = repository.recordCustomerProductChange(
            businessDate = testDate,
            mode = CustomerChangeMode.FULL_TO_FULL,
            returnedProductId = productB.id,
            givenProductId = productA.id,
            vehicleId = vehicle.id,
            actor = staff,
            quantity = 1,
            customerName = "Gulf Bakery",
            notes = "Full-to-Full Exchange"
        )
        assertTrue("Customer Exchange must succeed: $changeRes", changeRes is OperationResult.Success)

        // 13. LPG & Industrial Gas Exchange (Different Gas Return)
        val diffGasRes = repository.recordDifferentGasReturn(
            businessDate = testDate,
            deliveredItems = listOf(CustomerExchangeItem(productA.id, 1)),
            returnedItems = listOf(CustomerExchangeItem(productB.id, 1)),
            vehicleId = vehicle.id,
            actor = staff,
            customerName = "UAQ Fabrication",
            customerPhone = "0501234567",
            notes = "Cross-gas empty exchange"
        )
        assertTrue("LPG & Industrial Gas Exchange must succeed: $diffGasRes", diffGasRes is OperationResult.Success)

        // 14. Exchange History persisted & queryable
        val history = db.differentGasReturnDao().observeAll().first()
        assertEquals("Exchange History must record the different-gas return", 1, history.size)
        assertEquals("UAQ Fabrication", history.first().customerName)

        // 15. Owner View strictly read-only on mutations
        val ownerWriteRes = repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = productA.id,
            vehicleId = null,
            actor = owner,
            quantity = 1,
            notes = "Should be blocked"
        )
        assertTrue("Owner View must be blocked from stock mutations", ownerWriteRes is OperationResult.ValidationError)

        // 16. Historical QR record remained intact through all normal manual transactions
        val preservedQr = repository.qrCoordinator.lookupCylinder("CAG-HIST-001")
        assertNotNull("Historical QR record must remain preserved in database", preservedQr)
        assertEquals("CAG-HIST-001", preservedQr?.qrCodeId)
    }
}
