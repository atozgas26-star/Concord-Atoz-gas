package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.DailyManualSalesReportEngine
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.DailyManualSalesResult
import com.example.data.repository.InventoryRepository
import com.example.data.repository.NightSalesClosingLineInput
import com.example.ui.screens.AdminDailyManualSalesScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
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
import java.util.Calendar

/**
 * Comprehensive Robolectric verification covering all 15 required C&A GAS Stock Synchronization
 * and Admin-Only Daily Manual Night Closing scenarios, plus Multi-Shift Daily Loading and
 * Safe Category Management.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class StockSyncAndManualClosingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: AdminDailyManualSalesCoordinator

    private lateinit var admin: UserAccountEntity
    private lateinit var allSevenStaff: List<UserAccountEntity>
    private lateinit var allSevenVehicles: List<VehicleEntity>
    private lateinit var staffA: UserAccountEntity
    private lateinit var vehicleA: VehicleEntity
    private lateinit var staffB: UserAccountEntity
    private lateinit var vehicleB: VehicleEntity

    private lateinit var allProducts: List<ProductEntity>
    private lateinit var allCategories: List<ProductCategoryEntity>

    private lateinit var oxygen: ProductEntity
    private lateinit var acetylene: ProductEntity
    private lateinit var argon: ProductEntity
    private lateinit var argonMix: ProductEntity
    private lateinit var co220: ProductEntity
    private lateinit var co230: ProductEntity
    private lateinit var nitrogen: ProductEntity
    private lateinit var lpg22: ProductEntity
    private lateinit var mcg22: ProductEntity
    private lateinit var small48Oxygen: ProductEntity

    private val day1 = "2026-12-15"
    private val day2 = "2026-12-16"

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.ensureSeeded()
        repository = InventoryRepository(db, cloudSync = null)
        coordinator = repository.adminDailyManualSalesCoordinator

        val users = db.userDao().getAllUsersOnce()
        admin = users.first { it.role == UserRole.ADMIN }
        allSevenStaff = users.filter { it.role == UserRole.STAFF && it.isActive }
        allSevenVehicles = db.vehicleDao().getAllVehiclesOnce().filter { it.isActive }

        assertEquals("C&A GAS must preserve all 7 staff accounts", 7, allSevenStaff.size)
        assertEquals("C&A GAS must preserve all 7 staff vehicles", 7, allSevenVehicles.size)

        staffA = allSevenStaff[0]
        vehicleA = allSevenVehicles.first { it.staffUserId == staffA.id }
        staffB = allSevenStaff[1]
        vehicleB = allSevenVehicles.first { it.staffUserId == staffB.id }

        allCategories = db.productCategoryDao().getAllOnce()
        allProducts = db.productDao().getAllProductsOnce()

        oxygen = allProducts.first { it.name.equals("Oxygen", ignoreCase = true) }
        acetylene = allProducts.first { it.name.equals("Acetylene", ignoreCase = true) }
        argon = allProducts.first { it.name.equals("Argon", ignoreCase = true) }
        argonMix = allProducts.first { it.name.equals("Argon Mix", ignoreCase = true) }
        co220 = allProducts.first { it.name.equals("CO2 20 KG", ignoreCase = true) }
        co230 = allProducts.first { it.name.equals("CO2 30 KG", ignoreCase = true) }
        nitrogen = allProducts.first { it.name.equals("Nitrogen", ignoreCase = true) }
        lpg22 = allProducts.first { it.category == ProductCategory.COOKING_GAS && it.name.equals("22 KG", ignoreCase = true) }
        mcg22 = allProducts.first { it.category == ProductCategory.MCG_CUTTING_GAS && it.name.equals("MCG 22 KG", ignoreCase = true) }
        small48Oxygen = allProducts.first { it.category == ProductCategory.SMALL_48_CFT && it.name.contains("Oxygen", ignoreCase = true) }

        // Seed Main Store Opening Full = 50, Empty = 0 for all products
        allProducts.forEach { prod ->
            db.openingStockDao().upsert(
                OpeningStockEntity(
                    scope = "STORE",
                    vehicleId = 0L,
                    productId = prod.id,
                    openingFull = 50,
                    openingEmpty = 0
                )
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun timeOnDate(hourOfDay: Int): Long {
        return Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, hourOfDay, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Scenarios 1–12:
     * 1. Load 10 Full Oxygen from Main Store to Staff A (split across Morning 4 + Afternoon 3 + Evening 3 = 10).
     * 2. Verify Main Store Full Oxygen decreases by 10 (50 -> 40).
     * 3. Verify Staff A Vehicle Full Oxygen increases by 10 (0 -> 10).
     * 4. Record Staff A customer sale of 8 Full Oxygen in Night Closing.
     * 5. Verify Staff A Vehicle Full Oxygen decreases by 8 (10 -> 2) AND Main Store Full remains 40 (never double-deducted!).
     * 6. Record 8 Empty Oxygen collected from customers.
     * 7. Verify Staff A Vehicle Empty Oxygen increases by 8 (0 -> 8) and Store Empty remains 0.
     * 8. Admin receives 5 Empty Oxygen from Staff A at Main Store.
     * 9. Verify Staff A Vehicle Empty Oxygen decreases by 5 (8 -> 3).
     * 10. Verify Main Store Empty Oxygen increases by 5 (0 -> 5).
     * 11. Verify remaining Staff A Empty Pending = 3.
     * 12. Verify next day (day2) Opening Stock carries forward automatically:
     *     Vehicle A Opening Full = 2, Opening Empty = 3; Store Opening Full = 40, Opening Empty = 5.
     */
    @Test
    fun scenarios1To12_masterStockSync_multiShiftLoading_nightClosing_andNextDayCarryForward() = runBlocking {
        // Scenario 1: Load 10 Full Oxygen across Morning (4), Afternoon (3), Evening (3)
        val loadMorning = repository.recordTransaction(
            businessDate = day1,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = oxygen.id,
            vehicleId = vehicleA.id,
            actor = admin,
            quantity = 4,
            notes = "Morning loading",
            idempotencyKey = "LOAD_OXY_M_1",
            timestampOverrideMs = timeOnDate(8)
        )
        val loadAfternoon = repository.recordTransaction(
            businessDate = day1,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = oxygen.id,
            vehicleId = vehicleA.id,
            actor = admin,
            quantity = 3,
            notes = "Afternoon loading",
            idempotencyKey = "LOAD_OXY_A_1",
            timestampOverrideMs = timeOnDate(14)
        )
        val loadEvening = repository.recordTransaction(
            businessDate = day1,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = oxygen.id,
            vehicleId = vehicleA.id,
            actor = admin,
            quantity = 3,
            notes = "Evening loading",
            idempotencyKey = "LOAD_OXY_E_1",
            timestampOverrideMs = timeOnDate(18)
        )
        assertTrue(loadMorning is OperationResult.Success)
        assertTrue(loadAfternoon is OperationResult.Success)
        assertTrue(loadEvening is OperationResult.Success)

        var openings = db.openingStockDao().getAllOpeningsOnce()
        var txs = db.transactionDao().getAllTransactionsOnce()

        // Scenarios 2 & 3: Main Store Full = 40, Vehicle A Full = 10
        assertEquals(40 to 0, StockCalculator.currentStoreBalance(oxygen.id, openings, txs))
        assertEquals(10 to 0, StockCalculator.currentVehicleBalance(vehicleA.id, oxygen.id, openings, txs))

        // Verify automatic multi-shift loading breakdown before night closing
        val preClosingSnap = DailyManualSalesReportEngine.computeVehicleClosingSnapshot(
            businessDate = day1,
            staff = staffA,
            vehicle = vehicleA,
            categories = allCategories,
            products = allProducts,
            openings = openings,
            allTransactions = txs
        )
        val preOxyRow = preClosingSnap.rows.first { it.productId == oxygen.id }
        assertEquals(4, preOxyRow.morningLoading)
        assertEquals(3, preOxyRow.afternoonLoading)
        assertEquals(3, preOxyRow.eveningLoading)
        assertEquals(10, preOxyRow.totalDailyLoading)
        assertEquals(10, preOxyRow.closingFull)

        // Scenarios 4, 5, 6, 7: Record 8 Full Oxygen sold & 8 Empty Oxygen collected from customers
        val nightSaleResult = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = listOf(
                NightSalesClosingLineInput(
                    productId = oxygen.id,
                    fullSoldQty = 8,
                    emptyCollectedQty = 8,
                    emptyReturnedToStoreQty = 0
                )
            ),
            confirmDailyClosing = false,
            remarks = "Night customer sales report",
            idempotencyKey = "NIGHT_SALE_DAY1_A"
        )
        assertTrue("Expected night sale success, got $nightSaleResult", nightSaleResult is DailyManualSalesResult.Success)

        txs = db.transactionDao().getAllTransactionsOnce()
        // Main Store Full MUST STILL BE 40 (NEVER double-deducted!), Store Empty still 0
        assertEquals(40 to 0, StockCalculator.currentStoreBalance(oxygen.id, openings, txs))
        // Staff A Vehicle: Full = 10 - 8 = 2; Empty = 0 + 8 = 8
        assertEquals(2 to 8, StockCalculator.currentVehicleBalance(vehicleA.id, oxygen.id, openings, txs))

        // Scenarios 8, 9, 10, 11: Admin physically receives 5 Empty Oxygen from Staff A into Main Store
        val receiveEmptyResult = coordinator.receiveVehicleEmptyReturnAtStoreAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            productId = oxygen.id,
            quantity = 5,
            remarks = "5 empty oxygen received at store",
            idempotencyKey = "RECV_EMPTY_DAY1_A"
        )
        assertTrue("Expected empty receipt success, got $receiveEmptyResult", receiveEmptyResult is DailyManualSalesResult.Success)

        // Confirm daily closing for day1
        val confirmClosingResult = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = emptyList(),
            confirmDailyClosing = true,
            remarks = "Day 1 closing confirmed"
        )
        assertTrue(confirmClosingResult is DailyManualSalesResult.Success)

        txs = db.transactionDao().getAllTransactionsOnce()
        val submissions = db.dailyManualSalesDao().getAllReturnSubmissionsOnce()
        // Scenario 9: Vehicle A Empty = 8 - 5 = 3; Full = 2
        assertEquals(2 to 3, StockCalculator.currentVehicleBalance(vehicleA.id, oxygen.id, openings, txs))
        // Scenario 10: Main Store Full = 40, Main Store Empty = 0 + 5 = 5
        assertEquals(40 to 5, StockCalculator.currentStoreBalance(oxygen.id, openings, txs))

        // Scenario 11: Staff A Pending Empty = 3 (and Staff B unaffected = 0)
        val allStaffPending = DailyManualSalesReportEngine.computeAllStaffVehiclePendingEmpty(
            staffUsers = allSevenStaff,
            vehicles = allSevenVehicles,
            categories = allCategories,
            products = allProducts,
            openings = openings,
            allTransactions = txs
        )
        val staffAOxyPending = allStaffPending.first { it.staffId == staffA.id && it.productId == oxygen.id }
        assertEquals(3, staffAOxyPending.pendingEmptyBalance)
        assertEquals(8, staffAOxyPending.totalEmptyCollected)
        assertEquals(5, staffAOxyPending.totalEmptyReturnedToStore)
        assertFalse(allStaffPending.any { it.staffId == staffB.id })

        // Scenario 12: Next Day (day2) Opening Stock carries forward automatically
        val day2VehicleSnap = DailyManualSalesReportEngine.computeVehicleClosingSnapshot(
            businessDate = day2,
            staff = staffA,
            vehicle = vehicleA,
            categories = allCategories,
            products = allProducts,
            openings = openings,
            allTransactions = txs,
            returnSubmissions = submissions
        )
        val day2OxyRow = day2VehicleSnap.rows.first { it.productId == oxygen.id }
        assertEquals(2, day2OxyRow.openingFull)
        assertEquals(3, day2OxyRow.openingEmpty)
        assertEquals(0, day2OxyRow.totalDailyLoading)
        assertEquals(2, day2OxyRow.closingFull)
        assertEquals(3, day2OxyRow.closingEmpty)
        assertFalse(day2VehicleSnap.isDailyClosingConfirmed)

        // Verify Main Store day2 Opening also carries forward (40 Full, 5 Empty)
        val day2StoreRows = StockCalculator.calculateStoreRowsForDate(day2, allProducts, openings, txs)
        val day2StoreOxy = day2StoreRows.first { it.product.id == oxygen.id }
        assertEquals(40, day2StoreOxy.openingFull)
        assertEquals(5, day2StoreOxy.openingEmpty)
    }

    /**
     * Scenario 13: Verify Staff cannot access Daily Manual Entry (Coordinator + UI).
     */
    @Test
    fun scenario13_staffBlockedFromDailyManualEntryInCoordinatorAndUi() = runBlocking {
        assertFalse(AdminDailyManualSalesCoordinator.canViewDailyManualSales(UserRole.STAFF))
        assertFalse(AdminDailyManualSalesCoordinator.canWriteDailyManualSales(UserRole.STAFF))

        val nightBlocked = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = staffA,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = listOf(NightSalesClosingLineInput(oxygen.id, fullSoldQty = 1)),
            confirmDailyClosing = true
        )
        assertTrue("Staff must be blocked from Night Sales Closing", nightBlocked is DailyManualSalesResult.PermissionDenied)

        val receiveBlocked = coordinator.receiveVehicleEmptyReturnAtStoreAtomic(
            actor = staffA,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            productId = oxygen.id,
            quantity = 1
        )
        assertTrue("Staff must be blocked from receiving empties at store", receiveBlocked is DailyManualSalesResult.PermissionDenied)

        composeRule.setContent {
            ConcordGasTheme {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.STAFF,
                    isReadOnly = true,
                    initialDate = day1,
                    products = allProducts,
                    categories = allCategories,
                    vehicles = allSevenVehicles,
                    openings = emptyList(),
                    storeRows = emptyList(),
                    allTransactions = emptyList(),
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_sales_access_denied").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_entry").assertDoesNotExist()
        composeRule.onNodeWithTag("vehicle_night_closing_list").assertDoesNotExist()
    }

    /**
     * Scenario 14: Verify ALL categories & products (LPG Arab Gas & Emirates Gas kept separate,
     * Oxygen, Acetylene, Argon, Argon Mix, CO2 20 KG, CO2 30 KG, Nitrogen, 48 CFT Small, MCG,
     * plus dynamically added custom category/product) work independently with ZERO cross-contamination,
     * AND verify Safe Category Management (archive when products/history exist, delete when empty).
     */
    @Test
    fun scenario14_allCategoriesAndProductsIndependent_includingLpgBrandsAndDynamicCategoryCrud() = runBlocking {
        // Admin adds a new custom category + product dynamically
        val createCatRes = repository.createCategory(
            name = "SPECIALTY GAS",
            description = "Helium & Calibration cylinders",
            iconKey = "INDUSTRIAL",
            categoryType = "CUSTOM",
            isActive = true,
            actor = admin
        )
        assertTrue(createCatRes is OperationResult.Success)
        val specialtyCat = db.productCategoryDao().getAllOnce().first { it.name == "SPECIALTY GAS" }

        val addProdRes = repository.addProduct(
            category = ProductCategory.INDUSTRIAL_GAS,
            name = "Helium 47L",
            cylinderSizeKg = "47L",
            categoryId = specialtyCat.id,
            actor = admin
        )
        assertTrue(addProdRes is OperationResult.Success)
        val helium = db.productDao().getAllProductsOnce().first { it.name == "Helium 47L" }
        db.openingStockDao().upsert(
            OpeningStockEntity(scope = "STORE", vehicleId = 0L, productId = helium.id, openingFull = 20, openingEmpty = 0)
        )

        // Load distinct quantities across all product families onto Vehicle A
        val loadPlan = listOf(
            lpg22 to 10,
            oxygen to 6,
            acetylene to 5,
            argon to 4,
            argonMix to 4,
            co220 to 3,
            co230 to 3,
            nitrogen to 5,
            small48Oxygen to 6,
            mcg22 to 4,
            helium to 5
        )
        loadPlan.forEachIndexed { idx, (prod, qty) ->
            val res = repository.recordTransaction(
                businessDate = day1,
                type = TransactionType.VEHICLE_FULL_RECEIVED,
                productId = prod.id,
                vehicleId = vehicleA.id,
                actor = admin,
                quantity = qty,
                notes = "Load ${prod.name}",
                idempotencyKey = "MULTI_LOAD_$idx"
            )
            assertTrue("Load failed for ${prod.name}: $res", res is OperationResult.Success)
        }

        // Sell Arab Gas 22 KG (4) and Emirates Gas 22 KG (3) SEPARATELY, plus Industrial/Small/MCG/Custom Helium
        val closingRes = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = listOf(
                NightSalesClosingLineInput(lpg22.id, brand = "Arab Gas", fullSoldQty = 4, emptyCollectedQty = 4, emptyReturnedToStoreQty = 2),
                NightSalesClosingLineInput(lpg22.id, brand = "Emirates Gas", fullSoldQty = 3, emptyCollectedQty = 3, emptyReturnedToStoreQty = 1),
                NightSalesClosingLineInput(oxygen.id, fullSoldQty = 5, emptyCollectedQty = 5, emptyReturnedToStoreQty = 3),
                NightSalesClosingLineInput(acetylene.id, fullSoldQty = 2, emptyCollectedQty = 2, emptyReturnedToStoreQty = 2),
                NightSalesClosingLineInput(argon.id, fullSoldQty = 3, emptyCollectedQty = 3, emptyReturnedToStoreQty = 1),
                NightSalesClosingLineInput(argonMix.id, fullSoldQty = 1, emptyCollectedQty = 1, emptyReturnedToStoreQty = 0),
                NightSalesClosingLineInput(co220.id, fullSoldQty = 2, emptyCollectedQty = 2, emptyReturnedToStoreQty = 2),
                NightSalesClosingLineInput(co230.id, fullSoldQty = 1, emptyCollectedQty = 1, emptyReturnedToStoreQty = 1),
                NightSalesClosingLineInput(nitrogen.id, fullSoldQty = 4, emptyCollectedQty = 4, emptyReturnedToStoreQty = 2),
                NightSalesClosingLineInput(small48Oxygen.id, fullSoldQty = 3, emptyCollectedQty = 3, emptyReturnedToStoreQty = 1),
                NightSalesClosingLineInput(mcg22.id, fullSoldQty = 2, emptyCollectedQty = 2, emptyReturnedToStoreQty = 1),
                NightSalesClosingLineInput(helium.id, fullSoldQty = 3, emptyCollectedQty = 3, emptyReturnedToStoreQty = 2)
            ),
            confirmDailyClosing = true,
            remarks = "Full catalog night closing"
        )
        assertTrue("Expected multi-category closing success, got $closingRes", closingRes is DailyManualSalesResult.Success)

        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        val updatedCats = db.productCategoryDao().getAllOnce()
        val updatedProds = db.productDao().getAllProductsOnce()

        // Verify LPG Arab Gas and Emirates Gas splits are NEVER combined in reporting
        val snap = DailyManualSalesReportEngine.computeVehicleClosingSnapshot(
            businessDate = day1,
            staff = staffA,
            vehicle = vehicleA,
            categories = updatedCats,
            products = updatedProds,
            openings = openings,
            allTransactions = txs
        )
        val lpgRow = snap.rows.first { it.productId == lpg22.id }
        assertEquals(3, lpgRow.closingFull) // 10 - (4 + 3) = 3
        assertEquals(4, lpgRow.closingEmpty) // (4 + 3) - (2 + 1) = 4
        assertEquals(2, lpgRow.lpgBrandSplits.size)
        val arabSplit = lpgRow.lpgBrandSplits.first { it.brandName == "Arab Gas" }
        val emiratesSplit = lpgRow.lpgBrandSplits.first { it.brandName == "Emirates Gas" }
        assertEquals(4, arabSplit.fullSold)
        assertEquals(2, arabSplit.emptyReturnedToStore)
        assertEquals(3, emiratesSplit.fullSold)
        assertEquals(1, emiratesSplit.emptyReturnedToStore)

        // Verify Argon vs Argon Mix, CO2 20 KG vs CO2 30 KG, Oxygen vs 48 CFT Oxygen, MCG, and custom Helium are 100% independent
        assertEquals(1 to 2, StockCalculator.currentVehicleBalance(vehicleA.id, oxygen.id, openings, txs))
        assertEquals(3 to 2, StockCalculator.currentVehicleBalance(vehicleA.id, small48Oxygen.id, openings, txs))
        assertEquals(1 to 2, StockCalculator.currentVehicleBalance(vehicleA.id, argon.id, openings, txs))
        assertEquals(3 to 1, StockCalculator.currentVehicleBalance(vehicleA.id, argonMix.id, openings, txs))
        assertEquals(1 to 0, StockCalculator.currentVehicleBalance(vehicleA.id, co220.id, openings, txs))
        assertEquals(2 to 0, StockCalculator.currentVehicleBalance(vehicleA.id, co230.id, openings, txs))
        assertEquals(2 to 1, StockCalculator.currentVehicleBalance(vehicleA.id, mcg22.id, openings, txs))
        assertEquals(2 to 1, StockCalculator.currentVehicleBalance(vehicleA.id, helium.id, openings, txs))
        assertEquals(15 to 2, StockCalculator.currentStoreBalance(helium.id, openings, txs))

        // Safe Category Management: deleting a category WITH products & history MUST archive (isActive = false), NEVER delete!
        val archiveRes = repository.deleteOrArchiveCategory(specialtyCat.id, admin)
        assertTrue(archiveRes is OperationResult.Success)
        val archivedCat = db.productCategoryDao().getById(specialtyCat.id)
        assertTrue("Category with history must remain in DB (archived)", archivedCat != null && !archivedCat.isActive)

        // Safe Category Management: deleting an EMPTY unused custom category permanently deletes it
        repository.createCategory(name = "TEMP EMPTY CAT", actor = admin)
        val emptyCat = db.productCategoryDao().getAllOnce().first { it.name == "TEMP EMPTY CAT" }
        val delEmptyRes = repository.deleteOrArchiveCategory(emptyCat.id, admin)
        assertTrue(delEmptyRes is OperationResult.Success)
        assertTrue("Empty custom category should be cleanly deleted", db.productCategoryDao().getById(emptyCat.id) == null)
    }

    /**
     * Scenario 15: Verify duplicate loading, duplicate night sales, duplicate empty return,
     * duplicate daily closing, and negative-stock attempts are ALL strictly blocked.
     */
    @Test
    fun scenario15_duplicateTransactionsAndNegativeStockStrictlyBlocked() = runBlocking {
        // 1. Duplicate Store -> Vehicle Loading with same idempotencyKey MUST be blocked
        val load1 = repository.recordTransaction(
            businessDate = day1,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = oxygen.id,
            vehicleId = vehicleA.id,
            actor = admin,
            quantity = 10,
            notes = "Initial load",
            idempotencyKey = "DUP_LOAD_KEY_01"
        )
        assertTrue(load1 is OperationResult.Success)

        val loadDup = repository.recordTransaction(
            businessDate = day1,
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = oxygen.id,
            vehicleId = vehicleA.id,
            actor = admin,
            quantity = 10,
            notes = "Duplicate retry",
            idempotencyKey = "DUP_LOAD_KEY_01"
        )
        assertTrue("Duplicate loading must be blocked", loadDup is OperationResult.ValidationError)

        // Stock must reflect ONLY 10 loaded (NOT 20!)
        val openings = db.openingStockDao().getAllOpeningsOnce()
        assertEquals(40 to 0, StockCalculator.currentStoreBalance(oxygen.id, openings, db.transactionDao().getAllTransactionsOnce()))
        assertEquals(10 to 0, StockCalculator.currentVehicleBalance(vehicleA.id, oxygen.id, openings, db.transactionDao().getAllTransactionsOnce()))

        // 2. Negative Vehicle Full Stock attempt (selling 15 when vehicle has 10) MUST be blocked
        val overSell = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = listOf(NightSalesClosingLineInput(oxygen.id, fullSoldQty = 15, emptyCollectedQty = 15))
        )
        assertTrue("Over-selling vehicle full stock must fail", overSell is DailyManualSalesResult.InsufficientStock)

        // 3. Negative Vehicle Empty Stock attempt (returning 5 empties when vehicle has 0) MUST be blocked
        val overReturn = coordinator.receiveVehicleEmptyReturnAtStoreAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            productId = oxygen.id,
            quantity = 5
        )
        assertTrue("Returning more empties than vehicle holds must fail", overReturn is DailyManualSalesResult.InsufficientStock)

        // 4. Duplicate Night Sales Closing with same idempotencyKey MUST be blocked
        val sale1 = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = listOf(NightSalesClosingLineInput(oxygen.id, fullSoldQty = 4, emptyCollectedQty = 4, emptyReturnedToStoreQty = 2)),
            confirmDailyClosing = true,
            idempotencyKey = "DUP_CLOSING_KEY_01"
        )
        assertTrue(sale1 is DailyManualSalesResult.Success)

        val saleDupKey = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = listOf(NightSalesClosingLineInput(oxygen.id, fullSoldQty = 4, emptyCollectedQty = 4, emptyReturnedToStoreQty = 2)),
            confirmDailyClosing = false,
            idempotencyKey = "DUP_CLOSING_KEY_01"
        )
        assertTrue("Duplicate night sales key must be blocked", saleDupKey is DailyManualSalesResult.DuplicateBlocked)

        // 5. Duplicate Daily Vehicle Closing confirmation on same (date, staff, vehicle) MUST be blocked
        val dupClosingConfirm = coordinator.saveVehicleNightSalesAndClosingAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            lines = emptyList(),
            confirmDailyClosing = true
        )
        assertTrue("Duplicate daily closing confirmation must be blocked", dupClosingConfirm is DailyManualSalesResult.DuplicateBlocked)

        // 6. Duplicate Empty Return receipt with same idempotencyKey MUST be blocked
        val recv1 = coordinator.receiveVehicleEmptyReturnAtStoreAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            productId = oxygen.id,
            quantity = 1,
            idempotencyKey = "DUP_RECV_EMPTY_01"
        )
        assertTrue(recv1 is DailyManualSalesResult.Success)

        val recvDup = coordinator.receiveVehicleEmptyReturnAtStoreAtomic(
            actor = admin,
            businessDate = day1,
            staffId = staffA.id,
            vehicleId = vehicleA.id,
            productId = oxygen.id,
            quantity = 1,
            idempotencyKey = "DUP_RECV_EMPTY_01"
        )
        assertTrue("Duplicate empty receipt must be blocked", recvDup is DailyManualSalesResult.DuplicateBlocked)

        // Final stock integrity check: 10 loaded, 4 sold -> 6 Full; 4 collected, 2 + 1 returned -> 1 Empty; Store: 40 Full, 3 Empty
        val finalTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(6 to 1, StockCalculator.currentVehicleBalance(vehicleA.id, oxygen.id, openings, finalTxs))
        assertEquals(40 to 3, StockCalculator.currentStoreBalance(oxygen.id, openings, finalTxs))
    }
}
