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
import androidx.compose.runtime.mutableStateOf
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.DailyManualCatalog
import com.example.data.local.DailyManualEntryKind
import com.example.data.local.DailyManualGasCategory
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.DailyManualSalesReportEngine
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.StoreStockRow
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.DailyManualCatalogLineInput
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
    private var nitrogenId: Long = 0L
    private var co2Id: Long = 0L
    private var small48Id: Long = 0L
    private var lpg11Id: Long = 0L
    private var lpg44Id: Long = 0L
    private var mcg22Id: Long = 0L
    private var mcg44Id: Long = 0L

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
        oxygenId = productDao.insert(ProductEntity(name = "Oxygen", category = ProductCategory.INDUSTRIAL_GAS))
        acetyleneId = productDao.insert(ProductEntity(name = "Acetylene", category = ProductCategory.INDUSTRIAL_GAS))
        argonId = productDao.insert(ProductEntity(name = "Argon", category = ProductCategory.INDUSTRIAL_GAS))
        argonMixId = productDao.insert(ProductEntity(name = "Argon Mix", category = ProductCategory.INDUSTRIAL_GAS))
        nitrogenId = productDao.insert(ProductEntity(name = "Nitrogen", category = ProductCategory.INDUSTRIAL_GAS))
        co2Id = productDao.insert(ProductEntity(name = "CO2 20 KG", category = ProductCategory.INDUSTRIAL_GAS))
        small48Id = productDao.insert(ProductEntity(name = "Oxygen 48 CFT", category = ProductCategory.SMALL_48_CFT, cylinderSizeKg = "48 CFT"))
        lpg11Id = productDao.insert(ProductEntity(name = "11 KG", category = ProductCategory.COOKING_GAS, cylinderSizeKg = "11 KG"))
        lpg44Id = productDao.insert(ProductEntity(name = "44 KG", category = ProductCategory.COOKING_GAS, cylinderSizeKg = "44 KG"))
        mcg22Id = productDao.insert(ProductEntity(name = "MCG 22 KG", category = ProductCategory.MCG_CUTTING_GAS, cylinderSizeKg = "22 KG"))
        mcg44Id = productDao.insert(ProductEntity(name = "MCG 44 KG", category = ProductCategory.MCG_CUTTING_GAS, cylinderSizeKg = "44 KG"))

        // Seed opening Store Full = 100 and Store Empty = 20 for each gas product
        val openingDao = db.openingStockDao()
        listOf(
            oxygenId, acetyleneId, argonId, argonMixId, nitrogenId,
            co2Id, small48Id, lpg11Id, lpg44Id, mcg22Id, mcg44Id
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
    fun adminSavesMultiProductDailyTotals_deductsStoreStockAndRecordsHistory() = runBlocking {
        val result = coordinator.saveDailyManualSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            lines = listOf(
                DailyManualSaleLineInput(oxygenId, 25),
                DailyManualSaleLineInput(acetyleneId, 12),
                DailyManualSaleLineInput(argonId, 8),
                DailyManualSaleLineInput(nitrogenId, 15),
                DailyManualSaleLineInput(co2Id, 10)
            ),
            remarks = "End of day consolidated gas sales"
        )

        assertTrue("Expected Success but got $result", result is DailyManualSalesResult.Success)
        val saved = (result as DailyManualSalesResult.Success).affectedTransactions
        assertEquals(5, saved.size)

        val openings = db.openingStockDao().getAllOpeningsOnce()
        val allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(5, allTxs.count { AdminDailyManualSalesCoordinator.isDailyManualSaleTransaction(it) })

        assertEquals(75, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).first)
        assertEquals(88, StockCalculator.currentStoreBalance(acetyleneId, openings, allTxs).first)
        assertEquals(92, StockCalculator.currentStoreBalance(argonId, openings, allTxs).first)
        assertEquals(85, StockCalculator.currentStoreBalance(nitrogenId, openings, allTxs).first)
        assertEquals(90, StockCalculator.currentStoreBalance(co2Id, openings, allTxs).first)

        saved.forEach { tx ->
            assertEquals(testDate, tx.businessDate)
            assertEquals(TransactionType.STORE_FULL_DISPATCH_DIRECT, tx.type)
            assertEquals("End of day consolidated gas sales", tx.notes)
            assertEquals(null, tx.vehicleId)
        }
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
        assertTrue("Expected Success on edit but got $editRes", editRes is DailyManualSalesResult.Success)

        var openings = db.openingStockDao().getAllOpeningsOnce()
        var allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(80, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).first)
        val updatedOxygenTx = db.transactionDao().getTransactionById(oxygenTx.id)!!
        assertEquals("2026-12-14", updatedOxygenTx.businessDate)
        assertEquals("Corrected total", updatedOxygenTx.notes)

        val deleteRes = coordinator.deleteDailyManualSaleAtomic(
            actor = adminUser,
            transactionId = argonTx.id
        )
        assertTrue("Expected Success on delete but got $deleteRes", deleteRes is DailyManualSalesResult.Success)

        openings = db.openingStockDao().getAllOpeningsOnce()
        allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(100, StockCalculator.currentStoreBalance(argonId, openings, allTxs).first)
        assertEquals(1, allTxs.size)
    }

    @Test
    fun insufficientStoreStock_blocksAtomicBatchWithZeroPartialWrites() = runBlocking {
        val result = coordinator.saveDailyManualSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            lines = listOf(
                DailyManualSaleLineInput(oxygenId, 25),
                DailyManualSaleLineInput(co2Id, 150)
            )
        )

        assertTrue("Expected InsufficientStock but got $result", result is DailyManualSalesResult.InsufficientStock)
        assertEquals(0, db.transactionDao().getAllTransactionsOnce().size)
    }

    @Test
    fun nonAdminRoles_areStrictlyDeniedSaveEditAndDelete() = runBlocking {
        val seedRes = coordinator.saveDailyManualSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            lines = listOf(DailyManualSaleLineInput(oxygenId, 10))
        ) as DailyManualSalesResult.Success
        val txId = seedRes.affectedTransactions.first().id

        listOf(staffUser, ownerUser, supervisorUser, null).forEach { nonAdmin ->
            val saveRes = coordinator.saveDailyManualSalesAtomic(
                actor = nonAdmin,
                businessDate = testDate,
                lines = listOf(DailyManualSaleLineInput(argonId, 5))
            )
            assertTrue("Expected PermissionDenied for save by ${nonAdmin?.role}", saveRes is DailyManualSalesResult.PermissionDenied)

            val editRes = coordinator.updateDailyManualSaleAtomic(
                actor = nonAdmin,
                transactionId = txId,
                newBusinessDate = testDate,
                newProductId = oxygenId,
                newQuantity = 5,
                newRemarks = "Unauthorized"
            )
            assertTrue("Expected PermissionDenied for edit by ${nonAdmin?.role}", editRes is DailyManualSalesResult.PermissionDenied)

            val delRes = coordinator.deleteDailyManualSaleAtomic(
                actor = nonAdmin,
                transactionId = txId
            )
            assertTrue("Expected PermissionDenied for delete by ${nonAdmin?.role}", delRes is DailyManualSalesResult.PermissionDenied)
        }

        val txAfter = db.transactionDao().getTransactionById(txId)!!
        assertEquals(10, txAfter.quantity)
    }

    @Test
    fun uiRendersEntryAndHistoryForAdmin_andAccessDeniedForStaff() {
        val oxygen = ProductEntity(id = 1L, name = "Oxygen", category = ProductCategory.INDUSTRIAL_GAS)
        val storeRow = StoreStockRow(
            product = oxygen,
            openingFull = 100,
            fullPurchases = 0,
            fullReturns = 0,
            fullDispatch = 0,
            storeFullBalance = 100,
            openingEmpty = 20,
            emptyPurchases = 0,
            emptyReturnsToStore = 0,
            emptyDispatch = 0,
            storeEmptyBalance = 20
        )
        val recorded = StockTransactionEntity(
            id = 10L,
            businessDate = testDate,
            timestamp = 1_700_000_000_000L,
            type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
            productId = 1L,
            staffId = 1L,
            staffName = "Admin Master",
            quantity = 25,
            customerName = AdminDailyManualSalesCoordinator.DAILY_MANUAL_SALES_LABEL,
            notes = "Daily total",
            remoteId = "${AdminDailyManualSalesCoordinator.REMOTE_ID_PREFIX}test1"
        )

        var capturedLines: List<DailyManualSaleLineInput> = emptyList()
        var capturedRemarks = ""

        composeRule.setContent {
            ConcordGasTheme {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.ADMIN,
                    isReadOnly = false,
                    initialDate = testDate,
                    products = listOf(oxygen),
                    storeRows = listOf(storeRow),
                    allTransactions = listOf(recorded),
                    onSaveDailyManualSales = { _, lines, remarks, onSaved ->
                        capturedLines = lines
                        capturedRemarks = remarks
                        onSaved()
                    },
                    onUpdateDailyManualSale = { _, _, _, _, _, _ -> },
                    onDeleteDailyManualSale = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Daily Manual Sales Entry").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_qty_product_1"))
        composeRule.onNodeWithTag("daily_manual_qty_product_1").performTextInput("25")
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_remarks_input"))
        composeRule.onNodeWithTag("daily_manual_remarks_input").performTextInput("Afternoon close")
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_sales_save_btn"))
        composeRule.onNodeWithTag("daily_manual_sales_save_btn").performClick()
        composeRule.waitForIdle()

        assertEquals(1, capturedLines.size)
        assertEquals(25, capturedLines.first().quantity)
        assertEquals("Afternoon close", capturedRemarks)

        composeRule.onNodeWithTag("daily_manual_tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Oxygen – 25").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_sale_edit_10").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_sale_delete_10").assertIsDisplayed()
    }

    @Test
    fun uiBlocksStaffWithAccessDenied() {
        composeRule.setContent {
            ConcordGasTheme {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.STAFF,
                    isReadOnly = false,
                    initialDate = testDate,
                    products = emptyList(),
                    storeRows = emptyList(),
                    allTransactions = emptyList(),
                    onSaveDailyManualSales = { _, _, _, _ -> },
                    onUpdateDailyManualSale = { _, _, _, _, _, _ -> },
                    onDeleteDailyManualSale = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("daily_manual_sales_access_denied").assertIsDisplayed()
        composeRule.onNodeWithText("Admin Access Required").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // NEW CONSOLIDATED MODULE TESTS (STAFF FULL SALES + ONE-TIME RETURN + REPORTS + RBAC + MIGRATION)
    // -------------------------------------------------------------------------

    @Test
    fun staffWiseFullSales_supportsMultipleStaffCategoriesBrands_editDeleteAndAuditTrail() = runBlocking {
        // Verify exact catalog counts required by C&A GAS
        assertEquals(6, DailyManualCatalog.optionsForCategory(DailyManualGasCategory.LPG).size)
        assertEquals(8, DailyManualCatalog.optionsForCategory(DailyManualGasCategory.INDUSTRIAL_GAS).size)
        assertEquals(2, DailyManualCatalog.optionsForCategory(DailyManualGasCategory.MCG).size)

        val s1Res = coordinator.saveStaffFullSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_ARAB_GAS, "11 KG", 5),
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_EMIRATES_GAS, "44 KG", 3),
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 10),
                DailyManualCatalogLineInput(DailyManualGasCategory.MCG, "", "22 KG", 4)
            ),
            remarks = "Morning route"
        ) as DailyManualSalesResult.Success

        val s2Res = coordinator.saveStaffFullSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = secondStaffUser.id,
            lines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Argon Mix", 6),
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT Small", 7)
            ),
            remarks = "Industrial route"
        ) as DailyManualSalesResult.Success

        assertEquals(4, s1Res.affectedEntries.size)
        assertEquals(2, s2Res.affectedEntries.size)

        var openings = db.openingStockDao().getAllOpeningsOnce()
        var allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(95, StockCalculator.currentStoreBalance(lpg11Id, openings, allTxs).first)
        assertEquals(97, StockCalculator.currentStoreBalance(lpg44Id, openings, allTxs).first)
        assertEquals(90, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).first)
        assertEquals(96, StockCalculator.currentStoreBalance(mcg22Id, openings, allTxs).first)
        assertEquals(94, StockCalculator.currentStoreBalance(argonMixId, openings, allTxs).first)
        assertEquals(93, StockCalculator.currentStoreBalance(small48Id, openings, allTxs).first)

        // Admin edits Staff 1's Oxygen entry from 10 -> 12
        val oxygenEntry = s1Res.affectedEntries.first { it.gasType == "Oxygen" }
        val editRes = coordinator.updateStaffFullSaleEntryAtomic(
            actor = adminUser,
            entryId = oxygenEntry.id,
            newBusinessDate = testDate,
            newStaffId = staffUser.id,
            newCategory = DailyManualGasCategory.INDUSTRIAL_GAS,
            newBrand = "",
            newGasType = "Oxygen",
            newQuantity = 12,
            newRemarks = "Recounted 12",
            reason = "Updated delivery sheet"
        )
        assertTrue(editRes is DailyManualSalesResult.Success)

        // Admin deletes Staff 1's MCG 22 KG entry -> restores Store Full to 100
        val mcgEntry = s1Res.affectedEntries.first { it.parsedCategory == DailyManualGasCategory.MCG }
        val delRes = coordinator.deleteStaffFullSaleEntryAtomic(
            actor = adminUser,
            entryId = mcgEntry.id,
            reason = "Duplicate test line"
        )
        assertTrue(delRes is DailyManualSalesResult.Success)

        openings = db.openingStockDao().getAllOpeningsOnce()
        allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(88, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).first)
        assertEquals(100, StockCalculator.currentStoreBalance(mcg22Id, openings, allTxs).first)

        val logs = db.dailyManualSalesDao().getAllAuditLogsOnce()
        assertTrue(logs.any { it.actionType == "FULL_SALE_CREATED" })
        assertTrue(logs.any { it.actionType == "FULL_SALE_UPDATED" && it.reason == "Updated delivery sheet" })
        assertTrue(logs.any { it.actionType == "FULL_SALE_DELETED" && it.reason == "Duplicate test line" })
    }

    @Test
    fun oneTimeEmptyReturn_enforcesSingleSubmissionPerStaffPerDate_allowsAdminEditWithAudit() = runBlocking {
        // First one-time empty return submission for Staff 1 on testDate
        val submitRes = coordinator.submitStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_ARAB_GAS, "11 KG", 4),
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 6),
                DailyManualCatalogLineInput(DailyManualGasCategory.MCG, "", "44 KG", 2)
            ),
            remarks = "Evening empty collection"
        )
        assertTrue("Expected Success but got $submitRes", submitRes is DailyManualSalesResult.Success)

        // Store Empty increases cleanly while Store Full stays completely untouched
        var openings = db.openingStockDao().getAllOpeningsOnce()
        var allTxs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(24, StockCalculator.currentStoreBalance(lpg11Id, openings, allTxs).second)
        assertEquals(100, StockCalculator.currentStoreBalance(lpg11Id, openings, allTxs).first)
        assertEquals(26, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).second)
        assertEquals(22, StockCalculator.currentStoreBalance(mcg44Id, openings, allTxs).second)

        // Duplicate return for SAME staff + SAME date must be blocked
        val duplicateRes = coordinator.submitStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 1))
        )
        assertTrue("Expected DuplicateBlocked but got $duplicateRes", duplicateRes is DailyManualSalesResult.DuplicateBlocked)

        // Same date for DIFFERENT staff succeeds
        val staff2Res = coordinator.submitStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = secondStaffUser.id,
            lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Acetylene", 3))
        )
        assertTrue(staff2Res is DailyManualSalesResult.Success)

        // Same staff on DIFFERENT date succeeds
        val nextDateRes = coordinator.submitStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = nextDate,
            staffId = staffUser.id,
            lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 5))
        )
        assertTrue(nextDateRes is DailyManualSalesResult.Success)

        // Edit without mandatory correction reason fails
        val missingReasonEdit = coordinator.editStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            updatedLines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 8)),
            remarks = "Fixed",
            correctionReason = " "
        )
        assertTrue(missingReasonEdit is DailyManualSalesResult.ValidationError)

        // Admin edit with valid correction reason updates Store Empty stock & logs audit trail
        val validEdit = coordinator.editStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            updatedLines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_ARAB_GAS, "11 KG", 4),
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 8)
            ),
            remarks = "Updated empty return",
            correctionReason = "Driver recounted empties"
        )
        assertTrue("Expected Success on edit but got $validEdit", validEdit is DailyManualSalesResult.Success)

        openings = db.openingStockDao().getAllOpeningsOnce()
        allTxs = db.transactionDao().getAllTransactionsOnce()
        // 20 opening + 8 on testDate + 5 on nextDate = 33 Store Empty Oxygen
        assertEquals(33, StockCalculator.currentStoreBalance(oxygenId, openings, allTxs).second)
        assertEquals(20, StockCalculator.currentStoreBalance(mcg44Id, openings, allTxs).second) // removed on edit

        val submission = db.dailyManualSalesDao().getReturnSubmissionForStaffDate(staffUser.id, testDate)!!
        assertEquals(1, submission.editCount)
        assertEquals(12, submission.totalEmptyQty)

        val logs = db.dailyManualSalesDao().getAllAuditLogsOnce()
        assertTrue(logs.any { it.actionType == "RETURN_SUBMITTED" })
        assertTrue(logs.any { it.actionType == "RETURN_DUPLICATE_BLOCKED" })
        assertTrue(logs.any { it.actionType == "RETURN_EDITED" && it.reason == "Driver recounted empties" })
    }

    @Test
    fun reportEngine_separatesFullAndEmptyTotals_acrossStaffCategoryGasBrandAndDateWithZeroDoubleCounting() = runBlocking {
        // Staff 1 Full Sales on testDate: 5 + 3 + 10 = 18
        coordinator.saveStaffFullSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_ARAB_GAS, "11 KG", 5),
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_EMIRATES_GAS, "44 KG", 3),
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 10)
            )
        )
        // Staff 2 Full Sales on testDate: 4 + 2 = 6
        coordinator.saveStaffFullSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = secondStaffUser.id,
            lines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.MCG, "", "22 KG", 4),
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_ARAB_GAS, "22 KG", 2)
            )
        )
        // Staff 1 Empty Return on testDate: 4 + 6 = 10
        coordinator.submitStaffOneTimeReturnAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(
                DailyManualCatalogLineInput(DailyManualGasCategory.LPG, DailyManualCatalog.BRAND_ARAB_GAS, "11 KG", 4),
                DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 6)
            )
        )
        // Different date Full Sale on nextDate: 7
        coordinator.saveStaffFullSalesAtomic(
            actor = adminUser,
            businessDate = nextDate,
            staffId = secondStaffUser.id,
            lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Argon", 7))
        )

        val entries = db.dailyManualSalesDao().getAllEntriesOnce()
        val returns = db.dailyManualSalesDao().getAllReturnSubmissionsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        val products = db.productDao().getAllProductsOnce()

        val snapshot = DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = testDate,
            staffEntries = entries,
            returnSubmissions = returns,
            allTransactions = txs,
            products = products
        )

        // Overall daily totals on testDate (zero double counting with linked StockTransactions!)
        assertEquals(24, snapshot.dailyFullSalesTotal)
        assertEquals(10, snapshot.dailyEmptyReturnTotal)
        assertEquals(31, snapshot.allDatesFullSalesTotal)
        assertEquals(10, snapshot.allDatesEmptyReturnTotal)

        // Staff-wise totals on testDate
        val s1Summary = snapshot.staffTotalsForSelectedDate.first { it.staffId == staffUser.id }
        assertEquals(18, s1Summary.fullSalesTotal)
        assertEquals(10, s1Summary.emptyReturnTotal)
        assertTrue(s1Summary.hasReturnSubmission)

        val s2Summary = snapshot.staffTotalsForSelectedDate.first { it.staffId == secondStaffUser.id }
        assertEquals(6, s2Summary.fullSalesTotal)
        assertEquals(0, s2Summary.emptyReturnTotal)
        assertFalse(s2Summary.hasReturnSubmission)

        // Category-wise separation
        val lpgCat = snapshot.categoryTotalsForSelectedDate.first { it.category == DailyManualGasCategory.LPG }
        assertEquals(10, lpgCat.fullSalesTotal)
        assertEquals(4, lpgCat.emptyReturnTotal)

        val indCat = snapshot.categoryTotalsForSelectedDate.first { it.category == DailyManualGasCategory.INDUSTRIAL_GAS }
        assertEquals(10, indCat.fullSalesTotal)
        assertEquals(6, indCat.emptyReturnTotal)

        val mcgCat = snapshot.categoryTotalsForSelectedDate.first { it.category == DailyManualGasCategory.MCG }
        assertEquals(4, mcgCat.fullSalesTotal)
        assertEquals(0, mcgCat.emptyReturnTotal)

        // LPG brand breakdown
        val arabBrand = snapshot.lpgBrandTotalsForSelectedDate.first { it.brandName == DailyManualCatalog.BRAND_ARAB_GAS }
        assertEquals(7, arabBrand.fullSalesTotal)
        assertEquals(4, arabBrand.emptyReturnTotal)
        val emiratesBrand = snapshot.lpgBrandTotalsForSelectedDate.first { it.brandName == DailyManualCatalog.BRAND_EMIRATES_GAS }
        assertEquals(3, emiratesBrand.fullSalesTotal)
        assertEquals(0, emiratesBrand.emptyReturnTotal)

        // Date-wise summary
        assertEquals(2, snapshot.dateWiseTotals.size)
        val d1 = snapshot.dateWiseTotals.first { it.businessDate == testDate }
        assertEquals(24, d1.fullSalesTotal)
        assertEquals(10, d1.emptyReturnTotal)
    }

    @Test
    fun rbac_ownerAndSupervisorAreStrictlyViewOnly_whileStaffAndGuestDenied_inCoordinatorAndUi(): Unit = runBlocking {
        // Seed 1 Full Sale + 1 Empty Return as Admin
        val seedSale = coordinator.saveStaffFullSalesAtomic(
            actor = adminUser,
            businessDate = testDate,
            staffId = staffUser.id,
            lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 5))
        ) as DailyManualSalesResult.Success
        val saleEntryId = seedSale.affectedEntries.first().id

        // RoleBasedAccessEngine check
        val guestUser = UserAccountEntity(
            displayName = "Guest Demo",
            username = "guest_dms",
            pin = "",
            role = UserRole.GUEST,
            isActive = true
        )
        assertTrue(RoleBasedAccessEngine.authorize(adminUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.CREATE).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(ownerUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(ownerUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.CREATE).isAllowed)
        assertTrue(RoleBasedAccessEngine.authorize(supervisorUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(supervisorUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.DELETE).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(staffUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed)
        assertFalse(RoleBasedAccessEngine.authorize(guestUser, AppModule.DAILY_MANUAL_SALES_ENTRY, AppAction.VIEW).isAllowed)

        // Coordinator rejects all Staff, Owner & Supervisor write attempts
        listOf(staffUser, ownerUser, supervisorUser).forEach { roleUser ->
            assertTrue(
                coordinator.saveStaffFullSalesAtomic(
                    roleUser, testDate, staffUser.id,
                    listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 2))
                ) is DailyManualSalesResult.PermissionDenied
            )
            assertTrue(
                coordinator.updateStaffFullSaleEntryAtomic(
                    roleUser, saleEntryId, testDate, staffUser.id,
                    DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 9, "", "Attempt"
                ) is DailyManualSalesResult.PermissionDenied
            )
            assertTrue(
                coordinator.deleteStaffFullSaleEntryAtomic(roleUser, saleEntryId, "Attempt")
                    is DailyManualSalesResult.PermissionDenied
            )
            assertTrue(
                coordinator.submitStaffOneTimeReturnAtomic(
                    roleUser, testDate, staffUser.id,
                    listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 1))
                ) is DailyManualSalesResult.PermissionDenied
            )
            assertTrue(
                coordinator.editStaffOneTimeReturnAtomic(
                    roleUser, testDate, staffUser.id,
                    listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 1)),
                    correctionReason = "Attempt"
                ) is DailyManualSalesResult.PermissionDenied
            )
        }

        val entries = db.dailyManualSalesDao().getAllEntriesOnce()
        val allProducts = db.productDao().getAllProductsOnce()
        val allTxs = db.transactionDao().getAllTransactionsOnce()
        val snapshot = DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = testDate,
            staffEntries = entries,
            returnSubmissions = emptyList(),
            allTransactions = allTxs,
            products = allProducts
        )

        // Supervisor View-Only UI verification
        composeRule.setContent {
            ConcordGasTheme {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.SUPERVISOR,
                    isReadOnly = false, // even if caller forgets isReadOnly, coordinator/RBAC locks Supervisor to View-Only
                    initialDate = testDate,
                    products = allProducts,
                    storeRows = emptyList(),
                    allTransactions = allTxs,
                    staffUsers = listOf(staffUser),
                    staffEntries = entries,
                    reportSnapshot = snapshot,
                    onSaveDailyManualSales = { _, _, _, _ -> },
                    onUpdateDailyManualSale = { _, _, _, _, _, _ -> },
                    onDeleteDailyManualSale = { _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("daily_manual_view_only_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_reports").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_history").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_tab_entry").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_manual_tab_return").assertDoesNotExist()

        composeRule.onNodeWithTag("daily_manual_tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_staff_entry_row_$saleEntryId").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_staff_entry_edit_$saleEntryId").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_manual_staff_entry_delete_$saleEntryId").assertDoesNotExist()
    }

    @Test
    fun adminDashboard_showsConsolidatedDailyManualSalesCard_andRemovesDuplicateAdminManualEntry() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = "Super Admin",
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = false,
                    viewerRole = UserRole.ADMIN,
                    dailyManualFullTotal = 15,
                    dailyManualEmptyTotal = 6,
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
        composeRule.onNodeWithText("Full Sales: 15 cyl • Empty Returns: 6 cyl").assertIsDisplayed()
        composeRule.onNodeWithText("ADMIN ONLY").assertIsDisplayed()

        // Duplicate Admin Manual Sales Entry card must NOT exist anywhere
        composeRule.onNodeWithTag("admin_manual_sales_entry_card").assertDoesNotExist()
        composeRule.onNodeWithText("ADMIN MANUAL SALES ENTRY (TEMPORARY MODE)").assertDoesNotExist()
    }

    @Test
    fun composeUi_adminRecordsStaffFullSaleAndOneTimeReturn_andDuplicateBlockedBannerShows(): Unit = runBlocking {
        val allProds = db.productDao().getAllProductsOnce()
        val staff = listOf(staffUser, secondStaffUser)
        var activeRoleTabCheck = false

        composeRule.setContent {
            val entriesState = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateListOf<com.example.data.local.DailyManualStaffEntryEntity>()
            }
            val returnsState = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateListOf<com.example.data.local.DailyManualReturnSubmissionEntity>()
            }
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
                    returnSubmissions = returnsState,
                    onSaveDailyManualSales = { _, _, _, _ -> },
                    onUpdateDailyManualSale = { _, _, _, _, _, _ -> },
                    onDeleteDailyManualSale = { _, _ -> },
                    onSaveStaffFullSales = { date, staffId, lines, remarks, onSaved ->
                        val res = runBlocking {
                            coordinator.saveStaffFullSalesAtomic(adminUser, date, staffId, lines, remarks)
                        }
                        if (res is DailyManualSalesResult.Success) {
                            entriesState.clear()
                            entriesState.addAll(runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() })
                            activeRoleTabCheck = true
                            onSaved()
                        }
                    },
                    onSubmitStaffOneTimeReturn = { date, staffId, lines, remarks, onSubmitted ->
                        val res = runBlocking {
                            coordinator.submitStaffOneTimeReturnAtomic(adminUser, date, staffId, lines, remarks)
                        }
                        if (res is DailyManualSalesResult.Success) {
                            entriesState.clear()
                            entriesState.addAll(runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() })
                            returnsState.clear()
                            returnsState.addAll(runBlocking { db.dailyManualSalesDao().getAllReturnSubmissionsOnce() })
                            onSubmitted()
                        }
                    },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Enter Full Sale under LPG Arab Gas 11 KG
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_full_qty_lpg_arab_gas_11_kg"))
        composeRule.onNodeWithTag("daily_manual_full_qty_lpg_arab_gas_11_kg").performTextInput("7")
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_sales_save_btn"))
        composeRule.onNodeWithTag("daily_manual_sales_save_btn").performClick()
        composeRule.waitForIdle()
        assertTrue("Full sales UI save must invoke staff full save callback", activeRoleTabCheck)

        // Switch to One-Time Return tab and submit Empty Return for Staff 1
        composeRule.onNodeWithTag("daily_manual_tab_return").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_return_status_ready").assertIsDisplayed()

        composeRule.onNodeWithTag("daily_manual_return_list")
            .performScrollToNode(hasTestTag("daily_manual_return_qty_industrial_gas__oxygen"))
        composeRule.onNodeWithTag("daily_manual_return_qty_industrial_gas__oxygen").performTextInput("4")
        composeRule.onNodeWithTag("daily_manual_return_list")
            .performScrollToNode(hasTestTag("daily_manual_return_submit_btn"))
        composeRule.onNodeWithTag("daily_manual_return_submit_btn").performClick()
        composeRule.waitForIdle()

        // Duplicate block banner immediately locks further duplicate return submissions
        composeRule.onNodeWithTag("daily_manual_return_list")
            .performScrollToNode(hasTestTag("daily_manual_return_already_submitted_banner"))
        composeRule.onNodeWithTag("daily_manual_return_already_submitted_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_return_submit_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_manual_return_enter_edit_btn").assertIsDisplayed()
    }

    @Test
    fun migration33To34_preservesExistingDataAndCreatesDailyManualTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_33_34_test.db"
        context.deleteDatabase(dbName)

        // Create a real v33 SQLite database with pre-existing admin_manual_sales row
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

        // Verify legacy table & record survived intact
        rawDb.query("SELECT customerName, totalAmountAed FROM admin_manual_sales WHERE invoiceKey = 'INV_OLD_1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Legacy Client", cursor.getString(0))
            assertEquals(450.0, cursor.getDouble(1), 0.01)
        }

        // Verify all 3 new tables exist cleanly
        val expectedTables = listOf(
            "daily_manual_staff_entries",
            "daily_manual_return_submissions",
            "daily_manual_entry_audit_logs"
        )
        expectedTables.forEach { table ->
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

        // Step 1: Build a real v34 DB, seed legacy data, then downgrade schema back to v33
        val initialDb = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        initialDb.ensureSeeded()
        val seededUsersBefore = initialDb.userDao().getAllUsersOnce()
        assertTrue("Expected seeded users before upgrade", seededUsersBefore.isNotEmpty())
        val raw = initialDb.openHelper.writableDatabase
        raw.execSQL("DROP TABLE IF EXISTS `daily_manual_staff_entries`")
        raw.execSQL("DROP TABLE IF EXISTS `daily_manual_return_submissions`")
        raw.execSQL("DROP TABLE IF EXISTS `daily_manual_entry_audit_logs`")
        raw.execSQL("PRAGMA user_version = 33")
        initialDb.close()

        // Step 2: Re-open through Room with MIGRATION_33_34 -> runs migrate() + Room's full onValidateSchema()
        val upgradedDb = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .addMigrations(ConcordDatabase.MIGRATION_33_34)
            .allowMainThreadQueries()
            .build()
        try {
            val usersAfter = upgradedDb.userDao().getAllUsersOnce()
            assertEquals("Existing users must survive v33 -> v34 upgrade", seededUsersBefore.size, usersAfter.size)
            assertEquals(0, upgradedDb.dailyManualSalesDao().getAllEntriesOnce().size)
            assertEquals(0, upgradedDb.dailyManualSalesDao().getAllReturnSubmissionsOnce().size)
            assertEquals(0, upgradedDb.dailyManualSalesDao().getAllAuditLogsOnce().size)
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
            // Verify the consolidated report snapshot flow initialized cleanly without circular init NPE
            assertNotNull(viewModel.dailyManualReportSnapshot.value)
        } finally {
            mounted.value = false
            composeRule.waitForIdle()
            store.clear()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vmDb.close()
        }
    }

    @Test
    fun reportsTab_recomputesTotalsWhenUserChangesDateEvenWithInitialReportSnapshot() {
        val products = runBlocking {
            coordinator.saveStaffFullSalesAtomic(
                actor = adminUser,
                businessDate = testDate,
                staffId = staffUser.id,
                lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 9)),
                remarks = "Day 1"
            )
            coordinator.saveStaffFullSalesAtomic(
                actor = adminUser,
                businessDate = nextDate,
                staffId = staffUser.id,
                lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "Oxygen", 4)),
                remarks = "Day 2"
            )
            db.productDao().getAllProductsOnce()
        }
        val entries = runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() }
        val returns = runBlocking { db.dailyManualSalesDao().getAllReturnSubmissionsOnce() }
        val txs = runBlocking { db.transactionDao().getAllTransactionsOnce() }

        // Simulate AppViewModel passing a snapshot computed for testDate
        val initialSnapshot = DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = testDate,
            staffEntries = entries,
            returnSubmissions = returns,
            allTransactions = txs,
            products = products
        )
        assertEquals(9, initialSnapshot.dailyFullSalesTotal)

        // When screen opens on nextDate with a snapshot from testDate, effectiveSnapshot must recompute for nextDate (4 cyl)
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.OWNER_VIEW,
                    isReadOnly = true,
                    initialDate = nextDate,
                    products = products,
                    storeRows = emptyList(),
                    allTransactions = txs,
                    staffUsers = listOf(staffUser),
                    adminUser = adminUser,
                    staffEntries = entries,
                    returnSubmissions = returns,
                    reportSnapshot = initialSnapshot,
                    onSaveDailyManualSales = { _, _, _, _ -> },
                    onUpdateDailyManualSale = { _, _, _, _, _, _ -> },
                    onDeleteDailyManualSale = { _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("4 cyl").assertIsDisplayed()
    }

    @Test
    fun small48Cft_displaysAs48CftSmallInSalesEntryAndReturnEmpty_usesSameProductId_andPreventsDuplicates() {
        val products = runBlocking { db.productDao().getAllProductsOnce() }
        val productCountBefore = products.size

        // 1. Both Sales Entry & Return Empty resolve 48 CFT / 48 CFT Small to the exact same existing product ID
        assertEquals(
            "48 CFT Small",
            DailyManualCatalog.normalizeGasType(DailyManualGasCategory.INDUSTRIAL_GAS, "48 CFT")
        )
        assertEquals(
            "48 CFT Small",
            DailyManualCatalog.displayNameFor(DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT")
        )
        assertEquals(small48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT Small")?.id)
        assertEquals(small48Id, DailyManualCatalog.resolveMatchingProduct(products, DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT")?.id)

        // 2. Save Full Sale & One-Time Return using legacy "48 CFT" and "48 CFT Small" -> normalized to "48 CFT Small" with identical productId
        val fullRes = runBlocking {
            coordinator.saveStaffFullSalesAtomic(
                actor = adminUser,
                businessDate = testDate,
                staffId = staffUser.id,
                lines = listOf(
                    DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT", 3),
                    DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT Small", 2)
                ),
                remarks = "Small 48 CFT consolidated"
            )
        }
        assertTrue(fullRes is DailyManualSalesResult.Success)
        val fullSuccess = fullRes as DailyManualSalesResult.Success
        // Merged into a single entry (no duplicate) with qty 5 and display name "48 CFT Small"
        assertEquals(1, fullSuccess.affectedEntries.size)
        assertEquals(5, fullSuccess.affectedEntries.first().quantity)
        assertEquals("48 CFT Small", fullSuccess.affectedEntries.first().productName)
        assertEquals(small48Id, fullSuccess.affectedEntries.first().productId)

        val retRes = runBlocking {
            coordinator.submitStaffOneTimeReturnAtomic(
                actor = adminUser,
                businessDate = testDate,
                staffId = staffUser.id,
                lines = listOf(DailyManualCatalogLineInput(DailyManualGasCategory.INDUSTRIAL_GAS, "", "48 CFT", 4)),
                remarks = "Return 48 CFT Small"
            )
        }
        assertTrue(retRes is DailyManualSalesResult.Success)
        val retEntry = (retRes as DailyManualSalesResult.Success).affectedEntries.first()
        assertEquals("48 CFT Small", retEntry.productName)
        assertEquals("48 CFT Small", retEntry.gasType)
        assertEquals(small48Id, retEntry.productId)

        // 3. Product master remains completely untouched (zero duplicate products created)
        val productsAfter = runBlocking { db.productDao().getAllProductsOnce() }
        assertEquals(productCountBefore, productsAfter.size)

        // 4. Report Engine consolidates under one "48 CFT Small" row (Full=5, Empty=4)
        val snapshot = DailyManualSalesReportEngine.computeSnapshot(
            selectedDate = testDate,
            staffEntries = runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() },
            returnSubmissions = runBlocking { db.dailyManualSalesDao().getAllReturnSubmissionsOnce() },
            allTransactions = runBlocking { db.transactionDao().getAllTransactionsOnce() },
            products = productsAfter
        )
        val small48ReportRows = snapshot.gasAndBrandTotalsForSelectedDate.filter {
            it.category == DailyManualGasCategory.INDUSTRIAL_GAS && it.displayLabel == "48 CFT Small"
        }
        assertEquals(1, small48ReportRows.size)
        assertEquals(5, small48ReportRows.first().fullSalesTotal)
        assertEquals(4, small48ReportRows.first().emptyReturnTotal)

        // 5. UI displays "48 CFT Small" in both Full Sales Entry and Return (1-Time) tabs
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDailyManualSalesScreen(
                    viewerRole = UserRole.ADMIN,
                    isReadOnly = false,
                    initialDate = testDate,
                    products = productsAfter,
                    storeRows = emptyList(),
                    allTransactions = emptyList(),
                    staffUsers = listOf(staffUser),
                    adminUser = adminUser,
                    staffEntries = runBlocking { db.dailyManualSalesDao().getAllEntriesOnce() },
                    returnSubmissions = runBlocking { db.dailyManualSalesDao().getAllReturnSubmissionsOnce() },
                    onSaveDailyManualSales = { _, _, _, _ -> },
                    onUpdateDailyManualSale = { _, _, _, _, _, _ -> },
                    onDeleteDailyManualSale = { _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_manual_entry_list")
            .performScrollToNode(hasTestTag("daily_manual_full_qty_industrial_gas__48_cft_small"))
        composeRule.onNodeWithTag("daily_manual_full_qty_industrial_gas__48_cft_small").assertIsDisplayed()

        composeRule.onNodeWithTag("daily_manual_tab_return").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("• 48 CFT Small: 4 empty (Industrial Gas)").assertExists()
    }
}
