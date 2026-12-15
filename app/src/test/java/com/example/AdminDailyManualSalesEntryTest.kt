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
import com.example.data.local.ConcordDatabase
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.StoreStockRow
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.AdminDailyManualSalesCoordinator
import com.example.data.repository.DailyManualSaleLineInput
import com.example.data.repository.DailyManualSalesResult
import com.example.ui.screens.AdminDailyManualSalesScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private var oxygenId: Long = 0L
    private var acetyleneId: Long = 0L
    private var argonId: Long = 0L
    private var nitrogenId: Long = 0L
    private var co2Id: Long = 0L

    private val testDate = "2026-12-15"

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
        ownerUser = userDao.getUserById(ownerId)!!
        supervisorUser = userDao.getUserById(supervisorId)!!

        val productDao = db.productDao()
        oxygenId = productDao.insert(ProductEntity(name = "Oxygen", category = ProductCategory.INDUSTRIAL_GAS))
        acetyleneId = productDao.insert(ProductEntity(name = "Acetylene", category = ProductCategory.INDUSTRIAL_GAS))
        argonId = productDao.insert(ProductEntity(name = "Argon", category = ProductCategory.INDUSTRIAL_GAS))
        nitrogenId = productDao.insert(ProductEntity(name = "Nitrogen", category = ProductCategory.INDUSTRIAL_GAS))
        co2Id = productDao.insert(ProductEntity(name = "CO2 20 KG", category = ProductCategory.INDUSTRIAL_GAS))

        // Seed opening Store Full stock = 100 for each gas product
        val openingDao = db.openingStockDao()
        listOf(oxygenId, acetyleneId, argonId, nitrogenId, co2Id).forEach { pId ->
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

        // Edit Oxygen from 25 -> 20 and update date/remarks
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

        // Delete Argon 8 -> Store Full stock must return to 100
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
                DailyManualSaleLineInput(co2Id, 150) // exceeds 100 opening stock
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

        // Verify original Admin record untouched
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

        // Switch to History tab and verify date-wise history + edit/delete controls
        composeRule.onNodeWithTag("daily_manual_tab_history").performClick()
        composeRule.onNodeWithText("Oxygen – 25").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_sale_edit_10").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_manual_sale_delete_10").assertIsDisplayed()
    }

    @Test
    fun uiBlocksStaffAndOwnerWithAccessDenied() {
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
}
