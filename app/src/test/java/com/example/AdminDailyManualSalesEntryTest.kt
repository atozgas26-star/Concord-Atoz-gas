package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.DailyManualStaffEntryEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.DailyManualSalesReportEngine
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.DailyManualDeliveryReturnLineInput
import com.example.data.repository.DailyManualSaleLineInput
import com.example.data.repository.DailyManualSalesResult
import com.example.security.AppAction
import com.example.security.AppModule
import com.example.security.RoleBasedAccessEngine
import com.example.ui.screens.AdminDailyManualSalesScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class AdminDailyManualSalesEntryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var coordinator: AdminDailyManualSalesCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffUser: UserAccountEntity
    private lateinit var secondStaffUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private var oxygenId: Long = 0L
    private var acetyleneId: Long = 0L
    private var argonId: Long = 0L
    private var argonMixId: Long = 0L
    private var co220Id: Long = 0L
    private var co230Id: Long = 0L
    private var nitrogenId: Long = 0L
    private var lpg11Id: Long = 0L
    private var lpg44Id: Long = 0L
    private var oxygen48Id: Long = 0L
    private var acetylene48Id: Long = 0L
    private var argon48Id: Long = 0L
    private var mix48Id: Long = 0L
    private var co25Id: Long = 0L
    private var nitrogen48Id: Long = 0L

    private val testDate = "2026-12-15"
    private val nextDate = "2026-12-16"

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        coordinator = AdminDailyManualSalesCoordinator(db)

        val userDao = db.userDao()
        val adminId = userDao.insert(
            UserAccountEntity(
                displayName = "Admin Master",
                username = "admin_dms",
                pin = "1111",
                role = UserRole.ADMIN,
                isActive = true
            )
        )
        val staffId = userDao.insert(
            UserAccountEntity(
                displayName = "Staff Driver",
                username = "staff_dms",
                pin = "2222",
                role = UserRole.STAFF,
                isActive = true
            )
        )
        val staff2Id = userDao.insert(
            UserAccountEntity(
                displayName = "Staff Two",
                username = "staff2_dms",
                pin = "2223",
                role = UserRole.STAFF,
                isActive = true
            )
        )
        val ownerId = userDao.insert(
            UserAccountEntity(
                displayName = "Owner Viewer",
                username = "owner_dms",
                pin = "3333",
                role = UserRole.OWNER_VIEW,
                isActive = true
            )
        )
        val supervisorId = userDao.insert(
            UserAccountEntity(
                displayName = "Supervisor Viewer",
                username = "sup_dms",
                pin = "4444",
                role = UserRole.SUPERVISOR,
                isActive = true
            )
        )

        adminUser = userDao.getUserById(adminId)!!
        staffUser = userDao.getUserById(staffId)!!
        secondStaffUser = userDao.getUserById(staff2Id)!!
        ownerUser = userDao.getUserById(ownerId)!!
        supervisorUser = userDao.getUserById(supervisorId)!!

        val productDao = db.productDao()
        lpg11Id = productDao.insert(ProductEntity(name = "11 KG", category = ProductCategory.COOKING_GAS, cylinderSizeKg = "11 KG"))
        lpg44Id = productDao.insert(ProductEntity(name = "44 KG", category = ProductCategory.COOKING_GAS, cylinderSizeKg = "44 KG"))

        oxygenId = productDao.insert(ProductEntity(name = "Oxygen", category = ProductCategory.INDUSTRIAL_GAS))
        acetyleneId = productDao.insert(ProductEntity(name = "Acetylene", category = ProductCategory.INDUSTRIAL_GAS))
        argonId = productDao.insert(ProductEntity(name = "Argon", category = ProductCategory.INDUSTRIAL_GAS))
        argonMixId = productDao.insert(ProductEntity(name = "Argon Mix", category = ProductCategory.INDUSTRIAL_GAS))
        co220Id = productDao.insert(ProductEntity(name = "CO2 20 KG", category = ProductCategory.INDUSTRIAL_GAS))
        co230Id = productDao.insert(ProductEntity(name = "CO2 30 KG", category = ProductCategory.INDUSTRIAL_GAS))
        nitrogenId = productDao.insert(ProductEntity(name = "Nitrogen", category = ProductCategory.INDUSTRIAL_GAS))

        oxygen48Id = productDao.insert(ProductEntity(name = "Oxygen 48 CFT", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "48 CFT"))
        acetylene48Id = productDao.insert(ProductEntity(name = "Acetylene 48 CFT", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "48 CFT"))
        argon48Id = productDao.insert(ProductEntity(name = "Argon 48 CFT", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "48 CFT"))
        mix48Id = productDao.insert(ProductEntity(name = "Argon Mix 48 CFT", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "48 CFT"))
        co25Id = productDao.insert(ProductEntity(name = "CO2 5 KG", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "5 KG"))
        nitrogen48Id = productDao.insert(ProductEntity(name = "Nitrogen 48 CFT", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "48 CFT"))

        val openingDao = db.openingStockDao()
        listOf(
            lpg11Id, lpg44Id,
            oxygenId, acetyleneId, argonId, argonMixId, co220Id, co230Id, nitrogenId,
            oxygen48Id, acetylene48Id, argon48Id, mix48Id, co25Id, nitrogen48Id
        ).forEach { pId ->
            openingDao.upsert(
                OpeningStockEntity(
                    scope = "STORE",
                    vehicleId = 0L,
                    productId = pId,
                    openingFull = 100,
                    openingEmpty = 20
                )
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun catalog_containsExactThreeCategoriesAndAllRequestedProducts_withAccurateProductMatching() = runBlocking {
        assertEquals(
            listOf(
                DailyManualGasCategory.LPG,
                DailyManualGasCategory.INDUSTRIAL_GAS,
                DailyManualGasCategory.SMALL_48_CFT
            ),
            DailyManualGasCategory.entryCategories
        )

        assertEquals(
            listOf("11 KG", "20 KG", "44 KG"),
            DailyManualCatalog.optionsForCategory(DailyManualGasCategory.LPG).map { it.gasType }
        )
        assertEquals(
            listOf(
                "Oxygen",
                "Acetylene",
                "Argon",
                "Argon Mix",
                "CO2 20 KG",
                "CO2 30 KG",
                "Nitrogen 10 Cubic",
                "Nitrogen Mix"
            ),
            DailyManualCatalog.optionsForCategory(DailyManualGasCategory.INDUSTRIAL_GAS).map { it.gasType }
        )
        assertEquals(
            listOf(
                "Oxygen 48",
                "Acetylene 48",
                "Argon 48",
                "Mix 48",
                "CO2 5 KG",
                "Nitrogen 48"
            ),
            DailyManualCatalog.optionsForCategory(DailyManualGasCategory.SMALL_48_CFT).map { it.gasType }
        )

        val products = db.productDao().getAllProductsOnce()
        // LPG matching
        assertEquals(lpg11Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.LPG, "", "11 KG")?.id)
        assertNull(DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.LPG, "", "20 KG"))
        assertEquals(lpg44Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.LPG, "", "44 KG")?.id)

        // Industrial Gas matching (strict disambiguation)
        assertEquals(argonId, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.INDUSTRIAL_GAS, "", "Argon")?.id)
        assertEquals(argonMixId, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.INDUSTRIAL_GAS, "", "Argon Mix")?.id)
        assertEquals(nitrogenId, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.INDUSTRIAL_GAS, "", "Nitrogen 10 Cubic")?.id)
        assertNull(DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.INDUSTRIAL_GAS, "", "Nitrogen Mix"))

        // 48 CFT Small matching (maps cleanly to existing seeded SMALL_48_CFT rows with zero duplicates)
        assertEquals(oxygen48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.SMALL_48_CFT, "", "Oxygen 48")?.id)
        assertEquals(acetylene48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.SMALL_48_CFT, "", "Acetylene 48")?.id)
        assertEquals(argon48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.SMALL_48_CFT, "", "Argon 48")?.id)
        assertEquals(mix48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.SMALL_48_CFT, "", "Mix 48")?.id)
        assertEquals(co25Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.SMALL_48_CFT, "", "CO2 5 KG")?.id)
        assertEquals(nitrogen48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.SMALL_48_CFT, "", "Nitrogen 48")?.id)
    }

    @Test
    fun multiProductDeliveryAndReturn_calculatesPendingEmptyAndUpdatesStoreStockAtomically() = runBlocking {
        val result = coordinator.saveStaffDeliveryAndReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(
                DailyManualDeliveryReturnLineInput(DailyManualGasCategory.LPG, "11 KG", fullDeliveredQty = 10, emptyReturnedQty = 6),
                DailyManualDeliveryReturnLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "Oxygen", fullDeliveredQty = 8, emptyReturnedQty = 8),
                DailyManualDeliveryReturnLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "Nitrogen 10 Cubic", fullDeliveredQty = 5, emptyReturnedQty = 2),
                DailyManualDeliveryReturnLineInput(DailyManualGasCategory.SMALL_48_CFT, "Mix 48", fullDeliveredQty = 4, emptyReturnedQty = 1)
            ),
            remarks = "Morning route dispatch"
        )

        assertTrue("Expected Success but got $result", result is DailyManualSalesResult.Success)
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val allTxs = db.transactionDao().getAllTransactionsOnce()

        // Store Full deducted & Store Empty added accurately
        assertEquals(90 to 26, StockCalculator.currentStoreBalance(lpg11Id, openings, allTxs))
        assertEquals(92 to 28, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs))
        assertEquals(95 to 22, StockCalculator.currentStoreBalance(nitrogenId, openings, allTxs))
        assertEquals(96 to 21, StockCalculator.currentStoreBalance(mix48Id, openings, allTxs))

        val snapshot = DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = testDate,
            staffEntries = db.dailyManualSalesDao().getAllEntriesOnce(),
            returnSubmissions = emptyList(),
            allTransactions = allTxs,
            products = db.productDao().getAllProductsOnce()
        )
        assertEquals(27, snapshot.dailyFullSalesTotal)
        assertEquals(17, snapshot.dailyEmptyReturnTotal)
        // Pending Empty = (10-6) + (8-8) + (5-2) + (4-1) = 4 + 0 + 3 + 3 = 10
        assertEquals(10, snapshot.totalPendingEmpty)
        assertEquals(3, snapshot.pendingBalances.size)

        val lpgPending = snapshot.pendingBalances.first { it.gasType == "11 KG" }
        assertEquals(4, lpgPending.pendingEmpty)
        assertEquals(staffUser.id, lpgPending.staffId)

        // Balanced product (Oxygen: 8 full, 8 empty) does not create a pending balance
        assertFalse(snapshot.pendingBalances.any { it.gasType == "Oxygen" })
    }

    @Test
    fun pendingEmptyManagement_accumulatesStaffAndProductWise_settlesAndPreservesHistory() = runBlocking {
        // Staff 1 gets 10 Oxygen (returns 4 -> 6 pending)
        val s1Res = coordinator.saveStaffDeliveryAndReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(
                DailyManualDeliveryReturnLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "Oxygen", 10, 4)
            ),
            remarks = "Staff 1 delivery"
        )
        assertTrue(s1Res is DailyManualSalesResult.Success)

        // Staff 2 gets 7 Oxygen (returns 5 -> 2 pending) — completely separate balance
        val s2Res = coordinator.saveStaffDeliveryAndReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = secondStaffUser.id,
            lines = listOf(
                DailyManualDeliveryReturnLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "Oxygen", 7, 5)
            ),
            remarks = "Staff 2 delivery"
        )
        assertTrue(s2Res is DailyManualSalesResult.Success)

        // Attempting to over-settle Staff 1 (7 > 6 pending) must be blocked
        val overSettle = coordinator.settlePendingEmptyAtomic(
            actor = adminUser,
            businessDate = nextDate,
            staffId = staffUser.id,
            category = DailyManualGasCategory.INDUSTRIAL_GAS,
            gasType = "Oxygen",
            settleQuantity = 7,
            remarks = "Too many"
        )
        assertTrue("Over-settlement must fail validation", overSettle is DailyManualSalesResult.ValidationError)

        // Partial settlement for Staff 1: 4 empties returned -> 2 remaining
        val partialSettle = coordinator.settlePendingEmptyAtomic(
            actor = adminUser,
            businessDate = nextDate,
            staffId = staffUser.id,
            category = DailyManualGasCategory.INDUSTRIAL_GAS,
            gasType = "Oxygen",
            settleQuantity = 4,
            remarks = "Returned next morning"
        )
        assertTrue("Expected partial settlement success but got $partialSettle", partialSettle is DailyManualSalesResult.Success)

        // Final settlement for Staff 1: remaining 2 empties returned -> 0 remaining
        val finalSettle = coordinator.settlePendingEmptyAtomic(
            actor = adminUser,
            businessDate = nextDate,
            staffId = staffUser.id,
            category = DailyManualGasCategory.INDUSTRIAL_GAS,
            gasType = "Oxygen",
            settleQuantity = 2,
            remarks = "Final balance cleared"
        )
        assertTrue("Expected final settlement success but got $finalSettle", finalSettle is DailyManualSalesResult.Success)

        val entries = db.dailyManualSalesDao().getAllEntriesOnce()
        val allTxs = db.transactionDao().getAllTransactionsOnce()
        val openings = db.openingStockDao().getAllOpeningsOnce()

        // Store Empty for Oxygen: Opening 20 + 4 (S1) + 5 (S2) + 4 (Settle 1) + 2 (Settle 2) = 35
        assertEquals(83 to 35, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs))

        val snapshot = DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = nextDate,
            staffEntries = entries,
            returnSubmissions = emptyList(),
            allTransactions = allTxs,
            products = db.productDao().getAllProductsOnce()
        )

        // Staff 1 has 0 pending, Staff 2 still has 2 pending
        assertEquals(2, snapshot.totalPendingEmpty)
        assertEquals(1, snapshot.pendingBalances.size)
        assertEquals(secondStaffUser.id, snapshot.pendingBalances.first().staffId)
        assertEquals(2, snapshot.pendingBalances.first().pendingEmpty)

        // Both settlement records are permanently preserved in settlementHistory
        assertEquals(2, snapshot.settlementHistory.size)
        assertEquals(6, snapshot.settlementHistory.sumOf { it.settledQuantity })
        assertTrue(snapshot.settlementHistory.any { it.remarks == "Returned next morning" && it.settledQuantity == 4 })
        assertTrue(snapshot.settlementHistory.any { it.remarks == "Final balance cleared" && it.settledQuantity == 2 })

        // Audit trail records both settlements
        val audits = db.dailyManualSalesDao().getAllAuditLogsOnce()
        assertEquals(2, audits.count { it.actionType == "PENDING_EMPTY_SETTLED" })
    }

    @Test
    fun roleBasedAccess_adminFull_ownerAndSupervisorViewOnly_staffAndGuestDenied() = runBlocking {
        val guestUser = UserAccountEntity(
            id = 999L,
            displayName = "Guest Demo",
            username = "guest",
            pin = "0000",
            role = UserRole.GUEST,
            isActive = true
        )

        // Coordinator capability checks
        assertTrue(AdminDailyManualSalesCoordinator.canViewDailyManualSales(UserRole.ADMIN))
        assertTrue(AdminDailyManualSalesCoordinator.canWriteDailyManualSales(UserRole.ADMIN))

        // Owner and Supervisor: View-Only
        assertTrue(AdminDailyManualSalesCoordinator.canViewDailyManualSales(UserRole.OWNER_VIEW))
        assertFalse(AdminDailyManualSalesCoordinator.canWriteDailyManualSales(UserRole.OWNER_VIEW))
        assertTrue(AdminDailyManualSalesCoordinator.canViewDailyManualSales(UserRole.SUPERVISOR))
        assertFalse(AdminDailyManualSalesCoordinator.canWriteDailyManualSales(UserRole.SUPERVISOR))

        // Staff & Guest: Denied completely
        listOf(UserRole.STAFF, UserRole.GUEST, null).forEach { role ->
            assertFalse("Role $role must NOT view Daily Manual Sales", AdminDailyManualSalesCoordinator.canViewDailyManualSales(role))
            assertFalse("Role $role must NOT write Daily Manual Sales", AdminDailyManualSalesCoordinator.canWriteDailyManualSales(role))
        }

        // Centralized RoleBasedAccessEngine
        assertTrue(RoleBasedAccessEngine.authorize(adminUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(adminUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.CREATE).isAllowed)

        listOf(ownerUser, supervisorUser).forEach { viewOnlyUser ->
            assertTrue(
                "Role ${viewOnlyUser.role} must be allowed VIEW",
                RoleBasedAccessEngine.authorize(viewOnlyUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed
            )
            assertFalse(
                "Role ${viewOnlyUser.role} must be denied CREATE",
                RoleBasedAccessEngine.authorize(viewOnlyUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.CREATE).isAllowed
            )
            assertFalse(
                "Role ${viewOnlyUser.role} must be denied DELETE",
                RoleBasedAccessEngine.authorize(viewOnlyUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.DELETE).isAllowed
            )
        }

        listOf(staffUser, guestUser).forEach { blockedUser ->
            assertFalse(
                "Role ${blockedUser.role} must be denied VIEW",
                RoleBasedAccessEngine.authorize(blockedUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed
            )
            assertFalse(
                "Role ${blockedUser.role} must be denied CREATE",
                RoleBasedAccessEngine.authorize(blockedUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.CREATE).isAllowed
            )
        }

        // All non-Admin accounts blocked from saving or settling
        listOf(ownerUser, supervisorUser, staffUser, guestUser).forEach { nonAdmin ->
            val saveBlocked = coordinator.saveStaffDeliveryAndReturnAtomic(
                actor = nonAdmin,
                businessDate = testDate,
                staffId = staffUser.id,
                lines = listOf(DailyManualDeliveryReturnLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "Oxygen", 2, 1))
            )
            assertTrue("Role ${nonAdmin.role} save must be PermissionDenied", saveBlocked is DailyManualSalesResult.PermissionDenied)

            val settleBlocked = coordinator.settlePendingEmptyAtomic(
                actor = nonAdmin,
                businessDate = testDate,
                staffId = staffUser.id,
                category = DailyManualGasCategory.INDUSTRIAL_GAS,
                gasType = "Oxygen",
                settleQuantity = 1
            )
            assertTrue("Role ${nonAdmin.role} settle must be PermissionDenied", settleBlocked is DailyManualSalesResult.PermissionDenied)
        }

        // Seed one entry so Owner/Supervisor view-only UI shows real data without write controls
        coordinator.saveStaffDeliveryAndReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(DailyManualDeliveryReturnLineInput(DailyManualGasCategory.LPG, "11 KG", 6, 2)),
            remarks = "Sample delivery"
        )
        val seededEntries = db.dailyManualSalesDao().getAllEntriesOnce()
        val allProds = db.productDao().getAllProductsOnce()

        val viewerRoleState = mutableStateOf(UserRole.STAFF)
        val readOnlyState = mutableStateOf(true)
        composeRule.setContent {
            ConcordGasTheme {
                AdminDailyManualSalesScreen(
                    viewerRole = viewerRoleState.value,
                    isReadOnly = readOnlyState.value,
                    initialDate = testDate,
                    products = allProds,
                    storeRows = emptyList(),
                    allTransactions = emptyList(),
                    staffEntries = seededEntries,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        // Staff is strictly denied
        composeRule.onNodeWithTag("daily_manual_sales_access_denied").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_entry").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_manual_tab_reports").assertDoesNotExist()

        // Owner sees View-Only Reports/Pending/History (no Entry tab, no Settle button)
        viewerRoleState.value = UserRole.OWNER_VIEW
        readOnlyState.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_view_only_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_entry").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_manual_tab_reports").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_history").assertIsDisplayed()
        composeRule.onNodeWithTag("report_total_pending_card").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_pending").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_pending_card_${staffUser.id}_11_kg").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_settle_btn_${staffUser.id}_11_kg").assertDoesNotExist()

        // Supervisor also gets View-Only access without write buttons
        viewerRoleState.value = UserRole.SUPERVISOR
        readOnlyState.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_view_only_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_entry").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_manual_settle_btn_${staffUser.id}_11_kg").assertDoesNotExist()
    }

    @Test
    fun adminDashboard_showsAdminOnlyForAdmin_viewOnlyForOwnerAndSupervisor_andHiddenForStaff() {
        val roleState = mutableStateOf(UserRole.ADMIN)
        val readOnlyState = mutableStateOf(false)

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = "Super Admin",
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = readOnlyState.value,
                    viewerRole = roleState.value,
                    dailyManualFullTotal = 15,
                    dailyManualEmptyTotal = 6,
                    dailyManualPendingTotal = 9,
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_daily_manual_sales_card"))
        composeRule.onNodeWithTag("admin_daily_manual_sales_card").assertIsDisplayed()
        composeRule.onNodeWithText("Full: 15 • Empty: 6 • Pending: 9").assertIsDisplayed()
        composeRule.onNodeWithText("ADMIN ONLY").assertIsDisplayed()
        // No duplicate Admin Manual Sales card
        composeRule.onNodeWithTag("admin_manual_sales_entry_card").assertDoesNotExist()

        // Owner sees card in VIEW ONLY mode
        roleState.value = UserRole.OWNER_VIEW
        readOnlyState.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_daily_manual_sales_card"))
        composeRule.onNodeWithTag("admin_daily_manual_sales_card").assertIsDisplayed()
        composeRule.onNodeWithText("VIEW ONLY").assertIsDisplayed()

        // Supervisor sees card in VIEW ONLY mode
        roleState.value = UserRole.SUPERVISOR
        readOnlyState.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_daily_manual_sales_card"))
        composeRule.onNodeWithTag("admin_daily_manual_sales_card").assertIsDisplayed()
        composeRule.onNodeWithText("VIEW ONLY").assertIsDisplayed()

        // Staff must NEVER see Daily Manual Sales card
        roleState.value = UserRole.STAFF
        readOnlyState.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_daily_manual_sales_card").assertDoesNotExist()
    }

    @Test
    fun composeUi_multiProductDeliveryReturn_autoPending_settlePending_reports_andHistory(): Unit = runBlocking {
        val allProds = db.productDao().getAllProductsOnce()
        val staff = listOf(staffUser, secondStaffUser)

        composeRule.setContent {
            val entriesState = remember { mutableStateListOf<DailyManualStaffEntryEntity>() }
            ConcordGasTheme {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.ADMIN,
                    isReadOnly = false,
                    initialDate = testDate,
                    products = allProds,
                    storeRows = emptyList(),
                    allTransactions = emptyList(),
                    staffUsers = staff,
                    adminUser = adminUser,
                    staffEntries = entriesState,
                    onSaveStaffDeliveryAndReturn = { date, staffId, lines, remarks, onSaved ->
                        val res = runBlocking {
                            coordinator.saveStaffDeliveryAndReturnAtomic(adminUser, date, staffId, lines, remarks)
                        }
                        if (res is DailyManualSalesResult.Success) {
                            entriesState.clear()
                            entriesState.addAll(runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() })
                            onSaved()
                        }
                    },
                    onSettlePendingEmpty = { date, staffId, cat, gasType, qty, remarks, onSettled ->
                        val res = runBlocking {
                            coordinator.settlePendingEmptyAtomic(adminUser, date, staffId, cat, gasType, qty, remarks)
                        }
                        if (res is DailyManualSalesResult.Success) {
                            entriesState.clear()
                            entriesState.addAll(runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() })
                            onSettled()
                        }
                    },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Verify cleaned screen has exact 4 tabs (Entry, Pending Empty, Reports, History) — no duplicate Return tab
        composeRule.onNodeWithTag("daily_manual_tab_entry").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_reports").assertExists()
        composeRule.onNodeWithTag("daily_manual_tab_history").assertExists()
        composeRule.onNodeWithTag("daily_manual_tab_return").assertDoesNotExist()

        // Enter LPG 11 KG: Full = 10, Empty = 6 -> live Pending: 4
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_full_qty_lpg_11_kg"))
        composeRule.onNodeWithTag("daily_manual_full_qty_lpg_11_kg").performTextInput("10")
        composeRule.onNodeWithTag("daily_manual_empty_qty_lpg_11_kg").performTextInput("6")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_pending_pill_lpg_11_kg").assertIsDisplayed()

        // Enter 48 CFT Small -> Oxygen 48: Full = 5, Empty = 2 -> live Pending: 3
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_full_qty_small_48_cft_oxygen_48"))
        composeRule.onNodeWithTag("daily_manual_full_qty_small_48_cft_oxygen_48").performTextInput("5")
        composeRule.onNodeWithTag("daily_manual_empty_qty_small_48_cft_oxygen_48").performTextInput("2")

        // Save multi-product transaction
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_sales_save_btn"))
        composeRule.onNodeWithTag("daily_manual_sales_save_btn").performClick()
        composeRule.waitForIdle()

        // Switch to Pending Empty tab -> see 11 KG (Pending 4) & Oxygen 48 (Pending 3)
        composeRule.onNodeWithTag("daily_manual_tab_pending").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_pending_card_${staffUser.id}_11_kg").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_pending_card_${staffUser.id}_oxygen_48").assertIsDisplayed()

        // Settle 2 of the 4 pending 11 KG empties
        composeRule.onNodeWithTag("daily_manual_settle_btn_${staffUser.id}_11_kg").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_pending_list")
            .performScrollToNode(hasTestTag("daily_manual_settle_qty_input"))
        composeRule.onNodeWithTag("daily_manual_settle_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_settle_qty_input").performTextClearance()
        composeRule.onNodeWithTag("daily_manual_settle_qty_input").performTextInput("2")
        composeRule.onNodeWithTag("daily_manual_pending_list")
            .performScrollToNode(hasTestTag("daily_manual_settle_confirm_btn"))
        composeRule.onNodeWithTag("daily_manual_settle_confirm_btn").performClick()
        composeRule.waitForIdle()

        // Verify Settlement History shows the recorded return
        composeRule.onNodeWithTag("daily_manual_pending_list")
            .performScrollToNode(hasTestTag("daily_manual_settlement_history_section"))
        composeRule.onNodeWithText("Settlement History (1)").assertIsDisplayed()

        // Switch to Reports tab -> verify Staff-wise, Product-wise pending, Total pending, and Date-wise history
        composeRule.onNodeWithTag("daily_manual_tab_reports").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("report_daily_full_total_card").assertIsDisplayed()
        composeRule.onNodeWithTag("report_daily_empty_total_card").assertIsDisplayed()
        composeRule.onNodeWithTag("report_total_pending_card").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_reports_list")
            .performScrollToNode(hasTestTag("report_staff_wise_card"))
        composeRule.onNodeWithTag("report_staff_wise_card").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_reports_list")
            .performScrollToNode(hasTestTag("report_product_wise_pending_card"))
        composeRule.onNodeWithTag("report_product_wise_pending_card").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_reports_list")
            .performScrollToNode(hasTestTag("report_date_wise_card"))
        composeRule.onNodeWithTag("report_date_wise_card").assertIsDisplayed()

        // Switch to History tab -> verify entries are displayed
        composeRule.onNodeWithTag("daily_manual_tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_history_list").assertIsDisplayed()
        composeRule.onNodeWithText(testDate).assertIsDisplayed()
    }

    @Test
    fun adminEditAndDeleteDailyManualSale_updatesAndRestoresStoreStockAtomically() = runBlocking {
        val saveRes = coordinator.saveDailyManualSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            lines = listOf(
                DailyManualSaleLineInput(oxygenId, 25),
                DailyManualSaleLineInput(argonId, 8)
            ),
            remarks = "Initial entry"
        ) as DailyManualSalesResult.Success

        val oxygenTx = saveRes.affectedTransactions.first { it.productId == oxygenId }
        val argonTx = saveRes.affectedTransactions.first { it.productId == argonId }

        val editRes = coordinator.updateDailyManualSaleAtomic(
            actor = adminUser,
            transactionId = oxygenTx.id,
            newBusinessDate = "2026-12-14",
            newProductId = oxygenId,
            newQuantity = 20,
            newRemarks = "Corrected total"
        )
        assertTrue(editRes is DailyManualSalesResult.Success)

        var openings = db.openingStockDao().getAllOpeningsOnce()
        var allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(80, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).first)

        val deleteRes = coordinator.deleteDailyManualSaleAtomic(adminUser, argonTx.id)
        assertTrue(deleteRes is DailyManualSalesResult.Success)
        openings = db.openingStockDao().getAllOpeningsOnce()
        allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(100, StockCalculator.currentStoreBalance(argonId, openings, allTxs).first)
    }

    @Test
    fun migration33To34_preservesExistingDataAndCreatesDailyManualTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_33_34_test.db"
        context.deleteDatabase(dbName)

        val openHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(33) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS admin_manual_sales (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                invoiceKey TEXT NOT NULL,
                                businessDate TEXT NOT NULL,
                                saleTimestampMs INTEGER NOT NULL,
                                staffId INTEGER NOT NULL,
                                staffName TEXT NOT NULL,
                                customerName TEXT NOT NULL,
                                totalFullDelivered INTEGER NOT NULL,
                                totalEmptyCollected INTEGER NOT NULL,
                                totalAmountAed REAL NOT NULL,
                                status TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO admin_manual_sales (
                                invoiceKey, businessDate, saleTimestampMs, staffId, staffName,
                                customerName, totalFullDelivered, totalEmptyCollected, totalAmountAed, status
                            ) VALUES ('INV_OLD_1', '2026-12-01', 1700000000000, 1, 'Admin', 'Legacy Client', 5, 2, 450.0, 'ACTIVE')
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = openHelper.writableDatabase
        ConcordDatabase.MIGRATION_33_34.migrate(rawDb)

        rawDb.query("SELECT customerName, totalAmountAed FROM admin_manual_sales WHERE invoiceKey = 'INV_OLD_1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Legacy Client", cursor.getString(0))
            assertEquals(450.0, cursor.getDouble(1), 0.01)
        }

        listOf(
            "daily_manual_staff_entries",
            "daily_manual_return_submissions",
            "daily_manual_entry_audit_logs"
        ).forEach { table ->
            rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use { cursor ->
                assertTrue("Expected table $table to exist after MIGRATION_33_34", cursor.moveToFirst())
            }
        }

        rawDb.close()
        openHelper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun roomRealUpgradeFromV33ToV34_passesFullSchemaValidationAndPreservesRecords() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "real_room_v33_to_v34_upgrade_test.db"
        context.deleteDatabase(dbName)

        val initialDb = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        initialDb.ensureSeeded()
        val seededUsersBefore = initialDb.userDao().getAllUsersOnce()
        assertTrue(seededUsersBefore.isNotEmpty())
        val raw = initialDb.openHelper.writableDatabase
        raw.execSQL("DROP TABLE IF EXISTS `daily_manual_staff_entries`")
        raw.execSQL("DROP TABLE IF EXISTS `daily_manual_return_submissions`")
        raw.execSQL("DROP TABLE IF EXISTS `daily_manual_entry_audit_logs`")
        raw.execSQL("PRAGMA user_version = 33")
        initialDb.close()

        val upgradedDb = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .addMigrations(
                ConcordDatabase.MIGRATION_33_34,
                ConcordDatabase.MIGRATION_34_35,
                ConcordDatabase.MIGRATION_35_36
            )
            .allowMainThreadQueries()
            .build()
        try {
            val usersAfter = upgradedDb.userDao().getAllUsersOnce()
            assertEquals(seededUsersBefore.size, usersAfter.size)
            assertEquals(0, upgradedDb.dailyManualSalesDao().getAllEntriesOnce().size)
        } finally {
            upgradedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun appViewModelStartupAndDailyManualOverlayHost_initializesAndOpensCleanlyWithoutCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vmDb = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        val repository = com.example.data.repository.InventoryRepository(vmDb, cloudSync = null)
        val backupManager = com.example.export.BackupManager(vmDb)
        val store = androidx.lifecycle.ViewModelStore()
        val mounted = mutableStateOf(true)
        try {
            val viewModel = androidx.lifecycle.ViewModelProvider(
                store,
                com.example.ui.viewmodel.AppViewModel.Factory(
                    repository = repository,
                    backupManager = backupManager,
                    cloudSync = null,
                    sessionPreferences = null,
                    driveBackupManager = null,
                    appContext = context,
                    gmailVerificationManager = null
                )
            )[com.example.ui.viewmodel.AppViewModel::class.java]

            val adminSession = com.example.data.model.AuthSession(
                user = adminUser,
                assignedVehicle = null
            )

            composeRule.setContent {
                if (mounted.value) {
                    ConcordGasTheme(darkTheme = false) {
                        com.example.ui.screens.AdminDailyManualSalesOverlayHost(
                            viewModel = viewModel,
                            session = adminSession,
                            selectedDate = testDate
                        )
                    }
                }
            }
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                viewModel.isInitialized.value
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("daily_manual_tab_entry").assertDoesNotExist()
            assertNotNull(viewModel.dailyManualReportSnapshot.value)
        } finally {
            mounted.value = false
            composeRule.waitForIdle()
            store.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vmDb.close()
        }
    }
}
